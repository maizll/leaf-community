package com.maizll.leafcommunity.ui.theme

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/**
 * 全 App 唯一的动效令牌来源（见 design-mockups/INTERACTION-REDESIGN.md 第二节、
 * design-mockups/interaction/INTERACTION.md 第 2 节）。
 *
 * 使用约定：
 * - 所有新动画先归入 Press / State / Exit / Enter / Page 中的一档；不属于就不加。
 * - Compose 的 animate* / Transition 已跟随系统「移除动画」（MotionDurationScale）；
 *   只有 stagger 的 delay 与无限循环的 shimmer 需要额外读 [animationsEnabled]。
 * - 页面里不要再写 1150 / 600 / 180 这类散落数字。
 */
object McmMotion {
    /** 按压缩放 / 触感（ms） */
    const val Press = 120

    /** 选中、开关、交叉淡入、计数变化（ms） */
    const val State = 160

    /** 退出 / 收起（ms） */
    const val Exit = 180

    /** 进入 / 展开（ms） */
    const val Enter = 220

    /** 页面级转场（ms） */
    const val Page = 300

    /** 列表首载阶梯入场单项间隔（ms） */
    const val Stagger = 30

    /** 骨架屏扫光单圈（ms） */
    const val Shimmer = 1200

    /** 点赞心形缩放一轮（ms）：1.0 → 1.2 → 1.0 */
    const val LikeBurst = 280

    // ── 弹簧规格（第一阶段接线新增）──────────────────────────────────────
    //
    // 规范：spring 只用于「有情绪反馈」的动作 —— 点赞 / 收藏 / 关注 /
    // Tab 切换 / 提交成功；其余（滚动、页面进入、列表入场）仍走 tween。
    // 硬性理由：弹簧的过冲会在元素静止前越过目标值，用在滚动或入场上会让
    // 版式看起来「飘」；用在确认类动作上则正好给出「弹一下」的确认感。
    //
    // dampingRatio 语义（Compose）：
    //   < 1  欠阻尼 —— 会过冲（bounce），用于点赞 / 提交成功
    //   = 1  临界阻尼 —— 不过冲，用于 Tab 切换
    //   > 1  过阻尼 —— 收敛更慢且不过冲，用于需要「稳」的场合
    // stiffness 越大越快；下表取值对应「一屏之内能看清弹性」的量级。

    /** 回弹过冲档（dampingRatio < 1）：点赞 / 收藏 / 关注。 */
    const val SpringBounceDamping = 0.55f

    /** 回弹过冲档的刚度。 */
    const val SpringBounceStiffness = 900f

    /** 临界档（dampingRatio = 1）：Tab 切换，成功时几乎无过冲但仍有弹性。 */
    const val SpringCriticalDamping = 1f

    /** 临界档的刚度。 */
    const val SpringCriticalStiffness = 700f

    /** 确认档（dampingRatio < 1、刚度更低）：提交成功的「落定」回弹。 */
    const val SpringConfirmDamping = 0.7f

    /** 确认档的刚度。 */
    const val SpringConfirmStiffness = 420f

    /** 标准缓动：绝大多数状态变化 */
    val Standard: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** 强调减速：进入 / 展开 */
    val EmphasizedDecelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

    /** 强调加速：退出 / 收起 */
    val EmphasizedAccelerate: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    /** 兼容 INTERACTION.md 里的旧命名。 */
    val Emphasized: Easing get() = EmphasizedDecelerate
    val Accelerate: Easing get() = EmphasizedAccelerate
    val Linear: Easing = LinearEasing

    fun <T> standard(ms: Int = State) = tween<T>(ms, easing = Standard)
    fun <T> emphasized(ms: Int = Page) = tween<T>(ms, easing = EmphasizedDecelerate)
    fun <T> accelerate(ms: Int = Exit) = tween<T>(ms, easing = EmphasizedAccelerate)

    // ── 弹簧规格工厂 ───────────────────────────────────────────────────

    /**
     * 回弹档：点赞 / 收藏 / 关注等确认型动作，会过冲再回落。
     * [visible] 为 false（系统关闭动画）时退回 [State] 时长的 tween，不留残留动画。
     */
    fun <T> bounce(visible: Boolean = true) =
        if (visible) {
            spring<T>(
                dampingRatio = SpringBounceDamping,
                stiffness = SpringBounceStiffness,
            )
        } else {
            tween<T>(State, easing = Standard)
        }

    /**
     * 临界档：Tab 切换等「位置变化」反馈，几乎不过冲但保留弹性。
     */
    fun <T> critical(visible: Boolean = true) =
        if (visible) {
            spring<T>(
                dampingRatio = SpringCriticalDamping,
                stiffness = SpringCriticalStiffness,
            )
        } else {
            tween<T>(State, easing = Standard)
        }

    /**
     * 确认档：提交成功等「落定」反馈，刚度更低、回落更柔。
     */
    fun <T> confirm(visible: Boolean = true) =
        if (visible) {
            spring<T>(
                dampingRatio = SpringConfirmDamping,
                stiffness = SpringConfirmStiffness,
            )
        } else {
            tween<T>(State, easing = Standard)
        }

    /** 系统「移除动画」时把时长归零；用于 delay / 无限循环等需要手动降级的位置。 */
    fun duration(ms: Int, animationsEnabled: Boolean): Int = if (animationsEnabled) ms else 0
}

/**
 * 系统是否允许动画（Settings.Global.ANIMATOR_DURATION_SCALE > 0）。
 * 读不到时按允许处理，避免意外把动画全部关掉。
 */
fun animationsEnabled(context: Context): Boolean =
    runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) > 0f
    }.getOrDefault(true)

/** 组合内读取系统「移除动画」设置；只在进入组合时读取一次。 */
@Composable
fun rememberAnimationsEnabled(): Boolean {
    val context = LocalView.current.context
    return remember(context) { animationsEnabled(context) }
}

/** 触觉强度，只用于 [McmHapticEvent] 定义的四类事件。 */
enum class McmHapticKind { Light, Confirm, Reject }

/**
 * 触觉策略（见 INTERACTION.md 3.6）：
 * 只允许 点赞 / 收藏 / 关注、切换底栏 Tab、下拉越过 64dp、提交结果 四类事件，
 * 其余（滚动、打开页面、普通卡片点击、键盘弹起、列表入场）一律不震。
 */
enum class McmHapticEvent(val kind: McmHapticKind) {
    Like(McmHapticKind.Light),
    Favorite(McmHapticKind.Light),
    Follow(McmHapticKind.Light),
    TabSwitch(McmHapticKind.Light),
    PullRefresh(McmHapticKind.Light),
    SubmitSuccess(McmHapticKind.Confirm),
    SubmitFailure(McmHapticKind.Reject),
}

/** 在 View 上触发一次策略内的触觉反馈。 */
fun View.mcmHaptic(kind: McmHapticKind) {
    val id = when (kind) {
        McmHapticKind.Light -> HapticFeedbackConstants.CLOCK_TICK
        McmHapticKind.Confirm ->
            if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CLOCK_TICK
        McmHapticKind.Reject ->
            if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.CLOCK_TICK
    }
    performHapticFeedback(id)
}

/** 组合内触发策略内触觉：`val haptic = rememberMcmHaptic(); haptic(McmHapticEvent.Like)`。 */
@Composable
fun rememberMcmHaptic(): (McmHapticEvent) -> Unit {
    val view = LocalView.current
    return remember(view) {
        { event: McmHapticEvent -> view.mcmHaptic(event.kind) }
    }
}

/**
 * 提交结果的触觉出口（第一阶段接线）。
 *
 * 用法：`mcmSubmitFeedback(haptic)(true)` —— true 表示成功，false 表示失败。
 * 放在提交回调的成功/失败分支里各调一次，避免每个页面各写一套。
 * 之所以收口到一处：触觉事件类型是封闭枚举，新增页面不该自己造新的震动语义。
 */
@Composable
fun rememberMcmSubmitFeedback(): (Boolean) -> Unit {
    val haptic = rememberMcmHaptic()
    return remember(haptic) {
        { success: Boolean ->
            haptic(if (success) McmHapticEvent.SubmitSuccess else McmHapticEvent.SubmitFailure)
        }
    }
}
