import axiosInstance from './axios';

// =================== Companies ===================

export async function getAdminCompanies(page = 0, size = 10, status = '', search = '') {
  let url = `/admin/companies?page=${page}&size=${size}`;
  if (status) url += `&status=${encodeURIComponent(status)}`;
  if (search) url += `&search=${encodeURIComponent(search)}`;
  const response = await axiosInstance.get(url);
  return response.data;
}

export async function getAdminCompany(id) {
  const response = await axiosInstance.get(`/admin/companies/${id}`);
  return response.data;
}

export async function createAdminCompany(data) {
  const response = await axiosInstance.post('/admin/companies', data);
  return response.data;
}

export async function updateAdminCompany(id, data) {
  const response = await axiosInstance.put(`/admin/companies/${id}`, data);
  return response.data;
}

export async function updateAdminCompanyStatus(id, status) {
  const response = await axiosInstance.patch(`/admin/companies/${id}/status`, { status });
  return response.data;
}

// =================== Company Users ===================

export async function getAdminCompanyUsers(companyId, page = 0, size = 10) {
  const response = await axiosInstance.get(`/admin/companies/${companyId}/users?page=${page}&size=${size}`);
  return response.data;
}

export async function createAdminCompanyUser(companyId, data) {
  const response = await axiosInstance.post(`/admin/companies/${companyId}/users`, data);
  return response.data;
}

export async function updateAdminCompanyUserStatus(companyId, userId, enabled) {
  const response = await axiosInstance.patch(`/admin/companies/${companyId}/users/${userId}/status`, { enabled });
  return response.data;
}

// =================== Devices ===================

export async function getAdminDevices(page = 0, size = 10, companyId = '', status = '') {
  let url = `/admin/devices?page=${page}&size=${size}`;
  if (companyId) url += `&companyId=${encodeURIComponent(companyId)}`;
  if (status) url += `&status=${encodeURIComponent(status)}`;
  const response = await axiosInstance.get(url);
  return response.data;
}

export async function getAdminDevice(id) {
  const response = await axiosInstance.get(`/admin/devices/${id}`);
  return response.data;
}

export async function provisionAdminDevice(data) {
  const response = await axiosInstance.post('/admin/devices', data);
  return response.data;
}

export async function updateAdminDeviceStatus(id, status) {
  const response = await axiosInstance.patch(`/admin/devices/${id}/status`, { status });
  return response.data;
}

// =================== Emission Limits ===================

export async function getAdminEmissionLimits(companyId, page = 0, size = 10) {
  const response = await axiosInstance.get(`/admin/companies/${companyId}/emission-limits?page=${page}&size=${size}`);
  return response.data;
}

export async function createAdminEmissionLimit(companyId, data) {
  const response = await axiosInstance.post(`/admin/companies/${companyId}/emission-limits`, data);
  return response.data;
}

export async function updateAdminEmissionLimit(companyId, limitId, data) {
  const response = await axiosInstance.put(`/admin/companies/${companyId}/emission-limits/${limitId}`, data);
  return response.data;
}

// =================== Settlements ===================

export async function getAdminSettlements(page = 0, size = 10, companyId = '', year = '', month = '', status = '') {
  let url = `/admin/settlements?page=${page}&size=${size}`;
  if (companyId) url += `&companyId=${encodeURIComponent(companyId)}`;
  if (year) url += `&year=${encodeURIComponent(year)}`;
  if (month) url += `&month=${encodeURIComponent(month)}`;
  if (status) url += `&status=${encodeURIComponent(status)}`;
  const response = await axiosInstance.get(url);
  return response.data;
}

export async function getAdminSettlement(id) {
  const response = await axiosInstance.get(`/admin/settlements/${id}`);
  return response.data;
}

export async function triggerAdminSettlement(companyId, year, month) {
  const response = await axiosInstance.post(`/admin/settlements/${companyId}/${year}/${month}`);
  return response.data;
}

export async function triggerAdminDemoSettlement(companyId, year, month) {
  const response = await axiosInstance.post(`/admin/settlements/demo`, { companyId, year, month });
  return response.data;
}

// =================== Blockchain Transactions ===================

export async function getAdminBlockchainTx(page = 0, size = 10, companyId = '', status = '') {
  let url = `/admin/blockchain/transactions?page=${page}&size=${size}`;
  if (companyId) url += `&companyId=${encodeURIComponent(companyId)}`;
  if (status) url += `&status=${encodeURIComponent(status)}`;
  const response = await axiosInstance.get(url);
  return response.data;
}

export async function getAdminBlockchainTxByHash(txHash) {
  const response = await axiosInstance.get(`/admin/blockchain/transactions/${txHash}`);
  return response.data;
}

// =================== Credit Transactions ===================

export async function getAdminCreditTx(page = 0, size = 10, companyId = '', type = '') {
  let url = `/admin/credit-transactions?page=${page}&size=${size}`;
  if (companyId) url += `&companyId=${encodeURIComponent(companyId)}`;
  if (type) url += `&type=${encodeURIComponent(type)}`;
  const response = await axiosInstance.get(url);
  return response.data;
}

export async function getAdminCreditTxById(id) {
  const response = await axiosInstance.get(`/admin/credit-transactions/${id}`);
  return response.data;
}

// =================== Dashboard ===================

export async function getAdminDashboardStats() {
  const response = await axiosInstance.get('/admin/dashboard');
  return response.data;
}
