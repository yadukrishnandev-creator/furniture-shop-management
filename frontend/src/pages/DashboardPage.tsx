import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  DollarSign,
  Armchair,
  Building2,
  Users,
  AlertTriangle,
  ArrowUpRight,
} from 'lucide-react';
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
import { StatusLabel } from '../components/ui/StatusLabel';
import { LoadingSpinner } from '../components/ui/LoadingSpinner';
import { dashboardService } from '../services/dashboardService';
import { DashboardSummary } from '../types';
import { formatCurrency, formatDateTime } from '../utils/formatters';
import { getErrorMessage } from '../utils/errorUtils';
import { useToast } from '../context/ToastContext';
import { useAuth } from '../context/AuthContext';
import { useDocumentTitle } from '../hooks/useDocumentTitle';

export const DashboardPage: React.FC = () => {
  useDocumentTitle('Dashboard');
  const { user } = useAuth();
  const { showToast } = useToast();
  const [summary, setSummary] = useState<DashboardSummary | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    const load = async () => {
      setLoading(true);
      try {
        const data = await dashboardService.getSummary(user?.branchId);
        if (active) setSummary(data);
      } catch (err) {
        if (active) showToast('error', 'Failed to load dashboard', getErrorMessage(err));
      } finally {
        if (active) setLoading(false);
      }
    };
    void load();
    return () => {
      active = false;
    };
  }, [user?.branchId, showToast]);

  if (loading) {
    return <LoadingSpinner label="Loading executive overview..." />;
  }

  if (!summary) {
    return (
      <Card>
        <p className="text-sm text-slate-600">
          Unable to load dashboard metrics from the backend.
        </p>
      </Card>
    );
  }

  const kpis = [
    {
      label: 'Total Sales Revenue',
      value: formatCurrency(summary.totalSales),
      meta: `+${summary.salesGrowthPercent}% vs prior period`,
      icon: <DollarSign className="h-5 w-5 text-emerald-700" />,
      bg: 'bg-emerald-50',
    },
    {
      label: 'Catalog Products',
      value: summary.totalProducts.toLocaleString(),
      meta: 'Active furniture SKUs',
      icon: <Armchair className="h-5 w-5 text-sky-700" />,
      bg: 'bg-sky-50',
    },
    {
      label: 'Branches',
      value: `${summary.activeBranches} / ${summary.totalBranches}`,
      meta: 'Active showrooms & warehouses',
      icon: <Building2 className="h-5 w-5 text-slate-700" />,
      bg: 'bg-slate-100',
    },
    {
      label: 'Total Customers',
      value: summary.totalCustomers.toLocaleString(),
      meta: 'Registered buyers',
      icon: <Users className="h-5 w-5 text-indigo-700" />,
      bg: 'bg-indigo-50',
    },
    {
      label: 'Low-Stock Alerts',
      value: summary.lowStockCount.toLocaleString(),
      meta: 'Items at or below reorder level',
      icon: <AlertTriangle className="h-5 w-5 text-amber-700" />,
      bg: 'bg-amber-50',
    },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Executive Dashboard</h1>
          <p className="mt-0.5 text-sm text-slate-500">
            Welcome back, {user?.fullName}. Store performance and inventory summary.
          </p>
        </div>
        <Link
          to="/sales"
          className="inline-flex items-center gap-1.5 whitespace-nowrap rounded-lg bg-navy-900 px-4 py-2 text-sm font-medium text-white hover:bg-navy-800"
        >
          New Sales Order
          <ArrowUpRight className="h-4 w-4" />
        </Link>
      </div>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-5">
        {kpis.map((kpi) => (
          <div
            key={kpi.label}
            className="rounded-xl border border-slate-200 bg-white p-5"
          >
            <div className="flex items-center justify-between gap-2">
              <span className="text-xs font-medium text-slate-500">{kpi.label}</span>
              <div className={`rounded-lg p-2 ${kpi.bg}`}>{kpi.icon}</div>
            </div>
            <p className="tabular-nums mt-3 text-2xl font-bold text-slate-900">
              {kpi.value}
            </p>
            <p className="mt-1 text-xs text-slate-500">{kpi.meta}</p>
          </div>
        ))}
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
        <Card
          title="Monthly Sales Performance"
          subtitle="Gross order revenue across recent months"
          className="lg:col-span-2"
        >
          <div className="h-72 w-full">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart
                data={summary.monthlySales}
                margin={{ top: 10, right: 10, left: 0, bottom: 0 }}
              >
                <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" vertical={false} />
                <XAxis dataKey="month" tick={{ fill: '#64748b', fontSize: 12 }} />
                <YAxis
                  tick={{ fill: '#64748b', fontSize: 12 }}
                  tickFormatter={(v) => `$${(Number(v) / 1000).toFixed(0)}k`}
                />
                <Tooltip
                  formatter={(value) => [formatCurrency(Number(value)), 'Sales']}
                  contentStyle={{
                    borderRadius: '8px',
                    border: '1px solid #e2e8f0',
                    fontSize: '12px',
                  }}
                />
                <Bar dataKey="sales" fill="#0f172a" radius={[6, 6, 0, 0]} maxBarSize={44} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </Card>

        <Card
          title="Low-Stock Materials"
          subtitle="Requires restocking attention"
          action={
            <Link
              to="/inventory"
              className="whitespace-nowrap text-xs font-semibold text-navy-900 hover:underline"
            >
              Manage Stock
            </Link>
          }
          noPadding
        >
          {summary.lowStockItems.length === 0 ? (
            <div className="p-6 text-center text-sm text-slate-500">
              All branch stock levels are healthy.
            </div>
          ) : (
            <ul className="divide-y divide-slate-100">
              {summary.lowStockItems.map((item) => (
                <li
                  key={item.id}
                  className="flex items-center justify-between gap-3 px-5 py-3.5"
                >
                  <div className="min-w-0">
                    <p className="truncate text-sm font-medium text-slate-900">
                      {item.productName}
                    </p>
                    <p className="text-xs text-slate-500">
                      {item.branchName} · <span className="font-mono">{item.productSku}</span>
                    </p>
                  </div>
                  <StatusLabel variant={item.quantity === 0 ? 'danger' : 'warning'}>
                    <span className="tabular-nums">{item.quantity} left</span>
                  </StatusLabel>
                </li>
              ))}
            </ul>
          )}
        </Card>
      </div>

      <Card
        title="Recent Transactions"
        subtitle="Latest customer invoices generated across branches"
        action={
          <Link
            to="/sales"
            className="whitespace-nowrap text-xs font-semibold text-navy-900 hover:underline"
          >
            View All Orders
          </Link>
        }
        noPadding
      >
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead>
              <tr className="border-b border-slate-200 bg-slate-50 text-xs font-semibold text-slate-600">
                <th className="px-5 py-3">Invoice</th>
                <th className="px-5 py-3">Customer</th>
                <th className="px-5 py-3">Branch</th>
                <th className="px-5 py-3">Date</th>
                <th className="px-5 py-3">Status</th>
                <th className="px-5 py-3 text-right">Total</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {summary.recentTransactions.map((tx) => (
                <tr key={tx.id} className="hover:bg-slate-50/70">
                  <td className="px-5 py-3 font-mono text-xs font-semibold text-slate-900">
                    {tx.invoiceNumber}
                  </td>
                  <td className="px-5 py-3 text-slate-700">{tx.customerName}</td>
                  <td className="px-5 py-3 text-slate-500">{tx.branchName}</td>
                  <td className="tabular-nums px-5 py-3 text-xs text-slate-500">
                    {formatDateTime(tx.createdAt)}
                  </td>
                  <td className="px-5 py-3">
                    <StatusLabel
                      variant={
                        tx.paymentStatus === 'PAID'
                          ? 'success'
                          : tx.paymentStatus === 'PARTIAL'
                          ? 'warning'
                          : 'neutral'
                      }
                    >
                      {tx.paymentStatus}
                    </StatusLabel>
                  </td>
                  <td className="tabular-nums px-5 py-3 text-right font-semibold text-slate-900">
                    {formatCurrency(tx.totalAmount)}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </Card>
    </div>
  );
};
