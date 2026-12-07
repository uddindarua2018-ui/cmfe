import React, { useState } from 'react';
import { Eye, EyeOff, Lock, Mail, Settings2, ShieldCheck } from 'lucide-react';
import { ConnectionSettingsModal } from '../components/AppSettingsDialog';
import { FeedbackBanner } from '../components/CommonComponents';
import { useApp } from '../context/AppContext';

export const LoginScreen: React.FC = () => {
  const { state, signIn, clearSavedPassword } = useApp();
  const [email, setEmail] = useState(state.rememberedEmail);
  const [password, setPassword] = useState(state.rememberedPassword);
  const [rememberEmail, setRememberEmail] = useState(
    Boolean(state.rememberedEmail || state.rememberedPassword),
  );
  const [rememberPassword, setRememberPassword] = useState(Boolean(state.rememberedPassword));
  const [showPassword, setShowPassword] = useState(false);
  const [showForgotNote, setShowForgotNote] = useState(false);
  const [showConnectionSettings, setShowConnectionSettings] = useState(false);
  const [localError, setLocalError] = useState<string | null>(null);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    setLocalError(null);
    if (!email.trim() || !password) {
      setLocalError('Please enter your registered email and password.');
      return;
    }
    void signIn(email.trim(), password, rememberEmail, rememberPassword);
  };

  const displayError = localError || state.authError;

  return (
    <div className="min-h-screen flex items-center justify-center p-4 sm:p-6 bg-[#f3f6f5]">
      <div className="w-full max-w-[440px]">
        <div className="bg-white rounded-3xl border border-slate-200/90 shadow-[0_20px_50px_-15px_rgba(15,23,42,0.12)] overflow-hidden">
          <div className="bg-gradient-to-br from-[#0f766e] to-[#115e59] px-6 py-6 sm:px-8 sm:py-7 text-white">
            <div className="flex items-center gap-4">
              <div className="w-14 h-14 rounded-2xl bg-white p-1 shadow-md ring-1 ring-white/25 shrink-0 flex items-center justify-center overflow-hidden">
                <img
                  src="/assets/contai_marine_logo.jpg"
                  alt="Contai Marine Logo"
                  className="w-full h-full rounded-xl object-cover"
                />
              </div>
              <div className="min-w-0">
                <div className="text-[11px] font-bold tracking-[0.2em] text-teal-100/90 uppercase">
                  CONTAI MARINE
                </div>
                <h1 className="text-lg sm:text-xl font-extrabold tracking-tight leading-snug text-white mt-0.5">
                  Employee Attendance System
                </h1>
                <p className="text-xs text-teal-100/85 mt-0.5">
                  Staff Sign-In &amp; Attendance Portal
                </p>
              </div>
            </div>
          </div>

          <form onSubmit={handleSubmit} className="px-6 py-6 sm:px-8 sm:py-7 space-y-5">
            <div className="space-y-1">
              <h2 className="text-base font-bold text-slate-900 tracking-tight">
                Employee Sign In
              </h2>
              <p className="text-xs text-slate-500">
                Sign in with your registered email and password.
              </p>
            </div>

            <div className="space-y-4">
              <div>
                <label
                  htmlFor="login-email"
                  className="block text-xs font-semibold text-slate-700 mb-1.5"
                >
                  Email Address
                </label>
                <div className="relative">
                  <Mail className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2 pointer-events-none" />
                  <input
                    id="login-email"
                    type="email"
                    autoComplete="email"
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    placeholder="staff@contaimarine.com"
                    className="w-full pl-10 pr-3.5 py-2.5 rounded-xl border border-slate-200 bg-slate-50/40 hover:border-slate-300 focus:bg-white text-sm text-slate-900 placeholder:text-slate-400 focus:outline-none focus:ring-3 focus:ring-teal-600/15 focus:border-[#0f766e] transition-all"
                  />
                </div>
              </div>

              <div>
                <label
                  htmlFor="login-password"
                  className="block text-xs font-semibold text-slate-700 mb-1.5"
                >
                  Password
                </label>
                <div className="relative">
                  <Lock className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2 pointer-events-none" />
                  <input
                    id="login-password"
                    type={showPassword ? 'text' : 'password'}
                    autoComplete="current-password"
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    placeholder="Enter your password"
                    className="w-full pl-10 pr-11 py-2.5 rounded-xl border border-slate-200 bg-slate-50/40 hover:border-slate-300 focus:bg-white text-sm text-slate-900 placeholder:text-slate-400 focus:outline-none focus:ring-3 focus:ring-teal-600/15 focus:border-[#0f766e] transition-all"
                  />
                  <button
                    type="button"
                    onClick={() => setShowPassword((v) => !v)}
                    className="absolute right-2.5 top-1/2 -translate-y-1/2 p-1.5 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100 transition-colors cursor-pointer"
                    aria-label={showPassword ? 'Hide password' : 'Show password'}
                  >
                    {showPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                  </button>
                </div>
              </div>
            </div>

            <div className="flex flex-wrap items-center justify-between gap-x-3 gap-y-2 text-xs pt-0.5">
              <div className="flex flex-wrap items-center gap-x-4 gap-y-2">
                <label className="inline-flex items-center gap-2 text-slate-600 hover:text-slate-800 cursor-pointer select-none">
                  <input
                    type="checkbox"
                    checked={rememberEmail}
                    onChange={(e) => setRememberEmail(e.target.checked)}
                    className="w-4 h-4 rounded border-slate-300 accent-[#0f766e] cursor-pointer"
                  />
                  Remember email
                </label>
                <label className="inline-flex items-center gap-2 text-slate-600 hover:text-slate-800 cursor-pointer select-none">
                  <input
                    type="checkbox"
                    checked={rememberPassword}
                    onChange={(e) => {
                      const checked = e.target.checked;
                      setRememberPassword(checked);
                      if (checked) {
                        setRememberEmail(true);
                      } else {
                        clearSavedPassword();
                      }
                    }}
                    className="w-4 h-4 rounded border-slate-300 accent-[#0f766e] cursor-pointer"
                  />
                  Remember Password
                </label>
              </div>
              <button
                type="button"
                onClick={() => setShowForgotNote((v) => !v)}
                className="text-[#0f766e] hover:text-[#115e59] font-semibold cursor-pointer whitespace-nowrap"
              >
                Forgot password?
              </button>
            </div>

            {showForgotNote && (
              <div className="rounded-xl border border-amber-200 bg-amber-50 px-3.5 py-2.5 text-xs text-amber-900 leading-relaxed">
                Password reset ke liye apne HR ya System Administrator se sampark karein.
              </div>
            )}

            {displayError && (
              <FeedbackBanner feedback={{ text: displayError, isError: true }} />
            )}

            <button
              type="submit"
              disabled={state.loginLoading}
              className="w-full py-3 px-4 rounded-xl bg-[#0f766e] text-white text-sm font-bold hover:bg-[#115e59] active:scale-[0.99] disabled:opacity-60 disabled:active:scale-100 transition-all shadow-sm shadow-teal-900/15 cursor-pointer"
            >
              {state.loginLoading ? 'Signing in...' : 'Sign In'}
            </button>

            <div className="pt-4 border-t border-slate-100 flex flex-wrap items-center justify-between gap-2 text-[11px] text-slate-500">
              <span className="inline-flex items-center gap-1.5 font-medium">
                <ShieldCheck className="w-3.5 h-3.5 text-[#0f766e]" />
                Authorized Staff Access
              </span>
              <button
                type="button"
                onClick={() => setShowConnectionSettings(true)}
                className="inline-flex items-center gap-1.5 text-slate-600 hover:text-[#0f766e] font-semibold transition-colors cursor-pointer"
              >
                <Settings2 className="w-3.5 h-3.5" />
                Connection Settings
              </button>
            </div>
          </form>
        </div>
      </div>

      {showConnectionSettings && (
        <ConnectionSettingsModal onClose={() => setShowConnectionSettings(false)} />
      )}
    </div>
  );
};
