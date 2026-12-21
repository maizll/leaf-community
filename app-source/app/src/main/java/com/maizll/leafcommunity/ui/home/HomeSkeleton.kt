package com.maizll.leafcommunity.ui.home

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSize
import com.maizll.leafcommunity.ui.theme.McmSpace

/**
 * 首页首屏骨架屏：两列错落灰块 + 轻微流光。
 * 颜色只取 McmColors.bg2 / bg3（用已有灰阶，不新增色值），加载完成后由真实卡片替换。
 */
private val SKELETON_RATIOS = listOf(
    0.72f, 0.88f, 0.66f, 0.80f, 0.94f,
    0.70f, 0.84f, 0.76f, 0.90f, 0.68f,
    0.86f, 0.74f,
)

@Composable
fun HomeSkeleton(
    modifier: Modifier = Modifier,
    columns: Int = 2,
    hPadding: Dp = McmSize.noteGutter,
    hGap: Dp = McmSize.noteGutter,
    vGap: Dp = McmSpace.s4,
    coverRadius: Dp = McmRadius.sm,
) {
    val transition = rememberInfiniteTransition(label = "homeSkeletonShimmer")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )
    val screenWidthPx = with(LocalDensity.current) {
        LocalConfiguration.current.screenWidthDp.dp.toPx()
    }
    // 三段同色收尾，循环重启时看不出接缝
    val brush = Brush.linearGradient(
        colors = listOf(McmColors.bg2, McmColors.bg3, McmColors.bg2),
        start = Offset(x = (phase * 1.6f - 0.6f) * screenWidthPx, y = 0f),
        end = Offset(x = (phase * 1.6f - 0.05f) * screenWidthPx, y = screenWidthPx * 0.5f),
    )

    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(columns.coerceIn(1, 2)),
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = "正在加载内容" },
        userScrollEnabled = false,
        contentPadding = PaddingValues(
            start = hPadding,
            end = hPadding,
            top = McmSpace.s2,
            bottom = McmSpace.s6,
        ),
        horizontalArrangement = Arrangement.spacedBy(hGap),
        verticalItemSpacing = vGap,
    ) {
        itemsIndexed(SKELETON_RATIOS) { _, ratio ->
            SkeletonNoteCard(ratio = ratio, brush = brush, coverRadius = coverRadius)
        }
    }
}

@Composable
private fun SkeletonNoteCard(ratio: Float, brush: Brush, coverRadius: Dp = McmRadius.sm) {
    val coverShape = RoundedCornerShape(coverRadius)
    val lineShape = RoundedCornerShape(McmRadius.xs)

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(ratio)
                .clip(coverShape)
                .background(brush),
        )

        Spacer(Modifier.height(McmSpace.s2))
        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .height(13.dp)
                .clip(lineShape)
                .background(brush),
        )
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth(0.58f)
                .height(13.dp)
                .clip(lineShape)
                .background(brush),
        )

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(McmSize.noteAvatar)
                    .clip(CircleShape)
                    .background(brush),
            )
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .width(58.dp)
                    .height(9.dp)
                    .clip(lineShape)
                    .background(brush),
            )
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .width(26.dp)
                    .height(9.dp)
                    .clip(lineShape)
                    .background(brush),
            )
        }
    }
}


/** 首页动态九宫格样式的骨架：单列小卡片（头像行 + 文字行 + 三图格），不再用大封面卡片占位。 */
@Composable
fun HomeMomentSkeleton(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "homeMomentSkeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 720),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "alpha",
    )
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s2),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s3),
    ) {
        repeat(4) { MomentSkeletonRow(alpha) }
    }
}

@Composable
private fun MomentSkeletonRow(alpha: Float) {
    val block = McmColors.bg3.copy(alpha = alpha)
    val shape = RoundedCornerShape(McmRadius.md)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(McmColors.bg)
            .padding(McmSpace.s3),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(block))
            Spacer(Modifier.width(McmSpace.s2))
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.width(96.dp).height(12.dp).clip(RoundedCornerShape(McmRadius.xs)).background(block))
                Box(Modifier.width(64.dp).height(9.dp).clip(RoundedCornerShape(McmRadius.xs)).background(block))
            }
        }
        Box(Modifier.fillMaxWidth(0.86f).height(13.dp).clip(RoundedCornerShape(McmRadius.xs)).background(block))
        Box(Modifier.fillMaxWidth(0.56f).height(13.dp).clip(RoundedCornerShape(McmRadius.xs)).background(block))
        Row(horizontalArrangement = Arrangement.spacedBy(McmSpace.s1)) {
            repeat(3) {
                Box(
                    Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(McmRadius.sm))
                        .background(block),
                )
            }
        }
    }
}
