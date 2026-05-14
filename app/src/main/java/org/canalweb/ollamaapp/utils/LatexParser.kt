package org.canalweb.ollamaapp.utils

sealed class ContentSegment {
    data class Text(val content: String) : ContentSegment()
    data class DisplayMath(val latex: String) : ContentSegment()
}

object LatexParser {
    fun parse(content: String): List<ContentSegment> {
        if (!content.contains('$') && !content.contains("\\[")) {
            return listOf(ContentSegment.Text(content))
        }

        val segments = mutableListOf<ContentSegment>()
        val sb = StringBuilder()
        var i = 0

        while (i < content.length) {
            // Display math: \[ ... \]
            if (i + 1 < content.length && content[i] == '\\' && content[i + 1] == '[') {
                val end = content.indexOf("\\]", i + 2)
                if (end != -1) {
                    flushText(sb, segments)
                    val latex = content.substring(i + 2, end).trim()
                    if (latex.isNotEmpty()) {
                        segments.add(ContentSegment.DisplayMath(latex))
                    }
                    i = end + 2
                    continue
                }
            }

            // Display math: $$
            if (i + 1 < content.length && content[i] == '$' && content[i + 1] == '$') {
                val end = content.indexOf("$$", i + 2)
                if (end != -1) {
                    flushText(sb, segments)
                    val latex = content.substring(i + 2, end).trim()
                    if (latex.isNotEmpty()) {
                        segments.add(ContentSegment.DisplayMath(latex))
                    }
                    i = end + 2
                    continue
                }
            }

            sb.append(content[i])
            i++
        }

        flushText(sb, segments)
        return segments
    }

    private fun flushText(sb: StringBuilder, segments: MutableList<ContentSegment>) {
        if (sb.isNotEmpty()) {
            segments.add(ContentSegment.Text(sb.toString()))
            sb.clear()
        }
    }
}
