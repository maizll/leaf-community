<?php
/**
 * zibpay 兼容层（轻量版）
 *
 * 【为什么需要】
 * 子比商城的支付链路完全依赖独立插件 zibpay：
 *   zib_shop_ajax_submit_order() → zibpay::add_payment() / zibpay::add_order()
 *   zib_shop_get_payment_methods() → zibpay_get_payment_methods()
 * 没装这个插件时，上面这些类/函数都不存在，下单会直接 Fatal error，
 * 用户只看到「提交失败」，商家也收不到订单。
 *
 * 【这个文件做什么】
 * 提供一套最小可用的同名接口，让「下单」这条路先通：
 *   · 订单能正常创建、入库、在后台/App 里查得到
 *   · 支持「余额支付」（余额够就当场扣款、订单直接完成）
 *   · 支持「线下支付」（订单挂待付款，商家收款后手动标记）
 *
 * 【不做什么】
 * 不实现支付宝/微信的在线支付网关 —— 那需要商户号、证书、回调签名，
 * 属于真金白银的支付资质问题，只能由真实 zibpay 承担。
 *
 * 【加载条件】
 * 仅在真实 zibpay 不存在时加载。装了真插件就自动让位，不会冲突。
 *
 * @package mobile-community-panel
 */

if (!defined('ABSPATH')) exit;

/**
 * 真实 zibpay 已存在就不插手
 *
 * 【这里踩过一个必须写下来的坑】
 * 绝对不能用 class_exists('zibpay') 判断。PHP 对「没有父类的简单类声明」做编译期
 * 提前绑定：本文件执行到这一行时，下面那个 class zibpay 已经在类表里了，
 * class_exists('zibpay') 直接为 true —— 整个文件立刻 return，
 * 后面所有 zibpay_* 函数式接口一个都不会定义。
 *
 * 而且 PHP 类名不区分大小写，class_exists('ZibPay') 同样会命中自己，一样不能用。
 *
 * 表现极其隐蔽：类在、方法在，但 zibpay_get_payment_methods() 这些函数不存在，
 * 于是「有没有 zibpay」被判成有、实际调用全部 function_exists 失败，
 * 支付方式清单永远空数组 —— 商城里一个支付方式都选不出来。
 *
 * 正确做法：只探测「真实 zibpay 独有、本文件绝不声明」的符号。
 *   · zibpay/functions.php 一进来就 zib_require('card-pass')，真插件必然有 ZibCardPass
 *   · zibpay_get_payment_methods 真插件是顶层声明，加载完即存在；
 *     本文件的同名函数包在 if 里，走到这一行时还没定义，不会自己命中自己
 */
if (function_exists('zibpay_get_payment_methods') || class_exists('ZibCardPass', false)) {
	return;
}

/** 标记：当前站点用的是兼容层而不是真 zibpay，供其它模块判断能力边界 */
if (!defined('MCP_ZIBPAY_LITE')) {
	define('MCP_ZIBPAY_LITE', true);
}

class zibpay {

	/* 订单状态：0 待付款 / 1 已付款 / 2 已退款 */
	const ST_PENDING = 0;
	const ST_PAID    = 1;
	const ST_REFUND  = 2;

	/** 表名 */
	public static function tbl($name) {
		global $wpdb;
		return $wpdb->prefix . 'zibpay_' . $name;
	}

	/**
	 * 建表。挂 admin_init 而不是每次请求都跑，
	 * 用 option 标记版本，装了就只在版本变化时检查一次。
	 */
	public static function maybe_create_tables() {
		$ver = '1';
		if (get_option('mcp_zibpay_lite_ver') === $ver) return;
		global $wpdb;
		require_once ABSPATH . 'wp-admin/includes/upgrade.php';
		$charset = $wpdb->get_charset_collate();

		$pay = self::tbl('payment');
		dbDelta("CREATE TABLE IF NOT EXISTS {$pay} (
			`id` BIGINT(20) NOT NULL AUTO_INCREMENT,
			`user_id` BIGINT(20) DEFAULT 0,
			`method` VARCHAR(50) DEFAULT '',
			`price` DECIMAL(12,2) DEFAULT 0,
			`status` TINYINT(1) DEFAULT 0,
			`create_time` DATETIME DEFAULT NULL,
			`pay_time` DATETIME DEFAULT NULL,
			`meta` LONGTEXT,
			PRIMARY KEY (`id`),
			KEY `user_id` (`user_id`),
			KEY `status` (`status`)
		) {$charset};");

		$ord = self::tbl('order');
		dbDelta("CREATE TABLE IF NOT EXISTS {$ord} (
			`id` BIGINT(20) NOT NULL AUTO_INCREMENT,
			`order_num` VARCHAR(64) DEFAULT '',
			`payment_id` BIGINT(20) DEFAULT 0,
			`user_id` BIGINT(20) DEFAULT 0,
			`post_id` BIGINT(20) DEFAULT 0,
			`post_author` BIGINT(20) DEFAULT 0,
			`product_id` VARCHAR(255) DEFAULT '',
			`order_type` VARCHAR(50) DEFAULT '',
			`count` INT(11) DEFAULT 1,
			`order_price` DECIMAL(12,2) DEFAULT 0,
			`pay_price` DECIMAL(12,2) DEFAULT 0,
			`pay_type` VARCHAR(50) DEFAULT '',
			`pay_num` VARCHAR(64) DEFAULT '',
			`status` TINYINT(1) DEFAULT 0,
			`referrer_id` BIGINT(20) DEFAULT 0,
			`rebate_price` DECIMAL(12,2) DEFAULT 0,
			`pay_detail` LONGTEXT,
			`meta` LONGTEXT,
			`create_time` DATETIME DEFAULT NULL,
			`pay_time` DATETIME DEFAULT NULL,
			PRIMARY KEY (`id`),
			UNIQUE KEY `order_num` (`order_num`),
			KEY `user_id` (`user_id`),
			KEY `post_id` (`post_id`),
			KEY `status` (`status`)
		) {$charset};");

		update_option('mcp_zibpay_lite_ver', $ver);
	}

	/* ------------------------------------------------------------ 支付单 */

	/**
	 * 创建支付单
	 * 主题调用：zibpay::add_payment(['method'=>..., 'price'=>...])
	 * 返回：['id'=>支付单ID, ...]
	 */
	public static function add_payment($args = array()) {
		self::maybe_create_tables();
		global $wpdb;
		$method = (string)($args['method'] ?? 'balance');
		$price  = round((float)($args['price'] ?? 0), 2);
		$uid    = get_current_user_id();

		$ok = $wpdb->insert(self::tbl('payment'), array(
			'user_id'     => $uid,
			'method'      => $method,
			'price'       => $price,
			'status'      => 0,
			'create_time' => current_time('mysql'),
			'meta'        => maybe_serialize($args),
		));
		if (!$ok) return false;
		$id = (int)$wpdb->insert_id;
		return array('id' => $id, 'method' => $method, 'price' => $price);
	}

	/* ------------------------------------------------------------ 订单 */

	/**
	 * 创建订单
	 * 返回：['id'=>订单ID, 'order_num'=>'...', 'pay_price'=>金额]
	 * 创建失败返回 WP_Error（主题按 is_wp_error 判断）
	 */
	public static function add_order($args = array()) {
		self::maybe_create_tables();
		global $wpdb;

		$uid = (int)($args['user_id'] ?? get_current_user_id());
		if (!$uid) return new WP_Error('no_login', '请先登录');

		$postId = (int)($args['post_id'] ?? 0);
		if (!$postId) return new WP_Error('no_product', '商品不存在');

		$payPrice = round((float)($args['pay_price'] ?? 0), 2);
		$payDetail = $args['pay_detail'] ?? array();
		$method = (string)($payDetail['payment_method'] ?? 'balance');

		/* 订单号：时间 + 随机，保证唯一 */
		$orderNum = date('YmdHis') . str_pad((string)mt_rand(0, 9999), 4, '0', STR_PAD_LEFT);

		$ok = $wpdb->insert(self::tbl('order'), array(
			'order_num'    => $orderNum,
			'payment_id'   => (int)($args['payment_id'] ?? 0),
			'user_id'      => $uid,
			'post_id'      => $postId,
			'post_author'  => (int)($args['post_author'] ?? 0),
			'product_id'   => (string)($args['product_id'] ?? ''),
			'order_type'   => (string)($args['order_type'] ?? ''),
			'count'        => (int)($args['count'] ?? 1),
			'order_price'  => round((float)($args['order_price'] ?? 0), 2),
			'pay_price'    => $payPrice,
			'pay_type'     => $method,
			'status'       => self::ST_PENDING,
			'referrer_id'  => (int)($args['referrer_id'] ?? 0),
			'rebate_price' => round((float)($args['rebate_price'] ?? 0), 2),
			'pay_detail'   => maybe_serialize($payDetail),
			'meta'         => maybe_serialize($args['meta'] ?? array()),
			'create_time'  => current_time('mysql'),
		));
		if (!$ok) return new WP_Error('db_error', '订单写入失败：' . $wpdb->last_error);

		$id = (int)$wpdb->insert_id;

		/* 余额支付：当场扣款并标记已付 */
		if ($method === 'balance' && $payPrice > 0) {
			$bal = self::get_user_balance($uid);
			if ($bal >= $payPrice) {
				self::update_user_balance($uid, $bal - $payPrice, array(
					'type' => '消费', 'desc' => '购买商品 #' . $postId,
				));
				self::mark_paid($id, $payPrice);
				/* 商品销量 +1 */
				$sales = (int)get_post_meta($postId, 'sales_volume', true);
				update_post_meta($postId, 'sales_volume', $sales + 1);
			}
		}

		return array(
			'id'        => $id,
			'order_num' => $orderNum,
			'pay_price' => $payPrice,
		);
	}

	/** 标记订单已付款（余额扣款成功、或商家手动确认线下收款时调用） */
	public static function mark_paid($orderId, $amount = null) {
		global $wpdb;
		$order = self::get_order($orderId);
		if (!$order) return false;
		$wpdb->update(self::tbl('order'), array(
			'status'   => self::ST_PAID,
			'pay_time' => current_time('mysql'),
		), array('id' => (int)$orderId));
		if (!empty($order['payment_id'])) {
			$wpdb->update(self::tbl('payment'), array(
				'status'   => 1,
				'pay_time' => current_time('mysql'),
			), array('id' => (int)$order['payment_id']));
		}
		return true;
	}

	/* ------------------------------------------------------------ 查询 */

	public static function get_order($id) {
		self::maybe_create_tables();
		global $wpdb;
		$row = $wpdb->get_row($wpdb->prepare(
			'SELECT * FROM ' . self::tbl('order') . ' WHERE id = %d', (int)$id
		), ARRAY_A);
		if (!$row) return false;
		$row['meta'] = maybe_unserialize($row['meta']);
		$row['pay_detail'] = maybe_unserialize($row['pay_detail']);
		return $row;
	}

	public static function order_query($args = array()) {
		self::maybe_create_tables();
		global $wpdb;
		$where = '1=1';
		$params = array();
		if (!empty($args['user_id'])) { $where .= ' AND user_id = %d'; $params[] = (int)$args['user_id']; }
		if (!empty($args['post_id'])) { $where .= ' AND post_id = %d'; $params[] = (int)$args['post_id']; }
		if (isset($args['status']) && $args['status'] !== '') { $where .= ' AND status = %d'; $params[] = (int)$args['status']; }
		$limit = max(1, (int)($args['number'] ?? 20));
		$offset = max(0, (int)($args['offset'] ?? 0));
		$sql = 'SELECT * FROM ' . self::tbl('order') . " WHERE {$where} ORDER BY id DESC LIMIT {$limit} OFFSET {$offset}";
		$rows = $params ? $wpdb->get_results($wpdb->prepare($sql, $params), ARRAY_A)
		                : $wpdb->get_results($sql, ARRAY_A);
		return is_array($rows) ? $rows : array();
	}

	/* ------------------------------------------------------------ 元数据 */

	/** 主题用 zibpay::get_meta($order_id, 'order_data') 读订单附加数据 */
	public static function get_meta($id, $key = '', $single = true) {
		$row = self::get_order($id);
		if (!$row) return $single ? '' : array();
		$meta = is_array($row['meta']) ? $row['meta'] : array();
		if ($key === '') return $meta;
		return $meta[$key] ?? ($single ? '' : array());
	}

	public static function update_meta($id, $key, $value) {
		global $wpdb;
		$row = self::get_order($id);
		if (!$row) return false;
		$meta = is_array($row['meta']) ? $row['meta'] : array();
		$meta[$key] = $value;
		return $wpdb->update(self::tbl('order'), array('meta' => maybe_serialize($meta)), array('id' => (int)$id));
	}

	/* ------------------------------------------------------------ 用户资产 */

	public static function get_user_balance($uid = 0) {
		$uid = $uid ?: get_current_user_id();
		return round((float)get_user_meta($uid, 'balance', true), 2);
	}

	public static function update_user_balance($uid, $newVal, $record = array()) {
		$uid = (int)$uid;
		$old = self::get_user_balance($uid);
		$newVal = round((float)$newVal, 2);
		update_user_meta($uid, 'balance', $newVal);
		/* 收支明细 */
		$log = (array)get_user_meta($uid, 'balance_detail', true);
		array_unshift($log, array(
			'type'  => (string)($record['type'] ?? ($newVal > $old ? '充值' : '消费')),
			'desc'  => (string)($record['desc'] ?? ''),
			'value' => round($newVal - $old, 2),
			'time'  => current_time('mysql'),
		));
		update_user_meta($uid, 'balance_detail', array_slice($log, 0, 200));
		return true;
	}

	public static function get_user_points($uid = 0) {
		$uid = $uid ?: get_current_user_id();
		return (int)get_user_meta($uid, 'points', true);
	}

	public static function update_user_points($uid, $newVal, $record = array()) {
		$uid = (int)$uid;
		$old = self::get_user_points($uid);
		$newVal = (int)$newVal;
		update_user_meta($uid, 'points', $newVal);
		$log = (array)get_user_meta($uid, 'points_detail', true);
		array_unshift($log, array(
			'type'  => (string)($record['type'] ?? ($newVal > $old ? '获得' : '消耗')),
			'desc'  => (string)($record['desc'] ?? ''),
			'value' => $newVal - $old,
			'time'  => current_time('mysql'),
		));
		update_user_meta($uid, 'points_detail', array_slice($log, 0, 200));
		return true;
	}
}

/* ---------------------------------------------------------------- 函数式接口 */

/**
 * 商城订单类型常量
 *
 * 【来源】zibll 9.1 主题 inc/functions/shop/inc/public.php:22-25
 *     function zib_shop_get_order_type() { return '10'; }
 * （9.2 的同名文件被商业加密，返回值经 zib_shop_get_payment_methods() 调用链确认仍为 '10'）
 * 支付类型编码：1 付费阅读 / 4 VIP / 8 余额充值 / 9 积分兑换 / 10 商城商品。
 */
if (!function_exists('zib_shop_get_order_type')) {
	function zib_shop_get_order_type() {
		return '10';
	}
}

/**
 * 是否允许余额支付
 *
 * 【来源】zibll 9.1/9.2（两版逐字一致）zibpay/functions/zibpay-func.php:613-626
 *     if (!_pz('pay_balance_s') || !get_current_user_id()) return false;
 *     $prohibit_types = array(8);          // 余额充值本身不能再用余额支付
 *     return apply_filters('zibpay_is_allow_balance_pay', ($user_id && !in_array($pay_type, $prohibit_types)), $pay_type);
 *
 * 主题那份还要求 _pz('pay_balance_s') 为真，而该开关属于 zibpay 自带的后台选项；
 * 本层就是 zibpay 的替代实现，余额能力由本层提供，故不再受该开关约束，
 * 否则会出现「装了替代层却提示站点未开通余额功能」。其余判定与主题逐字一致。
 */
if (!function_exists('zibpay_is_allow_balance_pay')) {
	function zibpay_is_allow_balance_pay($pay_type = 0) {
		$user_id = get_current_user_id();
		if (!$user_id) return false;
		$prohibit_types = array(8);
		return apply_filters('zibpay_is_allow_balance_pay', !in_array((int)$pay_type, $prohibit_types, true), $pay_type);
	}
}

/**
 * 是否允许卡密支付
 *
 * 【来源】zibll 9.1/9.2（两版逐字一致）zibpay/functions/zibpay-func.php:627-632
 *     function zibpay_is_allow_card_pass_pay($pay_type)
 *     {
 *         return apply_filters('zibpay_is_allow_card_pass_pay', false, $pay_type);
 *     }
 *
 * 主题默认全站 false，放行完全由各业务线自己加过滤器决定，
 * 主题内只有三处放行（均为「充值/兑换」上下文）：
 *   zibpay-balance.php:291（余额充值页，外层条件 _pz('pay_balance_pass_charge_s')）
 *   zibpay-vip.php:438（VIP 充值）
 *   zibpay-points.php:259（积分兑换）
 * 本层忠实默认 false；「余额充值（type 8）放行卡密」由下方 add_filter 区域
 * 照主题充值页的上下文补上；商城商品（type 10）保持强制 false，
 * 与主题 shop/inc/pay.php:40 的强制 false 一致。
 */
if (!function_exists('zibpay_is_allow_card_pass_pay')) {
	function zibpay_is_allow_card_pass_pay($pay_type = 0) {
		$default = false;
		return apply_filters('zibpay_is_allow_card_pass_pay', $default, $pay_type);
	}
}

/**
 * 支付方式参数表
 * 【来源】zibll 9.1/9.2（两版一致）zibpay/functions/zibpay-func.php:206-233
 * 只有 wechat / alipay / paypal / stripe / balance / points / card_pass 七个 key；
 * 主题不存在 offline（线下支付）方式，全主题 grep 'offline' 零命中，勿再自行添加。
 */
if (!function_exists('zibpay_get_payment_method_args')) {
	function zibpay_get_payment_method_args() {
		return array(
			'wechat' => array('name' => '微信', 'img' => ''),
			'alipay' => array('name' => '支付宝', 'img' => ''),
			'paypal' => array('name' => 'PayPal', 'img' => ''),
			'stripe' => array('name' => 'Stripe', 'img' => ''),
			'balance' => array('name' => '余额', 'img' => ''),
			'points' => array('name' => '积分', 'img' => ''),
			'card_pass' => array('name' => '卡密', 'img' => ''),
		);
	}
}

/**
 * 可用支付方式
 *
 * 【来源】zibll 9.1/9.2（两版一致）zibpay/functions/zibpay-func.php:159-203
 *   微信 / 支付宝要后台填了 SDK 配置才出现，PayPal / Stripe 要开关为真；
 *   余额、卡密各自走 zibpay_is_allow_* 判定，
 *   最后按 _pz('pay_sdk_order') 排序（func.php:191-198，两版逐字一致）。
 *
 * 本层只提供 balance / card_pass 两种：没有商户资质，微信 / 支付宝 / PayPal / Stripe
 * 一律不给（填了也没用，只会多一个点不动的按钮）。
 * offline（线下支付）已移除：主题根本不存在该支付方式（get_payment_method_args 只有
 * 七个 key，全主题 grep 'offline' 零命中），此前它是本层私货，会造成
 * 「App 端出现一个点了必然被服务端拒绝的按钮」。线下转账充值请走 APP 侧
 * 自有的 mcp_offline_charge_apply() / charge_offline 动作，与本函数无关。
 * 余额金额写进 name 里，前端不用再请求一次钱包接口。
 */
if (!function_exists('zibpay_get_payment_methods')) {
	function zibpay_get_payment_methods($pay_type = 0) {
		$args    = zibpay_get_payment_method_args();
		$methods = array();

		if (zibpay_is_allow_balance_pay($pay_type)) {
			$uid  = get_current_user_id();
			$bal  = $uid ? zibpay::get_user_balance($uid) : 0;
			$item = $args['balance'];
			$item['name'] = '余额支付' . ($bal > 0 ? '（¥' . $bal . '）' : '（余额不足）');
			$item['desc'] = '从账户余额扣款';
			$item['balance'] = $bal;
			$methods['balance'] = $item;
		}

		if (zibpay_is_allow_card_pass_pay($pay_type)) {
			$item = $args['card_pass'];
			/* desc 走主题过滤器：充值页会改写成后台配置的提示
			   （zibll 9.1/9.2 zibpay/functions/zibpay-balance.php:293-297） */
			$item['desc'] = apply_filters('zibpay_card_pass_payment_desc', '使用充值卡密抵扣');
			$methods['card_pass'] = $item;
		}

		/* 排序：照抄主题（zibll 9.1/9.2 zibpay/functions/zibpay-func.php:191-198）
		   本层没有 _pz()，取不到后台配置时用与主题相同的默认顺序 */
		$default_order = array('wechat' => '1', 'alipay' => '1', 'paypal' => '1', 'stripe' => '1', 'balance' => '1', 'card_pass' => '1');
		$pay_sdk_order = function_exists('_pz') ? _pz('pay_sdk_order', $default_order) : $default_order;
		if ($pay_sdk_order && is_array($pay_sdk_order)) {
			foreach ($pay_sdk_order as $k => $v) {
				if (isset($methods[$k])) {
					$new[$k] = $methods[$k];
					unset($methods[$k]);
					$methods = array_merge($new, $methods);
				}
			}
		}

		$methods = apply_filters('zibpay_payment_methods', $methods, $pay_type);
		return apply_filters('mcp_payment_methods', $methods, $pay_type);
	}
}

/**
 * 商城侧支付方式
 * 【来源】zibll 9.1 inc/functions/shop/inc/pay.php:16-20
 * （9.2 同名文件被商业加密；该函数就是 zibpay_get_payment_methods(zib_shop_get_order_type())
 *  的单行包装，9.2 的 zibpay_get_payment_methods(zib_shop_get_order_type()) 调用链已确认一致）
 */
if (!function_exists('zib_shop_get_payment_methods')) {
	function zib_shop_get_payment_methods() {
		return zibpay_get_payment_methods(zib_shop_get_order_type());
	}
}

/*
 * 商城对支付方式的两个强制过滤器
 * 【来源】zibll 9.1 inc/functions/shop/inc/pay.php:22-40
 *   余额 → 商城恒定允许（true）
 *   卡密 → 商城恒定禁止（false）
 * 本层照抄，保证「主题 + 替代层」与「主题 + 真 zibpay」行为一致，
 * 也避免 APP 端在商城页面上给出一个必然被服务端拒绝的卡密选项。
 */
if (function_exists('add_filter')) {
	add_filter('zibpay_is_allow_balance_pay', function ($is, $pay_type = 0) {
		if ((string)$pay_type === (string)zib_shop_get_order_type()) return true;
		return $is;
	}, 10, 2);

	add_filter('zibpay_is_allow_card_pass_pay', function ($is, $pay_type = 0) {
		if ((string)$pay_type === (string)zib_shop_get_order_type()) return false;
		return $is;
	}, 10, 2);

	/* 余额充值（type 8）沿用主题充值页「放行卡密」的上下文
	   来源：zibll 9.1/9.2 zibpay/functions/zibpay-balance.php:290-292
	   （主题在 _pz('pay_balance_pass_charge_s') 为真时 add_filter('...','__return_true')，
	   本层余额能力由自己提供，充值页即 type 8 上下文，故直接放行） */
	add_filter('zibpay_is_allow_card_pass_pay', function ($is, $pay_type = 0) {
		if ((string)$pay_type === '8') return true;
		return $is;
	}, 10, 2);
}

if (!function_exists('zibpay_is_paid')) {
	/** 当前用户是否已购买该内容（付费文章/资源） */
	function zibpay_is_paid($post_id, $user_id = 0) {
		$user_id = $user_id ?: get_current_user_id();
		if (!$user_id) return false;
		$rows = zibpay::order_query(array('user_id' => $user_id, 'post_id' => $post_id, 'status' => 1, 'number' => 1));
		return !empty($rows);
	}
}

if (!function_exists('zibpay_get_user_balance')) {
	function zibpay_get_user_balance($uid = 0) { return zibpay::get_user_balance($uid); }
}
if (!function_exists('zibpay_update_user_balance')) {
	function zibpay_update_user_balance($uid, $val, $record = array()) { return zibpay::update_user_balance($uid, $val, $record); }
}
if (!function_exists('zibpay_get_user_points')) {
	function zibpay_get_user_points($uid = 0) { return zibpay::get_user_points($uid); }
}
if (!function_exists('zibpay_update_user_points')) {
	function zibpay_update_user_points($uid, $val, $record = array()) { return zibpay::update_user_points($uid, $val, $record); }
}

/* 主题在若干处直接用这两个做金额单位标记 */
if (!function_exists('zibpay_get_pay_mark')) {
	function zibpay_get_pay_mark() { return '¥'; }
}
if (!function_exists('zibpay_get_points_mark')) {
	function zibpay_get_points_mark() { return '积分'; }
}
if (!function_exists('zibpay_get_pay_type_name')) {
	function zibpay_get_pay_type_name($type = '') {
		$map = array('balance' => '余额支付', 'offline' => '线下支付', 'points' => '积分支付');
		return $map[$type] ?? $type;
	}
}

/* 建表：admin 首次进入时执行一次 */
add_action('admin_init', array('zibpay', 'maybe_create_tables'), 5);

/* ================================================================
 * 充值
 *
 * 没有支付网关时，能落地的充值方式只有两种：
 *   1. 卡密兑换 —— 商家卖卡密，用户输入后充值
 *   2. 线下转账 —— 用户提交申请，商家确认后手动加余额
 * 这两种都不需要商户资质，是实际能跑起来的方案。
 * ================================================================ */

/**
 * 可用的充值方式
 */
function mcp_charge_options() {
	$opts = array();
	/* 卡密 */
	if (get_option('mcp_charge_card_on', '1') === '1') {
		$opts[] = array('key' => 'card', 'name' => '卡密充值', 'desc' => '输入卡密立即到账');
	}
	/* 线下转账 */
	$payee = (string)get_option('mcp_charge_payee', '');
	if ($payee !== '') {
		$opts[] = array('key' => 'offline', 'name' => '线下转账', 'desc' => '转账后提交申请，商家确认后到账');
	}
	return apply_filters('mcp_charge_options', $opts);
}

/**
 * 卡密兑换
 * 卡密存在独立的表里，一次一用，使用后标记 user_id + 时间。
 * @return array|WP_Error
 */
function mcp_redeem_card($code, $uid = 0) {
	$uid = $uid ?: get_current_user_id();
	if (!$uid) return new WP_Error('no_login', '请先登录');
	$code = strtoupper(preg_replace('/[^A-Za-z0-9]/', '', (string)$code));
	if (strlen($code) < 8) return new WP_Error('bad_code', '卡密格式不正确');

	global $wpdb;
	zibpay::maybe_create_tables();
	$tbl = $wpdb->prefix . 'mcp_charge_card';

	$row = $wpdb->get_row($wpdb->prepare("SELECT * FROM {$tbl} WHERE code = %s", $code), ARRAY_A);
	if (!$row) return new WP_Error('not_found', '卡密不存在');
	if (!empty($row['user_id'])) return new WP_Error('used', '卡密已被使用');
	if (!empty($row['expire']) && $row['expire'] !== '0000-00-00 00:00:00'
		&& strtotime($row['expire']) < time()) {
		return new WP_Error('expired', '卡密已过期');
	}

	/* 先占位再入账，避免并发重复兑换 */
	$claimed = $wpdb->query($wpdb->prepare(
		"UPDATE {$tbl} SET user_id = %d, used_time = %s WHERE id = %d AND (user_id IS NULL OR user_id = 0)",
		$uid, current_time('mysql'), (int)$row['id']
	));
	if (!$claimed) return new WP_Error('race', '卡密已被使用');

	$amount = round((float)$row['amount'], 2);
	$type   = (string)($row['type'] ?: 'balance');
	if ($type === 'points') {
		zibpay::update_user_points($uid, zibpay::get_user_points($uid) + (int)$amount, array(
			'type' => '充值', 'desc' => '卡密充值',
		));
	} else {
		zibpay::update_user_balance($uid, zibpay::get_user_balance($uid) + $amount, array(
			'type' => '充值', 'desc' => '卡密充值',
		));
	}
	return array('type' => $type, 'amount' => $amount);
}

/**
 * 线下转账申请：记一条待确认记录，商家后台确认后加余额
 *
 * 【边界】这是 APP 侧「线下转账充值申请」自有功能：写入自有表 mcp_charge_apply，
 * 由 class-mcp-ajax.php 的 charge_offline 动作调用。它不是主题支付方式，
 * 不参与 zibpay_get_payment_methods() / zibpay_get_payment_method_args()
 * —— 主题不存在 offline 支付方式，勿再把它塞回支付方式数组。
 */
function mcp_offline_charge_apply($amount, $note, $uid = 0) {
	$uid = $uid ?: get_current_user_id();
	if (!$uid) return new WP_Error('no_login', '请先登录');
	$amount = round((float)$amount, 2);
	if ($amount <= 0) return new WP_Error('bad_amount', '金额必须大于 0');
	if ($amount > 100000) return new WP_Error('too_large', '单笔金额过大，请联系商家');

	global $wpdb;
	zibpay::maybe_create_tables();
	$tbl = $wpdb->prefix . 'mcp_charge_apply';
	$ok = $wpdb->insert($tbl, array(
		'user_id'     => $uid,
		'amount'      => $amount,
		'note'        => sanitize_textarea_field((string)$note),
		'status'      => 0,
		'create_time' => current_time('mysql'),
	));
	if (!$ok) return new WP_Error('db_error', '提交失败，请稍后重试');
	return array('id' => (int)$wpdb->insert_id);
}

/* 建卡密表与充值申请表 */
add_action('admin_init', function () {
	$ver = '2';
	if (get_option('mcp_charge_tbl_ver') === $ver) return;
	global $wpdb;
	require_once ABSPATH . 'wp-admin/includes/upgrade.php';
	$cs = $wpdb->get_charset_collate();

	$card = $wpdb->prefix . 'mcp_charge_card';
	dbDelta("CREATE TABLE IF NOT EXISTS {$card} (
		`id` BIGINT(20) NOT NULL AUTO_INCREMENT,
		`code` VARCHAR(64) NOT NULL,
		`amount` DECIMAL(12,2) DEFAULT 0,
		`type` VARCHAR(20) DEFAULT 'balance',
		`user_id` BIGINT(20) DEFAULT 0,
		`used_time` DATETIME DEFAULT NULL,
		`expire` DATETIME DEFAULT NULL,
		`create_time` DATETIME DEFAULT NULL,
		PRIMARY KEY (`id`),
		UNIQUE KEY `code` (`code`),
		KEY `user_id` (`user_id`)
	) {$cs};");

	$apply = $wpdb->prefix . 'mcp_charge_apply';
	dbDelta("CREATE TABLE IF NOT EXISTS {$apply} (
		`id` BIGINT(20) NOT NULL AUTO_INCREMENT,
		`user_id` BIGINT(20) DEFAULT 0,
		`amount` DECIMAL(12,2) DEFAULT 0,
		`note` TEXT,
		`status` TINYINT(1) DEFAULT 0,
		`create_time` DATETIME DEFAULT NULL,
		`done_time` DATETIME DEFAULT NULL,
		PRIMARY KEY (`id`),
		KEY `user_id` (`user_id`),
		KEY `status` (`status`)
	) {$cs};");

	update_option('mcp_charge_tbl_ver', $ver);
}, 6);

/* ================================================================
 * 后台：卡密管理
 * 商家自己发卡 → 用户输入卡密充值，整条链路不需要任何支付网关
 * ================================================================ */

add_action('admin_menu', function () {
	$parent = class_exists('MCP_Options') && MCP_Options::$csf_ready ? 'mcp_options' : 'mcp-panel';
	add_submenu_page($parent, '充值卡密', '充值卡密', 'manage_options', 'mcp-charge-card', 'mcp_charge_card_page');
}, 21);

function mcp_charge_card_page() {
	if (!current_user_can('manage_options')) return;
	global $wpdb;
	zibpay::maybe_create_tables();
	$tbl = $wpdb->prefix . 'mcp_charge_card';

	/* 生成 */
	if (!empty($_POST['mcp_gen']) && check_admin_referer('mcp_gen_card')) {
		$n      = max(1, min(200, (int)($_POST['num'] ?? 10)));
		$amount = round((float)($_POST['amount'] ?? 0), 2);
		$type   = ($_POST['ctype'] ?? 'balance') === 'points' ? 'points' : 'balance';
		$days   = max(0, (int)($_POST['days'] ?? 0));
		$expire = $days > 0 ? date('Y-m-d H:i:s', strtotime("+{$days} days")) : null;
		$made = 0;
		for ($i = 0; $i < $n; $i++) {
			$code = strtoupper(bin2hex(random_bytes(8)));
			$ok = $wpdb->insert($tbl, array(
				'code' => $code, 'amount' => $amount, 'type' => $type,
				'expire' => $expire, 'create_time' => current_time('mysql'),
			));
			if ($ok) $made++;
		}
		echo '<div class="notice notice-success"><p>已生成 ' . (int)$made . ' 张卡密</p></div>';
	}

	/* 删除未使用的 */
	if (!empty($_GET['del']) && check_admin_referer('mcp_del_card')) {
		$wpdb->delete($tbl, array('id' => (int)$_GET['del'], 'user_id' => 0));
		echo '<div class="notice notice-success"><p>已删除</p></div>';
	}

	$rows = $wpdb->get_results("SELECT * FROM {$tbl} ORDER BY id DESC LIMIT 100", ARRAY_A);
	?>
	<div class="wrap">
		<h1>充值卡密</h1>
		<p class="description">生成卡密后发给用户，用户在 App「我的 → 钱包 → 充值」输入即可到账。不需要任何支付网关。</p>

		<form method="post" style="margin:18px 0;padding:16px;background:#fff;border:1px solid #ccd0d4;border-radius:6px;max-width:680px">
			<?php wp_nonce_field('mcp_gen_card'); ?>
			<input type="hidden" name="mcp_gen" value="1">
			<table class="form-table" role="presentation">
				<tr><th scope="row"><label for="num">生成数量</label></th>
					<td><input name="num" id="num" type="number" value="10" min="1" max="200" class="small-text"> 张</td></tr>
				<tr><th scope="row"><label for="amount">面值</label></th>
					<td><input name="amount" id="amount" type="number" step="0.01" value="10" class="regular-text">
						<select name="ctype">
							<option value="balance">余额（元）</option>
							<option value="points">积分</option>
						</select></td></tr>
				<tr><th scope="row"><label for="days">有效期</label></th>
					<td><input name="days" id="days" type="number" value="0" min="0" class="small-text"> 天（0 = 永不过期）</td></tr>
			</table>
			<?php submit_button('生成卡密', 'primary', 'submit', false); ?>
		</form>

		<table class="widefat striped" style="max-width:900px">
			<thead><tr>
				<th>卡密</th><th>面值</th><th>类型</th><th>状态</th><th>有效期</th><th>操作</th>
			</tr></thead>
			<tbody>
			<?php if (!$rows): ?>
				<tr><td colspan="6">还没有卡密</td></tr>
			<?php else: foreach ($rows as $r): ?>
				<tr>
					<td><code><?php echo esc_html($r['code']); ?></code></td>
					<td><?php echo $r['type'] === 'points' ? (int)$r['amount'] . ' 积分' : '¥' . esc_html($r['amount']); ?></td>
					<td><?php echo $r['type'] === 'points' ? '积分' : '余额'; ?></td>
					<td><?php
						if (!empty($r['user_id'])) {
							$u = get_userdata((int)$r['user_id']);
							echo '已使用' . ($u ? '（' . esc_html($u->display_name) . '）' : '');
						} else {
							echo '<span style="color:#00a32a">未使用</span>';
						}
					?></td>
					<td><?php echo $r['expire'] ? esc_html($r['expire']) : '永久'; ?></td>
					<td><?php if (empty($r['user_id'])): ?>
						<a href="<?php echo esc_url(wp_nonce_url(admin_url('admin.php?page=mcp-charge-card&del=' . (int)$r['id']), 'mcp_del_card')); ?>"
						   onclick="return confirm('确定删除？')">删除</a>
					<?php else: ?>—<?php endif; ?></td>
				</tr>
			<?php endforeach; endif; ?>
			</tbody>
		</table>
	</div>
	<?php
}
