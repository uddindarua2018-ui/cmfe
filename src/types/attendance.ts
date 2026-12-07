export enum UserRole {
  EMPLOYEE = 'employee',
  ADMIN = 'admin',
  SUPER_ADMIN = 'super_admin',
}

export function parseUserRole(value?: string | null): UserRole {
  switch (value?.toLowerCase()) {
    case 'admin':
      return UserRole.ADMIN;
    case 'super_admin':
      return UserRole.SUPER_ADMIN;
    default:
      return UserRole.EMPLOYEE;
  }
}

export enum AttendanceStatus {
  PRESENT = 'present',
  HALF_DAY = 'half_day',
  LEAVE = 'leave',
  ABSENT = 'absent',
  REJECTED = 'rejected',
}

export const ATTENDANCE_STATUS_META: Record<
  AttendanceStatus,
  { apiValue: AttendanceStatus; label: string }
> = {
  [AttendanceStatus.PRESENT]: { apiValue: AttendanceStatus.PRESENT, label: 'Present' },
  [AttendanceStatus.HALF_DAY]: { apiValue: AttendanceStatus.HALF_DAY, label: 'Half Day' },
  [AttendanceStatus.LEAVE]: { apiValue: AttendanceStatus.LEAVE, label: 'Leave' },
  [AttendanceStatus.ABSENT]: { apiValue: AttendanceStatus.ABSENT, label: 'Absent' },
  [AttendanceStatus.REJECTED]: { apiValue: AttendanceStatus.REJECTED, label: 'Rejected' },
};

export function parseAttendanceStatus(value?: string | null): AttendanceStatus {
  switch (value?.toLowerCase()) {
    case 'present':
      return AttendanceStatus.PRESENT;
    case 'half_day':
      return AttendanceStatus.HALF_DAY;
    case 'leave':
      return AttendanceStatus.LEAVE;
    case 'absent':
      return AttendanceStatus.ABSENT;
    case 'rejected':
      return AttendanceStatus.REJECTED;
    default:
      return AttendanceStatus.PRESENT;
  }
}

export function isEmployeeAdmin(employee: Pick<Employee, 'role'> | null | undefined): boolean {
  return employee?.role === 'admin' || employee?.role === 'super_admin';
}

export interface Employee {
  id: string;
  employee_code: string;
  full_name: string;
  role: string;
  joining_date?: string | null;
  auth_user_id?: string | null;
  is_active: boolean;
}

export interface AttendanceRecord {
  id: string;
  employee_id: string;
  attendance_date: string;
  check_in_time?: string | null;
  check_out_time?: string | null;
  lat?: number | null;
  lng?: number | null;
  accuracy_m?: number | null;
  selfie_url?: string | null;
  status: string;
  marked_via?: string | null;
  remarks?: string | null;
  action_by_id?: string | null;
  action_by_name?: string | null;
  action_by_code?: string | null;
  action_by_role?: string | null;
  action_type?: string | null;
  action_label?: string | null;
  action_at?: string | null;
}

export interface WorkLocation {
  id?: string | null;
  name: string;
  lat: number;
  lng: number;
  radius_m: number;
  is_active: boolean;
}

export interface MonthlyLeaveCalendarRow {
  month_key: string;
  allowed_leaves: number;
  notes?: string | null;
}

export interface SalaryProfile {
  employee_id: string;
  monthly_salary: number;
  monthly_leave_quota: number;
  allowances: number;
  pf_deduction: number;
  gratuity_deduction: number;
  other_deductions: number;
  net_salary: number;
}

export interface ShortfallAdjustment {
  id?: string;
  month_key: string;
  employee_id: string;
  leave_delta: number;
  previous_leave_balance: number;
  new_leave_balance: number;
  original_payable: number;
  adjusted_payable: number;
  reason?: string | null;
  adjusted_by_name?: string | null;
  adjusted_at: string;
}

export interface MonthlyReportRow {
  employee_id?: string | null;
  month_key: string;
  employee_code: string;
  full_name: string;
  is_active: boolean;
  present_days: number;
  half_days: number;
  leave_days: number;
  rejected_days: number;
  holiday_days: number;
  paid_leave_used: number;
  unpaid_leave_days: number;
  payable_days: number;
  monthly_salary: number;
  estimated_salary: number;
  leave_balance: number;
  absent_days?: number | null;
  payout_amount?: number | null;
  allowances: number;
  pf_deduction: number;
  gratuity_deduction: number;
  other_deductions: number;
  adjusted_payable?: number | null;
  is_shortfall_adjusted: boolean;
}

export enum RealtimeStatus {
  CONNECTING = 'CONNECTING',
  LIVE = 'LIVE',
  ERROR = 'ERROR',
  OFFLINE = 'OFFLINE',
}

export interface RealtimeActivityEvent {
  id: string;
  eventType: string;
  employeeName: string;
  employeeCode: string;
  status: string;
  actionLabel: string;
  occurredAt: string;
  adminAttribution?: string | null;
}

export interface GpsCoords {
  lat: number;
  lng: number;
  accuracyM: number;
}

export interface GeofenceResult {
  allowed: boolean;
  locName: string;
  distanceM: number;
  radiusM: number;
  warning?: string | null;
  usedException?: boolean;
}

export interface SupabaseConfigState {
  url: string;
  key: string;
  isCustom: boolean;
}

export interface AuthSession {
  accessToken: string;
  refreshToken: string;
  userId: string;
  email?: string | null;
}

export interface FeedbackMessage {
  text: string;
  isError: boolean;
}

export enum AppTab {
  PUNCH = 'PUNCH',
  MONITOR = 'MONITOR',
  COMMUNITY = 'COMMUNITY',
  MY_MONTH = 'MY_MONTH',
  PAYROLL = 'PAYROLL',
  ADMIN = 'ADMIN',
}

export function getRowTotalDeductions(row: Pick<MonthlyReportRow, 'pf_deduction' | 'gratuity_deduction' | 'other_deductions'>): number {
  return (row.pf_deduction || 0) + (row.gratuity_deduction || 0) + (row.other_deductions || 0);
}

export function getRowEffectiveBasePayable(row: MonthlyReportRow): number {
  return row.adjusted_payable ?? row.payout_amount ?? row.estimated_salary ?? 0;
}

export function getRowNetPayable(row: MonthlyReportRow): number {
  const base = getRowEffectiveBasePayable(row);
  const net = base + (row.allowances || 0) - getRowTotalDeductions(row);
  return Math.max(0, net);
}
