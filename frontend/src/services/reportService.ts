import { apiClient } from './apiClient';
import { API_ENDPOINTS } from '../config/endpoints';
import {
  BranchSalesReportRow,
  DailySalesReportRow,
  InventoryReportRow,
  MonthlySalesPoint,
  ReportFilterParams,
} from '../types';
import {
  isPreviewMode,
  mockBranchSalesReport,
  mockDailySalesReport,
  mockInventoryReport,
  mockMonthlySales,
} from './mockData';

export const reportService = {
  async getDailySales(filters: ReportFilterParams): Promise<DailySalesReportRow[]> {
    if (isPreviewMode()) {
      return mockDailySalesReport.filter((row) => {
        if (filters.startDate && row.date < filters.startDate) return false;
        if (filters.endDate && row.date > filters.endDate) return false;
        return true;
      });
    }
    const response = await apiClient.get<DailySalesReportRow[]>(
      API_ENDPOINTS.REPORTS.DAILY_SALES,
      { params: filters }
    );
    return response.data;
  },

  async getMonthlySales(filters: ReportFilterParams): Promise<MonthlySalesPoint[]> {
    if (isPreviewMode()) {
      return mockMonthlySales;
    }
    const response = await apiClient.get<MonthlySalesPoint[]>(
      API_ENDPOINTS.REPORTS.MONTHLY_SALES,
      { params: filters }
    );
    return response.data;
  },

  async getBranchSales(filters: ReportFilterParams): Promise<BranchSalesReportRow[]> {
    if (isPreviewMode()) {
      return mockBranchSalesReport.filter(
        (row) => !filters.branchId || row.branchId === Number(filters.branchId)
      );
    }
    const response = await apiClient.get<BranchSalesReportRow[]>(
      API_ENDPOINTS.REPORTS.BRANCH_SALES,
      { params: filters }
    );
    return response.data;
  },

  async getInventoryReport(branchId?: number | ''): Promise<InventoryReportRow[]> {
    if (isPreviewMode()) {
      return mockInventoryReport;
    }
    const response = await apiClient.get<InventoryReportRow[]>(
      API_ENDPOINTS.REPORTS.INVENTORY,
      { params: branchId ? { branchId } : undefined }
    );
    return response.data;
  },
};
