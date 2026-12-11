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
import org.web3j.abi.datatypes.generated.Uint256;
import org.web3j.crypto.Keys;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.DefaultBlockParameterName;
import org.web3j.protocol.core.methods.request.Transaction;
import org.web3j.protocol.core.methods.response.EthCall;
import org.web3j.protocol.core.methods.response.Log;
import org.web3j.protocol.core.methods.response.TransactionReceipt;
import org.web3j.utils.Numeric;

import java.io.IOException;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * High-level Web3j client for interacting with the deployed CarbonMarketplace smart contract.
 *
 * Implements:
 * - Read operations: getListing, totalListings
 * - Event log decoding: ListingCreated, ListingPurchased, ListingCancelled, ListingExpired
 */
@Component
public class CarbonMarketplaceClient {

    private static final Logger logger = LoggerFactory.getLogger(CarbonMarketplaceClient.class);

    public static final Event LISTING_CREATED_EVENT = new Event(
            "ListingCreated",
            Arrays.asList(
                    new TypeReference<Uint256>(true) {},
                    new TypeReference<Address>(true) {},
                    new TypeReference<Uint256>(false) {},
                    new TypeReference<Uint256>(false) {},
                    new TypeReference<Uint256>(false) {}
            )
    );

    public static final Event LISTING_PURCHASED_EVENT = new Event(
            "ListingPurchased",
            Arrays.asList(
                    new TypeReference<Uint256>(true) {},
                    new TypeReference<Address>(true) {},
                    new TypeReference<Address>(true) {},
                    new TypeReference<Uint256>(false) {},
                    new TypeReference<Uint256>(false) {}
            )
    );

    public static final Event LISTING_CANCELLED_EVENT = new Event(
            "ListingCancelled",
            Arrays.asList(
                    new TypeReference<Uint256>(true) {},
                    new TypeReference<Address>(true) {},
                    new TypeReference<Uint256>(false) {}
            )
    );

    public static final Event LISTING_EXPIRED_EVENT = new Event(
            "ListingExpired",
            Arrays.asList(
                    new TypeReference<Uint256>(true) {},
                    new TypeReference<Address>(true) {},
                    new TypeReference<Uint256>(false) {}
            )
    );

    private final BlockchainConnectionService connectionService;
    private final BlockchainProperties blockchainProperties;

    public CarbonMarketplaceClient(BlockchainConnectionService connectionService,
                                   BlockchainProperties blockchainProperties) {
        this.connectionService = connectionService;
        this.blockchainProperties = blockchainProperties;
    }

    public String getContractAddress() {
        return blockchainProperties.getMarketplaceContractAddress();
    }

    /**
     * Reads listing details from CarbonMarketplace.sol getListing(uint256).
     */
    public Optional<OnChainListing> getListing(BigInteger listingId) throws IOException {
        Function function = new Function(
                "getListing",
                Collections.singletonList(new Uint256(listingId)),
                Arrays.asList(
                        new TypeReference<Uint256>() {}, // listingId
                        new TypeReference<Address>() {}, // seller
                        new TypeReference<Uint256>() {}, // quantity
                        new TypeReference<Uint256>() {}, // remainingQuantity
                        new TypeReference<Uint256>() {}, // pricePerCredit
                        new TypeReference<Uint256>() {}, // expiration
                        new TypeReference<Bool>() {}     // active
                )
        );

        List<Type> results = executeCall(function);
        if (results == null || results.size() < 7) {
            return Optional.empty();
        }

        OnChainListing listing = new OnChainListing();
        listing.listingId = ((Uint256) results.get(0)).getValue();
        listing.seller = Keys.toChecksumAddress(((Address) results.get(1)).getValue());
        listing.quantity = ((Uint256) results.get(2)).getValue();
        listing.remainingQuantity = ((Uint256) results.get(3)).getValue();
        listing.pricePerCredit = ((Uint256) results.get(4)).getValue();
        listing.expiration = ((Uint256) results.get(5)).getValue();
        listing.active = ((Bool) results.get(6)).getValue();

        return Optional.of(listing);
    }

    /**
     * Reads total listings created so far.
     */
    public BigInteger totalListings() throws IOException {
        Function function = new Function(
                "totalListings",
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
     * Decodes ListingCreated events from a transaction receipt.
     */
    public List<ListingCreatedEventResponse> getListingCreatedEvents(TransactionReceipt receipt) {
        List<ListingCreatedEventResponse> responses = new ArrayList<>();
        String eventSignature = EventEncoder.encode(LISTING_CREATED_EVENT);

        for (Log log : receipt.getLogs()) {
            List<String> topics = log.getTopics();
            if (topics != null && !topics.isEmpty() && eventSignature.equals(topics.get(0))) {
                ListingCreatedEventResponse event = new ListingCreatedEventResponse();
                if (topics.size() > 1) {
                    event.listingId = Numeric.toBigInt(topics.get(1));
                }
                if (topics.size() > 2) {
                    event.seller = decodeAddressFromTopic(topics.get(2));
                }
                List<Type> nonIndexed = FunctionReturnDecoder.decode(
                        log.getData(), LISTING_CREATED_EVENT.getNonIndexedParameters());
                if (nonIndexed.size() >= 3) {
                    event.quantity = ((Uint256) nonIndexed.get(0)).getValue();
                    event.pricePerCredit = ((Uint256) nonIndexed.get(1)).getValue();
                    event.expiration = ((Uint256) nonIndexed.get(2)).getValue();
                }
                responses.add(event);
            }
        }
        return responses;
    }

    /**
     * Decodes ListingPurchased events from a transaction receipt.
     */
    public List<ListingPurchasedEventResponse> getListingPurchasedEvents(TransactionReceipt receipt) {
        List<ListingPurchasedEventResponse> responses = new ArrayList<>();
        String eventSignature = EventEncoder.encode(LISTING_PURCHASED_EVENT);

        for (Log log : receipt.getLogs()) {
            List<String> topics = log.getTopics();
            if (topics != null && !topics.isEmpty() && eventSignature.equals(topics.get(0))) {
                ListingPurchasedEventResponse event = new ListingPurchasedEventResponse();
                if (topics.size() > 1) {
                    event.listingId = Numeric.toBigInt(topics.get(1));
                }
                if (topics.size() > 2) {
                    event.buyer = decodeAddressFromTopic(topics.get(2));
                }
                if (topics.size() > 3) {
                    event.seller = decodeAddressFromTopic(topics.get(3));
                }
                List<Type> nonIndexed = FunctionReturnDecoder.decode(
                        log.getData(), LISTING_PURCHASED_EVENT.getNonIndexedParameters());
                if (nonIndexed.size() >= 2) {
                    event.quantity = ((Uint256) nonIndexed.get(0)).getValue();
                    event.totalPrice = ((Uint256) nonIndexed.get(1)).getValue();
                }
                responses.add(event);
            }
        }
        return responses;
    }

    /**
     * Decodes ListingCancelled events from a transaction receipt.
     */
    public List<ListingCancelledEventResponse> getListingCancelledEvents(TransactionReceipt receipt) {
        List<ListingCancelledEventResponse> responses = new ArrayList<>();
        String eventSignature = EventEncoder.encode(LISTING_CANCELLED_EVENT);

        for (Log log : receipt.getLogs()) {
            List<String> topics = log.getTopics();
            if (topics != null && !topics.isEmpty() && eventSignature.equals(topics.get(0))) {
                ListingCancelledEventResponse event = new ListingCancelledEventResponse();
                if (topics.size() > 1) {
                    event.listingId = Numeric.toBigInt(topics.get(1));
                }
                if (topics.size() > 2) {
                    event.seller = decodeAddressFromTopic(topics.get(2));
                }
                List<Type> nonIndexed = FunctionReturnDecoder.decode(
                        log.getData(), LISTING_CANCELLED_EVENT.getNonIndexedParameters());
                if (!nonIndexed.isEmpty()) {
                    event.returnedQuantity = ((Uint256) nonIndexed.get(0)).getValue();
                }
                responses.add(event);
            }
        }
        return responses;
    }

    /**
     * Decodes ListingExpired events from a transaction receipt.
     */
    public List<ListingExpiredEventResponse> getListingExpiredEvents(TransactionReceipt receipt) {
        List<ListingExpiredEventResponse> responses = new ArrayList<>();
        String eventSignature = EventEncoder.encode(LISTING_EXPIRED_EVENT);

        for (Log log : receipt.getLogs()) {
            List<String> topics = log.getTopics();
            if (topics != null && !topics.isEmpty() && eventSignature.equals(topics.get(0))) {
                ListingExpiredEventResponse event = new ListingExpiredEventResponse();
                if (topics.size() > 1) {
                    event.listingId = Numeric.toBigInt(topics.get(1));
                }
                if (topics.size() > 2) {
                    event.seller = decodeAddressFromTopic(topics.get(2));
                }
                List<Type> nonIndexed = FunctionReturnDecoder.decode(
                        log.getData(), LISTING_EXPIRED_EVENT.getNonIndexedParameters());
                if (!nonIndexed.isEmpty()) {
                    event.returnedQuantity = ((Uint256) nonIndexed.get(0)).getValue();
                }
                responses.add(event);
            }
        }
        return responses;
    }

    private String decodeAddressFromTopic(String topic) {
        try {
            return Keys.toChecksumAddress(new Address(topic).getValue());
        } catch (Exception e) {
            if (topic.length() >= 40) {
                return Keys.toChecksumAddress("0x" + topic.substring(topic.length() - 40));
            }
            return topic;
        }
    }

    private List<Type> executeCall(Function function) throws IOException {
        String encodedFunction = FunctionEncoder.encode(function);
        String fromAddress = "0x0000000000000000000000000000000000000000";

        EthCall response = connectionService.getWeb3j().ethCall(
                Transaction.createEthCallTransaction(fromAddress, getContractAddress(), encodedFunction),
                DefaultBlockParameterName.LATEST
        ).send();

        if (response.hasError()) {
            throw new IOException("Contract call failed: " + response.getError().getMessage());
        }
        return FunctionReturnDecoder.decode(response.getValue(), function.getOutputParameters());
    }

    // ---- Data Transfer Structs ----

    public static class OnChainListing {
        public BigInteger listingId;
        public String seller;
        public BigInteger quantity;
        public BigInteger remainingQuantity;
        public BigInteger pricePerCredit;
        public BigInteger expiration;
        public boolean active;
    }

    public static class ListingCreatedEventResponse {
        public BigInteger listingId;
        public String seller;
        public BigInteger quantity;
        public BigInteger pricePerCredit;
        public BigInteger expiration;
    }

    public static class ListingPurchasedEventResponse {
        public BigInteger listingId;
        public String buyer;
        public String seller;
        public BigInteger quantity;
        public BigInteger totalPrice;
    }

    public static class ListingCancelledEventResponse {
        public BigInteger listingId;
        public String seller;
        public BigInteger returnedQuantity;
    }

    public static class ListingExpiredEventResponse {
        public BigInteger listingId;
        public String seller;
        public BigInteger returnedQuantity;
    }
}
