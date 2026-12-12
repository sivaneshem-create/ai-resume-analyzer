import { useCallback, useEffect, useState } from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import Layout from './components/Layout';
import Dashboard from './pages/Dashboard';
import AnalyzeResume from './pages/AnalyzeResume';
import AnalysisHistory from './pages/AnalysisHistory';
import { fetchDashboardSummary, fetchHealth } from './api/client';

export default function App() {
  const [health, setHealth] = useState(null);
  const [healthError, setHealthError] = useState('');
  const [summary, setSummary] = useState(null);

  const loadStatus = useCallback(async () => {
    try {
      const [healthData, summaryData] = await Promise.all([
        fetchHealth(),
        fetchDashboardSummary().catch(() => null),
      ]);
      setHealth(healthData);
      setHealthError('');
      if (summaryData) {
        setSummary(summaryData);
      }
    } catch (err) {
      setHealthError(err.message || 'Backend unavailable');
    }
  }, []);

  useEffect(() => {
    loadStatus();
  }, [loadStatus]);

  return (
    <BrowserRouter>
      <Routes>
        <Route
          element={
            <Layout
              health={health}
              healthError={healthError}
              onRefreshHealth={loadStatus}
            />
          }
        >
          <Route
            path="/"
            element={
              <Dashboard
                health={health}
                healthError={healthError}
                summary={summary}
                onUploadSuccess={loadStatus}
              />
            }
          />
          <Route
            path="/analyze"
            element={<AnalyzeResume health={health} onUploadSuccess={loadStatus} />}
          />
          <Route path="/history" element={<AnalysisHistory summary={summary} />} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Route>
      </Routes>
    </BrowserRouter>
  );
}
