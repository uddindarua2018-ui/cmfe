export interface Announcement {
  id: string;
  title: string;
  body: string;
  author_id: string;
  author_name: string;
  attachment_url?: string | null;
  attachment_name?: string | null;
  attachment_mime?: string | null;
  is_pinned: boolean;
  scheduled_at?: string | null;
  created_at: string;
}

export interface AnnouncementRead {
  id?: string;
  announcement_id: string;
  employee_id: string;
  employee_name: string;
  employee_code: string;
  read_at: string;
}

export interface CommunityMessage {
  id: string;
  sender_id: string;
  sender_name: string;
  sender_code: string;
  sender_role: string;
  content: string;
  attachment_url?: string | null;
  attachment_name?: string | null;
  attachment_mime?: string | null;
  is_pinned: boolean;
  created_at: string;
  expires_at: string;
}

export interface PersonalMessage {
  id: string;
  sender_id: string;
  sender_name: string;
  recipient_id: string;
  recipient_name: string;
  content: string;
  attachment_url?: string | null;
  attachment_name?: string | null;
  attachment_mime?: string | null;
  is_read: boolean;
  read_at?: string | null;
  created_at: string;
}

export interface BlockedUser {
  employee_id: string;
  employee_name: string;
  blocked_by_id: string;
  blocked_by_name: string;
  reason?: string | null;
  blocked_at: string;
}

export interface ChatSettings {
  id: number;
  expiry_hours: number;
  updated_by_id?: string | null;
  updated_by_name?: string | null;
  updated_at: string;
}

export interface AdminAuditLog {
  id?: string;
  admin_id: string;
  admin_name: string;
  action: string;
  target_type?: string | null;
  target_id?: string | null;
  details: string;
  created_at: string;
}

export interface PendingAttachment {
  fileName: string;
  mimeType: string;
  blob: Blob;
  sizeBytes: number;
}

export enum CommunityFeedFilter {
  UNIFIED = 'UNIFIED',
  ANNOUNCEMENTS = 'ANNOUNCEMENTS',
  PERSONAL_DMS = 'PERSONAL_DMS',
}

export const COMMUNITY_FEED_LABELS: Record<CommunityFeedFilter, string> = {
  [CommunityFeedFilter.UNIFIED]: 'Unified Feed',
  [CommunityFeedFilter.ANNOUNCEMENTS]: 'Announcements',
  [CommunityFeedFilter.PERSONAL_DMS]: 'Personal DMs',
};

export type UnifiedFeedEntry =
  | {
      kind: 'announcement';
      entryKey: string;
      sortKeyMillis: number;
      announcement: Announcement;
    }
  | {
      kind: 'message';
      entryKey: string;
      sortKeyMillis: number;
      message: CommunityMessage;
    };
