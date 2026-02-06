import axios from 'axios';

const API_BASE_URL = import.meta.env.VITE_API_URL || 'http://localhost:8080/api';

const api = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    'Content-Type': 'application/json',
  },
});

// Add token to requests
api.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('token');
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error)
);

// Handle auth errors
api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401 || error.response?.status === 403) {
      localStorage.removeItem('token');
      localStorage.removeItem('user');
      window.location.href = '/login';
    }
    return Promise.reject(error);
  }
);

// Auth APIs
export const authAPI = {
  register: (email, password, role = 'editor') =>
    api.post('/auth/register', { email, password, role }),
  
  login: (email, password) =>
    api.post('/auth/login', { email, password }),
  
  getCurrentUser: () =>
    api.get('/auth/me'),
};

// Reconciliation APIs
export const reconciliationAPI = {
  uploadLedger: (file) => {
    const formData = new FormData();
    formData.append('file', file);
    return api.post('/reconciliation/upload/ledger', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    });
  },
  
  uploadStatement: (file) => {
    const formData = new FormData();
    formData.append('file', file);
    return api.post('/reconciliation/upload/statement', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    });
  },
  
  reconcile: () =>
    api.post('/reconciliation/reconcile'),
  
  getInvoices: (status = null) =>
    api.get('/reconciliation/invoices', { params: { status } }),
  
  getTransactions: (status = null, type = null) =>
    api.get('/reconciliation/transactions', { params: { status, type } }),
  
  getResults: () =>
    api.get('/reconciliation/results'),
  
  manualLink: (invoiceId, transactionId, reason) =>
    api.post('/reconciliation/manual-link', { invoiceId, transactionId, reason }),
  
  manualUnlink: (invoiceId, transactionId, reason) =>
    api.post('/reconciliation/manual-unlink', { invoiceId, transactionId, reason }),
  
  getAuditLogs: () =>
    api.get('/reconciliation/audit-logs'),
  
  exportReconciliation: () =>
    api.get('/reconciliation/export/reconciliation', { responseType: 'blob' }),
  
  exportExceptions: () =>
    api.get('/reconciliation/export/exceptions', { responseType: 'blob' }),
  
  exportAuditLog: () =>
    api.get('/reconciliation/export/audit-log', { responseType: 'blob' }),
  
  exportSummary: () =>
    api.get('/reconciliation/export/summary', { responseType: 'blob' }),
  
  clearData: () =>
    api.delete('/reconciliation/clear-data'),
};

export default api;
