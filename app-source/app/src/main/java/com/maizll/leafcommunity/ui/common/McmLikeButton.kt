package com.maizll.leafcommunity.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmHapticEvent
import com.maizll.leafcommunity.ui.theme.McmMotion
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmText
import com.maizll.leafcommunity.ui.theme.rememberAnimationsEnabled
import com.maizll.leafcommunity.ui.theme.rememberMcmHaptic

/**
 * 点赞按钮（共享交互层第一批）：心形 + 可选计数。
 *
 * - 心形用 [McmIcons.Like] / [McmIcons.LikeFilled]，颜色见 [tint]（点赞后品牌色）。
 * - 从「未赞 → 已赞」时心形做一轮 1.0 → 1.2 → 1.0 缩放（共 [McmMotion.LikeBurst] ms）；
 *   取消点赞不播放（含 burst 动画中途取消：立即复位到 1.0）；系统「移除动画」开启时直接切到终态。
 * - 计数用 `animateIntAsState`（[McmMotion.State]）与等宽数字 [McmText.tnum]，变化不跳版；
 *   显示文案默认 `count.toString()`，可用 [formatCount] 改成「x.x万」等格式化结果。
 * - 可点击时（[onClick] 非 null）使用 [McmPressable] 提供 M3 ripple、48dp 热区与禁用态；
 *   点击受理时触发一次轻触觉。图标自身不带 contentDescription，由外层统一给出
 *   「动作（contentDescription）+ 状态（stateDescription）」，避免读屏重复播报。
 * - [onClick] 为 null 时是纯展示（不可点、无 ripple）：只输出心形与计数，外层给出状态描述
 *   （「已点赞」/「未点赞」），供「收藏 / 赞过」这类只看不点的列表使用。
 * - 状态由父级持有（乐观更新在父级做）：本组件只负责展示、动画与回调。
 *
 * @param liked 当前是否已点赞
 * @param count 点赞数
 * @param onClick 点击回调（由父级切换 liked / 发请求 / 失败回滚）；null = 纯展示
 * @param vertical true = 图标在上、计数在下（右侧操作栏）；false = 横向（卡片内「♡ 数」）
 * @param iconCountGap 横向布局下图标与计数的间距（卡片内 2dp、独立按钮默认 4dp）
 * @param formatCount 计数显示格式化（默认原样数字）
 */
@Composable
fun McmLikeButton(
    liked: Boolean,
    count: Int,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    vertical: Boolean = false,
    showCount: Boolean = true,
    iconSize: Dp = 22.dp,
    iconCountGap: Dp = 4.dp,
    shape: Shape = RoundedCornerShape(McmRadius.full),
    tint: Color = if (liked) McmColors.brand else McmColors.text3,
    countColor: Color = McmColors.text3,
    countTextSize: TextUnit = McmFont.caption,
    contentDescription: String? = null,
    /** 可选：自定义未激活/激活图标（默认心形 Like/LikeFilled），例如收藏用 Star/StarFilled。 */
    icon: ImageVector? = null,
    activeIcon: ImageVector? = null,
    /** 可选：读屏状态描述覆盖（默认「已点赞」/「未点赞」），例如收藏传「已收藏」/「未收藏」。 */
    stateDescription: String? = null,
    formatCount: (Int) -> String = { it.toString() },
) {
    val haptic = rememberMcmHaptic()
    val animations = rememberAnimationsEnabled()
    val scale = remember { Animatable(1f) }
    var previousLiked by remember { mutableStateOf(liked) }

    LaunchedEffect(liked) {
        if (!liked) {
            // 取消点赞（含 burst 动画中途被取消）：立刻复位到 1.0，避免心形停在放大态
            scale.snapTo(1f)
        } else if (!previousLiked && animations) {
            // 第一阶段接线：点赞心形改用弹簧（过冲回弹），不再走固定 tween ——
            // 「弹一下」的弹性回弹是情绪反馈的主要来源。
            scale.snapTo(1f)
            // 冲起保留弹簧过冲手感；回落消费 LikeBurst 令牌（规范一轮 1.0→1.2→1.0 共 280ms）
            scale.animateTo(
                targetValue = 1.2f,
                animationSpec = McmMotion.bounce(),
            )
            scale.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = McmMotion.LikeBurst / 2, easing = McmMotion.Standard),
            )
        } else if (!animations) {
            scale.snapTo(1f)
        }
        previousLiked = liked
    }

    val animatedCount by animateIntAsState(
        targetValue = count,
        animationSpec = tween(durationMillis = McmMotion.State, easing = McmMotion.Standard),
        label = "mcmLikeCount",
    )
    val heartIcon = if (liked) (activeIcon ?: icon ?: McmIcons.LikeFilled) else (icon ?: McmIcons.Like)
    // 图标自身不再带 contentDescription：由外层可点区域统一给出「动作 + 状态」，
    // 避免读屏把同一信息连播两遍。
    val stateDesc = stateDescription ?: if (liked) "已点赞" else "未点赞"
    val desc = contentDescription ?: if (liked) "取消点赞" else "点赞"
    val iconScale = if (animations) scale.value else 1f

    val content: @Composable () -> Unit = {
        if (vertical) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                LikeHeart(icon = heartIcon, tint = tint, size = iconSize, scale = iconScale)
                if (showCount) {
                    Spacer(Modifier.height(2.dp))
                    LikeCount(animatedCount, countColor, countTextSize, formatCount)
                }
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                LikeHeart(icon = heartIcon, tint = tint, size = iconSize, scale = iconScale)
                if (showCount) {
                    Spacer(Modifier.width(iconCountGap))
                    LikeCount(animatedCount, countColor, countTextSize, formatCount)
                }
            }
        }
    }

    if (onClick != null) {
        McmPressable(
            onClick = {
                haptic(McmHapticEvent.Like)
                onClick()
            },
            modifier = modifier.semantics {
                this.contentDescription = desc
                this.stateDescription = stateDesc
            },
            enabled = enabled,
            shape = shape,
            minTouchSize = 48.dp,
            scaleOnPress = false,
            contentAlignment = Alignment.Center,
            content = { content() },
        )
    } else {
        // 纯展示：不可点、无 ripple、无 48dp 最小尺寸；外层给出状态描述（沿用旧卡片图标语义）
        Box(
            modifier = modifier.semantics {
                this.contentDescription = contentDescription ?: stateDesc
                this.stateDescription = stateDesc
            },
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

@Composable
private fun LikeHeart(
    icon: ImageVector,
    tint: Color,
    size: Dp,
    scale: Float,
) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
    )
}

@Composable
private fun LikeCount(count: Int, color: Color, textSize: TextUnit, formatCount: (Int) -> String) {
    Text(
        text = formatCount(count),
        color = color,
        fontSize = textSize,
        style = McmText.tnum,
        maxLines = 1,
    )
}
