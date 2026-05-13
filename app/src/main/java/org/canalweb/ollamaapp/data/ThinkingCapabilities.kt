package org.canalweb.ollamaapp.data

/**
 * Capacités de thinking par modèle.
 *
 * Chaque entrée associe un préfixe de modèle aux valeurs reasoning_effort supportées.
 * La recherche se fait par startsWith, avec les clés les plus longues testées en premier.
 *
 * Valeurs possibles :
 *   "none"   → thinking désactivé
 *   "low"    → effort faible
 *   "medium" → effort moyen
 *   "high"   → effort élevé
 *   "max"    → effort maximal (DeepSeek V4 uniquement, non documenté par Ollama)
 *
 * Si un modèle n'est pas dans la map, DEFAULT_LEVELS est utilisé.
 */

object ThinkingCapabilities {

    /**
     * Map préfixe → niveaux supportés. Les préfixes plus longs sont prioritaires.
     */
    private val LEVELS: Map<String, List<String>> = linkedMapOf(
        // ── DeepSeek V4 : 3 modes (no-thinking / thinking / max-thinking) + "max" expérimental ──
        "deepseek-v4-flash" to listOf("none", "low", "medium", "high", "max"),
        "deepseek-v4-pro"   to listOf("none", "low", "medium", "high", "max"),

        // ── DeepSeek V3 : binaire on/off, pas de graduel ──
        "deepseek-v3.2" to listOf("none", "high"),
        "deepseek-v3.1" to listOf("none", "high"),
        "deepseek-v3"   to listOf("none", "high"),

        // ── DeepSeek R1 : always-on reasoning, pas de niveaux configurables ──
        "deepseek-r1" to listOf("none", "high"),

        // ── Qwen : binaire on/off (low/medium/high activent tous le thinking pareil) ──
        "qwen3.5"     to listOf("none", "high"),
        "qwen3-next"  to listOf("none", "high"),
        "qwen3"       to listOf("none", "high"),

        // ── Qwen Coder : non-thinking uniquement ──
        "qwen3-coder-next" to listOf("none"),
        "qwen3-coder"      to listOf("none"),

        // ── Nemotron : binaire via flag chat template ──
        "nemotron-3-super" to listOf("none", "high"),
        "nemotron-3-nano"  to listOf("none", "high"),
        "nemotron-3"       to listOf("none", "high"),

        // ── Gemma 4 : binaire via token <|think|> ──
        "gemma4" to listOf("none", "high"),

        // ── Kimi : tag thinking présent, probablement binaire ──
        "kimi-k2.6" to listOf("none", "high"),
        "kimi-k2"   to listOf("none", "high"),

        // ── GPT-OSS : 3 niveaux, thinking toujours actif (pas de "none") ──
        "gpt-oss" to listOf("low", "medium", "high"),

        // ── Gemini Flash : thinking confirmé, niveaux exacts inconnus → full range ──
        "gemini-3-flash-preview" to listOf("none", "low", "medium", "high"),
        "gemini-3-flash"         to listOf("none", "low", "medium", "high"),

        // ── GLM : thinking documenté mais niveaux non spécifiés → full range ──
        "glm-5.1" to listOf("none", "low", "medium", "high"),
        "glm-5"   to listOf("none", "low", "medium", "high"),
        "glm-4.7" to listOf("none", "low", "medium", "high"),
        "glm-4"   to listOf("none", "low", "medium", "high"),

        // ── MiniMax : tag thinking présent, niveaux inconnus → full range ──
        "minimax-m2.7" to listOf("none", "low", "medium", "high"),
        "minimax-m2.5" to listOf("none", "low", "medium", "high"),
        "minimax-m2.1" to listOf("none", "low", "medium", "high"),
        "minimax-m2"   to listOf("none", "low", "medium", "high"),

        // ── Ministral : pas de thinking ──
        "ministral-3" to listOf("none"),

        // ── Devstral : pas de thinking ──
        "devstral-small-2" to listOf("none"),

        // ── RNJ-1 : pas de thinking documenté, on laisse full range pour test ──
        "rnj-1" to listOf("none", "low", "medium", "high"),
    )

    /** Niveaux par défaut pour tout modèle inconnu. */
    val DEFAULT_LEVELS: List<String> = listOf("none", "low", "medium", "high")

    /**
     * Retourne la liste des niveaux supportés pour un modèle donné.
     * Cherche le préfixe le plus long qui correspond, sinon DEFAULT_LEVELS.
     */
    fun getLevels(modelId: String): List<String> {
        LEVELS.entries.forEach { (prefix, levels) ->
            if (modelId.startsWith(prefix, ignoreCase = true)) return levels
        }
        return DEFAULT_LEVELS
    }

    /** Vérifie si un modèle supporte le thinking (a autre chose que juste "none"). */
    fun supportsThinking(modelId: String): Boolean {
        val levels = getLevels(modelId)
        return levels.any { it != "none" }
    }
}
