package com.flekx.app

import com.flekx.app.domain.markdown.MarkdownBlock
import com.flekx.app.domain.markdown.MarkdownParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownParserTest {
    @Test
    fun `parses headings, bullets, numbered lists, tables, code blocks, dividers, and paragraphs`() {
        val md = """
            ## Weekly Check-In
            Summary of your **4-Day Split** week.

            - Protein avg: `186g`
            - Workouts: **4 / 4**

            1. Bump T-Bar Row to 85 lb
            2. Keep Machine Incline at 90 lb

            | Day | Split | Status |
            | --- | --- | --- |
            | Mon | Pull | Met |
            | Tue | Push | Met |

            ---

            ```
            target = 2400 kcal
            ```
        """.trimIndent()

        val blocks = MarkdownParser.parseMarkdownBlocks(md)

        assertTrue(blocks[0] is MarkdownBlock.Heading)
        assertEquals(2, (blocks[0] as MarkdownBlock.Heading).level)
        assertEquals("Weekly Check-In", (blocks[0] as MarkdownBlock.Heading).text)

        assertTrue(blocks[1] is MarkdownBlock.Paragraph)
        assertEquals("Summary of your **4-Day Split** week.", (blocks[1] as MarkdownBlock.Paragraph).text)

        assertEquals(MarkdownBlock.BulletItem("•", "Protein avg: `186g`"), blocks[2])
        assertEquals(MarkdownBlock.BulletItem("•", "Workouts: **4 / 4**"), blocks[3])
        assertEquals(MarkdownBlock.BulletItem("1.", "Bump T-Bar Row to 85 lb"), blocks[4])
        assertEquals(MarkdownBlock.BulletItem("2.", "Keep Machine Incline at 90 lb"), blocks[5])

        val table = blocks[6] as MarkdownBlock.Table
        assertEquals(listOf("Day", "Split", "Status"), table.headers)
        assertEquals(2, table.rows.size)
        assertEquals(listOf("Mon", "Pull", "Met"), table.rows[0])

        assertTrue(blocks[7] is MarkdownBlock.Divider)
        assertEquals(MarkdownBlock.CodeBlock("target = 2400 kcal"), blocks[8])
    }
}
