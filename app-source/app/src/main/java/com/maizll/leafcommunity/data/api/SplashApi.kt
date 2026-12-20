package com.maizll.leafcommunity.data.api

import com.maizll.leafcommunity.data.ApiClient

data class SplashAdInfo(
    val on: Boolean,
    val img: String,
    val url: String,
    val text: String,
    val secs: Int,
)

object SplashApi {
    suspend fun get(): SplashAdInfo {
        val env = ApiClient.post("mobile_community_splash_ad", emptyMap())
        val o = env.data.firstOrNull() ?: return SplashAdInfo(false, "", "", "", 0)
        return SplashAdInfo(
            on = o.optInt("on", 0) != 0,
            img = o.optString("img", ""),
            url = o.optString("url", ""),
            text = o.optString("text", ""),
            secs = o.optInt("secs", 0).coerceIn(0, 15),
        )
    }
}
