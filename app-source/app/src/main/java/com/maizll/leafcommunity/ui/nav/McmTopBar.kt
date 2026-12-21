package com.maizll.leafcommunity.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSize
import com.maizll.leafcommunity.ui.theme.McmSpace

/**
 * 通用顶栏：高 52dp（McmSize.header），标题 20sp Bold / 行高 28，返回箭头 22dp、热区 44dp。
 * 页面可用 [background] 传入纸色底（消息页）；默认 surface。
 *
 * @param title  标题，单行省略
 * @param onBack 非空时左侧显示返回按钮
 * @param right  可选右侧按钮区（如「发布」「更多」），调用方自己摆 Icon/Text
 */
@Composable
fun McmTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    right: (@Composable () -> Unit)? = null,
    background: Color = McmColors.bg,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(McmSize.header)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                Box(
                    modifier = Modifier
                        .size(McmSize.topBarHit)
                        .clip(RoundedCornerShape(McmRadius.full))
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = McmIcons.Back,
                        contentDescription = "返回",
                        tint = McmColors.text,
                        modifier = Modifier.size(McmSize.topBarBack),
                    )
                }
                Spacer(Modifier.width(2.dp))
            }
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                fontSize = McmFont.display,
                lineHeight = McmFont.displayLine,
                fontWeight = FontWeight.Bold,
                color = McmColors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (right != null) {
                Spacer(Modifier.width(McmSpace.s2))
                right()
            }
        }
    }
}
