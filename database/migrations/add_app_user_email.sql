-- Migration for Lab 5 (Staff search by email & password reset delivery)
-- Run on Supabase PostgreSQL before using staff email features.
BEGIN;

ALTER TABLE public.app_user
  ADD COLUMN IF NOT EXISTS email varchar(254);

CREATE UNIQUE INDEX IF NOT EXISTS app_user_email_uq
  ON public.app_user (lower(email))
  WHERE email IS NOT NULL;

COMMIT;
