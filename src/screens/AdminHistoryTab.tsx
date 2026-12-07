import React, { useCallback, useEffect, useState } from 'react';
import { Edit3, RefreshCw } from 'lucide-react';
import {
  AdminAttributionBadge,
  EmptyStateCard,
  FeedbackBanner,
  StatusBadge,
} from '../components/CommonComponents';
import { AttendanceEditModal } from '../components/MonitorModals';
import { useApp } from '../context/AppContext';
import { supabaseClient } from '../services/supabaseClient';
import type { AttendanceRecord, Employee, FeedbackMessage } from '../types/attendance';
import {
  extractAdminAttributionInfo,
  formatDateReadable,
  formatDurationBetween,
  formatTimeIST,
  getCurrentMonthIST,
  getTodayISO,
} from '../utils/timeAndGeo';

export const AdminHistoryTab: React.FC = () => {
  const { state, refreshAll } = useApp();
  const employees = state.allEmployees;
  const [selectedEmpId, setSelectedEmpId] = useState(employees[0]?.id || '');
  const [startDate, setStartDate] = useState(`${getCurrentMonthIST()}-01`);
  const [endDate, setEndDate] = useState(getTodayISO());
  const [records, setRecords] = useState<AttendanceRecord[]>([]);
  const [loading, setLoading] = useState(false);
  const [feedback, setFeedback] = useState<FeedbackMessage | null>(null);
  const [editRecord, setEditRecord] = useState<AttendanceRecord | null>(null);

  useEffect(() => {
    if (!selectedEmpId && employees.length > 0) {
      setSelectedEmpId(employees[0].id);
    }
  }, [employees, selectedEmpId]);

  const loadEmployeeHistory = useCallback(async () => {
    if (!selectedEmpId) return;
    setLoading(true);
    setFeedback(null);
    try {
      const rows = await supabaseClient.fetchAttendanceForEmployee(selectedEmpId, {
        limit: 90,
        startDate,
        endDate,
      });
      setRecords(rows);
    } catch (err) {
      setFeedback({
        text: err instanceof Error ? err.message : 'Failed to load history.',
        isError: true,
      });
    } finally {
      setLoading(false);
    }
  }, [endDate, selectedEmpId, startDate]);

  useEffect(() => {
    void loadEmployeeHistory();
  }, [loadEmployeeHistory]);

  const selectedEmployee: Employee | undefined = employees.find((e) => e.id === selectedEmpId);

  return (
    <div className="space-y-4">
      <div className="bg-white border border-slate-200 rounded-2xl p-4 space-y-3 shadow-xs">
        <div>
          <h3 className="text-sm font-bold text-slate-900">Employee Attendance History</h3>
          <p className="text-xs text-slate-500">
            Inspect and correct historical check-ins, statuses, and admin audit notes.
          </p>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-4 gap-2.5 items-end">
          <div className="sm:col-span-2">
            <label className="block text-[11px] font-semibold text-slate-600 mb-1">
              Employee
            </label>
            <select
              value={selectedEmpId}
              onChange={(e) => setSelectedEmpId(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs font-semibold"
            >
              {employees.map((e) => (
                <option key={e.id} value={e.id}>
                  {e.full_name} ({e.employee_code})
                </option>
              ))}
            </select>
          </div>
          <div>
            <label className="block text-[11px] font-semibold text-slate-600 mb-1">From</label>
            <input
              type="date"
              value={startDate}
              onChange={(e) => setStartDate(e.target.value)}
              className="w-full px-2.5 py-2 rounded-xl border border-slate-200 text-xs font-mono"
            />
          </div>
          <div>
            <label className="block text-[11px] font-semibold text-slate-600 mb-1">To</label>
            <input
              type="date"
              value={endDate}
              onChange={(e) => setEndDate(e.target.value)}
              className="w-full px-2.5 py-2 rounded-xl border border-slate-200 text-xs font-mono"
            />
          </div>
        </div>

        <div className="flex justify-end">
          <button
            type="button"
            onClick={() => void loadEmployeeHistory()}
            disabled={loading}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-teal-700 text-white text-xs font-semibold hover:bg-teal-800 disabled:opacity-60 cursor-pointer"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
            Load History
          </button>
        </div>

        <FeedbackBanner feedback={feedback} />
      </div>

      {records.length === 0 ? (
        <EmptyStateCard
          title="No records found"
          subtitle="No attendance logs found for the selected employee and date range."
        />
      ) : (
        <div className="space-y-2">
          {records.map((rec) => {
            const adminInfo = extractAdminAttributionInfo(rec);
            return (
              <div
                key={rec.id}
                className="bg-white border border-slate-200 rounded-2xl p-3.5 flex flex-wrap items-center justify-between gap-3 shadow-xs"
              >
                <div className="space-y-1 min-w-0">
                  <div className="flex items-center gap-2">
                    <span className="text-xs font-bold font-mono text-slate-900">
                      {formatDateReadable(rec.attendance_date)}
                    </span>
                    <StatusBadge status={rec.status} />
                  </div>
                  <div className="text-xs font-mono text-slate-600">
                    In: {formatTimeIST(rec.check_in_time)} · Out:{' '}
                    {formatTimeIST(rec.check_out_time)} · Dur:{' '}
                    {formatDurationBetween(rec.check_in_time, rec.check_out_time)}
                  </div>
                  {adminInfo && <AdminAttributionBadge info={adminInfo} />}
                </div>

                {selectedEmployee && (
                  <button
                    type="button"
                    onClick={() => setEditRecord(rec)}
                    className="inline-flex items-center gap-1 px-3 py-1.5 rounded-xl border border-teal-200 bg-teal-50 text-teal-800 text-xs font-semibold hover:bg-teal-100 cursor-pointer whitespace-nowrap"
                  >
                    <Edit3 className="w-3.5 h-3.5" />
                    Edit
                  </button>
                )}
              </div>
            );
          })}
        </div>
      )}

      {editRecord && selectedEmployee && (
        <AttendanceEditModal
          employee={selectedEmployee}
          dateStr={editRecord.attendance_date}
          existingRecord={editRecord}
          onClose={() => setEditRecord(null)}
          onSaved={async () => {
            await loadEmployeeHistory();
            await refreshAll();
          }}
        />
      )}
    </div>
  );
};
