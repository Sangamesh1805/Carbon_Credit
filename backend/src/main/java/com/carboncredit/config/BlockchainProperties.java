package com.carboncredit.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration properties for blockchain integration via Web3j.
 *
 * Supports:
 * - RPC connection to Hardhat Local (default: http://127.0.0.1:8545, chainId: 31337) or Sepolia
 * - Deployed smart contract addresses (CarbonCreditToken, CarbonMarketplace)
 * - Platform issuer private key (loaded exclusively from environment/secret configuration)
 * - Transaction polling and recovery intervals
 *
 * Security rules:
 * - Private keys are never logged (masked in toString())
 * - Private keys are never persisted in the database
 * - Private keys are never exposed in REST responses
 */
@Configuration
@ConfigurationProperties(prefix = "app.blockchain")
public class BlockchainProperties {

    private static final String ZERO_ADDRESS = "0x0000000000000000000000000000000000000000";

    private String rpcUrl = "http://127.0.0.1:8545";
    private long chainId = 31337L;
    private String cctContractAddress = ZERO_ADDRESS;
    private String marketplaceContractAddress = ZERO_ADDRESS;
    private String platformPrivateKey = "";
    private long recoveryIntervalMs = 60000L;
    private int pollTimeoutSeconds = 10;

    /**
     * Determines whether blockchain functionality is configured with valid credentials
     * and deployed contract addresses. When false, blockchain calls are gracefully bypassed
     * to allow offline/hermetic test execution.
     */
    public boolean isConfigured() {
        return platformPrivateKey != null && !platformPrivateKey.trim().isEmpty()
                && cctContractAddress != null && !cctContractAddress.trim().isEmpty()
                && !ZERO_ADDRESS.equalsIgnoreCase(cctContractAddress)
                && rpcUrl != null && !rpcUrl.trim().isEmpty();
    }

    /**
     * Validates that all required blockchain configuration is present.
     * Throws IllegalStateException if configuration is missing when blockchain operations are invoked.
     */
    public void validateForOperation() {
        if (!isConfigured()) {
            throw new IllegalStateException(
                    "Blockchain operation requested but blockchain configuration is incomplete. " +
                    "Verify BLOCKCHAIN_RPC_URL, CCT_CONTRACT_ADDRESS, and PLATFORM_PRIVATE_KEY are properly configured."
            );
        }
    }

    public String getRpcUrl() {
        return rpcUrl;
    }

    public void setRpcUrl(String rpcUrl) {
        this.rpcUrl = rpcUrl;
    }

    public long getChainId() {
        return chainId;
    }

    public void setChainId(long chainId) {
        this.chainId = chainId;
    }

    public String getCctContractAddress() {
        return cctContractAddress;
    }

    public void setCctContractAddress(String cctContractAddress) {
        this.cctContractAddress = cctContractAddress;
    }

    public String getMarketplaceContractAddress() {
        return marketplaceContractAddress;
    }

    public void setMarketplaceContractAddress(String marketplaceContractAddress) {
        this.marketplaceContractAddress = marketplaceContractAddress;
    }

    public String getPlatformPrivateKey() {
        return platformPrivateKey;
    }

    public void setPlatformPrivateKey(String platformPrivateKey) {
        this.platformPrivateKey = platformPrivateKey;
    }

    public long getRecoveryIntervalMs() {
        return recoveryIntervalMs;
    }

    public void setRecoveryIntervalMs(long recoveryIntervalMs) {
        this.recoveryIntervalMs = recoveryIntervalMs;
    }

    public int getPollTimeoutSeconds() {
        return pollTimeoutSeconds;
    }

    public void setPollTimeoutSeconds(int pollTimeoutSeconds) {
        this.pollTimeoutSeconds = pollTimeoutSeconds;
    }

    @Override
    public String toString() {
        return "BlockchainProperties{" +
                "rpcUrl='" + rpcUrl + '\'' +
                ", chainId=" + chainId +
                ", cctContractAddress='" + cctContractAddress + '\'' +
                ", marketplaceContractAddress='" + marketplaceContractAddress + '\'' +
                ", platformPrivateKey='[PROTECTED]'" +
                ", recoveryIntervalMs=" + recoveryIntervalMs +
                ", pollTimeoutSeconds=" + pollTimeoutSeconds +
                ", configured=" + isConfigured() +
                '}';
    }
}
