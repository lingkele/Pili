package com.pilil.app

import android.annotation.SuppressLint
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import org.json.JSONObject
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.chrisbanes.haze.rememberHazeState
import kotlin.math.abs

class MainActivity : ComponentActivity() {

    private var server: LocalServer? = null
    private var web: WebView? = null
    private var root: FrameLayout? = null
    private var customView: View? = null
    private var customCallback: WebChromeClient.CustomViewCallback? = null

    private var whiteIcons = false
    private var navHidden by mutableStateOf(false)
    private var sbHidden by mutableStateOf(false)
    private var imeBottom = 0
    private var darkTheme by mutableStateOf(false)
    private var chromeScreen by mutableStateOf("home")
    private var chromeHomeTab by mutableStateOf("推荐")
    private var chromeFeedTab by mutableStateOf("all")
    private var searchQuery by mutableStateOf("")
    private var searchFocused by mutableStateOf(false)
    private var bottomCollapsed by mutableStateOf(false)
    private val pageScrollTop = mutableIntStateOf(0)
    // 滚动能量 0..1：由滚动增量驱动，快速滑动时顶栏玻璃触发色散（速度色散棱镜）
    private val scrollEnergy = mutableFloatStateOf(0f)
    private val uiHandler = Handler(Looper.getMainLooper())
    private val energyDecay = object : Runnable {
        override fun run() {
            val next = scrollEnergy.floatValue * 0.84f
            if (next < 0.01f) {
                scrollEnergy.floatValue = 0f
            } else {
                scrollEnergy.floatValue = next
                uiHandler.postDelayed(this, 16L)
            }
        }
    }
    private var scrollDownAccum = 0
    private var scrollUpAccum = 0

    private val statusBarHeight = mutableIntStateOf(24)
    private val contentTick = mutableIntStateOf(0)
    private val navBarHeight = mutableIntStateOf(0)

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        systemBars()

        setContent {
            val hazeState = rememberHazeState()
            PiliLGlassScreen(
                hazeState = hazeState,
                statusBarHeightDp = statusBarHeight.intValue,
                navBarHeightDp = navBarHeight.intValue,
                topGlassVisible = !sbHidden && chromeScreen in setOf("home", "feed", "me", "settings", "search"),
                bottomGlassVisible = !navHidden && chromeScreen in setOf("home", "feed", "me"),
                dark = darkTheme,
                chromeScreen = chromeScreen,
                chromeHomeTab = chromeHomeTab,
                chromeFeedTab = chromeFeedTab,
                searchQuery = searchQuery,
                searchFocused = searchFocused,
                onSearchQuery = { q ->
                    searchQuery = q
                    web?.evaluateJavascript("window.__piliSearchInput && window.__piliSearchInput(${JSONObject.quote(q)})", null)
                },
                onSearchSubmit = { q ->
                    web?.evaluateJavascript("window.__piliSearchSubmit && window.__piliSearchSubmit(${JSONObject.quote(q)})", null)
                },
                bottomCollapsed = bottomCollapsed,
                pageScrollTop = pageScrollTop,
                scrollEnergy = scrollEnergy,
                onAction = { script -> web?.evaluateJavascript(script, null) },
                onCreateContainer = { createContainer() },
            )
        }
    }

    private fun createContainer(): FrameLayout {
        val container = FrameLayout(this).apply {
            setBackgroundColor(android.graphics.Color.WHITE)
        }
        root = container
        val webView = WebView(this).apply {
            setBackgroundColor(android.graphics.Color.WHITE)
        }
        web = webView
        container.addView(webView, FrameLayout.LayoutParams(-1, -1))

        container.setOnApplyWindowInsetsListener { _, insets ->
            val ime = if (Build.VERSION.SDK_INT >= 30) {
                insets.getInsets(WindowInsets.Type.ime()).bottom
            } else 0
            applyImeInset(ime)
            insets
        }

        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.loadWithOverviewMode = false
        settings.useWideViewPort = true
        settings.setSupportZoom(false)
        settings.builtInZoomControls = false
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.cacheMode = WebSettings.LOAD_DEFAULT
        settings.textZoom = 100
        // 仅 debug 构建开放 WebView 远程调试，避免 release 包暴露本地接口与登录态
        WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                if (customView != null) {
                    callback.onCustomViewHidden()
                    return
                }
                customView = view
                customCallback = callback
                container.addView(view, FrameLayout.LayoutParams(-1, -1))
                webView.visibility = View.GONE
            }

            override fun onHideCustomView() {
                hideCustom()
            }

            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                contentTick.intValue++
            }
        }
        webView.addJavascriptInterface(UiBridge(), "PiliL")
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                contentTick.intValue++
            }
        }

        try {
            val localServer = LocalServer(this)
            server = localServer
            val port = localServer.start()
            webView.loadUrl("http://127.0.0.1:$port/")
        } catch (e: Exception) {
            webView.loadDataWithBaseURL(
                null,
                "<meta name=viewport content='width=device-width'><div style='font:15px/1.7 sans-serif;padding:28px;color:#1a1a1a'><h2>本地服务启动失败</h2><p>请把应用完全退出后重试。</p><pre style='white-space:pre-wrap;color:#656d76'>" +
                    escape(e.toString()) + "</pre></div>",
                "text/html", "utf-8", null
            )
        }
        return container
    }

    private fun applyImeInset(ime: Int) {
        if (ime == imeBottom) return
        imeBottom = ime
        val wv = web ?: return
        val lp = wv.layoutParams as? FrameLayout.LayoutParams ?: return
        if (lp.bottomMargin == ime) return
        lp.bottomMargin = ime
        wv.layoutParams = lp
    }

    private fun systemBars() {
        val window = window
        if (Build.VERSION.SDK_INT >= 28) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
            window.clearFlags(WindowManager.LayoutParams.FLAG_FORCE_NOT_FULLSCREEN)
            window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            window.statusBarColor = 0
            window.navigationBarColor = 0
            if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
            val controller = window.insetsController ?: return
            if (navHidden) {
                controller.hide(WindowInsets.Type.navigationBars())
                controller.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                controller.show(WindowInsets.Type.navigationBars())
            }
            if (sbHidden) {
                controller.hide(WindowInsets.Type.statusBars())
                controller.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                controller.show(WindowInsets.Type.statusBars())
            }
            controller.setSystemBarsAppearance(
                if (whiteIcons) 0 else WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
            )
            return
        }
        @Suppress("DEPRECATION")
        var flags = if (navHidden) 5890 else 1792
        if (sbHidden) flags = flags or 4100
        if (!whiteIcons) {
            flags = flags or 8192
            if (Build.VERSION.SDK_INT >= 26) flags = flags or 16
        }
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = flags
        window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
        window.clearFlags(WindowManager.LayoutParams.FLAG_FORCE_NOT_FULLSCREEN)
        window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        window.statusBarColor = 0
        window.navigationBarColor = 0
    }

    private fun hideCustom() {
        val view = customView ?: return
        root?.removeView(view)
        customView = null
        web?.visibility = View.VISIBLE
        customCallback?.onCustomViewHidden()
        customCallback = null
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (customView != null) {
            hideCustom()
            return
        }
        val wv = web
        if (wv == null) {
            super.onBackPressed()
            return
        }
        wv.evaluateJavascript(
            "(function(){try{return (window.__piliBack&&window.__piliBack())?'true':'false'}catch(e){return 'false'}})()",
            ValueCallback { result ->
                if (result == "\"true\"" || result == "true") return@ValueCallback
                val current = web
                if (current == null || !current.canGoBack()) finish() else current.goBack()
            }
        )
    }

    override fun onPause() {
        super.onPause()
        web?.onPause()
    }

    override fun onResume() {
        super.onResume()
        systemBars()
        web?.onResume()
    }

    override fun onDestroy() {
        uiHandler.removeCallbacks(energyDecay)
        server?.stop()
        web?.let {
            it.loadUrl("about:blank")
            it.destroy()
        }
        super.onDestroy()
    }

    inner class UiBridge {
        @JavascriptInterface
        fun setStatusBarIcons(white: Boolean) {
            whiteIcons = white
            runOnUiThread { systemBars() }
        }

        @JavascriptInterface
        fun setNavHidden(hidden: Boolean) {
            if (navHidden == hidden) return
            navHidden = hidden
            runOnUiThread { systemBars() }
        }

        @JavascriptInterface
        fun setStatusBarHidden(hidden: Boolean) {
            if (sbHidden == hidden) return
            sbHidden = hidden
            runOnUiThread { systemBars() }
        }

        @JavascriptInterface
        fun setThemeMode(dark: Boolean) {
            if (darkTheme == dark) return
            darkTheme = dark
        }

        @JavascriptInterface
        fun notifyContentChanged() {
            runOnUiThread { contentTick.intValue++ }
        }

        @JavascriptInterface
        fun setChromeState(screen: String, homeTab: String, feedTab: String) {
            runOnUiThread {
                val screenChanged = chromeScreen != screen
                if (screenChanged) {
                    bottomCollapsed = false
                    scrollDownAccum = 0
                    scrollUpAccum = 0
                }
                val tabChanged =
                    (homeTab.isNotEmpty() && homeTab != chromeHomeTab) ||
                        (feedTab.isNotEmpty() && feedTab != chromeFeedTab)
                if (screenChanged || tabChanged) pageScrollTop.intValue = 0
                chromeScreen = screen
                if (homeTab.isNotEmpty()) chromeHomeTab = homeTab
                if (feedTab.isNotEmpty()) chromeFeedTab = feedTab
            }
        }

        /** Web 侧搜索框内容变化（热词/历史/取消/清空）同步给 Compose 玻璃输入框 */
        @JavascriptInterface
        fun setSearchField(query: String, focused: Boolean) {
            runOnUiThread {
                if (searchQuery != query) searchQuery = query
                if (searchFocused != focused) searchFocused = focused
            }
        }

        /**
         * 底栏滚动收起（bdFun 规范）：向下滚动累计 6dp 收起，向上累计 6dp 展开。
         * dy 来自 WebView 的 scrollTop 增量（CSS px ≈ dp）。
         */
        @JavascriptInterface
        fun onScrollDelta(dy: Int) {
            if (dy == 0) return
            runOnUiThread {
                // 速度 -> 滚动能量（快滑接近 1），衰减交给 energyDecay
                val e = (abs(dy) / 28f).coerceIn(0f, 1f)
                if (e > scrollEnergy.floatValue) {
                    scrollEnergy.floatValue = e
                    uiHandler.removeCallbacks(energyDecay)
                    uiHandler.postDelayed(energyDecay, 16L)
                }
                if (dy > 0) {
                    scrollUpAccum = 0
                    if (bottomCollapsed) return@runOnUiThread
                    scrollDownAccum += dy
                    if (scrollDownAccum >= 6) {
                        bottomCollapsed = true
                        scrollDownAccum = 0
                    }
                } else {
                    scrollDownAccum = 0
                    if (!bottomCollapsed) return@runOnUiThread
                    scrollUpAccum += -dy
                    if (scrollUpAccum >= 6) {
                        bottomCollapsed = false
                        scrollUpAccum = 0
                    }
                }
            }
        }

        /** 设置页滚动进度（CSS px ≈ dp）：驱动 ProgressiveTopBar 的大/小标题切换 */
        @JavascriptInterface
        fun onScrollTop(y: Int) {
            val clamped = y.coerceAtLeast(0)
            runOnUiThread {
                if (chromeScreen != "home" && chromeScreen != "feed" &&
                    chromeScreen != "me" && chromeScreen != "settings"
                ) return@runOnUiThread
                if (pageScrollTop.intValue != clamped) pageScrollTop.intValue = clamped
            }
        }

        @JavascriptInterface
        fun imeHeight(): Int {
            return Math.round(imeBottom / resources.displayMetrics.density)
        }

        @JavascriptInterface
        fun navBarHeight(): Int {
            var px = 0
            try {
                val insets = window.decorView.rootWindowInsets
                if (insets != null) {
                    px = if (Build.VERSION.SDK_INT >= 30) {
                        insets.getInsets(WindowInsets.Type.navigationBars()).bottom
                    } else {
                        @Suppress("DEPRECATION")
                        insets.systemWindowInsetBottom
                    }
                }
            } catch (_: Throwable) {
                px = 0
            }
            if (px <= 0) {
                val id = resources.getIdentifier("navigation_bar_height", "dimen", "android")
                if (id > 0) px = resources.getDimensionPixelSize(id)
            }
            navBarHeight.intValue = Math.max(0, Math.round(px / resources.displayMetrics.density))
            return navBarHeight.intValue
        }

        @JavascriptInterface
        fun statusBarHeight(): Int {
            var px = 0
            try {
                val insets = window.decorView.rootWindowInsets
                if (insets != null) {
                    px = if (Build.VERSION.SDK_INT >= 30) {
                        insets.getInsets(WindowInsets.Type.statusBars()).top
                    } else {
                        @Suppress("DEPRECATION")
                        insets.systemWindowInsetTop
                    }
                }
            } catch (_: Throwable) {
                px = 0
            }
            if (px <= 0) {
                val id = resources.getIdentifier("status_bar_height", "dimen", "android")
                if (id > 0) px = resources.getDimensionPixelSize(id)
            }
            val dp = if (px <= 0) 24 else Math.max(18, Math.round(px / resources.displayMetrics.density))
            statusBarHeight.intValue = dp
            return dp
        }
    }

    private companion object {
        fun escape(s: String?): String =
            (s ?: "").replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    }
}
