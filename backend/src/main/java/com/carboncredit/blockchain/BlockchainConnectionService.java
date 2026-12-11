package com.carboncredit.blockchain;

import com.carboncredit.config.BlockchainProperties;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.methods.response.EthBlockNumber;
import org.web3j.protocol.core.methods.response.EthChainId;
import org.web3j.protocol.core.methods.response.EthGetTransactionReceipt;
import org.web3j.protocol.core.methods.response.TransactionReceipt;
import org.web3j.protocol.http.HttpService;

import java.io.IOException;
import java.util.Optional;

/**
 * Service managing Web3j RPC connection to the blockchain node (Hardhat Local / Sepolia).
 *
 * Provides connection status, block number lookups, chain ID verification,
 * and transaction receipt retrieval.
 */
@Service
public class BlockchainConnectionService {

    private static final Logger logger = LoggerFactory.getLogger(BlockchainConnectionService.class);

    private final BlockchainProperties blockchainProperties;
    private final Web3j web3j;

    @org.springframework.beans.factory.annotation.Autowired
    public BlockchainConnectionService(BlockchainProperties blockchainProperties) {
        this.blockchainProperties = blockchainProperties;
        String rpcUrl = blockchainProperties.getRpcUrl();
        logger.info("Initializing Web3j connection with RPC URL: {}", rpcUrl);
        this.web3j = Web3j.build(new HttpService(rpcUrl));
    }

    /**
     * Package-private constructor for unit testing with mocked Web3j.
     */
    BlockchainConnectionService(BlockchainProperties blockchainProperties, Web3j web3j) {
        this.blockchainProperties = blockchainProperties;
        this.web3j = web3j;
    }

    public Web3j getWeb3j() {
        return web3j;
    }

    public BlockchainProperties getProperties() {
        return blockchainProperties;
    }

    /**
     * Retrieves the connected blockchain's Chain ID via eth_chainId.
     */
    public long getChainId() throws IOException {
        EthChainId response = web3j.ethChainId().send();
        if (response.hasError()) {
            throw new IOException("Failed to obtain chain ID: " + response.getError().getMessage());
        }
        return response.getChainId().longValue();
    }

    /**
     * Retrieves the latest block number from the blockchain via eth_blockNumber.
     */
    public long getLatestBlockNumber() throws IOException {
        EthBlockNumber response = web3j.ethBlockNumber().send();
        if (response.hasError()) {
            throw new IOException("Failed to obtain latest block number: " + response.getError().getMessage());
        }
        return response.getBlockNumber().longValue();
    }

    /**
     * Retrieves the transaction receipt for a given transaction hash via eth_getTransactionReceipt.
     * Returns Optional.empty() if the transaction has not yet been mined.
     */
    public Optional<TransactionReceipt> getTransactionReceipt(String txHash) throws IOException {
        if (txHash == null || txHash.trim().isEmpty()) {
            return Optional.empty();
        }
        EthGetTransactionReceipt response = web3j.ethGetTransactionReceipt(txHash).send();
        if (response.hasError()) {
            throw new IOException("Error retrieving receipt for tx " + txHash + ": " + response.getError().getMessage());
        }
        return response.getTransactionReceipt();
    }

    /**
     * Checks if the RPC node is accessible by querying net_version.
     */
    public boolean isNodeConnected() {
        try {
            var netVersion = web3j.netVersion().send();
            return netVersion != null && !netVersion.hasError();
        } catch (Exception e) {
            logger.debug("Blockchain node connection check failed: {}", e.getMessage());
            return false;
        }
    }

    @PreDestroy
    public void shutdown() {
        if (web3j != null) {
            logger.info("Shutting down Web3j service connection");
            try {
                web3j.shutdown();
            } catch (Exception e) {
                logger.warn("Error during Web3j shutdown: {}", e.getMessage());
            }
        }
    }
}
