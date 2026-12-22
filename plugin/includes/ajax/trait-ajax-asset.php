<?php
/**
 * MCP_Ajax_Asset —— Asset 域接口（钱包 / 充值 / 会员 VIP / 收益 / 打赏 / 提现）
 *
 * 从 class-mcp-ajax.php 按业务域迁出的第四批（行为不变，方法体逐字保留）。
 * 由 class MCP_Ajax 通过 `use MCP_Ajax_Asset;` 引入：
 * 这 11 个 handler 只调用共享 helper（ok / err / theme_pz / order_table / order_table_exists），它们留在主类；
 * 本域没有专用私有 helper 需要迁移。
 */
if (!defined('ABSPATH')) exit;

trait MCP_Ajax_Asset {

	/**
	 * 钱包（余额 / 积分）。
	 *
	 * 余额来自子比的支付模块（zibpay），主题本体不含实现，
	 * 所以这里先探测能力，再决定返回什么 —— 没装支付插件就明确告知，
	 * 不假装有数据。
	 */
	public static function get_wallet() {
		if (!is_user_logged_in()) self::ok(array('logged' => 0));
		$uid = get_current_user_id();

		/* 支付模块是否可用：主题选项开关 + 关键函数 */
		$payOn   = (bool)self::theme_pz('pay_balance_s', false);
		$hasFn   = function_exists('zibpay_update_user_balance') || function_exists('zibpay_get_user_balance');
		/* 主题用户中心是否存在 balance 标签（部分版本在支付插件里注册） */
		$hasTab  = has_filter('main_user_tab_content_balance');
		/* 兜底层就绪时也算可用：否则没装支付插件的站点永远只看到
		   「站点未开通余额功能」，明明余额和明细都能用却是灰的。
		   注意以 MCP_ZIBPAY_LITE 常量为准：class_exists 在兼容层被提前绑定时
		   会给出假阳性（见 class-zibpay-lite.php 顶部说明） */
		$hasLite = defined('MCP_ZIBPAY_LITE') || (class_exists('zibpay') && method_exists('zibpay', 'get_user_balance'));

		/* 余额与积分字段：zibpay 用 user meta 存 */
		$balance = mcp_umeta_get($uid, 'balance', true);
		$points  = mcp_umeta_get($uid, 'points', true);
		$balance = ($balance === '' ? 0 : (float)$balance);
		$points  = ($points === '' ? 0 : (int)$points);

		/* 余额变动记录：主题存 balance_record，兜底层存 balance_detail，两个都读 */
		$records = mcp_umeta_get($uid, 'balance_record', true);
		if (!is_array($records) || !$records) {
			$records = mcp_umeta_get($uid, 'balance_detail', true);
		}
		$recs = array();
		if (is_array($records)) {
			$i = 0;
			foreach ($records as $r) {
				if (!is_array($r)) continue;
				$recs[] = array(
					'type'  => (string)($r['type'] ?? ''),
					'desc'  => (string)($r['desc'] ?? ''),
					'value' => (float)($r['value'] ?? 0),
					'time'  => (string)($r['time'] ?? ($r['date'] ?? '')),
				);
				if (++$i >= 30) break;
			}
		}

		/* 积分变动记录（主题 user meta points_record） */
		$precs = array();
		$points_records = mcp_umeta_get($uid, 'points_record', true);
		if (is_array($points_records)) {
			$i = 0;
			foreach ($points_records as $r) {
				if (!is_array($r)) continue;
				$precs[] = array(
					'type'  => (string)($r['type'] ?? ''),
					'desc'  => (string)($r['desc'] ?? ''),
					'value' => (float)($r['value'] ?? 0),
					'time'  => (string)($r['time'] ?? ($r['date'] ?? '')),
				);
				if (++$i >= 30) break;
			}
		}

		/* 只有真的存在余额字段/记录才认为钱包可用，避免给用户看一个空壳 */
		$enabled = ($payOn || $hasFn || $hasTab || $hasLite || $balance != 0 || $points != 0 || $recs) ? 1 : 0;

		/* 充值方式：有卡密就支持卡密充值；兜底层还支持「线下转账申请」 */
		$charge = array();
		if (function_exists('mcp_charge_options')) {
			$charge = mcp_charge_options();
		}

		self::ok(array(
			'logged'  => 1,
			'enabled' => $enabled,
			'payOn'   => $payOn ? 1 : 0,
			'balance' => $balance,
			'points'  => $points,
			'records' => $recs,
			'point_records' => $precs,
			'todayFreePoints' => (int)(function_exists('zibpay_get_user_today_free_points') ? zibpay_get_user_today_free_points($uid) : 0),
			'freePointsMax' => (int)(function_exists('_pz') ? _pz('points_free_opt', 0, 'day_max') : 0),
			'pointsTasks' => (function () {
				$out = array();
				if (!function_exists('zib_get_user_integral_add_options')) return $out;
				$opt = function_exists('_pz') ? _pz('points_free_opt') : array();
				foreach ((array)zib_get_user_integral_add_options() as $k => $v) {
					if ($k === 'sign_up' || empty($opt[$k])) continue;
					$out[] = array(
						'key' => (string)$k,
						'title' => (string)($v[0] ?? $k),
						'desc' => (string)($v[2] ?? ''),
						'points' => (int)$opt[$k],
					);
				}
				return $out;
			})(),
			'chargeUrl' => (string)self::theme_pz('balance_charge_link', ''),
			'charge'    => $charge,
			'hasLite'   => $hasLite ? 1 : 0,
		));
	}

	/**
	 * 充值页面数据：收款方式、卡密入口、申请记录
	 */
	public static function charge_info() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		$uid = get_current_user_id();
		global $wpdb;
		$rows = array();
		if (function_exists('zibpay')) {
			zibpay::maybe_create_tables();
			$tbl = $wpdb->prefix . 'mcp_charge_apply';
			$r = $wpdb->get_results($wpdb->prepare(
				"SELECT id,amount,status,create_time,note FROM {$tbl} WHERE user_id = %d ORDER BY id DESC LIMIT 20", $uid
			), ARRAY_A);
			$rows = is_array($r) ? $r : array();
		}
		self::ok(array(
			'options' => function_exists('mcp_charge_options') ? mcp_charge_options() : array(),
			'payee'   => (string)get_option('mcp_charge_payee', ''),
			'balance' => function_exists('zibpay_get_user_balance') ? zibpay_get_user_balance($uid) : 0,
			'points'  => function_exists('zibpay_get_user_points') ? zibpay_get_user_points($uid) : 0,
			'applies' => $rows,
		));
	}

	/**
	 * 卡密充值
	 */
	public static function charge_card() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) self::err('页面已过期，请刷新后重试', 403);
		if (!MCP_Security::rate_limit('charge_card', 10, 300)) self::err('操作太频繁，请稍后再试', 429);

		if (!function_exists('mcp_redeem_card')) self::err('站点未启用卡密充值', 500);
		$code = isset($_REQUEST['code']) ? (string)$_REQUEST['code'] : '';
		$res = mcp_redeem_card($code);
		if (is_wp_error($res)) self::err($res->get_error_message(), 400);

		$uid = get_current_user_id();
		self::ok(array(
			'type'    => $res['type'],
			'amount'  => $res['amount'],
			'balance' => function_exists('zibpay_get_user_balance') ? zibpay_get_user_balance($uid) : 0,
			'points'  => function_exists('zibpay_get_user_points') ? zibpay_get_user_points($uid) : 0,
		));
	}

	/**
	 * 线下转账充值申请
	 */
	public static function charge_offline() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) self::err('页面已过期，请刷新后重试', 403);
		if (!MCP_Security::rate_limit('charge_offline', 5, 600)) self::err('提交太频繁，请稍后再试', 429);

		if (!function_exists('mcp_offline_charge_apply')) self::err('站点未启用该功能', 500);
		$amount = isset($_REQUEST['amount']) ? (float)$_REQUEST['amount'] : 0;
		$note   = isset($_REQUEST['note']) ? (string)$_REQUEST['note'] : '';
		$res = mcp_offline_charge_apply($amount, $note);
		if (is_wp_error($res)) self::err($res->get_error_message(), 400);
		self::ok(array('id' => $res['id'], 'msg' => '已提交，等待商家确认'));
	}

	/** 我的会员中心（状态、到期时间、等级权益与套餐，全部读取主题开关/函数） */
	public static function get_vip() {
		$enabled = function_exists('_pz') && (_pz('pay_user_vip_1_s', true) || _pz('pay_user_vip_2_s', true));
		if (!$enabled) self::ok(array('enabled' => 0, 'logged' => is_user_logged_in() ? 1 : 0));
		$uid = is_user_logged_in() ? get_current_user_id() : 0;
		$level = $uid && function_exists('zib_get_user_vip_level') ? (int)zib_get_user_vip_level($uid) : 0;
		$clean_vip_text = function ($s) {
			$s = html_entity_decode((string)$s, ENT_QUOTES, 'UTF-8');
			return trim(wp_strip_all_tags($s));
		};
		$levels = array();
		for ($i = 1; $i <= 2; $i++) {
			if (!_pz('pay_user_vip_' . $i . '_s', true)) continue;
			$products = (array)_pz('vip_opt', array(), 'vip_' . $i . '_product');
			$norm = array();
			foreach ($products as $k => $p) {
				if (!is_array($p) || empty($p['price'])) continue;
				$unit = (isset($p['unit']) && $p['unit'] === 'day') ? 'day' : 'month';
				$time = (int)($p['time'] ?? 0);
				$norm[] = array(
					'key' => (string)$k,
					'price' => round((float)$p['price'], 2),
					'showPrice' => round((float)($p['show_price'] ?? 0), 2),
					'tag' => $clean_vip_text($p['tag'] ?? ''),
					'timeTag' => $time ? ($time . ($unit === 'day' ? '天' : '个月')) : '永久',
				);
			}
			$equity = (string)_pz('vip_opt', '', 'pay_user_vip_' . $i . '_equity');
			$levels[] = array(
				'level' => $i,
				'name' => $clean_vip_text(_pz('pay_user_vip_' . $i . '_name', 'VIP' . $i)),
				'current' => ($level === $i) ? 1 : 0,
				'equity' => $clean_vip_text(str_replace(array('</li>','<br>','<br/>'), "\n", $equity)),
				'products' => $norm,
			);
		}
		$can = ($uid && function_exists('zibpay_is_pay_vip_type')) ? zibpay_is_pay_vip_type($uid) : array('pay' => false, 'renew' => false, 'upgrade' => false);
		$norm_vip = function ($items) {
			$out = array();
			foreach ((array)$items as $k => $p) {
				if (!is_array($p) || empty($p['price'])) continue;
				$out[] = array(
					'key' => (string)$k,
					'price' => round((float)$p['price'], 2),
					'showPrice' => round((float)($p['show_price'] ?? 0), 2),
					'tag' => trim(wp_strip_all_tags(html_entity_decode((string)($p['tag'] ?? ''), ENT_QUOTES, 'UTF-8'))),
					'timeTag' => trim(wp_strip_all_tags(html_entity_decode((string)($p['time_tag'] ?? ''), ENT_QUOTES, 'UTF-8'))),
				);
			}
			return $out;
		};
		$renew_products = ($uid && !empty($can['renew']) && function_exists('zibpay_get_vip_renew_product')) ? $norm_vip(zibpay_get_vip_renew_product($level)) : array();
		$upgrade_products = ($uid && !empty($can['upgrade']) && function_exists('zibpay_get_vip_upgrade_product')) ? $norm_vip(zibpay_get_vip_upgrade_product($uid, $can['upgrade'])) : array();
		$exp = ($uid && function_exists('zib_get_user_vip_exp_date_text')) ? zib_get_user_vip_exp_date_text($uid) : '';
		$permanent = $uid ? (strtolower((string)get_user_meta($uid, 'vip_exp_date', true)) === 'permanent') : false;
		$methods = array();
		if (function_exists('zibpay_get_payment_methods')) {
			foreach ((array)zibpay_get_payment_methods(4) as $mk => $mv) {
				$methods[] = array('key' => (string)$mk, 'name' => (string)($mv['name'] ?? $mk));
			}
		}
		self::ok(array(
			'enabled' => 1,
			'logged' => $uid ? 1 : 0,
			'submitNonce' => wp_create_nonce('submit_order'),
			'methods' => $methods,
			'level' => $level,
			'levelName' => $level ? (string)_pz('pay_user_vip_' . $level . '_name', '') : '',
			'expDate' => (string)$exp,
			'permanent' => $permanent ? 1 : 0,
			'canPay' => !empty($can['pay']) ? 1 : 0,
			'canRenew' => !empty($can['renew']) ? 1 : 0,
			'canUpgrade' => !empty($can['upgrade']) ? 1 : 0,
			'upgradeType' => is_string($can['upgrade'] ?? '') ? (string)$can['upgrade'] : '',
			'pointsExchange' => (function_exists('_pz') && _pz('points_s', true) && _pz('pay_vip_points_exchange_s', true)) ? 1 : 0,
			'userPoints' => (int)(function_exists('zibpay_get_user_points') ? zibpay_get_user_points($uid) : 0),
			'pointsNonce' => wp_create_nonce('points_initiate_pay'),
			'pointsProducts' => (function () {
				$out = array();
				$opt = function_exists('_pz') ? _pz('pay_vip_points_exchange_product') : array();
				if (is_array($opt)) {
					foreach ($opt as $k => $o) {
						if (empty($o['points']) || empty($o['level']) || empty($o['time'])) continue;
						if (!_pz('pay_user_vip_' . (int)$o['level'] . '_s', true)) continue;
						$out[] = array(
							'id' => (string)$k,
							'level' => (int)$o['level'],
							'name' => (string)_pz('pay_user_vip_' . (int)$o['level'] . '_name', 'VIP' . (int)$o['level']),
							'points' => (int)$o['points'],
							'time' => (string)$o['time'],
							'unit' => (string)($o['unit'] ?? 'month'),
						);
					}
				}
				return $out;
			})(),
			'levels' => $levels,
			'renewProducts' => $renew_products,
			'upgradeProducts' => $upgrade_products,
		));
	}

	/** 创作分成 / 推广中心（只读汇总，复用主题 income/rebate 函数） */
	public static function get_earnings() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		$uid = get_current_user_id();
		$incomeOn = function_exists('_pz') && (bool)_pz('pay_income_s', false);
		$rebateOn = function_exists('_pz') && (bool)_pz('pay_rebate_s', false);
		$income = array('enabled' => 0, 'todaySum' => 0.0, 'todayCount' => 0, 'allSum' => 0.0, 'allCount' => 0, 'posts' => 0, 'ratio' => 0.0);
		if ($incomeOn) {
			$today = function_exists('zibpay_get_user_today_income_data') ? zibpay_get_user_today_income_data($uid) : array();
			$all = function_exists('zibpay_get_user_income_data') ? zibpay_get_user_income_data($uid) : array();
			$ratio = function_exists('zibpay_get_user_income_ratio') ? zibpay_get_user_income_ratio($uid) : 0;
			$income = array(
				'enabled' => 1,
				'todaySum' => round((float)($today['sum'] ?? 0), 2),
				'todayCount' => (int)($today['count'] ?? 0),
				'allSum' => round((float)($all['sum'] ?? 0), 2),
				'allCount' => (int)($all['count'] ?? 0),
				'posts' => function_exists('zibpay_get_user_income_post_count') ? (int)zibpay_get_user_income_post_count($uid) : 0,
				'ratio' => round((float)$ratio, 1),
			);
		}
		$rebate = array('enabled' => 0, 'allSum' => 0.0, 'allCount' => 0, 'effectiveSum' => 0.0, 'effectiveCount' => 0, 'ratio' => 0.0, 'withdrawPending' => 0);
		if ($rebateOn) {
			$all = function_exists('zibpay_get_user_rebate_data') ? zibpay_get_user_rebate_data($uid, 'all') : array();
			$eff = function_exists('zibpay_get_user_rebate_data') ? zibpay_get_user_rebate_data($uid, 'effective') : array();
			$rule = function_exists('zibpay_get_user_rebate_rule') ? zibpay_get_user_rebate_rule($uid) : array();
			$pending = 0;
			if (function_exists('zibpay_get_user_withdraw_ing') && class_exists('ZibMsg')) {
				try { $ing = zibpay_get_user_withdraw_ing($uid); $pending = !empty($ing) ? 1 : 0; } catch (\Throwable $e) { $pending = 0; }
			}
			$rebate = array(
				'enabled' => 1,
				'allSum' => round((float)($all['sum'] ?? 0), 2),
				'allCount' => (int)($all['count'] ?? 0),
				'effectiveSum' => round((float)($eff['sum'] ?? 0), 2),
				'effectiveCount' => (int)($eff['count'] ?? 0),
				'ratio' => round((float)($rule['ratio'] ?? 0), 1),
				'withdrawPending' => $pending,
			);
		}
		/* 分成/佣金明细（最近 20 条，复用主题订单表字段） */
		$incomeOrders = array();
		$rebateOrders = array();
		if (($incomeOn || $rebateOn) && isset($GLOBALS['wpdb']) && self::order_table_exists()) {
			global $wpdb;
			$table = self::order_table();
			$status_map = array(0 => '未提现', 1 => '已提现', 3 => '提现待处理');
			if ($incomeOn) {
				$rows = $wpdb->get_results($wpdb->prepare(
					"SELECT id, order_num, post_id, order_type, pay_time, income_price, income_status FROM {$table} WHERE post_author = %d AND status = 1 AND income_price > 0 ORDER BY pay_time DESC, id DESC LIMIT 20",
					$uid
				));
				foreach ((array)$rows as $r) {
					$st = (int)$r->income_status;
					$incomeOrders[] = array(
						'id' => (int)$r->id,
						'orderNum' => (string)$r->order_num,
						'title' => (int)$r->post_id ? (string)get_the_title((int)$r->post_id) : '创作分成',
						'type' => function_exists('zibpay_get_pay_type_name') ? (string)zibpay_get_pay_type_name($r->order_type) : '',
						'time' => (string)$r->pay_time,
						'amount' => round((float)$r->income_price, 2),
						'status' => $st,
						'statusText' => $status_map[$st] ?? '未知',
					);
				}
			}
			if ($rebateOn) {
				$rows = $wpdb->get_results($wpdb->prepare(
					"SELECT id, order_num, post_id, order_type, pay_time, rebate_price, rebate_status FROM {$table} WHERE referrer_id = %d AND status = 1 AND rebate_price > 0 ORDER BY pay_time DESC, id DESC LIMIT 20",
					$uid
				));
				foreach ((array)$rows as $r) {
					$st = (int)$r->rebate_status;
					$rebateOrders[] = array(
						'id' => (int)$r->id,
						'orderNum' => (string)$r->order_num,
						'title' => (int)$r->post_id ? (string)get_the_title((int)$r->post_id) : '推广佣金',
						'type' => function_exists('zibpay_get_pay_type_name') ? (string)zibpay_get_pay_type_name($r->order_type) : '',
						'time' => (string)$r->pay_time,
						'amount' => round((float)$r->rebate_price, 2),
						'status' => $st,
						'statusText' => $status_map[$st] ?? '未知',
					);
				}
			}
		}
		$rebateLink = function_exists('zibpay_get_rebate_link') ? (string)zibpay_get_rebate_link($uid) : '';
		self::ok(array('income' => $income, 'rebate' => $rebate, 'incomeOrders' => $incomeOrders, 'rebateOrders' => $rebateOrders, 'rebateLink' => $rebateLink));
	}

	/* ================================================================
	   打赏收款（主题 user meta：rewards_title / rewards_wechat_image_id / rewards_alipay_image_id）
	   ================================================================ */
	public static function get_rewards() {
		if (!is_user_logged_in()) self::ok(array('logged' => 0));
		$uid = get_current_user_id();
		self::ok(array(
			'logged'  => 1,
			'title'   => (string)mcp_umeta_get($uid, 'rewards_title', true),
			'wechat'  => (int)mcp_umeta_get($uid, 'rewards_wechat_image_id', true),
			'alipay'  => (int)mcp_umeta_get($uid, 'rewards_alipay_image_id', true),
			'wechat_url' => ($w = (int)mcp_umeta_get($uid, 'rewards_wechat_image_id', true)) ? (wp_get_attachment_image_url($w, 'medium') ?: '') : '',
			'alipay_url' => ($a = (int)mcp_umeta_get($uid, 'rewards_alipay_image_id', true)) ? (wp_get_attachment_image_url($a, 'medium') ?: '') : '',
		));
	}

	public static function save_rewards() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) return;
		$uid = get_current_user_id();

		$title = sanitize_text_field(wp_unslash($_REQUEST['title'] ?? ''));
		mcp_umeta_set($uid, 'rewards_title', $title);

		foreach (array('wechat' => 'rewards_wechat_image_id', 'alipay' => 'rewards_alipay_image_id') as $k => $meta) {
			if (!isset($_REQUEST[$k])) continue;
			$aid = absint($_REQUEST[$k]);
			if ($aid) {
				/* 只能绑定自己上传的图片 */
				$att = get_post($aid);
				if (!$att || $att->post_type !== 'attachment') continue;
				mcp_umeta_set($uid, $meta, $aid);
			} else {
				mcp_umeta_delete($uid, $meta);
			}
		}
		self::ok(array('ok' => 1));
	}

	/** 提现信息（可用金额、最低提现、手续费、收款设置、处理中状态） */
	public static function get_withdraw() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		$uid = get_current_user_id();
		$rebateOn = function_exists('_pz') && (bool)_pz('pay_rebate_s', false);
		$incomeOn = function_exists('_pz') && (bool)_pz('pay_income_s', false);
		$balanceOn = function_exists('_pz') && (bool)_pz('pay_balance_s', false) && (bool)_pz('pay_balance_withdraw_s', false);
		$enabled = ($rebateOn || $incomeOn || $balanceOn) ? 1 : 0;
		$rebateSum = 0.0; $incomeSum = 0.0; $balanceSum = 0.0;
		if ($rebateOn && function_exists('zibpay_get_user_rebate_data')) {
			$d = zibpay_get_user_rebate_data($uid, 'effective'); $rebateSum = round((float)($d['sum'] ?? 0), 2);
		}
		if ($incomeOn && function_exists('zibpay_get_user_income_data')) {
			$d = zibpay_get_user_income_data($uid, 'effective'); $incomeSum = round((float)($d['sum'] ?? 0), 2);
		}
		if ($balanceOn && function_exists('zibpay_get_user_balance')) {
			$balanceSum = round((float)zibpay_get_user_balance($uid), 2);
		}
		$pendingPrice = 0.0;
		if (function_exists('zibpay_get_user_withdraw_ing') && class_exists('ZibMsg')) {
			try {
				$ing = zibpay_get_user_withdraw_ing($uid);
				if (is_array($ing) && !empty($ing['meta']['withdraw_price'])) {
					$pendingPrice = round((float)$ing['meta']['withdraw_price'], 2);
				}
			} catch (\Throwable $e) { $pendingPrice = 0.0; }
		}
		$collectionOk = 0;
		$rewards = function_exists('zib_get_user_rewards_img_urls') ? (array)zib_get_user_rewards_img_urls($uid) : array();
		$collectionWechat = (string)($rewards['weixin'] ?? '');
		$collectionAlipay = (string)($rewards['alipay'] ?? '');
		$collectionAccount = (string)mcp_umeta_get($uid, 'rewards_alipay_account', true);
		if (function_exists('zibpay_user_has_withdraw_collection')) {
			try { $collectionOk = zibpay_user_has_withdraw_collection($uid) ? 1 : 0; } catch (\Throwable $e) { $collectionOk = 0; }
		}
		$records = array();
		global $wpdb;
		if (isset($wpdb) && !empty($wpdb->prefix)) {
			$table = $wpdb->prefix . 'zib_message';
			$like = str_replace('_', '\\_', $table);
			if ($wpdb->get_var($wpdb->prepare('SHOW TABLES LIKE %s', $like)) === $table) {
				$rows = $wpdb->get_results($wpdb->prepare(
					"SELECT id, title, create_time, status, meta FROM {$table} WHERE send_user = %d AND type = 'withdraw' ORDER BY create_time DESC, id DESC LIMIT 20",
					$uid
				));
				$st_map = array(0 => '处理中', 1 => '已处理', 2 => '已拒绝');
				foreach ((array)$rows as $r) {
					$meta = is_string($r->meta) ? maybe_unserialize($r->meta) : $r->meta;
					$meta = is_array($meta) ? $meta : array();
					$st = (int)$r->status;
					$records[] = array(
						'id' => (int)$r->id,
						'title' => (string)$r->title,
						'time' => (string)$r->create_time,
						'amount' => round((float)($meta['withdraw_price'] ?? 0), 2),
						'fee' => round((float)($meta['service_price'] ?? 0), 2),
						'status' => $st,
						'statusText' => $st_map[$st] ?? '未知',
						'message' => trim(wp_strip_all_tags((string)($meta['admin_message'] ?? ''))),
					);
				}
			}
		}
		$rebateIds = '';
		$incomeIds = '';
		if ($rebateOn && function_exists('zibpay_get_user_rebate_data')) {
			$d = zibpay_get_user_rebate_data($uid, 'effective'); $rebateIds = (string)($d['ids'] ?? '');
		}
		if ($incomeOn && function_exists('zibpay_get_user_income_data')) {
			$d = zibpay_get_user_income_data($uid, 'effective'); $incomeIds = (string)($d['ids'] ?? '');
		}
		self::ok(array(
			'enabled' => $enabled,
			'collectionOk' => $collectionOk,
			'records' => $records,
			'userId' => $uid,
			'applyNonce' => wp_create_nonce('apply_withdraw'),
			'rebateIds' => $rebateIds,
			'incomeIds' => $incomeIds,
			'effectiveSum' => round($rebateSum + $incomeSum + $balanceSum, 2),
			'collectionWechat' => $collectionWechat,
			'collectionAlipay' => $collectionAlipay,
			'collectionAccount' => $collectionAccount,
			'available' => round($rebateSum + $incomeSum + $balanceSum, 2),
			'rebateSum' => $rebateSum,
			'incomeSum' => $incomeSum,
			'balanceSum' => $balanceSum,
			'lowest' => function_exists('_pz') ? (float)_pz('pay_rebate_withdraw_lowest_money', 0) : 0,
			'feePercent' => function_exists('_pz') ? (float)_pz('withdraw_service_charge', 0) : 0,
			'pendingPrice' => $pendingPrice,
			'textDetails' => function_exists('_pz') ? trim(wp_strip_all_tags((string)_pz('pay_rebate_withdraw_text_details', ''))) : '',
		));
	}

	/** 保存提现收款设置（微信/支付宝收款码附件 ID + 支付宝账号） */
	public static function save_withdraw_collection() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) return;
		if (!MCP_Security::rate_limit('withdraw_collection', 20, 600)) self::err('操作过于频繁，请稍后再试', 429);
		$uid = get_current_user_id();
		$wechat = absint($_REQUEST['wechat_id'] ?? 0);
		$alipay = absint($_REQUEST['alipay_id'] ?? 0);
		$account = sanitize_text_field(wp_unslash($_REQUEST['alipay_account'] ?? ''));
		if (!$wechat && !$alipay && $account === '') self::err('请至少设置一种收款方式', 400);
		$valid = function ($id) {
			if (!$id) return false;
			$p = get_post($id);
			return $p && strpos((string)$p->post_mime_type, 'image/') === 0;
		};
		if ($wechat && !$valid($wechat)) self::err('微信收款码文件无效', 400);
		if ($alipay && !$valid($alipay)) self::err('支付宝收款码文件无效', 400);
		if ($wechat) update_user_meta($uid, 'rewards_wechat_image_id', $wechat);
		if ($alipay) update_user_meta($uid, 'rewards_alipay_image_id', $alipay);
		if ($account !== '') update_user_meta($uid, 'rewards_alipay_account', $account);
		wp_cache_delete($uid, 'user_rewards_img_urls');
		if (function_exists('zib_get_user_rewards_img_urls')) zib_get_user_rewards_img_urls($uid);
		$ok = function_exists('zibpay_user_has_withdraw_collection') ? (zibpay_user_has_withdraw_collection($uid) ? 1 : 0) : 1;
		self::ok(array('collectionOk' => $ok, 'msg' => '收款设置已保存'));
	}

	/** 别人查看某用户的打赏收款码（对齐主题 user_rewards_modal） */
	public static function user_rewards() {
		$uid = absint($_REQUEST['id'] ?? 0);
		if (!$uid) self::err('缺少用户', 400);
		$title = (string)mcp_umeta_get($uid, 'rewards_title', true);
		$w = (int)mcp_umeta_get($uid, 'rewards_wechat_image_id', true);
		$a = (int)mcp_umeta_get($uid, 'rewards_alipay_image_id', true);
		self::ok(array(
			'title'  => $title !== '' ? $title : '文章很赞！支持一下吧',
			'wechat' => $w ? (wp_get_attachment_image_url($w, 'large') ?: '') : '',
			'alipay' => $a ? (wp_get_attachment_image_url($a, 'large') ?: '') : '',
		));
	}

}
