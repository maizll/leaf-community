package com.maizll.leafcommunity.ui.common.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

/**
 * 播放器后台暂停 / 回前台恢复（共享交互层）：
 *
 * - `ON_STOP`（应用退到后台/锁屏）：调用 [McmPlayerController.pauseForBackground] 暂停底层播放，
 *   但保留 [McmPlayerState.playWhenReady] 用户意图；
 * - `ON_START`（回到前台）：调用 [McmPlayerController.resumeFromBackground]，若用户意图是播放且未被
 *   音频焦点临时占用，则恢复播放；
 * - [enabled] = false 时不挂载观察者（JVM 截图 / 预览模式不接触播放器）；
 * - 三处播放页在持有控制器的同一组合层调用一次即可；每个页面各自控制器互不影响。
 *
 * 用法：
 * ```
 * val controller = remember { McmPlayerController() }
 * rememberMcmPlayerLifecycle(controller)
 * ```
 */
@Composable
fun rememberMcmPlayerLifecycle(
    controller: McmPlayerController,
    enabled: Boolean = true,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, controller, enabled) {
        if (!enabled) return@DisposableEffect onDispose { }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> controller.pauseForBackground()
                Lifecycle.Event.ON_START -> controller.resumeFromBackground()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}
