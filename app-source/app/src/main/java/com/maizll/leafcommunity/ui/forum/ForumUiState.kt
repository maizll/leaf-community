package com.maizll.leafcommunity.ui.forum

import com.maizll.leafcommunity.data.ApiException
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.data.api.forum.ForumPlate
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
    /** 论坛首页「热门版块」：get_forum_plates 按 count 降序取前 6（无数据则整块不渲染）。 */
    val hotPlates: List<ForumPlate> = emptyList(),
    /** 「最新帖子」筛选（sort 参数覆盖，空串=用栏目自带 orderby）：latest / comment / views。 */
    val sortOverride: String = "",
    /** 「精华」筛选：走 get_list 的 filter=essence（不是 sort）。 */
    val filterEssence: Boolean = false,
) {
    val currentTab: ForumTab? get() = tabs.getOrNull(selectedIndex)
    val isPlateTab: Boolean get() = currentTab?.type == "plate"
}

/** 统一错误文案：接口错误取后端 msg，网络异常取异常信息。 */
fun forumErrorMessage(e: Exception): String = when (e) {
    is ApiException -> e.message?.takeIf { it.isNotBlank() } ?: "接口错误"
    else -> e.message?.takeIf { it.isNotBlank() } ?: "网络异常"
}

/** 论坛帖子点赞状态覆盖（postId → liked/count）；切换栏目、加载更多都不丢。 */
data class ForumLikeUi(
    val liked: Boolean,
    val count: Int,
)
