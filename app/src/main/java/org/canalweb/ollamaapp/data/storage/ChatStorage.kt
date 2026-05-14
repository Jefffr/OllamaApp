package org.canalweb.ollamaapp.data.storage

import android.content.Context
import kotlinx.coroutines.flow.Flow
import org.canalweb.ollamaapp.data.database.AppDatabase
import org.canalweb.ollamaapp.data.database.ChatEntity
import org.canalweb.ollamaapp.data.database.MessageEntity

class ChatStorage(context: Context) {

    private val db = AppDatabase.getInstance(context)
    private val chatDao = db.chatDao()
    private val messageDao = db.messageDao()
    val modelDao = db.modelDao()

    companion object {
        @Volatile
        private var INSTANCE: ChatStorage? = null

        fun getInstance(context: Context): ChatStorage {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ChatStorage(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    fun getAllChats(): List<ChatEntity> = chatDao.getAllChats()

    fun getAllChatsFlow(): Flow<List<ChatEntity>> = chatDao.getAllChatsFlow()

    fun searchChatsFlow(query: String): Flow<List<ChatEntity>> = chatDao.searchChatsFlow(query)

    suspend fun getChatById(chatId: Long): ChatEntity? = chatDao.getChatById(chatId)

    suspend fun insertChat(chat: ChatEntity): Long = chatDao.insertChat(chat)

    suspend fun updateChat(chat: ChatEntity) = chatDao.updateChat(chat)

    suspend fun deleteChat(chat: ChatEntity) {
        messageDao.deleteMessagesForChat(chat.id)
        chatDao.deleteChat(chat)
    }

    suspend fun deleteChatById(chatId: Long) {
        messageDao.deleteMessagesForChat(chatId)
        chatDao.deleteChatById(chatId)
    }

    suspend fun getMessagesForChat(chatId: Long): List<MessageEntity> =
        messageDao.getMessagesForChat(chatId)

    fun getMessagesForChatFlow(chatId: Long): Flow<List<MessageEntity>> =
        messageDao.getMessagesForChatFlow(chatId)

    suspend fun insertMessage(message: MessageEntity): Long =
        messageDao.insertMessage(message)

    suspend fun deleteMessagesForChat(chatId: Long) =
        messageDao.deleteMessagesForChat(chatId)

    suspend fun updateMessage(message: MessageEntity) =
        messageDao.updateMessage(message)
}
