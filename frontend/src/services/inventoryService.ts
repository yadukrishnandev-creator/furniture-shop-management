import { apiClient } from './apiClient';
import { API_ENDPOINTS } from '../config/endpoints';
import {
  InventoryItem,
  InventoryTransaction,
  StockAdjustmentPayload,
} from '../types';
import {
  isPreviewMode,
  mockBranches,
  mockInventory,
  mockInventoryTransactions,
  mockProducts,
} from './mockData';

export const inventoryService = {
  async getStock(params?: {
    branchId?: number | '';
    lowStockOnly?: boolean;
    search?: string;
  }): Promise<InventoryItem[]> {
    if (isPreviewMode()) {
      const q = params?.search?.trim().toLowerCase() || '';
      return mockInventory.filter((item) => {
        const matchBranch = !params?.branchId || item.branchId === Number(params.branchId);
        const matchLow = !params?.lowStockOnly || item.quantity <= item.reorderLevel;
        const matchSearch =
          !q ||
          item.productName.toLowerCase().includes(q) ||
          item.productSku.toLowerCase().includes(q);
        return matchBranch && matchLow && matchSearch;
      });
    }
    const response = await apiClient.get<InventoryItem[]>(API_ENDPOINTS.INVENTORY.BASE, {
      params,
    });
    return response.data;
  },

  async adjustStock(payload: StockAdjustmentPayload): Promise<InventoryItem> {
    if (isPreviewMode()) {
      const existing = mockInventory.find(
        (i) => i.branchId === payload.branchId && i.productId === payload.productId
      );
      const product = mockProducts.find((p) => p.id === payload.productId);
      const branch = mockBranches.find((b) => b.id === payload.branchId);

      const previousQuantity = existing ? existing.quantity : 0;
      const newQuantity = Math.max(0, previousQuantity + payload.quantityChange);

      mockInventoryTransactions.unshift({
        id: Math.max(0, ...mockInventoryTransactions.map((t) => t.id)) + 1,
        productId: payload.productId,
        productSku: product?.sku || 'SKU',
        productName: product?.name || 'Product',
        branchId: payload.branchId,
        branchName: branch?.name || 'Branch',
        type: payload.type,
        quantityChange: payload.quantityChange,
        previousQuantity,
        newQuantity,
        reason: payload.reason,
        performedBy: 'Preview User',
        createdAt: new Date().toISOString(),
      });

      if (existing) {
        existing.quantity = newQuantity;
        existing.updatedAt = new Date().toISOString();
        return existing;
      }

      const created: InventoryItem = {
        id: Math.max(0, ...mockInventory.map((i) => i.id)) + 1,
        productId: payload.productId,
        productSku: product?.sku || 'SKU',
        productName: product?.name || 'Product',
        category: product?.category || 'LIVING_ROOM',
        branchId: payload.branchId,
        branchName: branch?.name || 'Branch',
        quantity: newQuantity,
        reorderLevel: 5,
        unitPrice: product?.unitPrice || 0,
        updatedAt: new Date().toISOString(),
      };
      mockInventory.unshift(created);
      return created;
    }

    const response = await apiClient.post<InventoryItem>(
      API_ENDPOINTS.INVENTORY.ADJUST,
      payload
    );
    return response.data;
  },

  async getTransactions(branchId?: number | ''): Promise<InventoryTransaction[]> {
    if (isPreviewMode()) {
      return mockInventoryTransactions.filter(
        (t) => !branchId || t.branchId === Number(branchId)
      );
    }
    const response = await apiClient.get<InventoryTransaction[]>(
      API_ENDPOINTS.INVENTORY.TRANSACTIONS,
      { params: branchId ? { branchId } : undefined }
    );
    return response.data;
  },
};
