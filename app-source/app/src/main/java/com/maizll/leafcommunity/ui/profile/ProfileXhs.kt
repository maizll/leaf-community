package com.maizll.leafcommunity.ui.profile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.DEFAULT_PROFILE_ENTRIES
import com.maizll.leafcommunity.data.AppMods
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.data.User
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmAvatar
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.McmNoteCard
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmRadius
import kotlinx.coroutines.CancellationException
import java.util.Locale

/**
 * 小红书式「我的」页。
 *
 * 整页是一个 LazyVerticalStaggeredGrid(2)：头部 / 功能图标 / Tab 都是整行 item（FullLine），
 * 随列表一起滚走；笔记区直接复用首页的 [McmNoteCard]，保持与首页一致的瀑布流观感。
 *
 * 结构对齐 design/profile/xhs2.html：
 *   banner(128dp，有 bg 才出现) → 头像行(68/74dp，独占一行) → 昵称 19sp Bold + LV 橙描边胶囊
 *   → 落叶号 11.5sp + 复制标签 → 简介 12.5sp 两行 → 数据行(关注/粉丝/获赞，横向基线对齐)
 *   → 两个等宽按钮(32dp 高、16dp 圆角、9dp 间距) → 8 个功能轻图标 → Tab → 双列笔记。
 *
 * 所有尺寸常量集中在 [XhsDims]（不往 ui/theme 里加令牌），颜色只用现有 McmColors。
 */
@Composable
internal fun ProfileXhsScreen(
    user: User?,
    errorText: String?,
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
    // 当前选中的 tab 被后台关掉时切到第一个可用项
    LaunchedEffect(tabs) {
        if (tabs.none { it.key == selected }) {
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
        }
    }

    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(2),
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg),
        contentPadding = PaddingValues(horizontal = XhsDims.gridPad),
        horizontalArrangement = Arrangement.spacedBy(0.dp),
        verticalItemSpacing = XhsDims.gridGap,
    ) {
        // 头部整块：banner + 头像 + 昵称 + 数据 + 按钮，随列表滚走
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

        // 8 个功能入口：xhs 下收成一行轻图标，功能与顺序不变
        item(key = "xhs-tools", span = StaggeredGridItemSpan.FullLine) {
            XhsToolsRow(onClick = { key -> if (user == null) onLogin() else onEntry(key) })
        }

        if (user != null) {
            item(key = "xhs-tabs", span = StaggeredGridItemSpan.FullLine) {
                XhsPostTabs(
                    tabs = tabs,
                    selected = selected,
                    onSelect = { key ->
                        if (key != selected) {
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
                    GridMessage("加载中…")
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
                            modifier = Modifier.padding(horizontal = XhsDims.gridPad),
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

// ───────────────────────────── 尺寸常量 ─────────────────────────────

/**
 * xhs「我的」页尺寸。网格左右 contentPadding = 3dp、卡片/头部自身再留 3dp，
 * 合起来正好是设计稿的 6dp 边距 + 6dp 列间距；头部正文的 13dp + 3dp = 16dp 页边距。
 */
private object XhsDims {
    val gridPad = 3.dp
    val inner = 13.dp                 // 与 gridPad 相加 = 16dp
    val gridGap = 6.dp
    val bannerHeight = 190.dp
    val avatar = 78.dp
    val avatarWithBg = 86.dp
    val avatarRing = 4.dp
    val avatarPullUp = 46.dp
    val nameTop = 13.dp
    val uidTop = 5.dp
    val bioTop = 9.dp
    val statsTop = 13.dp
    val statsGap = 24.dp
    val btnTop = 15.dp
    val btnGap = 9.dp
    val btnHeight = 32.dp
    val btnRadius = 16.dp
    val tabUnderlineW = 18.dp
    val tabUnderlineH = 2.dp
    val toolIcon = 18.dp

    val nameSize = 19.sp
    val uidSize = 11.5.sp
    val bioSize = 12.5.sp
    val statNumSize = 15.5.sp
    val statLabelSize = 11.5.sp
    val btnTextSize = 12.5.sp
    val tabTextSize = 13.5.sp
    val toolTextSize = 10.5.sp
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
            // 背景始终有品牌渐变兜底：bg 为空或图片加载失败时不再出现大块灰色裂图占位
            Box(
                modifier = Modifier
                    .bleedHorizontal(XhsDims.gridPad)
                    .fillMaxWidth()
                    .height(XhsDims.bannerHeight)
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFFFF5A73), Color(0xFFFF93A4), Color(0xFFFFD9DF)),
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
                // 底部轻微压暗，头像与白底卡片过渡更自然
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0x1F000000)),
                            ),
                        ),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (showBanner) Modifier.pullUp(XhsDims.avatarPullUp) else Modifier)
                .padding(horizontal = XhsDims.inner),
        ) {
            Spacer(Modifier.height(2.dp))

            // 头像独占一行（flex:none 等价：固定尺寸、不参与权重分配），昵称另起一行
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                if (user != null) {
                    val name = user.name.ifBlank { user.login.ifBlank { "用户" } }
                    if (showBanner) {
                        Box(
                            modifier = Modifier
                                .size(XhsDims.avatarWithBg)
                                .clip(CircleShape)
                                .background(McmColors.bg)
                                .padding(XhsDims.avatarRing),
                        ) {
                            McmAvatar(url = user.avatar, name = name, size = XhsDims.avatar)
                        }
                    } else {
                        McmAvatar(url = user.avatar, name = name, size = XhsDims.avatar)
                    }
                } else {
                    McmAvatar(url = null, name = "访客", size = XhsDims.avatar)
                }
            }

            Spacer(Modifier.height(XhsDims.nameTop))

            // 昵称 19sp Bold + LV 橙描边胶囊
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
                    fontSize = XhsDims.nameSize,
                    fontWeight = FontWeight.Bold,
                    color = McmColors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (user != null) {
                    if (user.medalIcon.isNotBlank()) {
                        Spacer(Modifier.width(5.dp))
                        McmImage(
                            model = user.medalIcon,
                            contentDescription = "勋章 ${user.medalName}",
                            modifier = Modifier.size(18.dp),
                            shape = CircleShape,
                            background = McmColors.bg2,
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    LevelCapsule(user.lv)
                }
            }

            Spacer(Modifier.height(XhsDims.uidTop))

            if (user != null) {
                val login = user.login.trim()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (login.isBlank()) "落叶号：-" else "落叶号：$login",
                        fontSize = XhsDims.uidSize,
                        color = McmColors.text4,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (login.isNotBlank()) {
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "复制",
                            fontSize = 10.sp,
                            color = McmColors.text4,
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(McmColors.bg2)
                                .clickable { copyText(login, "落叶号") }
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }

                val bio = remember(user) {
                    user.raw.optString("bio")
                        .ifBlank { user.raw.optString("description") }
                        .trim()
                }
                if (showBio && bio.isNotBlank()) {
                    Spacer(Modifier.height(XhsDims.bioTop))
                    Text(
                        text = bio,
                        fontSize = XhsDims.bioSize,
                        lineHeight = 20.sp,
                        color = McmColors.text2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Text(
                    text = "登录后查看落叶号",
                    fontSize = XhsDims.uidSize,
                    color = McmColors.text4,
                    maxLines = 1,
                )
                if (showBio) {
                Spacer(Modifier.height(XhsDims.bioTop))
                Text(
                    text = "登录后发布作品、收藏与点赞",
                    fontSize = XhsDims.bioSize,
                    lineHeight = 20.sp,
                    color = McmColors.text2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                }
            }

            if (showStats) {
            Spacer(Modifier.height(XhsDims.statsTop))
            StatsRow(user)
            }

            if (!guestError.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "网络异常：$guestError",
                    fontSize = 11.5.sp,
                    color = McmColors.text4,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (showButtons) {
            Spacer(Modifier.height(XhsDims.btnTop))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(XhsDims.btnGap),
            ) {
                if (user != null) {
                    XhsPillButton(
                        text = "编辑资料",
                        background = McmColors.bg2,
                        contentColor = McmColors.text,
                        modifier = Modifier.weight(1f),
                        onClick = onEdit,
                    )
                    XhsPillButton(
                        text = "分享主页",
                        background = McmColors.bg2,
                        contentColor = McmColors.text,
                        modifier = Modifier.weight(1f),
                        onClick = onShare,
                    )
                } else {
                    XhsPillButton(
                        text = "登录",
                        background = McmColors.brand,
                        contentColor = McmColors.bg,
                        modifier = Modifier.weight(1f),
                        onClick = onLogin,
                    )
                    XhsPillButton(
                        text = "分享主页",
                        background = McmColors.bg2,
                        contentColor = McmColors.text,
                        modifier = Modifier.weight(1f),
                        onClick = onShare,
                    )
                }
            }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun LevelCapsule(lv: Int) {
    val shape = RoundedCornerShape(McmRadius.full)
    Box(
        modifier = Modifier
            .border(1.dp, McmColors.accentOrange, shape)
            .clip(shape)
            .padding(horizontal = 6.dp, vertical = 1.dp),
    ) {
        Text(
            text = "LV.$lv",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = McmColors.accentOrange,
            maxLines = 1,
        )
    }
}

/** 数据行：关注 / 粉丝 / 获赞，必须横向一行，数字与标签按基线对齐。 */
@Composable
private fun StatsRow(user: User?) {
    val nav = LocalMcmNavigator.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(XhsDims.statsGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatItem(
            label = "关注",
            value = user?.follow ?: 0,
            onClick = { if (user != null) nav.push("关注") { UserListScreen("follow", user.id) } },
        )
        StatItem(
            label = "粉丝",
            value = user?.fans ?: 0,
            onClick = { if (user != null) nav.push("粉丝") { UserListScreen("followed", user.id) } },
        )
        StatItem(label = "获赞", value = user?.likes ?: 0)
    }
}

@Composable
private fun StatItem(label: String, value: Int, onClick: (() -> Unit)? = null) {
    Row(
        modifier = if (onClick != null) {
            Modifier.clip(RoundedCornerShape(McmRadius.xs)).clickable(onClick = onClick)
        } else {
            Modifier
        },
    ) {
        Text(
            text = compactCount(value),
            fontSize = XhsDims.statNumSize,
            fontWeight = FontWeight.Bold,
            color = McmColors.text,
            maxLines = 1,
            modifier = Modifier.alignByBaseline(),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            fontSize = XhsDims.statLabelSize,
            color = McmColors.text4,
            maxLines = 1,
            modifier = Modifier.alignByBaseline(),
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
    background: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(XhsDims.btnRadius)
    Box(
        modifier = modifier
            .height(XhsDims.btnHeight)
            .clip(shape)
            .background(background)
            .then(if (borderColor != null) Modifier.border(1.dp, borderColor, shape) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = XhsDims.btnTextSize,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
        )
    }
}

// ───────────────────────────── 功能入口 ─────────────────────────────

internal data class ProfileEntry(val key: String, val label: String, val glyph: String)

/** 与 H5「我的」页 8 个功能入口顺序一致：钱包 / 订单 / 购物车 / 地址 / 草稿 / 打赏 / 签到 / 设置 */
internal val PROFILE_ENTRIES = listOf(
    ProfileEntry("vip", "会员", "V"),
    ProfileEntry("earnings", "收益", "¥"),
    ProfileEntry("wallet", "钱包", "¥"),
    ProfileEntry("orders", "订单", "单"),
    ProfileEntry("cart", "购物车", "车"),
    ProfileEntry("address", "地址", "址"),
    ProfileEntry("drafts", "草稿", "稿"),
    ProfileEntry("rewards", "打赏", "赏"),
    ProfileEntry("checkin", "签到", "签"),
    ProfileEntry("settings", "设置", "设"),
)

/**
 * 插件后台「功能模块开关」与「我的」页入口的语义映射：
 *   - mods.drafts（云端草稿箱）↔ 草稿入口
 * 其余 7 个 mod（attachment 文章附件 / score 内容评分 / report 举报 / toc 长文目录 /
 * blacklist 黑名单 / poster 分享长图）在「我的」页没有对应入口，
 * 「打赏收款」是收款码配置，与 mods.poster（分享长图）不是同一功能，均不在此隐藏。
 * 这些模块的入口位于阅读页 / 帖子操作等处，本轮不在可写范围。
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

/** 入口图标配色：同一套线性图标，不同入口使用不同强调色。 */
private fun profileEntryColor(key: String): Color = when (key) {
    "vip" -> Color(0xFFE6A23C)
    "earnings" -> Color(0xFF12B8A6)
    "wallet" -> Color(0xFF4C7DFF)
    "orders" -> Color(0xFF8B5CF6)
    "cart" -> McmColors.brand
    "address" -> Color(0xFF2BA471)
    "drafts" -> Color(0xFF6B7C93)
    "rewards" -> Color(0xFFE6588A)
    "checkin" -> Color(0xFFF08A24)
    "settings" -> Color(0xFF5C6B7A)
    else -> McmColors.brand
}

/** 功能入口图标：用线性图标替代单字，保持 4 列网格的视觉一致。 */
private fun profileEntryIcon(key: String): ImageVector? = when (key) {
    "vip" -> ProfileIcons.Crown
    "earnings" -> ProfileIcons.Receipt
    "wallet" -> ProfileIcons.Wallet
    "orders" -> ProfileIcons.Receipt
    "cart" -> McmIcons.Cart
    "address" -> McmIcons.Address
    "drafts" -> McmIcons.Draft
    "rewards" -> ProfileIcons.Gift
    "checkin" -> McmIcons.Checkin
    "settings" -> ProfileIcons.Sliders
    else -> null
}

/** xhs 模板下视觉降级：一行轻图标（18dp 字形 + 10.5sp text4），不再用大圆底；后台关闭的模块不渲染。 */
@Composable
private fun XhsToolsRow(onClick: (String) -> Unit) {
    val config by AppConfig.state.collectAsState()
    val entries = visibleProfileEntries(config.mods, config.profileEntries, config.profileEntryOrder)
    if (entries.isEmpty()) return
    // 8 个默认入口固定 4 列（4×2 对称网格）；其他数量沿用后台 3/4/5 列配置
    val cols = 4
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = XhsDims.inner, vertical = 4.dp)
            .padding(top = 8.dp),
    ) {
        entries.chunked(cols).forEachIndexed { rowIndex, row ->
            if (rowIndex > 0) Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                row.forEach { entry ->
                    val icon = profileEntryIcon(entry.key)
                    val accent = profileEntryColor(entry.key)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(McmColors.bg)
                            .clickable { onClick(entry.key) }
                            .padding(vertical = 11.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(accent.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (icon != null) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = entry.label,
                                    tint = accent,
                                    modifier = Modifier.size(21.dp),
                                )
                            } else {
                                Text(
                                    text = entry.glyph,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = accent,
                                    maxLines = 1,
                                )
                            }
                        }
                        if (config.profileEntryLabels) {
                            Spacer(Modifier.height(5.dp))
                            Text(
                                text = entry.label,
                                fontSize = 10.sp,
                                color = McmColors.text3,
                                maxLines = 1,
                            )
                        }
                    }
                }
                repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
            }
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

@Composable
private fun XhsPostTabs(
    tabs: List<ProfilePostTab>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = XhsDims.inner),
            verticalAlignment = Alignment.Bottom,
        ) {
            tabs.forEach { tab ->
                val active = tab.key == selected
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                        .clickable { onSelect(tab.key) }
                        .padding(horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = tab.label,
                        fontSize = XhsDims.tabTextSize,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        color = if (active) McmColors.text else McmColors.text4,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(8.dp))
                    if (active) {
                        Box(
                            modifier = Modifier
                                .width(XhsDims.tabUnderlineW)
                                .height(XhsDims.tabUnderlineH)
                                .clip(RoundedCornerShape(McmRadius.full))
                                .background(McmColors.brand),
                        )
                    } else {
                        Spacer(
                            Modifier
                                .width(XhsDims.tabUnderlineW)
                                .height(XhsDims.tabUnderlineH),
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = XhsDims.inner)
                .height(1.dp)
                .background(McmColors.line),
        )
    }
}

// ───────────────────────────── 列表占位 / 页脚 ─────────────────────────────

@Composable
private fun GridMessage(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 13.sp,
            color = McmColors.text4,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun GridError(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = XhsDims.inner, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = message,
            fontSize = 13.sp,
            color = McmColors.text4,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "重试",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = McmColors.brand,
            modifier = Modifier
                .clip(RoundedCornerShape(McmRadius.full))
                .clickable(onClick = onRetry)
                .padding(horizontal = 16.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun RefreshErrorRow(message: String, onRetry: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = XhsDims.inner, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "资料刷新失败：$message",
            fontSize = 12.sp,
            color = McmColors.text4,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "重试",
            fontSize = 12.sp,
            color = McmColors.brand,
            modifier = Modifier
                .clip(RoundedCornerShape(McmRadius.xs))
                .clickable(onClick = onRetry)
                .padding(horizontal = 6.dp, vertical = 4.dp),
        )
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
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        when {
            loading -> Text("加载中…", fontSize = 12.sp, color = McmColors.text4)

            error != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(error, fontSize = 12.sp, color = McmColors.text4, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "重试",
                    fontSize = 12.sp,
                    color = McmColors.brand,
                    modifier = Modifier
                        .clip(RoundedCornerShape(McmRadius.xs))
                        .clickable(onClick = onRetry)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }

            hasMore -> Text(
                text = "加载更多",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = McmColors.brand,
                modifier = Modifier
                    .clip(RoundedCornerShape(McmRadius.full))
                    .clickable(onClick = onLoadMore)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            )

            hasItems -> Text("没有更多了", fontSize = 12.sp, color = McmColors.text4)
        }
    }
}

@Composable
private fun GuestHint(onLogin: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = XhsDims.inner, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "登录后查看作品、收藏与赞过",
            fontSize = 13.sp,
            color = McmColors.text4,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "立即登录",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = McmColors.brand,
            modifier = Modifier
                .clip(RoundedCornerShape(McmRadius.full))
                .clickable(onClick = onLogin)
                .padding(horizontal = 18.dp, vertical = 6.dp),
        )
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
 * 用于「有背景图时头像行上压 34dp」而不在下方留空洞。
 */
private fun Modifier.pullUp(amount: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val px = amount.roundToPx()
    val lifted = placeable.height > px
    layout(placeable.width, (placeable.height - px).coerceAtLeast(0)) {
        placeable.place(0, if (lifted) -px else 0)
    }
}
