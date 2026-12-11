package com.carboncredit.blockchain;

import com.carboncredit.config.BlockchainProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.web3j.crypto.Credentials;

/**
 * Backend-controlled platform issuer wallet service.
 *
 * Responsibilities:
 * - Securely instantiates Web3j Credentials from PLATFORM_PRIVATE_KEY in BlockchainProperties
 * - Derives and exposes the issuer's public Ethereum address
 * - Provides credentials internally for signing mint transactions
 *
 * Security guarantees:
 * - Private key is NEVER logged (only the derived public address is logged)
 * - Private key is NEVER persisted in MySQL
 * - Private key is NEVER exposed via REST or public API
 */
@Service
public class PlatformIssuerWalletService {

    private static final Logger logger = LoggerFactory.getLogger(PlatformIssuerWalletService.class);

    private final BlockchainProperties blockchainProperties;
    private final Credentials credentials;
    private final String issuerAddress;

    @org.springframework.beans.factory.annotation.Autowired
    public PlatformIssuerWalletService(BlockchainProperties blockchainProperties) {
        this.blockchainProperties = blockchainProperties;
        String rawKey = blockchainProperties.getPlatformPrivateKey();

        if (rawKey != null && !rawKey.trim().isEmpty()) {
            try {
                this.credentials = Credentials.create(rawKey.trim());
                this.issuerAddress = credentials.getAddress();
                logger.info("Platform issuer wallet initialized with public address: {}", issuerAddress);
            } catch (Exception e) {
                logger.error("Failed to initialize platform issuer credentials from configured key: {}", e.getMessage());
                throw new IllegalStateException("Invalid PLATFORM_PRIVATE_KEY configured", e);
            }
        } else {
            this.credentials = null;
            this.issuerAddress = null;
            logger.info("Platform issuer wallet is not configured (private key is empty). Blockchain minting will be disabled.");
        }
    }

    /**
     * Package-private constructor for unit testing with specific Credentials.
     */
    PlatformIssuerWalletService(BlockchainProperties blockchainProperties, Credentials credentials) {
        this.blockchainProperties = blockchainProperties;
        this.credentials = credentials;
        this.issuerAddress = credentials != null ? credentials.getAddress() : null;
    }

    /**
     * Checks whether the issuer wallet is configured with valid signing credentials.
     */
    public boolean isConfigured() {
        return credentials != null && issuerAddress != null;
    }

    /**
     * Returns the derived public Ethereum address of the platform issuer wallet.
     */
    public String getIssuerAddress() {
        if (!isConfigured()) {
            throw new IllegalStateException("Platform issuer wallet is not configured with a valid private key");
        }
        return issuerAddress;
    }

    /**
     * Returns the Web3j Credentials object for signing on-chain transactions.
     * Internal backend use only.
     */
    public Credentials getCredentials() {
        if (!isConfigured()) {
            throw new IllegalStateException("Platform issuer wallet is not configured with a valid private key");
        }
        return credentials;
    }
}
