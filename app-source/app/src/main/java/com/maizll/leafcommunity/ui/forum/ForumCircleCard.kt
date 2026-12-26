package com.maizll.leafcommunity.ui.forum

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.data.absoluteUrl
import com.maizll.leafcommunity.ui.common.McmAvatar
import com.maizll.leafcommunity.ui.common.McmDoubleTapBox
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.McmLikeButton
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace

/**
 * 论坛「圈子图文九宫格」卡片（`forumStyle == "card"` 默认样式，对齐 H5 threadCardHtml / threadGridHtml）：
 *  - 单列白卡：12 圆角 + line2 描边，padding 12/13/10；整卡单击进详情、双击点赞、长按出操作菜单
 *  - 标题 15/600 两行（置顶/公告角标在标题前）；「楼主说」摘要 13 两行 + 话题 `#xxx#`
 *  - 配图九宫格（有视频则显示 16:9 视频封面 + 播放按钮，不显示九宫格）
 *  - 底部：头像 18 + 昵称 + 时间；右侧版块胶囊（版块页隐藏）+ 浏览/评论 + 点赞（48 热区）
 */
@Composable
fun ForumCircleCard(
    item: PostItem,
    liked: Boolean,
    likeCount: Int,
    modifier: Modifier = Modifier,
    showPlateAndTopic: Boolean = true,
    onClick: () -> Unit,
    onLike: (() -> Unit)? = null,
    onDoubleTapLike: (() -> Boolean)? = null,
    onLongPress: (() -> Unit)? = null,
    onCommentClick: (() -> Unit)? = null,
    onImageClick: (Int) -> Unit = {},
) {
    val shape = RoundedCornerShape(McmRadius.md)
    val interaction = remember { MutableInteractionSource() }
    val images = remember(item.images, item.imgCount, item.cover, item.thumb) { circlePostImages(item) }
    val total = remember(images, item.imgCount) { maxOf(images.size, item.imgCount) }
    val hasVideo = item.video.isNotBlank() || item.episodes.size > 1

    McmDoubleTapBox(
        modifier = modifier.fillMaxWidth(),
        onTap = onClick,
        onDoubleTap = onDoubleTapLike,
        onLongClick = onLongPress,
        interactionSource = interaction,
        indication = LocalIndication.current,
        role = Role.Button,
        onClickLabel = "查看帖子",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(McmColors.bg)
                .border(0.5.dp, McmColors.line, shape)
                .padding(horizontal = 13.dp, vertical = 12.dp),
        ) {
            // ── 标题（置顶/公告角标在标题前 inline）──
            Row(verticalAlignment = Alignment.Top) {
                if (item.isNotice || item.isTop) {
                    Text(
                        text = if (item.isNotice) "公告" else "置顶",
                        fontSize = McmFont.f11,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.brandTextOnSoft,
                        maxLines = 1,
                        modifier = Modifier
                            .padding(top = 2.dp, end = 4.dp)
                            .clip(RoundedCornerShape(McmRadius.xs))
                            .background(McmColors.brandSoft)
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
                Text(
                    text = item.title.ifBlank { "（无标题）" },
                    fontSize = McmFont.noteTitle,
                    lineHeight = McmFont.f15 * 1.45f,
                    fontWeight = FontWeight.SemiBold,
                    color = McmColors.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }

            // ── 楼主说：摘要 13 两行（小胶囊）+ 话题品牌色接在末尾 ──
            if (item.desc.isNotBlank()) {
                Spacer(Modifier.height(McmSpace.s2))
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        text = "楼主说",
                        fontSize = McmFont.f11,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.brandTextOnSoft,
                        maxLines = 1,
                        modifier = Modifier
                            .padding(top = 2.dp, end = 6.dp)
                            .clip(RoundedCornerShape(McmRadius.xs))
                            .background(McmColors.brandSoft)
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                    Text(
                        text = buildAnnotatedString {
                            append(item.desc.trim())
                            if (showPlateAndTopic && item.topic.isNotBlank()) {
                                append(" ")
                                withStyle(
                                    SpanStyle(
                                        color = McmColors.brandText,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                ) { append("#${item.topic}#") }
                            }
                        },
                        fontSize = McmFont.f13,
                        lineHeight = McmFont.f13 * 1.55f,
                        color = McmColors.text3,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else if (showPlateAndTopic && item.topic.isNotBlank()) {
                Spacer(Modifier.height(McmSpace.s1))
                Text(
                    text = "#${item.topic}#",
                    fontSize = McmFont.f12,
                    fontWeight = FontWeight.SemiBold,
                    color = McmColors.brandText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // ── 视频优先；否则九宫格 ──
            if (hasVideo) {
                Spacer(Modifier.height(McmSpace.s2))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(McmRadius.sm))
                        .background(McmColors.bg2),
                    contentAlignment = Alignment.Center,
                ) {
                    if (item.imageUrl.isNotBlank()) {
                        McmImage(
                            model = absoluteUrl(item.imageUrl),
                            contentDescription = item.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            shape = RoundedCornerShape(McmRadius.sm),
                            background = McmColors.bg2,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(McmRadius.full))
                            .background(McmColors.text.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = McmIcons.Play,
                            contentDescription = "播放视频",
                            tint = McmColors.onCover,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            } else if (images.isNotEmpty()) {
                Spacer(Modifier.height(McmSpace.s2))
                CircleImageGrid(
                    images = images,
                    total = total,
                    onImageClick = onImageClick,
                )
            }

            // ── 底部：作者行 + 版块胶囊 + 浏览/评论/点赞 ──
            Spacer(Modifier.height(McmSpace.s2))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                McmAvatar(url = item.avatar, name = item.user, size = 18.dp)
                Spacer(Modifier.width(4.dp))
                Text(
                    text = item.user.ifBlank { "匿名用户" },
                    fontSize = McmFont.f12,
                    fontWeight = FontWeight.Medium,
                    color = McmColors.text2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (item.time.isNotBlank()) {
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = item.time,
                        fontSize = McmFont.f11,
                        color = McmColors.text4,
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(McmSpace.s1))
                }
                if (showPlateAndTopic && item.plateName.isNotBlank()) {
                    Text(
                        text = item.plateName,
                        fontSize = McmFont.f11,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.brandTextOnSoft,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .widthIn(max = 48.dp)
                            .clip(RoundedCornerShape(McmRadius.xs))
                            .background(McmColors.brandSoft)
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                    Spacer(Modifier.width(2.dp))
                }
                if (item.views > 0) {
                    Text(
                        text = "阅${forumCountText(item.views)}",
                        fontSize = McmFont.f11,
                        color = McmColors.text4,
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(2.dp))
                }
                // 评论（48 热区；点击进详情评论区）
                McmPressable(
                    onClick = onCommentClick ?: onClick,
                    shape = RoundedCornerShape(McmRadius.full),
                    minTouchSize = 48.dp,
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = McmIcons.Comment,
                            contentDescription = "评论",
                            tint = McmColors.text2,
                            modifier = Modifier.size(12.dp),
                        )
                        Spacer(Modifier.width(2.dp))
                        Text(
                            text = forumCountText(item.comments),
                            fontSize = McmFont.f11,
                            color = McmColors.text3,
                            maxLines = 1,
                        )
                    }
                }
                // 点赞：♡ 可点（48 热区、乐观更新由 ViewModel 负责）
                McmLikeButton(
                    liked = liked,
                    count = likeCount,
                    onClick = onLike,
                    iconSize = 12.dp,
                    iconCountGap = 2.dp,
                    countTextSize = McmFont.f11,
                )
            }
        }
    }
}

/** 九宫格展示规则（与 H5 threadGridHtml 对齐；纯函数供单测）。 */
internal data class CircleGridSpec(
    val visible: Int,
    val cols: Int,
    /** 最后一张的角标文案（如「4张」「9张」「+3」）。 */
    val badge: String?,
    /** 角标落在展示列表中的下标。 */
    val badgeIndex: Int?,
)

internal fun circleGridSpec(total: Int): CircleGridSpec = when {
    total <= 0 -> CircleGridSpec(visible = 0, cols = 1, badge = null, badgeIndex = null)
    total == 1 -> CircleGridSpec(visible = 1, cols = 1, badge = null, badgeIndex = null)
    total == 2 -> CircleGridSpec(visible = 2, cols = 2, badge = null, badgeIndex = null)
    total == 3 -> CircleGridSpec(visible = 3, cols = 3, badge = null, badgeIndex = null)
    total in 4..8 -> CircleGridSpec(visible = 3, cols = 3, badge = "${total}张", badgeIndex = 2)
    total == 9 -> CircleGridSpec(visible = 9, cols = 3, badge = "9张", badgeIndex = 8)
    else -> CircleGridSpec(visible = 9, cols = 3, badge = "+${total - 9}", badgeIndex = 8)
}

/** 点击角标要打开的图片下标：4–8 张进第 4 张（下标 3）、≥10 张进第 10 张（下标 9），否则最后一张。 */
internal fun circleGridBadgeTarget(total: Int): Int = when {
    total in 4..8 -> 3
    total > 9 -> 9
    else -> (total - 1).coerceAtLeast(0)
}

/** 帖子配图：优先 images（绝对化），没有时退回封面/缩略图。 */
internal fun circlePostImages(item: PostItem): List<String> {
    val list = item.images.map { absoluteUrl(it) }.filter { it.isNotBlank() }
    if (list.isNotEmpty()) return list
    val cover = absoluteUrl(item.imageUrl).trim()
    return if (cover.isNotBlank()) listOf(cover) else emptyList()
}

/**
 * 圈子九宫格：
 *  - 1 张：16:9 单图（最高 300dp）
 *  - 2 张：两列；3 张：三列
 *  - 4–8 张：只显示前 3 张 + 第 3 张右下角「N张」
 *  - ≥9 张：3×3 + 第 9 张「+N」（正好 9 张标「9张」）
 * 角标点击进对应张（4–8 → 第 4 张；≥10 → 第 10 张）。
 */
@Composable
internal fun CircleImageGrid(
    images: List<String>,
    total: Int,
    onImageClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spec = circleGridSpec(total)
    val show = minOf(spec.visible, images.size)
    if (show <= 0) return
    val gap = 4.dp
    val gridShape = RoundedCornerShape(McmRadius.sm)
    if (spec.cols == 1) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .heightIn(max = 300.dp)
                .aspectRatio(16f / 9f)
                .clip(gridShape)
                .background(McmColors.bg2)
                .clickable { onImageClick(0) },
        ) {
            McmImage(
                model = images[0],
                contentDescription = "图片 1/${images.size}",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                shape = gridShape,
                background = McmColors.bg2,
            )
        }
        return
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        (0 until show).chunked(spec.cols).forEach { rowIndices ->
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                rowIndices.forEach { index ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(gridShape)
                            .background(McmColors.bg2)
                            .clickable {
                                if (index == spec.badgeIndex && spec.badge != null) {
                                    onImageClick(circleGridBadgeTarget(total).coerceAtMost(images.lastIndex))
                                } else {
                                    onImageClick(index)
                                }
                            },
                    ) {
                        McmImage(
                            model = images[index],
                            contentDescription = "图片 ${index + 1}/${images.size}",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            shape = gridShape,
                            background = McmColors.bg2,
                        )
                        if (index == spec.badgeIndex && spec.badge != null) {
                            Text(
                                text = spec.badge,
                                fontSize = McmFont.f11,
                                fontWeight = FontWeight.SemiBold,
                                color = McmColors.onCover,
                                maxLines = 1,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(McmRadius.xs))
                                    .background(McmColors.text.copy(alpha = 0.62f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                repeat(spec.cols - rowIndices.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
