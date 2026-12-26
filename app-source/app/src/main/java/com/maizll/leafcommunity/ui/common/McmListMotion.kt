package com.maizll.leafcommunity.ui.common

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import com.maizll.leafcommunity.ui.theme.McmMotion
import com.maizll.leafcommunity.ui.theme.rememberAnimationsEnabled

/**
 * 列表动效（第一阶段接线新增）。
 *
 * 目的：把「列表项入场 / 增删位移 / 阶梯延迟」这三件事收口到一处，
 * 让首页 / 信息流 / 论坛 / 商城 / 搜索 / 我的 的列表都有一致的节奏，
 * 而不是每个页面各写一份动画参数。
 *
 * 设计要点：
 *  - 入场用淡入（fadeInSpec），**不做位移**：列表项位移会在瀑布流里
 *    造成「卡片跳一下」，反而显得不稳；
 *  - 增删用 placementSpec（位移 + 淡入淡出），让插入/删除有连续感；
 *  - 阶梯延迟只作用于**首屏**前若干项（[McmListMotion.StaggerLimit]），
 *    否则长列表会一直有延迟，用户滚动时反而觉得卡；
 *  - 系统「移除动画」时全部退回即时（duration=0），不留残留。
 */
object McmListMotion {
    /** 参与阶梯入场的最大项数：首屏可见的那几项。 */
    const val StaggerLimit = 8

    /** 单项阶梯间隔（ms），取自 [McmMotion.Stagger]。 */
    val StaggerStep: Int get() = McmMotion.Stagger

    /** 入场淡入时长（ms）。 */
    const val EnterFadeMs = 180

    /** 增删位移时长（ms）。 */
    const val PlacementMs = 220
}

/**
 * 首屏阶梯延迟（ms）的纯函数口径。
 *
 * 抽出成纯函数是为了让单测能直接验证「系统关闭动画 → 延迟归零」这条降级契约，
 * 而不是复刻一份公式在测试里（复刻会与实现漂移）。
 *
 * @param index 该项在列表中的序号。
 * @param animationsEnabled 系统是否允许动画（系统「移除动画」为 false）。
 */
fun mcmStaggerDelayMs(index: Int, animationsEnabled: Boolean): Int {
    if (!animationsEnabled) return 0
    // 阶梯只属于首屏：index >= StaggerLimit 的项（滚动中新进入视口）零延迟即时淡入，
    // 对齐 INTERACTION.md:311「animateItem 不负责滚动项 stagger」。
    return if (index < McmListMotion.StaggerLimit) index * McmListMotion.StaggerStep else 0
}

/**
 * 列表项的入场 + 增删动画修饰符。
 *
 * 用法（LazyListScope 的 items 内）：
 * ```
 * itemsIndexed(list, key = { _, it -> it.id }) { index, item ->
 *     McmNoteCard(item = item, modifier = Modifier.mcmAnimateItem(index))
 * }
 * ```
 *
 * 为什么返回 Modifier 而不是包一层内容容器：
 *  - `Modifier.animateItem` 本身就是 LazyItemScope 的扩展，返回一个 Modifier；
 *  - 直接挂到卡片自己的 modifier 上，不额外插入布局节点，
 *    因此不会改变卡片的测量尺寸与占位（840dp 限宽容器、顶栏高度都不受影响）。
 *
 * @param index 该项在列表中的序号，用于阶梯延迟。
 */
@Composable
fun LazyItemScope.mcmAnimateItem(index: Int): Modifier {
    val animations = rememberAnimationsEnabled()
    // 阶梯延迟：只对首屏前若干项生效，且系统关动画时归零
    val delayMs = remember(index, animations) {
        mcmStaggerDelayMs(index, animations)
    }
    val fadeInSpec: FiniteAnimationSpec<Float> = tween(
        durationMillis = if (animations) McmListMotion.EnterFadeMs else 0,
        delayMillis = delayMs,
        easing = McmMotion.Standard,
    )
    val fadeOutSpec: FiniteAnimationSpec<Float> = tween(
        durationMillis = if (animations) McmMotion.Exit else 0,
        easing = McmMotion.EmphasizedAccelerate,
    )
    val placementSpec: FiniteAnimationSpec<IntOffset> = tween(
        durationMillis = if (animations) McmListMotion.PlacementMs else 0,
        easing = McmMotion.Standard,
    )
    // animateItem 是 Modifier 的成员扩展（Modifier.animateItem(...)），
    // 只能在 LazyItemScope / LazyStaggeredGridItemScope 接收者内部调用。
    return Modifier.animateItem(
        fadeInSpec = fadeInSpec,
        placementSpec = placementSpec,
        fadeOutSpec = fadeOutSpec,
    )
}

/**
 * 瀑布流（[androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid]）版本：
 * 作用域类型不同，动画参数完全一致。
 */
@Composable
fun androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridItemScope.mcmAnimateItem(
    index: Int,
): Modifier {
    val animations = rememberAnimationsEnabled()
    val delayMs = remember(index, animations) {
        mcmStaggerDelayMs(index, animations)
    }
    val fadeInSpec: FiniteAnimationSpec<Float> = tween(
        durationMillis = if (animations) McmListMotion.EnterFadeMs else 0,
        delayMillis = delayMs,
        easing = McmMotion.Standard,
    )
    val fadeOutSpec: FiniteAnimationSpec<Float> = tween(
        durationMillis = if (animations) McmMotion.Exit else 0,
        easing = McmMotion.EmphasizedAccelerate,
    )
    val placementSpec: FiniteAnimationSpec<IntOffset> = tween(
        durationMillis = if (animations) McmListMotion.PlacementMs else 0,
        easing = McmMotion.Standard,
    )
    // animateItem 是 Modifier 的成员扩展（Modifier.animateItem(...)），
    // 只能在 LazyItemScope / LazyStaggeredGridItemScope 接收者内部调用。
    return Modifier.animateItem(
        fadeInSpec = fadeInSpec,
        placementSpec = placementSpec,
        fadeOutSpec = fadeOutSpec,
    )
}

/**
 * 列表项间距用的统一淡入淡出规格（供自定义 placement 的场景使用）。
 */
@Composable
fun rememberMcmListFadeInSpec(): FiniteAnimationSpec<Float> {
    val animations = rememberAnimationsEnabled()
    return remember(animations) {
        tween(
            durationMillis = if (animations) McmListMotion.EnterFadeMs else 0,
            easing = McmMotion.Standard,
        )
    }
}

/** 列表项增删位移规格。 */
@Composable
fun rememberMcmListPlacementSpec(): FiniteAnimationSpec<IntOffset> {
    val animations = rememberAnimationsEnabled()
    return remember(animations) {
        tween(
            durationMillis = if (animations) McmListMotion.PlacementMs else 0,
            easing = McmMotion.Standard,
        )
    }
}

/** 列表项淡出规格。 */
@Composable
fun rememberMcmListFadeOutSpec(): FiniteAnimationSpec<Float> {
    val animations = rememberAnimationsEnabled()
    return remember(animations) {
        tween(
            durationMillis = if (animations) McmMotion.Exit else 0,
            easing = McmMotion.EmphasizedAccelerate,
        )
    }
}

/**
 * 首屏阶梯延迟（ms）：第 [index] 项应延迟多久。
 * 系统关闭动画时返回 0。
 */
@Composable
fun rememberMcmStaggerDelay(index: Int): Int {
    val animations = rememberAnimationsEnabled()
    return remember(index, animations) {
        mcmStaggerDelayMs(index, animations)
    }
}
