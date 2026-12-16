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

/**
 * One serial background queue for disk work (SRS FR-69a; design §7). [task] runs off the main thread,
 * then [onMain] runs on the main queue with its result. Test doubles may run both inline.
 */
interface WorkQueue {
    fun <T> submit(task: () -> T, onMain: (T) -> Unit)
}

/**
 * Files under the SDK's own folder (design §4). Names are relative paths such as `events.log` or
 * `images/ab12.img`; a name starting with `/` is an absolute path (only for the v0.1 import, FR-71).
 * Called only from [WorkQueue] tasks.
 */
interface FileStore {
    fun readText(name: String): String?
    /**
     * Writes a temporary file, then renames it over [name], so readers never see half a file.
     * Never throws: returns false when the write failed (disk full, no permission).
     */
    fun writeTextAtomic(name: String, text: String): Boolean
    /** Never throws: returns false when the append failed. */
    fun appendText(name: String, text: String): Boolean
    fun delete(name: String)
    fun exists(name: String): Boolean
    fun sizeOf(name: String): Long
    /** Absolute path of [name], for the host to load (icon file for Unity, creative for the container). */
    fun pathOf(name: String): String
}

/** Downloads [url] into the file [name] of the [FileStore]; [done] runs on the main queue with success. */
fun interface ImageDownloader {
    fun download(url: String, name: String, timeoutSeconds: Int, maxBytes: Long, done: (Boolean) -> Unit)
}

/** Reads an image file's pixel size without a full decode; null when it cannot be decoded (SRS FR-63). */
fun interface ImageProbe {
    fun size(name: String): Pair<Int, Int>?
}
