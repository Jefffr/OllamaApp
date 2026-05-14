package org.canalweb.ollamaapp.utils

import com.knuddels.jtokkit.Encodings
import com.knuddels.jtokkit.api.EncodingType
import org.canalweb.ollamaapp.data.database.MessageEntity

object TokenCounter {

    private val registry by lazy { Encodings.newDefaultEncodingRegistry() }
    private val encoding by lazy { registry.getEncoding(EncodingType.CL100K_BASE) }

    fun count(text: String): Int {
        if (text.isEmpty()) return 0
        return encoding.countTokens(text)
    }

    fun countMessages(messages: List<MessageEntity>): Int {
        var total = 0
        for (msg in messages) {
            if (msg.compacted) continue
            total += count(msg.content)
            msg.thinking?.let { total += count(it) }
        }
        return total
    }
}
