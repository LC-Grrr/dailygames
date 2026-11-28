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
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import java.time.LocalDate

/**
 * One screen: the current game fills the screen, a tab bar sits at the bottom.
 * Every game has its own WebView that is kept alive, so switching tabs never
 * loses your progress. Tap a tab to switch, long-press it to reload that game.
 */
class MainActivity : Activity() {

    private val bg = Color.parseColor("#16161D")
    private val tabBg = Color.parseColor("#1E1B2E")
    private val dim = Color.parseColor("#8A8799")

    private lateinit var prefs: SharedPreferences
    private lateinit var container: FrameLayout
    private lateinit var progress: ProgressBar

    private val webViews = HashMap<String, WebView>()
    private val tabs = HashMap<String, TextView>()
    /** Day each web view last loaded its start page, so a new day gets a fresh puzzle. */
    private val loadedOn = HashMap<String, LocalDate>()
    private var current: Game? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("hub", MODE_PRIVATE)
        CookieManager.getInstance().setAcceptCookie(true)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }

        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.GONE
        }
        root.addView(progress, LinearLayout.LayoutParams(MATCH_PARENT, dp(3)))

        container = FrameLayout(this).apply { setBackgroundColor(bg) }
        root.addView(container, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))

        val tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(tabBg)
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        for (game in Games.ALL) {
            val tab = TextView(this).apply {
                gravity = Gravity.CENTER
                textSize = 11f
                setLines(2)
                setPadding(dp(2), dp(6), dp(2), dp(6))
                setOnClickListener { show(game) }
                setOnLongClickListener {
                    reload(game)
                    true
                }
            }
            tabs[game.id] = tab
            val lp = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
                setMargins(dp(3), 0, dp(3), 0)
            }
            tabBar.addView(tab, lp)
        }
        root.addView(tabBar, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        setContentView(root)

        val lastId = prefs.getString("last_game", null)
        show(Games.ALL.firstOrNull { it.id == lastId } ?: Games.ALL.first())
    }

    private fun show(game: Game) {
        val today = LocalDate.now()
        val wv = webViews.getOrPut(game.id) {
            createWebView(game).also { container.addView(it, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)) }
        }
        if (loadedOn[game.id] != today) {
            wv.loadUrl(game.url)
            loadedOn[game.id] = today
        }
        for (v in webViews.values) v.visibility = if (v === wv) View.VISIBLE else View.GONE
        current = game
        progress.visibility = if (wv.progress in 1..99) View.VISIBLE else View.GONE

        prefs.edit()
            .putString("last_game", game.id)
            .putString("played_${game.id}", today.toString())
            .apply()
        refreshTabs()
    }

    private fun reload(game: Game) {
        val wv = webViews[game.id]
        if (wv == null) {
            show(game)
            return
        }
        wv.loadUrl(game.url)
        loadedOn[game.id] = LocalDate.now()
        if (current?.id != game.id) show(game)
        Toast.makeText(this, "Reloading ${game.name}", Toast.LENGTH_SHORT).show()
    }

    private fun refreshTabs() {
        val today = LocalDate.now().toString()
        for (game in Games.ALL) {
            val tab = tabs[game.id] ?: continue
            val selected = game.id == current?.id
            val played = prefs.getString("played_${game.id}", null) == today
            tab.text = "${game.emoji}\n${game.name}${if (played) " ✓" else ""}"
            tab.setTextColor(if (selected) Color.WHITE else dim)
            tab.setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
            tab.background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(if (selected) withAlpha(game.accent.toInt(), 0x55) else Color.TRANSPARENT)
                if (selected) setStroke(dp(1), game.accent.toInt())
            }
        }
    }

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
            setSupportMultipleWindows(false)  // target=_blank links open in the same tab
            javaScriptCanOpenWindowsAutomatically = true
            // Look like normal Chrome rather than an embedded WebView; some sites treat "wv" differently.
            userAgentString = userAgentString.replace("; wv)", ")")
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

        webViewClient = object : WebViewClient() {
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

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        val wv = current?.let { webViews[it.id] }
        if (wv != null && wv.canGoBack()) wv.goBack() else super.onBackPressed()
    }

    override fun onResume() {
        super.onResume()
        webViews.values.forEach { it.onResume() }
        // App left open overnight: refresh the visible game so today's puzzle shows up.
        current?.let { if (loadedOn[it.id] != LocalDate.now()) show(it) else refreshTabs() }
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
