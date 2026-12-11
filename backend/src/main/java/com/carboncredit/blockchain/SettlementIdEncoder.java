package com.carboncredit.blockchain;

import com.carboncredit.entity.MonthlySettlement;
import org.springframework.stereotype.Component;
import org.web3j.crypto.Hash;
import org.web3j.utils.Numeric;

import java.nio.charset.StandardCharsets;

/**
 * Deterministic encoder converting backend MonthlySettlement database records
 * to on-chain bytes32 settlementId values.
 *
 * Encoding Specification:
 * - Prefix: "settlement:"
 * - Input text: "settlement:" + settlement.getId()
 * - Hash function: Keccak-256 (Web3j Hash.sha3)
 * - Output: exactly 32 bytes (bytes32 in Solidity)
 *
 * Guarantees:
 * - Deterministic: the exact same settlement database record always yields the identical bytes32 hash.
 * - 1-to-1 mapping: unique settlement records map to unique 32-byte hashes.
 * - Idempotency: supports on-chain duplicate detection (CarbonCreditToken.processedSettlements).
 * - Crash-proof: identical hash produced on retry or backend restart.
 */
@Component
public class SettlementIdEncoder {

    private static final String SETTLEMENT_PREFIX = "settlement:";

    /**
     * Computes the deterministic 32-byte settlement ID from a settlement database primary key.
     *
     * @param settlementId Database ID of the MonthlySettlement (must not be null or non-positive)
     * @return 32-byte array suitable for Solidity bytes32
     */
    public byte[] encode(Long settlementId) {
        if (settlementId == null || settlementId <= 0) {
            throw new IllegalArgumentException("Settlement ID must be a valid positive non-null ID, received: " + settlementId);
        }
        String payload = SETTLEMENT_PREFIX + settlementId;
        return Hash.sha3(payload.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Computes the deterministic 32-byte settlement ID from a MonthlySettlement entity.
     *
     * @param settlement MonthlySettlement entity with persisted ID
     * @return 32-byte array suitable for Solidity bytes32
     */
    public byte[] encode(MonthlySettlement settlement) {
        if (settlement == null || settlement.getId() == null) {
            throw new IllegalArgumentException("MonthlySettlement and its ID must not be null");
        }
        return encode(settlement.getId());
    }

    /**
     * Returns the 0x-prefixed 64-character hexadecimal representation of the 32-byte settlement hash.
     *
     * @param settlementId Database ID of the MonthlySettlement
     * @return 0x-prefixed hex string of length 66
     */
    public String encodeToHex(Long settlementId) {
        return Numeric.toHexString(encode(settlementId));
    }

    /**
     * Converts a 32-byte array to a 0x-prefixed hex string.
     *
     * @param bytes32 32-byte array
     * @return 0x-prefixed hex string
     */
    public String toHexString(byte[] bytes32) {
        return Numeric.toHexString(bytes32);
    }
}
