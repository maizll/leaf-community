package com.maizll.leafcommunity.ui.common

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.ui.theme.McmHapticEvent
import com.maizll.leafcommunity.ui.theme.rememberMcmHaptic

/**
 * 下拉刷新封装（共享交互层第二批，基于 Material3 [PullToRefreshBox]）。
 *
 * - 指示器样式、拖拽、吸附与刷新动画全部由 M3 官方组件负责，不自绘下拉控件。
 * - 触觉（INTERACTION.md 3.6 / INTERACTION-REDESIGN.md）：下拉距离越过 [hapticThreshold]（默认 64dp）时
 *   触发一次轻触觉（[McmHapticEvent.PullRefresh]），每次下拉最多一次；松手回弹/刷新完成后重新计数。
 *   M3 默认位置阈值（[PullToRefreshDefaults.PositionalThreshold]，80dp）与 64dp 不同，因此用
 *   `distanceFraction × 位置阈值` 换算实际下拉距离，而不是直接判断 fraction >= 1。
 * - 减动效：M3 指示器动画跟随系统动画缩放（MotionDurationScale），系统关闭动画时自动跳过；
 *   本封装不叠加额外动画，只保留一次触觉反馈。
 * - 刷新中保留旧内容、失败提示、何时把 [isRefreshing] 置回 false 都由调用方与数据层决定，本组件不改数据。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun McmPullRefresh(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    hapticThreshold: Dp = 64.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    // 状态与指示器全部留在内部：对外签名不暴露 @ExperimentalMaterial3Api 类型，调用方无需 opt-in
    val state = rememberPullToRefreshState()
    val haptic = rememberMcmHaptic()
    val density = LocalDensity.current
    val positionalThresholdPx = with(density) { PullToRefreshDefaults.PositionalThreshold.toPx() }
    val hapticThresholdPx = with(density) { hapticThreshold.toPx() }
    var thresholdFired by remember { mutableStateOf(false) }

    // 刷新开始后复位，允许下一次下拉再次触发触觉
    LaunchedEffect(isRefreshing) {
        if (isRefreshing) thresholdFired = false
    }
    LaunchedEffect(state) {
        snapshotFlow { state.distanceFraction }.collect { fraction ->
            val pulledPx = fraction * positionalThresholdPx
            if (pulledPx >= hapticThresholdPx && !thresholdFired) {
                thresholdFired = true
                haptic(McmHapticEvent.PullRefresh)
            } else if (pulledPx <= 0f) {
                thresholdFired = false
            }
        }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier,
        state = state,
        contentAlignment = Alignment.TopCenter,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = state,
                isRefreshing = isRefreshing,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        },
        content = content,
    )
}
