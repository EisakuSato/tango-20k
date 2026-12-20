package com.tango.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em

/**
 * Turns EJDict-style glosses into display text.
 *
 * Source format: senses separated by " / ", each like
 * "《形》《名詞の前にのみ用いて》【ráit】『右の』,右側の". 『…』 marks the key meaning,
 * 《…》 holds part of speech and usage notes, 【…】 the pronunciation, and
 * ejdict_derived rows start with "〔expectの変化形〕".
 */
object Gloss {
    private val pronRegex = Regex("【([^】]*)】")
    private val tagRegex = Regex("《([^《》]*)》")
    private val derivedRegex = Regex("^〔[^〕]*〕")
    private val asciiParen = Regex("\\([A-Za-z0-9 ,.;:'’\\-~]*\\)")
    private val numberParen = Regex("\\(\\d+\\)")
    private val spaces = Regex("\\s{2,}")

    private val posNames = mapOf(
        "名" to "名", "C" to "名", "U" to "名", "C,U" to "名", "U,C" to "名",
        "形" to "形", "副" to "副",
        "動" to "動", "他" to "動", "自" to "動",
        "前" to "前", "接" to "接", "代" to "代", "冠" to "冠", "間" to "間",
        "助動" to "助動",
    )

    /** Removes 《…》 notes, innermost first, since notes can contain notes. */
    private fun stripTags(s: String): String {
        var cur = s
        while (true) {
            val next = cur.replace(tagRegex, "")
            if (next == cur) return cur
            cur = next
        }
    }

    /** US pronunciation from the first 【…】, e.g. "kəmpáilər | 英kəmpáilə" -> "kəmpáilər". */
    fun pronunciation(ja: String): String {
        val raw = pronRegex.find(ja)?.groupValues?.get(1) ?: return ""
        return raw.substringBefore(" | ").substringBefore("|").trim()
    }

    data class Part(val pos: String?, val text: String)
    data class Short(val prefix: String, val parts: List<Part>)

    /** The first few meanings, with notes stripped, grouped by part of speech. */
    fun short(ja: String, maxSenses: Int = 3): Short {
        val prefix = derivedRegex.find(ja)?.value.orEmpty()
        val body = ja.removePrefix(prefix)
        val parts = ArrayList<Part>()
        val seen = HashSet<String>()
        for (sense in body.split(" / ")) {
            val firstTag = tagRegex.find(sense)?.groupValues?.get(1)
            val pos = firstTag?.let { posNames[it] }
            val text = sense
                .replace(pronRegex, "")
                .let(::stripTags)
                .replace(asciiParen, "")
                .replace(numberParen, "")
                .replace(spaces, " ")
                .trim()
                .trim(',', ';', '，', '；', ' ')
            if (text.isEmpty() || text == "…" || !seen.add(text)) continue
            parts += Part(pos, text)
            if (parts.size >= maxSenses) break
        }
        if (parts.isEmpty()) {
            val fallback = body.replace(pronRegex, "").let(::stripTags).trim()
            if (fallback.isNotEmpty()) parts += Part(null, fallback)
        }
        return Short(prefix, parts)
    }

    /** Every sense on its own line, pronunciation removed (it is shown by the word). */
    fun fullLines(ja: String): List<String> =
        ja.split(" / ").map { it.replace(pronRegex, "").replace(spaces, " ").trim() }
            .filter { it.isNotEmpty() }

    fun shortAnnotated(ja: String, posColor: Color, maxChars: Int = 80): AnnotatedString {
        val s = short(ja)
        return buildAnnotatedString {
            if (s.prefix.isNotEmpty()) {
                withStyle(SpanStyle(color = posColor, fontSize = 0.85.em)) { append(s.prefix) }
            }
            var lastPos: String? = "\u0000"
            var used = 0
            for ((i, part) in s.parts.withIndex()) {
                if (used >= maxChars) {
                    append("…")
                    break
                }
                if (part.pos != lastPos) {
                    if (i > 0) append("  ")
                    if (part.pos != null) {
                        withStyle(SpanStyle(color = posColor, fontSize = 0.8.em, fontWeight = FontWeight.Bold)) {
                            append("［${part.pos}］")
                        }
                    }
                    lastPos = part.pos
                } else {
                    append("；")
                }
                val room = maxChars - used
                val text = if (part.text.length > room) part.text.take(room) + "…" else part.text
                appendEmphasis(text)
                used += text.length
            }
        }
    }

    fun fullAnnotated(ja: String): AnnotatedString = buildAnnotatedString {
        fullLines(ja).forEachIndexed { i, line ->
            if (i > 0) append("\n")
            appendEmphasis(line)
        }
    }

    /** Appends text, drawing 『…』 parts in bold without the brackets. */
    fun AnnotatedString.Builder.appendEmphasis(text: String) {
        var bold = false
        val sb = StringBuilder()
        fun flush() {
            if (sb.isEmpty()) return
            if (bold) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(sb.toString()) }
            else append(sb.toString())
            sb.clear()
        }
        for (ch in text) {
            when (ch) {
                '『' -> { flush(); bold = true }
                '』' -> { flush(); bold = false }
                else -> sb.append(ch)
            }
        }
        flush()
    }
}
