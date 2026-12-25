import type { ApiResponse, UserSummary } from '../types';
import { useAuthStore } from '../store/useAuthStore';

const BASE = '/api/v1';

interface RefreshPayload {
  accessToken: string;
  refreshToken: string;
  user: UserSummary;
}

// Single-flight promise prevents concurrent 401 responses from racing refresh-token rotation
let inFlightRefresh: Promise<string | null> | null = null;

export function getStoredToken(): string | null {
  return localStorage.getItem('tradex_access_token');
}

function getStoredRefreshToken(): string | null {
  return localStorage.getItem('tradex_refresh_token');
}

function isAuthEndpoint(path: string): boolean {
  return path.startsWith('/auth/login')
    || path.startsWith('/auth/register')
    || path.startsWith('/auth/refresh');
}

async function performTokenRefresh(): Promise<string | null> {
  if (inFlightRefresh) {
    return inFlightRefresh;
  }

  const refreshToken = getStoredRefreshToken();
  if (!refreshToken) {
    return null;
  }

  inFlightRefresh = (async () => {
    try {
      const res = await fetch(`${BASE}/auth/refresh`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ refreshToken }),
      });
      if (!res.ok) return null;
      const json = (await res.json()) as ApiResponse<RefreshPayload>;
      if (!json.success || !json.data?.accessToken || !json.data?.refreshToken) {
        return null;
      }
      useAuthStore.getState().setAuth(
        json.data.accessToken,
        json.data.refreshToken,
        json.data.user
      );
      return json.data.accessToken;
    } catch {
      return null;
    } finally {
      inFlightRefresh = null;
    }
  })();

  return inFlightRefresh;
}

function handleSessionExpired(): void {
  useAuthStore.getState().clearAuth();
  if (typeof window !== 'undefined' && window.location.pathname !== '/login' && window.location.pathname !== '/register') {
    try {
      window.location.replace('/login');
    } catch {
      // jsdom does not implement navigation
    }
  }
}

export async function apiRequest<T>(
  path: string,
  options: RequestInit = {},
  _retried = false
): Promise<T> {
  const token = getStoredToken();
  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
    ...((options.headers as Record<string, string>) || {}),
  };
  if (token) {
    headers['Authorization'] = `Bearer ${token}`;
  }

  const res = await fetch(`${BASE}${path}`, {
    ...options,
    headers,
  });

  if (res.status === 401 && !isAuthEndpoint(path)) {
    if (!_retried) {
      const newToken = await performTokenRefresh();
      if (newToken) {
        return apiRequest<T>(path, options, true);
      }
    }
    handleSessionExpired();
    throw new Error('Session expired. Please sign in again.');
  }

  const json = (await res.json()) as ApiResponse<T>;
  if (!res.ok || !json.success) {
    throw new Error(json.message || `Request failed (${res.status})`);
  }
  return json.data;
}
