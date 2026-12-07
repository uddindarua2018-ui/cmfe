import React, { useMemo, useState } from 'react';
import {
  Ban,
  Clock,
  HelpCircle,
  MailPlus,
  Megaphone,
  Paperclip,
  ScrollText,
  Send,
  Trash2,
} from 'lucide-react';
import { EmptyStateCard, FeedbackBanner, ModalShell } from '../components/CommonComponents';
import {
  AnnouncementCard,
  CommunityMessageCard,
  PersonalDmCard,
  StickyAnnouncementBanner,
} from '../components/CommunityFeedCards';
import {
  AdminAuditLogModal,
  AnnouncementAcknowledgeModal,
  BlockedUsersModal,
  CommunitySqlGuideModal,
  CreateAnnouncementModal,
  fileToPendingAttachment,
  ReadReceiptsModal,
  SendPersonalDmModal,
} from '../components/CommunityModals';
import {
  getActiveCommunityMessages,
  getPinnedCommunityMessages,
  getPublishedAnnouncements,
  getScheduledAnnouncements,
  getStickyAnnouncement,
  getUnacknowledgedAnnouncements,
  getUnreadPersonalDmsCount,
  isCommunityUserBlocked,
  useApp,
} from '../context/AppContext';
import { communityRepo } from '../services/communityRepo';
import { isEmployeeAdmin } from '../types/attendance';
import {
  COMMUNITY_FEED_LABELS,
  CommunityFeedFilter,
  type Announcement,
  type CommunityMessage,
  type PendingAttachment,
  type PersonalMessage,
  type UnifiedFeedEntry,
} from '../types/community';
import { parseEpochMillis } from '../utils/timeAndGeo';

type DeleteConfirmTarget =
  | { kind: 'message'; item: CommunityMessage }
  | { kind: 'dm'; item: PersonalMessage };

export const CommunityScreen: React.FC = () => {
  const {
    state,
    clearCommunityFeedback,
    dismissAcknowledgePopup,
    acknowledgeAnnouncement,
    sendCommunityMessage,
    postAnnouncement,
    toggleAnnouncementPin,
    deleteAnnouncement,
    toggleMessagePin,
    deleteMessage,
    blockUser,
    unblockUser,
    setExpiryHours,
    sendPersonalDm,
    markPersonalMessageRead,
    markAllUnreadDmsRead,
    deletePersonalDm,
    refreshAuditLogs,
  } = useApp();

  const emp = state.currentEmployee;
  const isAdmin = isEmployeeAdmin(emp);
  const comm = state.community;

  const [feedFilter, setFeedFilter] = useState<CommunityFeedFilter>(CommunityFeedFilter.UNIFIED);
  const [composerText, setComposerText] = useState('');
  const [composerAttachment, setComposerAttachment] = useState<PendingAttachment | null>(null);
  const [localError, setLocalError] = useState<string | null>(null);

  const [showCreateAnnouncement, setShowCreateAnnouncement] = useState(false);
  const [showSendDm, setShowSendDm] = useState(false);
  const [showBlockedUsers, setShowBlockedUsers] = useState(false);
  const [showAuditLogs, setShowAuditLogs] = useState(false);
  const [showSqlGuide, setShowSqlGuide] = useState(false);
  const [readReceiptsTarget, setReadReceiptsTarget] = useState<Announcement | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<DeleteConfirmTarget | null>(null);
  const [deleting, setDeleting] = useState(false);

  const nowMs = Date.now();
  const publishedAnnouncements = useMemo(
    () => getPublishedAnnouncements(comm, nowMs),
    [comm, nowMs],
  );
  const scheduledAnnouncements = useMemo(
    () => (isAdmin ? getScheduledAnnouncements(comm, nowMs) : []),
    [comm, isAdmin, nowMs],
  );
  const activeMessages = useMemo(() => getActiveCommunityMessages(comm, nowMs), [comm, nowMs]);
  const pinnedMessages = useMemo(() => getPinnedCommunityMessages(comm, nowMs), [comm, nowMs]);
  const stickyAnnouncement = useMemo(() => getStickyAnnouncement(comm, nowMs), [comm, nowMs]);

  const unacknowledged = useMemo(
    () => (emp ? getUnacknowledgedAnnouncements(comm, emp.id, nowMs) : []),
    [comm, emp, nowMs],
  );
  const popupAnnouncement = useMemo(
    () => unacknowledged.find((a) => !comm.dismissedPopupIds.includes(a.id)) ?? null,
    [comm.dismissedPopupIds, unacknowledged],
  );

  const isBlocked = emp ? isCommunityUserBlocked(comm, emp.id) : false;
  const unreadDmCount = emp ? getUnreadPersonalDmsCount(comm, emp.id) : 0;

  const unifiedEntries = useMemo<UnifiedFeedEntry[]>(() => {
    const entries: UnifiedFeedEntry[] = [
      ...publishedAnnouncements.map((a) => ({
        kind: 'announcement' as const,
        entryKey: `ann_${a.id}`,
        sortKeyMillis: parseEpochMillis(a.scheduled_at) ?? parseEpochMillis(a.created_at) ?? 0,
        announcement: a,
      })),
      ...activeMessages.map((m) => ({
        kind: 'message' as const,
        entryKey: `msg_${m.id}`,
        sortKeyMillis: parseEpochMillis(m.created_at) ?? 0,
        message: m,
      })),
    ];
    return entries.sort((a, b) => a.sortKeyMillis - b.sortKeyMillis);
  }, [activeMessages, publishedAnnouncements]);

  const handleOpenAttachment = async (path: string, fileName: string) => {
    try {
      const signed = await communityRepo.createSignedCommunityFileUrl(path, 300);
      if (!signed) {
        setLocalError('Could not generate attachment download link.');
        return;
      }
      const a = document.createElement('a');
      a.href = signed;
      a.download = fileName;
      a.rel = 'noopener noreferrer';
      a.target = '_blank';
      document.body.appendChild(a);
      a.click();
      document.body.removeChild(a);
    } catch {
      setLocalError('Failed to download attachment.');
    }
  };

  const handleComposerAttachment = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setLocalError(null);
    try {
      setComposerAttachment(await fileToPendingAttachment(file));
    } catch (err) {
      setLocalError(err instanceof Error ? err.message : 'Invalid file.');
    }
  };

  const handleSendChat = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!composerText.trim() && !(isAdmin && composerAttachment)) return;
    await sendCommunityMessage(composerText, isAdmin ? composerAttachment : null);
    setComposerText('');
    setComposerAttachment(null);
  };

  const handleConfirmDelete = async () => {
    if (!deleteTarget || deleting) return;
    setDeleting(true);
    try {
      if (deleteTarget.kind === 'message') {
        await deleteMessage(deleteTarget.item);
      } else {
        await deletePersonalDm(deleteTarget.item);
      }
      setDeleteTarget(null);
    } finally {
      setDeleting(false);
    }
  };

  if (!emp) return null;

  return (
    <div className="space-y-4">
      {comm.schemaMissing && (
        <div className="bg-amber-50 border border-amber-200 rounded-2xl p-4 flex flex-wrap items-center justify-between gap-3">
          <div className="text-xs text-amber-900">
            <strong>Community tables not detected.</strong> Run{' '}
            <code className="font-mono">supabase_community_schema.sql</code> to enable broadcasts &
            chat.
          </div>
          <button
            type="button"
            onClick={() => setShowSqlGuide(true)}
            className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg bg-amber-700 text-white text-xs font-semibold hover:bg-amber-800 cursor-pointer"
          >
            <HelpCircle className="w-3.5 h-3.5" />
            Setup Guide
          </button>
        </div>
      )}

      {stickyAnnouncement && (
        <StickyAnnouncementBanner
          announcement={stickyAnnouncement}
          onOpen={() => setFeedFilter(CommunityFeedFilter.ANNOUNCEMENTS)}
        />
      )}

      {/* Filter & Admin Action Bar */}
      <div className="bg-white border border-slate-200 rounded-2xl p-3.5 space-y-3 shadow-xs">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex flex-wrap items-center gap-1.5">
            {Object.values(CommunityFeedFilter).map((mode) => (
              <button
                key={mode}
                type="button"
                onClick={() => setFeedFilter(mode)}
                className={`px-3 py-1.5 rounded-xl border text-xs font-semibold cursor-pointer whitespace-nowrap inline-flex items-center gap-1.5 ${
                  feedFilter === mode
                    ? 'bg-teal-700 text-white border-teal-700'
                    : 'bg-white text-slate-700 border-slate-200 hover:bg-slate-50'
                }`}
              >
                <span>{COMMUNITY_FEED_LABELS[mode]}</span>
                {mode === CommunityFeedFilter.PERSONAL_DMS && unreadDmCount > 0 && (
                  <span className="px-1.5 py-0.2 rounded-full bg-red-600 text-white text-[10px] font-mono">
                    {unreadDmCount}
                  </span>
                )}
              </button>
            ))}
          </div>

          <div className="flex items-center gap-1.5 text-[11px] text-slate-500 font-mono">
            <Clock className="w-3.5 h-3.5 text-teal-700" />
            <span>Auto-expiry: {comm.chatSettings.expiry_hours}h</span>
            {isAdmin && (
              <button
                type="button"
                onClick={() => void setExpiryHours(comm.chatSettings.expiry_hours === 12 ? 24 : 12)}
                className="ml-1 px-2 py-0.5 rounded-md border border-slate-200 bg-slate-50 text-teal-800 font-semibold hover:bg-teal-50 cursor-pointer"
              >
                Switch to {comm.chatSettings.expiry_hours === 12 ? '24h' : '12h'}
              </button>
            )}
          </div>
        </div>

        {isAdmin && (
          <div className="flex flex-wrap items-center gap-2 pt-2 border-t border-slate-100">
            <button
              type="button"
              onClick={() => setShowCreateAnnouncement(true)}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-teal-700 text-white text-xs font-semibold hover:bg-teal-800 cursor-pointer whitespace-nowrap"
            >
              <Megaphone className="w-3.5 h-3.5" />
              New Announcement
            </button>
            <button
              type="button"
              onClick={() => setShowSendDm(true)}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border border-teal-200 bg-teal-50 text-teal-800 text-xs font-semibold hover:bg-teal-100 cursor-pointer whitespace-nowrap"
            >
              <MailPlus className="w-3.5 h-3.5" />
              Send Personal DM
            </button>
            <button
              type="button"
              onClick={() => setShowBlockedUsers(true)}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border border-slate-200 bg-white text-slate-700 text-xs font-semibold hover:bg-slate-50 cursor-pointer whitespace-nowrap"
            >
              <Ban className="w-3.5 h-3.5 text-red-600" />
              Blocked ({comm.blockedUsers.length})
            </button>
            <button
              type="button"
              onClick={() => {
                void refreshAuditLogs();
                setShowAuditLogs(true);
              }}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border border-slate-200 bg-white text-slate-700 text-xs font-semibold hover:bg-slate-50 cursor-pointer whitespace-nowrap"
            >
              <ScrollText className="w-3.5 h-3.5 text-slate-600" />
              Audit Logs
            </button>
          </div>
        )}

        <FeedbackBanner
          feedback={localError ? { text: localError, isError: true } : comm.feedback}
          onDismiss={() => {
            setLocalError(null);
            clearCommunityFeedback();
          }}
        />
      </div>

      {/* Feed Content */}
      {feedFilter === CommunityFeedFilter.UNIFIED && (
        <div className="space-y-3">
          {pinnedMessages.length > 0 && (
            <div className="space-y-2">
              <div className="text-[11px] font-bold uppercase tracking-wider text-teal-800 px-1">
                Pinned Community Messages
              </div>
              {pinnedMessages.map((msg) => (
                <CommunityMessageCard
                  key={`pin-${msg.id}`}
                  message={msg}
                  isOwn={msg.sender_id === emp.id}
                  isAdmin={isAdmin}
                  onTogglePin={(m) => void toggleMessagePin(m)}
                  onDelete={(m) => setDeleteTarget({ kind: 'message', item: m })}
                  onBlockSender={(m) => {
                    const target = state.allEmployees.find((e) => e.id === m.sender_id);
                    if (target) void blockUser(target, 'Moderated from community chat');
                  }}
                  onOpenAttachment={(p, n) => void handleOpenAttachment(p, n)}
                />
              ))}
            </div>
          )}

          {unifiedEntries.length === 0 ? (
            <EmptyStateCard
              title="No announcements or chat messages yet"
              subtitle="Official Contai Marine notices and staff messages appear here."
            />
          ) : (
            <div className="space-y-2.5">
              {unifiedEntries.map((entry) =>
                entry.kind === 'announcement' ? (
                  <AnnouncementCard
                    key={entry.entryKey}
                    announcement={entry.announcement}
                    reads={comm.announcementReads.filter(
                      (r) => r.announcement_id === entry.announcement.id,
                    )}
                    totalStaffCount={state.allEmployees.filter((e) => e.is_active).length}
                    currentEmployeeId={emp.id}
                    isAdmin={isAdmin}
                    onAcknowledge={(id) => void acknowledgeAnnouncement(id)}
                    onTogglePin={(a) => void toggleAnnouncementPin(a)}
                    onDelete={(a) => void deleteAnnouncement(a)}
                    onViewReads={(a) => setReadReceiptsTarget(a)}
                    onOpenAttachment={(p, n) => void handleOpenAttachment(p, n)}
                  />
                ) : (
                  <CommunityMessageCard
                    key={entry.entryKey}
                    message={entry.message}
                    isOwn={entry.message.sender_id === emp.id}
                    isAdmin={isAdmin}
                    onTogglePin={(m) => void toggleMessagePin(m)}
                    onDelete={(m) => setDeleteTarget({ kind: 'message', item: m })}
                    onBlockSender={(m) => {
                      const target = state.allEmployees.find((e) => e.id === m.sender_id);
                      if (target) void blockUser(target, 'Moderated from community chat');
                    }}
                    onOpenAttachment={(p, n) => void handleOpenAttachment(p, n)}
                  />
                ),
              )}
            </div>
          )}

          {/* Chat Composer */}
          <form
            onSubmit={(e) => void handleSendChat(e)}
            className="bg-white border border-slate-200 rounded-2xl p-3 space-y-2 shadow-xs"
          >
            {isBlocked ? (
              <div className="text-xs text-red-700 font-medium px-2 py-1">
                You are currently blocked from posting in community chat.
              </div>
            ) : unacknowledged.length > 0 ? (
              <div className="flex flex-wrap items-center justify-between gap-2 bg-amber-50 border border-amber-200 rounded-xl px-3 py-2 text-xs text-amber-900">
                <span>Acknowledge the latest announcement before posting in chat.</span>
                <button
                  type="button"
                  onClick={() => void acknowledgeAnnouncement(unacknowledged[0].id)}
                  className="px-2.5 py-1 rounded-lg bg-teal-700 text-white font-semibold cursor-pointer"
                >
                  Acknowledge Now
                </button>
              </div>
            ) : (
              <>
                {composerAttachment && (
                  <div className="flex items-center justify-between text-xs bg-teal-50 border border-teal-200 rounded-xl px-3 py-1.5">
                    <span className="font-medium text-teal-900 truncate">
                      {composerAttachment.fileName}
                    </span>
                    <button
                      type="button"
                      onClick={() => setComposerAttachment(null)}
                      className="text-red-600 font-semibold cursor-pointer"
                    >
                      Remove
                    </button>
                  </div>
                )}
                <div className="flex items-center gap-2">
                  {isAdmin && (
                    <label
                      className="p-2.5 rounded-xl border border-slate-200 text-slate-600 hover:bg-slate-50 cursor-pointer shrink-0"
                      title="Attach file (admin only)"
                    >
                      <Paperclip className="w-4 h-4" />
                      <input
                        type="file"
                        className="hidden"
                        onChange={(e) => void handleComposerAttachment(e)}
                      />
                    </label>
                  )}
                  <input
                    type="text"
                    value={composerText}
                    onChange={(e) => setComposerText(e.target.value)}
                    placeholder={`Message staff channel (auto-expires in ${comm.chatSettings.expiry_hours}h)...`}
                    className="flex-1 px-3.5 py-2 rounded-xl border border-slate-200 text-xs focus:outline-none focus:ring-2 focus:ring-teal-500/30 focus:border-teal-600"
                  />
                  <button
                    type="submit"
                    disabled={comm.sending}
                    className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-teal-700 text-white text-xs font-semibold hover:bg-teal-800 disabled:opacity-60 cursor-pointer whitespace-nowrap"
                  >
                    <Send className="w-3.5 h-3.5" />
                    Send
                  </button>
                </div>
              </>
            )}
          </form>
        </div>
      )}

      {feedFilter === CommunityFeedFilter.ANNOUNCEMENTS && (
        <div className="space-y-3">
          {scheduledAnnouncements.length > 0 && (
            <div className="space-y-2">
              <div className="text-[11px] font-bold uppercase tracking-wider text-slate-500 px-1">
                Scheduled Announcements (Admin Preview)
              </div>
              {scheduledAnnouncements.map((ann) => (
                <AnnouncementCard
                  key={ann.id}
                  announcement={ann}
                  reads={comm.announcementReads.filter((r) => r.announcement_id === ann.id)}
                  totalStaffCount={state.allEmployees.filter((e) => e.is_active).length}
                  currentEmployeeId={emp.id}
                  isAdmin={isAdmin}
                  onAcknowledge={(id) => void acknowledgeAnnouncement(id)}
                  onTogglePin={(a) => void toggleAnnouncementPin(a)}
                  onDelete={(a) => void deleteAnnouncement(a)}
                  onViewReads={(a) => setReadReceiptsTarget(a)}
                  onOpenAttachment={(p, n) => void handleOpenAttachment(p, n)}
                />
              ))}
            </div>
          )}

          {publishedAnnouncements.length === 0 ? (
            <EmptyStateCard
              icon={<Megaphone className="w-5 h-5" />}
              title="No announcements published"
              subtitle="Company notices and pinned HR circulars will appear here."
            />
          ) : (
            publishedAnnouncements.map((ann) => (
              <AnnouncementCard
                key={ann.id}
                announcement={ann}
                reads={comm.announcementReads.filter((r) => r.announcement_id === ann.id)}
                totalStaffCount={state.allEmployees.filter((e) => e.is_active).length}
                currentEmployeeId={emp.id}
                isAdmin={isAdmin}
                onAcknowledge={(id) => void acknowledgeAnnouncement(id)}
                onTogglePin={(a) => void toggleAnnouncementPin(a)}
                onDelete={(a) => void deleteAnnouncement(a)}
                onViewReads={(a) => setReadReceiptsTarget(a)}
                onOpenAttachment={(p, n) => void handleOpenAttachment(p, n)}
              />
            ))
          )}
        </div>
      )}

      {feedFilter === CommunityFeedFilter.PERSONAL_DMS && (
        <div className="space-y-3">
          {unreadDmCount > 0 && (
            <div className="flex justify-end">
              <button
                type="button"
                onClick={() => void markAllUnreadDmsRead()}
                className="px-3 py-1.5 rounded-xl border border-teal-200 bg-teal-50 text-teal-800 text-xs font-semibold hover:bg-teal-100 cursor-pointer"
              >
                Mark All Read ({unreadDmCount})
              </button>
            </div>
          )}

          {comm.personalMessages.length === 0 ? (
            <EmptyStateCard
              title="No personal messages"
              subtitle="Direct admin-to-employee messages appear here."
            />
          ) : (
            comm.personalMessages.map((dm) => (
              <PersonalDmCard
                key={dm.id}
                dm={dm}
                currentEmployeeId={emp.id}
                canDelete={isAdmin || dm.recipient_id === emp.id || dm.sender_id === emp.id}
                onMarkRead={(id) => void markPersonalMessageRead(id)}
                onDelete={(d) => setDeleteTarget({ kind: 'dm', item: d })}
                onOpenAttachment={(p, n) => void handleOpenAttachment(p, n)}
              />
            ))
          )}
        </div>
      )}

      {/* Modals */}
      {popupAnnouncement && (
        <AnnouncementAcknowledgeModal
          announcement={popupAnnouncement}
          onAcknowledge={() => void acknowledgeAnnouncement(popupAnnouncement.id)}
          onDismiss={() => dismissAcknowledgePopup(popupAnnouncement.id)}
        />
      )}

      {showCreateAnnouncement && (
        <CreateAnnouncementModal
          sending={comm.sending}
          onClose={() => setShowCreateAnnouncement(false)}
          onSubmit={postAnnouncement}
        />
      )}

      {readReceiptsTarget && (
        <ReadReceiptsModal
          announcement={readReceiptsTarget}
          reads={comm.announcementReads.filter((r) => r.announcement_id === readReceiptsTarget.id)}
          employees={state.allEmployees}
          onClose={() => setReadReceiptsTarget(null)}
        />
      )}

      {showSendDm && (
        <SendPersonalDmModal
          employees={state.allEmployees}
          currentEmployeeId={emp.id}
          sending={comm.sending}
          onClose={() => setShowSendDm(false)}
          onSend={sendPersonalDm}
        />
      )}

      {showBlockedUsers && (
        <BlockedUsersModal
          blockedUsers={comm.blockedUsers}
          employees={state.allEmployees}
          currentEmployeeId={emp.id}
          onBlock={(target, reason) => void blockUser(target, reason)}
          onUnblock={(id, name) => void unblockUser(id, name)}
          onClose={() => setShowBlockedUsers(false)}
        />
      )}

      {showAuditLogs && (
        <AdminAuditLogModal
          logs={comm.auditLogs}
          onRefresh={() => void refreshAuditLogs()}
          onClose={() => setShowAuditLogs(false)}
        />
      )}

      {showSqlGuide && <CommunitySqlGuideModal onClose={() => setShowSqlGuide(false)} />}

      {deleteTarget && (
        <ModalShell
          title={deleteTarget.kind === 'dm' ? 'Delete Direct Message?' : 'Delete Community Message?'}
          subtitle={
            deleteTarget.kind === 'dm'
              ? `From ${deleteTarget.item.sender_name} to ${deleteTarget.item.recipient_name}`
              : `Posted by ${deleteTarget.item.sender_name}`
          }
          onClose={() => {
            if (!deleting) setDeleteTarget(null);
          }}
          maxWidthClass="max-w-md"
        >
          <div className="space-y-4">
            <p className="text-xs text-slate-600 leading-relaxed">
              This will permanently remove the selected{' '}
              {deleteTarget.kind === 'dm' ? 'direct message' : 'message'} from the feed and
              database.
            </p>
            {(deleteTarget.item.content || deleteTarget.item.attachment_name) && (
              <div className="rounded-xl border border-slate-200 bg-slate-50 px-3.5 py-2.5 text-xs text-slate-700 whitespace-pre-wrap break-words max-h-36 overflow-y-auto">
                {deleteTarget.item.content ||
                  `Attachment: ${deleteTarget.item.attachment_name || 'File'}`}
              </div>
            )}
            <div className="flex items-center justify-end gap-2">
              <button
                type="button"
                disabled={deleting}
                onClick={() => setDeleteTarget(null)}
                className="px-3.5 py-2 rounded-xl border border-slate-200 text-xs font-semibold text-slate-600 hover:bg-slate-50 disabled:opacity-50 cursor-pointer"
              >
                Cancel
              </button>
              <button
                type="button"
                disabled={deleting}
                onClick={() => void handleConfirmDelete()}
                className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-red-600 text-white text-xs font-semibold hover:bg-red-700 disabled:opacity-60 cursor-pointer"
              >
                <Trash2 className="w-3.5 h-3.5" />
                {deleting ? 'Deleting...' : 'Delete'}
              </button>
            </div>
          </div>
        </ModalShell>
      )}
    </div>
  );
};
