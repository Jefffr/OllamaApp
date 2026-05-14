package org.canalweb.ollamaapp.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [ChatEntity::class, MessageEntity::class, ModelEntity::class],
    version = 7,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun chatDao(): ChatDao
    abstract fun messageDao(): MessageDao
    abstract fun modelDao(): ModelDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "ollama_app.db"
                )
                    .addMigrations(*ALL_MIGRATIONS)
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        /**
         * Schema current (v6):
         *
         * chats:    id, title, model_id, created_at, context_size, thinking_level
         * messages: id, chatId, role, content, thinking, hasFile, fileUri,
         *           fileType, fileName, toolCalls, toolResults, timestamp
         * models:   id, enabled, context_size, thinking_level
         *
         * Pour ajouter une migration v6 → v7 :
         * 1. Copier le template MIGRATION_6_7 ci-dessous
         * 2. Remplacer le body par les ALTER TABLE / CREATE TABLE nécessaires
         * 3. Incrémenter version dans @Database
         * 4. Ajouter la migration à la liste ALL_MIGRATIONS
         * 5. NE PAS supprimer fallbackToDestructiveMigration — il ne sert qu'en
         *    cas de version inconnue (dev local avec DB corrompue)
         *
         * Exemple :
         *
         * val MIGRATION_6_7 = object : Migration(6, 7) {
         *     override fun migrate(db: SupportSQLiteDatabase) {
         *         db.execSQL("ALTER TABLE messages ADD COLUMN new_field TEXT DEFAULT NULL")
         *     }
         * }
         */

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE messages ADD COLUMN compacted INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val ALL_MIGRATIONS = arrayOf<Migration>(
            MIGRATION_6_7,
        )
    }
}
