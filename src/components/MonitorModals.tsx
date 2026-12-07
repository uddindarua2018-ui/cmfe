import React, { useEffect, useState } from 'react';
import { Camera, CheckCircle2, Clock, Radio, RefreshCw, XCircle } from 'lucide-react';
import { useApp } from '../context/AppContext';
import { supabaseClient } from '../services/supabaseClient';
import {
  AttendanceStatus,
  ATTENDANCE_STATUS_META,
  type AttendanceRecord,
  type Employee,
  type FeedbackMessage,
} from '../types/attendance';
import {
  combineDateAndTimeToISO,
  extractCheckoutSelfiePath,
  formatDateReadable,
  mergeRemarksWithAdminAttribution,
  resolveAdminAction,
  stripAdminAttributionFromRemarks,
  toTimeInputValue,
} from '../utils/timeAndGeo';
import { FeedbackBanner, ModalShell } from './CommonComponents';

export const SelfiePreviewModal: React.FC<{
  employee: Employee;
  record: AttendanceRecord;
  onClose: () => void;
}> = ({ employee, record, onClose }) => {
  const [checkInUrl, setCheckInUrl] = useState<string | null>(null);
  const [checkOutUrl, setCheckOutUrl] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    setLoading(true);
    const run = async () => {
      const checkOutPath = extractCheckoutSelfiePath(record.remarks);
      const [inUrl, outUrl] = await Promise.all([
        record.selfie_url ? supabaseClient.createSignedSelfieUrl(record.selfie_url, 180) : null,
        checkOutPath ? supabaseClient.createSignedSelfieUrl(checkOutPath, 180) : null,
      ]);
      if (active) {
        setCheckInUrl(inUrl);
        setCheckOutUrl(outUrl);
        setLoading(false);
      }
    };
    void run();
    return () => {
      active = false;
    };
  }, [record]);

  return (
    <ModalShell
      title={`${employee.full_name} · Punch Selfies`}
      subtitle={`${employee.employee_code} · ${formatDateReadable(record.attendance_date)}`}
      onClose={onClose}
      maxWidthClass="max-w-2xl"
    >
      {loading ? (
        <div className="py-12 flex flex-col items-center justify-center gap-2 text-slate-500 text-xs">
          <RefreshCw className="w-5 h-5 animate-spin text-teal-700" />
          Signing selfie preview URLs...
        </div>
      ) : (
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <div className="border border-slate-200 rounded-xl p-3 bg-slate-50">
            <div className="text-xs font-semibold text-slate-700 mb-2 flex items-center gap-1.5">
              <Camera className="w-3.5 h-3.5 text-teal-700" />
              Check-In Selfie
            </div>
            {checkInUrl ? (
              <img
                src={checkInUrl}
                alt="Check-in selfie"
                className="w-full h-64 object-cover rounded-lg border border-slate-200 bg-white"
              />
            ) : (
              <div className="w-full h-64 rounded-lg border border-dashed border-slate-300 flex items-center justify-center text-xs text-slate-400">
                No check-in selfie available
              </div>
            )}
          </div>

          <div className="border border-slate-200 rounded-xl p-3 bg-slate-50">
            <div className="text-xs font-semibold text-slate-700 mb-2 flex items-center gap-1.5">
              <Camera className="w-3.5 h-3.5 text-teal-700" />
              Check-Out Selfie
            </div>
            {checkOutUrl ? (
              <img
                src={checkOutUrl}
                alt="Check-out selfie"
                className="w-full h-64 object-cover rounded-lg border border-slate-200 bg-white"
              />
            ) : (
              <div className="w-full h-64 rounded-lg border border-dashed border-slate-300 flex items-center justify-center text-xs text-slate-400">
                No check-out selfie captured
              </div>
            )}
          </div>
        </div>
      )}
    </ModalShell>
  );
};

export const AttendanceEditModal: React.FC<{
  employee: Employee;
  dateStr: string;
  existingRecord: AttendanceRecord | null;
  onClose: () => void;
  onSaved: () => Promise<void> | void;
}> = ({ employee, dateStr, existingRecord, onClose, onSaved }) => {
  const { state } = useApp();
  const [status, setStatus] = useState<string>(existingRecord?.status || AttendanceStatus.PRESENT);
  const [checkInTime, setCheckInTime] = useState<string>(
    toTimeInputValue(existingRecord?.check_in_time),
  );
  const [checkOutTime, setCheckOutTime] = useState<string>(
    toTimeInputValue(existingRecord?.check_out_time),
  );
  const [remarks, setRemarks] = useState<string>(
    stripAdminAttributionFromRemarks(existingRecord?.remarks),
  );
  const [reason, setReason] = useState<string>('Admin verification update');
  const [busy, setBusy] = useState(false);
  const [feedback, setFeedback] = useState<FeedbackMessage | null>(null);

  const submitSave = async (
    overrideStatus?: string,
    overrideReason?: string,
    explicitActionType?: string,
  ) => {
    const finalStatus = overrideStatus || status;
    const finalReason = (overrideReason || reason).trim();
    if (!finalReason) {
      setFeedback({ text: 'Reason / audit note is required.', isError: true });
      return;
    }

    const checkInIso = combineDateAndTimeToISO(dateStr, checkInTime);
    const checkOutIso = combineDateAndTimeToISO(dateStr, checkOutTime);
    const adminAction = resolveAdminAction({
      admin: state.currentEmployee,
      previousRecord: existingRecord,
      newStatus: finalStatus,
      newCheckInIso: checkInIso,
      newCheckOutIso: checkOutIso,
      explicitActionType,
    });
    const combinedRemarks = mergeRemarksWithAdminAttribution({
      remarks,
      actionLabel: adminAction.actionLabel,
      actionAtIso: adminAction.actionAtIso,
      adminCode: adminAction.actionByCode,
      adminRole: adminAction.actionByRole,
    });

    setBusy(true);
    setFeedback(null);
    try {
      await supabaseClient.adminUpsertAttendance({
        id: existingRecord?.id ?? null,
        employeeId: employee.id,
        attendanceDate: dateStr,
        checkInTime: checkInIso,
        checkOutTime: checkOutIso,
        status: finalStatus,
        remarks: combinedRemarks,
        reason: finalReason,
        actionById: adminAction.actionById,
        actionByName: adminAction.actionByName,
        actionByCode: adminAction.actionByCode,
        actionByRole: adminAction.actionByRole,
        actionType: adminAction.actionType,
        actionLabel: adminAction.actionLabel,
        actionAt: adminAction.actionAtIso,
      });
      await onSaved();
      onClose();
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to save attendance.';
      setFeedback({ text: msg, isError: true });
    } finally {
      setBusy(false);
    }
  };

  return (
    <ModalShell
      title={`Edit Attendance · ${employee.full_name}`}
      subtitle={`${employee.employee_code} · ${formatDateReadable(dateStr)}`}
      onClose={busy ? () => {} : onClose}
      maxWidthClass="max-w-lg"
    >
      <div className="space-y-4">
        <div className="grid grid-cols-2 gap-2">
          <button
            type="button"
            disabled={busy}
            onClick={() =>
              void submitSave(AttendanceStatus.PRESENT, 'Approved by admin', 'approved')
            }
            className="flex items-center justify-center gap-1.5 py-2 px-3 rounded-xl border border-emerald-200 bg-emerald-50 text-emerald-700 text-xs font-semibold hover:bg-emerald-100 cursor-pointer whitespace-nowrap"
          >
            <CheckCircle2 className="w-3.5 h-3.5" />
            Quick Approve
          </button>
          <button
            type="button"
            disabled={busy}
            onClick={() =>
              void submitSave(AttendanceStatus.REJECTED, 'Rejected by admin', 'rejected')
            }
            className="flex items-center justify-center gap-1.5 py-2 px-3 rounded-xl border border-red-200 bg-red-50 text-red-700 text-xs font-semibold hover:bg-red-100 cursor-pointer whitespace-nowrap"
          >
            <XCircle className="w-3.5 h-3.5" />
            Quick Reject
          </button>
        </div>

        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1.5">
            Attendance Status
          </label>
          <div className="flex flex-wrap gap-1.5">
            {Object.values(AttendanceStatus).map((st) => {
              const active = status === st;
              return (
                <button
                  key={st}
                  type="button"
                  onClick={() => setStatus(st)}
                  className={`px-3 py-1.5 rounded-lg border text-xs font-semibold transition-colors cursor-pointer whitespace-nowrap ${
                    active
                      ? 'bg-teal-700 text-white border-teal-700'
                      : 'bg-white text-slate-700 border-slate-200 hover:bg-slate-50'
                  }`}
                >
                  {ATTENDANCE_STATUS_META[st].label}
                </button>
              );
            })}
          </div>
        </div>

        <div className="grid grid-cols-2 gap-3">
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">
              Check-In Time (IST)
            </label>
            <div className="relative">
              <Clock className="w-3.5 h-3.5 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
              <input
                type="time"
                value={checkInTime}
                onChange={(e) => setCheckInTime(e.target.value)}
                className="w-full pl-8 pr-3 py-2 rounded-xl border border-slate-200 text-sm font-mono focus:outline-none focus:ring-2 focus:ring-teal-500/30 focus:border-teal-600"
              />
            </div>
          </div>
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">
              Check-Out Time (IST)
            </label>
            <div className="relative">
              <Clock className="w-3.5 h-3.5 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
              <input
                type="time"
                value={checkOutTime}
                onChange={(e) => setCheckOutTime(e.target.value)}
                className="w-full pl-8 pr-3 py-2 rounded-xl border border-slate-200 text-sm font-mono focus:outline-none focus:ring-2 focus:ring-teal-500/30 focus:border-teal-600"
              />
            </div>
          </div>
        </div>

        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Remarks</label>
          <input
            type="text"
            value={remarks}
            onChange={(e) => setRemarks(e.target.value)}
            placeholder="Shift notes, gate pass, or location note"
            className="w-full px-3 py-2 rounded-xl border border-slate-200 text-sm focus:outline-none focus:ring-2 focus:ring-teal-500/30 focus:border-teal-600"
          />
        </div>

        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">
            Audit Reason (required)
          </label>
          <input
            type="text"
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            placeholder="Reason for manual attendance change"
            className="w-full px-3 py-2 rounded-xl border border-slate-200 text-sm focus:outline-none focus:ring-2 focus:ring-teal-500/30 focus:border-teal-600"
          />
        </div>

        <FeedbackBanner feedback={feedback} />

        <div className="flex items-center justify-end gap-2 pt-1">
          <button
            type="button"
            disabled={busy}
            onClick={onClose}
            className="px-4 py-2 rounded-xl border border-slate-200 text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer"
          >
            Cancel
          </button>
          <button
            type="button"
            disabled={busy}
            onClick={() => void submitSave()}
            className="px-4 py-2 rounded-xl bg-teal-700 text-white text-xs font-semibold hover:bg-teal-800 disabled:opacity-60 cursor-pointer whitespace-nowrap"
          >
            {busy ? 'Saving...' : 'Save Changes'}
          </button>
        </div>
      </div>
    </ModalShell>
  );
};

export const RealtimeGuideModal: React.FC<{ onClose: () => void }> = ({ onClose }) => {
  return (
    <ModalShell
      title="Supabase Realtime Live Monitor"
      subtitle="Phoenix Channels WebSocket Setup"
      onClose={onClose}
      maxWidthClass="max-w-md"
    >
      <div className="space-y-3 text-xs text-slate-600 leading-relaxed">
        <div className="flex items-center gap-2 text-teal-800 font-semibold">
          <Radio className="w-4 h-4" />
          Live Postgres Change Streaming
        </div>
        <p>
          The monitor listens to live INSERT, UPDATE, and DELETE events on{' '}
          <code className="font-mono bg-slate-100 px-1 py-0.5 rounded">attendance</code> and{' '}
          <code className="font-mono bg-slate-100 px-1 py-0.5 rounded">employees</code> via
          Supabase Realtime.
        </p>
        <p>
          If the connection indicator shows Error or Offline, ensure your Supabase publication{' '}
          <code className="font-mono bg-slate-100 px-1 py-0.5 rounded">supabase_realtime</code>{' '}
          includes the attendance and community tables, or click Refresh to sync manually.
        </p>
      </div>
    </ModalShell>
  );
};
