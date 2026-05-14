package org.canalweb.ollamaapp.data.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatEntity::class,
            parentColumns = ["id"],
            childColumns = ["chatId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["chatId"])]
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val chatId: Long,
    val role: String,
    val content: String,
    val thinking: String? = null,
    val hasFile: Boolean = false,
    val fileUri: String? = null,
    val fileType: String? = null,
    val fileName: String? = null,
    val toolCalls: String? = null,
    val toolResults: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val compacted: Boolean = false
)