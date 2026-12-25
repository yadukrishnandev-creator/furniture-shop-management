import { apiClient } from './apiClient';
import { API_ENDPOINTS } from '../config/endpoints';
import {
  CreateMaterialPayload,
  Material,
  UpdateMaterialPayload,
} from '../types';

export const materialService = {
  async getAll(branchId: number): Promise<Material[]> {
    const response = await apiClient.get<Material[]>(API_ENDPOINTS.MATERIALS.BASE, {
      params: { branchId },
    });
    return response.data;
  },

  async getById(id: number, branchId: number): Promise<Material> {
    const response = await apiClient.get<Material>(API_ENDPOINTS.MATERIALS.BY_ID(id), {
      params: { branchId },
    });
    return response.data;
  },

  async create(payload: CreateMaterialPayload): Promise<Material> {
    const response = await apiClient.post<Material>(
      API_ENDPOINTS.MATERIALS.BASE,
      payload
    );
    return response.data;
  },

  async update(id: number, payload: UpdateMaterialPayload): Promise<Material> {
    const response = await apiClient.put<Material>(
      API_ENDPOINTS.MATERIALS.BY_ID(id),
      payload
    );
    return response.data;
  },
};
