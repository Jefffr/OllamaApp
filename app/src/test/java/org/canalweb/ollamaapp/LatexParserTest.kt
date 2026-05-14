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
    fun inlineMathDollar() {
        val input = "Area is \$x^2\$ today"
        val segments = LatexParser.parse(input)
        assertEquals(3, segments.size)
        assertEquals("Area is ", (segments[0] as ContentSegment.Text).content)
        assertEquals("x^2", (segments[1] as ContentSegment.InlineMath).latex)
        assertEquals(" today", (segments[2] as ContentSegment.Text).content)
    }

    @Test
    fun inlineMathBracket() {
        val input = "Area is \\(x^2\\) today"
        val segments = LatexParser.parse(input)
        assertEquals(3, segments.size)
        assertEquals("Area is ", (segments[0] as ContentSegment.Text).content)
        assertEquals("x^2", (segments[1] as ContentSegment.InlineMath).latex)
        assertEquals(" today", (segments[2] as ContentSegment.Text).content)
    }

    @Test
    fun mixedDelimiters() {
        val input = "Inline \\(a\\) and display \\[b\\] and \$c\$ and \$\$d\$\$"
        val segments = LatexParser.parse(input)
        assertEquals(8, segments.size)
        assertEquals("Inline ", (segments[0] as ContentSegment.Text).content)
        assertEquals("a", (segments[1] as ContentSegment.InlineMath).latex)
        assertEquals(" and display ", (segments[2] as ContentSegment.Text).content)
        assertEquals("b", (segments[3] as ContentSegment.DisplayMath).latex)
        assertEquals(" and ", (segments[4] as ContentSegment.Text).content)
        assertEquals("c", (segments[5] as ContentSegment.InlineMath).latex)
        assertEquals(" and ", (segments[6] as ContentSegment.Text).content)
        assertEquals("d", (segments[7] as ContentSegment.DisplayMath).latex)
    }

    @Test
    fun unclosedDollar() {
        val input = "Price is \$5 only"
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
    fun emptyInlineMathSkipped() {
        val segments = LatexParser.parse("Before \\(\\) after")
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
    fun latexTagDisplayMath() {
        val input = "Formula: <latex>x^2 + y^2</latex> done"
        val segments = LatexParser.parse(input)
        assertEquals(3, segments.size)
        assertEquals("Formula: ", (segments[0] as ContentSegment.Text).content)
        assertEquals("x^2 + y^2", (segments[1] as ContentSegment.DisplayMath).latex)
        assertEquals(" done", (segments[2] as ContentSegment.Text).content)
    }

    @Test
    fun latexTagUnclosed() {
        val input = "Start <latex>never ends"
        val segments = LatexParser.parse(input)
        assertEquals(1, segments.size)
        assertEquals(input, (segments[0] as ContentSegment.Text).content)
    }

    @Test
    fun latexTagEmpty() {
        val segments = LatexParser.parse("Before <latex></latex> after")
        assertEquals(2, segments.size)
        assertEquals("Before ", (segments[0] as ContentSegment.Text).content)
        assertEquals(" after", (segments[1] as ContentSegment.Text).content)
    }

    @Test
    fun inlineMathInsideTableRow() {
        val input = "| Prix | Qté |\n|---|---|\n| \$x^2\$ | \$y^2\$ |"
        val segments = LatexParser.parse(input)
        // Table row should remain intact, not split by inline $ delimiters
        assertEquals(1, segments.size)
        assertEquals(input, (segments[0] as ContentSegment.Text).content)
    }

    @Test
    fun inlineMathOutsideTableStillParsed() {
        val input = "Texte normal \$x^2\$ ok"
        val segments = LatexParser.parse(input)
        assertEquals(3, segments.size)
        assertEquals("Texte normal ", (segments[0] as ContentSegment.Text).content)
        assertEquals("x^2", (segments[1] as ContentSegment.InlineMath).latex)
        assertEquals(" ok", (segments[2] as ContentSegment.Text).content)
    }

    @Test
    fun displayMathInsideTableRowPreserved() {
        // All math delimiters inside table rows should be left as text
        val input = "| Col1 |\n|---|---|\n| \$\$x^2\$\$ |"
        val segments = LatexParser.parse(input)
        assertEquals(1, segments.size)
        assertEquals(input, (segments[0] as ContentSegment.Text).content)
    }

    @Test
    fun latexTagInsideTableRowPreserved() {
        val input = "| A | B |\n|---|---|\n| <latex>x^2</latex> | test |"
        val segments = LatexParser.parse(input)
        assertEquals(1, segments.size)
        assertEquals(input, (segments[0] as ContentSegment.Text).content)
    }
}
