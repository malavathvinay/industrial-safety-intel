import axios from 'axios';

const API_BASE = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api';

export const api = axios.create({
  baseURL: API_BASE,
});

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('token');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

// --- Auth ---
export const login = (username, password) =>
  api.post('/auth/login', { username, password });

export const register = (username, password, fullName, role = 'SUPERVISOR') =>
  api.post('/auth/register', { username, password, fullName, role });

// --- Zones ---
export const getZones = () => api.get('/zones');

// --- Sensors ---
export const getLatestReadingsForZone = (zoneId) =>
  api.get(`/sensors/zone/${zoneId}/latest`);

export const getReadingsRangeForZone = (zoneId, start, end) =>
  api.get(`/sensors/zone/${zoneId}/range`, { params: { start, end } });

// --- Permits ---
export const getAllPermits = () => api.get('/permits');
export const getActivePermits = () => api.get('/permits/active');
export const evaluateNewPermit = (payload) => api.post('/permits/evaluate', payload);
export const monitorPermit = (permitId, asOf) =>
  api.post(`/permits/${permitId}/monitor`, null, { params: asOf ? { asOf } : {} });
export const getPermitVerdictHistory = (permitId) =>
  api.get(`/permits/${permitId}/verdict-history`);

// --- Risk Events ---
export const getAllRiskEvents = () => api.get('/risk-events');
export const getRiskEventsByZone = (zoneId) => api.get(`/risk-events/zone/${zoneId}`);
export const getUnacknowledgedRiskEvents = () => api.get('/risk-events/unacknowledged');
export const acknowledgeRiskEvent = (riskEventId, userId) =>
  api.put(`/risk-events/${riskEventId}/acknowledge`, null, { params: { userId } });

// --- Impact Metrics ---
export const getImpactMetrics = () => api.get('/impact-metrics');
