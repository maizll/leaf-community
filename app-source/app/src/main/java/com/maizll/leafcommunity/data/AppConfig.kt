package com.maizll.leafcommunity.data

import android.content.Context
import android.os.SystemClock
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFx
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject

/**
 * 插件后台下发的公开配置（来源：mobile_community_get_circles）。
 *
 * 字段与插件 class-mcp-ajax.php::boot_config() 对齐；默认值与未配置时的表现一致：
 * 品牌色 #FF2442、每页 10 条、下拉刷新开、首页频道条开、瀑布流、自动封面、功能区全开。
 */
data class AppThemeConfig(
    val brandName: String = "麦麦",
    val brand: String = "#FF2442",
    val radius: Int = 8,
    val density: String = "normal",     // compact / normal / loose
    val layout: String = "waterfall",   // waterfall / list / grid
    val coverRatio: String = "auto",    // auto / 1x1 / 4x3 / 16x9
    /** 全局设计令牌：字号缩放（0.9 / 1.0 / 1.1 / 1.2，与系统字体叠加）。 */
    val fontScale: Float = 1f,
    /** 全局设计令牌：卡片风格 flat / border / shadow。 */
    val cardStyle: String = "border",
)

/** 插件后台「功能模块开关」，true = 开启。 */
data class AppMods(
    val attachment: Boolean = true,    // 文章附件下载
    val score: Boolean = true,         // 内容评分（顶/踩）
    val report: Boolean = true,        // 举报
    val toc: Boolean = true,           // 长文目录
    val drafts: Boolean = true,        // 云端草稿箱
    val blacklist: Boolean = true,     // 黑名单
    val poster: Boolean = true,        // 分享长图
)

data class AppOrg(
    val name: String = "",
    val company: String = "",
    val contact: String = "",
    val privacyUrl: String = "",
    val agreementUrl: String = "",
    val copyright: String = "",
    val icp: String = "",
)

/** 首页 / 商城轮播项，字段与插件 get_circles 的 banner / shopSlides 元素一致。 */
data class AppSlide(
    val img: String = "",
    val text: String = "",
    val url: String = "",
)

/** 公告条：插件 notice = {text, url}；兼容字符串 / 数组形式。 */
data class AppNotice(
    val text: String = "",
    val url: String = "",
)

/** 商城金刚区导航项，对应插件 shop_nav_payload() 的输出。 */
data class AppShopNavItem(
    val icon: String = "grid",
    val name: String = "",
    val action: String = "filter_all",
    val url: String = "",
    val sort: Int = 0,
)

/** 统一账号能力：来自插件 account 对象（主题后台「注册登录/绑定设置/第三方登录」）。 */
data class AccountCapabilities(
    val closeSign: Boolean = false,
    val closeSignin: Boolean = false,
    val closeSignup: Boolean = false,
    val signupOpen: Boolean = true,
    val passwordLoginOpen: Boolean = true,
    val nopassLoginOpen: Boolean = false,
    val signinPhone: Boolean = false,
    val inviteCode: String = "close",
    val inviteRequired: Boolean = false,
    val signupCaptcha: Boolean = false,
    val signupCaptchaType: String = "email",
    val signupNoRepass: Boolean = true,
    val signupVerify: Boolean = false,
    val signupVerifyType: String = "slider",
    val signinNopass: Boolean = false,
    val signinNopassType: String = "email",
    val signinVerify: Boolean = false,
    val signinVerifyType: String = "slider",
    val vipEnabled: Boolean = false,
    val incomeEnabled: Boolean = false,
    val rebateEnabled: Boolean = false,
    val signinNopassActive: String = "nopas",
    val resetCaptchaType: String = "email",
    val agreement: Boolean = false,
    val agreementCheck: Boolean = false,
    val bindPhone: Boolean = true,
    val emailCaptch: Boolean = true,
    val mandatoryBind: String = "close",
    val bindReminder: String = "close",
    val oauth: List<String> = emptyList(),
    val oauthSupported: List<String> = emptyList(),
)

data class AppConfigState(
    /** 是否已拿到（或已尝试获取）过一次服务端配置；false 时页面不应按默认样式抢先渲染。 */
    val loaded: Boolean = false,
    /**
     * 本次进程是否已拿到「最新」配置（成功拉取，或拉取失败后回退）。
     * 从磁盘快照恢复时 loaded=true 但 fresh=false：旧快照可能还是改样式之前的配置，
     * 样式相关页面须等 fresh=true 再渲染，避免先按旧样式渲染再跳动。
     */
    val fresh: Boolean = false,
    val perPage: Int = 10,
    val pullRefresh: Boolean = true,
    val homeTabsOn: Boolean = true,
    /** 首页主 Tab 行是否显示「论坛」入口（后台 home_forum_entry，默认开）；底栏已含 forum 时仍隐藏。 */
    val homeForumEntry: Boolean = true,
    /** 首页模块顺序 DIY：notice / channels / banner，按后台 sortable 顺序渲染与显示。 */
    val homeModules: List<String> = listOf("notice", "channels", "banner"),
    val theme: AppThemeConfig = AppThemeConfig(),
    val mods: AppMods = AppMods(),
    val org: AppOrg = AppOrg(),
    val homeTabs: List<JSONObject> = emptyList(),
    val channels: List<JSONObject> = emptyList(),
    val shopNav: List<AppShopNavItem> = emptyList(),
    val shopSlides: List<AppSlide> = emptyList(),
    val banner: List<AppSlide> = emptyList(),
    val notice: AppNotice? = null,
    val shopBannerOn: Boolean = true,
    /** 商城排序栏显示项（key：""=综合, date, views, sales_volume, favorite_count, score），默认全开。 */
    val shopSorts: List<String> = DEFAULT_SHOP_SORTS,
    /** 「我的」页入口显示项（key：wallet/orders/cart/address/drafts/rewards/checkin/settings），默认全开。 */
    val profileEntries: List<String> = DEFAULT_PROFILE_ENTRIES,
    /** 「我的」页入口 DIY：顺序 / 每行个数（3~5）/ 是否显示文字 */
    val profileEntryOrder: List<String> = emptyList(),
    val profileEntryLabels: Boolean = true,
    /** 帖子详情页区块（author/meta/tags/related/comments），按后台排序，默认 author/meta/tags/comments。 */
    val readerBlocks: List<String> = DEFAULT_READER_BLOCKS,
    /** 相关推荐数据源：same 同分类 / latest 最新 / views 最多浏览。 */
    val readerRelatedSource: String = "same",
    /** 商品卡片字段（sales/category/badge），默认全开。 */
    val shopCardFields: List<String> = DEFAULT_SHOP_CARD_FIELDS,
    /** 商品详情页区块（gallery/sales/stock/specs/content/buybar），默认全开。 */
    val shopDetailBlocks: List<String> = DEFAULT_SHOP_DETAIL_BLOCKS,
    /** 发布页字段（topics/tags/bbs/vote/desc/hide/pay/shop），默认全开。 */
    val publishFields: List<String> = DEFAULT_PUBLISH_FIELDS,
    /** 消息页分类入口（posts/like/system/private），默认全开。 */
    val messageTabs: List<String> = DEFAULT_MESSAGE_TABS,
    /** 搜索页筛选 tab（all/article/goods），默认全开。 */
    val searchFilters: List<String> = DEFAULT_SEARCH_FILTERS,
    /** 搜索筛选顺序 DIY：all / article / goods。 */
    val searchFilterOrder: List<String> = emptyList(),
    /** 首页/商城轮播自动播放（4 秒），默认开。 */
    val bannerAutoplay: Boolean = true,
    /** 轮播是否显示圆点指示，默认显示。 */
    val bannerDots: Boolean = true,
    /** 论坛页区块（tabs/plates/posts），默认全开。 */
    val forumBlocks: List<String> = DEFAULT_FORUM_BLOCKS,
    /** 论坛列表样式：card 卡片列表 / moment 动态九宫格（QQ空间式）。 */
    val forumStyle: String = "card",
    /** 笔记卡片字段（author/lv/likes/badges），默认全开。 */
    val noteCardFields: List<String> = DEFAULT_NOTE_CARD_FIELDS,
    /** 帖子详情底部操作栏（like/fav/comment/say），默认全开。 */
    val readerActions: List<String> = DEFAULT_READER_ACTIONS,
    val postRewards: Boolean = false,
    val commentImages: Boolean = false,
    /** 「我的」页内容 Tab（works/private/fav/liked），默认全开。 */
    val profileTabs: List<String> = DEFAULT_PROFILE_TABS,
    /** 个人主页内容 Tab 顺序 DIY：works / private / fav / liked。 */
    val profileTabOrder: List<String> = emptyList(),
    /** 作者主页区块（banner/bio/stats/follow/works），按后台排序，默认全开。 */
    val authorBlocks: List<String> = DEFAULT_AUTHOR_BLOCKS,
    /** 作者作品列表数据源（内容类型）：all/post/forum/shop。 */
    val authorWorksSource: String = "post",
    /** 作者作品列表排序：latest/views/comment。 */
    val authorWorksSort: String = "latest",
    /** 搜索落地页：最近搜索/历史记录，默认显示。 */
    val searchHistory: Boolean = true,
    /** 搜索落地页：热门搜索，默认显示。 */
    val searchHot: Boolean = true,
    /** 首页空态文案（留空用默认）。 */
    val emptyTextHome: String = "",
    /** 消息空态文案（留空用默认）。 */
    val emptyTextMsg: String = "",
    /** 「我的」页头部区块（banner/bio/stats/buttons），默认全开。 */
    val profileHeaderBlocks: List<String> = DEFAULT_PROFILE_HEADER_BLOCKS,
    /** 商城列表列数：1 单列 / 2 双列（默认）。 */
    val shopColumns: Int = 2,
    /** 商城页模块顺序 DIY：search / banner / nav / sort（按后台 sortable 顺序渲染与显示）。 */
    val shopModules: List<String> = listOf("search", "banner", "nav", "sort"),
    /** 发布页默认类型 key（空=自动优先 post）。 */
    val publishDefaultType: String = "",
    /** 首页列表列数：1 单列 / 2 双列（默认）。 */
    val homeColumns: Int = 2,
    /** 首页列表样式：waterfall 瀑布流 / moment 动态九宫格（QQ空间式）。 */
    val homeStyle: String = "waterfall",
    /** 发布页默认分类（名称或 ID，空=不默认选中）。 */
    val publishDefaultCat: String = "",
    /** 笔记封面比例：auto 自适应 / 1x1 / 4x3 / 16x9。 */
    val coverRatio: String = "auto",
    /** 搜索默认筛选 tab（all/article/goods）。 */
    val searchDefaultFilter: String = "all",
    /** 底部导航「消息」tab 未读角标开关。 */
    val bottomBadgeOn: Boolean = true,
    /** 搜索框占位文案（留空用默认）。 */
    val searchPlaceholder: String = "",
    /** 评论输入框占位文案（留空用默认）。 */
    val commentPlaceholder: String = "",
    /** 主题是否启用勋章（关闭时设置页隐藏「我的勋章」入口）。 */
    val medalsEnabled: Boolean = true,
    /** 首页/商城轮播高度比例：2.2 默认 / 16:9 / 4:3 / 3:1。 */
    val bannerRatio: String = "2.2",
    /** 「我的」页默认选中的内容 Tab（works/private/fav/liked）。 */
    val profileDefaultTab: String = "works",
    /** 评论区默认排序：new 最新 / hot 最热。 */
    val commentDefaultSort: String = "new",
    /** 商品卡片封面比例：auto / 1x1 / 4x3 / 16x9。 */
    val shopCardRatio: String = "auto",
    /** 站点注册地址（登录页「立即注册」用）。 */
    val regUrl: String = "",
    /** 站点找回密码地址（登录页「忘记密码」用）。 */
    val lostPassUrl: String = "",
    /** 主题是否启用微信/QQ/微博 OAuth（决定登录页是否显示对应入口）。 */
    val oauthWechat: Boolean = false,
    val oauthQq: Boolean = false,
    val oauthWeibo: Boolean = false,
    /** 统一账号能力对象（注册/登录/绑定/OAuth），App 入口按此显示。 */
    val account: AccountCapabilities = AccountCapabilities(),
    /** 底部导航 DIY：顺序 / 显示 / 自定义名称（插件后台「底部导航 DIY」）。 */
    val bottomTabs: List<BottomTabCfg> = DEFAULT_BOTTOM_TABS,
    /** 商城分类（circleGroups.shop）；无数据时商城筛选不显示分类段。 */
    val shopCats: List<ShopCat> = emptyList(),
    /** 底部导航是否显示文字（纯图标底栏开关）。 */
    val bottomTabText: Boolean = true,
)

/** 底部导航 DIY 单项：key ∈ home/shop/message/me/forum，label 可自定义。 */
data class BottomTabCfg(val key: String, val label: String)

/** 商城商品分类（来自 get_circles 的 circleGroups.shop：tax=shop_cat term_id，name=分类名）。 */
data class ShopCat(val tax: Int, val name: String)

val DEFAULT_BOTTOM_TABS: List<BottomTabCfg> = listOf(
    BottomTabCfg("home", "首页"),
    BottomTabCfg("shop", "商城"),
    BottomTabCfg("message", "消息"),
    BottomTabCfg("me", "我的"),
)

private fun defaultBottomTabLabel(key: String): String = when (key) {
    "home" -> "首页"
    "shop" -> "商城"
    "message" -> "消息"
    "me" -> "我的"
    "forum" -> "论坛"
    else -> key
}

val DEFAULT_SHOP_SORTS: List<String> = listOf("", "date", "views", "sales_volume", "favorite_count", "score")
val DEFAULT_PROFILE_ENTRIES: List<String> = listOf("vip", "earnings", "wallet", "orders", "cart", "address", "drafts", "rewards", "checkin", "settings")
val DEFAULT_READER_BLOCKS: List<String> = listOf("author", "meta", "tags", "comments")
val DEFAULT_SHOP_CARD_FIELDS: List<String> = listOf("sales", "category", "badge")
val DEFAULT_SHOP_DETAIL_BLOCKS: List<String> = listOf("gallery", "origin", "sales", "stock", "specs", "content", "buybar")
val DEFAULT_PUBLISH_FIELDS: List<String> = listOf("topics", "tags", "bbs", "vote", "desc", "hide", "pay", "shop")
val DEFAULT_MESSAGE_TABS: List<String> = listOf("news", "posts", "like", "private", "system")
val DEFAULT_SEARCH_FILTERS: List<String> = listOf("all", "article", "video", "goods")
val DEFAULT_FORUM_BLOCKS: List<String> = listOf("tabs", "plates", "posts")
val DEFAULT_NOTE_CARD_FIELDS: List<String> = listOf("author", "lv", "likes", "badges")
val DEFAULT_READER_ACTIONS: List<String> = listOf("like", "fav", "comment", "say")
val DEFAULT_PROFILE_TABS: List<String> = listOf("works", "private", "fav", "liked")
val DEFAULT_AUTHOR_BLOCKS: List<String> = listOf("banner", "bio", "stats", "follow", "works")
val DEFAULT_PROFILE_HEADER_BLOCKS: List<String> = listOf("banner", "bio", "stats", "buttons")

/**
 * 全局配置单例。
 *
 * - [state] 始终有默认值，首次加载完成前页面按默认值渲染。
 * - [load] 失败时静默保持当前值（不抛），成功后 5 分钟内重复调用直接命中内存缓存。
 * - 品牌色在解析成功后写入 [McmColors]，非法色值不会覆盖现有品牌色。
 */
object AppConfig {
    private const val ACTION = "mobile_community_get_circles"
    private const val CACHE_TTL_MS = 5 * 60 * 1000L
    private val BRAND_REGEX = Regex("^#[0-9a-fA-F]{6}$")

    private val DENSITIES = setOf("compact", "normal", "loose")
    private val LAYOUTS = setOf("waterfall", "list", "grid")
    private val COVER_RATIOS = setOf("auto", "1x1", "4x3", "16x9")

    private const val PREFS_NAME = "mcm_session"
    private const val KEY_CONFIG_JSON = "cached_app_config"

    @Volatile
    private var appContext: Context? = null
    @Volatile
    private var restored = false

    private val _state = MutableStateFlow(AppConfigState())
    val state: StateFlow<AppConfigState> = _state.asStateFlow()

    private val mutex = Mutex()
    private var loadedAt = 0L

    /**
     * 启动时调用（幂等）：恢复上次成功拉取的配置快照，避免首帧按默认样式渲染
     * （例如论坛设为动态九宫格，先闪一下大卡片再切过去）。
     * 使用纯 SharedPreferences 同步读取，不发网络请求。
     */
    fun init(context: Context) {
        if (restored) return
        synchronized(this) {
            if (restored) return
            val ctx = context.applicationContext
            appContext = ctx
            val raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_CONFIG_JSON, null)
            if (!raw.isNullOrBlank()) {
                runCatching {
                    val root = JSONObject(raw)
                    val next = parse(root)
                    _state.value = next.copy(loaded = true)
                    applyRuntime(root, next)
                }
            }
            restored = true
        }
    }

    /** 清除本地配置快照（切换站点后调用，避免把旧站点样式带到新站点）。 */
    fun clearCache() {
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()?.remove(KEY_CONFIG_JSON)?.apply()
        loadedAt = 0L
        _state.value = AppConfigState()
    }

    private fun persistConfig(rawJson: String) {
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()?.putString(KEY_CONFIG_JSON, rawJson)?.apply()
    }

    private fun applyRuntime(root: JSONObject, next: AppConfigState) {
        // 只接受合法 #RRGGBB；非法值不写入全局品牌色
        val rawBrand = root.optJSONObject("theme")?.optString("brand").orEmpty()
        if (BRAND_REGEX.matches(rawBrand)) {
            McmColors.setBrand(rawBrand)
        }
        // 全局设计令牌：圆角（跟随主题圆角 / 8 派生）、间距密度、卡片风格
        McmRadius.applyScale(next.theme.radius.coerceIn(4, 24) / 8f)
        McmSpace.applyScale(
            when (next.theme.density) {
                "compact" -> 0.88f
                "loose" -> 1.12f
                else -> 1f
            }
        )
        McmFx.applyCardStyle(next.theme.cardStyle)
    }

    /**
     * 拉取配置并应用；[force] 为 true 时跳过后台 5 分钟缓存。
     * 网络/解析失败不抛异常，也不更新缓存时间（下次调用可重试）。
     */
    suspend fun load(force: Boolean = false) {
        mutex.withLock {
            val now = SystemClock.elapsedRealtime()
            if (!force && loadedAt != 0L && now - loadedAt < CACHE_TTL_MS) return@withLock

            try {
                val envelope = ApiClient.post(ACTION, emptyMap())
                val root = envelope.data.firstOrNull() ?: return@withLock
                val next = parse(root)
                _state.value = next.copy(loaded = true, fresh = true)
                applyRuntime(root, next)
                persistConfig(root.toString())
                loadedAt = now
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // 拉取失败：结束等待，回退到快照/默认配置（fresh=true 不阻塞页面）
                _state.value = _state.value.copy(loaded = true, fresh = true)
            }
        }
    }

    /**
     * 仅测试/截图用：按与线上 [load] 同一套 [parse] 解析配置根（不修改全局状态）。
     * 入参为 get_circles 响应的 `data` 对象。
     */
    internal fun parseForTest(root: JSONObject): AppConfigState = parse(root).copy(loaded = true, fresh = true)

    /**
     * 仅测试/截图用：按线上同一路径应用一份配置（解析 → 全局 state → 运行态令牌：品牌色/圆角/密度/卡片风格）。
     * 用于让截图测试反映站点真实下发的配置，而不是 [AppConfigState] 默认值。
     */
    internal fun applyForTest(root: JSONObject) {
        val next = parse(root)
        _state.value = next.copy(loaded = true, fresh = true)
        applyRuntime(root, next)
    }

    /** 仅测试/截图用：复位全局配置与默认设计令牌（品牌红 / 圆角 1× / 密度 1× / border）。 */
    internal fun resetForTest() {
        _state.value = AppConfigState()
        McmColors.setBrand("#FF2442")
        McmRadius.applyScale(1f)
        McmSpace.applyScale(1f)
        McmFx.applyCardStyle("border")
    }

    private fun parse(root: JSONObject): AppConfigState {
        val themeObj = root.optJSONObject("theme")
        val theme = AppThemeConfig(
            brandName = themeObj.text("brandName", "麦麦").ifBlank { "麦麦" },
            brand = themeObj.text("brand", "#FF2442").takeIf { BRAND_REGEX.matches(it) } ?: "#FF2442",
            radius = themeObj?.optInt("radius", 8)?.takeIf { it >= 0 } ?: 8,
            density = themeObj.text("density", "normal").takeIf { it in DENSITIES } ?: "normal",
            fontScale = themeObj?.optInt("fontScale", 100)?.takeIf { it in setOf(90, 100, 110, 120) }?.let { it / 100f } ?: 1f,
            cardStyle = themeObj.text("cardStyle", "border").takeIf { it in setOf("flat", "border", "shadow") } ?: "border",
            layout = themeObj.text("layout", "waterfall").takeIf { it in LAYOUTS } ?: "waterfall",
            coverRatio = themeObj.text("coverRatio", "auto").takeIf { it in COVER_RATIOS } ?: "auto",
        )

        val modsObj = root.optJSONObject("mods")
        val mods = AppMods(
            attachment = modsObj.bool("attachment"),
            score = modsObj.bool("score"),
            report = modsObj.bool("report"),
            toc = modsObj.bool("toc"),
            drafts = modsObj.bool("drafts"),
            blacklist = modsObj.bool("blacklist"),
            poster = modsObj.bool("poster"),
        )

        val orgObj = root.optJSONObject("org")
        val org = AppOrg(
            name = orgObj.text("name"),
            company = orgObj.text("company"),
            contact = orgObj.text("contact"),
            privacyUrl = orgObj.text("privacyUrl"),
            agreementUrl = orgObj.text("agreementUrl"),
            copyright = orgObj.text("copyright"),
            icp = orgObj.text("icp"),
        )

        val accountObj = root.optJSONObject("account")
        val legacyOauth = accountObj == null
        val account = if (accountObj == null) {
            AccountCapabilities()
        } else {
            AccountCapabilities(
                closeSign = accountObj.bool("closeSign", false),
                closeSignin = accountObj.bool("closeSignin", false),
                closeSignup = accountObj.bool("closeSignup", false),
                signupOpen = accountObj.bool("signupOpen", true),
                passwordLoginOpen = accountObj.bool("passwordLoginOpen", true),
                nopassLoginOpen = accountObj.bool("nopassLoginOpen", false),
                signinPhone = accountObj.bool("signinPhone", false),
                inviteCode = accountObj.text("inviteCode", "close"),
                inviteRequired = accountObj.bool("inviteRequired", false),
                signupCaptcha = accountObj.bool("signupCaptcha", false),
                signupCaptchaType = accountObj.text("signupCaptchaType", "email"),
                signupNoRepass = accountObj.bool("signupNoRepass", true),
                signupVerify = accountObj.bool("signupVerify", false),
                signupVerifyType = accountObj.text("signupVerifyType", "slider"),
                signinNopass = accountObj.bool("signinNopass", false),
                signinNopassType = accountObj.text("signinNopassType", "email"),
                signinVerify = accountObj.bool("signinVerify", false),
                signinVerifyType = accountObj.text("signinVerifyType", "slider"),
                vipEnabled = accountObj.bool("vipEnabled", false),
                incomeEnabled = accountObj.bool("incomeEnabled", false),
                rebateEnabled = accountObj.bool("rebateEnabled", false),
                signinNopassActive = accountObj.text("signinNopassActive", "nopas"),
                resetCaptchaType = accountObj.text("resetCaptchaType", "email"),
                agreement = accountObj.bool("agreement", false),
                agreementCheck = accountObj.bool("agreementCheck", false),
                bindPhone = accountObj.bool("bindPhone", true),
                emailCaptch = accountObj.bool("emailCaptch", true),
                mandatoryBind = accountObj.text("mandatoryBind", "close"),
                bindReminder = accountObj.text("bindReminder", "close"),
                oauth = accountObj.strList("oauth")?.filter { it.isNotBlank() }?.distinct() ?: emptyList(),
                oauthSupported = accountObj.strList("oauthSupported") ?: emptyList(),
            )
        }

        return AppConfigState(
            perPage = root.optInt("per_page", 10).takeIf { it > 0 } ?: 10,
            pullRefresh = root.bool("pullRefresh", true),
            homeTabsOn = root.bool("homeTabsOn", true),
            homeForumEntry = root.bool("homeForumEntry", true),
            homeModules = root.sortableList("homeModules")
                ?.filter { it in setOf("notice", "channels", "banner") }
                ?.distinct()
                ?.takeIf { it.isNotEmpty() }
                ?: listOf("notice", "channels", "banner"),
            theme = theme,
            mods = mods,
            org = org,
            homeTabs = root.objects("homeTabs"),
            channels = root.objects("channels"),
            shopNav = parseShopNav(root),
            shopSlides = parseSlides(root, "shopSlides"),
            shopCats = parseShopCats(root),
            banner = parseSlides(root, "banner"),
            notice = parseNotice(root),
            shopBannerOn = root.bool("shopBannerOn", true),
            shopSorts = root.strList("shopSorts")?.takeIf { it.isNotEmpty() } ?: DEFAULT_SHOP_SORTS,
            profileEntries = root.strList("profileEntries")?.takeIf { it.isNotEmpty() } ?: DEFAULT_PROFILE_ENTRIES,
            profileEntryOrder = root.sortableList("profileEntryOrder") ?: emptyList(),
            profileEntryLabels = root.bool("profileEntryLabels", true),
            readerBlocks = root.strList("readerBlocks") ?: DEFAULT_READER_BLOCKS,
            readerRelatedSource = root.text("readerRelatedSource", "same").takeIf { it in setOf("same", "latest", "views") } ?: "same",
            shopCardFields = root.strList("shopCardFields")?.takeIf { it.isNotEmpty() } ?: DEFAULT_SHOP_CARD_FIELDS,
            shopDetailBlocks = root.strList("shopDetailBlocks")?.takeIf { it.isNotEmpty() } ?: DEFAULT_SHOP_DETAIL_BLOCKS,
            publishFields = root.strList("publishFields")?.takeIf { it.isNotEmpty() } ?: DEFAULT_PUBLISH_FIELDS,
            messageTabs = root.strList("messageTabs")?.takeIf { it.isNotEmpty() } ?: DEFAULT_MESSAGE_TABS,
            searchFilters = root.strList("searchFilters")?.takeIf { it.isNotEmpty() } ?: DEFAULT_SEARCH_FILTERS,
            searchFilterOrder = root.sortableList("searchFilterOrder") ?: emptyList(),
            bannerAutoplay = root.bool("bannerAutoplay", true),
            bannerDots = root.bool("bannerDots", true),
            forumBlocks = root.strList("forumBlocks")?.takeIf { it.isNotEmpty() } ?: DEFAULT_FORUM_BLOCKS,
            forumStyle = root.text("forumStyle", "card").takeIf { it in setOf("card", "moment", "feed") } ?: "card",
            noteCardFields = root.strList("noteCardFields")?.takeIf { it.isNotEmpty() } ?: DEFAULT_NOTE_CARD_FIELDS,
            readerActions = root.strList("readerActions")?.takeIf { it.isNotEmpty() } ?: DEFAULT_READER_ACTIONS,
            postRewards = root.optBoolean("postRewards", false),
            commentImages = root.optBoolean("commentImages", false),
            profileTabs = root.strList("profileTabs")?.takeIf { it.isNotEmpty() } ?: DEFAULT_PROFILE_TABS,
            profileTabOrder = root.sortableList("profileTabOrder") ?: emptyList(),
            authorBlocks = root.strList("authorBlocks") ?: DEFAULT_AUTHOR_BLOCKS,
            authorWorksSource = root.text("authorWorksSource", "post").takeIf { it in setOf("all", "post", "forum", "shop") } ?: "post",
            authorWorksSort = root.text("authorWorksSort", "latest").takeIf { it in setOf("latest", "views", "comment") } ?: "latest",
            searchHistory = root.bool("searchHistory", true),
            searchHot = root.bool("searchHot", true),
            emptyTextHome = root.text("emptyTextHome"),
            emptyTextMsg = root.text("emptyTextMsg"),
            profileHeaderBlocks = root.strList("profileHeaderBlocks")?.takeIf { it.isNotEmpty() } ?: DEFAULT_PROFILE_HEADER_BLOCKS,
            shopColumns = root.optInt("shopColumns", 2).let { if (it == 1) 1 else 2 },
            shopModules = root.sortableList("shopModules")
                ?.filter { it in setOf("search", "banner", "nav", "sort") }
                ?.distinct()
                ?.takeIf { it.isNotEmpty() }
                ?: listOf("search", "banner", "nav", "sort"),
            publishDefaultType = root.text("publishDefaultType"),
            homeColumns = root.optInt("homeColumns", 2).let { if (it == 1) 1 else 2 },
            homeStyle = root.text("homeStyle", "waterfall").takeIf { it in setOf("waterfall", "moment") } ?: "waterfall",
            publishDefaultCat = root.text("publishDefaultCat"),
            coverRatio = root.text("coverRatio", "auto").takeIf { it in setOf("auto", "1x1", "4x3", "16x9") } ?: "auto",
            searchDefaultFilter = root.text("searchDefaultFilter", "all").takeIf { it in setOf("all", "article", "goods") } ?: "all",
            bottomBadgeOn = root.bool("bottomBadgeOn", true),
            searchPlaceholder = root.text("textSearchPlaceholder"),
            commentPlaceholder = root.text("textCommentPlaceholder"),
            medalsEnabled = root.bool("medalsEnabled", true),
            bannerRatio = root.text("bannerRatio", "2.2").takeIf { it in setOf("2.2", "16:9", "4:3", "3:1") } ?: "2.2",
            profileDefaultTab = root.text("profileDefaultTab", "works").takeIf { it in setOf("works", "private", "fav", "liked") } ?: "works",
            commentDefaultSort = if (root.text("commentDefaultSort", "new") == "hot") "hot" else "new",
            shopCardRatio = root.text("shopCardRatio", "auto").takeIf { it in setOf("auto", "1x1", "4x3", "16x9") } ?: "auto",
            regUrl = root.text("regUrl"),
            lostPassUrl = root.text("lostPassUrl"),
            oauthWechat = legacyOauth && (root.bool("oauthWechat", false) || root.optJSONObject("oauth")?.optBoolean("weixin", false) == true) || (!legacyOauth && account.oauth.contains("weixin")),
            oauthQq = legacyOauth && (root.bool("oauthQq", false) || root.optJSONObject("oauth")?.optBoolean("qq", false) == true) || (!legacyOauth && account.oauth.contains("qq")),
            oauthWeibo = legacyOauth && (root.bool("oauthWeibo", false) || root.optJSONObject("oauth")?.optBoolean("weibo", false) == true) || (!legacyOauth && account.oauth.contains("weibo")),
            account = account,
            bottomTabs = root.optJSONArray("bottomTabs")?.let { arr ->
                val out = ArrayList<BottomTabCfg>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val k = o.optString("key", "")
                    if (k !in setOf("home", "shop", "message", "me", "forum")) continue
                    val label = o.optString("label", "").trim().ifBlank { defaultBottomTabLabel(k) }
                    out.add(BottomTabCfg(k, label))
                }
                out.takeIf { it.size >= 2 }
            } ?: DEFAULT_BOTTOM_TABS,
            bottomTabText = root.bool("bottomTabText", true),
        )
    }

    /** banner / shopSlides：都是 [{img,text,url}]，空 img 的条目跳过（与 H5 一致，不渲染空白色块）。 */
    private fun parseSlides(root: JSONObject, key: String): List<AppSlide> =
        root.objects(key).mapNotNull { o ->
            val img = o.text("img")
            if (img.isBlank()) return@mapNotNull null
            AppSlide(img = img, text = o.text("text"), url = o.text("url"))
        }

    /** shopNav：由 shop_nav_payload() 下发，按 sort 升序；空数组保留空（页面仍显示自己的排序条）。 */
    /** circleGroups.shop → 商城分类（只取 shop 分组；tax>0 且 name 非空，按 tax 去重）。 */
    private fun parseShopCats(root: JSONObject): List<ShopCat> {
        val arr = root.optJSONObject("circleGroups")?.optJSONArray("shop") ?: return emptyList()
        val out = ArrayList<ShopCat>(arr.length())
        val seen = HashSet<Int>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val tax = o.optInt("tax", 0)
            val name = o.optString("name", "").trim()
            if (tax <= 0 || name.isBlank() || !seen.add(tax)) continue
            out.add(ShopCat(tax = tax, name = name))
        }
        return out
    }

    private fun parseShopNav(root: JSONObject): List<AppShopNavItem> =
        root.objects("shopNav")
            .mapNotNull { o ->
                val name = o.text("name")
                if (name.isBlank()) return@mapNotNull null
                AppShopNavItem(
                    icon = o.text("icon", "grid"),
                    name = name,
                    action = o.text("action", "filter_all"),
                    url = o.text("url"),
                    sort = o.optInt("sort", 0),
                )
            }
            .sortedBy { it.sort }

    /**
     * notice：插件当前下发 {text,url} 或 null；兼容纯字符串、数组（取第一条有文字的）、
     * 以及 url 字段叫 notice_url 的写法。没有文字视为无公告。
     */
    private fun parseNotice(root: JSONObject): AppNotice? {
        if (!root.has("notice") || root.isNull("notice")) return null
        val fallbackUrl = root.optString("notice_url").orEmpty()
        fun fromObj(o: JSONObject): AppNotice? {
            val text = o.optString("text").ifBlank { o.optString("content") }.ifBlank { o.optString("title") }
            if (text.isBlank()) return null
            val url = o.optString("url").ifBlank { o.optString("notice_url") }.ifBlank { fallbackUrl }
            return AppNotice(text = text, url = url)
        }
        return when (val v = root.opt("notice")) {
            is JSONObject -> fromObj(v)
            is org.json.JSONArray -> (0 until v.length()).firstNotNullOfOrNull { i ->
                when (val item = v.opt(i)) {
                    is JSONObject -> fromObj(item)
                    is String -> item.takeIf { it.isNotBlank() }?.let { AppNotice(text = it, url = fallbackUrl) }
                    else -> null
                }
            }
            is String -> v.takeIf { it.isNotBlank() }?.let { AppNotice(text = it, url = fallbackUrl) }
            else -> null
        }
    }

    // ── JSON 宽容解析（布尔兼容 true/false、1/0、"1"/"true"；缺省用 fallback）──

    private fun JSONObject?.bool(key: String, fallback: Boolean = true): Boolean {
        if (this == null || !has(key) || isNull(key)) return fallback
        return when (val v = opt(key)) {
            is Boolean -> v
            is Number -> v.toInt() != 0
            is String -> v.trim() == "1" || v.trim().equals("true", ignoreCase = true)
            else -> fallback
        }
    }

    private fun JSONObject?.text(key: String, fallback: String = ""): String {
        if (this == null || !has(key) || isNull(key)) return fallback
        return optString(key, fallback).ifBlank { fallback }
    }

    /** 字符串数组（缺失/非数组返回 null，用于区分「未下发」与「空数组」）。 */
    private fun JSONObject.strList(key: String): List<String>? {
        if (!has(key) || isNull(key)) return null
        val arr = optJSONArray(key) ?: return null
        val out = ArrayList<String>(arr.length())
        for (i in 0 until arr.length()) {
            val v = arr.opt(i)
            if (v is String) {
                out.add(v)
            } else if (v is JSONObject) {
                // 兼容对象数组：{key/id/name}
                val s = v.optString("key").ifBlank { v.optString("id") }.ifBlank { v.optString("name") }
                if (s.isNotBlank()) out.add(s)
            }
        }
        return out
    }

    private fun JSONObject?.objects(key: String): List<JSONObject> {
        val arr = this?.optJSONArray(key) ?: return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
    }
}

/** CSF sortable 字段：有序 {key: 0/1} 对象 → 按顺序返回开启的 key；兼容纯字符串数组。旧插件不下发返回 null。 */
private fun JSONObject.sortableList(key: String): List<String>? {
    if (!has(key) || isNull(key)) return null
    val v = opt(key) ?: return null
    val out = ArrayList<String>()
    if (v is JSONArray) {
        for (i in 0 until v.length()) {
            val x = v.optString(i, "")
            if (x.isNotBlank()) out.add(x)
        }
    } else if (v is JSONObject) {
        val it = v.keys()
        while (it.hasNext()) {
            val k = it.next()
            val ok = when (val x = v.opt(k)) {
                is Boolean -> x
                is Number -> x.toInt() != 0
                is String -> x == "1" || x.equals("true", ignoreCase = true)
                else -> false
            }
            if (ok) out.add(k)
        }
    }
    return out.takeIf { it.isNotEmpty() }
}
