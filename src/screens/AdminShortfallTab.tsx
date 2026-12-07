import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { Calendar, CheckCircle2, RefreshCw, SlidersHorizontal } from 'lucide-react';
import {
  EmptyStateCard,
  FeedbackBanner,
  KpiMetricCard,
  ModalShell,
  MonthYearPickerModal,
} from '../components/CommonComponents';
import { useApp } from '../context/AppContext';
import { supabaseClient } from '../services/supabaseClient';
import type { FeedbackMessage, ShortfallAdjustment } from '../types/attendance';
import {
  formatDayCount,
  formatInr,
  getCurrentMonthIST,
  getDaysInMonth,
} from '../utils/timeAndGeo';

interface ShortfallRow {
  employeeId: string | null;
  employeeCode: string;
  fullName: string;
  presentDays: number;
  halfDays: number;
  workedDays: number;
  leaveTaken: number;
  monthlyLeaveQuota: number;
  presentPlusLeave: number;
  payableDays: number;
  shortfallDays: number;
  extraRemainingMonthLeave: number;
  leaveBalance: number;
  monthlySalary: number;
  estimatedSalary: number;
  adjustedPayable: number | null;
  isAdjusted: boolean;
  adjustedByName: string | null;
  lastLeaveDelta: number | null;
  lastReason: string | null;
}

const round2 = (v: number) => Math.round(v * 100) / 100;

export const AdminShortfallTab: React.FC = () => {
  const {
    state,
    loadShortfallReport,
    recordShortfallAdjustmentLocally,
    refreshAll,
  } = useApp();

  const [monthKey, setMonthKey] = useState(getCurrentMonthIST());
  const [targetDaysText, setTargetDaysText] = useState(String(getDaysInMonth(getCurrentMonthIST())));
  const [feedback, setFeedback] = useState<FeedbackMessage | null>(null);
  const [showMonthPicker, setShowMonthPicker] = useState(false);

  const [adjustTarget, setAdjustTarget] = useState<ShortfallRow | null>(null);
  const [adjDelta, setAdjDelta] = useState('');
  const [adjSalary, setAdjSalary] = useState('');
  const [adjReason, setAdjReason] = useState('');
  const [adjBusy, setAdjBusy] = useState(false);
  const [dialogFeedback, setDialogFeedback] = useState<FeedbackMessage | null>(null);

  const reload = useCallback(
    async (targetMonth: string = monthKey) => {
      setFeedback(null);
      const err = await loadShortfallReport(targetMonth);
      if (err) {
        setFeedback({ text: err, isError: true });
      }
    },
    [loadShortfallReport, monthKey],
  );

  useEffect(() => {
    void reload(monthKey);
  }, [monthKey, reload]);

  const targetDays = Math.max(
    1,
    Number.parseInt(targetDaysText, 10) || getDaysInMonth(monthKey),
  );

  const rows = useMemo<ShortfallRow[]>(() => {
    return state.shortfallRows.map((r) => {
      const matched = state.allEmployees.find(
        (e) => e.id === r.employee_id || e.employee_code === r.employee_code,
      );
      const resolvedId = r.employee_id || matched?.id || null;
      const adj = resolvedId ? state.shortfallAdjustments[resolvedId] : undefined;
      const worked = round2((r.present_days || 0) + (r.half_days || 0) * 0.5);
      const monthlyQuota = r.holiday_days || 0;
      const presentPlusLeave = round2(worked + monthlyQuota);
      const shortfall = round2(Math.max(0, targetDays - presentPlusLeave));
      const extraOvertime = Math.max(0, presentPlusLeave - targetDays);
      const unusedQuota = Math.max(0, monthlyQuota - (r.leave_days || 0));
      const extraRemaining = round2(Math.max(extraOvertime, unusedQuota));
      const basePay = adj?.original_payable ?? r.payout_amount ?? r.estimated_salary ?? 0;

      return {
        employeeId: resolvedId,
        employeeCode: r.employee_code,
        fullName: r.full_name,
        presentDays: r.present_days || 0,
        halfDays: r.half_days || 0,
        workedDays: worked,
        leaveTaken: r.leave_days || 0,
        monthlyLeaveQuota: monthlyQuota,
        presentPlusLeave,
        payableDays: r.payable_days || 0,
        shortfallDays: shortfall,
        extraRemainingMonthLeave: extraRemaining,
        leaveBalance: adj?.new_leave_balance ?? r.leave_balance ?? 0,
        monthlySalary: r.monthly_salary || 0,
        estimatedSalary: basePay,
        adjustedPayable: adj?.adjusted_payable ?? r.adjusted_payable ?? null,
        isAdjusted: Boolean(adj) || Boolean(r.is_shortfall_adjusted),
        adjustedByName: adj?.adjusted_by_name ?? null,
        lastLeaveDelta: adj?.leave_delta ?? null,
        lastReason: adj?.reason ?? null,
      };
    });
  }, [state.allEmployees, state.shortfallAdjustments, state.shortfallRows, targetDays]);

  const shortfallStaffCount = useMemo(
    () => rows.filter((r) => r.shortfallDays > 0).length,
    [rows],
  );
  const adjustedCount = useMemo(() => rows.filter((r) => r.isAdjusted).length, [rows]);
  const totalShortfallDays = useMemo(
    () => round2(rows.reduce((acc, r) => acc + r.shortfallDays, 0)),
    [rows],
  );
  const totalExtraLeaves = useMemo(
    () => round2(rows.reduce((acc, r) => acc + r.extraRemainingMonthLeave, 0)),
    [rows],
  );
  const totalOriginalPayable = useMemo(
    () => round2(rows.reduce((acc, r) => acc + r.estimatedSalary, 0)),
    [rows],
  );
  const totalEffectivePayable = useMemo(
    () => round2(rows.reduce((acc, r) => acc + (r.adjustedPayable ?? r.estimatedSalary), 0)),
    [rows],
  );

  const openSettlementModal = (r: ShortfallRow) => {
    setAdjustTarget(r);
    setDialogFeedback(null);
    if (r.isAdjusted) {
      setAdjDelta('');
    } else if (r.shortfallDays > 0) {
      setAdjDelta(String(-r.shortfallDays));
    } else if (r.extraRemainingMonthLeave > 0) {
      setAdjDelta(String(r.extraRemainingMonthLeave));
    } else {
      setAdjDelta('');
    }
    setAdjSalary(r.monthlySalary > 0 ? String(r.monthlySalary) : '');
    setAdjReason(
      r.lastReason?.trim() ||
        (r.shortfallDays > 0
          ? `Month-end shortfall settlement (${monthKey})`
          : `Month-end leave settlement (${monthKey})`),
    );
    setFeedback(null);
  };

  return (
    <div className="space-y-4">
      <div className="bg-white border border-slate-200 rounded-2xl p-4 space-y-3 shadow-xs">
        <div>
          <h3 className="text-sm font-bold text-slate-900">
            Shortfall Attendance & Month-End Adjustment
          </h3>
          <p className="text-xs text-slate-500">
            Compare Present + Monthly Leave against 100% target days and settle leave & payable
            balances.
          </p>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5 items-end">
          <div>
            <label className="block text-[11px] font-semibold text-slate-600 mb-1">Month</label>
            <button
              type="button"
              onClick={() => setShowMonthPicker(true)}
              className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-slate-50 text-xs font-mono font-semibold text-slate-800 flex items-center justify-center gap-1.5 hover:bg-teal-50 cursor-pointer"
            >
              <Calendar className="w-3.5 h-3.5 text-teal-700" />
              {monthKey}
            </button>
          </div>
          <div>
            <label className="block text-[11px] font-semibold text-slate-600 mb-1">
              100% Target Days
            </label>
            <input
              type="text"
              value={targetDaysText}
              onChange={(e) => setTargetDaysText(e.target.value.replace(/\D/g, '').slice(0, 2))}
              className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs font-mono"
            />
          </div>
          <button
            type="button"
            onClick={() => void reload()}
            disabled={state.shortfallLoading}
            className="inline-flex items-center justify-center gap-1.5 py-2 px-4 rounded-xl bg-teal-700 text-white text-xs font-semibold hover:bg-teal-800 disabled:opacity-60 cursor-pointer whitespace-nowrap"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${state.shortfallLoading ? 'animate-spin' : ''}`} />
            Recalculate
          </button>
        </div>

        <div className="grid grid-cols-2 sm:grid-cols-4 gap-2.5">
          <KpiMetricCard
            title="With Shortfall"
            value={String(shortfallStaffCount)}
            valueClassName="text-red-700"
          />
          <KpiMetricCard title="Shortfall Days" value={`${formatDayCount(totalShortfallDays)}d`} />
          <KpiMetricCard
            title="Unused / Extra Leave"
            value={`${formatDayCount(totalExtraLeaves)}d`}
            valueClassName="text-teal-800"
          />
          <KpiMetricCard
            title="Adjusted Staff"
            value={`${adjustedCount}/${rows.length}`}
            valueClassName="text-emerald-700"
          />
        </div>

        {rows.length > 0 && (
          <div
            className={`rounded-xl border px-3.5 py-2.5 text-xs space-y-1 ${
              adjustedCount > 0
                ? 'bg-emerald-50 border-emerald-200'
                : 'bg-slate-50 border-slate-200'
            }`}
          >
            <div className="flex justify-between text-slate-700">
              <span>Total Original Payable</span>
              <span className="font-mono font-semibold text-slate-900">
                {formatInr(totalOriginalPayable)}
              </span>
            </div>
            <div className="flex justify-between font-bold text-emerald-700">
              <span>Total Adjusted Payable</span>
              <span className="font-mono">{formatInr(totalEffectivePayable)}</span>
            </div>
          </div>
        )}

        <FeedbackBanner feedback={feedback} />
      </div>

      {rows.length === 0 ? (
        <EmptyStateCard
          icon={<SlidersHorizontal className="w-5 h-5" />}
          title="No settlement data"
          subtitle={`No settlement data found for ${monthKey}.`}
        />
      ) : (
        <div className="space-y-2.5">
          {rows.map((r) => (
            <div
              key={r.employeeCode}
              className={`bg-white rounded-2xl border p-4 space-y-2 shadow-xs ${
                r.isAdjusted ? 'border-emerald-300' : 'border-slate-200'
              }`}
            >
              <div className="flex items-start justify-between gap-2">
                <div>
                  <div className="flex items-center gap-2">
                    <span className="text-sm font-bold text-slate-900">{r.fullName}</span>
                    {r.isAdjusted && (
                      <span className="px-2 py-0.5 rounded-md bg-emerald-50 border border-emerald-200 text-emerald-700 text-[10px] font-bold">
                        Adjusted
                      </span>
                    )}
                  </div>
                  <div className="text-xs font-mono text-slate-500">
                    {r.employeeCode} · Orig Payable: {formatInr(r.estimatedSalary)}
                  </div>
                </div>
                <div
                  className={`text-sm font-mono font-bold ${
                    r.shortfallDays > 0 ? 'text-red-700' : 'text-emerald-700'
                  }`}
                >
                  {r.shortfallDays > 0 ? `-${formatDayCount(r.shortfallDays)}d` : '0d (100%)'}
                </div>
              </div>

              <div className="flex flex-wrap justify-between gap-2 text-xs font-mono text-slate-700">
                <span>
                  Worked: {formatDayCount(r.workedDays)}d ({formatDayCount(r.presentDays)}P+
                  {formatDayCount(r.halfDays)}H)
                </span>
                <span className="font-bold text-slate-900">
                  P+L: {formatDayCount(r.presentPlusLeave)}/{targetDays}d
                </span>
              </div>

              <div className="flex flex-wrap items-center justify-between gap-2 pt-1">
                <div className="text-xs font-mono space-y-0.5">
                  <div className="text-slate-500">
                    Leave: {formatDayCount(r.leaveTaken)}/{formatDayCount(r.monthlyLeaveQuota)}d ·
                    Payable: {formatDayCount(r.payableDays)}d
                  </div>
                  <div className={r.leaveBalance < 0 ? 'text-red-700' : 'text-teal-800'}>
                    +{formatDayCount(r.extraRemainingMonthLeave)}d unused · Bal:{' '}
                    {formatDayCount(r.leaveBalance)}d
                  </div>
                  {r.adjustedPayable !== null && (
                    <div className="mt-1 inline-block rounded-lg bg-emerald-50 border border-emerald-200 px-2.5 py-1 text-[11px] text-emerald-800">
                      Original: {formatInr(r.estimatedSalary)} → Adjusted Payable:{' '}
                      <strong>{formatInr(r.adjustedPayable)}</strong>
                    </div>
                  )}
                </div>

                <button
                  type="button"
                  disabled={!r.employeeId}
                  onClick={() => openSettlementModal(r)}
                  className={`inline-flex items-center gap-1.5 px-3 py-2 rounded-xl border text-xs font-semibold cursor-pointer whitespace-nowrap disabled:opacity-50 ${
                    r.isAdjusted
                      ? 'bg-emerald-50 border-emerald-200 text-emerald-700 hover:bg-emerald-100'
                      : 'bg-teal-50 border-teal-200 text-teal-800 hover:bg-teal-100'
                  }`}
                >
                  {r.isAdjusted ? (
                    <CheckCircle2 className="w-3.5 h-3.5" />
                  ) : (
                    <SlidersHorizontal className="w-3.5 h-3.5" />
                  )}
                  {r.isAdjusted ? 'Adjusted' : 'Adjust'}
                </button>
              </div>
            </div>
          ))}
        </div>
      )}

      {adjustTarget && (
        <ModalShell
          title={`Month-End Settlement · ${adjustTarget.fullName}`}
          subtitle={`${adjustTarget.employeeCode} · ${monthKey}`}
          onClose={adjBusy ? () => {} : () => setAdjustTarget(null)}
          maxWidthClass="max-w-lg"
        >
          {(() => {
            const monthlySalVal = Math.max(
              0,
              Number.parseFloat(adjSalary) || adjustTarget.monthlySalary,
            );
            const dailyRate = monthlySalVal > 0 && targetDays > 0 ? monthlySalVal / targetDays : 0;
            const originalPayable =
              adjustTarget.estimatedSalary > 0
                ? round2(adjustTarget.estimatedSalary)
                : round2(dailyRate * adjustTarget.payableDays);
            const startingPayable = adjustTarget.adjustedPayable ?? originalPayable;
            const parsedDelta = Number.parseFloat(adjDelta) || 0;
            const previewLeaveBalance = round2(adjustTarget.leaveBalance + parsedDelta);
            const previewAdjustedPayable = round2(
              Math.max(0, startingPayable + parsedDelta * dailyRate),
            );

            const handleSaveSalary = async () => {
              if (!adjustTarget.employeeId) return;
              const sal = Number.parseFloat(adjSalary);
              if (!Number.isFinite(sal) || sal < 0) {
                setDialogFeedback({ text: 'Enter a valid monthly salary.', isError: true });
                return;
              }
              setAdjBusy(true);
              setDialogFeedback(null);
              try {
                await supabaseClient.adminSetSalaryProfile({
                  employeeId: adjustTarget.employeeId,
                  monthlySalary: sal,
                  reason: adjReason.trim() || `Month-end salary update (${monthKey})`,
                });
                setDialogFeedback({
                  text: `Updated monthly salary for ${adjustTarget.fullName} to ${formatInr(sal)}.`,
                  isError: false,
                });
                await reload();
                await refreshAll();
              } catch (err) {
                setDialogFeedback({
                  text: `Salary update failed: ${err instanceof Error ? err.message : 'Unknown'}`,
                  isError: true,
                });
              } finally {
                setAdjBusy(false);
              }
            };

            const handleApplySettlement = async () => {
              if (!adjustTarget.employeeId) return;
              const delta = Number.parseFloat(adjDelta);
              if (!Number.isFinite(delta) || delta === 0) {
                setDialogFeedback({
                  text: 'Enter a valid non-zero leave adjustment.',
                  isError: true,
                });
                return;
              }
              if (!adjReason.trim()) {
                setDialogFeedback({ text: 'Adjustment reason is required.', isError: true });
                return;
              }
              setAdjBusy(true);
              setDialogFeedback(null);
              const adminName =
                state.currentEmployee?.full_name?.trim() ||
                state.currentEmployee?.employee_code ||
                'Admin';
              const totalCumulativeDelta = round2((adjustTarget.lastLeaveDelta ?? 0) + delta);
              const adjustmentRecord: ShortfallAdjustment = {
                month_key: monthKey,
                employee_id: adjustTarget.employeeId,
                leave_delta: totalCumulativeDelta,
                previous_leave_balance: adjustTarget.leaveBalance,
                new_leave_balance: previewLeaveBalance,
                original_payable: originalPayable,
                adjusted_payable: previewAdjustedPayable,
                reason: adjReason.trim(),
                adjusted_by_name: adminName,
                adjusted_at: new Date().toISOString(),
              };

              try {
                await supabaseClient.adminAdjustLeave({
                  employeeId: adjustTarget.employeeId,
                  deltaDays: delta,
                  reason: adjReason.trim(),
                });
                try {
                  await supabaseClient.saveShortfallAdjustment(adjustmentRecord);
                  recordShortfallAdjustmentLocally(adjustmentRecord);
                  setFeedback({
                    text: `Adjusted ${adjustTarget.fullName}: Leave ${formatDayCount(
                      previewLeaveBalance,
                    )}d · Adjusted Payable ${formatInr(previewAdjustedPayable)}.`,
                    isError: false,
                  });
                } catch (dbErr) {
                  recordShortfallAdjustmentLocally(adjustmentRecord);
                  setFeedback({
                    text: `Leave balance updated (${formatDayCount(
                      previewLeaveBalance,
                    )}d), but settlement table save failed (${
                      dbErr instanceof Error ? dbErr.message : 'Unknown'
                    }).`,
                    isError: true,
                  });
                }
                setAdjustTarget(null);
                await reload();
                await refreshAll();
              } catch (err) {
                setDialogFeedback({
                  text: `Adjustment failed: ${err instanceof Error ? err.message : 'Unknown'}`,
                  isError: true,
                });
              } finally {
                setAdjBusy(false);
              }
            };

            return (
              <div className="space-y-3.5 text-xs">
                <div className="grid grid-cols-3 gap-2 rounded-xl border border-slate-200 bg-slate-50 p-3 font-mono">
                  <div>
                    <div className="text-[10px] font-sans text-slate-500">Present + Leave</div>
                    <div className="font-bold">
                      {formatDayCount(adjustTarget.presentPlusLeave)}/{targetDays}d
                    </div>
                  </div>
                  <div>
                    <div className="text-[10px] font-sans text-slate-500">Shortfall</div>
                    <div
                      className={`font-bold ${
                        adjustTarget.shortfallDays > 0 ? 'text-red-700' : 'text-emerald-700'
                      }`}
                    >
                      {formatDayCount(adjustTarget.shortfallDays)}d
                    </div>
                  </div>
                  <div className="text-right">
                    <div className="text-[10px] font-sans text-slate-500">Extra / Bal</div>
                    <div className="font-bold text-teal-800">
                      +{formatDayCount(adjustTarget.extraRemainingMonthLeave)}d /{' '}
                      {formatDayCount(adjustTarget.leaveBalance)}d
                    </div>
                  </div>
                </div>

                <div className="flex flex-wrap gap-2">
                  {adjustTarget.shortfallDays > 0 && (
                    <button
                      type="button"
                      onClick={() => setAdjDelta(String(-adjustTarget.shortfallDays))}
                      className="px-2.5 py-1.5 rounded-lg border border-red-200 bg-red-50 text-red-700 font-semibold cursor-pointer"
                    >
                      Deduct (-{formatDayCount(adjustTarget.shortfallDays)}d)
                    </button>
                  )}
                  {adjustTarget.extraRemainingMonthLeave > 0 && (
                    <button
                      type="button"
                      onClick={() => setAdjDelta(String(adjustTarget.extraRemainingMonthLeave))}
                      className="px-2.5 py-1.5 rounded-lg border border-teal-200 bg-teal-50 text-teal-800 font-semibold cursor-pointer"
                    >
                      Credit (+{formatDayCount(adjustTarget.extraRemainingMonthLeave)}d)
                    </button>
                  )}
                </div>

                <div className="grid grid-cols-2 gap-3">
                  <div>
                    <label className="block text-[11px] font-semibold text-slate-600 mb-1">
                      Leave (+/- Days)
                    </label>
                    <input
                      type="text"
                      value={adjDelta}
                      onChange={(e) => setAdjDelta(e.target.value)}
                      placeholder="-2 or +1.5"
                      className="w-full px-3 py-2 rounded-xl border border-slate-200 font-mono"
                    />
                  </div>
                  <div>
                    <label className="block text-[11px] font-semibold text-slate-600 mb-1">
                      Monthly Salary (₹)
                    </label>
                    <input
                      type="number"
                      value={adjSalary}
                      onChange={(e) => setAdjSalary(e.target.value)}
                      className="w-full px-3 py-2 rounded-xl border border-slate-200 font-mono"
                    />
                  </div>
                </div>

                <div className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 space-y-1 font-mono">
                  <div className="font-sans font-bold text-slate-900">
                    Live Settlement Recalculation
                  </div>
                  <div className="flex justify-between text-slate-700">
                    <span className="font-sans">Leave Balance</span>
                    <span>
                      {formatDayCount(adjustTarget.leaveBalance)}d →{' '}
                      {formatDayCount(previewLeaveBalance)}d
                    </span>
                  </div>
                  <div className="flex justify-between text-slate-700">
                    <span className="font-sans">Original Payable</span>
                    <span>{formatInr(originalPayable)}</span>
                  </div>
                  <div className="flex justify-between font-bold text-emerald-700">
                    <span className="font-sans">Adjusted Payable</span>
                    <span>{formatInr(previewAdjustedPayable)}</span>
                  </div>
                </div>

                <div>
                  <label className="block text-[11px] font-semibold text-slate-600 mb-1">
                    Settlement Reason (required)
                  </label>
                  <input
                    type="text"
                    value={adjReason}
                    onChange={(e) => setAdjReason(e.target.value)}
                    className="w-full px-3 py-2 rounded-xl border border-slate-200"
                  />
                </div>

                <FeedbackBanner feedback={dialogFeedback} />

                <div className="grid grid-cols-2 gap-2.5 pt-1">
                  <button
                    type="button"
                    disabled={adjBusy}
                    onClick={() => void handleSaveSalary()}
                    className="py-2.5 px-3 rounded-xl border border-slate-200 bg-slate-100 text-slate-800 font-semibold hover:bg-slate-200 cursor-pointer"
                  >
                    Save Salary
                  </button>
                  <button
                    type="button"
                    disabled={adjBusy}
                    onClick={() => void handleApplySettlement()}
                    className="py-2.5 px-3 rounded-xl bg-teal-700 text-white font-semibold hover:bg-teal-800 disabled:opacity-60 cursor-pointer"
                  >
                    {adjBusy
                      ? 'Applying...'
                      : adjustTarget.isAdjusted
                        ? 'Update Adjustment'
                        : 'Apply Settlement'}
                  </button>
                </div>
              </div>
            );
          })()}
        </ModalShell>
      )}

      {showMonthPicker && (
        <MonthYearPickerModal
          initialMonthKey={monthKey}
          onClose={() => setShowMonthPicker(false)}
          onSelect={(next) => {
            setMonthKey(next);
            setTargetDaysText(String(getDaysInMonth(next)));
          }}
        />
      )}
    </div>
  );
};
