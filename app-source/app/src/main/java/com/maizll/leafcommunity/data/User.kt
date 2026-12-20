package com.maizll.leafcommunity.data

import org.json.JSONObject

/**
 * 当前用户 / 他人公开资料，对齐 mobile_community_get_user 与 mobile_community_app_login 的 data。
 *
 * 字段说明（见 class-mcp-ajax.php::get_user / user_payload）：
 *  - logged : 是否已登录；游客返回 false，其余字段为空/0
 *  - id     : WordPress 用户数字 ID
 *  - uid    : 用户登录名（字符串！不是数字 ID，别混用）
 *  - name / avatar / lv / likes / follow / fans / bg / works / isSelf
 *
 * [raw] 保留原始 JSON，后续页面需要额外字段（如 privacy）时直接读，不必改这个模型。
 */
data class User(
    val logged: Boolean,
    val id: Long,
    val login: String,
    val name: String,
    val avatar: String,
    val lv: Int,
    val likes: Int,
    val follow: Int,
    val fans: Int,
    val bg: String,
    val works: Int,
    val isSelf: Boolean,
    val raw: JSONObject,
    /** 佩戴的勋章（昵称旁小图标）；插件缺省或未佩戴时为空。 */
    val medalName: String = raw.optJSONObject("medal")?.optString("name", "").orEmpty(),
    val medalIcon: String = raw.optJSONObject("medal")?.optString("icon", "").orEmpty(),
) {
    companion object {
        /** logged=false（游客）时返回 null；否则宽容解析，不因缺字段崩溃。 */
        fun fromJson(o: JSONObject?): User? {
            if (o == null) return null
            if (!o.optBoolean("logged", false)) return null
            return User(
                logged = true,
                id = o.optLong("id", 0L),
                login = o.optString("uid", ""),
                name = o.optString("name", ""),
                avatar = o.optString("avatar", ""),
                lv = o.optInt("lv", 1),
                likes = o.optInt("likes", 0),
                follow = o.optInt("follow", 0),
                fans = o.optInt("fans", 0),
                bg = o.optString("bg", ""),
                works = o.optInt("works", 0),
                // app_login 的 user_payload 不带 isSelf；本人资料默认 true
                isSelf = o.optBoolean("isSelf", true),
                raw = o,
            )
        }
    }
}
