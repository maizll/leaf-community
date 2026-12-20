package com.maizll.leafcommunity.data.api.profile

import com.maizll.leafcommunity.data.ApiClient
import com.maizll.leafcommunity.data.ApiException
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.data.session.NonceStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * 钱包（子比支付 user meta）——对应 mobile_community_get_wallet。
 * 后端字段：logged / enabled / payOn / balance / points / records / chargeUrl / hasLite。
 */
data class WalletRecord(
    val type: String,
    val desc: String,
    val value: Double,
    val time: String,
)

data class WalletInfo(
    val logged: Boolean,
    val enabled: Boolean,
    val balance: Double,
    val points: Int,
    val records: List<WalletRecord>,
    val pointRecords: List<WalletRecord> = emptyList(),
    val chargeUrl: String,
    val hasLite: Boolean,
    val todayFreePoints: Int = 0,
    val freePointsMax: Int = 0,
    val pointsTasks: List<PointsTask> = emptyList(),
)

data class PointsTask(
    val key: String = "",
    val title: String = "",
    val desc: String = "",
    val points: Int = 0,
)

/**
 * 签到——对应 mobile_community_checkin（写接口，走 postWrite 自动带 _mcp_nonce）。
 * 后端返回：data = { checked, msg, detail: { all, continuous, max } }。
 */
data class CheckinResult(
    val checked: Boolean,
    val msg: String,
    val all: Int,
    val continuous: Int,
    val max: Int,
)

/** 连续签到周期里某一天的奖励。 */
data class CheckinReward(val day: Int, val points: Int, val integral: Int)

/** 一条签到记录（主题 checkin_detail 里的一天）。 */
data class CheckinRecord(val date: String, val points: Int, val integral: Int, val time: String)

/** 签到页数据（mobile_community_checkin_info）。 */
data class CheckinInfo(
    val isLogin: Boolean,
    val enabled: Boolean,
    val checked: Boolean,
    val all: Int,
    val continuous: Int,
    val max: Int,
    val todayPoints: Int,
    val todayIntegral: Int,
    val nextPoints: Int,
    val nextIntegral: Int,
    val nextDay: Int,
    val rewards: List<CheckinReward>,
    val records: List<CheckinRecord>,
    val points: Int,
    val integral: Int,
    val level: Int,
)

/**
 * 「我的」页专用接口层：只做参数拼接与模型映射，不缓存登录态。
 * 登录 / 登出 / 当前用户资料统一走 data.session.Session。
 */
object ProfileApi {

    /** 钱包信息。未登录时 logged=false（接口不抛错）。 */
    suspend fun getWallet(): WalletInfo {
        val env = ApiClient.post("mobile_community_get_wallet", emptyMap())
        val o = env.data.firstOrNull()
            ?: return WalletInfo(
                logged = false,
                enabled = false,
                balance = 0.0,
                points = 0,
                records = emptyList(),
                pointRecords = emptyList(),
                chargeUrl = "",
                hasLite = false,
            )
        return WalletInfo(
            logged = o.optInt("logged", 0) != 0,
            enabled = o.optInt("enabled", 0) != 0,
            balance = o.dbl("balance"),
            points = o.optInt("points", 0),
            records = parseRecords(o),
            pointRecords = parseRecords(o, "point_records"),
            chargeUrl = o.optString("chargeUrl", ""),
            hasLite = o.optInt("hasLite", 0) != 0,
            todayFreePoints = o.optInt("todayFreePoints", 0),
            freePointsMax = o.optInt("freePointsMax", 0),
            pointsTasks = (0 until (o.optJSONArray("pointsTasks")?.length() ?: 0)).mapNotNull { i ->
                val t = o.optJSONArray("pointsTasks")?.optJSONObject(i) ?: return@mapNotNull null
                PointsTask(
                    key = t.optString("key", ""),
                    title = t.optString("title", ""),
                    desc = t.optString("desc", ""),
                    points = t.optInt("points", 0),
                )
            },
        )
    }

    /**
     * 签到页数据（只读，游客可访问）。
     * 旧插件没有这个 action 时接口会返回错误，调用方需自己 try/catch 并退回只用 checkin()。
     */
    suspend fun checkinInfo(): CheckinInfo {
        val env = ApiClient.post("mobile_community_checkin_info", emptyMap())
        val o = env.data.firstOrNull() ?: JSONObject()
        val todayObj = o.optJSONObject("today")
        val nextObj = o.optJSONObject("next")
        val rewards = o.optJSONArray("rewards").objects().map {
            CheckinReward(
                day = it.optInt("day", 0),
                points = it.optInt("points", 0),
                integral = it.optInt("integral", 0),
            )
        }
        val records = o.optJSONArray("records").objects().map {
            CheckinRecord(
                date = it.optString("date", ""),
                points = it.optInt("points", 0),
                integral = it.optInt("integral", 0),
                time = it.optString("time", ""),
            )
        }
        return CheckinInfo(
            isLogin = o.flag("isLogin"),
            enabled = if (o.has("enabled")) o.flag("enabled") else true,
            checked = o.flag("checked"),
            all = o.optInt("all", 0),
            continuous = o.optInt("continuous", 0),
            max = o.optInt("max", 7).coerceAtLeast(1),
            todayPoints = todayObj?.optInt("points", 0) ?: 0,
            todayIntegral = todayObj?.optInt("integral", 0) ?: 0,
            nextPoints = nextObj?.optInt("points", 0) ?: 0,
            nextIntegral = nextObj?.optInt("integral", 0) ?: 0,
            nextDay = nextObj?.optInt("day", 1) ?: 1,
            rewards = rewards,
            records = records,
            points = o.optInt("points", 0),
            integral = o.optInt("integral", 0),
            level = o.optInt("level", 0),
        )
    }

    /** 每日签到。失败（未登录 / 站点未启用签到 / 限流）抛 ApiException(msg)。 */
    suspend fun checkin(): CheckinResult {
        val env = ApiClient.postWrite("mobile_community_checkin", emptyMap())
        val o = env.data.firstOrNull()
        val detail = o?.optJSONObject("detail")
        return CheckinResult(
            checked = o?.optBoolean("checked", false) ?: false,
            msg = o?.optString("msg", "").orEmpty().ifBlank { env.msg },
            all = detail?.optInt("all", 0) ?: 0,
            continuous = detail?.optInt("continuous", 0) ?: 0,
            max = detail?.optInt("max", 0) ?: 0,
        )
    }

    // ─────────────────────────────────────────────
    // 充值（mobile_community_charge_info / charge_card / charge_offline）
    // ─────────────────────────────────────────────

    /** 充值页数据：余额、积分、可用充值方式、收款信息、申请记录。未登录时后端报 401。 */
    suspend fun getChargeInfo(): ChargeInfo {
        val env = ApiClient.post("mobile_community_charge_info", emptyMap())
        val o = env.data.firstOrNull() ?: JSONObject()
        return ChargeInfo(
            balance = o.dbl("balance"),
            points = o.optInt("points", 0),
            options = o.optJSONArray("options").objects().map {
                ChargeOption(
                    key = it.optString("key", ""),
                    name = it.optString("name", ""),
                    desc = it.optString("desc", ""),
                )
            },
            payee = o.optString("payee", ""),
            applies = o.optJSONArray("applies").objects().map {
                ChargeApply(
                    id = it.optLong("id", 0L),
                    amount = it.optString("amount", ""),
                    status = it.optInt("status", 0),
                    createTime = it.optString("create_time", ""),
                    note = it.optString("note", ""),
                )
            },
        )
    }

    /** 卡密充值：参数 code（写接口）。返回 type/amount/balance/points。 */
    suspend fun chargeCard(code: String): ChargeCardResult {
        val env = ApiClient.postWrite(
            "mobile_community_charge_card",
            mapOf("code" to code.trim()),
        )
        val o = env.data.firstOrNull() ?: JSONObject()
        return ChargeCardResult(
            type = o.optString("type", ""),
            amount = o.optString("amount", ""),
            balance = o.dbl("balance"),
            points = o.optInt("points", 0),
        )
    }

    /** 线下转账申请：参数 amount（元，字符串数字）/ note。返回申请 id。 */
    suspend fun chargeOffline(amount: String, note: String): Long {
        val env = ApiClient.postWrite(
            "mobile_community_charge_offline",
            mapOf("amount" to amount.trim(), "note" to note.trim()),
        )
        return env.data.firstOrNull()?.optLong("id", 0L) ?: 0L
    }

    // ─────────────────────────────────────────────
    // 地址簿（get_addresses / save_address / del_address）
    // ─────────────────────────────────────────────

    suspend fun getAddresses(): AddressBook {
        val env = ApiClient.post("mobile_community_get_addresses", emptyMap())
        val o = env.data.firstOrNull() ?: JSONObject()
        return AddressBook(
            logged = o.flag("logged"),
            items = o.optJSONArray("items").objects().map {
                AddressItem(
                    id = it.optString("id", ""),
                    name = it.optString("name", ""),
                    phone = it.optString("phone", ""),
                    province = it.optString("province", ""),
                    city = it.optString("city", ""),
                    address = it.optString("address", ""),
                    isDefault = it.flag("default"),
                )
            },
        )
    }

    /**
     * 新增 / 编辑地址（写接口）。
     * 参数：name / phone / province / city / address / is_default(0|1) / id（编辑时）。
     * 返回地址 id。
     */
    suspend fun saveAddress(
        id: String,
        name: String,
        phone: String,
        province: String,
        city: String,
        address: String,
        isDefault: Boolean,
    ): String {
        val params = mutableMapOf(
            "name" to name.trim(),
            "phone" to phone.trim(),
            "province" to province.trim(),
            "city" to city.trim(),
            "address" to address.trim(),
            "is_default" to if (isDefault) "1" else "0",
        )
        if (id.isNotBlank()) params["id"] = id
        val env = ApiClient.postWrite("mobile_community_save_address", params)
        return env.data.firstOrNull()?.optString("id", "") ?: ""
    }

    /** 删除地址（写接口，参数 id）。返回剩余条数。 */
    suspend fun delAddress(id: String): Int {
        val env = ApiClient.postWrite("mobile_community_del_address", mapOf("id" to id))
        return env.data.firstOrNull()?.optInt("items", 0) ?: 0
    }

    // ─────────────────────────────────────────────
    // 草稿箱（get_drafts / del_draft）
    // ─────────────────────────────────────────────

    suspend fun getDrafts(): DraftList {
        val env = ApiClient.post("mobile_community_get_drafts", emptyMap())
        val o = env.data.firstOrNull() ?: JSONObject()
        return DraftList(
            logged = o.flag("logged"),
            items = o.optJSONArray("items").objects().map {
                DraftItem(
                    id = it.optLong("id", 0L),
                    title = it.optString("title", ""),
                    excerpt = it.optString("excerpt", ""),
                    type = it.optString("type", ""),
                    time = it.optString("time", ""),
                    content = it.optString("content", ""),
                )
            },
        )
    }

    /** 删除草稿（写接口，参数 id）。 */
    suspend fun delDraft(id: Long) {
        ApiClient.postWrite("mobile_community_del_draft", mapOf("id" to id.toString()))
    }

    // ─────────────────────────────────────────────
    // 打赏收款（get_rewards / save_rewards / upload_image）
    // ─────────────────────────────────────────────

    suspend fun getRewards(): RewardsInfo {
        val env = ApiClient.post("mobile_community_get_rewards", emptyMap())
        val o = env.data.firstOrNull() ?: JSONObject()
        return RewardsInfo(
            logged = o.flag("logged"),
            title = o.optString("title", ""),
            wechatId = o.optInt("wechat", 0),
            alipayId = o.optInt("alipay", 0),
            wechatUrl = o.optString("wechat_url", ""),
            alipayUrl = o.optString("alipay_url", ""),
        )
    }

    /**
     * 保存打赏收款设置（写接口）。
     * 参数：title / wechat（附件 ID，0 表示移除）/ alipay（附件 ID，0 表示移除）。
     */
    suspend fun saveRewards(title: String, wechatId: Int, alipayId: Int) {
        ApiClient.postWrite(
            "mobile_community_save_rewards",
            mapOf(
                "title" to title.trim(),
                "wechat" to wechatId.toString(),
                "alipay" to alipayId.toString(),
            ),
        )
    }

    /**
     * 上传图片（multipart/form-data）：action=mobile_community_upload_image、file。
     * ApiClient 没有 multipart 入口，这里用同一条 ENDPOINT/Cookie/nonce 链路自行组装，
     * 遇到 403 / nonce 失效同样作废重取并重试一次。
     */
    suspend fun uploadImage(bytes: ByteArray, fileName: String, mime: String): UploadResult =
        withContext(Dispatchers.IO) {
            val nonce = NonceStore.ensure()
            try {
                uploadMultipart(bytes, fileName, mime, nonce)
            } catch (e: ApiException) {
                if (e.code == 403 || nonceFailRegex.containsMatchIn(e.message.orEmpty())) {
                    NonceStore.invalidate()
                    uploadMultipart(bytes, fileName, mime, NonceStore.ensure())
                } else {
                    throw e
                }
            }
        }

    // ─────────────────────────────────────────────
    // 等级 / 绑定 / 勋章 / 通知偏好 / 隐私
    // ─────────────────────────────────────────────

    suspend fun getLevel(): LevelInfo {
        val env = ApiClient.post("mobile_community_get_level", emptyMap())
        val o = env.data.firstOrNull() ?: JSONObject()
        return LevelInfo(
            logged = o.flag("logged"),
            level = o.optInt("level", 0),
            levelName = o.optString("levelName", ""),
            maxLevel = o.optInt("maxLevel", 0),
            integral = o.optInt("integral", 0),
            nextIntegral = o.optInt("nextIntegral", 0),
            percent = o.optInt("percent", 0),
            isMax = o.flag("isMax"),
            todayIntegral = o.optInt("todayIntegral", 0),
            dayMax = o.optInt("dayMax", 0),
            tips = o.optJSONArray("tips").objects().map {
                LevelTip(
                    key = it.optString("key", ""),
                    name = it.optString("name", ""),
                    value = it.optInt("value", 0),
                )
            },
            detail = o.optJSONArray("detail").objects().map {
                LevelLog(
                    name = it.optString("name", ""),
                    value = it.optInt("value", 0),
                    integral = it.optInt("integral", 0),
                    time = it.optString("time", ""),
                )
            },
        )
    }

    suspend fun getBindings(): BindingsInfo {
        val env = ApiClient.post("mobile_community_get_bindings", emptyMap())
        val o = env.data.firstOrNull() ?: JSONObject()
        return BindingsInfo(
            logged = o.flag("logged"),
            phone = parseBind(o.optJSONObject("phone"), "手机号"),
            email = parseBind(o.optJSONObject("email"), "邮箱"),
            wechat = parseBind(o.optJSONObject("wechat"), "微信"),
            qq = parseBind(o.optJSONObject("qq"), "QQ"),
            providers = o.optJSONArray("providers")?.let { arr ->
                (0 until arr.length()).mapNotNull { i ->
                    val p = arr.optJSONObject(i) ?: return@mapNotNull null
                    val type = p.optString("type", "")
                    if (type.isBlank()) null else OAuthBindItem(
                        type = type,
                        title = p.optString("title", type),
                        bound = p.optInt("bound", 0) != 0,
                        name = p.optString("name", ""),
                    )
                }
            } ?: emptyList(),
        )
    }

    /** 文章打赏收款码信息。 */
    suspend fun postRewards(id: Long): PostRewardInfo {
        val env = ApiClient.post("mobile_community_post_rewards", mapOf("id" to id.toString()))
        val o = env.data.firstOrNull() ?: return PostRewardInfo(false, "", "", "", "")
        return PostRewardInfo(
            enabled = o.optInt("enabled", 0) != 0,
            wechat = o.optString("wechat", ""),
            alipay = o.optString("alipay", ""),
            text = o.optString("text", "赞赏"),
            author = o.optString("author", ""),
        )
    }

    /** 文章/资源付费购买信息。 */
    suspend fun postPayInfo(id: Long): PostPayInfo {
        val env = ApiClient.post("mobile_community_post_pay_info", mapOf("id" to id.toString()))
        val o = env.data.firstOrNull() ?: throw ApiException("付费信息为空")
        val methods = (0 until (o.optJSONArray("methods")?.length() ?: 0)).mapNotNull { i ->
            val m = o.optJSONArray("methods")?.optJSONObject(i) ?: return@mapNotNull null
            VipMethod(m.optString("key", ""), m.optString("name", ""))
        }
        return PostPayInfo(
            payType = o.optInt("payType", 0),
            payModo = o.optString("payModo", ""),
            price = o.optDouble("price", 0.0).let { if (it.isNaN()) 0.0 else it },
            priceUnit = o.optString("priceUnit", "money"),
            methods = methods,
            submitNonce = o.optString("submitNonce", ""),
        )
    }

    /** 提现信息。 */
    suspend fun getWithdraw(): WithdrawInfo {
        val env = ApiClient.post("mobile_community_get_withdraw", emptyMap())
        val o = env.data.firstOrNull() ?: JSONObject()
        return WithdrawInfo(
            enabled = o.optInt("enabled", 0) != 0,
            collectionOk = o.optInt("collectionOk", 0) != 0,
            available = o.optDouble("available", 0.0).let { if (it.isNaN()) 0.0 else it },
            rebateSum = o.optDouble("rebateSum", 0.0).let { if (it.isNaN()) 0.0 else it },
            incomeSum = o.optDouble("incomeSum", 0.0).let { if (it.isNaN()) 0.0 else it },
            balanceSum = o.optDouble("balanceSum", 0.0).let { if (it.isNaN()) 0.0 else it },
            lowest = o.optDouble("lowest", 0.0).let { if (it.isNaN()) 0.0 else it },
            feePercent = o.optDouble("feePercent", 0.0).let { if (it.isNaN()) 0.0 else it },
            pendingPrice = o.optDouble("pendingPrice", 0.0).let { if (it.isNaN()) 0.0 else it },
            textDetails = o.optString("textDetails", ""),
            records = (0 until (o.optJSONArray("records")?.length() ?: 0)).mapNotNull { i ->
                val r = o.optJSONArray("records")?.optJSONObject(i) ?: return@mapNotNull null
                WithdrawRecord(
                    id = r.optLong("id", 0L),
                    title = r.optString("title", ""),
                    time = r.optString("time", ""),
                    amount = r.optDouble("amount", 0.0).let { if (it.isNaN()) 0.0 else it },
                    fee = r.optDouble("fee", 0.0).let { if (it.isNaN()) 0.0 else it },
                    status = r.optInt("status", 0),
                    statusText = r.optString("statusText", ""),
                    message = r.optString("message", ""),
                )
            },
            userId = o.optLong("userId", 0L),
            applyNonce = o.optString("applyNonce", ""),
            rebateIds = o.optString("rebateIds", ""),
            incomeIds = o.optString("incomeIds", ""),
            effectiveSum = o.optDouble("effectiveSum", 0.0).let { if (it.isNaN()) 0.0 else it },
            collectionWechat = o.optString("collectionWechat", ""),
            collectionAlipay = o.optString("collectionAlipay", ""),
            collectionAccount = o.optString("collectionAccount", ""),
        )
    }

    /** 保存提现收款设置（附件 ID + 支付宝账号）。 */
    suspend fun saveWithdrawCollection(wechatId: Long, alipayId: Long, account: String) {
        val params = linkedMapOf<String, String>()
        if (wechatId > 0) params["wechat_id"] = wechatId.toString()
        if (alipayId > 0) params["alipay_id"] = alipayId.toString()
        if (account.isNotBlank()) params["alipay_account"] = account.trim()
        ApiClient.postWrite("mobile_community_save_withdraw_collection", params)
    }

    /** 创作分成 / 推广中心只读汇总。 */
    suspend fun getEarnings(): EarningsInfo {
        val env = ApiClient.post("mobile_community_get_earnings", emptyMap())
        val o = env.data.firstOrNull() ?: JSONObject()
        val i = o.optJSONObject("income") ?: JSONObject()
        val r = o.optJSONObject("rebate") ?: JSONObject()
        return EarningsInfo(
            income = IncomeSummary(
                enabled = i.optInt("enabled", 0) != 0,
                todaySum = i.optDouble("todaySum", 0.0).let { if (it.isNaN()) 0.0 else it },
                todayCount = i.optInt("todayCount", 0),
                allSum = i.optDouble("allSum", 0.0).let { if (it.isNaN()) 0.0 else it },
                allCount = i.optInt("allCount", 0),
                posts = i.optInt("posts", 0),
                ratio = i.optDouble("ratio", 0.0).let { if (it.isNaN()) 0.0 else it },
            ),
            rebate = RebateSummary(
                enabled = r.optInt("enabled", 0) != 0,
                allSum = r.optDouble("allSum", 0.0).let { if (it.isNaN()) 0.0 else it },
                allCount = r.optInt("allCount", 0),
                effectiveSum = r.optDouble("effectiveSum", 0.0).let { if (it.isNaN()) 0.0 else it },
                effectiveCount = r.optInt("effectiveCount", 0),
                ratio = r.optDouble("ratio", 0.0).let { if (it.isNaN()) 0.0 else it },
                withdrawPending = r.optInt("withdrawPending", 0) != 0,
            ),
            incomeOrders = parseEarningOrders(o.optJSONArray("incomeOrders")),
            rebateOrders = parseEarningOrders(o.optJSONArray("rebateOrders")),
            rebateLink = o.optString("rebateLink", ""),
        )
    }

    private fun parseEarningOrders(arr: org.json.JSONArray?): List<EarningOrder> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            EarningOrder(
                id = o.optLong("id", 0L),
                orderNum = o.optString("orderNum", ""),
                title = o.optString("title", ""),
                type = o.optString("type", ""),
                time = o.optString("time", ""),
                amount = o.optDouble("amount", 0.0).let { if (it.isNaN()) 0.0 else it },
                status = o.optInt("status", 0),
                statusText = o.optString("statusText", ""),
            )
        }
    }

    /** 我的会员中心：状态、等级权益与套餐。 */
    suspend fun getVip(): VipInfo {
        val env = ApiClient.post("mobile_community_get_vip", emptyMap())
        val o = env.data.firstOrNull() ?: JSONObject()
        val levelsArr = o.optJSONArray("levels")
        val levels = ArrayList<VipLevel>()
        if (levelsArr != null) {
            for (i in 0 until levelsArr.length()) {
                val l = levelsArr.optJSONObject(i) ?: continue
                val products = ArrayList<VipProduct>()
                val pa = l.optJSONArray("products")
                if (pa != null) {
                    for (j in 0 until pa.length()) {
                        val p = pa.optJSONObject(j) ?: continue
                        products.add(
                            VipProduct(
                                key = p.optString("key", ""),
                                price = p.optDouble("price", 0.0).let { if (it.isNaN()) 0.0 else it },
                                showPrice = p.optDouble("showPrice", 0.0).let { if (it.isNaN()) 0.0 else it },
                                tag = p.optString("tag", ""),
                                timeTag = p.optString("timeTag", ""),
                            ),
                        )
                    }
                }
                levels.add(
                    VipLevel(
                        level = l.optInt("level", 0),
                        name = l.optString("name", ""),
                        current = l.optInt("current", 0) != 0,
                        equity = l.optString("equity", ""),
                        products = products,
                    ),
                )
            }
        }
        return VipInfo(
            enabled = o.optInt("enabled", 0) != 0,
            logged = o.optInt("logged", 0) != 0,
            level = o.optInt("level", 0),
            levelName = o.optString("levelName", ""),
            expDate = o.optString("expDate", ""),
            permanent = o.optInt("permanent", 0) != 0,
            canPay = o.optInt("canPay", 0) != 0,
            canRenew = o.optInt("canRenew", 0) != 0,
            canUpgrade = o.optInt("canUpgrade", 0) != 0,
            pointsExchange = o.optInt("pointsExchange", 0) != 0,
            levels = levels,
            renewProducts = parseVipProducts(o.optJSONArray("renewProducts")),
            upgradeProducts = parseVipProducts(o.optJSONArray("upgradeProducts")),
            userPoints = o.optInt("userPoints", 0),
            pointsNonce = o.optString("pointsNonce", ""),
            pointsProducts = (0 until (o.optJSONArray("pointsProducts")?.length() ?: 0)).mapNotNull { i ->
                val x = o.optJSONArray("pointsProducts")?.optJSONObject(i) ?: return@mapNotNull null
                PointsProduct(
                    id = x.optString("id", ""),
                    level = x.optInt("level", 0),
                    name = x.optString("name", ""),
                    points = x.optInt("points", 0),
                    time = x.optString("time", ""),
                    unit = x.optString("unit", ""),
                )
            },
            submitNonce = o.optString("submitNonce", ""),
            methods = (0 until (o.optJSONArray("methods")?.length() ?: 0)).mapNotNull { i ->
                val m = o.optJSONArray("methods")?.optJSONObject(i) ?: return@mapNotNull null
                VipMethod(m.optString("key", ""), m.optString("name", ""))
            },
        )
    }

    private fun parseVipProducts(arr: org.json.JSONArray?): List<VipProduct> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val p = arr.optJSONObject(i) ?: return@mapNotNull null
            VipProduct(
                key = p.optString("key", ""),
                price = p.optDouble("price", 0.0).let { if (it.isNaN()) 0.0 else it },
                showPrice = p.optDouble("showPrice", 0.0).let { if (it.isNaN()) 0.0 else it },
                tag = p.optString("tag", ""),
                timeTag = p.optString("timeTag", ""),
            )
        }
    }

    /** 登录人机验证：获取图形验证码或滑块拼图（按主题 user_verification_type）。 */
    suspend fun signinCaptcha(): SignupCaptcha {
        val env = ApiClient.postWrite("mobile_community_signin_captcha", emptyMap())
        val o = env.data.firstOrNull() ?: JSONObject()
        return SignupCaptcha(
            type = o.optString("type", "image"),
            token = o.optString("token", ""),
            img = o.optString("img", ""),
            bg = o.optString("bg", ""),
            piece = o.optString("piece", ""),
            y = o.optInt("y", 0),
            width = o.optInt("width", 278),
            height = o.optInt("height", 170),
            pieceSize = o.optInt("pieceSize", 42),
            hint = o.optString("hint", ""),
        )
    }

    /** 注册验证码：按主题 signupCaptchaType 发送邮箱/手机验证码。 */
    suspend fun signupSend(target: String): String {
        val env = ApiClient.postWrite("mobile_community_signup_send", mapOf("target" to target.trim()))
        return env.data.firstOrNull()?.optString("msg", "")?.ifBlank { "验证码已发送" } ?: "验证码已发送"
    }

    /** 注册人机验证：获取图形验证码或滑块拼图。 */
    suspend fun signupCaptcha(): SignupCaptcha {
        val env = ApiClient.postWrite("mobile_community_signup_captcha", emptyMap())
        val o = env.data.firstOrNull() ?: JSONObject()
        return SignupCaptcha(
            type = o.optString("type", "image"),
            token = o.optString("token", ""),
            img = o.optString("img", ""),
            bg = o.optString("bg", ""),
            piece = o.optString("piece", ""),
            y = o.optInt("y", 0),
            width = o.optInt("width", 278),
            height = o.optInt("height", 170),
            pieceSize = o.optInt("pieceSize", 42),
            hint = o.optString("hint", ""),
        )
    }

    /** 提交注册（写）：邀请码、邮箱/手机验证码、协议、人机验证 token 一并提交。 */
    suspend fun register(
        name: String,
        password: String,
        confirmPassword: String,
        email: String,
        phone: String,
        signupCode: String,
        inviteCode: String,
        agree: Boolean,
        captchaToken: String,
        captchaAnswer: String,
        captchaOffset: Int,
    ): String {
        val params = linkedMapOf(
            "name" to name.trim(),
            "password2" to password,
            "repassword" to confirmPassword,
            "email" to email.trim(),
            "phone" to phone.trim(),
            "signup_code" to signupCode.trim(),
            "invite_code" to inviteCode.trim(),
            "agree" to if (agree) "1" else "0",
            "captcha_token" to captchaToken,
            "captcha_answer" to captchaAnswer.trim(),
            "captcha_offset" to captchaOffset.toString(),
        )
        val env = ApiClient.postWrite("mobile_community_app_register", params)
        return env.data.firstOrNull()?.optString("msg", "")?.ifBlank { "注册成功" } ?: "注册成功"
    }

    /** 找回密码：发送验证码（类型由主题 user_repas_captch_type 决定）。 */
    suspend fun resetSend(target: String): String {
        val env = ApiClient.postWrite("mobile_community_reset_send", mapOf("target" to target.trim()))
        return env.data.firstOrNull()?.optString("msg", "")?.ifBlank { "验证码已发送" } ?: "验证码已发送"
    }

    /** 找回密码：校验验证码并重置密码（成功后自动登录）。 */
    suspend fun resetPassword(target: String, code: String, newPassword: String, confirmPassword: String): String {
        val env = ApiClient.postWrite(
            "mobile_community_reset_password",
            mapOf(
                "target" to target.trim(),
                "code" to code.trim(),
                "new_password" to newPassword,
                "confirm_password" to confirmPassword,
            ),
        )
        return env.data.firstOrNull()?.optString("msg", "")?.ifBlank { "密码重设成功" } ?: "密码重设成功"
    }

    /** 修改密码（登录用户）。 */
    suspend fun changePassword(oldPassword: String, newPassword: String, confirmPassword: String): String {
        val env = ApiClient.postWrite(
            "mobile_community_change_password",
            mapOf(
                "old_password" to oldPassword,
                "new_password" to newPassword,
                "confirm_password" to confirmPassword,
            ),
        )
        return env.data.firstOrNull()?.optString("msg", "")?.ifBlank { "修改成功" } ?: "修改成功"
    }

    /** 免密登录：发送邮箱/手机验证码（类型由主题 user_signin_nopas_type 决定）。 */
    suspend fun signinSend(target: String): String {
        val env = ApiClient.postWrite("mobile_community_signin_send", mapOf("target" to target.trim()))
        return env.data.firstOrNull()?.optString("msg", "")?.ifBlank { "验证码已发送" } ?: "验证码已发送"
    }

    /** 免密登录：校验验证码并建立登录态（返回 user 载荷由调用方刷新 Session）。 */
    suspend fun signinNopass(target: String, code: String): String {
        val env = ApiClient.postWrite(
            "mobile_community_signin_nopass",
            mapOf("target" to target.trim(), "code" to code.trim()),
        )
        return env.data.firstOrNull()?.optString("msg", "")?.ifBlank { "登录成功" } ?: "登录成功"
    }

    /** 解绑第三方账号（写）：type=qq/weixin/weibo/...；服务端校验归属并删除 openid。 */
    suspend fun oauthUnbind(type: String): String {
        val env = ApiClient.postWrite("mobile_community_oauth_untying", mapOf("type" to type))
        return env.data.firstOrNull()?.optString("msg", "")?.ifBlank { "已解除绑定" } ?: "已解除绑定"
    }

    /** 身份认证状态。 */
    suspend fun authStatus(): AuthStatusInfo {
        val env = ApiClient.post("mobile_community_auth_status", emptyMap())
        val o = env.data.firstOrNull() ?: JSONObject()
        return AuthStatusInfo(
            logged = o.flag("logged"),
            authed = o.flag("authed"),
            pending = o.flag("pending"),
            name = o.optString("name", ""),
            desc = o.optString("desc", ""),
        )
    }

    /** 提交身份认证申请（写）：name 4-16 字；img 为上一步 upload_image 的 URL。 */
    suspend fun authApply(name: String, desc: String, msg: String, images: List<String>): String {
        val params = linkedMapOf(
            "name" to name.trim(),
            "desc" to desc.trim(),
            "msg" to msg.trim(),
        )
        images.forEachIndexed { i, url -> params["img[$i]"] = url }
        val env = ApiClient.postWrite("mobile_community_auth_apply", params)
        return env.data.firstOrNull()?.optString("msg", "")?.ifBlank { "申请已提交，请等待审核" }
            ?: "申请已提交，请等待审核"
    }

    /** 禁封状态；游客（禁止登录）需传 userId。 */
    suspend fun banStatus(userId: Long? = null): BanStatusInfo {
        val params = if (userId != null && userId > 0L) mapOf("user_id" to userId.toString()) else emptyMap()
        val env = ApiClient.post("mobile_community_ban_status", params)
        val o = env.data.firstOrNull() ?: JSONObject()
        return BanStatusInfo(
            banned = o.flag("banned"),
            type = o.optInt("type", 0),
            reason = o.optString("reason", ""),
            desc = o.optString("desc", ""),
            time = o.optString("time", ""),
            expire = o.optString("expire", ""),
            pending = o.flag("pending"),
            noAppeal = o.flag("no_appeal"),
            noAppealDesc = o.optString("no_appeal_desc", ""),
            appealKeys = o.optJSONArray("appeal_keys")?.let { arr ->
                (0 until arr.length()).mapNotNull { i -> arr.optString(i, "").takeIf { it.isNotBlank() } }
            } ?: emptyList(),
            appealDesc = o.optString("appeal_desc", ""),
        )
    }

    /** 提交禁封申诉；fields 的 key 为字段名（主题 appeal_keys + 申诉说明）。 */
    suspend fun banAppeal(userId: Long?, fields: Map<String, String>): String {
        val params = linkedMapOf<String, String>()
        if (userId != null && userId > 0L) params["user_id"] = userId.toString()
        fields.forEach { (k, v) -> params["data[$k]"] = v.trim() }
        val env = ApiClient.postWrite("mobile_community_ban_appeal", params)
        return env.data.firstOrNull()?.optString("msg", "")?.ifBlank { "申诉已提交，请耐心等待" }
            ?: "申诉已提交，请耐心等待"
    }

    /** 绑定/修改邮箱或手机号：发送验证码。purpose=old|new；old 用当前绑定目标，new 需传 target。 */
    suspend fun bindSend(type: String, purpose: String, target: String = ""): String {
        val params = linkedMapOf(
            "type" to type,
            "purpose" to purpose,
        )
        if (target.isNotBlank()) params["target"] = target.trim()
        val env = ApiClient.postWrite("mobile_community_bind_send", params)
        return env.data.firstOrNull()?.optString("msg", "")?.ifBlank { "验证码已发送" } ?: "验证码已发送"
    }

    /** 校验原邮箱/原手机号验证码；成功后服务端写入 old_ok 30 分钟。 */
    suspend fun bindVerifyOld(type: String, code: String): String {
        val env = ApiClient.postWrite(
            "mobile_community_bind_verify_old",
            mapOf("type" to type, "code" to code.trim()),
        )
        return env.data.firstOrNull()?.optString("msg", "")?.ifBlank { "验证成功" } ?: "验证成功"
    }

    /** 提交绑定/修改：校验新目标验证码并写入账号。 */
    suspend fun bindCommit(type: String, target: String, code: String): String {
        val env = ApiClient.postWrite(
            "mobile_community_bind_commit",
            mapOf("type" to type, "target" to target.trim(), "code" to code.trim()),
        )
        return env.data.firstOrNull()?.optString("msg", "")?.ifBlank { "绑定成功" } ?: "绑定成功"
    }

    /** 关注 / 粉丝列表：type=follow（TA 关注的人）/ followed（TA 的粉丝）；uid=用户数字 ID。 */
    suspend fun getUserList(type: String, uid: Long): List<UserListItem> {
        val env = ApiClient.post(
            "mobile_community_get_user_list",
            mapOf("type" to type, "uid" to uid.toString()),
        )
        val o = env.data.firstOrNull() ?: return emptyList()
        val arr = o.optJSONArray("items") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val it = arr.optJSONObject(i) ?: return@mapNotNull null
            UserListItem(
                id = it.optLong("id", 0L),
                name = it.optString("name", ""),
                avatar = it.optString("avatar", ""),
                lv = it.optInt("lv", 0),
                desc = it.optString("desc", ""),
            )
        }
    }

    suspend fun getMedals(): MedalsInfo {
        val env = ApiClient.post("mobile_community_get_medals", emptyMap())
        val o = env.data.firstOrNull() ?: JSONObject()
        return MedalsInfo(
            logged = o.flag("logged"),
            enabled = o.flag("enabled"),
            total = o.optInt("total", 0),
            owned = o.optInt("owned", 0),
            wearing = o.optString("wearing", ""),
            groups = o.optJSONArray("groups").objects().map { g ->
                MedalGroup(
                    cat = g.optString("cat", ""),
                    items = g.optJSONArray("items").objects().map { it2 ->
                        MedalItem(
                            name = it2.optString("name", ""),
                            desc = it2.optString("desc", ""),
                            icon = it2.optString("icon", ""),
                            owned = it2.flag("owned"),
                            wearing = it2.flag("wearing"),
                            time = it2.optString("time", ""),
                        )
                    },
                )
            },
        )
    }

    /** 佩戴 / 取下勋章（写接口，参数 name；空串表示取下）。返回当前穿戴名称。 */
    suspend fun wearMedal(name: String): String {
        val env = ApiClient.postWrite("mobile_community_wear_medal", mapOf("name" to name))
        return env.data.firstOrNull()?.optString("wearing", "") ?: ""
    }

    suspend fun getNotifyPrefs(): NotifyPrefsInfo {
        val env = ApiClient.post("mobile_community_get_notify_prefs", emptyMap())
        val o = env.data.firstOrNull() ?: JSONObject()
        return NotifyPrefsInfo(
            logged = o.flag("logged"),
            items = o.optJSONArray("items").objects().map {
                NotifyItem(
                    key = it.optString("key", ""),
                    name = it.optString("name", ""),
                    desc = it.optString("desc", ""),
                    receive = it.flag("receive"),
                )
            },
        )
    }

    /**
     * 保存通知偏好（写接口）：参数 receive_posts / receive_like / receive_system（1 接收 / 0 屏蔽）。
     */
    suspend fun setNotifyPrefs(receivePosts: Boolean, receiveLike: Boolean, receiveSystem: Boolean) {
        ApiClient.postWrite(
            "mobile_community_set_notify_prefs",
            mapOf(
                "receive_posts" to if (receivePosts) "1" else "0",
                "receive_like" to if (receiveLike) "1" else "0",
                "receive_system" to if (receiveSystem) "1" else "0",
            ),
        )
    }

    /** 保存资料隐私（写接口，set_privacy）。返回后端落库后的 privacy。 */
    suspend fun setPrivacy(prefs: PrivacyPrefs): PrivacyPrefs {
        val env = ApiClient.postWrite("mobile_community_set_privacy", prefs.toParams())
        val o = env.data.firstOrNull()?.optJSONObject("privacy")
        return if (o == null) prefs else parsePrivacy(o)
    }

    /** 从 get_user 的 privacy 对象（或 set_privacy 返回值）解析隐私开关。 */
    fun parsePrivacy(o: JSONObject?): PrivacyPrefs {
        if (o == null) return PrivacyPrefs()
        return PrivacyPrefs(
            hideList = o.flag("hide_list"),
            hideFollow = o.flag("hide_follow"),
            hideLike = o.flag("hide_like"),
            hideFavorite = o.flag("hide_favorite"),
        )
    }

    // ─────────────────────────────────────────────
    // 我的内容 tab（作品 / 私密 / 收藏 / 赞）
    // ─────────────────────────────────────────────

    /**
     * 我的内容列表（mobile_community_get_list）。
     * mode = works：tax=user:<当前用户 id>；private/fav/liked：mine=private|fav|liked。
     * 参数：page / per_page=10 / type=post。
     */
    suspend fun getMyPosts(mode: String, userId: Long, page: Int): MyPostsPage {
        val params = mutableMapOf(
            "page" to page.toString(),
            "per_page" to "10",
            "type" to "post",
        )
        when (mode) {
            "fav", "liked", "private" -> params["mine"] = mode
            else -> params["tax"] = "user:$userId"
        }
        val env = ApiClient.post("mobile_community_get_list", params)
        return MyPostsPage(
            items = env.data.map { PostItem.fromJson(it) },
            hasMore = env.hasMore,
            total = env.total,
        )
    }

    // ─────────────────────────────────────────────
    // 编辑资料（update_profile / set_avatar）
    // ─────────────────────────────────────────────

    /**
     * 保存昵称 / 签名（写接口 mobile_community_update_profile）。
     * 参数：name（2-30 字）/ desc（签名，主题使用 WP user description）。
     * 返回后端落库后的 name / desc / avatar。
     */
    suspend fun updateProfile(name: String, desc: String): UpdatedProfile {
        val env = ApiClient.postWrite(
            "mobile_community_update_profile",
            mapOf("name" to name.trim(), "desc" to desc.trim()),
        )
        val o = env.data.firstOrNull() ?: JSONObject()
        return UpdatedProfile(
            name = o.optString("name", ""),
            desc = o.optString("desc", ""),
            avatar = o.optString("avatar", ""),
        )
    }

    /** 换头像（写接口 mobile_community_set_avatar，参数 url；必须是站内附件）。返回头像 URL。 */
    suspend fun setAvatar(url: String): String {
        val env = ApiClient.postWrite(
            "mobile_community_set_avatar",
            mapOf("url" to url.trim()),
        )
        return env.data.firstOrNull()?.optString("avatar", "") ?: ""
    }

    // ─────────────────────────────────────────────
    // 内部工具
    // ─────────────────────────────────────────────

    private fun parseRecords(o: JSONObject, key: String = "records"): List<WalletRecord> {
        val arr = o.optJSONArray(key) ?: return emptyList()
        val out = ArrayList<WalletRecord>(arr.length())
        for (i in 0 until arr.length()) {
            val r = arr.optJSONObject(i) ?: continue
            out.add(
                WalletRecord(
                    type = r.optString("type", ""),
                    desc = r.optString("desc", ""),
                    value = r.dbl("value"),
                    time = r.optString("time", ""),
                )
            )
        }
        return out
    }

    private fun parseBind(o: JSONObject?, fallbackTitle: String): BindItem {
        if (o == null) return BindItem(false, "", "", fallbackTitle)
        return BindItem(
            bound = o.flag("bound"),
            masked = o.optString("masked", ""),
            name = o.optString("name", ""),
            title = o.optString("title", "").ifBlank { fallbackTitle },
        )
    }

    private val nonceFailRegex = Regex("过期|校验失败|刷新页面|csrf|nonce", RegexOption.IGNORE_CASE)

    private fun uploadMultipart(
        bytes: ByteArray,
        fileName: String,
        mime: String,
        nonce: String,
    ): UploadResult {
        val boundary = "----McmProfile" + System.nanoTime()
        val safeName = fileName.replace("\"", "_").replace("\r", "").replace("\n", "")
        val conn = (URL(ApiClient.ENDPOINT).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 30_000
            doOutput = true
            useCaches = false
            instanceFollowRedirects = true
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            setRequestProperty("Accept", "application/json, text/plain, */*")
            setRequestProperty("X-Requested-With", "XMLHttpRequest")
            setRequestProperty("User-Agent", "MCM-Native/0.1.0 (Android)")
        }
        try {
            conn.outputStream.use { out ->
                fun field(name: String, value: String) {
                    out.write(("--$boundary\r\n").toByteArray(Charsets.UTF_8))
                    out.write(("Content-Disposition: form-data; name=\"$name\"\r\n\r\n").toByteArray(Charsets.UTF_8))
                    out.write(value.toByteArray(Charsets.UTF_8))
                    out.write("\r\n".toByteArray(Charsets.UTF_8))
                }
                field("action", "mobile_community_upload_image")
                field("_mcp_nonce", nonce)
                out.write(("--$boundary\r\n").toByteArray(Charsets.UTF_8))
                out.write(
                    ("Content-Disposition: form-data; name=\"file\"; filename=\"$safeName\"\r\n")
                        .toByteArray(Charsets.UTF_8)
                )
                out.write(("Content-Type: $mime\r\n\r\n").toByteArray(Charsets.UTF_8))
                out.write(bytes)
                out.write("\r\n".toByteArray(Charsets.UTF_8))
                out.write(("--$boundary--\r\n").toByteArray(Charsets.UTF_8))
            }

            val status = conn.responseCode
            val stream: InputStream =
                if (status in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val raw = stream?.use { readAll(it) } ?: ""
            if (status !in 200..299) throw ApiException("HTTP $status：${raw.take(200)}", status)

            val root = try {
                JSONObject(raw.trim())
            } catch (e: Exception) {
                throw ApiException("响应不是 JSON：${raw.take(200)}")
            }
            val code = root.optInt("code", -1)
            if (code != 200) {
                throw ApiException(root.optString("msg", "").ifBlank { "接口返回 code=$code" }, code)
            }
            val data = root.optJSONObject("data") ?: JSONObject()
            return UploadResult(
                id = data.optLong("id", 0L),
                url = data.optString("url", ""),
            )
        } catch (e: ApiException) {
            throw e
        } catch (e: Exception) {
            throw ApiException(e.message ?: e.javaClass.simpleName)
        } finally {
            conn.disconnect()
        }
    }

    private fun readAll(input: InputStream): String {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
        }
        return out.toString("UTF-8")
    }

    /** 黑名单列表（get_blacklist）：items[{id,name,avatar}]。 */
    suspend fun getBlacklist(): List<UserListItem> {
        val env = ApiClient.post("mobile_community_get_blacklist", emptyMap())
        val o = env.data.firstOrNull() ?: return emptyList()
        val arr = o.optJSONArray("items") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val it = arr.optJSONObject(i) ?: return@mapNotNull null
            UserListItem(
                id = it.optLong("id", 0L),
                name = it.optString("name", ""),
                avatar = it.optString("avatar", ""),
                lv = 0,
                desc = "",
            )
        }
    }

    /** 拉黑 / 解除拉黑（toggle_blacklist）：返回 true 表示当前已拉黑。 */
    suspend fun toggleBlacklist(userId: Long): Boolean {
        val env = ApiClient.postWrite("mobile_community_toggle_blacklist", mapOf("user_id" to userId.toString()))
        val o = env.data.firstOrNull() ?: return false
        return o.optInt("blocked", 0) != 0
    }

    /**
     * 账号注销（个人信息删除）：删除当前账号及名下内容。
     * 需要登录密码与确认词「注销」/「DELETE」；管理员账号会被后端拒绝。
     * 成功后后端清理认证 Cookie，调用方需清本地会话并回到首页/登录页。
     */
    suspend fun deleteAccount(password: String, confirm: String) {
        ApiClient.postWrite(
            "mobile_community_delete_account",
            mapOf("password" to password, "confirm" to confirm),
        )
    }
}

/** optJSONArray（可能为 null）→ JSONObject 列表。 */
private fun JSONArray?.objects(): List<JSONObject> {
    val arr = this ?: return emptyList()
    val out = ArrayList<JSONObject>(arr.length())
    for (i in 0 until arr.length()) {
        arr.optJSONObject(i)?.let { out.add(it) }
    }
    return out
}

/** 兼容 bool / 数字 / "1" 三种布尔字段形态。 */
private fun JSONObject.flag(key: String): Boolean {
    return when (val v = opt(key)) {
        is Boolean -> v
        is Number -> v.toInt() != 0
        is String -> v == "1" || v.equals("true", ignoreCase = true)
        else -> false
    }
}

/** 数值字段宽容解析：NaN / Infinity 归零。 */
private fun JSONObject.dbl(key: String): Double {
    val d = optDouble(key, 0.0)
    return if (d.isNaN() || d.isInfinite()) 0.0 else d
}
