package com.gamedistrict.promo

import android.app.Activity
import android.app.Application
import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import com.gamedistrict.promo.domain.ErrorReasons
import com.gamedistrict.promo.domain.StoreLauncher
import com.gamedistrict.promo.domain.StoreLinks
import com.gamedistrict.promo.domain.StoreTarget
import org.json.JSONObject
import java.lang.ref.WeakReference
import java.util.concurrent.Executors

/**
 * Tracks the visible Activity and app foreground/background with a started-activity count
 * (design §7; no AndroidX, NFR-07). One per process.
 */
internal object ActivityTracker : Application.ActivityLifecycleCallbacks {
    private var registered = false
    // A set, not a counter: the Activity that created the core is seeded, then may also report onStart.
    private val started = HashSet<Int>()
    private var current: WeakReference<Activity>? = null
    private val cores = ArrayList<WeakReference<GDPromoCore>>()
    private val destroyListeners = ArrayList<WeakReference<(Activity) -> Unit>>() // weak: a container is never kept alive here

    val activity: Activity? get() = current?.get()?.takeIf { !it.isFinishing && !isDestroyed(it) }

    /** [seed] is the Activity the host called from: it is already visible, so it counts as started. */
    fun attach(context: Context, core: GDPromoCore, seed: Activity?) {
        if (!registered) {
            (context.applicationContext as? Application)?.registerActivityLifecycleCallbacks(this)
            registered = true
            if (seed != null) { current = WeakReference(seed); started += System.identityHashCode(seed) }
        } else if (seed != null && current?.get() == null) {
            current = WeakReference(seed)
        }
        cores.removeAll { it.get() == null }
        cores += WeakReference(core)
    }

    /** The caller keeps [listener] referenced for as long as it wants the calls. */
    fun onDestroyed(listener: (Activity) -> Unit) {
        destroyListeners.removeAll { it.get() == null }
        destroyListeners += WeakReference(listener)
    }

    override fun onActivityStarted(activity: Activity) {
        current = WeakReference(activity)
        val wasEmpty = started.isEmpty()
        started += System.identityHashCode(activity)
        if (wasEmpty) each { it.onForeground() }
    }

    override fun onActivityResumed(activity: Activity) { current = WeakReference(activity) }

    override fun onActivityStopped(activity: Activity) {
        if (!started.remove(System.identityHashCode(activity))) return
        if (started.isEmpty() && !activity.isChangingConfigurations) each { it.onBackground() }
    }

    override fun onActivityDestroyed(activity: Activity) {
        destroyListeners.mapNotNull { it.get() }.forEach { it(activity) }
        started -= System.identityHashCode(activity)
        if (current?.get() === activity) current = null
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
    override fun onActivityPaused(activity: Activity) {}
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}

    private fun each(block: (GDPromoCore) -> Unit) = cores.mapNotNull { it.get() }.forEach(block)
    private fun isDestroyed(a: Activity) = Build.VERSION.SDK_INT >= 17 && a.isDestroyed
}

/** Play app, then the Play web page (SRS FR-51); reports whether anything opened (FR-53). */
internal class PlayStoreLauncher(private val appContext: Context) : StoreLauncher {
    override fun open(target: StoreTarget, done: (Boolean) -> Unit) {
        val context: Context = ActivityTracker.activity ?: appContext
        for (link in StoreLinks.android(target)) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link))
            if (link.startsWith("market:")) intent.setPackage("com.android.vending")
            if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
                return done(true)
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            }
        }
        done(false)
    }
}

/**
 * The full-screen container (SRS FR-40–FR-45; ADR-0003): a full-screen Dialog on the current Activity.
 * The creative is decoded off the main thread, scaled to the screen; the Dialog opens only once it is ready.
 */
internal class PromoContainer(private val core: GDPromoCore) : GDPromoRenderer {
    private val main = Handler(Looper.getMainLooper())
    private val decoder = Executors.newSingleThreadExecutor { r -> Thread(r, "gdpromo-decode").apply { isDaemon = true } }
    private var dialog: Dialog? = null
    private var owner: WeakReference<Activity>? = null
    private var token = 0
    private var waiting = false

    private val onActivityDestroyed: (Activity) -> Unit = { activity -> if (owner?.get() === activity) dialog?.dismiss() }

    init {
        ActivityTracker.onDestroyed(onActivityDestroyed)
    }

    override fun showPromo(promoJson: String) {
        val p = try { JSONObject(promoJson) } catch (_: Exception) { return fail(ErrorReasons.BAD_ANSWER) }
        val activity = ActivityTracker.activity ?: return fail("no_activity")
        val path = p.optString("creative_path", "")
        if (path.isEmpty()) return fail(ErrorReasons.MISSING_IMAGES)
        val t = ++token
        waiting = true
        val metrics = activity.resources.displayMetrics
        val target = maxOf(metrics.widthPixels, metrics.heightPixels)
        decoder.execute {
            val bitmap = decode(path, target)
            main.post {
                if (t != token) { bitmap?.recycle(); return@post }
                waiting = false
                val a = ActivityTracker.activity
                when {
                    bitmap == null -> core.promoShowFailed(ErrorReasons.MISSING_IMAGES)
                    a == null -> { bitmap.recycle(); core.promoShowFailed("no_activity") }
                    else -> open(a, p, bitmap)
                }
            }
        }
    }

    private fun fail(reason: String) = core.promoShowFailed(reason)

    override fun dismissPromo(reason: String) {
        val d = dialog
        if (d != null) { d.dismiss(); return }
        if (waiting) { token++; waiting = false; core.promoDismissed() } // still decoding: nothing on screen
    }

    private fun open(activity: Activity, p: JSONObject, bitmap: Bitmap) {
        val d = Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val closeDelay = p.optLong("close_delay_ms", 0)
        var closeAt = Long.MAX_VALUE // set when the dialog shows, the moment the core starts its own count (FR-43)
        fun dp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), activity.resources.displayMetrics).toInt()

        val root = FrameLayout(activity).apply { setBackgroundColor(Color.BLACK) }
        val image = ImageView(activity).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER // whole creative, never stretched (FR-41)
            setImageBitmap(bitmap)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        root.addView(image, FrameLayout.LayoutParams(-1, -1))

        val close = TextView(activity).apply {
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x99000000.toInt()) }
            setOnClickListener { core.closeRequested("close") }
        }
        root.addView(close, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP or Gravity.END).apply { setMargins(dp(12), dp(12), dp(12), dp(12)) })

        val name = p.optString("name", "")
        val install = Button(activity).apply {
            text = "Install"
            contentDescription = if (name.isEmpty()) "Install" else "Install $name"
            minHeight = dp(48)
            setOnClickListener { core.installTapped() }
        }
        root.addView(install, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(32) })

        // Safe areas (FR-44): keep the controls clear of cutouts and system bars.
        if (Build.VERSION.SDK_INT >= 20) {
            root.setOnApplyWindowInsetsListener { v, insets ->
                v.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop, insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
                insets
            }
        }

        // Countdown, then Close (FR-43). Uptime keeps counting through a rotation.
        val tick = object : Runnable {
            override fun run() {
                val left = closeAt - SystemClock.uptimeMillis()
                if (left > 0) {
                    val seconds = ((left + 999) / 1000).toInt()
                    close.text = seconds.toString()
                    close.contentDescription = "Close available in $seconds seconds"
                    main.postDelayed(this, minOf(left, 250))
                } else {
                    close.text = "✕"
                    close.contentDescription = "Close"
                }
            }
        }
        close.text = ((closeDelay + 999) / 1000).toString()

        d.setContentView(root)
        d.setCancelable(false)
        d.setOnKeyListener { _, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) core.closeRequested("back")
            keyCode == KeyEvent.KEYCODE_BACK // consumed: back never reaches the game (FR-43)
        }
        // Apps targeting API 33+ with predictive back get back here, not as a key event.
        if (Build.VERSION.SDK_INT >= 33) {
            d.onBackInvokedDispatcher.registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT) {
                core.closeRequested("back")
            }
        }
        d.window?.let { w ->
            w.setLayout(-1, -1)
            w.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            if (Build.VERSION.SDK_INT >= 28) w.attributes = w.attributes.apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
        }
        d.setOnShowListener {
            closeAt = SystemClock.uptimeMillis() + closeDelay
            tick.run()
            core.promoShown()
        }
        d.setOnDismissListener {
            main.removeCallbacks(tick)
            if (dialog === d) { dialog = null; owner = null }
            core.promoDismissed()
        }
        dialog = d
        owner = WeakReference(activity)
        try {
            d.show()
        } catch (e: RuntimeException) { // window token gone (Activity finishing)
            dialog = null; owner = null
            core.promoShowFailed("present_blocked")
        }
    }

    private fun decode(path: String, maxSide: Int): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) null
        else {
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        }
    } catch (_: OutOfMemoryError) {
        null
    }
}
