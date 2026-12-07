import React, { useState } from 'react';
import {
  Download,
  ExternalLink,
  Info,
  LogOut,
  RefreshCw,
  Server,
  Shield,
  Sparkles,
} from 'lucide-react';
import { useApp } from '../context/AppContext';
import {
  APP_VERSION_CODE,
  APP_VERSION_NAME,
  checkLatestGithubRelease,
  type AppReleaseInfo,
} from '../services/githubUpdater';
import type { FeedbackMessage } from '../types/attendance';
import { isEmployeeAdmin } from '../types/attendance';
import { FeedbackBanner, ModalShell } from './CommonComponents';

export const ConnectionSettingsModal: React.FC<{ onClose: () => void }> = ({ onClose }) => {
  const { state, updateSupabaseConfig, resetSupabaseConfig } = useApp();
  const [urlInput, setUrlInput] = useState(state.supabaseConfig.url);
  const [keyInput, setKeyInput] = useState(state.supabaseConfig.key);
  const [feedback, setFeedback] = useState<FeedbackMessage | null>(null);

  const handleSave = () => {
    if (!urlInput.trim() || !keyInput.trim()) {
      setFeedback({ text: 'Both Supabase URL and Publishable/Anon key are required.', isError: true });
      return;
    }
    const msg = updateSupabaseConfig(urlInput, keyInput);
    setFeedback({ text: msg, isError: false });
  };

  const handleReset = () => {
    const msg = resetSupabaseConfig();
    const nextCfg = state.supabaseConfig;
    setUrlInput(nextCfg.url);
    setKeyInput(nextCfg.key);
    setFeedback({ text: msg, isError: false });
  };

  return (
    <ModalShell
      title="Connection Settings"
      subtitle="Supabase REST & Realtime Endpoint"
      onClose={onClose}
      maxWidthClass="max-w-md"
    >
      <div className="space-y-4">
        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">
            Supabase Project URL
          </label>
          <input
            type="url"
            value={urlInput}
            onChange={(e) => setUrlInput(e.target.value)}
            placeholder="https://your-project.supabase.co"
            className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs font-mono focus:outline-none focus:ring-2 focus:ring-teal-500/30 focus:border-teal-600"
          />
        </div>

        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">
            Publishable / Anon Key
          </label>
          <textarea
            rows={3}
            value={keyInput}
            onChange={(e) => setKeyInput(e.target.value)}
            className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs font-mono focus:outline-none focus:ring-2 focus:ring-teal-500/30 focus:border-teal-600"
          />
        </div>

        <FeedbackBanner feedback={feedback} />

        <div className="flex items-center justify-between gap-2 pt-1">
          <button
            type="button"
            onClick={handleReset}
            className="px-3 py-2 rounded-xl border border-slate-200 text-xs font-semibold text-slate-600 hover:bg-slate-50 cursor-pointer whitespace-nowrap"
          >
            Reset Default
          </button>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={onClose}
              className="px-3 py-2 rounded-xl border border-slate-200 text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer"
            >
              Close
            </button>
            <button
              type="button"
              onClick={handleSave}
              className="px-4 py-2 rounded-xl bg-teal-700 text-white text-xs font-semibold hover:bg-teal-800 cursor-pointer whitespace-nowrap"
            >
              Save Config
            </button>
          </div>
        </div>
      </div>
    </ModalShell>
  );
};

export const AppUpdateSettingsCard: React.FC = () => {
  const [checking, setChecking] = useState(false);
  const [release, setRelease] = useState<AppReleaseInfo | null>(null);
  const [error, setError] = useState<string | null>(null);

  const handleCheck = async () => {
    setChecking(true);
    setError(null);
    try {
      const info = await checkLatestGithubRelease();
      setRelease(info);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to check releases.');
    } finally {
      setChecking(false);
    }
  };

  return (
    <div className="bg-slate-50 border border-slate-200 rounded-xl p-4 space-y-3">
      <div className="flex items-center justify-between gap-3">
        <div>
          <div className="text-xs font-bold text-slate-900">CMFE App Release</div>
          <div className="text-[11px] font-mono text-slate-500">
            Installed: v{APP_VERSION_NAME} ({APP_VERSION_CODE})
          </div>
        </div>
        <button
          type="button"
          onClick={() => void handleCheck()}
          disabled={checking}
          className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-teal-700 text-white text-xs font-semibold hover:bg-teal-800 disabled:opacity-60 cursor-pointer whitespace-nowrap"
        >
          <RefreshCw className={`w-3.5 h-3.5 ${checking ? 'animate-spin' : ''}`} />
          {checking ? 'Checking...' : 'Check Updates'}
        </button>
      </div>

      {error && <FeedbackBanner feedback={{ text: error, isError: true }} />}

      {release && (
        <div
          className={`rounded-lg border p-3 text-xs space-y-2 ${
            release.hasNewerVersion
              ? 'bg-amber-50 border-amber-200 text-amber-900'
              : 'bg-emerald-50 border-emerald-200 text-emerald-900'
          }`}
        >
          <div className="flex items-center justify-between gap-2 font-semibold">
            <span className="inline-flex items-center gap-1.5">
              <Sparkles className="w-3.5 h-3.5" />
              {release.hasNewerVersion
                ? `New version ${release.tagName} available!`
                : `You are on the latest release (${release.tagName}).`}
            </span>
          </div>
          <p className="text-[11px] opacity-90 whitespace-pre-line line-clamp-4">
            {release.releaseNotes}
          </p>
          <div className="flex flex-wrap items-center gap-2 pt-1">
            {release.apkDownloadUrl && (
              <a
                href={release.apkDownloadUrl}
                target="_blank"
                rel="noopener noreferrer"
                className="inline-flex items-center gap-1 px-2.5 py-1 rounded-md bg-teal-700 text-white text-[11px] font-semibold hover:bg-teal-800"
              >
                <Download className="w-3 h-3" />
                Download Android APK
              </a>
            )}
            <a
              href={release.htmlUrl}
              target="_blank"
              rel="noopener noreferrer"
              className="inline-flex items-center gap-1 px-2.5 py-1 rounded-md border border-current/20 text-[11px] font-semibold hover:bg-white/50"
            >
              <ExternalLink className="w-3 h-3" />
              View GitHub Release
            </a>
          </div>
        </div>
      )}
    </div>
  );
};

export const AppProfileAboutModal: React.FC<{ onClose: () => void }> = ({ onClose }) => {
  const { state, signOut } = useApp();
  const [showConnectionEdit, setShowConnectionEdit] = useState(false);
  const emp = state.currentEmployee;

  if (showConnectionEdit) {
    return <ConnectionSettingsModal onClose={() => setShowConnectionEdit(false)} />;
  }

  return (
    <ModalShell
      title="Staff Profile & System Info"
      subtitle="Contai Marine Employee Attendance"
      onClose={onClose}
      maxWidthClass="max-w-md"
    >
      <div className="space-y-4">
        {emp && (
          <div className="bg-teal-50/70 border border-teal-200 rounded-xl p-4 flex items-center gap-3">
            <div className="w-11 h-11 rounded-full bg-teal-700 text-white font-bold flex items-center justify-center text-sm shrink-0">
              {emp.full_name
                .split(' ')
                .slice(0, 2)
                .map((s) => s[0])
                .join('')
                .toUpperCase()}
            </div>
            <div className="min-w-0 flex-1">
              <div className="font-bold text-slate-900 truncate">{emp.full_name}</div>
              <div className="text-xs font-mono text-teal-800">
                {emp.employee_code} ·{' '}
                {isEmployeeAdmin(emp) ? emp.role.replace('_', ' ').toUpperCase() : 'EMPLOYEE'}
              </div>
            </div>
            <Shield className="w-4 h-4 text-teal-700 shrink-0" />
          </div>
        )}

        <AppUpdateSettingsCard />

        <div className="bg-slate-50 border border-slate-200 rounded-xl p-3.5 text-xs space-y-1.5">
          <div className="flex items-center justify-between">
            <span className="text-slate-500 flex items-center gap-1.5">
              <Server className="w-3.5 h-3.5" />
              Backend Mode
            </span>
            <span className="font-mono font-semibold text-slate-800">
              {state.supabaseConfig.isCustom ? 'Custom Supabase' : 'Contai Marine Cloud'}
            </span>
          </div>
          <div className="flex items-center justify-between">
            <span className="text-slate-500 flex items-center gap-1.5">
              <Info className="w-3.5 h-3.5" />
              Version
            </span>
            <span className="font-mono text-slate-800">
              v{APP_VERSION_NAME} ({APP_VERSION_CODE})
            </span>
          </div>
          <button
            type="button"
            onClick={() => setShowConnectionEdit(true)}
            className="mt-2 text-teal-700 hover:text-teal-900 font-semibold text-[11px] cursor-pointer"
          >
            Configure Supabase Connection →
          </button>
        </div>

        <div className="flex items-center justify-between gap-2 pt-1">
          <button
            type="button"
            onClick={onClose}
            className="px-4 py-2 rounded-xl border border-slate-200 text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer"
          >
            Close
          </button>
          <button
            type="button"
            onClick={() => {
              onClose();
              void signOut();
            }}
            className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-red-600 text-white text-xs font-semibold hover:bg-red-700 cursor-pointer whitespace-nowrap"
          >
            <LogOut className="w-3.5 h-3.5" />
            Sign Out
          </button>
        </div>
      </div>
    </ModalShell>
  );
};
