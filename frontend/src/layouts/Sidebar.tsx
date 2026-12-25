import React from 'react';
import { NavLink } from 'react-router-dom';
import {
  LayoutDashboard,
  Building2,
  Users,
  Armchair,
  Layers3,
  Boxes,
  UserCheck,
  Receipt,
  BarChart3,
  ChevronLeft,
  ChevronRight,
  X,
} from 'lucide-react';
import { BrandLogo } from '../assets/BrandLogo';
import { useAuth } from '../context/AuthContext';
import { UserRole } from '../types';

interface NavItem {
  label: string;
  to: string;
  icon: React.ReactNode;
  roles: UserRole[];
}

const NAV_ITEMS: NavItem[] = [
  {
    label: 'Dashboard',
    to: '/dashboard',
    icon: <LayoutDashboard className="h-4 w-4" />,
    roles: ['ADMIN', 'BRANCH_MANAGER', 'STAFF'],
  },
  {
    label: 'Branches',
    to: '/branches',
    icon: <Building2 className="h-4 w-4" />,
    roles: ['ADMIN'],
  },
  {
    label: 'User Management',
    to: '/users',
    icon: <Users className="h-4 w-4" />,
    roles: ['ADMIN'],
  },
  {
    label: 'Products',
    to: '/products',
    icon: <Armchair className="h-4 w-4" />,
    roles: ['ADMIN', 'BRANCH_MANAGER', 'STAFF'],
  },
  {
    label: 'Materials',
    to: '/materials',
    icon: <Layers3 className="h-4 w-4" />,
    roles: ['ADMIN', 'BRANCH_MANAGER', 'STAFF'],
  },
  {
    label: 'Inventory',
    to: '/inventory',
    icon: <Boxes className="h-4 w-4" />,
    roles: ['ADMIN', 'BRANCH_MANAGER', 'STAFF'],
  },
  {
    label: 'Customers',
    to: '/customers',
    icon: <UserCheck className="h-4 w-4" />,
    roles: ['ADMIN', 'BRANCH_MANAGER', 'STAFF'],
  },
  {
    label: 'Sales & Billing',
    to: '/sales',
    icon: <Receipt className="h-4 w-4" />,
    roles: ['ADMIN', 'BRANCH_MANAGER', 'STAFF'],
  },
  {
    label: 'Reports',
    to: '/reports',
    icon: <BarChart3 className="h-4 w-4" />,
    roles: ['ADMIN', 'BRANCH_MANAGER'],
  },
];

interface SidebarProps {
  collapsed: boolean;
  onToggleCollapse: () => void;
  mobileOpen: boolean;
  onCloseMobile: () => void;
}

export const Sidebar: React.FC<SidebarProps> = ({
  collapsed,
  onToggleCollapse,
  mobileOpen,
  onCloseMobile,
}) => {
  const { user } = useAuth();
  const allowedItems = NAV_ITEMS.filter(
    (item) => user && item.roles.includes(user.role)
  );

  const navContent = (isMobile = false) => (
    <div className="flex h-full flex-col bg-navy-900 text-slate-300">
      <div className="flex h-16 items-center justify-between border-b border-white/10 px-4">
        <BrandLogo collapsed={!isMobile && collapsed} />
        {isMobile ? (
          <button
            type="button"
            onClick={onCloseMobile}
            className="rounded-lg p-1.5 text-slate-400 hover:bg-white/10 hover:text-white"
            aria-label="Close navigation"
          >
            <X className="h-5 w-5" />
          </button>
        ) : (
          <button
            type="button"
            onClick={onToggleCollapse}
            className="hidden rounded-lg p-1.5 text-slate-400 hover:bg-white/10 hover:text-white lg:inline-flex"
            aria-label={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
          >
            {collapsed ? (
              <ChevronRight className="h-4 w-4" />
            ) : (
              <ChevronLeft className="h-4 w-4" />
            )}
          </button>
        )}
      </div>

      <nav className="flex-1 space-y-1 overflow-y-auto px-3 py-4">
        {allowedItems.map((item) => (
          <NavLink
            key={item.to}
            to={item.to}
            onClick={isMobile ? onCloseMobile : undefined}
            title={!isMobile && collapsed ? item.label : undefined}
            className={({ isActive }) =>
              `flex items-center gap-3 whitespace-nowrap rounded-lg px-3 py-2.5 text-sm font-medium transition-colors duration-150 ${
                isActive
                  ? 'bg-amber-500 text-navy-950'
                  : 'text-slate-300 hover:bg-white/5 hover:text-white'
              } ${!isMobile && collapsed ? 'justify-center px-2' : ''}`
            }
          >
            <span className="shrink-0">{item.icon}</span>
            {(isMobile || !collapsed) && <span className="truncate">{item.label}</span>}
          </NavLink>
        ))}
      </nav>
    </div>
  );

  return (
    <>
      <aside
        className={`no-print hidden shrink-0 transition-all duration-200 lg:block ${
          collapsed ? 'w-[72px]' : 'w-64'
        }`}
      >
        <div className="sticky top-0 h-screen">{navContent(false)}</div>
      </aside>

      {mobileOpen && (
        <div className="no-print fixed inset-0 z-50 flex lg:hidden">
          <div
            className="fixed inset-0 bg-slate-900/60"
            onClick={onCloseMobile}
            aria-hidden="true"
          />
          <aside className="relative z-10 h-full w-64 shadow-xl">{navContent(true)}</aside>
        </div>
      )}
    </>
  );
};
