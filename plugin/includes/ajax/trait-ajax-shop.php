<?php
/**
 * MCP_Ajax_Shop —— Shop 域接口（商城 / 购物车 / 收货地址 / 订单 / 支付 / 售后 / 优惠 / 收藏 / 客服）
 *
 * 从 class-mcp-ajax.php 按业务域迁出的第八批、也是最后一个业务域（行为不变，方法体逐字保留）。
 * 由 class MCP_Ajax 通过 `use MCP_Ajax_Shop;` 引入：
 * 跨域共享 helper（ok / err / card_item / post_cover_url / order_table / order_table_exists /
 * featured_image_missing / product_config_images / get_resource / theme_pz / user_level_max 等）留在主类；
 * Shop 专用 helper（addresses_raw / after_sale_can_apply / after_sale_order / cart_raw / meta_array /
 * order_data_meta / order_fetch_one / order_price_value / order_status_text / query_user_orders）随本 trait。
 */
if (!defined('ABSPATH')) exit;

trait MCP_Ajax_Shop {

	/**
	 * order_data 可能是数组、序列化字符串或 JSON
	 * （主题 ZibPay::get_all_meta() 里存的是序列化值，兼容层 maybe_unserialize 后再取）
	 */
	private static function meta_array($value) {
		if (is_string($value) && $value !== '') {
			$un = maybe_unserialize($value);
			if (is_array($un)) return $un;
			$json = json_decode($value, true);
			if (is_array($json)) return $json;
			return array();
		}
		return is_array($value) ? $value : array();
	}

	/** 读订单 order_data（统一走主题入口，兼容序列化/JSON） */
	private static function order_data_meta($oid) {
		$od = array();
		if (class_exists('zibpay') && method_exists('zibpay', 'get_meta')) {
			$od = zibpay::get_meta((int)$oid, 'order_data');
		}
		return self::meta_array($od);
	}

	/**
	 * 订单状态文案
	 * 依据 zibll 9.2 zibpay/functions/zibpay-func.php:291-305：
	 *   -2 已退款 / -1 已关闭 / 0 待支付 / 1 已支付（status 列是 varchar，zibpay/class/order-class.php:67）
	 * 兼容层多一个 2=已退款（class-zibpay-lite.php:61-64 ST_REFUND=2）。
	 */
	private static function order_status_text($status) {
		$status = (string)$status;
		$map = array(
			'-2' => '已退款',
			'-1' => '已关闭',
			'0'  => '待支付',
			'1'  => '已支付',
		);
		if (defined('MCP_ZIBPAY_LITE')) $map['2'] = '已退款';

		if (function_exists('zibpay_get_order_status_name')) {
			$name = zibpay_get_order_status_name($status);
			/* 主题函数里 `if (!$status) return $name;`，传 '0'/0 会把整张映射表返回，
			   这里只取对应项，避免把数组当字符串输出 */
			if (is_array($name)) {
				$name = isset($name[(int)$status]) ? (string)$name[(int)$status] : '';
			}
			if (is_string($name) && $name !== '') return $name;
		}
		return isset($map[$status]) ? $map[$status] : $status;
	}

	/**
	 * 查某用户的订单
	 * 主题 order_query() 返回 ['orders'=>[], 'total'=>n]（zibpay/class/order-class.php:443-660），
	 * 兼容层 order_query() 直接返回行数组（class-zibpay-lite.php:257-274），这里统一成行数组。
	 */
	private static function query_user_orders($uid, $limit = 40, $status = null) {
		$uid   = (int)$uid;
		$limit = max(1, (int)$limit);
		if (!$uid) return array();

		if (class_exists('zibpay') && method_exists('zibpay', 'order_query')) {
			$args = array(
				'user_id'  => $uid,
				'per_page' => $limit,   /* 主题分页参数 */
				'number'   => $limit,   /* 兼容层分页参数 */
				'orderby'  => 'id',
				'order'    => 'DESC',
			);
			if ($status !== null) $args['status'] = (string)$status;
			$res = zibpay::order_query($args);
			if (is_array($res) && isset($res['orders']) && is_array($res['orders'])) {
				return array_values($res['orders']);
			}
			if (is_array($res)) return array_values($res);
		}

		/* 兜底：直接查表（表名仍然取自 self::order_table()，不硬编码） */
		global $wpdb;
		if (!self::order_table_exists()) return array();
		$table  = self::order_table();
		$sql    = "SELECT * FROM `{$table}` WHERE user_id = %d";
		$params = array($uid);
		if ($status !== null) {
			$sql     .= ' AND status = %s';
			$params[] = (string)$status;
		}
		$sql     .= ' ORDER BY id DESC LIMIT %d';
		$params[] = $limit;
		$rows     = $wpdb->get_results($wpdb->prepare($sql, $params), ARRAY_A);
		return is_array($rows) ? $rows : array();
	}

	/** 取单笔订单（主题 zibpay/class/order-class.php:232，兼容层 class-zibpay-lite.php:245） */
	private static function order_fetch_one($oid) {
		$oid = (int)$oid;
		if (!$oid) return array();
		if (!self::order_table_exists()) return array();

		if (class_exists('zibpay') && method_exists('zibpay', 'get_order')) {
			$row = zibpay::get_order($oid);
			if (is_object($row)) $row = (array)$row;
			if (is_array($row) && $row) return $row;
			/* 主题找不到订单时返回 []，兼容层返回 false */
			return array();
		}

		global $wpdb;
		$table = self::order_table();
		$row   = $wpdb->get_row($wpdb->prepare("SELECT * FROM `{$table}` WHERE id = %d", $oid), ARRAY_A);
		return is_array($row) ? $row : array();
	}

	/** 订单实付金额：pay_price 为空时回落 order_price
	 *  （主题 zibpay/functions/zibpay-user.php:644 `$order['pay_price'] ?: $order['order_price']`）
	 */
	private static function order_price_value($row) {
		$pay   = isset($row['pay_price']) ? (float)$row['pay_price'] : 0;
		$order = isset($row['order_price']) ? (float)$row['order_price'] : 0;
		return $pay > 0 ? $pay : $order;
	}

	/**
	 * 真正「当前可申请」的售后类型列表
	 *
	 * zib_shop_get_order_after_sale_opt() 返回的是**全量选项数组**：
	 *   refund / refund_max_day / refund_return / replacement / warranty / insured_price ...
	 * 末尾才是 'can_apply' => ['refund', 'refund_return', ...]
	 * 依据：zibll 9.2 inc/functions/shop/inc/after-sale.php:262-359（结尾 $after_sale_opt['can_apply'] = $can_apply;）
	 * 旧代码把整个选项数组当类型列表，foreach 出来的是布尔/数字（refund=1、refund_max_day=7…），
	 * 白名单里永远没有真实类型，售后申请必然被拒。
	 */
	private static function after_sale_can_apply($order) {
		if (!function_exists('zib_shop_get_order_after_sale_opt') || !is_array($order)) return array();
		$opt = zib_shop_get_order_after_sale_opt($order);
		if (!is_array($opt)) return array();
		$can = isset($opt['can_apply']) && is_array($opt['can_apply']) ? $opt['can_apply'] : array();
		$out = array();
		foreach ($can as $t) {
			if (!is_string($t) || $t === '') continue;
			$out[] = $t;
		}
		return array_values(array_unique($out));
	}

	private static function after_sale_order($oid) {
		if (!class_exists('zibpay') || !method_exists('zibpay', 'get_order')) return null;
		$order = zibpay::get_order($oid);
		if (!$order) return null;
		$uid = get_current_user_id();
		$owner = (int)($order['user_id'] ?? 0);
		if ($owner !== $uid && !current_user_can('administrator')) return false;
		return $order;
	}

	public static function get_after_sale() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		$oid = absint($_REQUEST['id'] ?? 0);
		if (!$oid) self::err('缺少订单号', 400);
		$order = self::after_sale_order($oid);
		if ($order === null) self::err('订单不存在或本站未启用商城', 404);
		if ($order === false) self::err('没有权限查看这个订单', 403);

		/* 当前售后状态 */
		$status = function_exists('zib_shop_get_order_after_sale_status')
			? (int)zib_shop_get_order_after_sale_status($oid) : 0;
		/* 状态名同样只在「非 0」时才是个字符串：
		   主题 zib_shop_get_order_after_sale_status_name() 传 0/空 会返回整张映射表
		   （after-sale.php:130-160），此时取子项，避免 Array 转字符串 */
		$statusName = '';
		if (function_exists('zib_shop_get_order_after_sale_status_name')) {
			$sn = zib_shop_get_order_after_sale_status_name($status);
			if (is_array($sn)) $sn = isset($sn[$status]) ? (string)$sn[$status] : '';
			$statusName = is_string($sn) ? $sn : '';
		}

		/* 可申请的类型 + 每种类型可选原因（只认 can_apply，见 self::after_sale_can_apply()） */
		$types = array();
		$canTypes = self::after_sale_can_apply($order);
		if ($canTypes) {
			$typeNames = function_exists('zib_shop_get_after_sale_type_name')
				? (array)zib_shop_get_after_sale_type_name() : array();
			foreach ($canTypes as $t) {
				$reasons = array();
				if (function_exists('zib_shop_get_after_sale_type_reason')) {
					foreach ((array)zib_shop_get_after_sale_type_reason($t) as $rs) {
						if (is_array($rs) && isset($rs['t'])) $reasons[] = (string)$rs['t'];
						elseif (is_string($rs)) $reasons[] = $rs;
					}
				}
				$types[] = array(
					'key'     => (string)$t,
					'name'    => (string)($typeNames[$t] ?? $t),
					'reasons' => $reasons,
				);
			}
		}

		/* 可退上限 */
		$max = 0;
		if (class_exists('zibpay') && method_exists('zibpay', 'get_meta')) {
			/* order_data 可能是序列化字符串，统一走 self::order_data_meta() */
			$od  = self::order_data_meta($oid);
			$max = (float)($od['prices']['pay_price'] ?? 0);
		}

		self::ok(array(
			'status'      => $status,
			'status_text' => $statusName,
			'can_apply'   => in_array($status, array(1, 2), true) ? 0 : 1,
			'types'       => $types,
			'max_price'   => round($max, 2),
		));
	}

	public static function apply_after_sale() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) return;
		$oid = absint($_REQUEST['order_id'] ?? 0);
		if (!$oid) self::err('缺少订单号', 400);

		$order = self::after_sale_order($oid);
		if ($order === null) self::err('订单不存在或本站未启用商城', 404);
		if ($order === false) self::err('没有权限操作这个订单', 403);

		/* 订单类型必须匹配
		   主题 zib_shop_get_order_type() 返回 int 10（9.2 该函数已做商业加密，
		   直接调用实测 var_dump 得到 int(10)），而 order_type 列是 varchar(50)
		   （zibpay/class/order-class.php:52），从库里读出来是字符串 '10'。
		   用 !== 比较时 '10' !== 10 恒真 → 售后永远被拒，故按主题自身 20 处的写法统一用宽松比较
		   （action.php:686/781/805/857/1120/2045、inc/order.php:682/710/735/760/796、
		     inc/pay.php:102/121/135、inc/user.php:125/292 全部是 !=） */
		if (function_exists('zib_shop_get_order_type') && isset($order['order_type'])
			&& (string)$order['order_type'] !== (string)zib_shop_get_order_type()) {
			self::err('当前订单类型不支持申请售后', 400);
		}

		/* 状态判定交给主题：1/2 已在处理中，不允许重复申请 */
		$status = function_exists('zib_shop_get_order_after_sale_status')
			? (int)zib_shop_get_order_after_sale_status($oid) : 0;
		if (in_array($status, array(1, 2), true)) self::err('当前订单已申请售后，请勿重复申请', 400);

		$type   = sanitize_text_field(wp_unslash($_REQUEST['type'] ?? ''));
		$price  = (float)($_REQUEST['price'] ?? 0);
		$remark = sanitize_textarea_field(wp_unslash($_REQUEST['remark'] ?? ''));
		$reason = sanitize_text_field(wp_unslash($_REQUEST['reason'] ?? ''));
		if ($type === '') self::err('请选择售后类型', 400);

		/* 类型必须在主题给的可申请列表里（只认 can_apply，见 self::after_sale_can_apply()） */
		$allowed = self::after_sale_can_apply($order);
		if ($allowed && !in_array($type, $allowed, true)) {
			self::err('该售后类型当前不可申请', 400);
		}

		/* 退款金额上限（主题按实付金额限制） */
		$max = 0;
		if (class_exists('zibpay') && method_exists('zibpay', 'get_meta')) {
			/* order_data 可能是序列化字符串，统一走 self::order_data_meta() */
			$od  = self::order_data_meta($oid);
			$max = (float)($od['prices']['pay_price'] ?? 0);
		}
		if (in_array($type, array('refund', 'refund_return', 'insured_price'), true)) {
			if ($price <= 0) self::err('请输入退款金额', 400);
			if ($max > 0 && $price > $max) self::err('退款金额不能大于实付金额 ' . $max, 400);
		}

		if (!function_exists('zib_shop_user_apply_after_sale')) {
			self::err('本站未启用售后模块', 400);
		}

		/* 直接调内部落库函数，不走会 exit 的 ajax handler */
		zib_shop_user_apply_after_sale($order, array(
			'type'   => $type,
			'price'  => $price,
			'reason' => $reason,
			'remark' => $remark,
		));
		self::ok(array('ok' => 1, 'type' => $type));
	}

	/**
	 * 下单所需的 nonce
	 *
	 * 【关键】子比有两条互不相同下单接口，nonce 的 action 名**不能混用**：
	 *
	 *   ① 商城买商品 → zib_shop_ajax_submit_order()
	 *        inc/functions/shop/action/action.php
	 *        zib_ajax_verify_nonce('shop_submit_order');
	 *        （同文件 zib_shop_ajax_shop_confirm_modal() 下发 wp_create_nonce('shop_submit_order')）
	 *
	 *   ② 通用支付（付费阅读 / VIP / 充值 / 积分）→ zibpay_ajax_submit_order()
	 *        zibpay/functions/zibpay-order.php
	 *        zib_ajax_verify_nonce('submit_order');
	 *
	 * APP 商城下单走的是 ①，所以这里必须下发 action = shop_submit_order。
	 *
	 * 踩过的坑：曾误按 ② 的 action 改成 submit_order，导致 wp_verify_nonce 必假、
	 * 商城下单全部报「环境异常，请刷新页面后稍候再试」。改成 submit_order 是错的。
	 */
	public static function shop_nonce() {
		/* nonce 与会话绑定，任何缓存都会把它发给错误的用户 → 校验必假。
		   这里显式禁缓存，避免被页面缓存/CDN 命中。 */
		if (class_exists('MCP_Security') && method_exists('MCP_Security', 'browser_cache_headers')) {
			MCP_Security::browser_cache_headers();
		} else {
			nocache_headers();
		}
		self::ok(array(
			/* 商城下单：与 zib_shop_ajax_submit_order() 的校验一致 */
			'submit' => wp_create_nonce('shop_submit_order'),
			/* 通用支付链路的 action，仅当走 zibpay_ajax_submit_order 时才用得上 */
			'pay'    => wp_create_nonce('submit_order'),
			/* 点赞/收藏走的另一个 action（action/action.php 校验 post_action） */
			'action' => wp_create_nonce('post_action'),
			/* 前端据此在提交前先给出「请先登录」，而不是让用户看到「环境异常」 */
			'logged' => is_user_logged_in() ? 1 : 0,
			'userId' => get_current_user_id(),
		));
	}

	/**
	 * 下单 / 支付能力检测
	 *
	 * 【背景】子比商城的支付链路完全由独立插件 zibpay 提供：
	 *   zib_shop_ajax_submit_order() → zibpay::add_payment()
	 *   zib_shop_get_payment_methods() → zibpay_get_payment_methods()
	 * 主题本体只带 zibpay 的 assets（js/css），没有 PHP 类。
	 *
	 * 没装 zibpay 时直接调下单接口会 Fatal error（类不存在），
	 * 前端表现为「提交失败」或白屏 —— 用户只会觉得「支付坏了」，看不出原因。
	 *
	 * 这个接口让 App 提前知道能不能下单，好给出明确提示而不是报错。
	 */
	public static function shop_ready() {
		/* 真实类名是 ZibPay（PHP 类名不区分大小写，class_exists 两种写法都认）。
		   以「能不能建支付单」为准，而不是只看类在不在。 */
		$hasZibpay = (class_exists('ZibPay') || class_exists('zibpay'))
			&& function_exists('zibpay_get_payment_methods');
		$methods    = array();
		if ($hasZibpay && function_exists('zib_shop_get_payment_methods')) {
			try {
				foreach ((array)zib_shop_get_payment_methods() as $k => $v) {
					$methods[] = array(
						'key'  => (string)$k,
						'name' => is_array($v) ? (string)($v['name'] ?? $k) : (string)$v,
					);
				}
			} catch (Throwable $e) { $methods = array(); }
		}
		self::ok(array(
			'canPay'  => $hasZibpay ? 1 : 0,
			'methods' => $methods,
			'msg'     => $hasZibpay ? '' : '站点未启用在线支付（缺少 zibpay 插件），下单后请联系商家',
		));
	}

	/**
	 * 订单预览：拿到真实金额与可选支付方式
	 *
	 * 主题下单要求提交 price 与 payment_method，且会校验
	 *   round($_POST['price'],2) === round($payment_price,2)
	 * 不传就是 0，必然报「订单金额发生变化，请重新提交」——
	 * 这正是 App 里「点了结算但下不了单」的直接原因。
	 */
	public static function order_preview() {
		if (!is_user_logged_in()) self::err('请先登录', 401);

		if (!function_exists('zib_shop_get_confirm_data')) {
			self::err('站点未启用商城', 500);
		}

		/* 主题要的格式是 [商品ID => [规格串 => 数量]]，
		   规格串无规格时是 '0'，有规格时形如 |0_1|1_2。
		   支持多件结算：items=[{id,options,qty},...]（JSON 字符串或数组），
		   未传 items 时回退单商品 id/qty/options 参数。 */
		$products = array();
		$itemsRaw = null;
		if (isset($_REQUEST['items'])) {
			$itemsRaw = is_array($_REQUEST['items']) ? $_REQUEST['items'] : json_decode(wp_unslash((string)$_REQUEST['items']), true);
		}
		if (is_array($itemsRaw)) {
			foreach ($itemsRaw as $it) {
				if (!is_array($it)) continue;
				$ipid = absint($it['id'] ?? 0);
				if (!$ipid) continue;
				$iopt = isset($it['options']) ? trim((string)$it['options']) : '';
				if ($iopt === '') $iopt = '0';
				$iqty = max(1, absint($it['qty'] ?? 1) ?: 1);
				if (!isset($products[$ipid]) || !is_array($products[$ipid])) $products[$ipid] = array();
				$products[$ipid][$iopt] = (isset($products[$ipid][$iopt]) ? (int)$products[$ipid][$iopt] : 0) + $iqty;
			}
		}
		if (!$products) {
			$pid = absint($_REQUEST['id'] ?? 0);
			$qty = max(1, absint($_REQUEST['qty'] ?? 1) ?: 1);
			if (!$pid) self::err('缺少商品', 400);
			$optStr = isset($_REQUEST['options']) ? trim((string)$_REQUEST['options']) : '';
			if ($optStr === '') $optStr = '0';
			$products = array($pid => array($optStr => $qty));
		}
		/* 真 zibpay 内部可能因为余额不足、优惠券失效、库存锁等抛异常，
		   不能让它把整个接口打成 500 —— 前端那样只会看到「网络异常」 */
		try {
			$data = zib_shop_get_confirm_data($products);
		} catch (Throwable $e) {
			self::err('读取订单信息失败：' . $e->getMessage(), 500);
		}
		if (!$data) self::err('商品不存在或已下架', 404);

		$total = $data['total_data'] ?? array();
		$isPoints = (($data['pay_modo'] ?? '') === 'points');

		$methods = array();
		if (function_exists('zib_shop_get_payment_methods')) {
			try {
				$raw = zib_shop_get_payment_methods();
				if (is_array($raw)) {
					foreach ($raw as $k => $v) {
						/* 真 zibpay 的每项结构不统一：可能是数组（含 name/icon/desc），
						   也可能是纯字符串，两种都兼容 */
						$name = is_array($v)
							? (string)($v['name'] ?? $v['title'] ?? $k)
							: (string)$v;
						$methods[] = array(
							'key'  => (string)$k,
							'name' => $name,
						);
					}
				}
			} catch (Throwable $e) { $methods = array(); }
		}

		/* 当前用户邮箱：主题的 email_fill 为 required 时下单必须带邮箱，
		   前端据此预填，用户可改 */
		$uid = get_current_user_id();
		$uEmail = $uid ? (string)(get_userdata($uid)->user_email ?? '') : '';

		/* 商品必填项：从所有结算商品的配置读，按名称去重，前端据此渲染输入框 */
		$needReq = array();
		$seenReq = array();
		foreach (array_keys($products) as $qpid) {
			$pcfgReq = maybe_unserialize(get_post_meta($qpid, 'product_config', true));
			if (is_array($pcfgReq) && !empty($pcfgReq['user_required']) && is_array($pcfgReq['user_required'])) {
				foreach ($pcfgReq['user_required'] as $ur) {
					$uname = isset($ur['name']) ? (string)$ur['name'] : '';
					if ($uname !== '' && !isset($seenReq[$uname])) {
						$seenReq[$uname] = 1;
						$needReq[] = array('name' => $uname, 'desc' => (string)($ur['desc'] ?? ''));
					}
				}
			}
		}

		self::ok(array(
			'userRequired' => $needReq,
			'userEmail' => $uEmail,
			'payPrice'  => $isPoints ? 0 : (float)($total['pay_price'] ?? 0),
			'payPoints' => $isPoints ? (int)($total['pay_points'] ?? 0) : 0,
			'payModo'   => $isPoints ? 'points' : 'money',
			'totalPrice'=> (float)($total['total_price'] ?? 0),
			'discount'  => (float)($total['total_discount'] ?? 0),
			'needAddress' => !empty($data['shipping_has_express']) ? 1 : 0,
			'needEmail'   => (($data['email_fill'] ?? 'off') !== 'off') ? 1 : 0,
			'emailFill'   => (string)($data['email_fill'] ?? 'off'),
			'methods'   => $methods,
			'canPay'    => ((class_exists('ZibPay') || class_exists('zibpay')) && $methods) ? 1 : 0,
		));
	}

	/**
	 * 售后记录：读 order_data['after_sale_record']（主题落库的位置）。
	 * photo 类型与状态名都复用主题的映射，保持一致。
	 */
	public static function after_sale_records() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		$oid = absint($_REQUEST['id'] ?? 0);
		if (!$oid) self::err('缺少订单号', 400);
		$order = self::after_sale_order($oid);
		if ($order === null) self::err('订单不存在或本站未启用商城', 404);
		if ($order === false) self::err('没有权限查看这个订单', 403);

		$od = (class_exists('zibpay') && method_exists('zibpay', 'get_meta'))
			? (array)zibpay::get_meta($oid, 'order_data') : array();
		$records = isset($od['after_sale_record']) && is_array($od['after_sale_record'])
			? $od['after_sale_record'] : array();

		$statusNames = function_exists('zib_shop_get_order_after_sale_status_name')
			? (array)zib_shop_get_order_after_sale_status_name() : array();
		$typeNames = function_exists('zib_shop_get_after_sale_type_name')
			? (array)zib_shop_get_after_sale_type_name() : array();

		$items = array();
		foreach ($records as $r) {
			if (!is_array($r)) continue;
			$st = (int)($r['status'] ?? 0);
			$ty = (string)($r['type'] ?? '');
			$items[] = array(
				'status'       => $st,
				'status_text'  => (string)($statusNames[$st] ?? ''),
				'type'         => $ty,
				'type_text'    => (string)($typeNames[$ty] ?? $ty),
				'price'        => (float)($r['price'] ?? 0),
				'reason'       => (string)($r['reason'] ?? ''),
				'remark'       => (string)($r['remark'] ?? ''),
				'author_remark'=> (string)($r['author_remark'] ?? ''),
				'apply_time'   => (string)($r['user_apply_time'] ?? ''),
				'handle_time'  => (string)($r['author_handle_time'] ?? ''),
				'end_time'     => (string)($r['end_time'] ?? ''),
			);
		}
		/* 新申请排前面 */
		usort($items, function ($a, $b) { return strcmp($b['apply_time'], $a['apply_time']); });

		self::ok(array('items' => $items, 'total' => count($items)));
	}

	/**
	 * 订单详情：含商品、收货信息、支付、物流轨迹。
	 * 物流走主题 zib_shop_get_express_data（自带 30 分钟查询缓存），不重复请求快递接口。
	 */
	public static function get_order_detail() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		$oid = absint($_REQUEST['id'] ?? 0);
		if (!$oid) self::err('缺少订单号', 400);
		$uid = get_current_user_id();
		/* 表名：9.2 是 {prefix}zibpay_order（zibpay/class/order-class.php:15），旧代码写的
		   {prefix}zib_order 并不存在，导致「订单详情」恒返回「本站未启用商城」。 */
		if (!self::order_table_exists()) {
			self::err('本站未启用商城', 400);
		}
		$r = self::order_fetch_one($oid);
		if (!$r) self::err('订单不存在', 404);
		if ((int)($r['user_id'] ?? 0) !== $uid) self::err('没有权限查看这个订单', 403);

		$pid = intval($r['post_id'] ?? 0);
		$st  = (string)($r['status'] ?? '');

		/* order_data 里有 consignee / shipping_data / express_data
		   （可能是数组 / 序列化字符串 / JSON，统一走 self::order_data_meta()） */
		$meta = self::order_data_meta($oid);
		$consignee = isset($meta['consignee']) && is_array($meta['consignee']) ? $meta['consignee'] : array();

		/* 快递公司与单号：在 order_data.shipping_data 里，不在 zib_shop_get_express_data() 的返回体里。
		   依据：inc/functions/shop/inc/shipping.php:408-409（发货时写入 express_number / express_company_name）、
		        inc/functions/shop/inc/user-center.php:542-543（展示时读同一对字段）、
		        inc/functions/shop/inc/shipping.php:133-187（zib_shop_get_express_data 只返回 traces/state/signed） */
		$shipping_data = isset($meta['shipping_data']) && is_array($meta['shipping_data'])
			? $meta['shipping_data'] : array();
		$express = null;
		$shipping_number  = (string)($shipping_data['express_number'] ?? '');
		$shipping_company = (string)($shipping_data['express_company_name'] ?? '');
		if ($shipping_number !== '' || $shipping_company !== '' || function_exists('zib_shop_get_express_data')) {
			$express = array(
				'company' => $shipping_company,
				'number'  => $shipping_number,
				'state'   => '',
				'traces'  => array(),
			);
			if (function_exists('zib_shop_get_express_data')) {
				$orderArr = is_array($r) ? $r : (array)$r;
				$ex = zib_shop_get_express_data($orderArr);
				if (is_array($ex)) {
					$express['state'] = (string)($ex['state'] ?? '');
					$traces = $ex['traces'] ?? ($ex['data'] ?? array());
					foreach ((array)$traces as $t) {
						if (!is_array($t)) continue;
						$express['traces'][] = array(
							'time' => (string)($t['time'] ?? ($t['ftime'] ?? '')),
							'text' => (string)($t['context'] ?? ($t['desc'] ?? '')),
						);
					}
				}
			}
			/* 没有任何物流信息时不返回空壳，保持原有 null 语义 */
			if ($express['company'] === '' && $express['number'] === '' && !$express['traces'] && $express['state'] === '') {
				$express = null;
			}
		}

		$after_sale_status = function_exists('zib_shop_get_order_after_sale_status')
			? (int)zib_shop_get_order_after_sale_status($oid) : 0;
		$can_modify_address = ($st === '1' && $shipping_type === 'express' && $shipping_status === 0
			&& !in_array($after_sale_status, array(1, 2), true)) ? 1 : 0;
		$commentStatus = 0;
		if (function_exists('zib_shop_get_order_comment_status')) {
			$commentStatus = (int)zib_shop_get_order_comment_status($oid);
		}

		/* 发货信息：自动发货内容（卡密/网盘链接等）在 order_data.shipping_data.delivery_content，
		   运费类型在 order_data.shipping_type（auto/manual/express），发货状态由主题函数给出。 */
		$shipping_type = (string)($meta['shipping_type'] ?? '');
		$shipping_status = 0;
		if (function_exists('zib_shop_get_order_shipping_status')) {
			$shipping_status = (int)zib_shop_get_order_shipping_status($oid);
		}
		$shipping_status_text = '';
		if (function_exists('zib_shop_get_order_shipping_status_name')) {
			$shipping_status_text = (string)zib_shop_get_order_shipping_status_name($shipping_status);
		}
		if ($shipping_status_text === '') {
			$map = array(0 => '待发货', 1 => '待收货', 2 => '已完成');
			$shipping_status_text = $map[$shipping_status] ?? '';
		}
		$delivery_type = (string)($shipping_data['delivery_type'] ?? '');
		$delivery_type_name = '';
		if (function_exists('zib_shop_get_delivery_type_name')) {
			$delivery_type_name = (string)zib_shop_get_delivery_type_name($delivery_type);
		}
		if ($delivery_type_name === '') {
			$map = array(
				'express' => '快递', 'no_express' => '无需物流', 'auto' => '自动发货',
				'fixed' => '虚拟资源', 'invit_code' => '邀请码', 'card_pass' => '卡密',
				'opts' => '虚拟资源', 'manual' => '虚拟内容',
			);
			$delivery_type_name = $map[$delivery_type] ?? '';
		}
		$delivery_content_raw = isset($shipping_data['delivery_content']) ? (string)$shipping_data['delivery_content'] : '';
		$delivery_content = '';
		if ($delivery_content_raw !== '') {
			$delivery_content = str_replace(array('<br>', '<br/>', '<br />', '</p>', '</div>', '</li>'), "\n", $delivery_content_raw);
			$delivery_content = trim(html_entity_decode(wp_strip_all_tags($delivery_content), ENT_QUOTES, 'UTF-8'));
			$delivery_content = preg_replace("/\n{3,}/", "\n\n", $delivery_content);
		}

		self::ok(array(
			'id'           => $oid,
			'order_num'    => (string)($r['order_num'] ?? $oid),
			'status'       => $st,
			'status_text'  => self::order_status_text($st),
			'time'         => (string)($r['create_time'] ?? ($r['time'] ?? '')),
			'pay_time'     => (string)($r['pay_time'] ?? ''),
			/* 金额列是 pay_price / order_price，表里没有 price 列
			   （order_price 见 zibpay/class/order-class.php:51，pay_price 见 :57） */
			'price'        => (string)self::order_price_value($r),
			'pay_type'     => (string)($r['pay_type'] ?? ''),
			/* App 内支付：待支付且有 payment_id 时给完整支付页地址（?mcp_pay=1，主题 header/footer 整页） */
			'payment_id'   => (int)($r['payment_id'] ?? 0),
			'can_pay'      => ($st === '0' && !empty($r['payment_id'])) ? 1 : 0,
			'pay_url'      => ($st === '0' && !empty($r['payment_id']))
				? add_query_arg(
					array(
						'mcp_pay'    => 1,
						'order_id'   => (int)$oid,
						'payment_id' => (int)$r['payment_id'],
					),
					home_url('/')
				)
				: '',
			'product'      => array(
				'id'    => $pid,
				'title' => $pid ? get_the_title($pid) : '',
				'thumb' => $pid ? self::post_cover_url($pid, 'medium') : '',
				'count' => (int)($r['count'] ?? 1),
			),
			'consignee'    => array(
				'name'    => (string)($consignee['name'] ?? ''),
				'phone'   => (string)($consignee['phone'] ?? ''),
				'email'   => (string)($consignee['email'] ?? ''),
				'address' => trim(((string)($consignee['province'] ?? '')) . ((string)($consignee['city'] ?? '')) . ((string)($consignee['address'] ?? ''))),
			),
			'express'      => $express,
			'can_confirm_receive' => ($st === '1' && $shipping_status === 1) ? 1 : 0,
			'receive_nonce' => wp_create_nonce('order_receive_confirm'),
			'can_close' => ($st === '0') ? 1 : 0,
			'close_nonce' => wp_create_nonce('close_order'),
			'can_modify_address' => $can_modify_address,
			'modify_address_nonce' => wp_create_nonce('order_modify_address'),
			'shipping'     => array(
				'type'             => $shipping_type,
				'status'           => $shipping_status,
				'status_text'      => $shipping_status_text,
				'delivery_type'    => $delivery_type,
				'delivery_type_name' => $delivery_type_name,
				'delivery_time'    => (string)($shipping_data['delivery_time'] ?? ''),
				'delivery_remark'  => (string)($shipping_data['delivery_remark'] ?? ''),
				'receive_time'     => (string)($shipping_data['receive_time'] ?? ''),
				'receive_remark'   => (string)($shipping_data['receive_remark'] ?? ''),
				'delivery_content' => $delivery_content,
			),
			'can_comment'  => $commentStatus === 0 ? 1 : 0,
			'comment_status' => $commentStatus,
		));
	}

	/**
	 * 订单评价：复用主题 zib_shop_order_comment_handle，
	 * 评价有效性（已评过 / 有售后 / 功能关闭）全部由主题判定。
	 */
	public static function submit_order_comment() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) return;
		$oid = absint($_REQUEST['order_id'] ?? 0);
		if (!$oid) self::err('缺少订单号', 400);

		if (!function_exists('zib_shop_get_order') || !function_exists('zib_shop_order_comment_handle')) {
			self::err('本站未启用商城评价模块', 400);
		}
		$order = zib_shop_get_order($oid);
		if (!$order) self::err('订单不存在', 404);

		$owner = 0;
		if (is_array($order)) $owner = (int)($order['user_id'] ?? ($order['order_user'] ?? 0));
		elseif (is_object($order)) $owner = (int)($order->user_id ?? 0);
		if ($owner && $owner !== get_current_user_id()) self::err('没有权限评价这个订单', 403);

		$status = function_exists('zib_shop_get_order_comment_status') ? (int)zib_shop_get_order_comment_status($oid) : 0;
		if ($status === -1) self::err('商品评价功能已关闭', 400);
		if ($status === 1)  self::err('订单已评价，请勿重复评价', 400);
		if ($status === 2)  self::err('当前订单存在售后，无法评价', 400);

		$content = isset($_REQUEST['comment']) ? wp_filter_kses(wp_unslash($_REQUEST['comment'])) : '';
		$score = array(
			'product'  => absint($_REQUEST['score_product'] ?? 0),
			'service'  => absint($_REQUEST['score_service'] ?? 0),
			'shipping' => absint($_REQUEST['score_shipping'] ?? 0),
		);
		if ($score['product'] < 1 || $score['service'] < 1) self::err('请对商品和服务评分', 400);

		$img_ids = array();
		if (!empty($_REQUEST['img_ids'])) {
			$raw_ids = is_array($_REQUEST['img_ids']) ? $_REQUEST['img_ids'] : explode(',', (string)$_REQUEST['img_ids']);
			foreach ($raw_ids as $iid) {
				$iid = absint($iid);
				if ($iid > 0) $img_ids[] = $iid;
			}
		}
		$res = zib_shop_order_comment_handle($order, array('comment' => $content, 'score_data' => $score, 'img_ids' => $img_ids));
		if (is_wp_error($res)) self::err($res->get_error_message(), 400);
		self::ok(array('ok' => 1));
	}

	/** 商城客服联系方式（主题 shop_author_contact_opt）。 */
	public static function shop_contacts() {
		$opt = function_exists('_pz') ? _pz('shop_author_contact_opt', array()) : array();
		$more = array();
		if (!empty($opt['more']) && is_array($opt['more'])) {
			foreach ($opt['more'] as $m) {
				if (empty($m['name'])) continue;
				$more[] = array(
					'name' => (string)$m['name'],
					'desc' => (string)($m['desc'] ?? ''),
					'link' => (string)($m['link'] ?? ''),
					'img' => (string)($m['img'] ?? ''),
				);
			}
		}
		self::ok(array(
			'enabled' => ($more || !empty($opt['msg_s'])) ? 1 : 0,
			'msg_s' => !empty($opt['msg_s']) ? 1 : 0,
			'items' => $more,
		));
	}

	/** 最近一条待支付订单（主题 submit_order 响应不含 order_id 时兜底） */
	public static function latest_pending_order() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!self::order_table_exists()) self::err('本站未启用订单', 400);
		global $wpdb;
		$table = self::order_table();
		$uid = get_current_user_id();
		$payPid = absint($_REQUEST['payment_id'] ?? 0);
		if ($payPid) {
			$row = $wpdb->get_row($wpdb->prepare(
				"SELECT id, order_num, order_type, post_id, payment_id, status FROM {$table} WHERE user_id = %d AND payment_id = %d ORDER BY id DESC LIMIT 1",
				$uid, $payPid
			));
		} else {
			$row = $wpdb->get_row($wpdb->prepare(
				"SELECT id, order_num, order_type, post_id, payment_id, status FROM {$table} WHERE user_id = %d AND status = 0 ORDER BY id DESC LIMIT 1",
				$uid
			));
		}
		if (!$row) self::ok(array('order_id' => 0));
		self::ok(array(
			'order_id' => (int)$row->id,
			'order_num' => (string)$row->order_num,
			'order_type' => (int)$row->order_type,
			'post_id' => (int)$row->post_id,
			'payment_id' => (int)$row->payment_id,
			'status' => (string)$row->status,
		));
	}

	/** 校验商城优惠码（复用主题 zibpay_is_coupon_available / zibpay_get_coupon_order_price） */
	public static function shop_coupon_check() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('shop_coupon_check', 30, 600)) self::err('操作过于频繁，请稍后再试', 429);
		$code = function_exists('sanitize_text_field') ? sanitize_text_field(wp_unslash($_REQUEST['coupon'] ?? '')) : trim((string)($_REQUEST['coupon'] ?? ''));
		if ($code === '') self::err('请输入优惠码', 400);
		if (!function_exists('zibpay_is_coupon_available') || !function_exists('zibpay_get_coupon_order_price')) {
			self::err('本站未启用优惠码功能', 400);
		}
		$order_type = function_exists('zib_shop_get_order_type') ? zib_shop_get_order_type() : 0;
		$pid = absint($_REQUEST['product_id'] ?? 0);
		$coupon = zibpay_is_coupon_available($code, $order_type, $pid);
		if (!is_array($coupon)) self::err('优惠码无效', 400);
		if (!empty($coupon['error'])) self::err((string)($coupon['msg'] ?? '优惠码不可用'), 400);
		$price = max(0.0, (float)($_REQUEST['price'] ?? 0));
		$new = (float)zibpay_get_coupon_order_price($price, $coupon);
		$discount = max(0.0, round($price - $new, 2));
		self::ok(array(
			'coupon' => $code,
			'discount' => $discount,
			'price' => round($new, 2),
			'title' => (string)($coupon['title'] ?? ''),
			'discount_text' => (string)($coupon['discount_text'] ?? ''),
			'msg' => '优惠码可用',
		));
	}

	/** 商品收藏/取消收藏（对齐主题 favorite_product：user meta favorite_product + post meta favorite_count） */
	public static function shop_favorite() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('shop_favorite', 60, 600)) self::err('操作过于频繁，请稍后再试', 429);
		$id = absint($_REQUEST['id'] ?? 0);
		if (!$id) self::err('缺少商品', 400);
		$p = get_post($id);
		if (!$p || $p->post_type !== 'shop_product' || $p->post_status !== 'publish') self::err('商品不存在或已下架', 404);
		$uid = get_current_user_id();
		$fav = mcp_umeta_get($uid, 'favorite_product', true);
		$fav = is_array($fav) ? array_values(array_filter(array_map('absint', $fav))) : array();
		$exists = in_array($id, $fav, true);
		if ($exists) {
			$fav = array_values(array_filter($fav, function ($v) use ($id) { return (int)$v !== $id; }));
			$active = 0;
		} else {
			$fav[] = $id;
			$active = 1;
		}
		mcp_umeta_set($uid, 'favorite_product', array_values(array_unique($fav)));
		$count = (int)get_post_meta($id, 'favorite_count', true) + ($exists ? -1 : 1);
		if ($count < 0) $count = 0;
		update_post_meta($id, 'favorite_count', $count);
		do_action('shop_favorite_product', $id, $uid);
		self::ok(array('id' => $id, 'active' => $active, 'count' => $count, 'msg' => $active ? '已收藏' : '已取消收藏'));
	}

	/** 我的商品收藏列表（复用 card_item，返回与商城列表一致的卡片字段） */
	public static function get_shop_favorites() {
		if (!is_user_logged_in()) self::ok(array('logged' => 0, 'items' => array()));
		$uid = get_current_user_id();
		$fav = mcp_umeta_get($uid, 'favorite_product', true);
		$fav = is_array($fav) ? array_values(array_filter(array_map('absint', $fav))) : array();
		$items = array();
		foreach ($fav as $id) {
			$p = get_post($id);
			if (!$p || $p->post_type !== 'shop_product' || $p->post_status !== 'publish') continue;
			$item = self::card_item($p, 'shop');
			if (is_array($item)) $items[] = $item;
		}
		self::ok(array('logged' => 1, 'items' => $items, 'count' => count($items)));
	}

	public static function get_discounts() {
		$pid = absint($_REQUEST['id'] ?? 0);
		if (!$pid) self::err('缺少商品', 400);
		$list = array();
		if (function_exists('zib_shop_get_product_discount')) {
			foreach ((array)zib_shop_get_product_discount($pid, false) as $d) {
				$list[] = array(
					'id'     => (int)($d['id'] ?? 0),
					'name'   => (string)($d['name'] ?? ''),
					'badge'  => (string)($d['small_badge'] ?? ''),
					'desc'   => wp_strip_all_tags((string)($d['desc'] ?? '')),
					'type'   => (string)($d['discount_type'] ?? ''),
					'limit'  => (float)($d['price_limit'] ?? 0),
					'valid'  => !empty($d['is_valid']) ? 1 : 0,
					'reason' => (string)($d['discount_error'] ?? ''),
				);
			}
		}
		self::ok(array('items' => $list));
	}

	/* ================================================================
	   购物车（复用主题 shop_cart user meta：[商品ID => [规格键 => 数量]]）
	   ================================================================ */
	private static function cart_raw($uid) {
		if (function_exists('zib_shop_get_cart_items')) return (array)zib_shop_get_cart_items($uid);
		$c = mcp_umeta_get($uid, 'shop_cart', true);
		return is_array($c) ? $c : array();
	}

	public static function get_cart() {
		if (!is_user_logged_in()) self::ok(array('logged' => 0, 'items' => array(), 'count' => 0, 'total' => 0));
		$uid = get_current_user_id();
		$raw = self::cart_raw($uid);
		$items = array();
		$total = 0;
		$count = 0;
		foreach ($raw as $pid => $opts) {
			$p = get_post($pid);
			if (!$p || $p->post_type !== 'shop_product' || $p->post_status !== 'publish') continue;
			$price = 0;
			if (function_exists('zib_shop_get_product_config')) {
				$price = (float)zib_shop_get_product_config($pid, 'start_price', 0);
			}
			$thumb = self::post_cover_url($pid, 'medium');
			if (!$thumb) {
				$cartCfg = maybe_unserialize(get_post_meta($pid, 'product_config', true));
				$cartCfg = is_array($cartCfg) ? $cartCfg : array();
				foreach (array('cover','thumb','image','thumbnail','img','pic','product_image','image_url') as $ik) {
					$iv = $cartCfg[$ik] ?? get_post_meta($pid, $ik, true);
					if (is_numeric($iv)) $iv = wp_get_attachment_image_url((int)$iv, 'medium');
					if (is_array($iv)) $iv = reset($iv);
					if (is_string($iv) && trim($iv) !== '') { $thumb = MCP_Content::app_img_url(trim($iv)); break; }
				}
			}
			foreach ((array)$opts as $okey => $n) {
				$n = (int)$n;
				if ($n <= 0) continue;
				$items[] = array(
					'id'     => (int)$pid,
					'okey'   => (string)$okey,
					'title'  => get_the_title($p),
					'thumb'  => $thumb,
					'price'  => $price,
					'count'  => $n,
					'subtotal' => round($price * $n, 2),
				);
				$total += $price * $n;
				$count += $n;
			}
		}
		self::ok(array('logged' => 1, 'items' => $items, 'count' => $count, 'total' => round($total, 2)));
	}

	public static function cart_add() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) return;
		$pid   = absint($_REQUEST['product_id'] ?? 0);
		$count = max(1, absint($_REQUEST['count'] ?? 1));
		$okey  = sanitize_text_field(wp_unslash($_REQUEST['options'] ?? ''));
		if (!$pid) self::err('缺少商品', 400);
		$p = get_post($pid);
		if (!$p || $p->post_type !== 'shop_product') self::err('商品不存在', 404);

		$uid = get_current_user_id();
		$cart = self::cart_raw($uid);
		if (!isset($cart[$pid]) || !is_array($cart[$pid])) $cart[$pid] = array();
		$cart[$pid][$okey] = (isset($cart[$pid][$okey]) ? (int)$cart[$pid][$okey] : 0) + $count;
		mcp_umeta_set($uid, 'shop_cart', $cart);

		$n = 0;
		foreach ($cart as $o) { foreach ((array)$o as $v) { $n += (int)$v; } }
		self::ok(array('count' => $n));
	}

	public static function cart_update() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) return;
		$pid   = absint($_REQUEST['product_id'] ?? 0);
		$okey  = sanitize_text_field(wp_unslash($_REQUEST['options'] ?? ''));
		$count = absint($_REQUEST['count'] ?? 0);
		if (!$pid) self::err('缺少商品', 400);

		$uid = get_current_user_id();
		$cart = self::cart_raw($uid);
		if (!isset($cart[$pid])) self::err('购物车里没有这个商品', 404);
		if ($count <= 0) {
			unset($cart[$pid][$okey]);
			if (empty($cart[$pid])) unset($cart[$pid]);
		} else {
			$cart[$pid][$okey] = $count;
		}
		mcp_umeta_set($uid, 'shop_cart', $cart);

		$n = 0;
		foreach ($cart as $o) { foreach ((array)$o as $v) { $n += (int)$v; } }
		self::ok(array('count' => $n));
	}

	public static function cart_del() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) return;
		$pid  = absint($_REQUEST['product_id'] ?? 0);
		$okey = sanitize_text_field(wp_unslash($_REQUEST['options'] ?? ''));
		if (!$pid) self::err('缺少商品', 400);

		$uid = get_current_user_id();
		$cart = self::cart_raw($uid);
		if (isset($cart[$pid])) {
			if ($okey === '') unset($cart[$pid]);
			else unset($cart[$pid][$okey]);
			if (!empty($cart[$pid]) === false) unset($cart[$pid]);
		}
		mcp_umeta_set($uid, 'shop_cart', $cart);
		self::ok(array('ok' => 1));
	}

	/**
	 * App 内注册。字段与主题 user_signup 一致：name / password2 / repassword / email
	 * 站点开启注册验证码时返回 need_verify，让前端引导去网页完成。
	 */
	private static function addresses_raw($uid) {
		if (function_exists('zib_shop_get_user_addresses')) {
			return (array)zib_shop_get_user_addresses($uid);
		}
		$a = mcp_umeta_get($uid, 'shop_addresses', true);
		return is_array($a) ? array_filter($a) : array();
	}

	public static function get_addresses() {
		if (!is_user_logged_in()) self::ok(array('logged' => 0, 'items' => array()));
		$uid = get_current_user_id();
		$list = array();
		foreach (self::addresses_raw($uid) as $a) {
			$list[] = array(
				'id'       => (string)($a['id'] ?? ''),
				'name'     => (string)($a['name'] ?? ''),
				'phone'    => (string)($a['phone'] ?? ''),
				'province' => (string)($a['province'] ?? ''),
				'city'     => (string)($a['city'] ?? ''),
				'county'   => (string)($a['county'] ?? ''),
				'address'  => (string)($a['address'] ?? ''),
				'default'  => !empty($a['is_default']) ? 1 : 0,
			);
		}
		self::ok(array('logged' => 1, 'items' => $list));
	}

	public static function save_address() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) return;
		$uid = get_current_user_id();

		$name    = sanitize_text_field(wp_unslash($_REQUEST['name'] ?? ''));
		$phone   = sanitize_text_field(wp_unslash($_REQUEST['phone'] ?? ''));
		$prov    = sanitize_text_field(wp_unslash($_REQUEST['province'] ?? ''));
		$city    = sanitize_text_field(wp_unslash($_REQUEST['city'] ?? ''));
		$addr    = sanitize_textarea_field(wp_unslash($_REQUEST['address'] ?? ''));
		$isDef   = !empty($_REQUEST['is_default']) ? 1 : 0;
		$id      = sanitize_text_field(wp_unslash($_REQUEST['id'] ?? ''));

		if ($name === '' || $phone === '' || $addr === '') {
			self::err('姓名、电话、详细地址不能为空', 400);
		}
		if (!preg_match('/^1[3-9]\d{9}$/', $phone)) {
			self::err('手机号格式不正确', 400);
		}

		$list = self::addresses_raw($uid);
		/* 设为默认时先清掉其他默认标记 */
		if ($isDef) {
			foreach ($list as $k => $v) $list[$k]['is_default'] = false;
		}

		$row = array(
			'id'         => $id !== '' ? $id : (string)(time() . wp_rand(1000, 9999)),
			'name'       => $name,
			'phone'      => $phone,
			'province'   => $prov,
			'city'       => $city,
			'address'    => $addr,
			'is_default' => (bool)$isDef,
		);

		$found = false;
		foreach ($list as $k => $v) {
			if ((string)($v['id'] ?? '') === $row['id']) {
				$list[$k] = $row;
				$found = true;
				break;
			}
		}
		if (!$found) array_unshift($list, $row);
		if (count($list) === 1) $list[0]['is_default'] = true;

		/* 默认地址排最前，与主题一致 */
		usort($list, function ($a, $b) {
			return (!empty($b['is_default']) ? 1 : 0) - (!empty($a['is_default']) ? 1 : 0);
		});
		mcp_umeta_set($uid, 'shop_addresses', array_values($list));
		self::ok(array('id' => $row['id'], 'items' => count($list)));
	}

	public static function del_address() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) return;
		$uid = get_current_user_id();
		$id  = sanitize_text_field(wp_unslash($_REQUEST['id'] ?? ''));
		if ($id === '') self::err('参数错误', 400);

		$list = self::addresses_raw($uid);
		$out  = array();
		foreach ($list as $a) {
			if ((string)($a['id'] ?? '') === $id) continue;
			$out[] = $a;
		}
		/* 删掉的是默认地址时，把第一条设为默认 */
		if ($out) {
			$hasDef = false;
			foreach ($out as $a) { if (!empty($a['is_default'])) { $hasDef = true; break; } }
			if (!$hasDef) $out[0]['is_default'] = true;
		}
		mcp_umeta_set($uid, 'shop_addresses', array_values($out));
		self::ok(array('items' => count($out)));
	}

	/** 我的订单：读子比订单表（App 内展示，不跳网页）
	 *  表名：{prefix}zibpay_order（zibpay/class/order-class.php:15），不是 zib_order */
	public static function get_orders() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		$uid = get_current_user_id();
		$rows = array();
		// 表不存在时优雅返回空列表（站点未启用商城）
		if (self::order_table_exists()) {
			$list = self::query_user_orders($uid, 40);
			foreach ((array)$list as $r) {
				if (!is_array($r)) continue;
				/* 循环变量是 $r，闭包里必须捕获 $r['id']：
				   旧代码 use ($oid) 但本函数里从没定义 $oid（只有循环变量 $r），
				   结果传给主题的是 null → comment_status 恒为「可评价」。 */
				$oid = (int)($r['id'] ?? 0);
				$pid = intval($r['post_id'] ?? 0);
				$st  = isset($r['status']) ? (string)$r['status'] : '';
				$rows[] = array(
					'id'          => $oid,
					'order_num'   => (string)($r['order_num'] ?? ($r['id'] ?? '')),
					'post_id'     => $pid,
					'title'       => $pid ? get_the_title($pid) : '',
					'thumb'       => $pid ? self::post_cover_url($pid, 'medium') : '',
					'count'       => intval($r['count'] ?? 1),
					/* 金额列是 pay_price / order_price，表里没有 price 列
					   （order_price 见 zibpay/class/order-class.php:51，pay_price 见 :57） */
					'price'       => (string)self::order_price_value($r),
					'status'      => $st,
					'can_pay'     => ($st === '0' && !empty($r['payment_id'])) ? 1 : 0,
					'payment_id'  => (int)($r['payment_id'] ?? 0),
					/* status 列存 '0'/'1'/'-1'/'-2'，不是 wait_pay/payed/finished
					   （zibpay/class/order-class.php:67 + zibpay/functions/zibpay-func.php:291-305） */
					'status_text' => self::order_status_text($st),
					/* 是否可评价：对齐主题 comment_status（0=可评） */
					'can_comment' => (function () use ($oid) {
						if (!$oid || !function_exists('zib_shop_get_order_comment_status')) return 0;
						return (int)zib_shop_get_order_comment_status($oid) === 0 ? 1 : 0;
					})(),
					'time'        => !empty($r['create_time']) ? date('Y-m-d H:i', strtotime($r['create_time'])) : '',
				);
			}
		}
		self::ok(array('items' => $rows, 'total' => count($rows)));
	}

	/** 订单支付信息：待支付订单的支付方式列表（来自主题 zibpay_get_payment_methods）。 */
	public static function pay_info() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		$oid = absint($_REQUEST['order_id'] ?? 0);
		if (!$oid) self::err('缺少订单', 400);
		$order = self::order_fetch_one($oid);
		if (!$order) self::err('订单不存在', 404);
		$uid = get_current_user_id();
		if ((int)($order['user_id'] ?? 0) !== $uid && !current_user_can('manage_options')) self::err('无权查看该订单', 403);
		$status = (string)($order['status'] ?? '');
		$pid    = (int)($order['payment_id'] ?? 0);
		$pay    = ($pid && class_exists('zibpay')) ? zibpay::get_payment($pid) : null;
		$order_type = (int)($order['order_type'] ?? 0);
		$methods = array();
		if ($status === '0' && $pay && function_exists('zibpay_get_payment_methods')) {
			$args = function_exists('zibpay_get_payment_method_args') ? zibpay_get_payment_method_args() : array();
			foreach ((array)zibpay_get_payment_methods($order_type) as $k => $m) {
				if ($k === 'points') continue; // 积分在提交订单时已处理
				$name = is_array($m) && !empty($m['name']) ? $m['name'] : (isset($args[$k]['name']) ? $args[$k]['name'] : (string)$k);
				$methods[] = array('key' => (string)$k, 'name' => (string)$name);
			}
		}
		self::ok(array(
			'order_id'   => $oid,
			'order_num'  => (string)($order['order_num'] ?? $oid),
			'payment_id' => $pid,
			'price'      => (string)self::order_price_value($order),
			'status'     => $status,
			'can_pay'    => ($status === '0' && $pid) ? 1 : 0,
			'method'     => $pay ? (string)($pay['method'] ?? '') : '',
			'over_time'  => ($pay && function_exists('zibpay_get_payment_pay_over_time')) ? (string)zibpay_get_payment_pay_over_time($pay) : '',
			'methods'    => $methods,
		));
	}

	/** 发起支付（封装主题 zibpay_initiate_pay）：返回 已支付 / 二维码 / 跳转链接 / 错误。 */
	public static function pay_initiate() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) return;
		$oid    = absint($_REQUEST['order_id'] ?? 0);
		$method = sanitize_key($_REQUEST['method'] ?? '');
		$order  = self::order_fetch_one($oid);
		if (!$order) self::err('订单不存在', 404);
		$uid = get_current_user_id();
		if ((int)($order['user_id'] ?? 0) !== $uid && !current_user_can('manage_options')) self::err('无权操作该订单', 403);
		if ((string)($order['status'] ?? '') !== '0') self::err('订单已支付或已关闭', 400);
		$pid = (int)($order['payment_id'] ?? 0);
		if (!$pid || !class_exists('zibpay') || !function_exists('zibpay_initiate_pay')) self::err('当前站点无法发起支付', 400);
		$payment = zibpay::get_payment($pid);
		if (!$payment) self::err('支付数据不存在', 404);
		if ((string)($payment['status'] ?? '0') === '1') self::err('订单已支付', 400);
		$order_type = (int)($order['order_type'] ?? 0);
		$methods = function_exists('zibpay_get_payment_methods') ? (array)zibpay_get_payment_methods($order_type) : array();
		$old = (string)($payment['method'] ?? '');
		if ($method !== '' && $method !== $old && isset($methods[$method])) {
			$newnum = zibpay::generate_payment_order_num();
			$upd = array('id' => $pid, 'order_num' => $newnum, 'method' => $method);
			if (zibpay::update_payment($upd) === false) self::err('支付方式更新失败，请重试', 500);
			if (method_exists('zibpay', 'update_other_payment')) zibpay::update_other_payment($pid, $old, $method);
			$payment['method'] = $method;
			$payment['order_num'] = $newnum;
		} elseif ($method === '') {
			$method = $old;
		}
		$order_name = get_bloginfo('name');
		if (function_exists('zibpay_get_pay_order_name') && function_exists('zibpay_get_pay_type_name')) {
			$order_name = zibpay_get_pay_order_name(zibpay_get_pay_type_name($order_type));
		}
		$data = array(
			'payment_id'     => $pid,
			'user_id'        => $uid,
			'payment_method' => $method,
			'order_num'      => (string)($payment['order_num'] ?? ''),
			'order_price'    => $payment['price'],
			'order_name'     => $order_name,
			'return_url'     => home_url('/'),
		);
		$res = zibpay_initiate_pay($data);
		if (!is_array($res)) self::err('支付发起失败', 500);
		$failed = !empty($res['error']);
		$qrcode = '';
		if (!empty($res['url_qrcode'])) $qrcode = (string)$res['url_qrcode'];
		elseif (!empty($res['qrcode'])) $qrcode = (string)$res['qrcode'];
		/* 原始收款链接：二维码图片只能扫，App 要用原始链接拉起支付宝/微信。
		   url / mweb_url / qr_code（支付宝当面付）/ code_url（微信 Native）/ payurl。 */
		$app_url = '';
		foreach (array('url', 'mweb_url', 'qr_code', 'code_url', 'payurl') as $k) {
			if (!empty($res[$k]) && is_string($res[$k])) { $app_url = (string)$res[$k]; break; }
		}
		if ($app_url === '' && !empty($res['more_html'])) {
			if (preg_match('/href=["\']([^"\']+)["\']/i', (string)$res['more_html'], $m)) {
				$app_url = html_entity_decode($m[1], ENT_QUOTES, 'UTF-8');
			}
		}
		self::ok(array(
			'paid'      => (!$failed && (!empty($res['reload']) || !empty($res['payok']))) ? 1 : 0,
			'failed'    => $failed ? 1 : 0,
			'msg'       => (string)($res['msg'] ?? ''),
			'qrcode'    => $qrcode,
			'app_url'   => $app_url,
			'url'       => (string)($res['url'] ?? ''),
			/* 易支付等网关在移动端返回自动提交表单：App 用 WebView 加载并自动提交 */
			'form_html' => (string)($res['form_html'] ?? ''),
			'open_url'  => !empty($res['open_url']) ? 1 : 0,
			'over_time' => (string)($res['over_time'] ?? ''),
		));
	}

}
