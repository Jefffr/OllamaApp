package org.canalweb.ollamaapp.data

/**
 * Tailles de contexte et capacités par défaut pour les modèles cloud Ollama.
 *
 * Chaque entrée associe un préfixe de modèle à :
 * - contextSize : taille du contexte en tokens
 * - supportsVision : true si le modèle accepte des images en entrée
 *
 * La recherche se fait par startsWith, avec les clés les plus longues testées en premier.
 * Si un modèle n'est pas dans la map, DEFAULT_CONTEXT_SIZE est utilisé.
 *
 * Données extraites de https://ollama.com/search?c=cloud le 2026-05-11.
 */

object ModelDefaults {

    data class ModelInfo(
        val contextSize: Int,
        val supportsVision: Boolean = false
    )

    /** Taille de contexte par défaut si aucun match. */
    const val DEFAULT_CONTEXT_SIZE = 32_000

    /**
     * Map préfixe → infos. Les préfixes plus longs sont prioritaires.
     */
    private val INFO: Map<String, ModelInfo> = linkedMapOf(
        // ── DeepSeek V4 : 1M ──
        "deepseek-v4-flash" to ModelInfo(1_000_000),
        "deepseek-v4-pro"   to ModelInfo(1_000_000),

        // ── DeepSeek V3 : 160K ──
        "deepseek-v3.2" to ModelInfo(160_000),
        "deepseek-v3.1" to ModelInfo(160_000),
        "deepseek-v3"   to ModelInfo(160_000),

        // ── DeepSeek R1 : 128K ──
        "deepseek-r1" to ModelInfo(128_000),

        // ── Kimi : 256K, vision ──
        "kimi-k2.6" to ModelInfo(256_000, supportsVision = true),
        "kimi-k2"   to ModelInfo(256_000, supportsVision = true),

        // ── Gemma 4 : 256K, vision ──
        "gemma4" to ModelInfo(256_000, supportsVision = true),

        // ── Qwen : 256K (vision sur 3.5) ──
        "qwen3.5"          to ModelInfo(256_000, supportsVision = true),
        "qwen3-next"       to ModelInfo(256_000),
        "qwen3-coder-next" to ModelInfo(256_000),
        "qwen3-coder"      to ModelInfo(256_000),
        "qwen3"            to ModelInfo(256_000),

        // ── GLM : 198K ──
        "glm-5.1" to ModelInfo(198_000),
        "glm-5"   to ModelInfo(198_000),
        "glm-4.7" to ModelInfo(198_000),
        "glm-4"   to ModelInfo(198_000),

        // ── MiniMax : 200K sauf 2.5 ──
        "minimax-m2.7" to ModelInfo(200_000),
        "minimax-m2.5" to ModelInfo(198_000),
        "minimax-m2.1" to ModelInfo(200_000),
        "minimax-m2"   to ModelInfo(200_000),

        // ── Ministral : 256K, vision ──
        "ministral-3" to ModelInfo(256_000, supportsVision = true),

        // ── Devstral : 256K, vision ──
        "devstral-small-2" to ModelInfo(256_000, supportsVision = true),

        // ── Nemotron : 256K / 1M ──
        "nemotron-3-super" to ModelInfo(256_000),
        "nemotron-3-nano"  to ModelInfo(1_000_000),
        "nemotron-3"       to ModelInfo(256_000),

        // ── Gemini Flash : 1M, vision ──
        "gemini-3-flash-preview" to ModelInfo(1_000_000, supportsVision = true),
        "gemini-3-flash"         to ModelInfo(1_000_000, supportsVision = true),

        // ── GPT-OSS : 128K ──
        "gpt-oss" to ModelInfo(128_000),

        // ── RNJ-1 : 32K ──
        "rnj-1" to ModelInfo(32_000),
    )

    /** Retourne les infos pour un modèle donné (préfixe le plus long). */
    fun getInfo(modelId: String): ModelInfo {
        INFO.entries.forEach { (prefix, info) ->
            if (modelId.startsWith(prefix, ignoreCase = true)) return info
        }
        return ModelInfo(DEFAULT_CONTEXT_SIZE)
    }

    /** Retourne la taille de contexte par défaut pour un modèle. */
    fun getContextSize(modelId: String): Int = getInfo(modelId).contextSize

    /** Vérifie si un modèle supporte la vision (images en entrée). */
    fun supportsVision(modelId: String): Boolean = getInfo(modelId).supportsVision
}
