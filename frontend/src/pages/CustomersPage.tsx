import React, { useCallback, useEffect, useState } from 'react';
import { Plus, Search, Pencil, Receipt } from 'lucide-react';
import { Card } from '../components/ui/Card';
import { Button } from '../components/ui/Button';
import { Input } from '../components/ui/Input';
import { StatusLabel } from '../components/ui/StatusLabel';
import { DataTable, TableColumn } from '../components/ui/DataTable';
import { Modal } from '../components/ui/Modal';
import { LoadingSpinner } from '../components/ui/LoadingSpinner';
import { customerService } from '../services/customerService';
import { Customer, CustomerPayload, SaleOrder } from '../types';
import { useDebounce } from '../hooks/useDebounce';
import { usePagination } from '../hooks/usePagination';
import { useToast } from '../context/ToastContext';
import { formatCurrency, formatDateTime } from '../utils/formatters';
import { getErrorMessage, normalizeApiError } from '../utils/errorUtils';
import { useDocumentTitle } from '../hooks/useDocumentTitle';

const EMPTY_CUSTOMER: CustomerPayload = {
  fullName: '',
  email: '',
  phone: '',
  address: '',
  city: '',
};

export const CustomersPage: React.FC = () => {
  useDocumentTitle('Customers');
  const { showToast } = useToast();

  const [customers, setCustomers] = useState<Customer[]>([]);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState('');
  const debouncedSearch = useDebounce(search, 300);

  const [modalOpen, setModalOpen] = useState(false);
  const [editingCustomer, setEditingCustomer] = useState<Customer | null>(null);
  const [form, setForm] = useState<CustomerPayload>(EMPTY_CUSTOMER);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [saving, setSaving] = useState(false);

  const [historyCustomer, setHistoryCustomer] = useState<Customer | null>(null);
  const [purchases, setPurchases] = useState<SaleOrder[]>([]);
  const [loadingHistory, setLoadingHistory] = useState(false);

  const loadCustomers = useCallback(async () => {
    setLoading(true);
    try {
      const data = await customerService.getAll(debouncedSearch);
      setCustomers(data);
    } catch (err) {
      showToast('error', 'Failed to load customers', getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [debouncedSearch, showToast]);

  useEffect(() => {
    void loadCustomers();
  }, [loadCustomers]);

  const pagination = usePagination(customers, 8);

  const openCreateModal = () => {
    setEditingCustomer(null);
    setForm(EMPTY_CUSTOMER);
    setErrors({});
    setModalOpen(true);
  };

  const openEditModal = (c: Customer) => {
    setEditingCustomer(c);
    setForm({
      fullName: c.fullName,
      email: c.email,
      phone: c.phone,
      address: c.address,
      city: c.city || '',
    });
    setErrors({});
    setModalOpen(true);
  };

  const openHistoryModal = async (c: Customer) => {
    setHistoryCustomer(c);
    setLoadingHistory(true);
    try {
      const data = await customerService.getPurchaseHistory(c.id);
      setPurchases(data);
    } catch (err) {
      showToast('error', 'Failed to load purchase history', getErrorMessage(err));
      setPurchases([]);
    } finally {
      setLoadingHistory(false);
    }
  };

  const validate = (): boolean => {
    const next: Record<string, string> = {};
    if (!form.fullName.trim()) next.fullName = 'Customer name is required';
    if (!form.phone.trim()) next.phone = 'Phone number is required';
    if (!form.email.trim() || !form.email.includes('@'))
      next.email = 'Valid email is required';
    if (!form.address.trim()) next.address = 'Address is required';
    setErrors(next);
    return Object.keys(next).length === 0;
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!validate()) return;
    setSaving(true);
    try {
      if (editingCustomer) {
        await customerService.update(editingCustomer.id, form);
        showToast('success', 'Customer Updated', `${form.fullName} updated.`);
      } else {
        await customerService.create(form);
        showToast('success', 'Customer Added', `${form.fullName} registered.`);
      }
      setModalOpen(false);
      await loadCustomers();
    } catch (err) {
      const normalized = normalizeApiError(err);
      if (normalized.fieldErrors) setErrors(normalized.fieldErrors);
      showToast('error', 'Save Failed', normalized.message);
    } finally {
      setSaving(false);
    }
  };

  const columns: TableColumn<Customer>[] = [
    {
      key: 'name',
      header: 'Customer',
      render: (c) => (
        <div>
          <p className="font-medium text-slate-900">{c.fullName}</p>
          <p className="text-xs text-slate-500">{c.email}</p>
        </div>
      ),
    },
    { key: 'phone', header: 'Phone', render: (c) => c.phone },
    {
      key: 'address',
      header: 'Address',
      render: (c) => (
        <span className="text-xs text-slate-600">
          {c.address}
          {c.city ? `, ${c.city}` : ''}
        </span>
      ),
    },
    {
      key: 'orders',
      header: 'Orders',
      align: 'right',
      render: (c) => c.totalOrders ?? 0,
    },
    {
      key: 'spent',
      header: 'Lifetime Spend',
      align: 'right',
      render: (c) => (
        <span className="font-semibold text-slate-900">
          {formatCurrency(c.totalSpent ?? 0)}
        </span>
      ),
    },
    {
      key: 'actions',
      header: 'Actions',
      align: 'right',
      render: (c) => (
        <div className="inline-flex items-center gap-1.5">
          <Button
            size="sm"
            variant="ghost"
            leftIcon={<Receipt className="h-3.5 w-3.5" />}
            onClick={() => void openHistoryModal(c)}
          >
            Purchases
          </Button>
          <Button
            size="sm"
            variant="outline"
            leftIcon={<Pencil className="h-3.5 w-3.5" />}
            onClick={() => openEditModal(c)}
          >
            Edit
          </Button>
        </div>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Customer Management</h1>
          <p className="mt-0.5 text-sm text-slate-500">
            Maintain customer profiles, delivery addresses, and purchase histories.
          </p>
        </div>
        <Button leftIcon={<Plus className="h-4 w-4" />} onClick={openCreateModal}>
          Add Customer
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
              placeholder="Search name, email, or phone..."
              className="w-full rounded-lg border border-slate-300 py-2 pl-9 pr-3 text-sm focus:border-navy-900 focus:outline-none focus:ring-2 focus:ring-slate-200"
            />
          </div>
        </div>

        <DataTable
          columns={columns}
          data={pagination.paginatedItems}
          keyExtractor={(c) => c.id}
          isLoading={loading}
          emptyTitle="No customers found"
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
        title={editingCustomer ? 'Update Customer' : 'Add Customer'}
      >
        <form onSubmit={handleSubmit} className="space-y-4">
          <Input
            label="Full Name"
            value={form.fullName}
            onChange={(e) => setForm({ ...form, fullName: e.target.value })}
            error={errors.fullName}
            required
          />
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
              label="Phone"
              value={form.phone}
              onChange={(e) => setForm({ ...form, phone: e.target.value })}
              error={errors.phone}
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
          <Input
            label="City"
            value={form.city || ''}
            onChange={(e) => setForm({ ...form, city: e.target.value })}
          />
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="outline" onClick={() => setModalOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" isLoading={saving}>
              {editingCustomer ? 'Save Changes' : 'Add Customer'}
            </Button>
          </div>
        </form>
      </Modal>

      <Modal
        isOpen={Boolean(historyCustomer)}
        onClose={() => setHistoryCustomer(null)}
        title={`Purchase History — ${historyCustomer?.fullName || ''}`}
        maxWidth="xl"
      >
        {loadingHistory ? (
          <LoadingSpinner label="Loading customer orders..." />
        ) : purchases.length === 0 ? (
          <p className="py-8 text-center text-sm text-slate-500">
            No purchase orders recorded for this customer yet.
          </p>
        ) : (
          <div className="divide-y divide-slate-200 border-t border-slate-100">
            {purchases.map((order) => (
              <div
                key={order.id}
                className="flex flex-wrap items-center justify-between gap-3 py-3.5"
              >
                <div>
                  <p className="font-mono text-sm font-semibold text-slate-900">
                    {order.invoiceNumber}
                  </p>
                  <p className="tabular-nums text-xs text-slate-500">
                    {formatDateTime(order.createdAt)} · {order.branchName} ·{' '}
                    {order.items.length} item(s)
                  </p>
                </div>
                <div className="flex items-center gap-4">
                  <StatusLabel
                    variant={order.paymentStatus === 'PAID' ? 'success' : 'warning'}
                  >
                    {order.paymentStatus}
                  </StatusLabel>
                  <span className="tabular-nums text-sm font-bold text-slate-900">
                    {formatCurrency(order.totalAmount)}
                  </span>
                </div>
              </div>
            ))}
          </div>
        )}
      </Modal>
    </div>
  );
};
