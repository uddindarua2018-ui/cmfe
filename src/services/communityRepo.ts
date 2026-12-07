import type { Employee } from '../types/attendance';
import { isEmployeeAdmin } from '../types/attendance';
import type {
  AdminAuditLog,
  Announcement,
  AnnouncementRead,
  BlockedUser,
  ChatSettings,
  CommunityMessage,
  PersonalMessage,
} from '../types/community';
import { SupabaseError, supabaseClient } from './supabaseClient';

function encodeStoragePath(filePath: string): string {
  return filePath
    .split('/')
    .map((segment) => encodeURIComponent(segment))
    .join('/');
}

class CommunityRepository {
  // --- Announcements ---

  async fetchAnnouncements(isAdmin: boolean): Promise<Announcement[]> {
    const nowIso = new Date().toISOString();
    const resp = await supabaseClient.executeWithAuthRetry((config, token) => {
      const url = new URL(`${config.url}/rest/v1/announcements`);
      url.searchParams.set('select', '*');
      if (!isAdmin) {
        url.searchParams.set('or', `(scheduled_at.is.null,scheduled_at.lte.${nowIso})`);
      }
      url.searchParams.set('order', 'is_pinned.desc,created_at.desc');
      url.searchParams.set('limit', '100');
      return fetch(url.toString(), {
        headers: supabaseClient.buildHeaders(config, token),
      });
    });
    if (!resp.ok) {
      throw new SupabaseError(await supabaseClient.parseError(resp), resp.status);
    }
    return (await resp.json()) as Announcement[];
  }

  async createAnnouncement(params: {
    author: Employee;
    title: string;
    body: string;
    isPinned: boolean;
    scheduledAtIso?: string | null;
    attachmentUrl?: string | null;
    attachmentName?: string | null;
    attachmentMime?: string | null;
  }): Promise<Announcement> {
    const resp = await supabaseClient.executeWithAuthRetry((config, token) =>
      fetch(`${config.url}/rest/v1/announcements`, {
        method: 'POST',
        headers: supabaseClient.buildHeaders(config, token, {
          'Content-Type': 'application/json',
          Prefer: 'return=representation',
        }),
        body: JSON.stringify({
          title: params.title.trim(),
          body: params.body.trim(),
          author_id: params.author.id,
          author_name: params.author.full_name,
          is_pinned: params.isPinned,
          scheduled_at: params.scheduledAtIso?.trim() ? params.scheduledAtIso.trim() : null,
          attachment_url: params.attachmentUrl?.trim() ? params.attachmentUrl.trim() : null,
          attachment_name: params.attachmentName?.trim() ? params.attachmentName.trim() : null,
          attachment_mime: params.attachmentMime?.trim() ? params.attachmentMime.trim() : null,
        }),
      }),
    );
    if (!resp.ok) {
      throw new SupabaseError(await supabaseClient.parseError(resp), resp.status);
    }
    const createdList = (await resp.json()) as Announcement[];
    const created = createdList[0];
    if (!created) {
      throw new SupabaseError('Failed to create announcement.');
    }

    const action = params.scheduledAtIso?.trim() ? 'SCHEDULE_ANNOUNCEMENT' : 'POST_ANNOUNCEMENT';
    const details = params.scheduledAtIso?.trim()
      ? `Scheduled announcement "${created.title}" for ${params.scheduledAtIso}`
      : `Posted announcement "${created.title}"`;
    try {
      await this.insertAuditLog({
        admin: params.author,
        action,
        targetType: 'announcement',
        targetId: created.id,
        details,
      });
    } catch {
      // non-fatal
    }
    return created;
  }

  async setAnnouncementPinned(
    admin: Employee,
    announcement: Announcement,
    pinned: boolean,
  ): Promise<void> {
    const resp = await supabaseClient.executeWithAuthRetry((config, token) => {
      const url = new URL(`${config.url}/rest/v1/announcements`);
      url.searchParams.set('id', `eq.${announcement.id}`);
      return fetch(url.toString(), {
        method: 'PATCH',
        headers: supabaseClient.buildHeaders(config, token, {
          'Content-Type': 'application/json',
          Prefer: 'return=minimal',
        }),
        body: JSON.stringify({ is_pinned: pinned }),
      });
    });
    if (!resp.ok) {
      throw new SupabaseError(await supabaseClient.parseError(resp), resp.status);
    }
    try {
      await this.insertAuditLog({
        admin,
        action: pinned ? 'PIN_ANNOUNCEMENT' : 'UNPIN_ANNOUNCEMENT',
        targetType: 'announcement',
        targetId: announcement.id,
        details: `${pinned ? 'Pinned' : 'Unpinned'} announcement "${announcement.title}"`,
      });
    } catch {
      // non-fatal
    }
  }

  async deleteAnnouncement(admin: Employee, announcement: Announcement): Promise<void> {
    const resp = await supabaseClient.executeWithAuthRetry((config, token) => {
      const url = new URL(`${config.url}/rest/v1/announcements`);
      url.searchParams.set('id', `eq.${announcement.id}`);
      return fetch(url.toString(), {
        method: 'DELETE',
        headers: supabaseClient.buildHeaders(config, token),
      });
    });
    if (!resp.ok) {
      throw new SupabaseError(await supabaseClient.parseError(resp), resp.status);
    }
    try {
      await this.insertAuditLog({
        admin,
        action: 'DELETE_ANNOUNCEMENT',
        targetType: 'announcement',
        targetId: announcement.id,
        details: `Deleted announcement "${announcement.title}"`,
      });
    } catch {
      // non-fatal
    }
  }

  // --- Announcement Reads ---

  async fetchAnnouncementReads(): Promise<AnnouncementRead[]> {
    const resp = await supabaseClient.executeWithAuthRetry((config, token) => {
      const url = new URL(`${config.url}/rest/v1/announcement_reads`);
      url.searchParams.set('select', '*');
      url.searchParams.set('order', 'read_at.desc');
      url.searchParams.set('limit', '1000');
      return fetch(url.toString(), {
        headers: supabaseClient.buildHeaders(config, token),
      });
    });
    if (!resp.ok) {
      throw new SupabaseError(await supabaseClient.parseError(resp), resp.status);
    }
    return (await resp.json()) as AnnouncementRead[];
  }

  async acknowledgeAnnouncement(announcementId: string, employee: Employee): Promise<void> {
    const resp = await supabaseClient.executeWithAuthRetry((config, token) => {
      const url = new URL(`${config.url}/rest/v1/announcement_reads`);
      url.searchParams.set('on_conflict', 'announcement_id,employee_id');
      return fetch(url.toString(), {
        method: 'POST',
        headers: supabaseClient.buildHeaders(config, token, {
          'Content-Type': 'application/json',
          Prefer: 'resolution=merge-duplicates,return=minimal',
        }),
        body: JSON.stringify({
          announcement_id: announcementId,
          employee_id: employee.id,
          employee_name: employee.full_name,
          employee_code: employee.employee_code,
          read_at: new Date().toISOString(),
        }),
      });
    });
    if (!resp.ok) {
      throw new SupabaseError(await supabaseClient.parseError(resp), resp.status);
    }
  }

  // --- Community Messages ---

  async fetchCommunityMessages(expiryHours: number): Promise<CommunityMessage[]> {
    const nowMs = Date.now();
    const nowIso = new Date(nowMs).toISOString();
    const cutoffIso = new Date(nowMs - expiryHours * 3600 * 1000).toISOString();
    const resp = await supabaseClient.executeWithAuthRetry((config, token) => {
      const url = new URL(`${config.url}/rest/v1/community_messages`);
      url.searchParams.set('select', '*');
      url.searchParams.set('expires_at', `gt.${nowIso}`);
      url.searchParams.set('created_at', `gte.${cutoffIso}`);
      url.searchParams.set('order', 'created_at.asc');
      url.searchParams.set('limit', '250');
      return fetch(url.toString(), {
        headers: supabaseClient.buildHeaders(config, token),
      });
    });
    if (!resp.ok) {
      throw new SupabaseError(await supabaseClient.parseError(resp), resp.status);
    }
    return (await resp.json()) as CommunityMessage[];
  }

  async cleanupExpiredCommunityMessages(expiryHours: number): Promise<void> {
    const nowMs = Date.now();
    const nowIso = new Date(nowMs).toISOString();
    const cutoffIso = new Date(nowMs - expiryHours * 3600 * 1000).toISOString();

    let rpcOk = false;
    try {
      const rpcResp = await supabaseClient.executeWithAuthRetry((config, token) =>
        fetch(`${config.url}/rest/v1/rpc/cleanup_expired_community_messages`, {
          method: 'POST',
          headers: supabaseClient.buildHeaders(config, token, {
            'Content-Type': 'application/json',
          }),
          body: JSON.stringify({}),
        }),
      );
      rpcOk = rpcResp.ok;
    } catch {
      rpcOk = false;
    }

    if (!rpcOk) {
      try {
        await supabaseClient.executeWithAuthRetry((config, token) => {
          const url = new URL(`${config.url}/rest/v1/community_messages`);
          url.searchParams.set('or', `(expires_at.lte.${nowIso},created_at.lt.${cutoffIso})`);
          return fetch(url.toString(), {
            method: 'DELETE',
            headers: supabaseClient.buildHeaders(config, token),
          });
        });
      } catch {
        // non-fatal
      }
    }
  }

  async sendCommunityMessage(params: {
    sender: Employee;
    content: string;
    expiryHours: number;
    attachmentUrl?: string | null;
    attachmentName?: string | null;
    attachmentMime?: string | null;
  }): Promise<void> {
    const expiresAt = new Date(Date.now() + params.expiryHours * 3600 * 1000).toISOString();
    const canAttach = isEmployeeAdmin(params.sender) && Boolean(params.attachmentUrl);
    const resp = await supabaseClient.executeWithAuthRetry((config, token) =>
      fetch(`${config.url}/rest/v1/community_messages`, {
        method: 'POST',
        headers: supabaseClient.buildHeaders(config, token, {
          'Content-Type': 'application/json',
          Prefer: 'return=minimal',
        }),
        body: JSON.stringify({
          sender_id: params.sender.id,
          sender_name: params.sender.full_name,
          sender_code: params.sender.employee_code,
          sender_role: params.sender.role,
          content: params.content.trim(),
          attachment_url: canAttach ? params.attachmentUrl : null,
          attachment_name: canAttach ? params.attachmentName || 'Attachment' : null,
          attachment_mime: canAttach && params.attachmentMime ? params.attachmentMime : null,
          is_pinned: false,
          expires_at: expiresAt,
        }),
      }),
    );
    if (!resp.ok) {
      throw new SupabaseError(await supabaseClient.parseError(resp), resp.status);
    }
  }

  async setCommunityMessagePinned(
    admin: Employee,
    message: CommunityMessage,
    pinned: boolean,
  ): Promise<void> {
    const resp = await supabaseClient.executeWithAuthRetry((config, token) => {
      const url = new URL(`${config.url}/rest/v1/community_messages`);
      url.searchParams.set('id', `eq.${message.id}`);
      return fetch(url.toString(), {
        method: 'PATCH',
        headers: supabaseClient.buildHeaders(config, token, {
          'Content-Type': 'application/json',
          Prefer: 'return=minimal',
        }),
        body: JSON.stringify({ is_pinned: pinned }),
      });
    });
    if (!resp.ok) {
      throw new SupabaseError(await supabaseClient.parseError(resp), resp.status);
    }
    const snippet = message.content.slice(0, 40) || message.attachment_name || 'message';
    try {
      await this.insertAuditLog({
        admin,
        action: pinned ? 'PIN_MESSAGE' : 'UNPIN_MESSAGE',
        targetType: 'community_message',
        targetId: message.id,
        details: `${pinned ? 'Pinned' : 'Unpinned'} message from ${message.sender_name}: "${snippet}"`,
      });
    } catch {
      // non-fatal
    }
  }

  async deleteCommunityMessage(actor: Employee, message: CommunityMessage): Promise<void> {
    const resp = await supabaseClient.executeWithAuthRetry((config, token) => {
      const url = new URL(`${config.url}/rest/v1/community_messages`);
      url.searchParams.set('id', `eq.${message.id}`);
      return fetch(url.toString(), {
        method: 'DELETE',
        headers: supabaseClient.buildHeaders(config, token, {
          Prefer: 'return=representation',
        }),
      });
    });
    if (!resp.ok) {
      throw new SupabaseError(await supabaseClient.parseError(resp), resp.status);
    }
    const deleted = (await resp.json().catch(() => [])) as CommunityMessage[];
    if (deleted.length === 0) {
      throw new Error('Message could not be deleted (permission denied or already removed).');
    }
    if (isEmployeeAdmin(actor)) {
      const snippet = message.content.slice(0, 50) || message.attachment_name || 'attachment';
      try {
        await this.insertAuditLog({
          admin: actor,
          action: 'DELETE_MESSAGE',
          targetType: 'community_message',
          targetId: message.id,
          details: `Deleted message by ${message.sender_name} (${message.sender_code}): "${snippet}"`,
        });
      } catch {
        // non-fatal
      }
    }
  }

  // --- Personal Direct Messages ---

  async fetchPersonalMessages(employeeId: string, isAdmin: boolean): Promise<PersonalMessage[]> {
    const resp = await supabaseClient.executeWithAuthRetry((config, token) => {
      const url = new URL(`${config.url}/rest/v1/personal_messages`);
      url.searchParams.set('select', '*');
      if (!isAdmin) {
        url.searchParams.set('recipient_id', `eq.${employeeId}`);
      }
      url.searchParams.set('order', 'created_at.desc');
      url.searchParams.set('limit', '150');
      return fetch(url.toString(), {
        headers: supabaseClient.buildHeaders(config, token),
      });
    });
    if (!resp.ok) {
      throw new SupabaseError(await supabaseClient.parseError(resp), resp.status);
    }
    return (await resp.json()) as PersonalMessage[];
  }

  async sendPersonalMessage(params: {
    sender: Employee;
    recipient: Employee;
    content: string;
    attachmentUrl?: string | null;
    attachmentName?: string | null;
    attachmentMime?: string | null;
  }): Promise<void> {
    const resp = await supabaseClient.executeWithAuthRetry((config, token) =>
      fetch(`${config.url}/rest/v1/personal_messages`, {
        method: 'POST',
        headers: supabaseClient.buildHeaders(config, token, {
          'Content-Type': 'application/json',
          Prefer: 'return=minimal',
        }),
        body: JSON.stringify({
          sender_id: params.sender.id,
          sender_name: params.sender.full_name,
          recipient_id: params.recipient.id,
          recipient_name: params.recipient.full_name,
          content: params.content.trim(),
          attachment_url: params.attachmentUrl?.trim() ? params.attachmentUrl : null,
          attachment_name: params.attachmentName?.trim() ? params.attachmentName : null,
          attachment_mime: params.attachmentMime?.trim() ? params.attachmentMime : null,
          is_read: false,
        }),
      }),
    );
    if (!resp.ok) {
      throw new SupabaseError(await supabaseClient.parseError(resp), resp.status);
    }
    try {
      await this.insertAuditLog({
        admin: params.sender,
        action: 'SEND_DM',
        targetType: 'employee',
        targetId: params.recipient.id,
        details: `Sent personal DM to ${params.recipient.full_name} (${params.recipient.employee_code})`,
      });
    } catch {
      // non-fatal
    }
  }

  async markPersonalMessageRead(messageId: string): Promise<void> {
    const resp = await supabaseClient.executeWithAuthRetry((config, token) => {
      const url = new URL(`${config.url}/rest/v1/personal_messages`);
      url.searchParams.set('id', `eq.${messageId}`);
      return fetch(url.toString(), {
        method: 'PATCH',
        headers: supabaseClient.buildHeaders(config, token, {
          'Content-Type': 'application/json',
          Prefer: 'return=minimal',
        }),
        body: JSON.stringify({
          is_read: true,
          read_at: new Date().toISOString(),
        }),
      });
    });
    if (!resp.ok) {
      throw new SupabaseError(await supabaseClient.parseError(resp), resp.status);
    }
  }

  async deletePersonalMessage(actor: Employee, dm: PersonalMessage): Promise<void> {
    const resp = await supabaseClient.executeWithAuthRetry((config, token) => {
      const url = new URL(`${config.url}/rest/v1/personal_messages`);
      url.searchParams.set('id', `eq.${dm.id}`);
      return fetch(url.toString(), {
        method: 'DELETE',
        headers: supabaseClient.buildHeaders(config, token, {
          Prefer: 'return=representation',
        }),
      });
    });
    if (!resp.ok) {
      throw new SupabaseError(await supabaseClient.parseError(resp), resp.status);
    }
    const deleted = (await resp.json().catch(() => [])) as PersonalMessage[];
    if (deleted.length === 0) {
      throw new Error('Direct message could not be deleted (permission denied or already removed).');
    }
    if (isEmployeeAdmin(actor)) {
      const snippet = dm.content.slice(0, 50) || dm.attachment_name || 'attachment';
      try {
        await this.insertAuditLog({
          admin: actor,
          action: 'DELETE_DM',
          targetType: 'personal_message',
          targetId: dm.id,
          details: `Deleted DM (${dm.sender_name} -> ${dm.recipient_name}): "${snippet}"`,
        });
      } catch {
        // non-fatal
      }
    }
  }

  // --- Blocked Users ---

  async fetchBlockedUsers(): Promise<BlockedUser[]> {
    const resp = await supabaseClient.executeWithAuthRetry((config, token) => {
      const url = new URL(`${config.url}/rest/v1/blocked_users`);
      url.searchParams.set('select', '*');
      url.searchParams.set('order', 'blocked_at.desc');
      return fetch(url.toString(), {
        headers: supabaseClient.buildHeaders(config, token),
      });
    });
    if (!resp.ok) {
      throw new SupabaseError(await supabaseClient.parseError(resp), resp.status);
    }
    return (await resp.json()) as BlockedUser[];
  }

  async blockUser(admin: Employee, targetEmployee: Employee, reason?: string | null): Promise<void> {
    const cleanReason = reason?.trim() || null;
    const resp = await supabaseClient.executeWithAuthRetry((config, token) => {
      const url = new URL(`${config.url}/rest/v1/blocked_users`);
      url.searchParams.set('on_conflict', 'employee_id');
      return fetch(url.toString(), {
        method: 'POST',
        headers: supabaseClient.buildHeaders(config, token, {
          'Content-Type': 'application/json',
          Prefer: 'resolution=merge-duplicates,return=minimal',
        }),
        body: JSON.stringify({
          employee_id: targetEmployee.id,
          employee_name: targetEmployee.full_name,
          blocked_by_id: admin.id,
          blocked_by_name: admin.full_name,
          reason: cleanReason,
          blocked_at: new Date().toISOString(),
        }),
      });
    });
    if (!resp.ok) {
      throw new SupabaseError(await supabaseClient.parseError(resp), resp.status);
    }
    try {
      await this.insertAuditLog({
        admin,
        action: 'BLOCK_USER',
        targetType: 'employee',
        targetId: targetEmployee.id,
        details: `Blocked ${targetEmployee.full_name} (${targetEmployee.employee_code}) from chat${
          cleanReason ? `: ${cleanReason}` : ''
        }`,
      });
    } catch {
      // non-fatal
    }
  }

  async unblockUser(
    admin: Employee,
    targetEmployeeId: string,
    targetEmployeeName: string,
  ): Promise<void> {
    const resp = await supabaseClient.executeWithAuthRetry((config, token) => {
      const url = new URL(`${config.url}/rest/v1/blocked_users`);
      url.searchParams.set('employee_id', `eq.${targetEmployeeId}`);
      return fetch(url.toString(), {
        method: 'DELETE',
        headers: supabaseClient.buildHeaders(config, token),
      });
    });
    if (!resp.ok) {
      throw new SupabaseError(await supabaseClient.parseError(resp), resp.status);
    }
    try {
      await this.insertAuditLog({
        admin,
        action: 'UNBLOCK_USER',
        targetType: 'employee',
        targetId: targetEmployeeId,
        details: `Unblocked ${targetEmployeeName} in community chat`,
      });
    } catch {
      // non-fatal
    }
  }

  // --- Chat Settings ---

  async fetchChatSettings(): Promise<ChatSettings> {
    const resp = await supabaseClient.executeWithAuthRetry((config, token) => {
      const url = new URL(`${config.url}/rest/v1/chat_settings`);
      url.searchParams.set('select', '*');
      url.searchParams.set('id', 'eq.1');
      url.searchParams.set('limit', '1');
      return fetch(url.toString(), {
        headers: supabaseClient.buildHeaders(config, token),
      });
    });
    if (!resp.ok) {
      throw new SupabaseError(await supabaseClient.parseError(resp), resp.status);
    }
    const list = (await resp.json()) as ChatSettings[];
    return list[0] ?? { id: 1, expiry_hours: 24, updated_at: '' };
  }

  async updateChatExpiryHours(admin: Employee, expiryHours: number): Promise<void> {
    const clamped = expiryHours === 12 ? 12 : 24;
    const resp = await supabaseClient.executeWithAuthRetry((config, token) => {
      const url = new URL(`${config.url}/rest/v1/chat_settings`);
      url.searchParams.set('on_conflict', 'id');
      return fetch(url.toString(), {
        method: 'POST',
        headers: supabaseClient.buildHeaders(config, token, {
          'Content-Type': 'application/json',
          Prefer: 'resolution=merge-duplicates,return=minimal',
        }),
        body: JSON.stringify({
          id: 1,
          expiry_hours: clamped,
          updated_by_id: admin.id,
          updated_by_name: admin.full_name,
          updated_at: new Date().toISOString(),
        }),
      });
    });
    if (!resp.ok) {
      throw new SupabaseError(await supabaseClient.parseError(resp), resp.status);
    }
    try {
      await this.insertAuditLog({
        admin,
        action: 'EXPIRY_CHANGE',
        targetType: 'chat_settings',
        targetId: '1',
        details: `Switched community message auto-expiry timer to ${clamped}h`,
      });
    } catch {
      // non-fatal
    }
    await this.cleanupExpiredCommunityMessages(clamped);
  }

  // --- Admin Audit Logs ---

  async fetchAuditLogs(): Promise<AdminAuditLog[]> {
    const resp = await supabaseClient.executeWithAuthRetry((config, token) => {
      const url = new URL(`${config.url}/rest/v1/admin_audit_logs`);
      url.searchParams.set('select', '*');
      url.searchParams.set('order', 'created_at.desc');
      url.searchParams.set('limit', '150');
      return fetch(url.toString(), {
        headers: supabaseClient.buildHeaders(config, token),
      });
    });
    if (!resp.ok) {
      throw new SupabaseError(await supabaseClient.parseError(resp), resp.status);
    }
    return (await resp.json()) as AdminAuditLog[];
  }

  async insertAuditLog(params: {
    admin: Employee;
    action: string;
    targetType?: string | null;
    targetId?: string | null;
    details: string;
  }): Promise<void> {
    const resp = await supabaseClient.executeWithAuthRetry((config, token) =>
      fetch(`${config.url}/rest/v1/admin_audit_logs`, {
        method: 'POST',
        headers: supabaseClient.buildHeaders(config, token, {
          'Content-Type': 'application/json',
          Prefer: 'return=minimal',
        }),
        body: JSON.stringify({
          admin_id: params.admin.id,
          admin_name: params.admin.full_name,
          action: params.action,
          target_type: params.targetType?.trim() ? params.targetType : null,
          target_id: params.targetId?.trim() ? params.targetId : null,
          details: params.details,
        }),
      }),
    );
    if (!resp.ok) {
      throw new SupabaseError(await supabaseClient.parseError(resp), resp.status);
    }
  }

  // --- Storage (community-files) ---

  async uploadCommunityAttachment(
    folder: string,
    fileName: string,
    blob: Blob,
    mimeType: string,
  ): Promise<string> {
    const safeName = fileName.replace(/[^A-Za-z0-9._-]/g, '_');
    const filePath = `${folder}/${Date.now()}_${safeName}`;
    const encodedPath = encodeStoragePath(filePath);
    const resp = await supabaseClient.executeWithAuthRetry((config, token) =>
      fetch(`${config.url}/storage/v1/object/community-files/${encodedPath}`, {
        method: 'POST',
        headers: supabaseClient.buildHeaders(config, token, {
          'Content-Type': mimeType || 'application/octet-stream',
          'x-upsert': 'false',
        }),
        body: blob,
      }),
    );
    if (!resp.ok) {
      throw new SupabaseError(
        `Attachment upload failed: ${await supabaseClient.parseError(resp)}`,
        resp.status,
      );
    }
    return filePath;
  }

  async createSignedCommunityFileUrl(
    filePath: string,
    expiresInSeconds: number = 300,
  ): Promise<string | null> {
    const config = supabaseClient.getConfig();
    const encodedPath = encodeStoragePath(filePath);
    const resp = await supabaseClient.executeWithAuthRetry((cfg, token) =>
      fetch(`${cfg.url}/storage/v1/object/sign/community-files/${encodedPath}`, {
        method: 'POST',
        headers: supabaseClient.buildHeaders(cfg, token, {
          'Content-Type': 'application/json',
        }),
        body: JSON.stringify({ expiresIn: expiresInSeconds }),
      }),
    );
    if (!resp.ok) return null;
    try {
      const data = (await resp.json()) as { signedURL?: string; signedUrl?: string };
      const signedPath = data.signedURL || data.signedUrl;
      if (!signedPath) return null;
      if (signedPath.startsWith('http')) return signedPath;
      const normalized = signedPath.startsWith('/') ? signedPath : `/${signedPath}`;
      return normalized.startsWith('/storage/v1')
        ? `${config.url}${normalized}`
        : `${config.url}/storage/v1${normalized}`;
    } catch {
      return null;
    }
  }
}

export const communityRepo = new CommunityRepository();
