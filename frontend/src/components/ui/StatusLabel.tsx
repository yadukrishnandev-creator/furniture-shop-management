import React from 'react';
import { AlertTriangle, CheckCircle2, Clock, Info, XCircle } from 'lucide-react';

export type StatusVariant = 'success' | 'danger' | 'warning' | 'info' | 'neutral';

interface StatusLabelProps {
  variant?: StatusVariant;
  children: React.ReactNode;
}

/**
 * Unboxed semantic status label paired with an accessible icon (zero-pill discipline).
 */
export const StatusLabel: React.FC<StatusLabelProps> = ({
  variant = 'neutral',
  children,
}) => {
  const config: Record<StatusVariant, { textClass: string; icon: React.ReactNode }> = {
    success: {
      textClass: 'text-emerald-700',
      icon: <CheckCircle2 className="h-3.5 w-3.5 shrink-0" />,
    },
    danger: {
      textClass: 'text-red-700',
      icon: <XCircle className="h-3.5 w-3.5 shrink-0" />,
    },
    warning: {
      textClass: 'text-amber-700',
      icon: <AlertTriangle className="h-3.5 w-3.5 shrink-0" />,
    },
    info: {
      textClass: 'text-sky-700',
      icon: <Info className="h-3.5 w-3.5 shrink-0" />,
    },
    neutral: {
      textClass: 'text-slate-600',
      icon: <Clock className="h-3.5 w-3.5 shrink-0" />,
    },
  };

  return (
    <span
      className={`inline-flex items-center gap-1.5 whitespace-nowrap text-xs font-medium ${config[variant].textClass}`}
    >
      {config[variant].icon}
      <span>{children}</span>
    </span>
  );
};
