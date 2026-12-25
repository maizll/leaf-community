package com.maizll.leafcommunity.ui.topic

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.data.api.reader.TopicInfo
import com.maizll.leafcommunity.ui.common.McmState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 专题广场 / 专题文章列表接入共享交互组件后的状态映射测试（JVM，纯函数）。
 *
 * 覆盖：topicStateOf 与 topicPostsStateOf 的 loading / error / empty / content 分支顺序与旧 `when` 一致。
 */
@RunWith(AndroidJUnit4::class)
class TopicScreenInteractionTest {

    private fun mockTopic() = TopicInfo(
        id = 1L,
        name = "摄影",
        count = 3,
        desc = "专题",
    )

    private fun mockPost() = PostItem(
        id = 11L,
        type = "post",
        title = "文章",
        url = "",
        desc = "",
        thumb = "",
        cover = "",
        avatar = "",
        user = "作者",
        cat = "",
        time = "刚刚",
        views = 1,
        likes = 0,
        comments = 0,
        pay = 0,
        price = "",
        vip = 0,
        topic = "",
        plateName = "",
    )

    @Test
    fun topicStates_mapStates() {
        // ── 专题广场 ──
        assertEquals(
            McmState.Loading,
            topicStateOf(loading = true, topics = emptyList(), error = null),
        )
        assertEquals(
            McmState.Error("网络异常"),
            topicStateOf(loading = false, topics = emptyList(), error = "网络异常"),
        )
        assertEquals(
            McmState.Error("加载失败"),
            topicStateOf(loading = false, topics = emptyList(), error = "  "),
        )
        assertEquals(
            McmState.Empty,
            topicStateOf(loading = false, topics = emptyList(), error = null),
        )
        val topic = mockTopic()
        val topicContent = topicStateOf(loading = false, topics = listOf(topic), error = "旧错误")
        assertTrue(topicContent is McmState.Content)
        assertEquals(listOf(topic), (topicContent as McmState.Content).data)

        // ── 专题文章列表 ──
        val post = mockPost()
        assertEquals(
            McmState.Loading,
            topicPostsStateOf(loading = true, items = emptyList(), error = null),
        )
        assertEquals(
            McmState.Error("网络异常"),
            topicPostsStateOf(loading = false, items = emptyList(), error = "网络异常"),
        )
        assertEquals(
            McmState.Error("加载失败"),
            topicPostsStateOf(loading = false, items = emptyList(), error = "  "),
        )
        assertEquals(
            McmState.Empty,
            topicPostsStateOf(loading = false, items = emptyList(), error = null),
        )
        val postContent = topicPostsStateOf(loading = false, items = listOf(post), error = "旧错误")
        assertTrue(postContent is McmState.Content)
        assertEquals(listOf(post), (postContent as McmState.Content).data)
    }
}
