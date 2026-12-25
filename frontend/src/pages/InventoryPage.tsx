import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  AlertTriangle,
  ArrowDownToLine,
  ArrowUpFromLine,
  Boxes,
  History,
  Search,
} from 'lucide-react';
import { Card } from '../components/ui/Card';
import { Button } from '../components/ui/Button';
import { Select } from '../components/ui/Select';
import { Input } from '../components/ui/Input';
import { StatusLabel } from '../components/ui/StatusLabel';
import { DataTable, TableColumn } from '../components/ui/DataTable';
import { Modal } from '../components/ui/Modal';
import { Pagination } from '../components/ui/Pagination';
import { inventoryService } from '../services/inventoryService';
import { branchService } from '../services/branchService';
import {
  Branch,
  InventoryAdjustmentPayload,
  InventoryItem,
  InventoryTransaction,
  InventoryTransactionType,
  MaterialIssuePayload,
  PageResponse,
} from '../types';
import { useToast } from '../context/ToastContext';
import { useAuth } from '../context/AuthContext';
import { formatDateTime } from '../utils/formatters';
import { getErrorMessage } from '../utils/errorUtils';
import { useDocumentTitle } from '../hooks/useDocumentTitle';

type InventoryTab = 'stock' | 'transactions';
type StockOperation = 'adjust' | 'issue';

const PAGE_SIZE = 10;
const TRANSACTION_TYPES: InventoryTransactionType[] = [
  'STOCK_IN',
  'STOCK_OUT',
  'RECEIPT',
  'ADJUSTMENT',
  'SALE',
  'RETURN',
  'OPENING_BALANCE',
  'TRANSFER_IN',
  'TRANSFER_OUT',
];

const emptyPage = <T,>(): PageResponse<T> => ({
  content: [],
  totalElements: 0,
  totalPages: 0,
  number: 0,
  size: PAGE_SIZE,
  first: true,
  last: true,
});

export const InventoryPage: React.FC = () => {
  useDocumentTitle('Inventory Management');
  const { showToast } = useToast();
  const { user, hasRole } = useAuth();
  const canManageStock = hasRole(['ADMIN', 'BRANCH_MANAGER']);
  const isAdmin = hasRole(['ADMIN']);

  const [tab, setTab] = useState<InventoryTab>('stock');
  const [inventoryPage, setInventoryPage] = useState<PageResponse<InventoryItem>>(
    emptyPage<InventoryItem>
  );
  const [allMaterialCount, setAllMaterialCount] = useState(0);
  const [lowStockCount, setLowStockCount] = useState(0);
  const [transactionsPage, setTransactionsPage] =
    useState<PageResponse<InventoryTransaction>>(emptyPage<InventoryTransaction>);
  const [branches, setBranches] = useState<Branch[]>([]);
  const [loading, setLoading] = useState(true);
  const [transactionsLoading, setTransactionsLoading] = useState(false);
  const [loadError, setLoadError] = useState('');
  const [transactionError, setTransactionError] = useState('');

  const [branchFilter, setBranchFilter] = useState('');
  const [lowStockOnly, setLowStockOnly] = useState(false);
  const [search, setSearch] = useState('');
  const [inventoryPageNumber, setInventoryPageNumber] = useState(1);
  const [transactionPageNumber, setTransactionPageNumber] = useState(1);
  const [transactionType, setTransactionType] = useState('');
  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');

  const [operation, setOperation] = useState<StockOperation | null>(null);
  const [selectedMaterial, setSelectedMaterial] = useState<InventoryItem | null>(null);
  const [quantity, setQuantity] = useState('');
  const [reason, setReason] = useState('');
  const [operationError, setOperationError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [details, setDetails] = useState<InventoryItem | null>(null);
  const [detailsLoading, setDetailsLoading] = useState(false);
  const [detailsError, setDetailsError] = useState('');
  const inventoryRequestSequence = useRef(0);
  const transactionRequestSequence = useRef(0);

  useEffect(() => {
    if (!isAdmin) return;
    let active = true;
    branchService
      .getAll()
      .then((rows) => {
        if (active) setBranches(rows.filter((branch) => branch.active));
      })
      .catch((error: unknown) => {
        if (active) {
          showToast('error', 'Failed to load branches', getErrorMessage(error));
        }
      });
    return () => {
      active = false;
    };
  }, [isAdmin, showToast]);

  const loadInventory = useCallback(async () => {
    const requestSequence = ++inventoryRequestSequence.current;
    setLoading(true);
    setLoadError('');
    const branchId = branchFilter ? Number(branchFilter) : undefined;
    const page = inventoryPageNumber - 1;
    try {
      const [visiblePage, lowStockSummary, allInventorySummary] = await Promise.all([
        lowStockOnly
          ? inventoryService.getLowStock({ branchId, page, size: PAGE_SIZE })
          : inventoryService.getStock({ branchId, page, size: PAGE_SIZE }),
        inventoryService.getLowStock({ branchId, page: 0, size: 1 }),
        lowStockOnly
          ? inventoryService.getStock({ branchId, page: 0, size: 1 })
          : Promise.resolve(null),
      ]);
      if (requestSequence === inventoryRequestSequence.current) {
        setInventoryPage(visiblePage);
        setLowStockCount(lowStockSummary.totalElements);
        setAllMaterialCount(
          allInventorySummary?.totalElements ?? visiblePage.totalElements
        );
      }
    } catch (error) {
      const message = getErrorMessage(error);
      if (requestSequence === inventoryRequestSequence.current) {
        setLoadError(message);
        showToast('error', 'Failed to load inventory', message);
      }
    } finally {
      if (requestSequence === inventoryRequestSequence.current) setLoading(false);
    }
  }, [branchFilter, inventoryPageNumber, lowStockOnly, showToast]);

  useEffect(() => {
    void loadInventory();
  }, [loadInventory]);

  const loadTransactions = useCallback(async () => {
    const requestSequence = ++transactionRequestSequence.current;
    setTransactionsLoading(true);
    setTransactionError('');
    try {
      const page = await inventoryService.getTransactions({
        branchId: branchFilter ? Number(branchFilter) : undefined,
        page: transactionPageNumber - 1,
        size: PAGE_SIZE,
        transactionType: transactionType
          ? (transactionType as InventoryTransactionType)
          : undefined,
        fromDate: fromDate || undefined,
        toDate: toDate || undefined,
      });
      if (requestSequence === transactionRequestSequence.current) {
        setTransactionsPage(page);
      }
    } catch (error) {
      const message = getErrorMessage(error);
      if (requestSequence === transactionRequestSequence.current) {
        setTransactionError(message);
        showToast('error', 'Failed to load inventory history', message);
      }
    } finally {
      if (requestSequence === transactionRequestSequence.current) {
        setTransactionsLoading(false);
      }
    }
  }, [
    branchFilter,
    fromDate,
    showToast,
    toDate,
    transactionPageNumber,
    transactionType,
  ]);

  useEffect(() => {
    if (tab === 'transactions') void loadTransactions();
  }, [loadTransactions, tab]);

  const visibleInventory = useMemo(() => {
    const query = search.trim().toLocaleLowerCase();
    if (!query) return inventoryPage.content;
    return inventoryPage.content.filter((material) =>
      [material.name, material.brand, material.specification, material.unit]
        .join(' ')
        .toLocaleLowerCase()
        .includes(query)
    );
  }, [inventoryPage.content, search]);

  const branchName = useCallback(
    (branchId: number) =>
      branches.find((branch) => branch.id === branchId)?.name ??
      (user?.branchId === branchId ? user.branchName : null) ??
      `Branch #${branchId}`,
    [branches, user?.branchId, user?.branchName]
  );

  const openOperation = (kind: StockOperation, item: InventoryItem) => {
    if (!canManageStock) return;
    setSelectedMaterial(item);
    setOperation(kind);
    setQuantity('');
    setReason('');
    setOperationError('');
  };

  const closeOperation = () => {
    if (submitting) return;
    setOperation(null);
    setSelectedMaterial(null);
    setOperationError('');
  };

  const handleOperationSubmit = async (event: React.FormEvent) => {
    event.preventDefault();
    if (!operation || !selectedMaterial) return;
    const amount = Number(quantity);
    if (
      !quantity.trim() ||
      !Number.isFinite(amount) ||
      !(operation === 'adjust'
        ? /^-?\d{1,12}(?:\.\d{1,3})?$/.test(quantity.trim()) && amount !== 0
        : /^\d{1,12}(?:\.\d{1,3})?$/.test(quantity.trim()) && amount > 0)
    ) {
      setOperationError(
        operation === 'adjust'
          ? 'Enter a non-zero adjustment with no more than 3 decimal places.'
          : 'Enter a positive quantity with no more than 3 decimal places.'
      );
      return;
    }
    if (operation === 'adjust' && !reason.trim()) {
      setOperationError('A reason is required for manual stock adjustments.');
      return;
    }

    setSubmitting(true);
    setOperationError('');
    try {
      if (operation === 'adjust') {
        const payload: InventoryAdjustmentPayload = {
          branchId: selectedMaterial.branchId,
          materialId: selectedMaterial.materialId,
          quantityChange: amount,
          reason: reason.trim(),
        };
        await inventoryService.adjustStock(payload);
      } else {
        const payload: MaterialIssuePayload = {
          branchId: selectedMaterial.branchId,
          materialId: selectedMaterial.materialId,
          quantity: amount,
        };
        await inventoryService.issueMaterial(payload);
      }
      showToast(
        'success',
        operation === 'adjust' ? 'Stock adjusted' : 'Material issued',
        `${selectedMaterial.name} inventory was updated.`
      );
      setOperation(null);
      setSelectedMaterial(null);
      await Promise.all([loadInventory(), tab === 'transactions' && loadTransactions()]);
    } catch (error) {
      setOperationError(getErrorMessage(error));
    } finally {
      setSubmitting(false);
    }
  };

  const openDetails = async (item: InventoryItem) => {
    setDetailsLoading(true);
    setDetailsError('');
    setDetails(null);
    try {
      const detail = await inventoryService.getMaterial(item.materialId, item.branchId);
      setDetails(detail);
    } catch (error) {
      setDetailsError(getErrorMessage(error));
    } finally {
      setDetailsLoading(false);
    }
  };

  const stockColumns: TableColumn<InventoryItem>[] = [
    {
      key: 'material',
      header: 'Material',
      render: (material) => (
        <button
          type="button"
          onClick={() => void openDetails(material)}
          className="text-left"
        >
          <span className="font-medium text-slate-900 hover:underline">
            {material.name}
          </span>
          <span className="block text-xs text-slate-500">
            {material.brand} · {material.specification}
          </span>
        </button>
      ),
    },
    ...(isAdmin
      ? [{ key: 'branch', header: 'Branch', render: (material: InventoryItem) => material.branchName }]
      : []),
    {
      key: 'stock',
      header: 'Current Stock',
      align: 'right',
      render: (material) => (
        <span className="font-semibold text-slate-900">
          {material.stock} {material.unit}
        </span>
      ),
    },
    {
      key: 'reorder',
      header: 'Reorder Level',
      align: 'right',
      render: (material) => `${material.reorderLevel} ${material.unit}`,
    },
    {
      key: 'status',
      header: 'Availability',
      render: (material) => {
        if (material.stock === 0) return <StatusLabel variant="danger">Out of Stock</StatusLabel>;
        if (material.stock <= material.reorderLevel) {
          return <StatusLabel variant="warning">Low Stock</StatusLabel>;
        }
        return <StatusLabel variant="success">In Stock</StatusLabel>;
      },
    },
    ...(canManageStock
      ? [
          {
            key: 'actions',
            header: 'Actions',
            align: 'right' as const,
            render: (material: InventoryItem) => (
              <div className="flex justify-end gap-2">
                <Button
                  size="sm"
                  variant="outline"
                  onClick={() => openOperation('adjust', material)}
                >
                  Adjust
                </Button>
                <Button
                  size="sm"
                  variant="outline"
                  onClick={() => openOperation('issue', material)}
                >
                  Issue
                </Button>
              </div>
            ),
          },
        ]
      : []),
  ];

  const txColumns: TableColumn<InventoryTransaction>[] = [
    {
      key: 'date',
      header: 'Created',
      render: (transaction) => (
        <span className="text-xs">{formatDateTime(transaction.createdAt)}</span>
      ),
    },
    {
      key: 'material',
      header: 'Material',
      render: (transaction) => {
        const material = inventoryPage.content.find(
          (item) => item.materialId === transaction.materialId
        );
        return material?.name ?? `Material #${transaction.materialId}`;
      },
    },
    ...(isAdmin
      ? [
          {
            key: 'branch',
            header: 'Branch',
            render: (transaction: InventoryTransaction) => branchName(transaction.branchId),
          },
        ]
      : []),
    {
      key: 'type',
      header: 'Type',
      render: (transaction) => (
        <StatusLabel
          variant={
            transaction.transactionType === 'STOCK_IN' ||
            transaction.transactionType === 'RECEIPT' ||
            transaction.transactionType === 'RETURN' ||
            transaction.transactionType === 'TRANSFER_IN'
              ? 'success'
              : transaction.transactionType === 'STOCK_OUT' ||
                  transaction.transactionType === 'SALE' ||
                  transaction.transactionType === 'TRANSFER_OUT'
                ? 'warning'
                : 'info'
          }
        >
          {transaction.transactionType.replace(/_/g, ' ')}
        </StatusLabel>
      ),
    },
    {
      key: 'quantity',
      header: 'Quantity',
      align: 'right',
      render: (transaction) => transaction.quantity,
    },
    {
      key: 'balance',
      header: 'Previous → New',
      align: 'right',
      render: (transaction) =>
        `${transaction.previousStock} → ${transaction.newStock}`,
    },
    {
      key: 'reference',
      header: 'Reference',
      render: (transaction) =>
        transaction.referenceType
          ? `${transaction.referenceType}${transaction.referenceId ? ` #${transaction.referenceId}` : ''}`
          : '—',
    },
    {
      key: 'reason',
      header: 'Reason',
      render: (transaction) => transaction.reason || '—',
    },
  ];

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Inventory Management</h1>
        <p className="mt-0.5 text-sm text-slate-500">
          Track branch-wise material stock, reorder alerts, and audited movements.
        </p>
      </div>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
        <Card>
          <div className="flex items-center justify-between">
            <div>
              <p className="text-xs font-medium text-slate-500">Total Materials</p>
              <p className="mt-2 text-2xl font-bold tabular-nums text-slate-900">
                {allMaterialCount.toLocaleString()}
              </p>
            </div>
            <Boxes className="h-6 w-6 text-sky-700" />
          </div>
        </Card>
        <Card>
          <div className="flex items-center justify-between">
            <div>
              <p className="text-xs font-medium text-slate-500">Low-Stock Materials</p>
              <p className="mt-2 text-2xl font-bold tabular-nums text-amber-700">
                {lowStockCount.toLocaleString()}
              </p>
            </div>
            <AlertTriangle className="h-6 w-6 text-amber-600" />
          </div>
        </Card>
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
          Material Stock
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
        <div className="flex flex-wrap items-end gap-3 border-b border-slate-100 p-4">
          {tab === 'stock' ? (
            <>
              <div className="relative min-w-[220px] flex-1 sm:max-w-xs">
                <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
                <input
                  type="search"
                  value={search}
                  onChange={(event) => setSearch(event.target.value)}
                  placeholder="Search this page by material..."
                  aria-label="Search materials on this page"
                  className="w-full rounded-lg border border-slate-300 py-2 pl-9 pr-3 text-sm focus:border-navy-900 focus:outline-none focus:ring-2 focus:ring-slate-200"
                />
              </div>
              {isAdmin && (
                <div className="w-56">
                  <Select
                    label="Branch"
                    value={branchFilter}
                    onChange={(event) => {
                      setBranchFilter(event.target.value);
                      setInventoryPageNumber(1);
                    }}
                    placeholder="All branches"
                    options={branches.map((branch) => ({
                      label: branch.name,
                      value: branch.id,
                    }))}
                  />
                </div>
              )}
              <Button
                type="button"
                variant={lowStockOnly ? 'secondary' : 'outline'}
                leftIcon={<AlertTriangle className="h-4 w-4" />}
                onClick={() => {
                  setLowStockOnly((current) => !current);
                  setInventoryPageNumber(1);
                }}
              >
                {lowStockOnly ? 'Showing low stock' : 'Low-stock only'}
              </Button>
            </>
          ) : (
            <>
              {isAdmin && (
                <div className="w-56">
                  <Select
                    label="Branch"
                    value={branchFilter}
                    onChange={(event) => {
                      setBranchFilter(event.target.value);
                      setTransactionPageNumber(1);
                    }}
                    placeholder="All branches"
                    options={branches.map((branch) => ({
                      label: branch.name,
                      value: branch.id,
                    }))}
                  />
                </div>
              )}
              <div className="w-48">
                <Select
                  label="Transaction type"
                  value={transactionType}
                  onChange={(event) => {
                    setTransactionType(event.target.value);
                    setTransactionPageNumber(1);
                  }}
                  placeholder="All types"
                  options={TRANSACTION_TYPES.map((type) => ({
                    label: type.replace(/_/g, ' '),
                    value: type,
                  }))}
                />
              </div>
              <Input
                label="From date"
                type="date"
                value={fromDate}
                onChange={(event) => {
                  setFromDate(event.target.value);
                  setTransactionPageNumber(1);
                }}
              />
              <Input
                label="To date"
                type="date"
                value={toDate}
                onChange={(event) => {
                  setToDate(event.target.value);
                  setTransactionPageNumber(1);
                }}
              />
            </>
          )}
        </div>

        {tab === 'stock' ? (
          <>
            {loadError && (
              <div role="alert" className="border-b border-red-100 bg-red-50 px-5 py-3 text-sm text-red-700">
                {loadError}
                <button
                  type="button"
                  className="ml-2 font-semibold underline"
                  onClick={() => void loadInventory()}
                >
                  Retry
                </button>
              </div>
            )}
            <DataTable
              columns={stockColumns}
              data={visibleInventory}
              keyExtractor={(material) => `${material.branchId}-${material.materialId}`}
              isLoading={loading}
              emptyTitle={search ? 'No materials match this page search' : 'No inventory found'}
              emptyDescription={
                lowStockOnly ? 'No materials are at or below their reorder level.' : undefined
              }
            />
            <Pagination
              currentPage={inventoryPageNumber}
              totalPages={Math.max(1, inventoryPage.totalPages)}
              totalItems={inventoryPage.totalElements}
              pageSize={inventoryPage.size || PAGE_SIZE}
              onPageChange={setInventoryPageNumber}
            />
          </>
        ) : (
          <>
            {transactionError && (
              <div role="alert" className="border-b border-red-100 bg-red-50 px-5 py-3 text-sm text-red-700">
                {transactionError}
                <button
                  type="button"
                  className="ml-2 font-semibold underline"
                  onClick={() => void loadTransactions()}
                >
                  Retry
                </button>
              </div>
            )}
            <DataTable
              columns={txColumns}
              data={transactionsPage.content}
              keyExtractor={(transaction) => transaction.id}
              isLoading={transactionsLoading}
              emptyTitle="No inventory transactions found"
              emptyDescription="Try changing the branch, date range, or transaction type."
            />
            <Pagination
              currentPage={transactionPageNumber}
              totalPages={Math.max(1, transactionsPage.totalPages)}
              totalItems={transactionsPage.totalElements}
              pageSize={transactionsPage.size || PAGE_SIZE}
              onPageChange={setTransactionPageNumber}
            />
          </>
        )}
      </Card>

      <Modal
        isOpen={operation !== null}
        onClose={closeOperation}
        title={operation === 'adjust' ? 'Manual Stock Adjustment' : 'Issue Material'}
      >
        {operation && selectedMaterial && (
          <form onSubmit={handleOperationSubmit} className="space-y-4">
            <div className="rounded-lg bg-slate-50 p-3 text-sm">
              <p className="font-semibold text-slate-900">{selectedMaterial.name}</p>
              <p className="text-xs text-slate-500">
                {selectedMaterial.brand} · {selectedMaterial.specification}
              </p>
              <p className="mt-1 text-xs text-slate-600">
                {selectedMaterial.stock} {selectedMaterial.unit} in {selectedMaterial.branchName}
              </p>
            </div>
            <Input
              label={operation === 'adjust' ? 'Quantity change' : 'Issue quantity'}
              type="number"
              min={operation === 'adjust' ? undefined : '0.001'}
              step="0.001"
              value={quantity}
              onChange={(event) => setQuantity(event.target.value)}
              hint={
                operation === 'adjust'
                  ? 'Use a positive value to add stock or a negative value to reduce it.'
                  : 'The issue quantity must be positive and cannot exceed available stock.'
              }
              required
            />
            {operation === 'adjust' && (
              <Input
                label="Reason"
                value={reason}
                onChange={(event) => setReason(event.target.value)}
                maxLength={1000}
                placeholder="Explain the stock count correction"
                required
              />
            )}
            {operationError && (
              <p role="alert" className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">
                {operationError}
              </p>
            )}
            <div className="flex justify-end gap-2 pt-2">
              <Button type="button" variant="outline" onClick={closeOperation}>
                Cancel
              </Button>
              <Button
                type="submit"
                isLoading={submitting}
                leftIcon={
                  operation === 'adjust' ? (
                    <ArrowDownToLine className="h-4 w-4" />
                  ) : (
                    <ArrowUpFromLine className="h-4 w-4" />
                  )
                }
              >
                {operation === 'adjust' ? 'Apply adjustment' : 'Issue material'}
              </Button>
            </div>
          </form>
        )}
      </Modal>

      <Modal
        isOpen={details !== null || detailsLoading || Boolean(detailsError)}
        onClose={() => {
          if (!detailsLoading) {
            setDetails(null);
            setDetailsError('');
          }
        }}
        title="Material Stock Details"
      >
        {detailsLoading ? (
          <p className="text-sm text-slate-500">Loading material details…</p>
        ) : detailsError ? (
          <p role="alert" className="text-sm text-red-700">{detailsError}</p>
        ) : details ? (
          <dl className="grid grid-cols-2 gap-4 text-sm">
            <dt className="text-slate-500">Material</dt><dd className="font-medium">{details.name}</dd>
            <dt className="text-slate-500">Brand</dt><dd>{details.brand}</dd>
            <dt className="text-slate-500">Specification</dt><dd>{details.specification}</dd>
            <dt className="text-slate-500">Branch</dt><dd>{details.branchName} ({details.branchCode})</dd>
            <dt className="text-slate-500">Current stock</dt><dd>{details.stock} {details.unit}</dd>
            <dt className="text-slate-500">Reorder level</dt><dd>{details.reorderLevel} {details.unit}</dd>
          </dl>
        ) : null}
      </Modal>
    </div>
  );
};
