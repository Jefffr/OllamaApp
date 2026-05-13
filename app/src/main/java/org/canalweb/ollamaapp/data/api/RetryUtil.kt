package org.canalweb.ollamaapp.data.api

import org.canalweb.ollamaapp.utils.Logger
import kotlinx.coroutines.delay
import retrofit2.Response
import java.io.IOException

data class RetryState(
    val attempt: Int,
    val maxRetries: Int,
    val delayRemainingMs: Long
)

object RetryUtil {

    private val delaysMs = longArrayOf(1000, 2000, 3000, 5000, 8000, 13000, 21000, 34000, 55000)
    private val retryableCodes = setOf(429, 500, 502, 503, 504)

    private val noRetryMessages = listOf(
        "unable to resolve host",
        "no address associated with hostname",
        "network is unreachable",
        "no route to host",
        "software caused connection abort",
        "connection refused",
        "host unreachable"
    )

    suspend fun <T> withRetry(
        maxRetries: Int = 9,
        onRetry: suspend (RetryState) -> Unit = {},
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
                attempt = countdownRetry(onRetry, attempt, maxRetries, delayMs)
            } catch (e: IOException) {
                if (attempt >= maxRetries) throw e
                val msg = e.message?.lowercase() ?: ""
                if (noRetryMessages.any { msg.contains(it) }) throw e
                val delayMs = delaysMs.getOrElse(attempt) { 55000 }
                Logger.w("RetryUtil", "IO error: ${e.message}, retry ${attempt + 1}/$maxRetries in ${delayMs}ms")
                attempt = countdownRetry(onRetry, attempt, maxRetries, delayMs)
            }
        }
    }

    private suspend fun countdownRetry(
        onRetry: suspend (RetryState) -> Unit,
        attempt: Int,
        maxRetries: Int,
        totalDelayMs: Long
    ): Int {
        var remaining = totalDelayMs
        while (remaining > 0) {
            onRetry(RetryState(attempt + 1, maxRetries, remaining))
            val step = minOf(1000L, remaining)
            delay(step)
            remaining -= step
        }
        return attempt + 1
    }
}
