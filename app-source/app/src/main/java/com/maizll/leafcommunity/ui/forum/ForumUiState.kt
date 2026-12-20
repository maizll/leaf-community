package com.maizll.leafcommunity.ui.forum

import com.maizll.leafcommunity.data.ApiException
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.data.api.forum.ForumPlateGroup
import com.maizll.leafcommunity.data.api.forum.ForumTab

/**
 * 帖子列表的加载状态（论坛栏目列表与版块内列表共用）。
 *
 * - [error]         首屏 / 刷新失败（列表为空时整页错误态；列表非空时底部提示重试）
 * - [loadMoreError] 加载更多失败（底部提示重试，不影响已有列表）
 */
data class PostListUiState(
    val items: List<PostItem> = emptyList(),
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val loadMoreError: String? = null,
    val hasMore: Boolean = false,
    val page: Int = 0,
)

/** 论坛「版块」栏目的版块网格状态。 */
data class PlateListUiState(
    val groups: List<ForumPlateGroup> = emptyList(),
    val enabled: Boolean = true,
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val error: String? = null,
)

/** 论坛一级页状态。 */
data class ForumUiState(
    val tabs: List<ForumTab> = emptyList(),
    val selectedIndex: Int = 0,
    val tabsLoading: Boolean = true,
    val plates: PlateListUiState = PlateListUiState(),
    val posts: PostListUiState = PostListUiState(),
) {
    val currentTab: ForumTab? get() = tabs.getOrNull(selectedIndex)
    val isPlateTab: Boolean get() = currentTab?.type == "plate"
}

/** 统一错误文案：接口错误取后端 msg，网络异常取异常信息。 */
fun forumErrorMessage(e: Exception): String = when (e) {
    is ApiException -> e.message?.takeIf { it.isNotBlank() } ?: "接口错误"
    else -> e.message?.takeIf { it.isNotBlank() } ?: "网络异常"
}
