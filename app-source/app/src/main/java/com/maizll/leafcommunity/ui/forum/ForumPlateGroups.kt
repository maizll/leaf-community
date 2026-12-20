package com.maizll.leafcommunity.ui.forum

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.api.forum.ForumPlate
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.common.StateView
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace

/**
 * 论坛「版块」栏目网格（对齐 H5 initForum 的 type === 'plate' 分支）：
 * 按版块分类分组 → 组标题 + 数量 → 3 列轻卡片（封面/图标 + 名称 + 帖子数）。
 * 空/错/加载态走公共 StateView（首屏加载为骨架占位），支持下拉刷新。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForumPlateGroups(
    state: PlateListUiState,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onPlateClick: (ForumPlate) -> Unit,
    modifier: Modifier = Modifier,
) {
    // 与 H5 一致：没有版块的分组不渲染
    val groups = remember(state.groups) { state.groups.filter { it.plates.isNotEmpty() } }

    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        if (state.loading && groups.isEmpty() && state.error == null) {
            PlateGridSkeleton()
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = McmSpace.s6),
            ) {
                if (groups.isEmpty()) {
                    item(key = "plates_empty_state") {
                        Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                            when {
                                state.error != null -> StateView(
                                    state = StateUi.Error(state.error),
                                    onRetry = onRetry,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                state.refreshing -> StateView(StateUi.Loading)
                                !state.enabled -> StateView(StateUi.Empty("站点未启用论坛版块"))
                                else -> StateView(StateUi.Empty("还没有版块"))
                            }
                        }
                    }
                } else {
                    groups.forEachIndexed { gi, group ->
                        item(key = "plate_group_${gi}_${group.id}") {
                            PlateGroupHeader(name = group.name, count = group.plates.size)
                        }
                        group.plates.chunked(3).forEachIndexed { ri, rowPlates ->
                            item(key = "plate_group_${gi}_row_$ri") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            start = McmSpace.gutter,
                                            end = McmSpace.gutter,
                                            bottom = McmSpace.s2,
                                        ),
                                    horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
                                ) {
                                    rowPlates.forEachIndexed { ci, plate ->
                                        ForumPlateCard(
                                            plate = plate,
                                            colorIndex = ci,
                                            onClick = { onPlateClick(plate) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    repeat(3 - rowPlates.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                    if (state.error != null) {
                        item(key = "plate_refresh_error") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(McmSpace.s4),
                                contentAlignment = Alignment.Center,
                            ) {
                                ForumRetryButton("加载失败，点击重试", onRetry)
                            }
                        }
                    }
                }
            }
        }
    }
}

/* ---------------- 骨架占位 ---------------- */

@Composable
private fun PlateGridSkeleton() {
    val alpha = forumSkeletonAlpha()
    val block = McmColors.bg3.copy(alpha = alpha)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = McmSpace.s6),
    ) {
        repeat(2) { groupIndex ->
            item(key = "plate_sk_header_$groupIndex") {
                Box(
                    modifier = Modifier
                        .padding(
                            start = McmSpace.gutter,
                            end = McmSpace.gutter,
                            top = if (groupIndex == 0) McmSpace.s4 else McmSpace.s6,
                            bottom = McmSpace.s3,
                        )
                        .width(88.dp)
                        .height(16.dp)
                        .clip(RoundedCornerShape(McmRadius.xs))
                        .background(block),
                )
            }
            items(2) { rowIndex ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = McmSpace.gutter,
                            end = McmSpace.gutter,
                            bottom = McmSpace.s2,
                        ),
                    horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
                ) {
                    repeat(3) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(McmRadius.md))
                                .background(McmColors.bg)
                                .border(1.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
                                .padding(horizontal = McmSpace.s2, vertical = McmSpace.s3),
                        ) {
                            Box(
                                Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(block),
                            )
                            Spacer(Modifier.height(McmSpace.s2))
                            Box(
                                Modifier
                                    .fillMaxWidth(0.8f)
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(McmRadius.xs))
                                    .background(block),
                            )
                            Spacer(Modifier.height(McmSpace.s1))
                            Box(
                                Modifier
                                    .width(30.dp)
                                    .height(9.dp)
                                    .clip(RoundedCornerShape(McmRadius.xs))
                                    .background(block),
                            )
                        }
                    }
                }
            }
        }
    }
}

/* ---------------- 分组标题 ---------------- */

@Composable
private fun PlateGroupHeader(name: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = McmSpace.gutter,
                end = McmSpace.gutter,
                top = McmSpace.s5,
                bottom = McmSpace.s3,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 品牌红小竖条：给分组标题一个明确的视觉锚点
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(14.dp)
                .clip(RoundedCornerShape(McmRadius.full))
                .background(McmColors.brand),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = name,
            fontSize = McmFont.f16,
            fontWeight = FontWeight.Bold,
            color = McmColors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = count.toString(),
            fontSize = McmFont.f11,
            fontWeight = FontWeight.Medium,
            color = McmColors.text4,
            modifier = Modifier
                .clip(RoundedCornerShape(McmRadius.full))
                .background(McmColors.bg2)
                .padding(horizontal = 7.dp, vertical = 1.dp),
        )
    }
}

/* ---------------- 版块卡片 ---------------- */

@Composable
private fun ForumPlateCard(
    plate: ForumPlate,
    colorIndex: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // H5 按序号轮换 5 组配色；这里用令牌里的强调色轮换
    val accent = when (colorIndex % 5) {
        0 -> McmColors.accentBlue
        1 -> McmColors.accentGreen
        2 -> McmColors.accentOrange
        3 -> McmColors.accentPurple
        else -> McmColors.brand
    }
    val shape = RoundedCornerShape(McmRadius.md)
    Column(
        modifier = modifier
            .clip(shape)
            .background(McmColors.bg)
            .border(1.dp, McmColors.line, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = McmSpace.s2, vertical = McmSpace.s3),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(McmColors.bg2),
            contentAlignment = Alignment.Center,
        ) {
            McmImage(
                model = plate.imageUrl,
                contentDescription = plate.name,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(12.dp),
                background = McmColors.bg2,
                errorPlaceholder = {
                    Icon(
                        imageVector = McmIcons.Forum,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp),
                    )
                },
            )
        }
        Spacer(Modifier.height(McmSpace.s2))
        Text(
            text = plate.name.ifBlank { "未命名版块" },
            fontSize = McmFont.f13,
            fontWeight = FontWeight.SemiBold,
            color = McmColors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(1.dp))
        Text(
            text = if (plate.count > 0) "${plate.count} 帖" else "暂无帖子",
            fontSize = McmFont.f11,
            color = McmColors.text4,
            maxLines = 1,
        )
    }
}
