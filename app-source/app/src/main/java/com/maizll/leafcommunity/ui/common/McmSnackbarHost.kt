package com.maizll.leafcommunity.ui.common

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmRadius

/**
 * 可撤销 Snackbar 的状态持有者（共享交互层第三批）。
 *
 * 用于「先改 UI、失败再回滚」的反馈闭环（INTERACTION-REDESIGN.md 第一节第 5 条）：
 * 删除 / 标为已读等操作先乐观更新，随后用 [showUndo] 给一条带「撤销」动作的提示；
 * 用户点「撤销」返回 [SnackbarResult.ActionPerformed]，调用方据此回滚并重新拉取。
 *
 * 底层仍是 Material3 [SnackbarHostState]，提示超时、排队、无障碍播报交给官方实现。
 */
@Stable
class McmSnackbarState internal constructor(
    internal val hostState: SnackbarHostState,
) {
    /** 显示一条 Snackbar；返回 [SnackbarResult.ActionPerformed] 表示用户点了动作按钮。 */
    suspend fun show(
        message: String,
        actionLabel: String? = null,
        withDismissAction: Boolean = false,
        duration: SnackbarDuration = if (actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short,
    ): SnackbarResult = hostState.showSnackbar(
        message = message,
        actionLabel = actionLabel,
        withDismissAction = withDismissAction,
        duration = duration,
    )

    /** 可撤销提示：默认带「撤销」动作与关闭按钮，时长为 Long（留足撤回时间）。 */
    suspend fun showUndo(
        message: String,
        actionLabel: String = "撤销",
        duration: SnackbarDuration = SnackbarDuration.Long,
    ): SnackbarResult = show(
        message = message,
        actionLabel = actionLabel,
        withDismissAction = true,
        duration = duration,
    )

    /** 立即关闭当前 Snackbar（例如页面离开或数据刷新时）。 */
    fun dismiss() {
        hostState.currentSnackbarData?.dismiss()
    }
}

/** 组合内创建并记住一个 [McmSnackbarState]。 */
@Composable
fun rememberMcmSnackbarState(): McmSnackbarState = remember { McmSnackbarState(SnackbarHostState()) }

/**
 * 统一外观的 Snackbar 宿主：基于 Material3 [SnackbarHost] + [Snackbar]。
 *
 * - 反色卡面：容器用 `McmColors.text`、内容用 `McmColors.bg`（浅色模式深底白字，深色模式浅底深字）。
 * - 动作按钮用品牌色，在反色卡面上保持可读：浅色模式 `brandVivid`，深色模式 `brandPress`。
 * - 位置由调用方决定：可放在 Scaffold 的 `snackbarHost` 槽，或自己 `align(Alignment.BottomCenter)`。
 */
@Composable
fun McmSnackbarHost(
    state: McmSnackbarState,
    modifier: Modifier = Modifier,
) {
    val actionColor = if (McmColors.dark) McmColors.brandPress else McmColors.brandVivid
    SnackbarHost(
        hostState = state.hostState,
        modifier = modifier,
    ) { data ->
        Snackbar(
            snackbarData = data,
            shape = RoundedCornerShape(McmRadius.md),
            containerColor = McmColors.text,
            contentColor = McmColors.bg,
            actionColor = actionColor,
        )
    }
}
