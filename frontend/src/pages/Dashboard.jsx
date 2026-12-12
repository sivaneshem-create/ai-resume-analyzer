import { useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  AlertCircle,
  ArrowRight,
  BarChart3,
  CheckCircle2,
  Cpu,
  Database,
  FileText,
  Layers,
  Loader2,
  ShieldCheck,
  Sparkles,
  UploadCloud,
} from 'lucide-react';
import { uploadResume } from '../api/client';

const FEATURES = [
  {
    title: 'Document Extraction',
    description: 'Apache PDFBox & Apache POI extract clean text from PDF and DOCX resumes.',
    icon: FileText,
    accent: 'text-cyan-300 bg-cyan-500/15 border-cyan-500/30',
  },
  {
    title: 'Local AI Engine',
    description: 'Private local inference via Ollama (Qwen 3 4B) with graceful deterministic fallback.',
    icon: Cpu,
    accent: 'text-purple-300 bg-purple-500/15 border-purple-500/30',
  },
  {
    title: 'Explainable ATS Score',
    description: 'Transparent 100-point scoring across skills, requirements, projects, and formatting.',
    icon: Layers,
    accent: 'text-sky-300 bg-sky-500/15 border-sky-500/30',
  },
  {
    title: 'PostgreSQL Persistence',
    description: 'Flyway-managed schema for resumes, job descriptions, analyses, and recommendations.',
    icon: Database,
    accent: 'text-indigo-300 bg-indigo-500/15 border-indigo-500/30',
  },
];

const MAX_FILE_SIZE_BYTES = 10 * 1024 * 1024;

export default function Dashboard({ health, healthError, summary, onUploadSuccess }) {
  const navigate = useNavigate();
  const [selectedFile, setSelectedFile] = useState(null);
  const [uploading, setUploading] = useState(false);
  const [progress, setProgress] = useState(0);
  const [uploadError, setUploadError] = useState('');
  const uploadLockRef = useRef(false);

  const totalAnalyses = summary?.totalAnalyses ?? 0;
  const totalResumes = summary?.totalResumes ?? 0;
  const recentAnalyses = summary?.recentAnalyses ?? [];

  const handleFileChange = (file) => {
    setUploadError('');
    setProgress(0);
    if (!file) {
      setSelectedFile(null);
      return;
    }
    const lower = file.name.toLowerCase();
    if (!lower.endsWith('.pdf') && !lower.endsWith('.docx')) {
      setSelectedFile(null);
      setUploadError('Only .pdf and .docx resumes are supported.');
      return;
    }
    if (file.size === 0 || file.size > MAX_FILE_SIZE_BYTES) {
      setSelectedFile(null);
      setUploadError('File must be non-empty and under 10 MB.');
      return;
    }
    setSelectedFile(file);
  };

  const handleQuickUpload = async () => {
    if (!selectedFile || uploadLockRef.current) return;
    uploadLockRef.current = true;
    setUploading(true);
    setUploadError('');
    setProgress(10);

    try {
      const saved = await uploadResume(selectedFile, setProgress);
      if (typeof onUploadSuccess === 'function') {
        await onUploadSuccess();
      }
      navigate('/analyze', { state: { selectedResume: saved } });
    } catch (err) {
      setUploadError(err.message || 'Upload failed.');
      setProgress(0);
    } finally {
      uploadLockRef.current = false;
      setUploading(false);
    }
  };

  return (
    <div className="space-y-8 animate-fade-up">
      {/* Backend Offline Alert */}
      {healthError && (
        <div className="rounded-xl border border-rose-500/40 bg-rose-500/10 p-4 flex items-start gap-3 text-xs sm:text-sm text-rose-200">
          <AlertCircle className="h-5 w-5 text-rose-400 shrink-0 mt-0.5" />
          <div>
            <span className="font-semibold text-white">Backend unreachable:</span> {healthError}. Ensure Spring Boot is running on port 8081 and PostgreSQL is available.
          </div>
        </div>
      )}

      {/* Application Overview Hero */}
      <section className="relative overflow-hidden rounded-2xl border border-cyan-500/25 bg-gradient-to-br from-[#0d1636] via-[#0a1029] to-[#170e33] p-6 sm:p-8 shadow-2xl">
        <div className="absolute -right-16 -top-16 h-56 w-56 rounded-full bg-cyan-500/10 blur-3xl pointer-events-none" />
        <div className="absolute -bottom-20 left-1/3 h-56 w-56 rounded-full bg-purple-600/15 blur-3xl pointer-events-none" />

        <div className="relative flex flex-col lg:flex-row lg:items-center lg:justify-between gap-6">
          <div className="space-y-3 max-w-2xl">
            <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-cyan-500/10 border border-cyan-400/30 text-cyan-300 text-xs font-semibold">
              <Sparkles className="h-3.5 w-3.5" />
              <span>Local AI Resume Intelligence • Direct Access</span>
            </div>
            <h1 className="text-2xl sm:text-3xl font-bold tracking-tight text-white">
              AI Resume Analyzer Dashboard
            </h1>
            <p className="text-sm sm:text-base text-slate-300 leading-relaxed">
              Evaluate resumes against job descriptions locally with full data ownership.
              Spring Boot 3.5, PostgreSQL, and Ollama Qwen 3 4B work seamlessly with zero login barriers.
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-3">
            <Link
              to="/analyze"
              className="inline-flex items-center gap-2 px-5 py-3 rounded-xl bg-gradient-to-r from-cyan-500 to-purple-600 text-white text-sm font-semibold shadow-lg shadow-cyan-500/25 hover:brightness-110 transition-all"
            >
              <span>Open Analyzer</span>
              <ArrowRight className="h-4 w-4" />
            </Link>
            <Link
              to="/history"
              className="inline-flex items-center gap-2 px-5 py-3 rounded-xl border border-slate-700 bg-slate-900/70 text-slate-200 text-sm font-medium hover:border-purple-400/50 transition-colors"
            >
              <span>View History</span>
            </Link>
          </div>
        </div>
      </section>

      {/* KPI Metrics Row */}
      <section className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
        <MetricCard
          title="Total Analyses"
          value={String(totalAnalyses)}
          subtitle="Stored in PostgreSQL"
          icon={BarChart3}
          glow="from-cyan-500/20 to-sky-500/5"
        />
        <MetricCard
          title="Uploaded Resumes"
          value={String(totalResumes)}
          subtitle="PDF & DOCX extracted"
          icon={FileText}
          glow="from-purple-500/20 to-indigo-500/5"
        />
        <MetricCard
          title="Backend & Database"
          value={health?.database?.status || (healthError ? 'OFFLINE' : 'CHECKING')}
          subtitle={health?.database?.engine || 'Waiting for port 8081'}
          icon={Database}
          glow="from-emerald-500/20 to-cyan-500/5"
        />
        <MetricCard
          title="Local AI (Ollama)"
          value={health?.ollama?.status || (healthError ? 'UNKNOWN' : 'CHECKING')}
          subtitle={
            health?.ollama?.modelAvailable
              ? `Ready: ${health.ollama.configuredModel}`
              : `Target: ${health?.ollama?.configuredModel || 'qwen3:4b'}`
          }
          icon={Cpu}
          glow="from-fuchsia-500/20 to-purple-500/5"
        />
      </section>

      {/* Upload Resume Card + Recent Analysis Section */}
      <section className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Upload Resume Card */}
        <div className="lg:col-span-5 neon-card rounded-2xl p-6 flex flex-col justify-between space-y-4">
          <div className="space-y-4">
            <div className="flex items-center justify-between">
              <h2 className="text-lg font-semibold text-white">Quick Upload Resume</h2>
              <span className="text-xs px-2.5 py-1 rounded-full bg-purple-500/15 border border-purple-400/30 text-purple-300 font-medium">
                PDF / DOCX
              </span>
            </div>

            <label
              onDragOver={(e) => e.preventDefault()}
              onDrop={(e) => {
                e.preventDefault();
                handleFileChange(e.dataTransfer.files?.[0] || null);
              }}
              className="group flex flex-col items-center justify-center rounded-xl border-2 border-dashed border-cyan-500/30 bg-[#070c20]/80 px-6 py-8 text-center cursor-pointer hover:border-cyan-400/70 hover:bg-cyan-500/5 transition-all"
            >
              <div className="h-12 w-12 rounded-xl bg-cyan-500/15 border border-cyan-400/30 flex items-center justify-center mb-3 group-hover:scale-105 transition-transform">
                <UploadCloud className="h-6 w-6 text-cyan-300" />
              </div>
              <p className="text-sm font-medium text-slate-100 break-all">
                {selectedFile ? selectedFile.name : 'Drop PDF or DOCX resume here'}
              </p>
              <p className="text-xs text-slate-400 mt-1">
                {selectedFile
                  ? `${(selectedFile.size / 1024).toFixed(1)} KB ready`
                  : 'Supports .pdf and .docx up to 10 MB'}
              </p>
              <input
                type="file"
                accept=".pdf,.docx"
                onChange={(e) => handleFileChange(e.target.files?.[0] || null)}
                className="hidden"
              />
            </label>

            {uploading && (
              <div className="space-y-1">
                <div className="flex justify-between text-xs text-slate-300">
                  <span>Uploading &amp; extracting text...</span>
                  <span>{progress}%</span>
                </div>
                <div className="h-2 w-full rounded-full bg-slate-800 overflow-hidden">
                  <div
                    className="h-full bg-gradient-to-r from-cyan-400 to-purple-500 transition-all"
                    style={{ width: `${progress}%` }}
                  />
                </div>
              </div>
            )}

            {uploadError && (
              <div className="rounded-xl border border-rose-500/40 bg-rose-500/10 p-3 flex items-start gap-2 text-xs text-rose-200">
                <AlertCircle className="h-4 w-4 text-rose-400 shrink-0 mt-0.5" />
                <span>{uploadError}</span>
              </div>
            )}
          </div>

          <div className="pt-4 border-t border-slate-800/80 flex flex-wrap items-center justify-between gap-3">
            <div className="flex items-center gap-2 text-xs text-slate-400">
              <ShieldCheck className="h-4 w-4 text-cyan-400 shrink-0" />
              <span>Processed 100% locally</span>
            </div>
            {selectedFile ? (
              <button
                type="button"
                onClick={handleQuickUpload}
                disabled={uploading}
                className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-gradient-to-r from-cyan-500 to-purple-600 text-white text-xs font-semibold hover:brightness-110 disabled:opacity-60 cursor-pointer"
              >
                {uploading && <Loader2 className="h-3.5 w-3.5 animate-spin" />}
                <span>{uploading ? 'Uploading...' : 'Upload & Analyze →'}</span>
              </button>
            ) : (
              <Link
                to="/analyze"
                className="text-xs font-semibold text-cyan-300 hover:text-cyan-200 whitespace-nowrap"
              >
                Go to Analyzer →
              </Link>
            )}
          </div>
        </div>

        {/* Recent Analysis Section */}
        <div className="lg:col-span-7 neon-card rounded-2xl p-6 flex flex-col">
          <div className="flex items-center justify-between mb-5">
            <div>
              <h2 className="text-lg font-semibold text-white">Recent Analyses</h2>
              <p className="text-xs text-slate-400 mt-0.5">
                Click any recent evaluation to inspect the full report
              </p>
            </div>
            <Link
              to="/history"
              className="text-xs font-semibold text-purple-300 hover:text-purple-200"
            >
              View all →
            </Link>
          </div>

          {recentAnalyses.length === 0 ? (
            <div className="flex-1 flex flex-col items-center justify-center rounded-xl border border-slate-800/90 bg-[#060a1b]/70 p-8 text-center">
              <CheckCircle2 className="h-9 w-9 text-cyan-400/70 mb-3" />
              <p className="text-sm font-medium text-slate-200">No resume analyses recorded yet</p>
              <p className="text-xs text-slate-400 max-w-md mt-1.5 leading-relaxed">
                Upload a PDF or DOCX resume and run an ATS + Qwen 3 4B evaluation to see recent scores and recommendations here.
              </p>
            </div>
          ) : (
            <div className="divide-y divide-slate-800/70">
              {recentAnalyses.map((item) => (
                <Link
                  key={item.id}
                  to="/history"
                  state={{ selectedId: item.id }}
                  className="py-3.5 px-2 -mx-2 rounded-lg flex flex-col sm:flex-row sm:items-center justify-between gap-2 sm:gap-4 hover:bg-slate-800/40 transition-colors"
                >
                  <div className="min-w-0">
                    <p className="text-sm font-medium text-white truncate">{item.fileName}</p>
                    <p className="text-xs text-slate-400 truncate">{item.targetRole}</p>
                  </div>
                  <div className="flex items-center gap-2 shrink-0">
                    {item.atsScore != null && (
                      <span className="text-xs font-semibold px-2.5 py-1 rounded-full bg-purple-500/15 text-purple-300 border border-purple-500/30">
                        ATS {item.atsScore}/100
                      </span>
                    )}
                    <span className="text-xs font-semibold px-2.5 py-1 rounded-full bg-cyan-500/15 text-cyan-300 border border-cyan-500/30">
                      {item.matchScore != null ? `${item.matchScore}% Match` : item.status}
                    </span>
                  </div>
                </Link>
              ))}
            </div>
          )}
        </div>
      </section>

      {/* Feature Overview */}
      <section className="space-y-4">
        <div>
          <h2 className="text-lg font-semibold text-white">Platform Capabilities</h2>
          <p className="text-xs text-slate-400">
            End-to-end local resume intelligence stack
          </p>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
          {FEATURES.map(({ title, description, icon: Icon, accent }) => (
            <div key={title} className="neon-card rounded-2xl p-5">
              <div className={`h-10 w-10 rounded-xl border flex items-center justify-center mb-4 ${accent}`}>
                <Icon className="h-5 w-5" />
              </div>
              <h3 className="text-sm font-semibold text-white mb-1.5">{title}</h3>
              <p className="text-xs text-slate-400 leading-relaxed">{description}</p>
            </div>
          ))}
        </div>
      </section>
    </div>
  );
}

function MetricCard({ title, value, subtitle, icon: Icon, glow }) {
  return (
    <div className="neon-card rounded-2xl p-5 relative overflow-hidden">
      <div className={`absolute inset-0 bg-gradient-to-br ${glow} opacity-60 pointer-events-none`} />
      <div className="relative flex items-start justify-between gap-3">
        <div className="min-w-0">
          <p className="text-xs font-medium text-slate-400 uppercase tracking-wider">{title}</p>
          <p className="text-2xl font-bold text-white mt-2 truncate">{value}</p>
          <p className="text-xs text-slate-400 mt-1 truncate">{subtitle}</p>
        </div>
        <div className="h-10 w-10 rounded-xl bg-slate-900/80 border border-cyan-500/20 flex items-center justify-center shrink-0">
          <Icon className="h-5 w-5 text-cyan-300" />
        </div>
      </div>
    </div>
  );
}
