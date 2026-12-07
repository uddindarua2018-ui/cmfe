import React, { useEffect, useState } from 'react';
import { Calendar, IndianRupee, Scale } from 'lucide-react';
import { FeedbackBanner, MonthYearPickerModal } from '../components/CommonComponents';
import { useApp } from '../context/AppContext';
import { supabaseClient } from '../services/supabaseClient';
import type { FeedbackMessage } from '../types/attendance';
import { formatInr, getCurrentMonthIST } from '../utils/timeAndGeo';

export const AdminLeaveAdjustmentTab: React.FC = () => {
  const { state, refreshAll } = useApp();
  const [empId, setEmpId] = useState(state.allEmployees[0]?.id || '');
  const [deltaDays, setDeltaDays] = useState('');
  const [entryType, setEntryType] = useState('manual_adjustment');
  const [reason, setReason] = useState('');
  const [busy, setBusy] = useState(false);
  const [feedback, setFeedback] = useState<FeedbackMessage | null>(null);

  useEffect(() => {
    if (!empId && state.allEmployees.length > 0) setEmpId(state.allEmployees[0].id);
  }, [empId, state.allEmployees]);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const delta = Number.parseFloat(deltaDays);
    if (!empId || !Number.isFinite(delta) || delta === 0 || !reason.trim()) {
      setFeedback({ text: 'Select employee, non-zero days (+/-), and reason.', isError: true });
      return;
    }
    setBusy(true);
    setFeedback(null);
    try {
      await supabaseClient.adminAdjustLeave({
        employeeId: empId,
        deltaDays: delta,
        reason: reason.trim(),
        entryType,
      });
      await refreshAll();
      setFeedback({ text: `Adjusted leave balance by ${delta > 0 ? `+${delta}` : delta}d.`, isError: false });
      setDeltaDays('');
      setReason('');
    } catch (err) {
      setFeedback({
        text: err instanceof Error ? err.message : 'Leave adjustment failed.',
        isError: true,
      });
    } finally {
      setBusy(false);
    }
  };

  return (
    <form
      onSubmit={(e) => void handleSubmit(e)}
      className="bg-white border border-slate-200 rounded-2xl p-4 space-y-3 shadow-xs"
    >
      <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2">
        <Scale className="w-4 h-4 text-teal-700" />
        Manual Leave Ledger Adjustment
      </h3>

      <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
        <div>
          <label className="block text-[11px] font-semibold text-slate-600 mb-1">Employee</label>
          <select
            value={empId}
            onChange={(e) => setEmpId(e.target.value)}
            className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs"
          >
            {state.allEmployees.map((emp) => (
              <option key={emp.id} value={emp.id}>
                {emp.full_name} ({emp.employee_code})
              </option>
            ))}
          </select>
        </div>
        <div>
          <label className="block text-[11px] font-semibold text-slate-600 mb-1">
            Delta Days (+/-)
          </label>
          <input
            type="text"
            value={deltaDays}
            onChange={(e) => setDeltaDays(e.target.value)}
            placeholder="+1.5 or -2"
            className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs font-mono"
          />
        </div>
        <div>
          <label className="block text-[11px] font-semibold text-slate-600 mb-1">Entry Type</label>
          <select
            value={entryType}
            onChange={(e) => setEntryType(e.target.value)}
            className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs"
          >
            <option value="manual_adjustment">Manual Adjustment</option>
            <option value="opening_balance">Opening Balance</option>
            <option value="bonus_credit">Bonus Credit</option>
          </select>
        </div>
      </div>

      <div>
        <label className="block text-[11px] font-semibold text-slate-600 mb-1">Reason</label>
        <input
          type="text"
          value={reason}
          onChange={(e) => setReason(e.target.value)}
          placeholder="Comp-off credit or balance correction"
          className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs"
        />
      </div>

      <FeedbackBanner feedback={feedback} />

      <div className="flex justify-end">
        <button
          type="submit"
          disabled={busy}
          className="px-4 py-2 rounded-xl bg-teal-700 text-white text-xs font-semibold hover:bg-teal-800 disabled:opacity-60 cursor-pointer"
        >
          {busy ? 'Applying...' : 'Apply Leave Adjustment'}
        </button>
      </div>
    </form>
  );
};

export const AdminSalaryProfileTab: React.FC = () => {
  const { state, updateSalaryProfileLocally, loadCalendarAndLocations } = useApp();
  const [empId, setEmpId] = useState(state.allEmployees[0]?.id || '');
  const [monthlySalary, setMonthlySalary] = useState('');
  const [leaveQuota, setLeaveQuota] = useState('1.5');
  const [allowances, setAllowances] = useState('0');
  const [pfDeduction, setPfDeduction] = useState('0');
  const [gratuityDeduction, setGratuityDeduction] = useState('0');
  const [otherDeductions, setOtherDeductions] = useState('0');
  const [reason, setReason] = useState('Salary profile update');
  const [busy, setBusy] = useState(false);
  const [feedback, setFeedback] = useState<FeedbackMessage | null>(null);

  useEffect(() => {
    if (!empId && state.allEmployees.length > 0) setEmpId(state.allEmployees[0].id);
  }, [empId, state.allEmployees]);

  useEffect(() => {
    const prof = empId ? state.salaryProfiles[empId] : undefined;
    if (prof) {
      setMonthlySalary(String(prof.monthly_salary || 0));
      setLeaveQuota(String(prof.monthly_leave_quota || 1.5));
      setAllowances(String(prof.allowances || 0));
      setPfDeduction(String(prof.pf_deduction || 0));
      setGratuityDeduction(String(prof.gratuity_deduction || 0));
      setOtherDeductions(String(prof.other_deductions || 0));
    }
  }, [empId, state.salaryProfiles]);

  const salVal = Number.parseFloat(monthlySalary) || 0;
  const allowVal = Number.parseFloat(allowances) || 0;
  const pfVal = Number.parseFloat(pfDeduction) || 0;
  const gratVal = Number.parseFloat(gratuityDeduction) || 0;
  const otherVal = Number.parseFloat(otherDeductions) || 0;
  const netPreview = Math.max(0, salVal + allowVal - pfVal - gratVal - otherVal);

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!empId || salVal < 0 || !reason.trim()) {
      setFeedback({ text: 'Select employee, valid monthly salary, and reason.', isError: true });
      return;
    }
    const quotaVal = Number.parseFloat(leaveQuota) || 1.5;
    setBusy(true);
    setFeedback(null);
    try {
      await supabaseClient.adminSetSalaryProfile({
        employeeId: empId,
        monthlySalary: salVal,
        monthlyLeaveQuota: quotaVal,
        reason: reason.trim(),
        allowances: allowVal,
        pfDeduction: pfVal,
        gratuityDeduction: gratVal,
        otherDeductions: otherVal,
      });
      updateSalaryProfileLocally({
        employee_id: empId,
        monthly_salary: salVal,
        monthly_leave_quota: quotaVal,
        allowances: allowVal,
        pf_deduction: pfVal,
        gratuity_deduction: gratVal,
        other_deductions: otherVal,
        net_salary: netPreview,
      });
      await loadCalendarAndLocations();
      setFeedback({
        text: `Saved salary profile (Net ${formatInr(netPreview)}).`,
        isError: false,
      });
    } catch (err) {
      setFeedback({
        text: err instanceof Error ? err.message : 'Failed to save salary profile.',
        isError: true,
      });
    } finally {
      setBusy(false);
    }
  };

  return (
    <form
      onSubmit={(e) => void handleSave(e)}
      className="bg-white border border-slate-200 rounded-2xl p-4 space-y-3 shadow-xs"
    >
      <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2">
        <IndianRupee className="w-4 h-4 text-teal-700" />
        Salary Profile & Statutory Deductions
      </h3>

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
        <div className="sm:col-span-2">
          <label className="block text-[11px] font-semibold text-slate-600 mb-1">Employee</label>
          <select
            value={empId}
            onChange={(e) => setEmpId(e.target.value)}
            className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs"
          >
            {state.allEmployees.map((emp) => (
              <option key={emp.id} value={emp.id}>
                {emp.full_name} ({emp.employee_code})
              </option>
            ))}
          </select>
        </div>

        <div>
          <label className="block text-[11px] font-semibold text-slate-600 mb-1">
            Monthly Base Salary (₹)
          </label>
          <input
            type="number"
            value={monthlySalary}
            onChange={(e) => setMonthlySalary(e.target.value)}
            className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs font-mono"
          />
        </div>
        <div>
          <label className="block text-[11px] font-semibold text-slate-600 mb-1">
            Monthly Leave Quota (days)
          </label>
          <input
            type="number"
            step="0.5"
            value={leaveQuota}
            onChange={(e) => setLeaveQuota(e.target.value)}
            className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs font-mono"
          />
        </div>
        <div>
          <label className="block text-[11px] font-semibold text-slate-600 mb-1">
            Allowances (₹)
          </label>
          <input
            type="number"
            value={allowances}
            onChange={(e) => setAllowances(e.target.value)}
            className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs font-mono"
          />
        </div>
        <div>
          <label className="block text-[11px] font-semibold text-slate-600 mb-1">
            PF Deduction (₹)
          </label>
          <input
            type="number"
            value={pfDeduction}
            onChange={(e) => setPfDeduction(e.target.value)}
            className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs font-mono"
          />
        </div>
        <div>
          <label className="block text-[11px] font-semibold text-slate-600 mb-1">
            Gratuity Deduction (₹)
          </label>
          <input
            type="number"
            value={gratuityDeduction}
            onChange={(e) => setGratuityDeduction(e.target.value)}
            className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs font-mono"
          />
        </div>
        <div>
          <label className="block text-[11px] font-semibold text-slate-600 mb-1">
            Other Deductions (₹)
          </label>
          <input
            type="number"
            value={otherDeductions}
            onChange={(e) => setOtherDeductions(e.target.value)}
            className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs font-mono"
          />
        </div>
      </div>

      <div className="rounded-xl bg-teal-50 border border-teal-200 px-3.5 py-2.5 flex items-center justify-between text-xs">
        <span className="font-semibold text-teal-900">Net Monthly Package Preview</span>
        <span className="font-mono font-bold text-teal-800">{formatInr(netPreview)}</span>
      </div>

      <div>
        <label className="block text-[11px] font-semibold text-slate-600 mb-1">Audit Reason</label>
        <input
          type="text"
          value={reason}
          onChange={(e) => setReason(e.target.value)}
          className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs"
        />
      </div>

      <FeedbackBanner feedback={feedback} />

      <div className="flex justify-end">
        <button
          type="submit"
          disabled={busy}
          className="px-4 py-2 rounded-xl bg-teal-700 text-white text-xs font-semibold hover:bg-teal-800 disabled:opacity-60 cursor-pointer"
        >
          {busy ? 'Saving...' : 'Save Salary Profile'}
        </button>
      </div>
    </form>
  );
};

export const AdminMonthlyQuotaTab: React.FC = () => {
  const { state, loadCalendarAndLocations } = useApp();
  const [monthKey, setMonthKey] = useState(getCurrentMonthIST());
  const [allowedLeaves, setAllowedLeaves] = useState('1.5');
  const [notes, setNotes] = useState('');
  const [showPicker, setShowPicker] = useState(false);
  const [busy, setBusy] = useState(false);
  const [feedback, setFeedback] = useState<FeedbackMessage | null>(null);

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    const val = Number.parseFloat(allowedLeaves);
    if (!Number.isFinite(val) || val < 0) {
      setFeedback({ text: 'Enter valid allowed leave days.', isError: true });
      return;
    }
    setBusy(true);
    setFeedback(null);
    try {
      await supabaseClient.adminSetMonthLeaveQuota({
        monthKey,
        allowedLeaves: val,
        notes: notes.trim() || null,
      });
      await loadCalendarAndLocations();
      setFeedback({
        text: `Updated ${monthKey} leave calendar quota to ${val}d.`,
        isError: false,
      });
    } catch (err) {
      setFeedback({
        text: err instanceof Error ? err.message : 'Failed to update monthly rule.',
        isError: true,
      });
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="space-y-4">
      <form
        onSubmit={(e) => void handleSave(e)}
        className="bg-white border border-slate-200 rounded-2xl p-4 space-y-3 shadow-xs"
      >
        <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2">
          <Calendar className="w-4 h-4 text-teal-700" />
          Monthly Leave Calendar Rule
        </h3>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <div>
            <label className="block text-[11px] font-semibold text-slate-600 mb-1">Month</label>
            <button
              type="button"
              onClick={() => setShowPicker(true)}
              className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-slate-50 text-xs font-mono font-semibold text-slate-800 text-left cursor-pointer"
            >
              {monthKey}
            </button>
          </div>
          <div>
            <label className="block text-[11px] font-semibold text-slate-600 mb-1">
              Allowed Paid Leaves (days)
            </label>
            <input
              type="number"
              step="0.5"
              value={allowedLeaves}
              onChange={(e) => setAllowedLeaves(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs font-mono"
            />
          </div>
        </div>

        <div>
          <label className="block text-[11px] font-semibold text-slate-600 mb-1">Notes</label>
          <input
            type="text"
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            placeholder="Festival holidays or monthly leave policy"
            className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs"
          />
        </div>

        <FeedbackBanner feedback={feedback} />

        <div className="flex justify-end">
          <button
            type="submit"
            disabled={busy}
            className="px-4 py-2 rounded-xl bg-teal-700 text-white text-xs font-semibold hover:bg-teal-800 disabled:opacity-60 cursor-pointer"
          >
            {busy ? 'Saving...' : 'Save Monthly Rule'}
          </button>
        </div>
      </form>

      <div className="space-y-2">
        {state.calendarRows.map((row) => (
          <div
            key={row.month_key}
            className="bg-white border border-slate-200 rounded-2xl p-3.5 flex items-center justify-between gap-3 text-xs"
          >
            <div>
              <div className="font-mono font-bold text-slate-900">{row.month_key}</div>
              {row.notes && <div className="text-slate-500 mt-0.5">{row.notes}</div>}
            </div>
            <span className="font-mono font-bold text-teal-800 bg-teal-50 border border-teal-200 px-2.5 py-1 rounded-lg">
              {row.allowed_leaves}d allowed
            </span>
          </div>
        ))}
      </div>

      {showPicker && (
        <MonthYearPickerModal
          initialMonthKey={monthKey}
          onClose={() => setShowPicker(false)}
          onSelect={setMonthKey}
        />
      )}
    </div>
  );
};
