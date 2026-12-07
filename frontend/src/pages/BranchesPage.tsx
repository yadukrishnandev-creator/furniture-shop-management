import React, { useCallback, useEffect, useState } from 'react';
import { Plus, Search, Pencil, Power } from 'lucide-react';
import { Card } from '../components/ui/Card';
import { Button } from '../components/ui/Button';
import { Input } from '../components/ui/Input';
import { StatusLabel } from '../components/ui/StatusLabel';
import { DataTable, TableColumn } from '../components/ui/DataTable';
import { Modal } from '../components/ui/Modal';
import { ConfirmDialog } from '../components/ui/ConfirmDialog';
import { branchService } from '../services/branchService';
import { Branch, BranchPayload } from '../types';
import { useDebounce } from '../hooks/useDebounce';
import { usePagination } from '../hooks/usePagination';
import { useToast } from '../context/ToastContext';
import { getErrorMessage, normalizeApiError } from '../utils/errorUtils';
import { useDocumentTitle } from '../hooks/useDocumentTitle';

const EMPTY_FORM: BranchPayload = {
  code: '',
  name: '',
  address: '',
  city: '',
  phone: '',
  email: '',
  managerName: '',
  active: true,
};

export const BranchesPage: React.FC = () => {
  useDocumentTitle('Branch Management');
  const { showToast } = useToast();

  const [branches, setBranches] = useState<Branch[]>([]);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState('');
  const debouncedSearch = useDebounce(search, 300);

  const [modalOpen, setModalOpen] = useState(false);
  const [editingBranch, setEditingBranch] = useState<Branch | null>(null);
  const [form, setForm] = useState<BranchPayload>(EMPTY_FORM);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [saving, setSaving] = useState(false);

  const [confirmTarget, setConfirmTarget] = useState<Branch | null>(null);
  const [toggling, setToggling] = useState(false);

  const loadBranches = useCallback(async () => {
    setLoading(true);
    try {
      const data = await branchService.getAll(debouncedSearch);
      setBranches(data);
    } catch (err) {
      showToast('error', 'Failed to load branches', getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [debouncedSearch, showToast]);

  useEffect(() => {
    void loadBranches();
  }, [loadBranches]);

  const pagination = usePagination(branches, 8);

  const openCreateModal = () => {
    setEditingBranch(null);
    setForm(EMPTY_FORM);
    setErrors({});
    setModalOpen(true);
  };

  const openEditModal = (branch: Branch) => {
    setEditingBranch(branch);
    setForm({
      code: branch.code,
      name: branch.name,
      address: branch.address,
      city: branch.city,
      phone: branch.phone,
      email: branch.email,
      managerName: branch.managerName || '',
      active: branch.active,
    });
    setErrors({});
    setModalOpen(true);
  };

  const validate = (): boolean => {
    const next: Record<string, string> = {};
    if (!form.code.trim()) next.code = 'Branch code is required';
    if (!form.name.trim()) next.name = 'Branch name is required';
    if (!form.city.trim()) next.city = 'City is required';
    if (!form.address.trim()) next.address = 'Address is required';
    if (!form.phone.trim()) next.phone = 'Phone is required';
    if (!form.email.trim() || !form.email.includes('@'))
      next.email = 'Valid email is required';
    setErrors(next);
    return Object.keys(next).length === 0;
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!validate()) return;
    setSaving(true);
    try {
      if (editingBranch) {
        await branchService.update(editingBranch.id, form);
        showToast('success', 'Branch Updated', `${form.name} has been updated.`);
      } else {
        await branchService.create(form);
        showToast('success', 'Branch Created', `${form.name} has been added.`);
      }
      setModalOpen(false);
      await loadBranches();
    } catch (err) {
      const normalized = normalizeApiError(err);
      if (normalized.fieldErrors) setErrors(normalized.fieldErrors);
      showToast('error', 'Operation Failed', normalized.message);
    } finally {
      setSaving(false);
    }
  };

  const handleToggleStatus = async () => {
    if (!confirmTarget) return;
    setToggling(true);
    try {
      await branchService.setActiveStatus(confirmTarget.id, !confirmTarget.active);
      showToast(
        'success',
        confirmTarget.active ? 'Branch Deactivated' : 'Branch Activated',
        `${confirmTarget.name} status updated.`
      );
      setConfirmTarget(null);
      await loadBranches();
    } catch (err) {
      showToast('error', 'Status Update Failed', getErrorMessage(err));
    } finally {
      setToggling(false);
    }
  };

  const columns: TableColumn<Branch>[] = [
    {
      key: 'code',
      header: 'Code',
      render: (b) => <span className="font-mono text-xs font-semibold">{b.code}</span>,
    },
    {
      key: 'name',
      header: 'Branch Name',
      render: (b) => (
        <div>
          <p className="font-medium text-slate-900">{b.name}</p>
          <p className="text-xs text-slate-500">{b.address}</p>
        </div>
      ),
    },
    { key: 'city', header: 'City', render: (b) => b.city },
    {
      key: 'contact',
      header: 'Contact',
      render: (b) => (
        <div className="text-xs">
          <p>{b.phone}</p>
          <p className="text-slate-500">{b.email}</p>
        </div>
      ),
    },
    {
      key: 'status',
      header: 'Status',
      render: (b) => (
        <StatusLabel variant={b.active ? 'success' : 'neutral'}>
          {b.active ? 'Active' : 'Inactive'}
        </StatusLabel>
      ),
    },
    {
      key: 'actions',
      header: 'Actions',
      align: 'right',
      render: (b) => (
        <div className="inline-flex items-center gap-1.5">
          <Button
            size="sm"
            variant="outline"
            leftIcon={<Pencil className="h-3.5 w-3.5" />}
            onClick={() => openEditModal(b)}
          >
            Edit
          </Button>
          <Button
            size="sm"
            variant={b.active ? 'ghost' : 'secondary'}
            leftIcon={<Power className="h-3.5 w-3.5" />}
            onClick={() => setConfirmTarget(b)}
          >
            {b.active ? 'Deactivate' : 'Activate'}
          </Button>
        </div>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Branch Management</h1>
          <p className="mt-0.5 text-sm text-slate-500">
            Manage showroom and warehouse locations across the organization.
          </p>
        </div>
        <Button leftIcon={<Plus className="h-4 w-4" />} onClick={openCreateModal}>
          Add Branch
        </Button>
      </div>

      <Card noPadding>
        <div className="border-b border-slate-100 p-4">
          <div className="relative max-w-sm">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                pagination.resetPage();
              }}
              placeholder="Search by branch name, code, or city..."
              className="w-full rounded-lg border border-slate-300 py-2 pl-9 pr-3 text-sm focus:border-navy-900 focus:outline-none focus:ring-2 focus:ring-slate-200"
            />
          </div>
        </div>

        <DataTable
          columns={columns}
          data={pagination.paginatedItems}
          keyExtractor={(b) => b.id}
          isLoading={loading}
          emptyTitle="No branches found"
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
        isOpen={modalOpen}
        onClose={() => setModalOpen(false)}
        title={editingBranch ? 'Edit Branch' : 'Add New Branch'}
      >
        <form onSubmit={handleSubmit} className="space-y-4">
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Input
              label="Branch Code"
              value={form.code}
              onChange={(e) => setForm({ ...form, code: e.target.value })}
              error={errors.code}
              placeholder="e.g. BR-004"
              required
            />
            <Input
              label="Branch Name"
              value={form.name}
              onChange={(e) => setForm({ ...form, name: e.target.value })}
              error={errors.name}
              placeholder="e.g. Northside Gallery"
              required
            />
          </div>
          <Input
            label="Street Address"
            value={form.address}
            onChange={(e) => setForm({ ...form, address: e.target.value })}
            error={errors.address}
            required
          />
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Input
              label="City"
              value={form.city}
              onChange={(e) => setForm({ ...form, city: e.target.value })}
              error={errors.city}
              required
            />
            <Input
              label="Phone"
              value={form.phone}
              onChange={(e) => setForm({ ...form, phone: e.target.value })}
              error={errors.phone}
              required
            />
          </div>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Input
              label="Email"
              type="email"
              value={form.email}
              onChange={(e) => setForm({ ...form, email: e.target.value })}
              error={errors.email}
              required
            />
            <Input
              label="Manager Name"
              value={form.managerName || ''}
              onChange={(e) => setForm({ ...form, managerName: e.target.value })}
            />
          </div>
          <div className="flex justify-end gap-2 pt-3">
            <Button type="button" variant="outline" onClick={() => setModalOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" isLoading={saving}>
              {editingBranch ? 'Save Changes' : 'Create Branch'}
            </Button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        isOpen={Boolean(confirmTarget)}
        onClose={() => setConfirmTarget(null)}
        onConfirm={handleToggleStatus}
        isLoading={toggling}
        variant={confirmTarget?.active ? 'danger' : 'primary'}
        title={confirmTarget?.active ? 'Deactivate Branch?' : 'Activate Branch?'}
        message={`Are you sure you want to ${
          confirmTarget?.active ? 'deactivate' : 'activate'
        } "${confirmTarget?.name}"?`}
        confirmLabel={confirmTarget?.active ? 'Deactivate' : 'Activate'}
      />
    </div>
  );
};
