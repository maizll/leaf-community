package com.maizll.leafcommunity.ui.reader

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace

/**
 * 阅读页首屏骨架：封面灰块 → 作者行 → 标题两行 → 正文灰条 → 首批评论占位。
 * 对应小红书详情页“图先出来、文字随后”的加载观感，避免整页转圈。
 */
@Composable
internal fun ReaderSkeleton(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "readerSkeleton")
    val pulse by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "readerSkeletonPulse",
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg2),
    ) {
        // 封面占位：与未知比例时的 4:3 轮播一致
        SkeletonBlock(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f),
            pulse = pulse,
            shape = RoundedCornerShape(0.dp),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = McmSpace.gutter)
                .padding(top = McmSpace.s4),
        ) {
            // 作者行：头像 + 昵称 + 关注按钮
            Row(verticalAlignment = Alignment.CenterVertically) {
                SkeletonBlock(Modifier.size(32.dp), pulse, CircleShape)
                Spacer(Modifier.width(McmSpace.s2))
                SkeletonBlock(Modifier.width(96.dp).height(13.dp), pulse)
                Spacer(Modifier.weight(1f))
                SkeletonBlock(
                    Modifier.width(58.dp).height(28.dp),
                    pulse,
                    RoundedCornerShape(McmRadius.full),
                )
            }

            Spacer(Modifier.height(McmSpace.s4))
            // 标题两行
            SkeletonBlock(Modifier.fillMaxWidth(0.86f).height(18.dp), pulse)
            Spacer(Modifier.height(McmSpace.s2))
            SkeletonBlock(Modifier.fillMaxWidth(0.58f).height(18.dp), pulse)

            Spacer(Modifier.height(McmSpace.s4))
            // 正文三条
            repeat(3) { index ->
                SkeletonBlock(
                    Modifier
                        .fillMaxWidth(if (index == 2) 0.7f else 1f)
                        .height(13.dp),
                    pulse,
                )
                Spacer(Modifier.height(McmSpace.s2))
            }

            Spacer(Modifier.height(McmSpace.s2))
            SkeletonBlock(Modifier.width(120.dp).height(11.dp), pulse)

            Spacer(Modifier.height(McmSpace.s5))
            // 评论区第一条占位
            Row(verticalAlignment = Alignment.Top) {
                SkeletonBlock(Modifier.size(28.dp), pulse, CircleShape)
                Spacer(Modifier.width(McmSpace.s2))
                Column(modifier = Modifier.weight(1f)) {
                    SkeletonBlock(Modifier.width(72.dp).height(11.dp), pulse)
                    Spacer(Modifier.height(McmSpace.s2))
                    SkeletonBlock(Modifier.fillMaxWidth(0.92f).height(13.dp), pulse)
                    Spacer(Modifier.height(McmSpace.s1))
                    SkeletonBlock(Modifier.fillMaxWidth(0.5f).height(13.dp), pulse)
                }
            }
        }
    }
}

@Composable
private fun SkeletonBlock(
    modifier: Modifier,
    pulse: Float,
    shape: Shape = RoundedCornerShape(McmRadius.xs),
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(McmColors.bg2.copy(alpha = pulse)),
    )
}
