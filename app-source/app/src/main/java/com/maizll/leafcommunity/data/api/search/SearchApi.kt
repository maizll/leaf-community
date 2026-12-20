package com.maizll.leafcommunity.data.api.search

import com.maizll.leafcommunity.data.ApiClient
import com.maizll.leafcommunity.data.ApiEnvelope
import com.maizll.leafcommunity.data.ApiException
import com.maizll.leafcommunity.data.PostItem
import org.json.JSONObject

/** 一页搜索结果 / 作者作品（get_list 的 data / has_more / total 映射）。 */
data class SearchPostPage(
    val items: List<PostItem>,
    val hasMore: Boolean,
    val total: Int,
)

/**
 * 作者公开资料（mobile_community_get_user 的 data）。
 *
 * 后端字段：logged / isSelf / id / name / avatar / lv / uid / likes / follow / fans / bg / works。
 * bio 优先取接口可能下发的 bio/desc/description/signature 扩展字段；
 * 当前后端 get_user 不返回签名，AuthorViewModel 再以 get_user_profile 的「签名」行补齐。
 */
data class AuthorProfile(
    val id: Long,
    val name: String,
    val avatar: String,
    val bio: String,
    /** 登录名（后端字段 uid，字符串；数字 ID 是 id），页面用于显示落叶号。 */
    val login: String,
    val lv: Int,
    val likes: Int,
    val follow: Int,
    val fans: Int,
    val bg: String,
    val works: Int,
    val isSelf: Boolean,
    /** 当前登录用户是否已关注该作者；旧插件不下发时按未关注（false）。 */
    val following: Boolean = false,
    /** 佩戴的勋章名称 / 图标（插件 get_user 的 medal 字段；旧插件无此字段时为空）。 */
    val medalName: String = "",
    val medalIcon: String = "",
)

/**
 * 搜索页 / 作者页读接口。
 *
 * 参数逐条对照 `mobile-community/js/mcm.js` 与
 * `mobile-community-panel/includes/class-mcp-ajax.php`：
 *  - 搜索结果：`get_list`，`type=all`、`tax=''`、`s=关键词`、`per_page=10`（openSearchResults）
 *  - 热门搜索：`hot_search`，无业务参数，回包 `data.words`（openSearchModal）
 *  - 作者资料：`get_user`，`uid=数字ID`（openAuthorPage）
 *  - 作者作品：`get_list`，`type=post`、`tax=user:<数字ID>`、`per_page=10`（openAuthorPage）
 *  - 作者签名：`get_user_profile`，`id=数字ID`，回包 `data.rows[{label,value}]`（openUserCard）
 *
 * 全部是游客可读接口，走 [ApiClient.post]；本包不涉及写操作。
 */
object SearchApi {

    const val ACTION_GET_LIST = "mobile_community_get_list"
    const val ACTION_HOT_SEARCH = "mobile_community_hot_search"
    const val ACTION_GET_USER = "mobile_community_get_user"
    const val ACTION_GET_USER_PROFILE = "mobile_community_get_user_profile"

    /** H5 搜索结果每页 10 条。 */
    const val SEARCH_PER_PAGE = 10

    /** H5 作者主页每页 10 条。 */
    const val AUTHOR_WORKS_PER_PAGE = 10

    private val SIGNATURE_LABELS = setOf("签名", "个人简介", "简介")

    /**
     * 站内搜索：action=mobile_community_get_list。
     * H5 openSearchResults 传 `{ page, per_page: 10, type: 'all', tax: '', s: kw }`。
     */
    suspend fun search(
        keyword: String,
        page: Int,
        perPage: Int = SEARCH_PER_PAGE,
    ): SearchPostPage {
        val kw = keyword.trim()
        if (kw.isEmpty()) return SearchPostPage(emptyList(), false, 0)
        val params = linkedMapOf(
            "page" to page.coerceAtLeast(1).toString(),
            "per_page" to perPage.coerceIn(4, 40).toString(),
            "type" to "all",
            "tax" to "",
            "s" to kw,
        )
        return ApiClient.post(ACTION_GET_LIST, params).toPostPage()
    }

    /**
     * 热门搜索词：action=mobile_community_hot_search（无业务参数）。
     * 后端取主题 search_keywords，最多 12 个，回包 `data.words`。
     */
    suspend fun getHotSearch(): List<String> {
        val env = ApiClient.post(ACTION_HOT_SEARCH, emptyMap())
        val data = env.data.firstOrNull() ?: return emptyList()
        val arr = data.optJSONArray("words") ?: return emptyList()
        val words = LinkedHashSet<String>()
        for (i in 0 until arr.length()) {
            val value = arr.opt(i)
            val word = when (value) {
                is String -> value
                is JSONObject -> value.optString("text", "").ifBlank { value.optString("s", "") }
                else -> ""
            }.trim()
            if (word.isNotEmpty()) words.add(word)
        }
        return words.toList()
    }

    /**
     * 作者公开资料：action=mobile_community_get_user，uid=数字 ID。
     * 后端对不存在的用户返回 code=404。
     */
    suspend fun getAuthor(uid: Long): AuthorProfile {
        val env = ApiClient.post(ACTION_GET_USER, mapOf("uid" to uid.toString()))
        val o = env.data.firstOrNull() ?: throw ApiException("用户不存在", 404)
        if (o.optLong("id", 0L) <= 0L) throw ApiException("用户不存在", 404)
        return parseAuthor(o)
    }

    /**
     * 作者签名：action=mobile_community_get_user_profile，id=数字 ID。
     * 后端把用户签名放在 rows 中 label=「签名」的项；这里只读取签名，其余资料卡字段不用。
     * 找不到签名时返回空串，由页面展示默认简介。
     */
    suspend fun getAuthorSignature(uid: Long): String {
        val env = ApiClient.post(ACTION_GET_USER_PROFILE, mapOf("id" to uid.toString()))
        val o = env.data.firstOrNull() ?: return ""
        optText(o, "bio").takeIf { it.isNotEmpty() }?.let { return it }
        optText(o, "desc").takeIf { it.isNotEmpty() }?.let { return it }
        val rows = o.optJSONArray("rows") ?: return ""
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            if (row.optString("label", "").trim() !in SIGNATURE_LABELS) continue
            val value = row.optString("value", "").trim()
            if (value.isNotEmpty()) return value
        }
        return ""
    }

    /**
     * 作者作品列表：action=mobile_community_get_list，type=post，tax=user:<数字 ID>。
     * 与 H5 openAuthorPage 的 ListController 请求一致（page/per_page=10/type=post/tax）。
     * 后端 get_list 识别 `user:<ID>` 并设置 author__in，真实按作者过滤。
     */
    suspend fun getAuthorWorks(
        uid: Long,
        page: Int,
        perPage: Int = AUTHOR_WORKS_PER_PAGE,
        type: String = "post",
        sort: String = "latest",
    ): SearchPostPage {
        val params = linkedMapOf(
            "page" to page.coerceAtLeast(1).toString(),
            "per_page" to perPage.coerceIn(4, 40).toString(),
            "type" to type.ifBlank { "post" },
            "tax" to "user:$uid",
        )
        if (sort.isNotBlank() && sort != "latest") params["sort"] = sort
        return ApiClient.post(ACTION_GET_LIST, params).toPostPage()
    }

    private fun ApiEnvelope.toPostPage(): SearchPostPage {
        val items = data.mapNotNull { obj ->
            runCatching { PostItem.fromJson(obj) }.getOrNull()?.takeIf { it.id > 0L }
        }
        return SearchPostPage(items = items, hasMore = hasMore, total = total)
    }

    private fun parseAuthor(o: JSONObject): AuthorProfile {
        val bio = sequenceOf("bio", "desc", "description", "signature")
            .map { optText(o, it) }
            .firstOrNull { it.isNotEmpty() }
            .orEmpty()
        return AuthorProfile(
            id = o.optLong("id", 0L),
            name = o.optString("name", ""),
            avatar = o.optString("avatar", ""),
            bio = bio,
            login = o.optString("uid", ""),
            lv = o.optInt("lv", 1),
            likes = o.optInt("likes", 0),
            follow = o.optInt("follow", 0),
            fans = o.optInt("fans", 0),
            bg = o.optString("bg", ""),
            works = o.optInt("works", 0),
            isSelf = o.optBoolean("isSelf", false),
            following = optBool(o, "following"),
            medalName = o.optJSONObject("medal")?.optString("name", "").orEmpty(),
            medalIcon = o.optJSONObject("medal")?.optString("icon", "").orEmpty(),
        )
    }

    /** 兼容 Boolean / Number（0/1）/ String（"1" / "true"）；缺失或无法识别时回退 false。 */
    private fun optBool(o: JSONObject, key: String): Boolean = when (val v = o.opt(key)) {
        is Boolean -> v
        is Number -> v.toInt() != 0
        is String -> v == "1" || v.equals("true", ignoreCase = true) || v.equals("yes", ignoreCase = true)
        else -> false
    }

    private fun optText(o: JSONObject, key: String): String {
        val value = o.opt(key)
        return if (value == null || value == JSONObject.NULL) "" else value.toString().trim()
    }
}
