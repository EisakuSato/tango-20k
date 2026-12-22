package com.tango.app.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class Repository(context: Context) {
    private val vocab = VocabDatabase(context)
    private val progress = ProgressDatabase(context)
    val settings = SettingsStore(context)

    /** Writes run one at a time, in order, so quick on/off taps land correctly. */
    private val writeDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + writeDispatcher)

    private val _learned = MutableStateFlow<Set<String>>(emptySet())
    val learned: StateFlow<Set<String>> = _learned.asStateFlow()

    private val loadLock = Mutex()
    private var words: List<Word>? = null

    /** Loads the word list and the learning records (once). */
    suspend fun load(): List<Word> = loadLock.withLock {
        words ?: withContext(Dispatchers.IO) {
            _learned.value = progress.loadLearned()
            vocab.loadAll()
        }.also { words = it }
    }

    fun setLearned(lemmas: Collection<String>, learned: Boolean) {
        if (lemmas.isEmpty()) return
        val copy = lemmas.toList()
        _learned.update { if (learned) it + copy else it - copy.toSet() }
        scope.launch { progress.setLearned(copy, learned) }
    }

    fun clearLearned() {
        _learned.value = emptySet()
        scope.launch { progress.clear() }
    }

    /** The learning records as file text, and how many. Runs after any pending writes. */
    suspend fun exportLearned(now: Long = System.currentTimeMillis()): Pair<String, Int> =
        withContext(writeDispatcher) {
            val records = progress.loadRecords()
            ProgressBackup.encode(records, now) to records.size
        }

    /** Splits a file's records into words in the word list and words that are not. */
    suspend fun checkImport(file: ProgressBackupFile): ImportPlan {
        val known = load().mapTo(HashSet()) { it.lemma }
        val (usable, unknown) = file.records.partition { it.lemma in known }
        return ImportPlan(file.exportedAt, usable, unknown.size)
    }

    /** Writes the records of [plan]. Returns how many words became newly learned. */
    suspend fun importLearned(plan: ImportPlan, replace: Boolean): Int =
        withContext(writeDispatcher) {
            progress.importRecords(plan.records, replace)
            val lemmas = plan.records.mapTo(HashSet()) { it.lemma }
            var added = 0
            _learned.update { current ->
                added = (lemmas - current).size
                if (replace) lemmas else current + lemmas
            }
            added
        }
}

/** A file's records checked against the word list, ready to import. */
data class ImportPlan(
    val exportedAt: Long,
    val records: List<LearnedRecord>,
    /** Words in the file that the word list does not have; they are left out. */
    val skipped: Int,
)
