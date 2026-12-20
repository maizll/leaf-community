package com.maizll.leafcommunity.data.api.reader

import com.maizll.leafcommunity.data.ApiClient
import com.maizll.leafcommunity.data.ApiException
import com.maizll.leafcommunity.data.PostItem
import org.json.JSONObject

/**
 * 阅读页（帖子详情）接口层。
 *
 * action 与参数均逐条核对过：
 *  - mobile-community/js/mcm.js 的 ACTIONS / openReader / renderReaderComments / apiWrite 调用点
 *  - mobile-community-panel/includes/class-mcp-ajax.php 的 get_post / get_comments /
 *    add_comment / del_comment / like_post / favorite_post / get_cats
 *
 * 读接口（get_post / get_comments / get_cats）游客可读，走 [ApiClient.post]；
 * 写接口（add_comment / del_comment / like_post / favorite_post）走 [ApiClient.postWrite]，
 * 自动附带 _mcp_nonce 并在失效时重试一次。
 */
data class VoteUpdate(
    val counts: List<Int>,
    val all: Int,
    val users: Int,
    val mineIndices: List<Int>,
    val alreadyVoted: Boolean,
    val msg: String,
)

object ReaderApi {

    const val ACTION_GET_POST = "mobile_community_get_post"
    const val ACTION_GET_COMMENTS = "mobile_community_get_comments"
    const val ACTION_ADD_COMMENT = "mobile_community_add_comment"
    const val ACTION_DEL_COMMENT = "mobile_community_del_comment"
    const val ACTION_LIKE_POST = "mobile_community_like_post"
    const val ACTION_LIKE_COMMENT = "mobile_community_like_comment"
    const val ACTION_SCORE_POST = "mobile_community_score_post"
    const val ACTION_REPORT_REASONS = "mobile_community_report_reasons"
    const val ACTION_SUBMIT_REPORT = "mobile_community_submit_report"
    const val ACTION_FAVORITE_POST = "mobile_community_favorite_post"
    const val ACTION_GET_CATS = "mobile_community_get_cats"
    const val ACTION_SUBMIT_VOTE = "mobile_community_submit_vote"
    const val ACTION_ADOPT_ANSWER = "mobile_community_adopt_answer"

    /** 帖子详情：POST id=帖子ID；返回 data 为单个帖子对象。 */
    suspend fun getPost(id: Long): ReaderPost {
        val env = ApiClient.post(
            ACTION_GET_POST,
            mapOf("id" to id.toString()),
        )
        val obj = env.data.firstOrNull() ?: throw ApiException("帖子详情为空")
        return ReaderPost.fromJson(obj)
    }

    /**
     * 评论列表：POST id=帖子ID，number=条数（后端限制 5..50，默认 30）。
     * 返回 data: {items: [...], total: int}。
     */
    suspend fun getComments(id: Long, number: Int = 30, corderby: String = "", page: Int = 1): CommentPage {
        val params = linkedMapOf(
            "id" to id.toString(),
            "number" to number.coerceIn(5, 50).toString(),
            "page" to page.coerceAtLeast(1).toString(),
        )
        if (corderby.isNotBlank()) params["corderby"] = corderby
        val env = ApiClient.post(ACTION_GET_COMMENTS, params)
        val obj = env.data.firstOrNull() ?: return CommentPage()
        val arr = obj.optJSONArray("items")
        val items = if (arr == null) {
            emptyList()
        } else {
            (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.let { o ->
                    runCatching { ReaderComment.fromJson(o) }.getOrNull()
                }
            }
        }
        return CommentPage(
            items = items,
            total = obj.optInt("total", items.size),
            hasMore = obj.optBool("hasMore", false),
        )
    }

    /**
     * 发表评论（写接口，需登录）：POST id=帖子ID，content=正文，content 已由后端 wp_kses 过滤；
     * parent=父评论 ID（0 表示直接评论帖子）。返回 data: {posted, comments}。
     */
    suspend fun addComment(id: Long, content: String, parent: Long = 0L): AddCommentResult {
        val env = ApiClient.postWrite(
            ACTION_ADD_COMMENT,
            mapOf(
                "id" to id.toString(),
                "content" to content,
                "parent" to parent.toString(),
            ),
        )
        val obj = env.data.firstOrNull()
        return AddCommentResult(
            posted = obj?.optBool("posted", true) ?: true,
            comments = obj?.optInt("comments", -1) ?: -1,
        )
    }

    /** 删除评论（写接口，需登录 + 有权限）：POST comment_id=评论ID。 */
    suspend fun delComment(commentId: Long) {
        ApiClient.postWrite(
            ACTION_DEL_COMMENT,
            mapOf("comment_id" to commentId.toString()),
        )
    }

    /** 论坛帖管理：精华/置顶（主题 posts_essence_set / posts_topping_set 权限）。 */
    suspend fun moderatePost(id: Long, act: String, cancel: Boolean): String {
        val params = linkedMapOf<String, String>()
        params["id"] = id.toString()
        params["act"] = act
        if (cancel) params["cancel"] = "1"
        val env = ApiClient.postWrite("mobile_community_post_moderate", params)
        return env.data.firstOrNull()?.optString("msg", "")?.ifBlank { "操作成功" } ?: "操作成功"
    }

    /** 专题列表（主题 topics 分类法）。 */
    suspend fun getTopics(): List<TopicInfo> {
        val env = ApiClient.post("mobile_community_get_topics", emptyMap())
        return env.data.mapNotNull { o ->
            runCatching {
                TopicInfo(
                    id = o.optLong("id", 0),
                    name = o.optString("name", ""),
                    count = o.optInt("count", 0),
                    desc = o.optString("desc", ""),
                    taxonomy = o.optString("taxonomy", "topics"),
                )
            }.getOrNull()
        }.filter { it.name.isNotBlank() }
    }

    /** 专题下文章列表（get_list type=post topic=专题ID）。 */
    suspend fun getTopicPosts(topicId: Long, page: Int): TopicPostPage {
        val env = ApiClient.post(
            "mobile_community_get_list",
            mapOf("type" to "post", "topic" to topicId.toString(), "page" to page.toString()),
        )
        val items = env.data.mapNotNull { runCatching { PostItem.fromJson(it) }.getOrNull() }
        return TopicPostPage(items = items, hasMore = env.hasMore, total = env.total)
    }

    /** 点赞/取消点赞（写接口，需登录，切换式）：POST id=帖子ID；返回 liked / count。 */
    suspend fun likePost(id: Long): LikeResult {
        val env = ApiClient.postWrite(
            ACTION_LIKE_POST,
            mapOf("id" to id.toString()),
        )
        val obj = env.data.firstOrNull() ?: throw ApiException("点赞响应为空")
        val count = obj.optInt("count", obj.optInt("likes", 0))
        return LikeResult(
            liked = obj.optBool("liked", false),
            count = count,
        )
    }

    /** 评论点赞/取消（写接口，需登录，切换式）：POST id=评论ID；返回 liked / count。 */
    suspend fun likeComment(id: Long): LikeResult {
        val env = ApiClient.postWrite(
            ACTION_LIKE_COMMENT,
            mapOf("id" to id.toString()),
        )
        val obj = env.data.firstOrNull() ?: throw ApiException("点赞响应为空")
        return LikeResult(
            liked = obj.optBool("liked", false),
            count = obj.optInt("count", 0),
        )
    }

    /** 收藏/取消收藏（写接口，需登录，切换式）：POST id=帖子ID；返回 faved / count。 */
    suspend fun favoritePost(id: Long): FavoriteResult {
        val env = ApiClient.postWrite(
            ACTION_FAVORITE_POST,
            mapOf("id" to id.toString()),
        )
        val obj = env.data.firstOrNull() ?: throw ApiException("收藏响应为空")
        val count = obj.optInt("count", obj.optInt("favorites", obj.optInt("favorite", 0)))
        return FavoriteResult(
            faved = obj.optBool("faved", false),
            count = count,
        )
    }

    /**
     * 文章分类表：POST 无参数（游客可读），data 为 [{id, name, count}]。
     * get_post 只返回 cat_id 不返回分类名，阅读页用它把 cat_id 解析成分类型胶囊。
     */
    suspend fun getCats(): Map<Long, String> {
        val env = ApiClient.post(ACTION_GET_CATS)
        return env.data.mapNotNull { o: JSONObject ->
            val cid = o.optLong("id", 0L)
            val name = o.optString("name", "")
            if (cid > 0L && name.isNotBlank()) cid to name else null
        }.toMap()
    }

    /** 内容评分（顶/踩）：dir = "up" | "down"；返回 mine / total（受限时缺失）/ limited / msg。 */
    suspend fun scorePost(id: Long, dir: String): ScoreResult {
        val env = ApiClient.postWrite(ACTION_SCORE_POST, mapOf("id" to id.toString(), "dir" to dir))
        val obj = env.data.firstOrNull() ?: throw ApiException("评分响应为空")
        return ScoreResult(
            mine = obj.optInt("mine", 0),
            total = if (obj.has("total")) obj.optInt("total", 0) else null,
            limited = obj.optInt("limited", 0) != 0,
            msg = obj.optString("msg", ""),
        )
    }

    /** 举报原因列表（公开接口）：data.reasons[]，来自主题「举报预设原因」。 */
    suspend fun reportReasons(): List<String> {
        val env = ApiClient.post(ACTION_REPORT_REASONS, emptyMap())
        val obj = env.data.firstOrNull() ?: return emptyList()
        val arr = obj.optJSONArray("reasons") ?: return emptyList()
        val out = ArrayList<String>(arr.length())
        for (i in 0 until arr.length()) {
            val v = arr.optString(i, "")
            if (v.isNotBlank()) out.add(v)
        }
        return out
    }

    /** 提交举报（写接口）：post_id 由服务端找被举报作者；reason 必填，desc 选填。 */
    suspend fun submitReport(postId: Long, reason: String, desc: String = "") {
        val params = mutableMapOf("post_id" to postId.toString(), "reason" to reason)
        if (desc.isNotBlank()) params["desc"] = desc
        ApiClient.postWrite(ACTION_SUBMIT_REPORT, params)
    }

    /** 分享长图数据（公开接口）：标题/封面/链接/二维码base64/站点/摘要/作者。 */
    suspend fun getPoster(id: Long): PosterInfo {
        val env = ApiClient.post("mobile_community_get_poster", mapOf("id" to id.toString()))
        val o = env.data.firstOrNull() ?: throw ApiException("海报数据为空")
        return PosterInfo(
            title = o.optString("title", ""),
            cover = o.optString("cover", ""),
            url = o.optString("url", ""),
            qrcode = o.optString("qrcode", ""),
            site = o.optString("site", ""),
            desc = o.optString("desc", ""),
            author = o.optString("author", ""),
        )
    }

    /** 提交投票（单选/多选/双选 PK）；返回最新票数与已投选项（用于刷新本地投票卡片）。 */
    suspend fun submitVote(postId: Long, voted: List<Int>): VoteUpdate {
        val params = LinkedHashMap<String, String>()
        params["id"] = postId.toString()
        voted.forEachIndexed { i, v -> params["voted[$i]"] = v.toString() }
        val env = ApiClient.postWrite(ACTION_SUBMIT_VOTE, params)
        val root = env.data.firstOrNull() ?: throw ApiException("投票失败")
        val data = root.optJSONObject("data") ?: root
        val counts = ArrayList<Int>()
        val co = data.optJSONObject("counts")
        val options = data.optJSONObject("counts")?.keys()?.asSequence()?.toList().orEmpty()
        // 票数按 key 数字顺序取（0..n-1），由调用方按自身选项数量截取
        val size = (options.mapNotNull { it.toIntOrNull() }.maxOrNull() ?: -1) + 1
        for (i in 0 until size) counts += co?.optInt(i.toString(), 0) ?: 0
        val mineIdx = ArrayList<Int>()
        root.optJSONArray("mine")?.let { arr ->
            for (i in 0 until arr.length()) mineIdx += arr.optInt(i, -1)
        }
        return VoteUpdate(
            counts = counts,
            all = data.optInt("all", counts.sum()),
            users = data.optInt("users", 0),
            mineIndices = mineIdx,
            alreadyVoted = root.optInt("voted", 0) == 0,
            msg = root.optString("msg", ""),
        )
    }

    /** 问答帖采纳回答（主题权限矩阵决定谁可以采纳）。 */
    suspend fun adoptAnswer(commentId: Long): String {
        val env = ApiClient.postWrite(
            ACTION_ADOPT_ANSWER,
            mapOf("comment_id" to commentId.toString()),
        )
        val o = env.data.firstOrNull()
        return o?.optString("msg", "")?.ifBlank { "已采纳" } ?: "已采纳"
    }

}
