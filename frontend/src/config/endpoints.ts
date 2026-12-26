const API_PREFIX = import.meta.env.VITE_API_PREFIX || '/api';

export const API_ENDPOINTS = {
  AUTH: {
    LOGIN: `${API_PREFIX}/auth/login`,
    LOGOUT: `${API_PREFIX}/auth/logout`,
    ME: `${API_PREFIX}/auth/me`,
    CSRF: `${API_PREFIX}/csrf`,
  },
  DASHBOARD: {
    SUMMARY: `${API_PREFIX}/dashboard/summary`,
  },
  BRANCHES: {
    BASE: `${API_PREFIX}/branches`,
    BY_ID: (id: number) => `${API_PREFIX}/branches/${id}`,
    STATUS: (id: number) => `${API_PREFIX}/branches/${id}/status`,
  },
  USERS: {
    BASE: `${API_PREFIX}/users`,
    BY_ID: (id: number) => `${API_PREFIX}/users/${id}`,
    STATUS: (id: number) => `${API_PREFIX}/users/${id}/status`,
  },
  PRODUCTS: {
    BASE: `${API_PREFIX}/products`,
    BY_ID: (id: number) => `${API_PREFIX}/products/${id}`,
    BRANCH_ASSIGNMENT: (productId: number, branchId: number) =>
      `${API_PREFIX}/products/${productId}/branches/${branchId}`,
    CATEGORIES: `${API_PREFIX}/products/categories`,
  },
  INVENTORY: {
    BASE: `${API_PREFIX}/inventory`,
    BY_MATERIAL_ID: (materialId: number) => `${API_PREFIX}/inventory/${materialId}`,
    ADJUST: `${API_PREFIX}/inventory/adjust`,
    ISSUE: `${API_PREFIX}/inventory/issue`,
    LOW_STOCK: `${API_PREFIX}/inventory/low-stock`,
    TRANSACTIONS: `${API_PREFIX}/inventory/transactions`,
    PRODUCTS: {
      STOCK: (productId: number) =>
        `${API_PREFIX}/inventory/products/${productId}`,
      TRANSACTIONS: `${API_PREFIX}/inventory/products/transactions`,
      STOCK_IN: `${API_PREFIX}/inventory/products/stock-in`,
      STOCK_OUT: `${API_PREFIX}/inventory/products/stock-out`,
      ADJUST: `${API_PREFIX}/inventory/products/adjust`,
    },
  },
  CUSTOMERS: {
    BASE: `${API_PREFIX}/customers`,
    BY_ID: (id: number) => `${API_PREFIX}/customers/${id}`,
    PURCHASES: (id: number) => `${API_PREFIX}/customers/${id}/purchases`,
  },
  SALES: {
    BASE: `${API_PREFIX}/sales`,
    BY_ID: (id: number) => `${API_PREFIX}/sales/${id}`,
  },
  REPORTS: {
    DAILY_SALES: `${API_PREFIX}/reports/sales/daily`,
    MONTHLY_SALES: `${API_PREFIX}/reports/sales/monthly`,
    BRANCH_SALES: `${API_PREFIX}/reports/sales/by-branch`,
    INVENTORY: `${API_PREFIX}/reports/inventory`,
  },
} as const;
