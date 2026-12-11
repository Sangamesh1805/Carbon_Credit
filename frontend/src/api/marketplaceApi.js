import api from './axios';

/**
 * Browses active listings from other companies (paginated).
 */
export const browseMarketplace = async (page = 0, size = 12) => {
  const response = await api.get('/api/company/marketplace', {
    params: { page, size },
  });
  return response.data;
};

/**
 * Retrieves the current company's own listings with optional status filtering.
 */
export const getMyListings = async (page = 0, size = 12, status = null) => {
  const params = { page, size };
  if (status && status !== 'ALL') {
    params.status = status;
  }
  const response = await api.get('/api/company/marketplace/listings', { params });
  return response.data;
};

/**
 * Retrieves details for a specific listing by database ID.
 */
export const getListing = async (id) => {
  const response = await api.get(`/api/company/marketplace/listings/${id}`);
  return response.data;
};

/**
 * Confirms listing creation on-chain and activates the marketplace listing.
 */
export const createListing = async (payload) => {
  const response = await api.post('/api/company/marketplace/listings', payload);
  return response.data;
};

/**
 * Confirms a purchase on-chain and updates credit accounting.
 */
export const confirmPurchase = async (payload) => {
  const response = await api.post('/api/company/marketplace/purchases/confirm', payload);
  return response.data;
};

/**
 * Confirms cancellation of an active listing on-chain and refunds escrowed CCT.
 */
export const cancelListing = async (id, payload) => {
  const response = await api.post(`/api/company/marketplace/listings/${id}/cancel`, payload);
  return response.data;
};

/**
 * Confirms expiration processing of a listing on-chain and refunds escrowed CCT.
 */
export const expireListing = async (id, payload) => {
  const response = await api.post(`/api/company/marketplace/listings/${id}/expire`, payload);
  return response.data;
};
