-- Test schema for starter-spanner integration tests
CREATE TABLE ledger_entries (
  entry_id STRING(64) NOT NULL,
  description STRING(256) NOT NULL,
  amount_cents INT64 NOT NULL
) PRIMARY KEY (entry_id);

CREATE INDEX idx_ledger_entries_amount ON ledger_entries(amount_cents);
