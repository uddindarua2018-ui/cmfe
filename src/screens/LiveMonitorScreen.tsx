import React, { useMemo, useState } from 'react';
import {
  Activity,
  Camera,
  CheckCircle2,
  Edit3,
  HelpCircle,
  Radio,
  RefreshCw,
  Search,
  XCircle,
} from 'lucide-react';
import {
  AdminAttributionBadge,
  EmptyStateCard,
  FeedbackBanner,
  KpiMetricCard,
  StatusBadge,
} from '../components/CommonComponents';
import {
  AttendanceEditModal,
  RealtimeGuideModal,
  SelfiePreviewModal,
} from '../components/MonitorModals';
import { useApp } from '../context/AppContext';
import { supabaseClient } from '../services/supabaseClient';
import {
  AttendanceStatus,
  RealtimeStatus,
  type AttendanceRecord,
  type Employee,
  type FeedbackMessage,
} from '../types/attendance';
import {
  extractAdminAttributionInfo,
  formatDateTimeIST,
  formatDurationBetween,
  formatTimeIST,
  mergeRemarksWithAdminAttribution,
  resolveAdminAction,
} from '../utils/timeAndGeo';

enum MonitorFilter {
  ALL = 'ALL',
  ON_SHIFT = 'ON_SHIFT',
  COMPLETED = 'COMPLETED',
  NOT_MARKED = 'NOT_MARKED',
  LEAVE_ABSENT = 'LEAVE_ABSENT',
}

export const LiveMonitorScreen: React.FC = () => {
  const { state, updateMonitorDate, refreshAll } = useApp();
  const [searchQuery, setSearchQuery] = useState('');
  const [filter, setFilter] = useState<MonitorFilter>(MonitorFilter.ALL);
  const [quickBusyId, setQuickBusyId] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<FeedbackMessage | null>(null);

  const [selfieTarget, setSelfieTarget] = useState<{
    employee: Employee;
    record: AttendanceRecord;
  } | null>(null);
  const [editTarget, setEditTarget] = useState<{
    employee: Employee;
    record: AttendanceRecord | null;
  } | null>(null);
  const [showRealtimeGuide, setShowRealtimeGuide] = useState(false);

  const activeEmployees = useMemo(
    () => state.allEmployees.filter((e) => e.is_active),
    [state.allEmployees],
  );

  const recordByEmployee = useMemo(() => {
    const map = new Map<string, AttendanceRecord>();
    for (const r of state.monitorAttendance) {
      map.set(r.employee_id, r);
    }
    return map;
  }, [state.monitorAttendance]);

  const metrics = useMemo(() => {
    let onShift = 0;
    let completed = 0;
    let notMarked = 0;
    let leaveAbs = 0;

    for (const emp of activeEmployees) {
      const rec = recordByEmployee.get(emp.id);
      if (!rec) {
        notMarked += 1;
      } else if (rec.status === 'leave' || rec.status === 'absent' || rec.status === 'rejected') {
        leaveAbs += 1;
      } else if (rec.check_in_time && !rec.check_out_time) {
        onShift += 1;
      } else if (rec.check_out_time || rec.status === 'present' || rec.status === 'half_day') {
        completed += 1;
      } else {
        notMarked += 1;
      }
    }
    return { onShift, completed, notMarked, leaveAbs };
  }, [activeEmployees, recordByEmployee]);

  const filteredEmployees = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return activeEmployees.filter((emp) => {
      if (
        q &&
        !emp.full_name.toLowerCase().includes(q) &&
        !emp.employee_code.toLowerCase().includes(q)
      ) {
        return false;
      }
      const rec = recordByEmployee.get(emp.id);
      switch (filter) {
        case MonitorFilter.ON_SHIFT:
          return Boolean(rec?.check_in_time && !rec.check_out_time && rec.status !== 'rejected');
        case MonitorFilter.COMPLETED:
          return Boolean(
            rec &&
              (rec.check_out_time ||
                ((rec.status === 'present' || rec.status === 'half_day') && !rec.check_in_time)),
          );
        case MonitorFilter.NOT_MARKED:
          return !rec;
        case MonitorFilter.LEAVE_ABSENT:
          return Boolean(
            rec && (rec.status === 'leave' || rec.status === 'absent' || rec.status === 'rejected'),
          );
        default:
          return true;
      }
    });
  }, [activeEmployees, filter, recordByEmployee, searchQuery]);

  const handleQuickAction = async (
    emp: Employee,
    rec: AttendanceRecord | undefined,
    action: 'approve' | 'reject',
  ) => {
    setQuickBusyId(emp.id);
    setFeedback(null);
    try {
      const nextStatus =
        action === 'approve' ? AttendanceStatus.PRESENT : AttendanceStatus.REJECTED;
      const adminAction = resolveAdminAction({
        admin: state.currentEmployee,
        previousRecord: rec ?? null,
        newStatus: nextStatus,
        newCheckInIso: rec?.check_in_time ?? null,
        newCheckOutIso: rec?.check_out_time ?? null,
        explicitActionType: action === 'approve' ? 'approved' : 'rejected',
      });
      const combinedRemarks = mergeRemarksWithAdminAttribution({
        remarks: rec?.remarks,
        actionLabel: adminAction.actionLabel,
        actionAtIso: adminAction.actionAtIso,
        adminCode: adminAction.actionByCode,
        adminRole: adminAction.actionByRole,
      });

      await supabaseClient.adminUpsertAttendance({
        id: rec?.id ?? null,
        employeeId: emp.id,
        attendanceDate: state.monitorDate,
        checkInTime: rec?.check_in_time ?? null,
        checkOutTime: rec?.check_out_time ?? null,
        status: nextStatus,
        remarks: combinedRemarks,
        reason:
          action === 'approve' ? 'Quick approved in Live Monitor' : 'Rejected in Live Monitor',
        actionById: adminAction.actionById,
        actionByName: adminAction.actionByName,
        actionByCode: adminAction.actionByCode,
        actionByRole: adminAction.actionByRole,
        actionType: adminAction.actionType,
        actionLabel: adminAction.actionLabel,
        actionAt: adminAction.actionAtIso,
      });

      await refreshAll();
      setFeedback({
        text: `${emp.full_name} marked ${action === 'approve' ? 'Approved' : 'Rejected'}.`,
        isError: false,
      });
    } catch (err) {
      setFeedback({
        text: err instanceof Error ? err.message : 'Quick action failed.',
        isError: true,
      });
    } finally {
      setQuickBusyId(null);
    }
  };

  const realtimeBadge = (() => {
    switch (state.realtimeStatus) {
      case RealtimeStatus.LIVE:
        return { cls: 'bg-emerald-50 text-emerald-700 border-emerald-200', label: 'Live' };
      case RealtimeStatus.CONNECTING:
        return { cls: 'bg-amber-50 text-amber-800 border-amber-200', label: 'Connecting' };
      case RealtimeStatus.ERROR:
        return { cls: 'bg-red-50 text-red-700 border-red-200', label: 'Realtime Error' };
      default:
        return { cls: 'bg-slate-100 text-slate-600 border-slate-200', label: 'Offline' };
    }
  })();

  return (
    <div className="space-y-4">
      {/* Header & Controls */}
      <div className="bg-white border border-slate-200 rounded-2xl p-4 space-y-3 shadow-xs">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <div className="flex items-center gap-2">
              <h2 className="text-base font-bold text-slate-900">Live Attendance Monitor</h2>
              <span
                className={`inline-flex items-center gap-1 px-2 py-0.5 rounded-md border text-[11px] font-semibold ${realtimeBadge.cls}`}
              >
                <Radio className="w-3 h-3" />
                {realtimeBadge.label}
              </span>
              <button
                type="button"
                onClick={() => setShowRealtimeGuide(true)}
                className="text-slate-400 hover:text-teal-700 cursor-pointer"
                title="Realtime setup guide"
              >
                <HelpCircle className="w-4 h-4" />
              </button>
            </div>
            <p className="text-[11px] font-mono text-slate-500 mt-0.5">
              {state.lastSyncedAt
                ? `Last synced: ${formatDateTimeIST(state.lastSyncedAt)}`
                : 'Awaiting sync...'}
            </p>
          </div>

          <div className="flex items-center gap-2">
            <input
              type="date"
              value={state.monitorDate}
              onChange={(e) => updateMonitorDate(e.target.value)}
              className="px-3 py-1.5 rounded-xl border border-slate-200 text-xs font-mono bg-white"
            />
            <button
              type="button"
              onClick={() => void refreshAll()}
              disabled={state.monitorLoading}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-teal-700 text-white text-xs font-semibold hover:bg-teal-800 disabled:opacity-60 cursor-pointer whitespace-nowrap"
            >
              <RefreshCw className={`w-3.5 h-3.5 ${state.monitorLoading ? 'animate-spin' : ''}`} />
              Refresh
            </button>
          </div>
        </div>

        <div className="grid grid-cols-2 sm:grid-cols-4 gap-2.5">
          <KpiMetricCard
            title="On Shift"
            value={String(metrics.onShift)}
            valueClassName="text-emerald-700"
          />
          <KpiMetricCard
            title="Completed"
            value={String(metrics.completed)}
            valueClassName="text-teal-800"
          />
          <KpiMetricCard
            title="Not Marked"
            value={String(metrics.notMarked)}
            valueClassName="text-amber-700"
          />
          <KpiMetricCard
            title="Leave / Abs"
            value={String(metrics.leaveAbs)}
            valueClassName="text-red-700"
          />
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <div className="relative flex-1 min-w-[200px]">
            <Search className="w-3.5 h-3.5 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
            <input
              type="text"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder="Search staff name or employee code..."
              className="w-full pl-8 pr-3 py-1.5 rounded-xl border border-slate-200 text-xs focus:outline-none focus:ring-2 focus:ring-teal-500/30 focus:border-teal-600"
            />
          </div>
          <div className="flex flex-wrap gap-1.5">
            {(
              [
                [MonitorFilter.ALL, 'All'],
                [MonitorFilter.ON_SHIFT, 'On Shift'],
                [MonitorFilter.COMPLETED, 'Completed'],
                [MonitorFilter.NOT_MARKED, 'Not Marked'],
                [MonitorFilter.LEAVE_ABSENT, 'Leave/Abs'],
              ] as const
            ).map(([key, label]) => (
              <button
                key={key}
                type="button"
                onClick={() => setFilter(key)}
                className={`px-2.5 py-1 rounded-lg border text-xs font-semibold cursor-pointer whitespace-nowrap ${
                  filter === key
                    ? 'bg-teal-700 text-white border-teal-700'
                    : 'bg-white text-slate-600 border-slate-200 hover:bg-slate-50'
                }`}
              >
                {label}
              </button>
            ))}
          </div>
        </div>

        <FeedbackBanner feedback={feedback} onDismiss={() => setFeedback(null)} />
      </div>

      {/* Live Activity Events Strip */}
      {state.activityEvents.length > 0 && (
        <div className="bg-white border border-slate-200 rounded-2xl p-3.5 shadow-xs">
          <div className="text-xs font-bold text-slate-800 flex items-center gap-1.5 mb-2">
            <Activity className="w-3.5 h-3.5 text-teal-700" />
            Recent Live Events
          </div>
          <div className="flex gap-2 overflow-x-auto pb-1">
            {state.activityEvents.slice(0, 8).map((ev) => (
              <div
                key={ev.id}
                className="shrink-0 rounded-xl border border-slate-200 bg-slate-50 px-3 py-2 text-[11px] min-w-[180px]"
              >
                <div className="font-bold text-slate-900 truncate">{ev.employeeName}</div>
                <div className="text-teal-800 font-semibold">{ev.actionLabel}</div>
                <div className="text-[10px] font-mono text-slate-500">
                  {formatTimeIST(ev.occurredAt)}
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* Staff Attendance Cards */}
      {filteredEmployees.length === 0 ? (
        <EmptyStateCard
          title="No matching employees"
          subtitle="Adjust the monitor filter or search query to view staff attendance."
        />
      ) : (
        <div className="space-y-2.5">
          {filteredEmployees.map((emp) => {
            const rec = recordByEmployee.get(emp.id);
            const adminInfo = extractAdminAttributionInfo(rec);
            const isBusy = quickBusyId === emp.id;

            return (
              <div
                key={emp.id}
                className="bg-white border border-slate-200 rounded-2xl p-4 shadow-xs space-y-2.5"
              >
                <div className="flex flex-wrap items-start justify-between gap-2">
                  <div>
                    <div className="flex items-center gap-2">
                      <span className="text-sm font-bold text-slate-900">{emp.full_name}</span>
                      <span className="text-[11px] font-mono text-slate-500">
                        {emp.employee_code}
                      </span>
                    </div>
                    <div className="mt-1 text-xs font-mono text-slate-600 tabular-nums">
                      In: {formatTimeIST(rec?.check_in_time)} · Out:{' '}
                      {formatTimeIST(rec?.check_out_time)} · Dur:{' '}
                      {formatDurationBetween(rec?.check_in_time, rec?.check_out_time)}
                    </div>
                  </div>
                  <StatusBadge status={rec?.status} />
                </div>

                {adminInfo && <AdminAttributionBadge info={adminInfo} />}

                <div className="flex flex-wrap items-center justify-between gap-2 pt-1 border-t border-slate-100">
                  <div className="flex items-center gap-1.5">
                    {rec?.selfie_url && (
                      <button
                        type="button"
                        onClick={() => setSelfieTarget({ employee: emp, record: rec })}
                        className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg border border-slate-200 text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer whitespace-nowrap"
                      >
                        <Camera className="w-3.5 h-3.5 text-teal-700" />
                        Selfies
                      </button>
                    )}
                    <button
                      type="button"
                      onClick={() => setEditTarget({ employee: emp, record: rec ?? null })}
                      className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg border border-teal-200 bg-teal-50 text-teal-800 text-xs font-semibold hover:bg-teal-100 cursor-pointer whitespace-nowrap"
                    >
                      <Edit3 className="w-3.5 h-3.5" />
                      Edit
                    </button>
                  </div>

                  <div className="flex items-center gap-1.5">
                    <button
                      type="button"
                      disabled={isBusy}
                      onClick={() => void handleQuickAction(emp, rec, 'approve')}
                      className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg border border-emerald-200 bg-emerald-50 text-emerald-700 text-xs font-semibold hover:bg-emerald-100 disabled:opacity-50 cursor-pointer whitespace-nowrap"
                    >
                      <CheckCircle2 className="w-3.5 h-3.5" />
                      Approve
                    </button>
                    <button
                      type="button"
                      disabled={isBusy}
                      onClick={() => void handleQuickAction(emp, rec, 'reject')}
                      className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg border border-red-200 bg-red-50 text-red-700 text-xs font-semibold hover:bg-red-100 disabled:opacity-50 cursor-pointer whitespace-nowrap"
                    >
                      <XCircle className="w-3.5 h-3.5" />
                      Reject
                    </button>
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}

      {selfieTarget && (
        <SelfiePreviewModal
          employee={selfieTarget.employee}
          record={selfieTarget.record}
          onClose={() => setSelfieTarget(null)}
        />
      )}

      {editTarget && (
        <AttendanceEditModal
          employee={editTarget.employee}
          dateStr={state.monitorDate}
          existingRecord={editTarget.record}
          onClose={() => setEditTarget(null)}
          onSaved={refreshAll}
        />
      )}

      {showRealtimeGuide && <RealtimeGuideModal onClose={() => setShowRealtimeGuide(false)} />}
    </div>
  );
};
