package com.maizll.leafcommunity.ui.topic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import com.maizll.leafcommunity.ui.theme.McmText
import com.maizll.leafcommunity.ui.theme.McmProfile
import com.maizll.leafcommunity.ui.common.McmIcons
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.data.api.reader.ReaderApi
import com.maizll.leafcommunity.data.api.reader.TopicInfo
import com.maizll.leafcommunity.ui.common.EmptyState
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.common.McmSkeleton
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.common.McmStateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.search.SearchScreen
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException

/** 专题广场：读取主题 topics 分类法，点击进入搜索查看该专题内容。 */
@Composable
fun TopicScreen(modifier: Modifier = Modifier) {
    val nav = LocalMcmNavigator.current
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var topics by remember { mutableStateOf<List<TopicInfo>>(emptyList()) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(reload) {
        loading = true
        error = null
        try {
            topics = ReaderApi.getTopics()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.ifBlank { "加载失败" } ?: "加载失败"
        } finally {
            loading = false
        }
    }
    // 四态交给共享 McmStateView：loading→骨架 / error 可重试 / empty / content 时专题列表
    McmStateView(
        state = topicStateOf(loading = loading, topics = topics, error = error),
        modifier = modifier.fillMaxSize(),
        onRetry = { reload++ },
        loading = { TopicSkeleton() },
        empty = { EmptyState("站点还没有专题") },
    ) { list ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().background(McmColors.bg2),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(McmSpace.gutter),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(list, key = { it.id }) { t ->
                McmPressable(
                    onClick = { nav.push(t.name.ifBlank { "专题" }) { TopicPostsScreen(t.id, t.name) } },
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
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = t.name,
                                fontSize = McmFont.noteTitle,
                                lineHeight = McmFont.noteTitleLine,
                                fontWeight = FontWeight.SemiBold,
                                color = McmColors.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (t.desc.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = t.desc,
                                    fontSize = McmFont.caption,
                                    color = McmColors.text3,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(Modifier.width(McmSpace.s2))
                        Text(
                            text = "${t.count} 篇",
                            fontSize = McmFont.caption,
                            color = McmColors.text3,
                            style = McmText.tnum,
                        )
                        Icon(
                            imageVector = McmIcons.ChevronRight,
                            contentDescription = null,
                            tint = McmColors.text2,
                            modifier = Modifier.size(McmProfile.arrow),
                        )
                    }
                }
            }
        }
    }
}


@Composable
private fun TopicPostsScreen(topicId: Long, topicName: String) {
    val nav = LocalMcmNavigator.current
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var items by remember { mutableStateOf<List<com.maizll.leafcommunity.data.PostItem>>(emptyList()) }
    var hasMore by remember { mutableStateOf(false) }
    var page by remember { mutableIntStateOf(0) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(topicId, page, reload) {
        if (page == 0) loading = true
        error = null
        try {
            val res = ReaderApi.getTopicPosts(topicId, page + 1)
            items = if (page == 0) res.items else (items + res.items).distinctBy { it.id }
            hasMore = res.hasMore
            page += 1
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.ifBlank { "加载失败" } ?: "加载失败"
        } finally {
            loading = false
        }
    }
    Column(Modifier.fillMaxSize().background(McmColors.bg2)) {
        McmStateView(
            state = topicPostsStateOf(loading = loading, items = items, error = error),
            modifier = Modifier.fillMaxSize(),
            onRetry = { page = 0; reload++ },
            loading = { TopicPostsSkeleton() },
            empty = { EmptyState("这个专题还没有内容") },
        ) { list ->
            LazyColumn(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(McmSpace.gutter),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(list, key = { it.id }) { post ->
                    McmPressable(
                        onClick = { nav.push(post.title.ifBlank { "内容" }) { com.maizll.leafcommunity.ui.reader.ReaderScreen.Open(postId = post.id) } },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(McmRadius.md),
                        scaleOnPress = true,
                        onClickLabel = "查看帖子",
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(McmRadius.md))
                                .background(McmColors.bg)
                                .border(0.5.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
                                .padding(McmSpace.s4),
                        ) {
                            Text(
                                text = post.title.ifBlank { "（无标题）" },
                                fontSize = McmFont.noteTitle,
                                lineHeight = McmFont.noteTitleLine,
                                fontWeight = FontWeight.SemiBold,
                                color = McmColors.text,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (post.desc.isNotBlank()) {
                                Spacer(Modifier.height(McmSpace.s1))
                                Text(
                                    text = post.desc,
                                    fontSize = McmFont.body,
                                    lineHeight = McmFont.bodyLine22,
                                    color = McmColors.text2,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.height(McmSpace.s2))
                            Text(
                                text = listOf(post.user, post.time, "${post.views} 浏览")
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · "),
                                fontSize = McmFont.caption,
                                color = McmColors.text3,
                            )
                        }
                    }
                }
                if (hasMore) {
                    item(key = "topic_footer") {
                        Box(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            McmPressable(
                                onClick = { page += 1; reload++ },
                                shape = RoundedCornerShape(McmRadius.full),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "加载更多",
                                    fontSize = McmFont.caption,
                                    fontWeight = FontWeight.SemiBold,
                                    color = McmColors.brandText,
                                    modifier = Modifier.padding(horizontal = McmSpace.s4, vertical = McmSpace.s2),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 专题广场四态映射（供 [TopicScreen] 与单测共用），顺序与旧 `when` 分支一致：
 * 加载中且无专题 → Loading；有错误且无专题 → Error(error ?: "加载失败")；空列表 → Empty；否则 → Content(list)。
 */
internal fun topicStateOf(
    loading: Boolean,
    topics: List<TopicInfo>,
    error: String?,
): McmState<List<TopicInfo>> = when {
    loading && topics.isEmpty() -> McmState.Loading
    error != null && topics.isEmpty() -> McmState.Error(error.ifBlank { "加载失败" })
    topics.isEmpty() -> McmState.Empty
    else -> McmState.Content(topics)
}

/**
 * 专题文章列表四态映射（供 [TopicPostsScreen] 与单测共用），顺序与旧 `when` 分支一致：
 * 加载中且无文章 → Loading；有错误且无文章 → Error(error ?: "加载失败")；空列表 → Empty；否则 → Content(list)。
 */
internal fun topicPostsStateOf(
    loading: Boolean,
    items: List<PostItem>,
    error: String?,
): McmState<List<PostItem>> = when {
    loading && items.isEmpty() -> McmState.Loading
    error != null && items.isEmpty() -> McmState.Error(error.ifBlank { "加载失败" })
    items.isEmpty() -> McmState.Empty
    else -> McmState.Content(items)
}

/** 专题广场首屏骨架：5 张专题卡占位，使用共享 [McmSkeleton]。 */
@Composable
private fun TopicSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg2)
            .padding(McmSpace.gutter),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(5) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(McmColors.bg)
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                McmSkeleton(
                    Modifier.width(120.dp).height(15.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
                McmSkeleton(
                    Modifier.fillMaxWidth(0.7f).height(12.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
            }
        }
    }
}

/** 专题文章首屏骨架：3 张文章卡占位，使用共享 [McmSkeleton]。 */
@Composable
private fun TopicPostsSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(McmSpace.gutter),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(3) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(McmColors.bg)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                McmSkeleton(
                    Modifier.fillMaxWidth(0.8f).height(15.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
                McmSkeleton(
                    Modifier.fillMaxWidth(0.6f).height(12.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
                McmSkeleton(
                    Modifier.width(140.dp).height(11.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
            }
        }
    }
}
