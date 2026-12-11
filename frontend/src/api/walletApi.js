import api from './axios';

/**
 * Wallet API client for company wallet challenge and verification.
 * Authentication JWT is automatically attached via axios interceptors.
 * Company identity is strictly resolved on the backend from the JWT.
 */

/**
 * Fetches the currently authenticated company's profile and verified wallet details.
 * @returns {Promise<Object>} Company wallet info { companyId, companyName, walletAddress, walletVerified, ... }
 */
export async function getCompanyWallet() {
  const response = await api.get('/company/wallet');
  return response.data;
}

/**
 * Requests a new cryptographically random wallet verification challenge nonce.
 * @returns {Promise<Object>} Challenge info { challenge, expiresAt, message }
 */
export async function requestWalletChallenge() {
  const response = await api.post('/company/wallet/challenge');
  return response.data;
}

/**
 * Submits the claimed Ethereum wallet address and EIP-191 personal signature for verification.
 * @param {Object} payload
 * @param {string} payload.walletAddress - 0x-prefixed 40 hex char Ethereum address
 * @param {string} payload.signature - 0x-prefixed 130 hex char signature
 * @returns {Promise<Object>} Updated company wallet info
 */
export async function verifyCompanyWallet({ walletAddress, signature }) {
  const response = await api.post('/company/wallet/verify', {
    walletAddress,
    signature,
  });
  return response.data;
}
