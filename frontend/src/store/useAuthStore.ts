import { create } from 'zustand';
import type { UserSummary } from '../types';

interface AuthState {
  token: string | null;
  user: UserSummary | null;
  theme: 'dark' | 'light';
  setAuth: (token: string, refreshToken: string, user: UserSummary) => void;
  clearAuth: () => void;
  toggleTheme: () => void;
}

function applyThemeClass(theme: 'dark' | 'light') {
  if (typeof document === 'undefined') return;
  document.documentElement.classList.toggle('dark', theme === 'dark');
  document.documentElement.classList.toggle('light', theme === 'light');
}

const savedToken = typeof window !== 'undefined' ? localStorage.getItem('tradex_access_token') : null;
const savedUserRaw = typeof window !== 'undefined' ? localStorage.getItem('tradex_user') : null;
const savedThemeRaw = typeof window !== 'undefined' ? localStorage.getItem('tradex_theme') : null;
const initialTheme: 'dark' | 'light' = savedThemeRaw === 'light' ? 'light' : 'dark';
applyThemeClass(initialTheme);

let savedUser: UserSummary | null = null;
try {
  if (savedUserRaw) savedUser = JSON.parse(savedUserRaw) as UserSummary;
} catch {
  savedUser = null;
}

export const useAuthStore = create<AuthState>((set) => ({
  token: savedToken,
  user: savedUser,
  theme: initialTheme,
  setAuth: (token, refreshToken, user) => {
    localStorage.setItem('tradex_access_token', token);
    localStorage.setItem('tradex_refresh_token', refreshToken);
    localStorage.setItem('tradex_user', JSON.stringify(user));
    set({ token, user });
  },
  clearAuth: () => {
    localStorage.removeItem('tradex_access_token');
    localStorage.removeItem('tradex_refresh_token');
    localStorage.removeItem('tradex_user');
    set({ token: null, user: null });
  },
  toggleTheme: () =>
    set((s) => {
      const next: 'dark' | 'light' = s.theme === 'dark' ? 'light' : 'dark';
      localStorage.setItem('tradex_theme', next);
      applyThemeClass(next);
      return { theme: next };
    }),
}));
