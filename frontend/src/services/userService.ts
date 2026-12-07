import { apiClient } from './apiClient';
import { API_ENDPOINTS } from '../config/endpoints';
import { CreateUserPayload, UpdateUserPayload, UserRecord } from '../types';
import { isPreviewMode, mockBranches, mockUsers } from './mockData';

export const userService = {
  async getAll(search?: string): Promise<UserRecord[]> {
    if (isPreviewMode()) {
      const q = search?.trim().toLowerCase() || '';
      return mockUsers.filter(
        (u) =>
          !q ||
          u.fullName.toLowerCase().includes(q) ||
          u.username.toLowerCase().includes(q) ||
          u.email.toLowerCase().includes(q)
      );
    }
    const response = await apiClient.get<UserRecord[]>(API_ENDPOINTS.USERS.BASE, {
      params: search ? { search } : undefined,
    });
    return response.data;
  },

  async create(payload: CreateUserPayload): Promise<UserRecord> {
    if (isPreviewMode()) {
      const branch = mockBranches.find((b) => b.id === payload.branchId);
      const created: UserRecord = {
        id: Math.max(0, ...mockUsers.map((u) => u.id)) + 1,
        username: payload.username,
        fullName: payload.fullName,
        email: payload.email,
        phone: payload.phone,
        role: payload.role,
        branchId: payload.branchId,
        branchName: branch?.name || 'Headquarters',
        active: payload.active,
        createdAt: new Date().toISOString(),
      };
      mockUsers.unshift(created);
      return created;
    }
    const response = await apiClient.post<UserRecord>(API_ENDPOINTS.USERS.BASE, payload);
    return response.data;
  },

  async update(id: number, payload: UpdateUserPayload): Promise<UserRecord> {
    if (isPreviewMode()) {
      const idx = mockUsers.findIndex((u) => u.id === id);
      const branch = mockBranches.find((b) => b.id === payload.branchId);
      if (idx !== -1) {
        mockUsers[idx] = {
          ...mockUsers[idx],
          ...payload,
          branchName: branch?.name || (payload.branchId ? 'Branch' : 'Headquarters'),
        };
        return mockUsers[idx];
      }
      throw new Error('User not found in preview data');
    }
    const response = await apiClient.put<UserRecord>(API_ENDPOINTS.USERS.BY_ID(id), payload);
    return response.data;
  },

  async setActiveStatus(id: number, active: boolean): Promise<UserRecord> {
    if (isPreviewMode()) {
      const idx = mockUsers.findIndex((u) => u.id === id);
      if (idx !== -1) {
        mockUsers[idx] = { ...mockUsers[idx], active };
        return mockUsers[idx];
      }
      throw new Error('User not found in preview data');
    }
    const response = await apiClient.patch<UserRecord>(API_ENDPOINTS.USERS.STATUS(id), {
      active,
    });
    return response.data;
  },
};
