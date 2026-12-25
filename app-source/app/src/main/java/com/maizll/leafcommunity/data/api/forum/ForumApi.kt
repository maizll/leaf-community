package com.maizll.leafcommunity.data.api.forum

import com.maizll.leafcommunity.data.ApiClient
import com.maizll.leafcommunity.data.ApiEnvelope
import com.maizll.leafcommunity.data.ApiException
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.PostItem
import org.json.JSONArray
import org.json.JSONObject

/**
 * 论坛栏目（mobile_community_get_forum_tabs 的 data.tabs 条目）。
 *
 * 后端字段：key / title / type / style / orderby / filter[] / bbs_type[]
 *  - type = follow      关注流（列表请求额外带 tax=follow）
 *  - type = synthesis   综合
 *  - type = plate       「版块」网格（不请求帖子列表）
 *  - type = posts       可排序子栏目（热门 / 精华 / 问答…）
 */
data class ForumTab(
    val key: String,
    val title: String,
    val type: String,
    val style: String = "",
    val orderby: String = "",
    val filter: List<String> = emptyList(),
    val bbsType: List<String> = emptyList(),
)

/** 版块（mobile_community_get_forum_plates → data.groups[].plates[]）。 */
data class ForumPlate(
    val id: Long,
    val name: String,
    val desc: String,
    val icon: String,
    val cover: String,
    val url: String,
    val count: Int,
) {
    /** 网格封面优先用 cover，退回 icon */
    val imageUrl: String get() = cover.ifBlank { icon }
}

/** 版块分组（按版块分类；未归类版块归入「未分类版块 / 全部版块」）。 */
data class ForumPlateGroup(
    val id: Long,
    val name: String,
    val plates: List<ForumPlate>,
)

data class ForumTabsResult(
    val tabs: List<ForumTab>,
    /** 1-based，与后端 activeIndex 一致 */
    val activeIndex: Int,
    val enabled: Boolean,
)

data class ForumPlatesResult(
    val enabled: Boolean,
    val groups: List<ForumPlateGroup>,
    val total: Int,
)

/** 一页帖子（get_list 的 data / has_more / total 映射）。 */
data class ForumPostPage(
    val items: List<PostItem>,
    val hasMore: Boolean,
    val total: Int,
)

/**
 * 论坛读接口（游客可用），以及版块关注写接口。
 *
 * 参数逐条对照 `mobile-community/js/mcm.js`：
 *  - initForum(): `api(ACTIONS.forumTabs)` / `api(ACTIONS.forumPlates, {})`
 *  - 栏目列表 request(): `{ page, per_page: 15, type: 'forum' }`
 *      + `if (t.orderby) sort = t.orderby`
 *      + `if (t.filter.length) filter = t.filter.join(',')`
 *      + `if (t.bbs_type.length) bbs_type = t.bbs_type.join(',')`
 *      + `if (t.type === 'follow') tax = 'follow'`
 *  - openBoard() 列表 request(): `{ page, per_page: 10, type: 'forum', tax: plateId, sort }`
 *  - 原生端两处 per_page 都由后台配置 AppConfig.perPage 覆盖（无效时分别回退 15 / 10）
 *  - 版块关注：`apiWrite(ACTIONS.followPlate, { id })`
 *
 * 说明：H5 的 api() 会给所有请求补默认 page/per_page/type/tax，但 tabs / plates
 * 两个后端处理函数不读取任何请求参数（只回配置），所以这里只提交 action。
 */
object ForumApi {

    const val ACTION_TABS = "mobile_community_get_forum_tabs"
    const val ACTION_PLATES = "mobile_community_get_forum_plates"
    const val ACTION_LIST = "mobile_community_get_list"
    const val ACTION_FOLLOW_PLATE = "mobile_community_follow_plate"

    /** 论坛栏目帖子每页条数兜底值（配置 per_page 缺失/非法时沿用 mcm.js 的 15）。 */
    const val FORUM_PER_PAGE = 15

    /** 版块页帖子每页条数兜底值（配置 per_page 缺失/非法时沿用 mcm.js 的 10）。 */
    const val BOARD_PER_PAGE = 10

    private const val TYPE_FORUM = "forum"

    /** 二级栏目配置：action=mobile_community_get_forum_tabs（无业务参数）。 */
    suspend fun getTabs(): ForumTabsResult {
        val env = ApiClient.post(ACTION_TABS)
        val data = env.data.firstOrNull() ?: JSONObject()
        val tabs = parseTabs(data.optJSONArray("tabs"))
        return ForumTabsResult(
            tabs = tabs,
            activeIndex = data.optInt("activeIndex", 1),
            enabled = optBool(data, "enabled"),
        )
    }

    /** 版块分组：action=mobile_community_get_forum_plates（无业务参数）。 */
    suspend fun getPlates(): ForumPlatesResult {
        val env = ApiClient.post(ACTION_PLATES)
        val data = env.data.firstOrNull() ?: throw ApiException("版块数据为空")
        val groups = ArrayList<ForumPlateGroup>()
        val arr = data.optJSONArray("groups")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val g = arr.optJSONObject(i) ?: continue
                val plates = ArrayList<ForumPlate>()
                val pa = g.optJSONArray("plates")
                if (pa != null) {
                    for (j in 0 until pa.length()) {
                        val p = pa.optJSONObject(j) ?: continue
                        plates.add(
                            ForumPlate(
                                id = p.optLong("id", 0L),
                                name = p.optString("name", ""),
                                desc = p.optString("desc", ""),
                                icon = p.optString("icon", ""),
                                cover = p.optString("cover", ""),
                                url = p.optString("url", ""),
                                count = p.optInt("count", 0),
                            ),
                        )
                    }
                }
                groups.add(
                    ForumPlateGroup(
                        id = g.optLong("id", 0L),
                        name = g.optString("name", ""),
                        plates = plates,
                    ),
                )
            }
        }
        val total = data.optInt("total", groups.sumOf { it.plates.size })
        return ForumPlatesResult(
            enabled = optBool(data, "enabled"),
            groups = groups,
            total = total,
        )
    }

    /** 我关注的版块：action=mobile_community_get_follow_plates（登录用户）。 */
    suspend fun getFollowPlates(): List<ForumPlate> {
        val env = ApiClient.post("mobile_community_get_follow_plates", emptyMap())
        val o = env.data.firstOrNull() ?: return emptyList()
        val arr = o.optJSONArray("items") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val p = arr.optJSONObject(i) ?: return@mapNotNull null
            ForumPlate(
                id = p.optLong("id", 0L),
                name = p.optString("name", ""),
                desc = p.optString("desc", ""),
                icon = p.optString("icon", ""),
                cover = "",
                url = "",
                count = p.optInt("count", 0),
            )
        }
    }

    /**
     * 论坛栏目帖子列表：action=mobile_community_get_list。
     * type=forum；per_page 每次请求实时取 `AppConfig.state.value.perPage`，
     * 配置值 ≤0 时回退 [FORUM_PER_PAGE]。sort/filter/bbs_type 跟随栏目配置，follow 栏目带 tax=follow。
     */
    suspend fun getForumPosts(
        page: Int,
        tab: ForumTab,
        perPage: Int = AppConfig.state.value.perPage,
        sortOverride: String = "",
        filterEssence: Boolean = false,
    ): ForumPostPage {
        val safePerPage = perPage.takeIf { it > 0 } ?: FORUM_PER_PAGE
        val params = linkedMapOf(
            "page" to page.toString(),
            "per_page" to safePerPage.toString(),
            "type" to TYPE_FORUM,
        )
        // 「最新帖子」筛选：sortOverride 非空时覆盖栏目自带 orderby（复用现有 sort 参数）
        val sort = sortOverride.ifBlank { tab.orderby }
        if (sort.isNotBlank()) params["sort"] = sort
        // 精华筛选走 filter=essence（get_list 白名单支持 essence / vote / question）
        val filters = if (filterEssence) tab.filter + "essence" else tab.filter
        if (filters.isNotEmpty()) params["filter"] = filters.distinct().joinToString(",")
        if (tab.bbsType.isNotEmpty()) params["bbs_type"] = tab.bbsType.joinToString(",")
        if (tab.type == "follow") params["tax"] = "follow"
        return ApiClient.post(ACTION_LIST, params).toPostPage()
    }

    /**
     * 版块内帖子列表：action=mobile_community_get_list，type=forum，tax=版块 ID（plate_id）。
     * per_page 每次请求实时取 `AppConfig.state.value.perPage`，配置值 ≤0 时回退 [BOARD_PER_PAGE]；
     * sort 来自版块排序栏（latest/comment/views）。
     */
    suspend fun getBoardPosts(
        plateId: Long,
        page: Int,
        sort: String,
        perPage: Int = AppConfig.state.value.perPage,
    ): ForumPostPage {
        val safePerPage = perPage.takeIf { it > 0 } ?: BOARD_PER_PAGE
        val params = linkedMapOf(
            "page" to page.toString(),
            "per_page" to safePerPage.toString(),
            "type" to TYPE_FORUM,
            "tax" to plateId.toString(),
        )
        if (sort.isNotBlank()) params["sort"] = sort
        return ApiClient.post(ACTION_LIST, params).toPostPage()
    }

    /**
     * 关注 / 取消关注版块：写接口 mobile_community_follow_plate，参数 id=版块 ID。
     * @return 操作后的关注状态（data.followed）
     */
    suspend fun followPlate(plateId: Long): Boolean {
        val env = ApiClient.postWrite(ACTION_FOLLOW_PLATE, mapOf("id" to plateId.toString()))
        val data = env.data.firstOrNull() ?: return false
        return optBool(data, "followed")
    }

    private fun ApiEnvelope.toPostPage(): ForumPostPage {
        val items = data.mapNotNull { obj -> runCatching { PostItem.fromJson(obj) }.getOrNull() }
        return ForumPostPage(items = items, hasMore = hasMore, total = total)
    }

    private fun parseTabs(arr: JSONArray?): List<ForumTab> {
        if (arr == null) return emptyList()
        val out = ArrayList<ForumTab>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                ForumTab(
                    key = o.optString("key", ""),
                    title = o.optString("title", ""),
                    type = o.optString("type", ""),
                    style = o.optString("style", ""),
                    orderby = o.optString("orderby", ""),
                    filter = stringList(o.opt("filter")),
                    bbsType = stringList(o.opt("bbs_type")),
                ),
            )
        }
        return out
    }

    private fun stringList(value: Any?): List<String> = when (value) {
        is JSONArray -> (0 until value.length()).mapNotNull { i ->
            value.optString(i, "").takeIf { it.isNotBlank() }
        }
        is String -> value.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        else -> emptyList()
    }

    private fun optBool(o: JSONObject, key: String): Boolean {
        val v = o.opt(key) ?: return false
        return when (v) {
            is Boolean -> v
            is Number -> v.toInt() != 0
            is String -> v == "1" || v.equals("true", ignoreCase = true)
            else -> false
        }
    }
}


data class ModeratorPlate(val id: Long, val name: String, val count: Int)
data class ModeratorStatus(
    val logged: Boolean,
    val plates: List<ModeratorPlate>,
    val pending: Boolean,
    val pendingPlate: String,
)
data class AuditItem(
    val id: Long,
    val type: String,
    val title: String,
    val excerpt: String,
    val user: String,
    val time: String,
    val plate: String,
)
data class AuditPage(val items: List<AuditItem>, val total: Int, val hasMore: Boolean)

suspend fun moderatorStatus(): ModeratorStatus {
    val env = ApiClient.post("mobile_community_moderator_status", emptyMap())
    val o = env.data.firstOrNull() ?: throw ApiException("版主状态为空")
    val arr = o.optJSONArray("plates")
    val plates = ArrayList<ModeratorPlate>()
    if (arr != null) for (i in 0 until arr.length()) {
        val p = arr.optJSONObject(i) ?: continue
        plates.add(ModeratorPlate(p.optLong("id", 0L), p.optString("name", ""), p.optInt("count", 0)))
    }
    return ModeratorStatus(
        logged = o.optInt("logged", 0) != 0,
        plates = plates,
        pending = o.optInt("pending", 0) != 0,
        pendingPlate = o.optString("pendingPlate", ""),
    )
}

suspend fun applyModerator(plateId: Long, desc: String) {
    ApiClient.postWrite(
        "mobile_community_apply_moderator",
        mapOf("plate_id" to plateId.toString(), "desc" to desc.trim()),
    )
}

suspend fun auditList(page: Int): AuditPage {
    val env = ApiClient.post("mobile_community_audit_list", mapOf("page" to page.toString()))
    val o = env.data.firstOrNull() ?: throw ApiException("审核列表为空")
    val arr = o.optJSONArray("items")
    val items = ArrayList<AuditItem>()
    if (arr != null) for (i in 0 until arr.length()) {
        val p = arr.optJSONObject(i) ?: continue
        items.add(
            AuditItem(
                id = p.optLong("id", 0L),
                type = p.optString("type", ""),
                title = p.optString("title", ""),
                excerpt = p.optString("excerpt", ""),
                user = p.optString("user", ""),
                time = p.optString("time", ""),
                plate = p.optString("plate", ""),
            ),
        )
    }
    return AuditPage(items, o.optInt("total", items.size), o.optInt("has_more", 0) != 0 || o.optBoolean("has_more", false))
}

suspend fun auditPost(id: Long, method: String, msg: String = "") {
    val params = linkedMapOf("id" to id.toString(), "method" to method)
    if (msg.isNotBlank()) params["msg"] = msg
    ApiClient.postWrite("mobile_community_audit_post", params)
}


data class PlateCat(val id: Long, val name: String)
data class MyPlate(val id: Long, val title: String, val desc: String, val icon: String)
data class PlateAdminData(val logged: Boolean, val cats: List<PlateCat>, val mine: List<MyPlate>, val canAdd: Boolean)

suspend fun plateAdminData(): PlateAdminData {
    val env = ApiClient.post("mobile_community_plate_admin_data", emptyMap())
    val o = env.data.firstOrNull() ?: throw ApiException("版块数据为空")
    val cats = ArrayList<PlateCat>()
    o.optJSONArray("cats")?.let { arr ->
        for (i in 0 until arr.length()) {
            val c = arr.optJSONObject(i) ?: continue
            cats.add(PlateCat(c.optLong("id", 0L), c.optString("name", "")))
        }
    }
    val mine = ArrayList<MyPlate>()
    o.optJSONArray("mine")?.let { arr ->
        for (i in 0 until arr.length()) {
            val c = arr.optJSONObject(i) ?: continue
            mine.add(MyPlate(c.optLong("id", 0L), c.optString("title", ""), c.optString("desc", ""), c.optString("icon", "")))
        }
    }
    return PlateAdminData(o.optInt("logged", 0) != 0, cats, mine, o.optInt("canAdd", 0) != 0)
}

suspend fun savePlate(plateId: Long, cat: Long, title: String, desc: String, type: String) {
    val params = linkedMapOf(
        "cat" to cat.toString(),
        "title" to title.trim(),
        "desc" to desc.trim(),
        "type" to type,
    )
    if (plateId > 0) params["plate_id"] = plateId.toString()
    ApiClient.postWrite("mobile_community_save_plate", params)
}
