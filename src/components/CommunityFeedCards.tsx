import React from 'react';
import {
  Ban,
  CalendarClock,
  CheckCheck,
  Download,
  Eye,
  FileText,
  Image as ImageIcon,
  Mail,
  Megaphone,
  Pin,
  Trash2,
} from 'lucide-react';
import type {
  Announcement,
  AnnouncementRead,
  CommunityMessage,
  PersonalMessage,
} from '../types/community';
import { formatDateTimeIST, formatRemainingExpiry } from '../utils/timeAndGeo';

export const AttachmentChip: React.FC<{
  url?: string | null;
  name?: string | null;
  mime?: string | null;
  onOpen: (path: string, name: string) => void;
}> = ({ url, name, mime, onOpen }) => {
  if (!url) return null;
  const label = name || 'Attachment';
  const isImage = mime?.startsWith('image/');
  return (
    <button
      type="button"
      onClick={() => onOpen(url, label)}
      className="mt-2 inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg border border-slate-200 bg-slate-50 hover:bg-teal-50 hover:border-teal-200 text-xs font-medium text-slate-700 transition-colors cursor-pointer max-w-full"
    >
      {isImage ? (
        <ImageIcon className="w-3.5 h-3.5 text-teal-700 shrink-0" />
      ) : (
        <FileText className="w-3.5 h-3.5 text-teal-700 shrink-0" />
      )}
      <span className="truncate">{label}</span>
      <Download className="w-3 h-3 text-slate-400 shrink-0" />
    </button>
  );
};

export const StickyAnnouncementBanner: React.FC<{
  announcement: Announcement;
  onOpen: () => void;
}> = ({ announcement, onOpen }) => {
  return (
    <button
      type="button"
      onClick={onOpen}
      className="w-full text-left bg-teal-900 text-white rounded-xl px-4 py-2.5 flex items-center justify-between gap-3 hover:bg-teal-800 transition-colors cursor-pointer shadow-xs"
    >
      <div className="flex items-center gap-2.5 min-w-0">
        <span className="w-7 h-7 rounded-lg bg-teal-700/80 flex items-center justify-center shrink-0">
          <Megaphone className="w-4 h-4 text-teal-100" />
        </span>
        <div className="min-w-0">
          <div className="text-[11px] uppercase tracking-wider text-teal-200 font-semibold flex items-center gap-1">
            {announcement.is_pinned && <Pin className="w-3 h-3" />}
            Notice Board
          </div>
          <div className="text-xs font-bold truncate">{announcement.title}</div>
        </div>
      </div>
      <span className="text-[11px] font-semibold text-teal-200 whitespace-nowrap shrink-0">
        View →
      </span>
    </button>
  );
};

export const AnnouncementCard: React.FC<{
  announcement: Announcement;
  reads: AnnouncementRead[];
  totalStaffCount: number;
  currentEmployeeId: string;
  isAdmin: boolean;
  onAcknowledge: (announcementId: string) => void;
  onTogglePin: (announcement: Announcement) => void;
  onDelete: (announcement: Announcement) => void;
  onViewReads: (announcement: Announcement) => void;
  onOpenAttachment: (path: string, name: string) => void;
}> = ({
  announcement,
  reads,
  totalStaffCount,
  currentEmployeeId,
  isAdmin,
  onAcknowledge,
  onTogglePin,
  onDelete,
  onViewReads,
  onOpenAttachment,
}) => {
  const isAcked = reads.some((r) => r.employee_id === currentEmployeeId);
  const isScheduled =
    Boolean(announcement.scheduled_at) && Date.parse(announcement.scheduled_at!) > Date.now();

  return (
    <div
      className={`rounded-2xl border p-4 transition-colors ${
        announcement.is_pinned
          ? 'bg-amber-50/40 border-amber-200'
          : 'bg-white border-slate-200'
      }`}
    >
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0 flex-1">
          <div className="flex flex-wrap items-center gap-1.5 mb-1">
            <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md bg-teal-50 border border-teal-200 text-teal-800 text-[10px] font-bold uppercase tracking-wide">
              <Megaphone className="w-3 h-3" />
              Announcement
            </span>
            {announcement.is_pinned && (
              <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md bg-amber-100 text-amber-800 text-[10px] font-bold uppercase tracking-wide">
                <Pin className="w-3 h-3" />
                Pinned
              </span>
            )}
            {isScheduled && (
              <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md bg-slate-100 text-slate-700 text-[10px] font-semibold">
                <CalendarClock className="w-3 h-3" />
                Scheduled {formatDateTimeIST(announcement.scheduled_at)}
              </span>
            )}
          </div>
          <h4 className="text-sm font-bold text-slate-900">{announcement.title}</h4>
          <p className="text-xs text-slate-700 mt-1.5 whitespace-pre-wrap leading-relaxed">
            {announcement.body}
          </p>
          <AttachmentChip
            url={announcement.attachment_url}
            name={announcement.attachment_name}
            mime={announcement.attachment_mime}
            onOpen={onOpenAttachment}
          />
        </div>
      </div>

      <div className="mt-3 pt-2.5 border-t border-slate-100 flex flex-wrap items-center justify-between gap-2 text-[11px] text-slate-500">
        <div>
          By <span className="font-semibold text-slate-700">{announcement.author_name}</span> ·{' '}
          <span className="font-mono">{formatDateTimeIST(announcement.created_at)}</span>
        </div>

        <div className="flex flex-wrap items-center gap-1.5">
          {!isAcked ? (
            <button
              type="button"
              onClick={() => onAcknowledge(announcement.id)}
              className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-teal-700 text-white text-[11px] font-semibold hover:bg-teal-800 cursor-pointer whitespace-nowrap"
            >
              <CheckCheck className="w-3 h-3" />
              Acknowledge Read
            </button>
          ) : (
            <span className="inline-flex items-center gap-1 px-2 py-1 rounded-lg bg-emerald-50 text-emerald-700 border border-emerald-200 text-[11px] font-semibold">
              <CheckCheck className="w-3 h-3" />
              Acknowledged
            </span>
          )}

          {isAdmin && (
            <>
              <button
                type="button"
                onClick={() => onViewReads(announcement)}
                className="inline-flex items-center gap-1 px-2 py-1 rounded-lg border border-slate-200 bg-white text-slate-700 hover:bg-slate-50 text-[11px] font-medium cursor-pointer whitespace-nowrap"
              >
                <Eye className="w-3 h-3" />
                {reads.length}
                {totalStaffCount > 0 ? `/${totalStaffCount}` : ''}
              </button>
              <button
                type="button"
                onClick={() => onTogglePin(announcement)}
                className="p-1.5 rounded-lg border border-slate-200 bg-white text-slate-600 hover:bg-amber-50 hover:text-amber-700 cursor-pointer"
                title={announcement.is_pinned ? 'Unpin' : 'Pin'}
              >
                <Pin className="w-3.5 h-3.5" />
              </button>
              <button
                type="button"
                onClick={() => onDelete(announcement)}
                className="p-1.5 rounded-lg border border-slate-200 bg-white text-slate-600 hover:bg-red-50 hover:text-red-700 cursor-pointer"
                title="Delete announcement"
              >
                <Trash2 className="w-3.5 h-3.5" />
              </button>
            </>
          )}
        </div>
      </div>
    </div>
  );
};

export const CommunityMessageCard: React.FC<{
  message: CommunityMessage;
  isOwn: boolean;
  isAdmin: boolean;
  onTogglePin: (message: CommunityMessage) => void;
  onDelete: (message: CommunityMessage) => void;
  onBlockSender: (message: CommunityMessage) => void;
  onOpenAttachment: (path: string, name: string) => void;
}> = ({
  message,
  isOwn,
  isAdmin,
  onTogglePin,
  onDelete,
  onBlockSender,
  onOpenAttachment,
}) => {
  const isSenderAdmin =
    message.sender_role === 'admin' || message.sender_role === 'super_admin';
  const remaining = formatRemainingExpiry(message.expires_at);

  return (
    <div
      className={`rounded-2xl border p-3.5 ${
        message.is_pinned
          ? 'bg-teal-50/50 border-teal-200'
          : isOwn
            ? 'bg-slate-50 border-slate-200'
            : 'bg-white border-slate-200'
      }`}
    >
      <div className="flex items-start justify-between gap-2">
        <div className="flex flex-wrap items-center gap-1.5 min-w-0">
          <span className="text-xs font-bold text-slate-900">{message.sender_name}</span>
          <span className="text-[10px] font-mono px-1.5 py-0.5 rounded bg-slate-100 text-slate-600">
            {message.sender_code}
          </span>
          {isSenderAdmin && (
            <span className="text-[10px] font-bold px-1.5 py-0.5 rounded bg-teal-100 text-teal-800 uppercase">
              Admin
            </span>
          )}
          {message.is_pinned && (
            <span className="inline-flex items-center gap-0.5 text-[10px] font-bold px-1.5 py-0.5 rounded bg-amber-100 text-amber-800">
              <Pin className="w-2.5 h-2.5" />
              Pinned
            </span>
          )}
        </div>
        <div className="text-[10px] font-mono text-slate-400 whitespace-nowrap shrink-0">
          {formatDateTimeIST(message.created_at)}
        </div>
      </div>

      {message.content && (
        <p className="text-xs text-slate-700 mt-1.5 whitespace-pre-wrap leading-relaxed">
          {message.content}
        </p>
      )}

      <AttachmentChip
        url={message.attachment_url}
        name={message.attachment_name}
        mime={message.attachment_mime}
        onOpen={onOpenAttachment}
      />

      <div className="mt-2 flex items-center justify-between gap-2 text-[10px] text-slate-400">
        <span className="font-mono">{remaining ? `Expires: ${remaining}` : ''}</span>
        {(isAdmin || isOwn) && (
          <div className="flex items-center gap-1">
            {isAdmin && (
              <>
                <button
                  type="button"
                  onClick={() => onTogglePin(message)}
                  className="p-1 rounded hover:bg-amber-50 text-slate-500 hover:text-amber-700 cursor-pointer"
                  title={message.is_pinned ? 'Unpin' : 'Pin'}
                >
                  <Pin className="w-3 h-3" />
                </button>
                {!isOwn && (
                  <button
                    type="button"
                    onClick={() => onBlockSender(message)}
                    className="p-1 rounded hover:bg-red-50 text-slate-500 hover:text-red-700 cursor-pointer"
                    title="Block sender"
                  >
                    <Ban className="w-3 h-3" />
                  </button>
                )}
              </>
            )}
            <button
              type="button"
              onClick={() => onDelete(message)}
              className="p-1 rounded hover:bg-red-50 text-slate-500 hover:text-red-700 cursor-pointer"
              title="Delete message"
              aria-label="Delete message"
            >
              <Trash2 className="w-3 h-3" />
            </button>
          </div>
        )}
      </div>
    </div>
  );
};

export const PersonalDmCard: React.FC<{
  dm: PersonalMessage;
  currentEmployeeId: string;
  canDelete?: boolean;
  onMarkRead: (id: string) => void;
  onDelete?: (dm: PersonalMessage) => void;
  onOpenAttachment: (path: string, name: string) => void;
}> = ({ dm, currentEmployeeId, canDelete = false, onMarkRead, onDelete, onOpenAttachment }) => {
  const isIncoming = dm.recipient_id === currentEmployeeId;
  return (
    <div
      className={`rounded-2xl border p-4 ${
        isIncoming && !dm.is_read
          ? 'bg-teal-50/60 border-teal-300'
          : 'bg-white border-slate-200'
      }`}
    >
      <div className="flex items-start justify-between gap-2">
        <div className="flex items-center gap-2 min-w-0">
          <span className="w-7 h-7 rounded-lg bg-teal-50 border border-teal-200 text-teal-700 flex items-center justify-center shrink-0">
            <Mail className="w-3.5 h-3.5" />
          </span>
          <div className="min-w-0">
            <div className="text-xs font-bold text-slate-900 truncate">
              {isIncoming ? `From ${dm.sender_name}` : `To ${dm.recipient_name}`}
            </div>
            <div className="text-[11px] font-mono text-slate-500">
              {formatDateTimeIST(dm.created_at)}
            </div>
          </div>
        </div>

        <div className="flex items-center gap-1.5 shrink-0">
          {isIncoming && !dm.is_read ? (
            <button
              type="button"
              onClick={() => onMarkRead(dm.id)}
              className="px-2.5 py-1 rounded-lg bg-teal-700 text-white text-[11px] font-semibold hover:bg-teal-800 cursor-pointer whitespace-nowrap"
            >
              Mark Read
            </button>
          ) : (
            <span className="text-[10px] font-semibold px-2 py-0.5 rounded bg-slate-100 text-slate-600">
              {dm.is_read ? 'Read' : 'Sent'}
            </span>
          )}
          {canDelete && onDelete && (
            <button
              type="button"
              onClick={() => onDelete(dm)}
              className="p-1.5 rounded-lg border border-slate-200 bg-white text-slate-500 hover:bg-red-50 hover:text-red-700 hover:border-red-200 transition-colors cursor-pointer"
              title="Delete direct message"
              aria-label="Delete direct message"
            >
              <Trash2 className="w-3.5 h-3.5" />
            </button>
          )}
        </div>
      </div>

      {dm.content && (
        <p className="text-xs text-slate-700 mt-2.5 whitespace-pre-wrap leading-relaxed">
          {dm.content}
        </p>
      )}
      <AttachmentChip
        url={dm.attachment_url}
        name={dm.attachment_name}
        mime={dm.attachment_mime}
        onOpen={onOpenAttachment}
      />
    </div>
  );
};
