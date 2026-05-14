package org.canalweb.ollamaapp.utils

sealed class ContentSegment {
    data class Text(val content: String) : ContentSegment()
    data class InlineMath(val latex: String) : ContentSegment()
    data class DisplayMath(val latex: String) : ContentSegment()
}

object LatexParser {
    private const val LATEX_OPEN = "<latex>"
    private const val LATEX_CLOSE = "</latex>"

    fun parse(content: String): List<ContentSegment> {
        if (!content.contains('$') && !content.contains("\\[") && !content.contains("\\(")
            && !content.contains(LATEX_OPEN)) {
            return listOf(ContentSegment.Text(content))
        }

        val segments = mutableListOf<ContentSegment>()
        val sb = StringBuilder()
        var i = 0

        while (i < content.length) {
            // Display math: <latex>...</latex> — skip if inside a table row
            if (i + LATEX_OPEN.length <= content.length
                && content.substring(i, i + LATEX_OPEN.length) == LATEX_OPEN) {
                val end = content.indexOf(LATEX_CLOSE, i + LATEX_OPEN.length)
                if (end != -1 && !isInsideTableRow(content, i)) {
                    flushText(sb, segments)
                    val latex = content.substring(i + LATEX_OPEN.length, end).trim()
                    if (latex.isNotEmpty()) {
                        segments.add(ContentSegment.DisplayMath(latex))
                    }
                    i = end + LATEX_CLOSE.length
                    continue
                }
            }

            // Display math: \[ ... \] — skip if inside a table row
            if (i + 1 < content.length && content[i] == '\\' && content[i + 1] == '[') {
                val end = content.indexOf("\\]", i + 2)
                if (end != -1 && !isInsideTableRow(content, i)) {
                    flushText(sb, segments)
                    val latex = content.substring(i + 2, end).trim()
                    if (latex.isNotEmpty()) {
                        segments.add(ContentSegment.DisplayMath(latex))
                    }
                    i = end + 2
                    continue
                }
            }

            // Inline math: \( ... \) — skip if inside a Markdown table row
            if (i + 1 < content.length && content[i] == '\\' && content[i + 1] == '(') {
                val end = content.indexOf("\\)", i + 2)
                if (end != -1 && !isInsideTableRow(content, i)) {
                    flushText(sb, segments)
                    val latex = content.substring(i + 2, end).trim()
                    if (latex.isNotEmpty()) {
                        segments.add(ContentSegment.InlineMath(latex))
                    }
                    i = end + 2
                    continue
                }
            }

            // Display math: $$ — skip if inside a table row
            if (i + 1 < content.length && content[i] == '$' && content[i + 1] == '$') {
                val end = content.indexOf("$$", i + 2)
                if (end != -1 && !isInsideTableRow(content, i)) {
                    flushText(sb, segments)
                    val latex = content.substring(i + 2, end).trim()
                    if (latex.isNotEmpty()) {
                        segments.add(ContentSegment.DisplayMath(latex))
                    }
                    i = end + 2
                    continue
                }
            }

            // Inline math: $ (single, not followed by another $) — skip if inside a table row
            if (content[i] == '$' && (i + 1 >= content.length || content[i + 1] != '$')) {
                val end = content.indexOf('$', i + 1)
                if (end != -1 && (end + 1 >= content.length || content[end + 1] != '$')
                    && !isInsideTableRow(content, i)) {
                    flushText(sb, segments)
                    val latex = content.substring(i + 1, end).trim()
                    if (latex.isNotEmpty()) {
                        segments.add(ContentSegment.InlineMath(latex))
                    }
                    i = end + 1
                    continue
                }
            }

            sb.append(content[i])
            i++
        }

        flushText(sb, segments)
        return segments
    }

    private fun isInsideTableRow(content: String, position: Int): Boolean {
        val lineStart = content.lastIndexOf('\n', position) + 1
        val lineEnd = content.indexOf('\n', position).let { if (it == -1) content.length else it }
        val line = content.substring(lineStart, lineEnd).trim()
        // A table row starts and ends with | and contains at least one cell separator
        return line.startsWith("|") && line.endsWith("|") && line.indexOf('|', 1) != -1
    }

    private fun flushText(sb: StringBuilder, segments: MutableList<ContentSegment>) {
        if (sb.isNotEmpty()) {
            segments.add(ContentSegment.Text(sb.toString()))
            sb.clear()
        }
    }
}
