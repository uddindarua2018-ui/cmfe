import type {
  AttendanceRecord,
  AuthSession,
  Employee,
  MonthlyLeaveCalendarRow,
  MonthlyReportRow,
  SalaryProfile,
  ShortfallAdjustment,
  SupabaseConfigState,
  WorkLocation,
} from '../types/attendance';
import { RealtimeStatus } from '../types/attendance';
import {
  getAuthSession,
  getSupabaseConfig,
  setAuthSession,
} from '../utils/storage';

export class SupabaseError extends Error {
  statusCode?: number;

  constructor(message: string, statusCode?: number) {
    super(message);
    this.name = 'SupabaseError';
    this.statusCode = statusCode;
  }
}

interface SupabaseErrorBody {
  message?: string;
  msg?: string;
  error?: string;
  error_description?: string;
  details?: string;
  hint?: string;
  code?: string;
}

interface AuthTokenResponse {
  access_token: string;
  refresh_token?: string;
  user: {
    id: string;
    email?: string | null;
  };
}

export interface RealtimePostgresChange {
  eventType: string;
  table: string;
  commitTimestamp?: string;
  newRecord?: AttendanceRecord;
  oldRecordId?: string;
  oldEmployeeId?: string;
}

export interface RealtimeHandlers {
  employeeId: string;
  onStatusChanged: (status: RealtimeStatus) => void;
  onAttendanceChange: (change: RealtimePostgresChange) => void;
  onEmployeesChange: () => void;
  onCommunityTableChange: (table: string) => void;
}

function encodeStoragePath(filePath: string): string {
  return filePath
    .split('/')
    .map((segment) => encodeURIComponent(segment))
    .join('/');
}

class SupabaseClient {
  private refreshPromise: Promise<AuthSession | null> | null = null;
  private cachedConfig: SupabaseConfigState | null = null;
  private cachedSession: AuthSession | null = null;

  getConfig(): SupabaseConfigState {
    if (!this.cachedConfig) {
      this.cachedConfig = getSupabaseConfig();
    }
    return this.cachedConfig;
  }

  reloadConfig(): SupabaseConfigState {
    this.cachedConfig = getSupabaseConfig();
    return this.cachedConfig;
  }

  getSession(): AuthSession | null {
    if (!this.cachedSession) {
      this.cachedSession = getAuthSession();
    }
    return this.cachedSession;
  }

  private saveSession(session: AuthSession): void {
    this.cachedSession = session;
    setAuthSession(session);
  }

  clearSession(): void {
    this.cachedSession = null;
    setAuthSession(null);
  }

  buildHeaders(
    config: SupabaseConfigState,
    accessToken?: string | null,
    extra?: Record<string, string>,
  ): Record<string, string> {
    return {
      apikey: config.key,
      Authorization: `Bearer ${accessToken || config.key}`,
      ...extra,
    };
  }

  async parseError(response: Response): Promise<string> {
    let text = '';
    try {
      text = await response.text();
    } catch {
      // ignore
    }
    if (!text.trim()) {
      return `HTTP ${response.status} ${response.statusText}`.trim();
    }
    try {
      const parsed = JSON.parse(text) as SupabaseErrorBody;
      const parts = [
        parsed.message?.trim(),
        parsed.msg?.trim(),
        parsed.error_description?.trim(),
        parsed.error?.trim(),
        parsed.details?.trim() ? `Details: ${parsed.details.trim()}` : undefined,
        parsed.hint?.trim() ? `Hint: ${parsed.hint.trim()}` : undefined,
        parsed.code?.trim() ? `Code: ${parsed.code.trim()}` : undefined,
      ].filter((v): v is string => Boolean(v));
      const unique = Array.from(new Set(parts));
      if (unique.length > 0) return unique.join(' | ');
    } catch {
      // non-JSON response
    }
    return text;
  }

  async executeWithAuthRetry(
    buildRequest: (config: SupabaseConfigState, accessToken: string | null) => Promise<Response>,
  ): Promise<Response> {
    const config = this.getConfig();
    const session = this.getSession();
    const response = await buildRequest(config, session?.accessToken ?? null);
    if (response.status === 401 && session?.refreshToken) {
      const refreshed = await this.refreshSession(config, session.refreshToken);
      if (refreshed) {
        return buildRequest(config, refreshed.accessToken);
      }
    }
    return response;
  }

  private async refreshSession(
    config: SupabaseConfigState,
    refreshToken: string,
  ): Promise<AuthSession | null> {
    if (this.refreshPromise) {
      return this.refreshPromise;
    }

    this.refreshPromise = (async () => {
      try {
        const latest = this.cachedSession;
        if (latest && latest.refreshToken !== refreshToken) {
          return latest;
        }
        const resp = await fetch(`${config.url}/auth/v1/token?grant_type=refresh_token`, {
          method: 'POST',
          headers: {
            apikey: config.key,
            'Content-Type': 'application/json',
          },
          body: JSON.stringify({ refresh_token: refreshToken }),
        });

        if (!resp.ok) {
          this.clearSession();
          return null;
        }
        const dto = (await resp.json()) as AuthTokenResponse;
        const newSession: AuthSession = {
          accessToken: dto.access_token,
          refreshToken: dto.refresh_token?.trim() ? dto.refresh_token : refreshToken,
          userId: dto.user.id,
          email: dto.user.email ?? null,
        };
        this.saveSession(newSession);
        return newSession;
      } catch {
        return null;
      } finally {
        this.refreshPromise = null;
      }
    })();

    return this.refreshPromise;
  }

  // --- Auth ---

  async signInWithPassword(email: string, password: string): Promise<AuthSession> {
    const config = this.getConfig();
    const resp = await fetch(`${config.url}/auth/v1/token?grant_type=password`, {
      method: 'POST',
      headers: {
        apikey: config.key,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        email: email.trim(),
        password,
      }),
    });
    if (!resp.ok) {
      throw new SupabaseError(await this.parseError(resp), resp.status);
    }
    const dto = (await resp.json()) as AuthTokenResponse;
    const session: AuthSession = {
      accessToken: dto.access_token,
      refreshToken: dto.refresh_token || '',
      userId: dto.user.id,
      email: dto.user.email ?? null,
    };
    this.saveSession(session);
    return session;
  }

  async getCurrentAuthUserId(): Promise<string | null> {
    const session = this.getSession();
    if (!session) return null;
    const resp = await this.executeWithAuthRetry((config, token) =>
      fetch(`${config.url}/auth/v1/user`, {
        headers: this.buildHeaders(config, token),
      }),
    );
    if (!resp.ok) {
      if (resp.status === 401) this.clearSession();
      return null;
    }
    try {
      const user = (await resp.json()) as { id?: string };
      return user.id || session.userId;
    } catch {
      return session.userId;
    }
  }

  async signOut(): Promise<void> {
    const config = this.getConfig();
    const token = this.getSession()?.accessToken;
    if (token) {
      try {
        await fetch(`${config.url}/auth/v1/logout`, {
          method: 'POST',
          headers: this.buildHeaders(config, token),
        });
      } catch {
        // ignore network errors during logout
      }
    }
    this.clearSession();
  }

  // --- Employees ---

  async fetchEmployeeByAuthUserId(authUserId: string): Promise<Employee | null> {
    const resp = await this.executeWithAuthRetry((config, token) => {
      const url = new URL(`${config.url}/rest/v1/employees`);
      url.searchParams.set('select', '*');
      url.searchParams.set('auth_user_id', `eq.${authUserId}`);
      url.searchParams.set('limit', '1');
      return fetch(url.toString(), {
        headers: this.buildHeaders(config, token),
      });
    });
    if (!resp.ok) {
      throw new SupabaseError(await this.parseError(resp), resp.status);
    }
    const list = (await resp.json()) as Employee[];
    return list[0] ?? null;
  }

  async fetchAllEmployees(): Promise<Employee[]> {
    const resp = await this.executeWithAuthRetry((config, token) => {
      const url = new URL(`${config.url}/rest/v1/employees`);
      url.searchParams.set('select', '*');
      url.searchParams.set('order', 'employee_code.asc');
      return fetch(url.toString(), {
        headers: this.buildHeaders(config, token),
      });
    });
    if (!resp.ok) {
      throw new SupabaseError(await this.parseError(resp), resp.status);
    }
    return (await resp.json()) as Employee[];
  }

  // --- Attendance ---

  async fetchAttendanceForEmployee(
    employeeId: string,
    options: {
      limit?: number;
      startDate?: string;
      endDate?: string;
      statusFilter?: string;
    } = {},
  ): Promise<AttendanceRecord[]> {
    const { limit = 10, startDate, endDate, statusFilter } = options;
    const resp = await this.executeWithAuthRetry((config, token) => {
      const url = new URL(`${config.url}/rest/v1/attendance`);
      url.searchParams.set('select', '*');
      url.searchParams.set('employee_id', `eq.${employeeId}`);
      if (statusFilter && statusFilter !== 'all') {
        url.searchParams.set('status', `eq.${statusFilter}`);
      }
      if (startDate) {
        url.searchParams.append('attendance_date', `gte.${startDate}`);
      }
      if (endDate) {
        url.searchParams.append('attendance_date', `lte.${endDate}`);
      }
      url.searchParams.set('order', 'attendance_date.desc');
      url.searchParams.set('limit', String(limit));
      return fetch(url.toString(), {
        headers: this.buildHeaders(config, token),
      });
    });
    if (!resp.ok) {
      throw new SupabaseError(await this.parseError(resp), resp.status);
    }
    return (await resp.json()) as AttendanceRecord[];
  }

  async fetchAttendanceForDate(targetDate: string): Promise<AttendanceRecord[]> {
    const resp = await this.executeWithAuthRetry((config, token) => {
      const url = new URL(`${config.url}/rest/v1/attendance`);
      url.searchParams.set('select', '*');
      url.searchParams.set('attendance_date', `eq.${targetDate}`);
      return fetch(url.toString(), {
        headers: this.buildHeaders(config, token),
      });
    });
    if (!resp.ok) {
      throw new SupabaseError(await this.parseError(resp), resp.status);
    }
    return (await resp.json()) as AttendanceRecord[];
  }

  async insertAttendanceCheckIn(params: {
    employeeId: string;
    attendanceDate: string;
    checkInTime: string;
    lat: number;
    lng: number;
    accuracyM: number;
    selfieUrl: string;
  }): Promise<void> {
    const resp = await this.executeWithAuthRetry((config, token) =>
      fetch(`${config.url}/rest/v1/attendance`, {
        method: 'POST',
        headers: this.buildHeaders(config, token, {
          'Content-Type': 'application/json',
          Prefer: 'return=minimal',
        }),
        body: JSON.stringify({
          employee_id: params.employeeId,
          attendance_date: params.attendanceDate,
          check_in_time: params.checkInTime,
          lat: params.lat,
          lng: params.lng,
          accuracy_m: params.accuracyM,
          selfie_url: params.selfieUrl,
          status: 'present',
          marked_via: 'self',
        }),
      }),
    );
    if (!resp.ok) {
      throw new SupabaseError(await this.parseError(resp), resp.status);
    }
  }

  async updateAttendanceCheckOut(params: {
    recordId: string;
    attendanceDate: string;
    checkOutTime: string;
    remarks: string;
  }): Promise<void> {
    const resp = await this.executeWithAuthRetry((config, token) => {
      const url = new URL(`${config.url}/rest/v1/attendance`);
      url.searchParams.set('id', `eq.${params.recordId}`);
      url.searchParams.set('attendance_date', `eq.${params.attendanceDate}`);
      return fetch(url.toString(), {
        method: 'PATCH',
        headers: this.buildHeaders(config, token, {
          'Content-Type': 'application/json',
          Prefer: 'return=minimal',
        }),
        body: JSON.stringify({
          check_out_time: params.checkOutTime,
          remarks: params.remarks,
        }),
      });
    });
    if (!resp.ok) {
      throw new SupabaseError(await this.parseError(resp), resp.status);
    }
  }

  // --- Work Locations ---

  async fetchActiveWorkLocations(): Promise<WorkLocation[]> {
    const resp = await this.executeWithAuthRetry((config, token) => {
      const url = new URL(`${config.url}/rest/v1/work_locations`);
      url.searchParams.set('select', 'id,name,lat,lng,radius_m,is_active');
      url.searchParams.set('is_active', 'eq.true');
      return fetch(url.toString(), {
        headers: this.buildHeaders(config, token),
      });
    });
    if (!resp.ok) {
      throw new SupabaseError(await this.parseError(resp), resp.status);
    }
    return (await resp.json()) as WorkLocation[];
  }

  async fetchAllWorkLocations(): Promise<WorkLocation[]> {
    const resp = await this.executeWithAuthRetry((config, token) => {
      const url = new URL(`${config.url}/rest/v1/work_locations`);
      url.searchParams.set('select', '*');
      url.searchParams.set('order', 'name.asc');
      return fetch(url.toString(), {
        headers: this.buildHeaders(config, token),
      });
    });
    if (!resp.ok) {
      throw new SupabaseError(await this.parseError(resp), resp.status);
    }
    return (await resp.json()) as WorkLocation[];
  }

  async saveWorkLocation(params: {
    editId?: string | null;
    name: string;
    lat: number;
    lng: number;
    radiusM: number;
    isActive: boolean;
  }): Promise<void> {
    const payload = {
      name: params.name,
      lat: params.lat,
      lng: params.lng,
      radius_m: params.radiusM,
      is_active: params.isActive,
    };
    const resp = await this.executeWithAuthRetry((config, token) => {
      if (params.editId) {
        const url = new URL(`${config.url}/rest/v1/work_locations`);
        url.searchParams.set('id', `eq.${params.editId}`);
        return fetch(url.toString(), {
          method: 'PATCH',
          headers: this.buildHeaders(config, token, {
            'Content-Type': 'application/json',
            Prefer: 'return=minimal',
          }),
          body: JSON.stringify(payload),
        });
      }
      return fetch(`${config.url}/rest/v1/work_locations`, {
        method: 'POST',
        headers: this.buildHeaders(config, token, {
          'Content-Type': 'application/json',
          Prefer: 'return=minimal',
        }),
        body: JSON.stringify(payload),
      });
    });
    if (!resp.ok) {
      throw new SupabaseError(await this.parseError(resp), resp.status);
    }
  }

  async deleteWorkLocation(id: string): Promise<void> {
    const resp = await this.executeWithAuthRetry((config, token) => {
      const url = new URL(`${config.url}/rest/v1/work_locations`);
      url.searchParams.set('id', `eq.${id}`);
      return fetch(url.toString(), {
        method: 'DELETE',
        headers: this.buildHeaders(config, token),
      });
    });
    if (!resp.ok) {
      throw new SupabaseError(await this.parseError(resp), resp.status);
    }
  }

  // --- Monthly Leave Calendar ---

  async fetchMonthlyLeaveCalendar(): Promise<MonthlyLeaveCalendarRow[]> {
    const resp = await this.executeWithAuthRetry((config, token) => {
      const url = new URL(`${config.url}/rest/v1/monthly_leave_calendar`);
      url.searchParams.set('select', '*');
      url.searchParams.set('order', 'month_key.desc');
      url.searchParams.set('limit', '12');
      return fetch(url.toString(), {
        headers: this.buildHeaders(config, token),
      });
    });
    if (!resp.ok) {
      throw new SupabaseError(await this.parseError(resp), resp.status);
    }
    return (await resp.json()) as MonthlyLeaveCalendarRow[];
  }

  // --- RPC Helpers ---

  private async callRpcRaw<T = unknown>(fnName: string, body: Record<string, unknown>): Promise<T> {
    const resp = await this.executeWithAuthRetry((config, token) =>
      fetch(`${config.url}/rest/v1/rpc/${fnName}`, {
        method: 'POST',
        headers: this.buildHeaders(config, token, {
          'Content-Type': 'application/json',
        }),
        body: JSON.stringify(body),
      }),
    );
    if (!resp.ok) {
      throw new SupabaseError(await this.parseError(resp), resp.status);
    }
    const text = (await resp.text()).trim();
    if (!text) return null as T;
    return JSON.parse(text) as T;
  }

  async getEmployeeLeaveBalance(employeeId: string): Promise<number> {
    const res = await this.callRpcRaw<number | null>('get_employee_leave_balance', {
      p_employee_id: employeeId,
    });
    return typeof res === 'number' ? res : 0;
  }

  async getMyMonthlySummary(monthKey: string): Promise<MonthlyReportRow | null> {
    const res = await this.callRpcRaw<MonthlyReportRow | MonthlyReportRow[] | null>(
      'get_my_monthly_summary',
      { p_month: monthKey },
    );
    if (Array.isArray(res)) return res[0] ?? null;
    if (res && typeof res === 'object') return res;
    return null;
  }

  async getMonthlyReportAndPayroll(
    monthKey: string,
    windowStartDay: number = 1,
    windowEndDay: number = 31,
  ): Promise<MonthlyReportRow[]> {
    const res = await this.callRpcRaw<MonthlyReportRow[] | null>('get_monthly_report_and_payroll', {
      p_month: monthKey,
      p_window_start_day: windowStartDay,
      p_window_end_day: windowEndDay,
    });
    return Array.isArray(res) ? res : [];
  }

  async adminUpsertEmployee(params: {
    id?: string | null;
    employeeCode: string;
    fullName: string;
    role: string;
    joiningDate?: string | null;
    authUserId?: string | null;
    isActive: boolean;
    reason: string;
  }): Promise<void> {
    await this.callRpcRaw('admin_upsert_employee', {
      p_id: params.id?.trim() ? params.id.trim() : null,
      p_employee_code: params.employeeCode,
      p_full_name: params.fullName,
      p_role: params.role,
      p_joining_date: params.joiningDate?.trim() ? params.joiningDate.trim() : null,
      p_auth_user_id: params.authUserId?.trim() ? params.authUserId.trim() : null,
      p_is_active: params.isActive,
      p_reason: params.reason,
    });
  }

  async adminDeleteEmployee(id: string, reason: string): Promise<void> {
    await this.callRpcRaw('admin_delete_employee', {
      p_id: id,
      p_reason: reason,
    });
  }

  async adminUpsertAttendance(params: {
    id?: string | null;
    employeeId: string;
    attendanceDate: string;
    checkInTime?: string | null;
    checkOutTime?: string | null;
    status: string;
    remarks?: string | null;
    reason: string;
    actionById?: string | null;
    actionByName?: string | null;
    actionByCode?: string | null;
    actionByRole?: string | null;
    actionType?: string | null;
    actionLabel?: string | null;
    actionAt?: string | null;
  }): Promise<void> {
    await this.callRpcRaw('admin_upsert_attendance', {
      p_id: params.id?.trim() ? params.id.trim() : null,
      p_employee_id: params.employeeId,
      p_attendance_date: params.attendanceDate,
      p_check_in_time: params.checkInTime?.trim() ? params.checkInTime.trim() : null,
      p_check_out_time: params.checkOutTime?.trim() ? params.checkOutTime.trim() : null,
      p_status: params.status,
      p_remarks: params.remarks?.trim() ? params.remarks.trim() : null,
      p_reason: params.reason,
    });

    if (params.actionLabel || params.actionByName || params.actionById) {
      const attribution: Record<string, string> = {};
      if (params.actionById) attribution.action_by_id = params.actionById;
      if (params.actionByName) attribution.action_by_name = params.actionByName;
      if (params.actionByCode) attribution.action_by_code = params.actionByCode;
      if (params.actionByRole) attribution.action_by_role = params.actionByRole;
      if (params.actionType) attribution.action_type = params.actionType;
      if (params.actionLabel) attribution.action_label = params.actionLabel;
      if (params.actionAt) attribution.action_at = params.actionAt;

      try {
        await this.executeWithAuthRetry((config, token) => {
          const url = new URL(`${config.url}/rest/v1/attendance`);
          if (params.id?.trim()) {
            url.searchParams.set('id', `eq.${params.id.trim()}`);
          } else {
            url.searchParams.set('employee_id', `eq.${params.employeeId}`);
            url.searchParams.set('attendance_date', `eq.${params.attendanceDate}`);
          }
          return fetch(url.toString(), {
            method: 'PATCH',
            headers: this.buildHeaders(config, token, {
              'Content-Type': 'application/json',
              Prefer: 'return=minimal',
            }),
            body: JSON.stringify(attribution),
          });
        });
      } catch {
        // Optional attribution columns if schema upgrade hasn't run yet
      }
    }
  }

  async adminAdjustLeave(params: {
    employeeId: string;
    deltaDays: number;
    reason: string;
    entryType?: string;
  }): Promise<void> {
    await this.callRpcRaw('admin_adjust_leave', {
      p_employee_id: params.employeeId,
      p_delta_days: params.deltaDays,
      p_reason: params.reason,
      p_entry_type: params.entryType ?? 'manual_adjustment',
    });
  }

  async adminSetSalaryProfile(params: {
    employeeId: string;
    monthlySalary: number;
    monthlyLeaveQuota?: number;
    reason: string;
    allowances?: number;
    pfDeduction?: number;
    gratuityDeduction?: number;
    otherDeductions?: number;
  }): Promise<void> {
    const monthlyLeaveQuota = params.monthlyLeaveQuota ?? 1.5;
    const allowances = params.allowances ?? 0;
    const pfDeduction = params.pfDeduction ?? 0;
    const gratuityDeduction = params.gratuityDeduction ?? 0;
    const otherDeductions = params.otherDeductions ?? 0;

    await this.callRpcRaw('admin_set_salary_profile', {
      p_employee_id: params.employeeId,
      p_monthly_salary: params.monthlySalary,
      p_monthly_leave_quota: monthlyLeaveQuota,
      p_reason: params.reason,
    });

    const netSalary = Math.max(
      0,
      params.monthlySalary + allowances - pfDeduction - gratuityDeduction - otherDeductions,
    );

    try {
      await this.executeWithAuthRetry((config, token) => {
        const url = new URL(`${config.url}/rest/v1/salary_profiles`);
        url.searchParams.set('employee_id', `eq.${params.employeeId}`);
        return fetch(url.toString(), {
          method: 'PATCH',
          headers: this.buildHeaders(config, token, {
            'Content-Type': 'application/json',
            Prefer: 'return=minimal',
          }),
          body: JSON.stringify({
            allowances,
            pf_deduction: pfDeduction,
            gratuity_deduction: gratuityDeduction,
            other_deductions: otherDeductions,
            net_salary: netSalary,
          }),
        });
      });
    } catch {
      // Optional statutory columns if schema upgrade hasn't run yet
    }
  }

  async fetchSalaryProfiles(): Promise<SalaryProfile[]> {
    try {
      const resp = await this.executeWithAuthRetry((config, token) => {
        const url = new URL(`${config.url}/rest/v1/salary_profiles`);
        url.searchParams.set('select', '*');
        return fetch(url.toString(), {
          headers: this.buildHeaders(config, token),
        });
      });
      if (!resp.ok) return [];
      return (await resp.json()) as SalaryProfile[];
    } catch {
      return [];
    }
  }

  async fetchShortfallAdjustments(monthKey: string): Promise<ShortfallAdjustment[]> {
    try {
      const resp = await this.executeWithAuthRetry((config, token) => {
        const url = new URL(`${config.url}/rest/v1/monthly_shortfall_adjustments`);
        url.searchParams.set('select', '*');
        url.searchParams.set('month_key', `eq.${monthKey}`);
        return fetch(url.toString(), {
          headers: this.buildHeaders(config, token),
        });
      });
      if (!resp.ok) return [];
      return (await resp.json()) as ShortfallAdjustment[];
    } catch {
      return [];
    }
  }

  async saveShortfallAdjustment(adjustment: ShortfallAdjustment): Promise<void> {
    const resp = await this.executeWithAuthRetry((config, token) => {
      const url = new URL(`${config.url}/rest/v1/monthly_shortfall_adjustments`);
      url.searchParams.set('on_conflict', 'month_key,employee_id');
      return fetch(url.toString(), {
        method: 'POST',
        headers: this.buildHeaders(config, token, {
          'Content-Type': 'application/json',
          Prefer: 'resolution=merge-duplicates,return=minimal',
        }),
        body: JSON.stringify({
          month_key: adjustment.month_key,
          employee_id: adjustment.employee_id,
          leave_delta: adjustment.leave_delta,
          previous_leave_balance: adjustment.previous_leave_balance,
          new_leave_balance: adjustment.new_leave_balance,
          original_payable: adjustment.original_payable,
          adjusted_payable: adjustment.adjusted_payable,
          reason: adjustment.reason?.trim() ? adjustment.reason : null,
          adjusted_by_name: adjustment.adjusted_by_name?.trim() ? adjustment.adjusted_by_name : null,
          adjusted_at: adjustment.adjusted_at || new Date().toISOString(),
        }),
      });
    });
    if (!resp.ok) {
      throw new SupabaseError(await this.parseError(resp), resp.status);
    }
  }

  async adminSetMonthLeaveQuota(params: {
    monthKey: string;
    allowedLeaves: number;
    notes?: string | null;
  }): Promise<void> {
    await this.callRpcRaw('admin_set_month_leave_quota', {
      p_month: params.monthKey,
      p_allowed_leaves: params.allowedLeaves,
      p_notes: params.notes?.trim() ? params.notes.trim() : null,
    });
  }

  // --- Storage (selfies) ---

  async uploadSelfie(filePath: string, jpegBlob: Blob): Promise<string> {
    const encodedPath = encodeStoragePath(filePath);
    const resp = await this.executeWithAuthRetry((config, token) =>
      fetch(`${config.url}/storage/v1/object/selfies/${encodedPath}`, {
        method: 'POST',
        headers: this.buildHeaders(config, token, {
          'Content-Type': 'image/jpeg',
          'x-upsert': 'false',
        }),
        body: jpegBlob,
      }),
    );
    if (!resp.ok) {
      throw new SupabaseError(`Selfie upload failed: ${await this.parseError(resp)}`, resp.status);
    }
    return filePath;
  }

  async createSignedSelfieUrl(filePath: string, expiresInSeconds: number = 180): Promise<string | null> {
    const config = this.getConfig();
    const encodedPath = encodeStoragePath(filePath);
    const resp = await this.executeWithAuthRetry((cfg, token) =>
      fetch(`${cfg.url}/storage/v1/object/sign/selfies/${encodedPath}`, {
        method: 'POST',
        headers: this.buildHeaders(cfg, token, {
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

  // --- Supabase Realtime WebSocket (Phoenix Channels v1) ---

  startRealtime(handlers: RealtimeHandlers): () => void {
    let stopped = false;
    let backoffMs = 2000;
    let refCounter = 1;
    let activeWs: WebSocket | null = null;
    let heartbeatTimer: number | null = null;
    let reconnectTimer: number | null = null;

    const cleanupSocketTimers = () => {
      if (heartbeatTimer !== null) {
        window.clearInterval(heartbeatTimer);
        heartbeatTimer = null;
      }
      if (reconnectTimer !== null) {
        window.clearTimeout(reconnectTimer);
        reconnectTimer = null;
      }
    };

    const connect = () => {
      if (stopped) return;
      const config = this.getConfig();
      const session = this.getSession();
      if (!session) {
        handlers.onStatusChanged(RealtimeStatus.OFFLINE);
        return;
      }

      handlers.onStatusChanged(RealtimeStatus.CONNECTING);
      const wsBase = config.url.replace(/^https:\/\//i, 'wss://').replace(/^http:\/\//i, 'ws://');
      const wsUrl = `${wsBase}/realtime/v1/websocket?apikey=${encodeURIComponent(config.key)}&vsn=1.0.0`;
      const topic = `realtime:attenddesk-realtime-${handlers.employeeId}`;

      let ws: WebSocket;
      try {
        ws = new WebSocket(wsUrl);
      } catch {
        handlers.onStatusChanged(RealtimeStatus.ERROR);
        reconnectTimer = window.setTimeout(connect, backoffMs);
        backoffMs = Math.min(30000, backoffMs * 2);
        return;
      }

      activeWs = ws;
      const joinRef = String(refCounter++);

      ws.onopen = () => {
        if (stopped) {
          ws.close();
          return;
        }
        const joinPayload = {
          topic,
          event: 'phx_join',
          ref: joinRef,
          payload: {
            access_token: session.accessToken,
            config: {
              broadcast: { ack: false, self: false },
              presence: { key: '' },
              postgres_changes: [
                { event: '*', schema: 'public', table: 'attendance' },
                { event: '*', schema: 'public', table: 'employees' },
                { event: '*', schema: 'public', table: 'announcements' },
                { event: '*', schema: 'public', table: 'announcement_reads' },
                { event: '*', schema: 'public', table: 'community_messages' },
                { event: '*', schema: 'public', table: 'personal_messages' },
                { event: '*', schema: 'public', table: 'blocked_users' },
                { event: '*', schema: 'public', table: 'chat_settings' },
              ],
            },
          },
        };
        ws.send(JSON.stringify(joinPayload));

        heartbeatTimer = window.setInterval(() => {
          if (ws.readyState === WebSocket.OPEN) {
            ws.send(
              JSON.stringify({
                topic: 'phoenix',
                event: 'heartbeat',
                payload: {},
                ref: String(refCounter++),
              }),
            );
          }
        }, 25000);
      };

      ws.onmessage = (evt) => {
        if (stopped || typeof evt.data !== 'string') return;
        try {
          const msgObj = JSON.parse(evt.data) as {
            event?: string;
            ref?: string;
            payload?: Record<string, unknown>;
          };
          const event = msgObj.event;
          const payload = msgObj.payload;
          if (!event || !payload) return;

          if (event === 'phx_reply' && msgObj.ref === joinRef) {
            const status = payload.status;
            if (status === 'ok') {
              backoffMs = 2000;
              handlers.onStatusChanged(RealtimeStatus.LIVE);
            } else {
              handlers.onStatusChanged(RealtimeStatus.ERROR);
            }
          } else if (event === 'postgres_changes') {
            const data = payload.data as
              | {
                  table?: string;
                  type?: string;
                  commit_timestamp?: string;
                  record?: AttendanceRecord;
                  old_record?: { id?: string; employee_id?: string };
                }
              | undefined;
            if (!data?.table || !data.type) return;

            if (data.table === 'employees') {
              handlers.onEmployeesChange();
            } else if (data.table === 'attendance') {
              handlers.onAttendanceChange({
                eventType: data.type,
                table: data.table,
                commitTimestamp: data.commit_timestamp,
                newRecord: data.record,
                oldRecordId: data.old_record?.id,
                oldEmployeeId: data.old_record?.employee_id,
              });
            } else if (
              data.table === 'announcements' ||
              data.table === 'announcement_reads' ||
              data.table === 'community_messages' ||
              data.table === 'personal_messages' ||
              data.table === 'blocked_users' ||
              data.table === 'chat_settings'
            ) {
              handlers.onCommunityTableChange(data.table);
            }
          }
        } catch {
          // ignore malformed frames
        }
      };

      ws.onerror = () => {
        if (!stopped) {
          handlers.onStatusChanged(RealtimeStatus.ERROR);
        }
      };

      ws.onclose = () => {
        cleanupSocketTimers();
        if (stopped) {
          handlers.onStatusChanged(RealtimeStatus.OFFLINE);
          return;
        }
        handlers.onStatusChanged(RealtimeStatus.ERROR);
        reconnectTimer = window.setTimeout(() => {
          connect();
        }, backoffMs);
        backoffMs = Math.min(30000, backoffMs * 2);
      };
    };

    connect();

    return () => {
      stopped = true;
      cleanupSocketTimers();
      if (activeWs) {
        try {
          activeWs.close();
        } catch {
          // ignore
        }
        activeWs = null;
      }
      handlers.onStatusChanged(RealtimeStatus.OFFLINE);
    };
  }
}

export const supabaseClient = new SupabaseClient();
