package com.maizll.leafcommunity.ui.nav

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.maizll.leafcommunity.ui.common.McmContentContainer
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.McmToastHost
import com.maizll.leafcommunity.ui.common.rememberMcmToastState
import com.maizll.leafcommunity.ui.forum.ForumScreen
import com.maizll.leafcommunity.ui.home.HomeScreen
import com.maizll.leafcommunity.ui.message.MessageScreen
import com.maizll.leafcommunity.ui.message.MessageTopActions
import com.maizll.leafcommunity.ui.message.MessageUnread
import com.maizll.leafcommunity.ui.profile.ProfileScreen
import com.maizll.leafcommunity.ui.profile.ProfileTopActions
import com.maizll.leafcommunity.ui.publish.PublishScreen
import com.maizll.leafcommunity.ui.shop.openShopCart
import com.maizll.leafcommunity.ui.shop.ShopScreen
import com.maizll.leafcommunity.data.ReaderPrefs
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmMotion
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
    val dark = McmColors.dark
    val context = LocalContext.current
    val view = LocalView.current
    val activity = context as? Activity
    // 我的页已改为无封面信息卡（S2+S3 混合定稿），不再需要 edge-to-edge 沉浸顶栏；
    // 状态栏颜色与图标明暗只随主题走：浅色=浅底深图标，深色=深底浅图标。
    LaunchedEffect(dark) {
        val w = activity?.window ?: return@LaunchedEffect
        w.statusBarColor = McmColors.bg.toArgb()
        WindowInsetsControllerCompat(w, view).isAppearanceLightStatusBars = !McmColors.dark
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
                .background(McmColors.bg2),
        ) {
            val overlay = navigator.overlay
            if (overlay != null) {
                BackHandler { navigator.back() }
                // 第一阶段接线：overlay 页面转场（此前是硬切，push 出来的页面瞬间出现）。
                // 进出场各接 McmMotion.Page = 300ms：进入淡入 + 轻微上移（12dp），
                // 退出淡出。位移幅度刻意做小 —— 大位移在中文长标题页上会「飘」。
                AnimatedContent(
                    targetState = overlay,
                    transitionSpec = {
                        val enter = slideInVertically(
                            animationSpec = tween(
                                durationMillis = McmMotion.Page,
                                easing = McmMotion.EmphasizedDecelerate,
                            ),
                            initialOffsetY = { it / 24 },
                        ) + fadeIn(
                            animationSpec = tween(
                                durationMillis = McmMotion.Page,
                                easing = McmMotion.Standard,
                            ),
                        )
                        val exit = fadeOut(
                            animationSpec = tween(
                                durationMillis = McmMotion.Exit,
                                easing = McmMotion.EmphasizedAccelerate,
                            ),
                        )
                        enter togetherWith exit
                    },
                    contentKey = { it.id }, // title 重名 + 无捕获 lambda 会被单例化，push 分配的单调 id 才是真唯一键
                    label = "mcmOverlay",
                ) { current ->
                    Scaffold(
                        containerColor = McmColors.bg2,
                        // 自带顶栏的全屏页（短视频/短剧）自己处理状态栏，壳层不再补留白
                        contentWindowInsets = if (current.ownTopBar) WindowInsets(0, 0, 0, 0) else ScaffoldDefaults.contentWindowInsets,
                        topBar = {
                            if (!current.ownTopBar) {
                                McmTopBar(
                                    title = current.title,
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
                            // 正文统一限宽：顶栏/底栏在 Scaffold 外层不受影响；ownTopBar/fullBleed 页面（短剧、短视频、视频频道）保持全宽
                            McmContentContainer(
                                modifier = Modifier.fillMaxSize(),
                                fullBleed = current.ownTopBar || current.fullBleed,
                            ) {
                                current.content(navigator)
                            }
                        }
                    }
                }
            } else {
                BackHandler(enabled = false) { }
                Scaffold(
                    containerColor = McmColors.bg2,
                    contentWindowInsets = ScaffoldDefaults.contentWindowInsets,
                    // 主页面（底部 Tab 页）不再画大标题顶栏：内容从状态栏下方直接开始（Scaffold innerPadding 含状态栏 inset）。
                    // 原顶栏右侧动作已挪进各页内容：商城购物车（搜索条同行右侧）、消息「全部已读」（消息页首行右侧）、
                    // 我的设置图标（信息卡右上角）。overlay 页（push 进来的页面）仍保留 48dp 返回顶栏（见上分支）。
                    bottomBar = {
                        McmBottomBar(
                            // 底部导航 DIY：顺序 / 显示 / 名称由插件后台下发（至少 2 个，缺省 首页/商城/消息/我的）
                            tabs = tabOrder,
                            labels = tabLabels,
                            showLabels = cfg.bottomTabText,
                            selected = navigator.tab,
                            onSelect = { tab ->
                                // 再次点击当前 tab：列表回到顶部；切到别的 tab 则正常切换
                                if (tab == navigator.tab) McmTabReselect.tick++ else navigator.switchTab(tab)
                            },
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
                        // 正文统一限宽 840dp 居中：首页正文在 HomeContent 内单独套容器（自绘顶栏全宽）；
                        // 我的页已去封面（S2+S3 混合定稿），正文同样在这里统一限宽
                        val fullBleedTab = navigator.tab == BottomTab.HOME
                        McmContentContainer(
                            modifier = Modifier.fillMaxSize(),
                            fullBleed = fullBleedTab,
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



