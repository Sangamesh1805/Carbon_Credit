// SPDX-License-Identifier: MIT
pragma solidity ^0.8.24;

import "../CarbonMarketplace.sol";
import "@openzeppelin/contracts/token/ERC20/IERC20.sol";

/**
 * @title ReentrancyAttackMock
 * @notice Mock seller contract that attempts to re-enter CarbonMarketplace during native payment receipt.
 */
contract ReentrancyAttackMock {
    CarbonMarketplace public marketplace;
    IERC20 public token;
    uint256 public targetListingId;
    bool public attackAttempted;
    bool public attackSucceeded;

    constructor(address _marketplace, address _token) {
        marketplace = CarbonMarketplace(_marketplace);
        token = IERC20(_token);
    }

    function createAttackListing(uint256 quantity, uint256 price, uint256 expiration) external returns (uint256) {
        token.approve(address(marketplace), quantity);
        targetListingId = marketplace.createListing(quantity, price, expiration);
        return targetListingId;
    }

    receive() external payable {
        if (!attackAttempted) {
            attackAttempted = true;
            // Attempt to re-enter marketplace buy or cancelListing while receiving ETH
            try marketplace.cancelListing(targetListingId) {
                attackSucceeded = true;
            } catch {
                attackSucceeded = false;
            }
        }
    }
}
