import React from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { useAuthStore } from './store/useAuthStore';
import { AppShell } from './components/layout/AppShell';
import { LoginPage } from './pages/LoginPage';
import { RegisterPage } from './pages/RegisterPage';
import { DashboardPage } from './pages/DashboardPage';
import { MarketsPage } from './pages/MarketsPage';
import { InstrumentDetailPage } from './pages/InstrumentDetailPage';
import { TradingTerminalPage } from './pages/TradingTerminalPage';
import { OrdersPage } from './pages/OrdersPage';
import { HoldingsPage } from './pages/HoldingsPage';
import { WatchlistsPage } from './pages/WatchlistsPage';
import { RiskAnalyticsPage } from './pages/RiskAnalyticsPage';
import { AlertsPage } from './pages/AlertsPage';
import { NotificationsPage } from './pages/NotificationsPage';
import { HeatmapPage } from './pages/HeatmapPage';
import { SimulationPage } from './pages/SimulationPage';
import { RiskCalculatorPage } from './pages/RiskCalculatorPage';
import { CoachPage } from './pages/CoachPage';
import { AnalyticsPage } from './pages/AnalyticsPage';
import { JournalPage } from './pages/JournalPage';
import { NewsPage } from './pages/NewsPage';
import { CalendarPage } from './pages/CalendarPage';
import { LearningPage } from './pages/LearningPage';
import { SettingsPage } from './pages/SettingsPage';

const queryClient = new QueryClient({
  defaultOptions: {
    queries: { retry: 1, refetchOnWindowFocus: false },
  },
});

const ProtectedRoute: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const token = useAuthStore((s) => s.token);
  if (!token) return <Navigate to="/login" replace />;
  return <>{children}</>;
};

export function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />
          <Route
            path="/"
            element={
              <ProtectedRoute>
                <AppShell />
              </ProtectedRoute>
            }
          >
            <Route index element={<DashboardPage />} />
            <Route path="markets" element={<MarketsPage />} />
            <Route path="markets/:exchange/:symbol" element={<InstrumentDetailPage />} />
            <Route path="trading" element={<TradingTerminalPage />} />
            <Route path="orders" element={<OrdersPage />} />
            <Route path="holdings" element={<HoldingsPage />} />
            <Route path="watchlists" element={<WatchlistsPage />} />
            <Route path="risk-analytics" element={<RiskAnalyticsPage />} />
            <Route path="alerts" element={<AlertsPage />} />
            <Route path="notifications" element={<NotificationsPage />} />
            <Route path="heatmap" element={<HeatmapPage />} />
            <Route path="simulation" element={<SimulationPage />} />
            <Route path="risk-calculator" element={<RiskCalculatorPage />} />
            <Route path="coach" element={<CoachPage />} />
            <Route path="analytics" element={<AnalyticsPage />} />
            <Route path="journal" element={<JournalPage />} />
            <Route path="news" element={<NewsPage />} />
            <Route path="calendar" element={<CalendarPage />} />
            <Route path="learning" element={<LearningPage />} />
            <Route path="learning/track/:trackSlug" element={<LearningPage />} />
            <Route path="learning/lesson/:lessonSlug" element={<LearningPage />} />
            <Route path="settings" element={<SettingsPage />} />
          </Route>
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </BrowserRouter>
    </QueryClientProvider>
  );
}

export default App;
