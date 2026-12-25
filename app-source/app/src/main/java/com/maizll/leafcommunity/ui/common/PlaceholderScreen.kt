package com.maizll.leafcommunity.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace

/**
 * 「建设中」占位页（统一空态样式）：
 * 品牌浅底圆图标 + 标题 15/600 + 说明 12 text3 + 可选 48dp 主按钮（每屏最多 1 个）。
 * 阶段 1 各页面任务落地后替换各自包里的 Screen 即可，无需改导航壳。
 */
@Composable
fun McmPlaceholderScreen(
    title: String,
    modifier: Modifier = Modifier,
    hint: String = "建设中",
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg2),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(McmSpace.s6),
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(McmColors.brandSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = McmIcons.Image,
                    contentDescription = null,
                    tint = McmColors.brand,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(Modifier.height(McmSpace.s3))
            Text(
                text = title,
                fontSize = McmFont.noteTitle,
                lineHeight = McmFont.noteTitleLine,
                fontWeight = FontWeight.SemiBold,
                color = McmColors.text,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(McmSpace.s1))
            Text(
                text = hint,
                fontSize = McmFont.caption,
                lineHeight = McmFont.captionLine,
                color = McmColors.text3,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(McmSpace.s4))
                McmPressable(
                    onClick = onAction,
                    shape = RoundedCornerShape(McmRadius.full),
                    scaleOnPress = true,
                ) {
                    Text(
                        text = actionLabel,
                        fontSize = McmFont.f15,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.onBrand,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(McmRadius.full))
                            .background(McmColors.brandFill)
                            .padding(horizontal = McmSpace.s7, vertical = McmSpace.s3),
                    )
                }
            }
        }
    }
}
