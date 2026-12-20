package com.maizll.leafcommunity.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 轻提示状态（对齐 H5 toast：顶部悬浮、深色圆角胶囊、~2 秒自动消失）。
 * 由 McmApp 创建并通过 [LocalMcmToast] 下发；页面里 `LocalMcmToast.current.show("...")`。
 */
class McmToastState internal constructor(private val scope: CoroutineScope) {
    var message by mutableStateOf<String?>(null)
        private set

    private var hideJob: Job? = null

    fun show(text: String, durationMs: Long = 2200L) {
        if (text.isBlank()) return
        hideJob?.cancel()
        message = text
        hideJob = scope.launch {
            delay(durationMs)
            message = null
        }
    }

    fun dismiss() {
        hideJob?.cancel()
        message = null
    }
}

@Composable
fun rememberMcmToastState(): McmToastState {
    val scope = rememberCoroutineScope()
    return remember(scope) { McmToastState(scope) }
}

/** 由 McmApp 在根层提供；独立预览里需自行 CompositionLocalProvider。 */
val LocalMcmToast = staticCompositionLocalOf<McmToastState> {
    error("LocalMcmToast 未提供：请在 McmApp 内使用")
}

/**
 * 轻提示宿主。放在 McmApp 根 Box 顶层，调用方用 Modifier.align(TopCenter) 定位。
 * 默认在顶栏下方 14dp 处出现（由 McmApp 传 padding）。
 */
@Composable
fun McmToastHost(
    state: McmToastState,
    modifier: Modifier = Modifier,
) {
    val msg = state.message
    if (msg == null) return
    Box(modifier = modifier, contentAlignment = Alignment.TopCenter) {
        Text(
            text = msg,
            color = McmColors.bg,
            fontSize = McmFont.f13,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .widthIn(max = 320.dp)
                .clip(RoundedCornerShape(McmRadius.full))
                .background(Color(0xEB16181C))
                .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s3),
        )
    }
}
