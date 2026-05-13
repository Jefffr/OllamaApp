package org.canalweb.ollamaapp.data.api

import com.google.gson.Gson

class SseStreamParser {

    private val gson = Gson()

    fun parseLine(line: String): Delta? {
        if (!line.startsWith("data: ")) return null
        val json = line.substring(6)
        if (json == "[DONE]") return null
        return try {
            val chunk = gson.fromJson(json, ChatCompletionChunk::class.java)
            chunk?.choices?.firstOrNull()?.delta
        } catch (_: Exception) {
            null
        }
    }
}

data class ToolCallAccumulator(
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
