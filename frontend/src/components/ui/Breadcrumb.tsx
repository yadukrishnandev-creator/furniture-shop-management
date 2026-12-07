import React from 'react';
import { Link, useLocation } from 'react-router-dom';
import { ChevronRight, Home } from 'lucide-react';

const ROUTE_LABELS: Record<string, string> = {
  dashboard: 'Dashboard',
  branches: 'Branches',
  users: 'User Management',
  products: 'Products',
  inventory: 'Inventory',
  customers: 'Customers',
  sales: 'Sales & Billing',
  reports: 'Reports',
};

export const Breadcrumb: React.FC = () => {
  const location = useLocation();
  const segments = location.pathname.split('/').filter(Boolean);

  return (
    <nav aria-label="Breadcrumb" className="flex items-center gap-1.5 text-xs text-slate-500">
      <Link
        to="/dashboard"
        className="flex items-center gap-1 font-medium text-slate-500 hover:text-slate-800 whitespace-nowrap"
      >
        <Home className="h-3.5 w-3.5" />
        <span className="hidden sm:inline">Home</span>
      </Link>
      {segments.map((segment, index) => {
        const path = `/${segments.slice(0, index + 1).join('/')}`;
        const label = ROUTE_LABELS[segment] || segment;
        const isLast = index === segments.length - 1;
        return (
          <React.Fragment key={path}>
            <ChevronRight className="h-3.5 w-3.5 text-slate-400" />
            {isLast ? (
              <span className="font-semibold text-slate-800 whitespace-nowrap">{label}</span>
            ) : (
              <Link to={path} className="hover:text-slate-800 whitespace-nowrap">
                {label}
              </Link>
            )}
          </React.Fragment>
        );
      })}
    </nav>
  );
};
