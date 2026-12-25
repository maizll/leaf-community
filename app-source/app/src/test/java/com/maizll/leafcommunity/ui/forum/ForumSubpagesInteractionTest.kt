package com.maizll.leafcommunity.ui.forum

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maizll.leafcommunity.data.api.forum.ModeratorStatus
import com.maizll.leafcommunity.data.api.forum.PlateAdminData
import com.maizll.leafcommunity.ui.common.McmState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 论坛子页（关注版块 / 版主中心 / 版块管理 / 内容审核台）接入共享交互组件后的状态映射测试（JVM，纯函数）。
 *
 * 覆盖：
 * - 关注版块与内容审核台四态映射；
 * - 版主中心与版块管理四态映射（含未登录空态与默认「加载失败」文案）。
 */
@RunWith(AndroidJUnit4::class)
class ForumSubpagesInteractionTest {

    @Test
    fun followPlatesAndAuditStates_mapStates() {
        // ── 关注版块 ──
        assertEquals(
            McmState.Loading,
            followPlatesStateOf(loading = true, itemsEmpty = true, error = null),
        )
        assertEquals(
            McmState.Error("网络异常"),
            followPlatesStateOf(loading = false, itemsEmpty = true, error = "网络异常"),
        )
        assertEquals(
            McmState.Empty,
            followPlatesStateOf(loading = false, itemsEmpty = true, error = null),
        )
        assertEquals(
            McmState.Content(Unit),
            followPlatesStateOf(loading = true, itemsEmpty = false, error = "旧错误"),
        )

        // ── 内容审核台 ──
        assertEquals(
            McmState.Loading,
            auditStateOf(loading = true, itemsEmpty = true, error = null),
        )
        assertEquals(
            McmState.Error("网络异常"),
            auditStateOf(loading = false, itemsEmpty = true, error = "网络异常"),
        )
        assertEquals(
            McmState.Empty,
            auditStateOf(loading = false, itemsEmpty = true, error = null),
        )
        assertEquals(
            McmState.Content(Unit),
            auditStateOf(loading = false, itemsEmpty = false, error = "旧错误"),
        )
    }

    @Test
    fun moderatorAndPlateAdminStates_mapStates() {
        // ── 版主中心 ──
        val logged = ModeratorStatus(logged = true, plates = emptyList(), pending = false, pendingPlate = "")
        val guest = ModeratorStatus(logged = false, plates = emptyList(), pending = false, pendingPlate = "")
        val content = moderatorStateOf(loading = false, info = logged, error = null)
        assertTrue(content is McmState.Content)
        assertEquals(logged, (content as McmState.Content).data)
        assertEquals(
            McmState.Empty,
            moderatorStateOf(loading = false, info = guest, error = null),
        )
        assertEquals(
            McmState.Loading,
            moderatorStateOf(loading = true, info = null, error = null),
        )
        assertEquals(
            McmState.Error("网络异常"),
            moderatorStateOf(loading = false, info = null, error = "网络异常"),
        )
        assertEquals(
            McmState.Error("加载失败"),
            moderatorStateOf(loading = false, info = null, error = null),
        )

        // ── 版块管理 ──
        val admin = PlateAdminData(logged = true, cats = emptyList(), mine = emptyList(), canAdd = true)
        val adminGuest = PlateAdminData(logged = false, cats = emptyList(), mine = emptyList(), canAdd = false)
        val adminContent = plateAdminStateOf(loading = false, data = admin, error = null)
        assertTrue(adminContent is McmState.Content)
        assertEquals(admin, (adminContent as McmState.Content).data)
        assertEquals(
            McmState.Empty,
            plateAdminStateOf(loading = false, data = adminGuest, error = null),
        )
        assertEquals(
            McmState.Loading,
            plateAdminStateOf(loading = true, data = null, error = null),
        )
        assertEquals(
            McmState.Error("网络异常"),
            plateAdminStateOf(loading = false, data = null, error = "网络异常"),
        )
        assertEquals(
            McmState.Error("加载失败"),
            plateAdminStateOf(loading = false, data = null, error = null),
        )
    }
}
