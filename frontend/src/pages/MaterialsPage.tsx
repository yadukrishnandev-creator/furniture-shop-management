import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { AlertCircle, Layers3, Pencil, Plus, RefreshCw, Search } from 'lucide-react';
import { Button } from '../components/ui/Button';
import { Card } from '../components/ui/Card';
import { DataTable, TableColumn } from '../components/ui/DataTable';
import { EmptyState } from '../components/ui/EmptyState';
import { Input } from '../components/ui/Input';
import { Modal } from '../components/ui/Modal';
import { Select } from '../components/ui/Select';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { useDebounce } from '../hooks/useDebounce';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { usePagination } from '../hooks/usePagination';
import { branchService } from '../services/branchService';
import { materialService } from '../services/materialService';
import { Branch, CreateMaterialPayload, Material, UpdateMaterialPayload } from '../types';
import { getErrorMessage, normalizeApiError } from '../utils/errorUtils';

interface MaterialForm {
  name: string;
  brand: string;
  specification: string;
  unit: string;
  price: string;
  stock: string;
  branchId: string;
}

const EMPTY_FORM: MaterialForm = {
  name: '',
  brand: '',
  specification: '',
  unit: '',
  price: '',
  stock: '',
  branchId: '',
};

const INR_FORMATTER = new Intl.NumberFormat('en-IN', {
  style: 'currency',
  currency: 'INR',
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

function formFromMaterial(material: Material): MaterialForm {
  return {
    name: material.name,
    brand: material.brand,
    specification: material.specification,
    unit: material.unit,
    price: String(material.price),
    stock: String(material.stock),
    branchId: String(material.branchId),
  };
}

export const MaterialsPage: React.FC = () => {
  useDocumentTitle('Material Catalogue');
  const { user, hasRole } = useAuth();
  const { showToast } = useToast();
  const isAdmin = hasRole(['ADMIN']);
  const canEdit = hasRole(['ADMIN', 'BRANCH_MANAGER']);

  const [materials, setMaterials] = useState<Material[]>([]);
  const [branches, setBranches] = useState<Branch[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [search, setSearch] = useState('');
  const [branchFilter, setBranchFilter] = useState('');
  const [unitFilter, setUnitFilter] = useState('');
  const debouncedSearch = useDebounce(search, 300);

  const [modalOpen, setModalOpen] = useState(false);
  const [editingMaterial, setEditingMaterial] = useState<Material | null>(null);
  const [form, setForm] = useState<MaterialForm>(EMPTY_FORM);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [saving, setSaving] = useState(false);
  const [conflict, setConflict] = useState('');
  const [conflictCanRefresh, setConflictCanRefresh] = useState(false);
  const [refreshingConflict, setRefreshingConflict] = useState(false);

  const loadMaterials = useCallback(async () => {
    setLoading(true);
    setLoadError('');

    try {
      if (!user) {
        setMaterials([]);
        return;
      }

      if (user.role === 'ADMIN') {
        const activeBranches = (await branchService.getAll()).filter(
          (branch) => branch.active
        );
        setBranches(activeBranches);

        const selectedBranch = activeBranches.find(
          (branch) => String(branch.id) === branchFilter
        );
        const branchesToLoad = branchFilter && selectedBranch
          ? [selectedBranch]
          : activeBranches;

        if (branchFilter && !selectedBranch) setBranchFilter('');

        const branchMaterials = await Promise.all(
          branchesToLoad.map((branch) => materialService.getAll(branch.id))
        );
        setMaterials(branchMaterials.flat());
      } else {
        if (!user.branchId) {
          throw new Error('Your account is not assigned to a branch.');
        }
        setBranches([]);
        const branchMaterials = await materialService.getAll(user.branchId);
        setMaterials(branchMaterials);
      }
    } catch (error) {
      const message = getErrorMessage(error);
      setLoadError(message);
      showToast('error', 'Failed to load materials', message);
    } finally {
      setLoading(false);
    }
  }, [branchFilter, showToast, user]);

  useEffect(() => {
    void loadMaterials();
  }, [loadMaterials]);

  const availableBranches = useMemo(() => {
    if (isAdmin) return branches;
    if (user?.branchId) {
      return [{
        id: user.branchId,
        name: user.branchName || `Assigned branch (${user.branchId})`,
        active: true,
        code: '',
        address: '',
        city: '',
        phone: '',
        email: '',
      }];
    }
    return [];
  }, [branches, isAdmin, user]);

  const visibleMaterials = useMemo(() => {
    const query = debouncedSearch.trim().toLowerCase();
    return materials.filter((material) => {
      const matchesSearch = !query || [
        material.name,
        material.brand,
        material.specification,
        material.unit,
        material.branchName,
      ].some((value) => value.toLowerCase().includes(query));
      const matchesUnit = !unitFilter || material.unit === unitFilter;
      return matchesSearch && matchesUnit;
    });
  }, [debouncedSearch, materials, unitFilter]);

  const pagination = usePagination(visibleMaterials, 8);
  const units = useMemo(
    () => [...new Set(materials.map((material) => material.unit))].sort(),
    [materials]
  );

  const openCreateModal = () => {
    setEditingMaterial(null);
    setErrors({});
    setConflict('');
    setConflictCanRefresh(false);
    const defaultBranchId = isAdmin
      ? branchFilter || (branches.length === 1 ? String(branches[0].id) : '')
      : user?.branchId ? String(user.branchId) : '';
    setForm({ ...EMPTY_FORM, branchId: defaultBranchId });
    setModalOpen(true);
  };

  const openEditModal = (material: Material) => {
    setEditingMaterial(material);
    setForm(formFromMaterial(material));
    setErrors({});
    setConflict('');
    setConflictCanRefresh(false);
    setModalOpen(true);
  };

  const updateForm = (field: keyof MaterialForm, value: string) => {
    setForm((current) => ({ ...current, [field]: value }));
    setErrors((current) => {
      const next = { ...current };
      delete next[field];
      return next;
    });
  };

  const validate = (): boolean => {
    const next: Record<string, string> = {};
    const requiredFields: Array<keyof Pick<
      MaterialForm,
      'name' | 'brand' | 'specification' | 'unit'
    >> = ['name', 'brand', 'specification', 'unit'];
    const maxLengths: Record<string, number> = {
      name: 120,
      brand: 100,
      specification: 255,
      unit: 30,
    };

    requiredFields.forEach((field) => {
      const value = form[field].trim();
      if (!value) {
        next[field] = field === 'name'
          ? 'Material name is required'
          : `${field[0].toUpperCase()}${field.slice(1)} is required`;
      } else if (value.length > maxLengths[field]) {
        next[field] = `${field[0].toUpperCase()}${field.slice(1)} must not exceed ${maxLengths[field]} characters`;
      }
    });

    if (!/^\d{1,12}(?:\.\d{1,2})?$/.test(form.price) || Number(form.price) <= 0) {
      next.price = 'Price must be greater than zero with up to 12 integer and 2 decimal digits';
    }
    if (!/^\d{1,12}(?:\.\d{1,3})?$/.test(form.stock)) {
      next.stock = 'Stock must be zero or more with up to 12 integer and 3 decimal digits';
    }
    if (!form.branchId || !Number.isInteger(Number(form.branchId)) || Number(form.branchId) <= 0) {
      next.branchId = 'Select a valid branch';
    } else if (!availableBranches.some((branch) => branch.id === Number(form.branchId))) {
      next.branchId = 'Select an active branch';
    }

    setErrors(next);
    return Object.keys(next).length === 0;
  };

  const refreshConflictedMaterial = async () => {
    if (!editingMaterial) return;
    setRefreshingConflict(true);
    try {
      const latest = await materialService.getById(
        editingMaterial.id,
        editingMaterial.branchId
      );
      setEditingMaterial(latest);
      setForm(formFromMaterial(latest));
      setConflict('');
      setConflictCanRefresh(false);
      setErrors({});
      setMaterials((current) =>
        current.map((material) => material.id === latest.id ? latest : material)
      );
      showToast('success', 'Material refreshed', 'The latest version is loaded. Review it before saving again.');
    } catch (error) {
      showToast('error', 'Refresh Failed', getErrorMessage(error));
    } finally {
      setRefreshingConflict(false);
    }
  };

  const handleSubmit = async (event: React.FormEvent) => {
    event.preventDefault();
    if (!validate()) return;

    const payload: CreateMaterialPayload = {
      name: form.name.trim(),
      brand: form.brand.trim(),
      specification: form.specification.trim(),
      unit: form.unit.trim(),
      price: Number(form.price),
      stock: Number(form.stock),
      branchId: Number(form.branchId),
    };

    setSaving(true);
    setConflict('');
    setConflictCanRefresh(false);
    try {
      if (editingMaterial) {
        const updatePayload: UpdateMaterialPayload = {
          ...payload,
          version: editingMaterial.version,
        };
        await materialService.update(editingMaterial.id, updatePayload);
        showToast('success', 'Material Updated', `${payload.name} has been updated.`);
      } else {
        await materialService.create(payload);
        showToast('success', 'Material Added', `${payload.name} has been added to the catalogue.`);
      }
      setModalOpen(false);
      await loadMaterials();
    } catch (error) {
      const normalized = normalizeApiError(error);
      if (normalized.fieldErrors) setErrors(normalized.fieldErrors);
      if (normalized.status === 409 && editingMaterial) {
        const duplicateConflict = normalized.message.toLowerCase().includes('already exists');
        setConflictCanRefresh(!duplicateConflict);
        setConflict(
          duplicateConflict
            ? 'A material with these details already exists in this branch. Change the name, brand, specification, or unit.'
            : 'This material changed since it was opened. Refresh the latest version before trying again.'
        );
      }
      showToast('error', 'Save Failed', normalized.message);
    } finally {
      setSaving(false);
    }
  };

  const columns: TableColumn<Material>[] = [
    {
      key: 'material',
      header: 'Material',
      render: (material) => (
        <div className="min-w-[180px]">
          <p className="font-medium text-slate-900">{material.name}</p>
          <p className="text-xs text-slate-500">{material.brand}</p>
        </div>
      ),
    },
    {
      key: 'specification',
      header: 'Specification',
      render: (material) => (
        <span className="block min-w-[160px] max-w-xs whitespace-normal text-slate-600">
          {material.specification}
        </span>
      ),
    },
    { key: 'unit', header: 'Unit', render: (material) => material.unit },
    {
      key: 'price',
      header: 'Price',
      align: 'right',
      render: (material) => (
        <span className="font-semibold text-slate-900">
          {INR_FORMATTER.format(material.price)}
        </span>
      ),
    },
    {
      key: 'stock',
      header: 'Stock',
      align: 'right',
      render: (material) => <span className="font-medium">{material.stock} {material.unit}</span>,
    },
    ...(isAdmin
      ? [{ key: 'branch', header: 'Branch', render: (material: Material) => material.branchName }]
      : []),
    ...(canEdit
      ? [{
          key: 'actions',
          header: 'Actions',
          align: 'right' as const,
          render: (material: Material) => (
            <Button
              size="sm"
              variant="outline"
              leftIcon={<Pencil className="h-3.5 w-3.5" />}
              onClick={() => openEditModal(material)}
            >
              Edit
            </Button>
          ),
        }]
      : []),
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Material Catalogue</h1>
          <p className="mt-0.5 text-sm text-slate-500">
            Browse branch materials, specifications, pricing, and available stock.
          </p>
        </div>
        {canEdit && (
          <Button
            leftIcon={<Plus className="h-4 w-4" />}
            onClick={openCreateModal}
            disabled={!availableBranches.length}
          >
            Add Material
          </Button>
        )}
      </div>

      <Card noPadding>
        <div className="flex flex-wrap items-center gap-3 border-b border-slate-100 p-4">
          <div className="relative min-w-[220px] flex-1 sm:max-w-sm">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={search}
              onChange={(event) => {
                setSearch(event.target.value);
                pagination.resetPage();
              }}
              placeholder="Search name, brand, specification..."
              className="w-full rounded-lg border border-slate-300 py-2 pl-9 pr-3 text-sm focus:border-navy-900 focus:outline-none focus:ring-2 focus:ring-slate-200"
              aria-label="Search materials"
            />
          </div>
          {isAdmin && (
            <div className="w-56">
              <Select
                value={branchFilter}
                onChange={(event) => {
                  setBranchFilter(event.target.value);
                  pagination.resetPage();
                }}
                placeholder="All active branches"
                options={branches.map((branch) => ({
                  label: branch.name,
                  value: branch.id,
                }))}
                aria-label="Filter by branch"
              />
            </div>
          )}
          <div className="w-44">
            <Select
              value={unitFilter}
              onChange={(event) => {
                setUnitFilter(event.target.value);
                pagination.resetPage();
              }}
              placeholder="All units"
              options={units.map((unit) => ({ label: unit, value: unit }))}
              aria-label="Filter by unit"
            />
          </div>
          <Button
            type="button"
            variant="outline"
            size="sm"
            leftIcon={<RefreshCw className="h-3.5 w-3.5" />}
            onClick={() => void loadMaterials()}
          >
            Refresh
          </Button>
        </div>

        {loadError ? (
          <div className="p-6">
            <EmptyState
              title="Materials could not be loaded"
              description={loadError}
              icon={<AlertCircle className="h-6 w-6" />}
              action={
                <Button
                  type="button"
                  variant="outline"
                  leftIcon={<RefreshCw className="h-4 w-4" />}
                  onClick={() => void loadMaterials()}
                >
                  Try Again
                </Button>
              }
            />
          </div>
        ) : (
          <DataTable
            columns={columns}
            data={pagination.paginatedItems}
            keyExtractor={(material) => material.id}
            isLoading={loading}
            emptyTitle="No materials found"
            emptyDescription="Try changing your search or filters, or add a material to this branch."
            pagination={{
              currentPage: pagination.currentPage,
              totalPages: pagination.totalPages,
              totalItems: pagination.totalItems,
              pageSize: pagination.pageSize,
              onPageChange: pagination.goToPage,
            }}
          />
        )}
      </Card>

      <Modal
        isOpen={modalOpen}
        onClose={() => setModalOpen(false)}
        title={editingMaterial ? 'Edit Material' : 'Add Material'}
        subtitle={editingMaterial ? `Version ${editingMaterial.version}` : undefined}
        maxWidth="xl"
      >
        <form onSubmit={handleSubmit} className="space-y-4">
          {conflict && (
            <div className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-amber-200 bg-amber-50 p-3 text-sm text-amber-900">
              <p>{conflict}</p>
              {conflictCanRefresh && (
                <Button
                  type="button"
                  size="sm"
                  variant="outline"
                  isLoading={refreshingConflict}
                  onClick={() => void refreshConflictedMaterial()}
                >
                  Refresh Material
                </Button>
              )}
            </div>
          )}

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Input
              label="Material Name"
              value={form.name}
              onChange={(event) => updateForm('name', event.target.value)}
              error={errors.name}
              maxLength={120}
              required
            />
            <Input
              label="Brand"
              value={form.brand}
              onChange={(event) => updateForm('brand', event.target.value)}
              error={errors.brand}
              maxLength={100}
              required
            />
          </div>
          <Input
            label="Specification"
            value={form.specification}
            onChange={(event) => updateForm('specification', event.target.value)}
            error={errors.specification}
            maxLength={255}
            required
          />
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Input
              label="Unit"
              value={form.unit}
              onChange={(event) => updateForm('unit', event.target.value)}
              error={errors.unit}
              maxLength={30}
              placeholder="e.g. sheet, kg, metre"
              required
            />
            <Select
              label="Branch"
              value={form.branchId}
              onChange={(event) => updateForm('branchId', event.target.value)}
              options={availableBranches.map((branch) => ({
                label: branch.name,
                value: branch.id,
              }))}
              placeholder="Select a branch"
              error={errors.branchId}
              disabled={!isAdmin || Boolean(editingMaterial)}
              required
            />
          </div>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Input
              label="Price (INR)"
              type="number"
              min="0.01"
              step="0.01"
              value={form.price}
              onChange={(event) => updateForm('price', event.target.value)}
              error={errors.price}
              hint="Greater than zero; up to 2 decimal places."
              required
            />
            <Input
              label="Stock"
              type="number"
              min="0"
              step="0.001"
              value={form.stock}
              onChange={(event) => updateForm('stock', event.target.value)}
              error={errors.stock}
              hint="Zero or more; up to 3 decimal places."
              required
            />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="outline" onClick={() => setModalOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" isLoading={saving}>
              {editingMaterial ? 'Save Changes' : 'Add Material'}
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
};
