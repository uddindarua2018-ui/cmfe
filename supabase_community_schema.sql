-- ============================================================================
-- CMFE Announcements & Community Module - Supabase PostgreSQL & Realtime Setup
-- Run this script once in your Supabase SQL Editor.
-- ============================================================================

-- 1. Announcements (immediate or scheduled, pinnable, optional admin attachment)
CREATE TABLE IF NOT EXISTS public.announcements (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    title text NOT NULL,
    body text NOT NULL,
    author_id uuid NOT NULL REFERENCES public.employees(id) ON DELETE CASCADE,
    author_name text NOT NULL,
    attachment_url text,
    attachment_name text,
    attachment_mime text,
    is_pinned boolean NOT NULL DEFAULT false,
    scheduled_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_announcements_created_at
    ON public.announcements (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_announcements_scheduled_at
    ON public.announcements (scheduled_at);

-- 2. Announcement Read Receipts
CREATE TABLE IF NOT EXISTS public.announcement_reads (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    announcement_id uuid NOT NULL REFERENCES public.announcements(id) ON DELETE CASCADE,
    employee_id uuid NOT NULL REFERENCES public.employees(id) ON DELETE CASCADE,
    employee_name text NOT NULL,
    employee_code text NOT NULL,
    read_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (announcement_id, employee_id)
);

CREATE INDEX IF NOT EXISTS idx_announcement_reads_announcement
    ON public.announcement_reads (announcement_id, read_at DESC);

-- 3. Community Messages (auto-expiring 12h / 24h, pinnable by admin)
CREATE TABLE IF NOT EXISTS public.community_messages (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    sender_id uuid NOT NULL REFERENCES public.employees(id) ON DELETE CASCADE,
    sender_name text NOT NULL,
    sender_code text NOT NULL,
    sender_role text NOT NULL DEFAULT 'employee',
    content text NOT NULL DEFAULT '',
    attachment_url text,
    attachment_name text,
    attachment_mime text,
    is_pinned boolean NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL DEFAULT now(),
    expires_at timestamptz NOT NULL DEFAULT (now() + interval '24 hours')
);

CREATE INDEX IF NOT EXISTS idx_community_messages_expires_at
    ON public.community_messages (expires_at);
CREATE INDEX IF NOT EXISTS idx_community_messages_created_at
    ON public.community_messages (created_at DESC);

-- 4. Personal Direct Messages (Admin -> Selected Employee)
CREATE TABLE IF NOT EXISTS public.personal_messages (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    sender_id uuid NOT NULL REFERENCES public.employees(id) ON DELETE CASCADE,
    sender_name text NOT NULL,
    recipient_id uuid NOT NULL REFERENCES public.employees(id) ON DELETE CASCADE,
    recipient_name text NOT NULL,
    content text NOT NULL DEFAULT '',
    attachment_url text,
    attachment_name text,
    attachment_mime text,
    is_read boolean NOT NULL DEFAULT false,
    read_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_personal_messages_recipient
    ON public.personal_messages (recipient_id, created_at DESC);

-- 5. Blocked Users (Admin can block/unblock employees from community chat)
CREATE TABLE IF NOT EXISTS public.blocked_users (
    employee_id uuid PRIMARY KEY REFERENCES public.employees(id) ON DELETE CASCADE,
    employee_name text NOT NULL,
    blocked_by_id uuid NOT NULL REFERENCES public.employees(id) ON DELETE CASCADE,
    blocked_by_name text NOT NULL,
    reason text,
    blocked_at timestamptz NOT NULL DEFAULT now()
);

-- 6. Chat Settings (Singleton row id = 1 for 12h / 24h expiry timer)
CREATE TABLE IF NOT EXISTS public.chat_settings (
    id integer PRIMARY KEY DEFAULT 1 CHECK (id = 1),
    expiry_hours integer NOT NULL DEFAULT 24 CHECK (expiry_hours IN (12, 24)),
    updated_by_id uuid REFERENCES public.employees(id) ON DELETE SET NULL,
    updated_by_name text,
    updated_at timestamptz NOT NULL DEFAULT now()
);

INSERT INTO public.chat_settings (id, expiry_hours)
VALUES (1, 24)
ON CONFLICT (id) DO NOTHING;

-- 7. Admin Audit Logs (Moderation history)
CREATE TABLE IF NOT EXISTS public.admin_audit_logs (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    admin_id uuid NOT NULL REFERENCES public.employees(id) ON DELETE CASCADE,
    admin_name text NOT NULL,
    action text NOT NULL,
    target_type text,
    target_id text,
    details text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_admin_audit_logs_created_at
    ON public.admin_audit_logs (created_at DESC);

-- ============================================================================
-- Helper Functions (Admin check + Expired Message Cleanup)
-- ============================================================================

CREATE OR REPLACE FUNCTION public.cmfe_current_employee_id()
RETURNS uuid
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT id FROM public.employees
    WHERE auth_user_id = auth.uid() AND is_active = true
    LIMIT 1;
$$;

CREATE OR REPLACE FUNCTION public.cmfe_is_admin()
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1 FROM public.employees
        WHERE auth_user_id = auth.uid()
          AND is_active = true
          AND role IN ('admin', 'super_admin')
    );
$$;

CREATE OR REPLACE FUNCTION public.cleanup_expired_community_messages()
RETURNS integer
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    deleted_count integer;
BEGIN
    DELETE FROM public.community_messages
    WHERE expires_at <= now();
    GET DIAGNOSTICS deleted_count = ROW_COUNT;
    RETURN deleted_count;
END;
$$;

-- ============================================================================
-- Row Level Security (RLS)
-- ============================================================================

ALTER TABLE public.announcements ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.announcement_reads ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.community_messages ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.personal_messages ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.blocked_users ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.chat_settings ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.admin_audit_logs ENABLE ROW LEVEL SECURITY;

-- Announcements policies
DROP POLICY IF EXISTS "announcements_select" ON public.announcements;
CREATE POLICY "announcements_select" ON public.announcements
    FOR SELECT TO authenticated
    USING (
        public.cmfe_is_admin()
        OR scheduled_at IS NULL
        OR scheduled_at <= now()
    );

DROP POLICY IF EXISTS "announcements_admin_insert" ON public.announcements;
CREATE POLICY "announcements_admin_insert" ON public.announcements
    FOR INSERT TO authenticated
    WITH CHECK (public.cmfe_is_admin());

DROP POLICY IF EXISTS "announcements_admin_update" ON public.announcements;
CREATE POLICY "announcements_admin_update" ON public.announcements
    FOR UPDATE TO authenticated
    USING (public.cmfe_is_admin())
    WITH CHECK (public.cmfe_is_admin());

DROP POLICY IF EXISTS "announcements_admin_delete" ON public.announcements;
CREATE POLICY "announcements_admin_delete" ON public.announcements
    FOR DELETE TO authenticated
    USING (public.cmfe_is_admin());

-- Announcement reads policies
DROP POLICY IF EXISTS "announcement_reads_select" ON public.announcement_reads;
CREATE POLICY "announcement_reads_select" ON public.announcement_reads
    FOR SELECT TO authenticated
    USING (
        public.cmfe_is_admin()
        OR employee_id = public.cmfe_current_employee_id()
    );

DROP POLICY IF EXISTS "announcement_reads_insert" ON public.announcement_reads;
CREATE POLICY "announcement_reads_insert" ON public.announcement_reads
    FOR INSERT TO authenticated
    WITH CHECK (employee_id = public.cmfe_current_employee_id());

DROP POLICY IF EXISTS "announcement_reads_update" ON public.announcement_reads;
CREATE POLICY "announcement_reads_update" ON public.announcement_reads
    FOR UPDATE TO authenticated
    USING (employee_id = public.cmfe_current_employee_id())
    WITH CHECK (employee_id = public.cmfe_current_employee_id());

-- Community messages policies
DROP POLICY IF EXISTS "community_messages_select" ON public.community_messages;
CREATE POLICY "community_messages_select" ON public.community_messages
    FOR SELECT TO authenticated
    USING (expires_at > now());

DROP POLICY IF EXISTS "community_messages_insert" ON public.community_messages;
CREATE POLICY "community_messages_insert" ON public.community_messages
    FOR INSERT TO authenticated
    WITH CHECK (
        sender_id = public.cmfe_current_employee_id()
        AND NOT EXISTS (
            SELECT 1 FROM public.blocked_users b
            WHERE b.employee_id = public.cmfe_current_employee_id()
        )
        AND (
            public.cmfe_is_admin()
            OR (attachment_url IS NULL AND is_pinned = false)
        )
    );

DROP POLICY IF EXISTS "community_messages_admin_update" ON public.community_messages;
CREATE POLICY "community_messages_admin_update" ON public.community_messages
    FOR UPDATE TO authenticated
    USING (public.cmfe_is_admin())
    WITH CHECK (public.cmfe_is_admin());

DROP POLICY IF EXISTS "community_messages_admin_delete" ON public.community_messages;
CREATE POLICY "community_messages_admin_delete" ON public.community_messages
    FOR DELETE TO authenticated
    USING (
        public.cmfe_is_admin()
        OR sender_id = public.cmfe_current_employee_id()
    );

-- Personal messages policies
DROP POLICY IF EXISTS "personal_messages_select" ON public.personal_messages;
CREATE POLICY "personal_messages_select" ON public.personal_messages
    FOR SELECT TO authenticated
    USING (
        public.cmfe_is_admin()
        OR recipient_id = public.cmfe_current_employee_id()
    );

DROP POLICY IF EXISTS "personal_messages_admin_insert" ON public.personal_messages;
CREATE POLICY "personal_messages_admin_insert" ON public.personal_messages
    FOR INSERT TO authenticated
    WITH CHECK (public.cmfe_is_admin());

DROP POLICY IF EXISTS "personal_messages_recipient_mark_read" ON public.personal_messages;
CREATE POLICY "personal_messages_recipient_mark_read" ON public.personal_messages
    FOR UPDATE TO authenticated
    USING (
        public.cmfe_is_admin()
        OR recipient_id = public.cmfe_current_employee_id()
    )
    WITH CHECK (
        public.cmfe_is_admin()
        OR recipient_id = public.cmfe_current_employee_id()
    );

DROP POLICY IF EXISTS "personal_messages_delete" ON public.personal_messages;
CREATE POLICY "personal_messages_delete" ON public.personal_messages
    FOR DELETE TO authenticated
    USING (
        public.cmfe_is_admin()
        OR recipient_id = public.cmfe_current_employee_id()
        OR sender_id = public.cmfe_current_employee_id()
    );

-- Blocked users policies
DROP POLICY IF EXISTS "blocked_users_select" ON public.blocked_users;
CREATE POLICY "blocked_users_select" ON public.blocked_users
    FOR SELECT TO authenticated
    USING (true);

DROP POLICY IF EXISTS "blocked_users_admin_insert" ON public.blocked_users;
CREATE POLICY "blocked_users_admin_insert" ON public.blocked_users
    FOR INSERT TO authenticated
    WITH CHECK (public.cmfe_is_admin());

DROP POLICY IF EXISTS "blocked_users_admin_delete" ON public.blocked_users;
CREATE POLICY "blocked_users_admin_delete" ON public.blocked_users
    FOR DELETE TO authenticated
    USING (public.cmfe_is_admin());

-- Chat settings policies
DROP POLICY IF EXISTS "chat_settings_select" ON public.chat_settings;
CREATE POLICY "chat_settings_select" ON public.chat_settings
    FOR SELECT TO authenticated
    USING (true);

DROP POLICY IF EXISTS "chat_settings_admin_upsert" ON public.chat_settings;
CREATE POLICY "chat_settings_admin_upsert" ON public.chat_settings
    FOR ALL TO authenticated
    USING (public.cmfe_is_admin())
    WITH CHECK (public.cmfe_is_admin());

-- Admin audit logs policies
DROP POLICY IF EXISTS "admin_audit_logs_admin_select" ON public.admin_audit_logs;
CREATE POLICY "admin_audit_logs_admin_select" ON public.admin_audit_logs
    FOR SELECT TO authenticated
    USING (public.cmfe_is_admin());

DROP POLICY IF EXISTS "admin_audit_logs_admin_insert" ON public.admin_audit_logs;
CREATE POLICY "admin_audit_logs_admin_insert" ON public.admin_audit_logs
    FOR INSERT TO authenticated
    WITH CHECK (public.cmfe_is_admin());

-- ============================================================================
-- Storage Bucket for Admin Community & Announcement Attachments
-- ============================================================================

INSERT INTO storage.buckets (id, name, public)
VALUES ('community-files', 'community-files', false)
ON CONFLICT (id) DO NOTHING;

DROP POLICY IF EXISTS "community_files_read" ON storage.objects;
CREATE POLICY "community_files_read" ON storage.objects
    FOR SELECT TO authenticated
    USING (bucket_id = 'community-files');

DROP POLICY IF EXISTS "community_files_admin_insert" ON storage.objects;
CREATE POLICY "community_files_admin_insert" ON storage.objects
    FOR INSERT TO authenticated
    WITH CHECK (bucket_id = 'community-files' AND public.cmfe_is_admin());

-- ============================================================================
-- Enable Supabase Realtime for Instant Feed Updates
-- ============================================================================

DO $$
DECLARE
    tbl text;
BEGIN
    FOREACH tbl IN ARRAY ARRAY[
        'announcements',
        'announcement_reads',
        'community_messages',
        'personal_messages',
        'blocked_users',
        'chat_settings'
    ]
    LOOP
        IF NOT EXISTS (
            SELECT 1 FROM pg_publication_tables
            WHERE pubname = 'supabase_realtime'
              AND schemaname = 'public'
              AND tablename = tbl
        ) THEN
            EXECUTE format('ALTER PUBLICATION supabase_realtime ADD TABLE public.%I', tbl);
        END IF;
    END LOOP;
END $$;
