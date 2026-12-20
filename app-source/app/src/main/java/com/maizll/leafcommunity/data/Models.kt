package com.maizll.leafcommunity.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * 列表项，字段与插件 mobile_community_get_list 返回的 JSON 对齐。
 * 用 data class + 宽容解析：缺字段、null、类型漂移都不至于崩。
 */
data class PostItem(
    val id: Long,
    val type: String,
    val title: String,
    val url: String,
    val desc: String,
    val thumb: String,
    val cover: String,
    val avatar: String,
    val user: String,
    val cat: String,
    val time: String,
    val views: Int,
    val likes: Int,
    val comments: Int,
    val pay: Int,
    val price: String,
    val vip: Int,
    val topic: String,
    val plateName: String,
    /** 帖子图片列表（按接口顺序，过滤空值）；列表卡片用于兜底张数判断 */
    val images: List<String> = emptyList(),
    /** 图片张数：接口 imgCount 优先，缺失/≤0 时退回 images.size */
    val imgCount: Int = 0,
    /** 视频地址（接口当前返回 null；兼容字符串 / 对象 {url,src,file} / 数组首项），无视频为空串 */
    val video: String = "",
    /** 是否置顶（接口 is_top：0/1，兼容布尔与字符串） */
    val isTop: Boolean = false,
    /** 是否公告（接口 is_notice：0/1，兼容布尔与字符串） */
    val isNotice: Boolean = false,
    /** 作者等级（接口 lv_num），0 表示无等级不展示 */
    val lvNum: Int = 0,
    /** 自有特色：资源帖标记与资源摘要（列表卡片徽标用） */
    val isResource: Boolean = false,
    val resourceVersion: String = "",
    val resourcePlatform: String = "",
    val resourceType: String = "",
    /** 子比视频剧集（featured_video + featured_video_episode）；普通视频为空。 */
    val episodes: List<VideoEpisode> = emptyList(),
) {
    /** 列表卡片优先用 cover，退回 thumb */
    val imageUrl: String get() = cover.ifBlank { thumb }

    companion object {
        fun fromJson(o: JSONObject): PostItem {
            val images = o.optJSONArray("images")?.let { arr ->
                buildList {
                    for (i in 0 until arr.length()) {
                        val url = jsonText(arr.opt(i))
                        if (url.isNotBlank()) add(url)
                    }
                }
            } ?: emptyList()
            val rawImgCount = o.optInt("imgCount", 0)
            return PostItem(
                id = o.optLong("id", 0L),
                type = o.optString("type", ""),
                title = o.optString("title", ""),
                url = o.optString("url", ""),
                desc = o.optString("desc", ""),
                thumb = o.optString("thumb", ""),
                cover = o.optString("cover", ""),
                avatar = o.optString("avatar", ""),
                user = o.optString("user", ""),
                cat = o.optString("cat", ""),
                time = o.optString("time", ""),
                views = o.optInt("views", 0),
                likes = o.optInt("likes", 0),
                comments = o.optInt("comments", 0),
                pay = o.optInt("pay", 0),
                price = o.optString("price", ""),
                vip = o.optInt("vip", 0),
                topic = o.optString("topic", ""),
                plateName = o.optString("plate_name", ""),
                images = images,
                imgCount = if (rawImgCount > 0) rawImgCount else images.size,
                video = jsonText(o.opt("video")),
                isTop = jsonFlag(o.opt("is_top")),
                isNotice = jsonFlag(o.opt("is_notice")),
                lvNum = o.optInt("lv_num", 0).coerceAtLeast(0),
                isResource = o.optInt("is_resource", 0) != 0 || o.optJSONObject("resource") != null,
                resourceVersion = o.optJSONObject("resource")?.optString("version", "").orEmpty(),
                resourcePlatform = o.optJSONObject("resource")?.optString("platform", "").orEmpty(),
                resourceType = o.optJSONObject("resource")?.optString("type", "").orEmpty(),
                episodes = o.optJSONArray("episodes")?.let { arr ->
                    (0 until arr.length()).mapNotNull { i ->
                        val e = arr.optJSONObject(i) ?: return@mapNotNull null
                        val u = e.optString("url", "")
                        if (u.isBlank()) null else VideoEpisode(
                            index = e.optInt("index", i + 1),
                            title = e.optString("title", "第${i + 1}集"),
                            url = u,
                        )
                    }
                } ?: emptyList(),
            )
        }
    }
}

data class VideoEpisode(val index: Int = 1, val title: String = "", val url: String = "")

/**
 * 宽容取文本：null / JSON null → ""；对象取 url/src/file/video 里第一个非空字段；
 * 数组取首项；数字布尔转字符串。任何类型漂移都不抛出。
 */
private fun jsonText(value: Any?): String = when (value) {
    null, JSONObject.NULL -> ""
    is String -> value.trim()
    is JSONObject -> listOf("url", "src", "file", "video")
        .asSequence()
        .map { key -> if (value.isNull(key)) null else value.opt(key) }
        .map { v -> jsonText(v) }
        .firstOrNull { it.isNotBlank() } ?: ""
    is JSONArray -> if (value.length() > 0) jsonText(value.opt(0)) else ""
    else -> value.toString().trim()
}

/** 宽容取开关：支持 true/false、0/1、数字与字符串 "1"/"true"/"yes"。 */
private fun jsonFlag(value: Any?): Boolean = when (value) {
    null, JSONObject.NULL -> false
    is Boolean -> value
    is Number -> value.toInt() != 0
    is String -> value.trim().let { it == "1" || it.equals("true", ignoreCase = true) || it.equals("yes", ignoreCase = true) }
    else -> false
}

/** 统一响应信封：{code,msg,data,has_more,total} */
data class ApiEnvelope(
    val code: Int,
    val msg: String,
    val data: List<JSONObject>,
    val hasMore: Boolean,
    val total: Int,
)

/** 帖子详情（阶段 0 只透传 JSON，字段留给阶段 1 的阅读页） */
data class PostDetail(
    val id: Long,
    val raw: JSONObject,
)
