package com.maizll.leafcommunity.ui.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 全屏二级页（overlay）的栈项。
 * [content] 是页面自己给出的 Composable，页面发布后压栈即可，无需改 McmApp 或注册路由表，
 * 并行开发时各页面只改各自包，不会互相冲突。
 */
data class McmOverlay(
    /** push 时分配的单调自增唯一键：title 会重名（登录×23/帖子详情×12），
     *  无捕获 content lambda 又会被编译器单例化（连续 push 同页 equals 相等），
     *  AnimatedContent 的 contentKey 只能认它。 */
    val id: Int,
    val title: String,
    val content: @Composable (McmNavigator) -> Unit,
    /** 页面自带顶栏（如全屏深色短视频/短剧页）时置 true，壳层不再叠加通用白色顶栏。 */
    val ownTopBar: Boolean = false,
    /** 页面为全屏/全出血（播放器、短视频/短剧等）时置 true，正文内容不套 840dp 限宽容器。 */
    val fullBleed: Boolean = false,
)

/**
 * 轻量导航状态机（不引 navigation-compose）：
 *  - 一级页面：5 个底部 tab，[tab] 保存当前选中项
 *  - 二级页面：全屏 overlay 栈（detail / publish / login 等），隐藏底栏，顶栏自动带返回
 *
 * 约定：
 *  - 页面内用 `val nav = LocalMcmNavigator.current`
 *  - 打开详情：`nav.push("帖子详情") { PostDetailScreen(postId) }`
 *  - 从详情跳聊天/登录等：`nav.push("登录") { LoginScreen(...) }` 可叠加多级
 *  - 切换一级 tab：`nav.switchTab(BottomTab.SHOP)`（会清空 overlay 栈）
 *  - 返回：`nav.back()`；系统返回键由 McmApp 的 BackHandler 处理
 */
@Stable
class McmNavigator {

    var tab by mutableStateOf(BottomTab.HOME)
        private set

    private val stack = mutableStateListOf<McmOverlay>()

    /** overlay 单调自增 id（UI 线程串行调用，普通 Int 足够） */
    private var nextOverlayId = 0

    val overlay: McmOverlay? get() = stack.lastOrNull()

    val canGoBack: Boolean get() = stack.isNotEmpty()

    fun switchTab(target: BottomTab) {
        stack.clear()
        tab = target
    }

    fun push(
        title: String,
        ownTopBar: Boolean = false,
        fullBleed: Boolean = false,
        content: @Composable (McmNavigator) -> Unit,
    ) {
        stack.add(McmOverlay(id = ++nextOverlayId, title = title, content = content, ownTopBar = ownTopBar, fullBleed = fullBleed))
    }

    /** @return true 表示消费了本次返回（栈非空已弹出一页） */
    fun back(): Boolean {
        if (stack.isEmpty()) return false
        stack.removeAt(stack.lastIndex)
        return true
    }

    /** 回到一级页面（清空所有 overlay）。 */
    fun popToTab() {
        stack.clear()
    }
}

val LocalMcmNavigator = staticCompositionLocalOf<McmNavigator> {
    error("LocalMcmNavigator 未提供：请在 McmApp 内使用")
}


/** 再次点击当前底栏 tab 时的计数：页面据此回到顶部（微信 / 小红书等通用习惯）。 */
object McmTabReselect {
    var tick by mutableIntStateOf(0)
}
