package com.maizll.leafcommunity.data.api.publish

import com.maizll.leafcommunity.data.ApiClient
import com.maizll.leafcommunity.data.ApiException
import com.maizll.leafcommunity.data.session.NonceStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/**
 * 发布页接口层。
 *
 * 真实 action（核对 mobile-community/js/mcm.js 的 ACTIONS 与
 * mobile-community-panel/includes/class-mcp-ajax.php）：
 *  - mobile_community_get_publish_meta   读；登录后返回 {types, editorUrls, gutenberg, bbsTypes, hideTypes, topics, tags, pay, user, limits}
 *  - mobile_community_get_cats           读；发布配置拉取失败时的降级（只拿到文章分类）
 *  - mobile_community_upload_image       写；multipart：file / action / _mcp_nonce，返回 {id, url}
 *  - mobile_community_create_post        写；见 [PublishSubmission.toCreateParams]
 *  - mobile_community_update_post        写；id / title / content / cat / attach_id
 *  - mobile_community_save_draft         写；id / title / content / type
 */
object PublishApi {

    const val ACTION_PUBLISH_META = "mobile_community_get_publish_meta"
    const val ACTION_GET_CATS = "mobile_community_get_cats"
    const val ACTION_UPLOAD_IMAGE = "mobile_community_upload_image"
    const val ACTION_CREATE_POST = "mobile_community_create_post"
    const val ACTION_UPDATE_POST = "mobile_community_update_post"
    const val ACTION_SAVE_DRAFT = "mobile_community_save_draft"
    const val ACTION_GET_POST_EDIT = "mobile_community_get_post_edit"

    private const val MAX_IMAGE_BYTES = 8 * 1024 * 1024
    private const val UPLOAD_TIMEOUT_MS = 40_000
    private const val UA = "MCM-Native/0.1.0 (Android)"
    private val nonceFailRegex = Regex("过期|校验失败|刷新页面|csrf|nonce", RegexOption.IGNORE_CASE)

    // ── 发布元数据 ────────────────────────────────────────────────

    /**
     * 拉发布元数据（H5 openPublish 里 `api(ACTIONS.publishMeta, {})` 同一路）。
     * H5 在失败时降级用 get_cats 只保留「文章」类型；这里同样处理（401 登录失效不降级）。
     */
    suspend fun fetchPublishMeta(): PublishMeta {
        return try {
            val env = ApiClient.post(ACTION_PUBLISH_META, emptyMap())
            val obj = env.data.firstOrNull() ?: throw ApiException("发布配置为空")
            PublishMeta.fromJson(obj)
        } catch (e: ApiException) {
            if (e.code == 401) throw e
            fetchCatsFallback() ?: throw e
        }
    }

    private suspend fun fetchCatsFallback(): PublishMeta? {
        return try {
            val env = ApiClient.post(ACTION_GET_CATS, emptyMap())
            val terms = env.data.mapNotNull { o ->
                val id = o.optLong("id", 0L)
                val name = o.optString("name", "").trim()
                if (id > 0L && name.isNotEmpty()) PublishTerm(id, name) else null
            }
            PublishMeta(
                types = listOf(
                    PublishType(
                        key = "post",
                        label = "文章",
                        postType = "post",
                        taxonomy = "category",
                        terms = terms,
                    ),
                ),
            )
        } catch (e: ApiException) {
            null
        }
    }

    // ── 图片上传（multipart，对齐 H5 FormData）──────────────────────

    /**
     * 上传图片。H5：`FormData` 追加 `file`、`action=upload`、`_mcp_nonce`，POST 到 admin-ajax。
     * ApiClient.post 是表单编码，这里在本包内用 HttpURLConnection 自己写 multipart；
     * cookie 仍走全局 CookieManager（ApiClient.init 已装默认 CookieHandler）。
     *
     * 失败时读取后端的 `msg` 抛出 [ApiException]；遇到 403/nonce 失败按写接口规则重取重试一次。
     */
    suspend fun uploadImage(fileName: String, mimeType: String, bytes: ByteArray): UploadedImage {
        if (bytes.isEmpty()) throw ApiException("图片内容为空")
        if (bytes.size > MAX_IMAGE_BYTES) throw ApiException("图片不能超过 8MB")
        return withContext(Dispatchers.IO) {
            var nonce = NonceStore.ensure()
            try {
                requestUpload(fileName, mimeType, bytes, nonce)
            } catch (e: ApiException) {
                if (e.code == 403 || nonceFailRegex.containsMatchIn(e.message.orEmpty())) {
                    NonceStore.invalidate()
                    nonce = NonceStore.ensure()
                    requestUpload(fileName, mimeType, bytes, nonce)
                } else {
                    throw e
                }
            }
        }
    }

    private fun requestUpload(
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        nonce: String,
    ): UploadedImage {
        val boundary = "----McmBoundary" + UUID.randomUUID().toString().replace("-", "")
        val body = buildMultipart(boundary, fileName, mimeType, bytes, nonce)
        val conn = (URL(ApiClient.ENDPOINT).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = UPLOAD_TIMEOUT_MS
            doOutput = true
            useCaches = false
            instanceFollowRedirects = true
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            setRequestProperty("Accept", "application/json, text/plain, */*")
            setRequestProperty("X-Requested-With", "XMLHttpRequest")
            setRequestProperty("User-Agent", UA)
        }
        try {
            conn.setFixedLengthStreamingMode(body.size)
            conn.outputStream.use { it.write(body) }
            val status = conn.responseCode
            val stream: InputStream? = if (status in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val raw = stream?.use { readAll(it) } ?: ""
            if (status !in 200..299) throw ApiException("HTTP $status：${raw.take(200)}", status)
            val text = raw.trim()
            if (text.isEmpty()) throw ApiException("空响应")
            val root = try {
                JSONObject(text)
            } catch (e: Exception) {
                throw ApiException("响应不是 JSON：${text.take(200)}")
            }
            val code = root.optInt("code", -1)
            if (code != 200) {
                throw ApiException(root.optString("msg", "").ifBlank { "上传失败（code=$code）" }, code)
            }
            val data = root.optJSONObject("data") ?: throw ApiException("上传响应缺少 data")
            val url = data.optString("url", "")
            if (url.isBlank()) throw ApiException("上传响应缺少 url")
            return UploadedImage(id = data.optLong("id", 0L), url = url)
        } catch (e: ApiException) {
            throw e
        } catch (e: Exception) {
            throw ApiException(e.message ?: e.javaClass.simpleName)
        } finally {
            conn.disconnect()
        }
    }

    /** FormData 字段顺序对齐 H5：file → action → _mcp_nonce。 */
    private fun buildMultipart(
        boundary: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        nonce: String,
    ): ByteArray {
        val safeName = fileName.replace("\"", "").replace("\r", "").replace("\n", "")
            .ifBlank { "image.jpg" }
        val safeMime = mimeType.replace("\r", "").replace("\n", "").trim()
            .ifBlank { "application/octet-stream" }
        val out = ByteArrayOutputStream(bytes.size + 1024)
        fun text(s: String) = out.write(s.toByteArray(Charsets.UTF_8))
        text("--$boundary\r\n")
        text("Content-Disposition: form-data; name=\"file\"; filename=\"$safeName\"\r\n")
        text("Content-Type: $safeMime\r\n\r\n")
        out.write(bytes)
        text("\r\n")
        text("--$boundary\r\n")
        text("Content-Disposition: form-data; name=\"action\"\r\n\r\n")
        text(ACTION_UPLOAD_IMAGE)
        text("\r\n")
        text("--$boundary\r\n")
        text("Content-Disposition: form-data; name=\"_mcp_nonce\"\r\n\r\n")
        text(nonce)
        text("\r\n")
        text("--$boundary--\r\n")
        return out.toByteArray()
    }

    private fun readAll(input: InputStream): String {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
        }
        return out.toString("UTF-8")
    }

    // ── 写入 ────────────────────────────────────────────────────

    /** 新建帖子/论坛帖/商品：mobile_community_create_post（写接口，带 _mcp_nonce）。 */
    suspend fun createPost(submission: PublishSubmission): CreatePostResult {
        val env = ApiClient.postWrite(ACTION_CREATE_POST, submission.toCreateParams())
        val obj = env.data.firstOrNull()
        return CreatePostResult(
            id = obj?.optLong("id", 0L) ?: 0L,
            status = obj?.optString("status", "") ?: "",
            url = obj?.optString("url", "") ?: "",
        )
    }

    /** 更新已有帖子：mobile_community_update_post（后端只处理 id/title/content/cat/attach_id，且只允许已发布内容）。 */
    suspend fun updatePost(id: Long, submission: PublishSubmission): UpdatePostResult {
        val env = ApiClient.postWrite(ACTION_UPDATE_POST, submission.toUpdateParams(id))
        val obj = env.data.firstOrNull()
        return UpdatePostResult(
            id = obj?.optLong("id", id) ?: id,
            url = obj?.optString("url", "") ?: "",
        )
    }

    /** 读取待编辑内容（已发布帖子/论坛帖/商品的原始标题、原始 HTML 正文、分类/版块、封面）。 */
    suspend fun getPostEdit(id: Long): EditPostData {
        val env = ApiClient.post(ACTION_GET_POST_EDIT, mapOf("id" to id.toString()))
        val o = env.data.firstOrNull() ?: throw ApiException("内容不存在或无权编辑", 404)
        val res = o.optJSONObject("resource")
        val links = ArrayList<ResourceLinkDraft>()
        res?.optJSONArray("links")?.let { arr ->
            for (i in 0 until arr.length()) {
                val lo = arr.optJSONObject(i) ?: continue
                links += ResourceLinkDraft(
                    name = lo.optString("name", "下载").ifBlank { "下载" },
                    url = lo.optString("url", ""),
                    code = lo.optString("code", ""),
                )
            }
        }
        return EditPostData(
            id = o.optLong("id", id),
            type = o.optString("type", "post"),
            title = o.optString("title", ""),
            content = o.optString("content", ""),
            cat = o.optLong("cat", 0L),
            cover = o.optLong("cover", 0L),
            resourceVersion = res?.optString("version", "").orEmpty(),
            resourcePlatform = res?.optString("platform", "").orEmpty(),
            resourceSize = res?.optString("size", "").orEmpty(),
            resourceType = res?.optString("type", "").orEmpty(),
            resourceChangelog = res?.optString("changelog", "").orEmpty(),
            resourceLinks = links,
        )
    }

    /** 存云草稿：mobile_community_save_draft；id 传 0 表示新建草稿。返回草稿帖子 ID。 */
    suspend fun saveDraft(id: Long, title: String, content: String, type: String): Long {
        val params = LinkedHashMap<String, String>()
        params["id"] = if (id > 0L) id.toString() else ""
        params["title"] = title
        params["content"] = content
        params["type"] = type.ifBlank { "post" }
        val env = ApiClient.postWrite(ACTION_SAVE_DRAFT, params)
        return env.data.firstOrNull()?.optLong("id", 0L) ?: 0L
    }
}

// ── 模型 ────────────────────────────────────────────────────────

/** get_post_edit 返回：content 为原始 post_content（HTML 保真编辑用）。 */
data class EditPostData(
    val id: Long,
    val type: String,
    val title: String,
    val content: String,
    val cat: Long,
    val cover: Long,
    val resourceVersion: String = "",
    val resourcePlatform: String = "",
    val resourceSize: String = "",
    val resourceType: String = "",
    val resourceChangelog: String = "",
    val resourceLinks: List<ResourceLinkDraft> = emptyList(),
)

/** 资源下载方式草稿（发布页/编辑页共用）。 */
data class ResourceLinkDraft(
    val name: String = "下载",
    val url: String = "",
    val code: String = "",
)

data class PublishTerm(val id: Long, val name: String)

data class PublishType(
    /** post=文章 / forum=论坛帖 / shop=商品 */
    val key: String,
    val label: String,
    val postType: String = "",
    val can: String = "",
    /** category / plate / shop_cat */
    val taxonomy: String = "",
    val terms: List<PublishTerm> = emptyList(),
    val needPrice: Boolean = false,
)

/** bbsTypes / hideTypes 的条目：key 可为空串（普通帖）。 */
data class PublishOption(val key: String, val label: String)

data class PayFlags(val money: Boolean = true, val points: Boolean = false)

data class PublishLimits(val titleMax: Int = 80, val rate: String = "")

data class PublishMeta(
    val types: List<PublishType> = emptyList(),
    val editorUrls: Map<String, String> = emptyMap(),
    val bbsTypes: List<PublishOption> = emptyList(),
    val hideTypes: List<PublishOption> = emptyList(),
    val topics: List<PublishTerm> = emptyList(),
    val tags: List<PublishTerm> = emptyList(),
    val pay: PayFlags = PayFlags(),
    val limits: PublishLimits = PublishLimits(),
) {
    fun typeOf(key: String): PublishType? = types.firstOrNull { it.key == key }

    /** 标题上限：后端 limits.title_max（H5 input maxlength=80）。 */
    val titleMax: Int get() = limits.titleMax.coerceIn(1, 200)

    companion object {
        fun fromJson(o: JSONObject): PublishMeta {
            val types = ArrayList<PublishType>()
            o.optJSONArray("types")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val t = arr.optJSONObject(i) ?: continue
                    val key = t.optString("key", "").trim()
                    if (key.isEmpty()) continue
                    types.add(
                        PublishType(
                            key = key,
                            label = t.optString("label", key),
                            postType = t.optString("post_type", ""),
                            can = t.optString("can", ""),
                            taxonomy = t.optString("taxonomy", ""),
                            terms = t.optJSONArray("terms").toTerms(),
                            needPrice = t.optBoolean("need_price", false),
                        ),
                    )
                }
            }
            val editorUrls = HashMap<String, String>()
            o.optJSONObject("editorUrls")?.let { m ->
                m.keys().forEach { k -> editorUrls[k] = m.optString(k, "") }
            }
            val pay = o.optJSONObject("pay")
            val limits = o.optJSONObject("limits")
            return PublishMeta(
                types = types,
                editorUrls = editorUrls,
                bbsTypes = o.optJSONArray("bbsTypes").toOptions(),
                hideTypes = o.optJSONArray("hideTypes").toOptions(),
                topics = o.optJSONArray("topics").toTerms(),
                tags = o.optJSONArray("tags").toTerms(),
                pay = PayFlags(
                    money = pay?.optBoolean("money", true) ?: true,
                    points = pay?.optBoolean("points", false) ?: false,
                ),
                limits = PublishLimits(
                    titleMax = limits?.optInt("title_max", 80) ?: 80,
                    rate = limits?.optString("rate", "") ?: "",
                ),
            )
        }

        private fun JSONArray?.toTerms(): List<PublishTerm> {
            if (this == null) return emptyList()
            val out = ArrayList<PublishTerm>(length())
            for (i in 0 until length()) {
                val t = optJSONObject(i) ?: continue
                val id = t.optLong("id", 0L)
                val name = t.optString("name", "").trim()
                if (id > 0L && name.isNotEmpty()) out.add(PublishTerm(id, name))
            }
            return out
        }

        private fun JSONArray?.toOptions(): List<PublishOption> {
            if (this == null) return emptyList()
            val out = ArrayList<PublishOption>(length())
            for (i in 0 until length()) {
                val t = optJSONObject(i) ?: continue
                out.add(PublishOption(key = t.optString("key", ""), label = t.optString("label", "")))
            }
            return out
        }
    }
}

data class UploadedImage(val id: Long, val url: String)

data class CreatePostResult(val id: Long, val status: String, val url: String)

data class UpdatePostResult(val id: Long, val url: String)

/**
 * 一次发布的完整表单（字段与 H5 openPublish 提交的 payload 对齐）。
 * 参数拼装集中在 [toCreateParams] / [toUpdateParams]，页面只负责收集。
 */
data class PublishSubmission(
    val type: String,
    val title: String,
    val contentHtml: String,
    val videoUrl: String = "",
    val catId: Long = 0L,
    val coverAttachId: Long = 0L,
    val desc: String = "",
    val bbsType: String = "",
    val hideType: String = "",
    val hideContent: String = "",
    val payMode: String = "money",
    val payAmount: String = "",
    val payFree: String = "",
    val topicIds: List<Long> = emptyList(),
    val tagIds: List<Long> = emptyList(),
    val voteOptions: List<String> = emptyList(),
    val voteMultiple: Boolean = false,
    // 商品（H5 商品字段：product_config）
    val price: String = "",
    val shopPayMode: String = "money",
    val stockType: String = "all",
    val stockAll: String = "",
    val shippingType: String = "virtual",
    val shippingDesc: String = "",
    val autoDelivery: Boolean = false,
    val fixedContent: String = "",
    // 自有特色：资源模板字段（article/forum 可用）
    val resourceVersion: String = "",
    val resourcePlatform: String = "",
    val resourceSize: String = "",
    val resourceType: String = "",
    val resourceChangelog: String = "",
    val resourceLinks: List<ResourceLinkDraft> = emptyList(),
) {

    /** 资源字段统一追加到表单（resource[version]/[links][i][url]…），create 与 update 共用。 */
    private fun appendResourceParams(p: MutableMap<String, String>) {
        p["resource[version]"] = resourceVersion.trim()
        p["resource[platform]"] = resourcePlatform.trim()
        p["resource[size]"] = resourceSize.trim()
        p["resource[type]"] = resourceType.trim()
        p["resource[changelog]"] = resourceChangelog.trim()
        resourceLinks.forEachIndexed { i, link ->
            if (link.url.isNotBlank()) {
                p["resource[links][$i][name]"] = link.name.trim().ifBlank { "下载" }
                p["resource[links][$i][url]"] = link.url.trim()
                p["resource[links][$i][code]"] = link.code.trim()
            }
        }
    }

    fun toCreateParams(): Map<String, String> {
        val p = LinkedHashMap<String, String>()
        p["title"] = title
        p["content"] = contentHtml
        if (videoUrl.isNotBlank()) p["video_url"] = videoUrl
        p["cat"] = catId.toString()
        p["attach_id"] = coverAttachId.toString()
        p["type"] = type
        p["desc"] = desc
        p["bbs_type"] = bbsType
        p["hide_type"] = hideType
        p["hide_content"] = hideContent
        p["pay_mode"] = payMode
        p["pay_amount"] = payAmount
        p["pay_free"] = payFree
        if (payMode == "points") {
            // H5：parseInt(pay_amount, 10) || 0 → points_price
            p["points_price"] = (payAmount.trim().toDoubleOrNull()?.toInt() ?: 0).toString()
        }
        // 数组参数用索引键（PHP 同样解析成数组；Map 不能有重复键）
        topicIds.forEachIndexed { i, id -> p["topics[$i]"] = id.toString() }
        tagIds.forEachIndexed { i, id -> p["tags[$i]"] = id.toString() }
        if (bbsType == "vote") {
            voteOptions.forEachIndexed { i, v -> p["vote_options[$i]"] = v }
            if (voteMultiple) p["vote_multiple"] = "1"
        }
        if (type == "shop") {
            p["price"] = price.ifBlank { "0" }
            p["shop_pay_modo"] = shopPayMode
            p["stock_type"] = stockType
            p["stock_all"] = stockAll.ifBlank { "0" }
            p["shipping_type"] = shippingType
            p["shipping_desc"] = shippingDesc
            if (autoDelivery) {
                p["auto_delivery"] = "1"
                p["fixed_content"] = fixedContent
            }
        }
        if (type != "shop") appendResourceParams(p)
        return p
    }

    /** update_post 后端只读 id/title/content/cat/attach_id；其余字段不发送。 */
    fun toUpdateParams(id: Long): Map<String, String> {
        val p = LinkedHashMap<String, String>()
        p["id"] = id.toString()
        p["title"] = title
        p["content"] = contentHtml
        p["cat"] = catId.toString()
        p["attach_id"] = coverAttachId.toString()
        if (type != "shop") appendResourceParams(p)
        return p
    }
}
