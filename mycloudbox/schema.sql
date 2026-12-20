-- MyCloudBox v1. Run once in a new, dedicated D1 database.
CREATE TABLE IF NOT EXISTS items (
  id TEXT PRIMARY KEY NOT NULL,
  kind TEXT NOT NULL CHECK(kind IN ('text','link','code','file')),
  title TEXT NOT NULL,
  category TEXT NOT NULL DEFAULT '',
  description TEXT NOT NULL DEFAULT '',
  filename TEXT NOT NULL,
  mime TEXT NOT NULL,
  size INTEGER NOT NULL CHECK(size >= 0),
  content TEXT NOT NULL,
  created_at TEXT NOT NULL,
  share_hash TEXT UNIQUE,
  share_until INTEGER
);
CREATE INDEX IF NOT EXISTS items_created ON items(created_at DESC, id DESC);
