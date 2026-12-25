package com.maizll.leafcommunity.ui.common

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabIndicatorScope
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmMotion
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSize

/**
 * 带动画的 Tab 容器（共享交互层第二批，见 INTERACTION-REDESIGN.md 第三节与第五节）。
 *
 * - 顶部用 Material3 [PrimaryTabRow] / [PrimaryScrollableTabRow] + [Tab]（官方组件，不手写 Tab 外壳）；
 *   16×2 短横指示条由本组件自绘，并通过 M3 的 `tabIndicatorOffset` 跨 Tab 平移（M3 自带过渡）。
 * - 选中态同时有颜色、字重、短横三处变化，不只靠颜色（色弱可辨）。
 * - 下方内容用 [AnimatedContent] 做 220ms 淡入 / 180ms 淡出（[McmMotion.Enter] / [McmMotion.Exit]）。
 * - 再次点击已选中的 Tab 不回调 [onSelect]（避免重复刷新）。
 * - 默认用 [label] 渲染纯文字 Tab；需要图标 / 未读角标 / 自定义排布时传 [tabContent]（走 M3 Tab 的
 *   content 槽，仍保留 selectable 语义、ripple、选中色与 48dp 最小高度），此时 [label] 不再使用。
 * - [scrollable] = true 时改用 M3 官方 [PrimaryScrollableTabRow]（按内容宽度定宽 + 横向滑动 + 选中项自动
 *   滚入可视区），用于栏目多到会被等分挤压成省略号的场景（如论坛 9 个栏目）；默认 false 保持原等分外观。
 * - [tabsModifier] 加在 Tab 行上（例如整行左右留白）；[tabModifier] 给单个 Tab 加修饰符（例如固定高度）。
 *
 * 指示条为什么自绘而不用 [TabRowDefaults.PrimaryIndicator]：
 *   Material3 1.3.2 的 PrimaryIndicator 内部是 `requiredHeight(height)` 的 Spacer，在本项目的 Tab 行
 *   上下文里会被裁掉 1dp（实测：传 2.dp 渲染成 1.dp、传 4.dp 渲染成 3.dp，恒定少 1dp）。
 *   自绘 Box 用同样的 `tabIndicatorOffset` 定位，厚度精确等于 [McmSize.tabIndicatorHeight]（2dp），
 *   且等分/横滑两个分支共用同一段代码，视觉完全一致。
 *
 * 分隔线：M3 1.3.2 的 [PrimaryTabRow] 默认在 Tab 行底部带一条 divider，而 [PrimaryScrollableTabRow]
 *   没有；这里两个分支统一传 `divider = {}`（本项目白卡描边风格不需要额外分隔线，避免同一行两套视觉）。
 *
 * 横滑可发现性：[scrollable] = true 时在 Tab 行左右两端叠一层渐隐遮罩（[McmSize.tabEdgeFadeWidth]），
 *   提示还有更多栏目可横滑；遮罩只做视觉、不参与点击，不影响 Tab 的触控热区与行高。
 *
 * 用法：
 * ```
 * McmAnimatedTabs(
 *     tabs = listOf("作品", "收藏", "赞过"),
 *     selected = tab,
 *     onSelect = { tab = it },
 *     label = { it },
 * ) { current -> Grid(current) }
 * ```
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> McmAnimatedTabs(
    tabs: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: ((T) -> String)? = null,
    modifier: Modifier = Modifier,
    /** 可选的选中下标覆盖：默认按 `tabs.indexOf(selected)`；传 -1 表示当前没有选中项（不画指示条、无 Tab 选中）。 */
    selectedIndex: Int? = null,
    enabled: (T) -> Boolean = { true },
    indicatorColor: Color = McmColors.brand,
    contentModifier: Modifier = Modifier,
    tabsModifier: Modifier = Modifier,
    tabModifier: (T) -> Modifier = { Modifier },
    tabContent: (@Composable (tab: T, selected: Boolean) -> Unit)? = null,
    /** true = 可横滑（M3 [PrimaryScrollableTabRow]，Tab 按内容宽度、选中项自动滚入可视区）；默认 false = 等分。 */
    scrollable: Boolean = false,
    content: @Composable (T) -> Unit,
) {
    val activeIndex = (selectedIndex ?: tabs.indexOf(selected)).takeIf { it in tabs.indices } ?: -1
    val rowSelectedIndex = activeIndex.coerceAtLeast(0)
    val scrollState = rememberScrollState()
    // 指示条：等分（PrimaryTabRow）与横滑（PrimaryScrollableTabRow）共用同一套 16×2 品牌色短横。
    //
    // 为什么自绘而不是用 TabRowDefaults.PrimaryIndicator：
    //   M3 1.3.2 的 PrimaryIndicator 内部是 requiredHeight(height) 的 Spacer，但它的测量约束会被
    //   上层 Tab 行的布局覆盖，实测在本项目里被裁掉 1dp（传 2.dp 渲染 1.dp、传 4.dp 渲染 3.dp）。
    //   自绘 Box 配 requiredWidth/requiredHeight 后厚度精确等于 McmSize.tabIndicatorHeight（2dp）。
    //
    // 为什么横滑分支要额外上移 1dp：
    //   M3 的 PrimaryScrollableTabRow 把指示条对齐到 Tab 内容底部，而本项目 Tab 行有 1px 描边，
    //   横滑分支的指示条底部正好压在描边上被裁掉 1dp（等分分支无此问题，实测同为 2dp）。
    //   这里给横滑分支的指示条上移 1dp，两个分支最终渲染厚度都是 2dp、视觉一致。
    val indicator: @Composable TabIndicatorScope.() -> Unit = {
        if (activeIndex >= 0) {
            Box(
                modifier = Modifier
                    .tabIndicatorOffset(rowSelectedIndex, matchContentSize = false)
                    .requiredWidth(McmSize.tabIndicatorWidth)
                    .requiredHeight(McmSize.tabIndicatorHeight)
                    .then(if (scrollable) Modifier.offset(y = (-1).dp) else Modifier)
                    .background(indicatorColor, RoundedCornerShape(McmRadius.full)),
            )
        }
    }
    val tabsContent: @Composable () -> Unit = {
        tabs.forEachIndexed { index, tab ->
            val active = index == activeIndex
            if (tabContent != null) {
                Tab(
                    selected = active,
                    onClick = { if (!active) onSelect(tab) },
                    modifier = tabModifier(tab),
                    enabled = enabled(tab),
                    selectedContentColor = McmColors.text,
                    unselectedContentColor = McmColors.text3,
                    content = { tabContent(tab, active) },
                )
            } else {
                Tab(
                    selected = active,
                    onClick = { if (!active) onSelect(tab) },
                    modifier = tabModifier(tab),
                    enabled = enabled(tab),
                    selectedContentColor = McmColors.text,
                    unselectedContentColor = McmColors.text3,
                    text = {
                        Text(
                            text = label?.invoke(tab) ?: tab.toString(),
                            fontSize = McmFont.noteTitle,
                            lineHeight = McmFont.noteTitleLine,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }
        }
    }
    Column(modifier = modifier) {
        if (scrollable) {
            // 横滑模式：Tab 按内容宽度定宽（长标题不省略），选中项由 M3 自动滚入可视区。
            // 两端叠渐隐遮罩提示「还有更多栏目可横滑」：用官方 ScrollState 的
            // canScrollBackward / canScrollForward 判断方向（不自己算滚动偏移），
            // 遮罩只做视觉、没有 pointerInput，不参与命中测试，因此不影响 Tab 的点击热区。
            Box {
                PrimaryScrollableTabRow(
                    selectedTabIndex = rowSelectedIndex,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(tabsModifier),
                    scrollState = scrollState,
                    containerColor = McmColors.bg,
                    contentColor = McmColors.text,
                    edgePadding = 0.dp,
                    divider = {},
                    indicator = indicator,
                ) { tabsContent() }
                val fadeBrushStart = Brush.horizontalGradient(
                    listOf(McmColors.bg, Color.Transparent),
                )
                val fadeBrushEnd = Brush.horizontalGradient(
                    listOf(Color.Transparent, McmColors.bg),
                )
                if (scrollState.canScrollBackward) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxHeight()
                            // 底部留出指示条那一条，遮罩不压指示条（留白与行底同色，无缝）
                            .padding(bottom = McmSize.tabIndicatorHeight)
                            .width(McmSize.tabEdgeFadeWidth)
                            .background(fadeBrushStart),
                    )
                }
                if (scrollState.canScrollForward) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .padding(bottom = McmSize.tabIndicatorHeight)
                            .width(McmSize.tabEdgeFadeWidth)
                            .background(fadeBrushEnd),
                    )
                }
            }
        } else {
            PrimaryTabRow(
                selectedTabIndex = rowSelectedIndex,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(tabsModifier),
                containerColor = McmColors.bg,
                contentColor = McmColors.text,
                divider = {},
                indicator = indicator,
            ) { tabsContent() }
        }
        AnimatedContent(
            targetState = selected,
            modifier = contentModifier.fillMaxWidth(),
            transitionSpec = {
                fadeIn(
                    animationSpec = tween(durationMillis = McmMotion.Enter, easing = McmMotion.Standard),
                ) togetherWith fadeOut(
                    animationSpec = tween(durationMillis = McmMotion.Exit, easing = McmMotion.EmphasizedAccelerate),
                )
            },
            label = "mcmTabsContent",
        ) { current ->
            content(current)
        }
    }
}
