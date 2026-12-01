-- Repair only the known mojibake value; safe to run again.
WITH repaired AS (
    UPDATE public.app_user
    SET full_name = U&'Ch\1ee7 qu\00e1n PolyCafe', updated_at = CURRENT_TIMESTAMP
    WHERE username = 'owner'
      AND full_name = U&'Ch\00e1\00bb\00a7 qu\00c3\00a1n PolyCafe'
    RETURNING id, full_name
), logged AS (
    INSERT INTO public.audit_log(action, entity_type, entity_id, before_data,
                                 after_data, reason, request_id)
    SELECT 'data.utf8_repair', 'app_user', id,
           jsonb_build_object('full_name', U&'Ch\00e1\00bb\00a7 qu\00c3\00a1n PolyCafe'),
           jsonb_build_object('full_name', full_name),
           'Repair UTF-8 encoding of the bootstrap owner display name',
           gen_random_uuid()::text
    FROM repaired
    RETURNING entity_id
)
SELECT count(*) AS repaired_accounts FROM logged;