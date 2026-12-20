package com.maizll.leafcommunity.ui.topic

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import com.maizll.leafcommunity.data.api.reader.ReaderApi
import com.maizll.leafcommunity.data.api.reader.TopicInfo
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.common.StateView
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
    when {
        loading && topics.isEmpty() -> StateView(StateUi.Loading)
        error != null && topics.isEmpty() -> StateView(StateUi.Error(error.orEmpty()), onRetry = { reload++ })
        topics.isEmpty() -> StateView(StateUi.Empty("站点还没有专题"))
        else -> LazyColumn(
            modifier = modifier.fillMaxSize().background(McmColors.bg2),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(McmSpace.gutter),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(topics, key = { it.id }) { t ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(McmColors.bg)
                        .clickable { nav.push("专题") { TopicPostsScreen(t.id, t.name) } }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(t.name, fontSize = McmFont.f15, fontWeight = FontWeight.SemiBold, color = McmColors.text)
                        if (t.desc.isNotBlank()) {
                            Spacer(Modifier.height(3.dp))
                            Text(t.desc, fontSize = McmFont.f12, color = McmColors.text3, maxLines = 2)
                        }
                    }
                    Text("${t.count} 篇", fontSize = McmFont.f12, color = McmColors.text4)
                    Spacer(Modifier.height(0.dp))
                    Text(" ›", fontSize = 18.sp, color = McmColors.text4)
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
        Row(
            modifier = Modifier.fillMaxWidth().background(McmColors.bg).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("‹", fontSize = 24.sp, color = McmColors.text, modifier = Modifier.clickable { nav.back() }.padding(end = 8.dp))
            Text(topicName, fontSize = McmFont.f16, fontWeight = FontWeight.SemiBold, color = McmColors.text, modifier = Modifier.weight(1f))
            Text("共 ${items.size} 篇", fontSize = McmFont.f11, color = McmColors.text4)
        }
        when {
            loading && items.isEmpty() -> StateView(StateUi.Loading)
            error != null && items.isEmpty() -> StateView(StateUi.Error(error.orEmpty()), onRetry = { page = 0; reload++ })
            items.isEmpty() -> StateView(StateUi.Empty("这个专题还没有内容"))
            else -> LazyColumn(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(McmSpace.gutter),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(items, key = { it.id }) { post ->
                    Column(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(McmColors.bg)
                            .clickable { nav.push(post.title.ifBlank { "内容" }) { com.maizll.leafcommunity.ui.reader.ReaderScreen.Open(postId = post.id) } }
                            .padding(14.dp),
                    ) {
                        Text(post.title.ifBlank { "（无标题）" }, fontSize = McmFont.f15, fontWeight = FontWeight.SemiBold, color = McmColors.text, maxLines = 2)
                        if (post.desc.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(post.desc, fontSize = McmFont.f12, color = McmColors.text3, maxLines = 2)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("${post.user} · ${post.time} · ${post.views} 浏览", fontSize = McmFont.f11, color = McmColors.text4)
                    }
                }
                if (hasMore) {
                    item {
                        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.Center) {
                            Text("加载更多", fontSize = McmFont.f13, color = McmColors.brand, modifier = Modifier.clickable { page += 1; reload++ })
                        }
                    }
                }
            }
        }
    }
}
