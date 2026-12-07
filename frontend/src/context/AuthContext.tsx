import React, { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { AuthUser, LoginCredentials, UserRole } from '../types';
import { authService } from '../services/authService';
import {
  disablePreviewMode,
  enablePreviewMode,
  getPreviewUser,
  isPreviewMode,
} from '../services/mockData';
import { useToast } from './ToastContext';

interface AuthContextValue {
  user: AuthUser | null;
  isAuthenticated: boolean;
  isLoading: boolean;
  previewMode: boolean;
  login: (credentials: LoginCredentials) => Promise<void>;
  enterPreviewMode: (role: UserRole) => void;
  logout: () => Promise<void>;
  hasRole: (roles: UserRole[]) => boolean;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export const AuthProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [user, setUser] = useState<AuthUser | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [previewMode, setPreviewMode] = useState(isPreviewMode());
  const { showToast } = useToast();

  const restoreSession = useCallback(async () => {
    setIsLoading(true);
    try {
      if (isPreviewMode()) {
        setUser(getPreviewUser());
        setPreviewMode(true);
      } else {
        const currentUser = await authService.getCurrentUser();
        setUser(currentUser);
        setPreviewMode(false);
      }
    } catch {
      setUser(null);
      setPreviewMode(false);
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    void restoreSession();
  }, [restoreSession]);

  useEffect(() => {
    const handleUnauthorized = () => {
      if (!isPreviewMode()) {
        setUser(null);
        showToast('warning', 'Session Expired', 'Please sign in again to continue.');
      }
    };
    window.addEventListener('auth:unauthorized', handleUnauthorized);
    return () => window.removeEventListener('auth:unauthorized', handleUnauthorized);
  }, [showToast]);

  const login = async (credentials: LoginCredentials) => {
    const loggedInUser = await authService.login(credentials);
    setUser(loggedInUser);
    setPreviewMode(false);
  };

  const enterPreviewMode = (role: UserRole) => {
    enablePreviewMode(role);
    setPreviewMode(true);
    setUser(getPreviewUser());
    showToast(
      'info',
      'UI Preview Mode Enabled',
      'Using temporary local mock data. Changes are NOT persisted to Spring Boot.'
    );
  };

  const logout = async () => {
    await authService.logout();
    disablePreviewMode();
    setPreviewMode(false);
    setUser(null);
  };

  const hasRole = useCallback(
    (roles: UserRole[]) => {
      if (!user) return false;
      return roles.includes(user.role);
    },
    [user]
  );

  return (
    <AuthContext.Provider
      value={{
        user,
        isAuthenticated: Boolean(user),
        isLoading,
        previewMode,
        login,
        enterPreviewMode,
        logout,
        hasRole,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
};

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}
