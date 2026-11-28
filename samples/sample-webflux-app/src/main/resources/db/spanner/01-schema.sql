CREATE TABLE ledger_events (
  event_id STRING(64) NOT NULL,
  event_type STRING(128) NOT NULL,
  enrichment_tag STRING(128) NOT NULL,
  payload STRING(MAX) NOT NULL,
  created_at STRING(64) NOT NULL
) PRIMARY KEY (event_id);
