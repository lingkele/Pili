package com.pilil.app

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 路线 B：无 WebView、无 UiBridge，首页 / 动态 / 我的 / 设置 / 搜索 / 播放全部由 Compose 绘制，
 * 各页 LazyColumn 自身挂 hazeSource，顶栏/底栏玻璃采样 Compose 内容产生真折射。
 */
class MainActivity : ComponentActivity() {

    private var server: LocalServer? = null
    private var repo: HomeRepository? = null

    private var darkTheme by mutableStateOf(false)
    private var screen by mutableStateOf("home")
    private var returnScreen by mutableStateOf("me")
    private var homeTab by mutableIntStateOf(0)
    private var bottomTab by mutableIntStateOf(0)
    private var feedTab by mutableIntStateOf(0)
    private var bottomCollapsed by mutableStateOf(false)
    private var feedState by mutableStateOf(FeedState())
    private var dynamicState by mutableStateOf(DynamicState())
    private var meInfo by mutableStateOf(MeInfo(login = false))
    private var meAt = 0L
    private var searchQuery by mutableStateOf("")
    private var searchNonce by mutableIntStateOf(0)
    private var searchFocused by mutableStateOf(false)
    private var showLogin by mutableStateOf(false)
    private var toastText by mutableStateOf<String?>(null)
    private var playerBvid by mutableStateOf<String?>(null)
    private var playerBack by mutableStateOf("home")

    private val pageScrollTop = mutableIntStateOf(0)
    private val scrollEnergy = mutableFloatStateOf(0f)
    private val statusBarHeight = mutableIntStateOf(24)
    private val navBarHeight = mutableIntStateOf(0)

    private val uiHandler = Handler(Looper.getMainLooper())
    private var energyRunning = false
    private val energyDecay = object : Runnable {
        override fun run() {
            val next = scrollEnergy.floatValue * 0.84f
            if (next < 0.01f) {
                scrollEnergy.floatValue = 0f
                energyRunning = false
            } else {
                scrollEnergy.floatValue = next
                uiHandler.postDelayed(this, 16L)
            }
        }
    }
    private var scrollDownAccum = 0
    private var scrollUpAccum = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        AppStore.init(this)
        syncThemeFromStore()
        systemBars()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (screen in setOf("player", "settings", "search")) goBack() else finish()
            }
        })
        statusBarHeight.intValue = calcStatusBarDp()
        navBarHeight.intValue = calcNavBarDp()

        try {
            val localServer = LocalServer(this)
            server = localServer
            val port = localServer.start()
            repo = HomeRepository(port)
        } catch (_: Throwable) {
            // 即使本地服务启动失败也保留界面，由页面错误态提示重试
        }

        setContent {
            val hazeState = rememberHazeState()
            val repository = repo
            Box(Modifier.fillMaxSize()) {
                when (screen) {
                    "home" -> if (repository != null) {
                        HomeScreen(
                            repo = repository,
                            hazeState = hazeState,
                            dark = darkTheme,
                            tab = homeTab,
                            state = feedState,
                            statusBarHeightDp = statusBarHeight.intValue,
                            navBarHeightDp = navBarHeight.intValue,
                            onLoad = { tab, refresh -> load(tab, refresh) },
                            onLoadMore = { loadMore() },
                            onScroll = { topPx, dyPx -> onScroll(topPx, dyPx) },
                            onOpenVideo = { openPlayer(it) },
                        )
                    } else {
                        PlaceholderScreen("首页", darkTheme, statusBarHeight.intValue, hazeState)
                    }
                    "feed" -> if (repository != null) {
                        FeedScreen(
                            repo = repository,
                            hazeState = hazeState,
                            dark = darkTheme,
                            tab = FeedPills[feedTab].first,
                            state = dynamicState,
                            statusBarHeightDp = statusBarHeight.intValue,
                            navBarHeightDp = navBarHeight.intValue,
                            onLoad = { force -> loadDynamic(force) },
                            onLoadMore = { loadDynamicMore() },
                            onScroll = { topPx, dyPx -> onScroll(topPx, dyPx) },
                            onLogin = { showLogin = true },
                            onOpenVideo = { openPlayer(it) },
                        )
                    } else {
                        PlaceholderScreen("动态", darkTheme, statusBarHeight.intValue, hazeState)
                    }
                    "me" -> if (repository != null) {
                        MeScreen(
                            repo = repository,
                            hazeState = hazeState,
                            dark = darkTheme,
                            me = meInfo,
                            statusBarHeightDp = statusBarHeight.intValue,
                            navBarHeightDp = navBarHeight.intValue,
                            onScroll = { topPx, dyPx -> onScroll(topPx, dyPx) },
                            onLogin = { showLogin = true },
                            onLogout = { logout() },
                            onOpenSettings = { navigate("settings") },
                            onOpenVideo = { openPlayer(it) },
                            onToast = { toast(it) },
                        )
                    } else {
                        PlaceholderScreen("我的", darkTheme, statusBarHeight.intValue, hazeState)
                    }
                    "settings" -> SettingsScreen(
                        hazeState = hazeState,
                        dark = darkTheme,
                        statusBarHeightDp = statusBarHeight.intValue,
                        navBarHeightDp = navBarHeight.intValue,
                        loggedIn = meInfo.login,
                        onScroll = { topPx, dyPx -> onScroll(topPx, dyPx) },
                        onDarkChanged = { syncThemeFromStore(); systemBars() },
                        onToast = { toast(it) },
                        onLogout = { logout() },
                    )
                    "search" -> if (repository != null) {
                        SearchScreen(
                            repo = repository,
                            hazeState = hazeState,
                            dark = darkTheme,
                            query = searchQuery,
                            submitNonce = searchNonce,
                            statusBarHeightDp = statusBarHeight.intValue,
                            navBarHeightDp = navBarHeight.intValue,
                            onScroll = { topPx, dyPx -> onScroll(topPx, dyPx) },
                            onPickQuery = { q ->
                                searchQuery = q
                                searchFocused = true
                                searchNonce += 1
                            },
                            onToast = { toast(it) },
                            onOpenVideo = { openPlayer(it) },
                        )
                    } else {
                        PlaceholderScreen("搜索", darkTheme, statusBarHeight.intValue, hazeState)
                    }
                    "player" -> {
                        val id = playerBvid
                        val repository = repo
                        if (id != null && repository != null) {
                            PlayerScreen(
                                repo = repository,
                                bvid = id,
                                dark = darkTheme,
                                hazeState = hazeState,
                                statusBarHeightDp = statusBarHeight.intValue,
                                navBarHeightDp = navBarHeight.intValue,
                                onBack = { closePlayer() },
                                onOpenVideo = { openPlayer(it) },
                                onRequireLogin = { showLogin = true },
                                onToast = { toast(it) },
                                onFullscreenChange = { setPlayerFullscreen(it) },
                            )
                        } else {
                            PlaceholderScreen("播放", darkTheme, statusBarHeight.intValue, hazeState)
                        }
                    }
                }

                PiliLChrome(
                    hazeState = hazeState,
                    statusBarHeightDp = statusBarHeight.intValue,
                    navBarHeightDp = navBarHeight.intValue,
                    dark = darkTheme,
                    screen = screen,
                    homeTab = homeTab,
                    bottomTab = bottomTab,
                    feedTab = feedTab,
                    bottomCollapsed = bottomCollapsed,
                    pageScrollTop = pageScrollTop,
                    scrollEnergy = scrollEnergy,
                    searchQuery = searchQuery,
                    searchFocused = searchFocused,
                    onHomeTab = { index -> selectHomeTab(index) },
                    onFeedTab = { index ->
                        feedTab = index
                        bottomCollapsed = false
                        pageScrollTop.intValue = 0
                    },
                    onBottomTab = { index -> selectBottomTab(index) },
                    onSearch = { navigate("search") },
                    onSearchQuery = { q -> searchQuery = q },
                    onSearchSubmit = { q ->
                        searchQuery = q.trim()
                        if (searchQuery.isNotEmpty()) {
                            AppStore.rememberSearch(searchQuery)
                            searchNonce += 1
                        }
                    },
                    onSearchCancel = {
                        searchQuery = ""
                        navigate("home")
                    },
                    onOpenSettings = { navigate("settings") },
                    onComposePost = { toast("发布动态需要登录后授权，当前仅本地记录") },
                    onBack = { goBack() },
                )

                if (showLogin && repository != null) {
                    LoginSheet(
                        repo = repository,
                        dark = darkTheme,
                        onDismiss = { showLogin = false },
                        onLoggedIn = {
                            loadMe(true)
                            loadDynamic(true)
                            toast("登录成功")
                        },
                    )
                }

                val t = toastText
                if (t != null) {
                    LaunchedEffect(t) {
                        delay(1800L)
                        if (toastText == t) toastText = null
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = (navBarHeight.intValue + 84).dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (darkTheme) Color(0xE6222632) else Color(0xE6000000)),
                    ) {
                        Text(
                            t,
                            color = Color.White,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        )
                    }
                }
            }
        }
        load(0, false)
        loadMe(false)
    }

    override fun onDestroy() {
        repo?.shutdown()
        server?.stop()
        super.onDestroy()
    }

    private fun toast(msg: String) {
        toastText = msg
    }

    private fun navigate(target: String) {
        if (target == "settings") returnScreen = screen
        if (screen == target) return
        screen = target
        bottomTab = when (target) {
            "feed" -> 1
            "me" -> 2
            else -> 0
        }
        searchFocused = target == "search"
        bottomCollapsed = false
        pageScrollTop.intValue = 0
        scrollEnergy.floatValue = 0f
        when (target) {
            "feed" -> loadDynamic(false)
            "me" -> loadMe(false)
        }
    }

    private fun goBack() {
        when (screen) {
            "player" -> closePlayer()
            "settings" -> navigate(returnScreen)
            "search" -> {
                searchQuery = ""
                navigate("home")
            }
            else -> navigate("home")
        }
    }

    private fun openPlayer(bvid: String) {
        if (bvid.isEmpty()) return
        if (screen != "player") playerBack = screen
        playerBvid = bvid
        screen = "player"
        bottomCollapsed = false
        pageScrollTop.intValue = 0
        scrollEnergy.floatValue = 0f
    }

    private fun closePlayer() {
        setPlayerFullscreen(false)
        playerBvid = null
        val back = playerBack
        screen = back
        bottomTab = when (back) {
            "feed" -> 1
            "me" -> 2
            else -> 0
        }
        bottomCollapsed = false
        pageScrollTop.intValue = 0
        scrollEnergy.floatValue = 0f
        if (back == "feed") loadDynamic(false)
        if (back == "me") loadMe(false)
    }

    private fun setPlayerFullscreen(full: Boolean) {
        requestedOrientation = if (full) {
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        if (Build.VERSION.SDK_INT >= 30) {
            val controller = window.insetsController
            if (full) {
                controller?.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars() or WindowInsets.Type.systemBars())
            } else {
                controller?.show(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                systemBars()
            }
        }
    }

    private fun selectBottomTab(index: Int) {
        val target = listOf("home", "feed", "me")[index]
        if (screen == target) {
            val r = repo
            when (target) {
                "home" -> if (AppStore.tabClickRefresh) load(homeTab, true) else pageScrollTop.intValue = 0
                "feed" -> if (AppStore.tabClickRefresh) loadDynamic(true) else pageScrollTop.intValue = 0
                "me" -> loadMe(true)
            }
            if (r != null) bottomCollapsed = false
            return
        }
        navigate(target)
    }

    private fun selectHomeTab(index: Int) {
        if (index == homeTab && screen == "home") return
        homeTab = index
        screen = "home"
        bottomTab = 0
        bottomCollapsed = false
        pageScrollTop.intValue = 0
        scrollEnergy.floatValue = 0f
        load(index, false)
    }

    private fun load(tab: Int, refresh: Boolean) {
        if (!refresh && tab == feedState.tab && feedState.items.isNotEmpty() &&
            System.currentTimeMillis() - feedState.at < 60_000
        ) return
        val rids = listOf<String?>(null, "0", "181", "36")
        val rid = rids.getOrNull(tab)
        feedState = FeedState(
            tab = tab,
            loading = true,
            hasMore = rid == null,
            at = System.currentTimeMillis(),
        )
        val repository = repo ?: run {
            feedState = feedState.copy(loading = false, error = "本地服务未启动")
            return
        }
        if (rid == null) {
            repository.loadHome(0, refresh) { result -> applyLoad(tab, result, isMore = false) }
        } else {
            repository.loadRank(rid) { result -> applyLoad(tab, result, isMore = false) }
        }
    }

    private fun loadMore() {
        val cur = feedState
        if (cur.loading || cur.loadingMore || !cur.hasMore || cur.pages >= 10 || cur.error != null) return
        if (listOf<String?>(null, "0", "181", "36").getOrNull(cur.tab) != null) return
        val repository = repo ?: return
        feedState = cur.copy(loadingMore = true, moreError = null)
        repository.loadHome(cur.idx, false) { result -> applyLoad(cur.tab, result, isMore = true) }
    }

    private fun applyLoad(tab: Int, result: Result<HomePage>, isMore: Boolean) {
        if (tab != homeTab || screen != "home") return
        val cur = feedState
        result.onSuccess { page ->
            val seen = cur.items.map { it.bvid }.toSet()
            val fresh = page.items.filter { it.bvid !in seen }
            val merged = if (isMore) cur.items + fresh else page.items
            val nextPages = if (isMore) cur.pages + 1 else 1
            val canMore = listOf<String?>(null, "0", "181", "36").getOrNull(tab) == null &&
                nextPages < 10 && (if (isMore) fresh.size >= 4 else page.items.size >= 8)
            feedState = cur.copy(
                items = merged,
                idx = page.nextIdx,
                pages = nextPages,
                hasMore = canMore,
                loading = false,
                loadingMore = false,
                error = null,
                moreError = null,
                at = System.currentTimeMillis(),
            )
        }.onFailure { e ->
            feedState = if (isMore) {
                cur.copy(loadingMore = false, moreError = "加载更多失败，点此重试")
            } else {
                cur.copy(loading = false, error = e.message ?: "网络不太稳定，稍后再试", items = emptyList(), hasMore = false)
            }
        }
    }

    private fun loadDynamic(force: Boolean) {
        val now = System.currentTimeMillis()
        if (!force && dynamicState.login != null && now - dynamicState.at < 60_000) return
        dynamicState = DynamicState(loading = true, login = dynamicState.login, at = now)
        val repository = repo ?: run {
            dynamicState = DynamicState(login = false, error = "本地服务未启动", at = now)
            return
        }
        repository.loadFeed("") { result -> applyDynamic(result, isMore = false) }
    }

    private fun loadDynamicMore() {
        val cur = dynamicState
        if (cur.loading || cur.loadingMore || !cur.hasMore || cur.offset.isEmpty() ||
            cur.pages >= 10 || cur.error != null || cur.login != true
        ) return
        val repository = repo ?: return
        dynamicState = cur.copy(loadingMore = true, moreError = null)
        repository.loadFeed(cur.offset) { result -> applyDynamic(result, isMore = true) }
    }

    private fun applyDynamic(result: Result<FeedPage>, isMore: Boolean) {
        val cur = dynamicState
        result.onSuccess { page ->
            if (!page.login) {
                dynamicState = DynamicState(login = false, at = System.currentTimeMillis())
                return
            }
            if (!page.error.isNullOrEmpty() && page.items.isEmpty()) {
                dynamicState = if (isMore) cur.copy(loading = false, loadingMore = false, moreError = page.error)
                else DynamicState(login = true, error = page.error, at = System.currentTimeMillis())
                return
            }
            val seen = cur.items.map { it.id }.toSet()
            val fresh = page.items.filter { it.id !in seen }
            val merged = if (isMore) cur.items + fresh else page.items
            val nextPages = if (isMore) cur.pages + 1 else 1
            val canMore = page.hasMore && page.offset.isNotEmpty() && nextPages < 10 &&
                (if (isMore) fresh.isNotEmpty() else merged.isNotEmpty())
            dynamicState = cur.copy(
                login = true,
                items = merged,
                offset = page.offset,
                hasMore = canMore,
                loading = false,
                loadingMore = false,
                error = null,
                moreError = null,
                pages = nextPages,
                at = System.currentTimeMillis(),
            )
        }.onFailure { e ->
            dynamicState = if (isMore) {
                cur.copy(loadingMore = false, moreError = e.message ?: "加载更多失败")
            } else {
                cur.copy(loading = false, error = e.message ?: "网络不太稳定，稍后再试", items = emptyList(), hasMore = false)
            }
        }
    }

    private fun loadMe(force: Boolean) {
        if (!force && meInfo.login && System.currentTimeMillis() - meAt < 15_000) return
        val repository = repo ?: run {
            meInfo = MeInfo(login = false, error = "本地服务未启动")
            meAt = System.currentTimeMillis()
            return
        }
        repository.loadMe(force) { result ->
            meAt = System.currentTimeMillis()
            result.onSuccess { me ->
                meInfo = me
                if (me.login && me.mid > 0L) {
                    repository.loadUpstat(me.mid) { up ->
                        up.onSuccess { likes -> meInfo = meInfo.copy(likes = likes) }
                    }
                }
            }.onFailure { e ->
                meInfo = MeInfo(login = false, error = e.message)
            }
        }
    }

    private fun logout() {
        val repository = repo ?: return
        repository.logout {
            meInfo = MeInfo(login = false)
            meAt = 0L
            dynamicState = DynamicState()
            toast("已退出登录")
        }
    }

    private fun onScroll(topPx: Int, dyPx: Int) {
        val density = resources.displayMetrics.density.coerceAtLeast(1f)
        pageScrollTop.intValue = (topPx / density).roundToInt()
        val e = (abs(dyPx) / 90f).coerceIn(0f, 1f)
        if (e > scrollEnergy.floatValue) {
            scrollEnergy.floatValue = e
            if (!energyRunning) {
                energyRunning = true
                uiHandler.postDelayed(energyDecay, 16L)
            }
        }
        if (dyPx > 0) {
            scrollDownAccum += dyPx
            scrollUpAccum = 0
            if (scrollDownAccum > 140 && !bottomCollapsed) bottomCollapsed = true
        } else if (dyPx < 0) {
            scrollUpAccum -= dyPx
            scrollDownAccum = 0
            if (scrollUpAccum > 70 && bottomCollapsed) bottomCollapsed = false
        }
    }

    private fun syncThemeFromStore() {
        val systemDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        darkTheme = if (AppStore.followSystem) systemDark else AppStore.dark
    }

    private fun systemBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
            window.clearFlags(WindowManager.LayoutParams.FLAG_FORCE_NOT_FULLSCREEN)
            window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            window.statusBarColor = 0
            window.navigationBarColor = 0
            if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
            val controller = window.insetsController ?: return
            controller.show(WindowInsets.Type.statusBars())
            controller.show(WindowInsets.Type.navigationBars())
            val appearance = if (darkTheme) 0 else WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
            controller.setSystemBarsAppearance(
                appearance,
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
            )
        } else {
            window.statusBarColor = 0
            window.navigationBarColor = 0
            @Suppress("DEPRECATION")
            var flags = 1792
            if (!darkTheme) {
                flags = flags or 8192
                if (Build.VERSION.SDK_INT >= 26) flags = flags or 16
            }
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = flags
        }
    }

    private fun calcStatusBarDp(): Int {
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
        return if (px <= 0) 24 else maxOf(18, (px / resources.displayMetrics.density).roundToInt())
    }

    private fun calcNavBarDp(): Int {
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
        return maxOf(0, (px / resources.displayMetrics.density).roundToInt())
    }
}
