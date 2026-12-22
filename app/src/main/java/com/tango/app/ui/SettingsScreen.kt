package com.tango.app.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tango.app.data.GlossMode
import com.tango.app.tts.Speaker
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit, onOpenLicense: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val ttsStatus by vm.speakerStatus.collectAsStateWithLifecycle()
    val s = settings ?: return
    val context = LocalContext.current
    var confirmReset by remember { mutableStateOf(false) }
    var rate by remember(s.speechRate) { mutableFloatStateOf(s.speechRate) }
    val transferBusy by vm.transferBusy.collectAsStateWithLifecycle()
    val pendingImport by vm.pendingImport.collectAsStateWithLifecycle()
    val transferMessage by vm.transferMessage.collectAsStateWithLifecycle()
    val learnedCount by vm.learnedRecordCount.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) vm.exportLearned(uri) }
    // Any type: some file pickers and cloud drives do not report .json files as application/json.
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) vm.readImportFile(uri) }

    LaunchedEffect(transferMessage) {
        val message = transferMessage ?: return@LaunchedEffect
        vm.clearTransferMessage()
        snackbar.showSnackbar(message)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("設定") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "戻る")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
        ) {
            SectionTitle("出題")
            ListItem(
                headlineContent = { Text("卑語を表示する") },
                supportingContent = { Text("tag が vulgar の18語を一覧に含めます") },
                trailingContent = { Switch(checked = s.showVulgar, onCheckedChange = null) },
                modifier = Modifier.clickable { vm.setShowVulgar(!s.showVulgar) },
            )
            HorizontalDivider()

            SectionTitle("日本語訳の表示")
            GlossMode.entries.forEach { mode ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(
                            selected = s.glossMode == mode,
                            onClick = { vm.setGlossMode(mode) },
                            role = Role.RadioButton,
                        )
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    RadioButton(selected = s.glossMode == mode, onClick = null)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(if (mode == GlossMode.SHORT) "簡潔" else "全文")
                        Text(
                            if (mode == GlossMode.SHORT) "主な訳を最大3つ（長押しで全文）" else "辞書の訳をすべて表示",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            HorizontalDivider(Modifier.padding(top = 8.dp))

            SectionTitle("発音")
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text("読み上げ速度 ${"%.1f".format(rate)}×")
                Slider(
                    value = rate,
                    onValueChange = { rate = it },
                    onValueChangeFinished = { vm.setSpeechRate(rate) },
                    valueRange = 0.5f..1.5f,
                    steps = 9,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        when (ttsStatus) {
                            Speaker.Status.INITIALIZING -> "音声エンジンを準備中…"
                            Speaker.Status.READY -> "英語の音声を利用できます"
                            Speaker.Status.NO_ENGINE -> "音声エンジンが見つかりません"
                            Speaker.Status.NO_ENGLISH -> "英語(US)の音声データがありません。TTS設定からダウンロードしてください"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (ttsStatus == Speaker.Status.READY) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { vm.speaker.speak("vocabulary") }) { Text("試聴") }
                }
                TextButton(onClick = {
                    val intents = listOf(
                        Intent("com.android.settings.TTS_SETTINGS"),
                        Intent(android.speech.tts.TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA),
                        Intent(AndroidSettings.ACTION_SETTINGS),
                    )
                    for (intent in intents) {
                        try {
                            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            break
                        } catch (_: ActivityNotFoundException) {
                        }
                    }
                }) { Text("端末の音声読み上げ設定を開く") }
            }
            HorizontalDivider()

            SectionTitle("学習記録")
            ListItem(
                headlineContent = { Text("学習記録を書き出す") },
                supportingContent = { Text("理解済みの単語（${learnedCount}語）をファイルに保存します。保存先に Google ドライブなども選べます") },
                modifier = Modifier.clickable(enabled = !transferBusy) {
                    val date = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                    exportLauncher.launch("tango-learned-$date.json")
                },
            )
            ListItem(
                headlineContent = { Text("学習記録を読み込む") },
                supportingContent = { Text("書き出したファイルから理解済みの単語を取り込みます") },
                modifier = Modifier.clickable(enabled = !transferBusy) {
                    importLauncher.launch(arrayOf("*/*"))
                },
            )
            ListItem(
                headlineContent = { Text("学習記録をリセット", color = MaterialTheme.colorScheme.error) },
                supportingContent = { Text("理解済みのチェックをすべて外します") },
                modifier = Modifier.clickable { confirmReset = true },
            )
            HorizontalDivider()

            SectionTitle("このアプリについて")
            ListItem(
                headlineContent = { Text("ライセンス・出典") },
                supportingContent = { Text("単語データ: CC BY-SA 4.0") },
                modifier = Modifier.clickable(onClick = onOpenLicense),
            )
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("学習記録をリセットしますか？") },
            text = { Text("理解済みのチェックがすべて外れます。元に戻せません。") },
            confirmButton = {
                TextButton(onClick = { vm.resetProgress(); confirmReset = false }) {
                    Text("リセット", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("キャンセル") } },
        )
    }

    pendingImport?.let { plan ->
        val exported = if (plan.exportedAt > 0) {
            SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.JAPAN).format(Date(plan.exportedAt))
        } else {
            "不明"
        }
        AlertDialog(
            onDismissRequest = { vm.cancelImport() },
            title = { Text("学習記録を読み込みますか？") },
            text = {
                Column {
                    Text("ファイルの理解済み: ${plan.records.size}語（書き出し: $exported）")
                    if (plan.skipped > 0) Text("単語帳にない${plan.skipped}語は読み込みません")
                    Text(
                        "\n統合：今の記録に追加します。\n置き換え：今の記録（${learnedCount}語）を消して、ファイルの内容にします。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Row {
                    TextButton(onClick = { vm.confirmImport(replace = true) }) {
                        Text("置き換え", color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(onClick = { vm.confirmImport(replace = false) }) { Text("統合") }
                }
            },
            dismissButton = { TextButton(onClick = { vm.cancelImport() }) { Text("キャンセル") } },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}
