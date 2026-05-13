package org.canalweb.ollamaapp.data.api

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Streaming

interface OllamaApiService {

    @GET("models")
    suspend fun listModels(
        @Header("Authorization") authHeader: String
    ): Response<ModelsResponse>

    @POST("chat/completions")
    @Streaming
    suspend fun chatStream(
        @Header("Authorization") authHeader: String,
        @Body request: ChatRequest
    ): Response<ResponseBody>

    @POST("chat/completions")
    suspend fun chatComplete(
        @Header("Authorization") authHeader: String,
        @Body request: ChatRequest
    ): Response<ChatCompletionResponse>
}

data class ChatCompletionResponse(
    val id: String,
    val `object`: String,
    val created: Long,
    val model: String,
    val choices: List<ChoiceFull>?
)

data class ChoiceFull(
    val index: Int,
    val message: ChatMessage,
    val finish_reason: String?
)

data class ModelsResponse(
    val `object`: String,
    val data: List<Model>
)

data class Model(
    val id: String,
    val `object`: String,
    val created: Long,
    val owned_by: String
)

data class ChatRequest(
    val model: String,
    val messages: List<ChatMessage>,
    val stream: Boolean = true,
    val tools: List<Tool>? = null,
    val tool_choice: String? = null,
    val reasoning_effort: String? = null
)

data class ChatMessage(
    val role: String,
    val content: Any,
    val tool_calls: List<ToolCall>? = null,
    val tool_call_id: String? = null,
    val tool_name: String? = null,
    val thinking: String? = null,
    val reasoning: String? = null
)

data class ChatCompletionChunk(
    val id: String,
    val `object`: String,
    val created: Long,
    val model: String,
    val choices: List<Choice>?
)

data class Choice(
    val index: Int,
    val delta: Delta,
    val finish_reason: String?
)

data class Delta(
    val role: String? = null,
    val content: String? = null,
    val reasoning_content: String? = null,
    val reasoning: String? = null,
    val tool_calls: List<ToolCallDelta>? = null
)

// Tool definitions (OpenAI format, sent in request)
data class Tool(
    val type: String = "function",
    val function: ToolFunctionDefinition
)

data class ToolFunctionDefinition(
    val name: String,
    val description: String,
    val parameters: ToolParameters
)

data class ToolParameters(
    val type: String = "object",
    val required: List<String>,
    val properties: Map<String, ParameterProperty>
)

data class ParameterProperty(
    val type: String,
    val description: String
)

// Tool call deltas (received during streaming)
data class ToolCallDelta(
    val index: Int,
    val id: String? = null,
    val type: String? = null,
    val function: ToolFunctionDelta? = null
)

data class ToolFunctionDelta(
    val name: String? = null,
    val arguments: String? = null
)

// Tool calls (fully assembled, used in history and non-streaming)
data class ToolCall(
    val id: String,
    val type: String,
    val function: ToolFunction
)

data class ToolFunction(
    val name: String,
    val arguments: String
)

// Web search / fetch models
data class WebSearchRequest(val query: String, val max_results: Int = 5)
data class WebSearchResponse(val results: List<WebSearchResult>)
data class WebSearchResult(val title: String, val url: String, val content: String)

data class WebFetchRequest(val url: String)
data class WebFetchResponse(val title: String, val content: String, val links: List<String>)