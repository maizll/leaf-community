package com.maizll.leafcommunity.data.api.shop

import com.maizll.leafcommunity.data.ApiClient
import com.maizll.leafcommunity.data.ApiException
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.data.session.NonceStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * 商城数据层 —— 全部 action 均来自 H5 mcm.js ACTIONS 与
 * mobile-community-panel/includes/class-mcp-ajax.php 的真实注册：
 *
 * 读接口（ApiClient.post，不带 _mcp_nonce）：
 *   mobile_community_get_list            type=shop&page=&per_page=&tax=&sort=
 *   mobile_community_get_post            id=
 *   mobile_community_get_cart
 *   mobile_community_get_addresses
 *   mobile_community_get_after_sale       id=
 *   mobile_community_after_sale_records   id=
 *   mobile_community_order_preview       id=&qty=&options=
 *   mobile_community_shop_nonce          返回 submit/pay/action/logged/userId（刷新/读，游客可用）
 *   mobile_community_get_orders          page=
 *   mobile_community_get_order_detail    id=
 * 写接口（ApiClient.postWrite，自动带 _mcp_nonce）：
 *   mobile_community_cart_add            product_id=&options=&count=
 *   mobile_community_cart_update         product_id=&options=&count=
 *   mobile_community_cart_del            product_id=&options=
 *   mobile_community_save_address        name=&phone=&province=&city=&address=&is_default=&id=
 *   mobile_community_del_address         id=
 *   mobile_community_submit_order_comment order_id=&comment=&score_product=&score_service=&score_shipping=
 *   mobile_community_apply_after_sale    order_id=&type=&reason=&remark=&price=
 *
 * 下单是主题 action（不走插件 nonce 体系，_mcp_nonce 与 _wpnonce 不是一回事）：
 *   action=shop_submit_order
 *   _wpnonce 来自 mobile_community_shop_nonce 的 data.submit（wp_create_nonce('shop_submit_order')）
 *   表单 products[商品ID][规格串][count]、products[..][user_required][i][name|value]、
 *   price、payment_method、address_data[name|phone|address]、user_email、points
 *   成功响应是主题的 {order_data, payment_data, error:false}，不是插件的 {code:200,data}，
 *   所以这里自己发起原始表单 POST，同时仍附带 _mcp_nonce（与 H5 一致）。
 */
object ShopApi {

    private const val ACT_GET_LIST = "mobile_community_get_list"
    private const val ACT_GET_POST = "mobile_community_get_post"
    private const val ACT_GET_DISCOUNTS = "mobile_community_get_discounts"
    private const val ACT_COUPON_CHECK = "mobile_community_shop_coupon_check"
    private const val ACT_GET_CART = "mobile_community_get_cart"
    private const val ACT_CART_ADD = "mobile_community_cart_add"
    private const val ACT_CART_UPDATE = "mobile_community_cart_update"
    private const val ACT_CART_DEL = "mobile_community_cart_del"
    private const val ACT_GET_ADDRESSES = "mobile_community_get_addresses"
    private const val ACT_SAVE_ADDRESS = "mobile_community_save_address"
    private const val ACT_DEL_ADDRESS = "mobile_community_del_address"
    private const val ACT_GET_ORDERS = "mobile_community_get_orders"
    private const val ACT_GET_ORDER_DETAIL = "mobile_community_get_order_detail"
    private const val ACT_ORDER_PREVIEW = "mobile_community_order_preview"
    private const val ACT_SHOP_NONCE = "mobile_community_shop_nonce"
    private const val ACT_SUBMIT_ORDER = "shop_submit_order"
    private const val ACT_SUBMIT_ORDER_COMMENT = "mobile_community_submit_order_comment"
    private const val ACT_GET_AFTER_SALE = "mobile_community_get_after_sale"
    private const val ACT_APPLY_AFTER_SALE = "mobile_community_apply_after_sale"
    private const val ACT_AFTER_SALE_RECORDS = "mobile_community_after_sale_records"

    private const val UA = "MCM-Native/0.1.0 (Android)"
    private const val CONNECT_TIMEOUT_MS = 20_000
    private const val SUBMIT_READ_TIMEOUT_MS = 40_000
    /** 下单请求：主题会同步发起支付，网关慢时不能一直卡住 UI；超时后由调用方回查订单。 */
    private const val ORDER_CREATE_READ_TIMEOUT_MS = 8_000

    /** 最近待支付订单 ID（主题 submit_order 响应无 order_id 时兜底）。 */
    suspend fun latestPendingOrder(paymentId: Long = 0L): Long {
        val params = if (paymentId > 0L) mapOf("payment_id" to paymentId.toString()) else emptyMap()
        val env = ApiClient.post("mobile_community_latest_pending_order", params)
        return env.data.firstOrNull()?.optLong("order_id", 0L) ?: 0L
    }

    /** 文章/资源付费购买（主题 action=submit_order，order_type=1/2/5/6）。 */
    suspend fun submitPostOrder(orderType: Int, postId: Long, method: String, nonce: String): ShopOrderResult {
        val mcpNonce = runCatching { NonceStore.ensure() }.getOrNull().orEmpty()
        val params = ArrayList<Pair<String, String>>()
        params += "order_type" to orderType.toString()
        params += "post_id" to postId.toString()
        params += "payment_method" to method
        if (mcpNonce.isNotBlank()) params += "_mcp_nonce" to mcpNonce
        params += "_wpnonce" to nonce
        val res = rawPostForm("submit_order", params, ORDER_CREATE_READ_TIMEOUT_MS)
        return parseOrderResponse(res)
    }

    /** 申请修改订单收货地址（主题 action=order_modify_address）。返回 success to msg。 */
    suspend fun modifyOrderAddress(orderId: Long, nonce: String, newAddressJson: String): Pair<Boolean, String> {
        val params = ArrayList<Pair<String, String>>()
        params += "order_id" to orderId.toString()
        params += "new_address" to newAddressJson
        params += "_wpnonce" to nonce
        val res = rawPostForm("order_modify_address", params)
        val errVal = res.opt("error")
        val success = when (errVal) {
            is Boolean -> !errVal
            null, JSONObject.NULL -> res.optInt("code", 0) == 200
            else -> false
        }
        val msg = res.shopStr("msg").ifBlank { res.optJSONObject("data")?.shopStr("msg").orEmpty() }
        return success to msg
    }

    /** 取消未支付订单（主题 action=close_order）。返回 success to msg。 */
    suspend fun closeOrder(orderId: Long, nonce: String, reason: String): Pair<Boolean, String> {
        val params = ArrayList<Pair<String, String>>()
        params += "order_id" to orderId.toString()
        params += "cancel_reason" to reason
        params += "_wpnonce" to nonce
        val res = rawPostForm("close_order", params)
        val errVal = res.opt("error")
        val success = when (errVal) {
            is Boolean -> !errVal
            null, JSONObject.NULL -> res.optInt("code", 0) == 200
            else -> false
        }
        val msg = res.shopStr("msg").ifBlank { res.optJSONObject("data")?.shopStr("msg").orEmpty() }
        return success to msg
    }

    /** 确认收货（主题 action=order_receive_confirm）。返回 success to msg。 */
    suspend fun confirmReceive(orderId: Long, nonce: String): Pair<Boolean, String> {
        val params = ArrayList<Pair<String, String>>()
        params += "order_id" to orderId.toString()
        params += "_wpnonce" to nonce
        val res = rawPostForm("order_receive_confirm", params)
        val errVal = res.opt("error")
        val success = when (errVal) {
            is Boolean -> !errVal
            null, JSONObject.NULL -> res.optInt("code", 0) == 200
            else -> false
        }
        val msg = res.shopStr("msg").ifBlank { res.optJSONObject("data")?.shopStr("msg").orEmpty() }
        return success to msg
    }

    /** 提交提现申请（主题 action=apply_withdraw）。返回 success to msg。 */
    suspend fun applyWithdraw(
        userId: Long,
        nonce: String,
        rebateIds: String,
        incomeIds: String,
        effectiveSum: Double,
        amount: Double,
        message: String,
    ): Pair<Boolean, String> {
        val params = ArrayList<Pair<String, String>>()
        params += "user_id" to userId.toString()
        params += "rebate_ids" to rebateIds
        params += "income_ids" to incomeIds
        params += "effective_sum" to String.format(Locale.US, "%.2f", effectiveSum)
        params += "withdraw_money_type" to "custom"
        params += "custom_money" to String.format(Locale.US, "%.2f", amount)
        if (message.isNotBlank()) params += "message" to message
        params += "_wpnonce" to nonce
        val res = rawPostForm("apply_withdraw", params)
        val errVal = res.opt("error")
        val success = when (errVal) {
            is Boolean -> !errVal
            null, JSONObject.NULL -> res.optInt("code", 0) == 200
            else -> false
        }
        val msg = res.shopStr("msg").ifBlank {
            res.optJSONObject("data")?.shopStr("msg").orEmpty()
        }
        return success to msg
    }

    /** 提交会员开通/续费/升级订单（主题 action=submit_order，order_type=4）。 */
    suspend fun submitVipOrder(vipProductId: String, method: String, submitNonce: String = ""): ShopOrderResult {
        var nonce = submitNonce
        if (nonce.isBlank()) {
            val vip = ProfileApi.getVip()
            nonce = vip.submitNonce
        }
        if (nonce.isBlank()) return ShopOrderResult(false, "nonce_error", "下单凭证获取失败，请稍后重试")
        val mcpNonce = runCatching { NonceStore.ensure() }.getOrNull().orEmpty()
        val params = ArrayList<Pair<String, String>>()
        params += "order_type" to "4"
        params += "vip_product_id" to vipProductId
        params += "payment_method" to method
        if (mcpNonce.isNotBlank()) params += "_mcp_nonce" to mcpNonce
        params += "_wpnonce" to nonce
        val res = rawPostForm("submit_order", params)
        return parseOrderResponse(res)
    }

    /** 会员积分兑换（主题 points_initiate_pay，order_type=4）。 */
    suspend fun exchangeVipPoints(productId: String, nonce: String): Pair<Boolean, String> {
        val params = ArrayList<Pair<String, String>>()
        params += "order_type" to "4"
        params += "product_id" to productId
        params += "_wpnonce" to nonce
        val res = rawPostForm("points_initiate_pay", params)
        val err = res.opt("error")
        val ok = when (err) {
            is Boolean -> !err
            is Number -> err.toInt() == 0
            is String -> err == "0" || err.equals("false", true)
            else -> false
        }
        val msg = res.optString("msg", "")
        return ok to msg
    }

    /** 商城客服联系方式（主题客服配置）。 */
    suspend fun getShopContacts(): ShopContacts {
        val env = ApiClient.post("mobile_community_shop_contacts", emptyMap())
        val o = env.data.firstOrNull() ?: return ShopContacts()
        val items = (0 until (o.optJSONArray("items")?.length() ?: 0)).mapNotNull { i ->
            val x = o.optJSONArray("items")?.optJSONObject(i) ?: return@mapNotNull null
            ShopContact(
                name = x.optString("name", ""),
                desc = x.optString("desc", ""),
                link = x.optString("link", ""),
                img = x.optString("img", ""),
            )
        }
        return ShopContacts(
            enabled = o.optInt("enabled", 0) != 0,
            msgS = o.optInt("msg_s", 0) != 0,
            items = items,
        )
    }

    /** 我的商品收藏列表。 */
    suspend fun getFavorites(): List<ShopProduct> {
        val env = ApiClient.post("mobile_community_get_shop_favorites", emptyMap())
        val o = env.data.firstOrNull() ?: return emptyList()
        val arr = o.optJSONArray("items") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            arr.optJSONObject(i)?.let { runCatching { ShopProduct.fromJson(it) }.getOrNull() }
        }
    }

    /** 收藏/取消收藏商品；返回最新是否已收藏。 */
    suspend fun toggleFavorite(id: Long): Boolean {
        val env = ApiClient.postWrite("mobile_community_shop_favorite", mapOf("id" to id.toString()))
        val o = env.data.firstOrNull() ?: return false
        return o.optInt("active", 0) != 0
    }

    /** 校验优惠码：mobile_community_shop_coupon_check（写接口，登录）。 */
    suspend fun checkCoupon(code: String, productId: Long, price: Double): ShopCouponResult {
        val env = ApiClient.postWrite(
            ACT_COUPON_CHECK,
            mapOf(
                "coupon" to code.trim(),
                "product_id" to productId.toString(),
                "price" to String.format(Locale.US, "%.2f", price),
            ),
        )
        val o = env.data.firstOrNull() ?: throw ApiException("优惠码校验失败")
        return ShopCouponResult(
            coupon = o.optString("coupon", code.trim()),
            discount = o.optDouble("discount", 0.0).let { if (it.isNaN()) 0.0 else it },
            price = o.optDouble("price", price).let { if (it.isNaN()) price else it },
            title = o.optString("title", ""),
            discountText = o.optString("discount_text", ""),
            msg = o.optString("msg", ""),
        )
    }

    /** 商品优惠活动：mobile_community_get_discounts?id=。 */
    suspend fun getDiscounts(id: Long): List<ShopDiscount> {
        val env = ApiClient.post(ACT_GET_DISCOUNTS, mapOf("id" to id.toString()))
        val o = env.data.firstOrNull() ?: return emptyList()
        val arr = o.optJSONArray("items") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val d = arr.optJSONObject(i) ?: return@mapNotNull null
            ShopDiscount(
                id = d.optLong("id", 0L),
                name = d.optString("name", ""),
                badge = d.optString("badge", ""),
                desc = d.optString("desc", ""),
                type = d.optString("type", ""),
                limit = d.optDouble("limit", 0.0).let { if (it.isNaN()) 0.0 else it },
                valid = d.optInt("valid", 0) != 0,
                reason = d.optString("reason", ""),
            )
        }
    }

    // ---------------- 商品 ----------------

    suspend fun getList(
        page: Int,
        sort: String = "",
        perPage: Int = 10,
        tax: String = "",
        minPrice: String = "",
        maxPrice: String = "",
        inStock: Boolean = false,
    ): ShopPage {
        val params = LinkedHashMap<String, String>()
        params["page"] = page.toString()
        params["per_page"] = perPage.toString()
        params["type"] = "shop"
        params["tax"] = tax
        params["sort"] = sort
        // 价格区间（元）与「只看有货」：后端 get_list 已支持（min_price/max_price/in_stock=1）
        if (minPrice.isNotBlank()) params["min_price"] = minPrice
        if (maxPrice.isNotBlank()) params["max_price"] = maxPrice
        if (inStock) params["in_stock"] = "1"
        val env = ApiClient.post(ACT_GET_LIST, params)
        val items = env.data.mapNotNull { runCatching { ShopProduct.fromJson(it) }.getOrNull() }
        return ShopPage(items = items, hasMore = env.hasMore, total = env.total)
    }

    suspend fun getDetail(id: Long): ShopDetail {
        val env = ApiClient.post(ACT_GET_POST, mapOf("id" to id.toString()))
        val obj = env.data.firstOrNull() ?: throw ApiException("商品不存在或已下架", 404)
        return ShopDetail.fromJson(obj)
    }

    // ---------------- 购物车 ----------------

    suspend fun getCart(): ShopCart {
        val env = ApiClient.post(ACT_GET_CART)
        val obj = env.data.firstOrNull()
        return if (obj == null) ShopCart(logged = false, items = emptyList(), count = 0, total = 0.0)
        else ShopCart.fromJson(obj)
    }

    suspend fun cartAdd(productId: Long, optionsKey: String, count: Int) {
        ApiClient.postWrite(
            ACT_CART_ADD,
            mapOf(
                "product_id" to productId.toString(),
                "options" to optionsKey,
                "count" to count.toString(),
            ),
        )
    }

    suspend fun cartUpdate(productId: Long, optionsKey: String, count: Int) {
        ApiClient.postWrite(
            ACT_CART_UPDATE,
            mapOf(
                "product_id" to productId.toString(),
                "options" to optionsKey,
                "count" to count.toString(),
            ),
        )
    }

    suspend fun cartDelete(productId: Long, optionsKey: String) {
        ApiClient.postWrite(
            ACT_CART_DEL,
            mapOf(
                "product_id" to productId.toString(),
                "options" to optionsKey,
            ),
        )
    }

    // ---------------- 地址簿 ----------------

    suspend fun getAddresses(): ShopAddressList {
        val env = ApiClient.post(ACT_GET_ADDRESSES)
        val obj = env.data.firstOrNull() ?: return ShopAddressList(logged = false, items = emptyList())
        return ShopAddressList.fromJson(obj)
    }

    /**
     * 新建 / 编辑收货地址（mobile_community_save_address，写接口，_mcp_nonce）。
     * 字段对齐后端 save_address()：name / phone / province / city / address /
     * is_default(0|1)，编辑时再带 id；后端返回 data.id（新建时生成）。
     */
    suspend fun saveAddress(draft: ShopAddressDraft): String {
        val params = linkedMapOf(
            "name" to draft.name.trim(),
            "phone" to draft.phone.trim(),
            "province" to draft.province.trim(),
            "city" to draft.city.trim(),
            "address" to draft.address.trim(),
            "is_default" to if (draft.isDefault) "1" else "0",
        )
        if (draft.id.isNotBlank()) params["id"] = draft.id
        val env = ApiClient.postWrite(ACT_SAVE_ADDRESS, params)
        return env.data.firstOrNull()?.shopStr("id").orEmpty()
    }

    /** 删除收货地址（mobile_community_del_address，写接口，_mcp_nonce），参数 id。 */
    suspend fun deleteAddress(id: String) {
        ApiClient.postWrite(ACT_DEL_ADDRESS, mapOf("id" to id))
    }

    // ---------------- 下单预览 / 下单 ----------------

    /**
     * 下单预览（需登录）：
     *   id=商品ID&qty=数量&options=规格串（无规格传 "0"）
     * 返回真实金额、支付方式、是否需要地址/邮箱、商品必填项。
     * 未登录时插件此 action 未注册 nopriv，WordPress 会返回裸 "0"（ApiClient 报「响应不是 JSON：0」），
     * 这里统一归一成「请先登录」。
     */
    suspend fun orderPreview(productId: Long, qty: Int, optionsKey: String): OrderPreview {
        val env = try {
            ApiClient.post(
                ACT_ORDER_PREVIEW,
                mapOf(
                    "id" to productId.toString(),
                    "qty" to qty.coerceAtLeast(1).toString(),
                    "options" to optionsKey.ifBlank { "0" },
                ),
            )
        } catch (e: ApiException) {
            val rawMsg = e.message.orEmpty().trim()
            if (e.code == 401 || rawMsg == "0" || rawMsg.startsWith("响应不是 JSON") || rawMsg.contains("请先登录")) {
                throw ApiException("请先登录", 401)
            }
            throw e
        }
        val obj = env.data.firstOrNull() ?: throw ApiException("读取订单信息失败")
        return OrderPreview.fromJson(obj)
    }

    /**
     * 多件下单预览：items 走 mobile_community_order_preview 的 items JSON 参数
     * （[{id,options,qty},...]），由插件拼成主题 zib_shop_get_confirm_data 需要的
     * [商品ID => [规格串 => 数量]] 结构，返回合并后的实付金额、支付方式与必填项。
     */
    suspend fun orderPreviewItems(items: List<ShopOrderItem>): OrderPreview {
        if (items.isEmpty()) throw ApiException("请选择要结算的商品", 400)
        val arr = org.json.JSONArray()
        items.forEach { it ->
            arr.put(JSONObject().apply {
                put("id", it.productId)
                put("options", it.optionsKey.ifBlank { "0" })
                put("qty", it.count.coerceAtLeast(1))
            })
        }
        val env = try {
            ApiClient.post(ACT_ORDER_PREVIEW, mapOf("items" to arr.toString()))
        } catch (e: ApiException) {
            val rawMsg = e.message.orEmpty().trim()
            if (e.code == 401 || rawMsg == "0" || rawMsg.startsWith("响应不是 JSON") || rawMsg.contains("请先登录")) {
                throw ApiException("请先登录", 401)
            }
            throw e
        }
        val obj = env.data.firstOrNull() ?: throw ApiException("读取订单信息失败")
        return OrderPreview.fromJson(obj)
    }

    /**
     * 商城下单 nonce（游客也可取，用来判断登录态并给出「请先登录」）。
     * data: {submit: wp_create_nonce('shop_submit_order'), pay, action, logged, userId}
     */
    suspend fun shopNonce(): ShopNonce {
        val env = ApiClient.post(ACT_SHOP_NONCE)
        val obj = env.data.firstOrNull() ?: throw ApiException("下单凭证获取失败")
        return ShopNonce(
            submit = obj.shopStr("submit"),
            pay = obj.shopStr("pay"),
            action = obj.shopStr("action"),
            logged = obj.shopBool("logged"),
            userId = obj.shopLong("userId"),
        )
    }

    /**
     * 提交订单（主题 action=shop_submit_order）。
     *
     * 步骤与 H5 一致：
     *  1) 取 mobile_community_shop_nonce；logged=0 直接返回「请先登录」；
     *  2) 用返回的 submit 作为 _wpnonce（同时照 H5 带上 _mcp_nonce）提交原始表单；
     *  3) 若响应含「环境异常」= nonce 失效，重取一次 shop nonce 再试一次；
     *  4) 解析主题响应 {error:false, order_data, payment_data} / {error:true, code, msg}。
     */
    suspend fun submitOrder(request: ShopOrderRequest): ShopOrderResult {
        val nonce = shopNonce()
        if (!nonce.logged) return ShopOrderResult(false, "login_error", "请先登录")
        if (nonce.submit.isBlank()) {
            return ShopOrderResult(false, "nonce_error", "下单凭证获取失败，请稍后重试")
        }
        var mcpNonce = runCatching { NonceStore.ensure() }.getOrNull().orEmpty()
        var res = rawPostForm(ACT_SUBMIT_ORDER, orderParams(request, nonce.submit, mcpNonce))

        if (isEnvironmentError(res)) {
            val fresh = shopNonce()
            if (!fresh.logged) return ShopOrderResult(false, "login_error", "请先登录")
            if (fresh.submit.isNotBlank()) {
                mcpNonce = runCatching { NonceStore.ensure() }.getOrNull().orEmpty()
                res = rawPostForm(ACT_SUBMIT_ORDER, orderParams(request, fresh.submit, mcpNonce))
            }
        }
        return parseOrderResponse(res)
    }

    private fun orderParams(
        req: ShopOrderRequest,
        wpNonce: String,
        mcpNonce: String,
    ): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        val itemList = if (req.items.isNotEmpty()) req.items else listOf(
            ShopOrderItem(req.productId, req.optionsKey, req.count),
        )
        itemList.forEach { item ->
            val base = "products[${item.productId}][${item.optionsKey}]"
            out += "$base[count]" to item.count.toString()
            req.required.forEachIndexed { i, (name, value) ->
                out += "$base[user_required][$i][name]" to name
                out += "$base[user_required][$i][value]" to value
            }
        }
        req.address?.let { addr ->
            out += "address_data[name]" to addr.name
            out += "address_data[phone]" to addr.phone
            out += "address_data[address]" to addr.address
        }
        if (req.email.isNotBlank()) out += "user_email" to req.email
        if (req.payModo == "points") {
            out += "points" to req.payPoints.toString()
        } else {
            // 主题校验 round($_POST['price'],2) === 实际应付金额，必须带预览返回的实付价
            out += "price" to String.format(Locale.US, "%.2f", req.payPrice)
            out += "payment_method" to req.paymentMethod
        }
        if (req.coupon.isNotBlank()) out += "coupon" to req.coupon
        if (mcpNonce.isNotBlank()) out += "_mcp_nonce" to mcpNonce
        out += "_wpnonce" to wpNonce
        return out
    }

    private fun isEnvironmentError(o: JSONObject): Boolean {
        val msg = o.shopStr("msg").ifBlank { o.optJSONObject("data")?.shopStr("msg").orEmpty() }
        return msg.contains("环境异常")
    }

    private fun parseOrderResponse(o: JSONObject): ShopOrderResult {
        val errVal = o.opt("error")
        val success: Boolean = when (errVal) {
            is Boolean -> !errVal
            is Number -> errVal.toInt() == 0
            is String -> errVal == "0" || errVal.equals("false", ignoreCase = true)
            else -> o.shopStr("status").equals("success", ignoreCase = true) ||
                o.optInt("code", -1) == 200
        }
        val code = when (val c = o.opt("code")) {
            null, JSONObject.NULL -> ""
            else -> c.toString()
        }
        val data = o.optJSONObject("data")
        val msg = o.shopStr("msg").ifBlank { data?.shopStr("msg").orEmpty() }
        val orderArr = o.optJSONArray("order_data") ?: data?.optJSONArray("order_data")
        val firstOrder = orderArr?.optJSONObject(0)
        val orderNum = firstOrder?.shopStr("order_num").orEmpty()
        val orderId = firstOrder?.shopLong("order_id") ?: firstOrder?.shopLong("id") ?: 0L
        val paymentId = o.shopLong("payment_id").takeIf { it > 0L }
            ?: data?.optJSONObject("payment_data")?.shopLong("id")
            ?: firstOrder?.shopLong("payment_id") ?: 0L
        val payUrl = data?.shopStr("pay_url").orEmpty()
            .ifBlank { data?.shopStr("url").orEmpty() }
            .ifBlank { o.shopStr("pay_url") }
        return ShopOrderResult(
            success = success,
            code = if (success) "" else code,
            msg = if (success) "" else msg,
            orderNum = orderNum,
            payUrl = payUrl,
            orderId = orderId,
            paymentId = paymentId,
        )
    }

    /**
     * 原始表单 POST（application/x-www-form-urlencoded）：
     * - 用 ApiClient.ENDPOINT（不另写域名）
     * - Cookie 走 ApiClient 设置的默认 CookieManager（登录态、nonce 绑定同一会话）
     * - 不套 ApiClient.parse（主题响应没有 code:200，成功是 error:false）
     */
    private suspend fun rawPostForm(
        action: String,
        params: List<Pair<String, String>>,
        readTimeoutMs: Int = SUBMIT_READ_TIMEOUT_MS,
    ): JSONObject =
        withContext(Dispatchers.IO) {
            val form = buildString {
                append("action=").append(enc(action))
                params.forEach { (k, v) ->
                    append('&').append(enc(k)).append('=').append(enc(v))
                }
            }
            val conn = (URL(ApiClient.ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = readTimeoutMs
                doOutput = true
                useCaches = false
                instanceFollowRedirects = true
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                setRequestProperty("Accept", "application/json, text/plain, */*")
                setRequestProperty("X-Requested-With", "XMLHttpRequest")
                setRequestProperty("User-Agent", UA)
            }
            try {
                conn.outputStream.use { it.write(form.toByteArray(Charsets.UTF_8)) }
                val status = conn.responseCode
                val stream = if (status in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
                val raw = stream?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
                if (status !in 200..299) {
                    throw ApiException("HTTP $status：${raw.take(200)}", status)
                }
                val text = raw.trim()
                if (text.isEmpty()) throw ApiException("空响应")
                try {
                    JSONObject(text)
                } catch (e: Exception) {
                    throw ApiException("响应不是 JSON：${text.take(200)}")
                }
            } catch (e: ApiException) {
                throw e
            } catch (e: Exception) {
                throw ApiException(e.message ?: e.javaClass.simpleName)
            } finally {
                conn.disconnect()
            }
        }

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    // ---------------- 订单 ----------------

    suspend fun getOrders(page: Int = 1): ShopOrderList {
        val env = ApiClient.post(ACT_GET_ORDERS, mapOf("page" to page.toString()))
        val first = env.data.firstOrNull()
        return if (first != null && (first.has("items") || first.has("total"))) {
            ShopOrderList.fromJson(first)
        } else {
            ShopOrderList(items = env.data.map { ShopOrder.fromJson(it) }, total = env.data.size)
        }
    }

    suspend fun getOrderDetail(orderId: Long): ShopOrderDetail {
        val env = ApiClient.post(ACT_GET_ORDER_DETAIL, mapOf("id" to orderId.toString()))
        val obj = env.data.firstOrNull() ?: throw ApiException("订单不存在", 404)
        return ShopOrderDetail.fromJson(obj)
    }

    // ---------------- 订单评价 ----------------

    /**
     * 提交订单评价（mobile_community_submit_order_comment，写接口，_mcp_nonce）。
     * 字段对齐后端 submit_order_comment()：
     *   order_id / comment / score_product / score_service / score_shipping
     * 后端要求商品、服务评分 >= 1；评价资格由主题判定（已评 / 有售后 / 已关闭）。
     */
    suspend fun submitOrderComment(
        orderId: Long,
        comment: String,
        scoreProduct: Int,
        scoreService: Int,
        scoreShipping: Int,
        imgIds: List<Long> = emptyList(),
    ) {
        val params = linkedMapOf(
            "order_id" to orderId.toString(),
            "comment" to comment,
            "score_product" to scoreProduct.coerceIn(0, 5).toString(),
            "score_service" to scoreService.coerceIn(0, 5).toString(),
            "score_shipping" to scoreShipping.coerceIn(0, 5).toString(),
        )
        if (imgIds.isNotEmpty()) params["img_ids"] = imgIds.joinToString(",")
        ApiClient.postWrite(ACT_SUBMIT_ORDER_COMMENT, params)
    }

    // ---------------- 售后 ----------------

    /**
     * 售后可申请信息（mobile_community_get_after_sale，读接口，参数 id=订单ID）。
     * 可申请类型来自后端 can_apply 列表（不是主题全量选项）。
     */
    suspend fun getAfterSale(orderId: Long): AfterSaleInfo {
        val env = ApiClient.post(ACT_GET_AFTER_SALE, mapOf("id" to orderId.toString()))
        val obj = env.data.firstOrNull() ?: throw ApiException("售后信息加载失败")
        return AfterSaleInfo.fromJson(obj)
    }

    /**
     * 提交售后申请（mobile_community_apply_after_sale，写接口，_mcp_nonce）。
     * 字段对齐后端 apply_after_sale()：order_id / type / reason / remark / price（退款类才带）。
     */
    suspend fun applyAfterSale(
        orderId: Long,
        type: String,
        reason: String,
        remark: String,
        price: Double?,
    ) {
        val params = linkedMapOf(
            "order_id" to orderId.toString(),
            "type" to type,
            "reason" to reason,
            "remark" to remark,
        )
        if (price != null) params["price"] = String.format(Locale.US, "%.2f", price)
        ApiClient.postWrite(ACT_APPLY_AFTER_SALE, params)
    }

    /** 售后记录（mobile_community_after_sale_records，读接口，参数 id=订单ID）。 */
    suspend fun getAfterSaleRecords(orderId: Long): List<AfterSaleRecord> {
        val env = ApiClient.post(ACT_AFTER_SALE_RECORDS, mapOf("id" to orderId.toString()))
        val obj = env.data.firstOrNull() ?: return emptyList()
        return parseAfterSaleRecords(obj.optJSONArray("items"))
    }

    /** 原生支付信息（pay_info）：订单 + 可用支付方式。 */
    suspend fun getPayInfo(orderId: Long): ShopPayInfo {
        val env = ApiClient.post("mobile_community_pay_info", mapOf("order_id" to orderId.toString()))
        val o = env.data.firstOrNull() ?: throw ApiException("支付信息为空")
        return ShopPayInfo.fromJson(o)
    }

    /** 原生支付发起（pay_initiate）：已支付 / 二维码 / 跳转链接 / 错误。 */
    suspend fun initiatePay(orderId: Long, method: String): ShopPayResult {
        val env = ApiClient.postWrite(
            "mobile_community_pay_initiate",
            mapOf("order_id" to orderId.toString(), "method" to method),
        )
        val o = env.data.firstOrNull() ?: throw ApiException("支付发起失败")
        return ShopPayResult.fromJson(o)
    }
}
