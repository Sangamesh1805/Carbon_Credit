import React, { useState } from 'react';
import { useWallet, CONNECTION_STATUS, VERIFICATION_STATUS } from '../context/WalletContext';

export default function Wallet() {
  const {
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
    clearMessages,
  } = useWallet();

  const [copiedAddress, setCopiedAddress] = useState(null);

  const handleCopy = (address, label) => {
    navigator.clipboard.writeText(address);
    setCopiedAddress(label);
    setTimeout(() => setCopiedAddress(null), 2000);
  };

  const getNetworkName = (id) => {
    if (id === 31337) return 'Hardhat Local (31337)';
    if (id === 11155111) return 'Sepolia Testnet (11155111)';
    if (id === 1) return 'Ethereum Mainnet (1)';
    return id ? `Chain ID: ${id}` : 'Unknown Network';
  };

  const isVerifying =
    verificationStatus === VERIFICATION_STATUS.AWAITING_WALLET ||
    verificationStatus === VERIFICATION_STATUS.SIGNING ||
    verificationStatus === VERIFICATION_STATUS.VERIFYING;

  return (
    <div className="p-8 max-w-6xl mx-auto space-y-8">
      {/* Header */}
      <div>
        <h1 className="text-3xl font-bold text-gray-900 tracking-tight">Company Wallet Management</h1>
        <p className="mt-2 text-sm text-gray-600">
          Verify and link your company's official Web3 wallet. The platform uses a non-custodial model:
          your private keys never touch our servers, and ownership is cryptographically verified via EIP-191 signatures.
        </p>
      </div>

      {/* Alert Banners */}
      {errorMessage && (
        <div className="p-4 bg-red-50 border border-red-200 rounded-xl flex items-start justify-between">
          <div className="flex items-center space-x-3">
            <span className="text-red-500 font-bold text-lg">⚠️</span>
            <span className="text-sm font-medium text-red-800">{errorMessage}</span>
          </div>
          <button
            onClick={clearMessages}
            className="text-red-400 hover:text-red-600 text-sm font-semibold"
          >
            ✕
          </button>
        </div>
      )}

      {successMessage && (
        <div className="p-4 bg-emerald-50 border border-emerald-200 rounded-xl flex items-start justify-between">
          <div className="flex items-center space-x-3">
            <span className="text-emerald-500 font-bold text-lg">✓</span>
            <span className="text-sm font-medium text-emerald-800">{successMessage}</span>
          </div>
          <button
            onClick={clearMessages}
            className="text-emerald-400 hover:text-emerald-600 text-sm font-semibold"
          >
            ✕
          </button>
        </div>
      )}

      {/* Account Mismatch Warning */}
      {connectionStatus === CONNECTION_STATUS.ACCOUNT_MISMATCH && (
        <div className="p-5 bg-amber-50 border-l-4 border-amber-500 rounded-r-xl shadow-sm">
          <div className="flex">
            <div className="flex-shrink-0">
              <span className="text-amber-600 text-xl font-bold">⚠️</span>
            </div>
            <div className="ml-3">
              <h3 className="text-sm font-bold text-amber-800">Account Mismatch Detected</h3>
              <p className="mt-1 text-sm text-amber-700">
                The currently connected MetaMask account (<span className="font-mono font-semibold">{formatAddress(connectedAddress)}</span>)
                does not match your company's canonical verified wallet (<span className="font-mono font-semibold">{formatAddress(verifiedWalletAddress)}</span>).
              </p>
              <p className="mt-2 text-xs text-amber-600">
                To perform authorized company actions, switch to the verified account in MetaMask, or verify this connected wallet as your new company wallet below.
              </p>
            </div>
          </div>
        </div>
      )}

      {/* Wrong Network Warning */}
      {connectionStatus === CONNECTION_STATUS.WRONG_NETWORK && (
        <div className="p-5 bg-red-50 border-l-4 border-red-500 rounded-r-xl shadow-sm">
          <div className="flex items-center justify-between">
            <div className="flex items-center space-x-3">
              <span className="text-red-600 text-xl font-bold">⚠️</span>
              <div>
                <h3 className="text-sm font-bold text-red-800">Unsupported Blockchain Network</h3>
                <p className="text-sm text-red-700">
                  MetaMask is connected to {getNetworkName(currentChainId)}. Please switch to {getNetworkName(targetChainId)} to continue.
                </p>
              </div>
            </div>
            <button
              onClick={switchNetwork}
              className="px-4 py-2 bg-red-600 hover:bg-red-700 text-white text-xs font-semibold rounded-lg shadow-sm transition-colors"
            >
              Switch to {getNetworkName(targetChainId)}
            </button>
          </div>
        </div>
      )}

      {/* Main Grid Cards */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
        {/* Card 1: MetaMask Connection Status */}
        <div className="bg-white rounded-2xl border border-gray-200 p-6 shadow-sm space-y-5">
          <div className="flex items-center justify-between pb-4 border-b border-gray-100">
            <div className="flex items-center space-x-3">
              <div className="w-10 h-10 rounded-xl bg-indigo-50 flex items-center justify-center text-indigo-600 font-bold text-lg">
                🦊
              </div>
              <div>
                <h2 className="text-base font-semibold text-gray-900">MetaMask Connection</h2>
                <p className="text-xs text-gray-500">Browser extension status</p>
              </div>
            </div>
            {/* Status Pill */}
            <span
              className={`inline-flex items-center px-3 py-1 rounded-full text-xs font-semibold ${
                connectionStatus === CONNECTION_STATUS.CONNECTED
                  ? 'bg-emerald-100 text-emerald-800'
                  : connectionStatus === CONNECTION_STATUS.ACCOUNT_MISMATCH
                  ? 'bg-amber-100 text-amber-800'
                  : connectionStatus === CONNECTION_STATUS.WRONG_NETWORK
                  ? 'bg-red-100 text-red-800'
                  : connectionStatus === CONNECTION_STATUS.AWAITING_WALLET
                  ? 'bg-blue-100 text-blue-800'
                  : 'bg-gray-100 text-gray-700'
              }`}
            >
              <span
                className={`w-1.5 h-1.5 mr-1.5 rounded-full ${
                  connectionStatus === CONNECTION_STATUS.CONNECTED
                    ? 'bg-emerald-500'
                    : connectionStatus === CONNECTION_STATUS.ACCOUNT_MISMATCH
                    ? 'bg-amber-500'
                    : connectionStatus === CONNECTION_STATUS.WRONG_NETWORK
                    ? 'bg-red-500'
                    : 'bg-gray-400'
                }`}
              />
              {connectionStatus}
            </span>
          </div>

          <div className="space-y-3 text-sm">
            <div className="flex justify-between items-center py-1">
              <span className="text-gray-500">Provider Installed:</span>
              <span className="font-semibold text-gray-900">
                {hasMetaMask ? 'MetaMask detected' : 'Not installed'}
              </span>
            </div>

            <div className="flex justify-between items-center py-1">
              <span className="text-gray-500">Active Network:</span>
              <span className="font-semibold text-gray-900">
                {getNetworkName(currentChainId)}
              </span>
            </div>

            <div className="flex justify-between items-center py-1">
              <span className="text-gray-500">Connected Account:</span>
              {connectedAddress ? (
                <div className="flex items-center space-x-2">
                  <span className="font-mono text-xs font-semibold text-gray-900 bg-gray-50 px-2 py-1 rounded border border-gray-200">
                    {formatAddress(connectedAddress)}
                  </span>
                  <button
                    onClick={() => handleCopy(connectedAddress, 'connected')}
                    className="text-gray-400 hover:text-indigo-600 text-xs"
                    title="Copy full address"
                  >
                    {copiedAddress === 'connected' ? '✓ Copied' : '📋'}
                  </button>
                </div>
              ) : (
                <span className="text-gray-400 italic">Not connected</span>
              )}
            </div>
          </div>

          {/* Action Buttons */}
          <div className="pt-2">
            {!hasMetaMask ? (
              <a
                href="https://metamask.io/download/"
                target="_blank"
                rel="noreferrer"
                className="w-full inline-flex justify-center items-center px-4 py-2.5 bg-amber-600 hover:bg-amber-700 text-white text-sm font-semibold rounded-xl shadow-sm transition-colors"
              >
                Install MetaMask ↗
              </a>
            ) : !connectedAddress ? (
              <button
                onClick={connectWallet}
                disabled={connectionStatus === CONNECTION_STATUS.AWAITING_WALLET}
                className="w-full inline-flex justify-center items-center px-4 py-2.5 bg-indigo-600 hover:bg-indigo-700 text-white text-sm font-semibold rounded-xl shadow-sm transition-colors disabled:opacity-50"
              >
                {connectionStatus === CONNECTION_STATUS.AWAITING_WALLET
                  ? 'Connecting...'
                  : 'Connect MetaMask Wallet'}
              </button>
            ) : (
              <div className="flex space-x-3">
                {currentChainId !== targetChainId && (
                  <button
                    onClick={switchNetwork}
                    className="flex-1 px-4 py-2 bg-amber-600 hover:bg-amber-700 text-white text-xs font-semibold rounded-xl transition-colors"
                  >
                    Switch Network
                  </button>
                )}
                <button
                  onClick={disconnectWallet}
                  className="flex-1 px-4 py-2 bg-gray-100 hover:bg-gray-200 text-gray-700 text-xs font-semibold rounded-xl transition-colors"
                >
                  Disconnect Local
                </button>
              </div>
            )}
          </div>
        </div>

        {/* Card 2: Company Canonical Verified Wallet */}
        <div className="bg-white rounded-2xl border border-gray-200 p-6 shadow-sm space-y-5">
          <div className="flex items-center justify-between pb-4 border-b border-gray-100">
            <div className="flex items-center space-x-3">
              <div className="w-10 h-10 rounded-xl bg-emerald-50 flex items-center justify-center text-emerald-600 font-bold text-lg">
                🏛️
              </div>
              <div>
                <h2 className="text-base font-semibold text-gray-900">Canonical Company Wallet</h2>
                <p className="text-xs text-gray-500">Official verified address on backend</p>
              </div>
            </div>
            {/* Status Pill */}
            <span
              className={`inline-flex items-center px-3 py-1 rounded-full text-xs font-semibold ${
                isWalletVerified
                  ? 'bg-emerald-100 text-emerald-800'
                  : 'bg-gray-100 text-gray-600'
              }`}
            >
              <span
                className={`w-1.5 h-1.5 mr-1.5 rounded-full ${
                  isWalletVerified ? 'bg-emerald-500' : 'bg-gray-400'
                }`}
              />
              {isWalletVerified ? 'Verified' : 'Not Verified'}
            </span>
          </div>

          <div className="space-y-3 text-sm">
            <div className="flex justify-between items-center py-1">
              <span className="text-gray-500">Company Name:</span>
              <span className="font-semibold text-gray-900">
                {isLoadingProfile ? 'Loading...' : companyProfile?.companyName || 'N/A'}
              </span>
            </div>

            <div className="flex justify-between items-center py-1">
              <span className="text-gray-500">Registration Number:</span>
              <span className="font-semibold text-gray-900">
                {isLoadingProfile ? 'Loading...' : companyProfile?.registrationNumber || 'N/A'}
              </span>
            </div>

            <div className="flex justify-between items-center py-1">
              <span className="text-gray-500">Canonical Address:</span>
              {verifiedWalletAddress ? (
                <div className="flex items-center space-x-2">
                  <span className="font-mono text-xs font-semibold text-emerald-800 bg-emerald-50 px-2 py-1 rounded border border-emerald-200">
                    {formatAddress(verifiedWalletAddress)}
                  </span>
                  <button
                    onClick={() => handleCopy(verifiedWalletAddress, 'canonical')}
                    className="text-gray-400 hover:text-emerald-600 text-xs"
                    title="Copy full address"
                  >
                    {copiedAddress === 'canonical' ? '✓ Copied' : '📋'}
                  </button>
                  <a
                    href={`https://sepolia.etherscan.io/address/${verifiedWalletAddress}`}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="text-[11px] text-emerald-600 hover:underline font-medium ml-1"
                  >
                    Etherscan ↗
                  </a>
                </div>
              ) : (
                <span className="text-amber-600 font-medium text-xs">None (Awaiting verification)</span>
              )}
            </div>
          </div>

          {/* Wallet Change Disclaimers */}
          <div className="p-3 bg-gray-50 rounded-xl border border-gray-200 text-xs text-gray-500 space-y-1">
            <p className="font-semibold text-gray-700">📌 Token Ownership Notice:</p>
            <p>
              Each company has exactly one canonical wallet for settlements. If you re-verify with a new wallet,
              tokens previously held in your old wallet are <strong>not automatically moved or revoked</strong>.
            </p>
          </div>
        </div>
      </div>

      {/* Verification Action Card */}
      <div className="bg-gradient-to-br from-gray-900 to-gray-800 text-white rounded-2xl p-8 shadow-lg space-y-6">
        <div className="flex flex-col md:flex-row md:items-center md:justify-between gap-4">
          <div>
            <h2 className="text-xl font-bold tracking-tight">
              {isWalletVerified ? 'Re-verify or Update Company Wallet' : 'Verify Wallet Ownership'}
            </h2>
            <p className="text-gray-300 text-sm mt-1">
              Cryptographically prove control of your connected MetaMask wallet using EIP-191 personal message signing.
            </p>
          </div>

          {/* Gasless Notice Pill */}
          <div className="inline-flex items-center space-x-2 px-3.5 py-1.5 rounded-full bg-emerald-500/20 text-emerald-300 border border-emerald-500/30 text-xs font-medium self-start md:self-auto">
            <span>✨</span>
            <span>Zero Gas Fee (Personal Signature)</span>
          </div>
        </div>

        {/* Informative Note */}
        <div className="p-4 bg-gray-800/80 rounded-xl border border-gray-700 text-xs text-gray-300 space-y-2">
          <p className="font-semibold text-emerald-400">🛡️ How Verification Works:</p>
          <ul className="list-disc pl-5 space-y-1 text-gray-300">
            <li>The backend issues a unique, single-use challenge nonce valid for 5 minutes.</li>
            <li>MetaMask asks you to sign a deterministic verification message.</li>
            <li>
              <strong>Signing this message does not send a blockchain transaction and does not spend gas.</strong>
            </li>
            <li>The backend recovers your public address from the signature to confirm ownership.</li>
          </ul>
        </div>

        {/* Verification Lifecycle Status Indicator */}
        {verificationStatus !== VERIFICATION_STATUS.READY && (
          <div className="p-4 bg-gray-800 rounded-xl border border-gray-700 flex items-center justify-between text-sm">
            <span className="text-gray-400">Verification Lifecycle:</span>
            <div className="flex items-center space-x-2">
              {isVerifying && (
                <span className="animate-spin text-emerald-400 text-base">⟳</span>
              )}
              <span
                className={`font-semibold ${
                  verificationStatus === VERIFICATION_STATUS.CONFIRMED
                    ? 'text-emerald-400'
                    : verificationStatus === VERIFICATION_STATUS.FAILED
                    ? 'text-red-400'
                    : 'text-amber-400'
                }`}
              >
                {verificationStatus === VERIFICATION_STATUS.AWAITING_WALLET && 'Requesting challenge nonce...'}
                {verificationStatus === VERIFICATION_STATUS.SIGNING && 'Awaiting MetaMask signature...'}
                {verificationStatus === VERIFICATION_STATUS.VERIFYING && 'Verifying signature on backend...'}
                {verificationStatus === VERIFICATION_STATUS.CONFIRMED && 'Verification confirmed!'}
                {verificationStatus === VERIFICATION_STATUS.FAILED && 'Verification failed or cancelled'}
              </span>
            </div>
          </div>
        )}

        {/* Trigger Verification Button */}
        <div className="flex flex-col sm:flex-row gap-4 pt-2">
          <button
            onClick={verifyWallet}
            disabled={!connectedAddress || currentChainId !== targetChainId || isVerifying}
            className="px-6 py-3.5 bg-emerald-600 hover:bg-emerald-500 text-white font-bold text-sm rounded-xl shadow-md transition-all disabled:opacity-50 disabled:cursor-not-allowed flex items-center justify-center space-x-2"
          >
            {isVerifying ? (
              <>
                <span className="animate-spin">⟳</span>
                <span>Processing Verification...</span>
              </>
            ) : (
              <span>{isWalletVerified ? 'Sign & Update Canonical Wallet' : 'Sign & Verify Wallet'}</span>
            )}
          </button>

          {!connectedAddress && (
            <p className="text-xs text-gray-400 self-center">
              Connect your MetaMask wallet above to enable verification.
            </p>
          )}

          {connectedAddress && currentChainId !== targetChainId && (
            <p className="text-xs text-amber-400 self-center">
              Switch network to {getNetworkName(targetChainId)} to enable verification.
            </p>
          )}
        </div>
      </div>
    </div>
  );
}
