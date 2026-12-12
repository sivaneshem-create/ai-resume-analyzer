import { useEffect, useRef, useState } from 'react';
import { useLocation } from 'react-router-dom';
import {
  AlertCircle,
  Briefcase,
  Building2,
  CheckCircle2,
  Cpu,
  FileText,
  FileUp,
  Info,
  Loader2,
  Sparkles,
  UploadCloud,
} from 'lucide-react';
import { fetchResumes, startAnalysis, uploadResume } from '../api/client';
import AnalysisReport from '../components/AnalysisReport';

const MAX_FILE_SIZE_BYTES = 10 * 1024 * 1024;
const ALLOWED_EXTENSIONS = ['.pdf', '.docx'];

function validateResumeFile(file) {
  if (!file) return 'Please choose a resume file.';
  const lower = file.name.toLowerCase();
  if (!ALLOWED_EXTENSIONS.some((ext) => lower.endsWith(ext))) {
    return 'Unsupported file format. Only .pdf and .docx resumes are allowed.';
  }
  if (file.size === 0) return 'The selected file is empty.';
  if (file.size > MAX_FILE_SIZE_BYTES) return 'File exceeds the 10 MB upload limit.';
  return '';
}

export default function AnalyzeResume({ health, onUploadSuccess }) {
  const location = useLocation();
  const preselected = location.state?.selectedResume || null;

  const [selectedFile, setSelectedFile] = useState(null);
  const [uploading, setUploading] = useState(false);
  const [progress, setProgress] = useState(0);
  const [errorMessage, setErrorMessage] = useState('');
  const [uploadSuccessMsg, setUploadSuccessMsg] = useState('');

  const [resumes, setResumes] = useState([]);
  const [selectedResume, setSelectedResume] = useState(preselected);
  const [loadingList, setLoadingList] = useState(false);
  const [listError, setListError] = useState('');

  const [jobTitle, setJobTitle] = useState('');
  const [company, setCompany] = useState('');
  const [jobDescription, setJobDescription] = useState('');

  const [analyzing, setAnalyzing] = useState(false);
  const [analysisError, setAnalysisError] = useState('');
  const [analysisSuccessMsg, setAnalysisSuccessMsg] = useState('');
  const [analysisResult, setAnalysisResult] = useState(null);

  const uploadLockRef = useRef(false);
  const analyzeLockRef = useRef(false);
  const lastSubmittedSignatureRef = useRef('');

  const loadResumes = async (preferredId) => {
    setLoadingList(true);
    setListError('');
    try {
      const data = await fetchResumes();
      const list = Array.isArray(data) ? data : [];
      setResumes(list);
      if (preferredId) {
        const match = list.find((r) => r.id === preferredId);
        if (match) setSelectedResume(match);
      } else if (list.length > 0 && !selectedResume) {
        setSelectedResume(list[0]);
      }
    } catch (err) {
      setListError(err.message || 'Unable to load stored resumes.');
    } finally {
      setLoadingList(false);
    }
  };

  useEffect(() => {
    loadResumes(preselected?.id);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const handleFileSelect = (file) => {
    setErrorMessage('');
    setUploadSuccessMsg('');
    setProgress(0);
    if (!file) {
      setSelectedFile(null);
      return;
    }
    const validationError = validateResumeFile(file);
    if (validationError) {
      setSelectedFile(null);
      setErrorMessage(validationError);
      return;
    }
    setSelectedFile(file);
  };

  const handleUpload = async () => {
    if (uploadLockRef.current) return;
    const validationError = validateResumeFile(selectedFile);
    if (validationError) {
      setErrorMessage(validationError);
      return;
    }

    uploadLockRef.current = true;
    setUploading(true);
    setErrorMessage('');
    setUploadSuccessMsg('');
    setProgress(5);

    try {
      const result = await uploadResume(selectedFile, setProgress);
      setSelectedResume(result);
      setSelectedFile(null);
      setUploadSuccessMsg(`Uploaded "${result.fileName}" (${result.extractedTextLength} chars extracted).`);
      await loadResumes(result.id);
      if (typeof onUploadSuccess === 'function') {
        onUploadSuccess();
      }
    } catch (err) {
      setErrorMessage(err.message || 'Resume upload failed.');
      setProgress(0);
    } finally {
      uploadLockRef.current = false;
      setUploading(false);
    }
  };

  const currentSignature = selectedResume
    ? `${selectedResume.id}|${jobTitle.trim()}|${company.trim()}|${jobDescription.trim()}`
    : '';
  const isDuplicateOfLast = Boolean(
    analysisResult && currentSignature && lastSubmittedSignatureRef.current === currentSignature
  );

  const handleRunAnalysis = async () => {
    if (analyzeLockRef.current) return;
    if (!selectedResume?.id) {
      setAnalysisError('Please upload or select a stored resume first.');
      return;
    }
    if (isDuplicateOfLast) {
      setAnalysisError('This exact resume and job description was already analyzed. Update the job details or select a different resume to run a new analysis.');
      return;
    }

    analyzeLockRef.current = true;
    setAnalyzing(true);
    setAnalysisError('');
    setAnalysisSuccessMsg('');

    try {
      const response = await startAnalysis({
        resumeId: selectedResume.id,
        jobTitle: jobTitle.trim() || null,
        company: company.trim() || null,
        jobDescription: jobDescription.trim() || null,
      });
      lastSubmittedSignatureRef.current = currentSignature;
      setAnalysisResult(response);
      setAnalysisSuccessMsg(`Analysis #${response.id} completed and saved to Analysis History.`);
      if (typeof onUploadSuccess === 'function') {
        onUploadSuccess();
      }
    } catch (err) {
      setAnalysisError(err.message || 'Failed to analyze resume.');
    } finally {
      analyzeLockRef.current = false;
      setAnalyzing(false);
    }
  };

  return (
    <div className="space-y-6 animate-fade-up max-w-6xl">
      <div>
        <h1 className="text-2xl font-bold text-white">Analyze Resume</h1>
        <p className="text-sm text-slate-400 mt-1">
          Upload a PDF/DOCX resume or select a stored resume, optionally add a job description, and run deterministic ATS + local Qwen 3 4B analysis.
        </p>
      </div>

      <div className="rounded-xl border border-cyan-500/30 bg-cyan-500/10 p-4 flex items-start gap-3">
        <Info className="h-5 w-5 text-cyan-300 shrink-0 mt-0.5" />
        <div className="text-xs sm:text-sm text-cyan-100/90 leading-relaxed">
          <span className="font-semibold text-white">100% Local Processing:</span> ATS scoring runs deterministically in Java (30% Skills, 25% Job Match, 15% Projects, 10% Exp &amp; Edu, 10% Formatting, 10% Content) and qualitative review uses local Ollama ({health?.ollama?.configuredModel || 'qwen3:4b'}).
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Step 1: Upload + Stored Resumes */}
        <div className="lg:col-span-5 space-y-6">
          <div className="neon-card rounded-2xl p-6 space-y-4">
            <div className="flex items-center justify-between">
              <h2 className="text-base font-semibold text-white">1. Upload Resume</h2>
              <span className="text-xs text-slate-400">PDF / DOCX • Max 10 MB</span>
            </div>

            <label
              onDragOver={(e) => e.preventDefault()}
              onDrop={(e) => {
                e.preventDefault();
                handleFileSelect(e.dataTransfer.files?.[0] || null);
              }}
              className="flex flex-col items-center justify-center rounded-xl border-2 border-dashed border-purple-500/35 bg-[#070b1e]/80 p-6 cursor-pointer hover:border-cyan-400/60 transition-colors text-center"
            >
              <FileUp className="h-8 w-8 text-purple-300 mb-2" />
              <span className="text-sm font-medium text-white break-all">
                {selectedFile ? selectedFile.name : 'Drop or browse resume'}
              </span>
              <span className="text-xs text-slate-400 mt-1">
                {selectedFile
                  ? `${(selectedFile.size / 1024).toFixed(1)} KB staged`
                  : 'Accepted: .pdf, .docx'}
              </span>
              <input
                type="file"
                accept=".pdf,.docx"
                onChange={(e) => handleFileSelect(e.target.files?.[0] || null)}
                className="hidden"
              />
            </label>

            {(uploading || progress > 0) && (
              <div className="space-y-1">
                <div className="flex justify-between text-xs text-slate-300">
                  <span>{uploading ? 'Uploading & extracting...' : 'Uploaded'}</span>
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

            {errorMessage && (
              <div className="rounded-xl border border-rose-500/40 bg-rose-500/10 p-3 flex items-start gap-2 text-xs text-rose-200">
                <AlertCircle className="h-4 w-4 text-rose-400 shrink-0 mt-0.5" />
                <span>{errorMessage}</span>
              </div>
            )}

            {uploadSuccessMsg && !errorMessage && (
              <div className="rounded-xl border border-emerald-500/35 bg-emerald-500/10 p-3 flex items-start gap-2 text-xs text-emerald-200">
                <CheckCircle2 className="h-4 w-4 text-emerald-400 shrink-0 mt-0.5" />
                <span>{uploadSuccessMsg}</span>
              </div>
            )}

            <button
              type="button"
              onClick={handleUpload}
              disabled={!selectedFile || uploading}
              className={`w-full inline-flex items-center justify-center gap-2 px-4 py-2.5 rounded-xl text-sm font-semibold transition-all ${
                !selectedFile || uploading
                  ? 'bg-slate-800 text-slate-500 border border-slate-700 cursor-not-allowed'
                  : 'bg-cyan-500/20 text-cyan-200 border border-cyan-400/40 hover:bg-cyan-500/30 cursor-pointer'
              }`}
            >
              {uploading ? <Loader2 className="h-4 w-4 animate-spin" /> : <UploadCloud className="h-4 w-4" />}
              <span>{uploading ? 'Extracting...' : 'Upload & Extract'}</span>
            </button>
          </div>

          <div className="neon-card rounded-2xl p-6 space-y-3">
            <div className="flex items-center justify-between">
              <h2 className="text-base font-semibold text-white">Select Stored Resume</h2>
              <span className="text-xs text-cyan-300">{resumes.length} available</span>
            </div>

            {loadingList ? (
              <div className="py-6 flex items-center justify-center gap-2 text-xs text-slate-400">
                <Loader2 className="h-4 w-4 animate-spin text-cyan-400" />
                <span>Loading resumes...</span>
              </div>
            ) : listError ? (
              <div className="rounded-xl border border-rose-500/40 bg-rose-500/10 p-4 text-xs text-rose-200 flex items-center justify-between gap-2">
                <span>{listError}</span>
                <button
                  type="button"
                  onClick={() => loadResumes()}
                  className="underline text-rose-100 shrink-0 cursor-pointer"
                >
                  Retry
                </button>
              </div>
            ) : resumes.length === 0 ? (
              <div className="rounded-xl border border-slate-800 bg-[#060a1b]/60 p-5 text-center">
                <FileText className="h-7 w-7 text-slate-500 mx-auto mb-2" />
                <p className="text-xs text-slate-400">Upload a resume above to begin.</p>
              </div>
            ) : (
              <div className="space-y-2 max-h-60 overflow-y-auto pr-1">
                {resumes.map((item) => {
                  const isSelected = selectedResume?.id === item.id;
                  return (
                    <button
                      key={item.id}
                      type="button"
                      onClick={() => {
                        setSelectedResume(item);
                        setAnalysisError('');
                      }}
                      className={`w-full text-left p-3 rounded-xl border transition-colors cursor-pointer ${
                        isSelected
                          ? 'border-cyan-400/60 bg-cyan-500/10'
                          : 'border-slate-800 bg-[#070b1e]/80 hover:border-slate-700'
                      }`}
                    >
                      <div className="flex items-center justify-between gap-2">
                        <span className="text-xs sm:text-sm font-medium text-white truncate">
                          {item.fileName}
                        </span>
                        <span className="text-[11px] px-2 py-0.5 rounded-full bg-purple-500/15 text-purple-300 border border-purple-500/30 shrink-0">
                          {item.fileType}
                        </span>
                      </div>
                      <p className="text-[11px] text-slate-400 mt-1">
                        #{item.id} • {item.extractedTextLength} chars extracted
                      </p>
                    </button>
                  );
                })}
              </div>
            )}
          </div>
        </div>

        {/* Step 2: Optional Job Description & Trigger */}
        <div className="lg:col-span-7 neon-card rounded-2xl p-6 flex flex-col justify-between space-y-5">
          <div className="space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h2 className="text-base font-semibold text-white">2. Target Job Description (Optional)</h2>
              {selectedResume && (
                <span className="inline-flex items-center gap-1.5 text-xs text-emerald-300">
                  <CheckCircle2 className="h-3.5 w-3.5 shrink-0" />
                  <span className="truncate max-w-[220px]">Selected: {selectedResume.fileName}</span>
                </span>
              )}
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <div>
                <label htmlFor="jobTitle" className="block text-xs font-medium text-slate-300 mb-1.5">
                  Target Role Title
                </label>
                <div className="relative">
                  <Briefcase className="h-4 w-4 text-slate-400 absolute left-3 top-3" />
                  <input
                    id="jobTitle"
                    type="text"
                    value={jobTitle}
                    onChange={(e) => {
                      setJobTitle(e.target.value);
                      setAnalysisError('');
                    }}
                    placeholder="e.g. Java Backend Engineer"
                    className="w-full rounded-xl border border-slate-700/80 bg-[#060a1b] pl-9 pr-3 py-2.5 text-sm text-white placeholder-slate-500 focus:outline-none focus:border-cyan-400"
                  />
                </div>
              </div>
              <div>
                <label htmlFor="company" className="block text-xs font-medium text-slate-300 mb-1.5">
                  Company (Optional)
                </label>
                <div className="relative">
                  <Building2 className="h-4 w-4 text-slate-400 absolute left-3 top-3" />
                  <input
                    id="company"
                    type="text"
                    value={company}
                    onChange={(e) => {
                      setCompany(e.target.value);
                      setAnalysisError('');
                    }}
                    placeholder="e.g. Acme Corp"
                    className="w-full rounded-xl border border-slate-700/80 bg-[#060a1b] pl-9 pr-3 py-2.5 text-sm text-white placeholder-slate-500 focus:outline-none focus:border-cyan-400"
                  />
                </div>
              </div>
            </div>

            <div>
              <label htmlFor="jobDescription" className="block text-xs font-medium text-slate-300 mb-1.5">
                Job Description Text
              </label>
              <textarea
                id="jobDescription"
                rows={8}
                value={jobDescription}
                onChange={(e) => {
                  setJobDescription(e.target.value);
                  setAnalysisError('');
                }}
                placeholder="Paste job requirements for targeted skills & keyword matching, or leave blank for a general ATS evaluation..."
                className="w-full rounded-xl border border-slate-700/80 bg-[#060a1b] p-4 text-sm text-white placeholder-slate-500 focus:outline-none focus:border-cyan-400"
              />
            </div>

            {analysisError && (
              <div className="rounded-xl border border-rose-500/40 bg-rose-500/10 p-3.5 flex items-start gap-2.5 text-xs sm:text-sm text-rose-200">
                <AlertCircle className="h-4 w-4 text-rose-400 shrink-0 mt-0.5" />
                <span>{analysisError}</span>
              </div>
            )}

            {analysisSuccessMsg && !analysisError && (
              <div className="rounded-xl border border-emerald-500/35 bg-emerald-500/10 p-3.5 flex items-start gap-2.5 text-xs sm:text-sm text-emerald-200">
                <CheckCircle2 className="h-4 w-4 text-emerald-400 shrink-0 mt-0.5" />
                <span>{analysisSuccessMsg}</span>
              </div>
            )}
          </div>

          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pt-4 border-t border-slate-800/80">
            <div className="flex items-center gap-2 text-xs text-slate-400">
              <Cpu className="h-4 w-4 text-purple-400" />
              <span>Model: {health?.ollama?.configuredModel || 'qwen3:4b'} (local)</span>
            </div>
            <button
              type="button"
              onClick={handleRunAnalysis}
              disabled={!selectedResume || analyzing || isDuplicateOfLast}
              className={`inline-flex items-center justify-center gap-2 px-6 py-3 rounded-xl text-sm font-semibold transition-all ${
                !selectedResume || analyzing || isDuplicateOfLast
                  ? 'bg-slate-800 text-slate-500 border border-slate-700 cursor-not-allowed'
                  : 'bg-gradient-to-r from-cyan-500 to-purple-600 text-white shadow-lg shadow-cyan-500/25 hover:brightness-110 cursor-pointer'
              }`}
            >
              {analyzing ? (
                <>
                  <Loader2 className="h-4 w-4 animate-spin" />
                  <span>Analyzing with Qwen 3 4B...</span>
                </>
              ) : (
                <>
                  <Sparkles className="h-4 w-4" />
                  <span>{isDuplicateOfLast ? 'Already Analyzed' : 'Run AI Analysis'}</span>
                </>
              )}
            </button>
          </div>
        </div>
      </div>

      {/* Analysis Result Output */}
      {analysisResult && <AnalysisReport analysis={analysisResult} />}
    </div>
  );
}
