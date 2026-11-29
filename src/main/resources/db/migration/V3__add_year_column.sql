ALTER TABLE budgets ADD COLUMN year_created INTEGER;
UPDATE budgets SET year_created = EXTRACT(YEAR FROM created_at AT TIME ZONE 'Asia/Kuala_Lumpur');
ALTER TABLE budgets ALTER COLUMN year_created SET NOT NULL;

CREATE UNIQUE INDEX uq_budget_user_category_period
  ON budgets (user_id, category, year_created, created_month)
  WHERE deleted_at IS NULL;

ALTER TABLE transactions ALTER COLUMN description DROP NOT NULL;

ALTER TABLE users ADD COLUMN currency varchar(50) DEFAULT 'MYR';