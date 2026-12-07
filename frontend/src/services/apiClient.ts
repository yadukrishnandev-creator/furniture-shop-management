import axios, {
  AxiosInstance,
  InternalAxiosRequestConfig
} from 'axios';

import { normalizeApiError } from '../utils/errorUtils';
import { API_ENDPOINTS } from '../config/endpoints';

const BASE_URL = import.meta.env.VITE_API_BASE_URL || '/';

interface CsrfResponse {
  headerName: string;
  parameterName: string;
  token: string;
}

let csrfToken: CsrfResponse | null = null;

export const apiClient: AxiosInstance = axios.create({
  baseURL: BASE_URL,
  withCredentials: true,
  timeout: 15000,
  headers: {
    Accept: 'application/json',
    'Content-Type': 'application/json',
  },
});

export async function fetchCsrfToken(): Promise<CsrfResponse> {
  const response = await apiClient.get<CsrfResponse>(
      API_ENDPOINTS.AUTH.CSRF
  );

  csrfToken = response.data;

  return csrfToken;
}

export function clearCsrfToken(): void {
  csrfToken = null;
}

apiClient.interceptors.request.use(
    async (config: InternalAxiosRequestConfig) => {

      const method = (config.method || 'get').toLowerCase();

      if (['post', 'put', 'patch', 'delete'].includes(method)) {

        const csrf = csrfToken || await fetchCsrfToken();

        config.headers.set(
            csrf.headerName,
            csrf.token
        );
      }

      return config;
    }
);

apiClient.interceptors.response.use(
    (response) => response,

    (error) => {
      const normalized = normalizeApiError(error);

      if (normalized.status === 401) {
        clearCsrfToken();

        window.dispatchEvent(
            new CustomEvent('auth:unauthorized')
        );
      }

      return Promise.reject(error);
    }
);