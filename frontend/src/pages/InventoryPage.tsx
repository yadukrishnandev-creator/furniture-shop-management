import React, { useCallback, useEffect, useState } from 'react';
import { SlidersHorizontal, AlertTriangle, History, Search } from 'lucide-react';
import { Card } from '../components/ui/Card';
import { Button } from '../components/ui/Button';
import { Select } from '../components/ui/Select';
import { Input } from '../components/ui/Input';
import { StatusLabel } from '../components/ui/StatusLabel';
import { DataTable, TableColumn } from '../components/ui/DataTable';
import { Modal } from '../components/ui/Modal';
import { inventoryService } from '../services/inventoryService';
import { branchService } from '../services/branchService';
import { productService } from '../services/productService';
import {
  Branch,
  InventoryItem,
  InventoryTransaction,
  Product,
  StockAdjustmentPayload,
} from '../types';
import { useDebounce } from '../hooks/useDebounce';
import { usePagination } from '../hooks/usePagination';
import { useToast } from '../context/ToastContext';
import { useAuth } from '../context/AuthContext';
import { formatDateTime } from '../utils/formatters';
import { getErrorMessage } from '../utils/errorUtils';
import { useDocumentTitle } from '../hooks/useDocumentTitle';

export const InventoryPage: React.FC = () => {
  useDocumentTitle('Inventory Management');
  const { showToast } = useToast();
  const { hasRole } = useAuth();
  const canAdjust = hasRole(['ADMIN', 'BRANCH_MANAGER']);

  const [tab, setTab] = useState<'stock' | 'transactions'>('stock');
  const [stock, setStock] = useState<InventoryItem[]>([]);
  const [transactions, setTransactions] = useState<InventoryTransaction[]>([]);
  const [branches, setBranches] = useState<Branch[]>([]);
  const [products, setProducts] = useState<Product[]>([]);
  const [loading, setLoading] = useState(true);

  const [branchFilter, setBranchFilter] = useState<string>('');
  const [lowStockOnly, setLowStockOnly] = useState(false);
  const [search, setSearch] = useState('');
  const debouncedSearch = useDebounce(search, 300);

  const [adjustModalOpen, setAdjustModalOpen] = useState(false);
  const [adjustForm, setAdjustForm] = useState<StockAdjustmentPayload>({
    branchId: 0,
    productId: 0,
    type: 'RESTOCK',
    quantityChange: 1,
    reason: '',
  });
  const [adjusting, setAdjusting] = useState(false);

  const loadAll = useCallback(async () => {
    setLoading(true);
    try {
      const parsedBranch = branchFilter ? Number(branchFilter) : '';
      const [stockRows, txRows, branchList, productList] = await Promise.all([
        inventoryService.getStock({
          branchId: parsedBranch,
          lowStockOnly,
          search: debouncedSearch,
        }),
        inventoryService.getTransactions(parsedBranch),
        branchService.getAll(),
        productService.getAll(),
      ]);
      setStock(stockRows);
      setTransactions(txRows);
      setBranches(branchList);
      setProducts(productList);
    } catch (err) {
      showToast('error', 'Failed to load inventory', getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [branchFilter, lowStockOnly, debouncedSearch, showToast]);

  useEffect(() => {
    void loadAll();
  }, [loadAll]);

  const stockPagination = usePagination(stock, 8);
  const txPagination = usePagination(transactions, 8);

  const openAdjustModal = (item?: InventoryItem) => {
    setAdjustForm({
      branchId: item?.branchId || branches[0]?.id || 0,
      productId: item?.productId || products[0]?.id || 0,
      type: 'RESTOCK',
      quantityChange: 5,
      reason: '',
    });
    setAdjustModalOpen(true);
  };

  const handleAdjustSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!adjustForm.branchId || !adjustForm.productId || !adjustForm.reason.trim()) {
      showToast('warning', 'Missing Fields', 'Please fill branch, product, and reason.');
      return;
    }
    setAdjusting(true);
    try {
      await inventoryService.adjustStock(adjustForm);
      showToast('success', 'Stock Adjusted', 'Inventory quantity updated.');
      setAdjustModalOpen(false);
      await loadAll();
    } catch (err) {
      showToast('error', 'Adjustment Failed', getErrorMessage(err));
    } finally {
      setAdjusting(false);
    }
  };

  const stockColumns: TableColumn<InventoryItem>[] = [
    {
      key: 'product',
      header: 'Product',
      render: (i) => (
        <div>
          <p className="font-medium text-slate-900">{i.productName}</p>
          <p className="font-mono text-xs text-slate-500">{i.productSku}</p>
        </div>
      ),
    },
    { key: 'branch', header: 'Branch', render: (i) => i.branchName },
    {
      key: 'qty',
      header: 'Available Qty',
      align: 'right',
      render: (i) => <span className="font-semibold text-slate-900">{i.quantity}</span>,
    },
    {
      key: 'reorder',
      header: 'Reorder Level',
      align: 'right',
      render: (i) => i.reorderLevel,
    },
    {
      key: 'status',
      header: 'Availability',
      render: (i) => {
        if (i.quantity === 0) return <StatusLabel variant="danger">Out of Stock</StatusLabel>;
        if (i.quantity <= i.reorderLevel)
          return <StatusLabel variant="warning">Low Stock</StatusLabel>;
        return <StatusLabel variant="success">In Stock</StatusLabel>;
      },
    },
    ...(canAdjust
      ? [
          {
            key: 'actions',
            header: 'Action',
            align: 'right' as const,
            render: (i: InventoryItem) => (
              <Button size="sm" variant="outline" onClick={() => openAdjustModal(i)}>
                Adjust
              </Button>
            ),
          },
        ]
      : []),
  ];

  const txColumns: TableColumn<InventoryTransaction>[] = [
    {
      key: 'date',
      header: 'Timestamp',
      render: (t) => <span className="text-xs">{formatDateTime(t.createdAt)}</span>,
    },
    {
      key: 'product',
      header: 'Product',
      render: (t) => (
        <div>
          <p className="font-medium text-slate-900">{t.productName}</p>
          <p className="font-mono text-xs text-slate-500">{t.productSku}</p>
        </div>
      ),
    },
    { key: 'branch', header: 'Branch', render: (t) => t.branchName },
    {
      key: 'type',
      header: 'Type',
      render: (t) => (
        <StatusLabel
          variant={
            t.type === 'RESTOCK'
              ? 'success'
              : t.type === 'SALE'
              ? 'info'
              : 'warning'
          }
        >
          {t.type}
        </StatusLabel>
      ),
    },
    {
      key: 'change',
      header: 'Qty Change',
      align: 'right',
      render: (t) => (
        <span
          className={`font-semibold ${
            t.quantityChange >= 0 ? 'text-emerald-700' : 'text-red-700'
          }`}
        >
          {t.quantityChange >= 0 ? `+${t.quantityChange}` : t.quantityChange}
        </span>
      ),
    },
    {
      key: 'newQty',
      header: 'Balance',
      align: 'right',
      render: (t) => `${t.previousQuantity} → ${t.newQuantity}`,
    },
    { key: 'reason', header: 'Reason', render: (t) => t.reason },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Inventory Management</h1>
          <p className="mt-0.5 text-sm text-slate-500">
            Track branch-wise stock availability, low-stock alerts, and audit movements.
          </p>
        </div>
        {canAdjust && (
          <Button
            leftIcon={<SlidersHorizontal className="h-4 w-4" />}
            onClick={() => openAdjustModal()}
          >
            Adjust Stock
          </Button>
        )}
      </div>

      <div className="flex gap-2 border-b border-slate-200">
        <button
          type="button"
          onClick={() => setTab('stock')}
          className={`whitespace-nowrap border-b-2 px-4 py-2.5 text-sm font-medium ${
            tab === 'stock'
              ? 'border-navy-900 text-navy-900'
              : 'border-transparent text-slate-500 hover:text-slate-800'
          }`}
        >
          Branch Stock Levels
        </button>
        <button
          type="button"
          onClick={() => setTab('transactions')}
          className={`inline-flex items-center gap-1.5 whitespace-nowrap border-b-2 px-4 py-2.5 text-sm font-medium ${
            tab === 'transactions'
              ? 'border-navy-900 text-navy-900'
              : 'border-transparent text-slate-500 hover:text-slate-800'
          }`}
        >
          <History className="h-4 w-4" />
          Transaction History
        </button>
      </div>

      <Card noPadding>
        <div className="flex flex-wrap items-center gap-3 border-b border-slate-100 p-4">
          {tab === 'stock' && (
            <div className="relative min-w-[220px] flex-1 sm:max-w-xs">
              <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
              <input
                type="text"
                value={search}
                onChange={(e) => {
                  setSearch(e.target.value);
                  stockPagination.resetPage();
                }}
                placeholder="Search SKU or product..."
                className="w-full rounded-lg border border-slate-300 py-2 pl-9 pr-3 text-sm focus:border-navy-900 focus:outline-none focus:ring-2 focus:ring-slate-200"
              />
            </div>
          )}

          <div className="w-56">
            <Select
              value={branchFilter}
              onChange={(e) => {
                setBranchFilter(e.target.value);
                stockPagination.resetPage();
                txPagination.resetPage();
              }}
              placeholder="All Branches"
              options={branches.map((b) => ({ label: b.name, value: b.id }))}
            />
          </div>

          {tab === 'stock' && (
            <button
              type="button"
              onClick={() => {
                setLowStockOnly((prev) => !prev);
                stockPagination.resetPage();
              }}
              className={`inline-flex items-center gap-1.5 whitespace-nowrap rounded-lg border px-3 py-2 text-xs font-medium ${
                lowStockOnly
                  ? 'border-amber-300 bg-amber-50 text-amber-800'
                  : 'border-slate-300 bg-white text-slate-700 hover:bg-slate-50'
              }`}
            >
              <AlertTriangle className="h-3.5 w-3.5" />
              Low-Stock Alerts Only
            </button>
          )}
        </div>

        {tab === 'stock' ? (
          <DataTable
            columns={stockColumns}
            data={stockPagination.paginatedItems}
            keyExtractor={(i) => i.id}
            isLoading={loading}
            emptyTitle="No inventory records found"
            pagination={{
              currentPage: stockPagination.currentPage,
              totalPages: stockPagination.totalPages,
              totalItems: stockPagination.totalItems,
              pageSize: stockPagination.pageSize,
              onPageChange: stockPagination.goToPage,
            }}
          />
        ) : (
          <DataTable
            columns={txColumns}
            data={txPagination.paginatedItems}
            keyExtractor={(t) => t.id}
            isLoading={loading}
            emptyTitle="No inventory transactions recorded"
            pagination={{
              currentPage: txPagination.currentPage,
              totalPages: txPagination.totalPages,
              totalItems: txPagination.totalItems,
              pageSize: txPagination.pageSize,
              onPageChange: txPagination.goToPage,
            }}
          />
        )}
      </Card>

      <Modal
        isOpen={adjustModalOpen}
        onClose={() => setAdjustModalOpen(false)}
        title="Adjust Branch Stock"
      >
        <form onSubmit={handleAdjustSubmit} className="space-y-4">
          <Select
            label="Branch"
            value={adjustForm.branchId}
            onChange={(e) =>
              setAdjustForm({ ...adjustForm, branchId: Number(e.target.value) })
            }
            options={branches.map((b) => ({ label: b.name, value: b.id }))}
            required
          />
          <Select
            label="Product"
            value={adjustForm.productId}
            onChange={(e) =>
              setAdjustForm({ ...adjustForm, productId: Number(e.target.value) })
            }
            options={products.map((p) => ({
              label: `${p.name} (${p.sku})`,
              value: p.id,
            }))}
            required
          />
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Select
              label="Adjustment Type"
              value={adjustForm.type}
              onChange={(e) =>
                setAdjustForm({
                  ...adjustForm,
                  type: e.target.value as 'RESTOCK' | 'ADJUSTMENT' | 'RETURN',
                })
              }
              options={[
                { label: 'Restock (+)', value: 'RESTOCK' },
                { label: 'Manual Adjustment (+/-)', value: 'ADJUSTMENT' },
                { label: 'Customer Return (+)', value: 'RETURN' },
              ]}
            />
            <Input
              label="Quantity Change"
              type="number"
              value={adjustForm.quantityChange}
              onChange={(e) =>
                setAdjustForm({ ...adjustForm, quantityChange: Number(e.target.value) })
              }
              hint="Use negative number to deduct stock"
              required
            />
          </div>
          <Input
            label="Reason / Reference"
            value={adjustForm.reason}
            onChange={(e) => setAdjustForm({ ...adjustForm, reason: e.target.value })}
            placeholder="e.g. Supplier PO #409 or damaged display unit"
            required
          />
          <div className="flex justify-end gap-2 pt-2">
            <Button
              type="button"
              variant="outline"
              onClick={() => setAdjustModalOpen(false)}
            >
              Cancel
            </Button>
            <Button type="submit" isLoading={adjusting}>
              Apply Adjustment
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
};
