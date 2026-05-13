package org.canalweb.ollamaapp.data.api

import org.canalweb.ollamaapp.utils.Logger
import kotlinx.coroutines.delay
import retrofit2.Response
import java.io.IOException

object RetryUtil {

    private val delaysMs = longArrayOf(1000, 2000, 3000, 5000, 8000, 13000, 21000, 34000, 55000)
    private val retryableCodes = setOf(429, 500, 502, 503, 504)

    suspend fun <T> withRetry(
        maxRetries: Int = 9,
        block: suspend () -> Response<T>
    ): Response<T> {
        var attempt = 0
        while (true) {
            try {
                val response = block()
                if (response.isSuccessful || response.code() !in retryableCodes || attempt >= maxRetries) {
                    return response
                }
                val delayMs = delaysMs.getOrElse(attempt) { 55000 }
                Logger.w("RetryUtil", "HTTP ${response.code()}, retry ${attempt + 1}/$maxRetries in ${delayMs}ms")
                response.errorBody()?.close()
                delay(delayMs)
                attempt++
            } catch (e: IOException) {
                if (attempt >= maxRetries) throw e
                val delayMs = delaysMs.getOrElse(attempt) { 55000 }
                Logger.w("RetryUtil", "IO error: ${e.message}, retry ${attempt + 1}/$maxRetries in ${delayMs}ms")
                delay(delayMs)
                attempt++
            }
        }
    }
}
