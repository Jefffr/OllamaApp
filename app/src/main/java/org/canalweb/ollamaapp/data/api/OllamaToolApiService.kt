package org.canalweb.ollamaapp.data.api

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

interface OllamaToolApiService {

    @POST("web_search")
    suspend fun webSearch(
        @Header("Authorization") authHeader: String,
        @Body request: WebSearchRequest
    ): Response<WebSearchResponse>

    @POST("web_fetch")
    suspend fun webFetch(
        @Header("Authorization") authHeader: String,
        @Body request: WebFetchRequest
    ): Response<WebFetchResponse>
}
