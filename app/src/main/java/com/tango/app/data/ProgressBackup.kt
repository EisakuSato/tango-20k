package com.tango.app.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** One learned word as stored in progress.db. */
data class LearnedRecord(val lemma: String, val learnedAt: Long)

/** The contents of a learning-record file. */
data class ProgressBackupFile(val exportedAt: Long, val records: List<LearnedRecord>)

class BackupFormatException(message: String) : Exception(message)

/**
 * The file format for moving learning records between devices:
 *
 * ```
 * {"app":"tango","format":1,"exported_at":<ms>,
 *  "learned":[{"lemma":"the","learned_at":<ms>}, ...]}
 * ```
 */
object ProgressBackup {
    const val APP_ID = "tango"
    const val FORMAT = 1

    fun encode(records: Collection<LearnedRecord>, exportedAt: Long): String {
        val learned = JSONArray()
        for (r in records.sortedBy { it.learnedAt }) {
            learned.put(JSONObject().put("lemma", r.lemma).put("learned_at", r.learnedAt))
        }
        return JSONObject()
            .put("app", APP_ID)
            .put("format", FORMAT)
            .put("exported_at", exportedAt)
            .put("learned", learned)
            .toString()
    }

    /**
     * Parses a file written by [encode]. Duplicate lemmas keep the earliest time.
     * @throws BackupFormatException if the text is not a learning-record file this version can read.
     */
    fun decode(text: String): ProgressBackupFile {
        val root = try {
            JSONObject(text)
        } catch (_: JSONException) {
            throw BackupFormatException("このアプリの学習記録ファイルではありません")
        }
        if (root.optString("app") != APP_ID) {
            throw BackupFormatException("このアプリの学習記録ファイルではありません")
        }
        val format = root.optInt("format", -1)
        if (format < 1) throw BackupFormatException("ファイルの形式が正しくありません")
        if (format > FORMAT) {
            throw BackupFormatException("新しい版のアプリで書き出したファイルです。アプリを更新してください")
        }
        val exportedAt = root.optLong("exported_at", 0L)
        val learned = root.optJSONArray("learned")
            ?: throw BackupFormatException("ファイルの形式が正しくありません")

        val earliest = LinkedHashMap<String, Long>()
        for (i in 0 until learned.length()) {
            val item = learned.optJSONObject(i)
                ?: throw BackupFormatException("ファイルの形式が正しくありません")
            val lemma = item.optString("lemma").trim()
            if (lemma.isEmpty()) throw BackupFormatException("ファイルの形式が正しくありません")
            val at = item.optLong("learned_at", exportedAt)
            earliest[lemma] = earliest[lemma]?.let { minOf(it, at) } ?: at
        }
        return ProgressBackupFile(exportedAt, earliest.map { (k, v) -> LearnedRecord(k, v) })
    }
}
