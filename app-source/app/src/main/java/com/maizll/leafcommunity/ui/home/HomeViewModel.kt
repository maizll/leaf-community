package com.maizll.leafcommunity.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.maizll.leafcommunity.data.ApiException
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.CommunityApi
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.data.api.reader.ReaderApi
import com.maizll.leafcommunity.data.session.Session
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * 首页顶部频道。tax 直接透传给 mobile_community_get_list：
 *  - ""       → 全部（推荐）
 *  - "follow" → 关注流（后端按已关注作者过滤，未登录返回空）
 *  - 分类 ID   → 文章分类
 */
data class HomeChannel(
    val key: String,
    val label: String,
    val tax: String,
    /** get_list 的 type：all / post / pay / shop / forum / video。 */
    val type: String = "post",
    /** get_list 的 sort：空=默认，views=最热，date=最新。 */
    val sort: String = "",
)

/**
 * 列表里某条笔记的「已赞 / 点赞数」覆盖值。
 * 列表接口不返回「我是否已赞」，所以只以点赞写接口返回的 liked/count 为准，不猜测初始态。
 */
data class NoteLikeUi(
    val liked: Boolean,
    val count: Int,
)

data class HomeUiState(
    val items: List<PostItem> = emptyList(),
    val loading: Boolean = false,        // 首屏加载
    val refreshing: Boolean = false,     // 下拉刷新
    val loadingMore: Boolean = false,    // 加载更多
    val error: String? = null,           // 当前错误（首屏失败时展示整页错误态）
    val hasMore: Boolean = false,
    val page: Int = 0,
    val total: Int = 0,
    val channels: List<HomeChannel> = DEFAULT_CHANNELS,
    val channel: Int = 0,                // 当前频道下标
) {
    val currentChannel: HomeChannel get() = channels.getOrElse(channel) { DEFAULT_CHANNELS[0] }
}

/** 首屏固定两个频道，分类由 get_cats 补在后面（和 H5 首页「关注 + 真实分类」一致）。 */
val DEFAULT_CHANNELS: List<HomeChannel> = listOf(
    HomeChannel("all", "推荐", ""),
    HomeChannel("follow", "关注", "follow"),
    HomeChannel("hot", "热榜", "", sort = "views"),
)

class HomeViewModel : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private var inFlight: Job? = null
    /** get_cats 拉到的真实分类频道；未配置 homeTabs 时拼在「推荐/关注」之后。 */
    private var catChannels: List<HomeChannel> = emptyList()

    /** 卡片点赞状态覆盖（postId → liked/count）；切频道、加载更多都不丢。 */
    private val _noteLikes = MutableStateFlow<Map<Long, NoteLikeUi>>(emptyMap())
    val noteLikes: StateFlow<Map<Long, NoteLikeUi>> = _noteLikes.asStateFlow()

    /** 点赞相关的轻提示（未登录 / 接口失败），由 HomeScreen 订阅后 toast。 */
    private val _likeEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val likeEvents: SharedFlow<String> = _likeEvents.asSharedFlow()

    /** 正在请求中的帖子 id；只允许同一帖子同时有一笔点赞写请求。 */
    private val likeInFlight = mutableSetOf<Long>()

    init {
        observeConfig()
        observeLogin()
        loadChannels()
        loadFirstPage()
    }

    /**
     * 监听登录态（user 变化）：登录 / 退出后若当前停在「关注」频道，清空并重拉第一页。
     * 关注流依赖登录 cookie，登录成功后必须重拉才能看到关注作者的内容，否则会停在旧的空态。
     * 其它频道不重拉，切到关注频道时 selectChannel 会按新的登录态请求。
     */
    private fun observeLogin() {
        viewModelScope.launch {
            Session.state
                .map { it.user?.id ?: 0L }
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    if (_state.value.currentChannel.key == "follow") reloadFirstPage()
                }
        }
    }

    /**
     * 订阅插件配置：
     *  - homeTabs / homeTabsOn 变化 → 重建频道列表（配置的频道替换硬编码列表），当前频道失效时重拉第一页；
     *  - per_page 变化 → 从第 1 页按新页大小重拉。
     * 配置在 MainActivity 里异步加载，首次默认值与初始 state 相同不会触发多余请求。
     */
    private fun observeConfig() {
        viewModelScope.launch {
            AppConfig.state.collect { rebuildChannels() }
        }
        viewModelScope.launch {
            AppConfig.state
                .map { it.perPage }
                .distinctUntilChanged()
                .drop(1)
                .collect { reloadFirstPage() }
        }
    }

    /** 配置里的 homeTabs：[{id:'all'|'post'|'pay'|'shop'|'forum', name}]，按 id 映射成列表 type。 */
    private fun channelsFromConfig(tabs: List<JSONObject>): List<HomeChannel> {
        val out = ArrayList<HomeChannel>()
        val allowed = setOf("all", "post", "pay", "shop", "forum", "follow")
        tabs.forEachIndexed { index, o ->
            val name = o.optString("name").trim()
            if (name.isBlank()) return@forEachIndexed
            val id = o.optString("id").trim()
            // 新协议：插件 DIY 频道直接下发 type/tax（分类频道 type=post + tax=分类ID；关注 type=post + tax=follow）
            val rawType = o.optString("type").trim()
            var tax = o.optString("tax").trim().let { if (it == "0") "" else it }
            val type: String
            when {
                rawType == "follow" -> { type = "post"; tax = "follow" }
                rawType in allowed -> type = rawType
                // 旧插件只给 id/name：按 id 推导（兼容）
                id == "follow" -> { type = "post"; tax = "follow" }
                id in allowed -> type = id
                else -> type = "post"
            }
            val key = id.ifBlank { rawType.ifBlank { "${type}_$index" } }
            out.add(HomeChannel(key = key, label = name, tax = tax, type = type))
        }
        return out
    }

    /** 按当前配置重建频道列表；选中项保持，失效则回到第一个频道并重拉。 */
    private fun rebuildChannels() {
        val cfg = AppConfig.state.value
        // 首页主结构对齐小红书：固定 推荐 / 关注 / 热榜 三个主 Tab；站点分类放到次级分类条
        val next = when {
            !cfg.homeTabsOn -> listOf(DEFAULT_CHANNELS[0])       // 关闭频道条：只保留推荐内容
            else -> DEFAULT_CHANNELS + catChannels
        }
        val cur = _state.value
        if (cur.channels == next) return
        val old = cur.currentChannel
        val idx = next.indexOfFirst { it.key == old.key }.takeIf { it >= 0 } ?: 0
        val changed = cur.channel != idx || old.tax != next[idx].tax || old.type != next[idx].type || old.sort != next[idx].sort
        _state.update { it.copy(channels = next, channel = idx) }
        if (changed && (cur.items.isNotEmpty() || cur.loading || cur.refreshing || cur.loadingMore)) {
            reloadFirstPage()
        }
    }

    /** 清空列表并按当前频道从第 1 页重拉（配置变化后使用）。 */
    private fun reloadFirstPage() {
        val s = _state.value
        inFlight?.cancel()
        _state.value = s.copy(
            items = emptyList(),
            loading = true,
            refreshing = false,
            loadingMore = false,
            error = null,
            hasMore = false,
            page = 0,
            total = 0,
        )
        launchFetch(page = 1, replace = true)
    }

    /** 分类频道：读接口失败就只留「推荐 / 关注」，不阻塞首页。 */
    private fun loadChannels() {
        viewModelScope.launch {
            val cats = runCatching { ReaderApi.getCats() }.getOrNull() ?: return@launch
            if (cats.isEmpty()) return@launch
            catChannels = cats.entries.map { HomeChannel("cat_${it.key}", it.value, it.key.toString()) }
            rebuildChannels()
        }
    }

    /** 切换频道：清空列表、取消在途请求，从第 1 页重新拉。 */
    fun selectChannel(index: Int) {
        val s = _state.value
        if (index !in s.channels.indices || index == s.channel) return
        inFlight?.cancel()
        _state.value = s.copy(
            channel = index,
            items = emptyList(),
            loading = true,
            refreshing = false,
            loadingMore = false,
            error = null,
            hasMore = false,
            page = 0,
            total = 0,
        )
        launchFetch(page = 1, replace = true)
    }

    fun loadFirstPage() {
        if (_state.value.loading || _state.value.refreshing) return
        _state.value = _state.value.copy(loading = _state.value.items.isEmpty(), refreshing = _state.value.items.isNotEmpty(), error = null)
        launchFetch(page = 1, replace = true)
    }

    fun refresh() {
        if (_state.value.refreshing || _state.value.loading) return
        _state.value = _state.value.copy(refreshing = true, error = null)
        launchFetch(page = 1, replace = true)
    }

    fun loadMore() {
        val s = _state.value
        if (s.loading || s.refreshing || s.loadingMore || !s.hasMore) return
        _state.value = s.copy(loadingMore = true, error = null)
        launchFetch(page = s.page + 1, replace = false)
    }

    /**
     * 卡片双击 / 心形按钮的点赞切换（写接口本身是切换式：已赞再点即取消）。
     *
     * @return true 表示已受理并发出请求；false 表示未受理（未登录或同一帖子请求在途），
     *         调用方据此决定是否播放中心大心形动画。
     * 未登录会先发一条 [likeEvents] 提示，再返回 false。
     */
    fun toggleNoteLike(post: PostItem): Boolean {
        if (!Session.isLoggedIn) {
            _likeEvents.tryEmit("登录后才能点赞")
            return false
        }
        if (!likeInFlight.add(post.id)) return false
        viewModelScope.launch {
            try {
                val r = ReaderApi.likePost(post.id)
                _noteLikes.update { it + (post.id to NoteLikeUi(liked = r.liked, count = r.count)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _likeEvents.tryEmit(e.message?.takeIf { it.isNotBlank() } ?: "点赞失败，请稍后再试")
            } finally {
                likeInFlight.remove(post.id)
            }
        }
        return true
    }

    private fun launchFetch(page: Int, replace: Boolean) {
        val channel = _state.value.currentChannel
        val tax = channel.tax
        val type = channel.type
        val sort = channel.sort
        val channelKey = channel.key
        // 每次请求时实时读取插件配置（per_page），取不到时 AppConfig 已回退默认 10
        val perPage = AppConfig.state.value.perPage
        inFlight?.cancel()
        inFlight = viewModelScope.launch {
            try {
                val env = CommunityApi.getList(page = page, type = type, tax = tax, perPage = perPage, sort = sort)
                val newItems = env.data.mapNotNull { runCatching { PostItem.fromJson(it) }.getOrNull() }
                val cur = _state.value
                // 请求回来时频道已经切走：丢弃这份结果，别把旧频道内容画进新频道
                if (cur.currentChannel.key != channelKey || cur.currentChannel.tax != tax || cur.currentChannel.type != type || cur.currentChannel.sort != sort) return@launch
                val merged = if (replace) newItems else cur.items + newItems
                _state.value = cur.copy(
                    items = merged.distinctBy { it.id },
                    loading = false,
                    refreshing = false,
                    loadingMore = false,
                    error = null,
                    hasMore = env.hasMore && newItems.isNotEmpty(),
                    page = page,
                    total = env.total,
                )
            } catch (e: Exception) {
                val msg = when (e) {
                    is ApiException -> e.message ?: "接口错误"
                    else -> e.message ?: "网络异常"
                }
                val cur = _state.value
                if (cur.currentChannel.key != channelKey || cur.currentChannel.tax != tax || cur.currentChannel.type != type || cur.currentChannel.sort != sort) return@launch
                _state.value = cur.copy(
                    loading = false,
                    refreshing = false,
                    loadingMore = false,
                    error = msg,
                )
            }
        }
    }
}
