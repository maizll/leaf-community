package com.maizll.leafcommunity.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size as CoilSize
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.absoluteUrl
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFx
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSize
import com.maizll.leafcommunity.ui.theme.McmSpace
import com.maizll.leafcommunity.ui.theme.McmText
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 小红书式「笔记卡片」：图在上、标题在下，标题下是作者头像 + 昵称，右侧心形 + 点赞数。
 *
 * 用在首页双列瀑布流；「我的」页笔记网格也复用同一张卡（不传 onLike 时保持纯点击）。
 *
 * 封面比例：
 *  - 先用 [imageRatio]（调用方按 id 稳定派生）或上次记住的真实比例占位；
 *  - Coil 加载成功后回调拿到真实像素尺寸，算出宽高比写回卡片并记入内存 LRU，
 *    滚动回来、重组、刷新都不会再跳版；极端的超长图/超宽图夹到 [COVER_RATIO_MIN]..[COVER_RATIO_MAX]；
 *  - 拿不到尺寸（无图、加载失败、尺寸非法）时保持 [imageRatio] 占位。
 *
 * 双击点赞是可选能力：传入 [onLike] 才启用（不传则整卡单击进详情，行为与旧版一致）。
 * [onLike] 返回 true 表示已受理（已登录且请求发出），此时播放中心大心形动画；
 * 返回 false（未登录 / 上一笔还在途）不播放，由调用方负责提示。
 *
 * 图上角标（小红书式，黑底半透明白字，小号）：
 *  - 视频：video 非空时右上角显示播放三角圆角标；
 *  - 多图：imgCount > 1（接口缺失张数时由 PostItem 用 images.size 兜底）时右上角显示「1/N」胶囊；
 *    两者同时成立时并排显示；
 *  - 付费 / VIP 角标保持在左上角。
 * 标题前的「置顶」/「公告」小胶囊：isTop 优先，其次 isNotice（同时命中只显示置顶）。
 * 昵称旁的等级：lvNum > 0 时显示低调的「LV{n}」灰色小字。
 *
 * @param imageRatio 封面回退宽高比（宽/高），调用方按 id 稳定派生
 * @param onClick    点击整张卡
 * @param liked      当前是否已赞（由调用方维护，默认 false）
 * @param likeCount  展示的点赞数（由调用方维护，默认 [PostItem.likes]）
 * @param onLike     点赞回调；返回 true 表示受理。同时用于心形按钮单击与卡片双击
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun McmNoteCard(
    item: PostItem,
    imageRatio: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    liked: Boolean = false,
    likeCount: Int = item.likes,
    onLike: (() -> Boolean)? = null,
    /** 作品流模式：点赞数（11sp/600 白字 + 13dp 空心心形）叠在封面底部 42dp 压暗渐变上，不再画在元信息行。 */
    overlayLikes: Boolean = false,
    /** 调用方覆盖：我的页「作品」不显示作者行（默认仍跟随后台 card fields）。 */
    showAuthorRow: Boolean = true,
    /** 我的页「作品」元信息：标题下只留「♡ 数 · 时间」。 */
    metaTime: Boolean = false,
) {
    val imageKey = absoluteUrl(item.imageUrl).ifBlank { null }
    val fallbackRatio = if (imageRatio > 0f) imageRatio else DEFAULT_COVER_RATIO
    val cfg by AppConfig.state.collectAsState()
    val showAuthor = "author" in cfg.noteCardFields && showAuthorRow
    val showLv = "lv" in cfg.noteCardFields
    val showLikes = "likes" in cfg.noteCardFields
    val showBadges = "badges" in cfg.noteCardFields

    // 真实比例：优先内存缓存，其次调用方给的 id 派生回退值
    val forcedRatio: Float? = when (cfg.coverRatio) {
        "1x1" -> 1f
        "4x3" -> 4f / 3f
        "16x9" -> 16f / 9f
        else -> null
    }
    var coverRatio by remember(imageKey, forcedRatio) {
        mutableStateOf(forcedRatio ?: imageKey?.let { NoteRatioCache.get(it) } ?: fallbackRatio)
    }
    var imageFailed by remember(imageKey) { mutableStateOf(false) }

    // ── 双击点赞的中心大心形动画 ──
    var burstVisible by remember(imageKey) { mutableStateOf(false) }
    var burstTick by remember(imageKey) { mutableIntStateOf(0) }
    val burstScale = remember { Animatable(1f) }
    val burstAlpha = remember { Animatable(0f) }
    LaunchedEffect(burstTick) {
        if (burstTick == 0) return@LaunchedEffect
        burstVisible = true
        burstScale.snapTo(0.35f)
        burstAlpha.snapTo(1f)
        burstScale.animateTo(1.16f, tween(durationMillis = 170, easing = FastOutSlowInEasing))
        burstScale.animateTo(1f, tween(durationMillis = 90))
        burstAlpha.animateTo(0f, tween(durationMillis = 240, delayMillis = 40))
        burstVisible = false
    }

    // ── 心形被点亮时的小弹跳 ──
    val heartScale = remember { Animatable(1f) }
    var firstLikeFrame by remember { mutableStateOf(true) }
    LaunchedEffect(liked) {
        if (firstLikeFrame) {
            firstLikeFrame = false
            return@LaunchedEffect
        }
        heartScale.animateTo(1.34f, tween(durationMillis = 110))
        heartScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }

    val interaction = remember { MutableInteractionSource() }
    // 恢复水波纹：整卡点击必须有可见反馈（此前 indication = null 导致点了没反应）。
    val indication = LocalIndication.current
    val clickModifier = if (onLike != null) {
        Modifier.combinedClickable(
            interactionSource = interaction,
            indication = indication,
            onClickLabel = "查看笔记",
            role = Role.Button,
            onDoubleClick = { if (onLike()) burstTick += 1 },
            onClick = onClick,
        )
    } else {
        Modifier.clickable(
            interactionSource = interaction,
            indication = indication,
            onClickLabel = "查看笔记",
            role = Role.Button,
            onClick = onClick,
        )
    }

    // 全局设计令牌 · 卡片风格：flat 原样；border/shadow 时给笔记卡加白底 + 描边/投影
    val cardStyle = McmFx.cardStyle
    val cardShape = RoundedCornerShape(McmRadius.md)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (cardStyle != "flat") {
                    var m: Modifier = Modifier
                    if (cardStyle == "shadow") m = m.shadow(3.dp, cardShape)
                    m = m.clip(cardShape).background(McmColors.bg)
                    if (cardStyle == "border") m = m.border(1.dp, McmColors.line2, cardShape)
                    m.padding(McmSpace.s1)
                } else {
                    Modifier
                }
            )
            .then(clickModifier),
    ) {
        // ── 封面（真实比例 + 8dp 圆角 + 灰色占位）──
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(coverRatio)
                .clip(RoundedCornerShape(McmRadius.md))
                .background(McmColors.bg3),
        ) {
            if (imageKey != null) {
                val context = LocalContext.current
                val density = LocalDensity.current
                val screenWidthDp = LocalConfiguration.current.screenWidthDp
                // 方形容器 + FIT/FILL 解码：Coil 会保持原图宽高比缩放，长边 ≤ 该值，
                // 因此 drawable 的 intrinsic 宽高比就是原图比例，同时把解码内存压在卡片尺寸附近。
                val envelopePx = remember(screenWidthDp, density.density) {
                    (screenWidthDp * density.density * COVER_REQUEST_SCALE)
                        .roundToInt()
                        .coerceAtLeast(160)
                }
                val request = remember(imageKey, envelopePx) {
                    ImageRequest.Builder(context)
                        .data(imageKey)
                        .size(CoilSize(envelopePx, envelopePx))
                        .crossfade(true)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = item.title.ifBlank { "笔记封面" },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    onLoading = { imageFailed = false },
                    onError = { imageFailed = true },
                    onSuccess = { result ->
                        imageFailed = false
                        val d = result.result.drawable
                        val w = d.intrinsicWidth
                        val h = d.intrinsicHeight
                        if (w > 0 && h > 0) {
                            val real = (w.toFloat() / h.toFloat())
                                .coerceIn(COVER_RATIO_MIN, COVER_RATIO_MAX)
                            NoteRatioCache.put(imageKey, real)
                            if (forcedRatio == null && abs(real - coverRatio) > 0.002f) coverRatio = real
                        }
                    },
                )
            }
            if (imageKey == null || imageFailed) {
                CoverFailPlaceholder()
            }

            // ── 付费 / VIP 角标（保持原有信息，只换成主题色）──
            val badge = badgeText(item)
            if (badge.isNotEmpty() && showBadges) {
                Text(
                    text = badge,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(McmSpace.s2)
                        .clip(RoundedCornerShape(McmRadius.full))
                        .background(McmColors.text.copy(alpha = 0.6f))
                        .padding(horizontal = McmSpace.s1 + 2.dp, vertical = 2.dp),
                    fontSize = McmFont.f11,
                    color = McmColors.bg,
                    maxLines = 1,
                )
            }

            // ── 视频 / 多图角标（右上角）──
            val hasVideo = item.video.isNotBlank()
            val multiImage = item.imgCount > 1
            if (showBadges && (hasVideo || multiImage)) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(McmSpace.s2),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (hasVideo) VideoBadge()
                    if (multiImage) ImageCountBadge(count = item.imgCount)
                }
            }

            // ── 作品流：底部 42dp 压暗渐变 + 白色点赞（文字不再靠描边/阴影）──
            if (overlayLikes && showLikes) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(42.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, McmColors.workScrim),
                            ),
                        ),
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = McmSpace.s2, bottom = McmSpace.s1 + 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (liked) HeartFilled else McmIcons.Like,
                        contentDescription = if (liked) "已点赞" else "未点赞",
                        tint = McmColors.onCover,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = likeText(likeCount),
                        fontSize = McmFont.micro,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.onCover,
                        style = McmText.tnum,
                        maxLines = 1,
                    )
                }
            }

            // ── 双击点赞的心形迸发 ──
            if (burstVisible) {
                Icon(
                    imageVector = HeartFilled,
                    contentDescription = null,
                    tint = McmColors.bg,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(66.dp)
                        .graphicsLayer {
                            scaleX = burstScale.value
                            scaleY = burstScale.value
                            alpha = burstAlpha.value
                        },
                )
            }
        }

        // ── 标题（最多两行；置顶/公告小胶囊放在标题前）──
        val noteTag = when {
            item.isTop -> "置顶"
            item.isNotice -> "公告"
            else -> null
        }
        if (item.title.isNotBlank() || noteTag != null) {
            Row(
                modifier = Modifier.padding(top = McmSpace.s2, start = 2.dp, end = 2.dp),
                verticalAlignment = Alignment.Top,
            ) {
                if (noteTag != null && showBadges) {
                    Text(
                        text = noteTag,
                        modifier = Modifier
                            .padding(top = 3.dp, end = 4.dp)
                            .clip(RoundedCornerShape(McmRadius.full))
                            .background(if (item.isTop) McmColors.brand else McmColors.accentOrange)
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                        fontSize = McmFont.f10,
                        lineHeight = McmFont.f10 * 1.25f,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.onCover,
                        maxLines = 1,
                    )
                }
                if (item.title.isNotBlank()) {
                    Text(
                        text = item.title,
                        modifier = Modifier.weight(1f),
                        fontSize = McmFont.noteTitle,
                        lineHeight = McmFont.noteTitleLine,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // ── 元信息：我的页作品只留「♡ 数 · 时间」，其余场景保持作者 + 点赞 ──
        if (metaTime) {
            Row(
                modifier = Modifier.padding(top = 6.dp, start = 2.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (liked) HeartFilled else McmIcons.Like,
                    contentDescription = if (liked) "已点赞" else "未点赞",
                    tint = if (liked) McmColors.brand else McmColors.text3,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = likeText(likeCount),
                    fontSize = McmFont.caption,
                    color = McmColors.text3,
                    style = McmText.tnum,
                    maxLines = 1,
                )
                if (item.time.isNotBlank()) {
                    Text(
                        text = " · " + item.time,
                        fontSize = McmFont.caption,
                        color = McmColors.text3,
                        style = McmText.tnum,
                        maxLines = 1,
                    )
                }
            }
        } else Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = McmSpace.s2, start = 2.dp, end = 0.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showAuthor) {
            McmAvatar(
                url = item.avatar,
                name = item.user,
                size = McmSize.noteAvatar,
            )
            Spacer(Modifier.width(McmSpace.s1))
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.user.ifBlank { "匿名用户" },
                    modifier = Modifier.weight(1f, fill = false),
                    fontSize = McmFont.caption,
                    color = McmColors.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.lvNum > 0 && showLv) {
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = "LV${item.lvNum}",
                        fontSize = McmFont.f10,
                        color = McmColors.text4,
                        maxLines = 1,
                        fontWeight = FontWeight.Normal,
                    )
                }
            }
            Spacer(Modifier.width(McmSpace.s1))
            }
            if (showLikes && !overlayLikes) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(McmRadius.full))
                    .then(
                        if (onLike != null) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                // 心形按钮恢复水波纹反馈
                                indication = LocalIndication.current,
                                role = Role.Button,
                                onClickLabel = if (liked) "取消点赞" else "点赞",
                            ) { onLike() }
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = 2.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (liked) HeartFilled else McmIcons.Like,
                    contentDescription = if (liked) "已点赞" else "未点赞",
                    tint = if (liked) McmColors.brand else McmColors.text3,
                    modifier = Modifier
                        .size(15.dp)
                        .graphicsLayer {
                            scaleX = heartScale.value
                            scaleY = heartScale.value
                        },
                )
                Spacer(Modifier.width(2.dp))
                Text(
                    text = likeText(likeCount),
                    fontSize = McmFont.caption,
                    color = McmColors.text3,
                    style = McmText.tnum,
                    maxLines = 1,
                )
            }
            }
        }
    }
}

/** 视频播放角标：黑底半透明圆形 + 白色三角；图标用 Canvas 画，不依赖 McmIcons 是否已收录 Play。 */
@Composable
private fun VideoBadge() {
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(McmColors.coverBadgeScrim)
            .semantics { contentDescription = "视频" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(11.dp)) {
            val triangle = Path().apply {
                moveTo(size.width * 0.16f, 0f)
                lineTo(size.width, size.height * 0.5f)
                lineTo(size.width * 0.16f, size.height)
                close()
            }
            drawPath(triangle, McmColors.onCover)
        }
    }
}

/** 多图角标：小红书式「1/N」黑色半透明胶囊，白字小号。 */
@Composable
private fun ImageCountBadge(count: Int) {
    Text(
        text = "1/$count",
        modifier = Modifier
            .clip(RoundedCornerShape(McmRadius.full))
            .background(McmColors.coverBadgeScrimSoft)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        fontSize = McmFont.f10,
        lineHeight = McmFont.f10 * 1.2f,
        fontWeight = FontWeight.Medium,
        color = McmColors.onCover,
        maxLines = 1,
    )
}

private const val DEFAULT_COVER_RATIO = 0.8f
private const val COVER_RATIO_MIN = 0.62f
private const val COVER_RATIO_MAX = 1.45f
private const val COVER_REQUEST_SCALE = 0.67f

/** 加载失败 / 无图时与 McmImage 一致的灰底描边图标占位。 */
@Composable
private fun CoverFailPlaceholder() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Icon(
            imageVector = McmIcons.Image,
            contentDescription = null,
            tint = McmColors.text4.copy(alpha = 0.55f),
            modifier = Modifier.size(44.dp),
        )
    }
}

/**
 * 真实封面比例的内存 LRU：同一 URL 在本次进程内只认一次真实比例。
 * 上限 240 条，滚动回屏时直接命中，不会因为重新加载又跳一次版面。
 */
private object NoteRatioCache {
    private val map = object : LinkedHashMap<String, Float>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Float>?): Boolean =
            size > 240
    }

    @Synchronized
    fun get(key: String): Float? = map[key]

    @Synchronized
    fun put(key: String, ratio: Float) {
        map[key] = ratio
    }
}

/** 实心心形（与 McmIcons.Like 同一路径，填充版；仅本卡片内部使用）。 */
private val HeartFilled: ImageVector by lazy {
    ImageVector.Builder(
        name = "mcm_heart_filled",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(12f, 20.5f)
            curveTo(10.2f, 18.9f, 4f, 14.2f, 4f, 9.5f)
            curveTo(4f, 7f, 5.9f, 5f, 8.3f, 5f)
            curveTo(9.9f, 5f, 11.3f, 5.9f, 12f, 7.2f)
            curveTo(12.7f, 5.9f, 14.1f, 5f, 15.7f, 5f)
            curveTo(18.1f, 5f, 20f, 7f, 20f, 9.5f)
            curveTo(20f, 14.2f, 13.8f, 18.9f, 12f, 20.5f)
            close()
        }
    }.build()
}

/** 付费 / VIP 角标（H5 卡片脚部的同一套信息，挪到图上角，避免文字区变挤）。 */
private fun badgeText(item: PostItem): String {
    val base = if (item.pay == 1) {
        val p = item.price.trim()
        when {
            p.isEmpty() -> "付费"
            p.startsWith("¥") || p.startsWith("￥") -> p
            else -> "¥$p"
        }
    } else if (item.vip == 1) "VIP" else ""
    return when {
        item.isResource && base.isEmpty() -> "资源"
        item.isResource -> "$base · 资源"
        else -> base
    }
}

/** 点赞数：过万显示「1.2万」，与小红书一致。 */
private fun likeText(n: Int): String = when {
    n >= 10000 -> {
        val v = n / 1000.0
        val s = String.format(java.util.Locale.US, "%.1f", v)
        (if (s.endsWith(".0")) s.dropLast(2) else s) + "万"
    }
    else -> n.toString()
}
