package com.maizll.leafcommunity.ui.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * 内置图标体系（不引 material-icons 依赖）。
 *
 * 统一规范：24×24 viewport、线宽 2、圆头圆角；颜色一律交给 Icon(tint=...)（手绘图标）。
 * 部分图标改为 iconfont.cn 单色图标（带 *Filled 成对的按原语义替换），实现与来源见
 * `IconfontIcons.kt` / `docs/iconfont-sources.md`；本文件保留全部旧名字作为兼容入口。
 * - 线性版：底栏未选中、正文操作、顶栏。
 * - 实心版（*Filled）：小红书式选中态 / 点赞收藏已激活。实心图标里的镂空
 *   用 EvenOdd 子路径挖洞，不依赖第二个颜色。
 */
object McmIcons {

    // ── 构建工具 ──────────────────────────────────────────────

    private inline fun icon(
        name: String,
        block: ImageVector.Builder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply(block).build()

    private fun ImageVector.Builder.stroke(
        width: Float = 1.75f, // B 减重规则②：24 viewport 相对线宽 8.33%→7.29%，与 Remix 视觉对齐
        fillType: PathFillType = PathFillType.NonZero,
        block: PathBuilder.() -> Unit,
    ) {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathFillType = fillType,
            pathBuilder = block,
        )
    }

    private fun ImageVector.Builder.fill(
        fillType: PathFillType = PathFillType.NonZero,
        block: PathBuilder.() -> Unit,
    ) {
        path(
            fill = SolidColor(Color.Black),
            pathFillType = fillType,
            pathBuilder = block,
        )
    }

    private fun strokeIcon(name: String, block: PathBuilder.() -> Unit): ImageVector =
        icon(name) { stroke(block = block) }

    private fun filledIcon(
        name: String,
        fillType: PathFillType = PathFillType.NonZero,
        block: PathBuilder.() -> Unit,
    ): ImageVector = icon(name) { fill(fillType = fillType, block = block) }

    /** 在 PathBuilder 里追加一个圆（起止点相接的两段半圆弧）。 */
    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx - r, cy)
        arcTo(r, r, 0f, false, true, cx + r, cy)
        arcTo(r, r, 0f, false, true, cx - r, cy)
        close()
    }

    // ── 底栏一级图标：线性（未选中）────────────────────────────
    // 10 个底栏图标（5 组线稿 + 实心）统一取自 iconfont 图标库 #50344「Remix icon」
    // （Apache-2.0，同一套 Remix Icon 线性 / 实心配对），实现见 IconfontIcons.kt。

    val Home: ImageVector get() = IconfontIcons.Home
    val Shop: ImageVector get() = IconfontIcons.Shop
    val Message: ImageVector get() = IconfontIcons.Message
    val Forum: ImageVector get() = IconfontIcons.Forum
    val Me: ImageVector get() = IconfontIcons.Me

    // ── 底栏一级图标：实心（选中态）────────────────────────────

    val HomeFilled: ImageVector get() = IconfontIcons.HomeFilled
    val ShopFilled: ImageVector get() = IconfontIcons.ShopFilled
    val MessageFilled: ImageVector get() = IconfontIcons.MessageFilled
    val ForumFilled: ImageVector get() = IconfontIcons.ForumFilled
    val MeFilled: ImageVector get() = IconfontIcons.MeFilled

    // ── 通用操作图标 ──────────────────────────────────────────

    val Plus: ImageVector by lazy {
        strokeIcon("mcm_plus") {
            moveTo(12f, 5f); lineTo(12f, 19f)
            moveTo(5f, 12f); lineTo(19f, 12f)
        }
    }

    /** 图片加载失败的占位图标：描边灰 #b6bac2，对齐 H5 .mcm-cover-fail 的破图 SVG。 */
    val Image: ImageVector by lazy {
        strokeIcon("mcm_image_fail") {
            moveTo(3f, 5f); lineTo(21f, 5f); lineTo(21f, 19f); lineTo(3f, 19f); close()
            moveTo(3f, 16f); lineTo(8f, 11f); lineTo(13f, 16f)
            lineTo(16f, 13f); lineTo(21f, 18f)
        }
    }

    val Like: ImageVector get() = IconfontIcons.Like
    val LikeFilled: ImageVector get() = IconfontIcons.LikeFilled
    val Heart: ImageVector get() = Like
    val HeartFilled: ImageVector get() = LikeFilled

    val Star: ImageVector by lazy {
        strokeIcon("mcm_star") {
            moveTo(12f, 3.5f)
            lineTo(14.6f, 8.8f)
            lineTo(20.5f, 9.7f)
            lineTo(16.2f, 13.8f)
            lineTo(17.3f, 19.6f)
            lineTo(12f, 16.8f)
            lineTo(6.7f, 19.6f)
            lineTo(7.8f, 13.8f)
            lineTo(3.5f, 9.7f)
            lineTo(9.4f, 8.8f)
            close()
        }
    }

    val StarFilled: ImageVector by lazy {
        filledIcon("mcm_star_filled") {
            moveTo(12f, 3f)
            lineTo(14.8f, 8.6f)
            lineTo(21f, 9.5f)
            lineTo(16.5f, 13.9f)
            lineTo(17.6f, 20.1f)
            lineTo(12f, 17.1f)
            lineTo(6.4f, 20.1f)
            lineTo(7.5f, 13.9f)
            lineTo(3f, 9.5f)
            lineTo(9.2f, 8.6f)
            close()
        }
    }

    val Comment: ImageVector get() = IconfontIcons.Comment
    val CommentFilled: ImageVector get() = IconfontIcons.CommentFilled
    /** 搜索入口（首页频道条右侧）。 */
    val Search: ImageVector get() = IconfontIcons.Search
    val Back: ImageVector by lazy {
        strokeIcon("mcm_back") {
            moveTo(15f, 4.8f); lineTo(7.8f, 12f); lineTo(15f, 19.2f)
        }
    }

    val ChevronRight: ImageVector by lazy {
        strokeIcon("mcm_chevron_right") {
            moveTo(9f, 4.8f); lineTo(16.2f, 12f); lineTo(9f, 19.2f)
        }
    }

    val Close: ImageVector by lazy {
        strokeIcon("mcm_close") {
            moveTo(6f, 6f); lineTo(18f, 18f)
            moveTo(18f, 6f); lineTo(6f, 18f)
        }
    }

    /** 更多（横向三点）。 */
    val More: ImageVector by lazy {
        icon("mcm_more") {
            fill {
                circle(5.2f, 12f, 1.55f)
                circle(12f, 12f, 1.55f)
                circle(18.8f, 12f, 1.55f)
            }
        }
    }

    val MoreVertical: ImageVector by lazy {
        icon("mcm_more_vertical") {
            fill {
                circle(12f, 5.2f, 1.55f)
                circle(12f, 12f, 1.55f)
                circle(12f, 18.8f, 1.55f)
            }
        }
    }

    /** 分享：从盒子向上飞出的箭头。 */
    val Share: ImageVector get() = IconfontIcons.Share
    /** 播放页音量 / 静音。 */
    val VolumeOn: ImageVector by lazy {
        strokeIcon("mcm_volume_on") {
            moveTo(2.2f, 9.2f); lineTo(5.4f, 9.2f); lineTo(9.2f, 5.8f); lineTo(9.2f, 18.2f); lineTo(5.4f, 14.8f); lineTo(2.2f, 14.8f); close()
            moveTo(12.6f, 9.2f); curveTo(14.2f, 10.2f, 14.2f, 13.8f, 12.6f, 14.8f)
            moveTo(15.6f, 6.9f); curveTo(18.6f, 8.7f, 18.6f, 15.3f, 15.6f, 17.1f)
        }
    }

    val VolumeOff: ImageVector by lazy {
        strokeIcon("mcm_volume_off") {
            moveTo(2.2f, 9.2f); lineTo(5.4f, 9.2f); lineTo(9.2f, 5.8f); lineTo(9.2f, 18.2f); lineTo(5.4f, 14.8f); lineTo(2.2f, 14.8f); close()
            moveTo(13f, 9.2f); lineTo(19f, 14.8f)
            moveTo(19f, 9.2f); lineTo(13f, 14.8f)
        }
    }

    val Pause: ImageVector by lazy {
        strokeIcon("mcm_pause") {
            moveTo(8f, 6f); lineTo(8f, 18f)
            moveTo(16f, 6f); lineTo(16f, 18f)
        }
    }

    val Speed: ImageVector by lazy {
        strokeIcon("mcm_speed") {
            circle(12f, 13f, 7.2f)
            moveTo(12f, 13f); lineTo(15.8f, 9.2f)
            moveTo(9.2f, 3.5f); lineTo(14.8f, 3.5f)
        }
    }

    val Playlist: ImageVector by lazy {
        strokeIcon("mcm_playlist") {
            moveTo(4f, 6.5f); lineTo(16f, 6.5f)
            moveTo(4f, 11.5f); lineTo(16f, 11.5f)
            moveTo(4f, 16.5f); lineTo(11f, 16.5f)
            moveTo(16.5f, 13.5f); lineTo(21f, 16.5f); lineTo(16.5f, 19.5f); close()
        }
    }

    val SkipNext: ImageVector by lazy {
        strokeIcon("mcm_skip_next") {
            moveTo(5f, 6f); lineTo(12.5f, 12f); lineTo(5f, 18f); close()
            moveTo(19f, 6f); lineTo(19f, 18f)
        }
    }

    /** 下载 / 全屏。 */
    val Download: ImageVector by lazy {
        strokeIcon("mcm_download") {
            moveTo(12f, 4f); lineTo(12f, 15f)
            moveTo(8f, 11f); lineTo(12f, 15f); lineTo(16f, 11f)
            moveTo(5f, 19f); lineTo(19f, 19f)
        }
    }

    val Fullscreen: ImageVector by lazy {
        strokeIcon("mcm_fullscreen") {
            moveTo(4f, 9f); lineTo(4f, 4f); lineTo(9f, 4f)
            moveTo(15f, 4f); lineTo(20f, 4f); lineTo(20f, 9f)
            moveTo(20f, 15f); lineTo(20f, 20f); lineTo(15f, 20f)
            moveTo(9f, 20f); lineTo(4f, 20f); lineTo(4f, 15f)
        }
    }

    /** 设置（齿轮）。 */
    val Settings: ImageVector by lazy {
        strokeIcon("mcm_settings") {
            moveTo(10.09f, 3.00f); lineTo(13.91f, 3.00f); lineTo(13.85f, 5.56f)
            lineTo(15.25f, 6.14f); lineTo(17.01f, 4.28f); lineTo(19.72f, 6.99f)
            lineTo(17.86f, 8.75f); lineTo(18.44f, 10.15f); lineTo(21.00f, 10.09f)
            lineTo(21.00f, 13.91f); lineTo(18.44f, 13.85f); lineTo(17.86f, 15.25f)
            lineTo(19.72f, 17.01f); lineTo(17.01f, 19.72f); lineTo(15.25f, 17.86f)
            lineTo(13.85f, 18.44f); lineTo(13.91f, 21.00f); lineTo(10.09f, 21.00f)
            lineTo(10.15f, 18.44f); lineTo(8.75f, 17.86f); lineTo(6.99f, 19.72f)
            lineTo(4.28f, 17.01f); lineTo(6.14f, 15.25f); lineTo(5.56f, 13.85f)
            lineTo(3.00f, 13.91f); lineTo(3.00f, 10.09f); lineTo(5.56f, 10.15f)
            lineTo(6.14f, 8.75f); lineTo(4.28f, 6.99f); lineTo(6.99f, 4.28f)
            lineTo(8.75f, 6.14f); lineTo(10.15f, 5.56f); close()
            circle(12f, 12f, 2.9f)
        }
    }

    val Bell: ImageVector get() = IconfontIcons.Bell
    /** 信封：消息页「未读消息 / 私信消息」。 */
    val Mail: ImageVector by lazy {
        strokeIcon("mcm_mail") {
            moveTo(3.2f, 5.5f); lineTo(20.8f, 5.5f); lineTo(20.8f, 18.5f); lineTo(3.2f, 18.5f); close()
            moveTo(3.6f, 6.5f); lineTo(12f, 13.0f); lineTo(20.4f, 6.5f)
        }
    }
    val Camera: ImageVector by lazy {
        strokeIcon("mcm_camera") {
            moveTo(3.5f, 8.8f); lineTo(7.4f, 8.8f); lineTo(9f, 6.2f); lineTo(15f, 6.2f)
            lineTo(16.6f, 8.8f); lineTo(20.5f, 8.8f); lineTo(20.5f, 19.2f)
            lineTo(3.5f, 19.2f); close()
            circle(12f, 13.8f, 3.1f)
        }
    }

    val Location: ImageVector by lazy {
        strokeIcon("mcm_location") {
            moveTo(12f, 21.4f)
            curveTo(12f, 21.4f, 5f, 15f, 5f, 10f)
            curveTo(5f, 6.4f, 8.1f, 3.5f, 12f, 3.5f)
            curveTo(15.9f, 3.5f, 19f, 6.4f, 19f, 10f)
            curveTo(19f, 15f, 12f, 21.4f, 12f, 21.4f)
            close()
            circle(12f, 10f, 2.4f)
        }
    }

    val Check: ImageVector by lazy {
        strokeIcon("mcm_check") {
            moveTo(4.6f, 12.6f); lineTo(9.6f, 17.6f); lineTo(19.4f, 6.6f)
        }
    }

    /** 编辑 / 发帖（铅笔）。 */
    val Edit: ImageVector by lazy {
        strokeIcon("mcm_edit") {
            moveTo(4f, 20f); lineTo(4.8f, 16.2f); lineTo(16.6f, 4.4f)
            curveTo(17.2f, 3.8f, 18.2f, 3.8f, 18.8f, 4.4f)
            lineTo(19.6f, 5.2f)
            curveTo(20.2f, 5.8f, 20.2f, 6.8f, 19.6f, 7.4f)
            lineTo(7.8f, 19.2f); close()
            moveTo(14.8f, 6.2f); lineTo(17.8f, 9.2f)
        }
    }

    /** 发送（纸飞机）。 */
    val Send: ImageVector get() = IconfontIcons.Send

    // ── iconfont 新增图标（来源与 id 见 docs/iconfont-sources.md）──────────

    /** 多图 / 图片标记（iconfont #12005036）。 */
    val Images: ImageVector get() = IconfontIcons.Images

    /** 视频播放（iconfont #12005047）。 */
    val Play: ImageVector get() = IconfontIcons.Play

    /** 视频笔记类型（iconfont #12005042）。 */
    val Video: ImageVector get() = IconfontIcons.Video

    /** 置顶图钉（iconfont #16678809）。 */
    val Pin: ImageVector get() = IconfontIcons.Pin

    /** 举报旗帜（iconfont #12004955）。 */
    val Flag: ImageVector get() = IconfontIcons.Flag

    /** 话题 #（iconfont #11614038）。 */
    val Hashtag: ImageVector get() = IconfontIcons.Hashtag

    /** 话题别名。 */
    val Topic: ImageVector get() = IconfontIcons.Hashtag

    /** @ 提及（iconfont #12004986）。 */
    val At: ImageVector get() = IconfontIcons.At

    /** 表情（iconfont #12005045）。 */
    val Emoji: ImageVector get() = IconfontIcons.Emoji

    /** 语音 / 麦克风（iconfont #7458025）。 */
    val Mic: ImageVector get() = IconfontIcons.Mic

    /** 钱包（iconfont #12005085）。 */
    val Wallet: ImageVector get() = IconfontIcons.Wallet

    /** 订单（iconfont #23202063）。 */
    val Order: ImageVector get() = IconfontIcons.Order

    /** 购物车（iconfont #12004981）。 */
    val Cart: ImageVector get() = IconfontIcons.Cart

    /** 收货地址 / 定位针（iconfont #12005029）。 */
    val Address: ImageVector get() = IconfontIcons.Address

    /** 草稿 / 笔记文档（iconfont #12004968）。 */
    val Draft: ImageVector get() = IconfontIcons.Draft

    /** 打赏 / 礼物（iconfont #15927085）。 */
    val Gift: ImageVector get() = IconfontIcons.Gift

    /** 日历（iconfont #12004879）。 */
    val Calendar: ImageVector get() = IconfontIcons.Calendar

    /** 签到（iconfont #39397739）。 */
    val Checkin: ImageVector get() = IconfontIcons.Checkin

    /** 扫一扫（iconfont #12005015）。 */
    val Scan: ImageVector get() = IconfontIcons.Scan

    /** 等级 / 皇冠（iconfont #17082311）。 */
    val Crown: ImageVector get() = IconfontIcons.Crown

    /** 等级别名。 */
    val Level: ImageVector get() = IconfontIcons.Crown

    /** 勋章（iconfont #390039）。 */
    val Medal: ImageVector get() = IconfontIcons.Medal

    /** 客服 / 耳机（iconfont #12004944）。 */
    val Headset: ImageVector get() = IconfontIcons.Headset

    /** 删除 / 垃圾桶（iconfont #12004982）。 */
    val Trash: ImageVector get() = IconfontIcons.Trash

    /** 复制（iconfont #12004923）。 */
    val Copy: ImageVector get() = IconfontIcons.Copy

    /** 刷新（iconfont #12005053）。 */
    val Refresh: ImageVector get() = IconfontIcons.Refresh
}
