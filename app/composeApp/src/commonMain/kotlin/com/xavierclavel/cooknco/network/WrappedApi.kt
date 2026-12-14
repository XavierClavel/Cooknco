package com.xavierclavel.cooknco.network

import com.xavierclavel.cooknco.network.dto.WrappedInfo
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.readRawBytes
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess

/**
 * `GET /wrapped` and its share card. Free for every account: the year in review is the one
 * thing everybody gets to share.
 */
class WrappedApi(private val client: HttpClient) {

    private val base = "${ApiClient.BASE_URL}/wrapped"

    /** The open edition, or null when none is (a 404 outside the window is not an error). */
    suspend fun current(token: String): WrappedInfo? {
        val response = client.get(base) { bearerAuth(token) }
        if (response.status == HttpStatusCode.NotFound) return null
        if (!response.status.isSuccess()) throw ApiException(response.status, response.bodyAsText())
        return response.body()
    }

    /** The summary card, printed by the backend as a PNG in [locale]. */
    suspend fun card(token: String, locale: String): ByteArray {
        val response = client.get("$base/card.png") {
            bearerAuth(token)
            parameter("locale", locale)
        }
        if (!response.status.isSuccess()) throw ApiException(response.status, response.bodyAsText())
        return response.readRawBytes()
    }
}
