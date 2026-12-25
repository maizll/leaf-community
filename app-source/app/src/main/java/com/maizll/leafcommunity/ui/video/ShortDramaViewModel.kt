package com.maizll.leafcommunity.ui.video

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.maizll.leafcommunity.data.ApiClient
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.data.api.reader.ReaderApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 短剧详情页的交互状态（点赞 / 收藏 / 关注 / 弹幕开关 + 作者信息）。
 *
 * 页面只做展示与点击转发，状态一律由 ViewModel 持有、经 [StateFlow] 驱动 UI：
 *  - 点击后先置 busy 防连点，再以接口返回的 liked / faved / following 与计数为准；
 *  - 文案提示通过 [events] 发出，由页面收集后统一 toast。
 */
data class ShortDramaUiState(
    val liked: Boolean = false,
    val likeCount: Int = 0,
    val likeBusy: Boolean = false,
    val faved: Boolean = false,
    val favCount: Int = 0,
    val favCountKnown: Boolean = false,
    val favBusy: Boolean = false,
    val following: Boolean = false,
    val followBusy: Boolean = false,
    val authorId: Long = 0L,
    val authorName: String = "",
    val authorAvatar: String = "",
    val authorUnavailable: Boolean = false,
    val shareCount: Int = 0,
    val shareCountKnown: Boolean = false,
    val danmuEnabled: Boolean = true,
)

class ShortDramaViewModel : ViewModel() {
    private val _state = MutableStateFlow(ShortDramaUiState())
    val state: StateFlow<ShortDramaUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var bound = false
    private var postLoaded = false

    /** 绑定列表项初值（作者名 / 头像 / 点赞数）；preview 用于截图测试，不发网络请求。 */
    fun bind(item: PostItem, preview: Boolean) {
        if (bound) return
        bound = true
        _state.update {
            it.copy(
                likeCount = item.likes,
                // 预览模式给一个占位作者 ID，让「关注」按钮按真实结构渲染
                authorId = if (preview) 1L else 0L,
                authorName = item.user,
                authorAvatar = item.avatar,
            )
        }
        if (!preview) loadPost(item)
    }

    fun setDanmu(enabled: Boolean) {
        _state.update { it.copy(danmuEnabled = enabled) }
    }

    private fun loadPost(item: PostItem) {
        if (postLoaded) return
        postLoaded = true
        viewModelScope.launch {
            runCatching { ReaderApi.getPost(item.id) }
                .onSuccess { post ->
                    _state.update { s ->
                        val hasFav = post.raw.has("fav") || post.raw.has("favorite")
                        val hasShare = post.raw.has("shares") || post.raw.has("share_count") || post.raw.has("shareCount")
                        s.copy(
                            authorId = post.authorId,
                            following = post.following,
                            authorUnavailable = post.authorId <= 0L,
                            authorName = post.user.ifBlank { item.user },
                            authorAvatar = post.avatar.ifBlank { item.avatar },
                            likeCount = if (post.likes > 0) post.likes else s.likeCount,
                            favCount = if (hasFav) post.fav.coerceAtLeast(0) else s.favCount,
                            favCountKnown = s.favCountKnown || hasFav,
                            shareCount = if (hasShare) {
                                post.raw.optInt(
                                    "shares",
                                    post.raw.optInt("share_count", post.raw.optInt("shareCount", 0)),
                                ).coerceAtLeast(0)
                            } else {
                                s.shareCount
                            },
                            shareCountKnown = s.shareCountKnown || hasShare,
                        )
                    }
                    if (post.authorId <= 0L) _events.tryEmit("该短剧暂无可关注的作者")
                }
                .onFailure {
                    _state.update { it.copy(authorUnavailable = true) }
                    _events.tryEmit("作者信息获取失败，暂不能关注")
                }
        }
    }

    fun toggleLike(postId: Long) {
        if (_state.value.likeBusy) return
        _state.update { it.copy(likeBusy = true) }
        viewModelScope.launch {
            try {
                val result = ReaderApi.likePost(postId)
                _state.update { s ->
                    val count = when {
                        result.count > 0 -> result.count
                        result.liked -> s.likeCount + 1
                        else -> (s.likeCount - 1).coerceAtLeast(0)
                    }
                    s.copy(liked = result.liked, likeCount = count, likeBusy = false)
                }
                _events.tryEmit(if (result.liked) "已点赞" else "已取消点赞")
            } catch (e: CancellationException) {
                _state.update { it.copy(likeBusy = false) }
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(likeBusy = false) }
                _events.tryEmit(e.message?.ifBlank { "点赞失败" } ?: "点赞失败")
            }
        }
    }

    fun toggleFavorite(postId: Long) {
        if (_state.value.favBusy) return
        _state.update { it.copy(favBusy = true) }
        viewModelScope.launch {
            try {
                val result = ReaderApi.favoritePost(postId)
                _state.update { s ->
                    val count = when {
                        result.count > 0 -> result.count
                        result.faved -> s.favCount + 1
                        else -> (s.favCount - 1).coerceAtLeast(0)
                    }
                    s.copy(faved = result.faved, favCount = count, favCountKnown = true, favBusy = false)
                }
                _events.tryEmit(if (result.faved) "已收藏" else "已取消收藏")
            } catch (e: CancellationException) {
                _state.update { it.copy(favBusy = false) }
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(favBusy = false) }
                _events.tryEmit(e.message?.ifBlank { "收藏失败" } ?: "收藏失败")
            }
        }
    }

    fun toggleFollow() {
        val s = _state.value
        if (s.authorId <= 0L) {
            _events.tryEmit("作者信息未取到，暂不能关注")
            return
        }
        if (s.followBusy) return
        _state.update { it.copy(followBusy = true) }
        viewModelScope.launch {
            try {
                val env = ApiClient.postWrite(
                    ACTION_FOLLOW_USER,
                    mapOf("id" to s.authorId.toString()),
                )
                val obj = env.data.firstOrNull()
                val next = obj?.optBoolean("following", !s.following) ?: !s.following
                _state.update { it.copy(following = next, followBusy = false) }
                _events.tryEmit(if (next) "关注成功" else "已取消关注")
            } catch (e: CancellationException) {
                _state.update { it.copy(followBusy = false) }
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(followBusy = false) }
                _events.tryEmit(e.message?.ifBlank { "关注操作失败" } ?: "关注操作失败")
            }
        }
    }

    private companion object {
        const val ACTION_FOLLOW_USER = "mobile_community_follow_user"
    }
}
