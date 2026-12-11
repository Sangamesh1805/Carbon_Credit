package com.carboncredit.blockchain;

import com.carboncredit.entity.MonthlySettlement;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.web3j.utils.Numeric;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("SettlementIdEncoder Unit Tests")
class SettlementIdEncoderTest {

    private SettlementIdEncoder encoder;

    @BeforeEach
    void setUp() {
        encoder = new SettlementIdEncoder();
    }

    @Test
    @DisplayName("Should encode settlement ID to exactly 32 bytes")
    void shouldEncodeTo32Bytes() {
        byte[] encoded = encoder.encode(123L);
        assertNotNull(encoded);
        assertEquals(32, encoded.length);
    }

    @Test
    @DisplayName("Should produce identical deterministic hash for the same settlement ID")
    void shouldProduceDeterministicHash() {
        byte[] hash1 = encoder.encode(42L);
        byte[] hash2 = encoder.encode(42L);

        assertArrayEquals(hash1, hash2);
        assertEquals(encoder.toHexString(hash1), encoder.toHexString(hash2));
    }

    @Test
    @DisplayName("Should produce different hashes for different settlement IDs")
    void shouldProduceDifferentHashesForDifferentIds() {
        byte[] hash1 = encoder.encode(1L);
        byte[] hash2 = encoder.encode(2L);

        assertFalse(java.util.Arrays.equals(hash1, hash2));
        assertNotEquals(encoder.toHexString(hash1), encoder.toHexString(hash2));
    }

    @Test
    @DisplayName("Should encode from MonthlySettlement entity")
    void shouldEncodeFromEntity() {
        MonthlySettlement settlement = new MonthlySettlement();
        settlement.setId(99L);

        byte[] entityHash = encoder.encode(settlement);
        byte[] directHash = encoder.encode(99L);

        assertArrayEquals(directHash, entityHash);
    }

    @Test
    @DisplayName("Should generate 0x-prefixed 66-character hex string")
    void shouldGenerateProperHexFormat() {
        String hex = encoder.encodeToHex(555L);
        assertNotNull(hex);
        assertTrue(hex.startsWith("0x"));
        assertEquals(66, hex.length()); // "0x" + 64 hex chars
    }

    @Test
    @DisplayName("Should reject null or non-positive settlement IDs")
    void shouldRejectInvalidSettlementIds() {
        assertThrows(IllegalArgumentException.class, () -> encoder.encode((Long) null));
        assertThrows(IllegalArgumentException.class, () -> encoder.encode(0L));
        assertThrows(IllegalArgumentException.class, () -> encoder.encode(-5L));
        assertThrows(IllegalArgumentException.class, () -> encoder.encode((MonthlySettlement) null));
        assertThrows(IllegalArgumentException.class, () -> encoder.encode(new MonthlySettlement()));
    }
}
