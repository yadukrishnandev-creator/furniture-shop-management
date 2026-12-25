import { apiClient } from './apiClient';
import { API_ENDPOINTS } from '../config/endpoints';
import {
  InventoryAdjustmentPayload,
  InventoryItem,
  InventoryTransaction,
  InventoryTransactionType,
  MaterialIssuePayload,
  PageResponse,
} from '../types';
import { isPreviewMode, mockInventory, mockInventoryTransactions } from './mockData';

const DEFAULT_PAGE_SIZE = 10;

export interface InventoryPageParams {
  branchId?: number;
  page?: number;
  size?: number;
}

export interface TransactionFilters extends InventoryPageParams {
  materialId?: number;
  transactionType?: InventoryTransactionType;
  fromDate?: string;
  toDate?: string;
}

function pageOf<T>(rows: T[], page = 0, size = DEFAULT_PAGE_SIZE): PageResponse<T> {
  const start = page * size;
  const content = rows.slice(start, start + size);
  const totalPages = Math.ceil(rows.length / size);
  return {
    content,
    totalElements: rows.length,
    totalPages,
    number: page,
    size,
    first: page === 0,
    last: page >= totalPages - 1,
  };
}

function previewMovement(
  branchId: number,
  materialId: number,
  quantity: number,
  transactionType: InventoryTransactionType,
  reason: string | null,
  referenceType: string | null,
  referenceId: number | null
): InventoryTransaction {
  const material = mockInventory.find(
    (item) => item.branchId === branchId && item.materialId === materialId
  );
  if (!material) throw new Error('Material not found in the selected branch.');

  const previousStock = material.stock;
  const newStock =
    transactionType === 'STOCK_OUT' || (transactionType === 'ADJUSTMENT' && quantity < 0)
      ? previousStock - Math.abs(quantity)
      : previousStock + Math.abs(quantity);
  if (newStock < 0) throw new Error('Insufficient stock.');

  material.stock = newStock;
  const transaction: InventoryTransaction = {
    id: Math.max(0, ...mockInventoryTransactions.map((item) => item.id)) + 1,
    branchId,
    materialId,
    transactionType,
    quantity: Math.abs(quantity),
    previousStock,
    newStock,
    referenceType,
    referenceId,
    reason,
    createdAt: new Date().toISOString(),
  };
  mockInventoryTransactions.unshift(transaction);
  return transaction;
}

export const inventoryService = {
  async getStock(params: InventoryPageParams = {}): Promise<PageResponse<InventoryItem>> {
    if (isPreviewMode()) {
      const rows = mockInventory.filter(
        (item) => params.branchId == null || item.branchId === params.branchId
      );
      return pageOf(rows, params.page, params.size);
    }
    const response = await apiClient.get<PageResponse<InventoryItem>>(
      API_ENDPOINTS.INVENTORY.BASE,
      { params }
    );
    return response.data;
  },

  async getMaterial(
    materialId: number,
    branchId?: number
  ): Promise<InventoryItem> {
    if (isPreviewMode()) {
      const material = mockInventory.find(
        (item) =>
          item.materialId === materialId &&
          (branchId == null || item.branchId === branchId)
      );
      if (!material) throw new Error('Material not found in the selected branch.');
      return material;
    }
    const response = await apiClient.get<InventoryItem>(
      API_ENDPOINTS.INVENTORY.BY_MATERIAL_ID(materialId),
      { params: branchId == null ? undefined : { branchId } }
    );
    return response.data;
  },

  async getLowStock(params: InventoryPageParams = {}): Promise<PageResponse<InventoryItem>> {
    if (isPreviewMode()) {
      const rows = mockInventory.filter(
        (item) =>
          item.stock <= item.reorderLevel &&
          (params.branchId == null || item.branchId === params.branchId)
      );
      return pageOf(rows, params.page, params.size);
    }
    const response = await apiClient.get<PageResponse<InventoryItem>>(
      API_ENDPOINTS.INVENTORY.LOW_STOCK,
      { params }
    );
    return response.data;
  },

  async getTransactions(
    filters: TransactionFilters = {}
  ): Promise<PageResponse<InventoryTransaction>> {
    if (isPreviewMode()) {
      const rows = mockInventoryTransactions.filter((transaction) => {
        const sameBranch =
          filters.branchId == null || transaction.branchId === filters.branchId;
        const sameMaterial =
          filters.materialId == null || transaction.materialId === filters.materialId;
        const sameType =
          filters.transactionType == null ||
          transaction.transactionType === filters.transactionType;
        const onOrAfter =
          !filters.fromDate ||
          (transaction.createdAt != null &&
            transaction.createdAt.slice(0, 10) >= filters.fromDate);
        const onOrBefore =
          !filters.toDate ||
          (transaction.createdAt != null &&
            transaction.createdAt.slice(0, 10) <= filters.toDate);
        return sameBranch && sameMaterial && sameType && onOrAfter && onOrBefore;
      });
      return pageOf(rows, filters.page, filters.size);
    }
    const response = await apiClient.get<PageResponse<InventoryTransaction>>(
      API_ENDPOINTS.INVENTORY.TRANSACTIONS,
      { params: filters }
    );
    return response.data;
  },

  async adjustStock(payload: InventoryAdjustmentPayload): Promise<InventoryTransaction> {
    if (isPreviewMode()) {
      return previewMovement(
        payload.branchId,
        payload.materialId,
        payload.quantityChange,
        'ADJUSTMENT',
        payload.reason,
        'MANUAL_ADJUSTMENT',
        null
      );
    }
    const response = await apiClient.post<InventoryTransaction>(
      API_ENDPOINTS.INVENTORY.ADJUST,
      payload
    );
    return response.data;
  },

  async issueMaterial(payload: MaterialIssuePayload): Promise<InventoryTransaction> {
    if (isPreviewMode()) {
      return previewMovement(
        payload.branchId,
        payload.materialId,
        payload.quantity,
        'STOCK_OUT',
        null,
        null,
        null
      );
    }
    const response = await apiClient.post<InventoryTransaction>(
      API_ENDPOINTS.INVENTORY.ISSUE,
      payload
    );
    return response.data;
  },
};
