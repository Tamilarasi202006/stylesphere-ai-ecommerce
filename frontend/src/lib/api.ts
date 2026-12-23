import axios from 'axios';
import type { ApiError } from '../types';

export const TOKEN_KEY = 'stylesphere_token';

const apiBaseUrl =
  (import.meta.env.VITE_API_URL as string | undefined)?.trim() ||
  'http://localhost:8080/api';

const api = axios.create({
  baseURL: apiBaseUrl,
  headers: {
    'Content-Type': 'application/json',
  },
});

api.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY);
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

/** Extracts a user-friendly error message from an Axios/ApiError response. */
export function extractApiErrorMessage(err: unknown, fallback: string): string {
  if (axios.isAxiosError<ApiError>(err)) {
    return err.response?.data?.message || fallback;
  }
  return 'Unable to reach the server. Please try again.';
}

export default api;
