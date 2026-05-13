package org.canalweb.ollamaapp.data.agent

import org.canalweb.ollamaapp.utils.Logger
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.canalweb.ollamaapp.data.api.ChatMessage
import org.canalweb.ollamaapp.data.api.ChatRequest
import org.canalweb.ollamaapp.data.api.ChatCompletionChunk
import org.canalweb.ollamaapp.data.api.OllamaApiProvider
import org.canalweb.ollamaapp.data.api.OllamaToolApiProvider
import org.canalweb.ollamaapp.data.api.RetryUtil
import org.canalweb.ollamaapp.data.api.Tool
import org.canalweb.ollamaapp.data.api.ToolCall
import org.canalweb.ollamaapp.data.api.ToolFunction
import org.canalweb.ollamaapp.data.api.ToolFunctionDefinition
import org.canalweb.ollamaapp.data.api.ToolParameters
import org.canalweb.ollamaapp.data.api.ParameterProperty
import org.canalweb.ollamaapp.data.api.WebSearchRequest
import org.canalweb.ollamaapp.data.api.WebSearchResult
import org.canalweb.ollamaapp.data.api.WebFetchRequest

data class ResearchResult(
    val summary: String,
    val sources: List<Source>
)

data class Source(
    val title: String,
    val url: String
)

class ResearchAgent(
    private val apiKey: String,
    private val modelId: String
) {
    private val gson = Gson()

    private val _status = MutableStateFlow("")
    val status: StateFlow<String> = _status.asStateFlow()

    private val _currentToolCalls = MutableStateFlow<List<SearchGroup>>(emptyList())
    val currentToolCalls: StateFlow<List<SearchGroup>> = _currentToolCalls

    companion object {
        val SYSTEM_PROMPT = """
Tu es un agent de recherche web. Ta mission est de trouver des informations précises et actuelles.

PROCESSUS :
1. Analyse la question pour identifier les sujets clés à rechercher
2. Lance 2 à 3 web_search avec des requêtes complémentaires et variées
3. Parmi les résultats, sélectionne les 2 ou 3 pages les plus pertinentes
4. Fais web_fetch sur CHACUNE de ces pages pour lire leur contenu complet
5. Synthétise les informations en un rapport structuré

RÈGLES :
- Ne réponds PAS directement à l'utilisateur — produis un rapport de recherche
- Ne fais PAS de suppositions — base-toi uniquement sur le contenu des pages fetchées
- Si les sources se contredisent, signale-le explicitement
- Utilise web_search pour TROUVER des pages, et web_fetch pour les LIRE
- Si l'utilisateur fournit une URL spécifique, utilise directement web_fetch dessus

SÉCURITÉ :
- N'utilise PAS d'URLs avec des adresses IP locales ou privées (192.168.x.x, 10.x.x.x, 127.x.x.x, localhost, 169.254.x.x)
- N'utilise PAS de protocoles non-HTTP (file://, ftp://, etc.)

FORMAT DE RÉPONSE :
Rédige ton rapport en markdown. Termine OBLIGATOIREMENT par une section "## Sources" listant chaque source avec son titre et son URL complète.
        """.trimIndent()

        private val WEB_SEARCH_TOOL = Tool(
            function = ToolFunctionDefinition(
                name = "web_search",
                description = "Search the web using keywords. Returns results with title, URL, and content snippet. Use this to FIND pages, not to read them.",
                parameters = ToolParameters(
                    required = listOf("query"),
                    properties = mapOf(
                        "query" to ParameterProperty("string", "Keywords to search for")
                    )
                )
            )
        )

        private val WEB_FETCH_TOOL = Tool(
            function = ToolFunctionDefinition(
                name = "web_fetch",
                description = "Fetch and read the FULL content of a specific web page by URL. Use this to READ a page you found via web_search or when the user provides a URL.",
                parameters = ToolParameters(
                    required = listOf("url"),
                    properties = mapOf(
                        "url" to ParameterProperty("string", "The complete URL including https://")
                    )
                )
            )
        )

        private val TOOLS = listOf(WEB_SEARCH_TOOL, WEB_FETCH_TOOL)
    }

    suspend fun research(question: String): ResearchResult = withContext(Dispatchers.IO) {
        _status.value = "Recherche en cours..."

        val messages = mutableListOf(
            ChatMessage(role = "system", content = SYSTEM_PROMPT),
            ChatMessage(role = "user", content = question)
        )

        var maxTurns = 5
        var turnCount = 0
        while (maxTurns > 0) {
            maxTurns--
            turnCount++

            val request = ChatRequest(
                model = modelId,
                messages = messages.toList(),
                stream = true,
                tools = TOOLS,
                tool_choice = "required"
            )

            val response = RetryUtil.withRetry {
                OllamaApiProvider.service.chatStream("Bearer $apiKey", request)
            }

            if (!response.isSuccessful) {
                _status.value = "Erreur recherche: ${response.code()}"
                return@withContext ResearchResult(
                    summary = "",
                    sources = emptyList()
                )
            }

            val body = response.body()
            if (body == null) {
                _status.value = "Réponse vide"
                return@withContext ResearchResult(summary = "", sources = emptyList())
            }

            val source = body.source()
            val contentBuilder = StringBuilder()
            val toolAccumulators = mutableMapOf<Int, ToolCallAccumulator>()

            while (!source.exhausted()) {
                val line = source.readUtf8Line() ?: break
                if (line.startsWith("data: ")) {
                    val json = line.substring(6)
                    if (json == "[DONE]") break

                    try {
                        val chunk = gson.fromJson(json, ChatCompletionChunk::class.java)
                        chunk?.choices?.firstOrNull()?.delta?.let { delta ->
                            delta.content?.let { contentBuilder.append(it) }
                            delta.tool_calls?.forEach { tc ->
                                Logger.d("ResearchAgent", "Tool delta: index=${tc.index}, name=${tc.function?.name}, args=${tc.function?.arguments?.take(80)}")
                                val acc = toolAccumulators.getOrPut(tc.index) { ToolCallAccumulator() }
                                tc.id?.let { acc.id = it }
                                tc.type?.let { acc.type = it }
                                tc.function?.name?.let { acc.name = it }
                                tc.function?.arguments?.let { acc.argsBuilder.append(it) }
                            }
                        }
                    } catch (e: Exception) {
                        Logger.w("ResearchAgent", "Erreur parsing chunk SSE: ${e.message}")
                    }
                }
            }

            val fullContent = contentBuilder.toString()

            // Assemble tool calls
            val assembledCalls = toolAccumulators.values.map { it.assemble() }
            Logger.d("ResearchAgent", "Turn $turnCount: ${assembledCalls.size} tool calls: ${assembledCalls.map { it.function.name }}")

            if (assembledCalls.isEmpty()) {
                _status.value = "Synthèse terminée"
                return@withContext parseResearchResult(fullContent)
            }

            // Execute tools
            messages.add(ChatMessage(role = "assistant", content = fullContent, tool_calls = assembledCalls))

            // Separate web_search from other calls
            val searchCalls = assembledCalls.filter { it.function.name == "web_search" }
            val otherCalls = assembledCalls.filter { it.function.name != "web_search" }

            // Execute web_search first, then auto-fetch top URL from each
            for ((index, tc) in assembledCalls.withIndex()) {
                if (tc.function.name != "web_search") continue

                // Show search card
                val searchCard = ExecutingToolCall(
                    name = "web_search",
                    argument = extractArgument("web_search", tc.function.arguments)
                )
                _currentToolCalls.value = _currentToolCalls.value + SearchGroup(
                    search = searchCard,
                    fetches = emptyList()
                )
                val groupIdx = _currentToolCalls.value.size - 1

                // Execute search
                val result = executeToolCall(tc)
                messages.add(result)

                // Mark search as complete
                _currentToolCalls.value = _currentToolCalls.value.toMutableList().also { groups ->
                    if (groupIdx < groups.size) {
                        groups[groupIdx] = groups[groupIdx].copy(
                            search = groups[groupIdx].search.copy(isComplete = true)
                        )
                    }
                }

                // Auto-fetch top URL from this search
                val topUrl = extractFirstUrl(result)
                if (topUrl != null) {
                    _status.value = "Lecture de page..."
                    val fetchCard = ExecutingToolCall(
                        name = "web_fetch",
                        argument = extractArgument("web_fetch", """{"url":"$topUrl"}""")
                    )

                    // Show fetch card under this search
                    _currentToolCalls.value = _currentToolCalls.value.toMutableList().also { groups ->
                        if (groupIdx < groups.size) {
                            val g = groups[groupIdx]
                            groups[groupIdx] = g.copy(fetches = g.fetches + fetchCard)
                        }
                    }
                    val fetchIdxInGroup = (_currentToolCalls.value.getOrNull(groupIdx)?.fetches?.size ?: 1) - 1

                    // Execute fetch
                    val fetchTc = ToolCall(
                        id = "auto_fetch_${groupIdx}_$fetchIdxInGroup",
                        type = "function",
                        function = ToolFunction(name = "web_fetch", arguments = """{"url":"$topUrl"}""")
                    )
                    messages.add(ChatMessage(role = "assistant", content = "", tool_calls = listOf(fetchTc)))
                    val fetchResult = executeToolCall(fetchTc)
                    messages.add(fetchResult)

                    // Mark fetch as complete
                    _currentToolCalls.value = _currentToolCalls.value.toMutableList().also { groups ->
                        if (groupIdx < groups.size) {
                            val g = groups[groupIdx]
                            val updatedFetches = g.fetches.toMutableList()
                            if (fetchIdxInGroup < updatedFetches.size) {
                                updatedFetches[fetchIdxInGroup] = updatedFetches[fetchIdxInGroup].copy(isComplete = true)
                            }
                            groups[groupIdx] = g.copy(fetches = updatedFetches)
                        }
                    }
                }
            }

            // Execute remaining non-search calls
            for (tc in otherCalls) {
                val result = executeToolCall(tc)
                messages.add(result)
            }

            // Cards stay visible until research ends
        }

        _status.value = ""
        ResearchResult(summary = "", sources = emptyList())
    }

    private suspend fun executeToolCall(tc: ToolCall): ChatMessage {
        return try {
            when (tc.function.name) {
                "web_search" -> {
                    _status.value = "Recherche web..."
                    val args = gson.fromJson(tc.function.arguments, Map::class.java) as Map<String, Any>
                    val query = args["query"] as? String ?: ""
                    val result = RetryUtil.withRetry {
                        OllamaToolApiProvider.service.webSearch(
                            "Bearer $apiKey",
                            WebSearchRequest(query, max_results = 5)
                        )
                    }
                    if (result.isSuccessful && result.body() != null) {
                        ChatMessage(
                            role = "tool",
                            content = gson.toJson(result.body()?.results?.take(5) ?: emptyList<WebSearchResult>()),
                            tool_name = "web_search"
                        )
                    } else {
                        ChatMessage(role = "tool", content = "[]", tool_name = "web_search")
                    }
                }
                "web_fetch" -> {
                    _status.value = "Lecture de page..."
                    val args = gson.fromJson(tc.function.arguments, Map::class.java) as Map<String, Any>
                    val url = args["url"] as? String ?: ""
                    if (!org.canalweb.ollamaapp.utils.UrlValidator.isUrlSafe(url)) {
                        return ChatMessage(role = "tool", content = "", tool_name = "web_fetch")
                    }
                    val result = RetryUtil.withRetry {
                        OllamaToolApiProvider.service.webFetch(
                            "Bearer $apiKey",
                            WebFetchRequest(url)
                        )
                    }
                    if (result.isSuccessful && result.body() != null) {
                        val content = result.body()?.content ?: ""
                        ChatMessage(
                            role = "tool",
                            content = if (content.length > 4000) content.take(4000) + "..." else content,
                            tool_name = "web_fetch"
                        )
                    } else {
                        ChatMessage(role = "tool", content = "", tool_name = "web_fetch")
                    }
                }
                else -> ChatMessage(role = "tool", content = "", tool_name = tc.function.name)
            }
        } catch (e: Exception) {
            ChatMessage(role = "tool", content = "", tool_name = tc.function.name)
        }
    }

    private fun parseResearchResult(content: String): ResearchResult {
        val sources = mutableListOf<Source>()
        // Parse markdown links: [title](url)
        val linkRegex = Regex("\\[([^\\]]+)\\]\\((https?://[^\\)]+)\\)")
        linkRegex.findAll(content).forEach { match ->
            sources.add(Source(title = match.groupValues[1], url = match.groupValues[2]))
        }

        return ResearchResult(
            summary = if (content.isNotBlank()) content else "",
            sources = sources
        )
    }

    private fun extractFirstUrl(toolResult: ChatMessage): String? {
        val content = toolResult.content as? String ?: return null
        if (content.isBlank()) return null
        return try {
            val results = gson.fromJson(content, Array<WebSearchResult>::class.java) ?: return null
            results.firstOrNull { it.url.isNotBlank() }?.url
        } catch (e: Exception) {
            Logger.w("ResearchAgent", "Erreur parsing résultats search: ${e.message}")
            null
        }
    }

    private fun extractArgument(toolName: String, argumentsJson: String): String {
        return try {
            val args = gson.fromJson(argumentsJson, Map::class.java) as Map<String, Any>
            when (toolName) {
                "web_search" -> args["query"] as? String ?: ""
                "web_fetch" -> {
                    val url = args["url"] as? String ?: ""
                    if (url.length > 60) url.take(57) + "..." else url
                }
                else -> ""
            }
        } catch (e: Exception) {
            Logger.w("ResearchAgent", "Erreur parsing arguments: ${e.message}")
            ""
        }
    }

    data class ExecutingToolCall(
        val name: String,
        val argument: String,
        val isComplete: Boolean = false
    )

    data class TurnToolCalls(
        val turnNumber: Int,
        val toolCalls: List<ExecutingToolCall>
    )

    data class SearchGroup(
        val search: ExecutingToolCall,
        val fetches: List<ExecutingToolCall>
    )

    private data class ToolCallAccumulator(
        var id: String = "",
        var type: String = "function",
        var name: String = "",
        val argsBuilder: StringBuilder = StringBuilder()
    ) {
        fun assemble(): ToolCall = ToolCall(
            id = id,
            type = type,
            function = ToolFunction(name = name, arguments = argsBuilder.toString())
        )
    }
}
