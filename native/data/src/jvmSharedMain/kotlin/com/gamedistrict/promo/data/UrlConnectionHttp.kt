package com.gamedistrict.promo.data

import com.gamedistrict.promo.domain.HttpClient
import com.gamedistrict.promo.domain.MainQueue
import com.gamedistrict.promo.model.HttpResult
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.util.concurrent.Executors

/** HttpURLConnection on one background thread; results go back through [main]. No third-party client (ADR-0001). */
class UrlConnectionHttp(private val main: MainQueue) : HttpClient {
    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "gdpromo-http").apply { isDaemon = true } }

    override fun postJson(url: String, json: String, timeoutSeconds: Int, maxBodyBytes: Int, done: (HttpResult) -> Unit) {
        worker.execute {
            val result = call(url, json, timeoutSeconds, maxBodyBytes)
            main.post { done(result) }
        }
    }

    internal fun call(url: String, json: String, timeoutSeconds: Int, maxBodyBytes: Int): HttpResult {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = timeoutSeconds * 1000
                readTimeout = timeoutSeconds * 1000
                doOutput = true
                instanceFollowRedirects = false
                setRequestProperty("Content-Type", "application/json")
            }
            connection.outputStream.use { it.write(json.encodeToByteArray()) }
            val status = connection.responseCode
            if (status !in 200..299) {
                connection.errorStream?.close()
                return HttpResult(false, status, error = "HTTP $status")
            }
            val bytes = connection.inputStream.use { readCapped(it, maxBodyBytes) }
                ?: return HttpResult(false, status, error = "response too large")
            HttpResult(true, status, bytes.decodeToString())
        } catch (e: SocketTimeoutException) {
            HttpResult(false, 0, error = "timeout: ${e.message}")
        } catch (e: Exception) {
            HttpResult(false, 0, error = e.message ?: e.javaClass.simpleName)
        } finally {
            connection?.disconnect()
        }
    }

    private fun readCapped(input: InputStream, max: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val n = input.read(buf)
            if (n < 0) return out.toByteArray()
            if (out.size() + n > max) return null
            out.write(buf, 0, n)
        }
    }
}

actual fun currentTimeMillis(): Long = System.currentTimeMillis()
