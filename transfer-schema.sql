-- Execute ONLY on TRANSFER_DB. No modifications to BOX_DB.
CREATE TABLE IF NOT EXISTS transfers (
 id TEXT PRIMARY KEY,
 project_id TEXT NOT NULL,
 kind TEXT NOT NULL CHECK(kind IN ('archive','worker')),
 title TEXT NOT NULL,
 source TEXT NOT NULL CHECK(source IN ('device','developer','box')),
 report TEXT NOT NULL,
 tests TEXT NOT NULL,
 base_build TEXT,
 proposed_build TEXT,
 status TEXT NOT NULL DEFAULT 'DRAFT' CHECK(status IN ('DRAFT','REVIEW','APPROVED','READY','ARCHIVED','DEPLOYED','REJECTED','CANCELLED')),
 revision INTEGER NOT NULL DEFAULT 1,
 manifest_hash TEXT,
 selection TEXT,
 created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS transfer_files (
 id TEXT PRIMARY KEY,
 transfer_id TEXT NOT NULL REFERENCES transfers(id),
 path TEXT NOT NULL,
 size INTEGER NOT NULL,
 sha256 TEXT NOT NULL,
 data BLOB NOT NULL,
 created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE(transfer_id,path)
);
CREATE TABLE IF NOT EXISTS transfer_events (
 id INTEGER PRIMARY KEY AUTOINCREMENT,
 transfer_id TEXT NOT NULL REFERENCES transfers(id),
 action TEXT NOT NULL,
 details TEXT NOT NULL,
 created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS transfer_by_project ON transfers(project_id,created_at);
CREATE INDEX IF NOT EXISTS transfer_events_by_transfer ON transfer_events(transfer_id,id);
-- Only one release waiting for the owner at a time.
CREATE UNIQUE INDEX IF NOT EXISTS one_ready_worker ON transfers(kind) WHERE kind='worker' AND status='READY';
