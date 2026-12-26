package com.maizll.leafcommunity.ui.forum

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.data.absoluteUrl
import com.maizll.leafcommunity.ui.common.McmAvatar
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSize
import com.maizll.leafcommunity.ui.theme.McmSpace
import java.util.Locale

/**
 * 论坛「单列图文流」卡片：整行宽、大图 + 标题 + 摘要 + 作者与互动信息。
 *
 * 与「卡片列表」的区别：信息密度更低，更偏内容消费；无封面时直接退化为纯文字卡，
 * 不铺占位图块。点击整张卡片进入帖子详情，不新增其它交互。
 */
@Composable
fun ForumFeedCard(
    item: PostItem,
    modifier: Modifier = Modifier,
    showPlateAndTopic: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(McmRadius.md)
    val cover = remember(item.images, item.cover, item.thumb) {
        val first = item.images.firstOrNull { it.isNotBlank() }
            ?: item.imageUrl.takeIf { it.isNotBlank() }
        absoluteUrl(first.orEmpty())
    }
    val imageCount = remember(item.images, item.imgCount) {
        if (item.imgCount > 0) item.imgCount else item.images.size
    }

    McmPressable(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        scaleOnPress = true,
        disabledAlpha = 1f,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(McmColors.bg)
                .border(0.5.dp, McmColors.line, shape)
                .padding(McmSpace.s4),
            verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
        ) {
            // ── 顶部：版块 / 话题 + 时间 ──
            if ((showPlateAndTopic && (item.plateName.isNotBlank() || item.topic.isNotBlank())) || item.time.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(McmSpace.s1),
                ) {
                    if (showPlateAndTopic && item.plateName.isNotBlank()) {
                        Text(
                            text = item.plateName,
                            fontSize = McmFont.f11,
                            fontWeight = FontWeight.Medium,
                            color = McmColors.text2,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(RoundedCornerShape(McmRadius.full))
                                .background(McmColors.bg2)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    if (showPlateAndTopic && item.topic.isNotBlank()) {
                        Text(
                            text = "#${item.topic}#",
                            fontSize = McmFont.f11,
                            color = McmColors.text3,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (item.isTop) {
                        Text(
                            text = "置顶",
                            fontSize = McmFont.f10,
                            fontWeight = FontWeight.Medium,
                            color = McmColors.brandTextOnSoft,
                            maxLines = 1,
                            modifier = Modifier
                                .clip(RoundedCornerShape(McmRadius.xs))
                                .background(McmColors.brandSoft)
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (item.time.isNotBlank()) {
                        Text(
                            text = item.time,
                            fontSize = McmFont.caption,
                            color = McmColors.text3,
                            maxLines = 1,
                        )
                    }
                }
            }

            // ── 标题 ──
            if (item.title.isNotBlank()) {
                Text(
                    text = item.title,
                    fontSize = McmFont.noteTitle,
                    lineHeight = McmFont.noteTitleLine,
                    fontWeight = FontWeight.SemiBold,
                    color = McmColors.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // ── 摘要（最多两行）──
            if (item.desc.isNotBlank()) {
                Text(
                    text = item.desc,
                    fontSize = McmFont.f13,
                    lineHeight = McmFont.f13 * 1.55f,
                    color = McmColors.text2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // ── 大图（16:9）；无图不渲染 ──
            if (cover.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(McmRadius.sm))
                        .background(McmColors.bg2),
                ) {
                    McmImage(
                        model = cover,
                        contentDescription = item.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        shape = RoundedCornerShape(McmRadius.sm),
                        background = McmColors.bg2,
                    )
                    if (imageCount > 1) {
                        Text(
                            text = "共 $imageCount 图",
                            fontSize = McmFont.f10,
                            color = McmColors.bg,
                            maxLines = 1,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(McmSpace.s2)
                                .clip(RoundedCornerShape(McmRadius.xs))
                                .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            // ── 底部：作者 + 浏览 / 点赞 / 评论 ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                McmAvatar(url = item.avatar, name = item.user, size = McmSize.noteAvatar)
                Spacer(Modifier.width(McmSpace.s1))
                Text(
                    text = item.user.ifBlank { "匿名用户" },
                    fontSize = McmFont.f12,
                    color = McmColors.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (item.views > 0) {
                    Text(
                        text = "${feedCountText(item.views)} 阅读",
                        fontSize = McmFont.caption,
                        color = McmColors.text3,
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(McmSpace.s3))
                }
                Icon(
                    imageVector = McmIcons.Like,
                    contentDescription = "点赞",
                    tint = McmColors.text3,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(2.dp))
                Text(
                    text = feedCountText(item.likes),
                    fontSize = McmFont.caption,
                    color = McmColors.text3,
                    maxLines = 1,
                )
                Spacer(Modifier.width(McmSpace.s3))
                Icon(
                    imageVector = McmIcons.Comment,
                    contentDescription = "评论",
                    tint = McmColors.text3,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(2.dp))
                Text(
                    text = feedCountText(item.comments),
                    fontSize = McmFont.caption,
                    color = McmColors.text3,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun feedCountText(n: Int): String = when {
    n >= 10000 -> {
        val v = n / 1000.0
        val s = String.format(Locale.US, "%.1f", v)
        (if (s.endsWith(".0")) s.dropLast(2) else s) + "万"
    }
    else -> n.toString()
}
