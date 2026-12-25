package com.maizll.leafcommunity.ui.reader

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maizll.leafcommunity.data.api.reader.ReaderComment
import com.maizll.leafcommunity.ui.common.HtmlContent
import com.maizll.leafcommunity.ui.theme.McmTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 评论内容 HTML 渲染测试（Robolectric，JVM 端）。
 *
 * 后端 get_comments 现在会在评论 content 中返回 `<img>` HTML；
 * 阅读页顶层评论、子回复气泡以及详情页评论都必须渲染成图片节点，而不是把 `<img ...>` 当文字显示。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
class ReaderCommentRenderTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun imgComment(id: Long, parent: Long = 0L, user: String = "张三") = ReaderComment(
        id = id,
        parent = parent,
        mine = false,
        user = user,
        avatar = "",
        content = "看看这张图<img class=\"box-img lazyload\" src=\"https://example.com/c.jpg\" alt=\"评论图片\">不错",
        time = "刚刚",
        adopted = false,
        canAdopt = false,
    )

    @Test
    fun commentRow_rendersHtmlImage_notRawTag() {
        composeRule.setContent {
            McmTheme {
                CommentRow(
                    comment = imgComment(1),
                    parentName = null,
                    onReply = {},
                    onDelete = {},
                    onLike = {},
                    onAdopt = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("评论图片").assertExists()
        composeRule.onNodeWithText("<img", substring = true).assertDoesNotExist()
    }

    @Test
    fun replyComment_keepsPrefixAndRendersHtmlImage() {
        composeRule.setContent {
            McmTheme {
                CommentRow(
                    comment = imgComment(2, parent = 9, user = "王五"),
                    parentName = "李四",
                    onReply = {},
                    onDelete = {},
                    onLike = {},
                    onAdopt = {},
                )
            }
        }

        composeRule.onNodeWithText("回复 @李四：").assertExists()
        composeRule.onNodeWithContentDescription("评论图片").assertExists()
        composeRule.onNodeWithText("<img", substring = true).assertDoesNotExist()
    }

    @Test
    fun htmlContent_imageClick_reportsAllImagesAndIndex() {
        var clickedImages: List<String> = emptyList()
        var clickedIndex = -1
        composeRule.setContent {
            McmTheme {
                HtmlContent(
                    html = "<img src=\"https://example.com/a.jpg\" alt=\"图一\">" +
                        "<img src=\"https://example.com/b.jpg\" alt=\"图二\">",
                    onImageClick = { images, index ->
                        clickedImages = images
                        clickedIndex = index
                    },
                )
            }
        }

        composeRule.onNodeWithContentDescription("图一").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(
            listOf("https://example.com/a.jpg", "https://example.com/b.jpg"),
            clickedImages,
        )
        assertEquals(0, clickedIndex)

        composeRule.onNodeWithContentDescription("图二").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(1, clickedIndex)
    }
}
