import { apiClient } from './apiClient';
import { API_ENDPOINTS } from '../config/endpoints';
import { DashboardSummary } from '../types';
import { isPreviewMode, mockDashboardSummary } from './mockData';

export const dashboardService = {
  async getSummary(branchId?: number | null): Promise<DashboardSummary> {
    if (isPreviewMode()) {
      return structuredClone(mockDashboardSummary);
    }
    const response = await apiClient.get<DashboardSummary>(API_ENDPOINTS.DASHBOARD.SUMMARY, {
      params: branchId ? { branchId } : undefined,
    });
    return response.data;
  },
};
