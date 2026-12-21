package com.maizll.leafcommunity.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmSize
import com.maizll.leafcommunity.ui.theme.McmText

/**
 * 底部 5 tab + 中间「+」发布按钮 —— 安静编辑感。
 *
 * 视觉规则：
 *  - 白底 + 顶部 1dp line；高度 McmSize.tabbar（56dp）+ 系统导航栏 inset（navigationBarsPadding）。
 *  - 图标 23dp 线性（1.8 描边）、标签 10sp；选中 text 色 / 600，未选 text4。
 *  - 中间「+」：McmSize.addBtn（44dp 圆），text 底 + bg 加号，上浮 10dp，轻投影 0 2 8 / 16%。
 *  - 频道数量、顺序与标签由调用方按后台配置传入。
 *
 * 参数签名与旧版兼容；新增可选 [badges]：tab → 未读数，0 不显示，>99 显示 "99+"。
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(McmSize.tabbar),
                verticalAlignment = Alignment.CenterVertically,
            ) {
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
                            modifier = Modifier.weight(1f),
                            badge = badges[tab] ?: 0,
                            onClick = { onSelect(tab) },
                        )
                    }
                }

                AddButton(
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .offset(y = (-10).dp),
                    onClick = onAddClick,
                )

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
                            modifier = Modifier.weight(1f),
                            badge = badges[tab] ?: 0,
                            onClick = { onSelect(tab) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val addShape = CircleShape
    Box(
        modifier = modifier
            .size(McmSize.addBtn)
            .shadow(
                elevation = 8.dp,
                shape = addShape,
                ambientColor = McmColors.shadowSoft,
                spotColor = McmColors.shadowSoft,
            )
            .clip(addShape)
            .background(McmColors.text)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = McmIcons.Plus,
            contentDescription = "发布",
            tint = McmColors.bg,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun BottomTabItem(
    tab: BottomTab,
    label: String = tab.label,
    showLabel: Boolean = true,
    selected: Boolean,
    modifier: Modifier = Modifier,
    badge: Int = 0,
    onClick: () -> Unit,
) {
    val color = if (selected) McmColors.text else McmColors.text4
    Column(
        modifier = modifier
            .fillMaxHeight()
            .selectable(
                selected = selected,
                role = Role.Tab,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(contentAlignment = Alignment.Center) {
            // 统一线性图标（1.8 描边），选中态只换色与字重
            Icon(
                imageVector = tab.icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(McmSize.tabIcon),
            )
            if (badge > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 5.dp, y = (-4).dp)
                        .clip(CircleShape)
                        .background(McmColors.brand)
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (badge > 99) "99+" else badge.toString(),
                        color = McmColors.onBrand,
                        fontSize = 9.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.Medium,
                        style = McmText.tnum,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (showLabel) label else "",
            fontSize = McmFont.f10,
            lineHeight = McmFont.f10 * 1.25f,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
