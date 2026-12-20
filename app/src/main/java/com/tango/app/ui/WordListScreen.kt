package com.tango.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import com.tango.app.data.HideMode
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tango.app.data.GlossMode
import com.tango.app.data.Word
import java.text.NumberFormat
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, FlowPreview::class)
@Composable
fun WordListScreen(
    vm: MainViewModel,
    onOpenSettings: () -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val currentItems by rememberUpdatedState(ui.items)

    // Rank to scroll to once the list for the current filter is built.
    // Starts at the saved position; updated as the user scrolls.
    var anchorRank by rememberSaveable { mutableStateOf<Int?>(null) }
    var showJump by remember { mutableStateOf(false) }
    var detail by remember { mutableStateOf<Word?>(null) }
    var showHideMenu by remember { mutableStateOf(false) }
    val revealed by vm.revealed.collectAsStateWithLifecycle()
    val hideMode = settings?.hideMode ?: HideMode.NONE

    LaunchedEffect(Unit) { vm.onListShown() }

    // Restore the position on first load and keep the same place when the filter changes.
    LaunchedEffect(ui.loading, ui.filter, settings != null) {
        val s = settings ?: return@LaunchedEffect
        if (ui.loading) return@LaunchedEffect
        val target = anchorRank ?: s.lastRank
        listState.scrollToItem(indexForRank(ui.items, target))
    }

    // Remember the top word, for the filter-change anchor and the next app start.
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .debounce(400)
            .collect { index ->
                val rank = rankAt(currentItems, index) ?: return@collect
                anchorRank = rank
                vm.saveLastRank(rank)
            }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("英単語帳") },
                actions = {
                    Box {
                        TextButton(onClick = { showHideMenu = true }) { Text(hideMode.shortLabel) }
                        DropdownMenu(expanded = showHideMenu, onDismissRequest = { showHideMenu = false }) {
                            HideMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text(mode.label) },
                                    leadingIcon = {
                                        if (mode == hideMode) Icon(Icons.Filled.Check, contentDescription = "選択中")
                                    },
                                    onClick = {
                                        showHideMenu = false
                                        vm.setHideMode(mode)
                                    },
                                )
                            }
                        }
                    }
                    TextButton(onClick = { showJump = true }, enabled = !ui.loading) { Text("ジャンプ") }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "設定")
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            ProgressPanel(ui)
            FilterBar(ui.filter, vm::setFilter)
            HorizontalDivider()
            when {
                ui.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                ui.items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (ui.filter == Filter.LEARNED) "理解済みの単語はまだありません" else "すべての単語を理解済みです",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 24.dp),
                ) {
                    var i = 0
                    val items = ui.items
                    while (i < items.size) {
                        val header = items[i] as ListItem.Header
                        stickyHeader(key = header.key, contentType = "header") {
                            SectionHeader(
                                header,
                                onToggle = { vm.toggleSection(header) },
                                onToggleCollapsed = { vm.toggleCollapsed(header) },
                            )
                        }
                        var end = i + 1
                        while (end < items.size && items[end] is ListItem.Row) end++
                        val rows = items.subList(i + 1, end)
                        items(rows.size, key = { rows[it].key }, contentType = { "row" }) { idx ->
                            val row = rows[idx] as ListItem.Row
                            WordRow(
                                row = row,
                                glossMode = settings?.glossMode ?: GlossMode.SHORT,
                                hideMode = hideMode,
                                revealed = row.word.rank in revealed,
                                onReveal = { vm.toggleReveal(row.word) },
                                onSpeak = { vm.speak(row.word) },
                                onToggle = { vm.toggle(row.word) },
                                onLongPress = { detail = row.word },
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        i = end
                    }
                }
            }
        }
    }

    if (showJump) {
        JumpDialog(
            maxSection = (20_000 + Word.SECTION_SIZE - 1) / Word.SECTION_SIZE,
            onDismiss = { showJump = false },
            onJump = { section ->
                showJump = false
                val rank = (section - 1) * Word.SECTION_SIZE + 1
                anchorRank = rank
                val index = indexForSection(ui.items, section - 1) ?: indexForRank(ui.items, rank)
                scope.launch { listState.scrollToItem(index) }
            },
        )
    }

    detail?.let { word ->
        ModalBottomSheet(onDismissRequest = { detail = null }) {
            WordDetail(word, onSpeak = { vm.speak(word) })
        }
    }
}

/**
 * Index of the first row at or after [rank] (its section header stays on top).
 * A folded section that contains or follows [rank] is shown by its header.
 */
private fun indexForRank(items: List<ListItem>, rank: Int): Int {
    if (items.isEmpty()) return 0
    val idx = items.indexOfFirst {
        (it is ListItem.Row && it.word.rank >= rank) ||
            (it is ListItem.Header && it.collapsed && it.lastRank >= rank)
    }
    if (idx < 0) return items.lastIndex
    if (items[idx] is ListItem.Header) return idx
    // At the start of a section, show the header itself.
    return if (idx > 0 && items[idx - 1] is ListItem.Header) idx - 1 else idx
}

private fun indexForSection(items: List<ListItem>, section: Int): Int? =
    items.indexOfFirst { it is ListItem.Header && it.section == section }.takeIf { it >= 0 }

private fun rankAt(items: List<ListItem>, index: Int): Int? =
    when (val item = items.getOrNull(index)) {
        is ListItem.Row -> item.word.rank
        is ListItem.Header -> item.firstRank
        null -> null
    }

@Composable
private fun ProgressPanel(ui: UiState) {
    val nf = remember { NumberFormat.getIntegerInstance() }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("理解済み ", style = MaterialTheme.typography.bodyMedium)
            Text(nf.format(ui.learnedCount), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(" / ${nf.format(ui.totalCount)}語", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.weight(1f))
            Text("カバー率 ", style = MaterialTheme.typography.bodyMedium)
            Text(
                String.format("%.2f%%", ui.coveragePct.coerceAtLeast(0.0)),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.padding(top = 6.dp))
        LinearProgressIndicator(
            progress = { if (ui.totalCount == 0) 0f else ui.learnedCount.toFloat() / ui.totalCount },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterBar(selected: Filter, onSelect: (Filter) -> Unit) {
    SingleChoiceSegmentedButtonRow(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Filter.entries.forEachIndexed { i, f ->
            SegmentedButton(
                selected = f == selected,
                onClick = { onSelect(f) },
                shape = SegmentedButtonDefaults.itemShape(i, Filter.entries.size),
                label = { Text(f.label, fontSize = 13.sp, maxLines = 1) },
            )
        }
    }
}

@Composable
private fun SectionHeader(
    header: ListItem.Header,
    onToggle: () -> Unit,
    onToggleCollapsed: () -> Unit,
) {
    val arrowRotation by animateFloatAsState(if (header.collapsed) -90f else 0f, label = "arrow")
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clickable(
                    onClickLabel = if (header.collapsed) "展開" else "折りたたむ",
                    onClick = onToggleCollapsed,
                )
                .padding(end = 8.dp),
        ) {
            TriStateCheckbox(state = header.state, onClick = onToggle)
            Text(
                "Section ${header.number}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "  ${header.firstRank}–${header.lastRank}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f),
            )
            Spacer(Modifier.weight(1f))
            Text("${header.learned}/${header.total}", style = MaterialTheme.typography.labelLarge)
            Icon(
                Icons.Filled.KeyboardArrowDown,
                contentDescription = if (header.collapsed) "折りたたみ中" else "展開中",
                modifier = Modifier.padding(start = 4.dp).rotate(arrowRotation),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WordRow(
    row: ListItem.Row,
    glossMode: GlossMode,
    hideMode: HideMode,
    revealed: Boolean,
    onReveal: () -> Unit,
    onSpeak: () -> Unit,
    onToggle: () -> Unit,
    onLongPress: () -> Unit,
) {
    val word = row.word
    val hideEnglish = hideMode == HideMode.ENGLISH && !revealed
    val hideJapanese = hideMode == HideMode.JAPANESE && !revealed
    val posColor = MaterialTheme.colorScheme.primary
    val gloss = remember(word.rank, glossMode, posColor) {
        if (glossMode == GlossMode.SHORT) Gloss.shortAnnotated(word.ja, posColor)
        else Gloss.fullAnnotated(word.ja)
    }
    val decoration = if (row.pendingHide) TextDecoration.LineThrough else null
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .combinedClickable(onClick = onSpeak, onLongClick = onLongPress, onLongClickLabel = "詳細")
            .alpha(if (row.pendingHide) 0.45f else 1f)
            .padding(end = 12.dp, top = 2.dp, bottom = 6.dp),
    ) {
        Checkbox(checked = row.learned, onCheckedChange = { onToggle() })
        Column(Modifier.weight(0.38f).padding(top = 6.dp)) {
            Text(
                "${word.rank}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (hideEnglish) {
                HiddenCover(onReveal, Modifier.padding(top = 2.dp))
            } else {
                Text(
                    word.lemma,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = decoration,
                    modifier = if (hideMode == HideMode.ENGLISH) Modifier.clickable(onClick = onReveal) else Modifier,
                )
                if (word.pron.isNotEmpty()) {
                    Text(
                        "/${word.pron}/",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        if (hideJapanese) {
            HiddenCover(onReveal, Modifier.weight(0.62f).padding(top = 18.dp))
        } else {
            Text(
                gloss,
                style = MaterialTheme.typography.bodyMedium,
                textDecoration = decoration,
                modifier = Modifier
                    .weight(0.62f)
                    .padding(top = 18.dp)
                    .then(if (hideMode == HideMode.JAPANESE) Modifier.clickable(onClick = onReveal) else Modifier),
            )
        }
    }
}

/** Stands in for a hidden word or gloss; tap to show it. */
@Composable
private fun HiddenCover(onReveal: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClickLabel = "表示", onClick = onReveal)
            .padding(vertical = 6.dp),
    ) {
        Text(
            "タップで表示",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun WordDetail(word: Word, onSpeak: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(word.lemma, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(12.dp))
            TextButton(onClick = onSpeak) { Text("▶ 発音") }
        }
        if (word.pron.isNotEmpty()) Text("/${word.pron}/", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "頻度順位 ${word.rank} ・ Zipf ${"%.2f".format(word.zipf)} ・ 累積カバー率 ${"%.2f".format(word.coveragePct)}%",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (word.forms.isNotEmpty()) {
            Text("活用形: " + word.forms.replace(";", ", "), style = MaterialTheme.typography.bodyMedium)
        }
        HorizontalDivider()
        Text(Gloss.fullAnnotated(word.ja), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun JumpDialog(maxSection: Int, onDismiss: () -> Unit, onJump: (Int) -> Unit) {
    var text by remember { mutableStateOf("") }
    val value = text.toIntOrNull()
    val valid = value != null && value in 1..maxSection
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("セクションへジャンプ") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.filter(Char::isDigit).take(4) },
                label = { Text("セクション番号 (1–$maxSection)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        },
        confirmButton = {
            TextButton(onClick = { onJump(value!!) }, enabled = valid) { Text("移動") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("キャンセル") } },
    )
}
