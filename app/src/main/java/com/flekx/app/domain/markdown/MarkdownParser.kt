package com.flekx.app.domain.markdown

sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class BulletItem(val prefix: String, val text: String) : MarkdownBlock
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MarkdownBlock
    data class CodeBlock(val code: String) : MarkdownBlock
    data object Divider : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
}

object MarkdownParser {
    private val headingRegex = Regex("^(#{1,4})\\s+(.+)$")
    private val unorderedBulletRegex = Regex("^\\s*[-*•]\\s+(.+)$")
    private val orderedBulletRegex = Regex("^\\s*(\\d+[.)])\\s+(.+)$")
    private val dividerRegex = Regex("^\\s*([-*_])\\1{2,}\\s*$")
    private val tableSeparatorCellRegex = Regex("^:?-{2,}:?$")

    fun parseMarkdownBlocks(raw: String): List<MarkdownBlock> {
        if (raw.isBlank()) return emptyList()
        val lines = raw.replace("\r\n", "\n").lines()
        val blocks = mutableListOf<MarkdownBlock>()
        var i = 0

        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()

            if (trimmed.isEmpty()) {
                i++
                continue
            }

            // Fenced code block
            if (trimmed.startsWith("```")) {
                val codeLines = mutableListOf<String>()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    codeLines.add(lines[i])
                    i++
                }
                if (i < lines.size) i++ // consume closing ```
                blocks.add(MarkdownBlock.CodeBlock(codeLines.joinToString("\n")))
                continue
            }

            // Horizontal divider
            if (dividerRegex.matches(trimmed)) {
                blocks.add(MarkdownBlock.Divider)
                i++
                continue
            }

            // Heading (# .. ####)
            val headingMatch = headingRegex.matchEntire(trimmed)
            if (headingMatch != null) {
                blocks.add(
                    MarkdownBlock.Heading(
                        level = headingMatch.groupValues[1].length,
                        text = headingMatch.groupValues[2].trim(),
                    ),
                )
                i++
                continue
            }

            // Pipe table (header line + separator line)
            if (trimmed.contains('|') && i + 1 < lines.size && isTableSeparatorLine(lines[i + 1])) {
                val headers = parseTableRow(trimmed)
                i += 2
                val rows = mutableListOf<List<String>>()
                while (i < lines.size && lines[i].trim().contains('|') && lines[i].trim().isNotEmpty()) {
                    rows.add(parseTableRow(lines[i].trim()))
                    i++
                }
                blocks.add(MarkdownBlock.Table(headers = headers, rows = rows))
                continue
            }

            // Unordered bullet
            val bulletMatch = unorderedBulletRegex.matchEntire(line)
            if (bulletMatch != null) {
                blocks.add(MarkdownBlock.BulletItem(prefix = "•", text = bulletMatch.groupValues[1].trim()))
                i++
                continue
            }

            // Ordered list item
            val orderedMatch = orderedBulletRegex.matchEntire(line)
            if (orderedMatch != null) {
                blocks.add(
                    MarkdownBlock.BulletItem(
                        prefix = orderedMatch.groupValues[1],
                        text = orderedMatch.groupValues[2].trim(),
                    ),
                )
                i++
                continue
            }

            // Paragraph: gather consecutive plain lines until blank line or structural block
            val paraLines = mutableListOf(trimmed)
            i++
            while (i < lines.size) {
                val next = lines[i]
                val nextTrimmed = next.trim()
                if (nextTrimmed.isEmpty() ||
                    nextTrimmed.startsWith("```") ||
                    dividerRegex.matches(nextTrimmed) ||
                    headingRegex.matches(nextTrimmed) ||
                    unorderedBulletRegex.matches(next) ||
                    orderedBulletRegex.matches(next) ||
                    (nextTrimmed.contains('|') && i + 1 < lines.size && isTableSeparatorLine(lines[i + 1]))
                ) {
                    break
                }
                paraLines.add(nextTrimmed)
                i++
            }
            blocks.add(MarkdownBlock.Paragraph(paraLines.joinToString(" ")))
        }

        return blocks
    }

    private fun isTableSeparatorLine(line: String): Boolean {
        val trimmed = line.trim()
        if (!trimmed.contains('|') || !trimmed.contains('-')) return false
        val cells = parseTableRow(trimmed)
        return cells.isNotEmpty() && cells.all { tableSeparatorCellRegex.matches(it) }
    }

    private fun parseTableRow(line: String): List<String> {
        val stripped = line.trim().removePrefix("|").removeSuffix("|")
        return stripped.split('|').map { it.trim() }
    }
}
