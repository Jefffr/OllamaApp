package org.canalweb.ollamaapp.utils

import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.parser.Parser
import org.commonmark.renderer.html.HtmlRenderer as CmHtmlRenderer

object HtmlRenderer {

    fun containsLatex(content: String): Boolean {
        return content.contains('$') ||
               content.contains("\\(") ||
               content.contains("\\[") ||
               content.contains("<latex>")
    }

    private val parser = Parser.builder()
        .extensions(listOf(TablesExtension.create()))
        .build()

    private val htmlRenderer = CmHtmlRenderer.builder()
        .extensions(listOf(TablesExtension.create()))
        .escapeHtml(false)
        .build()

    fun markdownToHtml(content: String): String {
        // Normalize LaTeX delimiters to KaTeX-compatible $/$$ BEFORE commonmark parsing.
        val normalized = content
            .replace("\\[", "\$\$")
            .replace("\\]", "\$\$")
            .replace("\\(", "\$")
            .replace("\\" + ")", "\$")
            .replace("<latex>", "\$")
            .replace("</latex>", "\$")

        // Extract math blocks before markdown parsing. CommonMark's backslash escape
        // handling strips backslashes that are crucial inside LaTeX (e.g. \\\\ row
        // separator in pmatrix becomes \\, \!\!\! becomes !!!, etc.).
        val mathBlocks = mutableListOf<String>()
        val sb = StringBuilder()
        var i = 0
        while (i < normalized.length) {
            val ch = normalized[i]
            if (ch == '$' && i + 1 < normalized.length && normalized[i + 1] == '$') {
                val end = normalized.indexOf("\$\$", i + 2)
                if (end >= 0) {
                    mathBlocks.add(normalized.substring(i, end + 2))
                    sb.append("KaTeXBlockMarker").append(mathBlocks.size - 1).append("EndMarker")
                    i = end + 2
                    continue
                }
            } else if (ch == '$') {
                val end = normalized.indexOf('$', i + 1)
                if (end >= 0 && !normalized.substring(i + 1, end).contains('\n')) {
                    mathBlocks.add(normalized.substring(i, end + 1))
                    sb.append("KaTeXBlockMarker").append(mathBlocks.size - 1).append("EndMarker")
                    i = end + 1
                    continue
                }
            }
            sb.append(ch)
            i++
        }

        var html = htmlRenderer.render(parser.parse(sb.toString()))
        for ((idx, math) in mathBlocks.withIndex()) {
            html = html.replace("KaTeXBlockMarker${idx}EndMarker", math)
        }
        return html
    }

    fun escapeForJs(s: String): String {
        return s
            .replace("\\", "\\\\")
            .replace("'", "\\'")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
    }
}
