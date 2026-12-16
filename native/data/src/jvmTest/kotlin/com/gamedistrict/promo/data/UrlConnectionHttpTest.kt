package com.gamedistrict.promo.data

import com.gamedistrict.promo.domain.Cancellable
import com.gamedistrict.promo.domain.MainQueue
import com.gamedistrict.promo.domain.ErrorReasons
import com.gamedistrict.promo.model.HttpResult
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Real sockets against a local JDK HTTP server: the same code runs on Android. */
class UrlConnectionHttpTest {
    private lateinit var server: HttpServer
    private var lastBody = ""
    private var lastContentType: String? = null
    private val base get() = "http://127.0.0.1:${server.address.port}"
    private val immediate = object : MainQueue {
        override fun post(block: () -> Unit) = block()
        override fun postDelayed(delayMillis: Long, block: () -> Unit) = Cancellable {}
        override fun nowMillis() = System.nanoTime() / 1_000_000
    }

    @BeforeTest fun start() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        fun route(path: String, status: Int, body: String, delayMs: Long = 0) = server.createContext(path) { ex ->
            lastBody = ex.requestBody.readBytes().decodeToString()
            lastContentType = ex.requestHeaders.getFirst("Content-Type")
            if (delayMs > 0) Thread.sleep(delayMs)
            val bytes = body.encodeToByteArray()
            ex.sendResponseHeaders(status, if (bytes.isEmpty()) -1 else bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        route("/ok", 200, """{"show":true}""")
        route("/missing", 404, "nope")
        route("/broken", 503, "down")
        route("/big", 200, "x".repeat(2000))
        route("/slow", 200, "{}", delayMs = 2500)
        server.start()
    }

    @AfterTest fun stop() = server.stop(0)

    private fun post(url: String, timeout: Int = 5, max: Int = 1024): HttpResult {
        var result: HttpResult? = null
        val latch = CountDownLatch(1)
        UrlConnectionHttp(immediate).postJson(url, """{"player":"玩家"}""", timeout, max) { result = it; latch.countDown() }
        assertTrue(latch.await(10, TimeUnit.SECONDS))
        return result!!
    }

    @Test fun postsJsonAndReadsBody() {
        val r = post("$base/ok")
        assertTrue(r.ok); assertEquals(200, r.status); assertEquals("""{"show":true}""", r.body)
        assertEquals("""{"player":"玩家"}""", lastBody)
        assertEquals("application/json", lastContentType)
    }

    @Test fun httpErrorsKeepTheStatus() {
        assertEquals("http_404", ErrorReasons.forFetch(post("$base/missing")))
        assertTrue(post("$base/missing").isPermanentFailure)
        assertEquals("http_503", ErrorReasons.forFetch(post("$base/broken")))
    }

    @Test fun oversizedBodyIsABadAnswer() {
        val r = post("$base/big", max = 1000)
        assertFalse(r.ok); assertEquals(ErrorReasons.BAD_ANSWER, ErrorReasons.forFetch(r))
    }

    @Test fun slowServerIsATimeout() = assertEquals(ErrorReasons.TIMEOUT, ErrorReasons.forFetch(post("$base/slow", timeout = 1)))

    @Test fun closedPortIsOffline() {
        val port = ServerSocket(0).use { it.localPort }
        assertEquals(ErrorReasons.OFFLINE, ErrorReasons.forFetch(post("http://127.0.0.1:$port/v1/promo")))
    }
}
