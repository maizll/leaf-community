package com.maizll.leafcommunity.ui.common

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmMotion
import com.maizll.leafcommunity.ui.theme.McmSpace

/**
 * 共享四态模型：加载 / 空 / 错误 / 有内容。
 *
 * 与旧 [StateUi]（三态）并存，不改旧调用方；新页面统一用 [McmState] + [McmStateView]，
 * 这样状态切换带统一的 220ms 淡入 / 180ms 淡出，而不是瞬变。
 */
sealed interface McmState<out T> {
    data object Loading : McmState<Nothing>
    data object Empty : McmState<Nothing>
    data class Error(val message: String? = null) : McmState<Nothing>
    data class Content<T>(val data: T) : McmState<T>
}

/**
 * 四态切换容器：内部用 [AnimatedContent] 做 220ms 淡入 / 180ms 淡出（[McmMotion.Enter] / [McmMotion.Exit]）。
 *
 * - [loading] 默认是 24dp 转圈；首屏加载建议传骨架（如 `HomeSkeleton`）。
 * - [empty] 默认复用 [EmptyState]（56dp 圆 + 图标 + 主副文案）。
 * - [error] 默认复用 [ErrorState]（带 `onRetry` 时显示「重新加载」文字按钮）；也可自定义并接收 message。
 * - [content] 只在 `McmState.Content` 时渲染，数据变化不重播状态过渡（contentKey 按状态类型区分）。
 */
@Composable
fun <T> McmStateView(
    state: McmState<T>,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
    loading: @Composable () -> Unit = { McmStateLoading() },
    empty: @Composable () -> Unit = { EmptyState() },
    error: @Composable (String?) -> Unit = { message ->
        ErrorState(message = message ?: "加载失败", onRetry = onRetry)
    },
    content: @Composable (T) -> Unit,
) {
    AnimatedContent(
        targetState = state,
        modifier = modifier,
        transitionSpec = {
            fadeIn(
                animationSpec = tween(durationMillis = McmMotion.Enter, easing = McmMotion.Standard),
            ) togetherWith fadeOut(
                animationSpec = tween(durationMillis = McmMotion.Exit, easing = McmMotion.EmphasizedAccelerate),
            )
        },
        contentKey = { keyOfState(it) },
        label = "mcmState",
    ) { current ->
        when (current) {
            is McmState.Loading -> loading()
            is McmState.Empty -> empty()
            is McmState.Error -> error(current.message)
            is McmState.Content -> content(current.data)
        }
    }
}

private fun keyOfState(state: McmState<*>): String = when (state) {
    is McmState.Loading -> "loading"
    is McmState.Empty -> "empty"
    is McmState.Error -> "error"
    is McmState.Content -> "content"
}

/** 默认加载态：居中 24dp 转圈 + 「加载中…」。首屏请改用骨架。 */
@Composable
fun McmStateLoading(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            CircularProgressIndicator(
                color = McmColors.text3,
                strokeWidth = 2.dp,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.height(McmSpace.s3))
            Text("加载中…", fontSize = McmFont.caption, color = McmColors.text3)
        }
    }
}
