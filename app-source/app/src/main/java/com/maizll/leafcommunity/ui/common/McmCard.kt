package com.maizll.leafcommunity.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.data.absoluteUrl
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace

/**
 * 列表卡片（从原 HomeScreen.PostCard 抽出，供首页/论坛/商城/搜索等复用）。
 *
 * 结构：封面（可选，180dp 高，加载失败灰底占位）→ 标题 → 描述 → 头像/作者/元信息/分类胶囊。
 * 点击行为由调用方传入 [onClick]；为 null 时不可点。
 */
@Composable
fun McmCard(
    item: PostItem,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(McmRadius.sm) // B 规则⑤：卡片 12→8
    // 第一阶段接线：卡片改走 McmPressable —— 裸 clickable 只有 ripple，没有按压缩放，
    // 列表里按下去「没反应」。McmPressable 的缩放走 graphicsLayer，不影响测量尺寸。
    val cardModifier = modifier
        .fillMaxWidth()
        .clip(shape)
    if (onClick != null) {
        McmPressable(
            onClick = onClick,
            modifier = cardModifier,
            shape = shape,
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = shape,
                colors = CardDefaults.cardColors(containerColor = McmColors.bg),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            ) {
                McmCardBody(item)
            }
        }
    } else {
        Card(
            modifier = cardModifier,
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = McmColors.bg),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        ) {
            McmCardBody(item)
        }
    }
}

@Composable
private fun McmCardBody(item: PostItem) {
    Column(modifier = Modifier.fillMaxWidth()) {
        val img = absoluteUrl(item.imageUrl)
        if (img.isNotBlank()) {
            McmImage(
                model = img,
                contentDescription = item.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                contentScale = ContentScale.Crop,
                background = McmColors.bg3,
            )
        }
        Column(modifier = Modifier.padding(horizontal = McmSpace.s3, vertical = McmSpace.s2)) {
            Text(
                text = item.title.ifBlank { "（无标题）" },
                fontSize = McmFont.f16,
                lineHeight = McmFont.f16 * 1.45f,
                fontWeight = FontWeight.SemiBold,
                color = McmColors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.desc.isNotBlank()) {
                Spacer(Modifier.height(McmSpace.s1))
                Text(
                    text = item.desc,
                    fontSize = McmFont.f14,
                    lineHeight = McmFont.f14 * 1.5f,
                    color = McmColors.text3,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(McmSpace.s2))
            Row(verticalAlignment = Alignment.CenterVertically) {
                McmAvatar(url = item.avatar, name = item.user)
                Spacer(Modifier.width(McmSpace.s2))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.user.ifBlank { "匿名用户" },
                        fontSize = McmFont.f13,
                        color = McmColors.text3,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildMeta(item),
                        fontSize = McmFont.f11,
                        color = McmColors.text4,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (item.cat.isNotBlank()) {
                    CategoryChip(item.cat)
                }
            }
        }
    }
}

/** 分类胶囊（品牌色 / brandSoft 底）。 */
@Composable
fun CategoryChip(cat: String, modifier: Modifier = Modifier) {
    Text(
        text = cat,
        fontSize = McmFont.f11,
        color = McmColors.brandTextOnSoft,
        modifier = modifier
            .clip(RoundedCornerShape(McmRadius.full))
            .background(McmColors.brandSoft)
            .border(1.dp, McmColors.brandSoft, RoundedCornerShape(McmRadius.full))
            .padding(horizontal = McmSpace.s2, vertical = 3.dp),
        maxLines = 1,
    )
}

private fun buildMeta(item: PostItem): String {
    val parts = ArrayList<String>(4)
    if (item.time.isNotBlank()) parts += item.time
    parts += "浏览 ${item.views}"
    parts += "赞 ${item.likes}"
    parts += "评 ${item.comments}"
    return parts.joinToString(" · ")
}
