package com.maizll.leafcommunity.ui.reader

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * 阅读页专用线性图标（点赞/收藏/评论/关闭）。共享的 ui/common/McmIcons 没有这几枚，
 * 又不允许改共享文件，所以在自己包内按同一套 24×24 描边风格补上。
 *
 * LikeFilled / StarFilled 是激活态用的实心版本，小红书点赞/收藏后图标会“填满”变红。
 */
object ReaderIcons {

    private fun strokeIcon(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = block,
            )
        }.build()

    private fun fillIcon(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                pathBuilder = block,
            )
        }.build()

    private val likePath: PathBuilder.() -> Unit = {
        moveTo(12f, 20.5f)
        curveTo(10.2f, 18.9f, 4f, 14.2f, 4f, 9.5f)
        curveTo(4f, 7f, 5.9f, 5f, 8.3f, 5f)
        curveTo(9.9f, 5f, 11.3f, 5.9f, 12f, 7.2f)
        curveTo(12.7f, 5.9f, 14.1f, 5f, 15.7f, 5f)
        curveTo(18.1f, 5f, 20f, 7f, 20f, 9.5f)
        curveTo(20f, 14.2f, 13.8f, 18.9f, 12f, 20.5f)
        close()
    }

    private val starPath: PathBuilder.() -> Unit = {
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

    val Like: ImageVector by lazy { strokeIcon("mcm_reader_like", likePath) }

    val LikeFilled: ImageVector by lazy { fillIcon("mcm_reader_like_filled", likePath) }

    val Star: ImageVector by lazy { strokeIcon("mcm_reader_star", starPath) }

    val StarFilled: ImageVector by lazy { fillIcon("mcm_reader_star_filled", starPath) }

    val Comment: ImageVector by lazy {
        strokeIcon("mcm_reader_comment") {
            moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 17f)
            lineTo(12f, 17f); lineTo(8f, 21f); lineTo(8f, 17f)
            lineTo(4f, 17f); close()
            moveTo(8f, 10f); lineTo(16f, 10f)
            moveTo(8f, 13.5f); lineTo(13f, 13.5f)
        }
    }

    val Close: ImageVector by lazy {
        strokeIcon("mcm_reader_close") {
            moveTo(6f, 6f); lineTo(18f, 18f)
            moveTo(18f, 6f); lineTo(6f, 18f)
        }
    }
}
