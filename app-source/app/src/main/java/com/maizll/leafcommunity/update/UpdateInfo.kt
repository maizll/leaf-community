package com.maizll.leafcommunity.update

/**
 * 一次在线更新检查的结果。
 *
 * [downloadUrls] 已按优先级去重：接口的 `apk.url` 在前，随后是 `apk.urls` 的顺序。
 */
data class UpdateInfo(
    val versionCode: Long,
    val versionName: String,
    val changelog: String,
    val downloadUrls: List<String>,
)

/** 更新检查结果；自动检查的失败/已提示版本均为静默状态，由调用方决定是否提示。 */
sealed interface UpdateCheckResult {
    data class Available(val info: UpdateInfo) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data object AlreadyPrompted : UpdateCheckResult
    data object Failed : UpdateCheckResult
}
