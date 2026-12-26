package com.maizll.leafcommunity.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmHapticEvent
import com.maizll.leafcommunity.ui.theme.rememberMcmHaptic
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmSize

/**
 * 底部 tab 栏 + 中间「+」发布按钮。
 *
 * 内部改用 Material 3 标准组件：
 *  - 底栏容器 [NavigationBar]：仍为 surface 底 + 顶部 1dp line、高度 [McmSize.tabbar]（56dp）+ 系统导航栏 inset。
 *  - tab 项 [NavigationBarItem]：自带 selected 语义（Role.Tab）、涟漪与无障碍；选中墨色 / 未选 text3。
 *    关闭后台「显示文字」时 `label = null`，由图标提供可读名称。
 *  - 未读用 [BadgedBox] + [Badge]（只显示 6dp 品牌圆点，不显示数字）。
 *  - 中央「+」用 [FloatingActionButton]：ink 底 + 纸色加号，44dp，上浮 10dp。
 *
 * 参数签名与旧版兼容；[badges] 只判断是否 > 0，渲染为 6dp 圆点。
 * tab 顺序 / 数量 / 标签、显示文字开关仍由调用方按后台配置传入。
 */
@Composable
fun McmBottomBar(
    tabs: List<BottomTab>,
    selected: BottomTab,
    onSelect: (BottomTab) -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier,
    badges: Map<BottomTab, Int> = emptyMap(),
    /** 后台「底部导航名称 DIY」下发的自定义名称；缺省用 tab.label。 */
    labels: Map<BottomTab, String> = emptyMap(),
    /** 后台「底部导航显示文字」：关闭后纯图标。 */
    showLabels: Boolean = true,
) {
    if (tabs.isEmpty()) return
    val half = tabs.size / 2
    val left = tabs.subList(0, half)
    val right = tabs.subList(half, tabs.size)
    val itemColors = NavigationBarItemDefaults.colors(
        // B 减重规则④：选中保持线性图标只换品牌色，不再实心替换（指示器 brandSoft 已恢复）
        selectedIconColor = McmColors.brandText,
        selectedTextColor = McmColors.brandText,
        unselectedIconColor = McmColors.text3,
        unselectedTextColor = McmColors.text3,
        // 第一阶段接线：恢复 M3 选中指示器（原为 Color.Transparent，把 M3 自带的
        // 滑动胶囊主动关掉了 —— 切 Tab 时没有任何位置反馈，只有颜色突变）。
        // 指示器用品牌浅底档（brandSoft），是纯图形不承载文字，
        // 保留纯图形裸 brand 的用法规律不受影响。
        indicatorColor = McmColors.brandSoft,
    )
    // Tab 切换触觉：McmHapticEvent.TabSwitch 早已定义但此前 0 处调用。
    val haptic = rememberMcmHaptic()
    val switchTab: (BottomTab) -> Unit = { tab ->
        if (tab != selected) haptic(McmHapticEvent.TabSwitch)
        onSelect(tab)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(McmColors.bg)
            .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 顶部 1dp 发丝线：用细线而不是阴影与页面分层
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(McmColors.line),
            )
            NavigationBar(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(McmSize.tabbar),
                containerColor = McmColors.bg,
                contentColor = McmColors.text,
                tonalElevation = 0.dp,
                windowInsets = WindowInsets(0, 0, 0, 0),
            ) {
                // 左右各占一半宽度（与旧结构一致：FAB 居中，左右两半等宽）
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    left.forEach { tab ->
                        BottomTabItem(
                            tab = tab,
                            label = labels[tab] ?: tab.label,
                            showLabel = showLabels,
                            selected = tab == selected,
                            badge = badges[tab] ?: 0,
                            colors = itemColors,
                            onClick = { switchTab(tab) },
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .padding(horizontal = 8.dp)
                        .offset(y = (-10).dp),
                ) {
                    FloatingActionButton(
                        onClick = onAddClick,
                        // 视觉与触控均为 48dp（满足 ≥48dp 热区；原手写为 44dp，见报告偏差说明）
                        modifier = Modifier.size(48.dp),
                        shape = CircleShape,
                        containerColor = McmColors.text,
                        contentColor = McmColors.bg2,
                        elevation = FloatingActionButtonDefaults.elevation(
                            defaultElevation = 4.dp,
                            pressedElevation = 4.dp,
                            focusedElevation = 4.dp,
                            hoveredElevation = 4.dp,
                        ),
                    ) {
                        Icon(
                            imageVector = McmIcons.Plus,
                            contentDescription = "发布",
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalArrangement = Arrangement.Start,
                ) {
                    right.forEach { tab ->
                        BottomTabItem(
                            tab = tab,
                            label = labels[tab] ?: tab.label,
                            showLabel = showLabels,
                            selected = tab == selected,
                            badge = badges[tab] ?: 0,
                            colors = itemColors,
                            onClick = { switchTab(tab) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.BottomTabItem(
    tab: BottomTab,
    label: String,
    showLabel: Boolean,
    selected: Boolean,
    badge: Int,
    colors: androidx.compose.material3.NavigationBarItemColors,
    onClick: () -> Unit,
) {
    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = {
            BadgedBox(
                badge = {
                    if (badge > 0) {
                        // 未读只留一个 6dp 红点，不再显示数字
                        Badge(
                            containerColor = McmColors.brand,
                            modifier = Modifier.semantics { contentDescription = "有未读" },
                        )
                    }
                },
            ) {
                Icon(
                    imageVector = tab.icon,
                    // 文字显示时由 label 提供名称（避免重复播报）；关闭文字时由图标提供可读名称
                    contentDescription = if (showLabel) null else label,
                    modifier = Modifier.size(McmSize.tabIcon),
                )
            }
        },
        modifier = Modifier.height(McmSize.tabbar),
        label = if (showLabel) ({ BottomTabLabel(label = label, selected = selected) }) else null,
        alwaysShowLabel = showLabel,
        colors = colors,
    )
}

@Composable
private fun BottomTabLabel(label: String, selected: Boolean) {
    Text(
        text = label,
        fontSize = McmFont.f10,
        lineHeight = 12.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
