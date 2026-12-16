package com.gamedistrict.promo

import com.gamedistrict.promo.domain.Cancellable
import com.gamedistrict.promo.domain.HttpClient
import com.gamedistrict.promo.domain.KeyValueStore
import com.gamedistrict.promo.domain.MainQueue
import com.gamedistrict.promo.domain.StoreLauncher
import com.gamedistrict.promo.domain.StoreTarget
import com.gamedistrict.promo.model.HttpResult

internal class MemoryStore : KeyValueStore {
    val values = HashMap<String, String>()
    override fun getString(key: String) = values[key]
    override fun setString(key: String, value: String) { values[key] = value }
}

/** Virtual time: nothing runs until [advance]. */
internal class ManualQueue : MainQueue {
    var now = 0L
    private val tasks = ArrayList<Triple<Long, Int, () -> Unit>>()
    private var seq = 0
    override fun post(block: () -> Unit) { postDelayed(0, block) }
    override fun postDelayed(delayMillis: Long, block: () -> Unit): Cancellable {
        val t = Triple(now + delayMillis, seq++, block); tasks += t
        return Cancellable { tasks.remove(t) }
    }
    override fun nowMillis() = now
    fun advance(ms: Long) {
        val end = now + ms
        while (true) {
            val next = tasks.filter { it.first <= end }.minWithOrNull(compareBy({ it.first }, { it.second })) ?: break
            tasks.remove(next); now = next.first; next.third()
        }
        now = end
    }
    fun pendingDelays() = tasks.map { it.first - now }.sorted()
}

internal class FakeHttp : HttpClient {
    val requests = ArrayList<Pair<String, String>>()
    private val waiting = ArrayList<(HttpResult) -> Unit>()
    override fun postJson(url: String, json: String, timeoutSeconds: Int, maxBodyBytes: Int, done: (HttpResult) -> Unit) {
        requests += url to json; waiting += done
    }
    fun reply(result: HttpResult) = waiting.removeAt(0)(result)
    fun replyOk(body: String) = reply(HttpResult(true, 200, body))
    val pending get() = waiting.size
}

internal class FakeStore : StoreLauncher {
    val opened = ArrayList<StoreTarget>()
    private val waiting = ArrayList<(Boolean) -> Unit>()
    override fun open(target: StoreTarget, done: (Boolean) -> Unit) { opened += target; waiting += done }
    fun finish(ok: Boolean) = waiting.removeAt(0)(ok)
}

internal class Recorder : GDPromoListener, GDPromoRenderer {
    val messages = ArrayList<String>()
    val shown = ArrayList<String>()
    val dismissed = ArrayList<String>()
    override fun onMessage(messageJson: String) { messages += messageJson }
    override fun showPromo(promoJson: String) { shown += promoJson }
    override fun dismissPromo(reason: String) { dismissed += reason }
    fun ofType(type: String) = messages.filter { it.contains("\"type\":\"$type\"") }
    val lastState get() = ofType("state").last()
}

internal const val PLAYER = "6f1c2b7e-1a2b-4c3d-8e9f-0123456789ab"
internal const val GAMES = """[{"package":"com.example.game1","ios_scheme":"gdgame1"},{"package":"com.example.game2","ios_scheme":"gdgame2"}]"""

internal fun item(id: Int, pkg: String, format: String? = null, kind: String = "still") =
    """{"id":$id,"store_id":"$pkg",${format?.let { "\"format\":\"$it\"," } ?: ""}"icon_url":"https://cdn.example.com/i$id.png","creatives":[{"url":"https://cdn.example.com/c$id.jpg","kind":"$kind"}]}"""

internal fun answer(
    enabled: Boolean = true, iconAfter: Int = 3, refresh: Int = 300, cap: Int = 1, closeDelay: Double = 3.0,
    items: String = item(1, "com.example.game1") + "," + item(2, "com.example.game2"),
    extra: String = "",
) = """{"show":true,"refresh_seconds":$refresh,"retry_seconds":60,$extra"config":{"enabled":$enabled,"icon_after_level":$iconAfter,
       "close_delay_seconds":$closeDelay,"max_fullscreen_per_session":$cap,
       "experiment":{"id":"icon_position_test","variants":[{"name":"control","weight":50,"icon_position":"top_right"},{"name":"left","weight":50,"icon_position":"top_left"}]}},
       "items":[$items]}"""
