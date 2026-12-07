import React, { useState } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import { Lock, User, Eye } from 'lucide-react';
import { BrandLogo } from '../assets/BrandLogo';
import { Input } from '../components/ui/Input';
import { Button } from '../components/ui/Button';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { getErrorMessage } from '../utils/errorUtils';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { UserRole } from '../types';

export const LoginPage: React.FC = () => {
  useDocumentTitle('Sign In');
  const { isAuthenticated, login, enterPreviewMode } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();
  const location = useLocation();

  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [formError, setFormError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const fromPath =
    (location.state as { from?: { pathname?: string } } | null)?.from?.pathname ||
    '/dashboard';

  if (isAuthenticated) {
    return <Navigate to={fromPath} replace />;
  }

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setFormError('');

    if (!username.trim() || !password) {
      setFormError('Username and password are required.');
      return;
    }

    setSubmitting(true);
    try {
      await login({ username: username.trim(), password });
      showToast('success', 'Signed In', 'Welcome back to OakCraft Furniture ERP.');
      navigate(fromPath, { replace: true });
    } catch (error) {
      const msg = getErrorMessage(error);
      setFormError(msg);
      showToast('error', 'Authentication Failed', msg);
    } finally {
      setSubmitting(false);
    }
  };

  const handlePreview = (role: UserRole) => {
    enterPreviewMode(role);
    navigate('/dashboard', { replace: true });
  };

  return (
    <div className="flex min-h-screen flex-col justify-center bg-slate-100 px-4 py-10 sm:px-6">
      <div className="mx-auto w-full max-w-md">
        <div className="mb-6 flex justify-center">
          <BrandLogo darkText />
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-8">
          <div className="mb-6">
            <h1 className="text-xl font-bold text-slate-900">Sign in to your account</h1>
            <p className="mt-1 text-xs text-slate-500">
              Enter your store credentials to access branch operations and billing.
            </p>
          </div>

          {formError && (
            <div className="mb-4 rounded-lg border border-red-200 bg-red-50 px-3.5 py-2.5 text-xs text-red-700">
              {formError}
            </div>
          )}

          <form onSubmit={handleSubmit} className="space-y-4">
            <div className="relative">
              <Input
                label="Username"
                name="username"
                autoComplete="username"
                placeholder="e.g. admin"
                value={username}
                onChange={(e) => setUsername(e.target.value)}
                required
              />
              <User className="pointer-events-none absolute right-3 top-8 h-4 w-4 text-slate-400" />
            </div>

            <div className="relative">
              <Input
                label="Password"
                name="password"
                type="password"
                autoComplete="current-password"
                placeholder="Enter your password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                required
              />
              <Lock className="pointer-events-none absolute right-3 top-8 h-4 w-4 text-slate-400" />
            </div>

            <Button type="submit" isLoading={submitting} className="w-full">
              Sign In
            </Button>
          </form>

          <div className="mt-7 border-t border-slate-200 pt-5">
            <div className="mb-2 flex items-center gap-1.5 text-xs font-semibold text-slate-700">
              <Eye className="h-3.5 w-3.5 text-amber-600" />
              <span>UI Preview Mode (Temporary Mock Data)</span>
            </div>
            <p className="mb-3 text-xs leading-relaxed text-slate-500">
              Explore role-based screens without a running backend. Data is temporary and
              is not saved to your Spring Boot server.
            </p>
            <div className="grid grid-cols-3 gap-2">
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => handlePreview('ADMIN')}
              >
                Admin
              </Button>
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => handlePreview('BRANCH_MANAGER')}
              >
                Manager
              </Button>
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => handlePreview('STAFF')}
              >
                Staff
              </Button>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
