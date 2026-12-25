import axios from 'axios';
import { ApiError } from '../types';

export function normalizeApiError(error: unknown): ApiError {
  if (axios.isAxiosError(error)) {
    const status = error.response?.status ?? 0;
    const data = error.response?.data as
      | {
          message?: string;
          detail?: string;
          error?: string;
          errors?: Record<string, string>;
          fieldErrors?: Record<string, string>;
          path?: string;
          timestamp?: string;
        }
      | undefined;

    const fieldErrors = data?.fieldErrors || data?.errors;

    if (status === 400) {
      return {
        status,
        message:
          data?.message ||
          data?.detail ||
          'Validation failed. Please check the submitted fields.',
        fieldErrors,
        path: data?.path,
        timestamp: data?.timestamp,
      };
    }

    if (status === 401) {
      return {
        status,
        message:
          data?.message ||
          data?.detail ||
          'Your session has expired or credentials are invalid.',
      };
    }

    if (status === 403) {
      return {
        status,
        message:
          data?.message ||
          data?.detail ||
          'You do not have permission to perform this action.',
      };
    }

    if (status === 404) {
      return {
        status,
        message: data?.message || data?.detail || 'The requested resource was not found.',
      };
    }

    if (status === 409) {
      return {
        status,
        message:
          data?.message ||
          data?.detail ||
          'A conflict occurred (e.g., duplicate record or constraint violation).',
      };
    }

    if (status >= 500) {
      return {
        status,
        message:
          data?.message ||
          data?.detail ||
          'An internal server error occurred on the backend. Please try again later.',
      };
    }

    if (!error.response) {
      return {
        status: 0,
        message:
          'Unable to connect to the Spring Boot server. Verify http://localhost:8080 is running and CORS is enabled.',
      };
    }

    return {
      status,
      message: data?.message || data?.detail || data?.error || error.message,
    };
  }

  if (error instanceof Error) {
    return { status: 0, message: error.message };
  }

  return { status: 0, message: 'An unexpected error occurred.' };
}

export function getErrorMessage(error: unknown): string {
  return normalizeApiError(error).message;
}
