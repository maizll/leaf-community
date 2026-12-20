package com.maizll.leafcommunity.data.api.shop

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/* ============================================================
 * 商城数据模型 —— 字段全部对齐 class-mcp-ajax.php 的真实返回：
 *   get_list(type=shop) / get_post(shop_product) / order_preview /
 *   get_cart / cart_* / get_addresses / get_orders / get_order_detail
 * 解析一律宽容：缺字段、null、数字/字符串类型漂移都不崩。
 * ============================================================ */

internal fun JSONObject.shopStr(key: String, def: String = ""): String {
    val v = opt(key) ?: return def
    return if (v == JSONObject.NULL) def else v.toString()
}

internal fun JSONObject.shopLong(key: String, def: Long = 0L): Long {
    val v = opt(key) ?: return def
    return when (v) {
        is Number -> v.toLong()
        is String -> v.toLongOrNull() ?: v.toDoubleOrNull()?.toLong() ?: def
        else -> def
    }
}

internal fun JSONObject.shopInt(key: String, def: Int = 0): Int {
    val v = opt(key) ?: return def
    return when (v) {
        is Number -> v.toInt()
        is String -> v.toIntOrNull() ?: v.toDoubleOrNull()?.toInt() ?: def
        is Boolean -> if (v) 1 else 0
        else -> def
    }
}

internal fun JSONObject.shopDouble(key: String, def: Double = 0.0): Double =
    shopDoubleOrNull(key) ?: def

internal fun JSONObject.shopDoubleOrNull(key: String): Double? {
    val v = opt(key) ?: return null
    if (v == JSONObject.NULL) return null
    return when (v) {
        is Number -> v.toDouble()
        is String -> v.toDoubleOrNull()
        else -> null
    }
}

internal fun JSONObject.shopBool(key: String, def: Boolean = false): Boolean {
    val v = opt(key) ?: return def
    if (v == JSONObject.NULL) return def
    return when (v) {
        is Boolean -> v
        is Number -> v.toInt() != 0
        is String -> v == "1" || v.equals("true", ignoreCase = true)
        else -> def
    }
}

private fun JSONArray.shopStrings(): List<String> {
    val out = ArrayList<String>(length())
    for (i in 0 until length()) {
        val v = opt(i) ?: continue
        if (v == JSONObject.NULL) continue
        val s = v.toString()
        if (s.isNotBlank()) out += s
    }
    return out
}

internal fun parseShopRequiredArray(arr: JSONArray?): List<ShopRequired> {
    if (arr == null) return emptyList()
    val out = ArrayList<ShopRequired>(arr.length())
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val name = o.shopStr("name")
        if (name.isNotBlank()) out += ShopRequired(name = name, desc = o.shopStr("desc"))
    }
    return out
}

/** 金额格式化：去掉无意义的 .00 / 尾随 0，与 H5 toFixed(2).replace(/\.00$/,'') 同口径。 */
fun formatShopPrice(value: Double): String {
    if (value.isNaN() || value.isInfinite()) return "0"
    if (value == value.toLong().toDouble()) return value.toLong().toString()
    val fixed = String.format(Locale.US, "%.2f", value)
    return fixed.trimEnd('0').trimEnd('.')
}

/** 商品价格文案：价格为空或 <= 0 显示「免费」，积分商品前缀「积分」。 */
fun shopPriceLabel(price: Double?, unit: String): String {
    if (price == null || price <= 0.0) return "免费"
    val prefix = if (unit == "points") "积分" else "￥"
    return prefix + formatShopPrice(price)
}

/* ============================================================
 * 规格串（对齐 H5 buildOptionsStr / 主题 zib_shop_product_options_key_splicing）
 *   规则：|规格索引_选项索引 多组直接相连，如 |0_1|1_2；无规格为 "0"
 * ============================================================ */
fun buildShopOptionsStr(specs: List<ShopSpec>, picked: Map<Int, Int>): String? {
    if (specs.isEmpty()) return "0"
    val sb = StringBuilder()
    for (sp in specs) {
        val opt = picked[sp.index] ?: return null
        sb.append('|').append(sp.index).append('_').append(opt)
    }
    return sb.toString()
}

/** 把购物车里的规格串（|0_1|1_2）解析回 {规格索引: 选项索引}，用于结算预选。 */
fun parseShopOptionsKey(key: String): Map<Int, Int> {
    if (key.isBlank() || key == "0") return emptyMap()
    val regex = Regex("\\|(\\d+)_(\\d+)")
    val out = LinkedHashMap<Int, Int>()
    regex.findAll(key).forEach { m ->
        val g = m.groupValues[1].toIntOrNull()
        val o = m.groupValues[2].toIntOrNull()
        if (g != null && o != null) out[g] = o
    }
    return out
}

/** 规格串在界面上的可读形式（仅展示用）。 */
fun shopOptionsDisplay(key: String): String {
    if (key.isBlank() || key == "0") return ""
    val parsed = parseShopOptionsKey(key)
    if (parsed.isEmpty()) return key
    return parsed.entries.joinToString(" / ") { "${it.key}-${it.value}" }
}

/* ============================================================
 * 列表（get_list type=shop）
 * ============================================================ */
data class ShopProduct(
    val id: Long,
    val title: String,
    val image: String,
    val price: Double?,
    val priceUnit: String,
    val sales: Int,
    /** -1 表示不限/未设置；0 售罄 */
    val stock: Int,
    val cat: String,
    val desc: String,
) {
    val priceLabel: String get() = shopPriceLabel(price, priceUnit)

    companion object {
        fun fromJson(o: JSONObject): ShopProduct = ShopProduct(
            id = o.shopLong("id"),
            title = o.shopStr("title"),
            // 兼容主题/旧接口的 cover、thumb、image、thumbnail，以及 image 对象的 url/src
            image = shopImageUrl(o),
            price = o.shopDoubleOrNull("price"),
            priceUnit = o.shopStr("priceUnit", "money").ifBlank { "money" },
            sales = o.shopInt("sales"),
            stock = o.shopInt("stock", -1),
            cat = o.shopStr("cat"),
            desc = o.shopStr("desc"),
        )
    }
}

private fun shopImageUrl(o: JSONObject): String {
    val direct = listOf("cover", "thumb", "image", "thumbnail", "img", "pic")
        .asSequence()
        .map { key ->
            val v = o.opt(key)
            when (v) {
                is JSONObject -> v.optString("url").ifBlank { v.optString("src") }
                else -> v?.toString().orEmpty()
            }
        }
        .firstOrNull { it.isNotBlank() }
        .orEmpty()
    return direct
}

data class ShopPage(
    val items: List<ShopProduct>,
    val hasMore: Boolean,
    val total: Int,
)

/* ============================================================
 * 商品详情（get_post，post_type=shop_product）
 * ============================================================ */
data class ShopSpecOption(
    val index: Int,
    val name: String,
    val img: String,
)

data class ShopSpec(
    val index: Int,
    val name: String,
    val opts: List<ShopSpecOption>,
)

data class ShopRequired(
    val name: String,
    val desc: String,
)

private fun parseShopImageArray(arr: org.json.JSONArray?): List<String> {
    if (arr == null) return emptyList()
    return (0 until arr.length()).mapNotNull { i ->
        when (val v = arr.opt(i)) {
            is JSONObject -> v.optString("url").ifBlank { v.optString("src") }.ifBlank { null }
            else -> v?.toString()?.takeIf { it.isNotBlank() }
        }
    }
}

data class ShopInfo(
    val gallery: List<String>,
    val price: Double,
    val originPrice: Double,
    /** money | points */
    val unit: String,
    val sales: Int,
    /** -1 不限，0 售罄 */
    val stock: Int,
    val specs: List<ShopSpec>,
    /** 规格串 -> 库存（stock_opts） */
    val stockMap: Map<String, Int>,
    val userRequired: List<ShopRequired>,
    val stockType: String,
    val stockAll: Int,
) {
    companion object {
        fun fromJson(o: JSONObject): ShopInfo {
            val gallery = parseShopImageArray(o.optJSONArray("gallery"))

            val specs = ArrayList<ShopSpec>()
            val specsArr = o.optJSONArray("specs")
            if (specsArr != null) {
                for (i in 0 until specsArr.length()) {
                    val so = specsArr.optJSONObject(i) ?: continue
                    val opts = ArrayList<ShopSpecOption>()
                    val optsArr = so.optJSONArray("opts")
                    if (optsArr != null) {
                        for (j in 0 until optsArr.length()) {
                            val oo = optsArr.optJSONObject(j) ?: continue
                            opts += ShopSpecOption(
                                index = oo.shopInt("index", j),
                                name = oo.shopStr("name"),
                                img = oo.shopStr("img").ifBlank { oo.shopStr("image") },
                            )
                        }
                    }
                    specs += ShopSpec(
                        index = so.shopInt("index", i),
                        name = so.shopStr("name").ifBlank { "规格${i + 1}" },
                        opts = opts,
                    )
                }
            }

            val stockMap = LinkedHashMap<String, Int>()
            o.optJSONObject("stockMap")?.let { sm ->
                val keys = sm.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    stockMap[k] = sm.shopInt(k, 0)
                }
            }

            return ShopInfo(
                gallery = gallery,
                price = o.shopDouble("price"),
                originPrice = o.shopDouble("origin_price"),
                unit = o.shopStr("unit", "money").ifBlank { "money" },
                sales = o.shopInt("sales"),
                stock = o.shopInt("stock", -1),
                specs = specs,
                stockMap = stockMap,
                userRequired = parseShopRequiredArray(o.optJSONArray("userRequired")),
                stockType = o.shopStr("stockType", "all"),
                stockAll = o.shopInt("stockAll", -1),
            )
        }
    }
}

data class ShopDetail(
    val id: Long,
    val title: String,
    val cover: String,
    val content: String,
    val url: String,
    val user: String,
    val avatar: String,
    val time: String,
    val views: Int,
    val likes: Int,
    val comments: Int,
    /** 非商品（post_type != shop_product）时为 null */
    val shop: ShopInfo?,
) {
    companion object {
        fun fromJson(o: JSONObject): ShopDetail = ShopDetail(
            id = o.shopLong("id"),
            title = o.shopStr("title"),
            cover = shopImageUrl(o),
            content = o.shopStr("content"),
            url = o.shopStr("url"),
            user = o.shopStr("user"),
            avatar = o.shopStr("avatar"),
            time = o.shopStr("time"),
            views = o.shopInt("views"),
            likes = o.shopInt("likes"),
            comments = o.shopInt("comments"),
            shop = o.optJSONObject("shop")?.let { ShopInfo.fromJson(it) },
        )
    }
}

/* ============================================================
 * 下单预览（mobile_community_order_preview）
 * ============================================================ */
data class ShopPaymentMethod(
    val key: String,
    val name: String,
)

data class OrderPreview(
    val userRequired: List<ShopRequired>,
    val userEmail: String,
    val payPrice: Double,
    val payPoints: Int,
    /** money | points */
    val payModo: String,
    val totalPrice: Double,
    val discount: Double,
    val needAddress: Boolean,
    val needEmail: Boolean,
    /** off | optional | required */
    val emailFill: String,
    val methods: List<ShopPaymentMethod>,
    val canPay: Boolean,
) {
    companion object {
        fun fromJson(o: JSONObject): OrderPreview {
            val methods = ArrayList<ShopPaymentMethod>()
            val arr = o.optJSONArray("methods")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val mo = arr.optJSONObject(i) ?: continue
                    val key = mo.shopStr("key")
                    if (key.isBlank()) continue
                    methods += ShopPaymentMethod(
                        key = key,
                        name = mo.shopStr("name").ifBlank { key },
                    )
                }
            }
            return OrderPreview(
                userRequired = parseShopRequiredArray(o.optJSONArray("userRequired")),
                userEmail = o.shopStr("userEmail"),
                payPrice = o.shopDouble("payPrice"),
                payPoints = o.shopInt("payPoints"),
                payModo = o.shopStr("payModo", "money").ifBlank { "money" },
                totalPrice = o.shopDouble("totalPrice"),
                discount = o.shopDouble("discount"),
                needAddress = o.shopBool("needAddress", true),
                needEmail = o.shopBool("needEmail"),
                emailFill = o.shopStr("emailFill", "off").ifBlank { "off" },
                methods = methods,
                canPay = o.shopBool("canPay"),
            )
        }
    }
}

/** mobile_community_shop_nonce 返回：submit 才是 shop_submit_order 的 _wpnonce。 */
data class ShopNonce(
    val submit: String,
    val pay: String,
    val action: String,
    val logged: Boolean,
    val userId: Long,
)

/* ============================================================
 * 购物车（get_cart / cart_add / cart_update / cart_del）
 * ============================================================ */
data class ShopCartItem(
    val id: Long,
    /** 规格串（|0_1|1_2 或 "0" / ""） */
    val okey: String,
    val title: String,
    val thumb: String,
    val price: Double,
    val count: Int,
    val subtotal: Double,
) {
    val key: String get() = "${id}_$okey"
}

data class ShopCart(
    val logged: Boolean,
    val items: List<ShopCartItem>,
    val count: Int,
    val total: Double,
) {
    companion object {
        fun fromJson(o: JSONObject): ShopCart {
            val items = ArrayList<ShopCartItem>()
            val arr = o.optJSONArray("items")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val io = arr.optJSONObject(i) ?: continue
                    items += ShopCartItem(
                        id = io.shopLong("id"),
                        okey = io.shopStr("okey"),
                        title = io.shopStr("title"),
                        thumb = io.shopStr("thumb"),
                        price = io.shopDouble("price"),
                        count = io.shopInt("count", 1),
                        subtotal = io.shopDouble("subtotal"),
                    )
                }
            }
            return ShopCart(
                logged = o.shopBool("logged"),
                items = items,
                count = o.shopInt("count"),
                total = o.shopDouble("total"),
            )
        }
    }
}

/* ============================================================
 * 收货地址簿（get_addresses / save_address / del_address）
 * ============================================================ */
data class ShopAddress(
    val id: String,
    val name: String,
    val phone: String,
    val province: String,
    val city: String,
    val address: String,
    val isDefault: Boolean,
    val county: String = "",
) {
    val fullAddress: String
        get() = listOf(province, city, address).filter { it.isNotBlank() }.joinToString(" ")
}

data class ShopAddressList(
    val logged: Boolean,
    val items: List<ShopAddress>,
) {
    companion object {
        fun fromJson(o: JSONObject): ShopAddressList {
            val items = ArrayList<ShopAddress>()
            val arr = o.optJSONArray("items")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val io = arr.optJSONObject(i) ?: continue
                    items += ShopAddress(
                        id = io.shopStr("id"),
                        name = io.shopStr("name"),
                        phone = io.shopStr("phone"),
                        province = io.shopStr("province"),
                        city = io.shopStr("city"),
                        address = io.shopStr("address"),
                        isDefault = io.shopBool("default"),
                        county = io.shopStr("county"),
                    )
                }
            }
            return ShopAddressList(logged = o.shopBool("logged"), items = items)
        }
    }
}

/** 提交订单时表单里的 address_data[name|phone|address] */
data class ShopAddressInput(
    val name: String,
    val phone: String,
    val address: String,
)

/** 地址簿新增/编辑表单（对齐 mobile_community_save_address 的字段；id 为空串=新建）。 */
data class ShopAddressDraft(
    val id: String = "",
    val name: String,
    val phone: String,
    val province: String = "",
    val city: String = "",
    val address: String,
    val isDefault: Boolean = false,
)

/* ============================================================
 * 订单（get_orders / get_order_detail）
 * ============================================================ */
/** 商品优惠活动（mobile_community_get_discounts.items[]）。 */
data class ShopDiscount(
    val id: Long,
    val name: String,
    val badge: String,
    val desc: String,
    val type: String,
    val limit: Double,
    val valid: Boolean,
    val reason: String,
)

data class ShopOrder(
    val id: Long,
    val orderNum: String,
    val postId: Long,
    val title: String,
    val thumb: String,
    val count: Int,
    val price: String,
    val status: String,
    val statusText: String,
    val canComment: Boolean,
    val time: String,
    /** 待支付订单（status=0 且有 payment_id）：列表可直接「去支付」 */
    val canPay: Boolean = false,
) {
    companion object {
        fun fromJson(o: JSONObject): ShopOrder = ShopOrder(
            id = o.shopLong("id"),
            orderNum = o.shopStr("order_num"),
            postId = o.shopLong("post_id"),
            title = o.shopStr("title"),
            thumb = o.shopStr("thumb"),
            count = o.shopInt("count", 1),
            price = o.shopStr("price"),
            status = o.shopStr("status"),
            statusText = o.shopStr("status_text"),
            canComment = o.shopBool("can_comment"),
            time = o.shopStr("time"),
            canPay = o.shopBool("can_pay"),
        )
    }
}

data class ShopOrderList(
    val items: List<ShopOrder>,
    val total: Int,
) {
    companion object {
        fun fromJson(o: JSONObject): ShopOrderList {
            val items = ArrayList<ShopOrder>()
            val arr = o.optJSONArray("items")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val io = arr.optJSONObject(i) ?: continue
                    items += ShopOrder.fromJson(io)
                }
            }
            return ShopOrderList(items = items, total = o.shopInt("total", items.size))
        }
    }
}

data class ShopExpressTrace(
    val time: String,
    val text: String,
)

/** 发货信息（order_detail.shipping）：自动发货内容 / 快递 / 无需物流。 */
data class ShopShipping(
    /** auto | manual | express */
    val type: String = "",
    /** 0 待发货 / 1 待收货 / 2 已完成 */
    val status: Int = 0,
    val statusText: String = "",
    /** fixed | card_pass | invit_code | opts | express | no_express */
    val deliveryType: String = "",
    val deliveryTypeName: String = "",
    val deliveryTime: String = "",
    val deliveryRemark: String = "",
    val receiveTime: String = "",
    val receiveRemark: String = "",
    val deliveryContent: String = "",
) {
    val isAuto: Boolean get() = type == "auto"
    val isEmpty: Boolean
        get() = type.isBlank() && deliveryType.isBlank() && deliveryContent.isBlank() &&
            deliveryTime.isBlank() && deliveryRemark.isBlank() && status == 0
}

data class ShopOrderDetail(
    val id: Long,
    val orderNum: String,
    val status: String,
    val statusText: String,
    val time: String,
    val payTime: String,
    val price: String,
    val payType: String,
    val productId: Long,
    val productTitle: String,
    val productThumb: String,
    val productCount: Int,
    val consigneeName: String,
    val consigneePhone: String,
    val consigneeAddress: String,
    val consigneeEmail: String = "",
    val expressCompany: String,
    val expressNumber: String,
    val traces: List<ShopExpressTrace>,
    /** 后端 can_comment：1/true 可评价（comment_status == 0），0/false 不可 */
    val canComment: Boolean = false,
    val canConfirmReceive: Boolean = false,
    val receiveNonce: String = "",
    val canClose: Boolean = false,
    val closeNonce: String = "",
    val canModifyAddress: Boolean = false,
    val modifyAddressNonce: String = "",
    /** 订单支付信息（App 内支付）：payment_id / 是否待支付可付款 / 主题收银台地址 */
    val paymentId: Long = 0L,
    val canPay: Boolean = false,
    val payUrl: String = "",
    /** 后端 comment_status 原始值：0 可评 / 1 已评 / 2 有售后 / -1 功能关闭 */
    val commentStatus: Int = 0,
    val shipping: ShopShipping? = null,
) {
    companion object {
        fun fromJson(o: JSONObject): ShopOrderDetail {
            val product = o.optJSONObject("product")
            val consignee = o.optJSONObject("consignee")
            val express = o.optJSONObject("express")
            val traces = ArrayList<ShopExpressTrace>()
            val traceArr = express?.optJSONArray("traces")
            if (traceArr != null) {
                for (i in 0 until traceArr.length()) {
                    val to = traceArr.optJSONObject(i) ?: continue
                    traces += ShopExpressTrace(
                        time = to.shopStr("time"),
                        text = to.shopStr("text"),
                    )
                }
            }
            return ShopOrderDetail(
                id = o.shopLong("id"),
                orderNum = o.shopStr("order_num"),
                status = o.shopStr("status"),
                statusText = o.shopStr("status_text"),
                time = o.shopStr("time"),
                payTime = o.shopStr("pay_time"),
                price = o.shopStr("price"),
                payType = o.shopStr("pay_type"),
                productId = product?.shopLong("id") ?: 0L,
                productTitle = product?.shopStr("title").orEmpty(),
                productThumb = product?.shopStr("thumb").orEmpty(),
                productCount = product?.shopInt("count", 1) ?: 1,
                consigneeName = consignee?.shopStr("name").orEmpty(),
                consigneePhone = consignee?.shopStr("phone").orEmpty(),
                consigneeAddress = consignee?.shopStr("address").orEmpty(),
                consigneeEmail = consignee?.shopStr("email").orEmpty(),
                expressCompany = express?.shopStr("company").orEmpty(),
                expressNumber = express?.shopStr("number").orEmpty(),
                traces = traces,
                canComment = o.shopBool("can_comment"),
                paymentId = o.shopLong("payment_id"),
                canPay = o.shopBool("can_pay"),
                payUrl = o.shopStr("pay_url"),
                commentStatus = o.shopInt("comment_status", 0),
                shipping = o.optJSONObject("shipping")?.let { so ->
                    ShopShipping(
                        type = so.shopStr("type"),
                        status = so.shopInt("status", 0),
                        statusText = so.shopStr("status_text"),
                        deliveryType = so.shopStr("delivery_type"),
                        deliveryTypeName = so.shopStr("delivery_type_name"),
                        deliveryTime = so.shopStr("delivery_time"),
                        deliveryRemark = so.shopStr("delivery_remark"),
                        receiveTime = so.shopStr("receive_time"),
                        receiveRemark = so.shopStr("receive_remark"),
                        deliveryContent = so.shopStr("delivery_content"),
                    )
                },
            )
        }
    }
}

/* ============================================================
 * 提交订单（shop_submit_order）请求 / 结果
 * ============================================================ */
/** 多件结算的单个商品项。 */
data class ShopOrderItem(
    val productId: Long,
    val optionsKey: String = "0",
    val count: Int = 1,
)

/** 优惠码校验结果。 */
data class ShopCouponResult(
    val coupon: String,
    val discount: Double,
    val price: Double,
    val title: String,
    val discountText: String,
    val msg: String = "",
)

data class ShopOrderRequest(
    val productId: Long,
    /** 规格串（无规格 "0"） */
    val optionsKey: String,
    val count: Int,
    /** 多件结算时的商品项（非空时优先于 productId/optionsKey/count）。 */
    val items: List<ShopOrderItem> = emptyList(),
    /** 商品必填项（user_required），按预览接口返回顺序提交 */
    val required: List<Pair<String, String>>,
    /** 需要收货地址时才带 */
    val address: ShopAddressInput?,
    /** 需要邮箱时才带；不需要时为空串 */
    val email: String,
    /** money | points（来自预览接口） */
    val payModo: String,
    /** 预览接口返回的实付金额（money） */
    val payPrice: Double,
    /** 预览接口返回的积分（points） */
    val payPoints: Int,
    /** 支付方式 key（money 时必填，来自预览 methods） */
    val paymentMethod: String,
    /** 已校验通过的优惠码；空串不带 */
    val coupon: String = "",
)

data class ShopOrderResult(
    val success: Boolean,
    val code: String = "",
    val msg: String = "",
    val orderNum: String = "",
    val payUrl: String = "",
    /** 主题 shop_submit_order 返回的 order_data[0].order_id / payment_data.id：用于 App 内拉起收银台。 */
    val orderId: Long = 0L,
    val paymentId: Long = 0L,
)

/**
 * 主题收银台地址（order_pay_modal）：页面渲染支付方式（微信/支付宝/余额…），由 App 内 WebView 打开，
 * 与站点登录态同一套 Cookie —— App 内完成支付，不再跳到系统浏览器。
 */
fun shopPayModalUrl(orderId: Long, orderNum: String, paymentId: Long): String =
    // 插件完整支付页（主题 header/footer 整页，带主题 CSS/JS）：admin-ajax 的 order_pay_modal 只是弹窗片段，WebView 里会裸样式
    "${com.maizll.leafcommunity.data.ApiClient.SITE_ROOT}/?mcp_pay=1&order_id=$orderId&payment_id=$paymentId"

/**
 * 把主题下单接口的错误翻成人话（对齐 H5 orderErrText + 需求要求的几类文案）。
 * code 优先（比 msg 稳定），再按关键词兜底。
 */
fun shopOrderErrorText(code: String, msg: String): String {
    val map = mapOf(
        "products_error" to "商品不存在或已下架，请刷新后重试",
        "login_error" to "请先登录再下单",
        "mix_error" to "积分商品和现金商品不能一起结算，请分开购买",
        "address_error" to "请先填写收货地址",
        "email_error" to "请填写正确的邮箱",
        "price_error" to "订单金额发生变化，请关闭面板后重新打开",
        "payment_method_error" to "请选择支付方式",
        "product_error" to "商品参数有变化（规格或库存），请重新选择",
        "user_required_error" to "还有必填信息没填完",
        "add_payment_error" to "站点未启用在线支付，请联系商家",
    )
    map[code]?.let { return it }
    if (msg.contains("支付数据创建失败") || msg.contains("add_payment", ignoreCase = true)) {
        return "站点未启用在线支付，请联系商家"
    }
    if (msg.contains("订单创建失败")) return "下单失败，请稍后重试或联系商家"
    if (msg.contains("参数错误")) return "商品参数缺失（可能是规格没选全），请重新选择"
    if (msg.contains("环境异常")) return "环境异常，下单凭证已失效，请稍后重试"
    if (msg.contains("请先登录")) return "请先登录后再下单"
    if (msg.contains("未选择商品")) return "未选择商品或商品已下架，请重新选择"
    if (msg.contains("订单金额发生变化")) return "订单金额发生变化，请关闭面板后重新打开"
    return msg.ifBlank { "提交失败，请稍后重试" }
}

/* ============================================================
 * 订单评价 / 售后（submit_order_comment / get_after_sale / apply_after_sale /
 * after_sale_records）
 * ============================================================ */

data class AfterSaleType(
    val key: String,
    val name: String,
    val reasons: List<String>,
)

data class AfterSaleInfo(
    val status: Int,
    val statusText: String,
    val canApply: Boolean,
    val types: List<AfterSaleType>,
    val maxPrice: Double,
) {
    companion object {
        fun fromJson(o: JSONObject): AfterSaleInfo {
            val types = ArrayList<AfterSaleType>()
            val arr = o.optJSONArray("types")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val to = arr.optJSONObject(i) ?: continue
                    val key = to.shopStr("key")
                    if (key.isBlank()) continue
                    val reasons = ArrayList<String>()
                    val ra = to.optJSONArray("reasons")
                    if (ra != null) {
                        for (j in 0 until ra.length()) {
                            val rv = ra.opt(j) ?: continue
                            if (rv == JSONObject.NULL) continue
                            val s = rv.toString()
                            if (s.isNotBlank()) reasons += s
                        }
                    }
                    types += AfterSaleType(
                        key = key,
                        name = to.shopStr("name").ifBlank { key },
                        reasons = reasons,
                    )
                }
            }
            return AfterSaleInfo(
                status = o.shopInt("status"),
                statusText = o.shopStr("status_text"),
                canApply = o.shopBool("can_apply"),
                types = types,
                maxPrice = o.shopDouble("max_price"),
            )
        }
    }
}

data class AfterSaleRecord(
    val status: Int,
    val statusText: String,
    val type: String,
    val typeText: String,
    val price: Double,
    val reason: String,
    val remark: String,
    val authorRemark: String,
    val applyTime: String,
    val handleTime: String,
    val endTime: String,
) {
    companion object {
        fun fromJson(o: JSONObject): AfterSaleRecord = AfterSaleRecord(
            status = o.shopInt("status"),
            statusText = o.shopStr("status_text"),
            type = o.shopStr("type"),
            typeText = o.shopStr("type_text").ifBlank { o.shopStr("type") },
            price = o.shopDouble("price"),
            reason = o.shopStr("reason"),
            remark = o.shopStr("remark"),
            authorRemark = o.shopStr("author_remark"),
            applyTime = o.shopStr("apply_time"),
            handleTime = o.shopStr("handle_time"),
            endTime = o.shopStr("end_time"),
        )
    }
}

internal fun parseAfterSaleRecords(arr: JSONArray?): List<AfterSaleRecord> {
    if (arr == null) return emptyList()
    val out = ArrayList<AfterSaleRecord>(arr.length())
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        out += AfterSaleRecord.fromJson(o)
    }
    return out
}

/** 需要填写退款金额的售后类型（对齐 H5 / 后端 apply_after_sale）。 */
fun afterSaleNeedsPrice(typeKey: String): Boolean =
    typeKey == "refund" || typeKey == "refund_return" || typeKey == "insured_price"

/** 原生支付 - 支付方式（pay_info.methods[]）。 */
data class ShopPayMethod(val key: String, val name: String)

/** 原生支付 - 订单支付信息（pay_info）。 */
data class ShopPayInfo(
    val orderId: Long,
    val orderNum: String,
    val paymentId: Long,
    val price: String,
    val status: String,
    val canPay: Boolean,
    val method: String,
    val overTime: String,
    val methods: List<ShopPayMethod>,
) {
    companion object {
        fun fromJson(o: JSONObject): ShopPayInfo = ShopPayInfo(
            orderId = o.shopLong("order_id"),
            orderNum = o.shopStr("order_num"),
            paymentId = o.shopLong("payment_id"),
            price = o.shopStr("price"),
            status = o.shopStr("status"),
            canPay = o.shopBool("can_pay"),
            method = o.shopStr("method"),
            overTime = o.shopStr("over_time"),
            methods = o.optJSONArray("methods")?.let { arr ->
                (0 until arr.length()).mapNotNull { i ->
                    val m = arr.optJSONObject(i) ?: return@mapNotNull null
                    val key = m.shopStr("key")
                    if (key.isBlank()) null else ShopPayMethod(key, m.shopStr("name").ifBlank { key })
                }
            } ?: emptyList(),
        )
    }
}

/** 原生支付 - 发起支付结果（pay_initiate）：已支付 / 二维码 / 跳转链接 / 错误。 */
data class ShopPayResult(
    val paid: Boolean,
    val failed: Boolean,
    val msg: String,
    val qrcode: String,
    val url: String,
    val formHtml: String = "",
    val appUrl: String = "",
    val openUrl: Boolean,
    val overTime: String,
) {
    companion object {
        fun fromJson(o: JSONObject): ShopPayResult = ShopPayResult(
            paid = o.shopBool("paid"),
            failed = o.shopBool("failed"),
            msg = o.shopStr("msg"),
            qrcode = o.shopStr("qrcode"),
            url = o.shopStr("url"),
            formHtml = o.shopStr("form_html"),
            appUrl = o.shopStr("app_url"),
            openUrl = o.shopBool("open_url"),
            overTime = o.shopStr("over_time"),
        )
    }
}


data class ShopContact(
    val name: String = "",
    val desc: String = "",
    val link: String = "",
    val img: String = "",
)

data class ShopContacts(
    val enabled: Boolean = false,
    val msgS: Boolean = false,
    val items: List<ShopContact> = emptyList(),
)
