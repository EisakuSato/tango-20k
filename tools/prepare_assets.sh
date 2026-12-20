#!/usr/bin/env sh
# Regenerates the bundled assets from data/. Run from the project root.
#   SQLITE=/c/AndroidSDK/platform-tools/sqlite3 sh tools/prepare_assets.sh
# After changing the word data, raise VOCAB_ASSET_VERSION in VocabDatabase.kt
# so installed apps replace their copy (the learning records are kept).
set -eu
SQLITE="${SQLITE:-sqlite3}"
OUT=app/src/main/assets
rm -f "$OUT/vocab.db"
"$SQLITE" "$OUT/vocab.db" < tools/make_vocab_db.sql
cp data/README.md "$OUT/data_README.md"
echo "rows: $("$SQLITE" "$OUT/vocab.db" 'select count(*) from words;')"
