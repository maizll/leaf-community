package com.maizll.leafcommunity.data

/**
 * 图片/链接地址归一化。
 *
 * 接口里偶有 // 开头的协议相对地址；站点是 https，统一补全。
 * 正文 HTML 里的 <img src> 会被 WordPress 的 esc_url() 把 `&` 转成 `&#038;`（或 `&amp;`），
 * 解析属性后必须先做一次实体解码，否则代理地址的第二个查询参数会丢失（latin 修复：第二张起裂图）。
 * 这里只做地址前缀补全，不包含任何接口地址常量。
 */
fun absoluteUrl(url: String?): String {
    val u = decodeHtmlEntities(url)
        .trim()
        .trim('"', '\'')
        .replace("\\/", "/")
    return when {
        u.isEmpty() -> ""
        u.startsWith("//") -> "https:$u"
        u.startsWith("http://", ignoreCase = true) || u.startsWith("https://", ignoreCase = true) -> u
        u.startsWith("data:", ignoreCase = true) -> u
        // 站内相对路径（徽章图标、附件等常见 /wp-content/uploads/... 或 wp-content/...）补站点域名
        u.startsWith("/") -> ApiClient.SITE_ROOT.trimEnd('/') + u
        else -> ApiClient.SITE_ROOT.trimEnd('/') + "/" + u
    }
}

/** 解码 URL 里常见的 HTML 实体：&amp; / &#038; / &#38; / &#x26; → &（大小写不敏感）。 */
fun decodeHtmlEntities(raw: String?): String {
    var s = raw?.trim().orEmpty()
    if (s.isEmpty() || s.indexOf('&') < 0) return s
    s = s.replace("&amp;", "&", ignoreCase = true)
    s = Regex("&#0*38;").replace(s, "&")
    s = Regex("&#[xX]0*26;").replace(s, "&")
    return s
}
