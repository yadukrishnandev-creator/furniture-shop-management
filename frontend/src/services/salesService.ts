import { apiClient } from './apiClient';
import { API_ENDPOINTS } from '../config/endpoints';
import { CreateSaleOrderPayload, SaleOrder } from '../types';
import {
  isPreviewMode,
  mockBranches,
  mockCustomers,
  mockProducts,
  mockSales,
} from './mockData';

export const salesService = {
  async getAll(params?: { branchId?: number | ''; search?: string }): Promise<SaleOrder[]> {
    if (isPreviewMode()) {
      const q = params?.search?.trim().toLowerCase() || '';
      return mockSales.filter((s) => {
        const matchBranch = !params?.branchId || s.branchId === Number(params.branchId);
        const matchSearch =
          !q ||
          s.invoiceNumber.toLowerCase().includes(q) ||
          s.customerName.toLowerCase().includes(q);
        return matchBranch && matchSearch;
      });
    }
    const response = await apiClient.get<SaleOrder[]>(API_ENDPOINTS.SALES.BASE, { params });
    return response.data;
  },

  async create(payload: CreateSaleOrderPayload): Promise<SaleOrder> {
    if (isPreviewMode()) {
      const customer = mockCustomers.find((c) => c.id === payload.customerId);
      const branch = mockBranches.find((b) => b.id === payload.branchId);
      const items = payload.items.map((item, index) => {
        const prod = mockProducts.find((p) => p.id === item.productId);
        const lineTotal = Math.max(0, item.quantity * item.unitPrice - item.discount);
        return {
          id: index + 1,
          productId: item.productId,
          productSku: prod?.sku || 'SKU',
          productName: prod?.name || 'Furniture Item',
          quantity: item.quantity,
          unitPrice: item.unitPrice,
          discount: item.discount,
          lineTotal,
        };
      });

      const subtotal = items.reduce((sum, i) => sum + i.lineTotal, 0);
      const taxable = Math.max(0, subtotal - payload.discountAmount);
      const taxAmount = Number(((taxable * payload.taxRatePercent) / 100).toFixed(2));
      const totalAmount = Number((taxable + taxAmount).toFixed(2));
      const nextId = Math.max(100, ...mockSales.map((s) => s.id)) + 1;

      const created: SaleOrder = {
        id: nextId,
        invoiceNumber: `INV-2026-0${nextId}`,
        customerId: payload.customerId,
        customerName: customer?.fullName || 'Walk-in Customer',
        customerPhone: customer?.phone,
        branchId: payload.branchId,
        branchName: branch?.name || 'Main Branch',
        items,
        subtotal,
        discountAmount: payload.discountAmount,
        taxAmount,
        totalAmount,
        paymentMethod: payload.paymentMethod,
        paymentStatus: payload.paymentStatus,
        paymentReference: payload.paymentReference,
        notes: payload.notes,
        createdBy: 'Preview User',
        createdAt: new Date().toISOString(),
      };
      mockSales.unshift(created);
      return created;
    }

    const response = await apiClient.post<SaleOrder>(API_ENDPOINTS.SALES.BASE, payload);
    return response.data;
  },
};
