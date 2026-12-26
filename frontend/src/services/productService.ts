import { apiClient } from './apiClient';
import { API_ENDPOINTS } from '../config/endpoints';
import { Product, ProductBranchAssignment, ProductPayload } from '../types';
import { isPreviewMode, mockProducts } from './mockData';
import {
  assignProductToPreviewBranch,
  getPreviewProductQuantity,
} from './productInventoryService';

export const productService = {
  async getAll(params?: {
    search?: string;
    category?: string;
    branchId?: number;
  }): Promise<Product[]> {
    if (isPreviewMode()) {
      const q = params?.search?.trim().toLowerCase() || '';
      const cat = params?.category || '';
      return mockProducts.filter((p) => {
        const matchesSearch =
          !q ||
          p.name.toLowerCase().includes(q) ||
          p.sku.toLowerCase().includes(q) ||
          p.description.toLowerCase().includes(q);
        const matchesCat = !cat || p.category === cat;
        return matchesSearch && matchesCat;
      }).map((product) => params?.branchId
        ? {
            ...product,
            branchId: params.branchId,
            branchQuantity: getPreviewProductQuantity(product.id, params.branchId),
          }
        : product);
    }
    const response = await apiClient.get<Product[]>(API_ENDPOINTS.PRODUCTS.BASE, { params });
    return response.data;
  },

  async getById(id: number, branchId?: number): Promise<Product> {
    if (isPreviewMode()) {
      const product = mockProducts.find((item) => item.id === id);
      if (!product) throw new Error('Product not found in preview data');
      return branchId
        ? {
            ...product,
            branchId,
            branchQuantity: getPreviewProductQuantity(product.id, branchId),
          }
        : product;
    }
    const response = await apiClient.get<Product>(API_ENDPOINTS.PRODUCTS.BY_ID(id), {
      params: branchId ? { branchId } : undefined,
    });
    return response.data;
  },

  async create(payload: ProductPayload): Promise<Product> {
    if (isPreviewMode()) {
      const created: Product = {
        ...payload,
        id: Math.max(0, ...mockProducts.map((p) => p.id)) + 1,
        totalStock: 0,
        createdAt: new Date().toISOString(),
      };
      mockProducts.unshift(created);
      return created;
    }
    const response = await apiClient.post<Product>(API_ENDPOINTS.PRODUCTS.BASE, payload);
    return response.data;
  },

  async update(
    id: number,
    payload: ProductPayload,
    version: number
  ): Promise<Product> {
    if (isPreviewMode()) {
      const idx = mockProducts.findIndex((p) => p.id === id);
      if (idx !== -1) {
        mockProducts[idx] = { ...mockProducts[idx], ...payload };
        return mockProducts[idx];
      }
      throw new Error('Product not found in preview data');
    }
    const response = await apiClient.put<Product>(
      API_ENDPOINTS.PRODUCTS.BY_ID(id),
      { ...payload, version }
    );
    return response.data;
  },

  async assignToBranch(
    productId: number,
    branchId: number
  ): Promise<ProductBranchAssignment> {
    if (isPreviewMode()) {
      return assignProductToPreviewBranch(productId, branchId);
    }
    const response = await apiClient.post<ProductBranchAssignment>(
      API_ENDPOINTS.PRODUCTS.BRANCH_ASSIGNMENT(productId, branchId)
    );
    return response.data;
  },
};
