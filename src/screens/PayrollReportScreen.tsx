import React, { useEffect, useMemo, useState } from 'react';
import { Calendar, Download, RefreshCw, Search } from 'lucide-react';
import {
  EmptyStateCard,
  FeedbackBanner,
  KpiMetricCard,
  MonthYearPickerModal,
} from '../components/CommonComponents';
import { useApp } from '../context/AppContext';
import {
  getRowEffectiveBasePayable,
  getRowNetPayable,
  getRowTotalDeductions,
} from '../types/attendance';
import { downloadCsvFile } from '../utils/csvExporter';
import { formatDayCount, formatInr } from '../utils/timeAndGeo';

export const PayrollReportScreen: React.FC = () => {
  const { state, loadPayrollReport } = useApp();
  const payroll = state.payroll;

  const [monthKey, setMonthKey] = useState(payroll.monthKey);
  const [startDay, setStartDay] = useState(String(payroll.startDay));
  const [endDay, setEndDay] = useState(String(payroll.endDay));
  const [searchQuery, setSearchQuery] = useState('');
  const [showMonthPicker, setShowMonthPicker] = useState(false);

  const triggerLoad = (targetMonth: string = monthKey) => {
    const s = Math.max(1, Math.min(31, Number.parseInt(startDay, 10) || 1));
    const e = Math.max(s, Math.min(31, Number.parseInt(endDay, 10) || 31));
    void loadPayrollReport(targetMonth, s, e);
  };

  useEffect(() => {
    if (payroll.rows.length === 0 && !payroll.loading) {
      triggerLoad(payroll.monthKey);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const filteredRows = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) return payroll.rows;
    return payroll.rows.filter(
      (r) =>
        r.full_name.toLowerCase().includes(q) || r.employee_code.toLowerCase().includes(q),
    );
  }, [payroll.rows, searchQuery]);

  const totals = useMemo(() => {
    let gross = 0;
    let deductions = 0;
    let net = 0;
    for (const r of filteredRows) {
      gross += getRowEffectiveBasePayable(r) + (r.allowances || 0);
      deductions += getRowTotalDeductions(r);
      net += getRowNetPayable(r);
    }
    return { gross, deductions, net };
  }, [filteredRows]);

  const handleExportCsv = () => {
    const headers = [
      'Employee Code',
      'Full Name',
      'Month',
      'Present',
      'Half Days',
      'Paid Leave',
      'Unpaid Leave',
      'Payable Days',
      'Monthly Salary',
      'Base Payable',
      'Allowances',
      'PF Deduction',
      'Gratuity Deduction',
      'Other Deductions',
      'Net Payable',
      'Leave Balance',
      'Shortfall Settled',
    ];
    const rows = filteredRows.map((r) => [
      r.employee_code,
      r.full_name,
      r.month_key || monthKey,
      formatDayCount(r.present_days),
      formatDayCount(r.half_days),
      formatDayCount(r.paid_leave_used),
      formatDayCount(r.unpaid_leave_days),
      formatDayCount(r.payable_days),
      String(r.monthly_salary || 0),
      String(getRowEffectiveBasePayable(r)),
      String(r.allowances || 0),
      String(r.pf_deduction || 0),
      String(r.gratuity_deduction || 0),
      String(r.other_deductions || 0),
      String(getRowNetPayable(r)),
      formatDayCount(r.leave_balance),
      r.is_shortfall_adjusted ? 'Yes' : 'No',
    ]);
    downloadCsvFile(`cmfe_payroll_${monthKey}_${startDay}-${endDay}.csv`, headers, rows);
  };

  return (
    <div className="space-y-4">
      <div className="bg-white border border-slate-200 rounded-2xl p-4 space-y-3 shadow-xs">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="text-base font-bold text-slate-900">Payroll & Monthly Report</h2>
            <p className="text-xs text-slate-500">
              Audit payable days, statutory deductions, shortfall settlements, and export CSV.
            </p>
          </div>
          <button
            type="button"
            disabled={filteredRows.length === 0}
            onClick={handleExportCsv}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border border-teal-200 bg-teal-50 text-teal-800 text-xs font-semibold hover:bg-teal-100 disabled:opacity-50 cursor-pointer whitespace-nowrap"
          >
            <Download className="w-3.5 h-3.5" />
            Export CSV
          </button>
        </div>

        <div className="grid grid-cols-2 sm:grid-cols-4 gap-2.5 items-end">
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
              From Day
            </label>
            <input
              type="number"
              min={1}
              max={31}
              value={startDay}
              onChange={(e) => setStartDay(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs font-mono"
            />
          </div>
          <div>
            <label className="block text-[11px] font-semibold text-slate-600 mb-1">To Day</label>
            <input
              type="number"
              min={1}
              max={31}
              value={endDay}
              onChange={(e) => setEndDay(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs font-mono"
            />
          </div>
          <button
            type="button"
            onClick={() => triggerLoad()}
            disabled={payroll.loading}
            className="inline-flex items-center justify-center gap-1.5 py-2 px-4 rounded-xl bg-teal-700 text-white text-xs font-semibold hover:bg-teal-800 disabled:opacity-60 cursor-pointer whitespace-nowrap"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${payroll.loading ? 'animate-spin' : ''}`} />
            Load Report
          </button>
        </div>

        <div className="relative">
          <Search className="w-3.5 h-3.5 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
          <input
            type="text"
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            placeholder="Filter by employee name or code..."
            className="w-full pl-8 pr-3 py-1.5 rounded-xl border border-slate-200 text-xs focus:outline-none focus:ring-2 focus:ring-teal-500/30 focus:border-teal-600"
          />
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5">
          <KpiMetricCard title="Gross Payable" value={formatInr(totals.gross)} />
          <KpiMetricCard
            title="Total Deductions"
            value={formatInr(totals.deductions)}
            valueClassName="text-red-700"
          />
          <KpiMetricCard
            title="Total Net Payout"
            value={formatInr(totals.net)}
            valueClassName="text-emerald-700"
          />
        </div>

        <FeedbackBanner feedback={payroll.feedback} />
      </div>

      {filteredRows.length === 0 ? (
        <EmptyStateCard
          title="No payroll records"
          subtitle="Select a month window and click Load Report to calculate payouts."
        />
      ) : (
        <div className="space-y-2.5">
          {filteredRows.map((row) => {
            const basePay = getRowEffectiveBasePayable(row);
            const totalDed = getRowTotalDeductions(row);
            const netPay = getRowNetPayable(row);
            return (
              <div
                key={`${row.employee_code}-${row.month_key}`}
                className="bg-white border border-slate-200 rounded-2xl p-4 shadow-xs space-y-2"
              >
                <div className="flex flex-wrap items-start justify-between gap-2">
                  <div>
                    <div className="flex items-center gap-2">
                      <span className="text-sm font-bold text-slate-900">{row.full_name}</span>
                      <span className="text-[11px] font-mono text-slate-500">
                        {row.employee_code}
                      </span>
                      {row.is_shortfall_adjusted && (
                        <span className="px-2 py-0.5 rounded-md bg-emerald-50 border border-emerald-200 text-emerald-700 text-[10px] font-bold">
                          Shortfall Settled
                        </span>
                      )}
                    </div>
                    <div className="mt-1 text-xs font-mono text-slate-600">
                      Present: {formatDayCount(row.present_days)}d · Half:{' '}
                      {formatDayCount(row.half_days)}d · Leave:{' '}
                      {formatDayCount(row.leave_days || row.paid_leave_used)}d · Payable:{' '}
                      {formatDayCount(row.payable_days)}d · Bal:{' '}
                      {formatDayCount(row.leave_balance)}d
                    </div>
                  </div>
                  <div className="text-right font-mono tabular-nums">
                    <div className="text-base font-extrabold text-emerald-700">
                      {formatInr(netPay)}
                    </div>
                    <div className="text-[11px] text-slate-500">
                      Base {formatInr(basePay)}
                      {row.allowances > 0 ? ` + ${formatInr(row.allowances)}` : ''}
                      {totalDed > 0 ? ` - ${formatInr(totalDed)}` : ''}
                    </div>
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}

      {showMonthPicker && (
        <MonthYearPickerModal
          initialMonthKey={monthKey}
          onClose={() => setShowMonthPicker(false)}
          onSelect={(next) => {
            setMonthKey(next);
            triggerLoad(next);
          }}
        />
      )}
    </div>
  );
};
