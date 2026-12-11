// SPDX-License-Identifier: MIT
pragma solidity ^0.8.24;

import "@openzeppelin/contracts/token/ERC20/ERC20.sol";
import "@openzeppelin/contracts/access/AccessControl.sol";

/**
 * @title CarbonCreditToken (CCT)
 * @notice ERC-20 token representing verified carbon credits (1 CCT = 1 tonne CO₂).
 * @dev Locked business rules:
 *      - decimals = 0 (whole credits only, no fractional tokens)
 *      - Role-based issuance restricted to MINTER_ROLE
 *      - On-chain settlement deduplication via processedSettlements
 *      - Voluntary permanent retirement (burn) by credit holders
 */
contract CarbonCreditToken is ERC20, AccessControl {
    bytes32 public constant MINTER_ROLE = keccak256("MINTER_ROLE");

    /// @notice Tracks processed settlement IDs to prevent duplicate credit issuance
    mapping(bytes32 => bool) public processedSettlements;

    /// @notice Emitted when credits are minted for a verified settlement period
    event CreditsMinted(bytes32 indexed settlementId, address indexed recipient, uint256 amount);

    /// @notice Emitted when a holder permanently retires (burns) carbon credits
    event CreditsRetired(address indexed account, uint256 amount);

    /**
     * @notice Initializes the Carbon Credit Token contract and assigns DEFAULT_ADMIN_ROLE to deployer.
     */
    constructor() ERC20("Carbon Credit Token", "CCT") {
        _grantRole(DEFAULT_ADMIN_ROLE, msg.sender);
    }

    /**
     * @notice Returns 0 decimals so 1 token equals exactly 1 carbon credit (1 tonne CO₂).
     */
    function decimals() public view virtual override returns (uint8) {
        return 0;
    }

    /**
     * @notice Mints carbon credits to an account upon successful settlement verification.
     * @dev Only accounts with MINTER_ROLE can call this function.
     * @param settlementId Unique deterministic identifier for the settlement (e.g., keccak256 hash)
     * @param to Recipient wallet address (cannot be zero address)
     * @param amount Number of whole credits to mint (must be greater than zero)
     */
    function mint(bytes32 settlementId, address to, uint256 amount) external onlyRole(MINTER_ROLE) {
        require(to != address(0), "Cannot mint to zero address");
        require(amount > 0, "Amount must be greater than zero");
        require(settlementId != bytes32(0), "Invalid settlement ID");
        require(!processedSettlements[settlementId], "Settlement already processed");

        processedSettlements[settlementId] = true;
        _mint(to, amount);

        emit CreditsMinted(settlementId, to, amount);
    }

    /**
     * @notice Retires (permanently burns) the caller's carbon credits for emissions offsetting.
     * @dev Decreases the caller's balance and reduces total supply.
     * @param amount Number of credits to retire (must be greater than zero)
     */
    function retire(uint256 amount) external {
        require(amount > 0, "Amount must be greater than zero");
        require(balanceOf(msg.sender) >= amount, "Insufficient balance to retire");

        _burn(msg.sender, amount);

        emit CreditsRetired(msg.sender, amount);
    }
}

