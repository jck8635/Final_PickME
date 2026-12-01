BEGIN;
ALTER TABLE public."user" ADD COLUMN IF NOT EXISTS provider varchar(20);
ALTER TABLE public."user" ADD COLUMN IF NOT EXISTS provider_id varchar(100);
DO $$ BEGIN
 IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid = 'public."user"'::regclass AND conname = 'uq_user_provider_provider_id') THEN
  ALTER TABLE public."user" ADD CONSTRAINT uq_user_provider_provider_id UNIQUE (provider, provider_id);
 END IF;
END $$;
COMMIT;
