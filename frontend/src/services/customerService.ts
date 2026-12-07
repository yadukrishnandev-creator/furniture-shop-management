import { apiClient } from './apiClient';
import { API_ENDPOINTS } from '../config/endpoints';
import { Customer, CustomerPayload, SaleOrder } from '../types';
import { isPreviewMode, mockCustomers, mockSales } from './mockData';

export const customerService = {
  async getAll(search?: string): Promise<Customer[]> {
    if (isPreviewMode()) {
      const q = search?.trim().toLowerCase() || '';
      return mockCustomers.filter(
        (c) =>
          !q ||
          c.fullName.toLowerCase().includes(q) ||
          c.email.toLowerCase().includes(q) ||
          c.phone.toLowerCase().includes(q)
      );
    }
    const response = await apiClient.get<Customer[]>(API_ENDPOINTS.CUSTOMERS.BASE, {
      params: search ? { search } : undefined,
    });
    return response.data;
  },

  async create(payload: CustomerPayload): Promise<Customer> {
    if (isPreviewMode()) {
      const created: Customer = {
        ...payload,
        id: Math.max(0, ...mockCustomers.map((c) => c.id)) + 1,
        totalOrders: 0,
        totalSpent: 0,
        createdAt: new Date().toISOString(),
      };
      mockCustomers.unshift(created);
      return created;
    }
    const response = await apiClient.post<Customer>(API_ENDPOINTS.CUSTOMERS.BASE, payload);
    return response.data;
  },

  async update(id: number, payload: CustomerPayload): Promise<Customer> {
    if (isPreviewMode()) {
      const idx = mockCustomers.findIndex((c) => c.id === id);
      if (idx !== -1) {
        mockCustomers[idx] = { ...mockCustomers[idx], ...payload };
        return mockCustomers[idx];
      }
      throw new Error('Customer not found in preview data');
    }
    const response = await apiClient.put<Customer>(
      API_ENDPOINTS.CUSTOMERS.BY_ID(id),
      payload
    );
    return response.data;
  },

  async getPurchaseHistory(customerId: number): Promise<SaleOrder[]> {
    if (isPreviewMode()) {
      return mockSales.filter((s) => s.customerId === customerId);
    }
    const response = await apiClient.get<SaleOrder[]>(
      API_ENDPOINTS.CUSTOMERS.PURCHASES(customerId)
    );
    return response.data;
  },
};
