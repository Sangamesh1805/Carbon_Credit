import axios from 'axios';

/**
 * Axios instance pre-configured for the Carbon Credit Platform API.
 *
 * In development, Vite proxies /api requests to http://localhost:8080.
 * In production, set VITE_API_URL to the backend URL.
 */
const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL || '/api',
  headers: {
    'Content-Type': 'application/json',
  },
});

// Request interceptor — attach JWT token if present and normalize URL prefix
api.interceptors.request.use((config) => {
  const token = localStorage.getItem('token');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  if (config.url && config.url.startsWith('/api/') && (config.baseURL === '/api' || config.baseURL?.endsWith('/api'))) {
    config.url = config.url.substring(4);
  }
  return config;
});

// Response interceptor — handle 401 globally
api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401) {
      localStorage.removeItem('token');
      // Redirect to login will be handled by the auth context later
    }
    return Promise.reject(error);
  }
);

export default api;
