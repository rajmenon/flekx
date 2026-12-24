package com.flekx.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flekx.app.domain.markdown.MarkdownBlock
import com.flekx.app.domain.markdown.MarkdownParser
import com.flekx.app.ui.theme.NeonCyan
import com.flekx.app.ui.theme.NeonLime
import com.flekx.app.ui.theme.OledBlack
import com.flekx.app.ui.theme.OutlineSubtle
import com.flekx.app.ui.theme.Surface1
import com.flekx.app.ui.theme.Surface3
import com.flekx.app.ui.theme.TextPrimary
import com.flekx.app.ui.theme.TextSecondary
import com.flekx.app.ui.theme.tabular

@Composable
fun FlekxMarkdown(
    markdown: String,
    modifier: Modifier = Modifier,
    baseColor: androidx.compose.ui.graphics.Color = TextPrimary,
) {
    val blocks = remember(markdown) { MarkdownParser.parseMarkdownBlocks(markdown) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        2 -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        else -> MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                    }
                    val color = if (block.level <= 2) NeonCyan else TextPrimary
                    Text(
                        text = parseInlineMarkdown(block.text),
                        style = style,
                        color = color,
                    )
                }

                is MarkdownBlock.BulletItem -> {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = block.prefix,
                            style = MaterialTheme.typography.bodyMedium,
                            color = NeonLime,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(if (block.prefix == "•") 14.dp else 22.dp),
                        )
                        Text(
                            text = parseInlineMarkdown(block.text),
                            style = MaterialTheme.typography.bodyMedium,
                            color = baseColor,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                is MarkdownBlock.Table -> {
                    MarkdownTable(headers = block.headers, rows = block.rows)
                }

                is MarkdownBlock.CodeBlock -> {
                    Surface(
                        color = OledBlack,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, OutlineSubtle),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = block.code,
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                            color = NeonLime,
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(10.dp),
                        )
                    }
                }

                MarkdownBlock.Divider -> {
                    HorizontalDivider(color = OutlineSubtle, thickness = 1.dp)
                }

                is MarkdownBlock.Paragraph -> {
                    Text(
                        text = parseInlineMarkdown(block.text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = baseColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun MarkdownTable(
    headers: List<String>,
    rows: List<List<String>>,
) {
    val colCount = maxOf(headers.size, rows.maxOfOrNull { it.size } ?: 0).coerceAtLeast(1)
    Surface(
        color = Surface1,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, OutlineSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
            // Header row
            Row(
                modifier = Modifier
                    .background(Surface3)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                for (c in 0 until colCount) {
                    Text(
                        text = parseInlineMarkdown(headers.getOrElse(c) { "" }),
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = NeonCyan,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.widthIn(min = 72.dp, max = 180.dp),
                    )
                }
            }
            // Data rows
            rows.forEachIndexed { idx, row ->
                if (idx > 0) {
                    HorizontalDivider(color = OutlineSubtle.copy(alpha = 0.6f), thickness = 1.dp)
                }
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    for (c in 0 until colCount) {
                        Text(
                            text = parseInlineMarkdown(row.getOrElse(c) { "" }),
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = TextSecondary,
                            modifier = Modifier.widthIn(min = 72.dp, max = 180.dp),
                        )
                    }
                }
            }
        }
    }
}

fun parseInlineMarkdown(text: String): AnnotatedString = buildAnnotatedString {
    var i = 0
    val len = text.length
    while (i < len) {
        when {
            // **bold** or __bold__
            (text.startsWith("**", i) || text.startsWith("__", i)) -> {
                val marker = text.substring(i, i + 2)
                val end = text.indexOf(marker, i + 2)
                if (end != -1) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold, color = TextPrimary))
                    append(text.substring(i + 2, end))
                    pop()
                    i = end + 2
                } else {
                    append(text[i])
                    i++
                }
            }
            // `inline code`
            text[i] == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end != -1) {
                    pushStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            color = NeonLime,
                            background = Surface3,
                        ),
                    )
                    append(text.substring(i + 1, end))
                    pop()
                    i = end + 1
                } else {
                    append(text[i])
                    i++
                }
            }
            // *italic*
            text[i] == '*' -> {
                val end = text.indexOf('*', i + 1)
                if (end != -1 && end > i + 1) {
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    append(text.substring(i + 1, end))
                    pop()
                    i = end + 1
                } else {
                    append(text[i])
                    i++
                }
            }
            else -> {
                append(text[i])
                i++
            }
        }
    }
}
