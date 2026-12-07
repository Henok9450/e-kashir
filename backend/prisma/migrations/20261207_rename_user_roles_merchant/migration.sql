-- Rename legacy ride-hailing UserRole enum values to e-Cashier merchant roles
DO $$
BEGIN
  IF EXISTS (
    SELECT 1 FROM pg_enum e
    JOIN pg_type t ON t.oid = e.enumtypid
    WHERE t.typname = 'UserRole' AND e.enumlabel = 'INDIVIDUAL_DRIVER'
  ) THEN
    ALTER TYPE "UserRole" RENAME VALUE 'INDIVIDUAL_DRIVER' TO 'MERCHANT';
  END IF;

  IF EXISTS (
    SELECT 1 FROM pg_enum e
    JOIN pg_type t ON t.oid = e.enumtypid
    WHERE t.typname = 'UserRole' AND e.enumlabel = 'FLEET_OWNER'
  ) THEN
    ALTER TYPE "UserRole" RENAME VALUE 'FLEET_OWNER' TO 'SHOP_OWNER';
  END IF;
END $$;

ALTER TABLE "users" ALTER COLUMN "role" SET DEFAULT 'MERCHANT';
