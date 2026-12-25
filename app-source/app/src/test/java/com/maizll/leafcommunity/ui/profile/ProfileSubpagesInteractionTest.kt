package com.maizll.leafcommunity.ui.profile

import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maizll.leafcommunity.data.api.profile.AddressItem
import com.maizll.leafcommunity.data.api.profile.AuthStatusInfo
import com.maizll.leafcommunity.data.api.profile.BanStatusInfo
import com.maizll.leafcommunity.data.api.profile.BindItem
import com.maizll.leafcommunity.data.api.profile.BindingsInfo
import com.maizll.leafcommunity.data.api.profile.ChargeInfo
import com.maizll.leafcommunity.data.api.profile.CheckinInfo
import com.maizll.leafcommunity.data.api.profile.DraftItem
import com.maizll.leafcommunity.data.api.profile.EarningsInfo
import com.maizll.leafcommunity.data.api.profile.IncomeSummary
import com.maizll.leafcommunity.data.api.profile.LevelInfo
import com.maizll.leafcommunity.data.api.profile.MedalsInfo
import com.maizll.leafcommunity.data.api.profile.NotifyItem
import com.maizll.leafcommunity.data.api.profile.RebateSummary
import com.maizll.leafcommunity.data.api.profile.UserListItem
import com.maizll.leafcommunity.data.api.profile.VipInfo
import com.maizll.leafcommunity.data.api.profile.WalletInfo
import com.maizll.leafcommunity.data.api.resource.ResourceHistoryItem
import com.maizll.leafcommunity.ui.common.McmState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 个人中心子页第一批（钱包/充值/签到/等级/勋章）接入共享交互组件后的状态映射测试（JVM，纯函数）。
 */
@RunWith(AndroidJUnit4::class)
class ProfileSubpagesInteractionTest {

    private fun mockWallet() = WalletInfo(
        logged = true,
        enabled = true,
        balance = 1.5,
        points = 10,
        records = emptyList(),
        chargeUrl = "",
        hasLite = false,
    )

    private fun mockChargeInfo() = ChargeInfo(
        balance = 1.5,
        points = 10,
        options = emptyList(),
        payee = "",
        applies = emptyList(),
    )

    private fun mockCheckinInfo() = CheckinInfo(
        isLogin = true,
        enabled = true,
        checked = false,
        all = 0,
        continuous = 0,
        max = 7,
        todayPoints = 0,
        todayIntegral = 0,
        nextPoints = 0,
        nextIntegral = 0,
        nextDay = 1,
        rewards = emptyList(),
        records = emptyList(),
        points = 0,
        integral = 0,
        level = 0,
    )

    private fun mockLevelInfo() = LevelInfo(
        logged = true,
        level = 1,
        levelName = "Lv.1",
        maxLevel = 10,
        integral = 0,
        nextIntegral = 100,
        percent = 0,
        isMax = false,
        todayIntegral = 0,
        dayMax = 0,
        tips = emptyList(),
        detail = emptyList(),
    )

    private fun mockMedalsInfo() = MedalsInfo(
        logged = true,
        enabled = true,
        total = 0,
        owned = 0,
        wearing = "",
        groups = emptyList(),
    )

    @Test
    fun walletAndChargeStates_mapStates() {
        // ── 钱包 ──
        assertEquals(McmState.Loading, walletStateOf(WalletUi.Loading))
        assertEquals(McmState.Error("网络异常"), walletStateOf(WalletUi.Error("网络异常")))
        val wallet = mockWallet()
        val walletContent = walletStateOf(WalletUi.Loaded(wallet))
        assertTrue(walletContent is McmState.Content)
        assertEquals(wallet, (walletContent as McmState.Content).data)

        // ── 充值 ──
        val charge = mockChargeInfo()
        assertEquals(
            McmState.Loading,
            chargeStateOf(loading = true, info = null, error = null),
        )
        assertEquals(
            McmState.Error("网络异常"),
            chargeStateOf(loading = false, info = null, error = "网络异常"),
        )
        assertEquals(
            McmState.Error("加载失败"),
            chargeStateOf(loading = false, info = null, error = null),
        )
        val chargeContent = chargeStateOf(loading = false, info = charge, error = "旧错误")
        assertTrue(chargeContent is McmState.Content)
        assertEquals(charge, (chargeContent as McmState.Content).data)
    }

    @Test
    fun checkinLevelMedalsStates_mapStates() {
        // ── 签到 ──
        val checkin = mockCheckinInfo()
        assertEquals(
            McmState.Loading,
            checkinStateOf(loading = true, info = null, error = null),
        )
        assertEquals(
            McmState.Error("网络异常"),
            checkinStateOf(loading = false, info = null, error = "网络异常"),
        )
        assertEquals(
            McmState.Error("加载失败"),
            checkinStateOf(loading = false, info = null, error = null),
        )
        val checkinContent = checkinStateOf(loading = false, info = checkin, error = null)
        assertTrue(checkinContent is McmState.Content)
        assertEquals(checkin, (checkinContent as McmState.Content).data)

        // ── 等级 ──
        val level = mockLevelInfo()
        assertEquals(
            McmState.Loading,
            levelStateOf(loading = true, info = null, error = null),
        )
        assertEquals(
            McmState.Error("网络异常"),
            levelStateOf(loading = false, info = null, error = "网络异常"),
        )
        assertEquals(
            McmState.Error("加载失败"),
            levelStateOf(loading = false, info = null, error = null),
        )
        val levelContent = levelStateOf(loading = false, info = level, error = null)
        assertTrue(levelContent is McmState.Content)
        assertEquals(level, (levelContent as McmState.Content).data)

        // ── 勋章 ──
        val medals = mockMedalsInfo()
        assertEquals(
            McmState.Loading,
            medalsStateOf(loading = true, info = null, error = null),
        )
        assertEquals(
            McmState.Error("网络异常"),
            medalsStateOf(loading = false, info = null, error = "网络异常"),
        )
        assertEquals(
            McmState.Error("加载失败"),
            medalsStateOf(loading = false, info = null, error = null),
        )
        val medalsContent = medalsStateOf(loading = false, info = medals, error = null)
        assertTrue(medalsContent is McmState.Content)
        assertEquals(medals, (medalsContent as McmState.Content).data)
    }

    private fun mockNotifyItems() = listOf(
        NotifyItem(key = "posts", name = "文章更新", desc = "关注的作者发布新文章", receive = true),
        NotifyItem(key = "like", name = "点赞提醒", desc = "收到新的点赞", receive = false),
    )

    private fun mockBindingsInfo() = BindingsInfo(
        logged = true,
        phone = BindItem(bound = false, masked = "", name = "", title = "手机号"),
        email = BindItem(bound = true, masked = "a***@example.com", name = "", title = "邮箱"),
        wechat = BindItem(bound = false, masked = "", name = "", title = "微信"),
        qq = BindItem(bound = false, masked = "", name = "", title = "QQ"),
        providers = emptyList(),
    )

    private fun mockBanStatus() = BanStatusInfo(
        banned = true,
        type = 1,
        reason = "刷屏",
        desc = "",
        time = "2026-12-20",
        expire = "",
        pending = false,
        noAppeal = false,
        noAppealDesc = "",
        appealKeys = listOf("申诉说明"),
        appealDesc = "",
    )

    private fun mockAuthStatus(logged: Boolean = true) = AuthStatusInfo(
        logged = logged,
        authed = false,
        pending = false,
        name = "",
        desc = "",
    )

    @Test
    fun notifyAndBindingsStates_mapStates() {
        // ── 通知偏好 ──
        val notifyItems = mockNotifyItems()
        assertEquals(
            McmState.Loading,
            notifyStateOf(loading = true, items = null, error = null),
        )
        assertEquals(
            McmState.Error("网络异常"),
            notifyStateOf(loading = false, items = null, error = "网络异常"),
        )
        assertEquals(
            McmState.Error("加载失败"),
            notifyStateOf(loading = false, items = null, error = null),
        )
        val notifyContent = notifyStateOf(loading = false, items = notifyItems, error = "旧错误")
        assertTrue(notifyContent is McmState.Content)
        assertEquals(notifyItems, (notifyContent as McmState.Content).data)

        // ── 账户与安全 ──
        val bindings = mockBindingsInfo()
        assertEquals(
            McmState.Loading,
            bindingsStateOf(loading = true, info = null, error = null),
        )
        assertEquals(
            McmState.Error("网络异常"),
            bindingsStateOf(loading = false, info = null, error = "网络异常"),
        )
        assertEquals(
            McmState.Error("加载失败"),
            bindingsStateOf(loading = false, info = null, error = null),
        )
        val bindingsContent = bindingsStateOf(loading = false, info = bindings, error = "旧错误")
        assertTrue(bindingsContent is McmState.Content)
        assertEquals(bindings, (bindingsContent as McmState.Content).data)
    }

    @Test
    fun banAppealAndAuthApplyStates_mapStates() {
        // ── 封禁申诉 ──
        val ban = mockBanStatus()
        assertEquals(
            McmState.Loading,
            banAppealStateOf(loading = true, status = null, error = null),
        )
        assertEquals(
            McmState.Error("网络异常"),
            banAppealStateOf(loading = false, status = null, error = "网络异常"),
        )
        assertEquals(
            McmState.Error("加载失败"),
            banAppealStateOf(loading = false, status = null, error = null),
        )
        val banContent = banAppealStateOf(loading = false, status = ban, error = "旧错误")
        assertTrue(banContent is McmState.Content)
        assertEquals(ban, (banContent as McmState.Content).data)

        // ── 身份认证 ──
        val auth = mockAuthStatus(logged = true)
        assertEquals(
            McmState.Loading,
            authApplyStateOf(loading = true, status = null, error = null),
        )
        assertEquals(
            McmState.Error("网络异常"),
            authApplyStateOf(loading = false, status = null, error = "网络异常"),
        )
        assertEquals(
            McmState.Error("加载失败"),
            authApplyStateOf(loading = false, status = null, error = null),
        )
        assertEquals(
            McmState.Empty,
            authApplyStateOf(loading = false, status = mockAuthStatus(logged = false), error = null),
        )
        val authContent = authApplyStateOf(loading = false, status = auth, error = "旧错误")
        assertTrue(authContent is McmState.Content)
        assertEquals(auth, (authContent as McmState.Content).data)
    }

    private fun mockVipInfo(enabled: Boolean = true) = VipInfo(
        enabled = enabled,
        logged = true,
        level = 0,
        levelName = "",
        expDate = "",
        permanent = false,
        canPay = true,
        canRenew = false,
        canUpgrade = false,
        pointsExchange = false,
        levels = emptyList(),
    )

    private fun mockEarningsInfo(incomeEnabled: Boolean = true, rebateEnabled: Boolean = true) = EarningsInfo(
        income = IncomeSummary(
            enabled = incomeEnabled,
            todaySum = 0.0,
            todayCount = 0,
            allSum = 0.0,
            allCount = 0,
            posts = 0,
            ratio = 0.0,
        ),
        rebate = RebateSummary(
            enabled = rebateEnabled,
            allSum = 0.0,
            allCount = 0,
            effectiveSum = 0.0,
            effectiveCount = 0,
            ratio = 0.0,
            withdrawPending = false,
        ),
    )

    private fun mockDraft() = DraftItem(
        id = 1L,
        title = "草稿",
        excerpt = "摘要",
        type = "article",
        time = "刚刚",
    )

    private fun mockDownload() = ResourceHistoryItem(
        id = 1L,
        title = "资源",
        cover = "",
        version = "1.0",
        platform = "Android",
        time = "刚刚",
    )

    @Test
    fun vipAndEarningsStates_mapStates() {
        // ── 我的会员 ──
        assertEquals(
            McmState.Loading,
            vipStateOf(loading = true, info = null, error = null),
        )
        assertEquals(
            McmState.Error("网络异常"),
            vipStateOf(loading = false, info = null, error = "网络异常"),
        )
        assertEquals(
            McmState.Error("加载失败"),
            vipStateOf(loading = false, info = null, error = null),
        )
        assertEquals(
            McmState.Empty,
            vipStateOf(loading = false, info = mockVipInfo(enabled = false), error = null),
        )
        val vip = mockVipInfo()
        val vipContent = vipStateOf(loading = false, info = vip, error = "旧错误")
        assertTrue(vipContent is McmState.Content)
        assertEquals(vip, (vipContent as McmState.Content).data)

        // ── 创作分成 / 推广中心 ──
        assertEquals(
            McmState.Loading,
            earningsStateOf(loading = true, info = null, error = null),
        )
        assertEquals(
            McmState.Error("网络异常"),
            earningsStateOf(loading = false, info = null, error = "网络异常"),
        )
        assertEquals(
            McmState.Error("加载失败"),
            earningsStateOf(loading = false, info = null, error = null),
        )
        assertEquals(
            McmState.Empty,
            earningsStateOf(
                loading = false,
                info = mockEarningsInfo(incomeEnabled = false, rebateEnabled = false),
                error = null,
            ),
        )
        val earnings = mockEarningsInfo(incomeEnabled = true, rebateEnabled = false)
        val earningsContent = earningsStateOf(loading = false, info = earnings, error = "旧错误")
        assertTrue(earningsContent is McmState.Content)
        assertEquals(earnings, (earningsContent as McmState.Content).data)
    }

    @Test
    fun rewardsDownloadsDraftsStates_mapStates() {
        // ── 打赏收款设置 ──
        assertEquals(
            McmState.Loading,
            rewardsStateOf(loading = true, loaded = false, error = null),
        )
        assertEquals(
            McmState.Error("网络异常"),
            rewardsStateOf(loading = false, loaded = false, error = "网络异常"),
        )
        assertEquals(
            McmState.Content(Unit),
            rewardsStateOf(loading = false, loaded = true, error = "旧错误"),
        )

        // ── 下载记录 ──
        val download = mockDownload()
        assertEquals(
            McmState.Loading,
            downloadsStateOf(loading = true, items = null, error = null),
        )
        assertEquals(
            McmState.Error("网络异常"),
            downloadsStateOf(loading = false, items = null, error = "网络异常"),
        )
        assertEquals(
            McmState.Empty,
            downloadsStateOf(loading = false, items = emptyList(), error = null),
        )
        assertEquals(
            McmState.Empty,
            downloadsStateOf(loading = false, items = null, error = null),
        )
        val downloadsContent = downloadsStateOf(loading = false, items = listOf(download), error = "旧错误")
        assertTrue(downloadsContent is McmState.Content)
        assertEquals(listOf(download), (downloadsContent as McmState.Content).data)

        // ── 草稿箱 ──
        val draft = mockDraft()
        assertEquals(
            McmState.Loading,
            draftsStateOf(loading = true, items = null, error = null),
        )
        assertEquals(
            McmState.Error("网络异常"),
            draftsStateOf(loading = false, items = null, error = "网络异常"),
        )
        assertEquals(
            McmState.Content(emptyList<DraftItem>()),
            draftsStateOf(loading = false, items = null, error = null),
        )
        val draftsContent = draftsStateOf(loading = false, items = listOf(draft), error = "旧错误")
        assertTrue(draftsContent is McmState.Content)
        assertEquals(listOf(draft), (draftsContent as McmState.Content).data)
    }

    private fun mockAddress() = AddressItem(
        id = "a1",
        name = "张三",
        phone = "13800138000",
        province = "浙江省",
        city = "杭州市",
        address = "西湖区 1 号",
        isDefault = true,
    )

    private fun mockUserListItem() = UserListItem(
        id = 9L,
        name = "李四",
        avatar = "",
        lv = 2,
        desc = "签名",
    )

    @Test
    fun addressAndUserListStates_mapStates() {
        // ── 收货地址簿 ──
        val address = mockAddress()
        assertEquals(
            McmState.Loading,
            addressStateOf(loading = true, items = null, error = null),
        )
        assertEquals(
            McmState.Error("网络异常"),
            addressStateOf(loading = false, items = null, error = "网络异常"),
        )
        assertEquals(
            McmState.Content(emptyList<AddressItem>()),
            addressStateOf(loading = false, items = null, error = null),
        )
        val addressContent = addressStateOf(loading = false, items = listOf(address), error = "旧错误")
        assertTrue(addressContent is McmState.Content)
        assertEquals(listOf(address), (addressContent as McmState.Content).data)

        // ── 关注 / 粉丝列表 ──
        val user = mockUserListItem()
        assertEquals(
            McmState.Loading,
            userListStateOf(loading = true, items = emptyList(), error = null),
        )
        assertEquals(
            McmState.Error("网络异常"),
            userListStateOf(loading = false, items = emptyList(), error = "网络异常"),
        )
        assertEquals(
            McmState.Error("加载失败"),
            userListStateOf(loading = false, items = emptyList(), error = "   "),
        )
        assertEquals(
            McmState.Empty,
            userListStateOf(loading = false, items = emptyList(), error = null),
        )
        val userListContent = userListStateOf(loading = false, items = listOf(user), error = "旧错误")
        assertTrue(userListContent is McmState.Content)
        assertEquals(listOf(user), (userListContent as McmState.Content).data)
    }

    @Test
    fun oauthStates_mapStates() {
        // ── 第三方 OAuth 授权页 ──
        assertEquals(
            McmState.Loading,
            oauthStateOf(loading = true, error = null, url = null),
        )
        assertEquals(
            McmState.Error("站点未返回可用的微信授权地址"),
            oauthStateOf(loading = false, error = "站点未返回可用的微信授权地址", url = null),
        )
        assertEquals(
            McmState.Error("授权页打开失败"),
            oauthStateOf(loading = false, error = "   ", url = null),
        )
        val url = "https://example.com/oauth/weixin"
        val oauthContent = oauthStateOf(loading = false, error = "旧错误", url = url)
        assertTrue(oauthContent is McmState.Content)
        assertEquals(url, (oauthContent as McmState.Content).data)
        assertTrue(oauthStateOf(loading = false, error = null, url = url) is McmState.Content)
    }

    @Test
    fun profileTools_useFourColumns_forHybridGrid() {
        // S2+S3 混合定稿：常用功能改 4 列宫格（原 5 列）；≤4 个入口按实际数量等分
        assertEquals(4, profileToolColumns(10))
        assertEquals(4, profileToolColumns(8))
        assertEquals(3, profileToolColumns(3))
    }
}
