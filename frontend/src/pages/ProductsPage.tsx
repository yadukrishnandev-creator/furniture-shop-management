import React, { useCallback, useEffect, useState } from 'react';
import { Plus, Search, Pencil, Eye } from 'lucide-react';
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
import { Product, ProductPayload } from '../types';
import { useDebounce } from '../hooks/useDebounce';
import { usePagination } from '../hooks/usePagination';
import { useToast } from '../context/ToastContext';
import { useAuth } from '../context/AuthContext';
import { formatCategoryLabel, formatCurrency } from '../utils/formatters';
import { getErrorMessage, normalizeApiError } from '../utils/errorUtils';
import { useDocumentTitle } from '../hooks/useDocumentTitle';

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
  const { hasRole } = useAuth();
  const canEdit = hasRole(['ADMIN', 'BRANCH_MANAGER']);

  const [products, setProducts] = useState<Product[]>([]);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState('');
  const [categoryFilter, setCategoryFilter] = useState('');
  const debouncedSearch = useDebounce(search, 300);

  const [formModalOpen, setFormModalOpen] = useState(false);
  const [editingProduct, setEditingProduct] = useState<Product | null>(null);
  const [viewingProduct, setViewingProduct] = useState<Product | null>(null);
  const [form, setForm] = useState<ProductPayload>(EMPTY_PRODUCT);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [saving, setSaving] = useState(false);

  const loadProducts = useCallback(async () => {
    setLoading(true);
    try {
      const data = await productService.getAll({
        search: debouncedSearch,
        category: categoryFilter,
      });
      setProducts(data);
    } catch (err) {
      showToast('error', 'Failed to load products', getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [debouncedSearch, categoryFilter, showToast]);

  useEffect(() => {
    void loadProducts();
  }, [loadProducts]);

  const pagination = usePagination(products, 8);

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
        await productService.update(editingProduct.id, form);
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
            onClick={() => setViewingProduct(p)}
          >
            View
          </Button>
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

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Furniture Catalog</h1>
          <p className="mt-0.5 text-sm text-slate-500">
            Browse and manage product SKUs, categories, pricing, and specifications.
          </p>
        </div>
        {canEdit && (
          <Button leftIcon={<Plus className="h-4 w-4" />} onClick={openCreateModal}>
            Add Product
          </Button>
        )}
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
        isOpen={Boolean(viewingProduct)}
        onClose={() => setViewingProduct(null)}
        title={viewingProduct?.name || 'Product Details'}
        subtitle={viewingProduct ? `SKU: ${viewingProduct.sku}` : undefined}
        maxWidth="lg"
      >
        {viewingProduct && (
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
          </div>
        )}
      </Modal>
    </div>
  );
};
