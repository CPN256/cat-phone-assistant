package com.catcpn.catphone

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors

/**
 * Online AI transport. The OpenAI key lives only on the server.
 * Local phone commands continue to work when this endpoint is unavailable.
 */
object CatBrainClient {
    private val executor = Executors.newSingleThreadExecutor()

    fun ask(message: String, callback: (String?, String?) -> Unit) {
        executor.execute {
            var connection: HttpURLConnection? = null
            try {
                val endpoint = BuildConfig.CAT_BRAIN_URL.trim()
                if (endpoint.isBlank()) {
                    callback(null, "CAT's online brain is not connected yet.")
                    return@execute
                }
                connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 10000
                    readTimeout = 35000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("Accept", "application/json")
                }
                val payload = JSONObject().put("message", message.take(2000)).toString()
                connection.outputStream.use { stream ->
                    stream.write(payload.toByteArray(StandardCharsets.UTF_8))
                }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
                val json = JSONObject(body.ifBlank { "{}" })
                if (code in 200..299) {
                    val answer = json.optString("reply").trim()
                    if (answer.isNotBlank()) callback(answer, null)
                    else callback(null, "CAT received an empty reply. Please try again.")
                } else {
                    callback(null, json.optString("error").ifBlank { "CAT's online brain is temporarily unavailable." })
                }
            } catch (_: Exception) {
                callback(null, "CAT is offline or cannot reach its online brain. Your built-in phone commands are still available.")
            } finally {
                connection?.disconnect()
            }
        }
    }
}
