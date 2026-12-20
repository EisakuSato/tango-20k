-- Builds app/src/main/assets/vocab.db from data/vocab_freq_20k.sqlite.
-- Drops the unused columns cefr and pos_cefrj. Run from the project root:
--   sqlite3 app/src/main/assets/vocab.db < tools/make_vocab_db.sql
-- The source is attached read-only, and every statement names its schema.
ATTACH 'file:data/vocab_freq_20k.sqlite?mode=ro' AS src;
DROP TABLE IF EXISTS main.words;
CREATE TABLE main.words (
  rank INTEGER PRIMARY KEY,
  lemma TEXT UNIQUE,
  zipf REAL,
  band_k INTEGER,
  coverage_pct REAL,
  forms TEXT,
  ja TEXT,
  ja_source TEXT,
  tag TEXT
);
INSERT INTO main.words
  SELECT rank, lemma, zipf, band_k, coverage_pct, forms, ja, ja_source, tag
  FROM src.words ORDER BY rank;
CREATE INDEX main.idx_band ON words(band_k);
DETACH src;
PRAGMA main.user_version = 1;
VACUUM;
