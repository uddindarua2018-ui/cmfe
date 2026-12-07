import React, { useState } from 'react';
import {
  Ban,
  CalendarClock,
  CheckCheck,
  Copy,
  Paperclip,
  Pin,
  ScrollText,
  Send,
  ShieldAlert,
  Unlock,
} from 'lucide-react';
import type { Employee } from '../types/attendance';
import type {
  AdminAuditLog,
  Announcement,
  AnnouncementRead,
  BlockedUser,
  PendingAttachment,
} from '../types/community';
import { combineDateAndTimeToISO, formatDateTimeIST, getTodayISO } from '../utils/timeAndGeo';
import { ModalShell } from './CommonComponents';

export const MAX_ATTACHMENT_BYTES = 8 * 1024 * 1024;

export async function fileToPendingAttachment(file: File): Promise<PendingAttachment> {
  if (file.size > MAX_ATTACHMENT_BYTES) {
    throw new Error('Attachment exceeds 8 MB limit.');
  }
  return {
    fileName: file.name,
    mimeType: file.type || 'application/octet-stream',
    blob: file,
    sizeBytes: file.size,
  };
}

export const AnnouncementAcknowledgeModal: React.FC<{
  announcement: Announcement;
  onAcknowledge: () => void;
  onDismiss: () => void;
}> = ({ announcement, onAcknowledge, onDismiss }) => {
  return (
    <ModalShell
      title="Mandatory Announcement Notice"
      subtitle={`Posted by ${announcement.author_name} · ${formatDateTimeIST(announcement.created_at)}`}
      onClose={onDismiss}
      maxWidthClass="max-w-md"
    >
      <div className="space-y-4">
        <div className="rounded-xl border border-teal-200 bg-teal-50/70 p-4">
          <h4 className="text-sm font-bold text-slate-900">{announcement.title}</h4>
          <p className="text-xs text-slate-700 mt-2 whitespace-pre-wrap leading-relaxed">
            {announcement.body}
          </p>
        </div>

        <p className="text-[11px] text-slate-500">
          Please acknowledge reading this announcement before posting in community chat.
        </p>

        <div className="flex items-center justify-end gap-2">
          <button
            type="button"
            onClick={onDismiss}
            className="px-3 py-2 rounded-xl border border-slate-200 text-xs font-semibold text-slate-600 hover:bg-slate-50 cursor-pointer"
          >
            Later
          </button>
          <button
            type="button"
            onClick={onAcknowledge}
            className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-teal-700 text-white text-xs font-semibold hover:bg-teal-800 cursor-pointer whitespace-nowrap"
          >
            <CheckCheck className="w-3.5 h-3.5" />
            I Have Read & Acknowledge
          </button>
        </div>
      </div>
    </ModalShell>
  );
};

export const CreateAnnouncementModal: React.FC<{
  sending: boolean;
  onClose: () => void;
  onSubmit: (params: {
    title: string;
    body: string;
    isPinned: boolean;
    scheduledAtIso: string | null;
    attachment: PendingAttachment | null;
  }) => Promise<boolean>;
}> = ({ sending, onClose, onSubmit }) => {
  const [title, setTitle] = useState('');
  const [body, setBody] = useState('');
  const [isPinned, setIsPinned] = useState(true);
  const [enableSchedule, setEnableSchedule] = useState(false);
  const [schedDate, setSchedDate] = useState(getTodayISO());
  const [schedTime, setSchedTime] = useState('09:00');
  const [attachment, setAttachment] = useState<PendingAttachment | null>(null);
  const [localError, setLocalError] = useState<string | null>(null);

  const handleFileChange = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setLocalError(null);
    try {
      const pending = await fileToPendingAttachment(file);
      setAttachment(pending);
    } catch (err) {
      setLocalError(err instanceof Error ? err.message : 'Invalid attachment.');
    }
  };

  const handlePublish = async () => {
    setLocalError(null);
    if (!title.trim() || !body.trim()) {
      setLocalError('Title and announcement message are required.');
      return;
    }
    let scheduledAtIso: string | null = null;
    if (enableSchedule) {
      scheduledAtIso = combineDateAndTimeToISO(schedDate, schedTime);
      if (!scheduledAtIso) {
        setLocalError('Enter a valid schedule date and IST time.');
        return;
      }
    }
    const ok = await onSubmit({
      title,
      body,
      isPinned,
      scheduledAtIso,
      attachment,
    });
    if (ok) onClose();
  };

  return (
    <ModalShell
      title="New Announcement"
      subtitle="Broadcast notice to all staff"
      onClose={sending ? () => {} : onClose}
      maxWidthClass="max-w-lg"
    >
      <div className="space-y-3.5">
        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Title</label>
          <input
            type="text"
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            placeholder="e.g., Shift Timing Update"
            className="w-full px-3 py-2 rounded-xl border border-slate-200 text-sm focus:outline-none focus:ring-2 focus:ring-teal-500/30 focus:border-teal-600"
          />
        </div>

        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Message</label>
          <textarea
            rows={4}
            value={body}
            onChange={(e) => setBody(e.target.value)}
            placeholder="Write your announcement clearly for all staff members..."
            className="w-full px-3 py-2 rounded-xl border border-slate-200 text-sm focus:outline-none focus:ring-2 focus:ring-teal-500/30 focus:border-teal-600"
          />
        </div>

        <div className="flex flex-wrap items-center gap-4">
          <label className="inline-flex items-center gap-2 text-xs font-medium text-slate-700 cursor-pointer">
            <input
              type="checkbox"
              checked={isPinned}
              onChange={(e) => setIsPinned(e.target.checked)}
              className="rounded border-slate-300 text-teal-700 focus:ring-teal-600"
            />
            <Pin className="w-3.5 h-3.5 text-amber-600" />
            Pin to top notice board
          </label>

          <label className="inline-flex items-center gap-2 text-xs font-medium text-slate-700 cursor-pointer">
            <input
              type="checkbox"
              checked={enableSchedule}
              onChange={(e) => setEnableSchedule(e.target.checked)}
              className="rounded border-slate-300 text-teal-700 focus:ring-teal-600"
            />
            <CalendarClock className="w-3.5 h-3.5 text-teal-700" />
            Schedule publish (IST)
          </label>
        </div>

        {enableSchedule && (
          <div className="grid grid-cols-2 gap-3 bg-slate-50 border border-slate-200 rounded-xl p-3">
            <div>
              <label className="block text-[11px] font-semibold text-slate-600 mb-1">Date</label>
              <input
                type="date"
                value={schedDate}
                onChange={(e) => setSchedDate(e.target.value)}
                className="w-full px-2.5 py-1.5 rounded-lg border border-slate-200 bg-white text-xs font-mono"
              />
            </div>
            <div>
              <label className="block text-[11px] font-semibold text-slate-600 mb-1">
                Time (IST)
              </label>
              <input
                type="time"
                value={schedTime}
                onChange={(e) => setSchedTime(e.target.value)}
                className="w-full px-2.5 py-1.5 rounded-lg border border-slate-200 bg-white text-xs font-mono"
              />
            </div>
          </div>
        )}

        <div className="flex items-center justify-between gap-2 bg-slate-50 border border-slate-200 rounded-xl px-3 py-2">
          <label className="inline-flex items-center gap-1.5 text-xs font-semibold text-teal-800 cursor-pointer">
            <Paperclip className="w-3.5 h-3.5" />
            <span>{attachment ? attachment.fileName : 'Attach document / image (max 8MB)'}</span>
            <input type="file" className="hidden" onChange={(e) => void handleFileChange(e)} />
          </label>
          {attachment && (
            <button
              type="button"
              onClick={() => setAttachment(null)}
              className="text-[11px] text-red-600 font-semibold cursor-pointer"
            >
              Remove
            </button>
          )}
        </div>

        {localError && (
          <div className="text-xs text-red-700 bg-red-50 border border-red-200 rounded-xl px-3 py-2">
            {localError}
          </div>
        )}

        <div className="flex items-center justify-end gap-2 pt-1">
          <button
            type="button"
            disabled={sending}
            onClick={onClose}
            className="px-4 py-2 rounded-xl border border-slate-200 text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer"
          >
            Cancel
          </button>
          <button
            type="button"
            disabled={sending}
            onClick={() => void handlePublish()}
            className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-teal-700 text-white text-xs font-semibold hover:bg-teal-800 disabled:opacity-60 cursor-pointer whitespace-nowrap"
          >
            <Send className="w-3.5 h-3.5" />
            {sending ? 'Publishing...' : enableSchedule ? 'Schedule Announcement' : 'Publish Now'}
          </button>
        </div>
      </div>
    </ModalShell>
  );
};

export const ReadReceiptsModal: React.FC<{
  announcement: Announcement;
  reads: AnnouncementRead[];
  employees: Employee[];
  onClose: () => void;
}> = ({ announcement, reads, employees, onClose }) => {
  const readSet = new Set(reads.map((r) => r.employee_id));
  const activeEmployees = employees.filter((e) => e.is_active);
  const pending = activeEmployees.filter((e) => !readSet.has(e.id));

  return (
    <ModalShell
      title="Announcement Read Receipts"
      subtitle={announcement.title}
      onClose={onClose}
      maxWidthClass="max-w-lg"
    >
      <div className="space-y-4">
        <div className="grid grid-cols-2 gap-3 text-center">
          <div className="rounded-xl bg-emerald-50 border border-emerald-200 p-3">
            <div className="text-lg font-bold font-mono text-emerald-700">{reads.length}</div>
            <div className="text-[11px] font-semibold text-emerald-800">Acknowledged</div>
          </div>
          <div className="rounded-xl bg-amber-50 border border-amber-200 p-3">
            <div className="text-lg font-bold font-mono text-amber-800">{pending.length}</div>
            <div className="text-[11px] font-semibold text-amber-800">Pending Read</div>
          </div>
        </div>

        <div className="space-y-2 max-h-64 overflow-y-auto">
          {reads.map((r) => (
            <div
              key={`${r.announcement_id}-${r.employee_id}`}
              className="flex items-center justify-between px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs"
            >
              <div>
                <span className="font-semibold text-slate-900">{r.employee_name}</span>{' '}
                <span className="font-mono text-slate-500">({r.employee_code})</span>
              </div>
              <span className="font-mono text-[11px] text-emerald-700">
                {formatDateTimeIST(r.read_at)}
              </span>
            </div>
          ))}
          {pending.map((e) => (
            <div
              key={e.id}
              className="flex items-center justify-between px-3 py-2 rounded-xl border border-dashed border-slate-200 bg-slate-50 text-xs"
            >
              <div>
                <span className="font-medium text-slate-700">{e.full_name}</span>{' '}
                <span className="font-mono text-slate-400">({e.employee_code})</span>
              </div>
              <span className="text-[11px] font-semibold text-amber-700">Unread</span>
            </div>
          ))}
        </div>
      </div>
    </ModalShell>
  );
};

export const SendPersonalDmModal: React.FC<{
  employees: Employee[];
  currentEmployeeId: string;
  sending: boolean;
  onClose: () => void;
  onSend: (params: {
    recipient: Employee;
    content: string;
    attachment: PendingAttachment | null;
  }) => Promise<boolean>;
}> = ({ employees, currentEmployeeId, sending, onClose, onSend }) => {
  const candidates = employees.filter((e) => e.is_active && e.id !== currentEmployeeId);
  const [selectedId, setSelectedId] = useState(candidates[0]?.id || '');
  const [content, setContent] = useState('');
  const [attachment, setAttachment] = useState<PendingAttachment | null>(null);
  const [localError, setLocalError] = useState<string | null>(null);

  const handleFileChange = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setLocalError(null);
    try {
      setAttachment(await fileToPendingAttachment(file));
    } catch (err) {
      setLocalError(err instanceof Error ? err.message : 'Invalid file.');
    }
  };

  const handleSubmit = async () => {
    setLocalError(null);
    const recipient = candidates.find((c) => c.id === selectedId);
    if (!recipient) {
      setLocalError('Select a recipient employee.');
      return;
    }
    if (!content.trim() && !attachment) {
      setLocalError('Enter a message or attach a file.');
      return;
    }
    const ok = await onSend({ recipient, content, attachment });
    if (ok) onClose();
  };

  return (
    <ModalShell
      title="Send Personal Direct Message"
      subtitle="Private admin-to-employee dispatch"
      onClose={sending ? () => {} : onClose}
      maxWidthClass="max-w-md"
    >
      <div className="space-y-3.5">
        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Recipient</label>
          <select
            value={selectedId}
            onChange={(e) => setSelectedId(e.target.value)}
            className="w-full px-3 py-2 rounded-xl border border-slate-200 text-sm bg-white focus:outline-none focus:ring-2 focus:ring-teal-500/30 focus:border-teal-600"
          >
            {candidates.map((emp) => (
              <option key={emp.id} value={emp.id}>
                {emp.full_name} ({emp.employee_code})
              </option>
            ))}
          </select>
        </div>

        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Message</label>
          <textarea
            rows={4}
            value={content}
            onChange={(e) => setContent(e.target.value)}
            placeholder="Write a private message or payroll/shift clarification..."
            className="w-full px-3 py-2 rounded-xl border border-slate-200 text-sm focus:outline-none focus:ring-2 focus:ring-teal-500/30 focus:border-teal-600"
          />
        </div>

        <div className="flex items-center justify-between gap-2 bg-slate-50 border border-slate-200 rounded-xl px-3 py-2">
          <label className="inline-flex items-center gap-1.5 text-xs font-semibold text-teal-800 cursor-pointer">
            <Paperclip className="w-3.5 h-3.5" />
            <span>{attachment ? attachment.fileName : 'Attach document / image (max 8MB)'}</span>
            <input type="file" className="hidden" onChange={(e) => void handleFileChange(e)} />
          </label>
          {attachment && (
            <button
              type="button"
              onClick={() => setAttachment(null)}
              className="text-[11px] text-red-600 font-semibold cursor-pointer"
            >
              Remove
            </button>
          )}
        </div>

        {localError && (
          <div className="text-xs text-red-700 bg-red-50 border border-red-200 rounded-xl px-3 py-2">
            {localError}
          </div>
        )}

        <div className="flex items-center justify-end gap-2 pt-1">
          <button
            type="button"
            disabled={sending}
            onClick={onClose}
            className="px-4 py-2 rounded-xl border border-slate-200 text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer"
          >
            Cancel
          </button>
          <button
            type="button"
            disabled={sending}
            onClick={() => void handleSubmit()}
            className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-teal-700 text-white text-xs font-semibold hover:bg-teal-800 disabled:opacity-60 cursor-pointer whitespace-nowrap"
          >
            <Send className="w-3.5 h-3.5" />
            {sending ? 'Sending...' : 'Send DM'}
          </button>
        </div>
      </div>
    </ModalShell>
  );
};

export const BlockedUsersModal: React.FC<{
  blockedUsers: BlockedUser[];
  employees: Employee[];
  currentEmployeeId: string;
  onBlock: (target: Employee, reason: string | null) => void;
  onUnblock: (employeeId: string, employeeName: string) => void;
  onClose: () => void;
}> = ({ blockedUsers, employees, currentEmployeeId, onBlock, onUnblock, onClose }) => {
  const blockedIds = new Set(blockedUsers.map((b) => b.employee_id));
  const blockable = employees.filter(
    (e) => e.is_active && e.id !== currentEmployeeId && !blockedIds.has(e.id),
  );
  const [targetId, setTargetId] = useState(blockable[0]?.id || '');
  const [reason, setReason] = useState('');

  return (
    <ModalShell
      title="Chat Moderation & Blocked Staff"
      subtitle={`${blockedUsers.length} currently restricted`}
      onClose={onClose}
      maxWidthClass="max-w-lg"
    >
      <div className="space-y-4">
        {blockable.length > 0 && (
          <div className="bg-slate-50 border border-slate-200 rounded-xl p-3 space-y-2.5">
            <div className="text-xs font-semibold text-slate-800">Block Staff From Community Chat</div>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
              <select
                value={targetId}
                onChange={(e) => setTargetId(e.target.value)}
                className="px-2.5 py-2 rounded-lg border border-slate-200 bg-white text-xs"
              >
                {blockable.map((e) => (
                  <option key={e.id} value={e.id}>
                    {e.full_name} ({e.employee_code})
                  </option>
                ))}
              </select>
              <input
                type="text"
                value={reason}
                onChange={(e) => setReason(e.target.value)}
                placeholder="Reason (optional)"
                className="px-2.5 py-2 rounded-lg border border-slate-200 bg-white text-xs"
              />
            </div>
            <button
              type="button"
              onClick={() => {
                const target = blockable.find((e) => e.id === targetId);
                if (target) {
                  onBlock(target, reason.trim() || null);
                  setReason('');
                }
              }}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-red-600 text-white text-xs font-semibold hover:bg-red-700 cursor-pointer"
            >
              <Ban className="w-3.5 h-3.5" />
              Block Selected User
            </button>
          </div>
        )}

        <div className="space-y-2 max-h-64 overflow-y-auto">
          {blockedUsers.length === 0 ? (
            <div className="text-center py-6 text-xs text-slate-400">No blocked users.</div>
          ) : (
            blockedUsers.map((b) => (
              <div
                key={b.employee_id}
                className="flex items-center justify-between gap-3 px-3 py-2.5 rounded-xl border border-red-200 bg-red-50/40 text-xs"
              >
                <div className="min-w-0">
                  <div className="font-bold text-slate-900">{b.employee_name}</div>
                  <div className="text-[11px] text-slate-600">
                    Blocked by {b.blocked_by_name} · {formatDateTimeIST(b.blocked_at)}
                  </div>
                  {b.reason && <div className="text-[11px] text-red-700 mt-0.5">{b.reason}</div>}
                </div>
                <button
                  type="button"
                  onClick={() => onUnblock(b.employee_id, b.employee_name)}
                  className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg border border-emerald-200 bg-emerald-50 text-emerald-700 font-semibold hover:bg-emerald-100 cursor-pointer whitespace-nowrap"
                >
                  <Unlock className="w-3 h-3" />
                  Unblock
                </button>
              </div>
            ))
          )}
        </div>
      </div>
    </ModalShell>
  );
};

export const AdminAuditLogModal: React.FC<{
  logs: AdminAuditLog[];
  onRefresh: () => void;
  onClose: () => void;
}> = ({ logs, onRefresh, onClose }) => {
  return (
    <ModalShell
      title="Community & Admin Audit Logs"
      subtitle="Recent moderation & broadcast events"
      onClose={onClose}
      maxWidthClass="max-w-lg"
    >
      <div className="space-y-3">
        <div className="flex justify-end">
          <button
            type="button"
            onClick={onRefresh}
            className="text-xs font-semibold text-teal-700 hover:text-teal-900 cursor-pointer"
          >
            Refresh Logs
          </button>
        </div>
        <div className="space-y-2 max-h-80 overflow-y-auto">
          {logs.length === 0 ? (
            <div className="text-center py-6 text-xs text-slate-400">No audit entries recorded.</div>
          ) : (
            logs.map((log, idx) => (
              <div
                key={log.id || `${log.created_at}-${idx}`}
                className="rounded-xl border border-slate-200 bg-slate-50 p-3 text-xs space-y-1"
              >
                <div className="flex items-center justify-between gap-2">
                  <span className="inline-flex items-center gap-1 font-mono font-bold text-teal-800">
                    <ScrollText className="w-3 h-3" />
                    {log.action}
                  </span>
                  <span className="font-mono text-[10px] text-slate-500">
                    {formatDateTimeIST(log.created_at)}
                  </span>
                </div>
                <div className="text-slate-700">{log.details}</div>
                <div className="text-[10px] text-slate-500">Admin: {log.admin_name}</div>
              </div>
            ))
          )}
        </div>
      </div>
    </ModalShell>
  );
};

export const CommunitySqlGuideModal: React.FC<{ onClose: () => void }> = ({ onClose }) => {
  const [copied, setCopied] = useState(false);
  const snippet =
    '-- Run supabase_community_schema.sql in your Supabase SQL Editor to enable Announcements, Community Chat, Personal DMs, and Moderation.';

  const handleCopy = () => {
    void navigator.clipboard?.writeText(snippet);
    setCopied(true);
    window.setTimeout(() => setCopied(false), 2000);
  };

  return (
    <ModalShell
      title="Community Schema Setup Required"
      subtitle="Missing Community & Announcement tables"
      onClose={onClose}
      maxWidthClass="max-w-md"
    >
      <div className="space-y-3 text-xs text-slate-600 leading-relaxed">
        <div className="flex items-center gap-2 text-amber-800 font-semibold">
          <ShieldAlert className="w-4 h-4" />
          Database Tables Not Found
        </div>
        <p>
          Run <code className="font-mono bg-slate-100 px-1 py-0.5 rounded">supabase_community_schema.sql</code>{' '}
          in your Supabase SQL Editor to create{' '}
          <code className="font-mono bg-slate-100 px-1 py-0.5 rounded">announcements</code>,{' '}
          <code className="font-mono bg-slate-100 px-1 py-0.5 rounded">community_messages</code>,{' '}
          <code className="font-mono bg-slate-100 px-1 py-0.5 rounded">personal_messages</code>, and{' '}
          the <code className="font-mono bg-slate-100 px-1 py-0.5 rounded">community-files</code>{' '}
          storage bucket.
        </p>
        <button
          type="button"
          onClick={handleCopy}
          className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-slate-200 bg-slate-50 text-xs font-semibold text-slate-700 hover:bg-slate-100 cursor-pointer"
        >
          <Copy className="w-3.5 h-3.5" />
          {copied ? 'Copied note!' : 'Copy Setup Note'}
        </button>
      </div>
    </ModalShell>
  );
};
