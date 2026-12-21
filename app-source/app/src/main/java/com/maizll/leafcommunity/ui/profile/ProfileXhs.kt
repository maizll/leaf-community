package com.maizll.leafcommunity.ui.profile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.AppMods
import com.maizll.leafcommunity.data.DEFAULT_PROFILE_ENTRIES
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.data.User
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmAvatar
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.McmNoteCard
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.nav.McmTabReselect
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmProfile
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import com.maizll.leafcommunity.ui.theme.McmSize
import com.maizll.leafcommunity.ui.theme.McmText
import kotlinx.coroutines.CancellationException
import java.util.Locale

/**
 * 「安静编辑感」我的页。
 *
 * 整页是一个 LazyVerticalStaggeredGrid(2)，头部 / 功能入口白卡 / Tab 都是整行 item（FullLine），
 * 随列表一起滚走；顶栏由本页自绘：封面透明白字 → 上滑过封面后纸色实底 + 1dp line（无封面直接 ink）。
 * 笔记区复用 [McmNoteCard]：「作品」去作者行、只留「♡ 数 · 时间」，收藏 / 赞过保留作者。
 *
 * 结构（数值全部来自 McmProfile / McmSize）：
 *   banner(156dp，顶部 116dp 压暗 / 底部轻压暗) → 头像(76dp，3dp 纸色环，上压 32dp)
 *   → 昵称 20sp Bold + 中性 LV 胶囊 → 落叶号 12sp（视觉 24dp / 热区 48dp，整行可点复制）
 *   → 简介 14/22 两行 → 数据行（3 等分，20/700 tnum，高 52dp）
 *   → 两个等宽 44dp 圆角 12 按钮（主：brandFill 红底白字；次：surface + 1dp line2 + ink）
 *   → 「常用功能」白卡（surface / R16 / 1dp 描边，5 列网格，行间 1dp 细线）
 *   → 等宽内容 Tab（高 44dp，指示条 16×2 ink）→ 双列笔记（列距 12、行距 16）。
 *
 * 功能入口数量、顺序与标签显隐仍由后台 profileEntries / profileEntryOrder / profileEntryLabels 决定。
 *
 * 颜色、字号、圆角全部走 McmColors / McmFont / McmRadius（夜间与品牌换色自适应）。
 */
internal object McmProfileChrome {
    /** 我的页沉浸顶栏是否已落到纸色实底（McmApp 用来切换系统状态栏图标明暗）。 */
    var topBarSolid by mutableStateOf(false)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProfileXhsScreen(
    user: User?,
    errorText: String?,
    refreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onRetryRefresh: () -> Unit,
    onLogin: () -> Unit,
    onEntry: (String) -> Unit,
    onShare: () -> Unit,
    onOpenPost: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val userId = user?.id ?: 0L

    // ── 笔记列表状态（沿用原来的 ProfileApi.getMyPosts 与分页语义）──
    val cfg by AppConfig.state.collectAsState()
    // 内容 Tab 顺序 DIY：按后台顺序排列（未在顺序表中的保持原相对顺序），显示由 profileTabs 控制
    val tabRank = cfg.profileTabOrder.withIndex().associate { it.value to it.index }
    val tabs = PROFILE_POST_TABS.sortedBy { tabRank[it.key] ?: Int.MAX_VALUE }
        .filter { it.key in cfg.profileTabs }.ifEmpty { PROFILE_POST_TABS }
    // 默认 Tab：后台配置的 Tab 开启时优先，否则回退第一个可用 Tab
    var selected by remember(userId) {
        mutableStateOf(tabs.firstOrNull { it.key == cfg.profileDefaultTab }?.key ?: tabs.first().key)
    }
    var items by remember(userId) { mutableStateOf<List<PostItem>>(emptyList()) }
    var page by remember(userId) { mutableIntStateOf(1) }
    var hasMore by remember(userId) { mutableStateOf(false) }
    var loading by remember(userId) { mutableStateOf(userId > 0L) }
    var loaded by remember(userId) { mutableStateOf(false) }
    var error by remember(userId) { mutableStateOf<String?>(null) }
    var reloadKey by remember(userId) { mutableIntStateOf(0) }
    /** 本页下拉刷新中（与 Session.refreshing 任一为 true 时显示转圈）。 */
    var listRefreshing by remember(userId) { mutableStateOf(false) }
    // 当前选中的 tab 被后台关掉时切到第一个可用项
    LaunchedEffect(tabs) {
        if (tabs.none { it.key == selected }) {
            loading = userId > 0L
            selected = tabs.first().key
            page = 1
            items = emptyList()
            hasMore = false
            loaded = false
            error = null
        }
    }

    LaunchedEffect(userId, selected, page, reloadKey) {
        if (userId <= 0L) return@LaunchedEffect
        loading = true
        error = null
        try {
            val res = ProfileApi.getMyPosts(selected, userId, page)
            items = if (page <= 1) res.items else items + res.items
            hasMore = res.hasMore
            loaded = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.ifBlank { "加载失败" } ?: "加载失败"
        } finally {
            loading = false
            listRefreshing = false
        }
    }

    // ── 沉浸顶栏状态：有封面时透明白字浮在封面上，上滑过封面后转纸色实底 + 1dp line；无封面直接 ink ──
    val showBanner = "banner" in cfg.profileHeaderBlocks
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val gridState = rememberLazyStaggeredGridState()
    // 状态栏高度也要扣除：否则滚动到最后一段时背景已透明、白字会印在浅色页面上看不清。
    val thresholdPx = with(LocalDensity.current) {
        (McmProfile.coverHeight - McmSize.header - statusTop).coerceAtLeast(0.dp).toPx()
    }
    val barSolid by remember(showBanner, thresholdPx) {
        derivedStateOf {
            !showBanner || gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > thresholdPx
        }
    }
    LaunchedEffect(McmTabReselect.tick) {
        if (gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0) {
            gridState.animateScrollToItem(0)
        }
    }
    SideEffect { McmProfileChrome.topBarSolid = barSolid }
    DisposableEffect(Unit) { onDispose { McmProfileChrome.topBarSolid = false } }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg),
    ) {
        // 下拉刷新：同时刷新资料（Session.refreshMe）与当前内容 Tab 第一页
        PullToRefreshBox(
            isRefreshing = refreshing || listRefreshing,
            onRefresh = {
                if (userId > 0L) {
                    listRefreshing = true
                    if (page != 1) page = 1
                    reloadKey++
                }
                onRefresh()
            },
            modifier = Modifier.fillMaxSize(),
        ) {
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(2),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = McmProfile.gutter,
                end = McmProfile.gutter,
                top = if (showBanner) 0.dp else statusTop + McmSize.header,
                bottom = McmSpace.s6,
            ),
            horizontalArrangement = Arrangement.spacedBy(McmProfile.noteColGap),
            verticalItemSpacing = 0.dp,
        ) {
        // 头部整块：banner + 头像 + 昵称 + 数据 + 按钮，随列表滚走；自带块间留白
        item(key = "xhs-header", span = StaggeredGridItemSpan.FullLine) {
            XhsHeader(
                user = user,
                guestError = if (user == null) errorText else null,
                onLogin = onLogin,
                onEdit = { onEntry("edit") },
                onShare = onShare,
            )
        }

        if (user != null && !errorText.isNullOrBlank()) {
            item(key = "xhs-refresh-error", span = StaggeredGridItemSpan.FullLine) {
                RefreshErrorRow(errorText, onRetryRefresh)
            }
        }

        // 功能入口：5×2 满行（或按入口数整除的列数），末尾残行整体居中
        item(key = "xhs-tools", span = StaggeredGridItemSpan.FullLine) {
            XhsToolsGrid(onClick = { key -> if (user == null) onLogin() else onEntry(key) })
        }

        if (user != null) {
            item(key = "xhs-tabs", span = StaggeredGridItemSpan.FullLine) {
                XhsPostTabs(
                    tabs = tabs,
                    selected = selected,
                    onSelect = { key ->
                        if (key != selected) {
                            // 先置 loading 再清列表：避免清空后、请求发出前闪一帧空白
                            loading = true
                            selected = key
                            page = 1
                            items = emptyList()
                            hasMore = false
                            loaded = false
                            error = null
                        }
                    },
                )
            }

            when {
                loading && items.isEmpty() -> item(key = "xhs-posts-loading", span = StaggeredGridItemSpan.FullLine) {
                    ProfilePostsSkeleton()
                }

                error != null && items.isEmpty() -> item(key = "xhs-posts-error", span = StaggeredGridItemSpan.FullLine) {
                    GridError(
                        message = error.orEmpty(),
                        onRetry = {
                            page = 1
                            reloadKey++
                        },
                    )
                }

                loaded && items.isEmpty() -> item(key = "xhs-posts-empty", span = StaggeredGridItemSpan.FullLine) {
                    GridMessage(profileEmptyMessage(selected))
                }

                else -> {
                    itemsIndexed(
                        items = items,
                        key = { _, item -> "post-${item.id}" },
                    ) { _, item ->
                        McmNoteCard(
                            item = item,
                            // 与首页同一套按 id 稳定派生的宽高比：刷新前后不跳版
                            imageRatio = profileNoteRatio(item.id),
                            modifier = Modifier.padding(bottom = McmProfile.noteRowGap),
                            // 作品：身份已知，去掉作者行，标题下只留「♡ 数 · 时间」；收藏 / 赞过保留作者
                            showAuthorRow = selected != "works",
                            metaTime = selected == "works",
                            onClick = { onOpenPost(item.id) },
                        )
                    }

                    item(key = "xhs-posts-footer", span = StaggeredGridItemSpan.FullLine) {
                        PostsFooter(
                            loading = loading,
                            error = error,
                            hasMore = hasMore,
                            hasItems = items.isNotEmpty(),
                            onLoadMore = { page++ },
                            onRetry = { reloadKey++ },
                        )
                    }
                }
            }
        } else {
            item(key = "xhs-guest-hint", span = StaggeredGridItemSpan.FullLine) {
                GuestHint(onLogin = onLogin)
            }
        }
        }
        }

        // 顶栏浮层：状态栏 + 52dp 顶栏，白字 → 纸色实底
        val barBg by animateColorAsState(
            targetValue = if (barSolid) McmColors.bg else Color.Transparent,
            animationSpec = tween(160),
            label = "profileBarBg",
        )
        val barInk by animateColorAsState(
            targetValue = if (barSolid) McmColors.text else Color.White,
            animationSpec = tween(160),
            label = "profileBarInk",
        )
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .background(barBg)
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(McmSize.header)
                    .padding(horizontal = McmProfile.gutter),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "我的",
                    fontSize = McmFont.display,
                    lineHeight = McmFont.displayLine,
                    fontWeight = FontWeight.Bold,
                    color = barInk,
                    maxLines = 1,
                )
            }
            if (barSolid) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(McmColors.line),
                )
            }
        }
    }
}

// ───────────────────────────── 头部 ─────────────────────────────

@Composable
private fun XhsHeader(
    user: User?,
    guestError: String?,
    onLogin: () -> Unit,
    onEdit: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val toast = LocalMcmToast.current
    val hCfg by AppConfig.state.collectAsState()
    val showBanner = "banner" in hCfg.profileHeaderBlocks
    val showBio = "bio" in hCfg.profileHeaderBlocks
    val showStats = "stats" in hCfg.profileHeaderBlocks
    val showButtons = "buttons" in hCfg.profileHeaderBlocks

    fun copyText(text: String, label: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        if (cm == null) {
            toast.show("复制失败")
            return
        }
        runCatching { cm.setPrimaryClip(ClipData.newPlainText(label, text)) }
            .onSuccess { toast.show("已复制$label") }
            .onFailure { toast.show("复制失败") }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (showBanner) {
            // 背景始终有中性灰渐变兜底：bg 为空或图片加载失败时不再出现大块灰色裂图占位
            Box(
                modifier = Modifier
                    .bleedHorizontal(McmProfile.gutter)
                    .fillMaxWidth()
                    .height(McmProfile.coverHeight)
                    .background(
                        Brush.linearGradient(
                            listOf(McmColors.coverStart, McmColors.coverMid, McmColors.coverEnd),
                        ),
                    ),
            ) {
                if (user != null && user.bg.isNotBlank()) {
                    McmImage(
                        model = user.bg,
                        contentDescription = "主页背景",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        background = Color.Transparent,
                        errorPlaceholder = {},
                    )
                }
                // 顶部 116dp 压暗渐变（承载状态栏 + 52dp 透明顶栏白字）
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(McmProfile.coverScrimHeight)
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0f to Color(0x66000000),
                                    0.55f to Color(0x26000000),
                                    1f to Color.Transparent,
                                ),
                            ),
                        ),
                )
                // 底部轻微压暗，头像与纸色内容过渡更自然
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0f to Color.Transparent,
                                    0.62f to Color.Transparent,
                                    1f to McmColors.coverScrimStrong,
                                ),
                            ),
                        ),
                )
            }
        }

        Column(
            // 外层栅格 contentPadding 已提供 16dp 页边距，这里不再重复加，
            // 否则头像/昵称/数据行/按钮会比下方入口网格多缩进 16dp（不对称）
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (!showBanner) Spacer(Modifier.height(McmProfile.gutter))

            // 头像独占一行（小红书式），有封面时向上压 32dp
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (showBanner) Modifier.pullUp(McmProfile.avatarOverlap) else Modifier),
                verticalAlignment = Alignment.Top,
            ) {
                if (user != null) {
                    val name = user.name.ifBlank { user.login.ifBlank { "用户" } }
                    if (showBanner) {
                        Box(
                            modifier = Modifier
                                .size(McmProfile.avatar + McmProfile.avatarRing * 2f)
                                .clip(CircleShape)
                                .background(McmColors.bg)
                                .padding(McmProfile.avatarRing),
                        ) {
                            McmAvatar(url = user.avatar, name = name, size = McmProfile.avatar)
                        }
                    } else {
                        McmAvatar(url = user.avatar, name = name, size = McmProfile.avatar)
                    }
                } else {
                    McmAvatar(url = null, name = "访客", size = McmProfile.avatar)
                }
            }

            Spacer(Modifier.height(McmProfile.nameTop))

            // 昵称 18sp Bold + 勋章 + 中性 LV 胶囊（唯一三级文字之一）
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (user != null) {
                        user.name.ifBlank { user.login.ifBlank { "未命名用户" } }
                    } else {
                        "落叶访客"
                    },
                    fontSize = McmFont.display,
                    lineHeight = McmFont.displayLine,
                    fontWeight = FontWeight.Bold,
                    color = McmColors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (user != null) {
                    if (user.medalIcon.isNotBlank()) {
                        Spacer(Modifier.width(6.dp))
                        McmImage(
                            model = user.medalIcon,
                            contentDescription = "勋章 ${user.medalName}",
                            modifier = Modifier.size(McmProfile.medalSize),
                            shape = CircleShape,
                            background = McmColors.bg2,
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    LevelCapsule(user.lv)
                }
            }

            if (user != null) {
                val login = user.login.trim()
                // 48dp 整行热区：点任意位置复制落叶号
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .touchRowHeight(visual = 24.dp, touch = McmProfile.touchMin)
                        .clip(RoundedCornerShape(McmRadius.sm))
                        .then(
                            if (login.isNotBlank()) {
                                Modifier.clickable(
                                    onClickLabel = "复制落叶号",
                                    role = Role.Button,
                                    onClick = { copyText(login, "落叶号") },
                                )
                            } else {
                                Modifier
                            },
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (login.isBlank()) "落叶号：-" else "落叶号：$login",
                        fontSize = McmFont.caption,
                        color = McmColors.text3,
                        style = McmText.tnum,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (login.isNotBlank()) {
                        Spacer(Modifier.width(McmProfile.toolGap))
                        Text(
                            text = "复制",
                            fontSize = McmFont.caption,
                            fontWeight = FontWeight.SemiBold,
                            color = McmColors.brandText,
                            maxLines = 1,
                        )
                    }
                }

                val bio = remember(user) {
                    user.raw.optString("bio")
                        .ifBlank { user.raw.optString("description") }
                        .trim()
                }
                if (showBio && bio.isNotBlank()) {
                    Spacer(Modifier.height(McmProfile.bioTop))
                    Text(
                        text = bio,
                        fontSize = McmFont.body,
                        lineHeight = McmFont.bodyLine22,
                        color = McmColors.text2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.heightIn(min = McmProfile.touchMin),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "登录后查看落叶号",
                        fontSize = McmFont.caption,
                        color = McmColors.text3,
                        maxLines = 1,
                    )
                }
                if (showBio) {
                    Spacer(Modifier.height(McmProfile.bioTop))
                    Text(
                        text = "登录后发布作品、收藏与点赞",
                        fontSize = McmFont.body,
                        lineHeight = McmFont.bodyLine22,
                        color = McmColors.text2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (showStats) {
                Spacer(Modifier.height(McmProfile.statsTop))
                StatsRow(user)
            }

            if (!guestError.isNullOrBlank()) {
                Spacer(Modifier.height(McmProfile.bioTop))
                Text(
                    text = "网络异常：$guestError",
                    fontSize = McmFont.caption,
                    color = McmColors.text3,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (showButtons) {
                Spacer(Modifier.height(McmProfile.buttonTop))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(McmProfile.buttonGap),
                ) {
                    if (user != null) {
                        XhsPillButton(
                            text = "编辑资料",
                            primary = true,
                            modifier = Modifier.weight(1f),
                            onClick = onEdit,
                        )
                        XhsPillButton(
                            text = "分享主页",
                            primary = false,
                            modifier = Modifier.weight(1f),
                            onClick = onShare,
                        )
                    } else {
                        XhsPillButton(
                            text = "登录",
                            primary = true,
                            modifier = Modifier.weight(1f),
                            onClick = onLogin,
                        )
                        XhsPillButton(
                            text = "分享主页",
                            primary = false,
                            modifier = Modifier.weight(1f),
                            onClick = onShare,
                        )
                    }
                }
            }
        }

        // 块间距 20dp
        Spacer(Modifier.height(McmProfile.blockGap))
    }
}

/** LV 胶囊：中性描边 + caption 灰字，不使用彩色底。 */
@Composable
private fun LevelCapsule(lv: Int) {
    val shape = RoundedCornerShape(McmRadius.full)
    Box(
        modifier = Modifier
            .height(20.dp)
            .border(1.dp, McmColors.line2, shape)
            .clip(shape)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "LV.$lv",
            fontSize = McmFont.caption,
            fontWeight = FontWeight.Normal,
            color = McmColors.text3,
            style = McmText.tnum,
            maxLines = 1,
        )
    }
}

/** 数据行：关注 / 粉丝 / 获赞，3 等分对称排布（数值 18sp，标签 12sp，点击区 48dp）。 */
@Composable
private fun StatsRow(user: User?) {
    val nav = LocalMcmNavigator.current
    val logged = user != null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(McmProfile.statsHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatItem(
            label = "关注",
            // 访客态不展示 0，改用占位符，避免像真实数据
            value = user?.let { compactCount(it.follow) } ?: "--",
            modifier = Modifier.weight(1f),
            interactive = logged,
            onClick = user?.let { u -> { nav.push("关注") { UserListScreen("follow", u.id) } } },
        )
        StatItem(
            label = "粉丝",
            value = user?.let { compactCount(it.fans) } ?: "--",
            modifier = Modifier.weight(1f),
            interactive = logged,
            onClick = user?.let { u -> { nav.push("粉丝") { UserListScreen("followed", u.id) } } },
        )
        StatItem(
            label = "获赞",
            value = user?.let { compactCount(it.likes) } ?: "--",
            modifier = Modifier.weight(1f),
            // 获赞没有可进入的页面：不做点击态，视觉上比可点的关注/粉丝低一档
            interactive = false,
        )
    }
}

@Composable
private fun StatItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val clickable = if (onClick != null) {
        Modifier
            .clip(RoundedCornerShape(McmRadius.sm))
            .clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    Column(
        modifier = modifier
            .height(McmProfile.statsHeight)
            .then(clickable)
            .semantics(mergeDescendants = true) { contentDescription = "$label $value" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = value,
            fontSize = McmFont.display,
            lineHeight = McmFont.displayLine,
            fontWeight = FontWeight.Bold,
            color = if (interactive) McmColors.text else McmColors.text2,
            style = McmText.tnum,
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = McmFont.caption,
            color = if (interactive) McmColors.text3 else McmColors.text4,
            maxLines = 1,
        )
    }
}

/** ≥1 万显示「万」，与首页笔记卡片、小红书一致。 */
private fun compactCount(n: Int): String {
    if (n < 10000) return n.coerceAtLeast(0).toString()
    val v = n / 1000.0
    val s = String.format(Locale.US, "%.1f", v)
    return (if (s.endsWith(".0")) s.dropLast(2) else s) + "万"
}

@Composable
private fun XhsPillButton(
    text: String,
    primary: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    // 用 Material3 官方按钮：自带 ripple / 状态语义 / 48dp 最小热区
    val shape = RoundedCornerShape(McmProfile.buttonRadius)
    val cpad = PaddingValues(horizontal = McmSpace.s4, vertical = 0.dp)
    val label: @Composable () -> Unit = {
        Text(
            text = text,
            fontSize = McmFont.noteTitle,
            lineHeight = McmFont.noteTitleLine,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
    if (primary) {
        Button(
            onClick = onClick,
            modifier = modifier.height(McmProfile.buttonHeight),
            shape = shape,
            colors = ButtonDefaults.buttonColors(
                containerColor = McmColors.brandFill,
                contentColor = McmColors.onBrand,
            ),
            contentPadding = cpad,
            content = { label() },
        )
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier.height(McmProfile.buttonHeight),
            shape = shape,
            border = BorderStroke(1.dp, McmColors.line2),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = McmColors.text),
            contentPadding = cpad,
            content = { label() },
        )
    }
}

// ───────────────────────────── 功能入口 ─────────────────────────────

internal data class ProfileEntry(val key: String, val label: String)

/** 与后台 DEFAULT_PROFILE_ENTRIES 顺序一致：会员 / 收益 / 钱包 / 订单 / 购物车 / 地址 / 草稿 / 打赏 / 签到 / 设置。 */
internal val PROFILE_ENTRIES = listOf(
    ProfileEntry("vip", "会员"),
    ProfileEntry("earnings", "收益"),
    ProfileEntry("wallet", "钱包"),
    ProfileEntry("orders", "订单"),
    ProfileEntry("cart", "购物车"),
    ProfileEntry("address", "地址"),
    ProfileEntry("drafts", "草稿"),
    ProfileEntry("rewards", "打赏"),
    ProfileEntry("checkin", "签到"),
    ProfileEntry("settings", "设置"),
)

/**
 * 插件后台「功能模块开关」与「我的」页入口的语义映射：
 *   - mods.drafts（云端草稿箱）↔ 草稿入口
 * 其余 mod（attachment / score / report / toc / blacklist / poster）在「我的」页没有对应入口，
 * 「打赏收款」是收款码配置，与 mods.poster（分享长图）不是同一功能，均不在此隐藏。
 */
internal fun visibleProfileEntries(
    mods: AppMods,
    entries: List<String> = DEFAULT_PROFILE_ENTRIES,
    order: List<String> = emptyList(),
): List<ProfileEntry> {
    val account = com.maizll.leafcommunity.data.AppConfig.state.value.account
    val enabled = PROFILE_ENTRIES.filter { entry ->
        val on = when (entry.key) {
            "vip" -> account.vipEnabled
            "earnings" -> account.incomeEnabled || account.rebateEnabled
            else -> entries.isEmpty() || entry.key in entries
        }
        when (entry.key) {
            "vip", "earnings" -> on
            "drafts" -> mods.drafts && on
            else -> on
        }
    }
    if (order.isEmpty()) return enabled
    // 后台「入口顺序 DIY」：按 sortable 顺序排列；不在顺序表里的入口排在后面（保持原相对顺序）
    val rank = order.withIndex().associate { it.value to it.index }
    return enabled.sortedBy { rank[it.key] ?: Int.MAX_VALUE }
}

/** 10 个入口的图标全部来自同一套线性图标（24 viewBox / 1.8 描边）。 */
private fun profileEntryIcon(key: String): ImageVector = when (key) {
    "vip" -> ProfileIcons.Crown
    "earnings" -> ProfileIcons.Trending
    "wallet" -> ProfileIcons.Wallet
    "orders" -> ProfileIcons.Receipt
    "cart" -> ProfileIcons.Cart
    "address" -> ProfileIcons.Pin
    "drafts" -> ProfileIcons.Note
    "rewards" -> ProfileIcons.Gift
    "checkin" -> ProfileIcons.CalendarCheck
    "settings" -> ProfileIcons.Sliders
    else -> ProfileIcons.Grid
}

/**
 * 入口数量 → 列数。
 *  - ≤5：一行排满；
 *  - 能被 5 / 4 / 3 整除：用对应列数，每行都满；
 *  - 其余（如 7、11）：5 列，末行用同一格宽整体居中，绝不左挤右空。
 */
internal fun profileToolColumns(count: Int): Int = when {
    count <= 0 -> 1
    count <= McmProfile.toolColsMax -> count
    count % McmProfile.toolColsMax == 0 -> McmProfile.toolColsMax
    count % 4 == 0 -> 4
    count % 3 == 0 -> 3
    else -> McmProfile.toolColsMax
}

/** 功能入口：一张白卡（surface / R16 / 1dp 描边）内 5 列网格，行间 1dp 细线（左右内缩 8）。 */
@Composable
private fun XhsToolsGrid(onClick: (String) -> Unit) {
    val config by AppConfig.state.collectAsState()
    val entries = visibleProfileEntries(config.mods, config.profileEntries, config.profileEntryOrder)
    if (entries.isEmpty()) return
    val cols = profileToolColumns(entries.size)
    val shape = RoundedCornerShape(McmProfile.toolCardRadius)

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "常用功能",
            fontSize = McmFont.caption,
            fontWeight = FontWeight.SemiBold,
            color = McmColors.text3,
            maxLines = 1,
            modifier = Modifier.padding(start = 2.dp, bottom = McmSpace.s2),
        )
        // 白卡容器改用 M3 Surface：自带 surface 配色 / 形态裁切 / 描边；内部 5 列网格与行间细线保持不变
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape),
            shape = shape,
            color = McmColors.bg,
            contentColor = McmColors.text,
            border = BorderStroke(1.dp, McmColors.line2),
        ) {
            Column(modifier = Modifier.padding(McmProfile.toolCardPad)) {
                entries.chunked(cols).forEachIndexed { rowIndex, rowEntries ->
                    if (rowIndex > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(McmProfile.toolDividerHeight)
                                .background(McmColors.line),
                        )
                    }
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val gap = McmProfile.toolGap
                        val cellWidth = (maxWidth - gap * (cols - 1)) / cols.toFloat()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            rowEntries.forEach { entry ->
                                ProfileToolCell(
                                    entry = entry,
                                    showLabel = config.profileEntryLabels,
                                    modifier = Modifier.width(cellWidth),
                                    onClick = { onClick(entry.key) },
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(McmProfile.blockGap))
    }
}

@Composable
private fun ProfileToolCell(
    entry: ProfileEntry,
    showLabel: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .height(McmProfile.toolCellHeight)
            .clip(RoundedCornerShape(McmRadius.sm))
            .clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = profileEntryIcon(entry.key),
            contentDescription = if (showLabel) null else entry.label,
            tint = McmColors.text2,
            modifier = Modifier.size(McmProfile.toolIcon),
        )
        if (showLabel) {
            Spacer(Modifier.height(McmProfile.toolIconLabelGap))
            Text(
                text = entry.label,
                fontSize = McmFont.caption,
                fontWeight = FontWeight.Normal,
                color = McmColors.text3,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ───────────────────────────── Tab 行 ─────────────────────────────

private data class ProfilePostTab(val key: String, val label: String)

/** 作品 / 私密 / 收藏 / 赞过，沿用 H5 initProfile 的 profileTabs。 */
private val PROFILE_POST_TABS = listOf(
    ProfilePostTab("works", "作品"),
    ProfilePostTab("private", "私密"),
    ProfilePostTab("fav", "收藏"),
    ProfilePostTab("liked", "赞过"),
)

/**
 * 内容 Tab：改为 Material 3 [PrimaryTabRow] + [Tab]。
 *
 * 等宽 N 列（按后台开启数量均分）保留；行高改用 M3 文字 Tab 自带的 48dp（≥48dp 热区，
 * 原手写 44dp），指示条用 [TabRowDefaults.PrimaryIndicator] 保留 16×2 墨色短横
 * （自带跨 tab 平移动效），底部 1dp 分隔线交给 M3 divider。选中语义 / 点选回调不变。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun XhsPostTabs(
    tabs: List<ProfilePostTab>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedIndex = tabs.indexOfFirst { it.key == selected }.coerceAtLeast(0)
    Column(modifier = modifier.fillMaxWidth()) {
        PrimaryTabRow(
            selectedTabIndex = selectedIndex,
            modifier = Modifier.fillMaxWidth(),
            containerColor = McmColors.bg,
            contentColor = McmColors.text,
            indicator = {
                TabRowDefaults.PrimaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(selectedIndex, matchContentSize = false),
                    width = McmProfile.tabIndicatorWidth,
                    height = McmProfile.tabIndicatorHeight,
                    color = McmColors.text,
                    shape = RoundedCornerShape(McmRadius.full),
                )
            },
            divider = {
                HorizontalDivider(
                    thickness = McmProfile.tabDividerHeight,
                    color = McmColors.line,
                )
            },
        ) {
            tabs.forEach { tab ->
                val active = tab.key == selected
                // 文字型 Tab 用 M3 自带基线布局（48dp 高，满足 ≥48dp 热区）
                Tab(
                    selected = active,
                    onClick = { onSelect(tab.key) },
                    selectedContentColor = McmColors.text,
                    unselectedContentColor = McmColors.text3,
                    text = {
                        Text(
                            text = tab.label,
                            fontSize = McmFont.noteTitle,
                            lineHeight = McmFont.noteTitleLine,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                        )
                    },
                )
            }
        }
        Spacer(Modifier.height(McmProfile.noteRowGap))
    }
}

// ───────────────────────────── 列表占位 / 页脚 ─────────────────────────────

/** 文本动作：最小 48dp 热区，品牌可读色（夜间自动切换）。 */
@Composable
private fun TextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        colors = ButtonDefaults.textButtonColors(
            contentColor = McmColors.brandText,
            disabledContentColor = McmColors.text4,
        ),
        contentPadding = PaddingValues(horizontal = McmProfile.gutter, vertical = 0.dp),
    ) {
        Text(text = text, fontSize = McmFont.body, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/** 笔记区首屏骨架：双列同构卡片（封面块 R12 + 标题线 + 元信息线），块色 sunken（bg3）。 */
@Composable
private fun ProfilePostsSkeleton() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = McmProfile.noteRowGap),
        horizontalArrangement = Arrangement.spacedBy(McmProfile.noteColGap),
        verticalAlignment = Alignment.Top,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(McmProfile.noteRowGap),
        ) {
            ProfileSkeletonCard(0.78f)
            ProfileSkeletonCard(1.0f)
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(McmProfile.noteRowGap),
        ) {
            ProfileSkeletonCard(1.0f)
            ProfileSkeletonCard(0.78f)
        }
    }
}

@Composable
private fun ProfileSkeletonCard(ratio: Float) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(ratio)
                .clip(RoundedCornerShape(McmRadius.md))
                .background(McmColors.bg3),
        )
        Spacer(Modifier.height(McmSpace.s2))
        Box(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .height(14.dp)
                .clip(RoundedCornerShape(McmRadius.xs))
                .background(McmColors.bg3),
        )
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth(0.5f)
                .height(12.dp)
                .clip(RoundedCornerShape(McmRadius.xs))
                .background(McmColors.bg3),
        )
    }
}

@Composable
private fun GridMessage(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = McmFont.body,
            color = McmColors.text3,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 16.dp),
        )
    }
}

@Composable
private fun GridError(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = message,
            fontSize = McmFont.body,
            color = McmColors.text3,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        TextAction("重试", onClick = onRetry)
    }
}

@Composable
private fun RefreshErrorRow(message: String, onRetry: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = McmProfile.blockGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "资料刷新失败：$message",
            fontSize = McmFont.caption,
            color = McmColors.text3,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(4.dp))
        TextAction("重试", onClick = onRetry)
    }
}

@Composable
private fun PostsFooter(
    loading: Boolean,
    error: String?,
    hasMore: Boolean,
    hasItems: Boolean,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        when {
            loading -> Box(
                modifier = Modifier.heightIn(min = McmProfile.touchMin),
                contentAlignment = Alignment.Center,
            ) {
                Text("加载中…", fontSize = McmFont.caption, color = McmColors.text3)
            }

            error != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = error,
                    fontSize = McmFont.caption,
                    color = McmColors.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(4.dp))
                TextAction("重试", onClick = onRetry)
            }

            hasMore -> TextAction("加载更多", onClick = onLoadMore)

            hasItems -> Box(
                modifier = Modifier.heightIn(min = McmProfile.touchMin),
                contentAlignment = Alignment.Center,
            ) {
                Text("没有更多了", fontSize = McmFont.caption, color = McmColors.text3)
            }
        }
    }
}

@Composable
private fun GuestHint(onLogin: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = McmProfile.bottomPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "登录后查看作品、收藏与赞过",
            fontSize = McmFont.body,
            color = McmColors.text3,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        TextAction("立即登录", onClick = onLogin)
    }
}

private fun profileEmptyMessage(tab: String): String = when (tab) {
    "private" -> "没有私密内容"
    "fav" -> "还没有收藏"
    "liked" -> "还没有点赞"
    else -> "还没有发布作品"
}

/** 与首页 HomeScreen.noteRatio 同一套派生：按 id 稳定取一档比例，不随机、不跳动。 */
private val NOTE_RATIOS = floatArrayOf(0.75f, 0.8f, 0.667f, 1f, 0.85f)

private fun profileNoteRatio(id: Long): Float {
    val idx = ((id * 2654435761L) ushr 7).toInt()
    return NOTE_RATIOS[Math.floorMod(idx, NOTE_RATIOS.size)]
}

// ───────────────────────────── 布局小工具 ─────────────────────────────

/**
 * 视觉行高 [visual]、点击热区 [touch]：内部按 touch 高度测量与响应点击，
 * 对外只上报 visual 高度并上下居中，避免 48dp 热区把「落叶号」一行撑高。
 */
private fun Modifier.touchRowHeight(visual: Dp, touch: Dp): Modifier = layout { measurable, constraints ->
    val visualPx = visual.roundToPx()
    val touchPx = touch.roundToPx()
    val placeable = measurable.measure(
        constraints.copy(minHeight = touchPx, maxHeight = touchPx),
    )
    layout(placeable.width, visualPx) {
        placeable.place(0, (visualPx - touchPx) / 2)
    }
}

/** 让子项在水平方向向左右各「出血」amount，用于让 banner 突破网格内边距铺满整宽。 */
private fun Modifier.bleedHorizontal(amount: Dp): Modifier = layout { measurable, constraints ->
    val px = amount.roundToPx()
    val expanded = if (constraints.hasBoundedWidth) constraints.maxWidth + px * 2 else constraints.maxWidth
    val placeable = measurable.measure(
        constraints.copy(
            minWidth = if (constraints.hasBoundedWidth) expanded else constraints.minWidth,
            maxWidth = if (constraints.hasBoundedWidth) expanded else constraints.maxWidth,
        ),
    )
    layout(constraints.maxWidth, placeable.height) {
        placeable.place(-px, 0)
    }
}

/**
 * 负外边距等价：把自身向上抬 amount，并从布局高度里扣掉 amount，
 * 用于「有背景图时头像行上压 32dp」而不在下方留空洞。
 */
private fun Modifier.pullUp(amount: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val px = amount.roundToPx()
    val lifted = placeable.height > px
    layout(placeable.width, (placeable.height - px).coerceAtLeast(0)) {
        placeable.place(0, if (lifted) -px else 0)
    }
}
