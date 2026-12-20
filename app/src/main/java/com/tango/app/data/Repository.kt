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
}
