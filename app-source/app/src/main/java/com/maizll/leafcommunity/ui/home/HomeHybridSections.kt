package com.maizll.leafcommunity.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import com.maizll.leafcommunity.ui.theme.McmText

/**
 * S2 模块化区块（S2+S3 混合定稿）：只放在页面顶部/头部，正文仍是 S3 双列瀑布。
 * 无数据时调用方直接不渲染这一块（标题也不出现），不显示空占位。
 */

/**
 * 「今日精选」16:9 大卡：封面（圆角 14）+ 左上「今日精选」标签 + 封面下标题 15sp/700 两行
 * + 作者 / 赞 / 评论一行 11.5sp。
 *
 * 数据由调用方传入（首页当前列表第一条，已从下方瀑布按 id 剔除），本组件不做任何取数。
 */
@Composable
internal fun HomeFeaturedCard(
    item: PostItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(McmRadius.lg) // B 规则⑤：焦点大卡 12→16（唯一焦点层）
    McmPressable(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        onClickLabel = "查看今日精选",
        contentAlignment = Alignment.TopStart,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(shape),
            ) {
                McmImage(
                    model = item.imageUrl,
                    contentDescription = item.title.ifBlank { "今日精选" },
                    modifier = Modifier.matchParentSize(),
                    background = McmColors.bg2,
                )
                // 左上「今日精选」标签：品牌软底 + 品牌可读字色
                Text(
                    text = "今日精选",
                    fontSize = McmFont.caption,
                    fontWeight = FontWeight.SemiBold,
                    color = McmColors.brandTextOnSoftSurface,
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(McmSpace.s2)
                        .clip(RoundedCornerShape(McmRadius.full))
                        .background(McmColors.brandSoftSurface)
                        .padding(horizontal = McmSpace.s2, vertical = 3.dp),
                )
                // 右下「视频」角标：仅视频帖显示；PostItem 没有时长字段，不展示假时长
                if (item.video.isNotBlank() || item.episodes.size > 1) {
                    Text(
                        text = "视频",
                        fontSize = McmFont.caption,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(McmSpace.s2)
                            .clip(RoundedCornerShape(McmRadius.sm))
                            .background(Color(0x99000000))
                            .padding(horizontal = McmSpace.s2, vertical = 2.dp),
                    )
                }
            }
            Spacer(Modifier.height(McmSpace.s2))
            Text(
                text = item.title.ifBlank { "未命名笔记" },
                fontSize = McmFont.noteTitle,
                lineHeight = McmFont.noteTitleLine,
                fontWeight = FontWeight.Bold,
                color = McmColors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(McmSpace.s1))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(McmSpace.s3),
            ) {
                Text(
                    text = item.user.ifBlank { "落叶用户" },
                    fontSize = McmFont.caption,
                    color = McmColors.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = McmIcons.Like,
                        contentDescription = null,
                        tint = McmColors.text2,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = item.likes.coerceAtLeast(0).toString(),
                        fontSize = McmFont.caption,
                        color = McmColors.text3,
                        style = McmText.tnum,
                        maxLines = 1,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = McmIcons.Comment,
                        contentDescription = null,
                        tint = McmColors.text2,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = item.comments.coerceAtLeast(0).toString(),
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

/**
 * 区块标题行：左 15sp/700，右侧可选文字动作（如「筛选」）。
 * 不传 onAction 就不画右侧控件（不做只有外观、点了没反应的假入口）。
 */
@Composable
internal fun HomeSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = McmSpace.s2, bottom = McmSpace.s1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = McmFont.noteTitle,
            lineHeight = McmFont.noteTitleLine,
            fontWeight = FontWeight.Bold,
            color = McmColors.text,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null && onAction != null) {
            McmPressable(
                onClick = onAction,
                modifier = Modifier,
                shape = RoundedCornerShape(McmRadius.full),
                minTouchSize = 32.dp,
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = actionLabel,
                    fontSize = McmFont.caption,
                    color = McmColors.text3,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = McmSpace.s2, vertical = 4.dp),
                )
            }
        }
    }
}
