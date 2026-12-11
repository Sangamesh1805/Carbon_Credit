const { expect } = require("chai");
const hre = require("hardhat");

describe("CarbonCreditToken (CCT)", function () {
  let cct;
  let deployer;
  let issuer;
  let companyA;
  let companyB;
  let unauthorizedUser;

  const SETTLEMENT_ID_1 = hre.ethers.keccak256(hre.ethers.toUtf8Bytes("CompanyA-2026-09"));
  const SETTLEMENT_ID_2 = hre.ethers.keccak256(hre.ethers.toUtf8Bytes("CompanyB-2026-09"));
  const ZERO_BYTES32 = hre.ethers.ZeroHash;

  beforeEach(async function () {
    [deployer, issuer, companyA, companyB, unauthorizedUser] = await hre.ethers.getSigners();

    const CarbonCreditToken = await hre.ethers.getContractFactory("CarbonCreditToken");
    cct = await CarbonCreditToken.deploy();
    await cct.waitForDeployment();

    // Grant MINTER_ROLE to issuer
    const minterRole = await cct.MINTER_ROLE();
    await cct.grantRole(minterRole, issuer.address);
  });

  describe("Deployment & Configuration", function () {
    it("1. Should deploy successfully", async function () {
      expect(await cct.getAddress()).to.properAddress;
    });

    it("2. Should have correct token name", async function () {
      expect(await cct.name()).to.equal("Carbon Credit Token");
    });

    it("3. Should have correct token symbol", async function () {
      expect(await cct.symbol()).to.equal("CCT");
    });

    it("4. Should have decimals = 0 (whole credits only)", async function () {
      expect(await cct.decimals()).to.equal(0);
    });

    it("5. Should assign DEFAULT_ADMIN_ROLE to deployer", async function () {
      const adminRole = await cct.DEFAULT_ADMIN_ROLE();
      expect(await cct.hasRole(adminRole, deployer.address)).to.be.true;
      expect(await cct.hasRole(adminRole, issuer.address)).to.be.false;
    });

    it("6. Should have properly hashed MINTER_ROLE", async function () {
      const expectedHash = hre.ethers.keccak256(hre.ethers.toUtf8Bytes("MINTER_ROLE"));
      expect(await cct.MINTER_ROLE()).to.equal(expectedHash);
    });
  });

  describe("Minting & Settlement Deduplication", function () {
    it("7. Should allow authorized minter to mint credits", async function () {
      await expect(cct.connect(issuer).mint(SETTLEMENT_ID_1, companyA.address, 50))
        .to.not.be.reverted;

      expect(await cct.balanceOf(companyA.address)).to.equal(50);
      expect(await cct.totalSupply()).to.equal(50);
    });

    it("8. Should revert when unauthorized account attempts to mint", async function () {
      await expect(
        cct.connect(unauthorizedUser).mint(SETTLEMENT_ID_1, companyA.address, 50)
      ).to.be.revertedWithCustomError(cct, "AccessControlUnauthorizedAccount");
    });

    it("9. Should mint directly to the correct company wallet", async function () {
      await cct.connect(issuer).mint(SETTLEMENT_ID_1, companyA.address, 75);
      expect(await cct.balanceOf(companyA.address)).to.equal(75);
      expect(await cct.balanceOf(companyB.address)).to.equal(0);
    });

    it("10. Should emit CreditsMinted event with correct arguments", async function () {
      await expect(cct.connect(issuer).mint(SETTLEMENT_ID_1, companyA.address, 100))
        .to.emit(cct, "CreditsMinted")
        .withArgs(SETTLEMENT_ID_1, companyA.address, 100);
    });

    it("11. Should revert on duplicate settlement ID mint attempt", async function () {
      await cct.connect(issuer).mint(SETTLEMENT_ID_1, companyA.address, 100);

      // Attempt second mint with same settlement ID
      await expect(
        cct.connect(issuer).mint(SETTLEMENT_ID_1, companyA.address, 100)
      ).to.be.revertedWith("Settlement already processed");

      // Attempt second mint to a different company with same settlement ID
      await expect(
        cct.connect(issuer).mint(SETTLEMENT_ID_1, companyB.address, 50)
      ).to.be.revertedWith("Settlement already processed");
    });

    it("12. Should revert when minting to zero address", async function () {
      await expect(
        cct.connect(issuer).mint(SETTLEMENT_ID_1, hre.ethers.ZeroAddress, 50)
      ).to.be.revertedWith("Cannot mint to zero address");
    });

    it("13. Should revert when minting zero amount", async function () {
      await expect(
        cct.connect(issuer).mint(SETTLEMENT_ID_1, companyA.address, 0)
      ).to.be.revertedWith("Amount must be greater than zero");
    });

    it("Edge Case: Should revert when minting with invalid (empty) settlement ID", async function () {
      await expect(
        cct.connect(issuer).mint(ZERO_BYTES32, companyA.address, 50)
      ).to.be.revertedWith("Invalid settlement ID");
    });
  });

  describe("Standard ERC-20 Transfers", function () {
    beforeEach(async function () {
      await cct.connect(issuer).mint(SETTLEMENT_ID_1, companyA.address, 100);
    });

    it("14. Should support standard transfer between company wallets", async function () {
      await cct.connect(companyA).transfer(companyB.address, 30);
      expect(await cct.balanceOf(companyA.address)).to.equal(70);
      expect(await cct.balanceOf(companyB.address)).to.equal(30);
    });

    it("15. Should support approve for third-party allowance", async function () {
      await cct.connect(companyA).approve(companyB.address, 40);
      expect(await cct.allowance(companyA.address, companyB.address)).to.equal(40);
    });

    it("16. Should support transferFrom using allowance", async function () {
      await cct.connect(companyA).approve(companyB.address, 40);
      await cct.connect(companyB).transferFrom(companyA.address, companyB.address, 25);

      expect(await cct.balanceOf(companyA.address)).to.equal(75);
      expect(await cct.balanceOf(companyB.address)).to.equal(25);
      expect(await cct.allowance(companyA.address, companyB.address)).to.equal(15);
    });

    it("17. Should accurately report balanceOf", async function () {
      expect(await cct.balanceOf(companyA.address)).to.equal(100);
      expect(await cct.balanceOf(companyB.address)).to.equal(0);
    });
  });

  describe("Retirement (Burn)", function () {
    beforeEach(async function () {
      await cct.connect(issuer).mint(SETTLEMENT_ID_1, companyA.address, 80);
    });

    it("18. Should allow caller to retire their own credits", async function () {
      await expect(cct.connect(companyA).retire(30)).to.not.be.reverted;
      expect(await cct.balanceOf(companyA.address)).to.equal(50);
    });

    it("19. Should permanently reduce totalSupply upon retirement", async function () {
      expect(await cct.totalSupply()).to.equal(80);
      await cct.connect(companyA).retire(30);
      expect(await cct.totalSupply()).to.equal(50);
    });

    it("20. Should emit CreditsRetired event with account and amount", async function () {
      await expect(cct.connect(companyA).retire(25))
        .to.emit(cct, "CreditsRetired")
        .withArgs(companyA.address, 25);
    });

    it("21. Should revert if caller has insufficient balance to retire", async function () {
      await expect(cct.connect(companyA).retire(81)).to.be.revertedWith(
        "Insufficient balance to retire"
      );
    });

    it("Edge Case: Should revert when retiring zero amount", async function () {
      await expect(cct.connect(companyA).retire(0)).to.be.revertedWith(
        "Amount must be greater than zero"
      );
    });

    it("Edge Case: Unauthorized account with 0 balance cannot retire", async function () {
      await expect(cct.connect(unauthorizedUser).retire(1)).to.be.revertedWith(
        "Insufficient balance to retire"
      );
    });
  });
});

