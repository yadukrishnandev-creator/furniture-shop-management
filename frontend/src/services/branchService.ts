import { apiClient } from './apiClient';
import { API_ENDPOINTS } from '../config/endpoints';
import { Branch, BranchPayload } from '../types';
import { isPreviewMode, mockBranches } from './mockData';

export const branchService = {
  async getAll(search?: string): Promise<Branch[]> {
    if (isPreviewMode()) {
      const q = search?.trim().toLowerCase() || '';
      return mockBranches.filter(
        (b) =>
          !q ||
          b.name.toLowerCase().includes(q) ||
          b.code.toLowerCase().includes(q) ||
          b.city.toLowerCase().includes(q)
      );
    }
    const response = await apiClient.get<Branch[]>(API_ENDPOINTS.BRANCHES.BASE, {
      params: search ? { search } : undefined,
    });
    return response.data;
  },

  async create(payload: BranchPayload): Promise<Branch> {
    if (isPreviewMode()) {
      const created: Branch = {
        ...payload,
        id: Math.max(0, ...mockBranches.map((b) => b.id)) + 1,
        createdAt: new Date().toISOString(),
      };
      mockBranches.unshift(created);
      return created;
    }
    const response = await apiClient.post<Branch>(API_ENDPOINTS.BRANCHES.BASE, payload);
    return response.data;
  },

  async update(id: number, payload: BranchPayload): Promise<Branch> {
    if (isPreviewMode()) {
      const idx = mockBranches.findIndex((b) => b.id === id);
      if (idx !== -1) {
        mockBranches[idx] = { ...mockBranches[idx], ...payload };
        return mockBranches[idx];
      }
      throw new Error('Branch not found in preview data');
    }
    const response = await apiClient.put<Branch>(API_ENDPOINTS.BRANCHES.BY_ID(id), payload);
    return response.data;
  },

  async setActiveStatus(id: number, active: boolean): Promise<Branch> {
    if (isPreviewMode()) {
      const idx = mockBranches.findIndex((b) => b.id === id);
      if (idx !== -1) {
        mockBranches[idx] = { ...mockBranches[idx], active };
        return mockBranches[idx];
      }
      throw new Error('Branch not found in preview data');
    }
    const response = await apiClient.patch<Branch>(API_ENDPOINTS.BRANCHES.STATUS(id), {
      active,
    });
    return response.data;
  },
};
