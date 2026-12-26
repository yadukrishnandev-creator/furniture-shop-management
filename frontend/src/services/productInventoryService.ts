import { apiClient } from './apiClient';
import { API_ENDPOINTS } from '../config/endpoints';
import {
  Branch,
  PageResponse,
  ProductInventoryFilters,
  ProductInventoryMovement,
  ProductStock,
  ProductStockAdjustmentPayload,
  ProductStockInPayload,
  ProductStockOutPayload,
  ProductBranchAssignment,
} from '../types';
import { isPreviewMode, mockBranches, mockProducts } from './mockData';

const previewQuantities = new Map<string, number>(
  mockProducts.map((product) => [
    `${1}:${product.id}`,
    product.totalStock ?? 0,
  ])
);
const previewMovements: ProductInventoryMovement[] = [];
let nextPreviewMovementId = 1;

const previewKey = (branchId: number, productId: number) => `${branchId}:${productId}`;

export function assignProductToPreviewBranch(
  productId: number,
  branchId: number
): ProductBranchAssignment {
  const key = previewKey(branchId, productId);
  if (previewQuantities.has(key)) {
    throw new Error('Product is already assigned to this branch');
  }
  previewQuantities.set(key, 0);
  const now = new Date().toISOString();
  return {
    branchId,
    productId,
    quantity: 0,
    version: 0,
    createdAt: now,
    updatedAt: now,
  };
}

export function getPreviewProductQuantity(
  productId: number,
  branchId: number
): number | null {
  return previewQuantities.get(previewKey(branchId, productId)) ?? null;
}

export const productInventoryService = {
  async getStock(productId: number, branchId: number): Promise<ProductStock> {
    if (isPreviewMode()) {
      const product = mockProducts.find((item) => item.id === productId);
      const branch = mockBranches.find((item) => item.id === branchId);
      const quantity = previewQuantities.get(previewKey(branchId, productId));
      if (!product || !branch || quantity === undefined) {
        throw new Error('Product is not assigned to the selected preview branch');
      }
      return {
        branchId,
        branchCode: branch.code,
        branchName: branch.name,
        productId,
        sku: product.sku,
        name: product.name,
        category: product.category as ProductStock['category'],
        quantity,
        active: product.active,
      };
    }
    const response = await apiClient.get<ProductStock>(
      API_ENDPOINTS.INVENTORY.PRODUCTS.STOCK(productId),
      { params: { branchId } }
    );
    return response.data;
  },

  async getTransactions(
    filters: ProductInventoryFilters
  ): Promise<PageResponse<ProductInventoryMovement>> {
    if (isPreviewMode()) {
      let rows = previewMovements.filter((movement) => {
        const movementDate = movement.createdAt?.slice(0, 10) ?? '';
        return movement.branchId === filters.branchId
          && (!filters.productId || movement.productId === filters.productId)
          && (!filters.transactionType
            || movement.transactionType === filters.transactionType)
          && (!filters.fromDate || movementDate >= filters.fromDate)
          && (!filters.toDate || movementDate <= filters.toDate);
      });
      rows = [...rows].sort((left, right) =>
        (right.createdAt ?? '').localeCompare(left.createdAt ?? '')
        || right.id - left.id
      );
      const page = filters.page ?? 0;
      const size = filters.size ?? 10;
      const content = rows.slice(page * size, (page + 1) * size);
      return {
        content,
        totalElements: rows.length,
        totalPages: Math.ceil(rows.length / size),
        number: page,
        size,
        first: page === 0,
        last: page + 1 >= Math.ceil(rows.length / size),
      };
    }
    const response = await apiClient.get<PageResponse<ProductInventoryMovement>>(
      API_ENDPOINTS.INVENTORY.PRODUCTS.TRANSACTIONS,
      { params: filters }
    );
    return response.data;
  },

  async stockIn(payload: ProductStockInPayload): Promise<ProductInventoryMovement> {
    if (isPreviewMode()) {
      return previewMovement(
        payload.branchId,
        payload.productId,
        payload.quantity,
        'STOCK_IN',
        payload.referenceType,
        payload.referenceId
      );
    }
    const response = await apiClient.post<ProductInventoryMovement>(
      API_ENDPOINTS.INVENTORY.PRODUCTS.STOCK_IN,
      payload
    );
    return response.data;
  },

  async stockOut(payload: ProductStockOutPayload): Promise<ProductInventoryMovement> {
    if (isPreviewMode()) {
      return previewMovement(
        payload.branchId,
        payload.productId,
        payload.quantity,
        'STOCK_OUT',
        payload.referenceType,
        payload.referenceId
      );
    }
    const response = await apiClient.post<ProductInventoryMovement>(
      API_ENDPOINTS.INVENTORY.PRODUCTS.STOCK_OUT,
      payload
    );
    return response.data;
  },

  async adjust(
    payload: ProductStockAdjustmentPayload
  ): Promise<ProductInventoryMovement> {
    if (isPreviewMode()) {
      return previewMovement(
        payload.branchId,
        payload.productId,
        Math.abs(payload.quantityChange),
        'ADJUSTMENT',
        null,
        null,
        payload.reason,
        Math.sign(payload.quantityChange)
      );
    }
    const response = await apiClient.post<ProductInventoryMovement>(
      API_ENDPOINTS.INVENTORY.PRODUCTS.ADJUST,
      payload
    );
    return response.data;
  },
};

function previewMovement(
  branchId: number,
  productId: number,
  quantity: number,
  transactionType: ProductInventoryMovement['transactionType'],
  referenceType: ProductInventoryMovement['referenceType'],
  referenceId: number | null,
  reason: string | null = null,
  direction = transactionType === 'STOCK_OUT' ? -1 : 1
): ProductInventoryMovement {
  const key = previewKey(branchId, productId);
  const product = mockProducts.find((item) => item.id === productId);
  const branch: Branch | undefined = mockBranches.find((item) => item.id === branchId);
  const previousStock = previewQuantities.get(key);
  if (!product || !branch || previousStock === undefined) {
    throw new Error('Product is not assigned to the selected preview branch');
  }
  if (!product.active && transactionType !== 'STOCK_OUT') {
    throw new Error('Inactive products cannot receive stock or be adjusted');
  }
  const existing = referenceId === null
    ? undefined
    : previewMovements.find((movement) =>
      movement.branchId === branchId
      && movement.productId === productId
      && movement.referenceType === referenceType
      && movement.referenceId === referenceId
    );
  if (existing) {
    if (existing.transactionType === transactionType
        && existing.quantity === quantity
        && existing.reason === reason) return existing;
    throw new Error('This business reference was already used with another payload');
  }
  const newStock = previousStock + direction * quantity;
  if (!Number.isSafeInteger(newStock) || newStock < 0) {
    throw new Error(newStock < 0 ? 'Insufficient Product stock' : 'Product stock exceeds the supported range');
  }
  previewQuantities.set(key, newStock);
  const movement: ProductInventoryMovement = {
    id: nextPreviewMovementId++,
    branchId,
    productId,
    productName: product.name,
    transactionType,
    quantity,
    previousStock,
    newStock,
    referenceType,
    referenceId,
    reason,
    createdBy: 'preview.user',
    createdAt: new Date().toISOString(),
  };
  previewMovements.unshift(movement);
  return movement;
}
