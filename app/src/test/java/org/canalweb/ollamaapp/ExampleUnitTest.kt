package org.canalweb.ollamaapp

import com.google.gson.Gson
import org.canalweb.ollamaapp.data.api.ChatCompletionChunk
import org.canalweb.ollamaapp.data.api.ChatRequest
import org.canalweb.ollamaapp.data.api.ChatMessage
import org.canalweb.ollamaapp.data.api.OllamaApiProvider
import org.canalweb.ollamaapp.data.api.Tool
import org.canalweb.ollamaapp.data.api.ToolFunctionDefinition
import org.canalweb.ollamaapp.data.api.ToolParameters
import org.canalweb.ollamaapp.data.api.ParameterProperty
import org.canalweb.ollamaapp.data.database.MessageEntity
import org.canalweb.ollamaapp.navigation.Destinations
import org.canalweb.ollamaapp.ui.viewmodels.TokenCount
import org.canalweb.ollamaapp.utils.TokenCounter
import org.junit.Assert.*
import org.junit.Test

class DestinationsTest {

    @Test
    fun `chatList route is correct`() {
        assertEquals("chatList", Destinations.ChatList.route)
    }

    @Test
    fun `settings route is correct`() {
        assertEquals("settings", Destinations.Settings.route)
    }

    @Test
    fun `modelSelection route is correct`() {
        assertEquals("modelSelection", Destinations.ModelSelection.route)
    }

    @Test
    fun `chat createRoute builds correct path`() {
        assertEquals("chat/42", Destinations.Chat.createRoute(42L))
    }

    @Test
    fun `chat createRoute with large id`() {
        assertEquals("chat/999999999", Destinations.Chat.createRoute(999999999L))
    }
}

class ChatRequestTest {

    @Test
    fun `basic chat request with streaming`() {
        val messages = listOf(ChatMessage(role = "user", content = "Hello"))
        val request = ChatRequest(model = "llama3", messages = messages)

        assertEquals("llama3", request.model)
        assertTrue(request.stream)
        assertEquals(1, request.messages.size)
        assertEquals("user", request.messages[0].role)
        assertEquals("Hello", request.messages[0].content)
        assertNull(request.tools)
    }

    @Test
    fun `chat request with tools`() {
        val request = ChatRequest(
            model = "llama3",
            messages = listOf(ChatMessage(role = "user", content = "test")),
            stream = true,
            tools = listOf(
                Tool(function = ToolFunctionDefinition(
                    name = "web_search",
                    description = "Search the web",
                    parameters = ToolParameters(
                        required = listOf("query"),
                        properties = mapOf(
                            "query" to ParameterProperty("string", "The search query")
                        )
                    )
                )),
                Tool(function = ToolFunctionDefinition(
                    name = "web_fetch",
                    description = "Fetch a web page",
                    parameters = ToolParameters(
                        required = listOf("url"),
                        properties = mapOf(
                            "url" to ParameterProperty("string", "The URL to fetch")
                        )
                    )
                ))
            )
        )

        assertEquals(2, request.tools?.size)
        assertEquals("web_search", request.tools?.get(0)?.function?.name)
        assertEquals("web_fetch", request.tools?.get(1)?.function?.name)
    }

    @Test
    fun `tool function definition has correct structure`() {
        val tool = Tool(function = ToolFunctionDefinition(
            name = "web_search",
            description = "Search the web",
            parameters = ToolParameters(
                required = listOf("query"),
                properties = mapOf(
                    "query" to ParameterProperty("string", "The search query")
                )
            )
        ))

        assertEquals("function", tool.type)
        assertEquals("web_search", tool.function.name)
        assertEquals("object", tool.function.parameters.type)
        assertEquals(listOf("query"), tool.function.parameters.required)
        assertEquals("string", tool.function.parameters.properties["query"]?.type)
    }
}

class OllamaApiProviderTest {

    @Test
    fun `service is not null`() {
        assertNotNull(OllamaApiProvider.service)
    }

    @Test
    fun `service is same instance`() {
        val s1 = OllamaApiProvider.service
        val s2 = OllamaApiProvider.service
        assertSame(s1, s2)
    }
}

class ChatCompletionChunkTest {

    private val gson = Gson()

    @Test
    fun `parse chunk with content`() {
        val json = """
            {
                "id": "chatcmpl-123",
                "object": "chat.completion.chunk",
                "created": 1694268190,
                "model": "llama3",
                "choices": [
                    {
                        "index": 0,
                        "delta": { "content": "Bonjour" },
                        "finish_reason": null
                    }
                ]
            }
        """.trimIndent()

        val chunk = gson.fromJson(json, ChatCompletionChunk::class.java)
        assertEquals("chatcmpl-123", chunk.id)
        assertEquals("llama3", chunk.model)
        assertEquals("Bonjour", chunk.choices?.firstOrNull()?.delta?.content)
        assertNull(chunk.choices?.firstOrNull()?.finish_reason)
    }

    @Test
    fun `parse chunk with reasoning content`() {
        val json = """
            {
                "id": "chatcmpl-456",
                "object": "chat.completion.chunk",
                "created": 1694268190,
                "model": "deepseek-r1",
                "choices": [
                    {
                        "index": 0,
                        "delta": { "reasoning_content": "I need to think..." },
                        "finish_reason": null
                    }
                ]
            }
        """.trimIndent()

        val chunk = gson.fromJson(json, ChatCompletionChunk::class.java)
        assertEquals(
            "I need to think...",
            chunk.choices?.firstOrNull()?.delta?.reasoning_content
        )
    }

    @Test
    fun `parse chunk with finish reason`() {
        val json = """
            {
                "id": "chatcmpl-789",
                "object": "chat.completion.chunk",
                "created": 1694268190,
                "model": "llama3",
                "choices": [
                    {
                        "index": 0,
                        "delta": {},
                        "finish_reason": "stop"
                    }
                ]
            }
        """.trimIndent()

        val chunk = gson.fromJson(json, ChatCompletionChunk::class.java)
        assertEquals("stop", chunk.choices?.firstOrNull()?.finish_reason)
    }

    @Test
    fun `parse chunk with null choices`() {
        val json = """
            {
                "id": "chatcmpl-000",
                "object": "chat.completion.chunk",
                "created": 1694268190,
                "model": "llama3",
                "choices": null
            }
        """.trimIndent()

        val chunk = gson.fromJson(json, ChatCompletionChunk::class.java)
        assertNull(chunk.choices)
    }

    @Test
    fun `malformed json returns null`() {
        val json = "{ invalid }"
        val chunk = try {
            gson.fromJson(json, ChatCompletionChunk::class.java)
        } catch (e: Exception) {
            null
        }
        assertNull(chunk)
    }
}

class MessageEntityTest {

    @Test
    fun `user message has correct defaults`() {
        val msg = MessageEntity(
            chatId = 1L,
            role = "user",
            content = "Hello"
        )

        assertEquals("user", msg.role)
        assertEquals("Hello", msg.content)
        assertFalse(msg.hasFile)
        assertNull(msg.fileUri)
        assertNull(msg.fileType)
        assertNull(msg.thinking)
        assertTrue(msg.timestamp > 0)
    }

    @Test
    fun `assistant message with thinking`() {
        val msg = MessageEntity(
            chatId = 1L,
            role = "assistant",
            content = "Result",
            thinking = "Let me analyze this..."
        )

        assertEquals("assistant", msg.role)
        assertEquals("Result", msg.content)
        assertEquals("Let me analyze this...", msg.thinking)
    }
}

class TokenCounterTest {

    @Test
    fun `empty string returns zero`() {
        assertEquals(0, TokenCounter.count(""))
    }

    @Test
    fun `simple text returns non-zero`() {
        val count = TokenCounter.count("Hello, world!")
        assertTrue(count > 0)
    }

    @Test
    fun `consistent count for same text`() {
        val text = "The quick brown fox jumps over the lazy dog"
        assertEquals(TokenCounter.count(text), TokenCounter.count(text))
    }

    @Test
    fun `empty messages list returns zero`() {
        assertEquals(0, TokenCounter.countMessages(emptyList()))
    }

    @Test
    fun `messages with content and thinking are summed`() {
        val messages = listOf(
            MessageEntity(chatId = 1, role = "user", content = "Hello"),
            MessageEntity(chatId = 1, role = "assistant", content = "Hi there", thinking = "I should greet back")
        )
        val justContent = TokenCounter.count("Hello") + TokenCounter.count("Hi there")
        val withThinking = TokenCounter.count("I should greet back")
        assertEquals(justContent + withThinking, TokenCounter.countMessages(messages))
    }

    @Test
    fun `message with null thinking is handled`() {
        val messages = listOf(
            MessageEntity(chatId = 1, role = "user", content = "Test", thinking = null)
        )
        assertEquals(TokenCounter.count("Test"), TokenCounter.countMessages(messages))
    }
}

class TokenCountFormatTest {

    @Test
    fun `exact thousands format correctly`() {
        assertEquals("86K / 200K", TokenCount(86_000, 200_000).formatDisplay())
    }

    @Test
    fun `rounds down to nearest K`() {
        assertEquals("86K / 200K", TokenCount(86_432, 200_000).formatDisplay())
    }

    @Test
    fun `zero tokens displays zero`() {
        assertEquals("0K / 200K", TokenCount(0, 200_000).formatDisplay())
    }

    @Test
    fun `less than 1000 tokens displays zero`() {
        assertEquals("0K / 200K", TokenCount(500, 200_000).formatDisplay())
    }
}
