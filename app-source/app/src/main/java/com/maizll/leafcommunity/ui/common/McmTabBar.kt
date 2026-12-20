package com.maizll.leafcommunity.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace

/** 顶部二级 tab 条目：key 供业务使用，label 展示。 */
data class McmTabItem(
    val key: String,
    val label: String,
)

/**
 * 顶部二级横滑 tab（论坛栏目、发现/商城分类等复用）。
 * 视觉对齐 H5 .mcm-tabnav：未选 15sp text3；选中 18sp 加粗 text + 品牌色下划线。
 */
@Composable
fun McmTabBar(
    tabs: List<McmTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = McmSpace.gutter),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEachIndexed { index, tab ->
            val active = index == selectedIndex
            Column(
                modifier = Modifier
                    .clickable { onSelect(index) }
                    .padding(top = McmSpace.s4, bottom = McmSpace.s2, end = McmSpace.s6),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = tab.label,
                    fontSize = if (active) McmFont.f18 else McmFont.f15,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    color = if (active) McmColors.text else McmColors.text3,
                    maxLines = 1,
                )
                Box(
                    modifier = Modifier
                        .padding(top = McmSpace.s2)
                        .width(24.dp)
                        .height(2.dp)
                        .background(
                            color = if (active) McmColors.brand else Color.Transparent,
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(McmRadius.sm),
                        ),
                )
            }
        }
    }
}
