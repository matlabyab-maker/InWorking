-- MyCloudBox v1.3.2: additive idempotency receipts for BOX_DB only.
-- Safe to run more than once. Does not alter or delete existing project data.
CREATE TABLE IF NOT EXISTS project_requests (
    project_id TEXT NOT NULL,
    request_id TEXT NOT NULL,
    request_hash TEXT NOT NULL,
    response_json TEXT NOT NULL,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (project_id, request_id),
    FOREIGN KEY (project_id) REFERENCES projects(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_project_requests_created ON project_requests(created_at);
