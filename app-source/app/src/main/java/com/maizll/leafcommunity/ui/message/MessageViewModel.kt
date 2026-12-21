package com.maizll.leafcommunity.ui.message

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.maizll.leafcommunity.data.ApiClient
import com.maizll.leafcommunity.data.api.message.MessageApi
import com.maizll.leafcommunity.data.api.message.MsgCategory
import com.maizll.leafcommunity.data.api.message.MsgChat
import com.maizll.leafcommunity.data.api.message.MsgItem
import com.maizll.leafcommunity.data.api.message.MsgReadResult
import com.maizll.leafcommunity.data.api.message.msgErrorText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

/** 消息一级页状态：消息中心（cats/chats/isLogin）+ 当前分类列表。 */
data class MessageUiState(
    val centerLoaded: Boolean = false,
    val centerLoading: Boolean = false,
    val centerError: String? = null,
    val isLogin: Boolean = false,
    val cats: List<MsgCategory> = emptyList(),
    val chats: List<MsgChat> = emptyList(),
    val unread: Map<String, Int> = emptyMap(),
    /** 全部消息分类的未读总数，用于底栏消息角标；游客为 0。 */
    val totalUnread: Int = 0,
    val selectedCat: String = "news",
    // 当前分类列表
    val items: List<MsgItem> = emptyList(),
    val listLoading: Boolean = false,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val listError: String? = null,
    /** 下拉刷新失败但仍有旧内容时，用 toast 提示，不清空列表。 */
    val refreshError: String? = null,
    val hasMore: Boolean = false,
    val page: Int = 1,
)

/**
 * 底栏消息角标的未读总数来源（与消息页共享）。
 * 直接请求 mobile_community_get_msg，优先读取 data.unread；缺失时回退 cats[].count 之和。
 * 游客置 0；请求失败保持上一次的值。
 */
object MessageUnread {
    private val _count = MutableStateFlow(0)
    val count: StateFlow<Int> = _count.asStateFlow()

    suspend fun refresh() {
        try {
            val env = ApiClient.post(MessageApi.ACTION_CENTER)
            val data = env.data.firstOrNull() ?: return
            if (!data.jsonFlag("isLogin")) {
                _count.value = 0
                return
            }
            val total = data.optInt("unread", -1).takeIf { it >= 0 } ?: data.catsTotal()
            _count.value = total.coerceAtLeast(0)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 网络失败保持上一次角标值
        }
    }

    /** 消息中心已拿到 cats 时直接同步，避免登录/刷新后角标滞后。 */
    fun updateFromCats(isLogin: Boolean, cats: List<MsgCategory>) {
        _count.value = if (isLogin) cats.sumOf { it.count.coerceAtLeast(0) } else 0
    }

    /** 服务端返回最新未读总数时直接同步（标记已读后）。 */
    fun setCount(n: Int) {
        _count.value = n.coerceAtLeast(0)
    }

    fun clear() {
        _count.value = 0
    }

    private fun JSONObject.jsonFlag(key: String): Boolean {
        val v = opt(key) ?: return false
        return when (v) {
            is Boolean -> v
            is Number -> v.toInt() != 0
            is String -> v == "1" || v.equals("true", ignoreCase = true)
            else -> false
        }
    }

    private fun JSONObject.catsTotal(): Int {
        val arr = optJSONArray("cats") ?: return 0
        var total = 0
        for (i in 0 until arr.length()) {
            total += arr.optJSONObject(i)?.optInt("count", 0)?.coerceAtLeast(0) ?: 0
        }
        return total
    }
}

class MessageViewModel : ViewModel() {

    private val _state = MutableStateFlow(MessageUiState())
    val state: StateFlow<MessageUiState> = _state.asStateFlow()

    private var userId: Long = 0L
    private var centerJob: Job? = null
    private var listJob: Job? = null

    /**
     * 页面进入（或登录用户变化）时调用。
     * - 用户变化：清空并按需加载
     * - 同一用户再次回到本页（从详情/聊天返回）：静默刷新，同步会话与未读
     */
    fun onScreenShown(uid: Long) {
        if (uid != userId) {
            userId = uid
            cancelJobs()
            _state.value = MessageUiState()
            if (uid > 0L) load() else MessageUnread.clear()
            return
        }
        val s = _state.value
        if (uid > 0L && !s.centerLoading && !s.refreshing && !s.listLoading && s.centerError == null) {
            refresh()
        }
    }

    private fun cancelJobs() {
        centerJob?.cancel()
        listJob?.cancel()
        centerJob = null
        listJob = null
    }

    /** 首次加载：拉消息中心（isLogin/cats/chats），成功后加载当前分类列表与各分类未读。 */
    fun load() {
        if (centerJob?.isActive == true) return
        _state.value = _state.value.copy(
            centerLoading = true,
            centerError = null,
            listLoading = true,
            listError = null,
            refreshError = null,
        )
        centerJob = viewModelScope.launch {
            try {
                val center = MessageApi.getCenter()
                val (unreadMap, totalUnread) = if (center.isLogin) {
                    unreadFromCats(center.cats)
                } else {
                    emptyMap<String, Int>() to 0
                }
                MessageUnread.updateFromCats(center.isLogin, center.cats)
                _state.value = _state.value.copy(
                    centerLoaded = true,
                    centerLoading = false,
                    isLogin = center.isLogin,
                    cats = center.cats,
                    chats = center.chats,
                    unread = unreadMap,
                    totalUnread = totalUnread,
                )
                if (!center.isLogin) {
                    _state.value = _state.value.copy(items = emptyList(), listLoading = false)
                    return@launch
                }
                fetchList(page = 1, replace = true, pullRefresh = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    centerLoading = false,
                    listLoading = false,
                    centerError = msgErrorText(e),
                )
            }
        }
    }

    /** 下拉刷新：刷新消息中心 + 当前分类第一页。 */
    fun refresh() {
        val s = _state.value
        if (s.centerLoading || s.refreshing || s.listLoading) return
        _state.value = s.copy(refreshing = true, refreshError = null)
        centerJob?.cancel()
        centerJob = viewModelScope.launch {
            try {
                val center = MessageApi.getCenter()
                val (unreadMap, totalUnread) = if (center.isLogin) {
                    unreadFromCats(center.cats)
                } else {
                    emptyMap<String, Int>() to 0
                }
                MessageUnread.updateFromCats(center.isLogin, center.cats)
                _state.value = _state.value.copy(
                    centerLoaded = true,
                    isLogin = center.isLogin,
                    cats = center.cats,
                    chats = center.chats,
                    centerError = null,
                    unread = unreadMap,
                    totalUnread = totalUnread,
                )
                if (!center.isLogin) {
                    _state.value = _state.value.copy(refreshing = false, listLoading = false)
                    return@launch
                }
                fetchList(page = 1, replace = true, pullRefresh = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    refreshing = false,
                    listLoading = false,
                    refreshError = msgErrorText(e),
                )
            }
        }
    }

    /** 切换分类 tab：清空当前列表并请求第一页。 */
    fun selectCat(cat: String) {
        if (_state.value.selectedCat == cat) return
        listJob?.cancel()
        listJob = null
        _state.value = _state.value.copy(
            selectedCat = cat,
            items = emptyList(),
            listLoading = true,
            loadingMore = false,
            listError = null,
            refreshError = null,
            hasMore = false,
            page = 1,
        )
        fetchList(page = 1, replace = true, pullRefresh = false)
    }

    /** 加载更多；后端 v1 不分页（page>1 返回空、has_more=false），有 hasMore 时才会触发。 */
    fun loadMore() {
        val s = _state.value
        if (s.listLoading || s.refreshing || s.loadingMore || !s.hasMore) return
        fetchList(page = s.page + 1, replace = false, pullRefresh = false)
    }

    /** 列表整页错误重试。 */
    fun retryList() {
        val s = _state.value
        if (s.listLoading || s.refreshing || s.loadingMore) return
        if (s.items.isEmpty()) {
            fetchList(page = 1, replace = true, pullRefresh = false)
        } else {
            loadMore()
        }
    }

    /** 消息中心错误重试。 */
    fun retryCenter() {
        if (_state.value.centerLoading) return
        load()
    }

    fun consumeRefreshError() {
        if (_state.value.refreshError != null) {
            _state.value = _state.value.copy(refreshError = null)
        }
    }

    private fun fetchList(page: Int, replace: Boolean, pullRefresh: Boolean) {
        listJob?.cancel()
        val cat = _state.value.selectedCat
        val cur = _state.value
        if (replace) {
            val showLoading = !pullRefresh || cur.items.isEmpty()
            _state.value = cur.copy(
                listLoading = showLoading,
                loadingMore = false,
                listError = null,
                refreshError = if (pullRefresh) null else cur.refreshError,
            )
        } else {
            _state.value = cur.copy(loadingMore = true, listError = null)
        }
        listJob = viewModelScope.launch {
            try {
                val data = MessageApi.getList(cat, page)
                if (_state.value.selectedCat != cat) return@launch
                val s = _state.value
                val merged = if (replace) {
                    data.items
                } else {
                    (s.items + data.items).distinctBy { it.id }
                }
                _state.value = s.copy(
                    items = merged,
                    listLoading = false,
                    loadingMore = false,
                    refreshing = false,
                    listError = null,
                    hasMore = data.hasMore && data.items.isNotEmpty(),
                    page = page,
                    unread = if (data.isLogin) s.unread + (cat to data.unread) else s.unread,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_state.value.selectedCat != cat) return@launch
                val s = _state.value
                val msg = msgErrorText(e)
                val keepContent = pullRefresh && s.items.isNotEmpty()
                _state.value = s.copy(
                    listLoading = false,
                    loadingMore = false,
                    refreshing = false,
                    listError = if (keepContent) s.listError else msg,
                    refreshError = if (keepContent) msg else s.refreshError,
                )
            }
        }
    }

    /** 打开分类即已读：标记该分类未读为已读，并把最新未读数同步到页面和底栏。 */
    fun markCatRead(cat: String) {
        if (cat.isBlank() || !_state.value.isLogin) return
        viewModelScope.launch {
            try {
                applyReadResult(MessageApi.markRead(cat = cat))
                // 「全部标为已读」/分类已读后，当前列表里的行内未读圆点同步消失，避免与汇总行不一致。
                val cur = _state.value
                if (cat == "news" || cur.selectedCat == cat) {
                    _state.value = cur.copy(items = cur.items.map { it.copy(read = true) })
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    /** 查看详情成功后 → 该条标记已读（仅在用户真正看到详情后调用）。 */
    fun markItemRead(id: Long) {
        if (id <= 0 || !_state.value.isLogin) return
        val cur = _state.value
        _state.value = cur.copy(items = cur.items.map { if (it.id == id) it.copy(read = true) else it })
        viewModelScope.launch {
            try {
                applyReadResult(MessageApi.markRead(id = id))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    /** 打开与某人的私聊 → 把对方发给我的私信标为已读。 */
    fun markPeerRead(peer: Long) {
        if (peer <= 0 || !_state.value.isLogin) return
        viewModelScope.launch {
            try {
                applyReadResult(MessageApi.markRead(peer = peer))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    private fun applyReadResult(r: MsgReadResult) {
        val cur = _state.value
        val map = cur.unread.toMutableMap()
        for ((k, v) in r.cats) map[k] = v
        _state.value = cur.copy(unread = map, totalUnread = r.unread)
        MessageUnread.setCount(r.unread)
    }

    /**
     * 用消息中心已经返回的 cats[].count 一次性填充各分类未读（不再逐分类请求整页列表）。
     * news = 全部未读汇总（与后端 zibmsg_get_user_msg_count($uid,'') 语义一致）。
     */
    private fun unreadFromCats(cats: List<MsgCategory>): Pair<Map<String, Int>, Int> {
        val map = LinkedHashMap<String, Int>()
        var total = 0
        for (c in cats) {
            val n = c.count.coerceAtLeast(0)
            total += n
            val key = catKey(c)
            if (key != null) map[key] = n
        }
        map["news"] = total
        return map to total
    }

    /** 后端 cats[] 只有 name/count/url：优先按 url 末段还原分类 key，再按固定名称兜底。 */
    private fun catKey(cat: MsgCategory): String? {
        val url = cat.url.trim().trimEnd('/')
        MessageApi.CATS.firstOrNull { key ->
            url.endsWith("/$key") || url.contains("msg_center=$key")
        }?.let { return it }
        return when (cat.name.trim()) {
            "内容互动" -> "posts"
            "赞和关注" -> "like"
            "系统/订单" -> "system"
            "私信" -> "private"
            else -> null
        }
    }
}
