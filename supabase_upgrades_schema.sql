-- ============================================================================
-- CMFE Operational & Payroll Upgrades - Supabase SQL Migration
-- Run this script once in your Supabase SQL Editor.
-- Safe to re-run (uses IF NOT EXISTS).
-- ============================================================================

-- 1. Admin Action Attribution columns on attendance
ALTER TABLE public.attendance
    ADD COLUMN IF NOT EXISTS action_by_id uuid REFERENCES public.employees(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS action_by_name text,
    ADD COLUMN IF NOT EXISTS action_by_code text,
    ADD COLUMN IF NOT EXISTS action_by_role text,
    ADD COLUMN IF NOT EXISTS action_type text,
    ADD COLUMN IF NOT EXISTS action_label text,
    ADD COLUMN IF NOT EXISTS action_at timestamptz;

CREATE INDEX IF NOT EXISTS idx_attendance_action_by_date
    ON public.attendance (action_by_id, attendance_date DESC);

-- 2. Payroll Statutory & Allowance columns on salary_profiles
ALTER TABLE public.salary_profiles
    ADD COLUMN IF NOT EXISTS allowances double precision NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS pf_deduction double precision NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS gratuity_deduction double precision NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS other_deductions double precision NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS net_salary double precision NOT NULL DEFAULT 0;

-- 3. Shortfall & Month-End Settlement tracking table
CREATE TABLE IF NOT EXISTS public.monthly_shortfall_adjustments (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    month_key text NOT NULL,
    employee_id uuid NOT NULL REFERENCES public.employees(id) ON DELETE CASCADE,
    leave_delta double precision NOT NULL DEFAULT 0,
    previous_leave_balance double precision NOT NULL DEFAULT 0,
    new_leave_balance double precision NOT NULL DEFAULT 0,
    original_payable double precision NOT NULL DEFAULT 0,
    adjusted_payable double precision NOT NULL DEFAULT 0,
    reason text,
    adjusted_by_name text,
    adjusted_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (month_key, employee_id)
);

CREATE INDEX IF NOT EXISTS idx_shortfall_adj_month
    ON public.monthly_shortfall_adjustments (month_key, employee_id);

ALTER TABLE public.monthly_shortfall_adjustments ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "shortfall_adj_select" ON public.monthly_shortfall_adjustments;
CREATE POLICY "shortfall_adj_select" ON public.monthly_shortfall_adjustments
    FOR SELECT TO authenticated
    USING (
        EXISTS (
            SELECT 1 FROM public.employees e
            WHERE e.auth_user_id = auth.uid() AND e.is_active = true
              AND (e.role IN ('admin', 'super_admin') OR e.id = monthly_shortfall_adjustments.employee_id)
        )
    );

DROP POLICY IF EXISTS "shortfall_adj_admin_all" ON public.monthly_shortfall_adjustments;
CREATE POLICY "shortfall_adj_admin_all" ON public.monthly_shortfall_adjustments
    FOR ALL TO authenticated
    USING (
        EXISTS (
            SELECT 1 FROM public.employees e
            WHERE e.auth_user_id = auth.uid() AND e.is_active = true
              AND e.role IN ('admin', 'super_admin')
        )
    )
    WITH CHECK (
        EXISTS (
            SELECT 1 FROM public.employees e
            WHERE e.auth_user_id = auth.uid() AND e.is_active = true
              AND e.role IN ('admin', 'super_admin')
        )
    );

-- Ensure admins can also delete work_locations via RLS
DROP POLICY IF EXISTS "work_locations_admin_delete" ON public.work_locations;
CREATE POLICY "work_locations_admin_delete" ON public.work_locations
    FOR DELETE TO authenticated
    USING (
        EXISTS (
            SELECT 1 FROM public.employees e
            WHERE e.auth_user_id = auth.uid() AND e.is_active = true
              AND e.role IN ('admin', 'super_admin')
        )
    );

-- Ensure admins can update attendance attribution columns via REST PATCH
DROP POLICY IF EXISTS "attendance_admin_update" ON public.attendance;
CREATE POLICY "attendance_admin_update" ON public.attendance
    FOR UPDATE TO authenticated
    USING (
        EXISTS (
            SELECT 1 FROM public.employees e
            WHERE e.auth_user_id = auth.uid() AND e.is_active = true
              AND e.role IN ('admin', 'super_admin')
        )
    )
    WITH CHECK (
        EXISTS (
            SELECT 1 FROM public.employees e
            WHERE e.auth_user_id = auth.uid() AND e.is_active = true
              AND e.role IN ('admin', 'super_admin')
        )
    );

-- Ensure admins can update salary_profiles statutory fields via REST PATCH
DROP POLICY IF EXISTS "salary_profiles_admin_update" ON public.salary_profiles;
CREATE POLICY "salary_profiles_admin_update" ON public.salary_profiles
    FOR UPDATE TO authenticated
    USING (
        EXISTS (
            SELECT 1 FROM public.employees e
            WHERE e.auth_user_id = auth.uid() AND e.is_active = true
              AND e.role IN ('admin', 'super_admin')
        )
    )
    WITH CHECK (
        EXISTS (
            SELECT 1 FROM public.employees e
            WHERE e.auth_user_id = auth.uid() AND e.is_active = true
              AND e.role IN ('admin', 'super_admin')
        )
    );
