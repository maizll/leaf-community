package com.maizll.leafcommunity.ui.nav

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.maizll.leafcommunity.R
import com.maizll.leafcommunity.ui.profile.McmProfileChrome
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.McmToastHost
import com.maizll.leafcommunity.ui.common.rememberMcmToastState
import com.maizll.leafcommunity.ui.forum.ForumScreen
import com.maizll.leafcommunity.ui.home.HomeScreen
import com.maizll.leafcommunity.ui.message.MessageScreen
import com.maizll.leafcommunity.ui.message.MessageUnread
import com.maizll.leafcommunity.ui.profile.ProfileScreen
import com.maizll.leafcommunity.ui.publish.PublishScreen
import com.maizll.leafcommunity.ui.shop.openShopCart
import com.maizll.leafcommunity.ui.shop.ShopScreen
import com.maizll.leafcommunity.data.ReaderPrefs
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmSize
import com.maizll.leafcommunity.ui.theme.McmSpace

/**
 * 应用根导航壳：底部 4 tab（首页 / 商城 / 消息 / 我的，左右各 2 个对称）+ 中间悬浮「+」
 * + 全屏 overlay 栈 + Toast 宿主。论坛不再是一级 tab，由首页顶部「论坛」入口以全屏子页打开。
 *
 * 一级页面映射（各页面任务只替换自己包里 Screen 的实现，不碰本文件）：
 *  首页 -> ui/home/HomeScreen.kt
 *  商城 -> ui/shop/ShopScreen.kt
 *  消息 -> ui/message/MessageScreen.kt
 *  我的 -> ui/profile/ProfileScreen.kt
 *  论坛 -> ui/forum/ForumScreen.kt（首页顶部「论坛」入口 push 的全屏子页；FORUM 分支保留）
 *  发布 -> ui/publish/PublishScreen.kt（由「+」打开；当前占位）
 */
@Composable
fun McmApp() {
    val navigator = remember { McmNavigator() }
    val toast = rememberMcmToastState()
    val session by Session.state.collectAsState()
    val unreadCount by MessageUnread.count.collectAsState()
    val cfg by AppConfig.state.collectAsState()
    val night by ReaderPrefs.night.collectAsState()
    LaunchedEffect(night) { McmColors.dark = night }
    val context = LocalContext.current
    val view = LocalView.current
    val activity = context as? Activity
    val immersiveMe = navigator.overlay == null && navigator.tab == BottomTab.ME
    val profileBarSolid = McmProfileChrome.topBarSolid
    // 我的页沉浸顶栏：进入 ME tab 时窗口切到 edge-to-edge + 透明状态栏；离开恢复
    DisposableEffect(immersiveMe) {
        val w = activity?.window
        if (immersiveMe && w != null) {
            WindowCompat.setDecorFitsSystemWindows(w, false)
            w.statusBarColor = android.graphics.Color.TRANSPARENT
            WindowInsetsControllerCompat(w, view).isAppearanceLightStatusBars = false
        } else if (w != null) {
            WindowCompat.setDecorFitsSystemWindows(w, true)
            w.statusBarColor = ContextCompat.getColor(context, R.color.mcm_bg)
            WindowInsetsControllerCompat(w, view).isAppearanceLightStatusBars = true
        }
        onDispose {
            val win = activity?.window
            if (immersiveMe && win != null) {
                WindowCompat.setDecorFitsSystemWindows(win, true)
                win.statusBarColor = ContextCompat.getColor(context, R.color.mcm_bg)
                WindowInsetsControllerCompat(win, view).isAppearanceLightStatusBars = true
            }
        }
    }
    LaunchedEffect(immersiveMe, profileBarSolid, McmColors.dark) {
        val w = activity?.window
        if (immersiveMe && w != null) {
            // 纸色实底上：浅色主题用深色图标、深色主题用浅色图标；封面上始终白字
            WindowInsetsControllerCompat(w, view).isAppearanceLightStatusBars =
                profileBarSolid && !McmColors.dark
        }
    }
    var splash by remember { mutableStateOf<com.maizll.leafcommunity.data.api.SplashAdInfo?>(null) }
    var splashVisible by remember { mutableStateOf(false) }
    var splashLeft by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        splash = runCatching { com.maizll.leafcommunity.data.api.SplashApi.get() }.getOrNull()
        val s = splash
        if (s != null && s.on && s.img.isNotBlank()) {
            splashLeft = s.secs
            splashVisible = true
        }
    }
    LaunchedEffect(splashVisible, splashLeft) {
        if (!splashVisible || splashLeft <= 0) return@LaunchedEffect
        delay(1000)
        splashLeft -= 1
        if (splashLeft <= 0) splashVisible = false
    }

    // 底部导航 DIY：后台配置顺序/显示/改名；未知 key 忽略，少于 2 个回退默认四项
    val diyTabs = cfg.bottomTabs.mapNotNull { c ->
        BottomTab.values().firstOrNull { it.key == c.key }?.let { t -> t to c.label.ifBlank { t.label } }
    }.distinctBy { it.first }
    val tabOrder = if (diyTabs.size >= 2) diyTabs.map { it.first }
        else listOf(BottomTab.HOME, BottomTab.SHOP, BottomTab.MESSAGE, BottomTab.ME)
    val tabLabels = diyTabs.toMap()
    // 当前 tab 被后台隐藏时回到第一个可见 tab
    LaunchedEffect(tabOrder) {
        if (navigator.tab !in tabOrder) navigator.switchTab(tabOrder.first())
    }

    // 启动（登录态恢复完成）/ 登录态切换：拉一次总未读；游客清零不显示角标
    LaunchedEffect(session.user?.id) {
        if (session.user == null) MessageUnread.clear() else MessageUnread.refresh()
    }
    // 切到消息 tab 时刷新一次未读角标
    LaunchedEffect(navigator.tab) {
        if (navigator.tab == BottomTab.MESSAGE && session.user != null) {
            MessageUnread.refresh()
        }
    }

    CompositionLocalProvider(
        LocalMcmNavigator provides navigator,
        LocalMcmToast provides toast,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(McmColors.bg),
        ) {
            val overlay = navigator.overlay
            if (overlay != null) {
                BackHandler { navigator.back() }
                Scaffold(
                    containerColor = McmColors.bg,
                    // 自带顶栏的全屏页（短视频/短剧）自己处理状态栏，壳层不再补留白
                    contentWindowInsets = if (overlay.ownTopBar) WindowInsets(0, 0, 0, 0) else ScaffoldDefaults.contentWindowInsets,
                    topBar = {
                        if (!overlay.ownTopBar) {
                            McmTopBar(
                                title = overlay.title,
                                onBack = { navigator.back() },
                            )
                        }
                    },
                ) { padding ->
                    Box(
                        modifier = Modifier
                            .padding(padding)
                            .fillMaxSize(),
                    ) {
                        overlay.content(navigator)
                    }
                }
            } else {
                BackHandler(enabled = false) { }
                Scaffold(
                    containerColor = if (navigator.tab == BottomTab.MESSAGE) McmColors.bg2 else McmColors.bg,
                    // 我的页沉浸：内容铺到状态栏下，由 ProfileXhs 自绘顶栏
                    contentWindowInsets = if (navigator.tab == BottomTab.ME) WindowInsets(0, 0, 0, 0) else ScaffoldDefaults.contentWindowInsets,
                    topBar = {
                        /* 首页用自己的频道条；我的页用 ProfileXhs 自绘沉浸顶栏；其余 tab 用通用顶栏。 */
                        if (navigator.tab != BottomTab.HOME && navigator.tab != BottomTab.ME) {
                            // 商城：顶栏右侧只放购物车图标；「我的订单」入口在商城金刚区（shopNav）
                            val right: (@Composable () -> Unit)? =
                                if (navigator.tab == BottomTab.SHOP) ({ ShopTopActions() }) else null
                            McmTopBar(
                                title = tabTitle(navigator.tab, tabLabels),
                                right = right,
                                background = if (navigator.tab == BottomTab.MESSAGE) McmColors.bg2 else McmColors.bg,
                            )
                        }
                    },
                    bottomBar = {
                        McmBottomBar(
                            // 底部导航 DIY：顺序 / 显示 / 名称由插件后台下发（至少 2 个，缺省 首页/商城/消息/我的）
                            tabs = tabOrder,
                            labels = tabLabels,
                            showLabels = cfg.bottomTabText,
                            selected = navigator.tab,
                            onSelect = { navigator.switchTab(it) },
                            onAddClick = {
                                navigator.push("发布") { PublishScreen() }
                            },
                            badges = if (session.user != null && cfg.bottomBadgeOn) {
                                mapOf(BottomTab.MESSAGE to unreadCount)
                            } else {
                                emptyMap()
                            },
                        )
                    },
                ) { padding ->
                    Box(
                        modifier = Modifier
                            .padding(padding)
                            .fillMaxSize(),
                    ) {
                        when (navigator.tab) {
                            BottomTab.HOME -> HomeScreen()
                            BottomTab.FORUM -> ForumScreen()
                            BottomTab.SHOP -> ShopScreen()
                            BottomTab.MESSAGE -> MessageScreen()
                            BottomTab.ME -> ProfileScreen()
                        }
                    }
                }
            }

            // 轻提示：顶栏 48dp 下方 14dp
            McmToastHost(
                state = toast,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(
                        top = 62.dp,
                        start = McmSpace.gutter,
                        end = McmSpace.gutter,
                    ),
            )

            val s = splash
            if (splashVisible && s != null && s.img.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(McmColors.bg)
                        .then(
                            if (s.url.isNotBlank()) {
                                Modifier.clickable {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(s.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                    }
                                }
                            } else Modifier,
                        ),
                ) {
                    McmImage(
                        model = s.img,
                        contentDescription = "开屏广告",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        background = McmColors.bg,
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 40.dp, end = 16.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(androidx.compose.ui.graphics.Color(0x99000000))
                            .clickable { splashVisible = false }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = if (splashLeft > 0) "跳过 ${splashLeft}" else "跳过",
                            color = androidx.compose.ui.graphics.Color.White,
                            fontSize = 13.sp,
                        )
                    }
                    if (s.text.isNotBlank()) {
                        Text(
                            text = s.text,
                            color = androidx.compose.ui.graphics.Color.White,
                            fontSize = 14.sp,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(20.dp)
                                .background(androidx.compose.ui.graphics.Color(0x66000000), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun tabTitle(tab: BottomTab, labels: Map<BottomTab, String> = emptyMap()): String =
    labels[tab]?.takeIf { it.isNotBlank() } ?: when (tab) {
        BottomTab.HOME -> "落叶社区"
        else -> tab.label
    }


/** 商城顶栏右侧：只保留购物车图标；「我的订单」由商城金刚区承接，避免入口重复。 */
@Composable
private fun ShopTopActions() {
    val nav = LocalMcmNavigator.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = McmIcons.Cart,
            contentDescription = "购物车",
            tint = McmColors.text,
            modifier = Modifier
                .size(McmSize.iconBtn)
                .clickable(onClick = { openShopCart(nav) })
                .padding(McmSpace.s2),
        )
    }
}
