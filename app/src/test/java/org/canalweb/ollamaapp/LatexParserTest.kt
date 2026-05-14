package org.canalweb.ollamaapp

import org.canalweb.ollamaapp.utils.ContentSegment
import org.canalweb.ollamaapp.utils.LatexParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LatexParserTest {

    @Test
    fun noMath() {
        val segments = LatexParser.parse("Hello world")
        assertEquals(1, segments.size)
        assertTrue(segments[0] is ContentSegment.Text)
        assertEquals("Hello world", (segments[0] as ContentSegment.Text).content)
    }

    @Test
    fun displayMathDollar() {
        val input = "Formula: \$\$x^2\$\$ done"
        val segments = LatexParser.parse(input)
        assertEquals(3, segments.size)
        assertEquals("Formula: ", (segments[0] as ContentSegment.Text).content)
        assertEquals("x^2", (segments[1] as ContentSegment.DisplayMath).latex)
        assertEquals(" done", (segments[2] as ContentSegment.Text).content)
    }

    @Test
    fun displayMathBracket() {
        val input = "Formula: \\[x^2\\] done"
        val segments = LatexParser.parse(input)
        assertEquals(3, segments.size)
        assertEquals("Formula: ", (segments[0] as ContentSegment.Text).content)
        assertEquals("x^2", (segments[1] as ContentSegment.DisplayMath).latex)
        assertEquals(" done", (segments[2] as ContentSegment.Text).content)
    }

    @Test
    fun inlineAndTagsIgnoredByParser() {
        // $...$, \(...\), and <latex>...</latex> are handled by MarkdownAnnotator
        val input = "Inline \$x^2\$ and \\(y^2\\) and <latex>z^2</latex>"
        val segments = LatexParser.parse(input)
        assertEquals(1, segments.size)
        assertEquals(input, (segments[0] as ContentSegment.Text).content)
    }

    @Test
    fun unclosedDisplayBracket() {
        val input = "Start \\[never ends"
        val segments = LatexParser.parse(input)
        assertEquals(1, segments.size)
        assertEquals(input, (segments[0] as ContentSegment.Text).content)
    }

    @Test
    fun emptyDisplayMathSkipped() {
        val segments = LatexParser.parse("Before \\[\\] after")
        assertEquals(2, segments.size)
        assertEquals("Before ", (segments[0] as ContentSegment.Text).content)
        assertEquals(" after", (segments[1] as ContentSegment.Text).content)
    }

    @Test
    fun quadraticFormula() {
        val input = "The formula is \\[x = \\frac{-b \\pm \\sqrt{b^2 - 4ac}}{2a}\\] ok"
        val segments = LatexParser.parse(input)
        assertEquals(3, segments.size)
        assertEquals("The formula is ", (segments[0] as ContentSegment.Text).content)
        assertEquals("x = \\frac{-b \\pm \\sqrt{b^2 - 4ac}}{2a}", (segments[1] as ContentSegment.DisplayMath).latex)
        assertEquals(" ok", (segments[2] as ContentSegment.Text).content)
    }

    @Test
    fun multilineDisplayMath() {
        val input = "Hey:\n\\[\nx = 1\n\\]\nDone"
        val segments = LatexParser.parse(input)
        assertEquals(3, segments.size)
        assertEquals("Hey:\n", (segments[0] as ContentSegment.Text).content)
        assertEquals("x = 1", (segments[1] as ContentSegment.DisplayMath).latex)
        assertEquals("\nDone", (segments[2] as ContentSegment.Text).content)
    }

    @Test
    fun backslashesInText() {
        val input = "Path is C:\\test\\file.txt"
        val segments = LatexParser.parse(input)
        assertEquals(1, segments.size)
        assertEquals(input, (segments[0] as ContentSegment.Text).content)
    }

    @Test
    fun tableRowWithMathKeptIntact() {
        val input = "| A | B |\n|---|---|\n| \$x^2\$ | <latex>y^2</latex> |"
        val segments = LatexParser.parse(input)
        assertEquals(1, segments.size)
        assertEquals(input, (segments[0] as ContentSegment.Text).content)
    }
}
