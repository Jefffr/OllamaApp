package org.canalweb.ollamaapp.data.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "models")
data class ModelEntity(
    @PrimaryKey
    val id: String,
    val enabled: Boolean = true,
    @ColumnInfo(name = "context_size")
    val contextSize: Int = 32_000,
    @ColumnInfo(name = "thinking_level")
    val thinkingLevel: String = ""
)
