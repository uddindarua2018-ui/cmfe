import React, { createContext, useCallback, useContext, useEffect, useRef, useState } from 'react';
import { communityRepo } from '../services/communityRepo';
import {
  supabaseClient,
  SupabaseError,
  type RealtimePostgresChange,
} from '../services/supabaseClient';
import {
  AppTab,
  type AttendanceRecord,
  type Employee,
  type FeedbackMessage,
  type GeofenceResult,
  type GpsCoords,
  type MonthlyLeaveCalendarRow,
  type MonthlyReportRow,
  type RealtimeActivityEvent,
  RealtimeStatus,
  type SalaryProfile,
  type ShortfallAdjustment,
  type SupabaseConfigState,
  type WorkLocation,
  isEmployeeAdmin,
  getRowEffectiveBasePayable,
  getRowNetPayable,
  getRowTotalDeductions,
} from '../types/attendance';
import {
  type AdminAuditLog,
  type Announcement,
  type AnnouncementRead,
  type BlockedUser,
  type ChatSettings,
  type CommunityMessage,
  type PendingAttachment,
  type PersonalMessage,
} from '../types/community';
import {
  getCommunityLastSeenAt,
  getRememberedEmail,
  getRememberedPassword,
  resetSupabaseConfig as resetStoredSupabaseConfig,
  setCommunityLastSeenAt,
  setRememberedEmail,
  setRememberedPassword,
  setSupabaseConfig as saveStoredSupabaseConfig,
} from '../utils/storage';
import {
  evaluateGeofence,
  extractAdminAttributionInfo,
  formatDayCount,
  formatInr,
  getCurrentMonthIST,
  getDaysInMonth,
  getTodayISO,
  parseEpochMillis,
  validateGPSAccuracy,
} from '../utils/timeAndGeo';

export interface MonthlySummaryState {
  monthKey: string;
  loading: boolean;
  errorMsg: string | null;
  attendance: string;
  leave: string;
  absent: string;
  balance: number;
  payout: string;
  detail: string;
  baseSalary: number;
  allowances: number;
  pfDeduction: number;
  gratuityDeduction: number;
  otherDeductions: number;
  totalDeductions: number;
  adjustedPayable: number | null;
}

export interface PayrollState {
  monthKey: string;
  startDay: number;
  endDay: number;
  rows: MonthlyReportRow[];
  loading: boolean;
  feedback: FeedbackMessage | null;
}

export interface CommunityState {
  announcements: Announcement[];
  announcementReads: AnnouncementRead[];
  communityMessages: CommunityMessage[];
  personalMessages: PersonalMessage[];
  blockedUsers: BlockedUser[];
  chatSettings: ChatSettings;
  auditLogs: AdminAuditLog[];
  lastCommunitySeenAt: string | null;
  loading: boolean;
  sending: boolean;
  schemaMissing: boolean;
  feedback: FeedbackMessage | null;
  dismissedPopupIds: string[];
}

export interface AppUiState {
  authChecked: boolean;
  currentEmployee: Employee | null;
  authError: string | null;
  loginLoading: boolean;
  rememberedEmail: string;
  rememberedPassword: string;
  supabaseConfig: SupabaseConfigState;
  activeTab: AppTab;
  leaveBalance: number;
  recentHistory: AttendanceRecord[];
  activeLocations: WorkLocation[];
  allEmployees: Employee[];
  monitorDate: string;
  monitorAttendance: AttendanceRecord[];
  monitorLoading: boolean;
  realtimeStatus: RealtimeStatus;
  lastSyncedAt: string | null;
  activityEvents: RealtimeActivityEvent[];
  summary: MonthlySummaryState;
  payroll: PayrollState;
  allLocations: WorkLocation[];
  calendarRows: MonthlyLeaveCalendarRow[];
  shortfallRows: MonthlyReportRow[];
  shortfallLoading: boolean;
  shortfallMonthKey: string;
  shortfallAdjustments: Record<string, ShortfallAdjustment>;
  salaryProfiles: Record<string, SalaryProfile>;
  community: CommunityState;
}

const DEFAULT_COMMUNITY_STATE: CommunityState = {
  announcements: [],
  announcementReads: [],
  communityMessages: [],
  personalMessages: [],
  blockedUsers: [],
  chatSettings: { id: 1, expiry_hours: 24, updated_at: '' },
  auditLogs: [],
  lastCommunitySeenAt: null,
  loading: false,
  sending: false,
  schemaMissing: false,
  feedback: null,
  dismissedPopupIds: [],
};

function createInitialSummaryState(): MonthlySummaryState {
  return {
    monthKey: getCurrentMonthIST(),
    loading: false,
    errorMsg: null,
    attendance: '--',
    leave: '--',
    absent: '--',
    balance: 0,
    payout: '--',
    detail: 'Select a month to view your summary.',
    baseSalary: 0,
    allowances: 0,
    pfDeduction: 0,
    gratuityDeduction: 0,
    otherDeductions: 0,
    totalDeductions: 0,
    adjustedPayable: null,
  };
}

function createInitialPayrollState(): PayrollState {
  return {
    monthKey: getCurrentMonthIST(),
    startDay: 1,
    endDay: 31,
    rows: [],
    loading: false,
    feedback: null,
  };
}

function isSchemaMissingError(err: unknown): boolean {
  if (!err) return false;
  const status = err instanceof SupabaseError ? err.statusCode : undefined;
  const msg = (err instanceof Error ? err.message : String(err)).toLowerCase();
  return (
    status === 404 ||
    msg.includes('42p01') ||
    msg.includes('pgrst205') ||
    msg.includes('could not find the table') ||
    msg.includes('does not exist')
  );
}

export function getPublishedAnnouncements(
  community: CommunityState,
  nowMs: number = Date.now(),
): Announcement[] {
  return community.announcements.filter((ann) => {
    const schedMs = parseEpochMillis(ann.scheduled_at);
    return schedMs === null || schedMs <= nowMs;
  });
}

export function getScheduledAnnouncements(
  community: CommunityState,
  nowMs: number = Date.now(),
): Announcement[] {
  return community.announcements.filter((ann) => {
    const schedMs = parseEpochMillis(ann.scheduled_at);
    return schedMs !== null && schedMs > nowMs;
  });
}

export function getActiveCommunityMessages(
  community: CommunityState,
  nowMs: number = Date.now(),
): CommunityMessage[] {
  const windowMs = (community.chatSettings.expiry_hours || 24) * 3_600_000;
  const cutoffMs = nowMs - windowMs;
  return community.communityMessages.filter((msg) => {
    const expMs = parseEpochMillis(msg.expires_at) ?? Number.MAX_SAFE_INTEGER;
    const createdMs = parseEpochMillis(msg.created_at) ?? nowMs;
    return expMs > nowMs && createdMs >= cutoffMs;
  });
}

export function getAcknowledgedAnnouncementIds(
  community: CommunityState,
  employeeId: string,
): Set<string> {
  return new Set(
    community.announcementReads
      .filter((r) => r.employee_id === employeeId)
      .map((r) => r.announcement_id),
  );
}

export function getUnacknowledgedAnnouncements(
  community: CommunityState,
  employeeId: string,
  nowMs: number = Date.now(),
): Announcement[] {
  const acked = getAcknowledgedAnnouncementIds(community, employeeId);
  return getPublishedAnnouncements(community, nowMs).filter((a) => !acked.has(a.id));
}

export function getStickyAnnouncement(
  community: CommunityState,
  nowMs: number = Date.now(),
): Announcement | null {
  const published = getPublishedAnnouncements(community, nowMs);
  return published.find((a) => a.is_pinned) ?? published[0] ?? null;
}

export function getPinnedCommunityMessages(
  community: CommunityState,
  nowMs: number = Date.now(),
): CommunityMessage[] {
  return getActiveCommunityMessages(community, nowMs).filter((m) => m.is_pinned);
}

export function isCommunityUserBlocked(community: CommunityState, employeeId: string): boolean {
  return community.blockedUsers.some((b) => b.employee_id === employeeId);
}

export function getUnreadPersonalDmsCount(
  community: CommunityState,
  employeeId: string,
): number {
  return community.personalMessages.filter((m) => m.recipient_id === employeeId && !m.is_read).length;
}

export function getUnreadCommunityMessagesCount(
  community: CommunityState,
  employeeId: string,
  nowMs: number = Date.now(),
): number {
  const seenMs = parseEpochMillis(community.lastCommunitySeenAt) ?? 0;
  return getActiveCommunityMessages(community, nowMs).filter((msg) => {
    const createdMs = parseEpochMillis(msg.created_at) ?? 0;
    return msg.sender_id !== employeeId && createdMs > seenMs;
  }).length;
}

export function getTotalCommunityUnreadCount(
  community: CommunityState,
  employeeId: string,
  nowMs: number = Date.now(),
): number {
  return (
    getUnacknowledgedAnnouncements(community, employeeId, nowMs).length +
    getUnreadPersonalDmsCount(community, employeeId) +
    getUnreadCommunityMessagesCount(community, employeeId, nowMs)
  );
}

interface AppContextValue {
  state: AppUiState;
  todayRecord: AttendanceRecord | null;
  communityUnreadCount: number;
  selectTab: (tab: AppTab) => void;
  updateMonitorDate: (date: string) => void;
  signIn: (
    email: string,
    password: string,
    rememberEmail: boolean,
    rememberPassword: boolean,
  ) => Promise<void>;
  clearSavedPassword: () => void;
  signOut: () => Promise<void>;
  updateSupabaseConfig: (url: string, key: string) => string;
  resetSupabaseConfig: () => string;
  refreshAll: () => Promise<void>;
  loadCalendarAndLocations: () => Promise<void>;
  removeWorkLocationLocally: (locationId: string) => void;
  updateSalaryProfileLocally: (profile: SalaryProfile) => void;
  recordShortfallAdjustmentLocally: (adjustment: ShortfallAdjustment) => void;
  verifyServerGeofence: (coords: GpsCoords | null) => Promise<GeofenceResult>;
  performCheckIn: (coords: GpsCoords | null, selfieBlob: Blob) => Promise<GeofenceResult>;
  performCheckOut: (
    todayRecord: AttendanceRecord,
    coords: GpsCoords | null,
    selfieBlob: Blob,
  ) => Promise<GeofenceResult>;
  loadMonthlySummary: (monthKey: string) => Promise<void>;
  loadPayrollReport: (monthKey: string, startDay: number, endDay: number) => Promise<void>;
  loadShortfallReport: (monthKey: string) => Promise<string | null>;
  clearCommunityFeedback: () => void;
  dismissAcknowledgePopup: (announcementId: string) => void;
  markCommunityFeedSeen: (emp: Employee) => void;
  acknowledgeAnnouncement: (announcementId: string) => Promise<void>;
  sendCommunityMessage: (text: string, attachment: PendingAttachment | null) => Promise<void>;
  postAnnouncement: (params: {
    title: string;
    body: string;
    isPinned: boolean;
    scheduledAtIso: string | null;
    attachment: PendingAttachment | null;
  }) => Promise<boolean>;
  toggleAnnouncementPin: (announcement: Announcement) => Promise<void>;
  deleteAnnouncement: (announcement: Announcement) => Promise<void>;
  toggleMessagePin: (message: CommunityMessage) => Promise<void>;
  deleteMessage: (message: CommunityMessage) => Promise<boolean>;
  blockUser: (targetEmployee: Employee, reason: string | null) => Promise<void>;
  unblockUser: (employeeId: string, employeeName: string) => Promise<void>;
  setExpiryHours: (hours: number) => Promise<void>;
  sendPersonalDm: (params: {
    recipient: Employee;
    content: string;
    attachment: PendingAttachment | null;
  }) => Promise<boolean>;
  markPersonalMessageRead: (messageId: string) => Promise<void>;
  markAllUnreadDmsRead: () => Promise<void>;
  deletePersonalDm: (dm: PersonalMessage) => Promise<boolean>;
  refreshAuditLogs: () => Promise<void>;
}

const AppContext = createContext<AppContextValue | null>(null);

export const AppProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [state, setState] = useState<AppUiState>(() => ({
    authChecked: false,
    currentEmployee: null,
    authError: null,
    loginLoading: false,
    rememberedEmail: getRememberedEmail(),
    rememberedPassword: getRememberedPassword(),
    supabaseConfig: supabaseClient.reloadConfig(),
    activeTab: AppTab.PUNCH,
    leaveBalance: 0,
    recentHistory: [],
    activeLocations: [],
    allEmployees: [],
    monitorDate: getTodayISO(),
    monitorAttendance: [],
    monitorLoading: false,
    realtimeStatus: RealtimeStatus.OFFLINE,
    lastSyncedAt: null,
    activityEvents: [],
    summary: createInitialSummaryState(),
    payroll: createInitialPayrollState(),
    allLocations: [],
    calendarRows: [],
    shortfallRows: [],
    shortfallLoading: false,
    shortfallMonthKey: getCurrentMonthIST(),
    shortfallAdjustments: {},
    salaryProfiles: {},
    community: DEFAULT_COMMUNITY_STATE,
  }));

  const stateRef = useRef(state);
  stateRef.current = state;

  const stopRealtimeRef = useRef<(() => void) | null>(null);

  const stopRealtime = useCallback(() => {
    if (stopRealtimeRef.current) {
      stopRealtimeRef.current();
      stopRealtimeRef.current = null;
    }
  }, []);

  const loadSelfData = useCallback(async (emp: Employee) => {
    const [balRes, histRes, locRes] = await Promise.allSettled([
      supabaseClient.getEmployeeLeaveBalance(emp.id),
      supabaseClient.fetchAttendanceForEmployee(emp.id, { limit: 10 }),
      supabaseClient.fetchActiveWorkLocations(),
    ]);
    setState((prev) => ({
      ...prev,
      leaveBalance: balRes.status === 'fulfilled' ? balRes.value : prev.leaveBalance,
      recentHistory: histRes.status === 'fulfilled' ? histRes.value : prev.recentHistory,
      activeLocations: locRes.status === 'fulfilled' ? locRes.value : prev.activeLocations,
    }));
  }, []);

  const loadAdminMonitorData = useCallback(async (targetDate: string) => {
    setState((prev) => ({ ...prev, monitorLoading: true }));
    try {
      const [empRes, attRes] = await Promise.allSettled([
        supabaseClient.fetchAllEmployees(),
        supabaseClient.fetchAttendanceForDate(targetDate),
      ]);
      setState((prev) => ({
        ...prev,
        allEmployees: empRes.status === 'fulfilled' ? empRes.value : prev.allEmployees,
        monitorAttendance: attRes.status === 'fulfilled' ? attRes.value : prev.monitorAttendance,
        lastSyncedAt: new Date().toISOString(),
        monitorLoading: false,
      }));
    } catch {
      setState((prev) => ({ ...prev, monitorLoading: false }));
    }
  }, []);

  const loadCalendarAndLocations = useCallback(async () => {
    const [calRes, locRes, salRes] = await Promise.allSettled([
      supabaseClient.fetchMonthlyLeaveCalendar(),
      supabaseClient.fetchAllWorkLocations(),
      supabaseClient.fetchSalaryProfiles(),
    ]);
    setState((prev) => {
      const nextLocs = locRes.status === 'fulfilled' ? locRes.value : prev.allLocations;
      const nextProfiles: Record<string, SalaryProfile> =
        salRes.status === 'fulfilled' && salRes.value.length > 0
          ? Object.fromEntries(salRes.value.map((p) => [p.employee_id, p]))
          : prev.salaryProfiles;
      return {
        ...prev,
        calendarRows: calRes.status === 'fulfilled' ? calRes.value : prev.calendarRows,
        allLocations: nextLocs,
        activeLocations:
          locRes.status === 'fulfilled'
            ? nextLocs.filter((l) => l.is_active)
            : prev.activeLocations,
        salaryProfiles: nextProfiles,
      };
    });
  }, []);

  const loadCommunityData = useCallback(async (emp: Employee) => {
    setState((prev) => ({
      ...prev,
      community: { ...prev.community, loading: true },
    }));
    const lastSeen = getCommunityLastSeenAt(emp.id);

    try {
      let settings = stateRef.current.community.chatSettings;
      try {
        settings = await communityRepo.fetchChatSettings();
      } catch (err) {
        if (isSchemaMissingError(err)) {
          setState((prev) => ({
            ...prev,
            community: {
              ...prev.community,
              loading: false,
              schemaMissing: true,
              lastCommunitySeenAt: lastSeen ?? prev.community.lastCommunitySeenAt,
            },
          }));
          return;
        }
      }

      try {
        await communityRepo.cleanupExpiredCommunityMessages(settings.expiry_hours);
      } catch {
        // non-fatal
      }

      const admin = isEmployeeAdmin(emp);
      const [annRes, readsRes, msgsRes, dmsRes, blockedRes, logsRes] = await Promise.allSettled([
        communityRepo.fetchAnnouncements(admin),
        communityRepo.fetchAnnouncementReads(),
        communityRepo.fetchCommunityMessages(settings.expiry_hours),
        communityRepo.fetchPersonalMessages(emp.id, admin),
        communityRepo.fetchBlockedUsers(),
        admin ? communityRepo.fetchAuditLogs() : Promise.resolve([] as AdminAuditLog[]),
      ]);

      const firstFailure = [annRes, readsRes, msgsRes, dmsRes, blockedRes].find(
        (r): r is PromiseRejectedResult => r.status === 'rejected',
      )?.reason;

      setState((prev) => ({
        ...prev,
        community: {
          ...prev.community,
          announcements:
            annRes.status === 'fulfilled' ? annRes.value : prev.community.announcements,
          announcementReads:
            readsRes.status === 'fulfilled' ? readsRes.value : prev.community.announcementReads,
          communityMessages:
            msgsRes.status === 'fulfilled' ? msgsRes.value : prev.community.communityMessages,
          personalMessages:
            dmsRes.status === 'fulfilled' ? dmsRes.value : prev.community.personalMessages,
          blockedUsers:
            blockedRes.status === 'fulfilled' ? blockedRes.value : prev.community.blockedUsers,
          chatSettings: settings,
          auditLogs: logsRes.status === 'fulfilled' ? logsRes.value : prev.community.auditLogs,
          lastCommunitySeenAt: lastSeen ?? prev.community.lastCommunitySeenAt,
          loading: false,
          schemaMissing: isSchemaMissingError(firstFailure),
        },
      }));
    } catch {
      setState((prev) => ({
        ...prev,
        community: { ...prev.community, loading: false },
      }));
    }
  }, []);

  const handleRealtimeAttendance = useCallback(
    (change: RealtimePostgresChange) => {
      const activeEmp = stateRef.current.currentEmployee;
      if (!activeEmp) return;
      const newRec = change.newRecord;
      const oldId = change.oldRecordId;
      const oldEmpId = change.oldEmployeeId;

      if (newRec?.employee_id === activeEmp.id || oldEmpId === activeEmp.id) {
        void loadSelfData(activeEmp);
      }

      if (isEmployeeAdmin(activeEmp)) {
        setState((prev) => {
          const targetDate = prev.monitorDate;
          let updatedList = prev.monitorAttendance;

          if (change.eventType === 'INSERT' && newRec) {
            if (newRec.attendance_date === targetDate) {
              const exists = prev.monitorAttendance.some((r) => r.id === newRec.id);
              updatedList = exists
                ? prev.monitorAttendance.map((r) => (r.id === newRec.id ? newRec : r))
                : [newRec, ...prev.monitorAttendance];
            }
          } else if (change.eventType === 'UPDATE' && newRec) {
            if (newRec.attendance_date === targetDate) {
              const exists = prev.monitorAttendance.some((r) => r.id === newRec.id);
              updatedList = exists
                ? prev.monitorAttendance.map((r) => (r.id === newRec.id ? newRec : r))
                : [newRec, ...prev.monitorAttendance];
            } else {
              updatedList = prev.monitorAttendance.filter((r) => r.id !== newRec.id);
            }
          } else if (change.eventType === 'DELETE' && oldId) {
            updatedList = prev.monitorAttendance.filter((r) => r.id !== oldId);
          }

          const empId = newRec?.employee_id ?? oldEmpId;
          const matchedEmp = prev.allEmployees.find((e) => e.id === empId);
          const adminAttrInfo = extractAdminAttributionInfo(newRec);

          let actionLabel = 'Record Removed';
          if (change.eventType === 'INSERT') {
            if (newRec?.status === 'rejected') actionLabel = 'Rejected';
            else if (newRec?.check_in_time) actionLabel = 'Checked In';
            else actionLabel = 'Attendance Added';
          } else if (change.eventType === 'UPDATE') {
            if (newRec?.status === 'rejected') actionLabel = 'Rejected';
            else if (adminAttrInfo?.isApproval) actionLabel = 'Approved';
            else if (newRec?.check_out_time) actionLabel = 'Checked Out';
            else actionLabel = 'Record Updated';
          }

          const eventItem: RealtimeActivityEvent = {
            id: `${change.commitTimestamp ?? ''}-${newRec?.id ?? oldId ?? Math.random().toString(36).slice(2)}`,
            eventType: change.eventType,
            employeeName: matchedEmp?.full_name ?? 'Employee',
            employeeCode: matchedEmp?.employee_code ?? 'STAFF',
            status: newRec?.status ?? 'updated',
            actionLabel,
            occurredAt: change.commitTimestamp ?? new Date().toISOString(),
            adminAttribution: adminAttrInfo?.fullText ?? null,
          };

          return {
            ...prev,
            monitorAttendance: updatedList,
            lastSyncedAt: new Date().toISOString(),
            activityEvents: [eventItem, ...prev.activityEvents].slice(0, 40),
          };
        });
      }
    },
    [loadSelfData],
  );

  const startRealtime = useCallback(
    (emp: Employee) => {
      stopRealtime();
      stopRealtimeRef.current = supabaseClient.startRealtime({
        employeeId: emp.id,
        onStatusChanged: (status) => {
          setState((prev) => ({ ...prev, realtimeStatus: status }));
        },
        onAttendanceChange: (change) => {
          handleRealtimeAttendance(change);
        },
        onEmployeesChange: () => {
          const active = stateRef.current.currentEmployee;
          if (active && isEmployeeAdmin(active)) {
            void loadAdminMonitorData(stateRef.current.monitorDate);
          }
        },
        onCommunityTableChange: () => {
          const active = stateRef.current.currentEmployee;
          if (active) {
            void loadCommunityData(active);
          }
        },
      });
    },
    [handleRealtimeAttendance, loadAdminMonitorData, loadCommunityData, stopRealtime],
  );

  const hydrateSession = useCallback(async () => {
    setState((prev) => ({ ...prev, authError: null }));
    let authUserId: string | null = null;
    try {
      authUserId = await supabaseClient.getCurrentAuthUserId();
    } catch {
      authUserId = null;
    }

    if (!authUserId) {
      stopRealtime();
      setState((prev) => ({ ...prev, currentEmployee: null, authChecked: true }));
      return;
    }

    let emp: Employee | null = null;
    try {
      emp = await supabaseClient.fetchEmployeeByAuthUserId(authUserId);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Unknown error';
      stopRealtime();
      setState((prev) => ({
        ...prev,
        authError: `Profile fetch error: ${msg}`,
        currentEmployee: null,
        authChecked: true,
      }));
      return;
    }

    if (!emp || !emp.is_active) {
      stopRealtime();
      setState((prev) => ({
        ...prev,
        authError:
          'Employee profile is not linked or is inactive. Please contact your admin.',
        currentEmployee: null,
        authChecked: true,
      }));
      return;
    }

    const adminUser = isEmployeeAdmin(emp);
    setState((prev) => {
      const nextTab = adminUser ? AppTab.MONITOR : AppTab.PUNCH;
      return {
        ...prev,
        currentEmployee: emp,
        activeTab: nextTab,
        authChecked: true,
      };
    });

    void loadSelfData(emp);
    void loadCommunityData(emp);
    if (adminUser) {
      void loadAdminMonitorData(stateRef.current.monitorDate);
      void loadCalendarAndLocations();
    }
    startRealtime(emp);
  }, [
    loadAdminMonitorData,
    loadCalendarAndLocations,
    loadCommunityData,
    loadSelfData,
    startRealtime,
    stopRealtime,
  ]);

  useEffect(() => {
    void hydrateSession();
    return () => {
      stopRealtime();
    };
  }, [hydrateSession, stopRealtime]);

  const markCommunityFeedSeen = useCallback((emp: Employee) => {
    const nowIso = new Date().toISOString();
    setCommunityLastSeenAt(emp.id, nowIso);
    setState((prev) => ({
      ...prev,
      community: { ...prev.community, lastCommunitySeenAt: nowIso },
    }));
  }, []);

  const selectTab = useCallback(
    (tab: AppTab) => {
      const emp = stateRef.current.currentEmployee;
      if (!emp) return;
      const isAdminOnly =
        tab === AppTab.MONITOR || tab === AppTab.PAYROLL || tab === AppTab.ADMIN;
      if (isAdminOnly && !isEmployeeAdmin(emp)) return;
      setState((prev) => ({ ...prev, activeTab: tab }));
      if (tab === AppTab.COMMUNITY) {
        markCommunityFeedSeen(emp);
      }
    },
    [markCommunityFeedSeen],
  );

  const updateMonitorDate = useCallback(
    (date: string) => {
      const next = date.trim() || getTodayISO();
      setState((prev) => ({ ...prev, monitorDate: next }));
      if (isEmployeeAdmin(stateRef.current.currentEmployee)) {
        void loadAdminMonitorData(next);
      }
    },
    [loadAdminMonitorData],
  );

  const clearSavedPassword = useCallback(() => {
    setRememberedPassword('');
    setState((prev) => ({ ...prev, rememberedPassword: '' }));
  }, []);

  const signIn = useCallback(
    async (
      email: string,
      password: string,
      rememberEmail: boolean,
      rememberPassword: boolean,
    ) => {
      const trimmed = email.trim();
      const shouldSaveEmail = rememberEmail || rememberPassword;
      setRememberedEmail(shouldSaveEmail ? trimmed : '');
      if (!rememberPassword) {
        setRememberedPassword('');
      }
      setState((prev) => ({
        ...prev,
        loginLoading: true,
        authError: null,
        rememberedEmail: shouldSaveEmail ? trimmed : '',
        rememberedPassword: rememberPassword ? prev.rememberedPassword : '',
      }));
      try {
        await supabaseClient.signInWithPassword(trimmed, password);
        if (rememberPassword) {
          setRememberedPassword(password);
          setState((prev) => ({ ...prev, rememberedPassword: password }));
        }
        await hydrateSession();
      } catch (err) {
        const msg =
          err instanceof Error ? err.message : 'Login failed. Check your connection.';
        setState((prev) => ({ ...prev, authError: msg }));
      } finally {
        setState((prev) => ({ ...prev, loginLoading: false }));
      }
    },
    [hydrateSession],
  );

  const signOut = useCallback(async () => {
    stopRealtime();
    await supabaseClient.signOut();
    setState((prev) => ({
      ...prev,
      currentEmployee: null,
      authError: null,
      allEmployees: [],
      monitorAttendance: [],
      activityEvents: [],
      recentHistory: [],
      leaveBalance: 0,
      realtimeStatus: RealtimeStatus.OFFLINE,
      community: DEFAULT_COMMUNITY_STATE,
    }));
  }, [stopRealtime]);

  const updateSupabaseConfig = useCallback((url: string, key: string): string => {
    saveStoredSupabaseConfig(url, key);
    const cfg = supabaseClient.reloadConfig();
    setState((prev) => ({ ...prev, supabaseConfig: cfg }));
    return 'Supabase project updated. You can sign in now.';
  }, []);

  const resetSupabaseConfig = useCallback((): string => {
    resetStoredSupabaseConfig();
    const cfg = supabaseClient.reloadConfig();
    setState((prev) => ({ ...prev, supabaseConfig: cfg }));
    return 'Restored default project credentials.';
  }, []);

  const refreshAll = useCallback(async () => {
    const emp = stateRef.current.currentEmployee;
    if (!emp) return;
    await Promise.all([
      loadSelfData(emp),
      loadCommunityData(emp),
      ...(isEmployeeAdmin(emp)
        ? [loadAdminMonitorData(stateRef.current.monitorDate), loadCalendarAndLocations()]
        : []),
    ]);
  }, [loadAdminMonitorData, loadCalendarAndLocations, loadCommunityData, loadSelfData]);

  const removeWorkLocationLocally = useCallback((locationId: string) => {
    setState((prev) => ({
      ...prev,
      allLocations: prev.allLocations.filter((l) => l.id !== locationId),
      activeLocations: prev.activeLocations.filter((l) => l.id !== locationId),
    }));
  }, []);

  const updateSalaryProfileLocally = useCallback((profile: SalaryProfile) => {
    setState((prev) => {
      const nextProfiles = { ...prev.salaryProfiles, [profile.employee_id]: profile };
      const applyProfile = (row: MonthlyReportRow) =>
        row.employee_id === profile.employee_id
          ? {
              ...row,
              monthly_salary: profile.monthly_salary,
              allowances: profile.allowances,
              pf_deduction: profile.pf_deduction,
              gratuity_deduction: profile.gratuity_deduction,
              other_deductions: profile.other_deductions,
            }
          : row;
      return {
        ...prev,
        salaryProfiles: nextProfiles,
        payroll: {
          ...prev.payroll,
          rows: prev.payroll.rows.map(applyProfile),
        },
        shortfallRows: prev.shortfallRows.map(applyProfile),
      };
    });
  }, []);

  const recordShortfallAdjustmentLocally = useCallback((adjustment: ShortfallAdjustment) => {
    setState((prev) => {
      const nextAdjustments =
        prev.shortfallMonthKey === adjustment.month_key
          ? { ...prev.shortfallAdjustments, [adjustment.employee_id]: adjustment }
          : prev.shortfallAdjustments;
      const applyAdj = (row: MonthlyReportRow) =>
        row.employee_id === adjustment.employee_id
          ? {
              ...row,
              leave_balance: adjustment.new_leave_balance,
              adjusted_payable: adjustment.adjusted_payable,
              is_shortfall_adjusted: true,
            }
          : row;
      return {
        ...prev,
        shortfallAdjustments: nextAdjustments,
        shortfallRows: prev.shortfallRows.map(applyAdj),
        payroll: {
          ...prev.payroll,
          rows:
            prev.payroll.monthKey === adjustment.month_key
              ? prev.payroll.rows.map(applyAdj)
              : prev.payroll.rows,
        },
      };
    });
  }, []);

  // --- Punch Clock ---

  const verifyServerGeofence = useCallback(async (coords: GpsCoords | null) => {
    validateGPSAccuracy(coords);
    const locs = await supabaseClient.fetchActiveWorkLocations();
    setState((prev) => ({ ...prev, activeLocations: locs }));
    const result = evaluateGeofence(coords, locs);
    if (!result.allowed) {
      throw new Error(
        `You are ${result.distanceM}m away from allowed location (${result.locName}). Allowed radius is ${result.radiusM}m.`,
      );
    }
    return result;
  }, []);

  const performCheckIn = useCallback(
    async (coords: GpsCoords | null, selfieBlob: Blob) => {
      const emp = stateRef.current.currentEmployee;
      if (!emp) throw new Error('Session expired. Please sign in again.');
      const locCheck = await verifyServerGeofence(coords);
      const validCoords = coords!;
      const today = getTodayISO();
      const filePath = `${emp.id}/${today}_checkin_${Date.now()}.jpg`;
      await supabaseClient.uploadSelfie(filePath, selfieBlob);
      await supabaseClient.insertAttendanceCheckIn({
        employeeId: emp.id,
        attendanceDate: today,
        checkInTime: new Date().toISOString(),
        lat: validCoords.lat,
        lng: validCoords.lng,
        accuracyM: validCoords.accuracyM,
        selfieUrl: filePath,
      });
      await refreshAll();
      return locCheck;
    },
    [refreshAll, verifyServerGeofence],
  );

  const performCheckOut = useCallback(
    async (todayRec: AttendanceRecord, coords: GpsCoords | null, selfieBlob: Blob) => {
      const emp = stateRef.current.currentEmployee;
      if (!emp) throw new Error('Session expired. Please sign in again.');
      const locCheck = await verifyServerGeofence(coords);
      const validCoords = coords!;
      const today = getTodayISO();
      const filePath = `${emp.id}/${today}_checkout_${Date.now()}.jpg`;
      await supabaseClient.uploadSelfie(filePath, selfieBlob);
      const combinedRemarks = [
        todayRec.remarks?.trim() || null,
        `Checkout GPS: ${validCoords.lat},${validCoords.lng} (±${validCoords.accuracyM}m)`,
        `Checkout Selfie: ${filePath}`,
      ]
        .filter((v): v is string => Boolean(v))
        .join(' | ');
      await supabaseClient.updateAttendanceCheckOut({
        recordId: todayRec.id,
        attendanceDate: today,
        checkOutTime: new Date().toISOString(),
        remarks: combinedRemarks,
      });
      await refreshAll();
      return locCheck;
    },
    [refreshAll, verifyServerGeofence],
  );

  const resolveEmployeeId = (row: MonthlyReportRow): string | null => {
    if (row.employee_id?.trim()) return row.employee_id;
    return (
      stateRef.current.allEmployees.find((e) => e.employee_code === row.employee_code)?.id ?? null
    );
  };

  const mergeReportRowWithStatutoryAndShortfall = (
    row: MonthlyReportRow,
    profile?: SalaryProfile,
    adjustment?: ShortfallAdjustment,
  ): MonthlyReportRow => {
    const allowances = profile?.allowances ?? row.allowances ?? 0;
    const pf = profile?.pf_deduction ?? row.pf_deduction ?? 0;
    const gratuity = profile?.gratuity_deduction ?? row.gratuity_deduction ?? 0;
    const otherDed = profile?.other_deductions ?? row.other_deductions ?? 0;
    const monthlySal =
      profile && profile.monthly_salary > 0 ? profile.monthly_salary : row.monthly_salary ?? 0;
    const adjustedPay = adjustment?.adjusted_payable ?? row.adjusted_payable ?? null;
    const isAdjusted = Boolean(adjustment) || Boolean(row.is_shortfall_adjusted);
    const leaveBal = adjustment?.new_leave_balance ?? row.leave_balance ?? 0;
    return {
      ...row,
      monthly_salary: monthlySal,
      allowances,
      pf_deduction: pf,
      gratuity_deduction: gratuity,
      other_deductions: otherDed,
      adjusted_payable: adjustedPay,
      is_shortfall_adjusted: isAdjusted,
      leave_balance: leaveBal,
    };
  };

  // --- Monthly Summary ---

  const loadMonthlySummary = useCallback(async (monthKey: string) => {
    const emp = stateRef.current.currentEmployee;
    if (!emp) return;
    const targetMonth = monthKey.trim() || getCurrentMonthIST();

    setState((prev) => ({
      ...prev,
      summary: { ...prev.summary, monthKey: targetMonth, loading: true, errorMsg: null },
    }));

    try {
      let row: MonthlyReportRow | null = null;
      try {
        row = await supabaseClient.getMyMonthlySummary(targetMonth);
      } catch {
        row = null;
      }
      if (!row) {
        try {
          const repRows = await supabaseClient.getMonthlyReportAndPayroll(targetMonth, 1, 31);
          row =
            repRows.find(
              (r) => r.employee_id === emp.id || r.employee_code === emp.employee_code,
            ) ?? null;
        } catch {
          row = null;
        }
      }

      const [profiles, adjustments] = await Promise.all([
        supabaseClient.fetchSalaryProfiles().catch(() => [] as SalaryProfile[]),
        supabaseClient.fetchShortfallAdjustments(targetMonth).catch(() => [] as ShortfallAdjustment[]),
      ]);
      const empProfile = profiles.find((p) => p.employee_id === emp.id);
      const empAdj = adjustments.find((a) => a.employee_id === emp.id);

      if (!row) {
        const bal = await supabaseClient.getEmployeeLeaveBalance(emp.id).catch(() => 0);
        const lastDay = getDaysInMonth(targetMonth);
        const startDate = `${targetMonth}-01`;
        const endDate = `${targetMonth}-${String(lastDay).padStart(2, '0')}`;
        const attRows = await supabaseClient.fetchAttendanceForEmployee(emp.id, {
          limit: 100,
          startDate,
          endDate,
        });
        let pDays = 0;
        let hDays = 0;
        let lDays = 0;
        let aDays = 0;
        for (const item of attRows) {
          if (item.status === 'present') pDays += 1;
          else if (item.status === 'half_day') hDays += 0.5;
          else if (item.status === 'leave') lDays += 1;
          else if (item.status === 'absent') aDays += 1;
        }
        setState((prev) => ({
          ...prev,
          summary: {
            monthKey: targetMonth,
            loading: false,
            errorMsg: null,
            attendance: `${formatDayCount(pDays + hDays)}d`,
            leave: `${formatDayCount(lDays)}d`,
            absent: `${formatDayCount(aDays)}d`,
            balance: bal,
            payout: 'Admin Setup Pending',
            detail: `Estimated payout for ${targetMonth} will appear once your salary profile is configured by an admin.`,
            baseSalary: 0,
            allowances: 0,
            pfDeduction: 0,
            gratuityDeduction: 0,
            otherDeductions: 0,
            totalDeductions: 0,
            adjustedPayable: null,
          },
        }));
      } else {
        const mergedRow = mergeReportRowWithStatutoryAndShortfall(row, empProfile, empAdj);
        const attTotal = (mergedRow.present_days || 0) + (mergedRow.half_days || 0) * 0.5;
        const leaveTotal =
          mergedRow.leave_days > 0 ? mergedRow.leave_days : mergedRow.paid_leave_used;
        const absentTotal =
          mergedRow.unpaid_leave_days > 0
            ? mergedRow.unpaid_leave_days
            : mergedRow.absent_days ?? 0;
        const basePayable = getRowEffectiveBasePayable(mergedRow);
        const netPayable = getRowNetPayable(mergedRow);
        const totalDeds = getRowTotalDeductions(mergedRow);

        const detailParts = [
          `Month Rule: ${formatDayCount(mergedRow.holiday_days)}d`,
          `Payable: ${formatDayCount(mergedRow.payable_days)}d`,
          mergedRow.monthly_salary > 0
            ? `Monthly Rate: ${formatInr(mergedRow.monthly_salary)}`
            : null,
          mergedRow.adjusted_payable != null
            ? `Shortfall Adjusted: ${formatInr(mergedRow.adjusted_payable)}`
            : null,
        ].filter((v): v is string => Boolean(v));

        setState((prev) => ({
          ...prev,
          summary: {
            monthKey: targetMonth,
            loading: false,
            errorMsg: null,
            attendance: `${formatDayCount(attTotal)}d`,
            leave: `${formatDayCount(leaveTotal)}d`,
            absent: `${formatDayCount(absentTotal)}d`,
            balance: mergedRow.leave_balance,
            payout:
              netPayable > 0 || basePayable > 0
                ? formatInr(netPayable)
                : 'Admin Setup Pending',
            detail: detailParts.join(' · '),
            baseSalary: basePayable,
            allowances: mergedRow.allowances,
            pfDeduction: mergedRow.pf_deduction,
            gratuityDeduction: mergedRow.gratuity_deduction,
            otherDeductions: mergedRow.other_deductions,
            totalDeductions: totalDeds,
            adjustedPayable: mergedRow.adjusted_payable ?? null,
          },
        }));
      }
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Unknown error';
      setState((prev) => ({
        ...prev,
        summary: {
          ...prev.summary,
          loading: false,
          errorMsg: `Could not load summary: ${msg}`,
        },
      }));
    }
  }, []);

  // --- Payroll ---

  const loadPayrollReport = useCallback(
    async (monthKey: string, startDay: number, endDay: number) => {
      const targetMonth = monthKey.trim() || getCurrentMonthIST();
      setState((prev) => ({
        ...prev,
        payroll: {
          ...prev.payroll,
          monthKey: targetMonth,
          startDay,
          endDay,
          loading: true,
          feedback: null,
        },
      }));

      try {
        const [rawList, profiles, adjustments] = await Promise.all([
          supabaseClient.getMonthlyReportAndPayroll(targetMonth, startDay, endDay),
          supabaseClient.fetchSalaryProfiles().catch(() => [] as SalaryProfile[]),
          supabaseClient.fetchShortfallAdjustments(targetMonth).catch(() => [] as ShortfallAdjustment[]),
        ]);
        const profileMap = Object.fromEntries(profiles.map((p) => [p.employee_id, p]));
        const adjMap = Object.fromEntries(adjustments.map((a) => [a.employee_id, a]));

        const merged = rawList.map((row) => {
          const empId = resolveEmployeeId(row);
          return mergeReportRowWithStatutoryAndShortfall(
            row,
            empId ? profileMap[empId] : undefined,
            empId ? adjMap[empId] : undefined,
          );
        });

        setState((prev) => ({
          ...prev,
          salaryProfiles: Object.keys(profileMap).length > 0 ? profileMap : prev.salaryProfiles,
          shortfallAdjustments:
            prev.shortfallMonthKey === targetMonth
              ? { ...prev.shortfallAdjustments, ...adjMap }
              : prev.shortfallAdjustments,
          payroll: {
            ...prev.payroll,
            rows: merged,
            loading: false,
            feedback: {
              text: `Loaded report for ${targetMonth} (${merged.length} employees).`,
              isError: false,
            },
          },
        }));
      } catch (err) {
        const msg = err instanceof Error ? err.message : 'Unknown error';
        setState((prev) => ({
          ...prev,
          payroll: {
            ...prev.payroll,
            loading: false,
            feedback: { text: `Report error: ${msg}`, isError: true },
          },
        }));
      }
    },
    [],
  );

  // --- Shortfall ---

  const loadShortfallReport = useCallback(async (monthKey: string): Promise<string | null> => {
    const targetMonth = monthKey.trim() || getCurrentMonthIST();
    setState((prev) => ({ ...prev, shortfallLoading: true, shortfallMonthKey: targetMonth }));
    try {
      const [rawList, profiles, adjustments] = await Promise.all([
        supabaseClient.getMonthlyReportAndPayroll(targetMonth, 1, 31),
        supabaseClient.fetchSalaryProfiles().catch(() => [] as SalaryProfile[]),
        supabaseClient.fetchShortfallAdjustments(targetMonth).catch(() => [] as ShortfallAdjustment[]),
      ]);
      const profileMap = Object.fromEntries(profiles.map((p) => [p.employee_id, p]));
      const adjMap = Object.fromEntries(adjustments.map((a) => [a.employee_id, a]));

      const existingLocal =
        stateRef.current.shortfallMonthKey === targetMonth
          ? stateRef.current.shortfallAdjustments
          : {};
      const combinedAdj = { ...existingLocal, ...adjMap };

      const merged = rawList.map((row) => {
        const empId = resolveEmployeeId(row);
        return mergeReportRowWithStatutoryAndShortfall(
          row,
          empId ? profileMap[empId] : undefined,
          empId ? combinedAdj[empId] : undefined,
        );
      });

      setState((prev) => ({
        ...prev,
        shortfallRows: merged,
        shortfallLoading: false,
        shortfallMonthKey: targetMonth,
        shortfallAdjustments: combinedAdj,
        salaryProfiles: Object.keys(profileMap).length > 0 ? profileMap : prev.salaryProfiles,
      }));
      return null;
    } catch (err) {
      setState((prev) => ({ ...prev, shortfallLoading: false }));
      const msg = err instanceof Error ? err.message : 'Unknown error';
      return `Failed to load month-end settlement: ${msg}`;
    }
  }, []);

  // --- Community Actions ---

  const setCommunityFeedback = useCallback((text: string, isError: boolean) => {
    setState((prev) => ({
      ...prev,
      community: { ...prev.community, feedback: { text, isError } },
    }));
  }, []);

  const clearCommunityFeedback = useCallback(() => {
    setState((prev) => ({
      ...prev,
      community: { ...prev.community, feedback: null },
    }));
  }, []);

  const dismissAcknowledgePopup = useCallback((announcementId: string) => {
    setState((prev) => ({
      ...prev,
      community: {
        ...prev.community,
        dismissedPopupIds: Array.from(
          new Set([...prev.community.dismissedPopupIds, announcementId]),
        ),
      },
    }));
  }, []);

  const acknowledgeAnnouncement = useCallback(
    async (announcementId: string) => {
      const emp = stateRef.current.currentEmployee;
      if (!emp) return;
      try {
        await communityRepo.acknowledgeAnnouncement(announcementId, emp);
        await loadCommunityData(emp);
      } catch (err) {
        const msg = err instanceof Error ? err.message : 'Unknown error';
        setCommunityFeedback(`Could not record acknowledgment: ${msg}`, true);
      }
    },
    [loadCommunityData, setCommunityFeedback],
  );

  const sendCommunityMessage = useCallback(
    async (text: string, attachment: PendingAttachment | null) => {
      const emp = stateRef.current.currentEmployee;
      if (!emp) return;
      const comm = stateRef.current.community;
      if (isCommunityUserBlocked(comm, emp.id)) {
        setCommunityFeedback('You are currently blocked from posting in community chat.', true);
        return;
      }
      if (getUnacknowledgedAnnouncements(comm, emp.id).length > 0) {
        setCommunityFeedback('Please acknowledge the latest announcement before messaging.', true);
        return;
      }
      const cleanText = text.trim();
      const admin = isEmployeeAdmin(emp);
      if (!cleanText && (!admin || !attachment)) return;

      setState((prev) => ({
        ...prev,
        community: { ...prev.community, sending: true, feedback: null },
      }));

      try {
        let uploadedPath: string | null = null;
        let uploadedName: string | null = null;
        let uploadedMime: string | null = null;
        if (admin && attachment) {
          uploadedPath = await communityRepo.uploadCommunityAttachment(
            `chat/${emp.id}`,
            attachment.fileName,
            attachment.blob,
            attachment.mimeType,
          );
          uploadedName = attachment.fileName;
          uploadedMime = attachment.mimeType;
        }
        await communityRepo.sendCommunityMessage({
          sender: emp,
          content: cleanText,
          expiryHours: stateRef.current.community.chatSettings.expiry_hours,
          attachmentUrl: uploadedPath,
          attachmentName: uploadedName,
          attachmentMime: uploadedMime,
        });
        markCommunityFeedSeen(emp);
        await loadCommunityData(emp);
      } catch (err) {
        const msg = err instanceof Error ? err.message : 'Unknown error';
        setCommunityFeedback(`Message failed: ${msg}`, true);
      } finally {
        setState((prev) => ({
          ...prev,
          community: { ...prev.community, sending: false },
        }));
      }
    },
    [loadCommunityData, markCommunityFeedSeen, setCommunityFeedback],
  );

  const postAnnouncement = useCallback(
    async (params: {
      title: string;
      body: string;
      isPinned: boolean;
      scheduledAtIso: string | null;
      attachment: PendingAttachment | null;
    }): Promise<boolean> => {
      const emp = stateRef.current.currentEmployee;
      if (!emp || !isEmployeeAdmin(emp)) return false;
      if (!params.title.trim() || !params.body.trim()) {
        setCommunityFeedback('Title and announcement message are required.', true);
        return false;
      }

      setState((prev) => ({
        ...prev,
        community: { ...prev.community, sending: true, feedback: null },
      }));

      try {
        let uploadedPath: string | null = null;
        let uploadedName: string | null = null;
        let uploadedMime: string | null = null;
        if (params.attachment) {
          uploadedPath = await communityRepo.uploadCommunityAttachment(
            `announcements/${emp.id}`,
            params.attachment.fileName,
            params.attachment.blob,
            params.attachment.mimeType,
          );
          uploadedName = params.attachment.fileName;
          uploadedMime = params.attachment.mimeType;
        }

        const created = await communityRepo.createAnnouncement({
          author: emp,
          title: params.title,
          body: params.body,
          isPinned: params.isPinned,
          scheduledAtIso: params.scheduledAtIso,
          attachmentUrl: uploadedPath,
          attachmentName: uploadedName,
          attachmentMime: uploadedMime,
        });

        if (!params.scheduledAtIso) {
          await communityRepo.acknowledgeAnnouncement(created.id, emp).catch(() => {});
        }
        await loadCommunityData(emp);
        setCommunityFeedback(
          params.scheduledAtIso ? 'Announcement scheduled.' : 'Announcement published.',
          false,
        );
        return true;
      } catch (err) {
        const msg = err instanceof Error ? err.message : 'Unknown error';
        setCommunityFeedback(`Failed to publish announcement: ${msg}`, true);
        return false;
      } finally {
        setState((prev) => ({
          ...prev,
          community: { ...prev.community, sending: false },
        }));
      }
    },
    [loadCommunityData, setCommunityFeedback],
  );

  const toggleAnnouncementPin = useCallback(
    async (announcement: Announcement) => {
      const emp = stateRef.current.currentEmployee;
      if (!emp || !isEmployeeAdmin(emp)) return;
      try {
        await communityRepo.setAnnouncementPinned(emp, announcement, !announcement.is_pinned);
        await loadCommunityData(emp);
        setCommunityFeedback(
          !announcement.is_pinned ? 'Announcement pinned.' : 'Announcement unpinned.',
          false,
        );
      } catch (err) {
        const msg = err instanceof Error ? err.message : 'Unknown error';
        setCommunityFeedback(`Failed to update pin: ${msg}`, true);
      }
    },
    [loadCommunityData, setCommunityFeedback],
  );

  const deleteAnnouncement = useCallback(
    async (announcement: Announcement) => {
      const emp = stateRef.current.currentEmployee;
      if (!emp || !isEmployeeAdmin(emp)) return;
      try {
        await communityRepo.deleteAnnouncement(emp, announcement);
        await loadCommunityData(emp);
        setCommunityFeedback('Announcement deleted.', false);
      } catch (err) {
        const msg = err instanceof Error ? err.message : 'Unknown error';
        setCommunityFeedback(`Failed to delete announcement: ${msg}`, true);
      }
    },
    [loadCommunityData, setCommunityFeedback],
  );

  const toggleMessagePin = useCallback(
    async (message: CommunityMessage) => {
      const emp = stateRef.current.currentEmployee;
      if (!emp || !isEmployeeAdmin(emp)) return;
      try {
        await communityRepo.setCommunityMessagePinned(emp, message, !message.is_pinned);
        await loadCommunityData(emp);
        setCommunityFeedback(
          !message.is_pinned ? 'Message pinned.' : 'Message unpinned.',
          false,
        );
      } catch (err) {
        const msg = err instanceof Error ? err.message : 'Unknown error';
        setCommunityFeedback(`Failed to update pin: ${msg}`, true);
      }
    },
    [loadCommunityData, setCommunityFeedback],
  );

  const deleteMessage = useCallback(
    async (message: CommunityMessage): Promise<boolean> => {
      const emp = stateRef.current.currentEmployee;
      if (!emp || (!isEmployeeAdmin(emp) && message.sender_id !== emp.id)) {
        return false;
      }
      try {
        await communityRepo.deleteCommunityMessage(emp, message);
        setState((prev) => ({
          ...prev,
          community: {
            ...prev.community,
            communityMessages: prev.community.communityMessages.filter(
              (m) => m.id !== message.id,
            ),
          },
        }));
        await loadCommunityData(emp);
        setCommunityFeedback('Message deleted.', false);
        return true;
      } catch (err) {
        const msg = err instanceof Error ? err.message : 'Unknown error';
        setCommunityFeedback(`Failed to delete message: ${msg}`, true);
        return false;
      }
    },
    [loadCommunityData, setCommunityFeedback],
  );

  const blockUser = useCallback(
    async (targetEmployee: Employee, reason: string | null) => {
      const emp = stateRef.current.currentEmployee;
      if (!emp || !isEmployeeAdmin(emp)) return;
      if (targetEmployee.id === emp.id) {
        setCommunityFeedback('You cannot block yourself.', true);
        return;
      }
      try {
        await communityRepo.blockUser(emp, targetEmployee, reason);
        await loadCommunityData(emp);
        setCommunityFeedback(`${targetEmployee.full_name} blocked from community chat.`, false);
      } catch (err) {
        const msg = err instanceof Error ? err.message : 'Unknown error';
        setCommunityFeedback(`Failed to block user: ${msg}`, true);
      }
    },
    [loadCommunityData, setCommunityFeedback],
  );

  const unblockUser = useCallback(
    async (employeeId: string, employeeName: string) => {
      const emp = stateRef.current.currentEmployee;
      if (!emp || !isEmployeeAdmin(emp)) return;
      try {
        await communityRepo.unblockUser(emp, employeeId, employeeName);
        await loadCommunityData(emp);
        setCommunityFeedback(`${employeeName} unblocked.`, false);
      } catch (err) {
        const msg = err instanceof Error ? err.message : 'Unknown error';
        setCommunityFeedback(`Failed to unblock user: ${msg}`, true);
      }
    },
    [loadCommunityData, setCommunityFeedback],
  );

  const setExpiryHours = useCallback(
    async (hours: number) => {
      const emp = stateRef.current.currentEmployee;
      if (!emp || !isEmployeeAdmin(emp)) return;
      try {
        await communityRepo.updateChatExpiryHours(emp, hours);
        await loadCommunityData(emp);
        setCommunityFeedback(`Auto-expiry set to ${hours}h.`, false);
      } catch (err) {
        const msg = err instanceof Error ? err.message : 'Unknown error';
        setCommunityFeedback(`Failed to update timer: ${msg}`, true);
      }
    },
    [loadCommunityData, setCommunityFeedback],
  );

  const sendPersonalDm = useCallback(
    async (params: {
      recipient: Employee;
      content: string;
      attachment: PendingAttachment | null;
    }): Promise<boolean> => {
      const emp = stateRef.current.currentEmployee;
      if (!emp || !isEmployeeAdmin(emp)) return false;
      const clean = params.content.trim();
      if (!clean && !params.attachment) {
        setCommunityFeedback('Enter a message or attach a file.', true);
        return false;
      }
      setState((prev) => ({
        ...prev,
        community: { ...prev.community, sending: true, feedback: null },
      }));

      try {
        let uploadedPath: string | null = null;
        let uploadedName: string | null = null;
        let uploadedMime: string | null = null;
        if (params.attachment) {
          uploadedPath = await communityRepo.uploadCommunityAttachment(
            `dm/${emp.id}`,
            params.attachment.fileName,
            params.attachment.blob,
            params.attachment.mimeType,
          );
          uploadedName = params.attachment.fileName;
          uploadedMime = params.attachment.mimeType;
        }
        await communityRepo.sendPersonalMessage({
          sender: emp,
          recipient: params.recipient,
          content: clean,
          attachmentUrl: uploadedPath,
          attachmentName: uploadedName,
          attachmentMime: uploadedMime,
        });
        await loadCommunityData(emp);
        setCommunityFeedback(`Personal message sent to ${params.recipient.full_name}.`, false);
        return true;
      } catch (err) {
        const msg = err instanceof Error ? err.message : 'Unknown error';
        setCommunityFeedback(`Failed to send DM: ${msg}`, true);
        return false;
      } finally {
        setState((prev) => ({
          ...prev,
          community: { ...prev.community, sending: false },
        }));
      }
    },
    [loadCommunityData, setCommunityFeedback],
  );

  const markPersonalMessageRead = useCallback(
    async (messageId: string) => {
      const emp = stateRef.current.currentEmployee;
      if (!emp) return;
      try {
        await communityRepo.markPersonalMessageRead(messageId);
        await loadCommunityData(emp);
      } catch {
        // non-fatal
      }
    },
    [loadCommunityData],
  );

  const markAllUnreadDmsRead = useCallback(async () => {
    const emp = stateRef.current.currentEmployee;
    if (!emp) return;
    const unread = stateRef.current.community.personalMessages.filter(
      (m) => m.recipient_id === emp.id && !m.is_read,
    );
    if (unread.length === 0) return;
    await Promise.allSettled(
      unread.map((m) => communityRepo.markPersonalMessageRead(m.id)),
    );
    await loadCommunityData(emp);
  }, [loadCommunityData]);

  const deletePersonalDm = useCallback(
    async (dm: PersonalMessage): Promise<boolean> => {
      const emp = stateRef.current.currentEmployee;
      if (
        !emp ||
        (!isEmployeeAdmin(emp) && dm.recipient_id !== emp.id && dm.sender_id !== emp.id)
      ) {
        return false;
      }
      try {
        await communityRepo.deletePersonalMessage(emp, dm);
        setState((prev) => ({
          ...prev,
          community: {
            ...prev.community,
            personalMessages: prev.community.personalMessages.filter((m) => m.id !== dm.id),
          },
        }));
        await loadCommunityData(emp);
        setCommunityFeedback('Direct message deleted.', false);
        return true;
      } catch (err) {
        const msg = err instanceof Error ? err.message : 'Unknown error';
        setCommunityFeedback(`Failed to delete direct message: ${msg}`, true);
        return false;
      }
    },
    [loadCommunityData, setCommunityFeedback],
  );

  const refreshAuditLogs = useCallback(async () => {
    const emp = stateRef.current.currentEmployee;
    if (!emp || !isEmployeeAdmin(emp)) return;
    try {
      const logs = await communityRepo.fetchAuditLogs();
      setState((prev) => ({
        ...prev,
        community: { ...prev.community, auditLogs: logs },
      }));
    } catch {
      // non-fatal
    }
  }, []);

  const today = getTodayISO();
  const todayRecord = state.recentHistory.find((r) => r.attendance_date === today) ?? null;
  const communityUnreadCount = state.currentEmployee
    ? getTotalCommunityUnreadCount(state.community, state.currentEmployee.id)
    : 0;

  return (
    <AppContext.Provider
      value={{
        state,
        todayRecord,
        communityUnreadCount,
        selectTab,
        updateMonitorDate,
        signIn,
        clearSavedPassword,
        signOut,
        updateSupabaseConfig,
        resetSupabaseConfig,
        refreshAll,
        loadCalendarAndLocations,
        removeWorkLocationLocally,
        updateSalaryProfileLocally,
        recordShortfallAdjustmentLocally,
        verifyServerGeofence,
        performCheckIn,
        performCheckOut,
        loadMonthlySummary,
        loadPayrollReport,
        loadShortfallReport,
        clearCommunityFeedback,
        dismissAcknowledgePopup,
        markCommunityFeedSeen,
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
      }}
    >
      {children}
    </AppContext.Provider>
  );
};

export function useApp(): AppContextValue {
  const ctx = useContext(AppContext);
  if (!ctx) throw new Error('useApp must be used inside AppProvider');
  return ctx;
}
