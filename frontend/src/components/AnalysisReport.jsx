import {
  AlertTriangle,
  Award,
  Briefcase,
  CheckCircle2,
  Cpu,
  GraduationCap,
  Layers,
  Lightbulb,
  Tag,
  XCircle,
} from 'lucide-react';

const PRIORITY_STYLES = {
  HIGH: 'bg-rose-500/15 text-rose-300 border-rose-500/35',
  MEDIUM: 'bg-amber-500/15 text-amber-300 border-amber-500/35',
  LOW: 'bg-cyan-500/15 text-cyan-300 border-cyan-500/35',
};

export default function AnalysisReport({ analysis }) {
  if (!analysis) return null;

  const isFallback = analysis.aiStatus && analysis.aiStatus !== 'COMPLETED';

  return (
    <div className="space-y-6 animate-fade-up">
      {/* Header Score Summary */}
      <div className="neon-card rounded-2xl p-6">
        <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-6">
          <div className="space-y-2 max-w-2xl">
            <div className="flex flex-wrap items-center gap-2">
              <span className="text-xs font-semibold px-2.5 py-1 rounded-full bg-cyan-500/15 text-cyan-300 border border-cyan-500/30">
                Analysis #{analysis.id}
              </span>
              <span className="text-xs font-medium px-2.5 py-1 rounded-full bg-purple-500/15 text-purple-300 border border-purple-500/30 inline-flex items-center gap-1.5">
                <Cpu className="h-3 w-3" />
                {analysis.modelUsed || 'qwen3:4b'}
              </span>
              {isFallback && (
                <span className="text-xs font-medium px-2.5 py-1 rounded-full bg-amber-500/15 text-amber-300 border border-amber-500/35 inline-flex items-center gap-1">
                  <AlertTriangle className="h-3 w-3" />
                  Deterministic Fallback
                </span>
              )}
            </div>
            <h2 className="text-xl font-bold text-white">
              {analysis.fileName} — {analysis.jobTitle || 'General Evaluation'}
            </h2>
            {analysis.company && (
              <p className="text-xs text-slate-400">Company: {analysis.company}</p>
            )}
            <p className="text-sm text-slate-300 leading-relaxed pt-1">{analysis.summary}</p>
            {analysis.aiNote && (
              <p className="text-xs text-slate-400 pt-1">{analysis.aiNote}</p>
            )}
          </div>

          <div className="flex items-center gap-4 shrink-0">
            <div className="rounded-2xl border border-cyan-400/35 bg-[#070d24] px-6 py-4 text-center min-w-[130px]">
              <p className="text-[11px] uppercase tracking-wider text-slate-400 font-semibold">
                ATS Score
              </p>
              <p className="text-3xl font-extrabold text-cyan-300 mt-1">
                {analysis.atsScore ?? 0}
                <span className="text-sm font-normal text-slate-400"> / 100</span>
              </p>
            </div>
            <div className="rounded-2xl border border-purple-400/35 bg-[#070d24] px-6 py-4 text-center min-w-[130px]">
              <p className="text-[11px] uppercase tracking-wider text-slate-400 font-semibold">
                Role Match
              </p>
              <p className="text-3xl font-extrabold text-purple-300 mt-1">
                {analysis.matchScore ?? 0}%
              </p>
            </div>
          </div>
        </div>
      </div>

      {/* Explainable ATS Breakdown */}
      <div className="neon-card rounded-2xl p-6 space-y-4">
        <div className="flex items-center justify-between">
          <h3 className="text-base font-semibold text-white flex items-center gap-2">
            <Award className="h-4 w-4 text-cyan-400" />
            Explainable ATS Score Breakdown
          </h3>
          <span className="text-xs text-slate-400">Deterministic weighted scoring (100 pts)</span>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {(analysis.scoreBreakdown || []).map((item) => {
            const pct = item.maxScore > 0 ? Math.round((item.score / item.maxScore) * 100) : 0;
            return (
              <div
                key={item.key}
                className="rounded-xl border border-slate-800 bg-[#070b1e]/80 p-4 space-y-2"
              >
                <div className="flex items-center justify-between gap-2 text-sm">
                  <span className="font-medium text-white">
                    {item.label}{' '}
                    <span className="text-xs text-slate-400">({item.weightPercent}%)</span>
                  </span>
                  <span className="font-semibold text-cyan-300">
                    {item.score} / {item.maxScore}
                  </span>
                </div>
                <div className="h-2 w-full rounded-full bg-slate-800 overflow-hidden">
                  <div
                    className="h-full bg-gradient-to-r from-cyan-400 to-purple-500"
                    style={{ width: `${pct}%` }}
                  />
                </div>
                <p className="text-xs text-slate-400 leading-relaxed">{item.explanation}</p>
              </div>
            );
          })}
        </div>
      </div>

      {/* Skills & Keywords */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-4">
        <TagCard
          title="Matched Skills"
          items={analysis.matchedSkills}
          emptyText="No matching skills detected."
          pillClass="bg-emerald-500/15 text-emerald-300 border-emerald-500/30"
          icon={CheckCircle2}
          iconClass="text-emerald-400"
        />
        <TagCard
          title="Missing Skills"
          items={analysis.missingSkills}
          emptyText="No missing target skills identified."
          pillClass="bg-rose-500/15 text-rose-300 border-rose-500/30"
          icon={XCircle}
          iconClass="text-rose-400"
        />
        <TagCard
          title="Missing Keywords"
          items={analysis.missingKeywords}
          emptyText="No missing keywords identified."
          pillClass="bg-amber-500/15 text-amber-300 border-amber-500/30"
          icon={Tag}
          iconClass="text-amber-400"
        />
      </div>

      {/* Strengths & Weaknesses */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        <BulletCard
          title="Key Strengths"
          items={analysis.strengths}
          accentClass="text-emerald-400"
        />
        <BulletCard
          title="Areas to Improve"
          items={analysis.weaknesses}
          accentClass="text-rose-400"
        />
      </div>

      {/* Section Evaluations: Projects, Education, Experience */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-4">
        <EvaluationCard
          title="Projects Evaluation"
          text={analysis.projectsEvaluation}
          icon={Layers}
        />
        <EvaluationCard
          title="Education Evaluation"
          text={analysis.educationEvaluation}
          icon={GraduationCap}
        />
        <EvaluationCard
          title="Experience Evaluation"
          text={analysis.experienceEvaluation}
          icon={Briefcase}
        />
      </div>

      {/* Recommendations */}
      <div className="neon-card rounded-2xl p-6 space-y-4">
        <h3 className="text-base font-semibold text-white flex items-center gap-2">
          <Lightbulb className="h-4 w-4 text-purple-400" />
          Improvement Suggestions
        </h3>
        {(!analysis.recommendations || analysis.recommendations.length === 0) ? (
          <p className="text-xs text-slate-400">No improvement suggestions generated.</p>
        ) : (
          <div className="space-y-3">
            {analysis.recommendations.map((rec, idx) => (
              <div
                key={rec.id || idx}
                className="rounded-xl border border-slate-800 bg-[#070b1e]/80 p-4 space-y-1.5"
              >
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <span className="text-sm font-semibold text-white">{rec.title}</span>
                  <div className="flex items-center gap-2">
                    <span className="text-[11px] px-2 py-0.5 rounded-full border border-slate-700 text-slate-300">
                      {rec.category}
                    </span>
                    <span
                      className={`text-[11px] px-2 py-0.5 rounded-full border font-semibold ${
                        PRIORITY_STYLES[rec.priority] || PRIORITY_STYLES.MEDIUM
                      }`}
                    >
                      {rec.priority}
                    </span>
                  </div>
                </div>
                <p className="text-xs text-slate-300 leading-relaxed">{rec.description}</p>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}

function TagCard({ title, items, emptyText, pillClass, icon: Icon, iconClass }) {
  const list = items || [];
  return (
    <div className="neon-card rounded-2xl p-5 space-y-3">
      <h3 className="text-sm font-semibold text-white flex items-center gap-2">
        <Icon className={`h-4 w-4 ${iconClass}`} />
        {title} ({list.length})
      </h3>
      {list.length === 0 ? (
        <p className="text-xs text-slate-400">{emptyText}</p>
      ) : (
        <div className="flex flex-wrap gap-2">
          {list.map((tag) => (
            <span
              key={tag}
              className={`text-xs px-2.5 py-1 rounded-full border font-medium ${pillClass}`}
            >
              {tag}
            </span>
          ))}
        </div>
      )}
    </div>
  );
}

function BulletCard({ title, items, accentClass }) {
  const list = items || [];
  return (
    <div className="neon-card rounded-2xl p-5 space-y-3">
      <h3 className="text-sm font-semibold text-white">{title}</h3>
      {list.length === 0 ? (
        <p className="text-xs text-slate-400">None noted.</p>
      ) : (
        <ul className="space-y-2">
          {list.map((item, idx) => (
            <li key={idx} className="text-xs sm:text-sm text-slate-300 flex items-start gap-2 leading-relaxed">
              <span className={`mt-1.5 h-1.5 w-1.5 rounded-full shrink-0 bg-current ${accentClass}`} />
              <span>{item}</span>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

function EvaluationCard({ title, text, icon: Icon }) {
  return (
    <div className="neon-card rounded-2xl p-5 space-y-2.5">
      <h3 className="text-sm font-semibold text-white flex items-center gap-2">
        <Icon className="h-4 w-4 text-cyan-400" />
        {title}
      </h3>
      <p className="text-xs sm:text-sm text-slate-300 leading-relaxed">
        {text || 'No details available.'}
      </p>
    </div>
  );
}
