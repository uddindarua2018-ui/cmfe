import type {
  AttendanceRecord,
  Employee,
  GeofenceResult,
  GpsCoords,
  WorkLocation,
} from '../types/attendance';

const IST_TIMEZONE = 'Asia/Kolkata';

const istPartsFormatter = new Intl.DateTimeFormat('en-CA', {
  timeZone: IST_TIMEZONE,
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
  hour: '2-digit',
  minute: '2-digit',
  second: '2-digit',
  hour12: false,
});

function getIstParts(date: Date = new Date()): Record<string, string> {
  const parts = istPartsFormatter.formatToParts(date);
  const map: Record<string, string> = {};
  for (const part of parts) {
    if (part.type !== 'literal') {
      map[part.type] = part.value;
    }
  }
  return map;
}

export function getTodayISO(): string {
  const p = getIstParts(new Date());
  return `${p.year}-${p.month}-${p.day}`;
}

export function getCurrentMonthIST(): string {
  const p = getIstParts(new Date());
  return `${p.year}-${p.month}`;
}

export function getCurrentYearIST(): string {
  const p = getIstParts(new Date());
  return p.year;
}

export function getCurrentClockIST(): string {
  return new Intl.DateTimeFormat('en-US', {
    timeZone: IST_TIMEZONE,
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: true,
  })
    .format(new Date())
    .toLowerCase();
}

export function getDaysInMonth(monthKey: string): number {
  const [yStr, mStr] = monthKey.split('-');
  const y = Number.parseInt(yStr, 10);
  const m = Number.parseInt(mStr, 10);
  if (!Number.isFinite(y) || !Number.isFinite(m) || m < 1 || m > 12) return 30;
  return new Date(Date.UTC(y, m, 0)).getUTCDate();
}

export function getMonthDateBounds(monthKey: string): { start: string; end: string } {
  const days = getDaysInMonth(monthKey);
  return {
    start: `${monthKey}-01`,
    end: `${monthKey}-${String(days).padStart(2, '0')}`,
  };
}

export function parseEpochMillis(isoStr?: string | null): number | null {
  if (!isoStr || !isoStr.trim()) return null;
  const ms = Date.parse(isoStr);
  return Number.isFinite(ms) ? ms : null;
}

export function formatTimeIST(iso?: string | null): string {
  if (!iso) return '-';
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return '-';
  return new Intl.DateTimeFormat('en-US', {
    timeZone: IST_TIMEZONE,
    hour: '2-digit',
    minute: '2-digit',
    hour12: true,
  })
    .format(date)
    .toLowerCase();
}

export function formatDateTimeIST(iso?: string | null): string {
  const ms = parseEpochMillis(iso);
  if (ms === null) return '-';
  const date = new Date(ms);
  const datePart = new Intl.DateTimeFormat('en-GB', {
    timeZone: IST_TIMEZONE,
    day: '2-digit',
    month: 'short',
    year: 'numeric',
  }).format(date);
  const timePart = formatTimeIST(iso);
  return `${datePart}, ${timePart}`;
}

export function formatDateReadable(dateStr?: string | null): string {
  if (!dateStr) return '-';
  const [yStr, mStr, dStr] = dateStr.split('-');
  const y = Number.parseInt(yStr, 10);
  const m = Number.parseInt(mStr, 10);
  const d = Number.parseInt(dStr, 10);
  if (!Number.isFinite(y) || !Number.isFinite(m) || !Number.isFinite(d)) return dateStr;
  const date = new Date(Date.UTC(y, m - 1, d, 12, 0, 0));
  return new Intl.DateTimeFormat('en-GB', {
    timeZone: IST_TIMEZONE,
    day: '2-digit',
    month: 'short',
    year: 'numeric',
  }).format(date);
}

export function formatMonthReadable(monthKey: string): string {
  const [yStr, mStr] = monthKey.split('-');
  const y = Number.parseInt(yStr, 10);
  const m = Number.parseInt(mStr, 10);
  if (!Number.isFinite(y) || !Number.isFinite(m) || m < 1 || m > 12) return monthKey;
  const date = new Date(Date.UTC(y, m - 1, 1, 12, 0, 0));
  return new Intl.DateTimeFormat('en-US', {
    timeZone: IST_TIMEZONE,
    month: 'short',
    year: 'numeric',
  }).format(date);
}

export function toTimeInputValue(iso?: string | null): string {
  if (!iso) return '';
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return '';
  const p = getIstParts(date);
  return `${p.hour === '24' ? '00' : p.hour}:${p.minute}`;
}

export function combineDateAndTimeToISO(dateStr: string, timeStr: string): string | null {
  const cleanDate = dateStr.trim();
  const cleanTime = timeStr.trim();
  if (!cleanDate || !cleanTime) return null;
  const [yStr, mStr, dStr] = cleanDate.split('-');
  const [hStr, minStr] = cleanTime.split(':');
  const y = Number.parseInt(yStr, 10);
  const m = Number.parseInt(mStr, 10);
  const d = Number.parseInt(dStr, 10);
  const hh = Number.parseInt(hStr, 10);
  const mm = Number.parseInt(minStr, 10);
  if (
    !Number.isFinite(y) ||
    !Number.isFinite(m) ||
    !Number.isFinite(d) ||
    !Number.isFinite(hh) ||
    !Number.isFinite(mm)
  ) {
    return null;
  }
  const utcMs = Date.UTC(y, m - 1, d, hh, mm, 0) - 5.5 * 60 * 60 * 1000;
  return new Date(utcMs).toISOString();
}

export function formatDurationBetween(
  startIso?: string | null,
  endIso?: string | null,
  nowMs: number = Date.now(),
): string {
  const start = parseEpochMillis(startIso);
  if (start === null) return '-';
  const end = endIso?.trim() ? parseEpochMillis(endIso) : nowMs;
  if (end === null || end < start) return '-';
  const totalMins = Math.floor((end - start) / 60000);
  const hrs = Math.floor(totalMins / 60);
  const mins = totalMins % 60;
  return `${String(hrs).padStart(2, '0')}h ${String(mins).padStart(2, '0')}m`;
}

export function formatRemainingExpiry(
  expiresAtIso?: string | null,
  nowMs: number = Date.now(),
): string {
  const expMs = parseEpochMillis(expiresAtIso);
  if (expMs === null) return '';
  const diffMs = expMs - nowMs;
  if (diffMs <= 0) return 'Expired';
  const totalMins = Math.floor(diffMs / 60000);
  const hrs = Math.floor(totalMins / 60);
  const mins = totalMins % 60;
  return hrs > 0 ? `${hrs}h ${mins}m left` : `${mins}m left`;
}

export function calcDistanceMeters(lat1: number, lng1: number, lat2: number, lng2: number): number {
  const r = 6371000.0;
  const toRad = (deg: number) => (deg * Math.PI) / 180;
  const dLat = toRad(lat2 - lat1);
  const dLng = toRad(lng2 - lng1);
  const a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLng / 2) * Math.sin(dLng / 2);
  return 2.0 * r * Math.asin(Math.sqrt(a));
}

export function hasValidCoords(coords?: GpsCoords | null): coords is GpsCoords {
  if (!coords) return false;
  if (!Number.isFinite(coords.lat) || !Number.isFinite(coords.lng)) return false;
  if (Math.abs(coords.lat) > 90 || Math.abs(coords.lng) > 180) return false;
  if (coords.lat === 0 && coords.lng === 0) return false;
  return true;
}

export function getGPSAccuracyWarning(coords?: GpsCoords | null): string | null {
  if (!hasValidCoords(coords)) return null;
  if (!Number.isFinite(coords.accuracyM) || coords.accuracyM <= 0) {
    return 'Warning: GPS accuracy value unavailable. Checking against admin configured radius.';
  }
  if (coords.accuracyM > 100) {
    return `Warning: Low GPS accuracy (±${Math.round(coords.accuracyM)}m). Checking against admin configured radius.`;
  }
  return null;
}

export function validateGPSAccuracy(coords?: GpsCoords | null, allowException: boolean = false): void {
  if (allowException) return;
  if (!hasValidCoords(coords)) {
    throw new Error(
      'GPS location is required. Please enable location services and capture GPS first.',
    );
  }
}

export function evaluateGeofence(
  coords: GpsCoords | null | undefined,
  locations: WorkLocation[],
  allowException: boolean = false,
): GeofenceResult {
  const activeLocs = locations.filter((l) => l.is_active && l.radius_m > 0);
  if (activeLocs.length === 0) {
    throw new Error('No active work location is configured. Please contact your admin.');
  }

  validateGPSAccuracy(coords, allowException);

  if (!hasValidCoords(coords) && allowException) {
    const primaryLoc = activeLocs[0];
    return {
      allowed: true,
      locName: primaryLoc.name,
      distanceM: 0,
      radiusM: Math.round(primaryLoc.radius_m),
      warning: 'Admin GPS exception applied: location coordinates were unavailable.',
      usedException: true,
    };
  }

  const validCoords = coords!;
  const warning = getGPSAccuracyWarning(validCoords);
  let nearest: GeofenceResult | null = null;

  for (const loc of activeLocs) {
    const radius = Math.round(loc.radius_m);
    const dist = calcDistanceMeters(validCoords.lat, validCoords.lng, loc.lat, loc.lng);
    if (dist <= loc.radius_m) {
      return {
        allowed: true,
        locName: loc.name,
        distanceM: Math.round(dist),
        radiusM: radius,
        warning,
        usedException: false,
      };
    }
    const roundedDist = Math.round(dist);
    if (!nearest || roundedDist < nearest.distanceM) {
      nearest = {
        allowed: false,
        locName: loc.name,
        distanceM: roundedDist,
        radiusM: radius,
        warning,
        usedException: false,
      };
    }
  }

  if (!nearest) {
    throw new Error('Active work location radius is invalid. Please contact your admin.');
  }
  return nearest;
}

export function extractCheckoutSelfiePath(remarks?: string | null): string | null {
  if (!remarks) return null;
  const match = remarks.match(/Checkout Selfie:\s*([^\s|]+)/i);
  return match?.[1]?.trim() || null;
}

const ADMIN_TAG_REGEX = /\[AdminAction:\s*([^\]]+)]/g;

export interface AdminActionPayload {
  actionById: string | null;
  actionByName: string;
  actionByCode: string | null;
  actionByRole: string;
  actionType: string;
  actionLabel: string;
  actionAtIso: string;
}

export interface AdminAttributionInfo {
  headline: string;
  metaDetail: string | null;
  isRejection: boolean;
  isApproval: boolean;
  fullText: string;
}

export function statusLabelText(status?: string | null): string {
  switch (status) {
    case 'present':
      return 'Present';
    case 'half_day':
      return 'Half Day';
    case 'leave':
      return 'Leave';
    case 'absent':
      return 'Absent';
    case 'rejected':
      return 'Rejected';
    default:
      return 'Not Marked';
  }
}

export function resolveAdminDisplayName(admin?: Employee | null): string {
  return (
    admin?.full_name?.trim() ||
    admin?.employee_code?.trim() ||
    'Admin'
  );
}

export function formatAdminRolePrefix(role?: string | null): string {
  return role?.trim().toLowerCase() === 'super_admin' ? 'super admin' : 'admin';
}

export function resolveAdminAction(params: {
  admin?: Employee | null;
  previousRecord?: AttendanceRecord | null;
  newStatus: string;
  newCheckInIso?: string | null;
  newCheckOutIso?: string | null;
  explicitActionType?: string | null;
  actionAtIso?: string;
}): AdminActionPayload {
  const {
    admin,
    previousRecord,
    newStatus,
    newCheckInIso,
    newCheckOutIso,
    explicitActionType,
    actionAtIso = new Date().toISOString(),
  } = params;

  const cleanName = resolveAdminDisplayName(admin);
  const cleanCode = admin?.employee_code?.trim() || null;
  const cleanRole = admin?.role?.trim() || 'admin';
  const rolePrefix = formatAdminRolePrefix(cleanRole);

  let resolvedType = explicitActionType?.trim() || '';
  if (!resolvedType) {
    if (newStatus === 'rejected') {
      resolvedType = 'rejected';
    } else if (!previousRecord?.check_in_time && newCheckInIso && !newCheckOutIso) {
      resolvedType = 'checked_in';
    } else if (
      newCheckOutIso &&
      (!previousRecord?.check_out_time || previousRecord.check_out_time !== newCheckOutIso)
    ) {
      resolvedType = 'checked_out';
    } else if (newStatus === 'present' && previousRecord?.status !== 'present') {
      resolvedType = 'approved';
    } else if (!previousRecord && newCheckInIso) {
      resolvedType = 'checked_in';
    } else {
      resolvedType = 'updated';
    }
  }

  let label: string;
  switch (resolvedType) {
    case 'checked_in':
      label = `Checked in by ${rolePrefix} ${cleanName}`;
      break;
    case 'checked_out':
      label = `Checked out by ${rolePrefix} ${cleanName}`;
      break;
    case 'approved':
      label = `Approved by ${rolePrefix} ${cleanName}`;
      break;
    case 'rejected':
      label = `Rejected by ${rolePrefix} ${cleanName}`;
      break;
    default:
      label = `Updated (${statusLabelText(newStatus)}) by ${rolePrefix} ${cleanName}`;
      break;
  }

  return {
    actionById: admin?.id?.trim() || null,
    actionByName: cleanName,
    actionByCode: cleanCode,
    actionByRole: cleanRole,
    actionType: resolvedType,
    actionLabel: label,
    actionAtIso,
  };
}

export function stripAdminAttributionFromRemarks(remarks?: string | null): string {
  if (!remarks) return '';
  return remarks
    .replace(ADMIN_TAG_REGEX, '')
    .split('|')
    .map((s) => s.trim())
    .filter(Boolean)
    .join(' | ');
}

export function mergeRemarksWithAdminAttribution(params: {
  remarks?: string | null;
  actionLabel: string;
  actionAtIso: string;
  adminCode?: string | null;
  adminRole?: string | null;
}): string {
  const base = stripAdminAttributionFromRemarks(params.remarks);
  const idParts: string[] = [];
  if (params.adminCode?.trim()) idParts.push(params.adminCode.trim());
  if (params.adminRole?.trim() && params.adminRole.trim().toLowerCase() !== 'employee') {
    idParts.push(params.adminRole.trim().toUpperCase());
  }
  const metaPart = idParts.length > 0 ? ` [${idParts.join(' · ')}]` : '';
  const tag = `[AdminAction: ${params.actionLabel}${metaPart} · ${formatDateTimeIST(params.actionAtIso)}]`;
  return base ? `${base} | ${tag}` : tag;
}

export function extractAdminAttributionInfo(
  record?: AttendanceRecord | null,
): AdminAttributionInfo | null {
  if (!record) return null;

  let headline: string | null = null;
  if (record.action_label?.trim()) {
    headline = record.action_label.trim();
  } else if (record.action_by_name?.trim()) {
    const rolePrefix = formatAdminRolePrefix(record.action_by_role);
    const cleanName = record.action_by_name.trim();
    switch (record.action_type?.toLowerCase()) {
      case 'checked_in':
        headline = `Checked in by ${rolePrefix} ${cleanName}`;
        break;
      case 'checked_out':
        headline = `Checked out by ${rolePrefix} ${cleanName}`;
        break;
      case 'approved':
        headline = `Approved by ${rolePrefix} ${cleanName}`;
        break;
      case 'rejected':
        headline = `Rejected by ${rolePrefix} ${cleanName}`;
        break;
      default:
        headline = `Updated by ${rolePrefix} ${cleanName}`;
        break;
    }
  }

  if (headline) {
    const parts: string[] = [];
    const code = record.action_by_code?.trim();
    if (code && code.toLowerCase() !== record.action_by_name?.trim().toLowerCase()) {
      parts.push(code);
    }
    const roleTag = record.action_by_role?.trim();
    if (roleTag && roleTag.toLowerCase() !== 'admin') {
      parts.push(roleTag.replace(/_/g, ' ').toUpperCase());
    }
    const formattedTime = record.action_at ? formatDateTimeIST(record.action_at) : null;
    if (formattedTime && formattedTime !== '-') {
      parts.push(formattedTime);
    }
    const metaDetail = parts.length > 0 ? parts.join(' · ') : null;
    const isRejection =
      record.action_type === 'rejected' ||
      headline.toLowerCase().startsWith('rejected') ||
      record.status === 'rejected';
    const isApproval =
      record.action_type === 'approved' || headline.toLowerCase().startsWith('approved');
    return {
      headline,
      metaDetail,
      isRejection,
      isApproval,
      fullText: metaDetail ? `${headline} · ${metaDetail}` : headline,
    };
  }

  const remarksMatch = record.remarks?.match(/\[AdminAction:\s*([^\]]+)]/)?.[1]?.trim();
  if (remarksMatch) {
    const isRejection =
      remarksMatch.toLowerCase().startsWith('rejected') || record.status === 'rejected';
    const isApproval = remarksMatch.toLowerCase().startsWith('approved');
    return {
      headline: remarksMatch,
      metaDetail: null,
      isRejection,
      isApproval,
      fullText: remarksMatch,
    };
  }
  return null;
}

export function formatInr(amount: number): string {
  const safe = Number.isFinite(amount) ? amount : 0;
  return (
    '₹' +
    new Intl.NumberFormat('en-IN', {
      maximumFractionDigits: 2,
    }).format(safe)
  );
}

export function formatDayCount(value: number): string {
  const rounded = Math.round(value * 100) / 100;
  if (Math.abs(rounded - Math.round(rounded)) < 0.001) {
    return String(Math.round(rounded));
  }
  return rounded.toFixed(2).replace(/0+$/, '').replace(/\.$/, '');
}
