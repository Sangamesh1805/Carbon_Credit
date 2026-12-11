const { expect } = require("chai");
const hre = require("hardhat");
const { time } = require("@nomicfoundation/hardhat-toolbox/network-helpers");

describe("CarbonMarketplace", function () {
  let cct;
  let marketplace;
  let deployer;
  let issuer;
  let seller;
  let buyer1;
  let buyer2;
  let stranger;

  const SETTLEMENT_SELLER = hre.ethers.keccak256(hre.ethers.toUtf8Bytes("Seller-2026-09"));
  const ONE_DAY_SECS = 24 * 60 * 60;
  const PRICE_PER_CREDIT = hre.ethers.parseEther("0.05"); // 0.05 ETH per CCT

  beforeEach(async function () {
    [deployer, issuer, seller, buyer1, buyer2, stranger] = await hre.ethers.getSigners();

    // Deploy CarbonCreditToken
    const CarbonCreditToken = await hre.ethers.getContractFactory("CarbonCreditToken");
    cct = await CarbonCreditToken.deploy();
    await cct.waitForDeployment();

    // Grant MINTER_ROLE to issuer
    const minterRole = await cct.MINTER_ROLE();
    await cct.grantRole(minterRole, issuer.address);

    // Deploy CarbonMarketplace
    const CarbonMarketplace = await hre.ethers.getContractFactory("CarbonMarketplace");
    marketplace = await CarbonMarketplace.deploy(await cct.getAddress());
    await marketplace.waitForDeployment();

    // Mint 100 CCT to seller
    await cct.connect(issuer).mint(SETTLEMENT_SELLER, seller.address, 100);
  });

  describe("Deployment & Configuration", function () {
    it("22. Should deploy successfully", async function () {
      expect(await marketplace.getAddress()).to.properAddress;
    });

    it("23. Should reference correct token address", async function () {
      expect(await marketplace.token()).to.equal(await cct.getAddress());
    });

    it("Edge Case: Should reject deployment with zero token address", async function () {
      const CarbonMarketplace = await hre.ethers.getContractFactory("CarbonMarketplace");
      await expect(CarbonMarketplace.deploy(hre.ethers.ZeroAddress)).to.be.revertedWith(
        "Invalid token address"
      );
    });
  });

  describe("Listing Creation & Escrow", function () {
    it("24. Should allow seller to create a listing", async function () {
      const expiration = (await time.latest()) + ONE_DAY_SECS;
      await cct.connect(seller).approve(await marketplace.getAddress(), 20);

      await expect(marketplace.connect(seller).createListing(20, PRICE_PER_CREDIT, expiration))
        .to.not.be.reverted;

      expect(await marketplace.totalListings()).to.equal(1);
    });

    it("25. Should revert listing creation if seller has not approved marketplace", async function () {
      const expiration = (await time.latest()) + ONE_DAY_SECS;
      // seller has balance but no approval
      await expect(
        marketplace.connect(seller).createListing(20, PRICE_PER_CREDIT, expiration)
      ).to.be.reverted;
    });

    it("26. Should transfer CCT tokens from seller into marketplace escrow", async function () {
      const expiration = (await time.latest()) + ONE_DAY_SECS;
      await cct.connect(seller).approve(await marketplace.getAddress(), 30);

      await marketplace.connect(seller).createListing(30, PRICE_PER_CREDIT, expiration);

      expect(await cct.balanceOf(seller.address)).to.equal(70);
      expect(await cct.balanceOf(await marketplace.getAddress())).to.equal(30);
    });

    it("27. Should emit ListingCreated event with correct details", async function () {
      const expiration = (await time.latest()) + ONE_DAY_SECS;
      await cct.connect(seller).approve(await marketplace.getAddress(), 25);

      await expect(marketplace.connect(seller).createListing(25, PRICE_PER_CREDIT, expiration))
        .to.emit(marketplace, "ListingCreated")
        .withArgs(1, seller.address, 25, PRICE_PER_CREDIT, expiration);
    });

    it("28. Should allow listing lookup via getListing getter", async function () {
      const expiration = (await time.latest()) + ONE_DAY_SECS;
      await cct.connect(seller).approve(await marketplace.getAddress(), 15);
      await marketplace.connect(seller).createListing(15, PRICE_PER_CREDIT, expiration);

      const listing = await marketplace.getListing(1);
      expect(listing.listingId).to.equal(1);
      expect(listing.seller).to.equal(seller.address);
      expect(listing.quantity).to.equal(15);
      expect(listing.remainingQuantity).to.equal(15);
      expect(listing.pricePerCredit).to.equal(PRICE_PER_CREDIT);
      expect(listing.expiration).to.equal(expiration);
      expect(listing.active).to.be.true;
    });

    it("Edge Case: Revert when creating listing with 0 quantity", async function () {
      const expiration = (await time.latest()) + ONE_DAY_SECS;
      await cct.connect(seller).approve(await marketplace.getAddress(), 10);
      await expect(
        marketplace.connect(seller).createListing(0, PRICE_PER_CREDIT, expiration)
      ).to.be.revertedWith("Quantity must be greater than zero");
    });

    it("Edge Case: Revert when creating listing with 0 price", async function () {
      const expiration = (await time.latest()) + ONE_DAY_SECS;
      await cct.connect(seller).approve(await marketplace.getAddress(), 10);
      await expect(
        marketplace.connect(seller).createListing(10, 0, expiration)
      ).to.be.revertedWith("Price must be greater than zero");
    });

    it("Edge Case: Revert when creating listing with past expiration", async function () {
      const pastTime = (await time.latest()) - 100;
      await cct.connect(seller).approve(await marketplace.getAddress(), 10);
      await expect(
        marketplace.connect(seller).createListing(10, PRICE_PER_CREDIT, pastTime)
      ).to.be.revertedWith("Expiration must be in the future");
    });

    it("Edge Case: Revert when seller has insufficient balance for listing", async function () {
      const expiration = (await time.latest()) + ONE_DAY_SECS;
      await cct.connect(seller).approve(await marketplace.getAddress(), 500);
      // Seller only has 100 CCT
      await expect(
        marketplace.connect(seller).createListing(101, PRICE_PER_CREDIT, expiration)
      ).to.be.reverted;
    });
  });

  describe("Purchasing & Settlement", function () {
    let listingId;
    let expiration;
    const LISTING_QTY = 20;

    beforeEach(async function () {
      expiration = (await time.latest()) + ONE_DAY_SECS;
      await cct.connect(seller).approve(await marketplace.getAddress(), LISTING_QTY);
      await marketplace.connect(seller).createListing(LISTING_QTY, PRICE_PER_CREDIT, expiration);
      listingId = 1;
    });

    it("29. Should execute successful whole purchase", async function () {
      const totalCost = BigInt(LISTING_QTY) * PRICE_PER_CREDIT;
      await expect(
        marketplace.connect(buyer1).buy(listingId, LISTING_QTY, { value: totalCost })
      )
        .to.emit(marketplace, "ListingPurchased")
        .withArgs(listingId, buyer1.address, seller.address, LISTING_QTY, totalCost);
    });

    it("30. Should require exact payment matching quantity * pricePerCredit", async function () {
      const exactCost = BigInt(5) * PRICE_PER_CREDIT;
      await expect(
        marketplace.connect(buyer1).buy(listingId, 5, { value: exactCost })
      ).to.not.be.reverted;
    });

    it("31. Should revert on underpayment", async function () {
      const underpayment = BigInt(5) * PRICE_PER_CREDIT - 1n;
      await expect(
        marketplace.connect(buyer1).buy(listingId, 5, { value: underpayment })
      ).to.be.revertedWith("Incorrect payment amount");
    });

    it("32. Should revert on overpayment", async function () {
      const overpayment = BigInt(5) * PRICE_PER_CREDIT + 1000n;
      await expect(
        marketplace.connect(buyer1).buy(listingId, 5, { value: overpayment })
      ).to.be.revertedWith("Incorrect payment amount");
    });

    it("33. Should support partial purchases", async function () {
      const partialQty = 8;
      const partialCost = BigInt(partialQty) * PRICE_PER_CREDIT;

      await marketplace.connect(buyer1).buy(listingId, partialQty, { value: partialCost });

      expect(await cct.balanceOf(buyer1.address)).to.equal(8);
      expect(await cct.balanceOf(await marketplace.getAddress())).to.equal(12);
    });

    it("34. Should properly update remainingQuantity on partial purchase", async function () {
      const partialQty = 6;
      const cost = BigInt(partialQty) * PRICE_PER_CREDIT;
      await marketplace.connect(buyer1).buy(listingId, partialQty, { value: cost });

      const listing = await marketplace.getListing(listingId);
      expect(listing.remainingQuantity).to.equal(14);
      expect(listing.active).to.be.true;
    });

    it("35. Should mark completed listing as inactive when remaining reaches 0", async function () {
      const totalCost = BigInt(LISTING_QTY) * PRICE_PER_CREDIT;
      await marketplace.connect(buyer1).buy(listingId, LISTING_QTY, { value: totalCost });

      const listing = await marketplace.getListing(listingId);
      expect(listing.remainingQuantity).to.equal(0);
      expect(listing.active).to.be.false;
    });

    it("36. Should transfer 100% of native payment to seller", async function () {
      const purchaseQty = 10;
      const paymentAmount = BigInt(purchaseQty) * PRICE_PER_CREDIT;

      await expect(
        marketplace.connect(buyer1).buy(listingId, purchaseQty, { value: paymentAmount })
      ).to.changeEtherBalances(
        [buyer1, seller],
        [-paymentAmount, paymentAmount]
      );
    });

    it("37. Should transfer escrowed CCT directly to buyer", async function () {
      const purchaseQty = 7;
      const paymentAmount = BigInt(purchaseQty) * PRICE_PER_CREDIT;

      await marketplace.connect(buyer1).buy(listingId, purchaseQty, { value: paymentAmount });
      expect(await cct.balanceOf(buyer1.address)).to.equal(7);
    });

    it("Edge Case: Should allow multiple buyers to purchase from the same listing", async function () {
      const buy1Qty = 5;
      const buy2Qty = 15;

      await marketplace.connect(buyer1).buy(listingId, buy1Qty, {
        value: BigInt(buy1Qty) * PRICE_PER_CREDIT,
      });
      await marketplace.connect(buyer2).buy(listingId, buy2Qty, {
        value: BigInt(buy2Qty) * PRICE_PER_CREDIT,
      });

      expect(await cct.balanceOf(buyer1.address)).to.equal(5);
      expect(await cct.balanceOf(buyer2.address)).to.equal(15);
      expect(await cct.balanceOf(await marketplace.getAddress())).to.equal(0);

      const listing = await marketplace.getListing(listingId);
      expect(listing.active).to.be.false;
    });

    it("Edge Case: Revert when buying 0 quantity", async function () {
      await expect(
        marketplace.connect(buyer1).buy(listingId, 0, { value: 0 })
      ).to.be.revertedWith("Quantity must be greater than zero");
    });

    it("Edge Case: Revert when buying more than remainingQuantity", async function () {
      const excessQty = LISTING_QTY + 1;
      const cost = BigInt(excessQty) * PRICE_PER_CREDIT;
      await expect(
        marketplace.connect(buyer1).buy(listingId, excessQty, { value: cost })
      ).to.be.revertedWith("Insufficient quantity available");
    });

    it("Edge Case: Revert when buying from non-existent listing", async function () {
      await expect(
        marketplace.connect(buyer1).buy(999, 1, { value: PRICE_PER_CREDIT })
      ).to.be.revertedWith("Listing does not exist");
    });

    it("Edge Case: Revert when buying from already completed (inactive) listing", async function () {
      const totalCost = BigInt(LISTING_QTY) * PRICE_PER_CREDIT;
      await marketplace.connect(buyer1).buy(listingId, LISTING_QTY, { value: totalCost });

      await expect(
        marketplace.connect(buyer2).buy(listingId, 1, { value: PRICE_PER_CREDIT })
      ).to.be.revertedWith("Listing is not active");
    });
  });

  describe("Listing Cancellation", function () {
    let listingId;
    const LISTING_QTY = 30;

    beforeEach(async function () {
      const expiration = (await time.latest()) + ONE_DAY_SECS;
      await cct.connect(seller).approve(await marketplace.getAddress(), LISTING_QTY);
      await marketplace.connect(seller).createListing(LISTING_QTY, PRICE_PER_CREDIT, expiration);
      listingId = 1;
    });

    it("38. Should revert when non-seller attempts to cancel listing", async function () {
      await expect(
        marketplace.connect(stranger).cancelListing(listingId)
      ).to.be.revertedWith("Only seller can cancel listing");
    });

    it("39. Should allow seller to cancel active listing", async function () {
      await expect(marketplace.connect(seller).cancelListing(listingId))
        .to.emit(marketplace, "ListingCancelled")
        .withArgs(listingId, seller.address, LISTING_QTY);

      const listing = await marketplace.getListing(listingId);
      expect(listing.active).to.be.false;
      expect(listing.remainingQuantity).to.equal(0);
    });

    it("40. Should return all remaining escrowed CCT to seller upon cancellation", async function () {
      // Partial purchase first: 10 CCT bought
      const buyCost = BigInt(10) * PRICE_PER_CREDIT;
      await marketplace.connect(buyer1).buy(listingId, 10, { value: buyCost });

      const sellerBalanceBefore = await cct.balanceOf(seller.address);
      expect(sellerBalanceBefore).to.equal(70); // 100 - 30

      // Cancel remaining 20 CCT
      await marketplace.connect(seller).cancelListing(listingId);

      const sellerBalanceAfter = await cct.balanceOf(seller.address);
      expect(sellerBalanceAfter).to.equal(90); // 70 + 20
      expect(await cct.balanceOf(await marketplace.getAddress())).to.equal(0);
    });

    it("Edge Case: Revert when cancelling an already cancelled listing", async function () {
      await marketplace.connect(seller).cancelListing(listingId);
      await expect(
        marketplace.connect(seller).cancelListing(listingId)
      ).to.be.revertedWith("Listing is not active");
    });

    it("Edge Case: Revert when cancelling a non-existent listing", async function () {
      await expect(
        marketplace.connect(seller).cancelListing(999)
      ).to.be.revertedWith("Listing does not exist");
    });
  });

  describe("Listing Expiration", function () {
    let listingId;
    let expiration;
    const LISTING_QTY = 25;

    beforeEach(async function () {
      expiration = (await time.latest()) + ONE_DAY_SECS;
      await cct.connect(seller).approve(await marketplace.getAddress(), LISTING_QTY);
      await marketplace.connect(seller).createListing(LISTING_QTY, PRICE_PER_CREDIT, expiration);
      listingId = 1;
    });

    it("41. Expiration prevents purchases after deadline", async function () {
      // Advance time past expiration
      await time.increaseTo(expiration + 1);

      const cost = BigInt(5) * PRICE_PER_CREDIT;
      await expect(
        marketplace.connect(buyer1).buy(listingId, 5, { value: cost })
      ).to.be.revertedWith("Listing has expired");
    });

    it("Exact Expiration Boundary: Cannot buy at exact expiration timestamp", async function () {
      await time.increaseTo(expiration);
      const cost = BigInt(5) * PRICE_PER_CREDIT;
      await expect(
        marketplace.connect(buyer1).buy(listingId, 5, { value: cost })
      ).to.be.revertedWith("Listing has expired");
    });

    it("42. Expiration returns escrowed CCT back to seller", async function () {
      await time.increaseTo(expiration + 1);

      const sellerBalanceBefore = await cct.balanceOf(seller.address);
      expect(sellerBalanceBefore).to.equal(75); // 100 - 25

      await expect(marketplace.connect(stranger).expireListing(listingId))
        .to.emit(marketplace, "ListingExpired")
        .withArgs(listingId, seller.address, LISTING_QTY);

      const sellerBalanceAfter = await cct.balanceOf(seller.address);
      expect(sellerBalanceAfter).to.equal(100); // 75 + 25
      expect(await cct.balanceOf(await marketplace.getAddress())).to.equal(0);
    });

    it("43. Listing becomes inactive after expiration is processed", async function () {
      await time.increaseTo(expiration + 1);
      await marketplace.expireListing(listingId);

      const listing = await marketplace.getListing(listingId);
      expect(listing.active).to.be.false;
      expect(listing.remainingQuantity).to.equal(0);
    });

    it("Edge Case: Revert when calling expireListing before expiration timestamp", async function () {
      await expect(
        marketplace.expireListing(listingId)
      ).to.be.revertedWith("Listing has not expired yet");
    });

    it("Edge Case: Revert when calling expireListing on already inactive listing", async function () {
      await time.increaseTo(expiration + 1);
      await marketplace.expireListing(listingId);

      await expect(
        marketplace.expireListing(listingId)
      ).to.be.revertedWith("Listing is not active");
    });
  });

  describe("Platform Fee & Role Isolation", function () {
    it("44. Platform fee is 0% (seller receives 100% of payment amount)", async function () {
      const expiration = (await time.latest()) + ONE_DAY_SECS;
      await cct.connect(seller).approve(await marketplace.getAddress(), 10);
      await marketplace.connect(seller).createListing(10, PRICE_PER_CREDIT, expiration);

      const totalCost = BigInt(10) * PRICE_PER_CREDIT;

      // Ensure full amount is credited to seller without commission or platform deductions
      await expect(
        marketplace.connect(buyer1).buy(1, 10, { value: totalCost })
      ).to.changeEtherBalance(seller, totalCost);
    });

    it("45. Marketplace contract does not have MINTER_ROLE and cannot mint CCT", async function () {
      const minterRole = await cct.MINTER_ROLE();
      expect(await cct.hasRole(minterRole, await marketplace.getAddress())).to.be.false;

      // The marketplace has no mint functions, verifying role isolation
      expect(marketplace.mint).to.be.undefined;
    });

    it("46. Reentrancy protection guards against re-entrant calls", async function () {
      // Deploy ReentrancyAttackMock
      const ReentrancyAttackMock = await hre.ethers.getContractFactory("ReentrancyAttackMock");
      const attackerContract = await ReentrancyAttackMock.deploy(
        await marketplace.getAddress(),
        await cct.getAddress()
      );
      await attackerContract.waitForDeployment();

      // Mint 50 CCT to attacker
      const ATTACK_SETTLEMENT = hre.ethers.keccak256(hre.ethers.toUtf8Bytes("Attacker-2026"));
      await cct.connect(issuer).mint(ATTACK_SETTLEMENT, await attackerContract.getAddress(), 50);

      const expiration = (await time.latest()) + ONE_DAY_SECS;
      await attackerContract.createAttackListing(20, PRICE_PER_CREDIT, expiration);
      const attackListingId = await attackerContract.targetListingId();

      // Buyer buys 5 CCT from attacker's listing.
      // During payment receipt, attacker's receive() attempts re-entrant cancelListing.
      // Thanks to nonReentrant, the re-entrant call fails, ensuring atomic integrity.
      await marketplace.connect(buyer1).buy(attackListingId, 5, {
        value: BigInt(5) * PRICE_PER_CREDIT,
      });

      expect(await attackerContract.attackAttempted()).to.be.true;
      expect(await attackerContract.attackSucceeded()).to.be.false;
    });
  });
});
