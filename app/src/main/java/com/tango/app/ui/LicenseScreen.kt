package com.tango.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** The "出典とライセンス" section of data/README.md (bundled as assets/data_README.md). */
private fun readSourcesSection(readme: String): List<String> {
    val lines = readme.lines()
    val start = lines.indexOfFirst { it.trim() == "## 出典とライセンス" }
    if (start < 0) return lines
    val rest = lines.drop(start + 1)
    val end = rest.indexOfFirst { it.startsWith("## ") }.let { if (it < 0) rest.size else it }
    return rest.take(end).dropWhile { it.isBlank() }.dropLastWhile { it.isBlank() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LicenseScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val lines = remember {
        val text = context.assets.open("data_README.md").bufferedReader(Charsets.UTF_8).use { it.readText() }
        readSourcesSection(text)
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ライセンス・出典") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "戻る")
                    }
                },
            )
        },
    ) { padding ->
        SelectionContainer {
            Column(
                Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Heading("単語データ")
                Text(
                    "このアプリに同梱している単語データ（頻度順英単語データセット 上位20,000語）は、" +
                        "クリエイティブ・コモンズ 表示-継承 4.0 国際（CC BY-SA 4.0）で提供されます。" +
                        "アプリ用に一部の列（cefr, pos_cefrj）を削除しています。",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "https://creativecommons.org/licenses/by-sa/4.0/deed.ja",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp),
                )

                Heading("出典とライセンス")
                for (line in lines) {
                    if (line.isBlank()) {
                        Text("", style = MaterialTheme.typography.bodySmall)
                    } else if (line.trimStart().startsWith("- ")) {
                        Row(Modifier.padding(vertical = 2.dp)) {
                            Text("・", style = MaterialTheme.typography.bodyMedium)
                            Text(line.trimStart().removePrefix("- "), style = MaterialTheme.typography.bodyMedium)
                        }
                    } else {
                        Text(line, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                Heading("ソフトウェア")
                Text(
                    "AndroidX / Jetpack Compose / Kotlin（Apache License 2.0）",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "発音には端末の音声読み上げ（TextToSpeech）を使用しています。",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun Heading(text: String) {
    HorizontalDivider(Modifier.padding(top = 16.dp, bottom = 8.dp))
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    Row(Modifier.width(1.dp).padding(bottom = 4.dp)) {}
}
