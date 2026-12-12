import { useState } from 'react';
import { NavLink, Outlet } from 'react-router-dom';
import {
  Activity,
  Cpu,
  FileSearch,
  History,
  LayoutDashboard,
  Menu,
  Sparkles,
  X,
} from 'lucide-react';

const NAV_ITEMS = [
  { to: '/', label: 'Dashboard', icon: LayoutDashboard, end: true },
  { to: '/analyze', label: 'Analyze Resume', icon: FileSearch },
  { to: '/history', label: 'Analysis History', icon: History },
];

export default function Layout({ health, healthError, onRefreshHealth }) {
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  const backendUp = health?.application?.status === 'UP';
  const dbUp = health?.database?.status === 'UP';
  const ollamaUp = health?.ollama?.status === 'UP';

  return (
    <div className="min-h-screen flex flex-col lg:flex-row text-slate-100">
      {/* Sidebar (Desktop) */}
      <aside className="hidden lg:flex lg:w-68 lg:flex-col border-r border-cyan-500/15 bg-[#070b1e]/95 backdrop-blur-xl">
        <div className="flex items-center gap-3 px-6 py-6 border-b border-slate-800/80">
          <div className="h-10 w-10 rounded-xl bg-gradient-to-br from-cyan-400 to-purple-600 p-[1px] shadow-lg shadow-cyan-500/20">
            <div className="h-full w-full rounded-[11px] bg-[#080d22] flex items-center justify-center">
              <Sparkles className="h-5 w-5 text-cyan-300" />
            </div>
          </div>
          <div>
            <p className="text-sm font-bold tracking-wide text-white">ResumeAI</p>
            <p className="text-xs text-cyan-400/90 font-medium">Local Studio • Phase 1</p>
          </div>
        </div>

        <nav className="flex-1 px-4 py-6 space-y-1.5">
          {NAV_ITEMS.map(({ to, label, icon: Icon, end }) => (
            <NavLink
              key={to}
              to={to}
              end={end}
              className={({ isActive }) =>
                `flex items-center gap-3 px-4 py-3 rounded-xl text-sm font-medium transition-all duration-200 ${
                  isActive
                    ? 'bg-gradient-to-r from-cyan-500/20 to-purple-500/20 text-white border border-cyan-400/40 shadow-md shadow-cyan-500/10'
                    : 'text-slate-400 hover:text-slate-100 hover:bg-slate-800/50 border border-transparent'
                }`
              }
            >
              <Icon className="h-4 w-4 text-cyan-400" />
              <span>{label}</span>
            </NavLink>
          ))}
        </nav>

        <div className="p-4 m-4 rounded-xl border border-purple-500/20 bg-purple-950/20">
          <div className="flex items-center gap-2 text-xs font-semibold text-purple-300 mb-1.5">
            <Cpu className="h-3.5 w-3.5" />
            <span>Zero-Cloud Privacy</span>
          </div>
          <p className="text-xs text-slate-400 leading-relaxed">
            Runs 100% locally with Spring Boot, PostgreSQL, and Ollama. No account required.
          </p>
        </div>
      </aside>

      {/* Main Container */}
      <div className="flex-1 flex flex-col min-w-0">
        {/* Top Bar */}
        <header className="sticky top-0 z-30 border-b border-slate-800/80 bg-[#060a1b]/85 backdrop-blur-md">
          <div className="flex flex-wrap items-center justify-between gap-2 px-4 sm:px-8 py-3.5">
            <div className="flex items-center gap-3">
              <button
                type="button"
                onClick={() => setMobileMenuOpen((prev) => !prev)}
                className="lg:hidden p-2 rounded-lg border border-slate-700/80 text-slate-300 hover:text-white hover:border-cyan-400/40"
                aria-label="Toggle navigation"
              >
                {mobileMenuOpen ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
              </button>
              <div className="lg:hidden flex items-center gap-2">
                <Sparkles className="h-5 w-5 text-cyan-400" />
                <span className="font-bold text-sm text-white">ResumeAI</span>
              </div>
              <div className="hidden lg:flex items-center gap-2 text-xs text-slate-400">
                <Activity className="h-3.5 w-3.5 text-cyan-400" />
                <span>Open Workspace</span>
                <span className="text-slate-600">/</span>
                <span className="text-slate-200 font-medium">Direct Access Mode</span>
              </div>
            </div>

            <div className="flex flex-wrap items-center gap-1.5 sm:gap-3">
              <StatusPill label="API" ok={backendUp} error={Boolean(healthError)} />
              <StatusPill label="DB" ok={dbUp} error={Boolean(healthError)} />
              <StatusPill label="Ollama" ok={ollamaUp} warn={!ollamaUp} />
              <button
                type="button"
                onClick={onRefreshHealth}
                className="text-xs font-medium px-2.5 sm:px-3 py-1.5 rounded-lg border border-cyan-500/30 bg-cyan-500/10 text-cyan-300 hover:bg-cyan-500/20 transition-colors cursor-pointer"
              >
                <span className="sm:hidden">Sync</span>
                <span className="hidden sm:inline">Sync Health</span>
              </button>
            </div>
          </div>

          {/* Mobile Nav Drawer */}
          {mobileMenuOpen && (
            <nav className="lg:hidden px-4 pb-4 space-y-1 border-t border-slate-800/70 pt-3">
              {NAV_ITEMS.map(({ to, label, icon: Icon, end }) => (
                <NavLink
                  key={to}
                  to={to}
                  end={end}
                  onClick={() => setMobileMenuOpen(false)}
                  className={({ isActive }) =>
                    `flex items-center gap-3 px-4 py-2.5 rounded-xl text-sm font-medium ${
                      isActive
                        ? 'bg-cyan-500/15 text-white border border-cyan-400/30'
                        : 'text-slate-400 hover:text-white hover:bg-slate-800/50'
                    }`
                  }
                >
                  <Icon className="h-4 w-4 text-cyan-400" />
                  <span>{label}</span>
                </NavLink>
              ))}
            </nav>
          )}
        </header>

        {/* Page Content */}
        <main className="flex-1 p-4 sm:p-8 max-w-7xl w-full mx-auto">
          <Outlet />
        </main>
      </div>
    </div>
  );
}

function StatusPill({ label, ok, warn = false, error = false }) {
  let dotClass = 'bg-slate-500';
  let borderClass = 'border-slate-700/80 text-slate-300 bg-slate-900/70';

  if (ok) {
    dotClass = 'bg-emerald-400 shadow-[0_0_8px_#34d399]';
    borderClass = 'border-emerald-500/30 text-emerald-200 bg-emerald-500/10';
  } else if (warn && !error) {
    dotClass = 'bg-amber-400';
    borderClass = 'border-amber-500/30 text-amber-200 bg-amber-500/10';
  } else if (error || !ok) {
    dotClass = 'bg-rose-400';
    borderClass = 'border-rose-500/30 text-rose-200 bg-rose-500/10';
  }

  return (
    <span className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-medium border ${borderClass}`}>
      <span className={`h-1.5 w-1.5 rounded-full ${dotClass}`} />
      {label}
    </span>
  );
}
