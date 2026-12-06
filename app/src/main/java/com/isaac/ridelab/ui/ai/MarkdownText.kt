package com.isaac.ridelab.ui.ai

import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

/**
 * Lightweight zero-dependency Markdown renderer for AI coaching reports:
 * supports headings (#/##/###), bold (**text**), inline code (`code`), bullet/numbered lists, and dividers.
 */
@Composable
internal fun MarkdownReportText(text: String, modifier: Modifier = Modifier) {
    val lines = remember(text) { text.replace("\r\n", "\n").split("\n") }
    val codeBg = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val accent = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        lines.forEach { rawLine ->
            val trimmed = rawLine.trim()
            when {
                trimmed.isEmpty() -> Spacer(Modifier.height(2.dp))
                trimmed == "---" || trimmed == "***" -> {
                    HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                }
                trimmed.startsWith("### ") -> {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        parseInlineMarkdown(trimmed.removePrefix("### "), codeBg),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                }
                trimmed.startsWith("## ") -> {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        parseInlineMarkdown(trimmed.removePrefix("## "), codeBg),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                trimmed.startsWith("# ") -> {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        parseInlineMarkdown(trimmed.removePrefix("# "), codeBg),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ") -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("•", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = accent)
                        Text(
                            parseInlineMarkdown(trimmed.drop(2), codeBg),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                trimmed.matches(Regex("^\\d+\\.\\s+.*")) -> {
                    val dot = trimmed.indexOf('.')
                    val prefix = trimmed.substring(0, dot + 1)
                    val body = trimmed.substring(dot + 1).trimStart()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(prefix, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = accent)
                        Text(
                            parseInlineMarkdown(body, codeBg),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                trimmed.startsWith("> ") -> {
                    Text(
                        parseInlineMarkdown(trimmed.removePrefix("> "), codeBg),
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = muted,
                        modifier = Modifier.padding(start = 10.dp)
                    )
                }
                else -> {
                    Text(
                        parseInlineMarkdown(trimmed, codeBg),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

private fun parseInlineMarkdown(input: String, codeBg: Color): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < input.length) {
        when {
            input.startsWith("**", i) -> {
                val end = input.indexOf("**", i + 2)
                if (end > i + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(input.substring(i + 2, end))
                    }
                    i = end + 2
                } else {
                    append("**"); i += 2
                }
            }
            input[i] == '`' -> {
                val end = input.indexOf('`', i + 1)
                if (end > i + 1) {
                    withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg)) {
                        append(" ${input.substring(i + 1, end)} ")
                    }
                    i = end + 1
                } else {
                    append('`'); i++
                }
            }
            else -> {
                append(input[i]); i++
            }
        }
    }
}
