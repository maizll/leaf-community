package com.maizll.leafcommunity.ui.video

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

/** 热播横滑小卡：112 × 150（封面 + 1 行标题 + 作者·赞）。 */
private val HOT_CARD_WIDTH = 112.dp
private val HOT_COVER_HEIGHT = 104.dp

/**
 * S2「热门视频」横滑条：标题行 + 112×150 小卡横滑。
 * 数据由调用方按 `sort=views` 取前 6 条传入；为空时本组件不会被渲染（不做空占位）。
 */
@Composable
internal fun VideoHotSection(
    items: List<PostItem>,
    onClick: (PostItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "热门视频",
            fontSize = McmFont.noteTitle,
            lineHeight = McmFont.noteTitleLine,
            fontWeight = FontWeight.Bold,
            color = McmColors.text,
            maxLines = 1,
            modifier = Modifier.padding(start = McmSpace.s4, end = McmSpace.s4, top = McmSpace.s2, bottom = McmSpace.s2),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = McmSpace.s4),
            horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
        ) {
            items(items, key = { it.id }) { item ->
                VideoHotCard(item = item, onClick = { onClick(item) })
            }
        }
    }
}

@Composable
internal fun VideoHotCard(
    item: PostItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    McmPressable(
        onClick = onClick,
        modifier = modifier.width(HOT_CARD_WIDTH),
        shape = RoundedCornerShape(McmRadius.md),
        onClickLabel = "播放热门视频",
        contentAlignment = Alignment.TopStart,
    ) {
        Column(modifier = Modifier.width(HOT_CARD_WIDTH)) {
            McmImage(
                model = item.imageUrl,
                contentDescription = item.title.ifBlank { "热门视频" },
                modifier = Modifier
                    .width(HOT_CARD_WIDTH)
                    .height(HOT_COVER_HEIGHT)
                    .clip(RoundedCornerShape(McmRadius.md)),
                background = McmColors.bg2,
            )
            Spacer(Modifier.height(McmSpace.s1))
            Text(
                text = item.title.ifBlank { "未命名视频" },
                fontSize = McmFont.caption,
                lineHeight = McmFont.captionLine,
                fontWeight = FontWeight.Medium,
                color = McmColors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.user.ifBlank { "落叶用户" },
                    fontSize = McmFont.caption,
                    color = McmColors.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = McmIcons.Like,
                    contentDescription = null,
                    tint = McmColors.text2,
                    modifier = Modifier.size(11.dp),
                )
                Spacer(Modifier.width(2.dp))
                Text(
                    text = item.likes.coerceAtLeast(0).toString(),
                    fontSize = McmFont.caption,
                    color = McmColors.text3,
                    style = McmText.tnum,
                    maxLines = 1,
                )
            }
        }
    }
}
