package com.gamedistrict.promo.domain

import com.gamedistrict.promo.model.HttpResult

/** Platform ports, defined here and implemented in :data and by hosts. The core never touches a platform API directly; hosts and tests supply these (ADR-0001). */
interface HttpClient {
    /** Posts [json]; [done] runs on the main queue. Bodies over [maxBodyBytes] are an error with the HTTP status kept. */
    fun postJson(url: String, json: String, timeoutSeconds: Int, maxBodyBytes: Int, done: (HttpResult) -> Unit)
}

interface KeyValueStore {
    fun getString(key: String): String?
    fun setString(key: String, value: String)
}

fun interface Cancellable { fun cancel() }

/** The one thread all core state lives on (the platform main thread). Replaces coroutines in the thin profile. */
interface MainQueue {
    fun post(block: () -> Unit)
    fun postDelayed(delayMillis: Long, block: () -> Unit): Cancellable
    /** Monotonic milliseconds, for timeouts and session gaps. */
    fun nowMillis(): Long
}

/** Which promoted games are installed. Android asks PackageManager; iOS asks canOpenURL with each game's scheme. */
fun interface InstalledApps {
    fun installed(candidates: List<PromotedGame>): List<String>
}

data class PromotedGame(val packageName: String, val iosScheme: String)


/** What the store launcher needs from an item (SRS FR-51, FR-52). */
data class StoreTarget(val storeId: String, val storeUrl: String?, val appStoreId: Long)

/**
 * Opens the store page. [done] runs on the main queue with whether the store opened: on Android right
 * after the launch; on iOS when the in-app App Store sheet is dismissed (or failed to load).
 */
fun interface StoreLauncher {
    fun open(target: StoreTarget, done: (Boolean) -> Unit)
}
