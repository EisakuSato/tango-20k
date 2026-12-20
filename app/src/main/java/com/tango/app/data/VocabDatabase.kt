package com.tango.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.tango.app.ui.Gloss
import java.io.File

/**
 * The bundled word list (assets/vocab.db). It is copied out of the APK once and
 * then only ever opened with OPEN_READONLY: the app never writes to it.
 */
class VocabDatabase(private val context: Context) {

    private fun ensureCopied(): File {
        val file = File(context.noBackupFilesDir, DB_NAME)
        val prefs = context.getSharedPreferences("vocab_asset", Context.MODE_PRIVATE)
        if (!file.exists() || prefs.getInt(KEY_VERSION, 0) != VOCAB_ASSET_VERSION) {
            val tmp = File(file.parentFile, "$DB_NAME.tmp")
            context.assets.open(DB_NAME).use { input ->
                tmp.outputStream().use { input.copyTo(it) }
            }
            if (!tmp.renameTo(file)) {
                file.delete()
                check(tmp.renameTo(file)) { "Could not install $DB_NAME" }
            }
            prefs.edit().putInt(KEY_VERSION, VOCAB_ASSET_VERSION).apply()
        }
        return file
    }

    /** Loads every word in rank order. Call off the main thread. */
    fun loadAll(): List<Word> {
        val file = ensureCopied()
        val db = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)
        db.use {
            val out = ArrayList<Word>(20_000)
            it.rawQuery(
                "SELECT rank, lemma, zipf, coverage_pct, forms, ja, ja_source, tag FROM words ORDER BY rank",
                null,
            ).use { c ->
                var prevCoverage = 0.0
                while (c.moveToNext()) {
                    val coverage = c.getDouble(3)
                    val ja = c.getString(5).orEmpty()
                    out += Word(
                        rank = c.getInt(0),
                        lemma = c.getString(1),
                        zipf = c.getDouble(2),
                        coveragePct = coverage,
                        coverageShare = coverage - prevCoverage,
                        forms = c.getString(4).orEmpty(),
                        ja = ja,
                        jaSource = c.getString(6).orEmpty(),
                        isVulgar = c.getString(7) == "vulgar",
                        pron = Gloss.pronunciation(ja),
                    )
                    prevCoverage = coverage
                }
            }
            return out
        }
    }

    companion object {
        private const val DB_NAME = "vocab.db"
        private const val KEY_VERSION = "version"

        /** Raise when assets/vocab.db changes, so installed copies are replaced. */
        const val VOCAB_ASSET_VERSION = 1
    }
}
