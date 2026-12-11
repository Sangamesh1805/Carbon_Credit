package com.carboncredit.blockchain;

import com.carboncredit.config.BlockchainProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * Health and diagnostics service for verifying blockchain network connectivity,
 * smart contract configuration, and platform issuer permissions.
 *
 * Runs verification on startup and exposes safe diagnostic metadata.
 * NEVER exposes the platform private key.
 */
@Service
@Order(1)
public class BlockchainHealthService implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(BlockchainHealthService.class);

    private final BlockchainProperties properties;
    private final BlockchainConnectionService connectionService;
    private final PlatformIssuerWalletService issuerWalletService;
    private final CarbonCreditTokenClient cctClient;

    public BlockchainHealthService(BlockchainProperties properties,
                                 BlockchainConnectionService connectionService,
                                 PlatformIssuerWalletService issuerWalletService,
                                 CarbonCreditTokenClient cctClient) {
        this.properties = properties;
        this.connectionService = connectionService;
        this.issuerWalletService = issuerWalletService;
        this.cctClient = cctClient;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.isConfigured()) {
            logger.info("Blockchain integration is unconfigured (set BLOCKCHAIN_RPC_URL, CCT_CONTRACT_ADDRESS, and PLATFORM_PRIVATE_KEY to enable).");
            return;
        }

        logger.info("==========================================================");
        logger.info("Verifying Blockchain Integration Status...");
        logger.info("==========================================================");
        logger.info("RPC URL:                      {}", properties.getRpcUrl());
        logger.info("Configured Chain ID:          {}", properties.getChainId());
        logger.info("CCT Contract Address:         {}", properties.getCctContractAddress());
        logger.info("Marketplace Contract Address: {}", properties.getMarketplaceContractAddress());

        if (issuerWalletService.isConfigured()) {
            logger.info("Issuer Public Address:        {}", issuerWalletService.getIssuerAddress());
        }

        boolean connected = connectionService.isNodeConnected();
        logger.info("RPC Node Connected:           {}", connected);

        if (connected) {
            try {
                long actualChainId = connectionService.getChainId();
                logger.info("Node Actual Chain ID:         {}", actualChainId);
                if (actualChainId != properties.getChainId()) {
                    logger.warn("MISMATCH: Configured chain ID ({}) differs from node chain ID ({})!",
                            properties.getChainId(), actualChainId);
                }

                long blockNumber = connectionService.getLatestBlockNumber();
                logger.info("Current Block Number:         {}", blockNumber);

                if (issuerWalletService.isConfigured()) {
                    boolean hasMinter = cctClient.issuerHasMinterRole();
                    logger.info("Issuer Has MINTER_ROLE:       {}", hasMinter);
                    if (!hasMinter) {
                        logger.error("CONFIGURATION WARNING: Issuer wallet ({}) does NOT possess MINTER_ROLE on CCT contract ({}). Minting will fail!",
                                issuerWalletService.getIssuerAddress(), properties.getCctContractAddress());
                    }
                }
            } catch (Exception e) {
                logger.warn("Could not complete full blockchain startup health check: {}", e.getMessage());
            }
        } else {
            logger.warn("Blockchain node is currently unreachable at {}. Blockchain operations will fail until node is available.",
                    properties.getRpcUrl());
        }
        logger.info("==========================================================");
    }

    /**
     * Returns a map of safe diagnostic status information (suitable for health checks / safe internal inspect).
     * NEVER contains private keys.
     */
    public Map<String, Object> getSafeStatus() {
        Map<String, Object> status = new HashMap<>();
        status.put("configured", properties.isConfigured());
        status.put("rpcUrl", properties.getRpcUrl());
        status.put("configuredChainId", properties.getChainId());
        status.put("cctContractAddress", properties.getCctContractAddress());
        status.put("marketplaceContractAddress", properties.getMarketplaceContractAddress());

        if (issuerWalletService.isConfigured()) {
            status.put("issuerAddress", issuerWalletService.getIssuerAddress());
        }

        boolean connected = connectionService.isNodeConnected();
        status.put("nodeConnected", connected);

        if (connected) {
            try {
                status.put("actualChainId", connectionService.getChainId());
                status.put("latestBlockNumber", connectionService.getLatestBlockNumber());
                if (issuerWalletService.isConfigured()) {
                    status.put("issuerHasMinterRole", cctClient.issuerHasMinterRole());
                }
            } catch (Exception e) {
                status.put("diagnosticsError", e.getMessage());
            }
        }
        return status;
    }
}
