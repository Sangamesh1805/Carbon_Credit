import api from './axios';

/**
 * Company API module for fetching emission summaries, readings,
 * IoT devices, settlement records, and company profile.
 */

export async function loginUser(email, password) {
  const response = await api.post('/auth/login', { email, password });
  return response.data;
}

export async function getCompanyEmissionsSummary() {
  const response = await api.get('/company/emissions/summary');
  return response.data;
}

export async function getCompanyEmissionReadings({
  status,
  deviceId,
  startDate,
  endDate,
  page = 0,
  size = 20,
  sort = 'timestamp,desc',
} = {}) {
  const params = { page, size, sort };
  if (status && status !== 'ALL') params.status = status;
  if (deviceId && deviceId !== 'ALL') params.deviceId = deviceId;
  if (startDate) params.startDate = startDate;
  if (endDate) params.endDate = endDate;

  const response = await api.get('/company/emissions/readings', { params });
  return response.data;
}

export async function getCompanyDevices() {
  const response = await api.get('/company/devices');
  return response.data;
}

export async function getCompanySettlements(page = 0, size = 10) {
  const response = await api.get('/company/settlements', {
    params: { page, size, sort: 'createdAt,desc' },
  });
  return response.data;
}

export async function getCompanySettlement(id) {
  const response = await api.get(`/company/settlements/${id}`);
  return response.data;
}

export async function getCompanyProfile() {
  const response = await api.get('/company/profile');
  return response.data;
}
