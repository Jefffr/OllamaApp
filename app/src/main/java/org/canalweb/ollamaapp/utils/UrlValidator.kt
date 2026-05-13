package org.canalweb.ollamaapp.utils

object UrlValidator {

    private val blockedIpPatterns = listOf(
        Regex("""://10\.\d+\.\d+\.\d+"""),
        Regex("""://172\.(1[6-9]|2\d|3[01])\.\d+\.\d+"""),
        Regex("""://192\.168\.\d+\.\d+"""),
        Regex("""://127\.\d+\.\d+\.\d+"""),
        Regex("""://169\.254\.\d+\.\d+"""),
        Regex("""://0\.0\.0\.0"""),
        Regex("""://\[::1]"""),
        Regex("""://fe80:"""),
        Regex("""://fc00:"""),
        Regex("""://fd00:"""),
    )

    fun isUrlSafe(url: String): Boolean {
        val lower = url.lowercase().trim()
        if (lower.isEmpty()) return false
        if (!lower.startsWith("https://") && !lower.startsWith("http://")) return false
        if (lower.contains("localhost")) return false
        for (pattern in blockedIpPatterns) {
            if (pattern.containsMatchIn(lower)) return false
        }
        return true
    }
}
