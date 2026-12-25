package com.maizll.leafcommunity.ui.screenshot

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil.Coil
import coil.ImageLoader
import coil.decode.DataSource
import coil.intercept.Interceptor
import coil.request.ImageRequest
import coil.request.ImageResult
import coil.request.SuccessResult
import com.github.takahirom.roborazzi.captureRoboImage
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.data.ReaderPrefs
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.AppConfigState
import com.maizll.leafcommunity.data.AppShopNavItem
import com.maizll.leafcommunity.data.AppSlide
import com.maizll.leafcommunity.data.User
import com.maizll.leafcommunity.data.VideoEpisode
import com.maizll.leafcommunity.data.api.message.MsgCategory
import com.maizll.leafcommunity.data.api.message.MsgItem
import com.maizll.leafcommunity.data.api.reader.ReaderComment
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.rememberMcmToastState
import com.maizll.leafcommunity.ui.message.MESSAGE_TABS
import com.maizll.leafcommunity.ui.message.MessageContent
import com.maizll.leafcommunity.ui.message.MessageUiState
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.nav.McmNavigator
import com.maizll.leafcommunity.ui.home.DEFAULT_CHANNELS
import com.maizll.leafcommunity.ui.home.HomeChannel
import com.maizll.leafcommunity.ui.home.HomeContent
import com.maizll.leafcommunity.ui.home.HomeUiState
import com.maizll.leafcommunity.ui.profile.ProfileXhsScreen
import com.maizll.leafcommunity.ui.search.SearchContent
import com.maizll.leafcommunity.data.api.forum.ForumPlate
import com.maizll.leafcommunity.data.api.forum.ForumTab
import com.maizll.leafcommunity.data.api.forum.ForumPlateGroup
import com.maizll.leafcommunity.ui.forum.ForumFeedCard
import com.maizll.leafcommunity.ui.forum.ForumPlateGroups
import com.maizll.leafcommunity.ui.forum.ForumThreadCard
import com.maizll.leafcommunity.ui.common.McmTabCard
import com.maizll.leafcommunity.ui.forum.ForumCircleCard
import com.maizll.leafcommunity.ui.forum.ForumTabBar
import com.maizll.leafcommunity.ui.forum.PlateListUiState
import com.maizll.leafcommunity.ui.forum.ForumPostList
import com.maizll.leafcommunity.ui.forum.PostListUiState
import com.maizll.leafcommunity.data.api.shop.ShopProduct
import com.maizll.leafcommunity.ui.shop.ShopContent
import com.maizll.leafcommunity.ui.shop.ShopListUiState
import com.maizll.leafcommunity.ui.search.SearchUiState
import com.maizll.leafcommunity.ui.profile.SettingsScreen
import com.maizll.leafcommunity.data.api.profile.PointsTask
import com.maizll.leafcommunity.data.api.profile.WalletInfo
import com.maizll.leafcommunity.data.api.profile.WalletRecord
import com.maizll.leafcommunity.ui.profile.LoginScreen
import com.maizll.leafcommunity.ui.message.MessageLoginScreen
import com.maizll.leafcommunity.ui.common.McmPlaceholderScreen
import com.maizll.leafcommunity.ui.profile.RegisterScreen
import com.maizll.leafcommunity.ui.profile.PasswordlessLoginScreen
import com.maizll.leafcommunity.ui.profile.PasswordResetScreen
import com.maizll.leafcommunity.ui.profile.AboutScreen
import com.maizll.leafcommunity.ui.profile.ChangePasswordScreen
import com.maizll.leafcommunity.ui.profile.WalletContent
import com.maizll.leafcommunity.data.api.shop.ShopOrder
import com.maizll.leafcommunity.ui.shop.ShopOrderListPreview
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFx
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import com.maizll.leafcommunity.ui.theme.McmTheme
import com.maizll.leafcommunity.ui.video.ShortDramaDetailScreen
import com.maizll.leafcommunity.ui.video.VideoChannelContent
import com.maizll.leafcommunity.ui.video.VideoLikeUi
import com.maizll.leafcommunity.ui.video.VideoUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * JVM 端静态布局截图（无真机 / 无模拟器）。
 *
 * - Robolectric 原生图形渲染 (@GraphicsMode NATIVE) + Roborazzi + ComposeTestRule
 * - 覆盖 360×640dp / 390×844dp 两种尺寸，浅色 / 深色各一张
 * - 所有页面数据来自本文件 mock，不发起网络请求；图片由 MockImageInterceptor 返回本地渐变色块
 * - 只验证静态布局 / 配色 / 字号，不验证播放与手势
 *
 * 输出目录由 Gradle test 任务通过 `mcm.shot.dir` 注入：
 *   /root/app/design-mockups/emu-shots
 * 文件命名：<page>-<宽>x<高>-<light|dark>.png
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class DesignMockupScreenshotTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var appContext: Context
    private lateinit var outputDir: java.io.File

    @Before
    fun setUp() {
        appContext = ApplicationProvider.getApplicationContext()
        outputDir = java.io.File(
            System.getProperty("mcm.shot.dir") ?: "../../design-mockups/emu-shots",
        ).also { it.mkdirs() }
        installMockImageLoader(appContext)

        // 复位所有全局设计令牌与配置（与 AppConfig 同源），避免测试之间互相污染
        McmColors.dark = false
        AppConfig.resetForTest()
        ReaderPrefs.init(appContext)
        ReaderPrefs.setScale(appContext, 1f)
        ReaderPrefs.setLineScale(appContext, 1f)
        ReaderPrefs.setNight(appContext, false)
    }

    @After
    fun tearDown() {
        McmColors.dark = false
        AppConfig.resetForTest()
        ReaderPrefs.setNight(appContext, false)
    }

    // ───────────────────────── 基础校验 ─────────────────────────

    @Test
    fun mockImageLoader_servesMockUrlsWithoutNetwork() = runBlocking {
        val result = Coil.imageLoader(appContext).execute(
            ImageRequest.Builder(appContext)
                .data("https://mockimg.local/cover/smoke")
                .build(),
        )
        assertTrue("mock 图片应返回 SuccessResult", result is SuccessResult)
    }

    // ───────────────────────── 我的页 ─────────────────────────

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun profile_360x640() = captureBoth("profile", "360x640") { ProfileContent() }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun profile_390x844() = captureBoth("profile", "390x844") { ProfileContent() }

    // ───────────────────────── 消息页 ─────────────────────────

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun messages_360x640() = captureBoth("messages", "360x640") { MessageContentPreview() }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun messages_390x844() = captureBoth("messages", "390x844") { MessageContentPreview() }

    // ───────────────────────── 视频频道页 ─────────────────────────

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun video_360x640() = captureBoth("video", "360x640") { VideoChannelPreview() }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun video_390x844() = captureBoth("video", "390x844") { VideoChannelPreview() }

    // ───────────────────────── 短剧详情 / 播放页 ─────────────────────────

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun drama_360x640() = captureBoth("drama", "360x640") { DramaPreview() }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun drama_390x844() = captureBoth("drama", "390x844") { DramaPreview() }

    // ───────────────────────── 首页 ─────────────────────────

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun home_360x640() = captureBoth("home", "360x640") { HomeContentPreview() }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun home_390x844() = captureBoth("home", "390x844") { HomeContentPreview() }

    // ───────────────────────── 搜索页 ─────────────────────────

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun search_360x640() = captureBoth("search", "360x640") { SearchContentPreview() }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun search_390x844() = captureBoth("search", "390x844") { SearchContentPreview() }

    // ───────────────────────── 论坛（模板 D 卡片 / 版块网格） ─────────────────────────

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun forum_cards_360x640() = captureBoth("forum-cards", "360x640") { ForumCardsPreview() }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun forum_cards_390x844() = captureBoth("forum-cards", "390x844") { ForumCardsPreview() }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun forum_plates_360x640() = captureBoth("forum-plates", "360x640") { ForumPlatesPreview() }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun forum_plates_390x844() = captureBoth("forum-plates", "390x844") { ForumPlatesPreview() }

    // ───────────────────────── 消息登录 / 占位页（模板 C / 统一空态） ─────────────────────────

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun message_login_360x640() = captureBoth("message-login", "360x640") { MessageLoginScreen() }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun message_login_390x844() = captureBoth("message-login", "390x844") { MessageLoginScreen() }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun placeholder_360x640() = captureBoth("placeholder", "360x640") { PlaceholderPreview() }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun placeholder_390x844() = captureBoth("placeholder", "390x844") { PlaceholderPreview() }

    // ───────────────────────── 论坛（圈子图文九宫格卡） ─────────────────────────

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun forum_circle_360x640() = captureBoth("forum-circle", "360x640") { ForumCirclePreview() }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun forum_circle_390x844() = captureBoth("forum-circle", "390x844") { ForumCirclePreview() }

    // ───────────────────────── 设置页 ─────────────────────────

    // ───────────────────────── 钱包 / 订单（模板 A · 列表型） ─────────────────────────

    // ───────────────────────── 模板 C · 登录/注册系列 ─────────────────────────

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun login_360x640() = captureBoth("login", "360x640") { LoginScreen() }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun login_390x844() = captureBoth("login", "390x844") { LoginScreen() }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun register_360x640() = captureBoth("register", "360x640") { RegisterScreen() }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun register_390x844() = captureBoth("register", "390x844") { RegisterScreen() }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun passwordless_360x640() = captureBoth("passwordless", "360x640") { PasswordlessLoginScreen() }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun passwordless_390x844() = captureBoth("passwordless", "390x844") { PasswordlessLoginScreen() }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun password_reset_360x640() = captureBoth("password-reset", "360x640") { PasswordResetScreen() }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun password_reset_390x844() = captureBoth("password-reset", "390x844") { PasswordResetScreen() }

    // ───────────────────────── 模板 C · 表单（改密码） ─────────────────────────

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun change_password_360x640() = captureBoth("change-password", "360x640") { ChangePasswordScreen() }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun change_password_390x844() = captureBoth("change-password", "390x844") { ChangePasswordScreen() }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun about_360x640() = captureBoth("about", "360x640") { AboutScreen() }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun about_390x844() = captureBoth("about", "390x844") { AboutScreen() }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun wallet_360x640() = captureBoth("wallet", "360x640") { WalletContentPreview() }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun wallet_390x844() = captureBoth("wallet", "390x844") { WalletContentPreview() }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun orders_360x640() = captureBoth("orders", "360x640") { OrdersPreview() }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun orders_390x844() = captureBoth("orders", "390x844") { OrdersPreview() }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun settings_360x640() = captureBoth("settings", "360x640") { SettingsContent() }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun settings_390x844() = captureBoth("settings", "390x844") { SettingsContent() }

    // ───────────────────────── 截图公共逻辑 ─────────────────────────

    private fun captureBoth(page: String, size: String, content: @Composable () -> Unit) {
        // 浅色：先设置主题再 setContent，避免首帧闪深色
        McmColors.dark = false
        ReaderPrefs.setNight(appContext, false)
        composeRule.setContent { ScreenshotRoot(content) }
        settleFrames()
        // 先强制绘制一帧：Coil 要等图片容器完成首次绘制、拿到画布尺寸后才真正发请求
        warmUpDraw()
        settleFrames()
        composeRule.onRoot().captureRoboImage(
            java.io.File(outputDir, "$page-$size-light.png").absolutePath,
        )

        // 深色：切换全局令牌（Compose state）+ ReaderPrefs.night（设置页行文案）后重组再截图
        composeRule.runOnUiThread {
            McmColors.dark = true
            ReaderPrefs.setNight(appContext, true)
        }
        settleFrames()
        composeRule.onRoot().captureRoboImage(
            java.io.File(outputDir, "$page-$size-dark.png").absolutePath,
        )
    }

    /** 丢弃式绘制一帧，触发 Coil 的尺寸解析与图片请求（不保留该文件）。 */
    private fun warmUpDraw() {
        val tmp = java.io.File.createTempFile("roborazzi-warmup", ".png", outputDir)
        try {
            composeRule.onRoot().captureRoboImage(tmp.absolutePath)
        } finally {
            tmp.delete()
        }
    }

    /**
     * 等待 Coil mock 图片加载完、重组完成并走完 crossfade 淡入。
     * Coil 的首次加载要等 Canvas 尺寸解析完成（即首帧绘制后）才会真正提交请求，
     * 因此需要多轮「空闲 + 推进帧」循环，单次 waitForIdle 会截到尚未出图的占位帧。
     */
    private fun settleFrames() {
        repeat(4) {
            composeRule.waitForIdle()
            composeRule.mainClock.advanceTimeBy(500)
        }
        composeRule.waitForIdle()
    }

    @Composable
    private fun ScreenshotRoot(content: @Composable () -> Unit) {
        val navigator = remember { McmNavigator() }
        val toast = rememberMcmToastState()
        CompositionLocalProvider(
            LocalMcmNavigator provides navigator,
            LocalMcmToast provides toast,
        ) {
            McmTheme {
                // 与真实壳层一致：页面底色 bg2（0.6 全站风格）；页面自身若再画底色会被内容覆盖
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(McmColors.bg2),
                ) {
                    content()
                }
            }
        }
    }

    // ───────────────────────── 页面内容（mock 数据） ─────────────────────────

    @Composable
    private fun ProfileContent() {
        ProfileXhsScreen(
            user = mockUser(),
            errorText = null,
            refreshing = false,
            onRefresh = {},
            onRetryRefresh = {},
            onLogin = {},
            onEntry = {},
            onShare = {},
            onOpenPost = {},
            previewPosts = mockProfilePosts(),
            modifier = Modifier.fillMaxSize(),
        )
    }

    @Composable
    private fun MessageContentPreview() {
        MessageContent(
            state = mockMessageState(),
            tabs = MESSAGE_TABS,
            reselectTick = 0,
            onSelectCat = {},
            onReadAll = {},
            onRefresh = {},
            onRetryCenter = {},
            onRetryList = {},
            onLoadMore = {},
            onOpenItem = {},
            onOpenChat = {},
        )
    }

    @Composable
    private fun VideoChannelPreview() {
        VideoChannelContent(
            state = mockVideoState(),
            likes = mockVideoLikes(),
            hotItems = mockVideoPosts().take(3),
            onSelectCat = {},
            onSelectSort = {},
            onRetry = {},
            onLoadMore = {},
            onToggleLike = { false },
            onOpenItem = {},
        )
    }

    @Composable
    private fun DramaPreview() {
        ShortDramaDetailScreen(
            item = mockDramaItem(),
            preview = true,
            previewComments = mockComments(),
        )
    }

    @Composable
    private fun HomeContentPreview() {
        val channels = DEFAULT_CHANNELS + listOf(
            HomeChannel("cat_1", "生活", "1"),
            HomeChannel("cat_2", "摄影", "2"),
            HomeChannel("cat_3", "手账", "3"),
        )
        HomeContent(
            state = HomeUiState(
                items = mockProfilePosts(),
                loading = false,
                refreshing = false,
                loadingMore = false,
                error = null,
                hasMore = false,
                page = 1,
                total = 6,
                channels = channels,
                channel = 0,
            ),
            noteLikes = emptyMap(),
            loggedIn = true,
            cfg = AppConfigState(
                loaded = true,
                fresh = true,
                banner = listOf(
                    AppSlide(
                        img = "https://mockimg.local/cover/home-banner",
                        text = "冬季创作征集 · 投稿赢好礼",
                        url = "https://mock.local/banner",
                    ),
                ),
            ),
            onSelectChannel = {},
            onRefresh = {},
            onRetry = {},
            onLoadMore = {},
            onToggleLike = { false },
        )
    }

    @Composable
    private fun SearchContentPreview() {
        SearchContent(
            state = SearchUiState(
                keyword = "山野",
                items = mockSearchPosts(),
                loading = false,
                loadingMore = false,
                error = null,
                hasMore = false,
                page = 1,
                searched = true,
                history = listOf("山野", "露营", "胶片"),
                hotWords = listOf("冬日", "手账", "咖啡", "落日"),
            ),
            input = "山野",
            onInputChange = {},
            onSubmit = {},
            onPickWord = {},
            onClearHistory = {},
            onRetry = {},
            onLoadMore = {},
        )
    }

    @Composable
    private fun ForumCardsPreview() {
        val posts = listOf(
            mockPost(401L, "山野手记｜周末露营清单", "2小时前", 426)
                .copy(plateName = "摄影交流", topic = "露营"),
            mockPost(402L, "三分钟学会拍出电影感落日", "昨天", 2310)
                .copy(plateName = "摄影交流", topic = "落日"),
        )
        // 与真实论坛列表一致：左右贴边（0dp）+ 卡间距 8dp（McmSpace.s2）
        androidx.compose.foundation.layout.Column(
            modifier = Modifier
                .fillMaxSize()
                .background(McmColors.bg2),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(McmSpace.s2),
        ) {
            ForumThreadCard(item = posts[0], onClick = {})
            ForumFeedCard(item = posts[1], onClick = {})
        }
    }

    // ───────────────────────── 论坛栏目条（9 个栏目，横滑） ─────────────────────────

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun forum_tabs_360x640() = captureBoth("forum-tabs", "360x640") { ForumTabsPreview(0) }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun forum_tabs_390x844() = captureBoth("forum-tabs", "390x844") { ForumTabsPreview(0) }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun forum_tabs_end_360x640() = captureBoth("forum-tabs-end", "360x640") { ForumTabsPreview(8) }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun forum_tabs_end_390x844() = captureBoth("forum-tabs-end", "390x844") { ForumTabsPreview(8) }

    /** 9 个栏目（线上 get_forum_tabs 实际顺序）：首项选中与末项选中两种状态，核对不省略、可横滑、指示条正确。 */
    @Composable
    private fun ForumTabsPreview(selectedIndex: Int) {
        val titles = listOf("关注", "综合", "版块", "热门", "精华", "问答", "投票", "最新回复", "最高评分")
        val tabs = titles.mapIndexed { i, title ->
            ForumTab(key = "tab_$i", title = title, type = if (i == 2) "plate" else "post")
        }
        Column(modifier = Modifier.fillMaxSize().background(McmColors.bg2)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = McmSpace.s1),
            ) {
                McmTabCard {
                    ForumTabBar(tabs = tabs, selectedIndex = selectedIndex, onSelect = {})
                }
            }
        }
    }

    @Composable
    private fun ForumPlatesPreview() {
        val plates = listOf(
            ForumPlate(1L, "摄影交流", "分享日常拍摄与后期技巧", "", "https://mockimg.local/plate/1", "", 128),
            ForumPlate(2L, "露营生活", "周末出行、装备与营地记录", "", "https://mockimg.local/plate/2", "", 64),
            ForumPlate(3L, "手账拼贴", "纸张、胶带与灵感", "", "", "", 0),
            ForumPlate(4L, "一人食", "今天也要好好吃饭", "", "https://mockimg.local/plate/4", "", 37),
        )
        val state = PlateListUiState(
            groups = listOf(
                ForumPlateGroup(1L, "生活", plates),
                ForumPlateGroup(2L, "兴趣", plates.take(2)),
            ),
            enabled = true,
        )
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .fillMaxSize()
                .background(McmColors.bg2),
        ) {
            ForumPlateGroups(
                state = state,
                onRefresh = {},
                onRetry = {},
                onPlateClick = {},
            )
        }
    }

    @Composable
    private fun PlaceholderPreview() {
        McmPlaceholderScreen(
            title = "话题",
            hint = "话题入口已保留，原生页暂未接入",
            actionLabel = "返回首页",
            onAction = {},
        )
    }

    @Composable
    private fun ForumCirclePreview() {
        val cover = mockPost(411L, "分享一套自用的 WordPress 缓存优化方案", "2小时前", 326)
            .copy(plateName = "源码分享", topic = "缓存", isTop = true)
        val textOnly = mockPost(412L, "求助：子比主题前台投稿权限怎么配置？", "1小时前", 36)
            .copy(cover = "", thumb = "", plateName = "求助", topic = "求助")
        // 改用真实列表组件 ForumPostList：contentPadding 0 / 卡间距 8dp 与线上完全一致，
        // 不再用测试自带的 〜16dp padding + 10dp spacing〝 外壳（否则截图量出 16dp 缝隙，与真机不符）。
        Box(modifier = Modifier.fillMaxSize().background(McmColors.bg2)) {
            ForumPostList(
                state = PostListUiState(
                    items = listOf(cover, textOnly),
                    loading = false,
                    refreshing = false,
                    hasMore = false,
                ),
                onRefresh = {},
                onRetry = {},
                onLoadMore = {},
                onPostClick = {},
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    // ───────────────────────── 商城首页（默认配置，用于与线上配置对照） ─────────────────────────

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun shop_360x640() = captureBoth("shop", "360x640") { DefaultShopPreview() }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun shop_390x844() = captureBoth("shop", "390x844") { DefaultShopPreview() }

    /** 后台/设计默认配置：4 个模块全开（search/banner/nav/sort）+ 默认 5 项金刚区。 */
    @Composable
    private fun DefaultShopPreview() {
        val cfg = AppConfigState(
            shopNav = listOf(
                AppShopNavItem("fire", "热卖榜", "filter_hot", "", 1),
                AppShopNavItem("star", "新品", "filter_new", "", 2),
                AppShopNavItem("shop", "全部商品", "filter_all", "", 3),
                AppShopNavItem("inbox", "我的订单", "go_orders", "", 4),
                AppShopNavItem("heart", "我的收藏", "go_fav", "", 5),
            ),
            shopSlides = listOf(AppSlide("https://mockimg.local/cover/shop-banner", "", "")),
        )
        LiveShopPreview(cfg)
    }

    // ───────────────────────── 线上真实配置（fixture）预览 ─────────────────────────

    /**
     * 线上 get_circles 的 data 快照（/tmp/circles.json → live_circles.json）。
     * 用与 App 完全相同的 AppConfig.parse() 解析，不手抄字段。
     */
    private fun liveConfigRoot(): JSONObject {
        val text = javaClass.getResourceAsStream("/live_circles.json")
            ?.bufferedReader()?.use { it.readText() }
            ?: error("缺少测试 fixture /live_circles.json")
        return JSONObject(text)
    }

    /** 线上配置里的首页分类频道：与 HomeViewModel 一样，固定 推荐/关注/热榜 + 站点分类。 */
    private fun liveHomeChannels(root: JSONObject): List<HomeChannel> {
        val arr = root.optJSONObject("circleGroups")?.optJSONArray("post") ?: return DEFAULT_CHANNELS
        val cats = ArrayList<HomeChannel>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val name = o.optString("name").trim()
            val tax = o.optString("tax").trim()
            if (name.isNotBlank() && tax.isNotBlank()) cats.add(HomeChannel("cat_$tax", name, tax))
        }
        return DEFAULT_CHANNELS + cats
    }

    /**
     * 用线上真实配置（品牌色 / 卡片风格 / 模块顺序 / 频道）渲染并截图，再复位。
     * [build] 收到解析后的 AppConfigState 与原始配置根，返回要渲染的内容。
     */
    private fun captureLive(
        page: String,
        size: String,
        build: (AppConfigState, JSONObject) -> @Composable () -> Unit,
    ) {
        val root = liveConfigRoot()
        AppConfig.applyForTest(root)
        val cfg = AppConfig.parseForTest(root)
        try {
            captureBoth(page, size) { build(cfg, root)() }
        } finally {
            AppConfig.resetForTest()
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun live_home_360x640() = captureLive("live-home", "360x640") { cfg, root ->
        { LiveHomePreview(cfg, liveHomeChannels(root)) }
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun live_home_390x844() = captureLive("live-home", "390x844") { cfg, root ->
        { LiveHomePreview(cfg, liveHomeChannels(root)) }
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun live_messages_360x640() = captureLive("live-messages", "360x640") { cfg, _ ->
        { LiveMessagePreview(cfg) }
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun live_messages_390x844() = captureLive("live-messages", "390x844") { cfg, _ ->
        { LiveMessagePreview(cfg) }
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun live_profile_360x640() = captureLive("live-profile", "360x640") { _, _ ->
        { ProfileContent() }
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun live_profile_390x844() = captureLive("live-profile", "390x844") { _, _ ->
        { ProfileContent() }
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun live_shop_360x640() = captureLive("live-shop", "360x640") { cfg, _ ->
        { LiveShopPreview(cfg) }
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun live_shop_390x844() = captureLive("live-shop", "390x844") { cfg, _ ->
        { LiveShopPreview(cfg) }
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun live_forum_360x640() = captureLive("live-forum", "360x640") { _, _ ->
        { ForumCirclePreview() }
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun live_forum_390x844() = captureLive("live-forum", "390x844") { _, _ ->
        { ForumCirclePreview() }
    }

    // 线上 fixture 的解析结果锁死（偏离时提醒：站点配置已变）
    @Test
    fun liveConfig_fixture_parsesWithSiteValues() {
        val root = liveConfigRoot()
        val cfg = AppConfig.parseForTest(root)
        assertEquals("#f04494", cfg.theme.brand)
        assertEquals("flat", cfg.theme.cardStyle)
        assertEquals(listOf("search", "banner"), cfg.shopModules)
        assertEquals("card", cfg.forumStyle)
        assertEquals(listOf("news", "posts", "like", "private", "system"), cfg.messageTabs)
        assertEquals(8, cfg.profileEntries.size)
        // cardStyle=flat 在当前客户端的语义：统一收敛为 border（0.6 不再有无描边白卡）
        McmFx.applyCardStyle(cfg.theme.cardStyle)
        assertEquals("border", McmFx.cardStyle)
    }

    @Composable
    private fun LiveHomePreview(cfg: AppConfigState, channels: List<HomeChannel>) {
        HomeContent(
            state = HomeUiState(
                items = mockProfilePosts(),
                loading = false,
                refreshing = false,
                loadingMore = false,
                error = null,
                hasMore = false,
                page = 1,
                total = 6,
                channels = channels,
                channel = 0,
            ),
            noteLikes = emptyMap(),
            loggedIn = true,
            cfg = cfg,
            onSelectChannel = {},
            onRefresh = {},
            onRetry = {},
            onLoadMore = {},
            onToggleLike = { false },
        )
    }

    @Composable
    private fun LiveMessagePreview(cfg: AppConfigState) {
        // 与 MessageScreen 相同的 tab 过滤逻辑（按站点下发的 messageTabs）
        val tabs = MESSAGE_TABS.filter { it.key in cfg.messageTabs }.ifEmpty { MESSAGE_TABS }
        MessageContent(
            state = mockMessageState(),
            tabs = tabs,
            reselectTick = 0,
            onSelectCat = {},
            onReadAll = {},
            onRefresh = {},
            onRetryCenter = {},
            onRetryList = {},
            onLoadMore = {},
            onOpenItem = {},
            onOpenChat = {},
        )
    }

    @Composable
    private fun LiveShopPreview(cfg: AppConfigState) {
        val products = listOf(
            ShopProduct(501L, "山野手账本 · 复古牛皮纸", "https://mockimg.local/cover/shop1", 29.9, "money", 128, -1, "手账", ""),
            ShopProduct(502L, "胶片相机收纳包", "https://mockimg.local/cover/shop2", 128.0, "money", 64, 3, "数码", ""),
            ShopProduct(503L, "露营折叠灯", "https://mockimg.local/cover/shop3", 59.0, "money", 42, 0, "露营", ""),
            ShopProduct(504L, "复古胶带套装", "https://mockimg.local/cover/shop4", 12.5, "money", 310, -1, "手账", ""),
        )
        ShopContent(
            state = ShopListUiState(
                items = products,
                loading = false,
                loaded = true,
                hasMore = false,
                page = 1,
                total = products.size,
            ),
            cfg = cfg,
            onSort = {},
            onNav = {},
            onSearch = {},
            onCart = {},
            onProduct = {},
            onFilter = {},
            onRefresh = {},
            onRetry = {},
            onLoadMore = {},
            modifier = Modifier.fillMaxSize(),
        )
    }

    @Composable
    private fun SettingsContent() {
        SettingsScreen()
    }

    @Composable
    private fun WalletContentPreview() {
        Box(modifier = Modifier.fillMaxSize().background(McmColors.bg2)) {
        WalletContent(
            wallet = WalletInfo(
                logged = true,
                enabled = true,
                balance = 128.5,
                points = 320,
                records = listOf(
                    WalletRecord(type = "余额充值", desc = "卡密充值", value = 50.0, time = "12-22 18:20"),
                    WalletRecord(type = "购买商品", desc = "山野手账本", value = -29.9, time = "12-21 09:15"),
                ),
                pointRecords = listOf(
                    WalletRecord(type = "每日签到", desc = "连续签到 3 天", value = 5.0, time = "12-23 08:00"),
                ),
                chargeUrl = "",
                hasLite = false,
                todayFreePoints = 12,
                freePointsMax = 30,
                pointsTasks = listOf(PointsTask(key = "sign", title = "每日签到", desc = "每天签到领积分", points = 5)),
            ),
            onLogin = {},
            onCharge = {},
        )
        }
    }


    @Composable
    private fun OrdersPreview() {
        ShopOrderListPreview(orders = mockOrders())
    }

    private fun mockOrders(): List<ShopOrder> = listOf(
        ShopOrder(
            id = 1L, orderNum = "202612230001", postId = 1L, title = "山野手账本 · 复古牛皮纸",
            thumb = "https://mockimg.local/cover/order1", count = 1, price = "29.90",
            status = "0", statusText = "待支付", canComment = false, time = "12-23 10:20", canPay = true,
        ),
        ShopOrder(
            id = 2L, orderNum = "202612220002", postId = 2L, title = "胶片相机收纳包",
            thumb = "https://mockimg.local/cover/order2", count = 2, price = "128.00",
            status = "1", statusText = "待发货", canComment = false, time = "12-22 16:05",
        ),
        ShopOrder(
            id = 3L, orderNum = "202612210003", postId = 3L, title = "露营折叠灯",
            thumb = "https://mockimg.local/cover/order3", count = 1, price = "59.00",
            status = "1", statusText = "已完成", canComment = true, time = "12-21 09:30",
        ),
    )

    // ───────────────────────── mock 数据 ─────────────────────────

    private fun mockUser(): User {
        val raw = JSONObject().put(
            "bio",
            "记录日常的碎片 🌿｜摄影 / 手账 / 慢生活。合作请私信。",
        )
        return User(
            logged = true,
            id = 10086L,
            login = "maizll_leaf",
            name = "麦麦同学",
            avatar = "",
            lv = 6,
            likes = 12800,
            follow = 128,
            fans = 3560,
            bg = "https://mockimg.local/cover/profile-bg",
            works = 12,
            isSelf = true,
            raw = raw,
        )
    }

    private fun mockPost(
        id: Long,
        title: String,
        time: String,
        likes: Int,
        video: String = "",
    ): PostItem = PostItem(
        id = id,
        type = if (video.isBlank()) "post" else "video",
        title = title,
        url = "https://mock.local/post/$id",
        desc = "记录日常的碎片",
        thumb = "https://mockimg.local/cover/$id",
        cover = "https://mockimg.local/cover/$id",
        avatar = "",
        user = "麦麦同学",
        cat = "生活",
        time = time,
        views = 1200 + id.toInt() * 37,
        likes = likes,
        comments = 20 + id.toInt(),
        pay = 0,
        price = "",
        vip = 0,
        topic = "",
        plateName = "",
        images = emptyList(),
        imgCount = 1,
        video = video,
    )

    private fun mockSearchPosts(): List<PostItem> = listOf(
        mockPost(301L, "山野手记｜周末露营清单", "2小时前", 426),
        mockPost(302L, "三分钟学会拍出电影感落日", "昨天", 2310, video = "https://mockimg.local/video/302"),
        mockPost(303L, "城市里的一抹落日", "3天前", 87),
        mockPost(304L, "一人食 vlog｜番茄牛腩面", "12-18", 987, video = "https://mockimg.local/video/304"),
        mockPost(305L, "手账拼贴｜十二月的碎片", "12-15", 233),
        mockPost(306L, "清晨的咖啡和窗边的光", "12-12", 64),
    )

    private fun mockProfilePosts(): List<PostItem> = listOf(
        mockPost(101L, "周末去山里走了走，风很舒服", "2小时前", 326),
        mockPost(102L, "最近在读的三本书", "昨天", 158),
        mockPost(103L, "一人食 · 番茄牛腩面", "3天前", 512),
        mockPost(104L, "城市里的一抹落日", "12-18", 87),
        mockPost(105L, "手账拼贴｜十二月的碎片", "12-15", 233),
        mockPost(106L, "清晨的咖啡和窗边的光", "12-12", 64),
    )

    private fun mockMessageState(): MessageUiState {
        val items = listOf(
            MsgItem(
                id = 1L,
                title = "小鹿 评论了你的笔记",
                preview = "“这个滤镜太温柔了，求参数！”",
                time = "2分钟前",
                link = "",
                postId = 101L,
                read = false,
            ),
            MsgItem(
                id = 2L,
                title = "阿泽 赞了你的作品",
                preview = "周末去山里走了走，风很舒服",
                time = "18分钟前",
                link = "",
                postId = 101L,
                read = false,
            ),
            MsgItem(
                id = 3L,
                title = "橘子汽水 关注了你",
                preview = "点击查看对方主页",
                time = "1小时前",
                link = "",
                postId = 0L,
                read = false,
            ),
            MsgItem(
                id = 4L,
                title = "系统通知",
                preview = "你的作品《一人食 · 番茄牛腩面》已通过审核。",
                time = "昨天 21:30",
                link = "",
                postId = 103L,
                read = true,
            ),
            MsgItem(
                id = 5L,
                title = "木木 回复了你的评论",
                preview = "“同款锅，真的很好用。”",
                time = "12-18",
                link = "",
                postId = 103L,
                read = true,
            ),
        )
        return MessageUiState(
            centerLoaded = true,
            centerLoading = false,
            centerError = null,
            isLogin = true,
            cats = listOf(
                MsgCategory(name = "未读消息", count = 3, url = ""),
                MsgCategory(name = "文章评论", count = 1, url = ""),
                MsgCategory(name = "点赞喜欢", count = 0, url = ""),
                MsgCategory(name = "私信消息", count = 2, url = ""),
                MsgCategory(name = "系统通知", count = 0, url = ""),
            ),
            chats = emptyList(),
            unread = mapOf(
                "news" to 3,
                "posts" to 1,
                "like" to 0,
                "private" to 2,
                "system" to 0,
            ),
            totalUnread = 6,
            selectedCat = "news",
            items = items,
            listLoading = false,
            refreshing = false,
            loadingMore = false,
            listError = null,
            refreshError = null,
            hasMore = false,
            page = 1,
        )
    }

    private fun mockVideoPosts(): List<PostItem> = listOf(
        mockPost(201L, "三分钟学会拍出电影感落日", "2小时前", 2310, video = "https://mockimg.local/video/201"),
        mockPost(202L, "一人食 vlog｜番茄牛腩面", "昨天", 987, video = "https://mockimg.local/video/202"),
        mockPost(203L, "城市漫步｜雨后的老街", "3天前", 1542, video = "https://mockimg.local/video/203"),
        mockPost(204L, "周末露营，把风装进帐篷里", "12-18", 768, video = "https://mockimg.local/video/204"),
        mockPost(205L, "手账拼贴过程｜十二月的碎片", "12-16", 423, video = "https://mockimg.local/video/205"),
        mockPost(206L, "清晨六点的咖啡和窗边的光", "12-12", 305, video = "https://mockimg.local/video/206"),
    )

    private fun mockVideoState(): VideoUiState = VideoUiState(
        items = mockVideoPosts(),
        cats = listOf(
            1L to "短剧",
            2L to "生活",
            3L to "美食",
            4L to "旅行",
            5L to "摄影",
        ),
        catId = 0L,
        sort = "date",
        loading = false,
        loadingMore = false,
        error = null,
        hasMore = false,
        page = 1,
    )

    private fun mockVideoLikes(): Map<Long, VideoLikeUi> = mapOf(
        201L to VideoLikeUi(liked = true, count = 2333),
        202L to VideoLikeUi(liked = false, count = 987),
        203L to VideoLikeUi(liked = false, count = 1542),
    )

    private fun mockDramaItem(): PostItem = PostItem(
        id = 9001L,
        type = "video",
        title = "《落日余晖》第1集：重逢",
        url = "https://mock.local/drama/9001",
        desc = "她带着秘密回到小城，旧日恋人再次出现。",
        thumb = "https://mockimg.local/cover/drama-9001",
        cover = "https://mockimg.local/cover/drama-9001",
        avatar = "",
        user = "麦麦短剧",
        cat = "短剧",
        time = "昨天",
        views = 128000,
        likes = 12600,
        comments = 328,
        pay = 0,
        price = "",
        vip = 0,
        topic = "",
        plateName = "",
        images = emptyList(),
        imgCount = 1,
        video = "https://mockimg.local/video/drama-1",
        episodes = listOf(
            VideoEpisode(1, "第1集", "https://mockimg.local/video/drama-1"),
            VideoEpisode(2, "第2集", "https://mockimg.local/video/drama-2"),
            VideoEpisode(3, "第3集", "https://mockimg.local/video/drama-3"),
            VideoEpisode(4, "第4集", "https://mockimg.local/video/drama-4"),
        ),
    )

    private fun mockComments(): List<ReaderComment> = listOf(
        ReaderComment(
            id = 1L, parent = 0L, mine = false, user = "小鹿", avatar = "",
            content = "这个开场也太好看了吧！", time = "3分钟前",
            adopted = false, canAdopt = false, likes = 12,
        ),
        ReaderComment(
            id = 2L, parent = 0L, mine = false, user = "阿泽", avatar = "",
            content = "男女主的眼神戏绝了", time = "8分钟前",
            adopted = false, canAdopt = false, likes = 8,
        ),
        ReaderComment(
            id = 3L, parent = 0L, mine = false, user = "橘子汽水", avatar = "",
            content = "蹲一个后续！", time = "15分钟前",
            adopted = false, canAdopt = false, likes = 5,
        ),
        ReaderComment(
            id = 4L, parent = 0L, mine = false, user = "木木", avatar = "",
            content = "配乐好有感觉", time = "22分钟前",
            adopted = false, canAdopt = false, likes = 3,
        ),
        ReaderComment(
            id = 5L, parent = 0L, mine = false, user = "山野", avatar = "",
            content = "已经二刷了", time = "30分钟前",
            adopted = false, canAdopt = false, likes = 2,
        ),
        ReaderComment(
            id = 6L, parent = 0L, mine = false, user = "晚风", avatar = "",
            content = "第2集什么时候更？", time = "1小时前",
            adopted = false, canAdopt = false, likes = 1,
        ),
    )

    // ───────────────────────── 图片加载 mock（禁止真实网络） ─────────────────────────

    private fun installMockImageLoader(context: Context) {
        val loader = ImageLoader.Builder(context)
            .components { add(MockImageInterceptor(context)) }
            .interceptorDispatcher(Dispatchers.Unconfined)
            .dispatcher(Dispatchers.Unconfined)
            .build()
        Coil.setImageLoader(loader)
    }

    /**
     * 拦截所有 mockimg.local 与 http(s) 图片请求，直接返回本地渐变 BitmapDrawable，不触网、不解码真实图片。
     * 后者用于「线上配置」组 fixture 里的真实图片 URL（img.maizll.com 等）：截图只验证布局，不抓真实封面。
     */
    private class MockImageInterceptor(private val context: Context) : Interceptor {
        override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
            val request: ImageRequest = chain.request
            val key = when (val data = request.data) {
                is String -> data
                is Uri -> data.toString()
                else -> ""
            }
            if (key.contains("mockimg.local") || key.startsWith("http://") || key.startsWith("https://")) {
                return SuccessResult(
                    drawable = mockDrawable(context, key),
                    request = request,
                    dataSource = DataSource.MEMORY,
                )
            }
            return chain.proceed(request)
        }
    }

    companion object {
        private val MOCK_GRADIENTS: List<Pair<Int, Int>> = listOf(
            0xFFF2C9B0.toInt() to 0xFFC98A6B.toInt(),
            0xFFB9D7E8.toInt() to 0xFF6E9BB8.toInt(),
            0xFFD8C9EC.toInt() to 0xFF9279B8.toInt(),
            0xFFC9DCC0.toInt() to 0xFF7C9E6E.toInt(),
            0xFFF2D7A6.toInt() to 0xFFC99A5B.toInt(),
            0xFFBFC9D9.toInt() to 0xFF7A879C.toInt(),
            0xFFE8BFCD.toInt() to 0xFFB07C90.toInt(),
            0xFFB7D8D3.toInt() to 0xFF6B9E98.toInt(),
        )

        private fun mockDrawable(context: Context, key: String): Drawable {
            val (start, end) = MOCK_GRADIENTS[Math.floorMod(key.hashCode(), MOCK_GRADIENTS.size)]
            val width = 96
            val height = 128
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    start, end, Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
            // 一点浅色高光，区分相邻卡片
            paint.shader = null
            paint.color = 0x33FFFFFF
            canvas.drawCircle(width * 0.72f, height * 0.28f, width * 0.28f, paint)
            return BitmapDrawable(context.resources, bitmap)
        }
    }
}
