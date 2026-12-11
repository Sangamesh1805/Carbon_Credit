package com.carboncredit.blockchain;

import com.carboncredit.config.BlockchainProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("BlockchainProperties Unit Tests")
class BlockchainPropertiesTest {

    @Test
    @DisplayName("Should have sensible defaults matching Hardhat Local")
    void shouldHaveHardhatLocalDefaults() {
        BlockchainProperties properties = new BlockchainProperties();
        assertEquals("http://127.0.0.1:8545", properties.getRpcUrl());
        assertEquals(31337L, properties.getChainId());
        assertEquals("0x0000000000000000000000000000000000000000", properties.getCctContractAddress());
        assertFalse(properties.isConfigured(), "Should not be configured by default when private key and CCT address are unassigned");
    }

    @Test
    @DisplayName("Should report isConfigured true only when required fields are present")
    void shouldReportConfiguredCorrectly() {
        BlockchainProperties properties = new BlockchainProperties();
        properties.setRpcUrl("http://127.0.0.1:8545");
        properties.setCctContractAddress("0x5FbDB2315678afecb367f032d93F642f64180aa3");
        properties.setPlatformPrivateKey("0xac0974bec39a17e36ba4a6b4d238ff944bacb478cbed5efcae784d7bf4f2ff80");

        assertTrue(properties.isConfigured());
        assertDoesNotThrow(properties::validateForOperation);
    }

    @Test
    @DisplayName("Should throw IllegalStateException on validateForOperation when unconfigured")
    void shouldThrowWhenUnconfigured() {
        BlockchainProperties properties = new BlockchainProperties();
        assertThrows(IllegalStateException.class, properties::validateForOperation);
    }

    @Test
    @DisplayName("toString() must NEVER print the raw platform private key")
    void toStringMustNeverExposePrivateKey() {
        String sensitiveKey = "0xac0974bec39a17e36ba4a6b4d238ff944bacb478cbed5efcae784d7bf4f2ff80";
        BlockchainProperties properties = new BlockchainProperties();
        properties.setPlatformPrivateKey(sensitiveKey);

        String str = properties.toString();
        assertFalse(str.contains(sensitiveKey), "toString() must not contain the raw private key!");
        assertTrue(str.contains("[PROTECTED]"));
    }
}
