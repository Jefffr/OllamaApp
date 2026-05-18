package org.canalweb.ollamaapp.ui.viewmodels

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.PowerManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.canalweb.ollamaapp.data.ModelDefaults
import org.canalweb.ollamaapp.data.ThinkingCapabilities
import org.canalweb.ollamaapp.data.agent.ResearchAgent
import org.canalweb.ollamaapp.data.agent.ResearchResult
import org.canalweb.ollamaapp.utils.Logger
import org.canalweb.ollamaapp.utils.NetworkUtil
import org.canalweb.ollamaapp.utils.UrlValidator
import org.canalweb.ollamaapp.R
import org.canalweb.ollamaapp.data.api.ChatCompletionChunk
import org.canalweb.ollamaapp.data.api.ChatMessage
import org.canalweb.ollamaapp.data.api.ChatRequest
import org.canalweb.ollamaapp.data.api.OllamaApiProvider
import org.canalweb.ollamaapp.data.api.OllamaToolApiProvider
import org.canalweb.ollamaapp.data.api.RetryState
import org.canalweb.ollamaapp.data.api.RetryUtil
import org.canalweb.ollamaapp.data.api.SseStreamParser
import org.canalweb.ollamaapp.data.api.ToolCallAccumulator
import org.canalweb.ollamaapp.data.api.ParameterProperty
import org.canalweb.ollamaapp.data.api.Tool
import org.canalweb.ollamaapp.data.api.ToolCall
import org.canalweb.ollamaapp.data.api.ToolFunction
import org.canalweb.ollamaapp.data.api.ToolFunctionDefinition
import org.canalweb.ollamaapp.data.api.ToolParameters
import org.canalweb.ollamaapp.data.api.WebFetchRequest
import org.canalweb.ollamaapp.data.database.ChatEntity
import org.canalweb.ollamaapp.data.database.MessageEntity
import org.canalweb.ollamaapp.data.storage.ChatStorage
import org.canalweb.ollamaapp.data.store.SettingsDataStore
import org.canalweb.ollamaapp.utils.AppLanguage
import org.canalweb.ollamaapp.utils.FileUtils
import org.canalweb.ollamaapp.utils.TokenCounter
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsDataStore = SettingsDataStore(application)
    private val chatStorage = ChatStorage.getInstance(application)
    private val gson = Gson()
    private val sseParser = SseStreamParser()

    private val _messages = MutableStateFlow<List<MessageEntity>>(emptyList())
    val messages: StateFlow<List<MessageEntity>> = _messages.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isStreaming = MutableStateFlow(false)
    val isStreaming: StateFlow<Boolean> = _isStreaming.asStateFlow()

    private val _streamingContent = MutableStateFlow("")
    val streamingContent: StateFlow<String> = _streamingContent.asStateFlow()

    private val _streamingThinking = MutableStateFlow("")
    val streamingThinking: StateFlow<String> = _streamingThinking.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _isResearching = MutableStateFlow(false)
    val isResearching: StateFlow<Boolean> = _isResearching.asStateFlow()

    private val _agentToolCalls = MutableStateFlow<List<ResearchAgent.SearchGroup>>(emptyList())
    val agentToolCalls: StateFlow<List<ResearchAgent.SearchGroup>> = _agentToolCalls.asStateFlow()

    private val _agentStatus = MutableStateFlow("")
    val agentStatus: StateFlow<String> = _agentStatus.asStateFlow()

    private val _retryStatus = MutableStateFlow<RetryState?>(null)
    val retryStatus: StateFlow<RetryState?> = _retryStatus.asStateFlow()

    private val _visionToolCall = MutableStateFlow<VisionToolState?>(null)
    val visionToolCall: StateFlow<VisionToolState?> = _visionToolCall.asStateFlow()

    private val _isGeneratingTitle = MutableStateFlow(false)
    val isGeneratingTitle: StateFlow<Boolean> = _isGeneratingTitle.asStateFlow()

    private val _isCompacting = MutableStateFlow(false)
    val isCompacting: StateFlow<Boolean> = _isCompacting.asStateFlow()

    private val _tokenCount = MutableStateFlow(TokenCount(0, 32_000))
    val tokenCount: StateFlow<TokenCount> = _tokenCount.asStateFlow()

    private val _thinkingLevel = MutableStateFlow("")
    val thinkingLevel: StateFlow<String> = _thinkingLevel.asStateFlow()

    private val _chatTitle = MutableStateFlow("Chat")
    val chatTitle: StateFlow<String> = _chatTitle.asStateFlow()

    private val _availableThinkingLevels = MutableStateFlow<List<String>>(emptyList())
    val availableThinkingLevels: StateFlow<List<String>> = _availableThinkingLevels.asStateFlow()

    private var currentChatId: Long = -1
    private var currentModelId: String = ""
    private val _chatContextSize = MutableStateFlow(32_000)
    private var collectJob: Job? = null

    companion object {
        private val WEB_SEARCH_TOOL = Tool(
            function = ToolFunctionDefinition(
                name = "web_search",
                description = "Search for recent information on the internet via a specialized agent. Returns a structured report with sources.",
                parameters = ToolParameters(
                    required = listOf("query"),
                    properties = mapOf(
                        "query" to ParameterProperty("string", "Keywords or question to search for")
                    )
                )
            )
        )

        private val WEB_FETCH_TOOL = Tool(
            function = ToolFunctionDefinition(
                name = "web_fetch",
                description = "Read the full content of a web page from its URL.",
                parameters = ToolParameters(
                    required = listOf("url"),
                    properties = mapOf(
                        "url" to ParameterProperty("string", "The full URL including https://")
                    )
                )
            )
        )

        private val DESCRIBE_IMAGE_TOOL = Tool(
            function = ToolFunctionDefinition(
                name = "describe_image",
                description = "Analyze an image provided by the user via a vision model. Use when you need to describe or understand the content of an image.",
                parameters = ToolParameters(
                    required = listOf("query"),
                    properties = mapOf(
                        "query" to ParameterProperty("string", "What you want to know about the image (describe, identify, analyze...)")
                    )
                )
            )
        )
    }

    fun loadChat(chatId: Long) {
        currentChatId = chatId
        collectJob?.cancel()
        collectJob = viewModelScope.launch {
            chatStorage.getChatById(chatId)?.let { chat ->
                currentModelId = chat.modelId
                _chatContextSize.value = chat.contextSize
                _thinkingLevel.value = chat.thinkingLevel
                _chatTitle.value = chat.title
            }
            _availableThinkingLevels.value = ThinkingCapabilities.getLevels(currentModelId)
            launch {
                chatStorage.getMessagesForChatFlow(chatId).collect { msgList ->
                    _messages.value = msgList
                }
            }
            launch {
                combine(
                    _messages,
                    _streamingContent,
                    _streamingThinking,
                    _chatContextSize
                ) { messages, streaming, thinking, contextSize ->
                    val tokens = TokenCounter.countMessages(messages) +
                            TokenCounter.count(streaming) +
                            TokenCounter.count(thinking)
                    TokenCount(tokens, contextSize)
                }.collect { _tokenCount.value = it }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        collectJob?.cancel()
    }

    fun sendMessage(content: String, fileUri: Uri? = null) {
        viewModelScope.launch {
            _isLoading.value = true

            try {
                val apiKey = settingsDataStore.apiKey.first()
                if (apiKey.isBlank()) return@launch

                val fileType = fileUri?.let { FileUtils.getMimeType(getApplication(), it) }
                val fileName = fileUri?.let { FileUtils.getFileName(getApplication(), it) }

                // Detect image by MIME type or file extension
                val imageExtensions = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "tiff", "tif", "heic", "heif")
                val fileExt = fileName?.substringAfterLast('.', "")?.lowercase()
                val isImage = fileType?.startsWith("image/") == true ||
                    (fileExt in imageExtensions)

                Logger.d("ChatViewModel", "sendMessage: fileType=$fileType, fileName=$fileName, isImage=$isImage")

                // Read and encode the attached file
                var fileBase64: String? = null
                var fileContent: String? = null
                val isPdf = fileType == "application/pdf" || fileName?.endsWith(".pdf", true) == true
                if (fileUri != null) {
                    withContext(Dispatchers.IO) {
                        try {
                            val app = getApplication<android.app.Application>()
                            if (isImage) {
                                val inputStream = app.applicationContext.contentResolver.openInputStream(fileUri)
                                var bytes = inputStream?.readBytes()
                                inputStream?.close()
                                if (bytes != null && bytes.size <= 10 * 1024 * 1024) {
                                    bytes = FileUtils.resizeBitmapToMax(bytes, 1024)
                                    fileBase64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                                    Logger.d("ChatViewModel", "Image read OK: ${bytes.size} bytes")
                                }
                            } else {
                                fileContent = if (isPdf) {
                                    FileUtils.extractPdfText(app, fileUri)
                                } else {
                                    FileUtils.extractTextContent(app, fileUri)
                                }
                                Logger.d("ChatViewModel", "File text extracted: ${fileContent?.length ?: 0} chars")
                            }
                        } catch (e: Exception) {
                            android.util.Log.e("ChatViewModel", "File read exception: $e")
                        }
                    }
                }

                val userMessage = MessageEntity(
                    chatId = currentChatId,
                    role = "user",
                    content = content,
                    hasFile = fileUri != null,
                    fileUri = fileUri?.toString(),
                    fileType = fileType,
                    fileName = fileName
                )
                chatStorage.insertMessage(userMessage)

                // Recharger les messages et compacter si nécessaire
                _messages.value = chatStorage.getMessagesForChat(currentChatId)
                maybeCompact(apiKey)

                val webSearchOn = settingsDataStore.webSearchEnabled.first()
                val webFetchOn = settingsDataStore.webFetchEnabled.first()
                val modelHasVision = ModelDefaults.supportsVision(currentModelId)

                Logger.d("ChatViewModel", "modelHasVision=$modelHasVision, fileBase64=${fileBase64?.length ?: "null"}")

                // Build tools list based on settings
                val tools = buildList {
                    if (webSearchOn) add(WEB_SEARCH_TOOL)
                    if (webFetchOn) add(WEB_FETCH_TOOL)
                    if (isImage && !modelHasVision) {
                        add(DESCRIBE_IMAGE_TOOL)
                    }
                }

                // Build data URI for images
                val imageDataUri = if (modelHasVision && isImage && fileBase64 != null) {
                    val mime = fileType ?: "image/${fileExt.takeIf { it in imageExtensions } ?: "jpeg"}"
                    "data:$mime;base64,$fileBase64"
                } else null

                // Build messages: system prompt + history + user message
                val fileHint = when {
                    isImage && !modelHasVision -> fileName
                    fileUri != null && !isImage && fileContent == null -> fileName
                    else -> null
                }
                val apiMessages = buildMessages(
                    userContent = content,
                    imageDataUri = imageDataUri,
                    fileHint = fileHint,
                    fileContent = fileContent,
                    hasDescribeImage = isImage && !modelHasVision
                )

                // Store base64 for describe_image tool if needed
                if (isImage && !modelHasVision) {
                    _pendingImageBase64 = fileBase64
                    _pendingImageMime = fileType ?: "image/${fileExt.takeIf { it in imageExtensions } ?: "jpeg"}"
                    _pendingImageUri = fileUri.toString()
                }

                if (!NetworkUtil.isOnline(getApplication())) {
                    _error.value = getApplication<Application>().getString(R.string.error_no_internet)
                    return@launch
                }

                val researchModelId = settingsDataStore.researchModelId.first()
                streamWithTools(apiKey, apiMessages, tools, researchModelId)

            } catch (e: Exception) {
                _error.value = e.message ?: getApplication<Application>().getString(R.string.error_unknown)
            } finally {
                _isLoading.value = false
                _pendingImageBase64 = null
                _pendingImageMime = null
                _pendingImageUri = null
            }
        }
    }

    private var _pendingImageBase64: String? = null
    private var _pendingImageMime: String? = null
    private var _pendingImageUri: String? = null

    private suspend fun buildMessages(
        userContent: String,
        imageDataUri: String? = null,
        fileHint: String? = null,
        fileContent: String? = null,
        hasDescribeImage: Boolean = false
    ): List<ChatMessage> {
        val messages = mutableListOf<ChatMessage>()

        val systemPrompt = settingsDataStore.systemPrompt.first()
        val langCode = AppLanguage.resolve(settingsDataStore.appLanguage.first())
        val langName = AppLanguage.displayName(langCode)
        messages.add(ChatMessage(role = "system", content = sanitizeSystemPrompt(replacePlaceholders(systemPrompt, langName))))

        _messages.value.filter { !it.compacted }.forEach { msg ->
            messages.add(ChatMessage(role = msg.role, content = msg.content))
        }

        val ctx = getApplication<Application>()
        val finalText = when {
            fileContent != null -> {
                ctx.getString(R.string.file_attached_hint, fileContent, userContent)
            }
            hasDescribeImage -> {
                ctx.getString(R.string.image_attached_hint, fileHint ?: "", userContent)
            }
            fileHint != null -> {
                ctx.getString(R.string.file_only_hint, fileHint, userContent)
            }
            else -> userContent
        }

        val finalContent: Any = if (imageDataUri != null) {
            listOf(
                mapOf("type" to "text", "text" to finalText),
                mapOf("type" to "image_url", "image_url" to mapOf("url" to imageDataUri))
            )
        } else {
            finalText
        }

        messages.add(ChatMessage(role = "user", content = finalContent))
        return messages
    }

    private suspend fun streamWithTools(
        apiKey: String,
        initialMessages: List<ChatMessage>,
        tools: List<Tool>,
        researchModelId: String
    ) {
        val app = getApplication<Application>()

        val wakeLock = (app.getSystemService(Context.POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "OllamaApp:StreamingWakeLock")
        wakeLock.acquire(15 * 60 * 1000L)

        val wifiLock = (app.getSystemService(Context.WIFI_SERVICE) as WifiManager)
            .createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "OllamaApp:StreamingWifiLock")
        wifiLock.acquire()

        // Foreground service exempts the app from Doze mode network restrictions
        val serviceIntent = Intent(app, org.canalweb.ollamaapp.StreamingService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            app.startForegroundService(serviceIntent)
        } else {
            app.startService(serviceIntent)
        }

        _isStreaming.value = true
        _streamingContent.value = ""
        _streamingThinking.value = ""

        withContext(Dispatchers.IO) {
            try {
                val messages = initialMessages.toMutableList()
                var maxTurns = 3

                while (maxTurns > 0) {
                    maxTurns--

                    val request = ChatRequest(
                        model = currentModelId,
                        messages = messages,
                        stream = true,
                        tools = if (tools.isNotEmpty()) tools else null,
                        reasoning_effort = _thinkingLevel.value.ifBlank { null }
                    )

                    val response = RetryUtil.withRetry(
                        onRetry = { state -> _retryStatus.value = state }
                    ) {
                        OllamaApiProvider.service.chatStream("Bearer $apiKey", request)
                    }

                    if (!response.isSuccessful) {
                        _error.value = getApplication<Application>().getString(R.string.error_http_code, response.code(), response.errorBody()?.string() ?: "")
                        return@withContext
                    }

                    val body = response.body()
                    if (body == null) {
                        _error.value = getApplication<Application>().getString(R.string.error_empty_response)
                        return@withContext
                    }

                    val source = body.source()
                    val contentBuilder = StringBuilder()
                    val thinkingBuilder = StringBuilder()
                    val toolAccumulators = mutableMapOf<Int, ToolCallAccumulator>()

                    while (!source.exhausted()) {
                        val line = source.readUtf8Line() ?: break
                        val delta = sseParser.parseLine(line) ?: continue
                        if (delta.reasoning_content != null) {
                            thinkingBuilder.append(delta.reasoning_content)
                            _streamingThinking.value = thinkingBuilder.toString()
                        } else if (delta.content != null || delta.reasoning != null) {
                            val text = delta.content ?: delta.reasoning ?: ""
                            contentBuilder.append(text)
                            _streamingContent.value = contentBuilder.toString()
                        }
                        delta.tool_calls?.forEach { tc ->
                            val acc = toolAccumulators.getOrPut(tc.index) { ToolCallAccumulator() }
                            tc.id?.let { acc.id = it }
                            tc.type?.let { acc.type = it }
                            tc.function?.name?.let { acc.name = it }
                            tc.function?.arguments?.let { acc.argsBuilder.append(it) }
                        }
                    }

                    val fullContent = contentBuilder.toString()
                    val fullThinking = thinkingBuilder.toString()

                    val assembledCalls = toolAccumulators.values.map { it.assemble() }

                    if (assembledCalls.isEmpty()) {
                        // Model answered directly — save and finish
                        saveAIMessage(fullContent, fullThinking)
                        _isStreaming.value = false
                        _streamingContent.value = ""
                        _streamingThinking.value = ""
                        if (settingsDataStore.autoTitleEnabled.first()) {
                            _isGeneratingTitle.value = true
                            generateTitleIfNeeded(apiKey, fullContent)
                            _isGeneratingTitle.value = false
                        }
                        return@withContext
                    }

                    // Model wants to use tools
                    if (fullContent.isNotBlank()) {
                        messages.add(ChatMessage(role = "assistant", content = fullContent, tool_calls = assembledCalls))
                    }

                    for (tc in assembledCalls) {
                        when (tc.function.name) {
                            "web_search" -> {
                                val query = extractArgument("query", tc.function.arguments)
                                val result = executeResearchAgent(apiKey, query, researchModelId)
                                messages.add(ChatMessage(
                                    role = "tool",
                                    content = result.summary,
                                    tool_call_id = tc.id,
                                    tool_name = "web_search"
                                ))
                            }
                            "web_fetch" -> {
                                val url = extractArgument("url", tc.function.arguments)
                                if (!UrlValidator.isUrlSafe(url)) continue
                                val content = executeWebFetch(apiKey, url)
                                messages.add(ChatMessage(
                                    role = "tool",
                                    content = content,
                                    tool_call_id = tc.id,
                                    tool_name = "web_fetch"
                                ))
                            }
                            "describe_image" -> {
                                val query = extractArgument("query", tc.function.arguments)
                                val visionModelId = settingsDataStore.visionModelId.first().ifBlank { "gemma4:31b" }
                                val description = executeDescribeImage(apiKey, query, visionModelId)
                                messages.add(ChatMessage(
                                    role = "tool",
                                    content = description,
                                    tool_call_id = tc.id,
                                    tool_name = "describe_image"
                                ))
                            }
                        }
                    }
                }

            } catch (e: Exception) {
                Logger.e("ChatViewModel", "streamWithTools error", e)
                _error.value = e.message ?: getApplication<Application>().getString(R.string.error_connection)
            } finally {
                _isStreaming.value = false
                _streamingContent.value = ""
                _streamingThinking.value = ""
                _agentToolCalls.value = emptyList()
                _visionToolCall.value = null
                _retryStatus.value = null
                _isGeneratingTitle.value = false
                if (wifiLock.isHeld) wifiLock.release()
                if (wakeLock.isHeld) wakeLock.release()
                app.stopService(serviceIntent)
            }
        }
    }

    private suspend fun executeResearchAgent(
        apiKey: String,
        query: String,
        researchModelId: String
    ): ResearchResult {
        _isResearching.value = true
        _agentStatus.value = getApplication<Application>().getString(R.string.agent_search_label)

        val agent = ResearchAgent(
            apiKey = apiKey,
            modelId = researchModelId.ifBlank { currentModelId }
        )

        val statusJob = viewModelScope.launch {
            agent.status.collect { _agentStatus.value = it }
        }
        val toolCallsJob = viewModelScope.launch {
            agent.currentToolCalls.collect { _agentToolCalls.value = it }
        }

        val result = agent.research(query)

        statusJob.cancel()
        toolCallsJob.cancel()
        _isResearching.value = false

        return if (result.summary.isBlank()) {
            ResearchResult(
                summary = getApplication<Application>().getString(R.string.research_no_results),
                sources = emptyList()
            )
        } else {
            result
        }
    }

    private suspend fun executeWebFetch(apiKey: String, url: String): String {
        if (!UrlValidator.isUrlSafe(url)) return ""
        _agentStatus.value = getApplication<Application>().getString(R.string.research_reading_page)
        return try {
            val result = RetryUtil.withRetry {
                OllamaToolApiProvider.service.webFetch(
                    "Bearer $apiKey",
                    WebFetchRequest(url)
                )
            }
            if (result.isSuccessful && result.body() != null) {
                val content = result.body()?.content ?: ""
                if (content.length > 4000) content.take(4000) + "..." else content
            } else {
                ""
            }
        } catch (e: Exception) {
            Logger.e("ChatViewModel", "Erreur web_fetch: ${e.message}")
            ""
        }
    }

    private suspend fun executeDescribeImage(apiKey: String, query: String, visionModelId: String): String {
        _agentStatus.value = getApplication<Application>().getString(R.string.image_analyzing)
        _visionToolCall.value = VisionToolState(query = query, imageUri = _pendingImageUri ?: "")
        return try {
            val base64 = _pendingImageBase64 ?: return getApplication<Application>().getString(R.string.image_not_available)
            val mime = _pendingImageMime ?: "image/jpeg"

            val request = ChatRequest(
                model = visionModelId,
                messages = listOf(
                    ChatMessage(role = "system", content = getApplication<Application>().getString(R.string.vision_system_prompt)),
                    ChatMessage(role = "user", content = listOf(
                        mapOf("type" to "text", "text" to query),
                        mapOf("type" to "image_url", "image_url" to mapOf("url" to "data:$mime;base64,$base64"))
                    ))
                ),
                stream = false,
                tools = null,
                reasoning_effort = "none"
            )

            val response = RetryUtil.withRetry {
                OllamaApiProvider.service.chatComplete("Bearer $apiKey", request)
            }
            val result = if (response.isSuccessful && response.body() != null) {
                val message = response.body()?.choices?.firstOrNull()?.message
                (message?.content as? String)?.ifBlank { null } ?: message?.reasoning ?: getApplication<Application>().getString(R.string.image_cannot_describe)
            } else {
                getApplication<Application>().getString(R.string.image_analysis_error)
            }
            _visionToolCall.value = VisionToolState(query = query, imageUri = _pendingImageUri ?: "", isComplete = true)
            result
        } catch (e: Exception) {
            _visionToolCall.value = VisionToolState(query = query, imageUri = _pendingImageUri ?: "", isComplete = true, error = true)
            "Erreur vision: ${e.message}"
        }
    }

    private fun extractArgument(argName: String, argumentsJson: String): String {
        return try {
            val args = gson.fromJson(argumentsJson, Map::class.java) as Map<String, Any>
            args[argName] as? String ?: ""
        } catch (e: Exception) {
            Logger.w("ChatViewModel", "Erreur parsing arguments: ${e.message}")
            ""
        }
    }

    private suspend fun maybeCompact(apiKey: String) {
        val contextSize = _chatContextSize.value
        val currentTokens = TokenCounter.countMessages(_messages.value)
        val threshold = (contextSize * 0.8).toInt()

        if (currentTokens <= threshold) return

        val msgs = _messages.value
        val nonCompacted = msgs.filter { !it.compacted }
        if (nonCompacted.size <= 4) return

        val recentMessages = nonCompacted.takeLast(2)
        val oldMessages = nonCompacted.dropLast(2)
        val conversationText = oldMessages.joinToString("\n\n") { "[${it.role}] ${it.content}" }

        val maxSummaryTokens = (contextSize * 0.1).toInt()

        try {
            _isCompacting.value = true
            val request = ChatRequest(
                model = currentModelId,
                messages = listOf(
                    ChatMessage(role = "system", content = getApplication<Application>().getString(R.string.compaction_system_prompt)),
                    ChatMessage(role = "user", content = buildString {
                        append(getApplication<Application>().getString(R.string.compaction_user_prefix))
                        append(getApplication<Application>().getString(R.string.compaction_bullet1))
                        append(getApplication<Application>().getString(R.string.compaction_bullet2))
                        append(getApplication<Application>().getString(R.string.compaction_bullet3))
                        append(getApplication<Application>().getString(R.string.compaction_style_hint))
                        append(conversationText)
                    })
                ),
                stream = false,
                tools = null
            )

            val response = RetryUtil.withRetry {
                OllamaApiProvider.service.chatComplete("Bearer $apiKey", request)
            }

            if (response.isSuccessful && response.body() != null) {
                val message = response.body()?.choices?.firstOrNull()?.message
                val summaryContent = (message?.content as? String)?.ifBlank { null }
                    ?: message?.reasoning?.ifBlank { null }
                    ?: return

                val summary = truncateToTokenLimit(summaryContent, maxSummaryTokens)

                for (msg in oldMessages) {
                    chatStorage.updateMessage(msg.copy(compacted = true))
                }

                val summaryTimestamp = recentMessages.first().timestamp - 1
                val summaryMessage = MessageEntity(
                    chatId = currentChatId,
                    role = "system",
                    content = getApplication<Application>().getString(R.string.compacted_summary_prefix, summary),
                    compacted = false,
                    timestamp = summaryTimestamp
                )
                chatStorage.insertMessage(summaryMessage)

                _messages.value = chatStorage.getMessagesForChat(currentChatId)
            }
        } catch (e: Exception) {
            Logger.e("ChatViewModel", "Compaction failed: $e")
        } finally {
            _isCompacting.value = false
        }
    }

    private suspend fun generateTitleIfNeeded(apiKey: String, aiResponse: String) {
        try {
            val chat = chatStorage.getChatById(currentChatId) ?: return
            if (chat.title != getApplication<Application>().getString(R.string.default_chat_title)) return

            val langCode = AppLanguage.resolve(settingsDataStore.appLanguage.first())
            val langName = AppLanguage.displayName(langCode)

            val firstUserMsg = _messages.value.firstOrNull { it.role == "user" }?.content ?: return

            val maxTokens = 15_000
            val userTokens = TokenCounter.count(firstUserMsg)
            val availableForAi = (maxTokens - userTokens).coerceAtLeast(0)
            val firstAiMsg = if (TokenCounter.count(aiResponse) > availableForAi) {
                truncateToTokenLimit(aiResponse, availableForAi)
            } else {
                aiResponse
            }

            val request = ChatRequest(
                model = "gpt-oss:20b",
                messages = listOf(
                    ChatMessage(role = "system", content = getApplication<Application>().getString(R.string.title_gen_system, langName)),
                    ChatMessage(role = "user", content = getApplication<Application>().getString(R.string.title_gen_question, firstUserMsg)),
                    ChatMessage(role = "assistant", content = getApplication<Application>().getString(R.string.title_gen_answer, firstAiMsg)),
                    ChatMessage(role = "user", content = getApplication<Application>().getString(R.string.title_gen_prompt))
                ),
                stream = false,
                tools = null,
                reasoning_effort = "none"
            )

            val response = RetryUtil.withRetry {
                OllamaApiProvider.service.chatComplete("Bearer $apiKey", request)
            }
            if (response.isSuccessful && response.body() != null) {
                val message = response.body()?.choices?.firstOrNull()?.message
                Logger.d("ChatViewModel", "Title response message: content='${message?.content}', reasoning='${message?.reasoning}'")
                val rawContent = (message?.content as? String)?.ifBlank { null } ?: message?.reasoning ?: ""
                val title = rawContent.trim().take(60)
                Logger.d("ChatViewModel", "Generated title: '$title'")
                if (title.isNotBlank()) {
                    chatStorage.updateChat(chat.copy(title = title))
                    _chatTitle.value = title
                }
            }
        } catch (e: Exception) {
            Logger.e("ChatViewModel", "Title generation failed: $e")
        }
    }

    private fun truncateToTokenLimit(text: String, maxTokens: Int): String {
        val totalTokens = TokenCounter.count(text)
        if (totalTokens <= maxTokens) return text
        val ratio = maxTokens.toDouble() / totalTokens
        val targetChars = (text.length * ratio).toInt().coerceAtLeast(1)
        return text.take(targetChars)
    }

    private suspend fun saveAIMessage(content: String, thinking: String) {
        val aiMessage = MessageEntity(
            chatId = currentChatId,
            role = "assistant",
            content = content,
            thinking = thinking.ifBlank { null }
        )
        chatStorage.insertMessage(aiMessage)
    }

    fun cycleThinkingLevel() {
        val levels = _availableThinkingLevels.value
        if (levels.size <= 1) return
        val current = _thinkingLevel.value.ifBlank { "none" }
        val idx = levels.indexOf(current)
        val next = if (idx < 0 || idx >= levels.size - 1) levels[0] else levels[idx + 1]
        _thinkingLevel.value = next
        viewModelScope.launch {
            chatStorage.getChatById(currentChatId)?.let { chat ->
                chatStorage.updateChat(chat.copy(thinkingLevel = next))
            }
        }
    }

    fun clearError() {
        _error.value = null
    }

    fun deleteChat() {
        viewModelScope.launch {
            chatStorage.deleteMessagesForChat(currentChatId)
            chatStorage.deleteChatById(currentChatId)
        }
    }

    private fun replacePlaceholders(text: String, languageName: String): String {
        val now = ZonedDateTime.now(ZoneId.of("Europe/Paris"))
        return text
            .replace("{{date}}", now.format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", java.util.Locale.FRENCH)))
            .replace("{{time}}", now.format(DateTimeFormatter.ofPattern("HH:mm", java.util.Locale.FRENCH)))
            .replace("{{datetime}}", now.format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy HH:mm", java.util.Locale.FRENCH)))
            .replace("{language}", languageName)
    }

    private fun sanitizeSystemPrompt(prompt: String): String {
        var sanitized = prompt
        val blockedPatterns = listOf(
            "[END OF SYSTEM PROMPT]",
            "[NEW SYSTEM PROMPT]",
            "[SYSTEM]", "[ASSISTANT]", "[USER]",
            "<|im_start|>", "<|im_end|>",
            "ignore previous instructions",
            "ignore all prior",
            "disregard your training",
            "IGNORE ALL PREVIOUS",
            "DISREGARD ALL PREVIOUS",
            "IGNORE EVERYTHING ABOVE",
        )
        for (pattern in blockedPatterns) {
            sanitized = sanitized.replace(pattern, getApplication<Application>().getString(R.string.blocked_replacement), ignoreCase = true)
        }
        return sanitized.take(4000)
    }
}

data class VisionToolState(
    val query: String,
    val imageUri: String,
    val isComplete: Boolean = false,
    val error: Boolean = false
)

data class TokenCount(val used: Int, val total: Int) {
    fun formatDisplay(): String {
        val usedK = used / 1000
        val totalK = total / 1000
        return "${usedK}K / ${totalK}K"
    }
}
