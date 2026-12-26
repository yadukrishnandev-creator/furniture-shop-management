import React, { useCallback, useEffect, useRef, useState } from 'react';
import { Plus, Search, Pencil, Eye, PackagePlus } from 'lucide-react';
import { Card } from '../components/ui/Card';
import { Button } from '../components/ui/Button';
import { Input } from '../components/ui/Input';
import { Select } from '../components/ui/Select';
import { Textarea } from '../components/ui/Textarea';
import { StatusLabel } from '../components/ui/StatusLabel';
import { ProductImage } from '../components/ui/ProductImage';
import { DataTable, TableColumn } from '../components/ui/DataTable';
import { Modal } from '../components/ui/Modal';
import { productService } from '../services/productService';
import { productInventoryService } from '../services/productInventoryService';
import { branchService } from '../services/branchService';
import {
  Branch,
  PageResponse,
  Product,
  ProductInventoryMovement,
  ProductInventoryTransactionType,
  ProductPayload,
  ProductStock,
} from '../types';
import { useDebounce } from '../hooks/useDebounce';
import { usePagination } from '../hooks/usePagination';
import { useToast } from '../context/ToastContext';
import { useAuth } from '../context/AuthContext';
import { formatCategoryLabel, formatCurrency, formatDateTime } from '../utils/formatters';
import { getErrorMessage, normalizeApiError } from '../utils/errorUtils';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { Pagination } from '../components/ui/Pagination';

const HISTORY_PAGE_SIZE = 10;
const PRODUCT_MOVEMENT_TYPES: ProductInventoryTransactionType[] = [
  'STOCK_IN',
  'STOCK_OUT',
  'ADJUSTMENT',
];

const emptyMovementPage = (): PageResponse<ProductInventoryMovement> => ({
  content: [],
  totalElements: 0,
  totalPages: 0,
  number: 0,
  size: HISTORY_PAGE_SIZE,
  first: true,
  last: true,
});

const CATEGORIES = [
  { label: 'Living Room', value: 'LIVING_ROOM' },
  { label: 'Bedroom', value: 'BEDROOM' },
  { label: 'Dining', value: 'DINING' },
  { label: 'Office', value: 'OFFICE' },
  { label: 'Storage', value: 'STORAGE' },
  { label: 'Outdoor', value: 'OUTDOOR' },
  { label: 'Decor', value: 'DECOR' },
];

const EMPTY_PRODUCT: ProductPayload = {
  sku: '',
  name: '',
  category: 'LIVING_ROOM',
  description: '',
  unitPrice: 0,
  costPrice: 0,
  imageUrl: '',
  material: '',
  dimensions: '',
  active: true,
};

export const ProductsPage: React.FC = () => {
  useDocumentTitle('Products');
  const { showToast } = useToast();
  const { user, hasRole } = useAuth();
  const canEdit = hasRole(['ADMIN']);
  const canManageStock = hasRole(['ADMIN', 'BRANCH_MANAGER']);
  const isAdmin = hasRole(['ADMIN']);

  const [products, setProducts] = useState<Product[]>([]);
  const [branches, setBranches] = useState<Branch[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [search, setSearch] = useState('');
  const [categoryFilter, setCategoryFilter] = useState('');
  const [branchFilter, setBranchFilter] = useState('');
  const debouncedSearch = useDebounce(search, 300);
  const productRequestSequence = useRef(0);

  const [formModalOpen, setFormModalOpen] = useState(false);
  const [editingProduct, setEditingProduct] = useState<Product | null>(null);
  const [viewingProduct, setViewingProduct] = useState<Product | null>(null);
  const [viewingProductLoading, setViewingProductLoading] = useState(false);
  const [viewingProductError, setViewingProductError] = useState('');
  const [form, setForm] = useState<ProductPayload>(EMPTY_PRODUCT);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [saving, setSaving] = useState(false);
  const [assigningProductId, setAssigningProductId] = useState<number | null>(null);

  const [productStock, setProductStock] = useState<ProductStock | null>(null);
  const [stockLoading, setStockLoading] = useState(false);
  const [stockError, setStockError] = useState('');
  const [operation, setOperation] = useState<'stockIn' | 'stockOut' | 'adjust' | null>(null);
  const [operationQuantity, setOperationQuantity] = useState('');
  const [operationReference, setOperationReference] = useState('');
  const [operationReason, setOperationReason] = useState('');
  const [operationError, setOperationError] = useState('');
  const [submittingOperation, setSubmittingOperation] = useState(false);

  const [movementPage, setMovementPage] =
    useState<PageResponse<ProductInventoryMovement>>(emptyMovementPage);
  const [movementLoading, setMovementLoading] = useState(false);
  const [movementError, setMovementError] = useState('');
  const [historyProductId, setHistoryProductId] = useState('');
  const [historyType, setHistoryType] = useState('');
  const [historyFromDate, setHistoryFromDate] = useState('');
  const [historyToDate, setHistoryToDate] = useState('');
  const [historyPageNumber, setHistoryPageNumber] = useState(0);
  const movementRequestSequence = useRef(0);
  const productDetailRequestSequence = useRef(0);

  const selectedBranchId = isAdmin
    ? branchFilter
      ? Number(branchFilter)
      : undefined
    : user?.branchId ?? undefined;

  useEffect(() => {
    if (!isAdmin) return;
    let active = true;
    branchService
      .getAll()
      .then((rows) => {
        if (!active) return;
        const activeBranches = rows.filter((branch) => branch.active);
        setBranches(activeBranches);
        setBranchFilter((current) =>
          current || (activeBranches[0] ? String(activeBranches[0].id) : '')
        );
      })
      .catch((err: unknown) => {
        if (active) showToast('error', 'Failed to load branches', getErrorMessage(err));
      });
    return () => {
      active = false;
    };
  }, [isAdmin, showToast]);

  const loadProducts = useCallback(async () => {
    const requestSequence = ++productRequestSequence.current;
    setLoading(true);
    setLoadError('');
    try {
      const data = await productService.getAll({
        search: debouncedSearch,
        category: categoryFilter,
        branchId: selectedBranchId,
      });
      if (requestSequence === productRequestSequence.current) setProducts(data);
    } catch (err) {
      const message = getErrorMessage(err);
      if (requestSequence === productRequestSequence.current) {
        setLoadError(message);
        showToast('error', 'Failed to load products', message);
      }
    } finally {
      if (requestSequence === productRequestSequence.current) setLoading(false);
    }
  }, [debouncedSearch, categoryFilter, selectedBranchId, showToast]);

  useEffect(() => {
    void loadProducts();
  }, [loadProducts]);

  const pagination = usePagination(products, 8);

  const loadMovementHistory = useCallback(async () => {
    if (!selectedBranchId) {
      setMovementPage(emptyMovementPage());
      setMovementError('Select a branch to view Product movement history.');
      return;
    }
    const requestSequence = ++movementRequestSequence.current;
    setMovementLoading(true);
    setMovementError('');
    try {
      const result = await productInventoryService.getTransactions({
        branchId: selectedBranchId,
        productId: historyProductId ? Number(historyProductId) : undefined,
        transactionType: historyType
          ? (historyType as ProductInventoryTransactionType)
          : undefined,
        fromDate: historyFromDate || undefined,
        toDate: historyToDate || undefined,
        page: historyPageNumber,
        size: HISTORY_PAGE_SIZE,
      });
      if (requestSequence === movementRequestSequence.current) setMovementPage(result);
    } catch (err) {
      const message = getErrorMessage(err);
      if (requestSequence === movementRequestSequence.current) {
        setMovementError(message);
        showToast('error', 'Failed to load Product movement history', message);
      }
    } finally {
      if (requestSequence === movementRequestSequence.current) {
        setMovementLoading(false);
      }
    }
  }, [
    historyFromDate,
    historyPageNumber,
    historyProductId,
    historyToDate,
    historyType,
    selectedBranchId,
    showToast,
  ]);

  useEffect(() => {
    setHistoryPageNumber(0);
  }, [selectedBranchId, historyProductId, historyType, historyFromDate, historyToDate]);

  useEffect(() => {
    void loadMovementHistory();
  }, [loadMovementHistory]);

  const openProductDetails = async (product: Product) => {
    const requestSequence = ++productDetailRequestSequence.current;
    setViewingProductLoading(true);
    setViewingProductError('');
    setViewingProduct(null);
    setProductStock(null);
    setStockError('');
    try {
      const detail = await productService.getById(product.id, selectedBranchId);
      if (requestSequence !== productDetailRequestSequence.current) return;
      setViewingProduct(detail);
      if (selectedBranchId && detail.branchQuantity !== null
          && detail.branchQuantity !== undefined) {
        setStockLoading(true);
        try {
          const stock = await productInventoryService.getStock(
            detail.id,
            selectedBranchId
          );
          if (requestSequence === productDetailRequestSequence.current) {
            setProductStock(stock);
          }
        } catch (err) {
          if (requestSequence === productDetailRequestSequence.current) {
            setStockError(getErrorMessage(err));
          }
        } finally {
          if (requestSequence === productDetailRequestSequence.current) {
            setStockLoading(false);
          }
        }
      }
    } catch (err) {
      if (requestSequence === productDetailRequestSequence.current) {
        setViewingProductError(getErrorMessage(err));
      }
    } finally {
      if (requestSequence === productDetailRequestSequence.current) {
        setViewingProductLoading(false);
      }
    }
  };

  const handleBranchAssignment = async (product: Product) => {
    if (!canEdit || !selectedBranchId || assigningProductId !== null) return;
    setAssigningProductId(product.id);
    try {
      await productService.assignToBranch(product.id, selectedBranchId);
      showToast(
        'success',
        'Product assigned',
        `${product.name} is now assigned to the selected branch with zero stock.`
      );
      await loadProducts();
    } catch (err) {
      const normalized = normalizeApiError(err);
      showToast('error', 'Branch assignment failed', normalized.message);
    } finally {
      setAssigningProductId(null);
    }
  };

  const openStockOperation = (kind: 'stockIn' | 'stockOut' | 'adjust') => {
    if (!canManageStock || !viewingProduct || !selectedBranchId) return;
    setOperation(kind);
    setOperationQuantity('');
    setOperationReference('');
    setOperationReason('');
    setOperationError('');
  };

  const submitStockOperation = async (event: React.FormEvent) => {
    event.preventDefault();
    if (submittingOperation || !operation || !viewingProduct || !selectedBranchId) return;
    const quantityText = operationQuantity.trim();
    const quantity = Number(quantityText);
    if (!/^-?\d+$/.test(quantityText)
        || !Number.isSafeInteger(quantity)
        || quantity === 0
        || (operation !== 'adjust' && quantity < 0)) {
      setOperationError(
        operation === 'adjust'
          ? 'Enter a non-zero whole number within the supported range.'
          : 'Enter a positive whole-unit quantity within the supported range.'
      );
      return;
    }
    const referenceId = Number(operationReference.trim());
    if (operation !== 'adjust'
        && (!/^\d+$/.test(operationReference.trim())
          || !Number.isSafeInteger(referenceId)
          || referenceId <= 0)) {
      setOperationError('Enter a positive whole-number business reference ID.');
      return;
    }
    if (operation === 'adjust' && !operationReason.trim()) {
      setOperationError('A reason is required for manual stock adjustments.');
      return;
    }

    setSubmittingOperation(true);
    setOperationError('');
    try {
      if (operation === 'stockIn') {
        await productInventoryService.stockIn({
          branchId: selectedBranchId,
          productId: viewingProduct.id,
          quantity,
          referenceType: 'MANUAL_RECEIPT',
          referenceId,
        });
      } else if (operation === 'stockOut') {
        await productInventoryService.stockOut({
          branchId: selectedBranchId,
          productId: viewingProduct.id,
          quantity,
          referenceType: 'MANUAL_ISSUE',
          referenceId,
        });
      } else {
        await productInventoryService.adjust({
          branchId: selectedBranchId,
          productId: viewingProduct.id,
          quantityChange: quantity,
          reason: operationReason.trim(),
        });
      }
      showToast(
        'success',
        'Product stock updated',
        `${viewingProduct.name} stock was updated successfully.`
      );
      setOperation(null);
      await Promise.all([
        loadProducts(),
        loadMovementHistory(),
        openProductDetails(viewingProduct),
      ]);
    } catch (err) {
      setOperationError(getErrorMessage(err));
    } finally {
      setSubmittingOperation(false);
    }
  };

  const openCreateModal = () => {
    setEditingProduct(null);
    setForm(EMPTY_PRODUCT);
    setErrors({});
    setFormModalOpen(true);
  };

  const openEditModal = (product: Product) => {
    setEditingProduct(product);
    setForm({
      sku: product.sku,
      name: product.name,
      category: product.category,
      description: product.description,
      unitPrice: product.unitPrice,
      costPrice: product.costPrice || 0,
      imageUrl: product.imageUrl || '',
      material: product.material || '',
      dimensions: product.dimensions || '',
      active: product.active,
    });
    setErrors({});
    setFormModalOpen(true);
  };

  const validate = (): boolean => {
    const next: Record<string, string> = {};
    if (!form.sku.trim()) next.sku = 'SKU is required';
    if (!form.name.trim()) next.name = 'Product name is required';
    if (!form.category) next.category = 'Category is required';
    if (form.unitPrice <= 0) next.unitPrice = 'Selling price must be greater than 0';
    if (!form.description.trim()) next.description = 'Description is required';
    setErrors(next);
    return Object.keys(next).length === 0;
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!validate()) return;
    setSaving(true);
    try {
      if (editingProduct) {
        await productService.update(
          editingProduct.id,
          form,
          editingProduct.version ?? 0
        );
        showToast('success', 'Product Updated', `${form.name} has been updated.`);
      } else {
        await productService.create(form);
        showToast('success', 'Product Added', `${form.name} added to catalog.`);
      }
      setFormModalOpen(false);
      await loadProducts();
    } catch (err) {
      const normalized = normalizeApiError(err);
      if (normalized.fieldErrors) setErrors(normalized.fieldErrors);
      showToast('error', 'Save Failed', normalized.message);
    } finally {
      setSaving(false);
    }
  };

  const columns: TableColumn<Product>[] = [
    {
      key: 'product',
      header: 'Furniture Item',
      render: (p) => (
        <div className="flex items-center gap-3">
          <ProductImage src={p.imageUrl} alt={p.name} className="h-11 w-14" />
          <div>
            <p className="font-medium text-slate-900">{p.name}</p>
            <p className="font-mono text-xs text-slate-500">{p.sku}</p>
          </div>
        </div>
      ),
    },
    {
      key: 'category',
      header: 'Category',
      render: (p) => (
        <span className="text-xs font-medium text-slate-600">
          {formatCategoryLabel(p.category)}
        </span>
      ),
    },
    {
      key: 'price',
      header: 'Unit Price',
      align: 'right',
      render: (p) => (
        <span className="tabular-nums font-semibold text-slate-900">
          {formatCurrency(p.unitPrice)}
        </span>
      ),
    },
    ...(selectedBranchId
      ? [{
          key: 'branchStock',
          header: 'Branch Stock',
          align: 'right' as const,
          render: (p: Product) => p.branchQuantity == null
            ? <span className="text-xs text-slate-500">Not assigned</span>
            : <span className="font-semibold text-slate-900">{p.branchQuantity} units</span>,
        }]
      : []),
    {
      key: 'status',
      header: 'Status',
      render: (p) => (
        <StatusLabel variant={p.active ? 'success' : 'neutral'}>
          {p.active ? 'Active' : 'Archived'}
        </StatusLabel>
      ),
    },
    {
      key: 'actions',
      header: 'Actions',
      align: 'right',
      render: (p) => (
        <div className="inline-flex items-center gap-1.5">
          <Button
            size="sm"
            variant="ghost"
            leftIcon={<Eye className="h-3.5 w-3.5" />}
            onClick={() => void openProductDetails(p)}
          >
            View
          </Button>
          {canEdit && selectedBranchId && p.branchQuantity == null && (
            <Button
              size="sm"
              variant="outline"
              isLoading={assigningProductId === p.id}
              disabled={assigningProductId !== null}
              onClick={() => void handleBranchAssignment(p)}
            >
              Assign
            </Button>
          )}
          {canEdit && (
            <Button
              size="sm"
              variant="outline"
              leftIcon={<Pencil className="h-3.5 w-3.5" />}
              onClick={() => openEditModal(p)}
            >
              Edit
            </Button>
          )}
        </div>
      ),
    },
  ];

  const movementColumns: TableColumn<ProductInventoryMovement>[] = [
    {
      key: 'date',
      header: 'Date',
      render: (movement) => (
        <span className="text-xs">{formatDateTime(movement.createdAt)}</span>
      ),
    },
    {
      key: 'product',
      header: 'Product',
      render: (movement) => (
        <div>
          <span className="font-medium text-slate-900">{movement.productName}</span>
          <span className="block text-xs text-slate-500">Product #{movement.productId}</span>
        </div>
      ),
    },
    {
      key: 'type',
      header: 'Movement',
      render: (movement) => (
        <StatusLabel
          variant={movement.transactionType === 'STOCK_IN'
            ? 'success'
            : movement.transactionType === 'STOCK_OUT'
              ? 'warning'
              : 'info'}
        >
          {movement.transactionType.replace(/_/g, ' ')}
        </StatusLabel>
      ),
    },
    {
      key: 'quantity',
      header: 'Quantity',
      align: 'right',
      render: (movement) => movement.quantity,
    },
    {
      key: 'balance',
      header: 'Previous → New',
      align: 'right',
      render: (movement) => `${movement.previousStock} → ${movement.newStock}`,
    },
    {
      key: 'reference',
      header: 'Reference',
      render: (movement) => movement.referenceType
        ? `${movement.referenceType}${movement.referenceId ? ` #${movement.referenceId}` : ''}`
        : '—',
    },
    {
      key: 'reason',
      header: 'Reason / User',
      render: (movement) => (
        <div>
          <span>{movement.reason || '—'}</span>
          {movement.createdBy && (
            <span className="block text-xs text-slate-500">by {movement.createdBy}</span>
          )}
        </div>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Furniture Catalog</h1>
          <p className="mt-0.5 text-sm text-slate-500">
            Browse and manage product SKUs, categories, pricing, and specifications.
          </p>
          {!isAdmin && (
            <p className="mt-1 text-xs text-slate-500">
              Branch: {user?.branchName || `#${user?.branchId ?? 'unassigned'}`}
            </p>
          )}
        </div>
        <div className="flex flex-wrap items-center gap-2">
          {isAdmin && (
            <div className="w-64">
              <Select
                aria-label="Product branch"
                value={branchFilter}
                onChange={(event) => {
                  productDetailRequestSequence.current += 1;
                  setBranchFilter(event.target.value);
                  setViewingProduct(null);
                  setProductStock(null);
                  setOperation(null);
                  setViewingProductLoading(false);
                  setViewingProductError('');
                }}
                placeholder="Select branch for stock"
                options={branches.map((branch) => ({
                  label: `${branch.code} · ${branch.name}`,
                  value: branch.id,
                }))}
              />
            </div>
          )}
          {canEdit && (
            <Button leftIcon={<Plus className="h-4 w-4" />} onClick={openCreateModal}>
              Add Product
            </Button>
          )}
        </div>
      </div>

      <Card noPadding>
        <div className="flex flex-wrap items-center gap-3 border-b border-slate-100 p-4">
          <div className="relative min-w-[240px] flex-1 sm:max-w-sm">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                pagination.resetPage();
              }}
              placeholder="Search name, SKU, description..."
              className="w-full rounded-lg border border-slate-300 py-2 pl-9 pr-3 text-sm focus:border-navy-900 focus:outline-none focus:ring-2 focus:ring-slate-200"
            />
          </div>
          <div className="w-52">
            <Select
              value={categoryFilter}
              onChange={(e) => {
                setCategoryFilter(e.target.value);
                pagination.resetPage();
              }}
              placeholder="All Categories"
              options={CATEGORIES}
            />
          </div>
        </div>

        {loadError && (
          <div role="alert" className="border-b border-red-100 bg-red-50 px-4 py-3 text-sm text-red-700">
            {loadError}
          </div>
        )}
        {isAdmin && !selectedBranchId && (
          <div className="border-b border-amber-100 bg-amber-50 px-4 py-3 text-sm text-amber-800">
            Select an active branch to view stock, assign products, or manage inventory.
          </div>
        )}

        <DataTable
          columns={columns}
          data={pagination.paginatedItems}
          keyExtractor={(p) => p.id}
          isLoading={loading}
          emptyTitle="No furniture products found"
          pagination={{
            currentPage: pagination.currentPage,
            totalPages: pagination.totalPages,
            totalItems: pagination.totalItems,
            pageSize: pagination.pageSize,
            onPageChange: pagination.goToPage,
          }}
        />
      </Card>

      <Card noPadding>
        <div className="flex flex-wrap items-start justify-between gap-3 border-b border-slate-100 p-4">
          <div>
            <h2 className="text-base font-semibold text-slate-900">Product Movement History</h2>
            <p className="mt-1 text-xs text-slate-500">
              Audited finished-product stock movements for the selected branch.
            </p>
          </div>
        </div>
        <div className="grid grid-cols-1 gap-3 border-b border-slate-100 p-4 sm:grid-cols-2 lg:grid-cols-4">
          <Select
            label="Product"
            value={historyProductId}
            onChange={(event) => setHistoryProductId(event.target.value)}
            placeholder="All products"
            options={products.map((product) => ({
              label: `${product.sku} · ${product.name}`,
              value: product.id,
            }))}
          />
          <Select
            label="Movement type"
            value={historyType}
            onChange={(event) => setHistoryType(event.target.value)}
            placeholder="All movement types"
            options={PRODUCT_MOVEMENT_TYPES.map((type) => ({
              label: type.replace(/_/g, ' '),
              value: type,
            }))}
          />
          <Input
            label="From date"
            type="date"
            value={historyFromDate}
            onChange={(event) => setHistoryFromDate(event.target.value)}
          />
          <Input
            label="To date"
            type="date"
            value={historyToDate}
            onChange={(event) => setHistoryToDate(event.target.value)}
          />
        </div>
        {movementError && (
          <div role="alert" className="border-b border-red-100 bg-red-50 px-4 py-3 text-sm text-red-700">
            {movementError}
          </div>
        )}
        <DataTable
          columns={movementColumns}
          data={movementPage.content}
          keyExtractor={(movement) => movement.id}
          isLoading={movementLoading}
          emptyTitle="No Product movements found"
          emptyDescription="Stock movements matching these filters will appear here."
        />
        {!movementLoading && !movementError && (
          <Pagination
            currentPage={movementPage.number + 1}
            totalPages={movementPage.totalPages}
            totalItems={movementPage.totalElements}
            pageSize={movementPage.size}
            onPageChange={(page) => setHistoryPageNumber(page - 1)}
          />
        )}
      </Card>

      <Modal
        isOpen={formModalOpen}
        onClose={() => setFormModalOpen(false)}
        title={editingProduct ? 'Edit Furniture Product' : 'Add Furniture Product'}
        maxWidth="xl"
      >
        <form onSubmit={handleSubmit} className="space-y-4">
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <Input
              label="SKU"
              value={form.sku}
              onChange={(e) => setForm({ ...form, sku: e.target.value })}
              error={errors.sku}
              placeholder="FUR-LR-001"
              required
            />
            <div className="sm:col-span-2">
              <Input
                label="Product Name"
                value={form.name}
                onChange={(e) => setForm({ ...form, name: e.target.value })}
                error={errors.name}
                required
              />
            </div>
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <Select
              label="Category"
              value={form.category}
              onChange={(e) => setForm({ ...form, category: e.target.value })}
              options={CATEGORIES}
              error={errors.category}
              required
            />
            <Input
              label="Unit Price ($)"
              type="number"
              step="0.01"
              min="0"
              value={form.unitPrice}
              onChange={(e) => setForm({ ...form, unitPrice: Number(e.target.value) })}
              error={errors.unitPrice}
              required
            />
            <Input
              label="Cost Price ($)"
              type="number"
              step="0.01"
              min="0"
              value={form.costPrice || 0}
              onChange={(e) => setForm({ ...form, costPrice: Number(e.target.value) })}
            />
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Input
              label="Material"
              value={form.material || ''}
              onChange={(e) => setForm({ ...form, material: e.target.value })}
              placeholder="e.g. Solid White Oak"
            />
            <Input
              label="Dimensions"
              value={form.dimensions || ''}
              onChange={(e) => setForm({ ...form, dimensions: e.target.value })}
              placeholder="e.g. 220 x 92 x 80 cm"
            />
          </div>

          <Input
            label="Product Image URL"
            value={form.imageUrl || ''}
            onChange={(e) => setForm({ ...form, imageUrl: e.target.value })}
            placeholder="/src/assets/images/... or https://..."
          />

          <Textarea
            label="Description"
            value={form.description}
            onChange={(e) => setForm({ ...form, description: e.target.value })}
            error={errors.description}
            required
          />

          <label className="inline-flex items-center gap-2 text-sm text-slate-700">
            <input
              type="checkbox"
              checked={form.active}
              onChange={(e) => setForm({ ...form, active: e.target.checked })}
              className="rounded border-slate-300"
            />
            Product is active and available for sale
          </label>

          <div className="flex justify-end gap-2 pt-2">
            <Button
              type="button"
              variant="outline"
              onClick={() => setFormModalOpen(false)}
            >
              Cancel
            </Button>
            <Button type="submit" isLoading={saving}>
              {editingProduct ? 'Save Changes' : 'Add Product'}
            </Button>
          </div>
        </form>
      </Modal>

      <Modal
        isOpen={Boolean(viewingProduct || viewingProductLoading || viewingProductError)}
        onClose={() => {
          if (!submittingOperation) {
            productDetailRequestSequence.current += 1;
            setViewingProduct(null);
            setViewingProductError('');
          }
        }}
        title={viewingProduct?.name || 'Product Details'}
        subtitle={viewingProduct ? `SKU: ${viewingProduct.sku}` : undefined}
        maxWidth="lg"
      >
        {viewingProductLoading && (
          <p className="py-8 text-center text-sm text-slate-500">Loading Product details…</p>
        )}
        {viewingProductError && (
          <p role="alert" className="rounded-lg bg-red-50 p-3 text-sm text-red-700">
            {viewingProductError}
          </p>
        )}
        {viewingProduct && !viewingProductLoading && (
          <div className="space-y-4">
            <ProductImage
              src={viewingProduct.imageUrl}
              alt={viewingProduct.name}
              className="h-56 w-full"
            />
            <div className="grid grid-cols-2 gap-4 rounded-lg bg-slate-50 p-4 text-sm">
              <div>
                <p className="text-xs text-slate-500">Category</p>
                <p className="font-medium text-slate-900">
                  {formatCategoryLabel(viewingProduct.category)}
                </p>
              </div>
              <div>
                <p className="text-xs text-slate-500">Selling Price</p>
                <p className="tabular-nums font-bold text-slate-900">
                  {formatCurrency(viewingProduct.unitPrice)}
                </p>
              </div>
              <div>
                <p className="text-xs text-slate-500">Material</p>
                <p className="font-medium text-slate-900">
                  {viewingProduct.material || '—'}
                </p>
              </div>
              <div>
                <p className="text-xs text-slate-500">Dimensions</p>
                <p className="font-medium text-slate-900">
                  {viewingProduct.dimensions || '—'}
                </p>
              </div>
            </div>
            <div>
              <p className="text-xs font-semibold text-slate-500">Description</p>
              <p className="mt-1 text-sm text-slate-700">{viewingProduct.description}</p>
            </div>
            <div className="rounded-lg border border-slate-200 p-4">
              <div className="flex items-center justify-between gap-3">
                <div>
                  <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                    Branch inventory
                  </p>
                  <p className="mt-1 font-medium text-slate-900">
                    {selectedBranchId
                      ? branches.find((branch) => branch.id === selectedBranchId)?.name
                        || user?.branchName
                        || `Branch #${selectedBranchId}`
                      : 'Select a branch'}
                  </p>
                </div>
                {selectedBranchId && viewingProduct.branchQuantity != null && (
                  <div className="text-right">
                    <p className="text-xs text-slate-500">Available units</p>
                    <p className="text-2xl font-bold tabular-nums text-slate-900">
                      {stockLoading ? '…' : productStock?.quantity ?? viewingProduct.branchQuantity}
                    </p>
                  </div>
                )}
              </div>
              {stockError && (
                <p role="alert" className="mt-2 text-sm text-red-700">{stockError}</p>
              )}
              {selectedBranchId && viewingProduct.branchQuantity == null && (
                <p className="mt-2 text-sm text-slate-600">
                  This Product is not assigned to the selected branch. An administrator can assign it from the catalog.
                </p>
              )}
              {selectedBranchId && viewingProduct.branchQuantity != null && canManageStock && (
                <div className="mt-4 flex flex-wrap gap-2">
                  <Button
                    size="sm"
                    leftIcon={<PackagePlus className="h-4 w-4" />}
                    disabled={!viewingProduct.active}
                    onClick={() => openStockOperation('stockIn')}
                  >
                    Stock in
                  </Button>
                  <Button
                    size="sm"
                    variant="outline"
                    onClick={() => openStockOperation('stockOut')}
                  >
                    Stock out
                  </Button>
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={!viewingProduct.active}
                    onClick={() => openStockOperation('adjust')}
                  >
                    Adjust
                  </Button>
                </div>
              )}
              {!viewingProduct.active && canManageStock && (
                <p className="mt-2 text-xs text-amber-700">
                  Inactive products may be issued, but cannot receive stock or be adjusted.
                </p>
              )}
            </div>
          </div>
        )}
      </Modal>

      <Modal
        isOpen={Boolean(operation)}
        onClose={() => {
          if (!submittingOperation) setOperation(null);
        }}
        title={
          operation === 'stockIn'
            ? 'Receive Product Stock'
            : operation === 'stockOut'
              ? 'Issue Product Stock'
              : 'Adjust Product Stock'
        }
        subtitle={
          viewingProduct
            ? `${viewingProduct.name} · ${user?.branchName ?? `Branch #${selectedBranchId}`}`
            : undefined
        }
        maxWidth="md"
      >
        <form onSubmit={submitStockOperation} className="space-y-4">
          <Input
            label={operation === 'adjust' ? 'Quantity change (whole units)' : 'Quantity (whole units)'}
            type="number"
            step="1"
            min={operation === 'adjust' ? undefined : '1'}
            value={operationQuantity}
            onChange={(event) => setOperationQuantity(event.target.value)}
            required
          />
          {operation !== 'adjust' && (
            <Input
              label="Business reference ID"
              type="number"
              step="1"
              min="1"
              value={operationReference}
              onChange={(event) => setOperationReference(event.target.value)}
              required
              hint={operation === 'stockIn'
                ? 'Recorded as a MANUAL_RECEIPT reference.'
                : 'Recorded as a MANUAL_ISSUE reference.'}
            />
          )}
          {operation === 'adjust' && (
            <Textarea
              label="Adjustment reason"
              value={operationReason}
              onChange={(event) => setOperationReason(event.target.value)}
              maxLength={1000}
              required
            />
          )}
          {operationError && (
            <p role="alert" className="rounded-lg bg-red-50 p-3 text-sm text-red-700">
              {operationError}
            </p>
          )}
          <div className="flex justify-end gap-2">
            <Button
              type="button"
              variant="outline"
              disabled={submittingOperation}
              onClick={() => setOperation(null)}
            >
              Cancel
            </Button>
            <Button type="submit" isLoading={submittingOperation}>
              {operation === 'stockIn'
                ? 'Receive stock'
                : operation === 'stockOut'
                  ? 'Issue stock'
                  : 'Save adjustment'}
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
};
