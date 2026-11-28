package com.dailyhub.app

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.time.LocalDate
import kotlin.math.abs

/**
 * Main menu with a card per game. Tapping a card opens that game full screen;
 * a small draggable back arrow returns to the menu. Every game keeps its own
 * WebView alive, so leaving and coming back never loses progress.
 * Long-press a card to reload that game.
 */
class MainActivity : Activity() {

    private val bg = Color.parseColor("#16161D")
    private val dim = Color.parseColor("#B8B5C8")

    private lateinit var prefs: SharedPreferences
    private lateinit var menuLayer: ScrollView
    private lateinit var gameLayer: FrameLayout
    private lateinit var webLayer: FrameLayout
    private lateinit var progress: ProgressBar
    private lateinit var backButton: TextView

    private val webViews = HashMap<String, WebView>()
    private val cardStatus = HashMap<String, TextView>()
    /** Day each web view last loaded its start page, so a new day gets a fresh puzzle. */
    private val loadedOn = HashMap<String, LocalDate>()
    private var current: Game? = null
    @Volatile private var adBlock = true // read from WebView's network thread

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("hub", MODE_PRIVATE)
        adBlock = prefs.getBoolean("adblock", true)
        CookieManager.getInstance().setAcceptCookie(true)

        val root = FrameLayout(this).apply { setBackgroundColor(bg) }

        // ---- game layer: web views + loading bar + floating back arrow ----
        gameLayer = FrameLayout(this).apply { visibility = View.GONE }
        webLayer = FrameLayout(this)
        gameLayer.addView(webLayer, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.GONE
        }
        gameLayer.addView(progress, FrameLayout.LayoutParams(MATCH_PARENT, dp(3), Gravity.TOP))
        backButton = createBackButton()
        gameLayer.addView(backButton, FrameLayout.LayoutParams(dp(38), dp(38)))
        root.addView(gameLayer, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        // ---- menu layer ----
        menuLayer = ScrollView(this).apply { isFillViewport = true }
        menuLayer.addView(buildMenu())
        root.addView(menuLayer, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        setContentView(root)
        // keep the arrow on screen after rotation / bars showing or hiding
        gameLayer.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> placeBackButton() }
        showMenu()
    }

    // ------------------------------------------------------------------ menu

    private fun buildMenu(): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(28), dp(16), dp(24))
        }
        col.addView(TextView(this).apply {
            text = "Daily Games"
            textSize = 28f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
        })
        col.addView(TextView(this).apply {
            text = "Tap to play · long-press to reload"
            textSize = 13f
            setTextColor(dim)
            setPadding(0, dp(4), 0, dp(20))
        })

        // two cards per row
        Games.ALL.chunked(2).forEach { pair ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            pair.forEach { game ->
                row.addView(buildCard(game), LinearLayout.LayoutParams(0, dp(150), 1f).apply {
                    setMargins(dp(6), dp(6), dp(6), dp(6))
                })
            }
            if (pair.size == 1) row.addView(View(this), LinearLayout.LayoutParams(0, dp(150), 1f).apply {
                setMargins(dp(6), dp(6), dp(6), dp(6))
            })
            col.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }

        // ad blocker on/off
        val toggle = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#26233A"))
            }
        }
        fun label() {
            toggle.text = if (adBlock) "🛡  Ad blocker: ON   (tap to turn off)" else "🛡  Ad blocker: OFF   (tap to turn on)"
            toggle.alpha = if (adBlock) 1f else 0.6f
        }
        label()
        toggle.setOnClickListener {
            adBlock = !adBlock
            prefs.edit().putBoolean("adblock", adBlock).apply()
            label()
            // reload already-open games so the change applies
            for (game in Games.ALL) webViews[game.id]?.let {
                it.clearCache(false)
                it.loadUrl(game.url)
            }
            Toast.makeText(this, if (adBlock) "Ads blocked" else "Ads allowed", Toast.LENGTH_SHORT).show()
        }
        col.addView(toggle, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            setMargins(dp(6), dp(18), dp(6), 0)
        })
        return col
    }

    private fun buildCard(game: Game): View {
        val accent = game.accent.toInt()
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(withAlpha(accent, 0xCC), withAlpha(accent, 0x44)),
            ).apply { cornerRadius = dp(18).toFloat() }
            isClickable = true
            setOnClickListener { openGame(game) }
            setOnLongClickListener {
                reload(game)
                true
            }
        }
        card.addView(TextView(this).apply {
            text = game.emoji
            textSize = 40f
            gravity = Gravity.CENTER
        })
        card.addView(TextView(this).apply {
            text = game.name
            textSize = 17f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, dp(2))
        })
        val status = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.WHITE)
            alpha = 0.85f
            gravity = Gravity.CENTER
        }
        cardStatus[game.id] = status
        card.addView(status)
        return card
    }

    private fun refreshCards() {
        val today = LocalDate.now().toString()
        for (game in Games.ALL) {
            val played = prefs.getString("played_${game.id}", null) == today
            cardStatus[game.id]?.text = if (played) "✓ Played today" else "Not played yet"
        }
    }

    private fun showMenu() {
        current?.let { webViews[it.id]?.onPause() }
        current = null
        gameLayer.visibility = View.GONE
        menuLayer.visibility = View.VISIBLE
        setFullScreen(false)
        refreshCards()
    }

    // ------------------------------------------------------------------ games

    private fun openGame(game: Game) {
        val today = LocalDate.now()
        val wv = webViews.getOrPut(game.id) {
            createWebView(game).also { webLayer.addView(it, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)) }
        }
        if (loadedOn[game.id] != today) {
            wv.loadUrl(game.url)
            loadedOn[game.id] = today
        }
        for (v in webViews.values) v.visibility = if (v === wv) View.VISIBLE else View.GONE
        wv.onResume()
        current = game
        progress.visibility = if (wv.progress in 1..99) View.VISIBLE else View.GONE

        menuLayer.visibility = View.GONE
        gameLayer.visibility = View.VISIBLE
        setFullScreen(true)
        prefs.edit().putString("played_${game.id}", today.toString()).apply()
    }

    private fun reload(game: Game) {
        webViews[game.id]?.let {
            it.loadUrl(game.url)
            loadedOn[game.id] = LocalDate.now()
        }
        Toast.makeText(this, "${game.name} reloaded", Toast.LENGTH_SHORT).show()
    }

    // ------------------------------------------------------------------ back arrow

    /** Small translucent arrow. Tap = back to menu, drag = move it out of the way. */
    @SuppressLint("ClickableViewAccessibility")
    private fun createBackButton(): TextView = TextView(this).apply {
        text = "←"
        textSize = 18f
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        alpha = 0.6f
        elevation = dp(4).toFloat()
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#AA000000"))
        }
        contentDescription = "Back to menu"

        val slop = ViewConfiguration.get(context).scaledTouchSlop
        var downX = 0f
        var downY = 0f
        var startX = 0f
        var startY = 0f
        var dragging = false
        setOnTouchListener { v, e ->
            val parent = v.parent as View
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY
                    startX = v.x; startY = v.y
                    dragging = false
                    v.alpha = 1f
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX
                    val dy = e.rawY - downY
                    if (!dragging && (abs(dx) > slop || abs(dy) > slop)) dragging = true
                    if (dragging) {
                        v.x = (startX + dx).coerceIn(0f, (parent.width - v.width).toFloat())
                        v.y = (startY + dy).coerceIn(0f, (parent.height - v.height).toFloat())
                    }
                }
                MotionEvent.ACTION_UP -> {
                    v.alpha = 0.6f
                    if (dragging) {
                        prefs.edit()
                            .putFloat("back_x", v.x / parent.width)
                            .putFloat("back_y", v.y / parent.height)
                            .apply()
                    } else {
                        v.performClick()
                        showMenu()
                    }
                }
                MotionEvent.ACTION_CANCEL -> v.alpha = 0.6f
            }
            true
        }
    }

    private fun placeBackButton() {
        val parent = backButton.parent as View
        if (parent.width == 0) return
        val fx = prefs.getFloat("back_x", -1f)
        val fy = prefs.getFloat("back_y", -1f)
        backButton.x = if (fx >= 0) fx * parent.width else dp(10).toFloat()
        backButton.y = if (fy >= 0) fy * parent.height else dp(10).toFloat()
        backButton.x = backButton.x.coerceIn(0f, (parent.width - backButton.width).toFloat().coerceAtLeast(0f))
        backButton.y = backButton.y.coerceIn(0f, (parent.height - backButton.height).toFloat().coerceAtLeast(0f))
    }

    // ------------------------------------------------------------------ full screen

    @Suppress("DEPRECATION")
    private fun setFullScreen(on: Boolean) {
        if (Build.VERSION.SDK_INT >= 30) {
            val c = window.insetsController ?: return
            if (on) {
                c.hide(WindowInsets.Type.systemBars())
                c.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                c.show(WindowInsets.Type.systemBars())
            }
        } else {
            window.decorView.systemUiVisibility = if (on) {
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_FULLSCREEN
            } else {
                View.SYSTEM_UI_FLAG_VISIBLE
            }
        }
        gameLayer.post { placeBackButton() }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && current != null) setFullScreen(true)
    }

    // ------------------------------------------------------------------ web view

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(game: Game): WebView = WebView(this).apply {
        setBackgroundColor(bg)
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true          // games keep streaks/progress in localStorage
            loadWithOverviewMode = true
            useWideViewPort = true
            mediaPlaybackRequiresUserGesture = false
            cacheMode = WebSettings.LOAD_DEFAULT
            setSupportMultipleWindows(false)  // target=_blank links open in the same view
            javaScriptCanOpenWindowsAutomatically = true
            // Look like normal Chrome rather than an embedded WebView; some sites treat "wv" differently.
            userAgentString = userAgentString.replace("; wv)", ")")
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

        webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                if (adBlock && !request.isForMainFrame && AdBlocker.isBlocked(request.url)) {
                    return AdBlocker.emptyResponse()
                }
                return null
            }

            override fun onPageCommitVisible(view: WebView, url: String) {
                if (adBlock) view.evaluateJavascript(AdBlocker.HIDE_JS, null)
            }

            override fun onPageFinished(view: WebView, url: String) {
                if (adBlock) view.evaluateJavascript(AdBlocker.HIDE_JS, null)
            }

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val uri = request.url
                return when (uri.scheme?.lowercase()) {
                    "http", "https" -> false // stay inside the app
                    "intent" -> {
                        try {
                            startActivity(Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME))
                        } catch (_: Exception) {
                        }
                        true
                    }
                    else -> { // mailto:, sms:, whatsapp:, etc. (e.g. "share your result")
                        openExternally(uri)
                        true
                    }
                }
            }
        }

        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                if (current?.id != game.id) return
                val bar = this@MainActivity.progress
                bar.progress = newProgress
                bar.visibility = if (newProgress < 100) View.VISIBLE else View.GONE
            }
        }
    }

    private fun openExternally(uri: Uri) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "No app can open this link", Toast.LENGTH_SHORT).show()
        }
    }

    // ------------------------------------------------------------------ lifecycle

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        val game = current
        val wv = game?.let { webViews[it.id] }
        when {
            wv != null && wv.canGoBack() -> wv.goBack()
            game != null -> showMenu()
            else -> super.onBackPressed()
        }
    }

    override fun onResume() {
        super.onResume()
        val game = current
        if (game != null) {
            webViews[game.id]?.onResume()
            // App left open overnight: refresh so today's puzzle shows up.
            if (loadedOn[game.id] != LocalDate.now()) openGame(game)
        } else {
            refreshCards()
        }
    }

    override fun onPause() {
        webViews.values.forEach { it.onPause() }
        CookieManager.getInstance().flush()
        super.onPause()
    }

    override fun onDestroy() {
        webViews.values.forEach { it.destroy() }
        webViews.clear()
        super.onDestroy()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun withAlpha(color: Int, alpha: Int) = (color and 0x00FFFFFF) or (alpha shl 24)
}
