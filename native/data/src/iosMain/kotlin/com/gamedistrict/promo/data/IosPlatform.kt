package com.gamedistrict.promo.data

import com.gamedistrict.promo.domain.HttpClient
import com.gamedistrict.promo.domain.KeyValueStore
import com.gamedistrict.promo.domain.Cancellable
import com.gamedistrict.promo.domain.MainQueue
import com.gamedistrict.promo.domain.InstalledApps
import com.gamedistrict.promo.domain.PromotedGame
import com.gamedistrict.promo.model.HttpResult
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSDate
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSMutableURLRequest
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSURLErrorDomain
import platform.Foundation.NSURLErrorTimedOut
import platform.Foundation.NSURLSession
import platform.Foundation.NSURLSessionConfiguration
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDefaults
import platform.Foundation.create
import platform.Foundation.dataTaskWithRequest
import platform.Foundation.setHTTPBody
import platform.Foundation.setHTTPMethod
import platform.Foundation.setValue
import platform.Foundation.timeIntervalSince1970
import platform.UIKit.UIApplication
import platform.darwin.DISPATCH_TIME_NOW
import platform.darwin.NSEC_PER_MSEC
import platform.darwin.dispatch_after
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_time

class IosMainQueue : MainQueue {
    override fun post(block: () -> Unit) = dispatch_async(dispatch_get_main_queue(), block)
    override fun postDelayed(delayMillis: Long, block: () -> Unit): Cancellable {
        var cancelled = false // only read and written on the main queue
        dispatch_after(dispatch_time(DISPATCH_TIME_NOW, delayMillis * NSEC_PER_MSEC.toLong()), dispatch_get_main_queue()) {
            if (!cancelled) block()
        }
        return Cancellable { cancelled = true }
    }
    // CLOCK_MONOTONIC keeps counting while the device sleeps; systemUptime does not (design §7).
    override fun nowMillis(): Long = (platform.posix.clock_gettime_nsec_np(platform.posix.CLOCK_MONOTONIC.convert()) / 1_000_000u).toLong()
}

/** NSURLSession with an ephemeral configuration (no cookies or URL cache on disk). */
class UrlSessionHttp(private val main: MainQueue) : HttpClient {
    private val session = NSURLSession.sessionWithConfiguration(NSURLSessionConfiguration.ephemeralSessionConfiguration)

    override fun postJson(url: String, json: String, timeoutSeconds: Int, maxBodyBytes: Int, done: (HttpResult) -> Unit) {
        val nsUrl = NSURL.URLWithString(url) ?: return main.post { done(HttpResult(false, 0, error = "bad url")) }
        val request = NSMutableURLRequest.requestWithURL(nsUrl).apply {
            setHTTPMethod("POST")
            setValue("application/json", forHTTPHeaderField = "Content-Type")
            setHTTPBody(json.encodeToByteArray().toNSData())
            setTimeoutInterval(timeoutSeconds.toDouble())
        }
        session.dataTaskWithRequest(request) { data, response, error ->
            val status = (response as? NSHTTPURLResponse)?.statusCode?.toInt() ?: 0
            val result = when {
                error != null -> HttpResult(false, 0, error = if (error.domain == NSURLErrorDomain && error.code == NSURLErrorTimedOut) "timeout" else error.localizedDescription)
                status !in 200..299 -> HttpResult(false, status, error = "HTTP $status")
                data != null && data.length.toLong() > maxBodyBytes -> HttpResult(false, status, error = "response too large")
                else -> HttpResult(true, status, data?.let { NSString.create(it, NSUTF8StringEncoding)?.toString() } ?: "")
            }
            main.post { done(result) }
        }.resume()
    }
}

class UserDefaultsStore : KeyValueStore {
    private val defaults = NSUserDefaults.standardUserDefaults
    override fun getString(key: String): String? = defaults.stringForKey(key)
    override fun setString(key: String, value: String) = defaults.setObject(value, forKey = key)
}

/** Needs each scheme in LSApplicationQueriesSchemes (the Unity post-build step adds them). Main thread only. */
class SchemeInstalledApps : InstalledApps {
    override fun installed(candidates: List<PromotedGame>): List<String> = candidates.mapNotNull { game ->
        val url = NSURL.URLWithString("${game.iosScheme}://") ?: return@mapNotNull null
        if (UIApplication.sharedApplication.canOpenURL(url)) game.packageName else null
    }
}

private fun ByteArray.toNSData(): NSData =
    if (isEmpty()) NSData() else usePinned { NSData.create(bytes = it.addressOf(0), length = size.toULong()) }

actual fun currentTimeMillis(): Long = (NSDate().timeIntervalSince1970 * 1000).toLong()
