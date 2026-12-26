package com.maizll.leafcommunity.ui.forum

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.api.forum.ForumApi
import com.maizll.leafcommunity.data.api.forum.ForumPlate
import com.maizll.leafcommunity.ui.common.EmptyState
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.common.McmSkeleton
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.common.McmStateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException

/** 我关注的论坛版块（mobile_community_get_follow_plates）。 */
@Composable
fun FollowPlatesScreen(modifier: Modifier = Modifier) {
    val nav = LocalMcmNavigator.current
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var plates by remember { mutableStateOf<List<ForumPlate>>(emptyList()) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(reloadKey) {
        loading = true
        error = null
        try {
            plates = ForumApi.getFollowPlates()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.ifBlank { "加载失败" } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    // 四态交给共享 McmStateView：loading→骨架 / error 可重试 / empty / content 时版块列表
    val followState = followPlatesStateOf(
        loading = loading,
        itemsEmpty = plates.isEmpty(),
        error = error,
    )
    McmStateView(
        state = followState,
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg2),
        onRetry = { reloadKey++ },
        loading = { FollowPlatesSkeleton() },
        empty = { EmptyState("还没有关注版块") },
        content = {
            // 模板 A：LazyColumn 自身即白卡（圆角 12 + 1dp line2 描边），行高 ≥56、行间 1px line 左缩进 72
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(McmSpace.gutter),
            ) {
                val shape = RoundedCornerShape(McmRadius.md)
                LazyColumn(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .clip(shape)
                        .background(McmColors.bg)
                        .border(0.5.dp, McmColors.line, shape),
                    contentPadding = PaddingValues(bottom = McmSpace.s1),
                ) {
                    itemsIndexed(plates, key = { _, plate -> plate.id }) { index, plate ->
                        if (index > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 72.dp)
                                    .height(1.dp)
                                    .background(McmColors.line),
                            )
                        }
                        McmPressable(
                            onClick = { nav.push("版块") { ForumBoardScreen(plate = plate) } },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RectangleShape,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 60.dp)
                                    .padding(horizontal = McmSpace.s4, vertical = McmSpace.s2),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(McmRadius.sm))
                                        .background(McmColors.bg2),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    McmImage(
                                        model = plate.imageUrl,
                                        contentDescription = plate.name,
                                        modifier = Modifier.fillMaxSize(),
                                        shape = RoundedCornerShape(McmRadius.sm),
                                        background = McmColors.bg2,
                                        errorPlaceholder = {
                                            Icon(
                                                imageVector = McmIcons.Forum,
                                                contentDescription = null,
                                                tint = McmColors.text2,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        },
                                    )
                                }
                                Spacer(Modifier.width(McmSpace.s3))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = plate.name.ifBlank { "版块" },
                                        fontSize = McmFont.noteTitle,
                                        lineHeight = McmFont.noteTitleLine,
                                        fontWeight = FontWeight.SemiBold,
                                        color = McmColors.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (plate.desc.isNotBlank()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = plate.desc,
                                            fontSize = McmFont.caption,
                                            color = McmColors.text3,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (plate.count > 0) {
                                    Spacer(Modifier.width(McmSpace.s2))
                                    Text(
                                        text = "${plate.count} 帖",
                                        fontSize = McmFont.caption,
                                        color = McmColors.text3,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
    )
}

/**
 * 关注版块列表四态映射（供 [FollowPlatesScreen] 与单测共用），顺序与旧 `when` 分支一致：
 * 加载中且无版块 → Loading；无版块且出错 → Error；无版块 → Empty；其余 → Content。
 */
internal fun followPlatesStateOf(
    loading: Boolean,
    itemsEmpty: Boolean,
    error: String?,
): McmState<Unit> = when {
    loading && itemsEmpty -> McmState.Loading
    itemsEmpty && error != null -> McmState.Error(error)
    itemsEmpty -> McmState.Empty
    else -> McmState.Content(Unit)
}

/** 关注版块首屏骨架：整张白卡（圆角 12 + line2 描边）+ 3 行版块占位，使用共享 [McmSkeleton]。 */
@Composable
private fun FollowPlatesSkeleton() {
    val shape = RoundedCornerShape(McmRadius.md)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(McmSpace.gutter),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s3),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(McmColors.bg)
                .border(0.5.dp, McmColors.line, shape)
                .padding(horizontal = McmSpace.s4),
            verticalArrangement = Arrangement.spacedBy(McmSpace.s3),
        ) {
            repeat(3) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = McmSpace.s3),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    McmSkeleton(Modifier.size(44.dp), shape = RoundedCornerShape(McmRadius.sm))
                    Spacer(Modifier.width(McmSpace.s3))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(McmSpace.s1),
                    ) {
                        McmSkeleton(
                            Modifier.width(120.dp).height(15.dp),
                            shape = RoundedCornerShape(McmRadius.xs),
                        )
                        McmSkeleton(
                            Modifier.fillMaxWidth(0.8f).height(12.dp),
                            shape = RoundedCornerShape(McmRadius.xs),
                        )
                    }
                }
            }
        }
    }
}
