package com.maizll.leafcommunity.ui.author

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.maizll.leafcommunity.data.ApiException
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.data.api.search.AuthorProfile
import com.maizll.leafcommunity.data.api.search.SearchApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 作者页状态：
 *  - 资料（profile）与作品列表分开加载、分开报错/重试
 *  - 作品列表分页字段独立，首屏失败用 loadingWorks/worksError，加载更多失败保留已有作品
 */
data class AuthorUiState(
    val uid: Long = 0L,
    val profile: AuthorProfile? = null,
    val loadingProfile: Boolean = false,
    val profileError: String? = null,
    val works: List<PostItem> = emptyList(),
    val loadingWorks: Boolean = false,
    val loadingMore: Boolean = false,
    val worksError: String? = null,
    val hasMore: Boolean = false,
    val page: Int = 0,
    /** 是否已关注该作者，初态取 get_user 下发的 following（旧插件不下发时为 false）。 */
    val following: Boolean = false,
)

/**
 * 作者页 ViewModel：
 *  - [load] 以 uid 为唯一目标加载 get_user 资料，再拉 get_list（type=post, tax=user:<id>）作品
 *  - get_user 不含签名字段时，额外用 get_user_profile 的「签名」行补齐简介（失败不阻塞页面）
 *  - [loadMore] 作品翻页；[retryProfile] / [retryWorks] 分别重试资料和作品
 */
class AuthorViewModel : ViewModel() {

    private val _state = MutableStateFlow(AuthorUiState())
    val state: StateFlow<AuthorUiState> = _state.asStateFlow()

    private var profileJob: Job? = null
    private var signatureJob: Job? = null
    private var worksJob: Job? = null

    /** 首次进入（或 uid 变化）时加载；force=true 用于资料失败后重试。 */
    fun load(uid: Long, force: Boolean = false) {
        if (uid <= 0L) {
            profileJob?.cancel()
            signatureJob?.cancel()
            worksJob?.cancel()
            _state.value = AuthorUiState(profileError = "用户不存在")
            return
        }
        val current = _state.value
        if (!force && current.uid == uid && (current.profile != null || current.loadingProfile)) return

        profileJob?.cancel()
        signatureJob?.cancel()
        worksJob?.cancel()
        _state.value = AuthorUiState(uid = uid, loadingProfile = true)

        profileJob = viewModelScope.launch {
            try {
                val profile = SearchApi.getAuthor(uid)
                if (_state.value.uid != uid) return@launch
                _state.value = _state.value.copy(
                    profile = profile,
                    loadingProfile = false,
                    profileError = null,
                    following = profile.following,
                )
                if (profile.bio.isBlank()) loadSignature(uid)
                loadWorks(uid = uid, page = 1, replace = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_state.value.uid != uid) return@launch
                _state.value = _state.value.copy(
                    loadingProfile = false,
                    profileError = errorMessage(e),
                )
            }
        }
    }

    fun retryProfile() {
        val uid = _state.value.uid
        if (uid > 0L) load(uid, force = true)
    }

    /** 作品首屏失败则重拉第一页，加载更多失败则重试下一页。 */
    fun retryWorks() {
        val current = _state.value
        if (current.uid <= 0L || current.profile == null) return
        if (current.works.isEmpty()) {
            loadWorks(uid = current.uid, page = 1, replace = true)
        } else {
            loadMore()
        }
    }

    fun loadMore() {
        val current = _state.value
        if (current.uid <= 0L || current.profile == null) return
        if (current.loadingWorks || current.loadingMore || !current.hasMore) return
        loadWorks(uid = current.uid, page = current.page + 1, replace = false)
    }

    private fun loadSignature(uid: Long) {
        signatureJob?.cancel()
        signatureJob = viewModelScope.launch {
            val bio = try {
                SearchApi.getAuthorSignature(uid)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ""
            }
            if (bio.isBlank() || _state.value.uid != uid) return@launch
            val profile = _state.value.profile
            if (profile != null && profile.bio.isBlank()) {
                _state.value = _state.value.copy(profile = profile.copy(bio = bio.trim()))
            }
        }
    }

    private fun loadWorks(uid: Long, page: Int, replace: Boolean) {
        val current = _state.value
        if (current.uid != uid) return
        worksJob?.cancel()
        _state.value = current.copy(
            works = if (replace) emptyList() else current.works,
            loadingWorks = replace,
            loadingMore = !replace,
            worksError = null,
            hasMore = if (replace) false else current.hasMore,
            page = if (replace) 0 else current.page,
        )

        worksJob = viewModelScope.launch {
            try {
                val cfg = com.maizll.leafcommunity.data.AppConfig.state.value
                val result = SearchApi.getAuthorWorks(
                    uid = uid,
                    page = page,
                    type = cfg.authorWorksSource,
                    sort = cfg.authorWorksSort,
                )
                if (_state.value.uid != uid) return@launch

                if (replace) {
                    val ordered = result.items.distinctBy { it.id }
                    _state.value = _state.value.copy(
                        works = ordered,
                        loadingWorks = false,
                        loadingMore = false,
                        worksError = null,
                        hasMore = result.hasMore && ordered.isNotEmpty(),
                        page = page,
                    )
                } else {
                    val cur = _state.value
                    val merged = (cur.works + result.items).distinctBy { it.id }
                    val grew = merged.size > cur.works.size
                    _state.value = cur.copy(
                        works = merged,
                        loadingWorks = false,
                        loadingMore = false,
                        worksError = null,
                        hasMore = result.hasMore && result.items.isNotEmpty() && grew,
                        page = page,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_state.value.uid != uid) return@launch
                val cur = _state.value
                _state.value = cur.copy(
                    loadingWorks = false,
                    loadingMore = false,
                    worksError = errorMessage(e),
                    hasMore = if (replace) false else cur.hasMore,
                )
            }
        }
    }

    private fun errorMessage(e: Exception): String = when (e) {
        is ApiException -> e.message.orEmpty().ifBlank { "接口错误" }
        else -> e.message.orEmpty().ifBlank { "网络异常" }
    }
}
