// SPDX-License-Identifier: MIT
pragma solidity ^0.8.24;

import "@openzeppelin/contracts/token/ERC20/IERC20.sol";
import "@openzeppelin/contracts/token/ERC20/utils/SafeERC20.sol";
import "@openzeppelin/contracts/utils/ReentrancyGuard.sol";

/**
 * @title CarbonMarketplace
 * @notice Decentralized marketplace for trading Carbon Credit Tokens (CCT).
 * @dev Locked business rules:
 *      - CCT held in on-chain contract escrow during active listing
 *      - Atomic settlements in native test currency (ETH / Sepolia ETH)
 *      - Partial purchases supported for whole credits
 *      - Zero platform fee (0% fee — 100% of payment goes to seller)
 *      - Listings can be cancelled by seller or expired after deadline, returning escrowed CCT
 *      - Reentrancy protection via OpenZeppelin ReentrancyGuard
 */
contract CarbonMarketplace is ReentrancyGuard {
    using SafeERC20 for IERC20;

    /// @notice Address of the Carbon Credit Token contract
    IERC20 public immutable token;

    /// @notice Auto-incrementing identifier for listings
    uint256 public nextListingId = 1;

    struct Listing {
        uint256 listingId;
        address seller;
        uint256 quantity;
        uint256 remainingQuantity;
        uint256 pricePerCredit;
        uint256 expiration;
        bool active;
    }

    /// @notice Mapping from listingId to Listing details
    mapping(uint256 => Listing) public listings;

    /// @notice Emitted when a seller creates a listing and deposits CCT into escrow
    event ListingCreated(
        uint256 indexed listingId,
        address indexed seller,
        uint256 quantity,
        uint256 pricePerCredit,
        uint256 expiration
    );

    /// @notice Emitted when a buyer purchases carbon credits from a listing
    event ListingPurchased(
        uint256 indexed listingId,
        address indexed buyer,
        address indexed seller,
        uint256 quantity,
        uint256 totalPrice
    );

    /// @notice Emitted when a seller cancels their active listing and reclaims escrowed CCT
    event ListingCancelled(
        uint256 indexed listingId,
        address indexed seller,
        uint256 returnedQuantity
    );

    /// @notice Emitted when an expired listing is closed and remaining escrowed CCT is returned to seller
    event ListingExpired(
        uint256 indexed listingId,
        address indexed seller,
        uint256 returnedQuantity
    );

    /**
     * @notice Initializes the marketplace with the address of the CCT contract.
     * @param tokenAddress Address of the ERC-20 CarbonCreditToken
     */
    constructor(address tokenAddress) {
        require(tokenAddress != address(0), "Invalid token address");
        token = IERC20(tokenAddress);
    }

    /**
     * @notice Creates a new listing and deposits CCT tokens into marketplace escrow.
     * @param quantity Number of carbon credits to list (must be > 0)
     * @param pricePerCredit Price in wei per credit (must be > 0)
     * @param expiration Unix timestamp after which listing cannot be purchased
     * @return listingId The unique ID of the created listing
     */
    function createListing(
        uint256 quantity,
        uint256 pricePerCredit,
        uint256 expiration
    ) external nonReentrant returns (uint256) {
        require(quantity > 0, "Quantity must be greater than zero");
        require(pricePerCredit > 0, "Price must be greater than zero");
        require(expiration > block.timestamp, "Expiration must be in the future");

        uint256 listingId = nextListingId++;

        listings[listingId] = Listing({
            listingId: listingId,
            seller: msg.sender,
            quantity: quantity,
            remainingQuantity: quantity,
            pricePerCredit: pricePerCredit,
            expiration: expiration,
            active: true
        });

        // Pull CCT tokens from seller into marketplace escrow
        token.safeTransferFrom(msg.sender, address(this), quantity);

        emit ListingCreated(listingId, msg.sender, quantity, pricePerCredit, expiration);

        return listingId;
    }

    /**
     * @notice Purchases a specified quantity of carbon credits from an active listing.
     * @param listingId Identifier of the listing to purchase from
     * @param quantity Number of credits to purchase (whole credits only)
     */
    function buy(uint256 listingId, uint256 quantity) external payable nonReentrant {
        Listing storage listing = listings[listingId];

        require(listing.listingId != 0 && listingId < nextListingId, "Listing does not exist");
        require(listing.active, "Listing is not active");
        require(block.timestamp < listing.expiration, "Listing has expired");
        require(quantity > 0, "Quantity must be greater than zero");
        require(quantity <= listing.remainingQuantity, "Insufficient quantity available");

        uint256 totalPrice = quantity * listing.pricePerCredit;
        require(msg.value == totalPrice, "Incorrect payment amount");

        // Checks-Effects
        listing.remainingQuantity -= quantity;
        if (listing.remainingQuantity == 0) {
            listing.active = false;
        }

        address seller = listing.seller;

        // Interactions: Transfer CCT from escrow to buyer
        token.safeTransfer(msg.sender, quantity);

        // Interactions: Transfer 100% of payment directly to seller (0% platform fee)
        (bool success, ) = payable(seller).call{value: msg.value}("");
        require(success, "Payment transfer to seller failed");

        emit ListingPurchased(listingId, msg.sender, seller, quantity, totalPrice);
    }

    /**
     * @notice Cancels an active listing and returns all remaining escrowed CCT to the seller.
     * @dev Only the seller can cancel their listing.
     * @param listingId Identifier of the listing to cancel
     */
    function cancelListing(uint256 listingId) external nonReentrant {
        Listing storage listing = listings[listingId];

        require(listing.listingId != 0 && listingId < nextListingId, "Listing does not exist");
        require(listing.active, "Listing is not active");
        require(msg.sender == listing.seller, "Only seller can cancel listing");

        uint256 refundQuantity = listing.remainingQuantity;

        // Checks-Effects
        listing.active = false;
        listing.remainingQuantity = 0;

        // Interactions: Return escrowed CCT to seller
        if (refundQuantity > 0) {
            token.safeTransfer(listing.seller, refundQuantity);
        }

        emit ListingCancelled(listingId, listing.seller, refundQuantity);
    }

    /**
     * @notice Closes an expired listing and returns remaining escrowed CCT to the seller.
     * @dev Anyone can trigger expiration once the deadline has passed.
     * @param listingId Identifier of the listing to expire
     */
    function expireListing(uint256 listingId) external nonReentrant {
        Listing storage listing = listings[listingId];

        require(listing.listingId != 0 && listingId < nextListingId, "Listing does not exist");
        require(listing.active, "Listing is not active");
        require(block.timestamp >= listing.expiration, "Listing has not expired yet");

        uint256 refundQuantity = listing.remainingQuantity;

        // Checks-Effects
        listing.active = false;
        listing.remainingQuantity = 0;

        // Interactions: Return escrowed CCT to seller
        if (refundQuantity > 0) {
            token.safeTransfer(listing.seller, refundQuantity);
        }

        emit ListingExpired(listingId, listing.seller, refundQuantity);
    }

    /**
     * @notice Retrieves full listing details by ID.
     * @param listingId Identifier of the listing
     */
    function getListing(uint256 listingId) external view returns (Listing memory) {
        require(listingId != 0 && listingId < nextListingId, "Listing does not exist");
        return listings[listingId];
    }

    /**
     * @notice Returns total number of listings created so far.
     */
    function totalListings() external view returns (uint256) {
        return nextListingId - 1;
    }
}

