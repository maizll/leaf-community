package com.maizll.leafcommunity.ui.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.maizll.leafcommunity.data.ApiClient
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.ApiException
import com.maizll.leafcommunity.data.api.reader.ReaderApi
import com.maizll.leafcommunity.data.api.reader.ReaderComment
import com.maizll.leafcommunity.data.api.reader.ReaderPost
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 阅读页 UI 状态。
 *
 * 注意：get_post 只返回点赞/收藏总数，不返回「我是否已赞/已藏」；
 * [liked] / [faved] 与 H5 一样从 false 起步，第一次点击后以服务端返回的 liked/faved 为准。
 */
data class ReaderUiState(
    val postId: Long = 0L,
    val loading: Boolean = true,
    val error: String? = null,
    val post: ReaderPost? = null,
    val categoryName: String = "",
    val liked: Boolean = false,
    val faved: Boolean = false,
    val likeBusy: Boolean = false,
    val favBusy: Boolean = false,
    /** 是否已关注作者。初态取 get_post 下发的 following（旧插件不下发时为 false），操作后以服务端 following 为准。 */
    val following: Boolean = false,
    val followBusy: Boolean = false,
    val comments: List<ReaderComment> = emptyList(),
    val commentsTotal: Int = 0,
    val commentsLoading: Boolean = true,
    val commentsError: String? = null,
    /** 评论排序：new 最新（默认）/ hot 最热（按 comment_like 数）。 */
    val commentSort: String = "new",
    /** 评论分页：当前页（从 1 开始）、是否还有下一页、是否正在加载下一页。 */
    val commentsPage: Int = 1,
    val commentsHasMore: Boolean = false,
    val loadingMoreComments: Boolean = false,
    val draft: String = "",
    val replyTo: ReaderComment? = null,
    val sending: Boolean = false,
    val deletingId: Long? = null,
    /** 内容评分请求中（顶/踩按钮防连点）。 */
    val scoreBusy: Boolean = false,
    /** 举报原因列表（来自 report_reasons）与提交中状态。 */
    val reportReasons: List<String> = emptyList(),
    val reportBusy: Boolean = false,
)

class ReaderViewModel : ViewModel() {

    private val _state = MutableStateFlow(ReaderUiState())
    val state: StateFlow<ReaderUiState> = _state.asStateFlow()

    /** 一次性提示（评论成功/已点赞/网络异常…），由页面收集后交给 LocalMcmToast。 */
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var currentId: Long = 0L
    private var postJob: Job? = null
    private var commentsJob: Job? = null

    /** 页面进入时调用；重复调用同一帖子不会重复请求（屏幕旋转/重组保持状态）。 */
    fun load(postId: Long) {
        if (postId <= 0L) {
            _state.value = ReaderUiState(postId = 0L, loading = false, commentsLoading = false, error = "帖子 ID 无效")
            return
        }
        val s = _state.value
        if (postId == currentId && s.loading) return
        if (postId == currentId && s.post != null) {
            // 已加载过（再次打开同一帖子/屏幕旋转）：保留旧内容，后台静默刷新，不闪加载态
            quietRefresh(postId)
            return
        }
        currentId = postId
        startLoad(postId)
    }

    /** 已有内容时的静默刷新：不把 loading 置 true，失败也保留旧内容。 */
    private fun quietRefresh(postId: Long) {
        postJob?.cancel()
        commentsJob?.cancel()
        postJob = viewModelScope.launch { loadPost(postId) }
        commentsJob = viewModelScope.launch { loadComments(postId) }
    }

    /** 整页错误态的重试。 */
    fun retry() {
        val id = currentId
        if (id > 0L) startLoad(id)
    }

    private fun startLoad(postId: Long) {
        postJob?.cancel()
        commentsJob?.cancel()
        val defaultSort = if (AppConfig.state.value.commentDefaultSort == "hot") "hot" else "new"
        _state.value = ReaderUiState(
            postId = postId,
            loading = true,
            commentsLoading = true,
            commentSort = defaultSort,
        )
        postJob = viewModelScope.launch { loadPost(postId) }
        commentsJob = viewModelScope.launch { loadComments(postId) }
    }

    private suspend fun loadPost(postId: Long) {
        try {
            val post = ReaderApi.getPost(postId)
            if (currentId != postId) return
            _state.update { cur ->
                cur.copy(
                    post = post,
                    loading = false,
                    error = null,
                    // 首次加载/整页重试时取接口下发的 following 作为初态；静默刷新不覆盖本次会话内的关注状态。
                    following = if (cur.post == null) post.following else cur.following,
                    commentsTotal = if (cur.commentsTotal == 0) post.comments else cur.commentsTotal,
                )
            }
            resolveCategory(post)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (currentId != postId) return
            _state.update { it.copy(loading = false, error = errorMessage(e)) }
        }
    }

    /** get_post 只有 cat_id：用 get_cats 把分类名补出来；论坛帖优先用版块名。 */
    private suspend fun resolveCategory(post: ReaderPost) {
        val plate = post.forum?.plateName.orEmpty()
        if (plate.isNotBlank()) {
            _state.update { it.copy(categoryName = plate) }
            return
        }
        if (post.catId <= 0L) return
        val name = try {
            ReaderApi.getCats()[post.catId]
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } ?: return
        if (name.isNotBlank()) {
            _state.update { cur ->
                if (cur.postId == post.id) cur.copy(categoryName = name) else cur
            }
        }
    }

    private suspend fun loadComments(postId: Long) {
        _state.update { it.copy(commentsLoading = true, commentsError = null) }
        try {
            val sort = _state.value.commentSort
            val page = ReaderApi.getComments(
                postId,
                corderby = if (sort == "hot") "comment_like" else "",
                page = 1,
            )
            if (currentId != postId) return
            _state.update {
                it.copy(
                    comments = page.items,
                    commentsTotal = maxOf(page.total, page.items.size),
                    commentsHasMore = page.hasMore,
                    commentsPage = 1,
                    loadingMoreComments = false,
                    commentsLoading = false,
                    commentsError = null,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (currentId != postId) return
            _state.update { it.copy(commentsLoading = false, commentsError = errorMessage(e)) }
        }
    }

    /** 加载下一页评论（追加到现有列表，按 id 去重）。 */
    fun loadMoreComments() {
        val s = _state.value
        val post = s.post ?: return
        if (s.commentsLoading || s.loadingMoreComments || !s.commentsHasMore) return
        _state.update { it.copy(loadingMoreComments = true) }
        viewModelScope.launch {
            try {
                val next = s.commentsPage + 1
                val page = ReaderApi.getComments(
                    post.id,
                    corderby = if (s.commentSort == "hot") "comment_like" else "",
                    page = next,
                )
                if (currentId != post.id) return@launch
                _state.update { cur ->
                    cur.copy(
                        comments = (cur.comments + page.items).distinctBy { it.id },
                        commentsTotal = maxOf(page.total, cur.commentsTotal),
                        commentsHasMore = page.hasMore,
                        commentsPage = next,
                        loadingMoreComments = false,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loadingMoreComments = false) }
                _events.tryEmit(errorMessage(e))
            }
        }
    }

    /** 切换评论排序（最新 / 最热）并重新加载评论区。 */
    fun setCommentSort(sort: String) {
        if (sort != "hot" && sort != "new") return
        if (_state.value.commentSort == sort) return
        _state.update { it.copy(commentSort = sort) }
        retryComments()
    }

    fun retryComments() {
        val id = currentId
        if (id <= 0L) return
        commentsJob?.cancel()
        commentsJob = viewModelScope.launch { loadComments(id) }
    }

    fun onDraftChange(text: String) {
        _state.update { it.copy(draft = text) }
    }

    /** 点某条评论的「回复」：记录父评论，发送时作为 parent 参数。传 null 取消回复。 */
    fun setReplyTarget(comment: ReaderComment?) {
        _state.update { it.copy(replyTo = comment) }
    }

    fun toggleLike() {
        val s = _state.value
        val post = s.post ?: return
        if (s.likeBusy) return
        _state.update { it.copy(likeBusy = true) }
        viewModelScope.launch {
            try {
                val r = ReaderApi.likePost(post.id)
                _state.update { cur ->
                    val mine = cur.post?.id == post.id
                    cur.copy(
                        likeBusy = false,
                        liked = if (mine) r.liked else cur.liked,
                        post = if (mine) cur.post?.copy(likes = r.count) else cur.post,
                    )
                }
                _events.tryEmit(if (r.liked) "已点赞" else "已取消点赞")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(likeBusy = false) }
                _events.tryEmit(errorMessage(e))
            }
        }
    }

    /** 评论点赞 / 取消（切换式）；成功后就地更新该条评论的 liked / likes。 */
    fun toggleCommentLike(comment: ReaderComment) {
        viewModelScope.launch {
            try {
                val r = ReaderApi.likeComment(comment.id)
                _state.update { cur ->
                    cur.copy(comments = cur.comments.map { c ->
                        if (c.id == comment.id) c.copy(liked = r.liked, likes = r.count) else c
                    })
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.tryEmit(errorMessage(e))
            }
        }
    }

    fun toggleFavorite() {
        val s = _state.value
        val post = s.post ?: return
        if (s.favBusy) return
        _state.update { it.copy(favBusy = true) }
        viewModelScope.launch {
            try {
                val r = ReaderApi.favoritePost(post.id)
                _state.update { cur ->
                    val mine = cur.post?.id == post.id
                    cur.copy(
                        favBusy = false,
                        faved = if (mine) r.faved else cur.faved,
                        post = if (mine) cur.post?.copy(fav = r.count) else cur.post,
                    )
                }
                _events.tryEmit(if (r.faved) "已收藏" else "已取消收藏")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(favBusy = false) }
                _events.tryEmit(errorMessage(e))
            }
        }
    }

    /**
     * 关注 / 取消关注作者（切换式）。
     *
     * action 已核对：mcm.js 的 ACTIONS.follow = mobile_community_follow_user，
     * class-mcp-ajax.php::follow_user() 接收 id（作者用户 ID），返回 data.following。
     * 写接口带 nonce，登录拦截由页面在调用前完成。
     */
    fun toggleFollow() {
        val s = _state.value
        val post = s.post ?: return
        if (post.authorId <= 0L) {
            _events.tryEmit("该帖暂无可关注的作者")
            return
        }
        if (s.followBusy) return
        _state.update { it.copy(followBusy = true) }
        viewModelScope.launch {
            try {
                val env = ApiClient.postWrite(
                    ACTION_FOLLOW_USER,
                    mapOf("id" to post.authorId.toString()),
                )
                val obj = env.data.firstOrNull() ?: throw ApiException("关注响应为空")
                val following = obj.optBoolean("following", !s.following)
                _state.update { cur ->
                    if (cur.post?.id == post.id) {
                        cur.copy(followBusy = false, following = following)
                    } else {
                        cur.copy(followBusy = false)
                    }
                }
                _events.tryEmit(if (following) "关注成功" else "已取消关注")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(followBusy = false) }
                _events.tryEmit(errorMessage(e))
            }
        }
    }

    /** 发送评论：POST id / content / parent；成功后清空输入与回复目标并刷新评论区。 */
    fun sendComment() {
        val s = _state.value
        val post = s.post ?: return
        val text = s.draft.trim()
        if (text.isEmpty() || s.sending) return
        val parent = s.replyTo?.id ?: 0L
        _state.update { it.copy(sending = true) }
        viewModelScope.launch {
            try {
                val res = ReaderApi.addComment(post.id, text, parent)
                if (currentId != post.id) return@launch
                _state.update { cur ->
                    cur.copy(
                        sending = false,
                        draft = "",
                        replyTo = null,
                        post = if (res.comments >= 0 && cur.post?.id == post.id) {
                            cur.post?.copy(comments = res.comments)
                        } else {
                            cur.post
                        },
                    )
                }
                _events.tryEmit("评论成功")
                retryComments()
                // 子比「评论可见」：正文含 reply-show 时，评论成功后重新拉正文解锁隐藏块
                if (post.content.contains("reply-show", ignoreCase = true)) {
                    refreshPostSilently(post.id)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(sending = false) }
                _events.tryEmit(errorMessage(e))
            }
        }
    }

    /** 删除自己的评论（后端还会做一次权限校验）。 */
    fun deleteComment(commentId: Long) {
        val s = _state.value
        val post = s.post ?: return
        if (s.deletingId != null) return
        _state.update { it.copy(deletingId = commentId) }
        viewModelScope.launch {
            try {
                ReaderApi.delComment(commentId)
                if (currentId != post.id) return@launch
                _state.update { cur ->
                    cur.copy(
                        deletingId = null,
                        post = cur.post?.copy(comments = (cur.post.comments - 1).coerceAtLeast(0)),
                    )
                }
                _events.tryEmit("已删除")
                retryComments()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(deletingId = null) }
                _events.tryEmit(errorMessage(e))
            }
        }
    }

    /** 「正文为空/评论后解锁」手动重拉正文，保留当前互动计数与分类。 */
    fun refreshContentForUnlock() {
        val id = currentId
        if (id <= 0L) return
        viewModelScope.launch { refreshPostSilently(id) }
    }

    private suspend fun refreshPostSilently(postId: Long) {
        try {
            val fresh = ReaderApi.getPost(postId)
            if (currentId != postId) return
            _state.update { cur ->
                cur.copy(
                    post = cur.post?.let { old ->
                        fresh.copy(likes = old.likes, fav = old.fav, comments = old.comments)
                    } ?: fresh,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 静默失败：评论区照常展示
        }
    }

    private fun errorMessage(e: Exception): String = when (e) {
        is ApiException -> e.message?.takeIf { it.isNotBlank() } ?: "接口错误"
        else -> e.message?.takeIf { it.isNotBlank() } ?: "网络异常"
    }

    private companion object {
        const val ACTION_FOLLOW_USER = "mobile_community_follow_user"
    }

    // ── 内容评分（顶/踩，子比 score meta）与举报 ────────────────────

    /** 评分：dir = "up"（顶/加分）或 "down"（踩/减分）；成功后用服务端返回值更新 post.score / scoreMine。 */
    fun score(dir: String) {
        val s = _state.value
        val post = s.post ?: return
        if (s.scoreBusy) return
        _state.update { it.copy(scoreBusy = true) }
        viewModelScope.launch {
            try {
                val r = ReaderApi.scorePost(post.id, dir)
                _state.update { cur ->
                    val same = cur.post?.id == post.id
                    cur.copy(
                        scoreBusy = false,
                        post = if (same) cur.post?.copy(
                            score = r.total ?: cur.post?.score ?: 0,
                            scoreMine = r.mine,
                        ) else cur.post,
                    )
                }
                _events.tryEmit(r.msg.ifBlank { if (dir == "down") "已踩" else "已顶" })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(scoreBusy = false) }
                _events.tryEmit(errorMessage(e))
            }
        }
    }

    /** 拉取举报原因（只拉一次）。 */
    fun loadReportReasons() {
        if (_state.value.reportReasons.isNotEmpty()) return
        viewModelScope.launch {
            try {
                val list = ReaderApi.reportReasons()
                _state.update { it.copy(reportReasons = list) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    /** 提交举报；成功后回调 onDone 关闭弹窗并提示。 */
    fun submitReport(reason: String, desc: String, onDone: () -> Unit) {
        val post = _state.value.post ?: return
        if (_state.value.reportBusy) return
        _state.update { it.copy(reportBusy = true) }
        viewModelScope.launch {
            try {
                ReaderApi.submitReport(post.id, reason, desc)
                _state.update { it.copy(reportBusy = false) }
                _events.tryEmit("举报已提交")
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(reportBusy = false) }
                _events.tryEmit(errorMessage(e))
            }
        }
    }
}
