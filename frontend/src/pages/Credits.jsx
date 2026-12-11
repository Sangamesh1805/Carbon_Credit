import React, { useState, useEffect, useCallback } from "react";
import {
  BrowserProvider,
  Contract,
  formatUnits,
  getAddress,
  isAddress,
} from "ethers";
import { useWallet, CONNECTION_STATUS } from "../context/WalletContext";
import {
  getCompanyCredits,
  getCreditTransactions,
  transferCredits,
  retireCredits,
  getCompanySettlements,
} from "../api/creditApi";
import CarbonCreditTokenAbi from "../contracts/CarbonCreditTokenAbi.json";

const TX_STATUS = {
  IDLE: "IDLE",
  AWAITING_WALLET: "AWAITING_WALLET",
  PENDING: "PENDING",
  CONFIRMED: "CONFIRMED",
  FAILED: "FAILED",
};

export default function Credits() {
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

  const cctAddress = import.meta.env.VITE_CCT_CONTRACT_ADDRESS;

  // Account & statistics state
  const [accountData, setAccountData] = useState(null);
  const [isLoadingAccount, setIsLoadingAccount] = useState(true);
  const [onChainBalance, setOnChainBalance] = useState(null);
  const [isLoadingOnChainBalance, setIsLoadingOnChainBalance] = useState(true);
  const [onChainBalanceError, setOnChainBalanceError] = useState(null);

  // Transactions state
  const [transactions, setTransactions] = useState([]);
  const [currentPage, setCurrentPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [isLoadingTx, setIsLoadingTx] = useState(false);

  // Deficit settlements for retirement resolution
  const [deficitSettlements, setDeficitSettlements] = useState([]);

  // Active tab: 'transfer' | 'retire'
  const [activeTab, setActiveTab] = useState("transfer");

  // Transfer form state
  const [transferRecipient, setTransferRecipient] = useState("");
  const [transferAmount, setTransferAmount] = useState("");
  const [transferStatus, setTransferStatus] = useState(TX_STATUS.IDLE);
  const [transferTxHash, setTransferTxHash] = useState(null);
  const [transferError, setTransferError] = useState(null);
  const [transferSuccess, setTransferSuccess] = useState(null);

  // Retire form state
  const [retireAmount, setRetireAmount] = useState("");
  const [selectedSettlementId, setSelectedSettlementId] = useState("");
  const [retireStatus, setRetireStatus] = useState(TX_STATUS.IDLE);
  const [retireTxHash, setRetireTxHash] = useState(null);
  const [retireError, setRetireError] = useState(null);
  const [retireSuccess, setRetireSuccess] = useState(null);

  // Fetch account overview
  const loadAccount = useCallback(async () => {
    setIsLoadingAccount(true);
    try {
      const data = await getCompanyCredits();
      setAccountData(data);
    } catch (err) {
      console.warn("Failed to load credit account:", err.message);
    } finally {
      setIsLoadingAccount(false);
    }
  }, []);

  const loadOnChainBalance = useCallback(async () => {
    setIsLoadingOnChainBalance(true);
    setOnChainBalanceError(null);
    setOnChainBalance(null);

    const log = (label, value) => {
      if (import.meta.env.DEV)
        console.debug(`[CarbonCredits] ${label}:`, value);
    };
    log("loading state", true);
    log("account", connectedAddress);
    log("chainId", currentChainId);
    log("CCT address", cctAddress);

    try {
      if (!window.ethereum)
        throw new Error("MetaMask provider is unavailable.");
      if (!connectedAddress)
        throw new Error("Connect a wallet to load the CCT balance.");
      if (connectionStatus !== CONNECTION_STATUS.CONNECTED) {
        throw new Error(
          "Wallet connection is not ready for an on-chain balance read.",
        );
      }
      if (currentChainId !== targetChainId) {
        throw new Error(
          `Unsupported network. Expected chain ID ${targetChainId}.`,
        );
      }
      if (!cctAddress || !isAddress(cctAddress)) {
        throw new Error(
          "The configured CCT contract address is unavailable or invalid.",
        );
      }
      if (
        !CarbonCreditTokenAbi.some(
          (item) => item.type === "function" && item.name === "balanceOf",
        )
      ) {
        throw new Error("The configured CCT ABI does not contain balanceOf.");
      }

      const provider = new BrowserProvider(window.ethereum);
      log("provider ready", true);
      const contract = new Contract(cctAddress, CarbonCreditTokenAbi, provider);
      log("contract ready", true);
      const [rawBalance, decimals] = await Promise.all([
        contract.balanceOf(getAddress(connectedAddress)),
        contract.decimals(),
      ]);
      const formattedBalance = formatUnits(rawBalance, Number(decimals));
      setOnChainBalance(formattedBalance);
      log("on-chain balance", formattedBalance);
    } catch (err) {
      setOnChainBalanceError(
        err.message || "Unable to read the on-chain CCT balance.",
      );
      if (import.meta.env.DEV)
        console.debug("[CarbonCredits] balance error:", err);
    } finally {
      setIsLoadingOnChainBalance(false);
      log("loading state", false);
    }
  }, [
    connectedAddress,
    currentChainId,
    targetChainId,
    cctAddress,
    connectionStatus,
  ]);

  useEffect(() => {
    loadOnChainBalance();
  }, [loadOnChainBalance]);

  // Fetch transaction history
  const loadTransactions = useCallback(async (page = 0) => {
    setIsLoadingTx(true);
    try {
      const data = await getCreditTransactions(page, 10);
      setTransactions(data.content || []);
      setTotalPages(data.totalPages || 0);
      setTotalElements(data.totalElements || 0);
      setCurrentPage(data.number || 0);
    } catch (err) {
      console.warn("Failed to load credit transactions:", err.message);
    } finally {
      setIsLoadingTx(false);
    }
  }, []);

  // Fetch settlements to find unresolved deficits
  const loadSettlements = useCallback(async () => {
    try {
      const data = await getCompanySettlements();
      const items = data.content || [];
      const deficits = items.filter(
        (s) =>
          s.status === "CREDIT_REQUIRED" || s.status === "PARTIALLY_RESOLVED",
      );
      setDeficitSettlements(deficits);
    } catch (err) {
      console.warn("Failed to load settlements:", err.message);
    }
  }, []);

  useEffect(() => {
    loadAccount();
    loadTransactions(0);
    loadSettlements();
  }, [loadAccount, loadTransactions, loadSettlements]);

  // Validation checks for MetaMask-signed operations
  const validateWalletPreconditions = () => {
    if (!isWalletVerified || !verifiedWalletAddress) {
      return "Your company does not have a verified canonical wallet. Please verify your wallet in the Wallet section first.";
    }
    if (connectionStatus === CONNECTION_STATUS.DISCONNECTED) {
      return "MetaMask is not connected. Please connect your MetaMask wallet.";
    }
    if (connectionStatus === CONNECTION_STATUS.WRONG_NETWORK) {
      return `MetaMask is connected to the wrong network. Please switch to Chain ID: ${targetChainId}.`;
    }
    if (connectionStatus === CONNECTION_STATUS.ACCOUNT_MISMATCH) {
      return `Connected MetaMask account (${formatAddress(connectedAddress)}) does not match your company's verified wallet (${formatAddress(verifiedWalletAddress)}).`;
    }
    return null;
  };

  // ==========================================
  // TRANSFER HANDLER
  // ==========================================
  const handleTransfer = async (e) => {
    e.preventDefault();
    setTransferError(null);
    setTransferSuccess(null);

    const walletError = validateWalletPreconditions();
    if (walletError) {
      setTransferError(walletError);
      return;
    }

    const trimmedRecipient = transferRecipient.trim();
    if (!trimmedRecipient || !isAddress(trimmedRecipient)) {
      setTransferError(
        "Please enter a valid Ethereum address for the recipient.",
      );
      return;
    }

    try {
      if (
        getAddress(trimmedRecipient).toLowerCase() ===
        verifiedWalletAddress.toLowerCase()
      ) {
        setTransferError("Cannot transfer credits to your own wallet address.");
        return;
      }
    } catch {
      setTransferError("Invalid recipient wallet address format.");
      return;
    }

    const amountNum = Number(transferAmount);
    if (!Number.isInteger(amountNum) || amountNum <= 0) {
      setTransferError(
        "Transfer amount must be a positive whole number (1 CCT = 1 Tonne CO₂).",
      );
      return;
    }

    const availableBalance =
      onChainBalance === null ? null : Number(onChainBalance);
    if (availableBalance === null) {
      setTransferError(
        "The current on-chain CCT balance is unavailable. Please reconnect and try again.",
      );
      return;
    }
    if (amountNum > availableBalance) {
      setTransferError(
        `Insufficient credit balance. You own ${availableBalance} CCT, cannot transfer ${amountNum} CCT.`,
      );
      return;
    }

    try {
      setTransferStatus(TX_STATUS.AWAITING_WALLET);
      const provider = new BrowserProvider(window.ethereum);
      const signer = await provider.getSigner();
      const contract = new Contract(cctAddress, CarbonCreditTokenAbi, signer);

      // Prompt MetaMask for CCT.transfer(recipient, amount)
      const tx = await contract.transfer(
        getAddress(trimmedRecipient),
        BigInt(amountNum),
      );
      setTransferTxHash(tx.hash);
      setTransferStatus(TX_STATUS.PENDING);

      // Wait for 1 blockchain confirmation
      await tx.wait(1);

      // Submit txHash to backend for verification and accounting
      await transferCredits({
        recipientWallet: getAddress(trimmedRecipient),
        amount: amountNum,
        txHash: tx.hash,
      });

      setTransferStatus(TX_STATUS.CONFIRMED);
      setTransferSuccess(
        `Successfully transferred ${amountNum} CCT to ${formatAddress(trimmedRecipient)}!`,
      );
      setTransferRecipient("");
      setTransferAmount("");

      // Refresh account & history
      await loadOnChainBalance();
      await loadAccount();
      await loadTransactions(0);
    } catch (err) {
      setTransferStatus(TX_STATUS.FAILED);
      if (
        err.code === 4001 ||
        err.message?.includes("user rejected") ||
        err.action === "sendTransaction"
      ) {
        setTransferError("Transaction was rejected in MetaMask.");
      } else {
        const msg =
          err.response?.data?.message || err.message || "Transfer failed.";
        setTransferError(msg);
      }
    }
  };

  // ==========================================
  // RETIREMENT HANDLER
  // ==========================================
  const handleRetire = async (e) => {
    e.preventDefault();
    setRetireError(null);
    setRetireSuccess(null);

    const walletError = validateWalletPreconditions();
    if (walletError) {
      setRetireError(walletError);
      return;
    }

    const amountNum = Number(retireAmount);
    if (!Number.isInteger(amountNum) || amountNum <= 0) {
      setRetireError(
        "Retirement amount must be a positive whole number (1 CCT = 1 Tonne CO₂).",
      );
      return;
    }

    const availableBalance =
      onChainBalance === null ? null : Number(onChainBalance);
    if (availableBalance === null) {
      setRetireError(
        "The current on-chain CCT balance is unavailable. Please reconnect and try again.",
      );
      return;
    }
    if (amountNum > availableBalance) {
      setRetireError(
        `Insufficient credit balance. You own ${availableBalance} CCT, cannot retire ${amountNum} CCT.`,
      );
      return;
    }

    try {
      setRetireStatus(TX_STATUS.AWAITING_WALLET);
      const provider = new BrowserProvider(window.ethereum);
      const signer = await provider.getSigner();
      const contract = new Contract(cctAddress, CarbonCreditTokenAbi, signer);

      // Prompt MetaMask for CCT.retire(amount)
      const tx = await contract.retire(BigInt(amountNum));
      setRetireTxHash(tx.hash);
      setRetireStatus(TX_STATUS.PENDING);

      // Wait for 1 blockchain confirmation
      await tx.wait(1);

      // Submit txHash to backend for verification, burn accounting & deficit resolution
      await retireCredits({
        amount: amountNum,
        settlementId: selectedSettlementId
          ? Number(selectedSettlementId)
          : null,
        txHash: tx.hash,
      });

      setRetireStatus(TX_STATUS.CONFIRMED);
      setRetireSuccess(
        `Successfully retired ${amountNum} CCT! Tokens have been permanently burned on-chain.`,
      );
      setRetireAmount("");
      setSelectedSettlementId("");

      // Refresh account, settlements & history
      await loadOnChainBalance();
      await loadAccount();
      await loadSettlements();
      await loadTransactions(0);
    } catch (err) {
      setRetireStatus(TX_STATUS.FAILED);
      if (
        err.code === 4001 ||
        err.message?.includes("user rejected") ||
        err.action === "sendTransaction"
      ) {
        setRetireError("Transaction was rejected in MetaMask.");
      } else {
        const msg =
          err.response?.data?.message || err.message || "Retirement failed.";
        setRetireError(msg);
      }
    }
  };

  const getTypeBadge = (type) => {
    switch (type) {
      case "ISSUANCE":
        return (
          <span className="px-2.5 py-1 text-xs font-semibold rounded-full bg-emerald-100 text-emerald-800 border border-emerald-200">
            ISSUANCE
          </span>
        );
      case "TRANSFER":
        return (
          <span className="px-2.5 py-1 text-xs font-semibold rounded-full bg-blue-100 text-blue-800 border border-blue-200">
            TRANSFER
          </span>
        );
      case "RETIREMENT":
        return (
          <span className="px-2.5 py-1 text-xs font-semibold rounded-full bg-purple-100 text-purple-800 border border-purple-200">
            RETIREMENT
          </span>
        );
      case "PURCHASE":
        return (
          <span className="px-2.5 py-1 text-xs font-semibold rounded-full bg-teal-100 text-teal-800 border border-teal-200">
            PURCHASE
          </span>
        );
      case "SALE":
        return (
          <span className="px-2.5 py-1 text-xs font-semibold rounded-full bg-amber-100 text-amber-800 border border-amber-200">
            SALE
          </span>
        );
      default:
        return (
          <span className="px-2.5 py-1 text-xs font-semibold rounded-full bg-gray-100 text-gray-800">
            {type}
          </span>
        );
    }
  };

  const getStatusBadge = (status) => {
    switch (status) {
      case "COMPLETED":
        return (
          <span className="px-2 py-0.5 text-xs font-medium rounded bg-emerald-50 text-emerald-700 border border-emerald-200">
            Confirmed
          </span>
        );
      case "PENDING":
        return (
          <span className="px-2 py-0.5 text-xs font-medium rounded bg-amber-50 text-amber-700 border border-amber-200 animate-pulse">
            Pending
          </span>
        );
      case "FAILED":
        return (
          <span className="px-2 py-0.5 text-xs font-medium rounded bg-red-50 text-red-700 border border-red-200">
            Failed
          </span>
        );
      default:
        return (
          <span className="px-2 py-0.5 text-xs font-medium rounded bg-gray-50 text-gray-700">
            {status}
          </span>
        );
    }
  };

  return (
    <div className="p-8 max-w-7xl mx-auto space-y-8">
      {/* Top Header */}
      <div className="flex flex-col md:flex-row md:items-center md:justify-between gap-4">
        <div>
          <h1 className="text-3xl font-bold text-gray-900 tracking-tight">
            Carbon Credits (CCT)
          </h1>
          <p className="mt-1 text-sm text-gray-600">
            Authoritative on-chain token balance and accounting. 1 CCT
            represents 1 tonne of CO₂ equivalent.
          </p>
        </div>

        {/* Canonical Wallet Status Indicator */}
        <div className="flex items-center space-x-3 bg-white px-4 py-2.5 rounded-xl border border-gray-200 shadow-xs">
          <div className="flex items-center space-x-2">
            <span
              className={`h-2.5 w-2.5 rounded-full ${isWalletVerified ? "bg-emerald-500" : "bg-amber-400"}`}
            />
            <span className="text-xs font-semibold text-gray-700">
              {isWalletVerified ? "Verified Wallet" : "No Verified Wallet"}
            </span>
          </div>
          {isWalletVerified ? (
            <span className="text-xs font-mono font-medium text-gray-500 bg-gray-100 px-2 py-1 rounded">
              {formatAddress(verifiedWalletAddress)}
            </span>
          ) : (
            <a
              href="/wallet"
              className="text-xs font-semibold text-emerald-600 hover:text-emerald-700 underline"
            >
              Link Wallet
            </a>
          )}
        </div>
      </div>

      {/* Overview Statistics Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-5">
        {/* On-Chain Balance (Primary) */}
        <div className="bg-linear-to-br from-emerald-600 to-teal-700 rounded-2xl p-6 text-white shadow-md">
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold uppercase tracking-wider text-emerald-100">
              CCT Balance
            </span>
            <span className="px-2 py-0.5 text-[10px] font-bold uppercase rounded-sm bg-emerald-500/40 text-white">
              Authoritative
            </span>
          </div>
          <div className="mt-3 flex items-baseline space-x-2">
            <span className="text-4xl font-extrabold tracking-tight">
              {isLoadingOnChainBalance
                ? "..."
                : onChainBalanceError
                  ? "Unavailable"
                  : (onChainBalance ?? "Unavailable")}
            </span>
            <span className="text-sm font-medium text-emerald-100">
              CCT Available
            </span>
          </div>
          <p className="mt-2 text-xs text-emerald-100/90">
            {onChainBalanceError || (!isWalletVerified && !connectedAddress)
              ? onChainBalanceError ||
                "Connect a wallet to load on-chain balance"
              : "Authoritative on-chain wallet balance"}
          </p>
        </div>

        {/* Total Earned */}
        <div className="bg-white rounded-2xl p-6 border border-gray-200 shadow-xs">
          <span className="text-xs font-semibold uppercase tracking-wider text-gray-500">
            Total Earned
          </span>
          <div className="mt-3 flex items-baseline space-x-2">
            <span className="text-3xl font-bold text-gray-900">
              {isLoadingAccount ? "..." : (accountData?.totalEarned ?? 0)}
            </span>
            <span className="text-xs font-medium text-gray-500">CCT</span>
          </div>
          <p className="mt-2 text-xs text-gray-400">
            Minted from emission surpluses
          </p>
        </div>

        {/* Total Transferred */}
        <div className="bg-white rounded-2xl p-6 border border-gray-200 shadow-xs">
          <span className="text-xs font-semibold uppercase tracking-wider text-gray-500">
            Total Transferred
          </span>
          <div className="mt-3 flex items-baseline space-x-2">
            <span className="text-3xl font-bold text-gray-900">
              {isLoadingAccount ? "..." : (accountData?.totalTransferred ?? 0)}
            </span>
            <span className="text-xs font-medium text-gray-500">CCT</span>
          </div>
          <p className="mt-2 text-xs text-gray-400">Sent to peer companies</p>
        </div>

        {/* Total Retired */}
        <div className="bg-white rounded-2xl p-6 border border-gray-200 shadow-xs">
          <span className="text-xs font-semibold uppercase tracking-wider text-gray-500">
            Total Retired
          </span>
          <div className="mt-3 flex items-baseline space-x-2">
            <span className="text-3xl font-bold text-purple-700">
              {isLoadingAccount ? "..." : (accountData?.totalRetired ?? 0)}
            </span>
            <span className="text-xs font-medium text-gray-500">CCT</span>
          </div>
          <p className="mt-2 text-xs text-purple-600 font-medium">
            Permanently burned CO₂ offsets
          </p>
        </div>

        {/* Escrowed Balance & Total Economic Position */}
        <div className="bg-white rounded-2xl p-6 border border-gray-200 shadow-xs">
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold uppercase tracking-wider text-gray-500">
              Escrowed
            </span>
            <span className="text-[10px] font-semibold text-indigo-600 bg-indigo-50 px-2 py-0.5 rounded">
              Marketplace
            </span>
          </div>
          <div className="mt-3 flex items-baseline space-x-2">
            <span className="text-3xl font-bold text-indigo-600">
              {isLoadingAccount ? "..." : (accountData?.escrowedBalance ?? 0)}
            </span>
            <span className="text-xs font-medium text-gray-500">
              CCT Escrowed
            </span>
          </div>
          <p className="mt-2 text-xs text-gray-500 font-medium">
            Total Economic:{" "}
            {(accountData?.balance ?? 0) + (accountData?.escrowedBalance ?? 0)}{" "}
            CCT
          </p>
        </div>
      </div>

      {/* Network / Account Mismatch Warning */}
      {connectionStatus === CONNECTION_STATUS.WRONG_NETWORK && (
        <div className="p-4 bg-amber-50 border border-amber-200 rounded-xl flex items-center justify-between">
          <div className="flex items-center space-x-3">
            <span className="text-amber-600 font-bold text-lg">⚠️</span>
            <span className="text-sm font-medium text-amber-900">
              MetaMask is connected to an unsupported network (Chain ID:{" "}
              {currentChainId}). Please switch to Chain ID: {targetChainId}.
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
            Credit operations are blocked until you switch accounts in MetaMask.
          </span>
        </div>
      )}

      {/* Operations Panel (Transfer / Retire) */}
      <div className="bg-white rounded-2xl border border-gray-200 shadow-xs overflow-hidden">
        {/* Operation Tabs */}
        <div className="border-b border-gray-200 bg-gray-50 px-6 pt-4 flex space-x-8">
          <button
            onClick={() => setActiveTab("transfer")}
            className={`pb-4 text-sm font-semibold border-b-2 transition ${
              activeTab === "transfer"
                ? "border-emerald-600 text-emerald-700"
                : "border-transparent text-gray-500 hover:text-gray-700"
            }`}
          >
            Company-to-Company Transfer
          </button>
          <button
            onClick={() => setActiveTab("retire")}
            className={`pb-4 text-sm font-semibold border-b-2 transition ${
              activeTab === "retire"
                ? "border-purple-600 text-purple-700"
                : "border-transparent text-gray-500 hover:text-gray-700"
            }`}
          >
            Permanent Credit Retirement
          </button>
        </div>

        <div className="p-6">
          {/* ========================================== */}
          {/* TAB 1: TRANSFER */}
          {/* ========================================== */}
          {activeTab === "transfer" && (
            <div className="max-w-2xl space-y-6">
              <div>
                <h3 className="text-base font-bold text-gray-900">
                  Transfer CCT Credits
                </h3>
                <p className="text-xs text-gray-500 mt-1">
                  Transfer whole CCT tokens directly to another company or
                  external wallet. Transactions are signed via your MetaMask
                  canonical wallet and verified by the platform backend.
                </p>
              </div>

              {transferError && (
                <div className="p-3.5 bg-red-50 border border-red-200 rounded-xl text-xs font-medium text-red-800">
                  {transferError}
                </div>
              )}

              {transferSuccess && (
                <div className="p-3.5 bg-emerald-50 border border-emerald-200 rounded-xl text-xs font-medium text-emerald-800">
                  {transferSuccess}
                </div>
              )}

              <form onSubmit={handleTransfer} className="space-y-4">
                <div>
                  <label className="block text-xs font-semibold text-gray-700 mb-1">
                    Recipient Wallet Address
                  </label>
                  <input
                    type="text"
                    placeholder="0x..."
                    value={transferRecipient}
                    onChange={(e) => setTransferRecipient(e.target.value)}
                    disabled={
                      transferStatus === TX_STATUS.AWAITING_WALLET ||
                      transferStatus === TX_STATUS.PENDING
                    }
                    className="w-full px-3.5 py-2 text-sm font-mono border border-gray-300 rounded-xl focus:ring-2 focus:ring-emerald-500 focus:border-emerald-500"
                    required
                  />
                  <p className="mt-1 text-[11px] text-gray-400">
                    Enter the Ethereum address of the recipient company or
                    entity.
                  </p>
                </div>

                <div>
                  <label className="block text-xs font-semibold text-gray-700 mb-1">
                    Amount (Whole CCT)
                  </label>
                  <div className="relative">
                    <input
                      type="number"
                      step="1"
                      min="1"
                      placeholder="e.g. 10"
                      value={transferAmount}
                      onChange={(e) => setTransferAmount(e.target.value)}
                      disabled={
                        transferStatus === TX_STATUS.AWAITING_WALLET ||
                        transferStatus === TX_STATUS.PENDING
                      }
                      className="w-full px-3.5 py-2 text-sm border border-gray-300 rounded-xl focus:ring-2 focus:ring-emerald-500 focus:border-emerald-500"
                      required
                    />
                    <div className="absolute inset-y-0 right-0 pr-3 flex items-center pointer-events-none text-xs text-gray-400 font-semibold">
                      CCT
                    </div>
                  </div>
                  <p className="mt-1 text-[11px] text-gray-400">
                    Available balance:{" "}
                    <span className="font-semibold text-gray-700">
                      {onChainBalance ?? "Unavailable"} CCT
                    </span>
                  </p>
                </div>

                {transferTxHash && (
                  <div className="p-3 bg-gray-50 border border-gray-200 rounded-xl text-xs font-mono text-gray-600 flex items-center justify-between">
                    <span>
                      Tx Hash:{" "}
                      <a
                        href={`https://sepolia.etherscan.io/tx/${transferTxHash}`}
                        target="_blank"
                        rel="noopener noreferrer"
                        className="text-emerald-600 hover:underline font-semibold"
                      >
                        {transferTxHash.substring(0, 16)}...
                        {transferTxHash.substring(transferTxHash.length - 8)} ↗
                      </a>
                    </span>
                    <span className="font-sans text-[11px] font-semibold text-emerald-700 bg-emerald-100 px-2 py-0.5 rounded">
                      {transferStatus}
                    </span>
                  </div>
                )}

                <div className="pt-2">
                  <button
                    type="submit"
                    disabled={
                      transferStatus === TX_STATUS.AWAITING_WALLET ||
                      transferStatus === TX_STATUS.PENDING ||
                      !isWalletVerified
                    }
                    className={`w-full py-2.5 px-4 rounded-xl text-sm font-semibold text-white shadow-xs transition flex items-center justify-center space-x-2 ${
                      transferStatus === TX_STATUS.AWAITING_WALLET ||
                      transferStatus === TX_STATUS.PENDING
                        ? "bg-emerald-400 cursor-not-allowed"
                        : "bg-emerald-600 hover:bg-emerald-700"
                    }`}
                  >
                    {transferStatus === TX_STATUS.AWAITING_WALLET && (
                      <span>Confirm in MetaMask...</span>
                    )}
                    {transferStatus === TX_STATUS.PENDING && (
                      <span>Waiting for confirmation...</span>
                    )}
                    {transferStatus !== TX_STATUS.AWAITING_WALLET &&
                      transferStatus !== TX_STATUS.PENDING && (
                        <span>Transfer CCT via MetaMask</span>
                      )}
                  </button>
                </div>
              </form>
            </div>
          )}

          {/* ========================================== */}
          {/* TAB 2: RETIREMENT */}
          {/* ========================================== */}
          {activeTab === "retire" && (
            <div className="max-w-2xl space-y-6">
              <div>
                <h3 className="text-base font-bold text-gray-900">
                  Permanently Retire CCT Credits
                </h3>
                <p className="text-xs text-gray-500 mt-1">
                  Retirement permanently burns CCT tokens on the blockchain. Use
                  this to offset emissions or resolve monthly settlement
                  deficits.
                </p>
              </div>

              {/* Crucial Permanent Burn Notice */}
              <div className="p-4 bg-purple-50 border border-purple-200 rounded-xl flex items-start space-x-3">
                <span className="text-purple-600 font-bold text-lg leading-none">
                  🔥
                </span>
                <div className="text-xs text-purple-900 space-y-1">
                  <p className="font-bold">
                    Irreversible Action — Tokens Are Permanently Burned
                  </p>
                  <p>
                    Retired credits are burned on-chain and cannot be
                    transferred, sold, or reused. Deficit settlement resolution
                    is based strictly on retired credits, never merely purchased
                    credits.
                  </p>
                </div>
              </div>

              {retireError && (
                <div className="p-3.5 bg-red-50 border border-red-200 rounded-xl text-xs font-medium text-red-800">
                  {retireError}
                </div>
              )}

              {retireSuccess && (
                <div className="p-3.5 bg-emerald-50 border border-emerald-200 rounded-xl text-xs font-medium text-emerald-800">
                  {retireSuccess}
                </div>
              )}

              <form onSubmit={handleRetire} className="space-y-4">
                {/* Optional Deficit Settlement Picker */}
                <div>
                  <label className="block text-xs font-semibold text-gray-700 mb-1">
                    Link to Deficit Settlement (Optional)
                  </label>
                  <select
                    value={selectedSettlementId}
                    onChange={(e) => setSelectedSettlementId(e.target.value)}
                    disabled={
                      retireStatus === TX_STATUS.AWAITING_WALLET ||
                      retireStatus === TX_STATUS.PENDING
                    }
                    className="w-full px-3.5 py-2 text-sm border border-gray-300 rounded-xl focus:ring-2 focus:ring-purple-500 focus:border-purple-500 bg-white"
                  >
                    <option value="">
                      -- General Retirement (No Settlement Link) --
                    </option>
                    {deficitSettlements.map((s) => (
                      <option key={s.id} value={s.id}>
                        Settlement #{s.id} ({s.year}/{s.month}) — Required:{" "}
                        {s.creditsRequired} CCT, Retired:{" "}
                        {s.creditsRetired || 0} CCT [{s.status}]
                      </option>
                    ))}
                  </select>
                  <p className="mt-1 text-[11px] text-gray-400">
                    Select an outstanding deficit settlement to resolve its
                    shortfall with this retirement.
                  </p>
                </div>

                <div>
                  <label className="block text-xs font-semibold text-gray-700 mb-1">
                    Retirement Amount (Whole CCT)
                  </label>
                  <div className="relative">
                    <input
                      type="number"
                      step="1"
                      min="1"
                      placeholder="e.g. 15"
                      value={retireAmount}
                      onChange={(e) => setRetireAmount(e.target.value)}
                      disabled={
                        retireStatus === TX_STATUS.AWAITING_WALLET ||
                        retireStatus === TX_STATUS.PENDING
                      }
                      className="w-full px-3.5 py-2 text-sm border border-gray-300 rounded-xl focus:ring-2 focus:ring-purple-500 focus:border-purple-500"
                      required
                    />
                    <div className="absolute inset-y-0 right-0 pr-3 flex items-center pointer-events-none text-xs text-gray-400 font-semibold">
                      CCT
                    </div>
                  </div>
                  <p className="mt-1 text-[11px] text-gray-400">
                    Available balance:{" "}
                    <span className="font-semibold text-gray-700">
                      {onChainBalance ?? "Unavailable"} CCT
                    </span>
                  </p>
                </div>

                {retireTxHash && (
                  <div className="p-3 bg-gray-50 border border-gray-200 rounded-xl text-xs font-mono text-gray-600 flex items-center justify-between">
                    <span>
                      Tx Hash:{" "}
                      <a
                        href={`https://sepolia.etherscan.io/tx/${retireTxHash}`}
                        target="_blank"
                        rel="noopener noreferrer"
                        className="text-purple-700 hover:underline font-semibold"
                      >
                        {retireTxHash.substring(0, 16)}...
                        {retireTxHash.substring(retireTxHash.length - 8)} ↗
                      </a>
                    </span>
                    <span className="font-sans text-[11px] font-semibold text-purple-700 bg-purple-100 px-2 py-0.5 rounded">
                      {retireStatus}
                    </span>
                  </div>
                )}

                <div className="pt-2">
                  <button
                    type="submit"
                    disabled={
                      retireStatus === TX_STATUS.AWAITING_WALLET ||
                      retireStatus === TX_STATUS.PENDING ||
                      !isWalletVerified
                    }
                    className={`w-full py-2.5 px-4 rounded-xl text-sm font-semibold text-white shadow-xs transition flex items-center justify-center space-x-2 ${
                      retireStatus === TX_STATUS.AWAITING_WALLET ||
                      retireStatus === TX_STATUS.PENDING
                        ? "bg-purple-400 cursor-not-allowed"
                        : "bg-purple-700 hover:bg-purple-800"
                    }`}
                  >
                    {retireStatus === TX_STATUS.AWAITING_WALLET && (
                      <span>Confirm in MetaMask...</span>
                    )}
                    {retireStatus === TX_STATUS.PENDING && (
                      <span>Burning tokens on-chain...</span>
                    )}
                    {retireStatus !== TX_STATUS.AWAITING_WALLET &&
                      retireStatus !== TX_STATUS.PENDING && (
                        <span>Retire & Burn CCT via MetaMask</span>
                      )}
                  </button>
                </div>
              </form>
            </div>
          )}
        </div>
      </div>

      {/* Credit Transaction History Table */}
      <div className="bg-white rounded-2xl border border-gray-200 shadow-xs overflow-hidden">
        <div className="px-6 py-4 border-b border-gray-200 flex items-center justify-between">
          <div>
            <h2 className="text-lg font-bold text-gray-900">
              Credit Transaction History
            </h2>
            <p className="text-xs text-gray-500">
              Auditable application history of credit issuances, transfers, and
              retirements.
            </p>
          </div>
          <span className="text-xs font-semibold text-gray-400">
            Total: {totalElements} record(s)
          </span>
        </div>

        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-gray-200 text-sm">
            <thead className="bg-gray-50 text-gray-600 text-xs font-semibold uppercase tracking-wider">
              <tr>
                <th className="px-6 py-3 text-left">Type</th>
                <th className="px-6 py-3 text-left">Amount</th>
                <th className="px-6 py-3 text-left">Details</th>
                <th className="px-6 py-3 text-left">Status</th>
                <th className="px-6 py-3 text-left">Blockchain Tx</th>
                <th className="px-6 py-3 text-left">Timestamp</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-100 bg-white">
              {isLoadingTx ? (
                <tr>
                  <td
                    colSpan="6"
                    className="px-6 py-8 text-center text-xs text-gray-400"
                  >
                    Loading transactions...
                  </td>
                </tr>
              ) : transactions.length === 0 ? (
                <tr>
                  <td
                    colSpan="6"
                    className="px-6 py-8 text-center text-xs text-gray-400"
                  >
                    No credit transactions found.
                  </td>
                </tr>
              ) : (
                transactions.map((tx) => (
                  <tr
                    key={tx.id}
                    className="hover:bg-gray-50/80 transition-colors"
                  >
                    <td className="px-6 py-4 whitespace-nowrap">
                      {getTypeBadge(tx.transactionType)}
                    </td>
                    <td className="px-6 py-4 whitespace-nowrap font-bold text-gray-900">
                      {tx.transactionType === "ISSUANCE" && (
                        <span className="text-emerald-600">
                          +{tx.amount} CCT
                        </span>
                      )}
                      {tx.transactionType === "TRANSFER" && (
                        <span className="text-blue-600">-{tx.amount} CCT</span>
                      )}
                      {tx.transactionType === "RETIREMENT" && (
                        <span className="text-purple-600">
                          -{tx.amount} CCT
                        </span>
                      )}
                      {tx.transactionType !== "ISSUANCE" &&
                        tx.transactionType !== "TRANSFER" &&
                        tx.transactionType !== "RETIREMENT" && (
                          <span>{tx.amount} CCT</span>
                        )}
                    </td>
                    <td className="px-6 py-4 whitespace-nowrap text-xs text-gray-600">
                      {tx.settlementId && (
                        <span className="bg-gray-100 text-gray-700 px-2 py-0.5 rounded text-[11px] font-medium">
                          Settlement #{tx.settlementId}
                        </span>
                      )}
                      {tx.counterpartyCompanyId && (
                        <span className="text-gray-500">
                          Counterparty Company #{tx.counterpartyCompanyId}
                        </span>
                      )}
                      {!tx.settlementId && !tx.counterpartyCompanyId && (
                        <span className="text-gray-400">—</span>
                      )}
                    </td>
                    <td className="px-6 py-4 whitespace-nowrap">
                      {getStatusBadge(tx.status)}
                    </td>
                    <td className="px-6 py-4 whitespace-nowrap font-mono text-xs text-gray-500">
                      {tx.blockchainTxHash ? (
                        <a
                          href={`https://sepolia.etherscan.io/tx/${tx.blockchainTxHash}`}
                          target="_blank"
                          rel="noopener noreferrer"
                          title={tx.blockchainTxHash}
                          className="text-emerald-600 hover:text-emerald-700 hover:underline inline-flex items-center space-x-1"
                        >
                          <span>
                            {tx.blockchainTxHash.substring(0, 8)}...
                            {tx.blockchainTxHash.substring(
                              tx.blockchainTxHash.length - 6,
                            )}
                          </span>
                          <span className="text-[10px]">↗</span>
                        </a>
                      ) : (
                        <span className="text-gray-400">—</span>
                      )}
                    </td>
                    <td className="px-6 py-4 whitespace-nowrap text-xs text-gray-500">
                      {tx.timestamp
                        ? new Date(tx.timestamp).toLocaleString()
                        : "—"}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        {/* Pagination controls */}
        {totalPages > 1 && (
          <div className="px-6 py-3 bg-gray-50 border-t border-gray-200 flex items-center justify-between">
            <span className="text-xs text-gray-500">
              Page {currentPage + 1} of {totalPages}
            </span>
            <div className="flex space-x-2">
              <button
                onClick={() => loadTransactions(currentPage - 1)}
                disabled={currentPage <= 0}
                className="px-3 py-1 text-xs font-semibold rounded border border-gray-300 bg-white text-gray-700 hover:bg-gray-50 disabled:opacity-50"
              >
                Previous
              </button>
              <button
                onClick={() => loadTransactions(currentPage + 1)}
                disabled={currentPage >= totalPages - 1}
                className="px-3 py-1 text-xs font-semibold rounded border border-gray-300 bg-white text-gray-700 hover:bg-gray-50 disabled:opacity-50"
              >
                Next
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
