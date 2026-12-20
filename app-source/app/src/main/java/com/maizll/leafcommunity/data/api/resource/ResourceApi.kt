package com.maizll.leafcommunity.data.api.resource

import com.maizll.leafcommunity.data.ApiClient
import com.maizll.leafcommunity.data.ApiException
import org.json.JSONObject

data class ResourceDownload(
    val name: String = "",
    val url: String = "",
    val code: String = "",
)

data class ResourceHistoryItem(
    val id: Long,
    val title: String,
    val cover: String,
    val version: String,
    val platform: String,
    val time: String,
)

/** 自有特色：资源模板相关接口（下载计数 / 我的下载记录）。 */
object ResourceApi {
    const val ACTION_DOWNLOAD = "mobile_community_resource_download"
    const val ACTION_DOWNLOADS = "mobile_community_get_resource_downloads"

    suspend fun download(postId: Long, index: Int): ResourceDownload {
        val env = ApiClient.post(
            ACTION_DOWNLOAD,
            mapOf("id" to postId.toString(), "index" to index.toString()),
        )
        val o = env.data.firstOrNull() ?: throw ApiException("下载链接不存在", 404)
        return ResourceDownload(
            name = o.optString("name", "下载"),
            url = o.optString("url", ""),
            code = o.optString("code", ""),
        )
    }

    suspend fun downloads(): List<ResourceHistoryItem> {
        val env = ApiClient.post(ACTION_DOWNLOADS, emptyMap())
        val o = env.data.firstOrNull() ?: return emptyList()
        val arr = o.optJSONArray("items") ?: return emptyList()
        val out = ArrayList<ResourceHistoryItem>()
        for (i in 0 until arr.length()) {
            val it = arr.optJSONObject(i) ?: continue
            out += ResourceHistoryItem(
                id = it.optLong("id", 0L),
                title = it.optString("title", ""),
                cover = it.optString("cover", ""),
                version = it.optString("version", ""),
                platform = it.optString("platform", ""),
                time = it.optString("time", ""),
            )
        }
        return out
    }
}

@Suppress("unused")
private fun JSONObject.optStringOrEmpty(key: String): String =
    if (isNull(key)) "" else optString(key, "")
