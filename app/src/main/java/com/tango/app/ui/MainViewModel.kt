package com.tango.app.ui

import android.app.Application
import android.net.Uri
import androidx.compose.ui.state.ToggleableState
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tango.app.TangoApp
import com.tango.app.data.BackupFormatException
import com.tango.app.data.GlossMode
import com.tango.app.data.HideMode
import com.tango.app.data.ImportPlan
import com.tango.app.data.ProgressBackup
import com.tango.app.data.Settings
import com.tango.app.data.Word
import com.tango.app.tts.Speaker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

enum class Filter(val label: String) {
    ALL("全単語"),
    UNLEARNED("理解済みを除く"),
    LEARNED("理解済み"),
}

sealed interface ListItem {
    val key: Any

    data class Header(
        val section: Int,
        val firstRank: Int,
        val lastRank: Int,
        val learned: Int,
        val total: Int,
        val collapsed: Boolean = false,
    ) : ListItem {
        override val key: Any get() = "h$section"
        val number: Int get() = section + 1
        val state: ToggleableState
            get() = when (learned) {
                0 -> ToggleableState.Off
                total -> ToggleableState.On
                else -> ToggleableState.Indeterminate
            }
    }

    data class Row(val word: Word, val learned: Boolean, val pendingHide: Boolean) : ListItem {
        override val key: Any get() = word.rank
    }
}

data class UiState(
    val loading: Boolean = true,
    val filter: Filter = Filter.ALL,
    val items: List<ListItem> = emptyList(),
    val learnedCount: Int = 0,
    val totalCount: Int = 0,
    /** Sum of the coverage shares of the learned words (案(a)). */
    val coveragePct: Double = 0.0,
    val sectionCount: Int = 0,
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as TangoApp).repository
    val speaker = Speaker(app)

    private val words = MutableStateFlow<List<Word>?>(null)
    private val filter = MutableStateFlow(Filter.ALL)

    /**
     * Words changed while a filter other than ALL is shown. They stay on screen
     * (dimmed) until the filter changes or the list is reopened, so the list
     * does not jump under the user's finger.
     */
    private val keepVisible = MutableStateFlow<Set<String>>(emptySet())

    val settings: StateFlow<Settings?> = repo.settings.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val speakerStatus = speaker.status

    init {
        viewModelScope.launch { words.value = repo.load() }
        viewModelScope.launch {
            settings.filterNotNull().map { it.speechRate }.distinctUntilChanged()
                .collect { speaker.setRate(it) }
        }
    }

    private data class ListOptions(val showVulgar: Boolean, val collapsed: Set<Int>)

    private val listOptions = settings.filterNotNull()
        .map { ListOptions(it.showVulgar, it.collapsedSections) }
        .distinctUntilChanged()

    val ui: StateFlow<UiState> = combine(
        words.filterNotNull(), repo.learned, filter, keepVisible, listOptions,
    ) { all, learned, filter, keep, opts ->
        build(all, learned, filter, keep, opts.showVulgar, opts.collapsed)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, UiState())

    private fun build(
        all: List<Word>,
        learned: Set<String>,
        filter: Filter,
        keep: Set<String>,
        showVulgar: Boolean,
        collapsed: Set<Int>,
    ): UiState {
        val items = ArrayList<ListItem>(all.size + all.size / Word.SECTION_SIZE + 1)
        var learnedCount = 0
        var total = 0
        var coverage = 0.0
        var sections = 0

        var i = 0
        while (i < all.size) {
            val section = all[i].section
            var end = i
            while (end < all.size && all[end].section == section) end++

            val sectionWords = all.subList(i, end).filter { showVulgar || !it.isVulgar }
            var sectionLearned = 0
            val rows = ArrayList<ListItem.Row>(sectionWords.size)
            for (w in sectionWords) {
                val isLearned = w.lemma in learned
                if (isLearned) {
                    sectionLearned++
                    coverage += w.coverageShare
                }
                val pending = w.lemma in keep
                val show = when (filter) {
                    Filter.ALL -> true
                    Filter.UNLEARNED -> !isLearned || pending
                    Filter.LEARNED -> isLearned || pending
                }
                if (show) rows += ListItem.Row(w, isLearned, pending && filter != Filter.ALL)
            }
            learnedCount += sectionLearned
            total += sectionWords.size
            if (sectionWords.isNotEmpty()) sections++
            if (rows.isNotEmpty()) {
                val isCollapsed = section in collapsed
                items += ListItem.Header(
                    section = section,
                    firstRank = section * Word.SECTION_SIZE + 1,
                    lastRank = (section + 1) * Word.SECTION_SIZE,
                    learned = sectionLearned,
                    total = sectionWords.size,
                    collapsed = isCollapsed,
                )
                if (!isCollapsed) items += rows
            }
            i = end
        }
        return UiState(
            loading = false,
            filter = filter,
            items = items,
            learnedCount = learnedCount,
            totalCount = total,
            coveragePct = coverage,
            sectionCount = sections,
        )
    }

    fun setFilter(f: Filter) {
        keepVisible.value = emptySet()
        filter.value = f
    }

    /** Called when the list screen is shown again (e.g. back from settings). */
    fun onListShown() {
        keepVisible.value = emptySet()
    }

    fun toggle(word: Word) {
        val nowLearned = word.lemma !in repo.learned.value
        if (filter.value != Filter.ALL) keepVisible.value = keepVisible.value + word.lemma
        repo.setLearned(listOf(word.lemma), nowLearned)
    }

    /** All words of the section (as currently shown, vulgar filter applied) become learned; if they already all are, unlearned. */
    fun toggleSection(header: ListItem.Header) {
        val all = words.value ?: return
        val show = settings.value?.showVulgar ?: false
        val sectionWords = all.filter { it.section == header.section && (show || !it.isVulgar) }
            .map { it.lemma }
        val learned = repo.learned.value
        val makeLearned = !sectionWords.all { it in learned }
        if (filter.value != Filter.ALL) keepVisible.value = keepVisible.value + sectionWords
        repo.setLearned(sectionWords, makeLearned)
    }

    fun toggleCollapsed(header: ListItem.Header) {
        viewModelScope.launch { repo.settings.toggleSectionCollapsed(header.section) }
    }

    fun speak(word: Word) = speaker.speak(word.lemma)

    fun saveLastRank(rank: Int) {
        viewModelScope.launch { repo.settings.setLastRank(rank) }
    }

    /** Ranks of words whose hidden side the user has tapped open (until the mode changes). */
    private val _revealed = MutableStateFlow<Set<Int>>(emptySet())
    val revealed: StateFlow<Set<Int>> = _revealed

    fun setHideMode(m: HideMode) {
        _revealed.value = emptySet()
        viewModelScope.launch { repo.settings.setHideMode(m) }
    }

    fun toggleReveal(word: Word) {
        val r = _revealed.value
        _revealed.value = if (word.rank in r) r - word.rank else r + word.rank
    }

    fun setShowVulgar(v: Boolean) = viewModelScope.launch { repo.settings.setShowVulgar(v) }
    fun setGlossMode(m: GlossMode) = viewModelScope.launch { repo.settings.setGlossMode(m) }
    fun setSpeechRate(r: Float) = viewModelScope.launch { repo.settings.setSpeechRate(r) }

    fun resetProgress() {
        keepVisible.value = emptySet()
        repo.clearLearned()
    }

    /** All learned words, including ones the list hides (e.g. vulgar words). */
    val learnedRecordCount: StateFlow<Int> = repo.learned.map { it.size }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    /** True while a learning-record file is being read or written. */
    private val _transferBusy = MutableStateFlow(false)
    val transferBusy: StateFlow<Boolean> = _transferBusy

    /** A file that has been read and checked, waiting for the user to choose merge or replace. */
    private val _pendingImport = MutableStateFlow<ImportPlan?>(null)
    val pendingImport: StateFlow<ImportPlan?> = _pendingImport

    /** A one-off message about the last export or import. */
    private val _transferMessage = MutableStateFlow<String?>(null)
    val transferMessage: StateFlow<String?> = _transferMessage

    fun clearTransferMessage() {
        _transferMessage.value = null
    }

    private fun transfer(block: suspend () -> Unit) {
        if (_transferBusy.value) return
        _transferBusy.value = true
        viewModelScope.launch {
            try {
                block()
            } finally {
                _transferBusy.value = false
            }
        }
    }

    fun exportLearned(uri: Uri) = transfer {
        val resolver = getApplication<Application>().contentResolver
        _transferMessage.value = try {
            val (text, count) = repo.exportLearned()
            withContext(Dispatchers.IO) {
                resolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) }
                    ?: throw IOException("cannot open $uri")
            }
            "${count}語の学習記録を書き出しました"
        } catch (e: IOException) {
            "書き出せませんでした（${e.message}）"
        } catch (e: SecurityException) {
            "書き出せませんでした（${e.message}）"
        }
    }

    fun readImportFile(uri: Uri) = transfer {
        val resolver = getApplication<Application>().contentResolver
        try {
            val text = withContext(Dispatchers.IO) {
                resolver.openInputStream(uri)?.use { input ->
                    val bytes = input.readNBytesCompat(MAX_IMPORT_BYTES + 1)
                    if (bytes.size > MAX_IMPORT_BYTES) throw BackupFormatException("ファイルが大きすぎます")
                    bytes.toString(Charsets.UTF_8)
                } ?: throw IOException("cannot open $uri")
            }
            val file = withContext(Dispatchers.Default) { ProgressBackup.decode(text) }
            _pendingImport.value = repo.checkImport(file)
        } catch (e: BackupFormatException) {
            _transferMessage.value = "読み込めませんでした：${e.message}"
        } catch (e: IOException) {
            _transferMessage.value = "読み込めませんでした（${e.message}）"
        } catch (e: SecurityException) {
            _transferMessage.value = "読み込めませんでした（${e.message}）"
        }
    }

    fun cancelImport() {
        _pendingImport.value = null
    }

    fun confirmImport(replace: Boolean) {
        val plan = _pendingImport.value ?: return
        _pendingImport.value = null
        transfer {
            keepVisible.value = emptySet()
            val added = repo.importLearned(plan, replace)
            val head = if (replace) {
                "学習記録を置き換えました（${plan.records.size}語）"
            } else {
                "学習記録を統合しました（新たに${added}語）"
            }
            val tail = if (plan.skipped > 0) "。単語帳にない${plan.skipped}語は読み込んでいません" else ""
            _transferMessage.value = head + tail
        }
    }

    override fun onCleared() {
        speaker.shutdown()
    }
}

/** Learning-record files are well under 1 MB; refuse anything far larger. */
private const val MAX_IMPORT_BYTES = 10 * 1024 * 1024

/** InputStream.readNBytes needs API 33; minSdk is 26. */
private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(64 * 1024)
    while (out.size() < limit) {
        val n = read(buf, 0, minOf(buf.size, limit - out.size()))
        if (n < 0) break
        out.write(buf, 0, n)
    }
    return out.toByteArray()
}
