import React, { useCallback, useEffect, useState } from 'react';
import { Plus, Search, Pencil, Power } from 'lucide-react';
import { Card } from '../components/ui/Card';
import { Button } from '../components/ui/Button';
import { Input } from '../components/ui/Input';
import { Select } from '../components/ui/Select';
import { StatusLabel } from '../components/ui/StatusLabel';
import { DataTable, TableColumn } from '../components/ui/DataTable';
import { Modal } from '../components/ui/Modal';
import { ConfirmDialog } from '../components/ui/ConfirmDialog';
import { userService } from '../services/userService';
import { branchService } from '../services/branchService';
import { Branch, UserRecord, UserRole } from '../types';
import { useDebounce } from '../hooks/useDebounce';
import { usePagination } from '../hooks/usePagination';
import { useToast } from '../context/ToastContext';
import { getErrorMessage, normalizeApiError } from '../utils/errorUtils';
import { useDocumentTitle } from '../hooks/useDocumentTitle';

const ROLE_OPTIONS: { label: string; value: UserRole }[] = [
  { label: 'Admin', value: 'ADMIN' },
  { label: 'Branch Manager', value: 'BRANCH_MANAGER' },
  { label: 'Staff', value: 'STAFF' },
];

export const UsersPage: React.FC = () => {
  useDocumentTitle('User Management');
  const { showToast } = useToast();

  const [users, setUsers] = useState<UserRecord[]>([]);
  const [branches, setBranches] = useState<Branch[]>([]);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState('');
  const [roleFilter, setRoleFilter] = useState('');
  const debouncedSearch = useDebounce(search, 300);

  const [modalOpen, setModalOpen] = useState(false);
  const [editingUser, setEditingUser] = useState<UserRecord | null>(null);
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [phone, setPhone] = useState('');
  const [role, setRole] = useState<UserRole>('STAFF');
  const [branchId, setBranchId] = useState<string>('');
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [saving, setSaving] = useState(false);

  const [confirmUser, setConfirmUser] = useState<UserRecord | null>(null);
  const [toggling, setToggling] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    try {
      const [userList, branchList] = await Promise.all([
        userService.getAll(debouncedSearch),
        branchService.getAll(),
      ]);
      setUsers(userList);
      setBranches(branchList);
    } catch (err) {
      showToast('error', 'Failed to load users', getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [debouncedSearch, showToast]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  const filteredUsers = users.filter((u) => !roleFilter || u.role === roleFilter);
  const pagination = usePagination(filteredUsers, 8);

  const openCreateModal = () => {
    setEditingUser(null);
    setUsername('');
    setPassword('');
    setFullName('');
    setEmail('');
    setPhone('');
    setRole('STAFF');
    setBranchId(branches[0]?.id ? String(branches[0].id) : '');
    setErrors({});
    setModalOpen(true);
  };

  const openEditModal = (u: UserRecord) => {
    setEditingUser(u);
    setUsername(u.username);
    setPassword('');
    setFullName(u.fullName);
    setEmail(u.email);
    setPhone(u.phone || '');
    setRole(u.role);
    setBranchId(u.branchId ? String(u.branchId) : '');
    setErrors({});
    setModalOpen(true);
  };

  const validate = (): boolean => {
    const next: Record<string, string> = {};
    if (!editingUser && !username.trim()) next.username = 'Username is required';
    if (!editingUser && password.length < 6)
      next.password = 'Password must be at least 6 characters';
    if (!fullName.trim()) next.fullName = 'Full name is required';
    if (!email.trim() || !email.includes('@')) next.email = 'Valid email is required';
    if (role !== 'ADMIN' && !branchId)
      next.branchId = 'Branch assignment is required for Managers and Staff';
    setErrors(next);
    return Object.keys(next).length === 0;
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!validate()) return;
    setSaving(true);
    try {
      const parsedBranch = branchId ? Number(branchId) : null;
      if (editingUser) {
        await userService.update(editingUser.id, {
          fullName: fullName.trim(),
          email: email.trim(),
          phone: phone.trim(),
          role,
          branchId: parsedBranch,
          active: editingUser.active,
        });
        showToast('success', 'User Updated', `${fullName} has been updated.`);
      } else {
        await userService.create({
          username: username.trim(),
          password,
          fullName: fullName.trim(),
          email: email.trim(),
          phone: phone.trim(),
          role,
          branchId: parsedBranch,
          active: true,
        });
        showToast('success', 'User Created', `${fullName} has been created.`);
      }
      setModalOpen(false);
      await loadData();
    } catch (err) {
      const normalized = normalizeApiError(err);
      if (normalized.fieldErrors) setErrors(normalized.fieldErrors);
      showToast('error', 'Save Failed', normalized.message);
    } finally {
      setSaving(false);
    }
  };

  const handleToggleStatus = async () => {
    if (!confirmUser) return;
    setToggling(true);
    try {
      await userService.setActiveStatus(confirmUser.id, !confirmUser.active);
      showToast(
        'success',
        confirmUser.active ? 'User Deactivated' : 'User Activated',
        `${confirmUser.fullName} account status changed.`
      );
      setConfirmUser(null);
      await loadData();
    } catch (err) {
      showToast('error', 'Status Update Failed', getErrorMessage(err));
    } finally {
      setToggling(false);
    }
  };

  const columns: TableColumn<UserRecord>[] = [
    {
      key: 'user',
      header: 'User',
      render: (u) => (
        <div>
          <p className="font-medium text-slate-900">{u.fullName}</p>
          <p className="text-xs text-slate-500">
            @{u.username} · {u.email}
          </p>
        </div>
      ),
    },
    {
      key: 'role',
      header: 'Role',
      render: (u) => (
        <span className="text-xs font-semibold text-slate-700">
          {u.role.replace('_', ' ')}
        </span>
      ),
    },
    {
      key: 'branch',
      header: 'Assigned Branch',
      render: (u) => u.branchName || 'All / Headquarters',
    },
    {
      key: 'status',
      header: 'Status',
      render: (u) => (
        <StatusLabel variant={u.active ? 'success' : 'danger'}>
          {u.active ? 'Active' : 'Inactive'}
        </StatusLabel>
      ),
    },
    {
      key: 'actions',
      header: 'Actions',
      align: 'right',
      render: (u) => (
        <div className="inline-flex items-center gap-1.5">
          <Button
            size="sm"
            variant="outline"
            leftIcon={<Pencil className="h-3.5 w-3.5" />}
            onClick={() => openEditModal(u)}
          >
            Edit
          </Button>
          <Button
            size="sm"
            variant={u.active ? 'ghost' : 'secondary'}
            leftIcon={<Power className="h-3.5 w-3.5" />}
            onClick={() => setConfirmUser(u)}
          >
            {u.active ? 'Deactivate' : 'Activate'}
          </Button>
        </div>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">User Management</h1>
          <p className="mt-0.5 text-sm text-slate-500">
            Create staff accounts, assign roles, and map users to branches.
          </p>
        </div>
        <Button leftIcon={<Plus className="h-4 w-4" />} onClick={openCreateModal}>
          Create User
        </Button>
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
              placeholder="Search name, username, email..."
              className="w-full rounded-lg border border-slate-300 py-2 pl-9 pr-3 text-sm focus:border-navy-900 focus:outline-none focus:ring-2 focus:ring-slate-200"
            />
          </div>
          <div className="w-48">
            <Select
              value={roleFilter}
              onChange={(e) => {
                setRoleFilter(e.target.value);
                pagination.resetPage();
              }}
              placeholder="All Roles"
              options={ROLE_OPTIONS}
            />
          </div>
        </div>

        <DataTable
          columns={columns}
          data={pagination.paginatedItems}
          keyExtractor={(u) => u.id}
          isLoading={loading}
          emptyTitle="No users found"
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
        title={editingUser ? `Edit User (@${editingUser.username})` : 'Create New User'}
      >
        <form onSubmit={handleSubmit} className="space-y-4">
          {!editingUser && (
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
              <Input
                label="Username"
                value={username}
                onChange={(e) => setUsername(e.target.value)}
                error={errors.username}
                required
              />
              <Input
                label="Initial Password"
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                error={errors.password}
                required
              />
            </div>
          )}

          <Input
            label="Full Name"
            value={fullName}
            onChange={(e) => setFullName(e.target.value)}
            error={errors.fullName}
            required
          />

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Input
              label="Email"
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              error={errors.email}
              required
            />
            <Input
              label="Phone"
              value={phone}
              onChange={(e) => setPhone(e.target.value)}
            />
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Select
              label="Role"
              value={role}
              onChange={(e) => setRole(e.target.value as UserRole)}
              options={ROLE_OPTIONS}
              required
            />
            <Select
              label="Assigned Branch"
              value={branchId}
              onChange={(e) => setBranchId(e.target.value)}
              placeholder={role === 'ADMIN' ? 'Headquarters (All)' : 'Select branch...'}
              options={branches.map((b) => ({ label: `${b.name} (${b.code})`, value: b.id }))}
              error={errors.branchId}
            />
          </div>

          <div className="flex justify-end gap-2 pt-3">
            <Button type="button" variant="outline" onClick={() => setModalOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" isLoading={saving}>
              {editingUser ? 'Save Changes' : 'Create User'}
            </Button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        isOpen={Boolean(confirmUser)}
        onClose={() => setConfirmUser(null)}
        onConfirm={handleToggleStatus}
        isLoading={toggling}
        variant={confirmUser?.active ? 'danger' : 'primary'}
        title={confirmUser?.active ? 'Deactivate User?' : 'Activate User?'}
        message={`Are you sure you want to ${
          confirmUser?.active ? 'deactivate' : 'activate'
        } ${confirmUser?.fullName}?`}
        confirmLabel={confirmUser?.active ? 'Deactivate' : 'Activate'}
      />
    </div>
  );
};
