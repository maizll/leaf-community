package com.maizll.leafcommunity.ui.message

import android.content.Context
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maizll.leafcommunity.data.api.message.ChatMessage
import com.maizll.leafcommunity.data.api.message.MsgDetail
import com.maizll.leafcommunity.data.api.message.MsgChat
import com.maizll.leafcommunity.data.api.message.MsgItem
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.theme.McmTheme
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 消息页接入共享交互组件后的行为测试（Robolectric，JVM 端）。
 *
 * 覆盖：
 * - 分类入口用共享 McmAnimatedTabs：选中语义、点选切分类、未读汇总行 + 全部标为已读；
 * - 列表四态交给共享 McmStateView：首屏骨架（McmSkeleton）→ 空态 → 错误（可重试）→ 内容；
 * - 消息行左滑（McmSwipeRow）：未读行触发 onMarkRead，已读行关闭手势不触发。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class MessageScreenInteractionTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        Settings.Global.putFloat(
            ApplicationProvider.getApplicationContext<Context>().contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
    }

    private fun msgItem(id: Long, title: String, read: Boolean): MsgItem = MsgItem(
        id = id,
        title = title,
        preview = "预览$id",
        time = "2分钟前",
        link = "",
        postId = 0L,
        read = read,
    )

    private fun msgState(
        selectedCat: String = "news",
        items: List<MsgItem> = emptyList(),
        chats: List<MsgChat> = emptyList(),
        unread: Map<String, Int> = emptyMap(),
        totalUnread: Int = 0,
        listLoading: Boolean = false,
        listError: String? = null,
    ): MessageUiState = MessageUiState(
        centerLoaded = true,
        centerLoading = false,
        centerError = null,
        isLogin = true,
        cats = emptyList(),
        chats = chats,
        unread = unread,
        totalUnread = totalUnread,
        selectedCat = selectedCat,
        items = items,
        listLoading = listLoading,
        refreshing = false,
        loadingMore = false,
        listError = listError,
        refreshError = null,
        hasMore = false,
        page = 1,
    )

    @Composable
    private fun Host(
        state: MessageUiState,
        onSelectCat: (String) -> Unit = {},
        onReadAll: () -> Unit = {},
        onRetryList: () -> Unit = {},
        onMarkRead: (MsgItem) -> Unit = {},
    ) {
        McmTheme {
            MessageContent(
                state = state,
                tabs = MESSAGE_TABS,
                reselectTick = 0,
                onSelectCat = onSelectCat,
                onReadAll = onReadAll,
                onRefresh = {},
                onRetryCenter = {},
                onRetryList = onRetryList,
                onLoadMore = {},
                onOpenItem = {},
                onOpenChat = {},
                onMarkRead = onMarkRead,
            )
        }
    }

    @Test
    fun messageCategoryCard_clickRows_andUnreadSummary() {
        val picked = mutableListOf<String>()
        composeRule.setContent {
            Host(
                state = msgState(
                    items = listOf(msgItem(1L, "未读消息A", read = false)),
                    unread = mapOf("news" to 2, "posts" to 1),
                    totalUnread = 2,
                ),
                onSelectCat = { picked += it },
            )
        }

        // 未读汇总条：共 2 条未读；点它直达第一个有未读的分类（news）
        composeRule.onNodeWithText(" 条未读").assertExists()
        // 分类白卡：5 行文字都在，点「文章评论」回调 onSelectCat("posts")
        composeRule.onNodeWithText("文章评论").assertExists()
        composeRule.onNodeWithText("点赞喜欢").assertExists()
        composeRule.onNodeWithText("私信消息").assertExists()
        composeRule.onNodeWithText("系统通知").assertExists()
        composeRule.onNodeWithText("文章评论").performClick()
        composeRule.waitForIdle()
        assertEquals("点「文章评论」应回调 onSelectCat(\"posts\")", listOf("posts"), picked)

        // 分类行说明文案（内置固定文案）
        composeRule.onNodeWithText("有人回复了你的文章").assertExists()
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun messageHub_firstScreen_showsItems_andCategoryClickSwitchesInline() {
        val picked = mutableListOf<String>()
        val unread = mapOf("news" to 1, "posts" to 1)
        var current by mutableStateOf(
            msgState(
                selectedCat = "news",
                items = listOf(msgItem(1L, "未读消息A", read = false)),
                unread = unread,
                totalUnread = 2,
            ),
        )
        composeRule.setContent {
            Host(
                state = current,
                onSelectCat = { key ->
                    picked += key
                    current = msgState(
                        selectedCat = key,
                        items = listOf(msgItem(10L, "文章评论消息", read = false)),
                        unread = unread,
                        totalUnread = 2,
                    )
                },
            )
        }

        // 首屏（默认 news）就能直接看到当前分类的消息条目，无需再点分类
        composeRule.onNodeWithText("未读消息A").assertExists()

        // 点分类白卡「文章评论」→ 原地回调 selectCat 并切换下方列表（不压栈）
        composeRule.onNodeWithText("文章评论").performClick()
        composeRule.waitForIdle()
        assertEquals("点分类应回调 onSelectCat(\"posts\")", listOf("posts"), picked)
        composeRule.onNodeWithText("文章评论消息").assertExists()
        composeRule.onNodeWithText("未读消息A").assertDoesNotExist()
    }

    @Test
    fun messageHub_privateCategory_showsChatsOnce_andNoRecentChatsCard() {
        val chats = listOf(
            MsgChat(
                id = 7L,
                name = "小鹿",
                avatar = "",
                lv = 1,
                online = false,
                preview = "你好",
                time = "刚刚",
                url = "",
            ),
        )
        composeRule.setContent {
            Host(
                state = msgState(
                    selectedCat = "private",
                    items = emptyList(),
                    chats = chats,
                ),
            )
        }
        composeRule.waitForIdle()

        assertEquals(
            "私信分类下会话只渲染一次（不再重复「最近会话」白卡）",
            1,
            composeRule.onAllNodesWithText("小鹿").fetchSemanticsNodes().size,
        )
        composeRule.onNodeWithText("最近会话").assertDoesNotExist()
    }

    @Test
    fun messageHub_emptyState_forLoggedInShowsNeutralText() {
        composeRule.setContent {
            Host(state = msgState(selectedCat = "news", items = emptyList()))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("暂无相关消息").assertExists()
    }

    @Test
    fun messageList_swipeUnreadRow_marksRead_andReadRowIgnoresSwipe() {
        val marked = mutableListOf<Long>()
        composeRule.setContent {
            MessageListBody(
                state = msgState(
                    items = listOf(
                        msgItem(1L, "未读消息A", read = false),
                        msgItem(2L, "已读消息B", read = true),
                    ),
                    unread = mapOf("news" to 1),
                    totalUnread = 1,
                ),
                reselectTick = 0,
                onlyUnread = false,
                onToggleOnlyUnread = {},
                onRetryList = {},
                onLoadMore = {},
                onOpenItem = {},
                onOpenChat = {},
                onMarkRead = { marked += it.id },
            )
        }

        composeRule.onNodeWithText("未读消息A").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        assertEquals("左滑未读行应触发 onMarkRead(id=1)", listOf(1L), marked)

        composeRule.onNodeWithText("已读消息B").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        assertEquals("已读行关闭了左滑手势，不应触发 onMarkRead", listOf(1L), marked)
    }

    @Test
    fun messageList_fourStates_loadingEmptyErrorContent() {
        composeRule.mainClock.autoAdvance = false
        var uiState by mutableStateOf(msgState(listLoading = true))
        var retries = 0
        composeRule.setContent {
            MessageListBody(
                state = uiState,
                reselectTick = 0,
                onlyUnread = false,
                onToggleOnlyUnread = {},
                onRetryList = { retries++ },
                onLoadMore = {},
                onOpenItem = {},
                onOpenChat = {},
                onMarkRead = {},
            )
        }
        composeRule.waitForIdle()
        settle()

        // loading：共享 McmSkeleton 骨架（带「正在加载内容」描述）
        composeRule.onNodeWithContentDescription("正在加载内容").assertExists()

        // empty
        composeRule.runOnUiThread { uiState = msgState() }
        composeRule.waitForIdle()
        settle()
        composeRule.onNodeWithText("暂无相关消息").assertExists()

        // error（可重试）
        composeRule.runOnUiThread { uiState = msgState(listError = "加载失败") }
        composeRule.waitForIdle()
        settle()
        composeRule.onNodeWithText("网络开小差了").assertExists()
        composeRule.onNodeWithText("重新加载").performClick()
        composeRule.waitForIdle()
        assertEquals("错误态点「重新加载」应回调 onRetryList", 1, retries)

        // content
        composeRule.runOnUiThread {
            uiState = msgState(items = listOf(msgItem(9L, "内容消息", read = false)))
        }
        composeRule.waitForIdle()
        settle()
        composeRule.onNodeWithText("内容消息").assertExists()
    }

    /** 手动时钟下推进足够帧数让 McmStateView 的 220ms 过渡走完。 */
    private fun settle(frames: Int = 24) {
        repeat(frames) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }
    }

    private fun msgDetail() = MsgDetail(
        id = 1L,
        type = "system",
        title = "系统通知",
        content = "正文",
        time = "刚刚",
        link = "",
        postId = 0L,
    )

    private fun chatMessage() = ChatMessage(
        id = 1L,
        me = false,
        peer = 2L,
        content = "你好",
        time = "刚刚",
        read = true,
    )

    @Test
    fun messageDetailAndChatStates_mapStates() {
        // ── 消息详情 ──
        val detail = msgDetail()
        assertEquals(
            McmState.Loading,
            messageDetailStateOf(loading = true, error = null, detail = null),
        )
        assertEquals(
            McmState.Error("网络异常"),
            messageDetailStateOf(loading = false, error = "网络异常", detail = null),
        )
        assertEquals(
            McmState.Error("消息加载失败"),
            messageDetailStateOf(loading = false, error = "   ", detail = null),
        )
        assertEquals(
            McmState.Empty,
            messageDetailStateOf(loading = false, error = null, detail = null),
        )
        val detailError = messageDetailStateOf(loading = false, error = "旧错误", detail = detail)
        assertEquals(McmState.Error("旧错误"), detailError)
        val detailContent = messageDetailStateOf(loading = false, error = null, detail = detail)
        assertTrue(detailContent is McmState.Content)
        assertEquals(detail, (detailContent as McmState.Content).data)

        // ── 私聊会话 ──
        val msg = chatMessage()
        assertEquals(
            McmState.Loading,
            messageChatStateOf(loading = true, error = null, items = emptyList()),
        )
        assertEquals(
            McmState.Error("网络异常"),
            messageChatStateOf(loading = false, error = "网络异常", items = emptyList()),
        )
        assertEquals(
            McmState.Error("聊天记录加载失败"),
            messageChatStateOf(loading = false, error = " ", items = emptyList()),
        )
        assertEquals(
            McmState.Empty,
            messageChatStateOf(loading = false, error = null, items = emptyList()),
        )
        val chatContent = messageChatStateOf(loading = false, error = "旧错误", items = listOf(msg))
        assertTrue(chatContent is McmState.Content)
        assertEquals(listOf(msg), (chatContent as McmState.Content).data)
    }
}
