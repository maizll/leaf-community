package com.maizll.leafcommunity

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.SvgDecoder

/**
 * 全局 Coil ImageLoader：
 *  - 子比勋章图标是 SVG（zibll/img/medal 目录下的 .svg），Coil 2 默认不带 SVG 解码器，
 *    不注册会导致勋章页、昵称旁、评论区里的勋章全部显示成「图片加载失败」占位图标。
 *  - 其余配置与 Coil 默认一致（crossfade 由各处 ImageRequest 控制）。
 */
class McmApp : Application(), ImageLoaderFactory {
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components { add(SvgDecoder.Factory()) }
        .build()
}
