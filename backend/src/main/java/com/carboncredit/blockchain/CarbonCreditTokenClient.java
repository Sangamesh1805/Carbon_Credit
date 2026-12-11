package com.carboncredit.blockchain;

import com.carboncredit.config.BlockchainProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.web3j.abi.EventEncoder;
import org.web3j.abi.FunctionEncoder;
import org.web3j.abi.FunctionReturnDecoder;
import org.web3j.abi.TypeReference;
import org.web3j.abi.datatypes.Address;
import org.web3j.abi.datatypes.Bool;
import org.web3j.abi.datatypes.Event;
import org.web3j.abi.datatypes.Function;
import org.web3j.abi.datatypes.Type;
import org.web3j.abi.datatypes.generated.Bytes32;
import org.web3j.abi.datatypes.generated.Uint256;
import org.web3j.abi.datatypes.generated.Uint8;
import org.web3j.crypto.Hash;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.DefaultBlockParameterName;
import org.web3j.protocol.core.methods.request.Transaction;
import org.web3j.protocol.core.methods.response.EthCall;
import org.web3j.protocol.core.methods.response.EthGasPrice;
import org.web3j.protocol.core.methods.response.EthSendTransaction;
import org.web3j.protocol.core.methods.response.Log;
import org.web3j.protocol.core.methods.response.TransactionReceipt;
import org.web3j.tx.RawTransactionManager;
import org.web3j.tx.TransactionManager;
import org.web3j.utils.Numeric;

import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * High-level Web3j client for interacting with the deployed CarbonCreditToken (CCT) smart contract.
 *
 * Implements:
 * - Read operations: balanceOf, decimals, totalSupply, processedSettlements, MINTER_ROLE, hasRole
 * - Write operations: mint(bytes32 settlementId, address to, uint256 amount)
 * - Event log decoding: CreditsMinted, CreditsRetired
 */
@Component
public class CarbonCreditTokenClient {

    private static final Logger logger = LoggerFactory.getLogger(CarbonCreditTokenClient.class);

    private static final BigInteger DEFAULT_GAS_LIMIT = BigInteger.valueOf(300_000L);
    private static final BigInteger FALLBACK_GAS_PRICE = BigInteger.valueOf(20_000_000_000L); // 20 Gwei

    public static final byte[] MINTER_ROLE_BYTES = Hash.sha3("MINTER_ROLE".getBytes(StandardCharsets.UTF_8));
    public static final String MINTER_ROLE_HEX = Numeric.toHexString(MINTER_ROLE_BYTES);

    public static final Event CREDITS_MINTED_EVENT = new Event(
            "CreditsMinted",
            Arrays.asList(
                    new TypeReference<Bytes32>(true) {},
                    new TypeReference<Address>(true) {},
                    new TypeReference<Uint256>(false) {}
            )
    );

    public static final Event CREDITS_RETIRED_EVENT = new Event(
            "CreditsRetired",
            Arrays.asList(
                    new TypeReference<Address>(true) {},
                    new TypeReference<Uint256>(false) {}
            )
    );

    public static final Event TRANSFER_EVENT = new Event(
            "Transfer",
            Arrays.asList(
                    new TypeReference<Address>(true) {},
                    new TypeReference<Address>(true) {},
                    new TypeReference<Uint256>(false) {}
            )
    );

    private final BlockchainConnectionService connectionService;
    private final PlatformIssuerWalletService issuerWalletService;
    private final BlockchainProperties blockchainProperties;

    public CarbonCreditTokenClient(BlockchainConnectionService connectionService,
                                  PlatformIssuerWalletService issuerWalletService,
                                  BlockchainProperties blockchainProperties) {
        this.connectionService = connectionService;
        this.issuerWalletService = issuerWalletService;
        this.blockchainProperties = blockchainProperties;
    }

    public String getContractAddress() {
        return blockchainProperties.getCctContractAddress();
    }

    /**
     * Reads balanceOf(address) for a given account address.
     *
     * @param account Wallet address
     * @return Token balance as BigInteger (whole CCT credits)
     */
    public BigInteger balanceOf(String account) throws IOException {
        Function function = new Function(
                "balanceOf",
                Collections.singletonList(new Address(account)),
                Collections.singletonList(new TypeReference<Uint256>() {})
        );
        List<Type> response = executeCall(function);
        if (response.isEmpty()) {
            return BigInteger.ZERO;
        }
        return ((Uint256) response.get(0)).getValue();
    }

    /**
     * Reads decimals() from the token contract (should return 0).
     */
    public int decimals() throws IOException {
        Function function = new Function(
                "decimals",
                Collections.emptyList(),
                Collections.singletonList(new TypeReference<Uint8>() {})
        );
        List<Type> response = executeCall(function);
        if (response.isEmpty()) {
            return 0;
        }
        return ((Uint8) response.get(0)).getValue().intValue();
    }

    /**
     * Reads totalSupply() from the token contract.
     */
    public BigInteger totalSupply() throws IOException {
        Function function = new Function(
                "totalSupply",
                Collections.emptyList(),
                Collections.singletonList(new TypeReference<Uint256>() {})
        );
        List<Type> response = executeCall(function);
        if (response.isEmpty()) {
            return BigInteger.ZERO;
        }
        return ((Uint256) response.get(0)).getValue();
    }

    /**
     * Reads MINTER_ROLE() bytes32 constant from the contract.
     */
    public byte[] getMinterRole() throws IOException {
        Function function = new Function(
                "MINTER_ROLE",
                Collections.emptyList(),
                Collections.singletonList(new TypeReference<Bytes32>() {})
        );
        List<Type> response = executeCall(function);
        if (response.isEmpty()) {
            return MINTER_ROLE_BYTES;
        }
        return ((Bytes32) response.get(0)).getValue();
    }

    /**
     * Verifies whether an account holds a given AccessControl role.
     */
    public boolean hasRole(byte[] role, String account) throws IOException {
        Function function = new Function(
                "hasRole",
                Arrays.asList(new Bytes32(role), new Address(account)),
                Collections.singletonList(new TypeReference<Bool>() {})
        );
        List<Type> response = executeCall(function);
        if (response.isEmpty()) {
            return false;
        }
        return ((Bool) response.get(0)).getValue();
    }

    /**
     * Checks whether the configured platform issuer has MINTER_ROLE.
     */
    public boolean issuerHasMinterRole() throws IOException {
        if (!issuerWalletService.isConfigured()) {
            return false;
        }
        return hasRole(MINTER_ROLE_BYTES, issuerWalletService.getIssuerAddress());
    }

    /**
     * Queries processedSettlements(bytes32 settlementId) mapping on-chain.
     *
     * @param settlementId 32-byte settlement ID
     * @return true if the settlement was already minted on-chain, false otherwise
     */
    public boolean isSettlementProcessed(byte[] settlementId) throws IOException {
        Function function = new Function(
                "processedSettlements",
                Collections.singletonList(new Bytes32(settlementId)),
                Collections.singletonList(new TypeReference<Bool>() {})
        );
        List<Type> response = executeCall(function);
        if (response.isEmpty()) {
            return false;
        }
        return ((Bool) response.get(0)).getValue();
    }

    /**
     * Submits a mint(bytes32 settlementId, address to, uint256 amount) transaction.
     * Returns the transaction hash immediately upon mempool acceptance.
     *
     * @param settlementId 32-byte deterministic settlement hash
     * @param toAddress Recipient company wallet address
     * @param amount Whole credits to mint
     * @return Transaction hash string
     */
    public String sendMintTransaction(byte[] settlementId, String toAddress, BigInteger amount) throws IOException {
        blockchainProperties.validateForOperation();

        if (!issuerWalletService.isConfigured()) {
            throw new IllegalStateException("Platform issuer wallet is not configured to sign transactions");
        }

        Web3j web3j = connectionService.getWeb3j();
        long chainId = blockchainProperties.getChainId();

        TransactionManager txManager = new RawTransactionManager(
                web3j,
                issuerWalletService.getCredentials(),
                chainId
        );

        Function function = new Function(
                "mint",
                Arrays.asList(new Bytes32(settlementId), new Address(toAddress), new Uint256(amount)),
                Collections.emptyList()
        );
        String encodedFunction = FunctionEncoder.encode(function);

        BigInteger gasPrice = resolveGasPrice(web3j);
        String contractAddress = getContractAddress();

        logger.info("Submitting CCT mint transaction: settlementId={}, to={}, amount={}, contract={}",
                Numeric.toHexString(settlementId), toAddress, amount, contractAddress);

        EthSendTransaction response = txManager.sendTransaction(
                gasPrice,
                DEFAULT_GAS_LIMIT,
                contractAddress,
                encodedFunction,
                BigInteger.ZERO
        );

        if (response.hasError()) {
            String errorMsg = response.getError().getMessage();
            logger.error("Failed to submit CCT mint transaction: code={}, message={}",
                    response.getError().getCode(), errorMsg);
            throw new IOException("Blockchain mint submission rejected: " + errorMsg);
        }

        String txHash = response.getTransactionHash();
        logger.info("CCT mint transaction submitted successfully: txHash={}", txHash);
        return txHash;
    }

    /**
     * Decodes CreditsMinted events from a transaction receipt.
     */
    public List<CreditsMintedEventResponse> getCreditsMintedEvents(TransactionReceipt receipt) {
        List<CreditsMintedEventResponse> responses = new ArrayList<>();
        String eventSignature = EventEncoder.encode(CREDITS_MINTED_EVENT);

        for (Log log : receipt.getLogs()) {
            List<String> topics = log.getTopics();
            if (topics != null && !topics.isEmpty() && eventSignature.equals(topics.get(0))) {
                CreditsMintedEventResponse event = new CreditsMintedEventResponse();
                if (topics.size() > 1) {
                    event.settlementId = Numeric.hexStringToByteArray(topics.get(1));
                }
                if (topics.size() > 2) {
                    event.recipient = new Address(topics.get(2)).getValue();
                }
                List<Type> nonIndexedValues = FunctionReturnDecoder.decode(
                        log.getData(), CREDITS_MINTED_EVENT.getNonIndexedParameters());
                if (!nonIndexedValues.isEmpty()) {
                    event.amount = ((Uint256) nonIndexedValues.get(0)).getValue();
                }
                responses.add(event);
            }
        }
        return responses;
    }

    /**
     * Decodes CreditsRetired events from a transaction receipt.
     */
    public List<CreditsRetiredEventResponse> getCreditsRetiredEvents(TransactionReceipt receipt) {
        List<CreditsRetiredEventResponse> responses = new ArrayList<>();
        String eventSignature = EventEncoder.encode(CREDITS_RETIRED_EVENT);

        for (Log log : receipt.getLogs()) {
            List<String> topics = log.getTopics();
            if (topics != null && !topics.isEmpty() && eventSignature.equals(topics.get(0))) {
                CreditsRetiredEventResponse event = new CreditsRetiredEventResponse();
                if (topics.size() > 1) {
                    event.account = new Address(topics.get(1)).getValue();
                }
                List<Type> nonIndexedValues = FunctionReturnDecoder.decode(
                        log.getData(), CREDITS_RETIRED_EVENT.getNonIndexedParameters());
                if (!nonIndexedValues.isEmpty()) {
                    event.amount = ((Uint256) nonIndexedValues.get(0)).getValue();
                }
                responses.add(event);
            }
        }
        return responses;
    }

    /**
     * Decodes ERC-20 Transfer events from a transaction receipt.
     */
    public List<TransferEventResponse> getTransferEvents(TransactionReceipt receipt) {
        List<TransferEventResponse> responses = new ArrayList<>();
        String eventSignature = EventEncoder.encode(TRANSFER_EVENT);

        for (Log log : receipt.getLogs()) {
            List<String> topics = log.getTopics();
            if (topics != null && !topics.isEmpty() && eventSignature.equals(topics.get(0))) {
                TransferEventResponse event = new TransferEventResponse();
                if (topics.size() > 1) {
                    event.from = new Address(topics.get(1)).getValue();
                }
                if (topics.size() > 2) {
                    event.to = new Address(topics.get(2)).getValue();
                }
                List<Type> nonIndexedValues = FunctionReturnDecoder.decode(
                        log.getData(), TRANSFER_EVENT.getNonIndexedParameters());
                if (!nonIndexedValues.isEmpty()) {
                    event.value = ((Uint256) nonIndexedValues.get(0)).getValue();
                }
                responses.add(event);
            }
        }
        return responses;
    }

    private BigInteger resolveGasPrice(Web3j web3j) {
        try {
            EthGasPrice ethGasPrice = web3j.ethGasPrice().send();
            if (ethGasPrice != null && ethGasPrice.getGasPrice() != null && ethGasPrice.getGasPrice().compareTo(BigInteger.ZERO) > 0) {
                return ethGasPrice.getGasPrice();
            }
        } catch (Exception e) {
            logger.debug("Failed to query eth_gasPrice, falling back to default: {}", e.getMessage());
        }
        return FALLBACK_GAS_PRICE;
    }

    private List<Type> executeCall(Function function) throws IOException {
        String encodedFunction = FunctionEncoder.encode(function);
        String fromAddress = issuerWalletService.isConfigured()
                ? issuerWalletService.getIssuerAddress()
                : "0x0000000000000000000000000000000000000000";

        EthCall response = connectionService.getWeb3j().ethCall(
                Transaction.createEthCallTransaction(fromAddress, getContractAddress(), encodedFunction),
                DefaultBlockParameterName.LATEST
        ).send();

        if (response.hasError()) {
            throw new IOException("Contract call failed: " + response.getError().getMessage());
        }
        return FunctionReturnDecoder.decode(response.getValue(), function.getOutputParameters());
    }

    public static class CreditsMintedEventResponse {
        public byte[] settlementId;
        public String recipient;
        public BigInteger amount;
    }

    public static class CreditsRetiredEventResponse {
        public String account;
        public BigInteger amount;
    }

    public static class TransferEventResponse {
        public String from;
        public String to;
        public BigInteger value;
    }
}
