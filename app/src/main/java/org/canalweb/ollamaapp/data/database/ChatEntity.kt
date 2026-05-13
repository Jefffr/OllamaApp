package org.canalweb.ollamaapp.data.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chats")
data class ChatEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    @ColumnInfo(name = "model_id")
    val modelId: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "context_size")
    val contextSize: Int = 32_000,
    @ColumnInfo(name = "thinking_level")
    val thinkingLevel: String = ""
) {
    companion object {
        const val DEFAULT_TITLE = "Nouvelle conversation"
    }
}
