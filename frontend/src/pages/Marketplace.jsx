import React, { useState, useEffect, useCallback } from "react";
import { BrowserProvider, Contract, parseEther, formatEther } from "ethers";
import { useWallet, CONNECTION_STATUS } from "../context/WalletContext";
import { getCompanyCredits } from "../api/creditApi";
import {
  browseMarketplace,
  getMyListings,
  createListing as apiCreateListing,
  confirmPurchase as apiConfirmPurchase,
  cancelListing as apiCancelListing,
  expireListing as apiExpireListing,
} from "../api/marketplaceApi";
import CarbonCreditTokenAbi from "../contracts/CarbonCreditTokenAbi.json";
import CarbonMarketplaceAbi from "../contracts/CarbonMarketplaceAbi.json";

const STEP_STATUS = {
  IDLE: "IDLE",
  AWAITING_WALLET: "AWAITING_WALLET",
  PENDING: "PENDING",
  CONFIRMED: "CONFIRMED",
  FAILED: "FAILED",
};

export default function Marketplace() {
  const {
    connectedAddress,
    currentChainId,
    targetChainId,
    connectionStatus,
    verifiedWalletAddress,
    isWalletVerified,
    formatAddress,
    switchNetwork,
  } = useWallet();

  const cctAddress =
    import.meta.env.VITE_CCT_CONTRACT_ADDRESS ||
    "0x5FbDB2315678afecb367f032d93F642f64180aa3";
  const marketplaceAddress =
    import.meta.env.VITE_MARKETPLACE_CONTRACT_ADDRESS ||
    "0xe7f1725E7734CE288F8367e1Bb143E90bb3F0512";

  // Active view tab: 'browse' | 'my-listings'
  const [activeTab, setActiveTab] = useState("browse");

  // Listings data
  const [browseListings, setBrowseListings] = useState([]);
  const [browsePage, setBrowsePage] = useState(0);
  const [browseTotalPages, setBrowseTotalPages] = useState(0);
  const [browseTotalElements, setBrowseTotalElements] = useState(0);
  const [isLoadingBrowse, setIsLoadingBrowse] = useState(false);

  const [myListings, setMyListings] = useState([]);
  const [myPage, setMyPage] = useState(0);
  const [myTotalPages, setMyTotalPages] = useState(0);
  const [myTotalElements, setMyTotalElements] = useState(0);
  const [myStatusFilter, setMyStatusFilter] = useState("ALL");
  const [isLoadingMy, setIsLoadingMy] = useState(false);

  // Company credit stats
  const [creditsData, setCreditsData] = useState(null);

  // Modals & form state
  const [showCreateModal, setShowCreateModal] = useState(false);
  const [createQty, setCreateQty] = useState("");
  const [createPriceEth, setCreatePriceEth] = useState("");
  const [createDurationDays, setCreateDurationDays] = useState("7");

  // Two-step listing state
  const [approvalStatus, setApprovalStatus] = useState(STEP_STATUS.IDLE);
  const [approvalTxHash, setApprovalTxHash] = useState(null);
  const [listingStatus, setListingStatus] = useState(STEP_STATUS.IDLE);
  const [listingTxHash, setListingTxHash] = useState(null);
  const [createError, setCreateError] = useState(null);
  const [createSuccess, setCreateSuccess] = useState(null);

  // Buy modal state
  const [selectedListingForBuy, setSelectedListingForBuy] = useState(null);
  const [buyQty, setBuyQty] = useState("1");
  const [buyStatus, setBuyStatus] = useState(STEP_STATUS.IDLE);
  const [buyTxHash, setBuyTxHash] = useState(null);
  const [buyError, setBuyError] = useState(null);
  const [buySuccess, setBuySuccess] = useState(null);

  // Cancel / Expire action state
  const [actionTxHash, setActionTxHash] = useState(null);
  const [actionError, setActionError] = useState(null);
  const [actionSuccess, setActionSuccess] = useState(null);
  const [actionLoadingId, setActionLoadingId] = useState(null);

  // Load company credits
  const loadCredits = useCallback(async () => {
    try {
      const data = await getCompanyCredits();
      setCreditsData(data);
    } catch (err) {
      console.warn("Failed to load company credits:", err.message);
    }
  }, []);

  // Load peer marketplace listings
  const loadBrowseListings = useCallback(async (page = 0) => {
    setIsLoadingBrowse(true);
    try {
      const data = await browseMarketplace(page, 12);
      setBrowseListings(data.content || []);
      setBrowseTotalPages(data.totalPages || 0);
      setBrowseTotalElements(data.totalElements || 0);
      setBrowsePage(data.number || 0);
    } catch (err) {
      console.warn("Failed to browse marketplace listings:", err.message);
    } finally {
      setIsLoadingBrowse(false);
    }
  }, []);

  // Load company's own listings
  const loadMyListings = useCallback(
    async (page = 0, status = myStatusFilter) => {
      setIsLoadingMy(true);
      try {
        const data = await getMyListings(page, 12, status);
        setMyListings(data.content || []);
        setMyTotalPages(data.totalPages || 0);
        setMyTotalElements(data.totalElements || 0);
        setMyPage(data.number || 0);
      } catch (err) {
        console.warn("Failed to load my listings:", err.message);
      } finally {
        setIsLoadingMy(false);
      }
    },
    [myStatusFilter],
  );

  useEffect(() => {
    loadCredits();
    if (activeTab === "browse") {
      loadBrowseListings(0);
    } else {
      loadMyListings(0, myStatusFilter);
    }
  }, [
    activeTab,
    myStatusFilter,
    loadCredits,
    loadBrowseListings,
    loadMyListings,
  ]);

  // Explorer link helper
  const getExplorerUrl = (txHash) => {
    if (!txHash) return null;
    if (targetChainId === 11155111) {
      return `https://sepolia.etherscan.io/tx/${txHash}`;
    }
    return null;
  };

  const validateWalletPreconditions = () => {
    if (!window.ethereum) {
      return "MetaMask is not installed. Please install MetaMask to interact with the marketplace.";
    }
    if (!isWalletVerified) {
      return "Your company does not have a verified canonical wallet. Please verify your wallet in the Wallet settings.";
    }
    if (connectionStatus === CONNECTION_STATUS.WRONG_NETWORK) {
      return `MetaMask is on an unsupported network (Chain ID: ${currentChainId}). Please switch to Chain ID: ${targetChainId}.`;
    }
    if (connectionStatus === CONNECTION_STATUS.ACCOUNT_MISMATCH) {
      return `Account mismatch: active account (${formatAddress(connectedAddress)}) does not match verified wallet (${formatAddress(verifiedWalletAddress)}).`;
    }
    return null;
  };

  // =========================================================================
  // TWO-STEP LISTING CREATION
  // =========================================================================

  const handleStep1Approve = async () => {
    setCreateError(null);
    setCreateSuccess(null);

    const walletErr = validateWalletPreconditions();
    if (walletErr) {
      setCreateError(walletErr);
      return;
    }

    const qtyNum = Number(createQty);
    if (!Number.isInteger(qtyNum) || qtyNum <= 0) {
      setCreateError(
        "Listing quantity must be a positive whole integer (1 CCT = 1 Tonne CO₂).",
      );
      return;
    }

    if (creditsData && qtyNum > creditsData.balance) {
      setCreateError(
        `Insufficient available balance. You have ${creditsData.balance} CCT spendable in your wallet.`,
      );
      return;
    }

    const priceNum = Number(createPriceEth);
    if (isNaN(priceNum) || priceNum <= 0) {
      setCreateError("Price per credit must be greater than 0 ETH.");
      return;
    }

    try {
      setApprovalStatus(STEP_STATUS.AWAITING_WALLET);
      const provider = new BrowserProvider(window.ethereum);
      const signer = await provider.getSigner();
      const cctContract = new Contract(
        cctAddress,
        CarbonCreditTokenAbi,
        signer,
      );

      // Call CCT.approve(marketplaceAddress, quantity)
      const tx = await cctContract.approve(marketplaceAddress, BigInt(qtyNum));
      setApprovalTxHash(tx.hash);
      setApprovalStatus(STEP_STATUS.PENDING);

      await tx.wait(1);
      const approvedAmount = await new Contract(
        cctAddress,
        CarbonCreditTokenAbi,
        provider,
      ).allowance(await signer.getAddress(), marketplaceAddress);
      if (approvedAmount < BigInt(qtyNum)) {
        throw new Error(
          `Approval confirmed, but marketplace allowance is only ${approvedAmount.toString()} CCT.`,
        );
      }
      setApprovalStatus(STEP_STATUS.CONFIRMED);
    } catch (err) {
      setApprovalStatus(STEP_STATUS.FAILED);
      if (err.code === 4001 || err.message?.includes("user rejected")) {
        setCreateError("Approval was cancelled in MetaMask.");
      } else {
        setCreateError(err.message || "Approval transaction failed.");
      }
    }
  };

  const handleStep2CreateListing = async () => {
    setCreateError(null);
    const walletErr = validateWalletPreconditions();
    if (walletErr) {
      setCreateError(walletErr);
      return;
    }

    const qtyNum = Number(createQty);
    const priceWei = parseEther(createPriceEth.trim());
    const days = Number(createDurationDays);
    const expirationSec = Math.floor(Date.now() / 1000) + days * 86400;

    try {
      setListingStatus(STEP_STATUS.AWAITING_WALLET);
      const provider = new BrowserProvider(window.ethereum);
      const signer = await provider.getSigner();
      const marketplaceContract = new Contract(
        marketplaceAddress,
        CarbonMarketplaceAbi,
        signer,
      );

      // Call marketplace.createListing(quantity, pricePerCredit, expiration)
      const tx = await marketplaceContract.createListing(
        BigInt(qtyNum),
        priceWei,
        BigInt(expirationSec),
      );
      setListingTxHash(tx.hash);
      setListingStatus(STEP_STATUS.PENDING);

      await tx.wait(1);

      // Confirm with backend to activate MarketplaceListing entity
      await apiCreateListing({
        txHash: tx.hash,
        quantity: qtyNum,
        pricePerCreditWei: priceWei.toString(),
        expiration: expirationSec,
      });

      setListingStatus(STEP_STATUS.CONFIRMED);
      setCreateSuccess(
        `Listing created and active! ${qtyNum} CCT escrowed in marketplace.`,
      );
      await loadCredits();
      if (activeTab === "my-listings") {
        loadMyListings(0);
      } else {
        loadBrowseListings(0);
      }
    } catch (err) {
      setListingStatus(STEP_STATUS.FAILED);
      if (err.code === 4001 || err.message?.includes("user rejected")) {
        setCreateError("Listing creation cancelled in MetaMask.");
      } else {
        const msg =
          err.response?.data?.message ||
          err.message ||
          "Failed to activate listing.";
        setCreateError(msg);
      }
    }
  };

  const resetCreateModal = () => {
    setShowCreateModal(false);
    setCreateQty("");
    setCreatePriceEth("");
    setCreateDurationDays("7");
    setApprovalStatus(STEP_STATUS.IDLE);
    setApprovalTxHash(null);
    setListingStatus(STEP_STATUS.IDLE);
    setListingTxHash(null);
    setCreateError(null);
    setCreateSuccess(null);
  };

  // =========================================================================
  // PURCHASE WORKFLOW (MetaMask buy)
  // =========================================================================

  const handleBuyCredits = async (e) => {
    e.preventDefault();
    setBuyError(null);
    setBuySuccess(null);

    const walletErr = validateWalletPreconditions();
    if (walletErr) {
      setBuyError(walletErr);
      return;
    }

    if (!selectedListingForBuy) return;

    const qtyNum = Number(buyQty);
    if (!Number.isInteger(qtyNum) || qtyNum <= 0) {
      setBuyError("Purchase quantity must be a positive whole integer.");
      return;
    }

    if (qtyNum > selectedListingForBuy.remainingQuantity) {
      setBuyError(
        `Cannot purchase ${qtyNum} CCT. Only ${selectedListingForBuy.remainingQuantity} CCT available.`,
      );
      return;
    }

    const pricePerCreditWei = BigInt(
      selectedListingForBuy.pricePerCreditWei || "0",
    );
    const totalWei = BigInt(qtyNum) * pricePerCreditWei;

    try {
      setBuyStatus(STEP_STATUS.AWAITING_WALLET);
      const provider = new BrowserProvider(window.ethereum);
      const signer = await provider.getSigner();

      // Check native currency balance
      const ethBalance = await provider.getBalance(connectedAddress);
      if (ethBalance < totalWei) {
        setBuyError(
          `Insufficient native test currency. You have ${formatEther(ethBalance)} ETH, but purchase requires ${formatEther(totalWei)} ETH.`,
        );
        setBuyStatus(STEP_STATUS.FAILED);
        return;
      }

      const marketplaceContract = new Contract(
        marketplaceAddress,
        CarbonMarketplaceAbi,
        signer,
      );

      // Call marketplace.buy(listingId, quantity) with exact msg.value
      const tx = await marketplaceContract.buy(
        BigInt(selectedListingForBuy.blockchainListingId),
        BigInt(qtyNum),
        { value: totalWei },
      );
      setBuyTxHash(tx.hash);
      setBuyStatus(STEP_STATUS.PENDING);

      await tx.wait(1);

      // Confirm with backend for accounting
      await apiConfirmPurchase({ txHash: tx.hash });

      setBuyStatus(STEP_STATUS.CONFIRMED);
      setBuySuccess(
        `Successfully purchased ${qtyNum} CCT for ${formatEther(totalWei)} ETH! 100% payment transferred to seller.`,
      );
      await loadCredits();
      loadBrowseListings(browsePage);
    } catch (err) {
      setBuyStatus(STEP_STATUS.FAILED);
      if (err.code === 4001 || err.message?.includes("user rejected")) {
        setBuyError("Purchase cancelled in MetaMask.");
      } else {
        const msg =
          err.response?.data?.message || err.message || "Purchase failed.";
        setBuyError(msg);
      }
    }
  };

  // =========================================================================
  // CANCEL LISTING WORKFLOW
  // =========================================================================

  const handleCancelListing = async (listing) => {
    setActionError(null);
    setActionSuccess(null);
    setActionLoadingId(listing.id);

    const walletErr = validateWalletPreconditions();
    if (walletErr) {
      setActionError(walletErr);
      setActionLoadingId(null);
      return;
    }

    try {
      const provider = new BrowserProvider(window.ethereum);
      const signer = await provider.getSigner();
      const marketplaceContract = new Contract(
        marketplaceAddress,
        CarbonMarketplaceAbi,
        signer,
      );

      // Call cancelListing(listingId)
      const tx = await marketplaceContract.cancelListing(
        BigInt(listing.blockchainListingId),
      );
      setActionTxHash(tx.hash);

      await tx.wait(1);

      // Confirm with backend
      await apiCancelListing(listing.id, { txHash: tx.hash });

      setActionSuccess(
        `Listing #${listing.blockchainListingId} cancelled. Escrowed CCT returned to your wallet!`,
      );
      await loadCredits();
      loadMyListings(myPage, myStatusFilter);
    } catch (err) {
      if (err.code === 4001 || err.message?.includes("user rejected")) {
        setActionError("Cancellation cancelled in MetaMask.");
      } else {
        const msg =
          err.response?.data?.message || err.message || "Cancellation failed.";
        setActionError(msg);
      }
    } finally {
      setActionLoadingId(null);
    }
  };

  // =========================================================================
  // EXPIRE LISTING WORKFLOW
  // =========================================================================

  const handleExpireListing = async (listing) => {
    setActionError(null);
    setActionSuccess(null);
    setActionLoadingId(listing.id);

    const walletErr = validateWalletPreconditions();
    if (walletErr) {
      setActionError(walletErr);
      setActionLoadingId(null);
      return;
    }

    try {
      const provider = new BrowserProvider(window.ethereum);
      const signer = await provider.getSigner();
      const marketplaceContract = new Contract(
        marketplaceAddress,
        CarbonMarketplaceAbi,
        signer,
      );

      // Call expireListing(listingId)
      const tx = await marketplaceContract.expireListing(
        BigInt(listing.blockchainListingId),
      );
      setActionTxHash(tx.hash);

      await tx.wait(1);

      // Confirm with backend
      await apiExpireListing(listing.id, { txHash: tx.hash });

      setActionSuccess(
        `Expired listing #${listing.blockchainListingId} processed. Remaining escrow returned to seller!`,
      );
      await loadCredits();
      loadMyListings(myPage, myStatusFilter);
    } catch (err) {
      if (err.code === 4001 || err.message?.includes("user rejected")) {
        setActionError("Expiration action cancelled in MetaMask.");
      } else {
        const msg =
          err.response?.data?.message ||
          err.message ||
          "Expiration processing failed.";
        setActionError(msg);
      }
    } finally {
      setActionLoadingId(null);
    }
  };

  return (
    <div className="p-6 max-w-7xl mx-auto space-y-8">
      {/* Header & Balance Banner */}
      <div className="flex flex-col md:flex-row md:items-center md:justify-between gap-4 border-b border-gray-200 pb-6">
        <div>
          <h1 className="text-3xl font-extrabold text-gray-900 tracking-tight">
            CCT Marketplace
          </h1>
          <p className="mt-1 text-sm text-gray-500">
            Decentralized on-chain CCT trading platform. Native test currency
            settlement with 0% platform fees.
          </p>
        </div>

        <div className="flex items-center space-x-3">
          <button
            onClick={() => setShowCreateModal(true)}
            className="px-5 py-2.5 bg-emerald-600 text-white text-sm font-semibold rounded-xl hover:bg-emerald-700 shadow-xs transition"
          >
            + Create Listing
          </button>
        </div>
      </div>

      {/* Global Notice on test currency */}
      <div className="p-3 bg-blue-50 border border-blue-200 rounded-xl text-xs text-blue-800 flex items-center justify-between">
        <span>
          ℹ️ <strong>Academic Prototype:</strong> Marketplace payments use
          blockchain test currency only (ETH / Sepolia ETH). No real-money
          payment processing is implemented. 0% platform fees.
        </span>
        <span className="font-mono text-blue-600 text-[11px]">
          Contract: {formatAddress(marketplaceAddress)}
        </span>
      </div>

      {/* Action feedback banners */}
      {actionSuccess && (
        <div className="p-4 bg-emerald-50 border border-emerald-200 rounded-xl text-sm text-emerald-800 flex items-center justify-between">
          <span>{actionSuccess}</span>
          {actionTxHash && getExplorerUrl(actionTxHash) && (
            <a
              href={getExplorerUrl(actionTxHash)}
              target="_blank"
              rel="noreferrer"
              className="text-xs font-semibold text-emerald-700 underline"
            >
              View on Explorer
            </a>
          )}
        </div>
      )}

      {actionError && (
        <div className="p-4 bg-red-50 border border-red-200 rounded-xl text-sm text-red-800 flex items-center justify-between">
          <span>{actionError}</span>
          <button
            onClick={() => setActionError(null)}
            className="text-xs font-bold text-red-600"
          >
            ✕
          </button>
        </div>
      )}

      {/* Account Invariant & Balance Overview */}
      <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
        <div className="bg-white p-5 rounded-2xl border border-gray-200 shadow-xs">
          <span className="text-xs font-semibold uppercase tracking-wider text-gray-400">
            Available in Wallet
          </span>
          <div className="mt-2 flex items-baseline space-x-2">
            <span className="text-3xl font-extrabold text-emerald-600">
              {creditsData?.balance ?? 0}
            </span>
            <span className="text-xs font-medium text-gray-500">CCT</span>
          </div>
          <p className="mt-1 text-[11px] text-gray-400">
            Spendable balance in verified wallet
          </p>
        </div>

        <div className="bg-white p-5 rounded-2xl border border-gray-200 shadow-xs">
          <span className="text-xs font-semibold uppercase tracking-wider text-gray-400">
            Escrowed in Market
          </span>
          <div className="mt-2 flex items-baseline space-x-2">
            <span className="text-3xl font-extrabold text-indigo-600">
              {creditsData?.escrowedBalance ?? 0}
            </span>
            <span className="text-xs font-medium text-gray-500">CCT</span>
          </div>
          <p className="mt-1 text-[11px] text-gray-400">
            Locked in active listings
          </p>
        </div>

        <div className="bg-white p-5 rounded-2xl border border-gray-200 shadow-xs">
          <span className="text-xs font-semibold uppercase tracking-wider text-gray-400">
            Total Purchased
          </span>
          <div className="mt-2 flex items-baseline space-x-2">
            <span className="text-3xl font-extrabold text-gray-900">
              {creditsData?.totalPurchased ?? 0}
            </span>
            <span className="text-xs font-medium text-gray-500">CCT</span>
          </div>
          <p className="mt-1 text-[11px] text-gray-400">
            Acquired from peer companies
          </p>
        </div>

        <div className="bg-white p-5 rounded-2xl border border-gray-200 shadow-xs">
          <span className="text-xs font-semibold uppercase tracking-wider text-gray-400">
            Total Sold
          </span>
          <div className="mt-2 flex items-baseline space-x-2">
            <span className="text-3xl font-extrabold text-gray-900">
              {creditsData?.totalSold ?? 0}
            </span>
            <span className="text-xs font-medium text-gray-500">CCT</span>
          </div>
          <p className="mt-1 text-[11px] text-gray-400">
            Sold through marketplace
          </p>
        </div>
      </div>

      {/* Network / Account Mismatch Warnings */}
      {connectionStatus === CONNECTION_STATUS.WRONG_NETWORK && (
        <div className="p-4 bg-amber-50 border border-amber-200 rounded-xl flex items-center justify-between">
          <div className="flex items-center space-x-3">
            <span className="text-amber-600 font-bold text-lg">⚠️</span>
            <span className="text-sm font-medium text-amber-900">
              Unsupported network (Chain ID: {currentChainId}). Switch to Chain
              ID: {targetChainId}.
            </span>
          </div>
          <button
            onClick={switchNetwork}
            className="px-3 py-1.5 bg-amber-600 text-white text-xs font-semibold rounded-lg hover:bg-amber-700 transition"
          >
            Switch Network
          </button>
        </div>
      )}

      {connectionStatus === CONNECTION_STATUS.ACCOUNT_MISMATCH && (
        <div className="p-4 bg-red-50 border border-red-200 rounded-xl flex items-center space-x-3">
          <span className="text-red-600 font-bold text-lg">⚠️</span>
          <span className="text-sm font-medium text-red-900">
            Account Mismatch: Active MetaMask account (
            {formatAddress(connectedAddress)}) does not match your company's
            canonical verified wallet ({formatAddress(verifiedWalletAddress)}).
            Marketplace actions are blocked.
          </span>
        </div>
      )}

      {/* Navigation Tabs */}
      <div className="border-b border-gray-200">
        <nav className="flex space-x-8">
          <button
            onClick={() => setActiveTab("browse")}
            className={`pb-4 px-1 border-b-2 font-semibold text-sm transition ${
              activeTab === "browse"
                ? "border-emerald-600 text-emerald-600"
                : "border-transparent text-gray-500 hover:text-gray-700 hover:border-gray-300"
            }`}
          >
            Browse Marketplace ({browseTotalElements})
          </button>
          <button
            onClick={() => setActiveTab("my-listings")}
            className={`pb-4 px-1 border-b-2 font-semibold text-sm transition ${
              activeTab === "my-listings"
                ? "border-emerald-600 text-emerald-600"
                : "border-transparent text-gray-500 hover:text-gray-700 hover:border-gray-300"
            }`}
          >
            My Listings ({myTotalElements})
          </button>
        </nav>
      </div>

      {/* ===================================================================== */}
      {/* TAB 1: BROWSE MARKETPLACE */}
      {/* ===================================================================== */}
      {activeTab === "browse" && (
        <div className="space-y-6">
          {isLoadingBrowse ? (
            <div className="py-16 text-center text-gray-400 font-medium text-sm">
              Loading active listings...
            </div>
          ) : browseListings.length === 0 ? (
            <div className="py-16 text-center bg-gray-50 border border-dashed border-gray-300 rounded-2xl">
              <span className="text-3xl">🌱</span>
              <h3 className="mt-3 text-base font-semibold text-gray-900">
                No active listings available
              </h3>
              <p className="mt-1 text-sm text-gray-500">
                There are currently no active CCT listings from peer companies.
              </p>
            </div>
          ) : (
            <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
              {browseListings.map((listing) => {
                const isExpired =
                  new Date(listing.expiration).getTime() <= Date.now();
                return (
                  <div
                    key={listing.id}
                    className="bg-white rounded-2xl border border-gray-200 shadow-xs hover:shadow-md transition p-6 flex flex-col justify-between"
                  >
                    <div>
                      <div className="flex items-center justify-between">
                        <span className="px-2.5 py-1 rounded-full text-xs font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200">
                          Listing #{listing.blockchainListingId}
                        </span>
                        <span className="text-xs text-gray-400">
                          {listing.status === "PARTIALLY_SOLD"
                            ? "Partially Sold"
                            : "Active"}
                        </span>
                      </div>

                      <div className="mt-4">
                        <h4 className="text-base font-bold text-gray-900">
                          {listing.companyName || "Seller Company"}
                        </h4>
                        <p className="text-xs text-gray-400 font-mono mt-0.5">
                          {formatAddress(listing.sellerWalletAddress)}
                        </p>
                      </div>

                      <div className="mt-5 grid grid-cols-2 gap-4 bg-gray-50 p-4 rounded-xl">
                        <div>
                          <span className="text-[11px] font-medium text-gray-500 uppercase tracking-wider">
                            Remaining
                          </span>
                          <div className="text-xl font-bold text-gray-900">
                            {listing.remainingQuantity}{" "}
                            <span className="text-xs text-gray-400 font-normal">
                              / {listing.quantity} CCT
                            </span>
                          </div>
                        </div>

                        <div>
                          <span className="text-[11px] font-medium text-gray-500 uppercase tracking-wider">
                            Price / CCT
                          </span>
                          <div className="text-xl font-bold text-emerald-600">
                            {listing.pricePerCredit
                              ? Number(listing.pricePerCredit).toFixed(4)
                              : "0"}{" "}
                            <span className="text-xs text-gray-400 font-normal">
                              ETH
                            </span>
                          </div>
                        </div>
                      </div>

                      <div className="mt-4 flex items-center justify-between text-xs text-gray-500">
                        <span>Expires:</span>
                        <span
                          className={
                            isExpired
                              ? "text-red-500 font-semibold"
                              : "text-gray-700"
                          }
                        >
                          {new Date(listing.expiration).toLocaleDateString()}{" "}
                          {new Date(listing.expiration).toLocaleTimeString([], {
                            hour: "2-digit",
                            minute: "2-digit",
                          })}
                        </span>
                      </div>
                    </div>

                    <div className="mt-6 pt-4 border-t border-gray-100">
                      <button
                        onClick={() => {
                          setSelectedListingForBuy(listing);
                          setBuyQty("1");
                          setBuyError(null);
                          setBuySuccess(null);
                          setBuyStatus(STEP_STATUS.IDLE);
                        }}
                        disabled={isExpired || listing.remainingQuantity <= 0}
                        className="w-full py-2.5 bg-emerald-600 text-white text-sm font-semibold rounded-xl hover:bg-emerald-700 disabled:opacity-50 disabled:cursor-not-allowed transition"
                      >
                        {isExpired ? "Listing Expired" : "Buy Credits"}
                      </button>
                    </div>
                  </div>
                );
              })}
            </div>
          )}

          {/* Pagination */}
          {browseTotalPages > 1 && (
            <div className="flex justify-center space-x-2 pt-4">
              <button
                onClick={() => loadBrowseListings(browsePage - 1)}
                disabled={browsePage === 0}
                className="px-4 py-2 border border-gray-300 rounded-lg text-xs font-semibold text-gray-700 hover:bg-gray-50 disabled:opacity-50"
              >
                Previous
              </button>
              <span className="px-4 py-2 text-xs font-medium text-gray-600">
                Page {browsePage + 1} of {browseTotalPages}
              </span>
              <button
                onClick={() => loadBrowseListings(browsePage + 1)}
                disabled={browsePage >= browseTotalPages - 1}
                className="px-4 py-2 border border-gray-300 rounded-lg text-xs font-semibold text-gray-700 hover:bg-gray-50 disabled:opacity-50"
              >
                Next
              </button>
            </div>
          )}
        </div>
      )}

      {/* ===================================================================== */}
      {/* TAB 2: MY LISTINGS */}
      {/* ===================================================================== */}
      {activeTab === "my-listings" && (
        <div className="space-y-6">
          {/* Status Filter Pills */}
          <div className="flex flex-wrap gap-2">
            {[
              "ALL",
              "ACTIVE",
              "PARTIALLY_SOLD",
              "SOLD_OUT",
              "CANCELLED",
              "EXPIRED",
            ].map((st) => (
              <button
                key={st}
                onClick={() => setMyStatusFilter(st)}
                className={`px-3 py-1.5 rounded-lg text-xs font-semibold transition ${
                  myStatusFilter === st
                    ? "bg-emerald-600 text-white"
                    : "bg-gray-100 text-gray-600 hover:bg-gray-200"
                }`}
              >
                {st.replace("_", " ")}
              </button>
            ))}
          </div>

          {isLoadingMy ? (
            <div className="py-16 text-center text-gray-400 font-medium text-sm">
              Loading your listings...
            </div>
          ) : myListings.length === 0 ? (
            <div className="py-16 text-center bg-gray-50 border border-dashed border-gray-300 rounded-2xl">
              <span className="text-3xl">📋</span>
              <h3 className="mt-3 text-base font-semibold text-gray-900">
                No listings found
              </h3>
              <p className="mt-1 text-sm text-gray-500">
                You have no listings matching the selected status filter.
              </p>
            </div>
          ) : (
            <div className="bg-white border border-gray-200 rounded-2xl shadow-xs overflow-hidden">
              <table className="min-w-full divide-y divide-gray-200">
                <thead className="bg-gray-50">
                  <tr>
                    <th className="px-6 py-3.5 text-left text-xs font-semibold text-gray-500 uppercase tracking-wider">
                      ID
                    </th>
                    <th className="px-6 py-3.5 text-left text-xs font-semibold text-gray-500 uppercase tracking-wider">
                      Quantity
                    </th>
                    <th className="px-6 py-3.5 text-left text-xs font-semibold text-gray-500 uppercase tracking-wider">
                      Remaining
                    </th>
                    <th className="px-6 py-3.5 text-left text-xs font-semibold text-gray-500 uppercase tracking-wider">
                      Price / CCT
                    </th>
                    <th className="px-6 py-3.5 text-left text-xs font-semibold text-gray-500 uppercase tracking-wider">
                      Expiration
                    </th>
                    <th className="px-6 py-3.5 text-left text-xs font-semibold text-gray-500 uppercase tracking-wider">
                      Status
                    </th>
                    <th className="px-6 py-3.5 text-right text-xs font-semibold text-gray-500 uppercase tracking-wider">
                      Actions
                    </th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-200 bg-white">
                  {myListings.map((l) => {
                    const isPastExpiration =
                      new Date(l.expiration).getTime() <= Date.now();
                    const canCancel =
                      (l.status === "ACTIVE" ||
                        l.status === "PARTIALLY_SOLD") &&
                      !isPastExpiration;
                    const canExpire =
                      (l.status === "ACTIVE" ||
                        l.status === "PARTIALLY_SOLD") &&
                      isPastExpiration;

                    return (
                      <tr key={l.id} className="hover:bg-gray-50/70 transition">
                        <td className="px-6 py-4 whitespace-nowrap text-sm font-semibold text-gray-900">
                          #{l.blockchainListingId}
                        </td>
                        <td className="px-6 py-4 whitespace-nowrap text-sm text-gray-700">
                          {l.quantity} CCT
                        </td>
                        <td className="px-6 py-4 whitespace-nowrap text-sm font-semibold text-emerald-700">
                          {l.remainingQuantity} CCT
                        </td>
                        <td className="px-6 py-4 whitespace-nowrap text-sm text-gray-700">
                          {l.pricePerCredit
                            ? Number(l.pricePerCredit).toFixed(4)
                            : "0"}{" "}
                          ETH
                        </td>
                        <td className="px-6 py-4 whitespace-nowrap text-xs text-gray-500">
                          {new Date(l.expiration).toLocaleDateString()}{" "}
                          {new Date(l.expiration).toLocaleTimeString([], {
                            hour: "2-digit",
                            minute: "2-digit",
                          })}
                          {isPastExpiration && (
                            <span className="ml-1 text-red-500 font-bold">
                              (Passed)
                            </span>
                          )}
                        </td>
                        <td className="px-6 py-4 whitespace-nowrap">
                          <span
                            className={`px-2.5 py-0.5 rounded-full text-xs font-medium ${
                              l.status === "ACTIVE"
                                ? "bg-emerald-100 text-emerald-800"
                                : l.status === "PARTIALLY_SOLD"
                                  ? "bg-blue-100 text-blue-800"
                                  : l.status === "SOLD_OUT"
                                    ? "bg-gray-100 text-gray-700"
                                    : l.status === "CANCELLED"
                                      ? "bg-amber-100 text-amber-800"
                                      : "bg-red-100 text-red-800"
                            }`}
                          >
                            {l.status}
                          </span>
                        </td>
                        <td className="px-6 py-4 whitespace-nowrap text-right text-xs font-semibold space-x-2">
                          {canCancel && (
                            <button
                              onClick={() => handleCancelListing(l)}
                              disabled={actionLoadingId === l.id}
                              className="px-3 py-1 bg-red-50 text-red-700 border border-red-200 rounded-lg hover:bg-red-100 transition disabled:opacity-50"
                            >
                              {actionLoadingId === l.id
                                ? "Cancelling..."
                                : "Cancel"}
                            </button>
                          )}
                          {canExpire && (
                            <button
                              onClick={() => handleExpireListing(l)}
                              disabled={actionLoadingId === l.id}
                              className="px-3 py-1 bg-amber-50 text-amber-700 border border-amber-200 rounded-lg hover:bg-amber-100 transition disabled:opacity-50"
                            >
                              {actionLoadingId === l.id
                                ? "Processing..."
                                : "Process Expiration"}
                            </button>
                          )}
                          {!canCancel && !canExpire && (
                            <span className="text-gray-400 font-normal">—</span>
                          )}
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}

          {/* Pagination */}
          {myTotalPages > 1 && (
            <div className="flex justify-center space-x-2 pt-4">
              <button
                onClick={() => loadMyListings(myPage - 1, myStatusFilter)}
                disabled={myPage === 0}
                className="px-4 py-2 border border-gray-300 rounded-lg text-xs font-semibold text-gray-700 hover:bg-gray-50 disabled:opacity-50"
              >
                Previous
              </button>
              <span className="px-4 py-2 text-xs font-medium text-gray-600">
                Page {myPage + 1} of {myTotalPages}
              </span>
              <button
                onClick={() => loadMyListings(myPage + 1, myStatusFilter)}
                disabled={myPage >= myTotalPages - 1}
                className="px-4 py-2 border border-gray-300 rounded-lg text-xs font-semibold text-gray-700 hover:bg-gray-50 disabled:opacity-50"
              >
                Next
              </button>
            </div>
          )}
        </div>
      )}

      {/* ===================================================================== */}
      {/* MODAL: CREATE LISTING (TWO-STEP FLOW) */}
      {/* ===================================================================== */}
      {showCreateModal && (
        <div className="fixed inset-0 z-50 bg-black/50 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white rounded-3xl max-w-lg w-full p-8 shadow-2xl space-y-6 relative">
            <button
              onClick={resetCreateModal}
              className="absolute top-6 right-6 text-gray-400 hover:text-gray-600 text-lg font-bold"
            >
              ✕
            </button>

            <div>
              <h3 className="text-xl font-bold text-gray-900">
                Create Marketplace Listing
              </h3>
              <p className="text-xs text-gray-500 mt-1">
                Deposit CCT into smart contract escrow. Requires a two-step
                blockchain confirmation.
              </p>
            </div>

            {createError && (
              <div className="p-3 bg-red-50 border border-red-200 rounded-xl text-xs text-red-700">
                {createError}
              </div>
            )}

            {createSuccess && (
              <div className="p-3 bg-emerald-50 border border-emerald-200 rounded-xl text-xs text-emerald-700">
                {createSuccess}
              </div>
            )}

            <div className="space-y-4">
              <div>
                <label className="block text-xs font-semibold text-gray-700 uppercase tracking-wider mb-1">
                  Quantity to Escrow (CCT)
                </label>
                <input
                  type="number"
                  min="1"
                  step="1"
                  value={createQty}
                  onChange={(e) => setCreateQty(e.target.value)}
                  disabled={approvalStatus === STEP_STATUS.CONFIRMED}
                  placeholder="e.g. 10"
                  className="w-full px-4 py-2.5 border border-gray-300 rounded-xl text-sm focus:ring-2 focus:ring-emerald-500 focus:outline-hidden disabled:bg-gray-100"
                />
                <span className="text-[11px] text-gray-400 mt-1 block">
                  Available in wallet: {creditsData?.balance ?? 0} CCT (whole
                  credits only)
                </span>
              </div>

              <div>
                <label className="block text-xs font-semibold text-gray-700 uppercase tracking-wider mb-1">
                  Price Per Credit (ETH / Test ETH)
                </label>
                <input
                  type="text"
                  value={createPriceEth}
                  onChange={(e) => setCreatePriceEth(e.target.value)}
                  disabled={approvalStatus === STEP_STATUS.CONFIRMED}
                  placeholder="e.g. 0.05"
                  className="w-full px-4 py-2.5 border border-gray-300 rounded-xl text-sm focus:ring-2 focus:ring-emerald-500 focus:outline-hidden disabled:bg-gray-100"
                />
              </div>

              <div>
                <label className="block text-xs font-semibold text-gray-700 uppercase tracking-wider mb-1">
                  Listing Duration
                </label>
                <select
                  value={createDurationDays}
                  onChange={(e) => setCreateDurationDays(e.target.value)}
                  disabled={approvalStatus === STEP_STATUS.CONFIRMED}
                  className="w-full px-4 py-2.5 border border-gray-300 rounded-xl text-sm focus:ring-2 focus:ring-emerald-500 focus:outline-hidden disabled:bg-gray-100"
                >
                  <option value="1">1 Day</option>
                  <option value="3">3 Days</option>
                  <option value="7">7 Days</option>
                  <option value="14">14 Days</option>
                  <option value="30">30 Days</option>
                </select>
              </div>
            </div>

            {/* TWO-STEP WORKFLOW TRACKER */}
            <div className="bg-gray-50 p-4 rounded-2xl border border-gray-200 space-y-4">
              <span className="text-xs font-bold text-gray-800 uppercase tracking-wider">
                Blockchain Execution Stages
              </span>

              {/* Step 1: Approve */}
              <div className="flex items-center justify-between">
                <div className="flex items-center space-x-3">
                  <div
                    className={`w-7 h-7 rounded-full flex items-center justify-center text-xs font-bold ${
                      approvalStatus === STEP_STATUS.CONFIRMED
                        ? "bg-emerald-600 text-white"
                        : approvalStatus === STEP_STATUS.PENDING
                          ? "bg-amber-500 text-white animate-pulse"
                          : "bg-gray-200 text-gray-600"
                    }`}
                  >
                    1
                  </div>
                  <div>
                    <div className="text-xs font-semibold text-gray-900">
                      Approve Marketplace Escrow
                    </div>
                    <div className="text-[11px] text-gray-500">
                      Allow contract to escrow {createQty || "0"} CCT
                    </div>
                  </div>
                </div>

                <button
                  type="button"
                  onClick={handleStep1Approve}
                  disabled={
                    approvalStatus === STEP_STATUS.CONFIRMED ||
                    approvalStatus === STEP_STATUS.PENDING ||
                    approvalStatus === STEP_STATUS.AWAITING_WALLET ||
                    !createQty ||
                    !createPriceEth
                  }
                  className="px-3 py-1.5 bg-emerald-600 text-white text-xs font-semibold rounded-lg hover:bg-emerald-700 disabled:opacity-40 disabled:cursor-not-allowed transition"
                >
                  {approvalStatus === STEP_STATUS.CONFIRMED
                    ? "✓ Approved"
                    : approvalStatus === STEP_STATUS.PENDING
                      ? "Mining..."
                      : approvalStatus === STEP_STATUS.AWAITING_WALLET
                        ? "Check Wallet"
                        : "Approve CCT"}
                </button>
              </div>

              {approvalTxHash && (
                <div className="text-[11px] text-gray-500 font-mono pl-10">
                  Approval Tx: {formatAddress(approvalTxHash)}
                </div>
              )}

              {/* Step 2: Create Listing */}
              <div className="flex items-center justify-between border-t border-gray-200 pt-3">
                <div className="flex items-center space-x-3">
                  <div
                    className={`w-7 h-7 rounded-full flex items-center justify-center text-xs font-bold ${
                      listingStatus === STEP_STATUS.CONFIRMED
                        ? "bg-emerald-600 text-white"
                        : listingStatus === STEP_STATUS.PENDING
                          ? "bg-amber-500 text-white animate-pulse"
                          : "bg-gray-200 text-gray-600"
                    }`}
                  >
                    2
                  </div>
                  <div>
                    <div className="text-xs font-semibold text-gray-900">
                      Deposit & Create Listing
                    </div>
                    <div className="text-[11px] text-gray-500">
                      Transfers tokens into escrow
                    </div>
                  </div>
                </div>

                <button
                  type="button"
                  onClick={handleStep2CreateListing}
                  disabled={
                    approvalStatus !== STEP_STATUS.CONFIRMED ||
                    listingStatus === STEP_STATUS.CONFIRMED ||
                    listingStatus === STEP_STATUS.PENDING ||
                    listingStatus === STEP_STATUS.AWAITING_WALLET
                  }
                  className="px-3 py-1.5 bg-indigo-600 text-white text-xs font-semibold rounded-lg hover:bg-indigo-700 disabled:opacity-40 disabled:cursor-not-allowed transition"
                >
                  {listingStatus === STEP_STATUS.CONFIRMED
                    ? "✓ Created"
                    : listingStatus === STEP_STATUS.PENDING
                      ? "Mining..."
                      : listingStatus === STEP_STATUS.AWAITING_WALLET
                        ? "Check Wallet"
                        : "Create Listing"}
                </button>
              </div>

              {listingTxHash && (
                <div className="text-[11px] text-gray-500 font-mono pl-10">
                  Listing Tx: {formatAddress(listingTxHash)}
                </div>
              )}
            </div>

            <div className="flex justify-end pt-2">
              <button
                type="button"
                onClick={resetCreateModal}
                className="px-4 py-2 border border-gray-300 rounded-xl text-xs font-semibold text-gray-700 hover:bg-gray-50"
              >
                Close
              </button>
            </div>
          </div>
        </div>
      )}

      {/* ===================================================================== */}
      {/* MODAL: BUY CREDITS */}
      {/* ===================================================================== */}
      {selectedListingForBuy && (
        <div className="fixed inset-0 z-50 bg-black/50 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white rounded-3xl max-w-md w-full p-8 shadow-2xl space-y-6 relative">
            <button
              onClick={() => setSelectedListingForBuy(null)}
              className="absolute top-6 right-6 text-gray-400 hover:text-gray-600 text-lg font-bold"
            >
              ✕
            </button>

            <div>
              <h3 className="text-xl font-bold text-gray-900">
                Purchase Carbon Credits
              </h3>
              <p className="text-xs text-gray-500 mt-1">
                Listing #{selectedListingForBuy.blockchainListingId} by{" "}
                {selectedListingForBuy.companyName}
              </p>
            </div>

            {buyError && (
              <div className="p-3 bg-red-50 border border-red-200 rounded-xl text-xs text-red-700">
                {buyError}
              </div>
            )}

            {buySuccess && (
              <div className="p-3 bg-emerald-50 border border-emerald-200 rounded-xl text-xs text-emerald-700">
                {buySuccess}
              </div>
            )}

            <form onSubmit={handleBuyCredits} className="space-y-4">
              <div>
                <label
                  htmlFor="buy-quantity-input"
                  className="block text-xs font-semibold text-gray-700 uppercase tracking-wider mb-1"
                >
                  Quantity to Buy (CCT)
                </label>
                <input
                  id="buy-quantity-input"
                  type="number"
                  min="1"
                  max={selectedListingForBuy.remainingQuantity}
                  step="1"
                  value={buyQty}
                  onChange={(e) => setBuyQty(e.target.value)}
                  className="w-full px-4 py-2.5 border border-gray-300 rounded-xl text-sm focus:ring-2 focus:ring-emerald-500 focus:outline-hidden"
                />
                <span className="text-[11px] text-gray-400 mt-1 block">
                  Maximum available: {selectedListingForBuy.remainingQuantity}{" "}
                  CCT
                </span>
              </div>

              {/* Exact Payment Summary */}
              <div className="bg-gray-50 p-4 rounded-2xl border border-gray-200 space-y-2">
                <div className="flex justify-between text-xs text-gray-600">
                  <span>Price per CCT:</span>
                  <span className="font-semibold">
                    {selectedListingForBuy.pricePerCredit
                      ? Number(selectedListingForBuy.pricePerCredit).toFixed(4)
                      : "0"}{" "}
                    ETH
                  </span>
                </div>
                <div className="flex justify-between text-xs text-gray-600">
                  <span>Quantity:</span>
                  <span className="font-semibold">
                    {Number(buyQty) || 0} CCT
                  </span>
                </div>
                <div className="flex justify-between text-xs text-gray-600">
                  <span>Platform Fee (0%):</span>
                  <span className="font-semibold text-emerald-600">
                    0.0000 ETH (100% to Seller)
                  </span>
                </div>
                <div className="border-t border-gray-200 pt-2 flex justify-between text-sm font-bold text-gray-900">
                  <span>Total Payment:</span>
                  <span className="text-emerald-700">
                    {(() => {
                      try {
                        const q = BigInt(Number(buyQty) || 0);
                        const p = BigInt(
                          selectedListingForBuy.pricePerCreditWei || "0",
                        );
                        return formatEther(q * p);
                      } catch {
                        return "0";
                      }
                    })()}{" "}
                    ETH
                  </span>
                </div>
              </div>

              {buyTxHash && (
                <div className="text-[11px] text-gray-500 font-mono">
                  Transaction: {formatAddress(buyTxHash)}
                </div>
              )}

              <div className="flex justify-end space-x-3 pt-4">
                <button
                  type="button"
                  onClick={() => setSelectedListingForBuy(null)}
                  className="px-4 py-2 border border-gray-300 rounded-xl text-xs font-semibold text-gray-700 hover:bg-gray-50"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={
                    buyStatus === STEP_STATUS.PENDING ||
                    buyStatus === STEP_STATUS.AWAITING_WALLET
                  }
                  className="px-5 py-2 bg-emerald-600 text-white text-xs font-semibold rounded-xl hover:bg-emerald-700 disabled:opacity-50 transition"
                >
                  {buyStatus === STEP_STATUS.AWAITING_WALLET
                    ? "Confirm in MetaMask..."
                    : buyStatus === STEP_STATUS.PENDING
                      ? "Mining Confirmation..."
                      : "Confirm Purchase"}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
