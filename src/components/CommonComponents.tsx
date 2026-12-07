import React, { useState } from 'react';
import {
  AlertCircle,
  Calendar,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Clock,
  ShieldCheck,
  X,
  XCircle,
} from 'lucide-react';
import type { FeedbackMessage } from '../types/attendance';
import type { AdminAttributionInfo } from '../utils/timeAndGeo';
import { getCurrentMonthIST, getCurrentYearIST } from '../utils/timeAndGeo';

export const StatusBadge: React.FC<{ status?: string | null }> = ({ status }) => {
  const s = (status || 'not_marked').toLowerCase();
  const map: Record<string, { label: string; cls: string }> = {
    present: {
      label: 'Present',
      cls: 'bg-emerald-50 text-emerald-700 border-emerald-200',
    },
    half_day: {
      label: 'Half Day',
      cls: 'bg-amber-50 text-amber-800 border-amber-200',
    },
    leave: {
      label: 'Leave',
      cls: 'bg-sky-50 text-sky-700 border-sky-200',
    },
    absent: {
      label: 'Absent',
      cls: 'bg-red-50 text-red-700 border-red-200',
    },
    rejected: {
      label: 'Rejected',
      cls: 'bg-red-50 text-red-700 border-red-200',
    },
  };

  const meta = map[s] ?? {
    label: 'Not Marked',
    cls: 'bg-slate-100 text-slate-600 border-slate-200',
  };

  return (
    <span
      className={`inline-flex items-center px-2.5 py-0.5 rounded-md border text-[11px] font-semibold whitespace-nowrap shrink-0 ${meta.cls}`}
    >
      {meta.label}
    </span>
  );
};

export const AdminAttributionBadge: React.FC<{ info: AdminAttributionInfo }> = ({ info }) => {
  const styleCls = info.isRejection
    ? 'bg-red-50 border-red-200 text-red-700'
    : info.isApproval
      ? 'bg-emerald-50 border-emerald-200 text-emerald-700'
      : 'bg-teal-50 border-teal-200 text-teal-800';

  const Icon = info.isRejection ? XCircle : info.isApproval ? CheckCircle2 : ShieldCheck;

  return (
    <div
      className={`inline-flex items-start gap-1.5 px-2.5 py-1.5 rounded-lg border text-xs ${styleCls}`}
    >
      <Icon className="w-3.5 h-3.5 shrink-0 mt-0.5" />
      <div className="min-w-0 leading-snug">
        <div className="font-semibold">{info.headline}</div>
        {info.metaDetail && <div className="text-[11px] opacity-80">{info.metaDetail}</div>}
      </div>
    </div>
  );
};

export const KpiMetricCard: React.FC<{
  title: string;
  value: string;
  subtitle?: string;
  valueClassName?: string;
  className?: string;
}> = ({ title, value, subtitle, valueClassName = 'text-slate-900', className = '' }) => {
  return (
    <div
      className={`bg-white border border-slate-200 rounded-xl px-3.5 py-3 shadow-xs ${className}`}
    >
      <div className="text-[11px] font-medium text-slate-500 uppercase tracking-wide truncate">
        {title}
      </div>
      <div
        className={`mt-1 text-xl font-bold font-mono tabular-nums tracking-tight ${valueClassName}`}
      >
        {value}
      </div>
      {subtitle && <div className="mt-0.5 text-[11px] text-slate-500 truncate">{subtitle}</div>}
    </div>
  );
};

export const FeedbackBanner: React.FC<{
  feedback?: FeedbackMessage | null;
  onDismiss?: () => void;
}> = ({ feedback, onDismiss }) => {
  if (!feedback) return null;
  return (
    <div
      className={`flex items-start gap-2.5 rounded-xl border px-3.5 py-2.5 text-sm ${
        feedback.isError
          ? 'bg-red-50 border-red-200 text-red-800'
          : 'bg-emerald-50 border-emerald-200 text-emerald-800'
      }`}
    >
      {feedback.isError ? (
        <AlertCircle className="w-4 h-4 shrink-0 mt-0.5 text-red-600" />
      ) : (
        <CheckCircle2 className="w-4 h-4 shrink-0 mt-0.5 text-emerald-600" />
      )}
      <span className="flex-1 text-xs leading-relaxed font-medium">{feedback.text}</span>
      {onDismiss && (
        <button
          type="button"
          onClick={onDismiss}
          className="text-current opacity-60 hover:opacity-100 p-0.5 cursor-pointer"
          aria-label="Dismiss"
        >
          <X className="w-3.5 h-3.5" />
        </button>
      )}
    </div>
  );
};

export const EmptyStateCard: React.FC<{
  icon?: React.ReactNode;
  title: string;
  subtitle: string;
}> = ({ icon, title, subtitle }) => {
  return (
    <div className="bg-white border border-slate-200 rounded-2xl p-8 text-center">
      <div className="w-11 h-11 rounded-full bg-slate-100 text-slate-400 flex items-center justify-center mx-auto mb-3">
        {icon || <Clock className="w-5 h-5" />}
      </div>
      <div className="text-sm font-semibold text-slate-800">{title}</div>
      <div className="text-xs text-slate-500 mt-1 max-w-sm mx-auto">{subtitle}</div>
    </div>
  );
};

export const ModalShell: React.FC<{
  title: string;
  subtitle?: string;
  onClose: () => void;
  maxWidthClass?: string;
  children: React.ReactNode;
}> = ({ title, subtitle, onClose, maxWidthClass = 'max-w-lg', children }) => {
  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/55 backdrop-blur-[2px] p-4"
      onMouseDown={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
    >
      <div
        className={`w-full ${maxWidthClass} bg-white rounded-2xl border border-slate-200 shadow-2xl overflow-hidden max-h-[90vh] flex flex-col`}
      >
        <div className="flex items-start justify-between gap-3 px-5 py-4 border-b border-slate-200 shrink-0">
          <div className="min-w-0">
            <h3 className="text-base font-bold text-slate-900 truncate">{title}</h3>
            {subtitle && (
              <p className="text-xs text-slate-500 mt-0.5 font-mono truncate">{subtitle}</p>
            )}
          </div>
          <button
            type="button"
            onClick={onClose}
            className="p-1.5 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100 transition-colors cursor-pointer shrink-0"
            aria-label="Close modal"
          >
            <X className="w-4 h-4" />
          </button>
        </div>
        <div className="p-5 overflow-y-auto flex-1">{children}</div>
      </div>
    </div>
  );
};

const MONTH_NAMES = [
  'Jan',
  'Feb',
  'Mar',
  'Apr',
  'May',
  'Jun',
  'Jul',
  'Aug',
  'Sep',
  'Oct',
  'Nov',
  'Dec',
];

export const MonthYearPickerModal: React.FC<{
  initialMonthKey: string;
  onClose: () => void;
  onSelect: (monthKey: string) => void;
}> = ({ initialMonthKey, onClose, onSelect }) => {
  const parts = initialMonthKey.split('-');
  const parsedYear = Number.parseInt(parts[0] || '', 10);
  const parsedMonth = Number.parseInt(parts[1] || '', 10);
  const currentYear = Number.parseInt(getCurrentYearIST(), 10);
  const [selectedYear, setSelectedYear] = useState(
    Number.isFinite(parsedYear) ? parsedYear : currentYear,
  );
  const selectedMonthNum = Number.isFinite(parsedMonth) ? parsedMonth : 1;

  return (
    <ModalShell
      title="Select Month & Year"
      subtitle={`Current: ${getCurrentMonthIST()}`}
      onClose={onClose}
      maxWidthClass="max-w-sm"
    >
      <div className="space-y-4">
        <div className="flex items-center justify-between bg-slate-50 border border-slate-200 rounded-xl px-3 py-2">
          <button
            type="button"
            onClick={() => setSelectedYear((y) => y - 1)}
            className="p-1.5 rounded-lg hover:bg-white text-slate-700 cursor-pointer"
          >
            <ChevronLeft className="w-4 h-4" />
          </button>
          <span className="font-mono font-bold text-base text-slate-900 tabular-nums">
            {selectedYear}
          </span>
          <button
            type="button"
            onClick={() => setSelectedYear((y) => y + 1)}
            className="p-1.5 rounded-lg hover:bg-white text-slate-700 cursor-pointer"
          >
            <ChevronRight className="w-4 h-4" />
          </button>
        </div>

        <div className="grid grid-cols-3 gap-2">
          {MONTH_NAMES.map((label, idx) => {
            const monthNum = idx + 1;
            const key = `${selectedYear}-${String(monthNum).padStart(2, '0')}`;
            const isSelected = selectedYear === parsedYear && monthNum === selectedMonthNum;
            return (
              <button
                key={key}
                type="button"
                onClick={() => {
                  onSelect(key);
                  onClose();
                }}
                className={`py-2.5 rounded-xl border text-xs font-semibold transition-colors cursor-pointer ${
                  isSelected
                    ? 'bg-teal-700 text-white border-teal-700'
                    : 'bg-white text-slate-700 border-slate-200 hover:bg-teal-50 hover:border-teal-200'
                }`}
              >
                {label}
              </button>
            );
          })}
        </div>

        <button
          type="button"
          onClick={() => {
            onSelect(getCurrentMonthIST());
            onClose();
          }}
          className="w-full py-2.5 rounded-xl border border-teal-200 bg-teal-50 text-teal-800 text-xs font-semibold flex items-center justify-center gap-1.5 hover:bg-teal-100 cursor-pointer"
        >
          <Calendar className="w-3.5 h-3.5" />
          Jump to Current Month ({getCurrentMonthIST()})
        </button>
      </div>
    </ModalShell>
  );
};
