package com.maizll.leafcommunity.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.api.resource.ResourceApi
import com.maizll.leafcommunity.data.api.resource.ResourceHistoryItem
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.EmptyState
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.common.McmSkeleton
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.common.McmStateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.reader.ReaderScreen
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException

/** 我的下载（自有特色·资源模板）：读取最近下载过的资源，点击回到帖子详情重新下载。 */
@Composable
fun DownloadsScreen(modifier: Modifier = Modifier) {
    val nav = LocalMcmNavigator.current
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var items by remember { mutableStateOf<List<ResourceHistoryItem>?>(null) }
    var reloadTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(reloadTick) {
        loading = true
        error = null
        try {
            items = ResourceApi.downloads()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.takeIf { it.isNotBlank() } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg2),
    ) {
        // 四态交给共享 McmStateView：loading→骨架 / error 可重试 / empty / content 时下载记录列表
        McmStateView(
            state = downloadsStateOf(loading = loading, items = items, error = error),
            modifier = Modifier.fillMaxSize(),
            onRetry = { reloadTick++ },
            loading = { DownloadsSkeleton() },
            empty = { EmptyState("还没有下载记录") },
        ) { list ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(McmSpace.gutter),
                verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
            ) {
                items(list, key = { it.id }) { item ->
                    McmPressable(
                        onClick = { nav.push("帖子详情") { ReaderScreen.Open(postId = item.id) } },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(McmRadius.md),
                        scaleOnPress = true,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(McmRadius.md))
                                .background(McmColors.bg)
                                .border(0.5.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
                                .padding(McmSpace.s4),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                        McmImage(
                            model = item.cover,
                            contentDescription = item.title,
                            modifier = Modifier.width(64.dp).height(64.dp).clip(RoundedCornerShape(McmRadius.sm)),
                            background = McmColors.bg3,
                        )
                        Spacer(Modifier.width(McmSpace.s3))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = item.title.ifBlank { "资源" },
                                fontSize = McmFont.noteTitle,
                                lineHeight = McmFont.noteTitleLine,
                                fontWeight = FontWeight.SemiBold,
                                color = McmColors.text,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (item.version.isNotBlank() || item.platform.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = listOf(item.version, item.platform).filter { it.isNotBlank() }.joinToString(" · "),
                                    fontSize = McmFont.caption,
                                    color = McmColors.text3,
                                    maxLines = 1,
                                )
                            }
                            if (item.time.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = item.time,
                                    fontSize = McmFont.caption,
                                    color = McmColors.text3,
                                    maxLines = 1,
                                )
                            }
                        }
                            Text(
                                text = "查看",
                                fontSize = McmFont.caption,
                                fontWeight = FontWeight.SemiBold,
                                color = McmColors.brandText,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 下载记录四态映射（供 [DownloadsScreen] 与单测共用），顺序与旧 `when` 分支一致：
 * 加载中且无数据 → Loading；无数据且有错误 → Error；空列表 → Empty；否则 → Content(list)。
 */
internal fun downloadsStateOf(
    loading: Boolean,
    items: List<ResourceHistoryItem>?,
    error: String?,
): McmState<List<ResourceHistoryItem>> = when {
    loading && items == null -> McmState.Loading
    items == null && error != null -> McmState.Error(error ?: "加载失败")
    items.isNullOrEmpty() -> McmState.Empty
    else -> McmState.Content(items)
}

/** 下载记录首屏骨架：4 行下载记录占位，使用共享 [McmSkeleton]。 */
@Composable
private fun DownloadsSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(McmSpace.gutter),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
    ) {
        repeat(4) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(McmRadius.md))
                    .background(McmColors.bg)
                    .padding(McmSpace.s3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                McmSkeleton(
                    Modifier.width(64.dp).height(64.dp),
                    shape = RoundedCornerShape(McmRadius.sm),
                )
                Spacer(Modifier.width(McmSpace.s3))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    McmSkeleton(
                        Modifier.fillMaxWidth(0.8f).height(14.dp),
                        shape = RoundedCornerShape(McmRadius.xs),
                    )
                    McmSkeleton(
                        Modifier.width(120.dp).height(11.dp),
                        shape = RoundedCornerShape(McmRadius.xs),
                    )
                    McmSkeleton(
                        Modifier.width(72.dp).height(10.dp),
                        shape = RoundedCornerShape(McmRadius.xs),
                    )
                }
            }
        }
    }
}
