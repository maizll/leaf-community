package com.maizll.leafcommunity.data.api.reader

import com.maizll.leafcommunity.data.VideoEpisode

import org.json.JSONObject

/**
 * 后端部分布尔字段以 0/1 数字下发（can_edit / mine / adopted / essence ...），
 * org.json.JSONObject.optBoolean() 对数字不生效，这里统一兼容 Boolean / Number / String。
 */
internal fun JSONObject.optBool(key: String, default: Boolean = false): Boolean {
    val v = opt(key) ?: return default
    return when (v) {
        is Boolean -> v
        is Number -> v.toInt() != 0
        is String -> v == "1" || v.equals("true", ignoreCase = true) || v.equals("yes", ignoreCase = true)
        else -> default
    }
}

/**
 * 安全取视频地址：get_post 的 video 可能是 null（无视频）或 {url, poster} 对象（card_video 的返回）。
 * 注意 org.json 的 optString 对 JSON null 会返回字符串 "null"，直接当非空用会在每篇文章上凭空出现播放器。
 */
internal fun JSONObject.optVideoUrl(key: String): String {
    val v = opt(key)
    return when (v) {
        null, JSONObject.NULL -> ""
        is JSONObject -> listOf("url", "src", "file", "video")
            .asSequence()
            .mapNotNull { k -> v.optString(k, "").takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) } }
            .firstOrNull()
            .orEmpty()
        is String -> if (v.equals("null", ignoreCase = true)) "" else v.trim()
        else -> ""
    }
}

/** 安全取字符串：把 JSON null（org.json 的 "null"）归一为空串。 */
internal fun JSONObject.optTextSafe(key: String): String {
    val v = opt(key)
    return when (v) {
        null, JSONObject.NULL -> ""
        is String -> if (v.equals("null", ignoreCase = true)) "" else v
        else -> ""
    }
}

/** 论坛帖专属字段：对应 mobile_community_get_post 的 data.forum。 */
data class ReaderForum(
    val plateId: Long,
    val plateName: String,
    val bbsType: String,
    val essence: Boolean,
    val hasVote: Boolean,
) {
    companion object {
        fun fromJson(o: JSONObject): ReaderForum = ReaderForum(
            plateId = o.optLong("plate_id", 0L),
            plateName = o.optString("plate_name", ""),
            bbsType = o.optString("bbs_type", ""),
            essence = o.optBool("essence", false),
            hasVote = o.optJSONObject("vote") != null,
        )
    }
}

/**
 * 帖子详情，字段对齐 class-mcp-ajax.php::get_post() 的 data。
 * 仅映射阅读页需要展示的字段；[raw] 保留原始 JSON 以备后续扩展。
 */
/** 自有特色：资源模板（帖子详情 resource 对象）。 */
data class ResourceLink(val name: String = "", val url: String = "", val code: String = "")

data class ResourceInfo(
    val version: String = "",
    val platform: String = "",
    val size: String = "",
    val type: String = "",
    val changelog: String = "",
    val links: List<ResourceLink> = emptyList(),
    val locked: Boolean = false,
    val downloadCount: Int = 0,
) {
    companion object {
        fun fromJson(o: JSONObject): ResourceInfo {
            val links = ArrayList<ResourceLink>()
            o.optJSONArray("links")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val lo = arr.optJSONObject(i) ?: continue
                    val url = lo.optString("url", "")
                    if (url.isBlank()) continue
                    links += ResourceLink(
                        name = lo.optString("name", "下载").ifBlank { "下载" },
                        url = url,
                        code = lo.optString("code", ""),
                    )
                }
            }
            return ResourceInfo(
                version = o.optString("version", ""),
                platform = o.optString("platform", ""),
                size = o.optString("size", ""),
                type = o.optString("type", ""),
                changelog = o.optString("changelog", ""),
                links = links,
                locked = o.optInt("locked", 0) != 0,
                downloadCount = o.optInt("download_count", 0),
            )
        }
    }
}

/** 投票数据（get_post.vote）：选项/类型/票数/总参与人数/当前用户是否已投。 */
data class ReaderVote(
    val title: String = "",
    /** single | multiple | pk */
    val type: String = "single",
    val options: List<String> = emptyList(),
    val counts: List<Int> = emptyList(),
    val all: Int = 0,
    val users: Int = 0,
    val mine: Boolean = false,
) {
    companion object {
        fun fromJson(o: JSONObject): ReaderVote {
            val options = ArrayList<String>()
            o.optJSONArray("options")?.let { arr ->
                for (i in 0 until arr.length()) options += arr.optString(i, "")
            }
            val counts = ArrayList<Int>()
            val co = o.optJSONObject("counts")
            options.indices.forEach { i -> counts += co?.optInt(i.toString(), 0) ?: 0 }
            val mineRaw = o.opt("mine")
            val mine = when (mineRaw) {
                is Boolean -> mineRaw
                is Number -> mineRaw.toInt() != 0
                is String -> mineRaw == "1" || mineRaw.equals("true", ignoreCase = true)
                else -> false
            }
            return ReaderVote(
                title = o.optString("title", ""),
                type = o.optString("type", "single").ifBlank { "single" },
                options = options,
                counts = counts,
                all = o.optInt("all", 0),
                users = o.optInt("users", 0),
                mine = mine,
            )
        }
    }
}

data class ReaderPost(
    val id: Long,
    val type: String,
    val title: String,
    val url: String,
    val authorId: Long,
    val user: String,
    val avatar: String,
    val lv: Int,
    val time: String,
    val views: Int,
    val likes: Int,
    val fav: Int,
    val cover: String,
    val comments: Int,
    val content: String,
    val canEdit: Boolean,
    val canEssence: Boolean = false,
    val canTopping: Boolean = false,
    val isEssence: Boolean = false,
    val isTopping: Boolean = false,
    val canLock: Boolean = false,
    val isLocked: Boolean = false,
    val videoUrl: String = "",
    /** 连续剧/短剧剧集（Gutenberg 剧集模块或主题 meta）。 */
    val episodes: List<VideoEpisode> = emptyList(),
    val authorAuth: Boolean = false,
    val copyright: String = "",
    val catId: Long,
    val unlocked: Boolean,
    val forum: ReaderForum?,
    /** 当前登录用户是否已关注作者；旧插件不下发时按未关注（false）。 */
    val following: Boolean,
    val raw: JSONObject,
    /** 作者佩戴的勋章（昵称旁小图标）。 */
    val medalName: String = raw.optJSONObject("medal")?.optString("name", "").orEmpty(),
    val medalIcon: String = raw.optJSONObject("medal")?.optString("icon", "").orEmpty(),
    /** 内容评分总数（子比 score meta，可为负）与当前用户对该内容的评分。 */
    val score: Int = 0,
    val scoreMine: Int = 0,
    /** 文章附件（主题附件 meta，get_post.attachments[]）。 */
    val attachments: List<ReaderAttachment> = emptyList(),
    /** 投票（论坛投票帖）；非投票帖为 null。 */
    val vote: ReaderVote? = null,
    /** 自有特色：资源信息（版本/平台/下载方式等），非资源帖为 null。 */
    val resource: ResourceInfo? = null,
) {
    val isShop: Boolean get() = type == "shop_product"

    companion object {
        fun fromJson(o: JSONObject): ReaderPost = ReaderPost(
            id = o.optLong("id", 0L),
            type = o.optString("type", "post"),
            title = o.optString("title", ""),
            url = o.optString("url", ""),
            authorId = o.optLong("author_id", 0L),
            user = o.optString("user", ""),
            avatar = o.optString("avatar", ""),
            lv = o.optInt("lv", 1),
            time = o.optString("time", ""),
            views = o.optInt("views", 0),
            likes = o.optInt("likes", o.optInt("like", 0)),
            fav = o.optInt("fav", o.optInt("favorite", 0)),
            cover = o.optString("cover", ""),
            comments = o.optInt("comments", 0),
            content = o.optString("content", ""),
            canEdit = o.optBool("can_edit", false),
            canEssence = o.optInt("can_essence", 0) != 0,
            canTopping = o.optInt("can_topping", 0) != 0,
            isEssence = o.optInt("is_essence", 0) != 0,
            isTopping = o.optInt("is_topping", 0) != 0,
            canLock = o.optInt("can_lock", 0) != 0,
            isLocked = o.optInt("is_locked", 0) != 0,
            videoUrl = o.optVideoUrl("video"),
            episodes = o.optJSONArray("episodes")?.let { arr ->
                (0 until arr.length()).mapNotNull { i ->
                    val e = arr.optJSONObject(i) ?: return@mapNotNull null
                    val u = e.optTextSafe("url")
                    if (u.isBlank()) null else VideoEpisode(
                        index = e.optInt("index", i + 1),
                        title = e.optTextSafe("title").ifBlank { "第${i + 1}集" },
                        url = u,
                    )
                }
            } ?: emptyList(),
            authorAuth = o.optInt("author_auth", 0) != 0,
            copyright = o.optString("copyright", ""),
            catId = o.optLong("cat_id", 0L),
            unlocked = o.optInt("unlocked", 1) != 0,
            forum = o.optJSONObject("forum")?.let { f ->
                runCatching { ReaderForum.fromJson(f) }.getOrNull()
            },
            following = o.optBool("following", false),
            raw = o,
            score = o.optInt("score", 0),
            scoreMine = o.optInt("score_mine", 0),
            attachments = o.optJSONArray("attachments")?.let { arr ->
                (0 until arr.length()).mapNotNull { i ->
                    val a = arr.optJSONObject(i) ?: return@mapNotNull null
                    val url = a.optString("url", "")
                    if (url.isBlank()) null else ReaderAttachment(
                        id = a.optLong("id", 0L),
                        name = a.optString("name", "").ifBlank { "附件" },
                        size = a.optString("size", ""),
                        url = url,
                    )
                }
            } ?: emptyList(),
            resource = o.optJSONObject("resource")?.let { runCatching { ResourceInfo.fromJson(it) }.getOrNull() },
            vote = o.optJSONObject("vote")?.let { runCatching { ReaderVote.fromJson(it) }.getOrNull() },
        )
    }
}

/** 文章附件：id / 名称 / 大小文案 / 下载地址（带主题下载 nonce 的 admin-ajax 链接）。 */
data class ReaderAttachment(
    val id: Long,
    val name: String,
    val size: String,
    val url: String,
)

/** 评论项，对应 mobile_community_get_comments 的 data.items[]。 */
data class ReaderComment(
    val id: Long,
    val parent: Long,
    val mine: Boolean,
    val user: String,
    val avatar: String,
    val content: String,
    val time: String,
    val adopted: Boolean,
    val canAdopt: Boolean,
    /** 评论人佩戴的勋章（昵称旁小图标）。 */
    val medalName: String = "",
    val medalIcon: String = "",
    /** 评论人是否为帖子作者（显示「作者」标识）。 */
    val isAuthor: Boolean = false,
    /** 评论点赞数与当前用户是否已赞。 */
    val likes: Int = 0,
    val liked: Boolean = false,
    /** 是否置顶评论（子比 comment meta topping）。 */
    val topping: Boolean = false,
) {
    companion object {
        fun fromJson(o: JSONObject): ReaderComment = ReaderComment(
            id = o.optLong("id", 0L),
            parent = o.optLong("parent", 0L),
            mine = o.optBool("mine", false),
            user = o.optString("user", ""),
            avatar = o.optString("avatar", ""),
            content = o.optString("content", ""),
            time = o.optString("time", ""),
            adopted = o.optBool("adopted", false),
            canAdopt = o.optBool("canAdopt", false),
            medalName = o.optJSONObject("medal")?.optString("name", "").orEmpty(),
            medalIcon = o.optJSONObject("medal")?.optString("icon", "").orEmpty(),
            isAuthor = o.optBool("isAuthor", false),
            likes = o.optInt("likes", 0),
            liked = o.optBool("liked", false),
            topping = o.optBool("topping", false),
        )
    }
}

data class CommentPage(
    val items: List<ReaderComment> = emptyList(),
    val total: Int = 0,
    /** 是否还有下一页（旧插件不下发时按 false，仅展示首批评论）。 */
    val hasMore: Boolean = false,
)

/** mobile_community_like_post 返回 data: {liked: bool, count: int} */
data class LikeResult(
    val liked: Boolean,
    val count: Int,
)

/** mobile_community_favorite_post 返回 data: {faved: bool, count: int} */
data class FavoriteResult(
    val faved: Boolean,
    val count: Int,
)

/** mobile_community_add_comment 返回 data: {posted: true, comments: int} */
data class AddCommentResult(
    val posted: Boolean,
    val comments: Int,
)

/** 内容评分结果（score_post）：mine=当前用户对该内容的评分；受限时服务端不下发 total。 */
data class ScoreResult(
    val mine: Int,
    val total: Int?,
    val limited: Boolean,
    val msg: String,
)

/** 分享长图数据（get_poster）。qrcode 为主题生成的二维码 base64（可能带 data: 前缀）。 */
data class PosterInfo(
    val title: String,
    val cover: String,
    val url: String,
    val qrcode: String,
    val site: String,
    val desc: String,
    val author: String,
)


data class TopicInfo(
    val id: Long = 0,
    val name: String = "",
    val count: Int = 0,
    val desc: String = "",
    val taxonomy: String = "topics",
)


data class TopicPostPage(
    val items: List<com.maizll.leafcommunity.data.PostItem> = emptyList(),
    val hasMore: Boolean = false,
    val total: Int = 0,
)
