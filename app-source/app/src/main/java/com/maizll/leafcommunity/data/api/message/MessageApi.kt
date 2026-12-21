package com.maizll.leafcommunity.data.api.message

import com.maizll.leafcommunity.data.ApiClient
import com.maizll.leafcommunity.data.ApiException
import org.json.JSONObject

/** 消息中心分类（后端 cats[]：{name,count,url}）。 */
data class MsgCategory(
    val name: String,
    val count: Int,
    val url: String,
)

/** 私聊会话（后端 chats[]，type=private 按对方用户去重后的最近一条）。 */
data class MsgChat(
    val id: Long,
    val name: String,
    val avatar: String,
    val lv: Int,
    val online: Boolean,
    val preview: String,
    val time: String,
    val url: String,
)

/** 消息列表行（cat=posts|like|system|private）。 */
data class MsgItem(
    val id: Long,
    val title: String,
    val preview: String,
    val time: String,
    val link: String,
    val postId: Long,
    val read: Boolean = false,
)

/** get_msg 无 cat 时的消息中心数据：{isLogin,cats,chats}。 */
data class MsgCenter(
    val isLogin: Boolean,
    val cats: List<MsgCategory>,
    val chats: List<MsgChat>,
    val total: Int,
)

/** get_msg&cat=xxx 的列表数据：{cat,items,unread,isLogin}。 */
data class MsgListData(
    val cat: String,
    val items: List<MsgItem>,
    val unread: Int,
    val isLogin: Boolean,
    val hasMore: Boolean,
)

/** 私聊历史单条（get_msg_history data.items[]）。 */
data class ChatMessage(
    val id: Long,
    val me: Boolean,
    val peer: Long,
    val content: String,
    val time: String,
    val read: Boolean,
)

/** 私聊历史：{items,peer}。 */
data class MsgHistory(
    val peer: Long,
    val items: List<ChatMessage>,
)

/** 消息详情（get_msg_detail data）：{id,type,title,content,time,link,post_id}。 */
data class MsgDetail(
    val id: Long,
    val type: String,
    val title: String,
    val content: String,
    val time: String,
    val link: String,
    val postId: Long,
)

/** 发送结果：{sent,time}。 */
data class MsgSendResult(
    val sent: Boolean,
    val time: String,
)

/**
 * 消息页接口，逐条对齐 H5 `mobile-community/js/mcm.js` 的 ACTIONS 与调用点，
 * 参数名与 `class-mcp-ajax.php` 的 `$_REQUEST` 一致。
 *
 * - get_msg           读  无参 / cat=posts|like|system|private&page=N
 * - get_msg_history   读  peer=对方用户ID
 * - get_msg_detail    读  id=消息ID
 * - send_msg          写  to=对方用户ID, content=纯文本（走 ApiClient.postWrite 自动带 _mcp_nonce）
 */
object MessageApi {

    const val ACTION_CENTER = "mobile_community_get_msg"
    const val ACTION_HISTORY = "mobile_community_get_msg_history"
    const val ACTION_DETAIL = "mobile_community_get_msg_detail"
    const val ACTION_SEND = "mobile_community_send_msg"
    const val ACTION_READ = "mobile_community_msg_read"

    /** 后端支持的细分消息分类（评论/点赞/关注/收藏/订单/资产/系统/私信）。 */
    val CATS: List<String> = listOf("news", "posts", "like", "private", "system")

    /** 后端 msg_rows 每类固定 LIMIT 30；page 参数保留以对齐 H5 调用（v1 不分页）。 */
    const val PAGE_SIZE = 30

    /** 消息中心：data = {isLogin, cats:[{name,count,url}], chats:[{id,name,avatar,lv,online,preview,time,url}]}。 */
    suspend fun getCenter(): MsgCenter {
        val env = ApiClient.post(ACTION_CENTER)
        val d = env.data.firstOrNull() ?: throw ApiException("消息中心响应为空")
        val cats = d.objList("cats").map { o ->
            MsgCategory(
                name = o.str("name"),
                count = o.optInt("count", 0),
                url = o.str("url"),
            )
        }
        val chats = d.objList("chats").map { o ->
            MsgChat(
                id = o.optLong("id", 0L),
                name = o.str("name"),
                avatar = o.str("avatar"),
                lv = o.optInt("lv", 1),
                online = o.flag("online"),
                preview = o.str("preview"),
                time = o.str("time"),
                url = o.str("url"),
            )
        }
        return MsgCenter(
            isLogin = d.flag("isLogin"),
            cats = cats,
            chats = chats,
            total = env.total,
        )
    }

    /**
     * 分类消息列表：get_msg&cat=xxx&page=N → data = {cat,items:[{id,title,preview,time,link,post_id}],unread,isLogin}。
     * 与 H5 openMsgList 一致：后端 v1 固定返回 30 条且忽略 page，page>1 不再重复取同一批数据，hasMore=false。
     */
    suspend fun getList(cat: String, page: Int = 1): MsgListData {
        val safePage = page.coerceAtLeast(1)
        val env = ApiClient.post(
            ACTION_CENTER,
            mapOf("cat" to cat, "page" to safePage.toString()),
        )
        val d = env.data.firstOrNull() ?: throw ApiException("消息列表响应为空")
        val items = if (safePage > 1) emptyList() else d.objList("items").map { o ->
            MsgItem(
                id = o.optLong("id", 0L),
                title = o.str("title"),
                preview = o.str("preview"),
                time = o.str("time"),
                link = o.str("link"),
                read = o.optInt("read", 0) != 0,
                postId = o.optLong("post_id", 0L),
            )
        }
        return MsgListData(
            cat = d.str("cat").ifBlank { cat },
            items = items,
            unread = d.optInt("unread", 0),
            isLogin = d.flag("isLogin"),
            hasMore = safePage == 1 && env.hasMore && items.isNotEmpty(),
        )
    }

    /** 与某人的私聊历史：get_msg_history&peer=ID → data = {items:[{id,me,peer,content,time,read}],peer}。 */
    suspend fun getHistory(peer: Long): MsgHistory {
        val env = ApiClient.post(ACTION_HISTORY, mapOf("peer" to peer.toString()))
        val d = env.data.firstOrNull() ?: throw ApiException("聊天记录响应为空")
        val items = d.objList("items").map { o ->
            ChatMessage(
                id = o.optLong("id", 0L),
                me = o.flag("me"),
                peer = o.optLong("peer", 0L),
                content = o.str("content"),
                time = o.str("time"),
                read = o.flag("read"),
            )
        }
        return MsgHistory(
            peer = d.optLong("peer", peer),
            items = items,
        )
    }

    /** 消息详情全文：get_msg_detail&id=ID → data = {id,type,title,content,time,link,post_id}。 */
    suspend fun getDetail(id: Long): MsgDetail {
        val env = ApiClient.post(ACTION_DETAIL, mapOf("id" to id.toString()))
        val d = env.data.firstOrNull() ?: throw ApiException("消息详情响应为空")
        return MsgDetail(
            id = d.optLong("id", id),
            type = d.str("type"),
            title = d.str("title"),
            content = d.str("content"),
            time = d.str("time"),
            link = d.str("link"),
            postId = d.optLong("post_id", 0L),
        )
    }

    /** 发送私信：send_msg（写接口）to=对方用户ID, content=文本；成功后 data = {sent,time}。 */
    suspend fun send(to: Long, content: String): MsgSendResult {
        val env = ApiClient.postWrite(
            ACTION_SEND,
            mapOf("to" to to.toString(), "content" to content),
        )
        val d = env.data.firstOrNull()
        return MsgSendResult(
            sent = d?.flag("sent") ?: true,
            time = d?.str("time").orEmpty(),
        )
    }

    /**
     * 标记已读（写接口）。三选一：id 单条 / cat 分类 / peer 私聊对象。
     * 返回 {read, unread, cats:{posts,like,system,private}}。
     */
    suspend fun markRead(id: Long = 0, cat: String = "", peer: Long = 0): MsgReadResult {
        val p = LinkedHashMap<String, String>()
        if (id > 0) p["id"] = id.toString()
        if (cat.isNotBlank()) p["cat"] = cat
        if (peer > 0) p["peer"] = peer.toString()
        val env = ApiClient.postWrite(ACTION_READ, p)
        val d = env.data.firstOrNull() ?: throw ApiException("标记已读响应为空")
        val catsObj = d.optJSONObject("cats") ?: JSONObject()
        val m = HashMap<String, Int>()
        // 后端 msg_read 额外返回 news = 全部未读总数；一并纳入，避免汇总行已清空但「未读消息」Tab 红点残留。
        for (k in listOf("news", "posts", "like", "system", "private")) {
            if (catsObj.has(k)) m[k] = catsObj.optInt(k, 0)
        }
        return MsgReadResult(
            read = d.flag("read"),
            unread = d.optInt("unread", 0),
            cats = m,
        )
    }
}

/** 标记已读返回：最新未读总数 + 各分类未读数。 */
data class MsgReadResult(
    val read: Boolean,
    val unread: Int,
    val cats: Map<String, Int>,
)

/** 统一错误文案：后端 ApiException 直接展示后端 msg；其它异常兜底为网络异常。 */
fun msgErrorText(e: Throwable): String = when (e) {
    is ApiException -> e.message?.takeIf { it.isNotBlank() } ?: "接口错误"
    else -> e.message?.takeIf { it.isNotBlank() } ?: "网络异常，请重试"
}

private fun JSONObject.objList(key: String): List<JSONObject> {
    val arr = optJSONArray(key) ?: return emptyList()
    val out = ArrayList<JSONObject>(arr.length())
    for (i in 0 until arr.length()) {
        arr.optJSONObject(i)?.let { out.add(it) }
    }
    return out
}

private fun JSONObject.str(key: String): String {
    if (isNull(key)) return ""
    return optString(key, "")
}

/** 宽容布尔：后端可能给 true/false、1/0 或 "1"/"true"。 */
private fun JSONObject.flag(key: String): Boolean {
    if (isNull(key)) return false
    return when (val v = opt(key)) {
        is Boolean -> v
        is Number -> v.toInt() != 0
        is String -> v == "1" || v.equals("true", ignoreCase = true)
        else -> false
    }
}
