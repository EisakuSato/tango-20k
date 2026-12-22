package com.tango.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Learning records, kept apart from the word list in progress.db.
 * Keyed by lemma so records survive a rebuild of the word data that shifts ranks.
 */
class ProgressDatabase(context: Context) :
    SQLiteOpenHelper(context, "progress.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE learned (lemma TEXT PRIMARY KEY NOT NULL, learned_at INTEGER NOT NULL)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun loadLearned(): Set<String> {
        val out = HashSet<String>()
        readableDatabase.rawQuery("SELECT lemma FROM learned", null).use { c ->
            while (c.moveToNext()) out += c.getString(0)
        }
        return out
    }

    fun setLearned(lemmas: Collection<String>, learned: Boolean) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val now = System.currentTimeMillis()
            for (lemma in lemmas) {
                if (learned) {
                    val values = ContentValues(2).apply {
                        put("lemma", lemma)
                        put("learned_at", now)
                    }
                    db.insertWithOnConflict("learned", null, values, SQLiteDatabase.CONFLICT_IGNORE)
                } else {
                    db.delete("learned", "lemma = ?", arrayOf(lemma))
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun loadRecords(): List<LearnedRecord> {
        val out = ArrayList<LearnedRecord>()
        readableDatabase.rawQuery("SELECT lemma, learned_at FROM learned", null).use { c ->
            while (c.moveToNext()) out += LearnedRecord(c.getString(0), c.getLong(1))
        }
        return out
    }

    /**
     * Adds records from a file in one transaction. With [replace], the current
     * records are removed first; otherwise a word already learned keeps the earlier time.
     */
    fun importRecords(records: Collection<LearnedRecord>, replace: Boolean) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            if (replace) db.delete("learned", null, null)
            for (r in records) {
                val values = ContentValues(2).apply {
                    put("lemma", r.lemma)
                    put("learned_at", r.learnedAt)
                }
                val row = db.insertWithOnConflict("learned", null, values, SQLiteDatabase.CONFLICT_IGNORE)
                if (row == -1L) {
                    db.execSQL(
                        "UPDATE learned SET learned_at = ? WHERE lemma = ? AND learned_at > ?",
                        arrayOf<Any>(r.learnedAt, r.lemma, r.learnedAt),
                    )
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun clear() {
        writableDatabase.delete("learned", null, null)
    }
}
