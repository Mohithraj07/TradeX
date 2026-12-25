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

const savedToken = typeof window !== 'undefined' ? localStorage.getItem('tradex_access_token') : null;
const savedUserRaw = typeof window !== 'undefined' ? localStorage.getItem('tradex_user') : null;
let savedUser: UserSummary | null = null;
try {
  if (savedUserRaw) savedUser = JSON.parse(savedUserRaw) as UserSummary;
} catch {
  savedUser = null;
}

export const useAuthStore = create<AuthState>((set) => ({
  token: savedToken,
  user: savedUser,
  theme: 'dark',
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
      const next = s.theme === 'dark' ? 'light' : 'dark';
      document.documentElement.classList.toggle('dark', next === 'dark');
      return { theme: next };
    }),
}));
