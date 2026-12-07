import {
  apiClient,
  fetchCsrfToken,
  clearCsrfToken
} from './apiClient';

import { API_ENDPOINTS } from '../config/endpoints';

import { AuthUser, LoginCredentials } from '../types';

import {
  disablePreviewMode,
  getPreviewUser,
  isPreviewMode,
} from './mockData';

export const authService = {

  async login(credentials: LoginCredentials): Promise<AuthUser> {

    disablePreviewMode();

    // Step 1: Retrieve CSRF token
    await fetchCsrfToken();

    // Step 2: Prepare login credentials
    const formBody = new URLSearchParams();

    formBody.append('username', credentials.username);
    formBody.append('password', credentials.password);

    // Step 3: Authenticate with Spring Security
    await apiClient.post(
        API_ENDPOINTS.AUTH.LOGIN,
        formBody,
        {
          headers: {
            'Content-Type':
                'application/x-www-form-urlencoded',
          },
        }
    );

    // Step 4: Refresh CSRF token after login
    clearCsrfToken();
    await fetchCsrfToken();

    // Step 5: Retrieve authenticated user
    return this.getCurrentUser();
  },

  async getCurrentUser(): Promise<AuthUser> {

    if (isPreviewMode()) {
      return getPreviewUser();
    }

    const response = await apiClient.get<AuthUser>(
        API_ENDPOINTS.AUTH.ME
    );

    return response.data;
  },

  async logout(): Promise<void> {

    if (isPreviewMode()) {
      disablePreviewMode();
      return;
    }

    try {
      await apiClient.post(API_ENDPOINTS.AUTH.LOGOUT);

      clearCsrfToken();

      await fetchCsrfToken();

    } finally {
      disablePreviewMode();
    }
  },
};