import type { AuthSession, SupabaseConfigState } from '../types/attendance';

export const DEFAULT_SUPABASE_URL = 'https://ygibslifmbsrjgavpcpe.supabase.co';
export const DEFAULT_SUPABASE_KEY = 'sb_publishable_Fosd1zj8EEbVxwNslBdBbw_a8YY4-9o';

const KEY_SUPABASE_URL = 'attenddesk_supabase_url';
const KEY_SUPABASE_KEY = 'attenddesk_supabase_key';
const KEY_REMEMBERED_EMAIL = 'contai_marine_remembered_email';
const KEY_REMEMBERED_PASSWORD = 'contai_marine_remembered_password';
const KEY_ACCESS_TOKEN = 'auth_access_token';
const KEY_REFRESH_TOKEN = 'auth_refresh_token';
const KEY_USER_ID = 'auth_user_id';
const KEY_USER_EMAIL = 'auth_user_email';
const KEY_COMMUNITY_LAST_SEEN_PREFIX = 'community_last_seen_';

function safeGet(key: string): string | null {
  try {
    return window.localStorage.getItem(key);
  } catch {
    return null;
  }
}

function safeSet(key: string, value: string): void {
  try {
    window.localStorage.setItem(key, value);
  } catch {
    // Ignore storage quota or private-mode restrictions
  }
}

function safeRemove(key: string): void {
  try {
    window.localStorage.removeItem(key);
  } catch {
    // Ignore storage restrictions
  }
}

export function getSupabaseConfig(): SupabaseConfigState {
  const customUrl = safeGet(KEY_SUPABASE_URL)?.trim().replace(/\/+$/, '') || '';
  const customKey = safeGet(KEY_SUPABASE_KEY)?.trim() || '';
  if (customUrl && customKey) {
    return { url: customUrl, key: customKey, isCustom: true };
  }
  return { url: DEFAULT_SUPABASE_URL, key: DEFAULT_SUPABASE_KEY, isCustom: false };
}

export function setSupabaseConfig(url: string, key: string): void {
  const cleanUrl = url.trim().replace(/\/+$/, '');
  const cleanKey = key.trim();
  if (!cleanUrl || !cleanKey) {
    safeRemove(KEY_SUPABASE_URL);
    safeRemove(KEY_SUPABASE_KEY);
  } else {
    safeSet(KEY_SUPABASE_URL, cleanUrl);
    safeSet(KEY_SUPABASE_KEY, cleanKey);
  }
}

export function resetSupabaseConfig(): void {
  safeRemove(KEY_SUPABASE_URL);
  safeRemove(KEY_SUPABASE_KEY);
}

export function getRememberedEmail(): string {
  return safeGet(KEY_REMEMBERED_EMAIL) || '';
}

export function setRememberedEmail(email: string): void {
  const trimmed = email.trim();
  if (trimmed) {
    safeSet(KEY_REMEMBERED_EMAIL, trimmed);
  } else {
    safeRemove(KEY_REMEMBERED_EMAIL);
  }
}

export function getRememberedPassword(): string {
  const raw = safeGet(KEY_REMEMBERED_PASSWORD);
  if (!raw) return '';
  try {
    const bytes = Uint8Array.from(window.atob(raw), (c) => c.charCodeAt(0));
    return new TextDecoder().decode(bytes);
  } catch {
    return '';
  }
}

export function setRememberedPassword(password: string): void {
  if (password) {
    try {
      const bytes = new TextEncoder().encode(password);
      let binary = '';
      bytes.forEach((b) => {
        binary += String.fromCharCode(b);
      });
      safeSet(KEY_REMEMBERED_PASSWORD, window.btoa(binary));
    } catch {
      safeSet(KEY_REMEMBERED_PASSWORD, password);
    }
  } else {
    safeRemove(KEY_REMEMBERED_PASSWORD);
  }
}

export function getAuthSession(): AuthSession | null {
  const accessToken = safeGet(KEY_ACCESS_TOKEN);
  const refreshToken = safeGet(KEY_REFRESH_TOKEN);
  const userId = safeGet(KEY_USER_ID);
  if (!accessToken || !refreshToken || !userId) return null;
  return {
    accessToken,
    refreshToken,
    userId,
    email: safeGet(KEY_USER_EMAIL),
  };
}

export function setAuthSession(session: AuthSession | null): void {
  if (!session) {
    safeRemove(KEY_ACCESS_TOKEN);
    safeRemove(KEY_REFRESH_TOKEN);
    safeRemove(KEY_USER_ID);
    safeRemove(KEY_USER_EMAIL);
    return;
  }
  safeSet(KEY_ACCESS_TOKEN, session.accessToken);
  safeSet(KEY_REFRESH_TOKEN, session.refreshToken);
  safeSet(KEY_USER_ID, session.userId);
  if (session.email) {
    safeSet(KEY_USER_EMAIL, session.email);
  } else {
    safeRemove(KEY_USER_EMAIL);
  }
}

export function getCommunityLastSeenAt(employeeId: string): string | null {
  if (!employeeId) return null;
  return safeGet(`${KEY_COMMUNITY_LAST_SEEN_PREFIX}${employeeId}`);
}

export function setCommunityLastSeenAt(employeeId: string, isoTimestamp: string): void {
  if (!employeeId) return;
  safeSet(`${KEY_COMMUNITY_LAST_SEEN_PREFIX}${employeeId}`, isoTimestamp);
}
