package com.carboncredit.dto;

/**
 * Response DTO returned after a confirmed marketplace purchase.
 */
public class MarketplacePurchaseResponse {

    private Long listingId;
    private Long blockchainListingId;
    private Long quantityPurchased;
    private Long remainingQuantity;
    private String totalPriceWei;
    private Long buyerCompanyId;
    private Long sellerCompanyId;
    private Long buyerCreditTxId;
    private Long sellerCreditTxId;
    private Long buyerNewBalance;
    private String txHash;

    public MarketplacePurchaseResponse() {}

    public MarketplacePurchaseResponse(Long listingId, Long blockchainListingId, Long quantityPurchased,
                                       Long remainingQuantity, String totalPriceWei, Long buyerCompanyId,
                                       Long sellerCompanyId, Long buyerCreditTxId, Long sellerCreditTxId,
                                       Long buyerNewBalance, String txHash) {
        this.listingId = listingId;
        this.blockchainListingId = blockchainListingId;
        this.quantityPurchased = quantityPurchased;
        this.remainingQuantity = remainingQuantity;
        this.totalPriceWei = totalPriceWei;
        this.buyerCompanyId = buyerCompanyId;
        this.sellerCompanyId = sellerCompanyId;
        this.buyerCreditTxId = buyerCreditTxId;
        this.sellerCreditTxId = sellerCreditTxId;
        this.buyerNewBalance = buyerNewBalance;
        this.txHash = txHash;
    }

    public Long getListingId() { return listingId; }
    public void setListingId(Long listingId) { this.listingId = listingId; }

    public Long getBlockchainListingId() { return blockchainListingId; }
    public void setBlockchainListingId(Long blockchainListingId) { this.blockchainListingId = blockchainListingId; }

    public Long getQuantityPurchased() { return quantityPurchased; }
    public void setQuantityPurchased(Long quantityPurchased) { this.quantityPurchased = quantityPurchased; }

    public Long getRemainingQuantity() { return remainingQuantity; }
    public void setRemainingQuantity(Long remainingQuantity) { this.remainingQuantity = remainingQuantity; }

    public String getTotalPriceWei() { return totalPriceWei; }
    public void setTotalPriceWei(String totalPriceWei) { this.totalPriceWei = totalPriceWei; }

    public Long getBuyerCompanyId() { return buyerCompanyId; }
    public void setBuyerCompanyId(Long buyerCompanyId) { this.buyerCompanyId = buyerCompanyId; }

    public Long getSellerCompanyId() { return sellerCompanyId; }
    public void setSellerCompanyId(Long sellerCompanyId) { this.sellerCompanyId = sellerCompanyId; }

    public Long getBuyerCreditTxId() { return buyerCreditTxId; }
    public void setBuyerCreditTxId(Long buyerCreditTxId) { this.buyerCreditTxId = buyerCreditTxId; }

    public Long getSellerCreditTxId() { return sellerCreditTxId; }
    public void setSellerCreditTxId(Long sellerCreditTxId) { this.sellerCreditTxId = sellerCreditTxId; }

    public Long getBuyerNewBalance() { return buyerNewBalance; }
    public void setBuyerNewBalance(Long buyerNewBalance) { this.buyerNewBalance = buyerNewBalance; }

    public String getTxHash() { return txHash; }
    public void setTxHash(String txHash) { this.txHash = txHash; }
}
