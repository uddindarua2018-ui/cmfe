import React, { useEffect, useState } from 'react';
import { Calendar, IndianRupee, RefreshCw } from 'lucide-react';
import {
  FeedbackBanner,
  KpiMetricCard,
  MonthYearPickerModal,
} from '../components/CommonComponents';
import { useApp } from '../context/AppContext';
import { formatDayCount, formatInr } from '../utils/timeAndGeo';

export const MonthlySummaryScreen: React.FC = () => {
  const { state, loadMonthlySummary } = useApp();
  const sum = state.summary;
  const [monthKey, setMonthKey] = useState(sum.monthKey);
  const [showMonthPicker, setShowMonthPicker] = useState(false);

  useEffect(() => {
    void loadMonthlySummary(monthKey);
  }, [loadMonthlySummary, monthKey]);

  const netCalc = Math.max(0, sum.baseSalary + sum.allowances - sum.totalDeductions);

  return (
    <div className="space-y-4">
      <div className="bg-white border border-slate-200 rounded-2xl p-4 shadow-xs space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="text-base font-bold text-slate-900">My Monthly Summary</h2>
            <p className="text-xs text-slate-500">
              Attendance totals, leave balance, and net payable breakdown.
            </p>
          </div>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => setShowMonthPicker(true)}
              className="inline-flex items-center gap-1.5 px-3 py-2 rounded-xl border border-slate-200 bg-slate-50 text-xs font-mono font-semibold text-slate-800 hover:bg-teal-50 hover:border-teal-200 cursor-pointer"
            >
              <Calendar className="w-3.5 h-3.5 text-teal-700" />
              {monthKey}
            </button>
            <button
              type="button"
              onClick={() => void loadMonthlySummary(monthKey)}
              disabled={sum.loading}
              className="inline-flex items-center gap-1.5 px-3 py-2 rounded-xl bg-teal-700 text-white text-xs font-semibold hover:bg-teal-800 disabled:opacity-60 cursor-pointer whitespace-nowrap"
            >
              <RefreshCw className={`w-3.5 h-3.5 ${sum.loading ? 'animate-spin' : ''}`} />
              Load
            </button>
          </div>
        </div>

        {sum.errorMsg && <FeedbackBanner feedback={{ text: sum.errorMsg, isError: true }} />}
      </div>

      <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
        <KpiMetricCard title="Attendance" value={sum.attendance} valueClassName="text-emerald-700" />
        <KpiMetricCard title="Leave" value={sum.leave} valueClassName="text-sky-700" />
        <KpiMetricCard title="Absent" value={sum.absent} valueClassName="text-red-700" />
        <KpiMetricCard
          title="Leave Balance"
          value={`${formatDayCount(sum.balance)}d`}
          valueClassName={sum.balance < 0 ? 'text-red-700' : 'text-teal-800'}
        />
      </div>

      <div className="bg-gradient-to-br from-teal-900 to-teal-700 text-white rounded-2xl p-5 shadow-md">
        <div className="flex items-center justify-between gap-2">
          <div className="text-xs uppercase tracking-wider text-teal-200 font-semibold flex items-center gap-1.5">
            <IndianRupee className="w-3.5 h-3.5" />
            Estimated Net Payout ({sum.monthKey})
          </div>
          {sum.adjustedPayable !== null && (
            <span className="px-2 py-0.5 rounded-md bg-emerald-400/20 border border-emerald-200/30 text-[11px] font-semibold text-emerald-100">
              Shortfall Settled
            </span>
          )}
        </div>
        <div className="mt-1.5 text-3xl font-extrabold font-mono tabular-nums">{sum.payout}</div>
        <p className="mt-1.5 text-xs text-teal-100">{sum.detail}</p>
      </div>

      {(sum.baseSalary > 0 || sum.allowances > 0 || sum.totalDeductions > 0) && (
        <div className="bg-white border border-slate-200 rounded-2xl p-4 shadow-xs space-y-2.5 text-xs">
          <h3 className="text-sm font-bold text-slate-900">Salary Breakdown</h3>
          <div className="space-y-1.5 font-mono tabular-nums">
            <div className="flex justify-between text-slate-700">
              <span className="font-sans">Base Payable</span>
              <span>{formatInr(sum.baseSalary)}</span>
            </div>
            <div className="flex justify-between text-emerald-700">
              <span className="font-sans">Allowances (+)</span>
              <span>+{formatInr(sum.allowances)}</span>
            </div>
            <div className="flex justify-between text-red-700">
              <span className="font-sans">PF Deduction (-)</span>
              <span>-{formatInr(sum.pfDeduction)}</span>
            </div>
            <div className="flex justify-between text-red-700">
              <span className="font-sans">Gratuity (-)</span>
              <span>-{formatInr(sum.gratuityDeduction)}</span>
            </div>
            <div className="flex justify-between text-red-700">
              <span className="font-sans">Other Deductions (-)</span>
              <span>-{formatInr(sum.otherDeductions)}</span>
            </div>
            <div className="pt-2 border-t border-slate-200 flex justify-between font-bold text-slate-900 text-sm">
              <span className="font-sans">Net Payable</span>
              <span className="text-teal-800">{formatInr(netCalc)}</span>
            </div>
          </div>
        </div>
      )}

      {showMonthPicker && (
        <MonthYearPickerModal
          initialMonthKey={monthKey}
          onClose={() => setShowMonthPicker(false)}
          onSelect={setMonthKey}
        />
      )}
    </div>
  );
};
