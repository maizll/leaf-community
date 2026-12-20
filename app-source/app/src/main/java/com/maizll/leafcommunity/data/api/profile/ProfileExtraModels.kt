package com.maizll.leafcommunity.data.api.profile

import com.maizll.leafcommunity.data.PostItem

/** 充值方式（mobile_community_charge_info 的 options 项）。 */
data class ChargeOption(
    val key: String,
    val name: String,
    val desc: String,
)

/** 线下转账申请记录（表 mcp_charge_apply）。 */
data class ChargeApply(
    val id: Long,
    val amount: String,
    val status: Int,
    val createTime: String,
    val note: String,
)

/** 充值页数据：mobile_community_charge_info。 */
data class ChargeInfo(
    val balance: Double,
    val points: Int,
    val options: List<ChargeOption>,
    val payee: String,
    val applies: List<ChargeApply>,
) {
    val hasCard: Boolean get() = options.any { it.key == "card" }
    val hasOffline: Boolean get() = options.any { it.key == "offline" }
}

/** 卡密充值结果：mobile_community_charge_card。 */
data class ChargeCardResult(
    val type: String,
    val amount: String,
    val balance: Double,
    val points: Int,
)

/** 收货地址（mobile_community_get_addresses 的 items 项）。 */
data class AddressItem(
    val id: String,
    val name: String,
    val phone: String,
    val province: String,
    val city: String,
    val address: String,
    val isDefault: Boolean,
) {
    val fullAddress: String
        get() = listOf(province, city, address).filter { it.isNotBlank() }.joinToString(" ")
}

data class AddressBook(
    val logged: Boolean,
    val items: List<AddressItem>,
)

/** 草稿（post_status=draft 的自己的帖子）。 */
data class DraftItem(
    val id: Long,
    val title: String,
    val excerpt: String,
    val type: String,
    val time: String,
    /** 草稿原始正文 HTML（「继续编辑」回填发布页用；旧插件不下发时为空串）。 */
    val content: String = "",
)

data class DraftList(
    val logged: Boolean,
    val items: List<DraftItem>,
)

/** 打赏收款设置：mobile_community_get_rewards。 */
data class RewardsInfo(
    val logged: Boolean,
    val title: String,
    val wechatId: Int,
    val alipayId: Int,
    val wechatUrl: String,
    val alipayUrl: String,
)

/** 图片上传结果：mobile_community_upload_image。 */
data class UploadResult(
    val id: Long,
    val url: String,
)

data class LevelTip(
    val key: String,
    val name: String,
    val value: Int,
)

data class LevelLog(
    val name: String,
    val value: Int,
    val integral: Int,
    val time: String,
)

/** 我的等级：mobile_community_get_level。 */
data class LevelInfo(
    val logged: Boolean,
    val level: Int,
    val levelName: String,
    val maxLevel: Int,
    val integral: Int,
    val nextIntegral: Int,
    val percent: Int,
    val isMax: Boolean,
    val todayIntegral: Int,
    val dayMax: Int,
    val tips: List<LevelTip>,
    val detail: List<LevelLog>,
)

/** 注册人机验证题目：image 图形验证码 / slider 滑块拼图。 */
data class SignupCaptcha(
    val type: String = "image",
    val token: String = "",
    val img: String = "",
    val bg: String = "",
    val piece: String = "",
    val y: Int = 0,
    val width: Int = 278,
    val height: Int = 170,
    val pieceSize: Int = 42,
    val hint: String = "",
)

/** 身份认证状态：mobile_community_auth_status。 */
data class AuthStatusInfo(
    val logged: Boolean,
    val authed: Boolean,
    val pending: Boolean,
    val name: String,
    val desc: String,
)

/** 禁封状态：mobile_community_ban_status（含主题申诉表单契约）。 */
data class BanStatusInfo(
    val banned: Boolean,
    val type: Int,
    val reason: String,
    val desc: String,
    val time: String,
    val expire: String,
    val pending: Boolean,
    val noAppeal: Boolean,
    val noAppealDesc: String,
    val appealKeys: List<String>,
    val appealDesc: String,
)

/** 单个账号绑定项。手机/邮箱用 masked，第三方用 name。 */
data class BindItem(
    val bound: Boolean,
    val masked: String,
    val name: String,
    val title: String,
)

/** 第三方账号绑定项：type 为 qq/weixin/weibo/github 等主题渠道。 */
data class OAuthBindItem(
    val type: String,
    val title: String,
    val bound: Boolean,
    val name: String,
)

/** 账户与安全：mobile_community_get_bindings。 */
data class BindingsInfo(
    val logged: Boolean,
    val phone: BindItem,
    val email: BindItem,
    val wechat: BindItem,
    val qq: BindItem,
    val providers: List<OAuthBindItem> = emptyList(),
)

data class MedalItem(
    val name: String,
    val desc: String,
    val icon: String,
    val owned: Boolean,
    val wearing: Boolean,
    val time: String,
)

data class MedalGroup(
    val cat: String,
    val items: List<MedalItem>,
)

/** 我的勋章：mobile_community_get_medals。 */
data class MedalsInfo(
    val logged: Boolean,
    val enabled: Boolean,
    val total: Int,
    val owned: Int,
    val wearing: String,
    val groups: List<MedalGroup>,
)

data class NotifyItem(
    val key: String,
    val name: String,
    val desc: String,
    val receive: Boolean,
)

data class NotifyPrefsInfo(
    val logged: Boolean,
    val items: List<NotifyItem>,
)

/** 资料隐私（子比 privacy user meta），true 表示隐藏。 */
data class PrivacyPrefs(
    val hideList: Boolean = false,
    val hideFollow: Boolean = false,
    val hideLike: Boolean = false,
    val hideFavorite: Boolean = false,
) {
    fun toParams(): Map<String, String> = mapOf(
        "hide_list" to if (hideList) "1" else "0",
        "hide_follow" to if (hideFollow) "1" else "0",
        "hide_like" to if (hideLike) "1" else "0",
        "hide_favorite" to if (hideFavorite) "1" else "0",
    )
}

/** 「我的」页内容 tab 列表页。 */
data class MyPostsPage(
    val items: List<PostItem>,
    val hasMore: Boolean,
    val total: Int,
)

/** 编辑资料返回值：mobile_community_update_profile。 */
data class UpdatedProfile(
    val name: String,
    val desc: String,
    val avatar: String,
)


/** 关注 / 粉丝列表项（mobile_community_get_user_list）。 */
data class UserListItem(
    val id: Long,
    val name: String,
    val avatar: String,
    val lv: Int,
    val desc: String,
)


/** 会员套餐。 */
data class VipMethod(val key: String, val name: String)

data class VipProduct(
    val key: String,
    val price: Double,
    val showPrice: Double,
    val tag: String,
    val timeTag: String,
)

/** 会员等级。 */
data class VipLevel(
    val level: Int,
    val name: String,
    val current: Boolean,
    val equity: String,
    val products: List<VipProduct>,
)

/** 我的会员中心（mobile_community_get_vip）。 */
data class PointsProduct(
    val id: String = "",
    val level: Int = 0,
    val name: String = "",
    val points: Int = 0,
    val time: String = "",
    val unit: String = "",
)

data class VipInfo(
    val enabled: Boolean,
    val logged: Boolean,
    val level: Int,
    val levelName: String,
    val expDate: String,
    val permanent: Boolean,
    val canPay: Boolean,
    val canRenew: Boolean,
    val canUpgrade: Boolean,
    val pointsExchange: Boolean,
    val levels: List<VipLevel>,
    val renewProducts: List<VipProduct> = emptyList(),
    val upgradeProducts: List<VipProduct> = emptyList(),
    val userPoints: Int = 0,
    val pointsNonce: String = "",
    val pointsProducts: List<PointsProduct> = emptyList(),
    val submitNonce: String = "",
    val methods: List<VipMethod> = emptyList(),
)


data class IncomeSummary(
    val enabled: Boolean,
    val todaySum: Double,
    val todayCount: Int,
    val allSum: Double,
    val allCount: Int,
    val posts: Int,
    val ratio: Double,
)

data class RebateSummary(
    val enabled: Boolean,
    val allSum: Double,
    val allCount: Int,
    val effectiveSum: Double,
    val effectiveCount: Int,
    val ratio: Double,
    val withdrawPending: Boolean,
)

data class EarningOrder(
    val id: Long,
    val orderNum: String,
    val title: String,
    val type: String,
    val time: String,
    val amount: Double,
    val status: Int,
    val statusText: String,
)

data class EarningsInfo(
    val income: IncomeSummary,
    val rebate: RebateSummary,
    val incomeOrders: List<EarningOrder> = emptyList(),
    val rebateOrders: List<EarningOrder> = emptyList(),
    val rebateLink: String = "",
)


data class WithdrawRecord(
    val id: Long,
    val title: String,
    val time: String,
    val amount: Double,
    val fee: Double,
    val status: Int,
    val statusText: String,
    val message: String,
)

data class WithdrawInfo(
    val enabled: Boolean,
    val collectionOk: Boolean,
    val available: Double,
    val rebateSum: Double,
    val incomeSum: Double,
    val balanceSum: Double,
    val lowest: Double,
    val feePercent: Double,
    val pendingPrice: Double,
    val textDetails: String,
    val records: List<WithdrawRecord> = emptyList(),
    val userId: Long = 0L,
    val applyNonce: String = "",
    val rebateIds: String = "",
    val incomeIds: String = "",
    val effectiveSum: Double = 0.0,
    val collectionWechat: String = "",
    val collectionAlipay: String = "",
    val collectionAccount: String = "",
)


data class PostPayInfo(
    val payType: Int,
    val payModo: String,
    val price: Double,
    val priceUnit: String,
    val methods: List<VipMethod>,
    val submitNonce: String,
)


data class PostRewardInfo(
    val enabled: Boolean,
    val wechat: String,
    val alipay: String,
    val text: String,
    val author: String,
)
