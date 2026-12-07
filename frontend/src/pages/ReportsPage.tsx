import React, { useCallback, useEffect, useState } from 'react';
import { Download } from 'lucide-react';
import {
  BarChart,
  Bar,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  ResponsiveContainer,
} from 'recharts';
import { Card } from '../components/ui/Card';
import { Button } from '../components/ui/Button';
import { Input } from '../components/ui/Input';
import { Select } from '../components/ui/Select';
import { StatusLabel } from '../components/ui/StatusLabel';
import { DataTable, TableColumn } from '../components/ui/DataTable';
import { reportService } from '../services/reportService';
import { branchService } from '../services/branchService';
import {
  Branch,
  BranchSalesReportRow,
  DailySalesReportRow,
  InventoryReportRow,
  MonthlySalesPoint,
} from '../types';
import { exportToCsv, formatCategoryLabel, formatCurrency } from '../utils/formatters';
import { getErrorMessage } from '../utils/errorUtils';
import { useToast } from '../context/ToastContext';
import { useDocumentTitle } from '../hooks/useDocumentTitle';

type ReportTab = 'daily' | 'monthly' | 'branch' | 'inventory';

export const ReportsPage: React.FC = () => {
  useDocumentTitle('Reports');
  const { showToast } = useToast();

  const [tab, setTab] = useState<ReportTab>('daily');
  const [startDate, setStartDate] = useState('2026-12-01');
  const [endDate, setEndDate] = useState('2026-12-31');
  const [branchId, setBranchId] = useState<string>('');
  const [branches, setBranches] = useState<Branch[]>([]);
  const [loading, setLoading] = useState(true);

  const [dailyRows, setDailyRows] = useState<DailySalesReportRow[]>([]);
  const [monthlyRows, setMonthlyRows] = useState<MonthlySalesPoint[]>([]);
  const [branchRows, setBranchRows] = useState<BranchSalesReportRow[]>([]);
  const [inventoryRows, setInventoryRows] = useState<InventoryReportRow[]>([]);

  useEffect(() => {
    branchService
      .getAll()
      .then(setBranches)
      .catch(() => {});
  }, []);

  const loadReports = useCallback(async () => {
    setLoading(true);
    const filters = {
      startDate,
      endDate,
      branchId: branchId ? Number(branchId) : ('' as const),
    };
    try {
      const [daily, monthly, byBranch, inv] = await Promise.all([
        reportService.getDailySales(filters),
        reportService.getMonthlySales(filters),
        reportService.getBranchSales(filters),
        reportService.getInventoryReport(filters.branchId),
      ]);
      setDailyRows(daily);
      setMonthlyRows(monthly);
      setBranchRows(byBranch);
      setInventoryRows(inv);
    } catch (err) {
      showToast('error', 'Failed to load reports', getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [startDate, endDate, branchId, showToast]);

  useEffect(() => {
    void loadReports();
  }, [loadReports]);

  const handleExport = () => {
    if (tab === 'daily') {
      exportToCsv(
        'daily-sales-report.csv',
        dailyRows as unknown as Record<string, unknown>[]
      );
    } else if (tab === 'monthly') {
      exportToCsv(
        'monthly-sales-report.csv',
        monthlyRows as unknown as Record<string, unknown>[]
      );
    } else if (tab === 'branch') {
      exportToCsv(
        'branch-sales-report.csv',
        branchRows as unknown as Record<string, unknown>[]
      );
    } else {
      exportToCsv(
        'inventory-report.csv',
        inventoryRows as unknown as Record<string, unknown>[]
      );
    }
    showToast('info', 'CSV Exported', 'Report downloaded as CSV.');
  };

  const dailyColumns: TableColumn<DailySalesReportRow>[] = [
    { key: 'date', header: 'Date', render: (r) => r.date },
    { key: 'orders', header: 'Orders', align: 'right', render: (r) => r.orderCount },
    {
      key: 'gross',
      header: 'Gross Sales',
      align: 'right',
      render: (r) => formatCurrency(r.grossSales),
    },
    {
      key: 'discounts',
      header: 'Discounts',
      align: 'right',
      render: (r) => formatCurrency(r.discounts),
    },
    {
      key: 'net',
      header: 'Net Sales',
      align: 'right',
      render: (r) => (
        <span className="font-semibold text-slate-900">
          {formatCurrency(r.netSales)}
        </span>
      ),
    },
  ];

  const branchColumns: TableColumn<BranchSalesReportRow>[] = [
    {
      key: 'code',
      header: 'Code',
      render: (r) => <span className="font-mono text-xs">{r.branchCode}</span>,
    },
    { key: 'name', header: 'Branch', render: (r) => r.branchName },
    { key: 'orders', header: 'Orders', align: 'right', render: (r) => r.orderCount },
    {
      key: 'avg',
      header: 'Avg. Order Value',
      align: 'right',
      render: (r) => formatCurrency(r.averageOrderValue),
    },
    {
      key: 'revenue',
      header: 'Total Revenue',
      align: 'right',
      render: (r) => (
        <span className="font-semibold text-slate-900">
          {formatCurrency(r.totalRevenue)}
        </span>
      ),
    },
  ];

  const inventoryColumns: TableColumn<InventoryReportRow>[] = [
    {
      key: 'sku',
      header: 'SKU',
      render: (r) => <span className="font-mono text-xs">{r.sku}</span>,
    },
    { key: 'name', header: 'Product', render: (r) => r.productName },
    {
      key: 'cat',
      header: 'Category',
      render: (r) => formatCategoryLabel(r.category),
    },
    { key: 'branch', header: 'Branch', render: (r) => r.branchName },
    { key: 'qty', header: 'Qty', align: 'right', render: (r) => r.quantity },
    {
      key: 'value',
      header: 'Stock Value',
      align: 'right',
      render: (r) => formatCurrency(r.stockValue),
    },
    {
      key: 'status',
      header: 'Status',
      render: (r) => (
        <StatusLabel
          variant={
            r.status === 'IN_STOCK'
              ? 'success'
              : r.status === 'LOW_STOCK'
              ? 'warning'
              : 'danger'
          }
        >
          {r.status.replace(/_/g, ' ')}
        </StatusLabel>
      ),
    },
  ];

  const monthlyColumns: TableColumn<MonthlySalesPoint>[] = [
    { key: 'month', header: 'Month', render: (r) => r.month },
    { key: 'orders', header: 'Order Count', align: 'right', render: (r) => r.orders },
    {
      key: 'sales',
      header: 'Revenue',
      align: 'right',
      render: (r) => (
        <span className="font-semibold text-slate-900">{formatCurrency(r.sales)}</span>
      ),
    },
  ];

  const tabs: { id: ReportTab; label: string }[] = [
    { id: 'daily', label: 'Daily Sales' },
    { id: 'monthly', label: 'Monthly Sales' },
    { id: 'branch', label: 'Branch-wise Sales' },
    { id: 'inventory', label: 'Inventory Report' },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Reports &amp; Analytics</h1>
          <p className="mt-0.5 text-sm text-slate-500">
            Analyze daily, monthly, and branch-wise sales alongside inventory valuation.
          </p>
        </div>
        <Button
          variant="outline"
          leftIcon={<Download className="h-4 w-4" />}
          onClick={handleExport}
        >
          Export CSV
        </Button>
      </div>

      <Card>
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-4">
          <Input
            label="Start Date"
            type="date"
            value={startDate}
            onChange={(e) => setStartDate(e.target.value)}
          />
          <Input
            label="End Date"
            type="date"
            value={endDate}
            onChange={(e) => setEndDate(e.target.value)}
          />
          <Select
            label="Branch Filter"
            value={branchId}
            onChange={(e) => setBranchId(e.target.value)}
            placeholder="All Branches"
            options={branches.map((b) => ({ label: b.name, value: b.id }))}
          />
          <div className="flex items-end">
            <Button onClick={() => void loadReports()} className="w-full">
              Apply Filters
            </Button>
          </div>
        </div>
      </Card>

      <div className="flex flex-wrap gap-2 border-b border-slate-200">
        {tabs.map((t) => (
          <button
            key={t.id}
            type="button"
            onClick={() => setTab(t.id)}
            className={`whitespace-nowrap border-b-2 px-4 py-2.5 text-sm font-medium ${
              tab === t.id
                ? 'border-navy-900 text-navy-900'
                : 'border-transparent text-slate-500 hover:text-slate-800'
            }`}
          >
            {t.label}
          </button>
        ))}
      </div>

      {tab === 'monthly' && (
        <Card title="Monthly Revenue Trend">
          <div className="h-72 w-full">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={monthlyRows}>
                <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" vertical={false} />
                <XAxis dataKey="month" tick={{ fill: '#64748b', fontSize: 12 }} />
                <YAxis
                  tick={{ fill: '#64748b', fontSize: 12 }}
                  tickFormatter={(v) => `$${(Number(v) / 1000).toFixed(0)}k`}
                />
                <Tooltip
                  formatter={(value) => [formatCurrency(Number(value)), 'Revenue']}
                />
                <Bar dataKey="sales" fill="#0f172a" radius={[6, 6, 0, 0]} maxBarSize={48} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </Card>
      )}

      {tab === 'branch' && (
        <Card title="Revenue by Branch">
          <div className="h-64 w-full">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={branchRows}>
                <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" vertical={false} />
                <XAxis dataKey="branchName" tick={{ fill: '#64748b', fontSize: 12 }} />
                <YAxis
                  tick={{ fill: '#64748b', fontSize: 12 }}
                  tickFormatter={(v) => `$${(Number(v) / 1000).toFixed(0)}k`}
                />
                <Tooltip
                  formatter={(value) => [formatCurrency(Number(value)), 'Revenue']}
                />
                <Bar
                  dataKey="totalRevenue"
                  fill="#d97706"
                  radius={[6, 6, 0, 0]}
                  maxBarSize={56}
                />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </Card>
      )}

      <Card noPadding>
        {tab === 'daily' && (
          <DataTable
            columns={dailyColumns}
            data={dailyRows}
            keyExtractor={(r) => r.date}
            isLoading={loading}
            emptyTitle="No daily sales records for the selected range"
          />
        )}
        {tab === 'monthly' && (
          <DataTable
            columns={monthlyColumns}
            data={monthlyRows}
            keyExtractor={(r) => r.month}
            isLoading={loading}
            emptyTitle="No monthly sales records available"
          />
        )}
        {tab === 'branch' && (
          <DataTable
            columns={branchColumns}
            data={branchRows}
            keyExtractor={(r) => r.branchId}
            isLoading={loading}
            emptyTitle="No branch sales records available"
          />
        )}
        {tab === 'inventory' && (
          <DataTable
            columns={inventoryColumns}
            data={inventoryRows}
            keyExtractor={(r) => `${r.productId}-${r.branchName}`}
            isLoading={loading}
            emptyTitle="No inventory report rows available"
          />
        )}
      </Card>
    </div>
  );
};
