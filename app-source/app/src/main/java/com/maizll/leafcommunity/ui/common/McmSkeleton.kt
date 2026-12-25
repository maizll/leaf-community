package com.maizll.leafcommunity.ui.common

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmMotion
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.rememberAnimationsEnabled

/**
 * 共享骨架块：`bg3` 底色 + `bg2` 扫光，一圈 1200ms 线性循环（[McmMotion.Shimmer]）。
 *
 * - 宽度 / 高度由调用方用 `Modifier` 决定（例如 `Modifier.fillMaxWidth().height(14.dp)`）。
 * - 系统「移除动画」开启时（Settings.Global.ANIMATOR_DURATION_SCALE == 0）不启动无限动画，直接显示静态灰块。
 * - 颜色只用已有灰阶令牌，不新增色值；深浅色随 [McmColors] 自动切换。
 */
@Composable
fun McmSkeleton(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(McmRadius.sm),
    contentDescription: String? = null,
) {
    val animations = rememberAnimationsEnabled()
    val phase: Float = if (animations) {
        val transition = rememberInfiniteTransition(label = "mcmSkeleton")
        val animated by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = McmMotion.Shimmer, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "mcmSkeletonPhase",
        )
        animated
    } else {
        0f
    }

    Box(
        modifier = modifier
            .clip(shape)
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                },
            )
            .drawBehind {
                val base = McmColors.bg3
                val highlight = McmColors.bg2
                if (!animations) {
                    drawRect(base)
                    return@drawBehind
                }
                val width = size.width.coerceAtLeast(1f)
                // 扫光从左侧外部进入、右侧外部离开；三段同色收尾，循环重启看不出接缝。
                val sweepX = (phase * 1.6f - 0.6f) * width
                val brush = Brush.linearGradient(
                    colors = listOf(base, highlight, base),
                    start = Offset(sweepX, 0f),
                    end = Offset(sweepX + width * 0.6f, size.height * 0.5f),
                )
                drawRect(brush)
            },
    )
}
