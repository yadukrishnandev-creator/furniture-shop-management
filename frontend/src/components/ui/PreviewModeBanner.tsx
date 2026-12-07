import React from 'react';
import { AlertTriangle } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';

export const PreviewModeBanner: React.FC = () => {
  const { previewMode, logout } = useAuth();
  if (!previewMode) return null;

  return (
    <div className="no-print flex flex-wrap items-center justify-between gap-2 border-b border-amber-200 bg-amber-50 px-4 py-2 text-xs text-amber-900 sm:px-6">
      <div className="flex items-center gap-2">
        <AlertTriangle className="h-4 w-4 shrink-0 text-amber-600" />
        <span>
          <strong>UI Preview Mode (Temporary Mock Data):</strong> Changes are kept in
          browser memory only and are <strong>not</strong> saved to your Spring Boot backend.
        </span>
      </div>
      <button
        type="button"
        onClick={() => void logout()}
        className="whitespace-nowrap font-semibold text-amber-950 underline hover:text-amber-700"
      >
        Exit Preview &amp; Sign In to Backend
      </button>
    </div>
  );
};
