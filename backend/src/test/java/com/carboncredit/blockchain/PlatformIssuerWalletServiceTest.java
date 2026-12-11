package com.carboncredit.blockchain;

import com.carboncredit.config.BlockchainProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("PlatformIssuerWalletService Unit Tests")
class PlatformIssuerWalletServiceTest {

    private static final String HARDHAT_ACCOUNT_0_PRIVATE_KEY =
            "0xac0974bec39a17e36ba4a6b4d238ff944bacb478cbed5efcae784d7bf4f2ff80";
    private static final String HARDHAT_ACCOUNT_0_EXPECTED_ADDRESS =
            "0xf39fd6e51aad88f6f4ce6ab8827279cfffb92266";

    @Test
    @DisplayName("Should derive correct public address from platform private key")
    void shouldDeriveCorrectPublicAddress() {
        BlockchainProperties properties = new BlockchainProperties();
        properties.setPlatformPrivateKey(HARDHAT_ACCOUNT_0_PRIVATE_KEY);

        PlatformIssuerWalletService service = new PlatformIssuerWalletService(properties);

        assertTrue(service.isConfigured());
        assertNotNull(service.getIssuerAddress());
        assertTrue(HARDHAT_ACCOUNT_0_EXPECTED_ADDRESS.equalsIgnoreCase(service.getIssuerAddress()));
        assertNotNull(service.getCredentials());
    }

    @Test
    @DisplayName("Should handle unconfigured state gracefully when private key is empty")
    void shouldHandleUnconfiguredState() {
        BlockchainProperties properties = new BlockchainProperties();
        properties.setPlatformPrivateKey("");

        PlatformIssuerWalletService service = new PlatformIssuerWalletService(properties);

        assertFalse(service.isConfigured());
        assertThrows(IllegalStateException.class, service::getIssuerAddress);
        assertThrows(IllegalStateException.class, service::getCredentials);
    }

    @Test
    @DisplayName("Should reject malformed private keys with IllegalStateException")
    void shouldRejectMalformedPrivateKey() {
        BlockchainProperties properties = new BlockchainProperties();
        properties.setPlatformPrivateKey("not-a-valid-hex-key");

        assertThrows(IllegalStateException.class, () -> new PlatformIssuerWalletService(properties));
    }
}
