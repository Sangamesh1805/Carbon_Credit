import React, {
  createContext,
  useContext,
  useState,
  useEffect,
  useCallback,
} from "react";
import { BrowserProvider, getAddress } from "ethers";
import {
  getCompanyWallet,
  requestWalletChallenge,
  verifyCompanyWallet,
} from "../api/walletApi";

/**
 * Wallet Connection States:
 * - DISCONNECTED: No wallet connected
 * - READY: MetaMask detected, ready to connect
 * - AWAITING_WALLET: Waiting for user approval in MetaMask
 * - CONNECTED: Successfully connected to supported network
 * - WRONG_NETWORK: Connected to an unsupported network/chain
 * - ACCOUNT_MISMATCH: Connected MetaMask account does not match company's verified wallet
 */
export const CONNECTION_STATUS = {
  DISCONNECTED: "DISCONNECTED",
  READY: "READY",
  AWAITING_WALLET: "AWAITING_WALLET",
  CONNECTED: "CONNECTED",
  WRONG_NETWORK: "WRONG_NETWORK",
  ACCOUNT_MISMATCH: "ACCOUNT_MISMATCH",
};

/**
 * Wallet Verification States:
 * - READY: Initial idle state
 * - AWAITING_WALLET: Requesting challenge from backend
 * - SIGNING: Prompting user for EIP-191 personal message signature in MetaMask
 * - VERIFYING: Submitting signature to backend
 * - CONFIRMED: Backend verified signature and persisted wallet
 * - FAILED: Signature cancelled or verification failed
 */
export const VERIFICATION_STATUS = {
  READY: "READY",
  AWAITING_WALLET: "AWAITING_WALLET",
  SIGNING: "SIGNING",
  VERIFYING: "VERIFYING",
  CONFIRMED: "CONFIRMED",
  FAILED: "FAILED",
};

const WalletContext = createContext(null);

export function WalletProvider({ children }) {
  const targetChainId = parseInt(
    import.meta.env.VITE_BLOCKCHAIN_CHAIN_ID || "31337",
    10,
  );

  const [hasMetaMask, setHasMetaMask] = useState(false);
  const [connectedAddress, setConnectedAddress] = useState(null);
  const [currentChainId, setCurrentChainId] = useState(null);
  const [connectionStatus, setConnectionStatus] = useState(
    CONNECTION_STATUS.DISCONNECTED,
  );

  const [companyProfile, setCompanyProfile] = useState(null);
  const [verifiedWalletAddress, setVerifiedWalletAddress] = useState(null);
  const [isWalletVerified, setIsWalletVerified] = useState(false);
  const [isLoadingProfile, setIsLoadingProfile] = useState(true);

  const [verificationStatus, setVerificationStatus] = useState(
    VERIFICATION_STATUS.READY,
  );
  const [errorMessage, setErrorMessage] = useState(null);
  const [successMessage, setSuccessMessage] = useState(null);

  // Helper to format 0x1234...ABCD
  const formatAddress = useCallback((addr) => {
    if (!addr) return "";
    try {
      const checksummed = getAddress(addr);
      return `${checksummed.substring(0, 6)}...${checksummed.substring(checksummed.length - 4)}`;
    } catch {
      return addr.length > 10
        ? `${addr.substring(0, 6)}...${addr.substring(addr.length - 4)}`
        : addr;
    }
  }, []);

  // Fetch company's verified wallet status from backend
  const refreshCompanyWallet = useCallback(async () => {
    const storage = typeof window !== "undefined" ? window.localStorage : null;
    const hasStorageApi = storage && typeof storage.getItem === "function";
    if (hasStorageApi) {
      const token = storage.getItem("token");
      const userStr = storage.getItem("user");
      if (!token || !userStr) {
        setIsLoadingProfile(false);
        return;
      }
      try {
        const user = JSON.parse(userStr);
        if (user.role !== "COMPANY") {
          setIsLoadingProfile(false);
          return;
        }
      } catch {
        setIsLoadingProfile(false);
        return;
      }
    }

    setIsLoadingProfile(true);
    try {
      const profile = await getCompanyWallet();
      setCompanyProfile(profile);
      setVerifiedWalletAddress(profile.walletAddress || null);
      setIsWalletVerified(
        Boolean(profile.walletVerified && profile.walletAddress),
      );
    } catch (err) {
      // User might be unauthenticated or session expired
      console.warn("Could not load company wallet profile:", err.message);
    } finally {
      setIsLoadingProfile(false);
    }
  }, []);

  // Evaluate connection status given current account, chain, and verified wallet
  const evaluateStatus = useCallback(
    (account, chainId, verifiedWallet) => {
      if (!account) {
        return window.ethereum
          ? CONNECTION_STATUS.READY
          : CONNECTION_STATUS.DISCONNECTED;
      }

      if (chainId !== null && chainId !== targetChainId) {
        return CONNECTION_STATUS.WRONG_NETWORK;
      }

      if (
        verifiedWallet &&
        account.toLowerCase() !== verifiedWallet.toLowerCase()
      ) {
        return CONNECTION_STATUS.ACCOUNT_MISMATCH;
      }

      return CONNECTION_STATUS.CONNECTED;
    },
    [targetChainId],
  );

  // Initial detection & event listeners
  useEffect(() => {
    const ethereum = window.ethereum;
    if (!ethereum) {
      setHasMetaMask(false);
      setConnectionStatus(CONNECTION_STATUS.DISCONNECTED);
      return;
    }

    setHasMetaMask(true);

    let isCancelled = false;

    const checkExistingConnection = async () => {
      try {
        const provider = new BrowserProvider(ethereum);
        const network = await provider.getNetwork();
        const chainId = Number(network.chainId);
        if (isCancelled) return;
        setCurrentChainId(chainId);

        const accounts = await ethereum.request({ method: "eth_accounts" });
        if (isCancelled) return;
        if (accounts && accounts.length > 0) {
          const checksummed = getAddress(accounts[0]);
          setConnectedAddress(checksummed);
          setConnectionStatus(
            evaluateStatus(checksummed, chainId, verifiedWalletAddress),
          );
        } else {
          setConnectedAddress((prev) => (prev ? prev : null));
          setConnectionStatus((prev) =>
            prev === CONNECTION_STATUS.CONNECTED ||
            prev === CONNECTION_STATUS.ACCOUNT_MISMATCH
              ? prev
              : CONNECTION_STATUS.READY,
          );
        }
      } catch (err) {
        if (!isCancelled) {
          console.warn("Failed to detect initial MetaMask state:", err);
          setConnectionStatus(CONNECTION_STATUS.READY);
        }
      }
    };

    checkExistingConnection();

    const handleAccountsChanged = (accounts) => {
      if (accounts && accounts.length > 0) {
        try {
          const checksummed = getAddress(accounts[0]);
          setConnectedAddress(checksummed);
          setConnectionStatus(
            evaluateStatus(checksummed, currentChainId, verifiedWalletAddress),
          );
        } catch {
          setConnectedAddress(accounts[0]);
          setConnectionStatus(
            evaluateStatus(accounts[0], currentChainId, verifiedWalletAddress),
          );
        }
      } else {
        setConnectedAddress(null);
        setConnectionStatus(CONNECTION_STATUS.READY);
      }
    };

    const handleChainChanged = (chainIdHex) => {
      const chainId = parseInt(chainIdHex, 16);
      setCurrentChainId(chainId);
      setConnectionStatus(
        evaluateStatus(connectedAddress, chainId, verifiedWalletAddress),
      );
    };

    ethereum.on("accountsChanged", handleAccountsChanged);
    ethereum.on("chainChanged", handleChainChanged);

    return () => {
      isCancelled = true;
      ethereum.removeListener("accountsChanged", handleAccountsChanged);
      ethereum.removeListener("chainChanged", handleChainChanged);
    };
  }, [evaluateStatus, verifiedWalletAddress, currentChainId, connectedAddress]);

  // Re-evaluate connection status whenever verifiedWalletAddress changes
  useEffect(() => {
    if (connectedAddress) {
      setConnectionStatus(
        evaluateStatus(connectedAddress, currentChainId, verifiedWalletAddress),
      );
    }
  }, [verifiedWalletAddress, connectedAddress, currentChainId, evaluateStatus]);

  // Initial fetch of company profile on mount
  useEffect(() => {
    refreshCompanyWallet();
  }, [refreshCompanyWallet]);

  // Connect MetaMask
  const connectWallet = async () => {
    setErrorMessage(null);
    setSuccessMessage(null);

    if (!window.ethereum) {
      setErrorMessage(
        "MetaMask is not installed. Please install MetaMask to connect your wallet.",
      );
      return;
    }

    setConnectionStatus(CONNECTION_STATUS.AWAITING_WALLET);

    try {
      const accounts = await window.ethereum.request({
        method: "eth_requestAccounts",
      });
      if (accounts && accounts.length > 0) {
        const checksummed = getAddress(accounts[0]);
        setConnectedAddress(checksummed);

        const provider = new BrowserProvider(window.ethereum);
        const network = await provider.getNetwork();
        const chainId = Number(network.chainId);
        setCurrentChainId(chainId);

        setConnectionStatus(
          evaluateStatus(checksummed, chainId, verifiedWalletAddress),
        );
      }
    } catch (err) {
      if (err.code === 4001) {
        setErrorMessage("Wallet connection was cancelled.");
      } else {
        setErrorMessage(err.message || "Failed to connect MetaMask.");
      }
      setConnectionStatus(
        connectedAddress
          ? evaluateStatus(
              connectedAddress,
              currentChainId,
              verifiedWalletAddress,
            )
          : CONNECTION_STATUS.READY,
      );
    }
  };

  // Disconnect / reset local state
  const disconnectWallet = () => {
    setConnectedAddress(null);
    setConnectionStatus(
      hasMetaMask ? CONNECTION_STATUS.READY : CONNECTION_STATUS.DISCONNECTED,
    );
    setErrorMessage(null);
    setSuccessMessage(null);
    setVerificationStatus(VERIFICATION_STATUS.READY);
  };

  // Switch network in MetaMask
  const switchNetwork = async () => {
    setErrorMessage(null);
    if (!window.ethereum) return;

    const hexChainId = "0x" + targetChainId.toString(16);

    try {
      await window.ethereum.request({
        method: "wallet_switchEthereumChain",
        params: [{ chainId: hexChainId }],
      });
    } catch (switchError) {
      // Chain not added (4902)
      if (switchError.code === 4902) {
        try {
          if (targetChainId === 31337) {
            await window.ethereum.request({
              method: "wallet_addEthereumChain",
              params: [
                {
                  chainId: hexChainId,
                  chainName: "Hardhat Localhost",
                  rpcUrls: ["http://127.0.0.1:8545"],
                  nativeCurrency: { name: "ETH", symbol: "ETH", decimals: 18 },
                },
              ],
            });
          } else if (targetChainId === 11155111) {
            await window.ethereum.request({
              method: "wallet_addEthereumChain",
              params: [
                {
                  chainId: hexChainId,
                  chainName: "Sepolia Test Network",
                  rpcUrls: ["https://rpc.sepolia.org"],
                  nativeCurrency: {
                    name: "SepoliaETH",
                    symbol: "ETH",
                    decimals: 18,
                  },
                  blockExplorerUrls: ["https://sepolia.etherscan.io"],
                },
              ],
            });
          }
        } catch (addError) {
          setErrorMessage(
            "Failed to add the requested network to MetaMask: " +
              addError.message,
          );
        }
      } else if (switchError.code === 4001) {
        setErrorMessage("Network switch was cancelled.");
      } else {
        setErrorMessage("Failed to switch network: " + switchError.message);
      }
    }
  };

  // Wallet Verification Flow
  const verifyWallet = async () => {
    setErrorMessage(null);
    setSuccessMessage(null);

    if (!connectedAddress) {
      setErrorMessage("Please connect your MetaMask wallet first.");
      return;
    }

    if (currentChainId !== targetChainId) {
      setErrorMessage(
        `Please switch to the supported network (Chain ID: ${targetChainId}) before verifying.`,
      );
      return;
    }

    try {
      // Step 1: Request Challenge
      setVerificationStatus(VERIFICATION_STATUS.AWAITING_WALLET);
      const challengeResponse = await requestWalletChallenge();
      const messageToSign = challengeResponse.message;

      // Step 2: Sign Message with MetaMask Personal Sign
      setVerificationStatus(VERIFICATION_STATUS.SIGNING);
      const provider = new BrowserProvider(window.ethereum);
      const signer = await provider.getSigner();

      let signature;
      try {
        signature = await signer.signMessage(messageToSign);
      } catch (signErr) {
        if (
          signErr.code === 4001 ||
          signErr.message?.includes("user rejected") ||
          signErr.action === "signMessage"
        ) {
          setVerificationStatus(VERIFICATION_STATUS.FAILED);
          setErrorMessage("Wallet verification was cancelled.");
          return;
        }
        throw signErr;
      }

      // Step 3: Verify on Backend
      setVerificationStatus(VERIFICATION_STATUS.VERIFYING);
      const verifyResult = await verifyCompanyWallet({
        walletAddress: connectedAddress,
        signature,
      });

      // Step 4: Success
      setVerificationStatus(VERIFICATION_STATUS.CONFIRMED);
      setVerifiedWalletAddress(verifyResult.walletAddress);
      setIsWalletVerified(true);
      setSuccessMessage(
        "Wallet successfully verified! This wallet is now your canonical company wallet.",
      );
      setConnectionStatus(CONNECTION_STATUS.CONNECTED);

      // Refresh company profile
      await refreshCompanyWallet();
    } catch (err) {
      setVerificationStatus(VERIFICATION_STATUS.FAILED);
      const serverMsg =
        err.response?.data?.message || err.message || "Verification failed.";
      setErrorMessage(serverMsg);
    }
  };

  const value = {
    hasMetaMask,
    connectedAddress,
    currentChainId,
    targetChainId,
    connectionStatus,
    companyProfile,
    verifiedWalletAddress,
    isWalletVerified,
    isLoadingProfile,
    verificationStatus,
    errorMessage,
    successMessage,
    formatAddress,
    connectWallet,
    disconnectWallet,
    switchNetwork,
    verifyWallet,
    refreshCompanyWallet,
    clearMessages: () => {
      setErrorMessage(null);
      setSuccessMessage(null);
    },
  };

  return (
    <WalletContext.Provider value={value}>{children}</WalletContext.Provider>
  );
}

export function useWallet() {
  const context = useContext(WalletContext);
  if (!context) {
    throw new Error("useWallet must be used within a WalletProvider");
  }
  return context;
}
