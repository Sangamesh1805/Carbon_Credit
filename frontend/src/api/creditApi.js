import axiosInstance from './axios';

/**
 * Fetch company credit account balances, totals, and verified wallet.
 */
export async function getCompanyCredits() {
  const response = await axiosInstance.get('/api/company/credits');
  return response.data;
}

/**
 * Fetch paginated credit transaction history for the authenticated company.
 */
export async function getCreditTransactions(page = 0, size = 10) {
  const response = await axiosInstance.get(`/api/company/credits/transactions?page=${page}&size=${size}`);
  return response.data;
}

/**
 * Submit MetaMask-signed credit transfer transaction hash for backend verification and accounting.
 */
export async function transferCredits({ recipientWallet, amount, txHash }) {
  const response = await axiosInstance.post('/api/company/credits/transfer', {
    recipientWallet,
    amount,
    txHash,
  });
  return response.data;
}

/**
 * Submit MetaMask-signed credit retirement transaction hash for backend verification,
 * totalRetired accounting update, and optional deficit settlement resolution.
 */
export async function retireCredits({ amount, settlementId, txHash }) {
  const response = await axiosInstance.post('/api/company/credits/retire', {
    amount,
    settlementId: settlementId || null,
    txHash,
  });
  return response.data;
}

/**
 * Fetch company monthly settlements to identify unresolved deficit settlements.
 */
export async function getCompanySettlements() {
  const response = await axiosInstance.get('/api/company/settlements?page=0&size=50');
  return response.data;
}
