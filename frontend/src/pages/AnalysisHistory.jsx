import { useCallback, useEffect, useMemo, useState } from 'react';
import { useLocation } from 'react-router-dom';
import { AlertCircle, Eye, History, Loader2, RefreshCw, Search } from 'lucide-react';
import { fetchAnalyses } from '../api/client';
import AnalysisReport from '../components/AnalysisReport';

export default function AnalysisHistory() {
  const location = useLocation();
  const requestedId = location.state?.selectedId || null;

  const [analyses, setAnalyses] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [query, setQuery] = useState('');
  const [selectedAnalysis, setSelectedAnalysis] = useState(null);

  const loadHistory = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await fetchAnalyses();
      const list = Array.isArray(data) ? data : [];
      setAnalyses(list);
      if (requestedId) {
        const match = list.find((a) => a.id === requestedId);
        setSelectedAnalysis(match || list[0] || null);
      } else if (list.length > 0) {
        setSelectedAnalysis((prev) =>
          prev ? list.find((a) => a.id === prev.id) || list[0] : list[0]
        );
      }
    } catch (err) {
      setError(err.message || 'Unable to load analysis history.');
    } finally {
      setLoading(false);
    }
  }, [requestedId]);

  useEffect(() => {
    loadHistory();
  }, [loadHistory]);

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return analyses;
    return analyses.filter(
      (item) =>
        item.fileName?.toLowerCase().includes(q) ||
        item.jobTitle?.toLowerCase().includes(q) ||
        item.modelUsed?.toLowerCase().includes(q)
    );
  }, [analyses, query]);

  return (
    <div className="space-y-6 animate-fade-up">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-white">Analysis History</h1>
          <p className="text-sm text-slate-400 mt-1">
            Review saved ATS scores, matched/missing skills, and AI feedback stored in PostgreSQL.
          </p>
        </div>

        <div className="flex items-center gap-2 w-full sm:w-auto">
          <div className="relative flex-1 sm:w-72">
            <Search className="h-4 w-4 text-slate-400 absolute left-3.5 top-3" />
            <input
              type="text"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Filter by file or role..."
              className="w-full rounded-xl border border-slate-700/80 bg-[#080d22] pl-10 pr-4 py-2 text-sm text-white placeholder-slate-500 focus:outline-none focus:border-cyan-400"
            />
          </div>
          <button
            type="button"
            onClick={loadHistory}
            disabled={loading}
            className="p-2.5 rounded-xl border border-slate-700/80 bg-[#080d22] text-slate-300 hover:text-white hover:border-cyan-400/50 cursor-pointer disabled:opacity-50"
            aria-label="Refresh history"
          >
            <RefreshCw className={`h-4 w-4 ${loading ? 'animate-spin text-cyan-400' : ''}`} />
          </button>
        </div>
      </div>

      <div className="neon-card rounded-2xl overflow-hidden">
        {loading ? (
          <div className="p-12 text-center text-slate-400 flex items-center justify-center gap-2 text-sm">
            <Loader2 className="h-4 w-4 animate-spin text-cyan-400" />
            <span>Loading saved analyses...</span>
          </div>
        ) : error ? (
          <div className="p-10 text-center space-y-3">
            <AlertCircle className="h-8 w-8 text-rose-400 mx-auto" />
            <p className="text-sm text-rose-300">{error}</p>
            <button
              type="button"
              onClick={loadHistory}
              className="px-4 py-2 rounded-xl border border-rose-500/40 bg-rose-500/10 text-rose-200 text-xs font-medium hover:bg-rose-500/20 cursor-pointer"
            >
              Retry
            </button>
          </div>
        ) : filtered.length === 0 ? (
          <div className="p-12 text-center">
            <History className="h-10 w-10 text-purple-400/70 mx-auto mb-3" />
            <p className="text-base font-medium text-white">No analysis records found</p>
            <p className="text-xs text-slate-400 mt-1 max-w-md mx-auto">
              Run an analysis on the Analyze Resume page to view full ATS breakdowns and AI recommendations here.
            </p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="bg-[#070b1e] text-xs uppercase tracking-wider text-slate-400 border-b border-slate-800">
                <tr>
                  <th className="px-4 sm:px-6 py-4">Resume File</th>
                  <th className="px-4 sm:px-6 py-4">Target Role</th>
                  <th className="px-4 sm:px-6 py-4">ATS Score</th>
                  <th className="px-4 sm:px-6 py-4 hidden md:table-cell">Match Score</th>
                  <th className="px-4 sm:px-6 py-4 hidden lg:table-cell">Model</th>
                  <th className="px-4 sm:px-6 py-4 text-right">Details</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-800/70">
                {filtered.map((item) => {
                  const isSelected = selectedAnalysis?.id === item.id;
                  return (
                    <tr
                      key={item.id}
                      onClick={() => setSelectedAnalysis(item)}
                      className={`transition-colors cursor-pointer ${
                        isSelected ? 'bg-cyan-500/10' : 'hover:bg-slate-800/30'
                      }`}
                    >
                      <td className="px-4 sm:px-6 py-4 font-medium text-white max-w-[180px] truncate">
                        {item.fileName}
                      </td>
                      <td className="px-4 sm:px-6 py-4 text-slate-300 max-w-[180px] truncate">
                        {item.jobTitle || 'General Evaluation'}
                      </td>
                      <td className="px-4 sm:px-6 py-4 text-cyan-300 font-semibold whitespace-nowrap">
                        {item.atsScore != null ? `${item.atsScore}/100` : '—'}
                      </td>
                      <td className="px-4 sm:px-6 py-4 text-purple-300 font-semibold hidden md:table-cell">
                        {item.matchScore != null ? `${item.matchScore}%` : '—'}
                      </td>
                      <td className="px-4 sm:px-6 py-4 text-xs text-slate-400 hidden lg:table-cell">
                        {item.modelUsed || '—'}
                      </td>
                      <td className="px-4 sm:px-6 py-4 text-right">
                        <button
                          type="button"
                          onClick={(e) => {
                            e.stopPropagation();
                            setSelectedAnalysis(item);
                          }}
                          className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-cyan-500/30 bg-cyan-500/10 text-cyan-300 text-xs font-medium hover:bg-cyan-500/20 cursor-pointer"
                        >
                          <Eye className="h-3.5 w-3.5" />
                          <span>Inspect</span>
                        </button>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {selectedAnalysis && <AnalysisReport analysis={selectedAnalysis} />}
    </div>
  );
}
