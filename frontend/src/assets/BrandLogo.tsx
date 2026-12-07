import React from 'react';

interface BrandLogoProps {
  collapsed?: boolean;
  darkText?: boolean;
}

export const BrandLogo: React.FC<BrandLogoProps> = ({
  collapsed = false,
  darkText = false,
}) => {
  return (
    <div className="flex items-center gap-2.5 select-none whitespace-nowrap shrink-0">
      <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-amber-500 text-navy-950">
        <svg
          className="h-5 w-5"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          strokeWidth="2.2"
          strokeLinecap="round"
          strokeLinejoin="round"
        >
          <path d="M4 11V7a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2v4" />
          <path d="M2 11h20v5a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2v-5Z" />
          <path d="M6 18v3" />
          <path d="M18 18v3" />
        </svg>
      </div>
      {!collapsed && (
        <div className="leading-tight">
          <span
            className={`block font-display text-base font-bold tracking-tight ${
              darkText ? 'text-slate-900' : 'text-white'
            }`}
          >
            OakCraft
          </span>
          <span
            className={`block text-xs font-medium ${
              darkText ? 'text-slate-500' : 'text-slate-400'
            }`}
          >
            Furniture ERP
          </span>
        </div>
      )}
    </div>
  );
};
