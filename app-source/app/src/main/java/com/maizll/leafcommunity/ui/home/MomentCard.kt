package com.maizll.leafcommunity.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace

/**
 * QQ 空间式动态卡（首页「动态九宫格」样式）：
 * 头像 + 昵称/时间 → 标题 + 摘要 → 最多 9 张图（1 张大图、2/4 张两列、其余三列）→ 底部点赞/评论计数。
 * 图片来自列表接口的 images（兜底 cover/thumb），点击整卡进入阅读页。
 */
@Composable
fun MomentCard(
    item: PostItem,
    liked: Boolean = false,
    likeCount: Int = item.likes,
    onLike: (() -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val imgs = remember(item.images, item.cover, item.thumb) {
        val list = item.images.map { absoluteUrl(it) }.filter { it.isNotBlank() }
        if (list.isNotEmpty()) list.take(9)
        else listOf(absoluteUrl(item.imageUrl)).filter { it.isNotBlank() }
    }
    val shape = RoundedCornerShape(McmRadius.sm) // B 规则⑤：卡片 12→8
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(McmColors.bg)
            .border(0.5.dp, McmColors.line, shape)
            .clickable(onClick = onClick)
            .padding(McmSpace.s3),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            McmAvatar(url = item.avatar, name = item.user, size = 36.dp)
            Spacer(Modifier.width(McmSpace.s2))
            Column(Modifier.weight(1f)) {
                Text(
                    text = item.user.ifBlank { "用户" },
                    fontSize = McmFont.f14,
                    fontWeight = FontWeight.Medium,
                    color = McmColors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.time.isNotBlank()) {
                    Text(
                        text = item.time,
                        fontSize = McmFont.f11,
                        color = McmColors.text4,
                        maxLines = 1,
                    )
                }
            }
            if (item.plateName.isNotBlank()) {
                Text(
                    text = item.plateName,
                    fontSize = McmFont.f10,
                    color = McmColors.text3,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(McmRadius.xs))
                        .background(McmColors.bg2)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
        }
        if (item.title.isNotBlank()) {
            Spacer(Modifier.height(McmSpace.s2))
            Text(
                text = item.title,
                fontSize = McmFont.f15,
                lineHeight = McmFont.f15 * 1.38f,
                fontWeight = FontWeight.SemiBold,
                color = McmColors.text,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (item.desc.isNotBlank()) {
            Spacer(Modifier.height(if (item.title.isNotBlank()) 4.dp else McmSpace.s2))
            Text(
                text = item.desc,
                fontSize = McmFont.f13,
                lineHeight = McmFont.f13 * 1.5f,
                color = McmColors.text2,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (imgs.isNotEmpty()) {
            Spacer(Modifier.height(McmSpace.s2))
            MomentImageGrid(imgs)
        }
        Spacer(Modifier.height(McmSpace.s2))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = item.cat,
                fontSize = McmFont.f11,
                color = McmColors.text4,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "赞 ${if (likeCount > 0) likeCount else "0"}",
                fontSize = McmFont.f12,
                fontWeight = if (liked) FontWeight.SemiBold else FontWeight.Normal,
                color = if (liked) McmColors.brand else McmColors.text3,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(McmRadius.full))
                    .background(McmColors.bg2)
                    .then(if (onLike != null) Modifier.clickable(onClick = onLike) else Modifier)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
            Spacer(Modifier.width(McmSpace.s2))
            Text(
                text = if (item.comments > 0) "评论 ${item.comments}" else "评论",
                fontSize = McmFont.f12,
                color = McmColors.text3,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(McmRadius.full))
                    .background(McmColors.bg2)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

/** 九宫格：1 张 16:9 大图（占 62% 宽）；2/4 张两列；其余三列方块。 */
@Composable
private fun MomentImageGrid(images: List<String>) {
    val cols = when (images.size) {
        1 -> 1
        2, 4 -> 2
        else -> 3
    }
    val gap = 4.dp
    if (cols == 1) {
        Row {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.62f)
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(McmColors.bg2),
            ) {
                McmImage(
                    model = images[0],
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    shape = RoundedCornerShape(6.dp),
                    background = McmColors.bg2,
                )
            }
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        images.chunked(cols).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                row.forEach { url ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(McmColors.bg2),
                    ) {
                        McmImage(
                            model = url,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            shape = RoundedCornerShape(6.dp),
                            background = McmColors.bg2,
                        )
                    }
                }
                repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
