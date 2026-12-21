<?php
/**
 * 移动端社区面板 - AJAX 接口层
 * 固定返回 JSON：{"code":200,"msg":"success","data":[],"has_more":true,"total":0}
 * 权限、付费、VIP 判断全部调用子比原生函数，在接口层过滤标记。
 *
 * 接口清单：
 *  - mobile_community_get_list  (登录/游客) 资源列表：page, per_page, type, tax, min_price, max_price, in_stock
 *  - mobile_community_get_circles (登录/游客) 圈子板块配置 + 公告 + 首页标签
 *  - mobile_community_get_me    (登录/游客) 个人中心数据
 *  - mobile_community_get_msg   (登录/游客) 消息分类入口
 *  购物车加购直接调用子比原生 cart_add action（本插件不实现加购逻辑）。
 */
if (!defined('ABSPATH')) exit;

class MCP_Ajax {

	public static function init() {
		// 1/2. 资源列表：登录 + 游客
		add_action('wp_ajax_mobile_community_get_list', array(__CLASS__, 'get_list'));
		add_action('wp_ajax_nopriv_mobile_community_get_list', array(__CLASS__, 'get_list'));
		// 3. 圈子板块配置
		add_action('wp_ajax_mobile_community_get_circles', array(__CLASS__, 'get_circles'));
		add_action('wp_ajax_nopriv_mobile_community_get_circles', array(__CLASS__, 'get_circles'));
		// 辅助接口
		add_action('wp_ajax_mobile_community_get_me', array(__CLASS__, 'get_me'));
		add_action('wp_ajax_nopriv_mobile_community_get_me', array(__CLASS__, 'get_me'));
		add_action('wp_ajax_mobile_community_get_msg', array(__CLASS__, 'get_msg'));
		add_action('wp_ajax_nopriv_mobile_community_get_msg', array(__CLASS__, 'get_msg'));
		// 落叶社区 App 协议：用户资料（游客返回 logged=false，不报错）
		add_action('wp_ajax_mobile_community_get_user', array(__CLASS__, 'get_user'));
		add_action('wp_ajax_nopriv_mobile_community_get_user', array(__CLASS__, 'get_user'));
		// App 内置阅读器：帖子详情（正文/作者/互动数）
		add_action('wp_ajax_mobile_community_get_post', array(__CLASS__, 'get_post'));
		add_action('wp_ajax_nopriv_mobile_community_get_post', array(__CLASS__, 'get_post'));
		// 原生化补全：搜索/分类/评论/发帖/消息分类列表
		add_action('wp_ajax_mobile_community_get_cats', array(__CLASS__, 'get_cats'));
		add_action('wp_ajax_nopriv_mobile_community_get_cats', array(__CLASS__, 'get_cats'));
		add_action('wp_ajax_mobile_community_get_comments', array(__CLASS__, 'get_comments'));
		add_action('wp_ajax_nopriv_mobile_community_get_comments', array(__CLASS__, 'get_comments'));
		add_action('wp_ajax_mobile_community_add_comment', array(__CLASS__, 'add_comment'));
		add_action('wp_ajax_mobile_community_get_publish_meta', array(__CLASS__, 'get_publish_meta'));
		add_action('wp_ajax_mobile_community_get_addresses', array(__CLASS__, 'get_addresses'));
		add_action('wp_ajax_mobile_community_save_address', array(__CLASS__, 'save_address'));
		add_action('wp_ajax_mobile_community_del_address', array(__CLASS__, 'del_address'));
		add_action('wp_ajax_mobile_community_del_comment', array(__CLASS__, 'del_comment'));
		add_action('wp_ajax_nopriv_mobile_community_reg_status', array(__CLASS__, 'reg_status'));
		add_action('wp_ajax_mobile_community_reg_status', array(__CLASS__, 'reg_status'));
		add_action('wp_ajax_nopriv_mobile_community_app_register', array(__CLASS__, 'app_register'));
		add_action('wp_ajax_mobile_community_get_user_profile', array(__CLASS__, 'get_user_profile'));
		add_action('wp_ajax_nopriv_mobile_community_get_user_profile', array(__CLASS__, 'get_user_profile'));
		add_action('wp_ajax_mobile_community_get_drafts', array(__CLASS__, 'get_drafts'));
		add_action('wp_ajax_mobile_community_save_draft', array(__CLASS__, 'save_draft'));
		add_action('wp_ajax_mobile_community_del_draft', array(__CLASS__, 'del_draft'));
		add_action('wp_ajax_mobile_community_get_cart', array(__CLASS__, 'get_cart'));
		add_action('wp_ajax_mobile_community_cart_add', array(__CLASS__, 'cart_add'));
		add_action('wp_ajax_mobile_community_cart_update', array(__CLASS__, 'cart_update'));
		add_action('wp_ajax_mobile_community_cart_del', array(__CLASS__, 'cart_del'));
		add_action('wp_ajax_nopriv_mobile_community_get_discounts', array(__CLASS__, 'get_discounts'));
		add_action('wp_ajax_mobile_community_get_discounts', array(__CLASS__, 'get_discounts'));
		add_action('wp_ajax_mobile_community_shop_favorite', array(__CLASS__, 'shop_favorite'));
		add_action('wp_ajax_mobile_community_shop_coupon_check', array(__CLASS__, 'shop_coupon_check'));
		add_action('wp_ajax_mobile_community_get_vip', array(__CLASS__, 'get_vip'));
		add_action('wp_ajax_mobile_community_post_pay_info', array(__CLASS__, 'post_pay_info'));
		add_action('wp_ajax_mobile_community_latest_pending_order', array(__CLASS__, 'latest_pending_order'));
		add_action('wp_ajax_mobile_community_post_rewards', array(__CLASS__, 'post_rewards'));
		add_action('wp_ajax_nopriv_mobile_community_post_rewards', array(__CLASS__, 'post_rewards'));
		add_action('wp_ajax_nopriv_mobile_community_get_vip', array(__CLASS__, 'get_vip'));
		add_action('wp_ajax_mobile_community_get_earnings', array(__CLASS__, 'get_earnings'));
		add_action('wp_ajax_mobile_community_get_withdraw', array(__CLASS__, 'get_withdraw'));
		add_action('wp_ajax_mobile_community_save_withdraw_collection', array(__CLASS__, 'save_withdraw_collection'));
		add_action('wp_ajax_mobile_community_post_moderate', array(__CLASS__, 'post_moderate'));
		add_action('wp_ajax_mobile_community_shop_contacts', array(__CLASS__, 'shop_contacts'));
		add_action('wp_ajax_mobile_community_get_topics', array(__CLASS__, 'get_topics'));
		add_action('wp_ajax_nopriv_mobile_community_shop_contacts', array(__CLASS__, 'shop_contacts'));
		add_action('wp_ajax_mobile_community_get_shop_favorites', array(__CLASS__, 'get_shop_favorites'));
		add_action('wp_ajax_nopriv_mobile_community_get_shop_favorites', array(__CLASS__, 'get_shop_favorites'));
		add_action('wp_ajax_mobile_community_submit_order_comment', array(__CLASS__, 'submit_order_comment'));
		add_action('wp_ajax_mobile_community_get_order_detail', array(__CLASS__, 'get_order_detail'));
		add_action('wp_ajax_mobile_community_pay_info', array(__CLASS__, 'pay_info'));
		add_action('wp_ajax_mobile_community_pay_initiate', array(__CLASS__, 'pay_initiate'));
		add_action('wp_ajax_mobile_community_get_after_sale', array(__CLASS__, 'get_after_sale'));
		add_action('wp_ajax_mobile_community_apply_after_sale', array(__CLASS__, 'apply_after_sale'));
		add_action('wp_ajax_mobile_community_after_sale_records', array(__CLASS__, 'after_sale_records'));
		add_action('wp_ajax_mobile_community_get_rewards', array(__CLASS__, 'get_rewards'));
		add_action('wp_ajax_mobile_community_save_rewards', array(__CLASS__, 'save_rewards'));
		add_action('wp_ajax_nopriv_mobile_community_user_rewards', array(__CLASS__, 'user_rewards'));
		add_action('wp_ajax_mobile_community_user_rewards', array(__CLASS__, 'user_rewards'));
		add_action('wp_ajax_nopriv_mobile_community_report_reasons', array(__CLASS__, 'report_reasons'));
		add_action('wp_ajax_mobile_community_report_reasons', array(__CLASS__, 'report_reasons'));
		add_action('wp_ajax_mobile_community_submit_report', array(__CLASS__, 'submit_report'));
		add_action('wp_ajax_mobile_community_follow_plate', array(__CLASS__, 'follow_plate'));
		add_action('wp_ajax_mobile_community_get_follow_plates', array(__CLASS__, 'get_follow_plates'));
		add_action('wp_ajax_mobile_community_get_blacklist', array(__CLASS__, 'get_blacklist'));
		add_action('wp_ajax_mobile_community_toggle_blacklist', array(__CLASS__, 'toggle_blacklist'));
		add_action('wp_ajax_mobile_community_score_post', array(__CLASS__, 'score_post'));
		add_action('wp_ajax_mobile_community_submit_vote', array(__CLASS__, 'submit_vote'));
		add_action('wp_ajax_mobile_community_adopt_answer', array(__CLASS__, 'adopt_answer'));
		add_action('wp_ajax_mobile_community_auth_apply', array(__CLASS__, 'auth_apply'));
		add_action('wp_ajax_mobile_community_auth_status', array(__CLASS__, 'auth_status'));
		add_action('wp_ajax_mobile_community_ban_appeal', array(__CLASS__, 'ban_appeal'));
		add_action('wp_ajax_nopriv_mobile_community_ban_appeal', array(__CLASS__, 'ban_appeal'));
		add_action('wp_ajax_mobile_community_ban_status', array(__CLASS__, 'ban_status'));
		add_action('wp_ajax_mobile_community_apply_moderator', array(__CLASS__, 'apply_moderator'));
		add_action('wp_ajax_mobile_community_moderator_status', array(__CLASS__, 'moderator_status'));
		add_action('wp_ajax_mobile_community_audit_post', array(__CLASS__, 'audit_post'));
		add_action('wp_ajax_mobile_community_audit_list', array(__CLASS__, 'audit_list'));
		add_action('wp_ajax_mobile_community_save_plate', array(__CLASS__, 'save_plate'));
		add_action('wp_ajax_mobile_community_plate_admin_data', array(__CLASS__, 'plate_admin_data'));
		add_action('wp_ajax_mobile_community_shop_ready', array(__CLASS__, 'shop_ready'));
		add_action('wp_ajax_nopriv_mobile_community_shop_ready', array(__CLASS__, 'shop_ready'));
		add_action('wp_ajax_mobile_community_shop_nonce', array(__CLASS__, 'shop_nonce'));
		/* 必须同时给游客：子比 zib_shop_ajax_submit_order() 是「先校验 nonce 再判登录」，
		   游客拿不到 nonce 时会先撞上 nonce 校验失败，报「环境异常」而不是「请先登录」——
		   这正是「APP 能浏览、一下单就环境异常」的原因。 */
		add_action('wp_ajax_nopriv_mobile_community_shop_nonce', array(__CLASS__, 'shop_nonce'));
		add_action('wp_ajax_mobile_community_charge_card', array(__CLASS__, 'charge_card'));
		add_action('wp_ajax_mobile_community_charge_offline', array(__CLASS__, 'charge_offline'));
		add_action('wp_ajax_mobile_community_charge_info', array(__CLASS__, 'charge_info'));
		add_action('wp_ajax_mobile_community_order_preview', array(__CLASS__, 'order_preview'));
		add_action('wp_ajax_nopriv_mobile_community_ban_status', array(__CLASS__, 'ban_status'));
		add_action('wp_ajax_nopriv_mobile_community_hot_search', array(__CLASS__, 'hot_search'));
		add_action('wp_ajax_mobile_community_hot_search', array(__CLASS__, 'hot_search'));
		add_action('wp_ajax_nopriv_mobile_community_get_poster', array(__CLASS__, 'get_poster'));
		add_action('wp_ajax_mobile_community_get_poster', array(__CLASS__, 'get_poster'));
		add_action('wp_ajax_mobile_community_get_orders', array(__CLASS__, 'get_orders'));
		add_action('wp_ajax_nopriv_mobile_community_splash_ad', array(__CLASS__, 'splash_ad'));

		/* 后台任何方式保存选项都清缓存（CSF 面板的保存不经过旧设置页） */
		add_action('update_option_mcp_options', array(__CLASS__, 'on_option_saved'), 10, 3);
		add_action('add_option_mcp_options', array(__CLASS__, 'on_option_saved'), 10, 3);
		add_action('wp_ajax_mobile_community_splash_ad', array(__CLASS__, 'splash_ad'));
		add_action('wp_ajax_mobile_community_create_post', array(__CLASS__, 'create_post'));
		// 功能加强：点赞落库 / 图片上传 / 评论回复（get_comments 已含 parent）
		add_action('wp_ajax_mobile_community_like_post', array(__CLASS__, 'like_post'));
		add_action('wp_ajax_mobile_community_favorite_post', array(__CLASS__, 'favorite_post'));
		add_action('wp_ajax_mobile_community_follow_user', array(__CLASS__, 'follow_user'));
		// 子比原生能力补全：隐私 / 头像 / 签到 / 用户关系列表
		add_action('wp_ajax_mobile_community_set_privacy', array(__CLASS__, 'set_privacy'));
		add_action('wp_ajax_mobile_community_set_avatar', array(__CLASS__, 'set_avatar'));
		add_action('wp_ajax_mobile_community_update_profile', array(__CLASS__, 'update_profile'));
		add_action('wp_ajax_mobile_community_checkin', array(__CLASS__, 'user_checkin'));
		// 签到页数据（登录 + 游客）：状态 / 连续 / 奖励表 / 记录 / 积分经验等级
		add_action('wp_ajax_mobile_community_checkin_info', array(__CLASS__, 'checkin_info'));
		add_action('wp_ajax_nopriv_mobile_community_checkin_info', array(__CLASS__, 'checkin_info'));
		add_action('wp_ajax_mobile_community_get_user_list', array(__CLASS__, 'get_user_list'));
		add_action('wp_ajax_mobile_community_get_forum_tabs', array(__CLASS__, 'get_forum_tabs'));
		add_action('wp_ajax_nopriv_mobile_community_get_forum_tabs', array(__CLASS__, 'get_forum_tabs'));
		add_action('wp_ajax_mobile_community_get_forum_plates', array(__CLASS__, 'get_forum_plates'));
		add_action('wp_ajax_nopriv_mobile_community_get_forum_plates', array(__CLASS__, 'get_forum_plates'));
		add_action('wp_ajax_mobile_community_get_level', array(__CLASS__, 'get_level'));
		add_action('wp_ajax_nopriv_mobile_community_get_level', array(__CLASS__, 'get_level'));
		add_action('wp_ajax_mobile_community_get_bindings', array(__CLASS__, 'get_bindings'));
		add_action('wp_ajax_mobile_community_oauth_untying', array(__CLASS__, 'oauth_untying'));
		add_action('wp_ajax_mobile_community_bind_send', array(__CLASS__, 'bind_send'));
		add_action('wp_ajax_mobile_community_bind_verify_old', array(__CLASS__, 'bind_verify_old'));
		add_action('wp_ajax_mobile_community_bind_commit', array(__CLASS__, 'bind_commit'));
		add_action('wp_ajax_mobile_community_get_medals', array(__CLASS__, 'get_medals'));
		add_action('wp_ajax_mobile_community_wear_medal', array(__CLASS__, 'wear_medal'));
		add_action('wp_ajax_mobile_community_get_notify_prefs', array(__CLASS__, 'get_notify_prefs'));
		add_action('wp_ajax_mobile_community_set_notify_prefs', array(__CLASS__, 'set_notify_prefs'));
		add_action('wp_ajax_mobile_community_get_wallet', array(__CLASS__, 'get_wallet'));
		add_action('wp_ajax_mobile_community_get_msg_detail', array(__CLASS__, 'get_msg_detail'));
		add_action('wp_ajax_mobile_community_get_publish_meta', array(__CLASS__, 'get_publish_meta'));
		add_action('wp_ajax_nopriv_mobile_community_like_post', array(__CLASS__, 'like_post'));
		add_action('wp_ajax_mobile_community_upload_image', array(__CLASS__, 'upload_image'));
		add_action('wp_ajax_mobile_community_update_post', array(__CLASS__, 'update_post'));
		add_action('wp_ajax_mobile_community_delete_account', array(__CLASS__, 'delete_account'));
		add_action('wp_ajax_mobile_community_resource_download', array(__CLASS__, 'resource_download'));
		add_action('wp_ajax_nopriv_mobile_community_resource_download', array(__CLASS__, 'resource_download'));
		add_action('wp_ajax_mobile_community_get_resource_downloads', array(__CLASS__, 'get_resource_downloads'));
		add_action('wp_ajax_mobile_community_get_post_edit', array(__CLASS__, 'get_post_edit'));
		add_action('wp_ajax_mobile_community_oauth_url', array(__CLASS__, 'oauth_url'));
		add_action('wp_ajax_nopriv_mobile_community_oauth_url', array(__CLASS__, 'oauth_url'));
		add_action('wp_ajax_mobile_community_set_cover', array(__CLASS__, 'set_cover'));
		// 消息体系：真实发送私信 + 私信历史 + 未读数
		add_action('wp_ajax_mobile_community_send_msg', array(__CLASS__, 'send_msg'));
		add_action('wp_ajax_mobile_community_msg_read', array(__CLASS__, 'msg_read'));
		add_action('wp_ajax_mobile_community_like_comment', array(__CLASS__, 'like_comment'));
		add_action('wp_ajax_mobile_community_get_msg_history', array(__CLASS__, 'msg_history'));
		// App 内登录/登出：SPA 弹窗表单直连 wp_signon，不跳转 wp-login.php，不离开 App
		add_action('wp_ajax_nopriv_mobile_community_app_login', array(__CLASS__, 'app_login'));
		add_action('wp_ajax_mobile_community_app_login', array(__CLASS__, 'app_login'));
		add_action('wp_ajax_nopriv_mobile_community_signin_send', array(__CLASS__, 'signin_send'));
		add_action('wp_ajax_mobile_community_signin_send', array(__CLASS__, 'signin_send'));
		add_action('wp_ajax_nopriv_mobile_community_signin_nopass', array(__CLASS__, 'signin_nopass'));
		add_action('wp_ajax_mobile_community_signin_nopass', array(__CLASS__, 'signin_nopass'));
		add_action('wp_ajax_nopriv_mobile_community_signup_send', array(__CLASS__, 'signup_send'));
		add_action('wp_ajax_mobile_community_signup_send', array(__CLASS__, 'signup_send'));
		add_action('wp_ajax_nopriv_mobile_community_signup_captcha', array(__CLASS__, 'signup_captcha'));
		add_action('wp_ajax_mobile_community_signup_captcha', array(__CLASS__, 'signup_captcha'));
		add_action('wp_ajax_nopriv_mobile_community_signin_captcha', array(__CLASS__, 'signin_captcha'));
		add_action('wp_ajax_mobile_community_signin_captcha', array(__CLASS__, 'signin_captcha'));
		add_action('wp_ajax_nopriv_mobile_community_reset_send', array(__CLASS__, 'reset_send'));
		add_action('wp_ajax_mobile_community_reset_send', array(__CLASS__, 'reset_send'));
		add_action('wp_ajax_nopriv_mobile_community_reset_password', array(__CLASS__, 'reset_password'));
		add_action('wp_ajax_mobile_community_reset_password', array(__CLASS__, 'reset_password'));
		add_action('wp_ajax_mobile_community_change_password', array(__CLASS__, 'change_password'));
		add_action('wp_ajax_mobile_community_app_logout', array(__CLASS__, 'app_logout'));
		// 写操作 CSRF 令牌：静态 /app/ 入口无 PHP 注入，由前端启动时自取（nonce 非机密，标准 WP 做法）
		add_action('wp_ajax_mobile_community_get_nonce', array(__CLASS__, 'get_nonce'));
		add_action('wp_ajax_nopriv_mobile_community_get_nonce', array(__CLASS__, 'get_nonce'));
		// App 图片代理：CDN 按 Referer 防盗链（带 Referer 必 403），站点自带的 hlx_img_proxy
		// 只注册了登录态 action（匿名 400）—— 所以由插件自己同源转发，游客也必须能取图
		add_action('wp_ajax_mobile_community_img', array(__CLASS__, 'img'));
		add_action('wp_ajax_nopriv_mobile_community_img', array(__CLASS__, 'img'));
	}

	/* ---------------------------------------------------------------- 输出 */
	private static function ok($data = array(), $has_more = false, $total = 0) {
		$resp = array('code' => 200, 'msg' => 'success', 'data' => $data, 'has_more' => (bool)$has_more, 'total' => (int)$total);
		if (mcp_get_opt('debug')) $resp['debug'] = self::debug_info();
		MCP_Security::browser_cache_headers();
		wp_send_json($resp);
	}
	/* public：MCP_Security::verify_write_nonce() 校验失败时也要调用它。
	   旧实现是 private，外部调用会直接致命错误（Fatal error）而不是返回 403。 */
	public static function err($msg, $code = 400, $extra = array()) {
		$resp = array('code' => (int)$code, 'msg' => $msg, 'data' => is_array($extra) ? $extra : array(), 'has_more' => false, 'total' => 0);
		if (mcp_get_opt('debug')) $resp['debug'] = self::debug_info();
		wp_send_json($resp);
	}
	private static $t0 = 0;
	private static function debug_info() {
		global $wpdb;
		return array(
			'time_ms'   => self::$t0 ? round((microtime(true) - self::$t0) * 1000, 1) : 0,
			'queries'   => isset($wpdb->num_queries) ? (int)$wpdb->num_queries : 0,
			'user_id'   => get_current_user_id(),
			'is_zibll'  => function_exists('_pz'),
			'cache_hit' => self::$cache_hit,
			'memory'    => round(memory_get_usage() / 1024),
		);
	}
	private static $cache_hit = false;

	/** 缓存命中标记（供 MCP_Security 输出 X-MCP-Cache 头） */
	public static function cache_hit() { return self::$cache_hit; }

	/** 写接口 nonce：App 在线模式由 app_shell 注入 window.MCM_NONCE 并随请求携带 */
	private static function verify_write_nonce() {
		if (!isset($_REQUEST['_mcp_nonce']) || !wp_verify_nonce($_REQUEST['_mcp_nonce'], 'mcp_write')) {
			self::err('安全校验失败，请刷新页面后重试', 403);
		}
	}

	/** 简易限流：同一 用户+IP 在 $window 秒内最多 $max 次（transient 实现，无需额外表） */
	private static function rate_limit($scope, $max, $window) {
		$uid = get_current_user_id();
		$ip  = isset($_SERVER['REMOTE_ADDR']) ? preg_replace('/[^0-9a-fA-F:.]/', '', (string)$_SERVER['REMOTE_ADDR']) : '0';
		$key = 'mcp_rl_' . md5($scope . '|' . $uid . '|' . $ip);
		$n   = intval(get_transient($key));
		if ($n >= $max) return false;
		set_transient($key, $n + 1, $window);
		return true;
	}

	/** 游客读接口：下发浏览器缓存头（登录用户不缓存） */
	/* 已迁至 MCP_Security::browser_cache_headers（保留兼容包装） */
	public static function browser_cache_headers() {
		if (headers_sent()) return;
		if (!is_user_logged_in()) header('Cache-Control: public, max-age=60');
		header('X-MCP-Cache: ' . (self::$cache_hit ? 'HIT' : 'MISS'));
	}
	private static function params($keys) {
		$out = array();
		foreach ($keys as $k => $def) {
			$v = isset($_REQUEST[$k]) ? wp_unslash($_REQUEST[$k]) : $def;
			$out[$k] = $v;
		}
		return $out;
	}

	/* ================================================================ 1/2. 资源列表 */
	public static function get_list() {
		// 搜索开关：仅在带关键词时校验
		if (!empty($_REQUEST['s'])) self::require_feat('feat_search', '搜索');
		self::$t0 = microtime(true);
		$o = mcp_get_opt();
		$p = self::params(array(
			'page'     => 1, 'per_page' => $o['per_page'], 'type' => 'all',
			'tax'      => 0, 'min_price' => '', 'max_price' => '', 'in_stock' => 0,
			's' => '', 'sort' => '', 'topic' => 0,
		));
		$page    = max(1, absint($p['page']));
		$perPage = min(40, max(4, absint($p['per_page']) ?: $o['per_page']));
		$type    = in_array($p['type'], array('all', 'post', 'pay', 'shop', 'forum', 'video'), true) ? $p['type'] : 'all';
		$rawTax  = trim((string)$p['tax']);
		$tax     = absint($p['tax']);
		$kw      = sanitize_text_field(wp_unslash($p['s']));
		/* 排序：兼容子比论坛栏目的 orderby（views / modified / last_reply / comment） */
		/* 子比商城的排序 key（zib_shop_get_orderby_lists）也要认，同时兼容论坛栏目的 key */
		$sortMap = array(
			'latest' => 'date', 'comment' => 'comment', 'views' => 'views',
			'modified' => 'modified', 'last_reply' => 'last_reply',
			'date' => 'date', 'favorite_count' => 'favorite_count',
			'score' => 'score', 'sales_volume' => 'sales_volume',
		);
		$sort = isset($sortMap[$p['sort']]) ? $p['sort'] : '';
		/* 商城「热卖榜」按销量排（sales_volume meta） */
		$isSalesSort = (isset($p['sort']) && $p['sort'] === 'sales');
		/* 子比论坛栏目筛选：essence(精华) / vote(投票) / question(问答) */
		$bbsFilter = isset($_REQUEST['filter']) ? array_filter(array_map('sanitize_key', explode(',', (string)$_REQUEST['filter']))) : array();
		$bbsType   = isset($_REQUEST['bbs_type']) ? array_filter(array_map('sanitize_key', explode(',', (string)$_REQUEST['bbs_type']))) : array();
		$minP    = $p['min_price'] !== '' && is_numeric($p['min_price']) ? (float)$p['min_price'] : null;
		$maxP    = $p['max_price'] !== '' && is_numeric($p['max_price']) ? (float)$p['max_price'] : null;
		$inStock = !empty($p['in_stock']);
		$topic   = absint($p['topic']);

		// ---- 缓存 key（仅游客/未个性化参数时启用，登录用户实时查）----
		/* 缓存对所有用户生效：列表基础数据与登录态无关（只有 unlocked/fav 是个性化的）。
		   原先排除登录用户，导致登录后每次首屏都要跑完整 WP_Query，线上 2.4 秒。 */
		$cacheable = $o['cache_on'] && !$inStock && $minP === null && $maxP === null && $kw === '';
		$ck = 'mcp_list_' . md5('v2|' . $type . '|' . $rawTax . '|' . $page . '|' . $perPage . '|' . $sort
			. '|' . implode(',', $bbsFilter) . '|' . implode(',', $bbsType) . '|' . $topic);
		if ($cacheable && ($hit = get_transient($ck)) !== false) {
			self::$cache_hit = true;
			$rows = isset($hit['data']) ? $hit['data'] : array();
			/* 命中缓存后补个性化字段（付费解锁 / 是否已收藏），保证登录用户结果正确 */
			if (is_user_logged_in() && $rows) {
				$uid = get_current_user_id();
				$favIds = array_map('intval', (array)mcp_umeta_get($uid, 'favorite-posts', true));
				foreach ($rows as &$row) {
					$rid = intval($row['id'] ?? 0);
					if (!$rid) continue;
					$row['isFav'] = in_array($rid, $favIds, true) ? 1 : 0;
					if (!empty($row['pay']) && function_exists('zibpay_is_paid')) {
						$row['unlocked'] = zibpay_is_paid($rid, $uid) ? 1 : 0;
					}
				}
				unset($row);
			}
			self::ok($rows, isset($hit['has_more']) ? $hit['has_more'] : false, isset($hit['total']) ? $hit['total'] : 0);
			return;
		}

		// ---- 查询构造（子比数据结构，全部 WP_Query 原生）----
		$args = array(
			'post_type' => 'post', 'post_status' => 'publish',
			'posts_per_page' => $perPage, 'paged' => $page,
			/* no_found_rows=true 省掉一次全表 COUNT（首页/列表不需要精确总数，只看有没有下一页）
			   —— 这是 get_list 从 2.4s 降下来的关键之一 */
			'ignore_sticky_posts' => true, 'no_found_rows' => true,
		);
		if ($kw !== '') $args['s'] = $kw; // App 原生搜索
		// 我的页：按子比真实 user meta 过滤（收藏 favorite-posts / 点赞 like-posts）
		$mine = isset($_REQUEST['mine']) ? sanitize_key($_REQUEST['mine']) : '';
		// 私密文章：WordPress 原生 post_status=private，仅作者本人可见
		if ($mine === 'private') {
			$uid = get_current_user_id();
			if (!$uid) self::err('请先登录', 401);
			$args['post_status'] = array('publish', 'private', 'pending');
			$args['author'] = $uid;
			$args['posts_per_page'] = $perPage;
			$args['paged'] = $page;
			$args['orderby'] = 'date';
			$args['order'] = 'DESC';
			$q = new WP_Query($args);
			$rows = array();
			foreach ($q->posts as $p2) {
				$rows[] = self::card_item($p2, $type);
			}
			self::ok($rows, (count($q->posts) >= $perPage), (int)$q->found_posts);
		}
		if ($mine === 'fav' || $mine === 'liked') {
			$uid = get_current_user_id();
			if (!$uid) self::err('请先登录', 401);
			$key = ($mine === 'fav') ? 'favorite-posts' : 'like-posts';
			$ids = (array)mcp_umeta_get($uid, $key, true);
			$ids = array_values(array_filter(array_map('intval', $ids)));
			if (!$ids) self::ok(array(), false, 0);   // 空列表直接返回，避免 post__in 空数组退化为全量
			$args['post__in'] = $ids;
			$args['orderby'] = 'post__in';
			$args['ignore_sticky_posts'] = true;
			$args['post_status'] = 'any';
		}
		if ($sort === 'comment') $args['orderby'] = 'comment_count'; // App 板块「最热」
		if ($sort === 'views') { $args['meta_key'] = 'views'; $args['orderby'] = 'meta_value_num'; } // 按浏览量
		if ($sort === 'modified') $args['orderby'] = 'modified';       // 子比论坛：精华/问答按更新
		if ($sort === 'sales_volume') { $args['meta_key'] = 'sales_volume'; $args['orderby'] = 'meta_value_num'; $args['order'] = 'DESC'; }
		elseif ($sort === 'favorite_count') { $args['meta_key'] = 'favorite_count'; $args['orderby'] = 'meta_value_num'; $args['order'] = 'DESC'; }
		elseif ($sort === 'score') { $args['meta_key'] = 'score'; $args['orderby'] = 'meta_value_num'; $args['order'] = 'DESC'; }
		elseif ($sort === 'views') { $args['meta_key'] = 'views'; $args['orderby'] = 'meta_value_num'; $args['order'] = 'DESC'; }
		elseif ($sort === 'date') { $args['orderby'] = 'date'; $args['order'] = 'DESC'; }
		if ($sort === 'last_reply') {                                   // 子比论坛：最新回复
			$args['orderby'] = 'comment_date';
			$args['order'] = 'DESC';
		}
		/* 子比论坛栏目筛选：essence(精华) / vote(投票) / question(问答类型) → 对应 post meta */
		$mq = array();
		foreach ($bbsFilter as $f) {
			if ($f === 'essence') $mq[] = array('key' => 'essence', 'value' => '1', 'compare' => '=');
			elseif ($f === 'vote') $mq[] = array('key' => 'bbs_type', 'value' => 'vote', 'compare' => 'LIKE');
		}
		foreach ($bbsType as $bt) {
			$mq[] = array('key' => 'bbs_type', 'value' => $bt, 'compare' => 'LIKE');
		}
		if ($mq) {
			$mq['relation'] = 'AND';
			$existing = isset($args['meta_query']) && is_array($args['meta_query']) ? $args['meta_query'] : array();
			$args['meta_query'] = $existing ? array_merge(array('relation' => 'AND'), $existing, $mq) : $mq;
		}
		/* 视频频道：post/forum_post 中正文含 <video> 或有视频 meta 的内容 */
		$videoOnly = ($type === 'video');
		$videoWhere = null;
		if ($videoOnly) {
			global $wpdb;
			$args['post_type'] = apply_filters('mcp_video_post_types', array('post', 'forum_post'));
			if ($tax && taxonomy_exists('category')) $args['category__in'] = array($tax);
			$videoWhere = function ($where) use ($wpdb) {
				return $where . $wpdb->prepare(
					" AND ({$wpdb->posts}.post_content LIKE %s OR {$wpdb->posts}.post_content LIKE %s OR {$wpdb->posts}.post_content LIKE %s OR EXISTS (SELECT 1 FROM {$wpdb->postmeta} vpm WHERE vpm.post_id = {$wpdb->posts}.ID AND vpm.meta_key IN ('video','_video','zib_video','featured_video','featured_video_episode') AND vpm.meta_value <> ''))",
					'%<video%', '%video-url=%', '%featured-video-episode%'
				);
			};
			add_filter('posts_where', $videoWhere);
		}
		switch ($type) {
			case 'pay':
				// 子比实证：付费内容在 posts_zibpay meta
				$args['meta_query'] = array(array('key' => 'posts_zibpay', 'compare' => 'EXISTS'));
				break;
			case 'shop':
				$args['post_type'] = 'shop_product';
				// 价格区间/库存筛选：子比价格在 product_config.start_price（meta 层无法比较序列化，价格筛选在 PHP 层做；库存字段 product_config.stock_all 同理）
				break;
			case 'forum':
				// 子比 V9.2：论坛帖子独立 post type forum_post；tax 参数为版块 ID（plate_id meta）
				$args['post_type'] = apply_filters('mcp_forum_post_type', 'forum_post');
				if ($tax) $args['meta_query'] = array(array('key' => 'plate_id', 'value' => $tax));
				break;
			case 'video':
				// post_type 已在上面设为 video 支持的类型
				break;
			case 'post':
			case 'all':
			default:
				/* 首页「推荐 / 全部」只出文章（post）：商品归商城（shop_product），论坛帖归论坛（forum_post），不混流 */
				$args['post_type'] = 'post';
				if ($tax && taxonomy_exists('category')) $args['category__in'] = array($tax); // 文章分类
		}
		// App「关注」流：tax=follow 时按已关注作者过滤；子比关注函数存在则用之，否则诚实返回空（避免与推荐雷同）
		if ($rawTax === 'follow') {
			if (!is_user_logged_in()) { self::ok(array(), false, 0); return; }
			$followIds = array();
			if (function_exists('zib_get_user_follow_user_ids')) {
				$followIds = (array) zib_get_user_follow_user_ids(get_current_user_id());
			}
			$followIds = apply_filters('mcp_follow_user_ids', $followIds, get_current_user_id());
			$followIds = array_values(array_filter(array_map('intval', $followIds)));
			if (!$followIds) { self::ok(array(), false, 0); return; }
			$args['author__in'] = $followIds;
		} elseif (strpos($rawTax, 'user:') === 0) {
			// App「我的作品」：按作者 ID 真过滤（get_user 返回数字 id）
			$aid = absint(substr($rawTax, 5));
			if ($aid) $args['author__in'] = array($aid);
		}
		if ($topic && taxonomy_exists('topics')) {
			$args['tax_query'] = isset($args['tax_query']) && is_array($args['tax_query']) ? $args['tax_query'] : array();
			$args['tax_query'][] = array('taxonomy' => 'topics', 'field' => 'term_id', 'terms' => $topic);
		}
		$args = apply_filters('mcp_list_args', $args, $type, $page, $perPage, $tax);

		$q = new WP_Query($args);
		if ($videoWhere) remove_filter('posts_where', $videoWhere);
		if (function_exists('_prime_post_caches')) {
			_prime_post_caches(wp_list_pluck($q->posts, 'ID'), true, true); // 批量预热缩略图+meta，消除逐条查询
		}
		$items = array();
		foreach ($q->posts as $post) {
			$item = self::card_item($post, $type);
			if ($item === null) continue; // 接口层过滤（价格区间/库存不符合的商城商品丢弃）
			if ($videoOnly && empty($item['video'])) continue;
			$items[] = $item;
		}
		/* no_found_rows=true 时 found_posts/max_num_pages 恒为 0，
		   改用「本页是否取满」判断还有没有下一页（够用且省掉 COUNT） */
		$total    = count($items);
		$has_more = (count($q->posts) >= $perPage);
		wp_reset_postdata();

		// 协议约定：data 为平铺数组（App 端直接遍历；面板 JS 已同步改为遍历 data）
		if ($cacheable) set_transient($ck, array('data' => $items, 'has_more' => $has_more, 'total' => $total), 5 * MINUTE_IN_SECONDS);
		self::ok($items, $has_more, $total);
	}

	/**
	 * 单条卡片数据（子比字段实证）。
	 * 接口层过滤：
	 *  - 商城价格区间 / 库存筛选：不符合返回 null 丢弃
	 *  - 付费/VIP：调用子比原生 zibpay_is_paid() 标记 unlocked；卡片仍可见（详情页权限完全交给子比）
	 */
	private static function card_item($post, $type) {
		$id   = $post->ID;
		$type = $post->post_type === 'shop_product' ? 'shop' : 'post';
		$o    = mcp_get_opt();

		// ---- 付费字段（posts_zibpay：pay_type / pay_price / points_price / pay_modo / pay_limit）----
		$zb   = get_post_meta($id, 'posts_zibpay', true);
		$zb   = is_string($zb) ? maybe_unserialize($zb) : $zb;
		$payType  = is_array($zb) ? ($zb['pay_type'] ?? 'no') : 'no';
		$isPay    = ($payType && $payType !== 'no');
		$payLimit = is_array($zb) ? intval($zb['pay_limit'] ?? 0) : 0;
		$price = null; $priceUnit = 'money';
		if ($isPay) {
			if (($zb['pay_modo'] ?? '') === 'points') { $price = intval($zb['points_price'] ?? 0); $priceUnit = 'points'; }
			else { $f = round((float)($zb['pay_price'] ?? 0), 2); $price = $f > 0 ? $f : null; }
		}

		// ---- 子比原生付费权益判断（接口层核心）----
		$unlocked = null;
		if ($isPay && function_exists('zibpay_is_paid')) {
			$unlocked = zibpay_is_paid($id, get_current_user_id()) ? 1 : 0; // 子比原生：当前用户是否已具备付费权益
		}

		// ---- 商城字段 ----
		$sales = 0; $stock = ''; $stockNum = null;
		if ($type === 'shop') {
			if (function_exists('zib_shop_get_product_display_price')) {
				$f = round((float)zib_shop_get_product_display_price($id), 2);
				$price = $f > 0 ? $f : $price;
			} else {
				$pc = maybe_unserialize(get_post_meta($id, 'product_config', true));
				if (is_array($pc) && !empty($pc['start_price'])) $price = round((float)$pc['start_price'], 2);
			}
			$sales = intval(get_post_meta($id, 'sales_volume', true));
			$pc2   = maybe_unserialize(get_post_meta($id, 'product_config', true));
			if (is_array($pc2)) {
				$stock = isset($pc2['stock_all']) ? $pc2['stock_all'] : (isset($pc2['stock_opts']) ? $pc2['stock_opts'] : '');
				if (is_numeric($stock)) $stockNum = (float)$stock;
			}
		} else {
			$sales = intval(get_post_meta($id, $o['sale_meta_key'], true));
		}

		// ---- PHP 层筛选：价格区间 / 库存（仅商城）----
		$minP = isset($_REQUEST['min_price']) && $_REQUEST['min_price'] !== '' && is_numeric($_REQUEST['min_price']) ? (float)$_REQUEST['min_price'] : null;
		$maxP = isset($_REQUEST['max_price']) && $_REQUEST['max_price'] !== '' && is_numeric($_REQUEST['max_price']) ? (float)$_REQUEST['max_price'] : null;
		$inStock = !empty($_REQUEST['in_stock']);
		if ($type === 'shop') {
			if ($minP !== null && ($price === null || $price < $minP)) return null;
			if ($maxP !== null && ($price === null || $price > $maxP)) return null;
			if ($inStock && ($stockNum === null || $stockNum <= 0)) return null;
		}

		// ---- 分类 / 浏览量（子比 views meta）----
		$cat = ''; $catId = 0;
		$terms = get_the_terms($id, $type === 'shop' ? 'shop_cat' : 'category');
		if ($terms && !is_wp_error($terms)) { $cat = $terms[0]->name; $catId = $terms[0]->term_id; }

		/* 九宫格图片与视频：只算一次，imgCount 与 images 共用同一份结果 */
		$cardImages = self::card_images($post);
		/* 封面/缩略图：统一走 post_cover_url（特色图丢失时回退正文首图），
		   避免首页/论坛/商城/作者页列表出现裂图占位。 */
		$thumb = self::post_cover_url($post, 'medium');
		$coverUrl = self::post_cover_url($post, 'large');
		// 商品部分站点把图片写在 product_config 或旧 meta，不是 featured image；补齐商城专用回退。
		if ($type === 'shop' && (!$thumb || !$coverUrl)) {
			$shopCfg = isset($pc2) && is_array($pc2) ? $pc2 : maybe_unserialize(get_post_meta($id, 'product_config', true));
			$shopCfg = is_array($shopCfg) ? $shopCfg : array();
			$shopImage = '';
			foreach (array('cover','thumb','image','thumbnail','img','pic','product_image','image_url') as $ik) {
				$iv = $shopCfg[$ik] ?? get_post_meta($id, $ik, true);
				if (is_numeric($iv)) $iv = wp_get_attachment_image_url((int)$iv, 'medium');
				if (is_array($iv)) $iv = reset($iv);
				if (is_string($iv) && trim($iv) !== '') { $shopImage = MCP_Content::app_img_url(trim($iv)); break; }
			}
			if ($shopImage) { if (!$thumb) $thumb = $shopImage; if (!$coverUrl) $coverUrl = $shopImage; }
		}
		$cardVideo  = self::card_video($post);
		/* 回复数 / 置顶 / 公告：前端版块页要用来分组和展示 */
		$cardComments = (int)get_comments_number($id);
		$cardTop      = self::card_flag($id, array('topping', 'is_top', 'sticky'));
		$cardNotice   = self::card_flag($id, array('notice', 'is_notice', 'announcement'));

		// ---- App 协议扩展字段：瀑布流卡片（作者 / 等级 / 点赞 / 摘要 / 大图）----
		$author_id = (int)$post->post_author;
		$author    = $author_id ? get_userdata($author_id) : null;
		$lv        = $author_id ? (int)mcp_umeta_get($author_id, 'level', true) : 1;
		$lv = max(1, min((int)$lv, self::user_level_max()));

		return array(
			'id'        => $id,
			'type'      => $type,
			'title'     => get_the_title($post),
			'url'       => get_permalink($post),
			'thumb'     => $thumb ?: '',
			'cat'       => $cat,
			'cat_id'    => $catId,
			'views'     => intval(get_post_meta($id, 'views', true)), // 子比浏览量 meta
			'pay'       => ($type === 'shop' && $price !== null) ? 1 : ($isPay ? 1 : 0),
			'price'     => $price,
			'priceUnit' => $priceUnit, // money | points
			'vip'       => $payLimit > 0 ? 1 : 0, // 会员专属（pay_limit，与子比列表页判定一致）
			'unlocked'  => $unlocked, // 子比原生 zibpay_is_paid 结果：1 已购/免费可见，0 未购买，null 无付费
			'sales'     => $sales,
			'stock'     => is_numeric($stock) ? intval($stock) : -1, // -1 表示非数字库存（规格类商品）
			'time'      => get_the_time('Y-m-d', $post),
			// ---- App 协议字段 ----
			'desc'         => wp_trim_words(wp_strip_all_tags(get_the_excerpt($post)), 40, '…'),
			/* 论坛帖：所属版块（子比 plate_id → 版块 post），列表要显示版块按钮 */
			'plate_id'     => ($post->post_type === 'forum_post' && ($_pl = intval(get_post_meta($id, 'plate_id', true))))
				? $_pl : 0,
			'plate_name'   => ($post->post_type === 'forum_post' && ($_pl2 = intval(get_post_meta($id, 'plate_id', true))) && ($_po = get_post($_pl2)))
				? $_po->post_title : '',
			/* 论坛帖：话题（子比 topic 术语）与图片组张数，供列表富卡片使用 */
			'topic'        => ($post->post_type === 'forum_post' && taxonomy_exists('forum_topic'))
				? (function ($p2, $i2) { $t = get_the_terms($i2, 'forum_topic'); return (is_array($t) && $t) ? $t[0]->name : ''; })($post, $id) : '',
			/* 【旧实现的 bug】count((array)preg_match_all(...)) —— preg_match_all 返回的是
			   匹配数（int），(array) 包装后 count 恒为 1，与实际图片数无关。
			   现在直接用 images 数组的长度，口径一致。 */
			'imgCount'     => count($cardImages),
			/* 九宫格：正文图（按顺序）+ 特色图补位，最多 9 张；非 forum_post / post 为空数组 */
			'images'       => $cardImages,
			/* 自有特色：资源摘要（首页/列表卡片徽标用） */
			'is_resource'  => self::get_resource($id) ? 1 : 0,
			'resource'     => (function ($rid) {
				$r = self::get_resource($rid);
				return $r ? array('version' => $r['version'], 'platform' => $r['platform'], 'type' => $r['type'], 'size' => $r['size']) : null;
			})($id),
			/* 列表页直接播放：正文 <video> / <source> / 子比视频 meta，都没有则 null */
			'video'        => $cardVideo,
			/* 版块页用来分组：回复数、置顶、公告 */
			'comments'     => $cardComments,
			'is_top'       => $cardTop,
			'episodes'     => self::video_episodes($post),
			'is_notice'    => $cardNotice,
			'cover'        => $coverUrl ?: ($thumb ?: ''),
			'avatar'       => $author ? mcp_avatar_url($author_id, 48) : '',
			'user'         => $author ? $author->display_name : '',
			'lv_num'       => $lv,
			'likes'        => intval(get_post_meta($id, 'like', true)), // 子比点赞 meta：like
		);
	}

	/**
	 * 卡片图片数组（前端九宫格用）。
	 * 规则：
	 *  1. 先取正文 <img src>，按出现顺序
	 *  2. 正文图不足 9 张时，把特色图（medium）补到数组开头
	 *  3. 去重（同一 URL 只保留一次，保留先出现的那一个）
	 *  4. 只取前 9 张
	 *  5. 过滤 data: 内联图（base64 占位，不是真实资源）
	 *  6. 只对 forum_post / post 生效，其他类型返回空数组
	 */
	/**
	 * 读取帖子标记位（置顶 / 公告）。
	 * 按给定的 meta 键顺序取第一个有效值，都没有则返回 0。
	 * 兼容子比 topping、WP 原生 sticky 等不同来源。
	 */
	/**
	 * 版块统计：热度（浏览量合计）/ 话题数 / 参与用户头像 / 子分类。
	 * 查不到就返回 0 或空数组 —— 前端会优雅降级，不显示该行。
	 *
	 * @param string $kind post|forum|shop
	 * @param int    $tax  分类/版块 ID
	 * @param string $src  cat|forum|shop|plate
	 * @param string $what heat|topics|avatars|subs
	 */
	private static function board_stat($kind, $tax, $src, $what) {
		if (!$tax) return ($what === 'heat' || $what === 'topics') ? 0 : array();

		$args = array(
			'post_type' => ($kind === 'forum') ? 'forum_post' : (($kind === 'shop') ? 'shop_product' : 'post'),
			'post_status' => 'publish',
			'posts_per_page' => ($what === 'avatars') ? 6 : 30,
			'fields' => 'ids',
			'no_found_rows' => true,
			'ignore_sticky_posts' => true,
		);
		if ($kind === 'forum') {
			$args['meta_query'] = array(array('key' => 'plate_id', 'value' => $tax));
		} elseif ($kind === 'shop' && taxonomy_exists('shop_cat')) {
			$args['tax_query'] = array(array('taxonomy' => 'shop_cat', 'field' => 'term_id', 'terms' => $tax));
		} else {
			$args['cat'] = $tax;
		}

		$q = new WP_Query($args);
		$ids = (array)$q->posts;
		wp_reset_postdata();

		if ($what === 'heat') {
			$sum = 0;
			foreach ($ids as $pid) $sum += intval(get_post_meta($pid, 'views', true));
			return $sum;
		}
		if ($what === 'topics') {
			if (!taxonomy_exists('forum_topic')) return 0;
			$set = array();
			foreach ($ids as $pid) {
				$ts = get_the_terms($pid, 'forum_topic');
				if (is_array($ts)) foreach ($ts as $t) $set[$t->term_id] = 1;
			}
			return count($set);
		}
		if ($what === 'avatars') {
			$out = array(); $seen = array();
			foreach ($ids as $pid) {
				$aid = (int)get_post_field('post_author', $pid);
				if (!$aid || isset($seen[$aid])) continue;
				$seen[$aid] = 1;
				$u = mcp_avatar_url($aid, 64);
				if ($u) $out[] = $u;
				if (count($out) >= 4) break;
			}
			return $out;
		}
		if ($what === 'subs') {
			/* 子分类：论坛版块取 plate 的子级；其余类型暂不提供 */
			if ($kind !== 'forum' || !post_type_exists('plate')) return array();
			$children = get_posts(array(
				'post_type' => 'plate', 'post_parent' => $tax, 'posts_per_page' => 20,
				'post_status' => 'publish', 'orderby' => 'menu_order', 'order' => 'ASC',
			));
			$out = array();
			foreach ((array)$children as $c) {
				$out[] = array('id' => $c->ID, 'name' => $c->post_title, 'tax' => $c->ID);
			}
			return $out;
		}
		return 0;
	}

	private static function card_flag($id, $keys) {
		foreach ((array)$keys as $k) {
			$v = get_post_meta($id, $k, true);
			/* '' / false / null / 0 / '0' 都视为未设置 */
			if ($v === '' || $v === false || $v === null || $v === 0 || $v === '0') continue;
			return 1;
		}
		/* WordPress 原生置顶 */
		if (in_array('sticky', (array)$keys, true) && function_exists('is_sticky')) {
			if (is_sticky($id)) return 1;
		}
		return 0;
	}

	/**
	 * 判断文章特色图（local uploads 路径）的附件文件是否已不存在。
	 * 仅针对「URL 指向本站 host」的情况；已走 CDN/外链的 URL 视为有效。
	 * 外部导入文章（例如从葫芦侠采集）常见 meta 还在、本地 webp 已不存在，
	 * 列表接口若直接返回该 URL，App 首页所有卡片都会是裂图。
	 */
	private static function featured_image_missing($post_id, $url) {
		$url = (string)$url;
		if ($url === '') return false;
		$pid = (int)get_post_thumbnail_id((int)$post_id);
		if (!$pid) return false;
		$host = strtolower((string)parse_url($url, PHP_URL_HOST));
		$site_host = strtolower((string)parse_url(home_url('/'), PHP_URL_HOST));
		if ($host !== '' && $host !== $site_host) return false;
		$file = get_attached_file($pid);
		return ($file && !file_exists($file));
	}

	/**
	 * 全站统一的「文章封面/缩略图」取值：特色图文件丢失或为空时，依次退回
	 * 正文首图（app_img_url 处理，含同源代理）、gallery meta、商品配置里的图片字段。
	 * 列表、详情、作者页、订单、购物车、消息、收藏等所有接口共用，避免各页面图片失效不一致。
	 */
	/**
	 * 子比商品封面图：product_config.cover_images（逗号分隔的附件 ID / URL 列表）。
	 * 商城封面以它为准，优先于特色图；主题商品页也是从 cover_images 取首图。
	 */
	private static function product_config_images($id, $size = 'large') {
		$pc = maybe_unserialize(get_post_meta((int)$id, 'product_config', true));
		if (!is_array($pc) || empty($pc['cover_images'])) return array();
		$raw = $pc['cover_images'];
		$parts = is_array($raw) ? $raw : explode(',', (string)$raw);
		$out = array();
		foreach ($parts as $part) {
			$part = trim((string)$part);
			if ($part === '') continue;
			if (is_numeric($part)) {
				$u = '';
				if (function_exists('zib_get_attachment_image_src')) {
					$arr = zib_get_attachment_image_src((int)$part, $size);
					if (is_array($arr) && !empty($arr[0])) $u = (string)$arr[0];
				} else {
					$u = wp_get_attachment_image_url((int)$part, $size) ?: '';
				}
				if ($u !== '') $out[] = MCP_Content::app_img_url($u);
			} else {
				$out[] = MCP_Content::app_img_url($part);
			}
		}
		return array_values(array_unique(array_filter($out)));
	}

	private static function post_cover_url($post, $size = 'large') {
		$p = is_object($post) ? $post : get_post((int)$post);
		if (!$p) return '';
		$id = (int)$p->ID;
		/* 商品：主题封面图存在 cover_images 里，优先使用（通常会绕过失效的特色图/外链） */
		if ($p->post_type === 'shop_product') {
			$pci = self::product_config_images($id, $size);
			if ($pci) return $pci[0];
		}
		$url = get_the_post_thumbnail_url($id, $size);
		if ($url && !self::featured_image_missing($id, $url)) return $url;

		/* 正文首图（与正文图片同一个出口：代理还原 / 协议补全 / 同源代理） */
		if (preg_match_all('/<img[^>]*?\ssrc\s*=\s*["\']([^"\']+)["\']/i', (string)$p->post_content, $mm)) {
			foreach ($mm[1] as $u) {
				$u = MCP_Content::app_img_url(trim((string)$u));
				if ($u !== '' && stripos($u, 'data:') !== 0) return $u;
			}
		}
		/* 商品/文章 gallery meta（附件 ID 列表） */
		$gal = get_post_meta($id, 'gallery', true);
		if (is_array($gal)) {
			foreach ($gal as $gid) {
				$u = wp_get_attachment_image_url((int)$gid, $size);
				if ($u) return $u;
			}
		}
		/* 商品配置 product_config 里可能存的图片字段 */
		$pcfg = maybe_unserialize(get_post_meta($id, 'product_config', true));
		if (is_array($pcfg)) {
			foreach (array('gallery', 'images', 'cover', 'thumb', 'image') as $k) {
				if (empty($pcfg[$k])) continue;
				if (is_array($pcfg[$k])) {
					foreach ($pcfg[$k] as $v) {
						if (is_string($v) && trim($v) !== '') return trim($v);
					}
				} elseif (is_string($pcfg[$k])) {
					return trim($pcfg[$k]);
				}
			}
		}
		return '';
	}

	/* ---------------- 自有特色：资源模板（mcp_resource） ---------------- */

	/** 读取资源元数据；没有/为空返回 null */
	private static function get_resource($id) {
		$r = get_post_meta((int)$id, 'mcp_resource', true);
		if (!is_array($r)) return null;
		$links = array();
		if (!empty($r['links']) && is_array($r['links'])) {
			foreach ($r['links'] as $l) {
				if (!is_array($l)) continue;
				$u = isset($l['url']) ? trim((string)$l['url']) : '';
				if ($u === '') continue;
				$links[] = array(
					'name' => (string)($l['name'] ?? '下载'),
					'url'  => $u,
					'code' => (string)($l['code'] ?? ''),
				);
			}
		}
		$out = array(
			'version'   => (string)($r['version'] ?? ''),
			'platform'  => (string)($r['platform'] ?? ''),
			'size'      => (string)($r['size'] ?? ''),
			'type'      => (string)($r['type'] ?? ''),
			'changelog' => (string)($r['changelog'] ?? ''),
			'links'     => $links,
		);
		if ($out['version'] === '' && $out['platform'] === '' && $out['size'] === ''
			&& $out['type'] === '' && $out['changelog'] === '' && empty($links)) return null;
		return $out;
	}

	/** 资源元数据 → 接口输出（付费未解锁时隐藏下载链接） */
	private static function resource_payload($id, $locked = false) {
		$r = self::get_resource($id);
		if (!$r) return null;
		$out = $r;
		if ($locked) $out['links'] = array();
		$out['locked'] = $locked ? 1 : 0;
		$out['download_count'] = (int)get_post_meta((int)$id, 'mcp_resource_dl_count', true);
		return $out;
	}

	/** 从请求读取并清洗资源字段；未传返回 null（表示不改），传了空值表示清空 */
	private static function resource_from_request() {
		if (!isset($_REQUEST['resource']) || !is_array($_REQUEST['resource'])) return null;
		$in = wp_unslash($_REQUEST['resource']);
		$out = array(
			'version'   => sanitize_text_field($in['version'] ?? ''),
			'platform'  => sanitize_text_field($in['platform'] ?? ''),
			'size'      => sanitize_text_field($in['size'] ?? ''),
			'type'      => sanitize_text_field($in['type'] ?? ''),
			'changelog' => sanitize_textarea_field($in['changelog'] ?? ''),
			'links'     => array(),
		);
		$links = isset($in['links']) && is_array($in['links']) ? $in['links'] : array();
		foreach (array_slice($links, 0, 8) as $l) {
			if (!is_array($l)) continue;
			$url = trim((string)($l['url'] ?? ''));
			if ($url === '') continue;
			if (!preg_match('#^https?://#i', $url)) $url = 'https://' . ltrim($url, '/');
			$url = esc_url_raw($url);
			if ($url === '') continue;
			$out['links'][] = array(
				'name' => sanitize_text_field((string)($l['name'] ?? '下载')),
				'url'  => $url,
				'code' => sanitize_text_field((string)($l['code'] ?? '')),
			);
		}
		return $out;
	}

	private static function save_resource($pid, $res) {
		if ($res === null) return;
		if ($res['version'] === '' && $res['platform'] === '' && $res['size'] === ''
			&& $res['type'] === '' && $res['changelog'] === '' && empty($res['links'])) {
			delete_post_meta($pid, 'mcp_resource');
		} else {
			update_post_meta($pid, 'mcp_resource', $res);
		}
	}

	/* ================================================================ App：自有资源下载 */
	public static function resource_download() {
		if (!MCP_Security::rate_limit('resource_dl', 120, 3600)) self::err('下载太频繁，请稍后再试', 429);
		$pid = absint($_REQUEST['id'] ?? 0);
		$idx = isset($_REQUEST['index']) ? absint($_REQUEST['index']) : 0;
		$post = $pid ? get_post($pid) : null;
		if (!$post || $post->post_status !== 'publish') self::err('内容不存在', 404);
		$res = self::get_resource($pid);
		if (!$res || !isset($res['links'][$idx])) self::err('下载链接不存在', 404);

		/* 付费资源：未解锁不给链接（与 get_post 同一套子比 zibpay 判定） */
		$zb = get_post_meta($pid, 'posts_zibpay', true);
		$zb = is_string($zb) ? maybe_unserialize($zb) : $zb;
		$payType = is_array($zb) ? ($zb['pay_type'] ?? 'no') : 'no';
		if ($payType && $payType !== 'no') {
			$paid = function_exists('zibpay_is_paid') ? zibpay_is_paid($pid, get_current_user_id()) : false;
			if (!$paid) self::err('请先购买后下载', 403);
		}

		$link = $res['links'][$idx];
		update_post_meta($pid, 'mcp_resource_dl_count', (int)get_post_meta($pid, 'mcp_resource_dl_count', true) + 1);

		/* 记录当前用户下载历史（最近 50 条） */
		if (is_user_logged_in()) {
			$uid = get_current_user_id();
			$hist = get_user_meta($uid, 'mcp_resource_downloads', true);
			$hist = is_array($hist) ? $hist : array();
			$newHist = array(array('id' => $pid, 'time' => current_time('mysql')));
			foreach ($hist as $h) {
				if (is_array($h) && (int)($h['id'] ?? 0) !== $pid) $newHist[] = $h;
			}
			update_user_meta($uid, 'mcp_resource_downloads', array_slice($newHist, 0, 50));
		}
		self::ok(array(
			'name' => (string)($link['name'] ?? '下载'),
			'url'  => (string)$link['url'],
			'code' => (string)($link['code'] ?? ''),
		));
	}

	public static function get_resource_downloads() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		$uid = get_current_user_id();
		$hist = get_user_meta($uid, 'mcp_resource_downloads', true);
		$hist = is_array($hist) ? $hist : array();
		$items = array();
		foreach (array_slice($hist, 0, 50) as $h) {
			if (!is_array($h)) continue;
			$pid = (int)($h['id'] ?? 0);
			$p = $pid ? get_post($pid) : null;
			if (!$p || $p->post_status !== 'publish') continue;
			$res = self::get_resource($pid);
			$items[] = array(
				'id'       => $pid,
				'title'    => get_the_title($pid),
				'cover'    => self::post_cover_url($p, 'medium'),
				'version'  => $res ? (string)($res['version'] ?? '') : '',
				'platform' => $res ? (string)($res['platform'] ?? '') : '',
				'time'     => (string)($h['time'] ?? ''),
			);
		}
		self::ok(array('items' => $items));
	}

	private static function card_images($post) {
		$pt = isset($post->post_type) ? (string)$post->post_type : '';
		if ($pt !== 'forum_post' && $pt !== 'post') return array();

		$content = isset($post->post_content) ? (string)$post->post_content : '';
		$imgs    = array();
		/* \ssrc：要求 src 前是空白符，避免把 data-src / lazyload 占位当成真实地址 */
		if ($content !== '' && preg_match_all('/<img[^>]*?\ssrc\s*=\s*["\']([^"\']+)["\']/i', $content, $mm)) {
			foreach ($mm[1] as $u) {
				/* 这里读的是数据库原文（没走 the_content / normalize），
				   所以 URL 修复必须自己过一遍：代理地址还原 + 协议补全 + 同源代理。
				   漏掉这一步就是「详情页正常、列表页九宫格全裂」的直接原因。 */
				$u = MCP_Content::app_img_url(trim((string)$u));
				if ($u === '' || stripos($u, 'data:') === 0) continue; // 内联 base64 不是真实资源
				$imgs[] = $u;
			}
		}
		$imgs = array_values(array_unique($imgs));

		if (count($imgs) < 9) {
			$feat_id = (int)get_post_thumbnail_id((int)$post->ID);
			$feat = $feat_id ? get_the_post_thumbnail_url((int)$post->ID, 'medium') : '';
			$feat = is_string($feat) ? MCP_Content::app_img_url(trim($feat)) : '';
			/* 本地附件文件已丢失的特色图不能作为首图（会顶掉正文里可用的图） */
			$feat_ok = $feat !== '' && stripos($feat, 'data:') !== 0 && !self::featured_image_missing((int)$post->ID, $feat);
			if ($feat_ok) {
				array_unshift($imgs, $feat);                        // 特色图补到开头
				$imgs = array_values(array_unique($imgs));          // 特色图与正文首图同源时只留一份（留开头那份）
			}
		}

		return array_slice($imgs, 0, 9);
	}

	/**
	 * 卡片视频信息（列表页直接播放用）。
	 * 按优先级取第一个有效地址（必须是 http:// 或 https:// 开头）：
	 *  ① 正文 <video src>
	 *  ② 正文 <video> 嵌套 <source src>
	 *  ③ 子比主题视频 meta：video → _video → zib_video
	 * 都没有 → 返回 null。poster 取特色图，没有则空字符串。
	 */
	private static function card_video($post) {
		$id      = isset($post->ID) ? (int)$post->ID : 0;
		$content = isset($post->post_content) ? (string)$post->post_content : '';
		$url     = '';

		/* ① <video src="..."> */
		if ($content !== '' && preg_match_all('/<video[^>]*?\ssrc\s*=\s*["\']([^"\']+)["\']/i', $content, $mm)) {
			foreach ($mm[1] as $u) {
				$v = self::card_video_url($u);
				if ($v) { $url = $v; break; }
			}
		}

		/* ② <video> ... <source src="..."> ... </video> */
		if ($url === '' && $content !== '' && preg_match_all('/<video\b[^>]*>(.*?)<\/video>/is', $content, $blocks)) {
			foreach ($blocks[1] as $block) {
				if (!preg_match_all('/<source[^>]*?\ssrc\s*=\s*["\']([^"\']+)["\']/i', (string)$block, $ss)) continue;
				foreach ($ss[1] as $u) {
					$v = self::card_video_url($u);
					if ($v) { $url = $v; break 2; }
				}
			}
		}

		/* ②b 子比 DPlayer 短代码/区块：video-url="..." */
		if ($url === '' && $content !== '' && preg_match_all('/\bvideo-url\s*=\s*["\']([^"\']+)["\']/i', $content, $dv)) {
			foreach ($dv[1] as $u) {
				$v = self::card_video_url(html_entity_decode($u, ENT_QUOTES, 'UTF-8'));
				if ($v) { $url = $v; break; }
			}
		}

		/* ③ 子比主题视频 meta */
		if ($url === '') {
			foreach (array('featured_video', 'video', '_video', 'zib_video') as $mk) {
				$raw = get_post_meta($id, $mk, true);
				$v = self::card_video_url($raw);
				if (!$v && is_numeric($raw) && function_exists('wp_get_attachment_url')) {
					$v = self::card_video_url(wp_get_attachment_url((int)$raw));
				}
				if ($v) { $url = $v; break; }
			}
		}

		if ($url === '') return null;

		$poster = self::post_cover_url($post, 'medium');
		return array(
			'url'    => $url,
			'poster' => is_string($poster) ? $poster : '',
		);
	}

	/** 子比视频剧集：featured_video（第1集）+ featured_video_episode 数组。 */
	private static function video_episodes($post) {
		$id = isset($post->ID) ? (int)$post->ID : 0;
		if (!$id) return array();
		$content = isset($post->post_content) ? (string)$post->post_content : '';
		/* Gutenberg「Zibll剧集视频模块」：new-dplayer + a.switch-video[video-url] */
		$anchors = array();
		if ($content !== '' && preg_match_all('/<a\b([^>]*\bclass=["\'][^"\']*\bswitch-video\b[^"\']*["\'][^>]*)>/i', $content, $am)) {
			$idx = 0;
			foreach ($am[1] as $attrs) {
				if (!preg_match('/\bvideo-url=["\']([^"\']+)["\']/i', $attrs, $vu)) continue;
				$u = html_entity_decode($vu[1], ENT_QUOTES, 'UTF-8');
				$v = self::card_video_url($u);
				if (!$v && is_numeric($u) && function_exists('wp_get_attachment_url')) {
					$v = self::card_video_url(wp_get_attachment_url((int)$u));
				}
				if (!$v) continue;
				$idx++;
				$t = '';
				if (preg_match('/\btitle=["\']([^"\']*)["\']/i', $attrs, $tm)) $t = html_entity_decode($tm[1], ENT_QUOTES, 'UTF-8');
				if ($t === '') $t = '第' . $idx . '集';
				$anchors[] = array('index' => $idx, 'title' => $t, 'url' => $v);
			}
		}
		if (count($anchors) > 1) return $anchors;
		$meta_url = function ($raw) {
			if (is_array($raw)) $raw = reset($raw);
			$v = self::card_video_url($raw);
			if (!$v && is_numeric($raw) && function_exists('wp_get_attachment_url')) {
				$v = self::card_video_url(wp_get_attachment_url((int)$raw));
			}
			return $v ?: '';
		};
		$out = array();
		$main = $meta_url(get_post_meta($id, 'featured_video', true));
		if ($main) {
			$title = get_post_meta($id, 'featured_video_title', true);
			$out[] = array('index' => 1, 'title' => is_string($title) && $title !== '' ? $title : '第1集', 'url' => $main);
		}
		$eps = get_post_meta($id, 'featured_video_episode', true);
		if (is_string($eps) && $eps !== '') {
			$decoded = json_decode($eps, true);
			$eps = is_array($decoded) ? $decoded : maybe_unserialize($eps);
		}
		if (is_array($eps)) {
			$i = count($out);
			foreach ($eps as $ep) {
				if (!is_array($ep)) continue;
				$u = $meta_url($ep['url'] ?? '');
				if (!$u) continue;
				$i++;
				$t = isset($ep['title']) && is_string($ep['title']) && $ep['title'] !== '' ? $ep['title'] : ('第' . $i . '集');
				$out[] = array('index' => $i, 'title' => $t, 'url' => $u);
			}
		}
		/* 只有 featured_video_episode、没有 featured_video 的连续剧也返回剧集 */
		return count($out) > 1 ? $out : array();
	}

	/**
	 * 视频地址规范化：必须是 http:// 或 https:// 开头，否则视为无效（返回 ''）。
	 * meta 值可能是数组（部分子比版本把视频信息存成结构化数组）：
	 * 先取 url/src 类键，跳过 poster/cover/thumb 这类封面键，再退回逐值扫描。
	 */
	private static function card_video_url($raw) {
		if (is_array($raw)) {
			$skip = array('poster', 'cover', 'thumb', 'thumbnail', 'img', 'image', 'pic');
			foreach ($raw as $k => $v) {
				if (is_string($k) && in_array(strtolower($k), $skip, true)) continue;
				$u = self::card_video_url($v);
				if ($u) return $u;
			}
			return '';
		}
		if (!is_string($raw)) return '';
		$u = trim($raw);
		return preg_match('/^https?:\/\//i', $u) ? $u : '';
	}

	/* ================================================================ 3. 圈子板块配置 */

	/** 模块开关：options 里没有这个键 = 用户没配过 = 默认开启 */
	private static function mod_state(array $o, $key) {
		if (!array_key_exists($key, $o)) return 1;
		return empty($o[$key]) ? 0 : 1;
	}

	/** 首页模块顺序 DIY：公告条 / 频道条 / 轮播图，按后台 sortable 顺序返回（未配置用默认顺序） */
	private static function home_modules_payload(array $o) {
		$allow = array('notice', 'channels', 'banner');
		$order = function_exists('mcp_sortable_enabled') ? mcp_sortable_enabled($o['home_modules'] ?? null, $allow, array('notice', 'channels', 'banner')) : $allow;
		$out = array();
		foreach ($order as $k) {
			if (in_array($k, $allow, true) && !in_array($k, $out, true)) $out[] = $k;
		}
		return $out ? $out : array('notice', 'channels', 'banner');
	}

	/** 底部导航 DIY：顺序 + 显示 + 自定义名称（后台 sortable / fieldset 配置） */
	private static function bottom_tabs_payload(array $o) {
		$def   = array('home' => '首页', 'shop' => '商城', 'message' => '消息', 'me' => '我的', 'forum' => '论坛');
		$order = function_exists('mcp_sortable_enabled') ? mcp_sortable_enabled($o['bottom_tabs'] ?? null, array_keys($def), array('home', 'shop', 'message', 'me')) : array('home', 'shop', 'message', 'me');
		$labels = isset($o['bottom_tab_labels']) && is_array($o['bottom_tab_labels']) ? $o['bottom_tab_labels'] : array();
		$out   = array();
		foreach ($order as $k) {
			$k = (string)$k;
			if (!isset($def[$k])) continue;
			$label = isset($labels[$k]) && is_string($labels[$k]) ? trim($labels[$k]) : '';
			$out[] = array('key' => $k, 'label' => $label !== '' ? $label : $def[$k]);
		}
		if (count($out) < 2) {
			$out = array();
			foreach (array('home', 'shop', 'message', 'me') as $k) $out[] = array('key' => $k, 'label' => $def[$k]);
		}
		return $out;
	}

	/**
	 * 统一账号能力对象：把主题后台「注册登录 / 绑定设置 / 第三方登录」的开关
	 * 归一成 App 可直接读取的 account 配置；App 只按此对象显示入口，不写死按钮。
	 */
	public static function account_capabilities() {
		$pz = function ($k, $d = null) {
			return function_exists('_pz') ? _pz($k, $d) : $d;
		};
		$closeSign   = (bool)$pz('close_sign', false);
		$closeSignin = (bool)$pz('close_signin', false);
		$closeSignup = (bool)$pz('close_signup', false);
		$wpRegister  = (bool)get_option('users_can_register');
		$invite      = (string)$pz('invit_code_s', 'close');
		if (!in_array($invite, array('close', 'open', 'must'), true)) $invite = 'close';
		$captchaType = (string)$pz('captch_type', 'email');
		if (!in_array($captchaType, array('email', 'phone'), true)) $captchaType = 'email';
		$nopassType  = (string)$pz('user_signin_nopas_type', 'email');
		if (!in_array($nopassType, array('email', 'phone'), true)) $nopassType = 'email';
		$nopassActive = (string)$pz('user_signin_nopas_active', 'nopas');
		$resetType   = (string)$pz('user_repas_captch_type', 'email');
		if (!in_array($resetType, array('email', 'phone'), true)) $resetType = 'email';
		$signinNopass = (bool)$pz('user_signin_nopas_s', false);
		$signinPhone  = (bool)$pz('user_signin_phone_s', false);
		$signupCaptcha = (bool)$pz('user_signup_captch', false);
		$signupNoRepass = (bool)$pz('user_signup_no_repas', true);
		$signupVerify = (bool)$pz('user_signup_verification_s', false);
		$verifyType   = (string)$pz('user_verification_type', 'slider');
		$agreement    = (bool)$pz('user_agreement_s', false) || (bool)$pz('user_privacy_s', false);
		$agreementCheck = (bool)$pz('user_agreement_check', false);

		$bind = $pz('user_bind_option', array());
		$bind = is_array($bind) ? $bind : array();
		/* 主题 email_set_captch 默认 true；bind_phone 默认 false */
		$bindPhone   = !empty($bind['bind_phone']);
		$emailCaptch = !array_key_exists('email_set_captch', $bind) ? true : !empty($bind['email_set_captch']);
		$mandatoryBind = (string)($bind['mandatory_bind'] ?? 'close');
		$bindReminder  = (string)($bind['bind_reminder'] ?? 'close');

		/* OAuth：按主题实际可用的登录地址判断已启用渠道；zib_get_social_type_data 决定全集 */
		$supported = array();
		if (function_exists('zib_get_social_type_data')) {
			$data = zib_get_social_type_data();
			if (is_array($data)) $supported = array_values(array_filter(array_keys($data), 'is_string'));
		}
		if (!$supported) {
			$supported = array('qq','weixin','weixingzh','weibo','douyin','gitee','baidu','alipay','dingtalk','huawei','xiaomi','github','google','microsoft','facebook','twitter','apple');
		}
		$oauth = array();
		foreach ($supported as $type) {
			$on = false;
			if (function_exists('zib_get_oauth_login_url')) {
				$on = (bool)zib_get_oauth_login_url($type, home_url('/'));
			} elseif (function_exists('_pz')) {
				$on = (bool)_pz('oauth_' . $type . '_s', false);
			}
			if ($on) $oauth[] = $type;
		}

		return array(
			'closeSign'        => $closeSign,
			'closeSignin'      => $closeSignin,
			'closeSignup'      => $closeSignup,
			'wpRegisterOpen'   => $wpRegister,
			'signupOpen'       => (!$closeSign && !$closeSignup && $wpRegister),
			'passwordLoginOpen' => (!$closeSign && !$closeSignin),
			'nopassLoginOpen'  => (!$closeSign && $signinNopass),
			'signinPhone'      => $signinPhone,
			'signinVerify'     => ($verifyType !== '' && $verifyType !== 'null'),
			'signinVerifyType' => $verifyType,
			'vipEnabled'       => (function_exists('_pz') && (_pz('pay_user_vip_1_s', true) || _pz('pay_user_vip_2_s', true))),
			'incomeEnabled'    => (function_exists('_pz') && (bool)_pz('pay_income_s', false)),
			'rebateEnabled'    => (function_exists('_pz') && (bool)_pz('pay_rebate_s', false)),
			'signupType'       => (string)$pz('user_sign_type', 'modal'),
			'inviteCode'       => $invite,
			'inviteRequired'   => ($invite === 'must'),
			'signupCaptcha'    => $signupCaptcha,
			'signupCaptchaType' => $captchaType,
			'signupNoRepass'   => $signupNoRepass,
			'signupVerify'     => $signupVerify,
			'signupVerifyType' => $verifyType,
			'captchaType'      => $captchaType,
			'signinNopass'     => $signinNopass,
			'signinNopassType' => $nopassType,
			'signinNopassActive' => $nopassActive,
			'resetCaptchaType' => $resetType,
			'agreement'        => $agreement,
			'agreementCheck'   => $agreementCheck,
			'bindPhone'        => $bindPhone,
			'emailCaptch'      => $emailCaptch,
			'mandatoryBind'    => $mandatoryBind,
			'bindReminder'     => $bindReminder,
			'oauth'            => $oauth,
			'oauthSupported'   => $supported,
		);
	}

	/**
	 * 首屏/设置配置：H5（window.MCM_BOOT_CFG）与原生 get_circles 接口共用同一份实现。
	 * 只包含公开配置 —— 不含 nonce、不含管理员数据（get_circles 是 nopriv 接口）。
	 */
	public static function boot_config($o = null) {
		if (!is_array($o)) $o = mcp_get_opt();
		/* 从子比主题取配色与圆角，与 MCP_Frontend::theme_vars_css() 的口径一致 */
		$themeBrand = '#f04494';
		if (function_exists('_pz')) {
			$c = ltrim((string)_pz('theme_skin_custom'), '#');
			if (preg_match('/^[0-9a-fA-F]{6}$/', $c)) $themeBrand = '#' . $c;
		}
		$themeRadius = function_exists('_pz') ? (int)_pz('theme_main_radius', 8) : 8;
		$appTokens   = function_exists('mcp_app_tokens') ? mcp_app_tokens($o) : array('fontScale' => 100, 'density' => 'normal', 'cardStyle' => 'flat');
		return array(
			'channels' => self::channels_payload($o),
			'per_page' => intval($o['per_page'] ?? 10),
			'homeTabsOn'  => (bool)($o['home_tabs'] ?? 1),
			'pullRefresh' => (bool)($o['pull_refresh'] ?? 1),
			'shopNav'  => self::shop_nav_payload($o),
			'shopSlides' => ($o['shop_banner_on'] ?? 1) ? self::shop_slides_payload($o) : array(),
			/* 外观 / DIY：
			   配色、圆角、明暗全部取自子比主题（网站与 App 必须同一套视觉），
			   插件只补充子比没有的品牌名。density/layout/coverRatio 是 H5 CSS 维度，
			   已随 H5 旧后台字段一起收口，不再下发。 */
			'theme' => array(
				'brandName' => (string)($o['brand_name'] ?? '') ?: get_bloginfo('name'),
				'brand'     => $themeBrand,
				'radius'    => $themeRadius,
				/* 全局设计令牌 DIY（预设 / 单项设置 / JSON 导入统一由 mcp_app_tokens() 解析） */
				'fontScale' => $appTokens['fontScale'],
				'density'   => $appTokens['density'],
				'cardStyle' => $appTokens['cardStyle'],
			),
			/* 客户基础信息：关于页、版权、联系方式等，全部来自后台配置 */
			'org' => array(
				'name'       => (string)($o['org_name'] ?? '') ?: get_bloginfo('name'),
				'company'    => (string)($o['org_company'] ?? ''),
				'contact'    => (string)($o['org_contact'] ?? ''),
				'privacyUrl' => (string)($o['org_privacy_url'] ?? ''),
				'agreementUrl' => (string)($o['org_agreement_url'] ?? ''),
				'copyright'  => (string)($o['org_copyright'] ?? '') ?: ('© ' . date('Y') . ' ' . get_bloginfo('name')),
				'icp'        => (string)($o['org_icp'] ?? ''),
			),
			'isLogin'  => is_user_logged_in(),
			'account'  => self::account_capabilities(),
		);
	}

	public static function get_circles() {
		self::$t0 = microtime(true);
		$o = mcp_get_opt();

		/* 配置缓存：对所有用户生效（板块/标签/公告/频道都是站点级配置，与登录态无关）。
		   原先只缓存游客，导致登录用户每次都要重查全部分类+版块+商城分类，
		   实测线上要 5 秒 —— 移动端等不到就报「网络异常」。
		   个性化字段（isLogin / cartNonce / postUrl）在命中缓存后单独补上。 */
		$ck = 'mcp_circles_cfg_v2';
		if (!empty($o['cache_on'])) {
			$hit = get_transient($ck);
			/* 旧缓存可能仍是收口前的结构（带 gap/lazy/profileTpl、mods 含 7 个键）：
			   缓存键升到 v2，升级后不再命中旧结构。结构校验只检查当前确实下发的字段。 */
			if (is_array($hit) && isset($hit['theme'], $hit['theme']['fontScale'], $hit['mods'], $hit['org'], $hit['account'], $hit['per_page'], $hit['channels'], $hit['homeTabsOn'], $hit['shopSorts'], $hit['profileEntries'], $hit['profileEntryOrder'], $hit['profileEntryCols'], $hit['profileEntryLabels'], $hit['readerBlocks'], $hit['publishDefaultType'], $hit['publishDefaultCat'], $hit['homeColumns'], $hit['homeStyle'], $hit['coverRatio'], $hit['bottomBadgeOn'], $hit['messageTabBadgesOn'], $hit['shopCardFields'], $hit['shopModules'], $hit['shopDetailBlocks'], $hit['shopColumns'], $hit['shopCardRatio'], $hit['publishFields'], $hit['messageTabs'], $hit['messageTabOrder'], $hit['searchFilters'], $hit['searchFilterOrder'], $hit['searchDefaultFilter'], $hit['bannerAutoplay'], $hit['bannerDots'], $hit['bannerRatio'], $hit['forumBlocks'], $hit['forumStyle'], $hit['noteCardFields'], $hit['readerActions'], $hit['postRewards'], $hit['commentImages'], $hit['profileTabs'], $hit['profileTabOrder'], $hit['profileDefaultTab'], $hit['commentDefaultSort'], $hit['authorBlocks'], $hit['searchHistory'], $hit['searchHot'], $hit['emptyTextHome'], $hit['medalsEnabled'], $hit['emptyTextMsg'], $hit['textSearchPlaceholder'], $hit['textCommentPlaceholder'], $hit['profileHeaderBlocks'], $hit['lostPassUrl'], $hit['oauth'], $hit['bottomTabs'], $hit['bottomTabText'], $hit['homeModules'])) {
				self::$cache_hit = true;
				// 覆盖实时字段，保证登录态与 nonce 正确
				$hit['isLogin']   = is_user_logged_in();
				$hit['cartNonce'] = is_user_logged_in() ? wp_create_nonce('cart_add') : '';
				$hit['postUrl']   = (is_user_logged_in() && self::can_contribute()) ? $hit['postUrl'] : '';
				self::ok($hit);
				return;
			}
			if (is_array($hit)) delete_transient($ck);
			$GLOBALS['__mcp_circles_need_cache'] = true;
		} else {
			$GLOBALS['__mcp_circles_need_cache'] = false;
		}

		/* 板块：自动从子比真实分类/论坛版块生成（无需手工配置，装上即有内容）
		   后台 boards 配置用于「改名 / 换图标 / 排序 / 隐藏 / 外链」，按 src+tid 覆盖同名项。 */
		$boards = array();
		$overrides = array();
		foreach ((array)$o['boards'] as $b) {
			if (empty($b['on'])) continue;
			$key = $b['src'] . '_' . intval($b['tid'] ?? 0);
			$overrides[$key] = $b;
		}

		// ① 文章分类 → 板块（tax = 分类 term_id）
		if (taxonomy_exists('category')) {
			$terms = get_terms(array('taxonomy' => 'category', 'hide_empty' => false, 'number' => 30));
			if (!is_wp_error($terms)) {
				foreach ($terms as $t) {
					$key = 'cat_' . intval($t->term_id);
					$ov  = isset($overrides[$key]) ? $overrides[$key] : null;
					$url = get_term_link($t);
					if (is_wp_error($url) || !$url) continue;
					$boards[] = array(
						'id'    => 'cat_' . intval($t->term_id),
						'name'  => $ov && !empty($ov['name']) ? $ov['name'] : $t->name,
						'icon'  => $ov && !empty($ov['icon']) ? $ov['icon'] : 'grid',
						'url'   => $url,
						'src'   => 'cat',
						'tax'   => intval($t->term_id),
						'cat_id'=> intval($t->term_id),
						'sort'  => $ov ? intval($ov['sort'] ?? 0) : 0,
						'count' => intval($t->count),
					);
					unset($overrides[$key]);
				}
			}
		}

		/* ①-B 从 forum_post 的 plate_id 反查版块（更可靠）。
		   【为什么需要】原来只查 post_type=plate 的帖子，
		   一旦该类型未注册 / permalink 为空 / get_posts 拿不到，
		   论坛版块就一个都不生成 —— App 论坛页的「版块」栏目就是空的。
		   这里直接从现有论坛帖的 plate_id 聚合，只要帖子里用过这个版块就能列出来。 */
		global $wpdb;
		$plateAgg = $wpdb->get_results(
			"SELECT pm.meta_value AS plate_id, COUNT(*) AS cnt
			   FROM {$wpdb->postmeta} pm
			   INNER JOIN {$wpdb->posts} p ON p.ID = pm.post_id
			  WHERE pm.meta_key = 'plate_id' AND p.post_type = 'forum_post' AND p.post_status = 'publish'
			  GROUP BY pm.meta_value
			  ORDER BY cnt DESC
			  LIMIT 60"
		);
		if ($plateAgg) {
			foreach ($plateAgg as $row) {
				$pid = intval($row->plate_id);
				if (!$pid) continue;
				$key = 'forum_' . $pid;
				$ov  = isset($overrides[$key]) ? $overrides[$key] : null;
				$title = get_the_title($pid);
				if (!$title) $title = '版块 ' . $pid;
				$boards[] = array(
					'id'    => $key,
					'name'  => $ov && !empty($ov['name']) ? $ov['name'] : $title,
					'icon'  => $ov && !empty($ov['icon']) ? $ov['icon'] : 'chat',
					'url'   => get_permalink($pid) ?: '',
					'src'   => 'forum',
					'tax'   => $pid,
					'cat_id'=> 0,
					'sort'  => $ov ? intval($ov['sort'] ?? 0) : 0,
					'count' => intval($row->cnt),
				);
				unset($overrides[$key]);
			}
		}

		// ② 子比论坛版块 → 板块（post_type=plate，tax = plate_id meta）
		if (post_type_exists('plate')) {
			$plates = get_posts(array('post_type' => 'plate', 'posts_per_page' => 20, 'post_status' => 'publish', 'orderby' => 'menu_order'));
			foreach ($plates as $pl) {
				$key = 'forum_' . intval($pl->ID);
				$ov  = isset($overrides[$key]) ? $overrides[$key] : null;
				$url = get_permalink($pl) ?: '';
				if (!$url) continue;
				$boards[] = array(
					'id'    => 'forum_' . intval($pl->ID),
					'name'  => $ov && !empty($ov['name']) ? $ov['name'] : $pl->post_title,
					'icon'  => $ov && !empty($ov['icon']) ? $ov['icon'] : 'chat',
					'url'   => $url,
					'src'   => 'forum',
					'tax'   => intval($pl->ID),
					'cat_id'=> 0,
					'sort'  => $ov ? intval($ov['sort'] ?? 0) : 0,
					/* 原来写死 0 → 排序永远垫底 → 被总数上限截断，App 里看不到任何论坛版块。
					   现在取该版块下 forum_post 的真实数量。 */
					'count' => (int)($pl->count ?? 0),
				);
				unset($overrides[$key]);
			}
		}

		// ③ 商城分类 → 板块（tax = shop_cat term_id）
		if (taxonomy_exists('shop_cat')) {
			$sterms = get_terms(array('taxonomy' => 'shop_cat', 'hide_empty' => false, 'number' => 20));
			if (!is_wp_error($sterms)) {
				foreach ($sterms as $t) {
					$key = 'shop_' . intval($t->term_id);
					$ov  = isset($overrides[$key]) ? $overrides[$key] : null;
					$url = get_term_link($t);
					if (is_wp_error($url) || !$url) continue;
					$boards[] = array(
						'id'    => 'shop_' . intval($t->term_id),
						'name'  => $ov && !empty($ov['name']) ? $ov['name'] : $t->name,
						'icon'  => $ov && !empty($ov['icon']) ? $ov['icon'] : 'shop',
						'url'   => $url,
						'src'   => 'shop',
						'tax'   => intval($t->term_id),
						'cat_id'=> 0,
						'sort'  => $ov ? intval($ov['sort'] ?? 0) : 0,
						'count' => intval($t->count),
					);
					unset($overrides[$key]);
				}
			}
		}

		// ④ 后台额外配置的页面/外链板块
		foreach ($overrides as $key => $b) {
			$url = '';
			if ($b['src'] === 'page' && !empty($b['tid']))      $url = get_permalink($b['tid']) ?: '';
			elseif ($b['src'] === 'forum' && !empty($b['tid'])) $url = get_permalink($b['tid']) ?: '';
			elseif ($b['src'] === 'url')                        $url = $b['url'];
			elseif (in_array($b['src'], array('cat', 'shop'), true) && !empty($b['tid'])) {
				$t = get_term($b['tid']);
				if (!is_wp_error($t) && $t) $url = get_term_link($t);
			}
			if (!$url) continue;
			$boards[] = array(
				'id'    => $key,
				'name'  => $b['name'],
				'icon'  => $b['icon'],
				'url'   => $url,
				'src'   => $b['src'],
				'tax'   => intval($b['tid'] ?? 0),
				'cat_id'=> ($b['src'] === 'cat' && !empty($b['tid'])) ? intval($b['tid']) : 0,
				'sort'  => intval($b['sort'] ?? 0),
				'count' => 0,
			);
		}

		// 排序：后台指定的排前面，其余按文章数降序
		usort($boards, function ($a, $b) {
			if ($a['sort'] !== $b['sort']) return $a['sort'] - $b['sort'];
			return $b['count'] - $a['count'];
		});
		/* 【重要】按类型分别限额，不能一刀切总数。
		   旧实现：合并后取前 24 个 —— 文章分类通常几十个且都有内容，
		   直接把名额占满，论坛版块（count 常为 0）永远挤不进来，
		   App 里就表现为「后台设了一堆版块，App 一个都没有」。 */
		$bySrc = array('forum' => array(), 'cat' => array(), 'shop' => array());
		foreach ($boards as $b) {
			$src = isset($b['src']) ? $b['src'] : 'cat';
			if (!isset($bySrc[$src])) $bySrc[$src] = array();
			/* 同类内部：有内容的排前面 */
			if (intval($b['count'] ?? 0) > 0) {
				array_unshift($bySrc[$src], $b);
			} else {
				$bySrc[$src][] = $b;
			}
		}
		/* 去重：同一个版块可能同时被「plate_id 聚合」和「post_type=plate」两次加入 */
		$seenId = array();
		$dedup = array();
		foreach ($boards as $b) {
			$bid = isset($b['id']) ? (string)$b['id'] : '';
			if ($bid !== '' && isset($seenId[$bid])) continue;
			if ($bid !== '') $seenId[$bid] = 1;
			$dedup[] = $b;
		}
		$boards = $dedup;

		$boards2 = array();
		foreach (array('forum', 'cat', 'shop') as $src) {
			if (empty($bySrc[$src])) continue;
			/* 每类最多 30 个，够用又不会把页面撑爆 */
			$boards2 = array_merge($boards2, array_slice($bySrc[$src], 0, 30));
		}
		$boards = $boards2;

		// 公告（后台开关 + 内容）
		$notice = null;
		if (!empty($o['notice_on']) && !empty($o['notice_content'])) {
			$notice = array('text' => wp_strip_all_tags($o['notice_content']), 'url' => $o['notice_url'] ?: '');
		}

		// 首页顶部标签：优先「首页频道（DIY）」repeater；留空则走旧的 5 开关（向后兼容）
		$homeTabs = array();
		$diyTabs  = isset($o['home_channels']) && is_array($o['home_channels']) ? $o['home_channels'] : array();
		if ($diyTabs) {
			$rows = array();
			foreach ($diyTabs as $row) {
				if (!is_array($row) || empty($row['on'])) continue;
				$row['sort'] = intval($row['sort'] ?? 0);
				$rows[] = $row;
			}
			usort($rows, function ($a, $b) { return $a['sort'] - $b['sort']; });
			$i = 0;
			foreach ($rows as $row) {
				$name = trim((string)($row['name'] ?? ''));
				if ($name === '') continue;
				$type = (string)($row['type'] ?? 'post');
				$tax  = '';
				if ($type === 'cat') {
					$type = 'post';
					$tax  = preg_replace('/[^0-9]/', '', (string)($row['cat_id'] ?? ''));
					if ($tax === '') continue;
				} elseif ($type === 'follow') {
					$tax  = 'follow';
					$type = 'post';
				}
				$i++;
				$homeTabs[] = array(
					'id'   => 'c_' . $i,
					'name' => $name,
					'type' => $type,
					'tax'  => $tax,
				);
			}
		}
		if (!$homeTabs) {
			foreach (array('all' => '全部', 'post' => '文章', 'pay' => '付费', 'shop' => '商城', 'forum' => '论坛') as $k => $l) {
				if (!empty($o['home_page_tabs'][$k])) {
					$homeTabs[] = array('id' => $k, 'name' => $l, 'type' => $k, 'tax' => '');
				}
			}
		}

		// 底部 Tab + 自定义 Tab（含排序）
		$tabs = array();
		$defTabs = (array)$o['tabs'];
		usort($defTabs, function ($a, $b) { return intval($a['sort'] ?? 0) - intval($b['sort'] ?? 0); });
		foreach ($defTabs as $t) if ($t['on']) $tabs[] = array('id' => $t['id'], 'name' => $t['name'], 'icon' => $t['icon']);
		$cTabs = (array)$o['custom_tabs'];
		usort($cTabs, function ($a, $b) { return intval($a['sort'] ?? 0) - intval($b['sort'] ?? 0); });
		foreach ($cTabs as $t) {
			if (empty($t['on'])) continue;
			$url = $t['url'] ?: (!empty($t['page_id']) ? (get_permalink($t['page_id']) ?: '') : '');
			if (!$url) continue;
			$tabs[] = array('id' => 'c' . substr(md5($url), 0, 8), 'name' => $t['name'], 'icon' => $t['icon'], 'url' => $url);
		}
		$tabs = array_slice($tabs, 0, intval($o['max_tabs']));

		// 发布权限（子比原生判断：有权限才返回 URL，无权限 postUrl 为空 → 前端隐藏加号）
		$postUrl = '';
		if (is_user_logged_in()) {
			$postUrl = $o['post_contribute'] ?: (function_exists('zib_get_new_post_url') ? zib_get_new_post_url() : '');
			if (!self::can_contribute()) $postUrl = ''; // 无投稿权限 → 前端隐藏加号
		}

		// ---- App 协议扩展：轮播 + 圈子网格（面板继续读 boards/tabs/notice 等原键，互不影响）----
		/* 三类板块互不混淆：主页=文章分类(cat)、论坛=版块(forum)、商城=商品分类(shop)。
		   id 用稳定值（cat_<term_id> / forum_<ID> / shop_<term_id>），不再用会错位的序号。 */
		$palette = array('#4aa3f0', '#9b6ef3', '#ff8a3d', '#3ecf6f', '#ff5722', '#fb2c53');
		$circles = array();
		$groups  = array('post' => array(), 'forum' => array(), 'shop' => array());
		$bi = 0;
		foreach ($boards as $b) {
			$kind = 'post';
			if (($b['src'] ?? '') === 'forum') $kind = 'forum';
			elseif (($b['src'] ?? '') === 'shop') $kind = 'shop';
			$stableId = isset($b['id']) ? $b['id'] : ('cat_' . intval($b['cat_id'] ?? 0));
			$one = array(
				'id'     => $stableId,
				'name'   => $b['name'],
				'desc'   => '',
				'icon'   => $b['icon'],
				'color'  => isset($b['color']) ? $b['color'] : $palette[$bi % count($palette)],
				'url'    => $b['url'],
				'src'    => $b['src'] ?? 'cat',
				'tax'    => intval($b['tax'] ?? $b['cat_id'] ?? 0),
				'cat_id' => isset($b['cat_id']) ? intval($b['cat_id']) : 0,
				'kind'   => $kind,
				/* 版块统计：热度 / 话题数 / 参与头像 / 子分类。
				   每项都是一次 WP_Query，板块多了（现在最多 90 个）会明显拖慢接口，
				   所以只给前 15 个板块算，其余给空值（前端本来就会优雅降级）。 */
				'heat'    => $bi < 15 ? self::board_stat($kind, intval($b['tax'] ?? $b['cat_id'] ?? 0), $b['src'] ?? 'cat', 'heat') : 0,
				'topics'  => $bi < 15 ? self::board_stat($kind, intval($b['tax'] ?? $b['cat_id'] ?? 0), $b['src'] ?? 'cat', 'topics') : 0,
				'avatars' => $bi < 15 ? self::board_stat($kind, intval($b['tax'] ?? $b['cat_id'] ?? 0), $b['src'] ?? 'cat', 'avatars') : array(),
				'subs'    => $bi < 15 ? self::board_stat($kind, intval($b['tax'] ?? $b['cat_id'] ?? 0), $b['src'] ?? 'cat', 'subs') : array(),
			);
			$circles[] = $one;
			$groups[$kind][] = $one;
			$bi++;
		}
		/* 首页轮播：只在后台配了图才下发。
		   【旧实现的问题】无论有没有配图都塞一条 img='' 的公告进去，
		   前端遇到空 img 就渲染一个渐变色块 —— 用户看到的是「轮播图加载不出来」。
		   现在：没配图 → banner 为空 → 前端不渲染轮播区。 */
		$banner = array();
		if (!empty($o['home_banner_on']) && !empty($o['home_slides']) && is_array($o['home_slides'])) {
			foreach ($o['home_slides'] as $sl) {
				if (!is_array($sl)) continue;
				$img = isset($sl['img']) ? $sl['img'] : '';
				if (is_array($img)) $img = isset($img['url']) ? $img['url'] : '';
				if (!$img) continue;   /* 没图的行不下发 */
				$banner[] = array(
					'img'  => self::bust_img((string)$img, $sl),
					'text' => (string)($sl['text'] ?? ''),
					'url'  => (string)($sl['url'] ?? ''),
				);
			}
		}

		/* 设置配置与 H5 首屏（window.MCM_BOOT_CFG）同源，原生 App 直接读接口即可拿到。 */
		$cfg = self::boot_config($o);
		$payload = array(
			'tabs'        => $tabs,
			'boards'      => $boards,
			'notice'      => $notice,
			'banner'      => $banner,
			'circles'     => $circles,          // 合并列表（向后兼容）
			'channels'    => $cfg['channels'],  // DIY 频道：前端据此渲染底部 Tab 与页面
			'shopSlides'  => $cfg['shopSlides'],
			'shopNav'     => $cfg['shopNav'],
			'shopBannerOn'=> (bool)($o['shop_banner_on'] ?? 1),
			'circleGroups'=> $groups,           // 分组：post / forum / shop 互不混淆
			'homeTabs'    => $homeTabs,
			'homeTabsOn'  => $cfg['homeTabsOn'],
			'homeColumns' => ((int)($o['home_columns'] ?? 2) === 1) ? 1 : 2,
			'homeStyle' => in_array(($o['home_style'] ?? 'waterfall'), array('waterfall', 'moment'), true) ? $o['home_style'] : 'waterfall',
			'coverRatio'  => in_array(($o['cover_ratio'] ?? 'auto'), array('auto','1x1','4x3','16x9'), true) ? $o['cover_ratio'] : 'auto',
			'bottomBadgeOn' => (!isset($o['bottom_badge_on'])) ? true : !empty($o['bottom_badge_on']),
			'messageTabBadgesOn' => (!isset($o['message_tab_badges_on'])) ? true : !empty($o['message_tab_badges_on']),
			/* 商城排序栏 DIY：只下发开启的排序 key（综合对应空串） */
			'shopSorts'   => (function () use ($o) {
				$map = array('all' => '', 'date' => 'date', 'views' => 'views', 'sales_volume' => 'sales_volume', 'favorite_count' => 'favorite_count', 'score' => 'score');
				$out = array();
				$cfg = isset($o['shop_sorts']) && is_array($o['shop_sorts']) ? $o['shop_sorts'] : array();
				foreach ($map as $k => $v) {
					if (!array_key_exists($k, $cfg) || !empty($cfg[$k])) $out[] = $v;
				}
				return $out;
			})(),
			/* 「我的」页入口 DIY：只下发开启的入口 key */
			'profileEntries' => (function () use ($o) {
				$out = array();
				$cfg = isset($o['profile_entries']) && is_array($o['profile_entries']) ? $o['profile_entries'] : array();
				foreach (array('wallet','orders','cart','address','drafts','rewards','checkin','settings') as $k) {
					if (!array_key_exists($k, $cfg) || !empty($cfg[$k])) $out[] = $k;
				}
				$mcp = function_exists('mcp_sortable_enabled') ? mcp_sortable_enabled($o['profile_entry_order'] ?? null, array('wallet','orders','cart','address','drafts','rewards','checkin','settings'), array('wallet','orders','cart','address','drafts','rewards','checkin','settings')) : array('wallet','orders','cart','address','drafts','rewards','checkin','settings');
				$out = array_values(array_intersect($mcp, $out));
				return $out;
			})(),
			/* 「我的」页入口 DIY：顺序 / 每行个数 / 是否显示文字 */
			'profileEntryOrder' => (function () use ($o) {
				$allow = array('wallet','orders','cart','address','drafts','rewards','checkin','settings');
				$order = function_exists('mcp_sortable_enabled') ? mcp_sortable_enabled($o['profile_entry_order'] ?? null, $allow, $allow) : $allow;
				$out = array();
				foreach ($order as $k) { if (in_array($k, $allow, true) && !in_array($k, $out, true)) $out[] = $k; }
				return $out;
			})(),
			'profileEntryCols'   => in_array((int)($o['profile_entry_cols'] ?? 4), array(3, 4, 5), true) ? (int)($o['profile_entry_cols'] ?? 4) : 4,
			'profileEntryLabels' => !isset($o['profile_entry_labels']) || !empty($o['profile_entry_labels']),
			/* 发布页默认类型 DIY */
			'publishDefaultType' => (string)($o['publish_default_type'] ?? ''),
			'publishDefaultCat'  => (string)($o['publish_default_cat'] ?? ''),
			/* 帖子详情页区块顺序 DIY（sortable 保存顺序；旧版 fieldset 键值对兼容） */
			'readerBlocks' => (function () use ($o) {
				$allow = array('author','meta','tags','related','comments');
				$def   = array('author','meta','tags','comments');
				$cfg   = isset($o['reader_blocks']) && is_array($o['reader_blocks']) ? $o['reader_blocks'] : array();
				if (!$cfg) return $def;
				$out = array();
				foreach ($cfg as $k => $v) {
					if (is_int($k)) { if (is_string($v) && in_array($v, $allow, true)) $out[] = $v; }
					elseif (!empty($v) && in_array($k, $allow, true)) $out[] = $k;
				}
				return array_values(array_unique($out));
			})(),
			'readerRelatedSource' => in_array(($o['reader_related_source'] ?? 'same'), array('same','latest','views'), true) ? ($o['reader_related_source'] ?? 'same') : 'same',
			/* 商城页模块顺序 DIY：搜索条 / 轮播图 / 金刚区 / 排序栏 */
			'shopModules' => (function () use ($o) {
				$allow = array('search', 'banner', 'nav', 'sort');
				$order = function_exists('mcp_sortable_enabled') ? mcp_sortable_enabled($o['shop_modules'] ?? null, $allow, $allow) : $allow;
				$out = array();
				foreach ($order as $k) { if (in_array($k, $allow, true) && !in_array($k, $out, true)) $out[] = $k; }
				return $out ? $out : $allow;
			})(),
			/* 商品卡片字段 DIY */
			'shopCardFields' => (function () use ($o) {
				$out = array();
				$cfg = isset($o['shop_card_fields']) && is_array($o['shop_card_fields']) ? $o['shop_card_fields'] : array();
				foreach (array('sales','category','badge') as $k) {
					if (!array_key_exists($k, $cfg) || !empty($cfg[$k])) $out[] = $k;
				}
				return $out;
			})(),
			/* 商城列表列数 DIY */
			'shopColumns' => ((int)($o['shop_columns'] ?? 2) === 1) ? 1 : 2,
			'shopCardRatio' => in_array(($o['shop_card_ratio'] ?? 'auto'), array('auto','1x1','4x3','16x9'), true) ? $o['shop_card_ratio'] : 'auto',
			/* 商品详情页区块 DIY */
			'shopDetailBlocks' => (function () use ($o) {
				$out = array();
				$cfg = isset($o['shop_detail_blocks']) && is_array($o['shop_detail_blocks']) ? $o['shop_detail_blocks'] : array();
				foreach (array('gallery','origin','sales','stock','specs','content','buybar') as $k) {
					if (!array_key_exists($k, $cfg) || !empty($cfg[$k])) $out[] = $k;
				}
				return $out;
			})(),
			/* 发布页字段 DIY */
			'publishFields' => (function () use ($o) {
				$out = array();
				$cfg = isset($o['publish_fields']) && is_array($o['publish_fields']) ? $o['publish_fields'] : array();
				foreach (array('topics','tags','bbs','vote','desc','hide','pay','shop') as $k) {
					if (!array_key_exists($k, $cfg) || !empty($cfg[$k])) $out[] = $k;
				}
				return $out;
			})(),
			/* 消息页分类入口顺序 DIY */
			'messageTabOrder' => (function () use ($o) {
				$allow = array('posts', 'like', 'system', 'private');
				$order = function_exists('mcp_sortable_enabled') ? mcp_sortable_enabled($o['message_tab_order'] ?? null, $allow, $allow) : $allow;
				$out = array();
				foreach ($order as $k) { if (in_array($k, $allow, true) && !in_array($k, $out, true)) $out[] = $k; }
				return $out ? $out : $allow;
			})(),
			/* 消息页分类入口 DIY */
			'messageTabs' => array('news','posts','like','private','system'),
			/* 搜索页筛选 DIY */
			'searchFilters' => (function () use ($o) {
				$out = array();
				$cfg = isset($o['search_filters']) && is_array($o['search_filters']) ? $o['search_filters'] : array();
				foreach (array('all','article','video','goods') as $k) {
					if (!array_key_exists($k, $cfg) || !empty($cfg[$k])) $out[] = $k;
				}
				$mcp = function_exists('mcp_sortable_enabled') ? mcp_sortable_enabled($o['search_filter_order'] ?? null, array('all','article','video','goods'), array('all','article','video','goods')) : array('all','article','video','goods');
				$out = array_values(array_intersect($mcp, $out));
				// 旧站点未保存 video 筛选：默认补上（不隐藏）
				if ((!array_key_exists('video', $cfg) || !empty($cfg['video'])) && !in_array('video', $out, true)) $out[] = 'video';
				return $out;
			})(),
			'searchDefaultFilter' => in_array(($o['search_default_filter'] ?? 'all'), array('all','article','video','goods'), true) ? $o['search_default_filter'] : 'all',
			/* 搜索筛选顺序 DIY */
			'searchFilterOrder' => (function () use ($o) {
				$allow = array('all', 'article', 'goods');
				$order = function_exists('mcp_sortable_enabled') ? mcp_sortable_enabled($o['search_filter_order'] ?? null, $allow, $allow) : $allow;
				$out = array();
				foreach ($order as $k) { if (in_array($k, $allow, true) && !in_array($k, $out, true)) $out[] = $k; }
				return $out ? $out : $allow;
			})(),
			/* 轮播行为 DIY */
			'bannerAutoplay' => (!isset($o['banner_options']) || !is_array($o['banner_options']) || !array_key_exists('autoplay', $o['banner_options'])) ? true : !empty($o['banner_options']['autoplay']),
			'bannerDots'     => (!isset($o['banner_options']) || !is_array($o['banner_options']) || !array_key_exists('dots', $o['banner_options'])) ? true : !empty($o['banner_options']['dots']),
			'bannerRatio'    => in_array((string)($o['banner_options']['ratio'] ?? '2.2'), array('2.2','16:9','4:3','3:1'), true) ? (string)$o['banner_options']['ratio'] : '2.2',
			'forumStyle' => in_array(($o['forum_style'] ?? 'card'), array('card', 'moment', 'feed'), true) ? $o['forum_style'] : 'card',
			/* 论坛页区块 DIY */
			'forumBlocks' => (function () use ($o) {
				$out = array();
				$cfg = isset($o['forum_blocks']) && is_array($o['forum_blocks']) ? $o['forum_blocks'] : array();
				foreach (array('tabs','plates','posts') as $k) {
					if (!array_key_exists($k, $cfg) || !empty($cfg[$k])) $out[] = $k;
				}
				return $out;
			})(),
			/* 笔记卡片字段 DIY */
			'noteCardFields' => (function () use ($o) {
				$out = array();
				$cfg = isset($o['note_card_fields']) && is_array($o['note_card_fields']) ? $o['note_card_fields'] : array();
				foreach (array('author','lv','likes','badges') as $k) {
					if (!array_key_exists($k, $cfg) || !empty($cfg[$k])) $out[] = $k;
				}
				return $out;
			})(),
			/* 帖子详情底部操作栏 DIY */
			'postRewards' => (function_exists('_pz') && _pz('post_rewards_s')) ? 1 : 0,
			'commentImages' => (function_exists('_pz') && _pz('comment_img') && _pz('comment_upload_img')) ? 1 : 0,
			'readerActions' => (function () use ($o) {
				$out = array();
				$cfg = isset($o['reader_actions']) && is_array($o['reader_actions']) ? $o['reader_actions'] : array();
				foreach (array('like','fav','comment','say') as $k) {
					if (!array_key_exists($k, $cfg) || !empty($cfg[$k])) $out[] = $k;
				}
				return $out;
			})(),
			/* 「我的」页内容 Tab DIY */
			'profileTabs' => (function () use ($o) {
				$out = array();
				$cfg = isset($o['profile_tabs']) && is_array($o['profile_tabs']) ? $o['profile_tabs'] : array();
				foreach (array('works','private','fav','liked') as $k) {
					if (!array_key_exists($k, $cfg) || !empty($cfg[$k])) $out[] = $k;
				}
				$mcp = function_exists('mcp_sortable_enabled') ? mcp_sortable_enabled($o['profile_tab_order'] ?? null, array('works','private','fav','liked'), array('works','private','fav','liked')) : array('works','private','fav','liked');
				$out = array_values(array_intersect($mcp, $out));
				return $out;
			})(),
			'profileDefaultTab' => in_array(($o['profile_default_tab'] ?? 'works'), array('works','private','fav','liked'), true) ? $o['profile_default_tab'] : 'works',
			/* 个人主页内容 Tab 顺序 DIY */
			'profileTabOrder' => (function () use ($o) {
				$allow = array('works', 'private', 'fav', 'liked');
				$order = function_exists('mcp_sortable_enabled') ? mcp_sortable_enabled($o['profile_tab_order'] ?? null, $allow, $allow) : $allow;
				$out = array();
				foreach ($order as $k) { if (in_array($k, $allow, true) && !in_array($k, $out, true)) $out[] = $k; }
				return $out ? $out : $allow;
			})(),
			'commentDefaultSort' => (($o['comment_default_sort'] ?? 'new') === 'hot') ? 'hot' : 'new',
			/* 作者主页区块顺序 DIY（sortable 保存顺序；旧版 fieldset 键值对兼容） */
			'authorBlocks' => (function () use ($o) {
				$allow = array('banner','bio','stats','follow','works');
				$cfg   = isset($o['author_blocks']) && is_array($o['author_blocks']) ? $o['author_blocks'] : array();
				if (!$cfg) return $allow;
				$out = array();
				foreach ($cfg as $k => $v) {
					if (is_int($k)) { if (is_string($v) && in_array($v, $allow, true)) $out[] = $v; }
					elseif (!empty($v) && in_array($k, $allow, true)) $out[] = $k;
				}
				return array_values(array_unique($out));
			})(),
			'authorWorksSource' => in_array(($o['author_works_type'] ?? 'all'), array('all','post','forum','shop'), true) ? ($o['author_works_type'] ?? 'all') : 'all',
			'authorWorksSort'   => in_array(($o['author_works_sort'] ?? 'latest'), array('latest','views','comment'), true) ? ($o['author_works_sort'] ?? 'latest') : 'latest',
			/* 搜索页落地内容 DIY */
			'searchHistory' => (!isset($o['search_sections']) || !is_array($o['search_sections']) || !array_key_exists('history', $o['search_sections'])) ? true : !empty($o['search_sections']['history']),
			'searchHot'     => (!isset($o['search_sections']) || !is_array($o['search_sections']) || !array_key_exists('hot', $o['search_sections'])) ? true : !empty($o['search_sections']['hot']),
			/* 主题是否启用勋章（关闭时 App 隐藏「我的勋章」入口，与主题一致） */
			'medalsEnabled' => (bool)self::theme_pz('user_medal_s', false),
			/* 空态文案 DIY */
			'emptyTextHome' => (string)($o['empty_text_home'] ?? ''),
			'emptyTextMsg'  => (string)($o['empty_text_msg'] ?? ''),
			'textSearchPlaceholder'  => (string)($o['text_search_placeholder'] ?? ''),
			'textCommentPlaceholder' => (string)($o['text_comment_placeholder'] ?? ''),
			/* 「我的」页头部区块 DIY */
			'profileHeaderBlocks' => (function () use ($o) {
				$out = array();
				$cfg = isset($o['profile_header_blocks']) && is_array($o['profile_header_blocks']) ? $o['profile_header_blocks'] : array();
				foreach (array('banner','bio','stats','buttons') as $k) {
					if (!array_key_exists($k, $cfg) || !empty($cfg[$k])) $out[] = $k;
				}
				return $out;
			})(),
			'pullRefresh' => $cfg['pullRefresh'],
			/* ---- 以下为下发给原生 App 的插件设置（公开配置，无 nonce / 管理员数据）---- */
			'per_page'    => $cfg['per_page'],
			'theme'       => $cfg['theme'],
			/* 原生只读 mods.drafts（「我的」页草稿入口）；其余 mod 已随 H5 旧功能收口 */
			'mods'        => array(
				'drafts'     => self::mod_state($o, 'mod_drafts'),
				'attachment' => self::mod_state($o, 'mod_attachment'),
				'score'      => self::mod_state($o, 'mod_score'),
				'report'     => self::mod_state($o, 'mod_report'),
				'toc'        => self::mod_state($o, 'mod_toc'),
				'blacklist'  => self::mod_state($o, 'mod_blacklist'),
				'poster'     => self::mod_state($o, 'mod_poster'),
			),
			'org'         => $cfg['org'],
			'postUrl'     => $postUrl,
			'cartNonce'   => is_user_logged_in() ? wp_create_nonce('cart_add') : '', // 子比原生 cart_add nonce
			'msgUrl'      => function_exists('zibmsg_get_conter_url') ? zibmsg_get_conter_url('') : ($o['msg_page_id'] ? (get_permalink($o['msg_page_id']) ?: '') : ''),
			'isLogin'     => is_user_logged_in(),
			'loginUrl'    => wp_login_url(mcp_current_url()),
			'regUrl'      => wp_registration_url(),
			'lostPassUrl' => wp_lostpassword_url(),
			/* 主题已启用的第三方登录（App 目前不支持 OAuth 登录：仅用于控制登录页是否显示对应入口） */
			'oauth'       => array(
				'weixin' => (bool)self::theme_pz('oauth_weixin_s', false),
				'qq'     => (bool)self::theme_pz('oauth_qq_s', false),
				'weibo'  => (bool)self::theme_pz('oauth_weibo_s', false),
			),
			'account'     => self::account_capabilities(),
			'homeModules' => self::home_modules_payload($o),
			/* 底部导航 DIY：顺序 / 显示 / 自定义名称 */
			'bottomTabs'  => self::bottom_tabs_payload($o),
			'bottomTabText' => !isset($o['bottom_tab_text']) || !empty($o['bottom_tab_text']),
		);
		if (!empty($GLOBALS['__mcp_circles_need_cache'])) {
			set_transient($ck, $payload, 10 * MINUTE_IN_SECONDS);
			unset($GLOBALS['__mcp_circles_need_cache']);
		}
		self::ok($payload);
	}

	/**
	 * 保存面板设置时清掉配置缓存（后台改动即时生效）。
	 *
	 * 【重要】旧实现只在旧设置页（class-mcp-admin.php）里手动调用，
	 * CSF 面板的保存路径没有挂任何钩子 → 后台改完频道/轮播后，
	 * App 最多 10 分钟仍在用旧缓存，表现为「删不掉 / 改不了」。
	 * 现在额外挂到 option 更新钩子上，任何方式保存都会清缓存。
	 */
	public static function flush_circles_cache() {
		delete_transient('mcp_circles_cfg');
		delete_transient('mcp_circles_cfg_v2');
	}

	/** option 变更时自动清缓存（CSF 面板保存也走这里） */
	public static function on_option_saved($old = null, $new = null, $opt = '') {
		self::flush_circles_cache();
		/* 列表缓存同样要清，否则首页内容也是旧的 */
		global $wpdb;
		$wpdb->query("DELETE FROM {$wpdb->options} WHERE option_name LIKE '\_transient\_mcp\_list\_%' OR option_name LIKE '\_transient\_timeout\_mcp\_list\_%'");
	}

	/** 子比原生投稿权限判断：函数存在用原生，否则按 WP edit_posts 兜底 */
	private static function can_contribute() {
		if (function_exists('zib_bbs_current_user_can')) {
			return zib_bbs_current_user_can('posts_create'); // 子比原生 BBS 权限体系
		}
		return current_user_can('edit_posts');
	}

	/* ================================================================ 个人中心 */
	public static function get_me() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		$u = wp_get_current_user();
		$uid = $u->ID;
		$posts_c = wp_count_posts('post');
		$comments = wp_count_comments();

		// 子比原生统计（存在才调用）：余额 / 积分 / VIP 等级
		$balance = function_exists('zibpay_get_user_balance') ? zibpay_get_user_balance($uid) : null;
		$points  = function_exists('zibpay_get_user_points') ? zibpay_get_user_points($uid) : null;
		$vipName = function_exists('zib_get_user_vip_level') ? zib_get_user_vip_level($uid) : '';

		$stats = array(
			array('name' => '发布', 'n' => intval($posts_c->publish)),
			array('name' => '评论', 'n' => intval($comments->approved)),
		);
		if ($balance !== null) $stats[] = array('name' => '余额', 'n' => $balance);
		if ($points !== null)  $stats[] = array('name' => '积分', 'n' => $points);
		$stats = apply_filters('mcp_me_stats', $stats, $uid); // 收藏/粉丝/订单/下载次数可由扩展 filter 补充

		// 标签切换入口：全部跳子比原生
		$switches = array();
		if (function_exists('zib_get_user_home_url')) {
			$switches[] = array('name' => '我的作品', 'url' => zib_get_user_home_url($uid, array('tab' => 'post')));
			$switches[] = array('name' => '我的收藏', 'url' => zib_get_user_home_url($uid, array('tab' => 'favorite')));
		}
		if (function_exists('zib_get_user_center_url')) {
			$switches[] = array('name' => '我的订单', 'url' => zib_get_user_center_url('order'));
			$switches[] = array('name' => 'VIP 会员', 'url' => zib_get_user_center_url('vip'));
			$switches[] = array('name' => '我的余额', 'url' => zib_get_user_center_url('balance'));
		}
		$switches = apply_filters('mcp_me_switches', $switches, $uid);

		self::ok(array(
			'name'     => $u->display_name,
			'avatar'   => mcp_avatar_url($uid, 96),
			'vipName'  => $vipName,
			'stats'    => $stats,
			'switches' => $switches,
			'centerUrl'=> function_exists('zib_get_user_center_url') ? zib_get_user_center_url() : '',
			'logoutUrl'=> wp_logout_url(home_url('/')),
		));
	}

	/* ================================================================ 消息 */
	public static function get_msg() {
		self::$t0 = microtime(true);
		$uid = get_current_user_id();

		// 游客：返回空列表 + isLogin=false（App 端展示空状态/登录引导），不再报 401
		if (!$uid) {
			self::ok(array('cats' => array(), 'chats' => array(), 'isLogin' => false, 'total' => 0));
		}
		$cats = array();

		// 子比原生消息体系（V9.2）：虚拟页路由 + 分类未读数
		if (function_exists('zibmsg_get_conter_url')) {
			$counts = function_exists('zibmsg_get_user_new_msg_counts') ? (array)zibmsg_get_user_new_msg_counts($uid) : array();
			foreach (array('posts' => '内容互动', 'like' => '赞和关注', 'system' => '系统/订单', 'private' => '私信') as $k => $n) {
				$cats[] = array('name' => $n, 'count' => intval($counts[$k] ?? 0), 'url' => zibmsg_get_conter_url($k));
			}
		} else {
			$pageUrl = mcp_get_opt('msg_page_id') ? get_permalink(mcp_get_opt('msg_page_id')) : '';
			if ($pageUrl) $cats[] = array('name' => '站内消息', 'count' => 0, 'url' => $pageUrl);
		}
		$cats[] = array('name' => '评论互动', 'count' => 0, 'url' => admin_url('edit-comments.php'));
		$cats = apply_filters('mcp_msg_cats', $cats, $uid);

		// App 原生消息分类列表：cat=posts|like|system|private → 子比 zib_message 对应类型
		$msgCat = trim((string)($_REQUEST['cat'] ?? ''));
		if ($msgCat !== '' && self::msg_cat_exists($msgCat)) {
			self::ok(array(
				'cat'       => $msgCat,
				'items'     => self::msg_rows($uid, $msgCat),
				'unread'    => self::msg_unread($uid, $msgCat),
				'isLogin'   => true,
				'total'     => 0,
			));
		}

		// App 协议：私聊会话列表（读子比 zib_message 表 type=private）
		$chats = self::private_chats($uid);

		self::ok(array('cats' => $cats, 'chats' => $chats, 'isLogin' => true, 'total' => intval($cats[0]['count'] ?? 0)));
	}

	/**
	 * 私聊会话列表（App 协议）。
	 * 数据源：子比站内消息表 wp_zib_message（type=private）。
	 * 按「对方用户」去重，取最近一条作预览；主题消息模块未启用时返回空数组。
	 */
	private static function private_chats($uid) {
		global $wpdb;
		$table = $wpdb->prefix . 'zib_message';
		// 注意：表名里的下划线在 LIKE 中是通配符，必须转义，否则会误匹配同名表
		$like = str_replace('_', '\\_', $table);
		if ($wpdb->get_var($wpdb->prepare('SHOW TABLES LIKE %s', $like)) !== $table) return array();

		$rows = $wpdb->get_results($wpdb->prepare(
			"SELECT id, send_user, receive_user, content, create_time
			 FROM {$table}
			 WHERE type = 'private' AND (send_user = %d OR receive_user LIKE %s)
			 ORDER BY create_time DESC, id DESC
			 LIMIT 200",
			$uid,
			'%"' . $uid . '"%'
		));

		$seen = array();
		$chats = array();
		foreach ((array)$rows as $r) {
			$send  = intval($r->send_user);
			$other = ($send === intval($uid)) ? self::extract_receive_uid($r->receive_user, $uid) : $send;
			if (!$other || $other === intval($uid) || isset($seen[$other])) continue;
			$seen[$other] = true;

			$u = get_userdata($other);
			if (!$u) continue;

			$lv = (int)mcp_umeta_get($other, 'level', true);
			$lv = max(1, min((int)$lv, self::user_level_max()));

			$ts = $r->create_time ? strtotime($r->create_time) : 0;
			$time = $ts ? (date('Ymd') === date('Ymd', $ts) ? date('H:i', $ts) : mysql2date('m/d H:i', $r->create_time)) : '';

			$chats[] = array(
				'id'      => $other,
				'name'    => $u->display_name,
				'avatar'  => mcp_avatar_url($other, 96),
				'lv'      => $lv,
				'online'  => false, // 子比无可靠在线状态，预留字段
				'preview' => wp_strip_all_tags(wp_trim_words($r->content, 30, '…')),
				'time'    => $time,
				'url'     => function_exists('zibmsg_get_conter_url') ? zibmsg_get_conter_url('private') : '',
			);
			if (count($chats) >= 20) break;
		}
		return apply_filters('mcp_msg_chats', $chats, $uid);
	}

	/** 消息分类行（App 原生列表数据源） */
	/**
	 * 单条消息完整内容。
	 *
	 * 【为什么需要】列表里 content 被 wp_trim_words 截成 50 词预览，
	 * 点开没有详情可看，只能跳网页版 —— 而网页版在 WebView 里
	 * 又被底栏挡住、滚不到底，等于看不了完整消息。
	 * 这里返回全文（保留换行），前端自己排版。
	 */
	public static function get_msg_detail() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		$uid = get_current_user_id();
		$id  = isset($_REQUEST['id']) ? intval($_REQUEST['id']) : 0;
		if (!$id) self::err('参数错误', 400);

		global $wpdb;
		$table = $wpdb->prefix . 'zib_message';
		if ($wpdb->get_var($wpdb->prepare('SHOW TABLES LIKE %s', $table)) !== $table) {
			self::err('消息表不存在', 404);
		}

		$r = $wpdb->get_row($wpdb->prepare(
			"SELECT id, type, title, content, create_time, send_user, receive_user FROM {$table} WHERE id = %d",
			$id
		));
		if (!$r) self::err('消息不存在', 404);

		/* 归属校验：只允许看自己收到/发出的 */
		$recv = (string)$r->receive_user;
		$mine = ((int)$r->send_user === $uid) || (strpos($recv, '"' . $uid . '"') !== false) || $recv === (string)$uid;
		if (!$mine) self::err('无权查看该消息', 403);

		/* 打开即已读（与主题 user_msg_content 一致）：把当前用户写进 readed_user */
		if (class_exists('ZibMsg') && method_exists('ZibMsg', 'add_readed_user')) {
			try { ZibMsg::add_readed_user(intval($r->id), $uid); } catch (\Throwable $e) { /* 已读失败不影响查看 */ }
		}

		/* 内容转纯文本但保留换行；原文可能是 HTML */
		$raw = (string)$r->content;
		$txt = preg_replace('/<\s*br\s*\/?>/i', "
", $raw);
		$txt = preg_replace('/<\/(p|div|li|h[1-6])>/i', "
", $txt);
		$txt = wp_strip_all_tags($txt);
		$txt = html_entity_decode($txt, ENT_QUOTES, 'UTF-8');
		$txt = preg_replace("/
{3,}/", "

", trim($txt));

		$link = self::msg_link($r);
		self::ok(array(
			'id'      => intval($r->id),
			'type'    => (string)$r->type,
			'title'   => wp_strip_all_tags((string)$r->title),
			'content' => $txt,
			'time'    => $r->create_time ? mysql2date('Y-m-d H:i', $r->create_time) : '',
			'link'    => $link,
			'post_id' => $link ? (int)url_to_postid($link) : 0,
		));
	}

	/** 消息分类 → 主题 zib_message.type 列表（新增细分分类不改库结构；旧 posts/like/system 保留兼容） */
	private static function msg_cat_types($cat) {
		$map = array(
			'news'     => array(),
			'comment'  => array('comment', 'posts'),
			'praise'   => array('like'),
			'follow'   => array('followed'),
			'favorite' => array('favorite'),
			'order'    => array('pay', 'refund', 'refund_return', 'replacement', 'warranty', 'insured_price', 'order_modify_address', 'order_modify_address_reply'),
			'finance'  => array('balance', 'points', 'withdraw', 'withdraw_reply', 'vip', 'promotion', 'medal'),
			'notice'   => array('system', 'ban_appeal', 'user_report', 'user_report_reply', 'user_ban', 'auth_apply', 'auth_apply_reply', 'moderator_apply', 'moderator_apply_reply', 'hot'),
			'private'  => array('private'),
			/* 旧分类（旧版 App / 后台旧配置继续可用） */
			'posts'    => array('posts', 'comment', 'favorite'),
			'like'     => array('like', 'followed', 'hot'),
			'system'   => array('order_modify_address', 'order_modify_address_reply', 'balance', 'points', 'ban_appeal', 'user_report', 'user_report_reply', 'user_ban', 'medal', 'system', 'promotion', 'vip', 'withdraw_reply', 'withdraw', 'moderator_apply', 'moderator_apply_reply', 'auth_apply', 'auth_apply_reply', 'pay', 'refund', 'refund_return', 'replacement', 'warranty', 'insured_price', 'hot'),
		);
		return isset($map[$cat]) ? $map[$cat] : null;
	}

	private static function msg_cat_exists($cat) {
		return self::msg_cat_types($cat) !== null;
	}

	private static function msg_rows($uid, $cat) {
		global $wpdb;
		$table = $wpdb->prefix . 'zib_message';
		if ($wpdb->get_var($wpdb->prepare('SHOW TABLES LIKE %s', $table)) !== $table) return array();
		/* 「未读消息」不是独立 type，而是所有类型的未读汇总
		   （主题 zibmsg_get_user_msg_count($uid, '') 就是这么算的） */
		if ($cat === 'news' || $cat === 'all') {
			/* 未读汇总：主题表的已读字段是 readed_user（不是 no_readed_user）；
			   优先复用主题 ZibMsg::get 的 where/readed_user 处理，避免字段不存在导致空列表 */
			if (class_exists('ZibMsg') && function_exists('zibmsg_get_receive_user_args')) {
				$rows = ZibMsg::get(array(
					'receive_user'   => zibmsg_get_receive_user_args($uid),
					'status'         => 0,
					'no_readed_user' => $uid,
				), 'id', 0, 30, 'DESC');
			} else {
				$rows = $wpdb->get_results($wpdb->prepare(
					"SELECT id, type, title, content, create_time, send_user, receive_user, readed_user FROM {$table}
					  WHERE (send_user = %d OR receive_user = %d OR receive_user LIKE %s)
					    AND status = 0
					    AND (readed_user IS NULL OR readed_user NOT LIKE %s)
					  ORDER BY create_time DESC, id DESC LIMIT 30",
					$uid, $uid, '%"' . $uid . '"%', '%[' . $uid . ']%'
				));
			}
		} else {
			$types = self::msg_cat_types($cat);
			if (!$types) return array();
			$ph = implode(',', array_fill(0, count($types), '%s'));
			$params = array_merge($types, array($uid, '%"' . $uid . '"%'));
			$rows = $wpdb->get_results($wpdb->prepare(
				"SELECT id, type, title, content, create_time, send_user, receive_user, no_readed_user FROM {$table}
				  WHERE type IN ({$ph}) AND (send_user = %d OR receive_user LIKE %s)
				  ORDER BY create_time DESC, id DESC LIMIT 30",
				...$params
			));
		}
		$items = array();
		foreach ((array)$rows as $r) {
			$title = wp_strip_all_tags($r->title);
			$content = wp_strip_all_tags($r->content);
			$link   = self::msg_link($r);
			$postId = $link ? (int)url_to_postid($link) : 0;
			$items[] = array(
				'id'      => intval($r->id),
				'title'   => $title ? wp_trim_words($title, 30, '…') : '新消息',
				'preview' => wp_trim_words($content, 50, '…'),
				'time'    => $r->create_time ? mysql2date('m/d H:i', $r->create_time) : '',
				'link'    => $link,
				'post_id' => $postId,   // >0 时前端直接打开 App 内阅读器，不跳网页
				'read'    => ((int)$r->send_user === (int)$uid || strpos((string)($r->readed_user ?? ''), '[' . $uid . ']') !== false) ? 1 : 0,
			);
		}
		return apply_filters('mcp_msg_rows', $items, $uid, $cat);
	}

	/** 未读消息数（子比 zibmsg_get_user_msg_count） */
	private static function msg_unread($uid, $cat) {
		if ($cat === 'news' || $cat === 'all') {
			return function_exists('zibmsg_get_user_msg_count') ? intval(zibmsg_get_user_msg_count($uid, '')) : 0;
		}
		$legacy = array('posts', 'like', 'system', 'private');
		if (!in_array($cat, $legacy, true)) {
			$types = self::msg_cat_types($cat);
			if (!$types) return 0;
			/* 新分类按主题同一套 ZibMsg::get_count（receive_user 可能是 uid/all/vip/admin，
			   不能只匹配序列化 LIKE；否则分类角标全为 0，用户找不到未读消息） */
			if (class_exists('ZibMsg') && function_exists('zibmsg_get_receive_user_args')) {
				$receivers = zibmsg_get_receive_user_args($uid);
				$total = 0;
				foreach ($types as $t) {
					$total += (int)ZibMsg::get_count(array(
						'receive_user'   => $receivers,
						'status'         => 0,
						'no_readed_user' => $uid,
						'type'           => $t,
					));
				}
				return $total;
			}
			global $wpdb;
			$table = $wpdb->prefix . 'zib_message';
			$ph = implode(',', array_fill(0, count($types), '%s'));
			$params = array_merge($types, array($uid, '%[' . $uid . ']%'));
			return intval($wpdb->get_var($wpdb->prepare(
				"SELECT COUNT(*) FROM {$table}
				  WHERE type IN ({$ph}) AND (receive_user = %d OR receive_user = 'all')
				    AND status = 0 AND (readed_user IS NULL OR readed_user NOT LIKE %s)",
				...$params
			)));
		}
		if (function_exists('zibmsg_get_user_msg_count')) {
			return intval(zibmsg_get_user_msg_count($uid, $cat));
		}
		return 0;
	}

	/** 消息跳转链接：从内容里的 URL 提取首个链接 */
	private static function msg_link($row) {
		if (!empty($row->content) && preg_match('#https?://[^\s"\'<>]+#', wp_strip_all_tags($row->content, true), $m)) {
			return esc_url_raw(trim($m[0]));
		}
		return '';
	}

	/* ================================================================ 写操作 nonce（静态入口自取） */
	public static function get_nonce() {
		$data = array('nonce' => wp_create_nonce('mcp_write'));
		if (class_exists('MCP_Security')) MCP_Security::browser_cache_headers();
		wp_send_json(array('code' => 200, 'msg' => 'success', 'data' => $data, 'has_more' => false, 'total' => 0));
	}

	/* ================================================================ App 消息：发送私信（接子比 ZibMsg） */
	public static function send_msg() {
		self::require_feat('feat_dm', '私信');
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('msg', 30, 60)) self::err('发送太频繁，请稍后再试', 429);
		$to   = absint($_REQUEST['to'] ?? 0);
		$text = trim((string)wp_kses($_REQUEST['content'] ?? '', array(
			'img' => array('src' => true, 'alt' => true, 'class' => true),
			'br' => array(),
		)));
		if (!$to || $text === '') self::err('消息内容不能为空', 400);
		if ($to === get_current_user_id()) self::err('不能给自己发私信', 400);
		if (!get_userdata($to)) self::err('接收用户不存在', 404);

		/* 用主题的 Zib_Private::add 而不是底层 ZibMsg::add：
		   · 它会生成主题要求的标题「收到来自用户[X]的私信」，否则网站端私信列表
		     显示成无标题，和 App 发出的消息长得不一样
		   · 它会读 message_s / private_s 两个开关，管理员关闭私信时两条通道一致
		   · 它走 ZibMsg::add，落库位置相同（wp_zib_message, type=private） */
		if (class_exists('Zib_Private')) {
			$ok = Zib_Private::add(array(
				'send_user'    => get_current_user_id(),
				'receive_user' => $to,
				'content'      => $text,
			));
			if (!$ok) self::err('消息发送失败，可能管理员已关闭私信', 400);
		} elseif (class_exists('ZibMsg')) {
			$ok = ZibMsg::add(array(
				'send_user'    => get_current_user_id(),
				'receive_user' => $to,
				'type'         => 'private',
				'title'        => '收到来自用户[' . get_userdata(get_current_user_id())->display_name . ']的私信',
				'content'      => $text,
			));
			if (is_wp_error($ok)) self::err($ok->get_error_message(), 400);
		} else {
			self::err('站点未启用子比私信模块', 500);
		}
		self::ok(array('sent' => true, 'time' => current_time('mysql')));
	}

	/* ================================================================ App 消息：与某人的私信历史 */
	public static function msg_history() {
		self::$t0 = microtime(true);
		$uid = get_current_user_id();
		if (!$uid) self::err('请先登录', 401);
		$peer = absint($_REQUEST['peer'] ?? 0);
		if (!$peer) self::err('缺少会话对象', 400);
		global $wpdb;
		$table = $wpdb->prefix . 'zib_message';
		if ($wpdb->get_var($wpdb->prepare('SHOW TABLES LIKE %s', $table)) !== $table) {
			self::ok(array('items' => array()));
		}
		$rows = $wpdb->get_results($wpdb->prepare(
			"SELECT id, send_user, content, create_time, readed_user FROM {$table}
			  WHERE type = 'private' AND (send_user = %d OR receive_user LIKE %s)
			  ORDER BY create_time ASC, id ASC LIMIT 200",
			$uid, '%"' . $uid . '"%'
		));
		$items = array();
		foreach ((array)$rows as $r) {
			$sender = intval($r->send_user);
			$is_me = ($sender === $uid);
			$peer_id = $is_me ? $peer : $sender;
			// 只保留双方之间的会话
			if (!$is_me && $peer_id !== $peer) continue;
			$readed = (string)$r->readed_user;
			$items[] = array(
				'id'      => intval($r->id),
				'me'      => $is_me,
				'peer'    => $peer_id,
				'content' => wp_strip_all_tags($r->content),
				'time'    => $r->create_time ? mysql2date('Y-m-d H:i', $r->create_time) : '',
				'read'    => $is_me ? (strpos($readed, '"' . $peer . '"') !== false) : true,
			);
		}
		/* 打开会话即已读：只标「对方发给我的」私信（与主题 get_msg_lists 一致） */
		if (class_exists('ZibMsg') && method_exists('ZibMsg', 'user_all_readed')) {
			try {
				ZibMsg::user_all_readed(array(
					'send_user'      => $peer,
					'receive_user'   => $uid,
					'status'         => 0,
					'no_readed_user' => $uid,
					'type'           => 'private',
				), $uid);
			} catch (\Throwable $e) { /* 已读失败不影响查看 */ }
		}
		self::ok(array('items' => $items, 'peer' => $peer));
	}

	/**
	 * 标记消息已读（App 调用）：单条 id / 整个分类 cat / 某个私聊对象 peer。
	 * 返回最新未读数（绕开主题 zibmsg_get_user_msg_count 的请求内静态缓存，直接查 ZibMsg::get_count）。
	 */
	public static function msg_read() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('msg_read', 90, 60)) self::err('操作太快，稍后再试', 429);
		$uid  = get_current_user_id();
		$id   = isset($_REQUEST['id']) ? absint($_REQUEST['id']) : 0;
		$cat  = isset($_REQUEST['cat']) ? sanitize_key($_REQUEST['cat']) : '';
		$peer = isset($_REQUEST['peer']) ? absint($_REQUEST['peer']) : 0;

		if (!class_exists('ZibMsg')) self::err('站点未启用消息模块', 400);
		$done = false;

		if ($id > 0) {
			global $wpdb;
			$table = $wpdb->prefix . 'zib_message';
			$row = $wpdb->get_row($wpdb->prepare("SELECT id, send_user, receive_user FROM {$table} WHERE id = %d", $id));
			if (!$row) self::err('消息不存在', 404);
			$recv = (string)$row->receive_user;
			$mine = ((int)$row->send_user === $uid) || (strpos($recv, '"' . $uid . '"') !== false) || $recv === (string)$uid;
			if (!$mine) self::err('无权操作该消息', 403);
			if (method_exists('ZibMsg', 'add_readed_user')) ZibMsg::add_readed_user(intval($row->id), $uid);
			$done = true;
		} elseif ($peer > 0) {
			ZibMsg::user_all_readed(array(
				'send_user'      => $peer,
				'receive_user'   => $uid,
				'status'         => 0,
				'no_readed_user' => $uid,
				'type'           => 'private',
			), $uid);
			$done = true;
		} elseif ($cat === 'news' || $cat === 'all') {
			$recvArgs = function_exists('zibmsg_get_receive_user_args') ? zibmsg_get_receive_user_args($uid) : $uid;
			ZibMsg::user_all_readed(array(
				'receive_user'   => $recvArgs,
				'status'         => 0,
				'no_readed_user' => $uid,
			), $uid);
			$done = true;
		} elseif ($cat !== '' && self::msg_cat_exists($cat)) {
			$types = self::msg_cat_types($cat);
			$types = is_array($types) ? $types : array($types);
			$recvArgs = function_exists('zibmsg_get_receive_user_args') ? zibmsg_get_receive_user_args($uid) : $uid;
			$where = array(
				'receive_user'   => $recvArgs,
				'status'         => 0,
				'no_readed_user' => $uid,
				'type'           => $types,
			);
			ZibMsg::user_all_readed($where, $uid);
			$done = true;
		}
		if (!$done) self::err('参数错误', 400);

		/* 最新未读数（直接查表，别用主题带静态缓存的 zibmsg_get_user_msg_count） */
		$cats = array();
		$total = 0;
		$map = function_exists('zib_get_msg_cat') ? (array)zib_get_msg_cat() : array();
		foreach ($map as $k => $types) {
			$n = intval(ZibMsg::get_count(array(
				'receive_user'   => function_exists('zibmsg_get_receive_user_args') ? zibmsg_get_receive_user_args($uid) : $uid,
				'status'         => 0,
				'no_readed_user' => $uid,
				'type'           => $types,
			)));
			$cats[$k] = $n;
			$total += $n;
		}
		$cats['news'] = $total;
		self::ok(array('read' => true, 'unread' => $total, 'cats' => $cats));
	}

	/** receive_user 为序列化数组/纯 ID，提取第一个非本人用户 ID */
	private static function extract_receive_uid($raw, $self_uid) {
		if (is_numeric($raw)) return intval($raw);
		$arr = maybe_unserialize($raw);
		if (is_array($arr)) {
			foreach ($arr as $v) {
				$v = intval($v);
				if ($v && $v !== intval($self_uid)) return $v;
			}
			return 0;
		}
		if (preg_match_all('/(\d+)/', (string)$raw, $m)) {
			foreach ($m[1] as $v) { $v = intval($v); if ($v && $v !== intval($self_uid)) return $v; }
		}
		return 0;
	}

	/* ================================================================ App 内置阅读器：帖子详情 */
	public static function get_post() {
		self::$t0 = microtime(true);
		$pid  = absint($_REQUEST['id'] ?? 0);
		$post = $pid ? get_post($pid) : null;
		if (!$post || $post->post_status !== 'publish') self::err('帖子不存在或未公开', 404);

		setup_postdata($post);
		$content = apply_filters('the_content', $post->post_content);
		wp_reset_postdata();
		$content = MCP_Content::normalize($content);
		// 去脚本/样式，交给 App 端白名单化渲染
		$content = preg_replace('/<script\b[^>]*>.*?<\/script>/is', '', (string)$content);
		$content = preg_replace('/<style\b[^>]*>.*?<\/style>/is', '', (string)$content);
		$content = preg_replace('/\son\w+\s*=\s*(?:"[^"]*"|\'[^\']*\'|[^\s>]+)/i', '', $content); // 清除事件属性

		/* 付费内容：与 card_item 同一套判定（子比 posts_zibpay + zibpay_is_paid） */
		$zb        = get_post_meta($pid, 'posts_zibpay', true);
		$zb        = is_string($zb) ? maybe_unserialize($zb) : $zb;
		$payType   = is_array($zb) ? ($zb['pay_type'] ?? 'no') : 'no';
		$hasPay    = ($payType && $payType !== 'no');
		$payMode   = is_array($zb) ? ($zb['pay_modo'] ?? '') : '';
		$payPrice  = 0;
		$priceUnit = 'money';
		if ($hasPay) {
			if ($payMode === 'points') { $payPrice = intval($zb['points_price'] ?? 0); $priceUnit = 'points'; }
			else { $payPrice = round((float)($zb['pay_price'] ?? 0), 2); }
		}
		$unlocked = 1;
		if ($hasPay) {
			$unlocked = (function_exists('zibpay_is_paid') && zibpay_is_paid($pid, get_current_user_id())) ? 1 : 0;
		}
		$isVip = 0;
		if ($hasPay && function_exists('zibpay_is_paid')) {
			$paid   = zibpay_is_paid($pid, get_current_user_id());
			$isVip  = (is_array($paid) && !empty($paid['paid_type']) && in_array($paid['paid_type'], array('vip1', 'vip2'), true)) ? 1 : 0;
		}
		if ($hasPay && !$unlocked) {
			// 未购买：正文整体替换为付费提示，绝不返回任何正文片段
			$priceText = $priceUnit === 'points' ? ($payPrice . ' 积分') : ('￥' . $payPrice);
			$content = '<div class="hidden-box"><div class="hidden-text">付费内容 · ' . esc_html($priceText) . '</div>'
				. '<p style="text-align:center;padding:12px 0">购买后即可查看全文</p></div>';
		}

		$cats = wp_get_post_categories($pid);
		$author_id = (int)$post->post_author;
		$author    = $author_id ? get_userdata($author_id) : null;
		$lv        = $author_id ? (int)mcp_umeta_get($author_id, 'level', true) : 1;
		$lv = max(1, min((int)$lv, self::user_level_max()));

		/* 商品（post_type=shop_product）：价格/原价/库存/销量/规格 */
		$isShop = ($post->post_type === 'shop_product');
		$shopInfo = null;
		if ($isShop) {
			$pcfg  = maybe_unserialize(get_post_meta($pid, 'product_config', true));
			$pcfg  = is_array($pcfg) ? $pcfg : array();
			$start = round((float)($pcfg['start_price'] ?? 0), 2);   // 原价
			$disp  = function_exists('zib_shop_get_product_display_price')
				? round((float)zib_shop_get_product_display_price($pid), 2) : $start; // 实付（含折扣）
			$isPoints = (($pcfg['pay_modo'] ?? '') === 'points');
			$sales = intval(get_post_meta($pid, 'sales_volume', true));
			$stock = isset($pcfg['stock_all']) ? intval($pcfg['stock_all']) : -1;
			/* 商品规格：子比存 product_options，结构是
			     [ ['name'=>'颜色', 'opts'=>[ ['name'=>'红'], ['name'=>'蓝'] ]], ... ]
			   下单时必须传「规格串」，格式 |规格索引_选项索引，多个用 | 连起来，
			   比如 |0_1|1_2；无规格商品传 '0'。
			   只读 stock_opts 是不够的 —— 那是「选项组合 → 库存」的映射，
			   不是规格定义，前端拿它渲染不出可选项，下单必然报参数错误。 */
			$specs = array();
			$pOpts = !empty($pcfg['product_options']) && is_array($pcfg['product_options'])
				? $pcfg['product_options'] : array();
			foreach ($pOpts as $oi => $opt) {
				if (!isset($opt['opts'][0])) continue;
				$vals = array();
				foreach ($opt['opts'] as $vi => $v) {
					$vals[] = array(
						'index' => (int)$vi,
						'name'  => (string)($v['name'] ?? ''),
						'img'   => (string)($v['img'] ?? ''),
					);
				}
				$specs[] = array(
					'index' => (int)$oi,
					'name'  => (string)($opt['name'] ?? ('规格' . ($oi + 1))),
					'opts'  => $vals,
				);
			}
			/* 每个选项组合的库存：键是 |0_1|1_2 形式，前端据此禁用售罄组合 */
			$stockMap = array();
			if (!empty($pcfg['stock_opts']) && is_array($pcfg['stock_opts'])) {
				foreach ($pcfg['stock_opts'] as $sk => $sv) {
					$stockMap[(string)$sk] = (int)$sv;
				}
			}
			/* 商品图集（小红书式大图轮播）：封面 + 相册 meta + 正文内图 */
			$gallery = array();
			/* 商品图集优先用子比 product_config.cover_images（主题商品页同源） */
			foreach (self::product_config_images($pid, 'large') as $ci) $gallery[] = $ci;
			$coverUrl = self::post_cover_url($post, 'large');
			if ($coverUrl) $gallery[] = $coverUrl;
			$galMeta = get_post_meta($pid, 'gallery', true);
			if (is_array($galMeta)) {
				foreach ($galMeta as $gid) {
					$u = wp_get_attachment_image_url((int)$gid, 'large');
					if ($u) $gallery[] = $u;
				}
			}
			if (preg_match_all('/<img[^>]+src=["\']([^"\']+)["\']/i', (string)$post->post_content, $mm2)) {
				/* 与九宫格同一个坑：裸读 post_content，URL 修复要自己补上 */
				foreach (array_slice($mm2[1], 0, 6) as $u) $gallery[] = MCP_Content::app_img_url(trim((string)$u));
			}
			$gallery = array_values(array_unique(array_filter($gallery)));

			$shopInfo = array(
				'gallery'      => $gallery,
				'price'        => $disp > 0 ? $disp : $start,   // 实付价
				'origin_price' => ($start > $disp && $start > 0) ? $start : 0, // 划线原价
				'unit'         => $isPoints ? 'points' : 'money',
				'sales'        => $sales,
				'stock'        => $stock,                        // -1 表示不限/未设置
				'specs'        => $specs,
				'stockMap'     => $stockMap,          // 规格串 → 库存
				/* 商品必填项（如「游戏ID」「服务器」）：下单时没填会被主题拒绝，
				   报「请填写XXX」。结构：[{name:'游戏ID', desc:''}] */
				'userRequired' => (function () use ($pcfg) {
					$out = array();
					if (!empty($pcfg['user_required']) && is_array($pcfg['user_required'])) {
						foreach ($pcfg['user_required'] as $ur) {
							if (!empty($ur['name'])) {
								$out[] = array(
									'name' => (string)$ur['name'],
									'desc' => (string)($ur['desc'] ?? ''),
								);
							}
						}
					}
					return $out;
				})(),
				'stockType'    => (string)($pcfg['stock_type'] ?? 'all'),
				'stockAll'     => isset($pcfg['stock_all']) ? (int)$pcfg['stock_all'] : -1,
			);
		}

		/* 论坛帖专属字段（post_type=forum_post）：版块、类型、精华、投票 */
		$isForum = ($post->post_type === 'forum_post');
		$fPlate  = $isForum ? intval(get_post_meta($pid, 'plate_id', true)) : 0;
		$fType   = $isForum ? (string)get_post_meta($pid, 'bbs_type', true) : '';
		$fEssence= $isForum ? (int)get_post_meta($pid, 'essence', true) : 0;

		/* 投票：选项在 vote_option，已投在 vote_data。
		   两者都存在才算真投票（主题用 count(options) >= 2 判断）。 */
		$votePayload = null;
		$voteOpt = function_exists('zib_get_post_meta')
			? zib_get_post_meta($pid, 'vote_option', true)
			: get_post_meta($pid, 'vote_option', true);
		if (is_array($voteOpt) && !empty($voteOpt['options']) && count((array)$voteOpt['options']) >= 2) {
			$res = self::vote_result($pid);
			$votePayload = array(
				'title'   => (string)($voteOpt['title'] ?? ''),
				'type'    => (string)($voteOpt['type'] ?? 'single'),
				'options' => array_values((array)$voteOpt['options']),
				'counts'  => $res['counts'],
				'all'     => $res['all'],
				'users'   => $res['users'],
				'mine'    => $res['mine'],
			);
		}
		$fPlateName = '';
		if ($fPlate) {
			$pl = get_post($fPlate);
			if ($pl) $fPlateName = $pl->post_title;
		}

		/* 附件：编辑器里用 <a data-download-file="附件ID"> 插入，
		   这里提取出来并附上主题要求的 nonce，App 端可直接下载 */
		$attachments = array();
		if (preg_match_all('/data-download-file=["\'](\d+)["\']/i', (string)$post->post_content, $am)) {
			foreach (array_unique($am[1]) as $aid) {
				$aid = (int)$aid;
				$ap  = get_post($aid);
				if (!$ap || $ap->post_type !== 'attachment') continue;
				$size = 0;
				$path = get_attached_file($aid);
				if ($path && file_exists($path)) $size = filesize($path);
				$attachments[] = array(
					'id'    => $aid,
					'name'  => $ap->post_title ? $ap->post_title : basename((string)$path),
					'size'  => self::human_size($size),
					'url'   => add_query_arg(
						array('action' => 'download_file', 'file' => $aid,
						      'nonce' => wp_create_nonce('download_file_' . $aid)),
						admin_url('admin-ajax.php')
					),
				);
			}
		}

		/* 相关推荐（详情页 DIY 区块的数据源：同分类 / 最新 / 最多浏览） */
		$related = array();
		$ropt = function_exists('mcp_get_opt') ? mcp_get_opt() : array();
		$rsrc = isset($ropt['reader_related_source']) ? $ropt['reader_related_source'] : 'same';
		$rargs = array(
			'post_type' => 'post', 'post_status' => 'publish', 'posts_per_page' => 5,
			'post__not_in' => array($pid), 'ignore_sticky_posts' => true, 'no_found_rows' => true,
		);
		if ($rsrc === 'views') {
			$rargs['meta_key'] = 'views'; $rargs['orderby'] = 'meta_value_num'; $rargs['order'] = 'DESC';
		} elseif ($rsrc === 'latest') {
			$rargs['orderby'] = 'date'; $rargs['order'] = 'DESC';
		} else {
			$rcats = wp_get_post_categories($pid);
			if ($rcats) $rargs['category__in'] = $rcats;
			else { $rargs['orderby'] = 'date'; $rargs['order'] = 'DESC'; }
		}
		$rq = new WP_Query($rargs);
		foreach ($rq->posts as $rp) {
			$ritem = self::card_item($rp, 'post');
			if ($ritem) $related[] = $ritem;
		}

		$resourcePayload = self::resource_payload($pid, ($hasPay && !$unlocked) ? true : false);
		self::ok(array(
			'id'       => $pid,
			'type'     => $isShop ? 'shop_product' : ($isForum ? 'forum_post' : 'post'),
			'attachments' => $attachments,
			'resource' => $resourcePayload,
			'related'  => $related,
			/* 内容评分（子比 score meta，可为负） */
			'score'    => (int)get_post_meta($pid, 'score', true),
			'score_mine' => (function () use ($pid) {
				$d = get_post_meta($pid, 'score_detail', true);
				$uid = get_current_user_id();
				return (is_array($d) && $uid && isset($d[$uid])) ? (int)$d[$uid] : 0;
			})(),
			'shop'     => $shopInfo,
			'forum'    => $isForum ? array(
				'plate_id'   => $fPlate,
				'plate_name' => $fPlateName,
				'bbs_type'   => $fType,      // question=问答 / vote=投票 / 空=普通
				'essence'    => $fEssence,
				'vote'       => $votePayload,
			) : null,
			'title'    => get_the_title($post),
			'url'      => get_permalink($post),
			'author_id'=> $author_id,
			'following'=> self::is_following($author_id),
			'user'     => $author ? $author->display_name : '',
			'avatar'   => $author ? mcp_avatar_url($author_id, 96) : '',
			'lv'       => $lv,
			'medal'    => self::wear_medal_payload($author_id),
			'author_auth' => (function_exists('zib_is_user_auth') && zib_is_user_auth($author_id)) ? 1 : 0,
			'time'     => get_the_time('Y-m-d H:i', $post),
			'views'    => intval(get_post_meta($pid, 'views', true)),
			'likes'    => intval(get_post_meta($pid, 'like', true)),
			'fav'      => self::fav_count($pid),
			'cover'    => self::post_cover_url($post, 'large'),
			'comments' => intval(get_comments_number($pid)),
			'content'  => $content,
			'can_edit' => (int)(current_user_can('edit_post', $pid) || (is_user_logged_in() && get_current_user_id() === $author_id)),
			'is_essence' => get_post_meta($pid, 'essence', true) ? 1 : 0,
			'is_topping' => (int)get_post_meta($pid, 'topping', true),
			'can_essence' => (is_user_logged_in() && function_exists('zib_bbs_current_user_can') && zib_bbs_current_user_can('posts_essence_set', $pid)) ? 1 : 0,
			'can_topping' => (is_user_logged_in() && function_exists('zib_bbs_current_user_can') && zib_bbs_current_user_can('posts_topping_set', $pid)) ? 1 : 0,
			'is_locked' => comments_open($post) ? 0 : 1,
			'can_lock' => (is_user_logged_in() && function_exists('zib_bbs_current_user_can') && zib_bbs_current_user_can('comment_close', $post)) ? 1 : 0,
			'cat_id'   => (int)($cats[0] ?? 0),
			'pay'      => $hasPay ? 1 : 0,
			'unlocked' => (int)$unlocked,
			'price'    => $payPrice,
			'price_unit' => $priceUnit,
			'pay_type' => (int)$payType,
			'pay_modo' => (string)$payMode,
			'vip'      => $isVip,
			'video'    => self::card_video($post),
			'copyright' => (function_exists('_pz') && _pz('post_copyright_s')) ? wp_strip_all_tags((string)_pz('post_copyright')) : '',
			'episodes'  => self::video_episodes($post),
		));
	}

	/* ================================================================ App 功能：编辑自己的帖子 */
	public static function update_post() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('update', 20, 300)) self::err('操作太频繁，稍后再试', 429);
		$pid = absint($_REQUEST['id'] ?? 0);
		$post = $pid ? get_post($pid) : null;
		if (!$post || $post->post_status !== 'publish') self::err('帖子不存在', 404);
		$uid = get_current_user_id();
		if ((int)$post->post_author !== $uid && !current_user_can('edit_post', $pid)) self::err('无权编辑该帖子', 403);

		$title = sanitize_text_field(wp_unslash($_REQUEST['title'] ?? ''));
		$content = trim((string)wp_kses_post(wp_unslash($_REQUEST['content'] ?? '')));
		$video_url = isset($_REQUEST['video_url']) ? trim((string)wp_unslash($_REQUEST['video_url'])) : '';
		if ($video_url !== '' && !preg_match('#^https?://#i', $video_url)) self::err('视频链接格式不正确', 400);
		$cat = absint($_REQUEST['cat'] ?? 0);
		if ($title === '' || $content === '') self::err('标题和正文不能为空', 400);
		if ($video_url !== '' && stripos($content, '<video') === false) {
			$content .= "\n<p><video src=\"" . esc_url($video_url) . "\" controls preload=\"metadata\"></video></p>";
		}

		$upd = wp_update_post(array(
			'ID'           => $pid,
			'post_title'   => $title,
			'post_content' => $content,
		), true);
		if (is_wp_error($upd)) self::err($upd->get_error_message(), 400);
		/* 分类按类型落位：文章=category / 论坛帖=plate_id meta / 商品=shop_cat */
		if ($cat && $post->post_type === 'forum_post') {
			update_post_meta($pid, 'plate_id', $cat);
		} elseif ($cat && $post->post_type === 'shop_product') {
			if (taxonomy_exists('shop_cat')) wp_set_object_terms($pid, array($cat), 'shop_cat');
		} elseif ($cat) {
			wp_set_post_categories($pid, array($cat));
		}
		$attach = absint($_REQUEST['attach_id'] ?? 0);
		if ($attach && get_post($attach)) set_post_thumbnail($pid, $attach);
		self::save_resource($pid, self::resource_from_request());
		self::ok(array('id' => $pid, 'url' => get_permalink($pid), 'updated' => true));
	}

	/* ================================================================ App：读取待编辑内容的原始数据（HTML 保真） */
	public static function get_post_edit() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		$pid = absint($_REQUEST['id'] ?? 0);
		$post = $pid ? get_post($pid) : null;
		if (!$post) self::err('内容不存在', 404);
		$uid = get_current_user_id();
		if ((int)$post->post_author !== $uid && !current_user_can('edit_post', $pid)) self::err('无权编辑该内容', 403);
		$pt = $post->post_type;
		$type = $pt === 'forum_post' ? 'forum' : ($pt === 'shop_product' ? 'shop' : 'post');
		$cat = 0;
		if ($type === 'post') {
			$cats = wp_get_post_categories($pid);
			$cat = (int)($cats[0] ?? 0);
		} elseif ($type === 'forum') {
			$cat = (int)get_post_meta($pid, 'plate_id', true);
		} else {
			$terms = taxonomy_exists('shop_cat') ? wp_get_object_terms($pid, 'shop_cat', array('fields' => 'ids')) : array();
			$cat = (int)($terms[0] ?? 0);
		}
		self::ok(array(
			'id'      => (int)$pid,
			'type'    => $type,
			'title'   => (string)$post->post_title,
			'content' => (string)$post->post_content,
			'cat'     => $cat,
			'cover'   => (int)get_post_thumbnail_id($pid),
			'status'  => (string)$post->post_status,
			'resource'=> self::resource_payload($pid, false),
		));
	}

	/* ================================================================ App：第三方 OAuth 授权入口地址 */
	public static function oauth_url() {
		$type = sanitize_key($_REQUEST['type'] ?? '');
		if (!in_array($type, array('qq','weixin','weixingzh','weibo','douyin','gitee','baidu','alipay','dingtalk','huawei','xiaomi','github','google','microsoft','facebook','twitter','apple'), true)) {
			self::err('不支持的登录方式', 400);
		}
		if (!function_exists('zib_get_oauth_login_url')) self::err('站点主题未提供第三方登录', 400);
		$rurl = !empty($_REQUEST['rurl']) ? esc_url_raw(wp_unslash($_REQUEST['rurl'])) : home_url('/');
		$url = zib_get_oauth_login_url($type, $rurl);
		if (!$url) self::err('该第三方登录方式未启用', 400);
		if (!empty($_REQUEST['bind'])) {
			$url = add_query_arg('bind', $type, $url);
		}
		self::ok(array('type' => $type, 'url' => (string)$url));
	}

	/* ================================================================ App 原生化：文章分类 */
	public static function get_cats() {
		self::$t0 = microtime(true);
		$cats = array();
		$terms = get_categories(array('hide_empty' => false, 'number' => 30));
		foreach ((array)$terms as $t) {
			$cats[] = array('id' => intval($t->term_id), 'name' => $t->name, 'count' => intval($t->count));
		}
		self::ok(apply_filters('mcp_cats', $cats));
	}

	/* ================================================================ 发布类型与分类（对齐子比原生能力） */
	public static function get_publish_meta() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		$types = array();

		$cats = array();
		if (taxonomy_exists('category')) {
			foreach (get_terms(array('taxonomy' => 'category', 'hide_empty' => false, 'number' => 100)) as $t) {
				if (is_wp_error($t)) continue;
				$cats[] = array('id' => intval($t->term_id), 'name' => $t->name);
			}
		}
		$types[] = array(
			'key' => 'post', 'label' => '文章', 'post_type' => 'post',
			'can' => current_user_can('publish_posts') ? 'publish' : 'pending',
			'taxonomy' => 'category', 'terms' => $cats, 'need_price' => false,
		);

		if (post_type_exists('forum_post')) {
			$plates = array();
			foreach (get_posts(array('post_type' => 'plate', 'posts_per_page' => 200, 'post_status' => 'publish', 'orderby' => 'menu_order')) as $pl) {
				$plates[] = array('id' => intval($pl->ID), 'name' => $pl->post_title);
			}
			$types[] = array(
				'key' => 'forum', 'label' => '论坛帖', 'post_type' => 'forum_post',
				'can' => 'publish', 'taxonomy' => 'plate', 'terms' => $plates, 'need_price' => false,
			);
		}

		if (post_type_exists('shop_product')) {
			$sc = array();
			if (taxonomy_exists('shop_cat')) {
				foreach (get_terms(array('taxonomy' => 'shop_cat', 'hide_empty' => false, 'number' => 100)) as $t) {
					if (is_wp_error($t)) continue;
					$sc[] = array('id' => intval($t->term_id), 'name' => $t->name);
				}
			}
			$types[] = array(
				'key' => 'shop', 'label' => '商品', 'post_type' => 'shop_product',
				'can' => 'publish', 'taxonomy' => 'shop_cat', 'terms' => $sc, 'need_price' => true,
			);
		}

		/* 按「开放类型」开关过滤：未开放的模块不出现在发布页 */
		$oo = mcp_get_opt();
		$allowed = array();
		if (!empty($oo['pub_post']))  $allowed[] = 'post';
		if (!empty($oo['pub_forum'])) $allowed[] = 'forum';
		if (!empty($oo['pub_shop']))  $allowed[] = 'shop';
		/* 不再兜底放行「文章」：三个开关全关时 $allowed 为空，发布页不返回任何类型。
		   零配置保护由 mcp_defaults() 的 pub_post => 1 保证。 */
		$types = array_values(array_filter($types, function ($t) use ($allowed) {
			return in_array($t['key'], $allowed, true);
		}));

		/* 原生编辑器入口：古腾堡/经典编辑器都走这个地址，功能最全（媒体库、区块、SEO 等） */
		$editorUrls = array();
		$map = array('post' => 'post', 'forum' => 'forum_post', 'shop' => 'shop_product');
		foreach ($map as $k => $pt) {
			if (!post_type_exists($pt)) continue;
			$editorUrls[$k] = admin_url('post-new.php?post_type=' . $pt);
		}
		self::ok(apply_filters('mcp_publish_meta', array(
			'types' => $types,
			'editorUrls' => $editorUrls,   // 各类型的 WordPress 原生编辑器地址
			'gutenberg'  => function_exists('use_block_editor_for_post_type') && use_block_editor_for_post_type('post'),
			/* 论坛帖可选类型（子比 bbs_type） */
			'bbsTypes' => array(
				array('key' => '',         'label' => '普通帖'),
				array('key' => 'question', 'label' => '问答'),
				array('key' => 'vote',     'label' => '投票'),
			),
			/* 隐藏内容类型（子比 hidecontent 短代码的 type） */
			'hideTypes' => array(
				array('key' => 'reply',   'label' => '评论可见'),
				array('key' => 'logged',  'label' => '登录可见'),
				array('key' => 'payshow', 'label' => '付费可见'),
			),
			/* 话题与标签：论坛用 forum_topic / forum_tag 分类法 */
			'topics' => (function () {
				if (!taxonomy_exists('forum_topic')) return array();
				$ts = get_terms(array('taxonomy' => 'forum_topic', 'hide_empty' => false, 'number' => 80));
				if (is_wp_error($ts)) return array();
				$o = array();
				foreach ($ts as $t) $o[] = array('id' => intval($t->term_id), 'name' => $t->name);
				return $o;
			})(),
			'tags' => (function () {
				if (!taxonomy_exists('forum_tag')) return array();
				$ts = get_terms(array('taxonomy' => 'forum_tag', 'hide_empty' => false, 'number' => 80));
				if (is_wp_error($ts)) return array();
				$o = array();
				foreach ($ts as $t) $o[] = array('id' => intval($t->term_id), 'name' => $t->name);
				return $o;
			})(),
			/* 付费能力：跟随主题开关，前端据此决定是否显示积分/金额选项 */
			'pay' => array(
				'money'  => (bool)(function_exists('_pz') ? _pz('post_rewards_s', true) : true),
				'points' => (bool)(function_exists('_pz') ? _pz('pay_points_s', false) : false),
			),
			'user'  => array('id' => get_current_user_id(), 'name' => wp_get_current_user()->display_name),
			'limits' => array('title_max' => 80, 'rate' => '每小时 3 篇'),
		)));
	}

	/* ================================================================ App 原生化：评论列表 / 发表评论 */
	public static function get_comments() {
		$pid = absint($_REQUEST['id'] ?? 0);
		if (!$pid) self::err('缺少帖子 ID', 400);
		$num = min(50, max(5, absint($_REQUEST['number'] ?? 30)));
		/* 分页：page 从 1 开始；total 仍取全帖评论数 */
		$page = max(1, absint($_REQUEST['page'] ?? 1));
		/* 问答帖才需要采纳相关字段 */
		$isQuestion = (get_post_meta($pid, 'bbs_type', true) === 'question');
		/* 排序：与主题 comments_template_query_args 对齐——corderby=comment_like 按点赞数（最热），默认最新 */
		$corderby = isset($_REQUEST['corderby']) ? sanitize_key($_REQUEST['corderby']) : '';
		$post_author = (int)get_post_field('post_author', $pid);
		/* 当前用户点过赞的评论（子比 user meta like-comment，与主题同源） */
		$liked_ids = is_user_logged_in()
			? array_map('intval', (array)mcp_umeta_get(get_current_user_id(), 'like-comment', true))
			: array();

		/* 置顶评论：与主题 zib_get_post_topping_comments 一致，comment meta topping ∈ 1/2/3；
		   置顶评论固定排在最前（仅第一页展示），普通分页里排除，避免重复 */
		$topping_rows = get_comments(array(
			'post_id'    => $pid,
			'status'     => 'approve',
			'number'     => 0,
			'meta_query' => array(array('key' => 'topping', 'value' => array('1', '2', '3'), 'compare' => 'IN')),
		));
		$topping_ids = array_map('intval', wp_list_pluck((array)$topping_rows, 'comment_ID'));

		$cargs = array('post_id' => $pid, 'status' => 'approve', 'number' => $num, 'offset' => ($page - 1) * $num);
		if ($topping_ids) $cargs['comment__not_in'] = $topping_ids;
		if ($corderby === 'comment_like') {
			$cargs['orderby']  = 'meta_value_num';
			$cargs['meta_key'] = 'comment_like';
		}
		$rows = get_comments($cargs);

		$mk = function ($c, $topping) use ($isQuestion, $liked_ids, $post_author, $pid) {
			/* 评论人可能没登录（游客评论）：先按 user_id，再按邮箱尝试对上 WP 用户 */
			$cuid = (int)$c->user_id;
			if (!$cuid) {
				$cu = get_user_by('email', $c->comment_author_email);
				if ($cu) $cuid = (int)$cu->ID;
			}
			return array(
				'id' => intval($c->comment_ID),
				'parent' => intval($c->comment_parent),
				/* mine：是否为当前用户所发，前端据此决定是否显示删除 */
				'mine' => is_user_logged_in() && ((int)$c->user_id === get_current_user_id()) ? 1 : 0,
				'user' => $c->comment_author,
				'avatar' => $cuid
					? mcp_avatar_url($cuid, 64)
					: get_avatar_url($c->comment_author_email, array('size' => 64)),
				'medal' => $cuid ? self::wear_medal_payload($cuid) : array(),
				/* 评论人是否为帖子作者（前端显示「作者」标识） */
				'isAuthor' => ($cuid && $cuid === $post_author) ? 1 : 0,
				/* 评论点赞：计数在 comment meta `comment_like`，是否已赞在 user meta `like-comment` */
				'likes' => (int)get_comment_meta($c->comment_ID, 'comment_like', true),
				'liked' => in_array((int)$c->comment_ID, $liked_ids, true) ? 1 : 0,
				/* 置顶评论标记 */
				'topping' => $topping ? 1 : 0,
				'content' => wp_strip_all_tags($c->comment_content),
				'time' => mysql2date('Y-m-d H:i', $c->comment_date),
				/* 问答帖：已采纳标记 + 当前用户能否采纳这个回答 */
				'adopted' => (int)get_comment_meta($c->comment_ID, 'adopted', true),
				'canAdopt' => ($isQuestion && (int)$c->comment_parent === 0
					&& function_exists('zib_bbs_current_user_can')
					&& zib_bbs_current_user_can('question_answer_adopt', $pid)) ? 1 : 0,
			);
		};

		$items = array();
		if ($page === 1) {
			foreach ((array)$topping_rows as $tc) $items[] = $mk($tc, 1);
		}
		foreach ((array)$rows as $c) $items[] = $mk($c, 0);

		$total     = intval(get_comments_number($pid));
		$mainTotal = max(0, $total - count($topping_ids));   // 普通评论总数（不含置顶，用于 hasMore）
		self::ok(array(
			'items'   => $items,
			'total'   => $total,
			'page'    => $page,
			'hasMore' => ($page * $num < $mainTotal) ? 1 : 0,
		));
	}

	public static function add_comment() {
		self::require_feat('feat_comment', '评论');
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('comment', 5, 60)) self::err('评论太频繁，稍后再试', 429);
		$pid = absint($_REQUEST['id'] ?? 0);
		$text = trim((string)wp_kses($_REQUEST['content'] ?? '', array()));
		if (!$pid || $text === '') self::err('评论内容不能为空', 400);
		$u = wp_get_current_user();
		$parent = absint($_REQUEST['parent'] ?? 0);
		$cid = wp_new_comment(array(
			'comment_post_ID' => $pid,
			'user_id' => $u->ID,
			'comment_author' => $u->display_name,
			'comment_author_email' => $u->user_email,
			'comment_content' => $text,
			'comment_parent' => $parent,
			'comment_type' => 'comment',
		), true);
		if (is_wp_error($cid)) self::err($cid->get_error_message(), 400);
		self::ok(array('posted' => true, 'comments' => intval(get_comments_number($pid))));
	}

	/**
	 * 评论点赞 / 取消（切换式，与子比 action.php 的 comment_like 同源）
	 * - 用户侧：user meta `like-comment`（评论 ID 数组，合并存储）
	 * - 计数：comment meta `comment_like`
	 * - 新增时触发 do_action('like-comment', $cid, $count, $uid)，积分/等级/消息挂钩与主题一致
	 */
	public static function like_comment() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('登录后才能点赞', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('clike', 30, 60)) self::err('操作太快，稍后再试', 429);
		$cid = absint($_REQUEST['id'] ?? 0);
		$c = $cid ? get_comment($cid) : null;
		if (!$c || (int)$c->comment_approved !== 1) self::err('评论不存在', 404);
		$uid  = get_current_user_id();
		$list = array_values(array_filter(array_map('intval', (array)mcp_umeta_get($uid, 'like-comment', true))));
		$has  = in_array($cid, $list, true);
		$g    = (int)get_comment_meta($cid, 'comment_like', true);
		if ($has) {
			$list  = array_values(array_diff($list, array($cid)));
			$count = max(0, $g - 1);
		} else {
			$list[] = $cid;
			$count  = $g + 1;
		}
		mcp_umeta_set($uid, 'like-comment', array_values(array_unique($list)));
		update_comment_meta($cid, 'comment_like', $count);
		if (!$has) do_action('like-comment', $cid, $count, $uid);
		self::ok(array('liked' => $has ? 0 : 1, 'count' => $count));
	}

	/** 收藏数：与子比一致——普通文章 meta `favorite`，论坛帖 / 商品 `favorite_count`；其余键名仅作旧数据兜底 */
	private static function fav_count($pid) {
		foreach (array('favorite', 'favorite_count', 'zib_collect', 'favorites', 'collect') as $k) {
			$v = get_post_meta($pid, $k, true);
			if ($v !== '' && $v !== false) return intval(is_array($v) ? count($v) : $v);
		}
		return 0;
	}

	/* ================================================================ App 功能：设置个人页背景图（用户自由设置） */
	public static function set_cover() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		$url = trim((string)($_REQUEST['url'] ?? ''));
		if ($url === '') {
			mcp_umeta_delete(get_current_user_id(), 'mcp_cover');
			self::ok(array('cover' => ''));
		}
		$url = esc_url_raw($url);
		if (!wp_http_validate_url($url)) self::err('背景图地址无效', 400);
		mcp_umeta_set(get_current_user_id(), 'mcp_cover', $url);
		self::ok(array('cover' => $url));
	}

	/* ================================================================ App 功能：点赞落库（切换式，与子比 like meta 同源） */
	public static function like_post() {
		self::require_feat('feat_like', '点赞');
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('登录后才能点赞', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('like', 30, 60)) self::err('操作太快，稍后再试', 429);
		$pid = absint($_REQUEST['id'] ?? 0);
		$post = $pid ? get_post($pid) : null;
		if (!$post || $post->post_status !== 'publish') self::err('帖子不存在', 404);

		// 复用子比原生：user meta = like-posts，计数 meta = like，并触发 do_action('like-posts')
		$r = self::zibll_toggle('like-posts', 'like', $pid);
		self::ok(array('liked' => $r['active'], 'count' => $r['count']));
	}

	/**
	 * 论坛首页栏目：直接读子比主题的 bbs_home_tab 配置，
	 * 与网站 /论坛 页面的 Tab 完全一致（含跟随/综合/版块/热门/精华/问答/投票/最新回复）。
	 */
	/**
	 * 论坛页「版块」栏目：完整列出版块（照子比主题 zib_bbs_get_home_tab_content_plate 的做法）。
	 *
	 * 主题的原始逻辑：
	 *   1. get_terms(taxonomy=plate_cat) 取「版块分类」，按版块数量倒序
	 *   2. 每个分类下 get_posts(post_type=plate, tax_query=plate_cat, showposts=-1)
	 *   3. 版块本身是一个 post，归属某个版块分类
	 *
	 * 【为什么单独做接口】之前想让版块走 get_circles 的 boards，但那边
	 * 有总数上限，文章分类一多就把论坛版块全截掉了，App 论坛页的「版块」
	 * 栏目因此一直是空的。这里直连 plate / plate_cat，没有上限。
	 */
	public static function get_forum_plates() {
		if (!post_type_exists('plate')) {
			/* 主题论坛板块未启用：明确返回而不是 500 */
			self::ok(array('groups' => array(), 'total' => 0, 'enabled' => 0));
		}

		$groups = array();
		$total  = 0;

		/* 【约定】版块相关一律优先调子比主题现成的函数，不自己拼 query。
		   - zib_bbs_get_plate_cats_orderby() : 取版块分类（主题按版块数/浏览量排序）
		   - zib_bbs_get_plate_query()        : 取版块（主题已处理 tax_query / 筛选 / 权限）
		   自己写 get_terms/get_posts 容易漏掉主题的筛选条件和排序口径，
		   导致「后台设了一堆版块，App 显示不全/顺序不对」。 */

		/* 版块分类 */
		$cats = array();
		if (function_exists('zib_bbs_get_plate_cats_orderby')) {
			$cats = zib_bbs_get_plate_cats_orderby('count', false);
			if (is_wp_error($cats)) $cats = array();
		}

		/* 取版块：优先用主题的 query 构造函数 */
		$fetch = function ($cat_id) {
			$args = $cat_id ? array('cat' => $cat_id) : array();
			if (function_exists('zib_bbs_get_plate_query')) {
				$q = zib_bbs_get_plate_query($args);
				if ($q && !is_wp_error($q)) return $q->posts;
				return array();
			}
			/* 主题函数不可用时的兜底（照主题的 query 参数写） */
			$fallback = array(
				'post_type'      => 'plate',
				'post_status'    => 'publish',
				'posts_per_page' => -1,
				'orderby'        => 'modified',
				'order'          => 'DESC',
				'no_found_rows'  => true,
			);
			if ($cat_id && taxonomy_exists('plate_cat')) {
				$fallback['tax_query'] = array(array(
					'taxonomy'         => 'plate_cat',
					'field'            => 'term_id',
					'terms'            => (array)$cat_id,
					'include_children' => true,
				));
			}
			return get_posts($fallback);
		};

		$pack = function ($pl) {
			$pid = (int)$pl->ID;
			/* 版块内帖子数：优先用主题算好的（zib_bbs_get_plate_posts_count），
			   没有才自己数 plate_id meta */
			$cnt = 0;
			if (function_exists('zib_bbs_get_plate_posts_count')) {
				$cnt = (int)zib_bbs_get_plate_posts_count($pid);
			} else {
				global $wpdb;
				$cnt = (int)$wpdb->get_var($wpdb->prepare(
					"SELECT COUNT(*) FROM {$wpdb->postmeta} pm
					 INNER JOIN {$wpdb->posts} p ON p.ID = pm.post_id
					 WHERE pm.meta_key = 'plate_id' AND pm.meta_value = %d
					   AND p.post_type = 'forum_post' AND p.post_status = 'publish'",
					$pid
				));
			}
			$icon = get_post_meta($pid, 'icon', true);
			$cover = self::post_cover_url($pid, 'medium');
			return array(
				'id'    => $pid,
				'name'  => $pl->post_title,
				'desc'  => wp_strip_all_tags((string)$pl->post_excerpt),
				'icon'  => $icon ? esc_url_raw($icon) : '',
				'cover' => $cover ?: '',
				'url'   => get_permalink($pid) ?: '',
				'count' => $cnt,
			);
		};

		/* 有分类：按分类分组 */
		foreach ((array)$cats as $c) {
			$plates = $fetch($c->term_id);
			if (!$plates) continue;
			$items = array();
			foreach ($plates as $pl) { $items[] = $pack($pl); }
			$total += count($items);
			$groups[] = array(
				'id'     => (int)$c->term_id,
				'name'   => $c->name,
				'plates' => $items,
			);
		}

		/* 未归类版块（没有 plate_cat，或分类已删） */
		$all = $fetch(0);
		if ($all) {
			$grouped = array();
			foreach ($groups as $g) { foreach ($g['plates'] as $pp) { $grouped[(int)$pp['id']] = 1; } }
			$loose = array();
			foreach ($all as $pl) {
				if (isset($grouped[(int)$pl->ID])) continue;
				$loose[] = $pack($pl);
			}
			if ($loose) {
				$total += count($loose);
				/* 有分类时把它作为一个分组放最后；没分类时直接作为唯一分组 */
				$groups[] = array(
					'id'     => 0,
					'name'   => count($groups) ? '未分类版块' : '全部版块',
					'plates' => $loose,
				);
			}
		}

		self::ok(array('groups' => $groups, 'total' => $total, 'enabled' => 1));
	}

	/**
	 * 我的等级（照子比主题的实现取数）。
	 *
	 * 主题用的字段：
	 *   level                   当前等级（1..user_level_max）
	 *   level_integral          当前经验
	 *   level_integral_detail   经验明细数组
	 * 门槛与名称来自主题选项：
	 *   user_level_opt[name_N]               等级名称
	 *   user_level_opt[upgrade_integral_N]   升到 N 级所需经验
	 */
	public static function get_level() {
		if (!is_user_logged_in()) self::ok(array('logged' => 0));
		$uid = get_current_user_id();

		$max     = (int)self::theme_pz('user_level_max', 10);
		$level   = (int)mcp_umeta_get($uid, 'level', true);
		if ($level < 1) $level = 1;
		if ($level > $max) $level = $max;

		$integral = (int)mcp_umeta_get($uid, 'level_integral', true);
		$isMax    = ($level >= $max);

		/* 下一级所需经验；已满级给 0 */
		$nextIntegral = $isMax ? 0 : (int)self::theme_pz('user_level_opt', 0, 'upgrade_integral_' . ($level + 1));
		/* 当前级起点（用于算进度条） */
		$curStart = $level <= 1 ? 0 : (int)self::theme_pz('user_level_opt', 0, 'upgrade_integral_' . $level);
		$span  = max(1, $nextIntegral - $curStart);
		$inner = max(0, $integral - $curStart);
		$percent = $isMax ? 100 : min(100, (int)round($inner * 100 / $span));

		$levelName = (string)self::theme_pz('user_level_opt', 'LV' . $level, 'name_' . $level);
		if ($levelName === '') $levelName = 'LV' . $level;

		/* 经验明细分页 */
		$detail = (array)mcp_umeta_get($uid, 'level_integral_detail', true);
		$ways   = function_exists('zib_get_user_integral_add_options')
			? (array)zib_get_user_integral_add_options() : array();
		$out = array();
		$i = 0;
		foreach ($detail as $row) {
			if (!is_array($row) || !isset($row['value'])) continue;
			$k = isset($row['key']) ? $row['key'] : '';
			$nm = isset($ways[$k][0]) ? $ways[$k][0] : $k;
			if ($k === 'checkin') $nm = '签到奖励';
			if ($k === 'invit_code') $nm = '邀请码注册奖励';
			$out[] = array(
				'name'     => $nm,
				'value'    => intval($row['value']),
				'integral' => intval($row['integral'] ?? 0),
				'time'     => (string)($row['time'] ?? ''),
			);
			if (++$i >= 30) break;
		}

		/* 「今日成长」建议项：取主题里最常用的几个行为 */
		$tips = array();
		foreach (array('sign_in', 'bbs_posts_new', 'comment_new', 'followed') as $k) {
			if (!isset($ways[$k])) continue;
			$tips[] = array('key' => $k, 'name' => $ways[$k][0], 'value' => intval($ways[$k][1]));
		}

		self::ok(array(
			'logged'        => 1,
			'level'         => $level,
			'levelName'     => $levelName,
			'maxLevel'      => $max,
			'integral'      => $integral,
			'curStart'      => $curStart,
			'nextIntegral'  => $nextIntegral,
			'percent'       => $percent,
			'isMax'         => $isMax ? 1 : 0,
			'todayIntegral' => function_exists('zib_get_user_today_integral') ? (int)zib_get_user_today_integral($uid) : 0,
			'dayMax'        => (int)self::theme_pz('user_integral_opt', 100, 'day_max'),
			'tips'          => $tips,
			'detail'        => $out,
		));
	}

	/** 读子比主题选项（_pz 的插件内安全替代，主题不在时返回默认值） */
	/** 主题等级上限：子比 _pz('user_level_max', 10)，不要写死 6 */
	private static function user_level_max() {
		$max = (int)self::theme_pz('user_level_max', 10);
		return $max > 0 ? $max : 10;
	}

	private static function theme_pz($name, $default = false, $sub = '') {
		if (function_exists('_pz')) return _pz($name, $default, $sub);
		$o = get_option('zibll_options');
		if (!is_array($o) || !isset($o[$name])) return $default;
		if ($sub) return isset($o[$name][$sub]) ? $o[$name][$sub] : $default;
		return $o[$name];
	}

	/** 账户与安全：手机/邮箱/微信/QQ 绑定状态（全部读主题与 WP 原生字段） */
	public static function get_bindings() {
		if (!is_user_logged_in()) self::ok(array('logged' => 0));
		$uid  = get_current_user_id();
		$user = get_userdata($uid);

		$mask = function ($s, $keepHead = 3, $keepTail = 4) {
			$s = (string)$s;
			$n = mb_strlen($s);
			if ($n <= $keepHead + $keepTail) return $s;
			return mb_substr($s, 0, $keepHead) . str_repeat('*', $n - $keepHead - $keepTail) . mb_substr($s, -$keepTail);
		};
		$maskMail = function ($m) {
			$m = (string)$m;
			if (strpos($m, '@') === false) return $m;
			list($a, $d) = explode('@', $m, 2);
			$a2 = mb_strlen($a) <= 2 ? mb_substr($a, 0, 1) . '***' : mb_substr($a, 0, 2) . '***';
			return $a2 . '@' . $d;
		};

		$phone = (string)mcp_umeta_get($uid, 'phone_number', true);
		$out = array(
			'logged' => 1,
			'phone'  => array(
				'bound'  => $phone !== '' ? 1 : 0,
				'masked' => $phone !== '' ? $mask($phone) : '',
			),
			'email'  => array(
				'bound'  => ($user && $user->user_email) ? 1 : 0,
				'masked' => ($user && $user->user_email) ? $maskMail($user->user_email) : '',
			),
		);

		/* 第三方：oauth_{type}_openid（兼容旧键） */
		foreach (array('wechat' => '微信', 'weixin' => '微信', 'weixingzh' => '微信公众号', 'qq' => 'QQ', 'weibo' => '微博') as $t => $nm) {
			$openid = (string)mcp_umeta_get($uid, 'oauth_' . $t . '_openid', true);
			if ($openid === '') continue;
			$key = ($t === 'weixin' || $t === 'weixingzh') ? 'wechat' : $t;
			if (!isset($out[$key])) {
				$out[$key] = array('bound' => 1, 'name' => $nm, 'title' => $nm);
			}
		}
		/* 未绑定的也给占位，前端好显示「去绑定」 */
		foreach (array('wechat' => '微信', 'qq' => 'QQ') as $k => $nm) {
			if (!isset($out[$k])) $out[$k] = array('bound' => 0, 'name' => '', 'title' => $nm);
		}

		/* 全量渠道：已启用 OAuth + 已绑定但暂时关闭开关的渠道；App 动态渲染绑定/解绑 */
		$account = self::account_capabilities();
		$type_names = array();
		if (function_exists('zib_get_social_type_data')) {
			$data = zib_get_social_type_data();
			if (is_array($data)) foreach ($data as $k => $v) if (is_array($v) && !empty($v['name'])) $type_names[$k] = (string)$v['name'];
		}
		$all_types = !empty($account['oauthSupported']) ? $account['oauthSupported'] : array_keys($type_names);
		$providers = array();
		foreach ($all_types as $t) {
			$openid = (string)mcp_umeta_get($uid, 'oauth_' . $t . '_openid', true);
			$enabled = in_array($t, $account['oauth'], true);
			if (!$enabled && $openid === '') continue;
			$info = mcp_umeta_get($uid, 'oauth_' . $t . '_getUserInfo', true);
			$name = '';
			if (is_array($info)) $name = (string)($info['name'] ?? ($info['nick_name'] ?? ''));
			$providers[] = array(
				'type'   => $t,
				'title'  => isset($type_names[$t]) ? $type_names[$t] : $t,
				'bound'  => $openid !== '' ? 1 : 0,
				'name'   => $name,
			);
		}
		$out['providers'] = $providers;

		self::ok($out);
	}

	/** 第三方账号解绑（对齐主题 user_oauth_untying：删除 openid / getUserInfo，校验归属） */
	public static function oauth_untying() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('oauth_untying', 20, 600)) self::err('操作过于频繁，请稍后再试', 429);
		$uid = get_current_user_id();
		$type = sanitize_key((string)($_REQUEST['type'] ?? ''));
		$account = self::account_capabilities();
		$allow = !empty($account['oauthSupported']) ? $account['oauthSupported'] : array('qq','weixin','weixingzh','weibo','douyin','gitee','baidu','alipay','dingtalk','huawei','xiaomi','github','google','microsoft','facebook','twitter','apple');
		if ($type === '' || !in_array($type, $allow, true)) self::err('不支持的第三方账号类型', 400);
		$openid = (string)mcp_umeta_get($uid, 'oauth_' . $type . '_openid', true);
		if ($openid === '') self::err('尚未绑定该第三方账号', 400);
		delete_user_meta($uid, 'oauth_' . $type . '_openid');
		mcp_umeta_set($uid, 'oauth_' . $type . '_getUserInfo', false);
		do_action('zib_user_oauth_untying', $uid, $type);
		self::ok(array('unbound' => 1, 'type' => $type, 'msg' => '已解除绑定'));
	}

	/**
	 * 账号绑定：发送验证码（邮箱/手机号）。
	 * 参数：type=email|phone，purpose=old|new，target（purpose=new 时必填）。
	 * 原邮箱/原手机号修改必须先在 purpose=old 流程验证通过（old_ok 30 分钟有效）。
	 */
	public static function bind_send() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('bind_send', 5, 600)) self::err('操作过于频繁，请稍后再试', 429);
		$uid  = get_current_user_id();
		$type = self::bind_norm_type($_REQUEST['type'] ?? '');
		if (!$type) self::err('参数错误', 400);
		$account = self::account_capabilities();
		if ($type === 'phone' && empty($account['bindPhone'])) self::err('站点未开启手机号绑定', 400);
		$purpose = (($_REQUEST['purpose'] ?? '') === 'old') ? 'old' : 'new';
		$current = self::bind_current_value($uid, $type);

		if ($purpose === 'old') {
			if ($current === '') self::err($type === 'email' ? '当前未绑定邮箱' : '当前未绑定手机号', 400);
			$target = $current;
		} else {
			$need_old = ($current !== '') && !($type === 'email' && empty($account['emailCaptch']));
			if ($need_old && !get_transient(self::bind_old_ok_key($uid, $type))) {
				self::err($type === 'email' ? '请先验证原邮箱' : '请先验证原手机号', 400);
			}
			$target = trim((string)($_REQUEST['target'] ?? ''));
			if (!self::bind_valid_target($type, $target)) {
				self::err($type === 'email' ? '邮箱格式错误' : '手机号码格式有误', 400);
			}
			if ($current !== '' && strcasecmp($current, $target) === 0) {
				self::err($type === 'email' ? '修改邮箱不能与现邮箱相同' : '手机号不能与现手机号相同', 400);
			}
			if (self::bind_target_taken($uid, $type, $target)) {
				self::err($type === 'email' ? '该邮箱已有绑定账号' : '该手机号已被绑定', 400);
			}
		}

		$cdkey = 'mcp_bind_cd_' . $type . '_' . md5(strtolower($target));
		if (get_transient($cdkey)) self::err('验证码发送过于频繁，请稍后再试', 429);

		$code = function_exists('zib_get_captcha') ? (string)zib_get_captcha(6) : (string)random_int(100000, 999999);
		$sent = self::bind_send_code($type, $target, $code);
		if (!empty($sent['error'])) self::err((string)($sent['msg'] ?? '验证码发送失败'), 400);

		set_transient(self::bind_code_key($uid, $type, $purpose), array(
			'hash'     => password_hash($code, PASSWORD_DEFAULT),
			'target'   => $target,
			'exp'      => time() + 600,
			'attempts' => 0,
		), 600);
		set_transient($cdkey, 1, 60);

		self::ok(array(
			'sent'    => 1,
			'type'    => $type,
			'purpose' => $purpose,
			'msg'     => $purpose === 'old'
				? ('验证码已发送至原' . ($type === 'email' ? '邮箱' : '手机'))
				: '验证码已发送',
			'target'  => self::bind_mask($type, $target),
		));
	}

	/** 验证原邮箱/原手机号（修改绑定前的前置步骤）→ 写入 old_ok 30 分钟 */
	public static function bind_verify_old() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('bind_verify', 10, 600)) self::err('操作过于频繁，请稍后再试', 429);
		$uid  = get_current_user_id();
		$type = self::bind_norm_type($_REQUEST['type'] ?? '');
		if (!$type) self::err('参数错误', 400);
		$current = self::bind_current_value($uid, $type);
		if ($current === '') self::err($type === 'email' ? '当前未绑定邮箱' : '当前未绑定手机号', 400);
		$code = trim((string)($_REQUEST['code'] ?? ''));
		if ($code === '') self::err('请输入验证码', 400);
		$check = self::bind_check_code($uid, $type, 'old', $current, $code);
		if (!empty($check['error'])) self::err((string)($check['msg'] ?? '验证码错误'), 400);
		set_transient(self::bind_old_ok_key($uid, $type), 1, 1800);
		self::ok(array('verified' => 1, 'msg' => $type === 'email' ? '原邮箱验证成功' : '原手机号验证成功'));
	}

	/** 提交绑定/修改：校验新目标验证码 → 更新 WP 邮箱或主题 phone_number，并触发主题钩子 */
	public static function bind_commit() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('bind_verify', 10, 600)) self::err('操作过于频繁，请稍后再试', 429);
		$uid  = get_current_user_id();
		$type = self::bind_norm_type($_REQUEST['type'] ?? '');
		if (!$type) self::err('参数错误', 400);
		$account = self::account_capabilities();
		if ($type === 'phone' && empty($account['bindPhone'])) self::err('站点未开启手机号绑定', 400);
		$target = trim((string)($_REQUEST['target'] ?? ''));
		if (!self::bind_valid_target($type, $target)) {
			self::err($type === 'email' ? '邮箱格式错误' : '手机号码格式有误', 400);
		}
		$current = self::bind_current_value($uid, $type);
		$need_old = ($current !== '') && !($type === 'email' && empty($account['emailCaptch']));
		if ($need_old && !get_transient(self::bind_old_ok_key($uid, $type))) {
			self::err($type === 'email' ? '请先验证原邮箱' : '请先验证原手机号', 400);
		}
		if ($current !== '' && strcasecmp($current, $target) === 0) {
			self::err($type === 'email' ? '修改邮箱不能与现邮箱相同' : '手机号不能与现手机号相同', 400);
		}
		if (self::bind_target_taken($uid, $type, $target)) {
			self::err($type === 'email' ? '该邮箱已有绑定账号' : '该手机号已被绑定', 400);
		}
		$code = trim((string)($_REQUEST['code'] ?? ''));
		if ($code === '') self::err('请输入验证码', 400);
		$check = self::bind_check_code($uid, $type, 'new', $target, $code);
		if (!empty($check['error'])) self::err((string)($check['msg'] ?? '验证码错误'), 400);

		if ($type === 'email') {
			$r = wp_update_user(array('ID' => $uid, 'user_email' => $target));
			if (is_wp_error($r)) self::err($r->get_error_message(), 400);
			do_action('zib_user_bind_email', $uid, $target, $current);
		} else {
			update_user_meta($uid, 'phone_number', $target);
			if ($current !== '') do_action('zib_user_update_bind_phone', $uid, $target, $current);
			do_action('zib_user_bind_phone', $uid, $target, $current);
		}
		delete_transient(self::bind_old_ok_key($uid, $type));
		self::ok(array(
			'bound' => 1,
			'type'  => $type,
			'msg'   => $type === 'email'
				? ($current !== '' ? '邮箱修改成功' : '邮箱绑定成功')
				: ($current !== '' ? '手机号修改成功' : '手机号绑定成功'),
		));
	}

	private static function bind_norm_type($t) {
		$t = (string)$t;
		return ($t === 'email' || $t === 'phone') ? $t : '';
	}
	private static function bind_code_key($uid, $type, $purpose) {
		return 'mcp_bind_' . $purpose . '_' . $type . '_' . (int)$uid;
	}
	private static function bind_old_ok_key($uid, $type) {
		return 'mcp_bind_oldok_' . $type . '_' . (int)$uid;
	}
	private static function bind_current_value($uid, $type) {
		if ($type === 'email') {
			$u = get_userdata($uid);
			return ($u && !empty($u->user_email)) ? strtolower(trim((string)$u->user_email)) : '';
		}
		return trim((string)get_user_meta($uid, 'phone_number', true));
	}
	private static function bind_valid_target($type, $target) {
		if ($target === '') return false;
		if ($type === 'email') return (bool)filter_var($target, FILTER_VALIDATE_EMAIL);
		if (class_exists('ZibSMS') && method_exists('ZibSMS', 'is_phonenumber')) return (bool)ZibSMS::is_phonenumber($target);
		return (bool)preg_match('/^1[3-9]\d{9}$/', $target);
	}
	private static function bind_target_taken($uid, $type, $target) {
		if ($type === 'email') {
			$id = function_exists('email_exists') ? email_exists($target) : 0;
			return $id && (int)$id !== (int)$uid;
		}
		if (function_exists('zib_get_user_by')) {
			$u = zib_get_user_by('phone', $target);
			if ($u && isset($u->ID)) return (int)$u->ID !== (int)$uid;
		}
		if (class_exists('WP_User_Query')) {
			$q = new WP_User_Query(array('meta_key' => 'phone_number', 'meta_value' => $target, 'fields' => 'ID', 'number' => 1));
			$ids = $q->get_results();
			return !empty($ids) && (int)$ids[0] !== (int)$uid;
		}
		return false;
	}
	private static function bind_mask($type, $target) {
		$s = (string)$target;
		if ($type === 'email') {
			if (strpos($s, '@') === false) return $s;
			list($a, $d) = explode('@', $s, 2);
			return (mb_strlen($a) <= 2 ? mb_substr($a, 0, 1) . '***' : mb_substr($a, 0, 2) . '***') . '@' . $d;
		}
		$n = strlen($s);
		return $n >= 7 ? substr($s, 0, 3) . str_repeat('*', $n - 7) . substr($s, -4) : $s;
	}
	private static function bind_send_code($type, $target, $code, $scene = 'bind') {
		if ($type === 'email') {
			$site = function_exists('get_bloginfo') ? get_bloginfo('name') : '网站';
			if ($scene === 'signin') {
				$subject = '[' . $site . '] 登录验证码';
				$body = "您正在登录网站，验证码为：{$code}\n\n验证码 10 分钟内有效，请勿泄露给他人。\n如非本人操作请忽略本邮件。";
			} elseif ($scene === 'signup') {
				$subject = '[' . $site . '] 注册验证码';
				$body = "您正在注册账号，验证码为：{$code}\n\n验证码 10 分钟内有效，请勿泄露给他人。\n如非本人操作请忽略本邮件。";
			} else {
				$subject = '[' . $site . '] 邮箱绑定验证码';
				$body = "您正在绑定或修改邮箱，验证码为：{$code}\n\n验证码 10 分钟内有效，请勿泄露给他人。\n如非本人操作请忽略本邮件。";
			}
			$ok = wp_mail($target, $subject, $body);
			return $ok ? array('error' => 0, 'msg' => '验证码已发送至您的邮箱') : array('error' => 1, 'msg' => '验证码发送失败，请稍后重试');
		}
		if (!class_exists('ZibSMS')) return array('error' => 1, 'msg' => '站点未配置短信服务，请联系管理员');
		$res = ZibSMS::send($target, $code);
		if (is_array($res) && empty($res['error']) && !empty($res['result'])) {
			return array('error' => 0, 'msg' => (string)($res['msg'] ?? '验证码短信已发送'));
		}
		return array('error' => 1, 'msg' => is_array($res) && !empty($res['msg']) ? (string)$res['msg'] : '短信发送失败，请稍后重试');
	}
	private static function bind_check_code($uid, $type, $purpose, $target, $code) {
		$key = self::bind_code_key($uid, $type, $purpose);
		$stored = get_transient($key);
		if (!is_array($stored) || empty($stored['hash'])) return array('error' => 1, 'msg' => '请先获取验证码');
		if ((int)($stored['exp'] ?? 0) < time()) {
			delete_transient($key);
			return array('error' => 1, 'msg' => '验证码已过期，请重新获取');
		}
		if (strcasecmp((string)($stored['target'] ?? ''), (string)$target) !== 0) {
			return array('error' => 1, 'msg' => '验证码与当前绑定目标不匹配');
		}
		if (!password_verify((string)$code, (string)$stored['hash'])) {
			$stored['attempts'] = (int)($stored['attempts'] ?? 0) + 1;
			if ($stored['attempts'] >= 5) delete_transient($key);
			else set_transient($key, $stored, max(1, (int)$stored['exp'] - time()));
			return array('error' => 1, 'msg' => '验证码错误');
		}
		delete_transient($key);
		return array('error' => 0);
	}

	/**
	 * 当前佩戴的勋章（昵称旁的勋章图标，对齐主题 zib_get_user_wear_medal_args）。
	 * 返回 {name, icon}；没佩戴或主题没开勋章时返回空数组。
	 */
	private static function wear_medal_payload($uid) {
		$uid = (int)$uid;
		if (!$uid || !function_exists('zib_get_user_wear_medal_args')) return array();
		$m = zib_get_user_wear_medal_args($uid);
		if (!is_array($m) || empty($m['name'])) return array();
		$icon = isset($m['icon']) ? $m['icon'] : '';
		if (is_array($icon)) $icon = isset($icon['url']) ? $icon['url'] : (isset($icon['src']) ? $icon['src'] : '');
		if (is_object($icon)) { $arr = json_decode(wp_json_encode($icon), true); $icon = is_array($arr) ? (isset($arr['url']) ? $arr['url'] : '') : ''; }
		$icon = is_scalar($icon) ? (string)$icon : '';
		if ($icon !== '' && is_numeric($icon)) $icon = wp_get_attachment_image_url((int)$icon, 'medium') ?: '';
		if ($icon !== '' && class_exists('MCP_Content')) $icon = MCP_Content::app_img_url($icon);
		return array('name' => (string)$m['name'], 'icon' => (string)$icon);
	}

	/**
	 * 我的勋章（照主题 user_medal.php 的结构）。
	 *
	 * 全部勋章定义：zib_get_medal_args('cat') → {分类: {勋章名: {...}}}
	 * 已获得：user meta medal_details → {勋章名: {...}}
	 */
	public static function get_medals() {
		if (!is_user_logged_in()) self::ok(array('logged' => 0));
		$uid = get_current_user_id();

		/* 主题没开勋章功能就直接返回空，前端显示说明文案 */
		$enabled = (bool)self::theme_pz('user_medal_s', false);
		if (!$enabled || !function_exists('zib_get_medal_args')) {
			self::ok(array('logged' => 1, 'enabled' => 0, 'total' => 0, 'owned' => 0, 'groups' => array()));
		}

		$defs = (array)zib_get_medal_args('cat');
		$mine = (array)mcp_umeta_get($uid, 'medal_details', true);
		/* 当前佩戴的勋章名（主题存 user meta wear_medal）。只在昵称旁展示一个。 */
		$wearing = (string)mcp_umeta_get($uid, 'wear_medal', true);

		$groups = array();
		$total = 0;
		$owned = 0;
		foreach ($defs as $catName => $items) {
			$arr = array();
			foreach ((array)$items as $name => $it) {
				$icon = $it['icon'] ?? '';
				/* 主题存的是图片 ID、URL，或 CSF 上传字段的数组（{url,id}）；统一转成 URL 字符串 */
				if (is_array($icon)) {
					$icon = $icon['url'] ?? ($icon['src'] ?? '');
				}
				if (is_object($icon)) {
					$icon = json_decode(wp_json_encode($icon), true);
					$icon = is_array($icon) ? ($icon['url'] ?? '') : '';
				}
				$icon = is_scalar($icon) ? (string)$icon : '';
				if ($icon !== '' && is_numeric($icon)) {
					$icon = wp_get_attachment_image_url((int)$icon, 'medium') ?: '';
				}
				$has = isset($mine[$name]);
				$total++;
				if ($has) $owned++;
				$arr[] = array(
					'name'  => (string)$name,
					'desc'  => (string)($it['desc'] ?? ''),
					'icon'  => $icon,
					'owned' => $has ? 1 : 0,
					'wearing' => ($has && $wearing === (string)$name) ? 1 : 0,
					'time'  => $has ? (string)($mine[$name]['time'] ?? ($mine[$name]['date'] ?? '')) : '',
				);
			}
			if ($arr) $groups[] = array('cat' => (string)$catName, 'items' => $arr);
		}

		self::ok(array(
			'logged'  => 1,
			'enabled' => 1,
			'total'   => $total,
			'owned'   => $owned,
			'wearing' => $wearing,
			'groups'  => $groups,
		));
	}

	/**
	 * 佩戴 / 取下勋章
	 *
	 * 主题 zib_ajax_user_medal_wear() 只做一件事：mcp_umeta_set(wear_medal, $name)。
	 * 传空名 = 取下（主题没做取下入口，但 wear_medal 存空串就是没戴，语义自然）。
	 * 必须校验「用户确实拥有这枚勋章」，否则可以戴任意勋章。
	 */
	public static function wear_medal() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) self::err('页面已过期，请刷新后重试', 403);

		$uid = get_current_user_id();
		$name = isset($_REQUEST['name']) ? trim(wp_strip_all_tags((string)$_REQUEST['name'])) : '';

		/* 空名 = 取下 */
		if ($name === '') {
			mcp_umeta_set($uid, 'wear_medal', '');
			self::ok(array('wearing' => '', 'msg' => '已取下勋章'));
		}

		$mine = (array)mcp_umeta_get($uid, 'medal_details', true);
		if (!isset($mine[$name])) self::err('暂未获得这枚勋章', 403);

		mcp_umeta_set($uid, 'wear_medal', $name);
		do_action('user_wear_medal', $uid, $name);   /* 主题可能有挂钩，跟着触发 */
		self::ok(array('wearing' => $name, 'msg' => '已佩戴徽章【' . $name . '】'));
	}

	/**
	 * 消息通知偏好。
	 * 主题字段 message_shield 存的是【屏蔽】列表，不在列表里 = 接收。
	 * 这里对前端统一成「接收开关」，避免语义反了。
	 */
	public static function get_notify_prefs() {
		if (!is_user_logged_in()) self::ok(array('logged' => 0));
		$uid = get_current_user_id();
		$shield = (array)mcp_umeta_get($uid, 'message_shield', true);

		$defs = array(
			'posts'  => array('文章评论', '接收文章、评论、收藏等相关消息'),
			'like'   => array('点赞喜欢', '接收点赞、关注等相关消息'),
			'system' => array('系统消息', '接收订单、活动等系统消息'),
		);
		$items = array();
		foreach ($defs as $k => $v) {
			$items[] = array(
				'key'     => $k,
				'name'    => $v[0],
				'desc'    => $v[1],
				/* receive=1 表示接收；shield 里没有它 */
				'receive' => in_array($k, $shield, true) ? 0 : 1,
			);
		}
		self::ok(array('logged' => 1, 'items' => $items));
	}

	/** 保存消息通知偏好：接收=1 → 从屏蔽列表移除；接收=0 → 加入屏蔽列表 */
	public static function set_notify_prefs() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) return;
		$uid = get_current_user_id();

		$valid = array('posts', 'like', 'system');
		$shield = array();
		foreach ($valid as $k) {
			$receive = isset($_POST['receive_' . $k]) ? intval($_POST['receive_' . $k]) : 1;
			if (!$receive) $shield[] = $k;   /* 不要接收 → 加进屏蔽列表 */
		}
		mcp_umeta_set($uid, 'message_shield', $shield);
		self::ok(array('shield' => $shield));
	}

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

	/* ================================================================
	   商城订单公共入口（表名 / 查询 / 状态文案 / order_data 兼容）
	   ----------------------------------------------------------------
	   表名依据：zibll 9.2 zibpay/class/order-class.php:15
	       $wpdb->zibpay_order = $wpdb->prefix . 'zibpay_order';
	   同文件 :28 又给了 ZibPay::$order_table_name = 'zibpay_order'。
	   9.2 全库没有任何 zib_order 建表语句，旧代码写的 {prefix}zib_order 一定不存在。
	   兼容层 class-zibpay-lite.php:67-70 / :100 建的表同样是 {prefix}zibpay_order，
	   列名与主题一致，所以两条路径可以共用一套字段名。
	   ================================================================ */

	/** 订单表名：优先用主题/兼容层已经登记的名字，绝不硬编码 */
	private static function order_table() {
		global $wpdb;
		/* 主题在 order-class.php:15 就把表名挂到 $wpdb 上了 */
		if (!empty($wpdb->zibpay_order)) return $wpdb->zibpay_order;
		/* 兼容层 class-zibpay-lite.php:67-70 zibpay::tbl('order') → {prefix}zibpay_order */
		if (class_exists('zibpay') && method_exists('zibpay', 'tbl')) return zibpay::tbl('order');
		return $wpdb->prefix . 'zibpay_order';
	}

	/** 订单表是否存在（站点没启用商城时用来保持原有降级路径） */
	private static function order_table_exists() {
		global $wpdb;
		$table = self::order_table();
		return $wpdb->get_var($wpdb->prepare('SHOW TABLES LIKE %s', $table)) === $table;
	}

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

	/* ================================================================
	   售后（对齐主题 after-sale：5 种类型 + 5 种状态，可申请类型由主题判定）
	   ================================================================ */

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
	 * 分享海报数据：标题 / 封面 / 二维码（复用主题 zib_get_qrcode_base64，自带 phpqrcode）
	 * Canvas 绘制交前端做，后端只提供素材。
	 */
	public static function get_poster() {
		$pid = absint($_REQUEST['id'] ?? 0);
		if (!$pid) self::err('缺少内容', 400);
		$post = get_post($pid);
		if (!$post || $post->post_status !== 'publish') self::err('内容不存在', 404);

		$url = get_permalink($post);
		$qr = '';
		if (function_exists('zib_get_qrcode_base64')) {
			$qr = zib_get_qrcode_base64($url);
		}

		$cover = self::post_cover_url($pid, 'large');
		if (!$cover) {
			/* 没封面就取正文第一张图，海报不至于空着 */
			if (preg_match('/<img[^>]+src=["\']([^"\']+)["\']/i', (string)$post->post_content, $m)) {
				$cover = $m[1];
			}
		}

		$siteName = get_bloginfo('name');
		self::ok(array(
			'title'   => get_the_title($post),
			'cover'   => $cover,
			'url'     => $url,
			'qrcode'  => $qr,
			'site'    => $siteName,
			'desc'    => wp_trim_words(wp_strip_all_tags($post->post_excerpt ?: $post->post_content), 40, '…'),
			'author'  => get_the_author_meta('display_name', $post->post_author),
		));
	}

	/**
	 * 热门搜索词：直接用主题维护的 search_keywords（站点每次搜索会自动累加），
	 * 不自己统计一套。
	 */
	public static function hot_search() {
		$words = array();
		if (function_exists('zib_get_search_keywords')) {
			foreach ((array)zib_get_search_keywords() as $k => $v) {
				$text = is_array($v) ? (string)($v['text'] ?? ($v['s'] ?? '')) : (string)$v;
				if ($text !== '') $words[] = $text;
				if (count($words) >= 12) break;
			}
		}
		self::ok(array('words' => $words));
	}

	/* ================================================================
	   内容评分（对齐主题 score_extra / score_deduct）
	   score_detail = {user_id: 分数}，score = 总和；每人最多 ±5
	   ================================================================ */
	/**
	 * 版块管理：列表 / 详情 / 保存
	 *
	 * 复刻 zib_bbs_ajax_save_plate 的校验与落库：
	 *   · 标题 2–10 字、简介 6–60 字
	 *   · 必须选分类，且要有在该分类建版块的权限
	 *   · 新建必须传图标
	 *   · 落库用 wp_insert_post + wp_set_post_terms(plate_cat)
	 *
	 * 图标走 App 已有的 upload_image 先传成 attachment，这里用 ID 关联，
	 * 不再重复实现一遍文件上传（主题的 zib_php_upload 依赖 $_FILES 键名和表单结构）。
	 */
	public static function save_plate() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) self::err('页面已过期，请刷新后重试', 403);

		$plate_id = absint($_REQUEST['plate_id'] ?? 0);

		if ($plate_id) {
			if (function_exists('zib_bbs_current_user_can') && !zib_bbs_current_user_can('plate_edit', $plate_id)) {
				self::err('您没有编辑此版块的权限', 403);
			}
		} else {
			if (function_exists('zib_bbs_current_user_can') && !zib_bbs_current_user_can('plate_add')) {
				self::err('您没有创建版块的权限', 403);
			}
		}

		$cat = absint($_REQUEST['cat'] ?? 0);
		if (!$cat) self::err('请选择版块分类', 400);
		if (function_exists('zib_bbs_current_user_can')
			&& !zib_bbs_current_user_can('select_plate_cat', $cat, $plate_id)) {
			self::err('您没有在此分类创建版块的权限', 403);
		}

		$title = isset($_REQUEST['title']) ? trim(wp_strip_all_tags((string)$_REQUEST['title'])) : '';
		$desc  = isset($_REQUEST['desc']) ? trim(wp_strip_all_tags((string)$_REQUEST['desc'])) : '';
		$type  = sanitize_key($_REQUEST['type'] ?? '');
		$iconId = absint($_REQUEST['icon_id'] ?? 0);

		$len = function ($x) {
			return function_exists('zib_new_strlen') ? zib_new_strlen($x)
				: (function_exists('mb_strlen') ? mb_strlen($x) : strlen($x));
		};

		if ($title === '') self::err('请输入版块标题', 400);
		if ($len($title) > 10) self::err('标题太长，不能超过 10 个字', 400);
		if ($len($title) < 2)  self::err('标题太短，至少 2 个字', 400);
		if ($desc === '') self::err('请输入版块简介', 400);
		if ($len($desc) > 60) self::err('简介太长，不能超过 60 个字', 400);
		if ($len($desc) < 6)  self::err('简介太短，至少 6 个字', 400);

		/* 版块类型白名单
		 *
		 * 不能用 zib_bbs_get_user_can_plate_type()：9.2 里它是**空实现**，
		 * inc/functions/bbs/inc/user.php:35-38 函数体第一行就是 return array();（后面全是死代码），
		 * 而且参数是「是否编辑」布尔值（$is_edit），旧代码却把 $plate_id 传了进去（签名错位）。
		 * 用 isset($allowed[$type]) 判权限 → 只要前端传了 type 就恒假，建/改版块永远 403。
		 *
		 * 主题里同源的两个枚举同样被注释停用：
		 *   inc/functions/bbs/inc/plate.php:35-43  zib_bbs_get_plate_type_options() 也是 return array();
		 *   inc/functions/bbs/action/ajax-plate.php:225 主题自己的保存逻辑用的就是这个空函数，
		 *   所以主题网页端同样存不进类型 —— 这是主题侧的停用功能，不是权限校验。
		 *
		 * 这里按主题死代码里保留的设计枚举做白名单（标准/图片/视频），
		 * 真正的「能不能在某个分类建/改版块」由上面的 plate_add / plate_edit / select_plate_cat
		 * 走 zib_bbs_current_user_can()（inc/functions/bbs/inc/user.php:425 起，实现真实可用）判定。 */
		if ($type !== '') {
			$allowedTypes = array('' => 1, 'image' => 1, 'video' => 1);
			if (!isset($allowedTypes[$type])) self::err('未知的版块类型', 400);
		}

		if (!$plate_id && !$iconId) self::err('请上传版块图标', 400);

		$args = array(
			'ID'           => $plate_id,
			'post_type'    => 'plate',
			'post_title'   => $title,
			'post_status'  => 'publish',
			'post_content' => '',
			'post_excerpt' => $desc,
			'meta_input'   => array('plate_type' => $type),
		);
		if (!$plate_id) $args['post_author'] = get_current_user_id();

		do_action('zib_pre_insert_post', $args);
		$inId = wp_insert_post($args, true);
		if (is_wp_error($inId)) self::err($inId->get_error_message(), 500);

		wp_set_post_terms($inId, array($cat), 'plate_cat');

		/* 图标：设成特色图 */
		if ($iconId) {
			if (function_exists('zib_update_post_meta')) {
				zib_update_post_meta($inId, 'cover_image_id', $iconId);
			} else {
				update_post_meta($inId, 'cover_image_id', $iconId);
			}
			set_post_thumbnail($inId, $iconId);
		}

		self::ok(array(
			'id'    => (int)$inId,
			'msg'   => $plate_id ? '版块已更新' : '版块已创建',
			'url'   => get_permalink($inId),
		));
	}

	/** 版块分类 + 我管理的版块 */
	public static function plate_admin_data() {
		$uid = get_current_user_id();
		$cats = array();
		foreach ((array)get_terms(array('taxonomy' => 'plate_cat', 'hide_empty' => false)) as $t) {
			if (!is_object($t)) continue;
			$can = function_exists('zib_bbs_current_user_can')
				? zib_bbs_current_user_can('select_plate_cat', $t->term_id) : true;
			if (!$can) continue;   /* 没权限的分类不列出来 */
			$cats[] = array('id' => (int)$t->term_id, 'name' => $t->name, 'count' => (int)$t->count);
		}

		/* 我创建或我管理的版块 */
		$mine = array();
		$posts = get_posts(array(
			'post_type'      => 'plate',
			'posts_per_page' => 50,
			'post_status'    => 'publish',
			'author'         => $uid ? $uid : -1,
		));
		foreach ($posts as $p) {
			$iconId = (int)get_post_meta($p->ID, 'cover_image_id', true);
			$mine[] = array(
				'id'    => (int)$p->ID,
				'title' => get_the_title($p),
				'desc'  => (string)$p->post_excerpt,
				'icon'  => $iconId ? (wp_get_attachment_image_url($iconId, 'medium') ?: '') : '',
			);
		}

		self::ok(array(
			'logged' => $uid ? 1 : 0,
			'cats'   => $cats,
			'mine'   => $mine,
			'canAdd' => function_exists('zib_bbs_current_user_can')
				? (zib_bbs_current_user_can('plate_add') ? 1 : 0) : 1,
		));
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
	 * 内容审核（版主 / 管理员）
	 *
	 * 主题 zib_bbs_ajax_plate_or_posts_audit() 的四条路径：
	 *   pending + reject → 保持 pending，必须填驳回原因，通知作者
	 *   pending + 其他   → publish（通过）
	 *   非 pending       → 打回 pending（撤销审核）
	 * 权限用主题的 posts_audit / plate_audit 能力位判定，App 不自己判。
	 */
	public static function audit_post() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) self::err('页面已过期，请刷新后重试', 403);

		$id = absint($_REQUEST['id'] ?? 0);
		$post = get_post($id);
		if (!$post) self::err('内容不存在', 404);

		$method = sanitize_key($_REQUEST['method'] ?? '');
		$reason = isset($_REQUEST['msg']) ? trim(wp_strip_all_tags((string)$_REQUEST['msg'])) : '';

		/* 权限：按 post_type 走主题对应能力位 */
		$cap = ($post->post_type === 'plate') ? 'plate_audit' : 'posts_audit';
		if (function_exists('zib_bbs_current_user_can') && !zib_bbs_current_user_can($cap, $post)) {
			self::err('您没有审核该内容的权限', 403);
		}

		if ($post->post_status === 'pending') {
			if ($method === 'reject') {
				if ($reason === '') self::err('请填写驳回原因或修改建议', 400);
				/* 通知作者
				 *
				 * 9.2 的签名只有 1 个参数：zib_newmsg_publish_to_pending($post)
				 * （inc/functions/message/functions/new.php:345），多传的第二参数会被 PHP 静默丢弃。
				 * 它真正的取数方式：
				 *   :348   if (empty($post->post_author) || empty($_REQUEST['msg_s'])) return;  ← 没有 msg_s 就完全不通知
				 *   :352   $msg = trim(strip_tags($_REQUEST['msg']))                          ← 驳回原因读的是请求里的 msg
				 * 主题自己的审核弹窗也是这么提交的：inc/functions/bbs/inc/edit.php:2386 传 msg_s=1、:2318 传 msg。
				 * 所以这里不传第二参，改为把 msg_s / msg 写进请求再调，保证作者真的收到带原因的待审消息。 */
				if (function_exists('zib_newmsg_publish_to_pending')) {
					$old_msg_s = isset($_REQUEST['msg_s']) ? $_REQUEST['msg_s'] : null;
					$old_msg   = isset($_REQUEST['msg']) ? $_REQUEST['msg'] : null;
					$_REQUEST['msg_s'] = '1';
					$_REQUEST['msg']   = $reason;
					zib_newmsg_publish_to_pending($post);
					/* 还原请求，避免影响同一请求里的后续逻辑 */
					if ($old_msg_s === null) unset($_REQUEST['msg_s']); else $_REQUEST['msg_s'] = $old_msg_s;
					if ($old_msg === null) unset($_REQUEST['msg']); else $_REQUEST['msg'] = $old_msg;
				}
				self::ok(array('status' => 'pending', 'msg' => '已驳回此内容，并已通知作者'));
			}
			$updated = wp_update_post(array('ID' => $post->ID, 'post_status' => 'publish'));
			if (!$updated) self::err('操作失败，请刷新页面重试', 500);
			self::ok(array('status' => 'publish', 'msg' => '内容已审核发布'));
		}

		/* 非 pending → 打回待审 */
		$updated = wp_update_post(array('ID' => $post->ID, 'post_status' => 'pending'));
		if (!$updated) self::err('操作失败，请刷新页面重试', 500);
		self::ok(array('status' => 'pending', 'msg' => '内容已驳回审核'));
	}

	/** 待审核列表（版主后台用） */
	public static function audit_list() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		$uid = get_current_user_id();

		$canAudit = function_exists('zib_bbs_user_can') ? zib_bbs_user_can($uid, 'posts_audit') : false;
		if (!$canAudit && !current_user_can('manage_options')) self::err('您没有审核权限', 403);

		$page = max(1, absint($_REQUEST['page'] ?? 1));
		$per = 20;
		$q = new WP_Query(array(
			'post_type'      => array('forum_post', 'plate'),
			'post_status'    => 'pending',
			'posts_per_page' => $per,
			'paged'          => $page,
			'orderby'        => 'date',
			'order'          => 'ASC',
		));

		$items = array();
		foreach ($q->posts as $p) {
			$author = get_userdata($p->post_author);
			$items[] = array(
				'id'     => (int)$p->ID,
				'type'   => $p->post_type,
				'title'  => get_the_title($p),
				'excerpt'=> mb_substr(wp_strip_all_tags((string)$p->post_content), 0, 80),
				'user'   => $author ? $author->display_name : '匿名',
				'time'   => mysql2date('Y-m-d H:i', $p->post_date),
				'plate'  => (string)get_post_meta($p->ID, 'plate_id', true)
					? get_the_title((int)get_post_meta($p->ID, 'plate_id', true)) : '',
			);
		}
		self::ok(array(
			'items'    => $items,
			'total'    => (int)$q->found_posts,
			'has_more' => $page < (int)$q->max_num_pages,
		));
	}

	/**
	 * 申请成为版主
	 *
	 * 直接调主题的 zib_bbs_apply_moderator_create($plate_id, $desc)：
	 * 它内部会
	 *   · 给 admin 发一条 type=moderator_apply 的消息
	 *   · 给版块作者也发一份（如果作者有审核权限）
	 *   · 按需发邮件
	 *   · 消息里带「立即处理」按钮
	 * 自己拼消息会漏掉作者那份和邮件，而且标题格式也会跟网站端不一致。
	 */
	public static function apply_moderator() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) self::err('页面已过期，请刷新后重试', 403);
		if (!MCP_Security::rate_limit('apply_mod', 3, 3600)) self::err('提交过于频繁，请稍后再试', 429);

		$plate_id = absint($_REQUEST['plate_id'] ?? 0);
		$desc = isset($_REQUEST['desc']) ? trim(wp_strip_all_tags((string)$_REQUEST['desc'])) : '';
		if (!$plate_id) self::err('请选择要申请的版块', 400);

		$plate = get_post($plate_id);
		if (!$plate) self::err('版块不存在', 404);

		/* 已经是版主就不必申请 */
		if (function_exists('zib_bbs_is_the_moderator') && zib_bbs_is_the_moderator($plate_id)) {
			self::err('您已是该版块的版主', 400);
		}

		/* 已有申请在流程中 */
		if (function_exists('zib_bbs_get_apply_moderator_processing') && zib_bbs_get_apply_moderator_processing()) {
			self::err('您的版主申请正在审核中，请耐心等待', 400);
		}

		/* 权限矩阵交给主题判定 */
		if (function_exists('zib_bbs_current_user_can')
			&& !zib_bbs_current_user_can('apply_moderator', $plate_id)) {
			self::err('您没有申请版主的权限', 403);
		}

		if (!function_exists('zib_bbs_apply_moderator_create')) {
			self::err('主题未启用版主申请', 500);
		}

		$ok = zib_bbs_apply_moderator_create($plate_id, $desc);
		if (!$ok) self::err('提交失败，请稍后再试', 500);

		self::ok(array('submitted' => 1, 'msg' => '申请已提交，请等待审核'));
	}

	/** 可申请版主列表 + 当前申请状态 */
	public static function moderator_status() {
		$uid = get_current_user_id();
		if (!$uid) self::ok(array('logged' => 0, 'plates' => array(), 'pending' => 0));

		$plates = array();
		$posts = get_posts(array(
			'post_type'      => 'plate',
			'posts_per_page' => 100,
			'post_status'    => 'publish',
			'orderby'        => 'title',
			'order'          => 'ASC',
		));
		foreach ($posts as $p) {
			$can = function_exists('zib_bbs_current_user_can')
				? zib_bbs_current_user_can('apply_moderator', $p->ID) : true;
			$isMod = function_exists('zib_bbs_is_the_moderator') ? zib_bbs_is_the_moderator($p->ID) : false;
			if (!$can || $isMod) continue;   /* 不能申请或已是版主的就不列出来 */
			$plates[] = array(
				'id'    => (int)$p->ID,
				'name'  => $p->post_title,
				'count' => function_exists('zib_bbs_get_plate_moderator_count')
					? (int)zib_bbs_get_plate_moderator_count($p->ID) : 0,
			);
		}

		$pending = 0;
		$pendingPlate = '';
		if (function_exists('zib_bbs_get_apply_moderator_processing')) {
			$proc = zib_bbs_get_apply_moderator_processing();
			if ($proc) {
				$pending = 1;
				$meta = is_object($proc) && isset($proc->meta) ? (array)$proc->meta : array();
				$pid = (int)($meta['plate_id'] ?? 0);
				if ($pid) $pendingPlate = get_the_title($pid);
			}
		}

		self::ok(array(
			'logged'       => 1,
			'plates'       => $plates,
			'pending'      => $pending,
			'pendingPlate' => $pendingPlate,
		));
	}

	/**
	 * 账号禁封申诉
	 *
	 * 与身份认证同一套套路：把申诉写成一条 type=ban_appeal 的消息发给 admin，
	 * meta.data 存用户填的申诉内容。管理员在后台点「立即处理」审核。
	 *
	 * 关键点：
	 *   · 申诉理由的字段名由表单决定（主题里是 data[name]/data[contact]/data[msg]），
	 *     这里原样透传，不写死字段 —— 否则站长自定义表单后 App 提交会缺字段
	 *   · 用主题的 zib_get_user_ban_appeal_ing() 防重复提交
	 *   · 允许未登录提交：禁封(禁止登录)状态下用户根本登不上，正是最需要申诉的时候
	 */
	public static function ban_appeal() {
		/* P0 契约：申诉必须带写 nonce（游客可先取 get_nonce）；限流在 nonce 之后 */
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('ban_appeal', 3, 3600)) self::err('提交过于频繁，请稍后再试', 429);

		$user_id = absint($_REQUEST['user_id'] ?? 0);
		if (!$user_id) $user_id = get_current_user_id();
		if (!$user_id) self::err('缺少用户信息', 400);

		$user = get_userdata($user_id);
		if (!$user || empty($user->display_name)) self::err('用户不存在', 404);

		if (function_exists('zib_get_user_ban_appeal_ing') && zib_get_user_ban_appeal_ing($user_id)) {
			self::err('您的申诉正在处理中，请耐心等待', 400);
		}

		/* 申诉内容：接受任意字段，全部原样进 meta */
		$data = array();
		$dataHtml = '';
		$raw = $_REQUEST['data'] ?? array();
		if (!is_array($raw) || !$raw) self::err('请填写申诉内容', 400);
		foreach ($raw as $k => $v) {
			$k = sanitize_text_field((string)$k);
			$v = trim(wp_strip_all_tags((string)$v));
			if ($v === '') self::err('请填写' . $k, 400);
			$data[$k] = $v;
			$dataHtml .= esc_html($k) . '：' . esc_html($v) . '<br>';
		}

		if (!class_exists('ZibMsg')) self::err('站点未启用子比消息模块', 500);

		$ban = function_exists('zib_get_user_ban_info') ? zib_get_user_ban_info($user_id) : array();
		$inType = (int)($ban['type'] ?? 0);
		$processUrl = function_exists('zib_get_user_ban_appeal_process_url')
			? zib_get_user_ban_appeal_process_url($user_id) : admin_url('admin.php');

		$con  = '用户：' . $user->display_name . '，正在进行账号禁封申诉<br>';
		$con .= '<div style="border-radius:8px;margin:10px 0;color:#959595;font-size:13px">';
		$con .= '禁封状态：' . ($inType === 2 ? '禁封中(禁止登录)' : '小黑屋禁封中') . '<br>';
		if (!empty($ban['time'])) $con .= '开始时间：' . $ban['time'] . '<br>';
		$con .= '结束时间：' . (!empty($ban['banned_time']) ? $ban['banned_time'] : '永久') . '<br>';
		if (!empty($ban['reason'])) $con .= '禁封原因：' . $ban['reason'] . '<br>';
		if (!empty($ban['desc']))   $con .= '说明：' . $ban['desc'] . '<br>';
		$con .= '</div>' . $dataHtml;
		$con .= '提交时间：' . current_time('Y-m-d H:i:s') . '<br><br>';
		$con .= '您可以点击下方按钮快速处理此申请<br>';
		$con .= '<a target="_blank" class="but jb-blue padding-lg" href="' . esc_url($processUrl) . '">立即处理</a>';

		$title = '有新的账号禁封申诉待处理-用户：' . $user->display_name;
		$ok = ZibMsg::add(array(
			'send_user'    => $user_id,
			'receive_user' => 'admin',
			'type'         => 'ban_appeal',
			'title'        => $title,
			'content'      => $con,
			'meta'         => array('data' => $data, 'time' => current_time('Y-m-d H:i:s')),
		));
		if (!$ok) self::err('提交失败，请稍后再试', 500);

		if (function_exists('_pz') && _pz('email_ban_appeal_to_admin', true) && function_exists('zib_mail_to_admin')) {
			zib_mail_to_admin($title, $con);
		}

		self::ok(array('submitted' => 1, 'msg' => '申诉已提交，请耐心等待'));
	}

	/**
	 * 禁封状态统一载荷（ban_status 与 app_login 封禁失败共用）。
	 * 除基础封禁信息外，同时下发主题申诉表单契约：
	 *  - no_appeal / no_appeal_desc：是否禁止申诉及说明
	 *  - appeal_keys：主题 _pz('ban_appeal_keys') 的自定义字段名列表
	 *  - appeal_desc：申诉页顶部说明（_pz('ban_appeal_desc')）
	 */
	private static function ban_status_payload($uid) {
		$uid = absint($uid);
		$empty = array(
			'banned' => 0, 'type' => 0, 'reason' => '', 'desc' => '', 'time' => '', 'expire' => '', 'pending' => 0,
			'no_appeal' => 0, 'no_appeal_desc' => '', 'appeal_keys' => array(), 'appeal_desc' => '',
		);
		if (!$uid) return $empty;
		$ban = function_exists('zib_get_user_ban_info') ? zib_get_user_ban_info($uid) : array();
		$ban = is_array($ban) ? $ban : array();
		$type = (int)($ban['type'] ?? 0);

		$appeal_keys = array();
		$raw_keys = function_exists('_pz') ? _pz('ban_appeal_keys', array()) : array();
		if (is_array($raw_keys)) {
			foreach ($raw_keys as $item) {
				if (is_array($item)) {
					$label = $item['t'] ?? ($item['title'] ?? ($item['name'] ?? ''));
				} else {
					$label = (string)$item;
				}
				$label = trim(wp_strip_all_tags((string)$label));
				if ($label !== '') $appeal_keys[] = $label;
			}
		}
		$appeal_keys = array_values(array_unique($appeal_keys));

		return array(
			'banned'          => $type ? 1 : 0,
			'type'            => $type,
			'reason'          => (string)($ban['reason'] ?? ''),
			'desc'            => (string)($ban['desc'] ?? ''),
			'time'            => (string)($ban['time'] ?? ''),
			'expire'          => (string)($ban['banned_time'] ?? ''),
			'pending'         => (function_exists('zib_get_user_ban_appeal_ing') && zib_get_user_ban_appeal_ing($uid)) ? 1 : 0,
			'no_appeal'       => !empty($ban['no_appeal']) ? 1 : 0,
			'no_appeal_desc'  => (string)($ban['no_appeal_desc'] ?? ''),
			'appeal_keys'     => $appeal_keys,
			'appeal_desc'     => function_exists('_pz') ? (string)_pz('ban_appeal_desc', '') : '',
		);
	}

	/** 当前用户的禁封状态（用于决定是否显示申诉入口） */
	public static function ban_status() {
		$uid = absint($_REQUEST['user_id'] ?? 0) ?: get_current_user_id();
		self::ok(self::ban_status_payload($uid));
	}

	/**
	 * 实名 / 身份认证
	 *
	 * 主题的流程：把申请写成一条 type=auth_apply 的站内消息发给 admin，
	 * meta 里带 name/desc/msg/img，后台点消息里的「立即处理」去审核。
	 * 所以「提交认证」本质就是发这条消息 —— 不需要另建表。
	 *
	 * 状态查询用主题的 zib_is_user_auth() / zib_get_user_auth_apply_ing()：
	 * 前者表示已认证通过，后者表示有待审申请。
	 */
	public static function auth_apply() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) self::err('页面已过期，请刷新后重试', 403);
		if (!MCP_Security::rate_limit('auth_apply', 5, 3600)) self::err('提交过于频繁，请稍后再试', 429);

		$uid = get_current_user_id();

		if (function_exists('zib_is_user_auth') && zib_is_user_auth($uid)) {
			self::err('您已是认证用户', 400);
		}
		if (function_exists('zib_get_user_auth_apply_ing') && zib_get_user_auth_apply_ing($uid)) {
			self::err('您的申请已提交，请耐心等待审核', 400);
		}

		$name = isset($_REQUEST['name']) ? trim(wp_strip_all_tags((string)$_REQUEST['name'])) : '';
		$desc = isset($_REQUEST['desc']) ? trim(wp_strip_all_tags((string)$_REQUEST['desc'])) : '';
		$msg  = isset($_REQUEST['msg']) ? trim(wp_strip_all_tags((string)$_REQUEST['msg'])) : '';

		if ($name === '') self::err('请输入认证的身份名称', 400);
		$len = function_exists('zib_new_strlen') ? zib_new_strlen($name) : (function_exists('mb_strlen') ? mb_strlen($name) : strlen($name));
		if ($len < 4) self::err('身份名称过短，不能低于 4 个字符', 400);
		if ($len > 16) self::err('身份名称过长，不能超过 16 个字符', 400);

		/* 证明材料：App 端先上传拿到图片 URL，再随申请一起提交 */
		$img = array();
		$raw = $_REQUEST['img'] ?? array();
		if (is_array($raw)) {
			foreach ($raw as $u) {
				$u = esc_url_raw((string)$u);
				if ($u) $img[] = $u;
			}
		}

		if (!class_exists('ZibMsg')) self::err('站点未启用子比消息模块', 500);

		$display = get_userdata($uid)->display_name;
		$processUrl = function_exists('zib_get_user_auth_apply_process_url')
			? zib_get_user_auth_apply_process_url($uid) : admin_url('admin.php');

		$con  = '用户：' . $display . '，正在申请身份认证<br>';
		$con .= '身份名称：' . $name . '<br>';
		if ($desc) $con .= '身份简介：' . $desc . '<br>';
		if ($msg)  $con .= '申请说明：' . $msg . '<br>';
		$con .= '申请时间：' . current_time('Y-m-d H:i:s') . '<br><br>';
		$con .= '您可以点击下方按钮快速处理此申请<br>';
		$con .= '<a target="_blank" class="but jb-blue padding-lg" href="' . esc_url($processUrl) . '">立即处理</a><br>';

		$ok = ZibMsg::add(array(
			'send_user'    => $uid,
			'receive_user' => 'admin',
			'type'         => 'auth_apply',
			'title'        => '有新的身份认证申请待处理-用户：' . $display,
			'content'      => $con,
			'meta'         => array(
				'name' => $name,
				'desc' => $desc,
				'msg'  => $msg,
				'img'  => $img,
				'time' => current_time('Y-m-d H:i:s'),
			),
		));
		if (!$ok) self::err('提交失败，请稍后再试', 500);

		self::ok(array('submitted' => 1, 'msg' => '申请已提交，请等待审核'));
	}

	/** 认证状态 */
	public static function auth_status() {
		$uid = get_current_user_id();
		if (!$uid) self::ok(array('logged' => 0, 'authed' => 0, 'pending' => 0));
		$authed  = function_exists('zib_is_user_auth') ? (zib_is_user_auth($uid) ? 1 : 0) : 0;
		$pending = function_exists('zib_get_user_auth_apply_ing') ? (zib_get_user_auth_apply_ing($uid) ? 1 : 0) : 0;
		$info = mcp_umeta_get($uid, 'auth_info', true);
		self::ok(array(
			'logged'   => 1,
			'authed'   => $authed,
			'pending'  => $pending,
			'name'     => is_array($info) ? (string)($info['name'] ?? '') : (string)$info,
			'desc'     => is_array($info) ? (string)($info['desc'] ?? '') : '',
		));
	}

	/**
	 * 采纳回答（问答帖专用）
	 *
	 * 复刻主题 zib_bbs_answer_adopt()：写两个 meta + 触发 answer_adopted 挂钩
	 * （通知回答者、加积分、改问答状态都挂在这个钩子上）。
	 *
	 * 权限用主题自己的 zib_bbs_current_user_can('question_answer_adopt', $post_id)：
	 * 谁有权采纳由主题的权限矩阵决定（提问者本人 / 版主 / 管理员），App 不自己判。
	 */
	public static function adopt_answer() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) self::err('页面已过期，请刷新后重试', 403);

		$comment_id = absint($_REQUEST['comment_id'] ?? 0);
		$desc = isset($_REQUEST['desc']) ? trim(wp_strip_all_tags((string)$_REQUEST['desc'])) : '';
		if (!$comment_id) self::err('缺少回答', 400);

		$comment = get_comment($comment_id);
		if (!$comment) self::err('当前回答不存在', 404);

		$post_id = (int)$comment->comment_post_ID;

		/* 只有问答帖能采纳 */
		$bbs_type = get_post_meta($post_id, 'bbs_type', true);
		if ($bbs_type !== 'question') self::err('该内容不是问答', 400);

		/* 权限交给主题判定 */
		if (function_exists('zib_bbs_current_user_can')
			&& !zib_bbs_current_user_can('question_answer_adopt', $post_id)) {
			self::err('您没有采纳回答的权限', 403);
		}

		if (wp_get_comment_status($comment) !== 'approved') {
			self::err('当前回答暂未通过审核', 400);
		}

		/* 已采纳过就直接返回，避免重复触发挂钩 */
		if (function_exists('zib_bbs_get_comment_adopted_badeg')) {
			$badge = zib_bbs_get_comment_adopted_badeg($comment_id);
			if ($badge) {
				self::ok(array('adopted' => 1, 'already' => 1, 'msg' => '该回答已采纳'));
			}
		}

		if (function_exists('zib_bbs_answer_adopt')) {
			/* 主题函数内部会 do_action('answer_adopted')，通知/积分/等级都在那里生效 */
			zib_bbs_answer_adopt($comment, $desc);
		} else {
			update_post_meta($post_id, 'question_status', 1);
			update_comment_meta($comment_id, 'adopted', 1);
			do_action('answer_adopted', $comment, $desc);
		}

		self::ok(array('adopted' => 1, 'already' => 0, 'comment_id' => $comment_id, 'msg' => '已采纳'));
	}

	/**
	 * 投票（单选 / 多选 / 双选 PK）
	 *
	 * 复刻主题 zib_bbs_ajax_submit_vote()：vote_data 结构是 {选项索引: [用户ID,...]}。
	 * 主题没有防重复投票：同一用户点两次就会在两个选项里都留下 ID。
	 * App 里补上「已投过就不再投」，与主题 zib_bbs_get_user_voted() 的语义一致
	 * （主题前端也是靠 is_allow = !$user_voted 挡住的）。
	 */
	public static function submit_vote() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) self::err('页面已过期，请刷新后重试', 403);

		$post_id = absint($_REQUEST['id'] ?? 0);
		if (!$post_id) self::err('缺少内容', 400);

		$voted = $_REQUEST['voted'] ?? array();
		$voted = is_array($voted) ? array_map('intval', $voted) : array();
		if (!$voted) self::err('请选择投票选项', 400);

		$opt = function_exists('zib_get_post_meta')
			? zib_get_post_meta($post_id, 'vote_option', true)
			: get_post_meta($post_id, 'vote_option', true);
		if (!is_array($opt) || empty($opt['options']) || count($opt['options']) < 2) {
			self::err('该内容没有投票', 404);
		}
		$opt_count = count($opt['options']);
		$type = $opt['type'] ?? 'single';

		/* 选项索引必须落在合法范围；单选/双选只取第一个 */
		$voted = array_values(array_filter($voted, function ($i) use ($opt_count) {
			return $i >= 0 && $i < $opt_count;
		}));
		if (!$voted) self::err('投票选项无效', 400);
		if ($type !== 'multiple') $voted = array($voted[0]);

		$uid = get_current_user_id();

		$vote_ing = function_exists('zib_get_post_meta')
			? zib_get_post_meta($post_id, 'vote_data', true)
			: get_post_meta($post_id, 'vote_data', true);
		$vote_ing = is_array($vote_ing) ? $vote_ing : array();

		/* 已经投过：返回当前结果，不重复写入 */
		foreach ($vote_ing as $ids) {
			if (in_array($uid, array_map('intval', (array)$ids), true)) {
				self::ok(array('voted' => 0, 'msg' => '你已经投过票了', 'data' => self::vote_result($post_id)));
			}
		}

		foreach ($voted as $idx) {
			$cur = isset($vote_ing[$idx]) ? (array)$vote_ing[$idx] : array();
			$cur[] = $uid;
			$vote_ing[$idx] = $cur;
		}

		if (function_exists('zib_update_post_meta')) {
			zib_update_post_meta($post_id, 'vote_data', $vote_ing);
		} else {
			update_post_meta($post_id, 'vote_data', $vote_ing);
		}

		self::ok(array('voted' => 1, 'mine' => $voted, 'data' => self::vote_result($post_id)));
	}

	/** 投票统计（对应主题 zib_bbs_get_vote_data） */
	public static function vote_result($post_id) {
		$vote_ing = function_exists('zib_get_post_meta')
			? zib_get_post_meta($post_id, 'vote_data', true)
			: get_post_meta($post_id, 'vote_data', true);
		$vote_ing = is_array($vote_ing) ? $vote_ing : array();

		$counts = array();
		$users  = array();
		$all    = 0;
		foreach ($vote_ing as $k => $v) {
			$n = count((array)$v);
			$counts[$k] = $n;
			$all += $n;
			$users = array_merge($users, (array)$v);
		}
		$uid = get_current_user_id();
		return array(
			'counts'  => $counts,
			'all'     => $all,
			'users'   => count(array_unique($users)),
			'mine'    => $uid && in_array($uid, array_map('intval', $users), true) ? 1 : 0,
		);
	}

	/**
	 * 帖子评分（顶/踩）
	 *
	 * 必须与主题 inc/functions/bbs/action/ajax-posts.php 的 zib_bbs_ajax_posts_score() 完全一致：
	 * 除了写 score_detail / score，还要
	 *   · 更新作者的用户总分 user meta 'score'
	 *   · 触发 bbs_user_score_extra / bbs_score_deduct（子比的积分、等级、成就都挂在这）
	 *   · 触发 bbs_score_extra / bbs_score_deduct（通知、动态等）
	 *   · 维护 user_posts_score_sum 缓存
	 * 少做任何一步，用户的积分和等级都不会动 —— 表面「点成功了」，实际账没记上。
	 *
	 * 不能直接调主题那个函数：它内部 wp_send_json_* 会 exit，把整个 App 请求切断。
	 */
	public static function score_post() {
		if (!self::mod_state(mcp_get_opt(), 'mod_score')) self::err('评分功能未开启', 403);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) self::err('页面已过期，请刷新后重试', 403);

		$id     = absint($_REQUEST['id'] ?? 0);
		$action = sanitize_key($_REQUEST['dir'] ?? '') === 'down' ? 'score_deduct' : 'score_extra';
		if (!$id) self::err('缺少内容', 400);

		$post = get_post($id);
		if (!$post || $post->post_status !== 'publish') self::err('内容不存在', 404);

		$user_id = get_current_user_id();

		/* 读明细：主题用 zib_get_post_meta，保持同一读取路径 */
		$score_detail = function_exists('zib_get_post_meta')
			? zib_get_post_meta($id, 'score_detail', true)
			: get_post_meta($id, 'score_detail', true);
		$score_detail = is_array($score_detail) ? $score_detail : array();

		$user_score = isset($score_detail[$user_id]) ? (int)$score_detail[$user_id] : 0;

		if ($action === 'score_extra') {
			$max = (int)apply_filters('bbs_user_score_extra_max', 5, $user_id);
			if (!$max) self::err('您暂无加分权限', 403);
			$new_user_score = $user_score + 1;
			if ($new_user_score > $max) {
				self::ok(array('limited' => 1, 'msg' => '已为该内容加满' . $max . '分', 'mine' => $user_score));
			}
		} else {
			$max = (int)apply_filters('bbs_user_score_deduct_max', 5, $user_id);
			if (!$max) self::err('您暂无减分权限', 403);
			$new_user_score = $user_score - 1;
			if ($new_user_score < -$max) {
				self::ok(array('limited' => 1, 'msg' => '已为该内容扣满' . $max . '分', 'mine' => $user_score));
			}
		}

		$score_detail[$user_id] = $new_user_score;
		$score_detail = array_filter($score_detail);

		if (function_exists('zib_update_post_meta')) {
			zib_update_post_meta($id, 'score_detail', $score_detail);
		} else {
			update_post_meta($id, 'score_detail', $score_detail);
		}

		$new_score = array_sum($score_detail);
		update_post_meta($id, 'score', $new_score);

		/* 作者总分 + 挂钩：积分/等级/通知都在这两步里生效 */
		$author_id = isset($post->post_author) ? (int)$post->post_author : 0;
		$author_score = 0;
		if ($author_id && function_exists('zib_bbs_get_user_posts_meta_sum')) {
			wp_cache_delete($author_id, 'user_posts_score_sum');
			$author_score = zib_bbs_get_user_posts_meta_sum($author_id, 'score');
			mcp_umeta_set($author_id, 'score', $author_score);
			do_action('bbs_user_' . $action, $author_id, $id, $author_score);
			wp_cache_set($author_id, 'user_posts_score_sum', $author_score);
		}
		do_action('bbs_' . $action, $id, $user_id, $new_user_score);

		self::ok(array(
			'limited' => 0,
			'mine'    => $new_user_score,
			'total'   => $new_score,
			'active'  => ($action === 'score_extra' && $new_user_score > 0)
				|| ($action === 'score_deduct' && $new_user_score < 0),
		));
	}

	/* ================================================================
	   黑名单（主题 user meta private_blacklist：被屏蔽的用户 ID 数组）
	   ================================================================ */
	public static function get_blacklist() {
		if (!is_user_logged_in()) self::ok(array('logged' => 0, 'items' => array()));
		$uid = get_current_user_id();
		$ids = (array)mcp_umeta_get($uid, 'private_blacklist', true);
		$ids = array_filter(array_map('absint', $ids));
		$items = array();
		foreach ($ids as $id) {
			$u = get_userdata($id);
			if (!$u) continue;
			$items[] = array(
				'id'     => $id,
				'name'   => $u->display_name,
				'avatar' => mcp_avatar_url($id, 96),
			);
		}
		self::ok(array('logged' => 1, 'items' => $items));
	}

	public static function toggle_blacklist() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) return;
		$target = absint($_REQUEST['user_id'] ?? 0);
		if (!$target) self::err('缺少用户', 400);
		$uid = get_current_user_id();
		if ($target === $uid) self::err('不能屏蔽自己', 400);
		if (!get_userdata($target)) self::err('用户不存在', 404);

		$list = (array)mcp_umeta_get($uid, 'private_blacklist', true);
		$list = array_filter(array_map('absint', $list));
		$exists = in_array($target, $list, true);
		if ($exists) {
			$list = array_values(array_diff($list, array($target)));
		} else {
			$list[] = $target;
		}
		mcp_umeta_set($uid, 'private_blacklist', array_values($list));
		self::ok(array('blocked' => $exists ? 0 : 1, 'total' => count($list)));
	}

	/* ================================================================
	   版块关注（主题 user meta follow_plate，落库走 zib_bbs_follow_plate_toggle）
	   ================================================================ */
	public static function follow_plate() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) return;
		$pid = absint($_REQUEST['id'] ?? 0);
		if (!$pid) self::err('缺少版块', 400);
		$post = get_post($pid);
		if (!$post || $post->post_type !== 'plate') self::err('版块不存在', 404);

		/* 付费关注：主题要求先付钱才能关注，这里如实拦住，不在 App 内绕过 */
		if (function_exists('zib_bbs_get_plate_follow_pay_options')) {
			$opt = zib_bbs_get_plate_follow_pay_options($pid);
			$uid = get_current_user_id();
			$cur = (array)mcp_umeta_get($uid, 'follow_plate', true);
			if (!empty($opt['s']) && !in_array($pid, $cur)) {
				self::err('该版块需要付费关注，请前往网页端完成', 402);
			}
		}

		if (!function_exists('zib_bbs_follow_plate_toggle')) self::err('本站未启用论坛模块', 400);
		$res = zib_bbs_follow_plate_toggle($pid, get_current_user_id());
		if (!is_array($res)) self::err('操作失败', 500);
		self::ok(array(
			'followed' => !empty($res['active']) ? 1 : 0,
			'count'    => (int)($res['count'] ?? get_post_meta($pid, 'follow_count', true)),
		));
	}

	public static function get_follow_plates() {
		if (!is_user_logged_in()) self::ok(array('logged' => 0, 'items' => array()));
		$uid = get_current_user_id();
		$ids = (array)mcp_umeta_get($uid, 'follow_plate', true);
		$ids = array_filter(array_map('absint', $ids));
		$items = array();
		foreach ($ids as $id) {
			$p = get_post($id);
			if (!$p || $p->post_status !== 'publish') continue;
			$items[] = array(
				'id'    => $id,
				'name'  => $p->post_title,
				'desc'  => wp_trim_words(wp_strip_all_tags($p->post_excerpt ?: $p->post_content), 24, '…'),
				'icon'  => self::post_cover_url($id, 'thumbnail'),
				'count' => (int)get_post_meta($id, 'follow_count', true),
			);
		}
		self::ok(array('logged' => 1, 'items' => $items));
	}

	/* ================================================================
	   举报（对齐主题 report_user：原因取自 ban_preset_reason，落库为给 admin 的站内消息）
	   ================================================================ */
	public static function report_reasons() {
		$list = array();
		$args = function_exists('_pz') ? _pz('ban_preset_reason') : array();
		foreach ((array)$args as $v) {
			if (is_array($v) && !empty($v['t'])) $list[] = (string)$v['t'];
			elseif (is_string($v) && $v !== '') $list[] = $v;
		}
		self::ok(array(
			'reasons' => $list,
			'enabled' => (function_exists('_pz') && !_pz('user_report_s', true)) ? 0 : 1,
			'logged'  => is_user_logged_in() ? 1 : 0,
		));
	}

	public static function submit_report() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) return;
		if (!self::mod_state(mcp_get_opt(), 'mod_report')) self::err('本站未开启举报功能', 400);
		if (function_exists('_pz') && !_pz('user_report_s', true)) self::err('本站未开启举报功能', 400);

		$uid = absint($_REQUEST['user_id'] ?? 0);
		$pid = absint($_REQUEST['post_id'] ?? 0);
		if (!$uid && $pid) {
			$uid = (int)get_post_field('post_author', $pid);
		}
		if (!$uid) self::err('缺少被举报对象', 400);
		$user = get_userdata($uid);
		if (!$user) self::err('用户不存在', 404);
		if ($uid === get_current_user_id()) self::err('不能举报自己', 400);
		if (function_exists('zib_current_user_can') && !zib_current_user_can('user_report')) {
			self::err('暂无举报权限', 403);
		}

		$reason = sanitize_text_field(wp_unslash($_REQUEST['reason'] ?? ''));
		if ($reason === '' || $reason === 'other') {
			$reason = sanitize_text_field(wp_unslash($_REQUEST['reason_other'] ?? ''));
		}
		if ($reason === '') self::err('请选择或填写举报原因', 400);
		$desc = sanitize_textarea_field(wp_unslash($_REQUEST['desc'] ?? ''));
		$url  = esc_url_raw(wp_unslash($_REQUEST['url'] ?? ''));

		if (!class_exists('ZibMsg') || !method_exists('ZibMsg', 'add')) {
			self::err('本站未启用消息模块', 400);
		}

		$cur = wp_get_current_user();
		$now = current_time('Y-m-d H:i:s');
		$title = '收到新的不良信息举报-被举报用户：' . $user->display_name;
		$body  = '收到新的不良信息举报<br>';
		$body .= '被举报用户：' . $user->display_name . '<br>';
		$body .= '举报原因：' . $reason . '<br>';
		$body .= ($url ? '违规链接：' . esc_url($url) . '<br>' : '');
		$body .= ($desc ? '举报详情：' . $desc . '<br>' : '');
		$body .= '提交时间：' . $now . '<br>';

		$res = ZibMsg::add(array(
			'send_user'    => get_current_user_id(),
			'receive_user' => 'admin',
			'type'         => 'user_report',
			'title'        => $title,
			'content'      => $body,
			'meta'         => array(
				'report_user_id' => $uid,
				'report_post_id' => $pid,
				'desc'           => $desc,
				'reason'         => $reason,
				'url'            => $url,
				'time'           => $now,
			),
		));
		if (!$res) self::err('提交失败，请稍候再试', 500);
		self::ok(array('ok' => 1));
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

	/**
	 * 商品的优惠活动（对齐主题 shop_discount 分类法）。
	 * 只做「展示可用优惠」，抵扣金额一律由主题的 submit_order 自己算 ——
	 * 优惠的门槛/用户限制/时间限制组合很多，前端重算必错。
	 */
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

	/** 论坛帖管理：精华 / 置顶（复用主题权限与 action）。 */
	public static function post_moderate() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) return;
		if (!MCP_Security::rate_limit('moderate', 30, 60)) self::err('操作过于频繁，请稍后再试', 429);
		$pid = absint($_REQUEST['id'] ?? 0);
		$act = sanitize_key($_REQUEST['act'] ?? '');
		$post = $pid ? get_post($pid) : null;
		if (!$post) self::err('内容不存在', 404);
		if (!in_array($act, array('essence', 'topping', 'comments'), true)) self::err('不支持的操作', 400);
		if ($act === 'comments') {
			if (!function_exists('zib_bbs_current_user_can') || !zib_bbs_current_user_can('comment_close', $pid)) self::err('暂无关闭评论权限', 403);
			$closed = !comments_open($post);
			wp_update_post(array('ID' => $pid, 'comment_status' => $closed ? 'open' : 'closed'));
			self::ok(array('locked' => $closed ? 0 : 1, 'msg' => $closed ? '评论已开启' : '评论已关闭'));
		}
		$cap = $act === 'essence' ? 'posts_essence_set' : 'posts_topping_set';
		if (!function_exists('zib_bbs_current_user_can') || !zib_bbs_current_user_can($cap, $pid)) self::err('暂无此操作权限', 403);
		if ($act === 'essence') {
			$cancel = !empty($_REQUEST['cancel']);
			$val = $cancel ? '' : '1';
			update_post_meta($pid, 'essence', $val);
			do_action('bbs_posts_essence_set', $pid, $val);
			self::ok(array('essence' => $cancel ? 0 : 1, 'msg' => $cancel ? '已取消精华' : '已设为精华'));
		} else {
			$cancel = !empty($_REQUEST['cancel']);
			$topping = $cancel ? 0 : 1;
			update_post_meta($pid, 'topping', $topping);
			do_action('bbs_posts_topping_set', $pid, $topping);
			self::ok(array('topping' => $topping, 'msg' => $topping ? '已置顶' : '已取消置顶'));
		}
	}

	/** 专题列表（主题 topics 分类法）。 */
	public static function get_topics() {
		$out = array();
		if (taxonomy_exists('topics')) {
			$terms = get_terms(array('taxonomy' => 'topics', 'hide_empty' => false, 'number' => 60));
			if (!is_wp_error($terms)) {
				foreach ($terms as $t) {
					$out[] = array(
						'id' => (int)$t->term_id,
						'name' => (string)$t->name,
						'count' => (int)$t->count,
						'desc' => wp_strip_all_tags((string)$t->description),
						'taxonomy' => 'topics',
					);
				}
			}
		}
		self::ok($out);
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

	/** 文章打赏（作者收款码/赞赏文案，主题 post_rewards_s） */
	public static function post_rewards() {
		$pid = absint($_REQUEST['id'] ?? 0);
		$post = $pid ? get_post($pid) : null;
		if (!$post) self::err('内容不存在', 404);
		$enabled = function_exists('_pz') && _pz('post_rewards_s');
		if (!$enabled) self::ok(array('enabled' => 0, 'wechat' => '', 'alipay' => '', 'text' => ''));
		$author = (int)$post->post_author;
		$urls = function_exists('zib_get_user_rewards_img_urls') ? (array)zib_get_user_rewards_img_urls($author) : array();
		$wechat = (string)($urls['weixin'] ?? '');
		$alipay = (string)($urls['alipay'] ?? '');
		self::ok(array(
			'enabled' => ($wechat || $alipay) ? 1 : 0,
			'wechat' => $wechat,
			'alipay' => $alipay,
			'text' => (string)_pz('post_rewards_text', '赞赏'),
			'author' => get_the_author_meta('display_name', $author),
		));
	}

	/** 文章/资源付费购买信息：支付类型、支付方式、submit_order nonce。 */
	public static function post_pay_info() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		$pid = absint($_REQUEST['id'] ?? 0);
		if (!$pid) self::err('缺少内容', 400);
		$zb = get_post_meta($pid, 'posts_zibpay', true);
		$zb = is_string($zb) ? maybe_unserialize($zb) : $zb;
		$payType = is_array($zb) ? (int)($zb['pay_type'] ?? 0) : 0;
		if (!$payType) self::err('当前内容无需购买', 400);
		$methods = array();
		if (function_exists('zibpay_get_payment_methods')) {
			foreach ((array)zibpay_get_payment_methods($payType) as $mk => $mv) {
				$methods[] = array('key' => (string)$mk, 'name' => (string)($mv['name'] ?? $mk));
			}
		}
		self::ok(array(
			'payType' => $payType,
			'payModo' => (string)($zb['pay_modo'] ?? ''),
			'price' => (float)($zb['pay_price'] ?? 0),
			'priceUnit' => (string)($zb['pay_modo'] ?? '') === 'points' ? 'points' : 'money',
			'methods' => $methods,
			'submitNonce' => wp_create_nonce('submit_order'),
		));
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

	/* ================================================================
	   服务端草稿箱：与主题一致，草稿就是 post_status='draft' 的自己的帖子
	   ================================================================ */
	public static function get_drafts() {
		if (!is_user_logged_in()) self::ok(array('logged' => 0, 'items' => array()));
		$uid = get_current_user_id();
		$rows = get_posts(array(
			'post_type'      => array('post', 'forum_post', 'shop_product'),
			'post_status'    => 'draft',
			'author'         => $uid,
			'posts_per_page' => 50,
			'orderby'        => 'modified',
			'order'          => 'DESC',
		));
		$items = array();
		foreach ($rows as $r) {
			$items[] = array(
				'id'      => (int)$r->ID,
				'title'   => $r->post_title !== '' ? $r->post_title : '（无标题草稿）',
				'excerpt' => wp_trim_words(wp_strip_all_tags($r->post_content), 30, '…'),
				/* 原始正文 HTML：App 草稿箱「继续编辑」用，回填发布页 */
				'content' => (string)$r->post_content,
				'type'    => $r->post_type === 'forum_post' ? 'forum' : ($r->post_type === 'shop_product' ? 'shop' : 'post'),
				'time'    => mysql2date('Y-m-d H:i', $r->post_modified),
			);
		}
		self::ok(array('logged' => 1, 'items' => $items));
	}

	public static function save_draft() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) return;
		$uid   = get_current_user_id();
		$pid   = absint($_REQUEST['id'] ?? 0);
		$title = sanitize_text_field(wp_unslash($_REQUEST['title'] ?? ''));
		$body  = wp_kses_post(wp_unslash($_REQUEST['content'] ?? ''));
		$type  = sanitize_key($_REQUEST['type'] ?? 'post');
		$ptype = $type === 'forum' ? 'forum_post' : ($type === 'shop' ? 'shop_product' : 'post');

		/* 有 id 时只允许改自己的草稿 */
		if ($pid) {
			$p = get_post($pid);
			if (!$p || (int)$p->post_author !== $uid) self::err('没有权限修改这篇草稿', 403);
			if ($p->post_status !== 'draft') self::err('这篇内容已经不是草稿了', 400);
			wp_update_post(array('ID' => $pid, 'post_title' => $title, 'post_content' => $body));
		} else {
			$pid = wp_insert_post(array(
				'post_title'   => $title,
				'post_content' => $body,
				'post_status'  => 'draft',
				'post_author'  => $uid,
				'post_type'    => $ptype,
			), true);
			if (is_wp_error($pid)) self::err($pid->get_error_message(), 400);
		}
		self::ok(array('id' => (int)$pid, 'time' => current_time('mysql')));
	}

	public static function del_draft() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) return;
		$uid = get_current_user_id();
		$pid = absint($_REQUEST['id'] ?? 0);
		if (!$pid) self::err('参数错误', 400);
		$p = get_post($pid);
		if (!$p || (int)$p->post_author !== $uid) self::err('没有权限删除这篇草稿', 403);
		if ($p->post_status !== 'draft') self::err('只能删除草稿', 400);
		wp_delete_post($pid, true);
		self::ok(array('id' => $pid));
	}

	/**
	 * 用户资料卡：对齐主题 user_details_data_modal 的字段集，
	 * 但受用户自己的隐私设置（privacy meta）约束，隐私项不返回。
	 */
	public static function get_user_profile() {
		$uid = absint($_REQUEST['id'] ?? 0);
		if (!$uid) {
			/* 没传 id 时按登录名解析，方便从昵称点进来 */
			$n = sanitize_text_field(wp_unslash($_REQUEST['name'] ?? ''));
			if ($n !== '') {
				$u = get_user_by('login', $n) ?: get_user_by('slug', $n);
				if ($u) $uid = (int)$u->ID;
			}
		}
		if (!$uid) self::err('用户不存在', 404);
		$user = get_userdata($uid);
		if (!$user) self::err('用户不存在', 404);

		$isSelf = ($uid === get_current_user_id());
		/* 隐私设置：没登录视为游客，只能看公开项 */
		$privacy = mcp_umeta_get($uid, 'privacy', true);
		$privacy = is_array($privacy) ? $privacy : array();
		$isPublic = function ($key) use ($privacy) {
			return empty($privacy[$key]) || $privacy[$key] === 'public';
		};

		$rows = array();
		$desc = function_exists('get_user_desc') ? get_user_desc($uid, false) : (string)mcp_umeta_get($uid, 'desc', true);
		if ($desc !== '') $rows[] = array('label' => '签名', 'value' => $desc);

		$reg = $user->user_registered;
		if ($reg) {
			$rows[] = array('label' => '注册时间', 'value' => mysql2date('Y-m-d', $reg));
		}
		$last = mcp_umeta_get($uid, 'last_login', true);
		if ($last) $rows[] = array('label' => '最后登录', 'value' => is_numeric($last) ? date_i18n('Y-m-d H:i', $last) : (string)$last);

		$gender = mcp_umeta_get($uid, 'gender', true);
		if ($gender) $rows[] = array('label' => '性别', 'value' => (string)$gender);

		$addr = mcp_umeta_get($uid, 'address', true);
		if ($addr && ($isSelf || $isPublic('address'))) $rows[] = array('label' => '地址', 'value' => (string)$addr);

		/* 社交账号 */
		$social = array(
			'qq'     => 'QQ',
			'weixin' => '微信',
			'weibo'  => '微博',
			'github' => 'Github',
		);
		foreach ($social as $k => $label) {
			$v = mcp_umeta_get($uid, $k, true);
			if ($v && ($isSelf || $isPublic($k))) $rows[] = array('label' => $label, 'value' => (string)$v);
		}

		/* 统计与身份 */
		$lv = 0;
		if (function_exists('zib_get_user_level')) {
			$l = zib_get_user_level($uid);
			if (is_array($l)) $lv = (int)($l['level'] ?? 0);
			elseif (is_numeric($l)) $lv = (int)$l;
		}

		self::ok(array(
			'id'     => $uid,
			'name'   => $user->display_name,
			'avatar' => mcp_avatar_url($uid, 120),
			'avatarBadge' => mcp_avatar_badge($uid),
			'lv'     => $lv,
			'isSelf' => $isSelf ? 1 : 0,
			'following' => self::is_following($uid),
			'medal'  => self::wear_medal_payload($uid),
			'rows'   => $rows,
		));
	}

	/**
	 * 注册开闸状态：是否允许注册、是否强制人机验证。
	 * 站点开了验证码时不在 App 内硬闯 —— 注册请求必须过验证，
	 * 这里如实把状态告诉前端，由前端决定走「App 内注册」还是「去网页注册」。
	 */
	public static function reg_status() {
		$open = (bool)get_option('users_can_register');
		$verify = function_exists('_pz') ? (string)_pz('user_verification_type', 'slider') : '';
		$needVerify = false;
		/* 只在站点把验证绑到注册流程时才算需要 */
		if ($verify && $verify !== 'none') {
			$needVerify = (bool)_pz('user_signup_verification_s', false);
		}
		self::ok(array(
			'open'       => $open ? 1 : 0,
			'needVerify' => $needVerify ? 1 : 0,
			'verifyType' => $verify,
			'minPass'    => 6,
			'logged'     => is_user_logged_in() ? 1 : 0,
			'account'    => self::account_capabilities(),
		));
	}

	/**
	 * App 内注册。字段与主题 user_signup 一致：name / password2 / repassword / email
	 * 站点开启注册验证码时返回 need_verify，让前端引导去网页完成。
	 */
	/** 注册验证码：按主题 user_signup_captch / captch_type 发送邮箱/手机验证码。 */
	public static function signup_send() {
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('signup_send', 5, 600)) self::err('操作过于频繁，请稍后再试', 429);
		$account = self::account_capabilities();
		if (empty($account['signupCaptcha'])) self::err('本站注册无需验证码', 400);
		$type = $account['signupCaptchaType'] === 'phone' ? 'phone' : 'email';
		$target = trim((string)($_REQUEST['target'] ?? ''));
		if ($target === '') self::err($type === 'email' ? '请输入邮箱' : '请输入手机号', 400);
		if ($type === 'email') {
			if (!filter_var($target, FILTER_VALIDATE_EMAIL)) self::err('邮箱格式错误', 400);
			if (email_exists($target)) self::err('该邮箱已注册，请登录', 400);
		} else {
			if (class_exists('ZibSMS') && method_exists('ZibSMS', 'is_phonenumber')) {
				$ok_phone = (bool)ZibSMS::is_phonenumber($target);
				if (!$ok_phone) self::err('手机号码格式有误', 400);
			} elseif (!preg_match('/^1[3-9]\d{9}$/', $target)) {
				self::err('手机号码格式有误', 400);
			}
			if (self::find_user_by_target('phone', $target)) self::err('该手机号已注册，请登录', 400);
		}
		$cdkey = 'mcp_signup_cd_' . $type . '_' . md5(strtolower($target));
		if (get_transient($cdkey)) self::err('验证码发送过于频繁，请稍后再试', 429);
		$code = function_exists('zib_get_captcha') ? (string)zib_get_captcha(6) : (string)random_int(100000, 999999);
		$sent = self::bind_send_code($type, $target, $code, 'signup');
		if (!empty($sent['error'])) self::err((string)($sent['msg'] ?? '验证码发送失败'), 400);
		set_transient('mcp_signup_code_' . $type . '_' . md5(strtolower($target)), array(
			'hash' => password_hash($code, PASSWORD_DEFAULT),
			'target' => $target,
			'exp' => time() + 600,
			'attempts' => 0,
		), 600);
		set_transient($cdkey, 1, 60);
		self::ok(array('sent' => 1, 'type' => $type, 'msg' => '验证码已发送'));
	}

	/** 注册人机验证：按主题 user_verification_type 下发图形验证码或滑块拼图。 */
	public static function signup_captcha() {
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('signup_captcha', 30, 600)) self::err('操作过于频繁，请稍后再试', 429);
		$account = self::account_capabilities();
		if (empty($account['signupVerify'])) self::err('本站注册无需人机验证', 400);
		self::captcha_issue('signup');
	}

	/** 登录人机验证：按主题 user_verification_type 下发图形验证码或滑块拼图。 */
	public static function signin_captcha() {
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('signin_captcha', 30, 600)) self::err('操作过于频繁，请稍后再试', 429);
		$account = self::account_capabilities();
		if (empty($account['signinVerify'])) self::err('本站登录无需人机验证', 400);
		self::captcha_issue('signin');
	}

	/** 生成并下发图形验证码/滑块拼图；$scope=signup|signin，校验时按 token 一次性消费。 */
	private static function captcha_issue($scope) {
		if (!function_exists('imagecreatetruecolor')) self::err('服务器未启用图形验证码组件', 500);
		$theme_type = function_exists('_pz') ? (string)_pz('user_verification_type', 'slider') : 'slider';
		$kind = ($theme_type === 'image') ? 'image' : 'slider';
		$token = bin2hex(random_bytes(16));

		if ($kind === 'image') {
			$chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
			$code = '';
			for ($i = 0; $i < 4; $i++) $code .= $chars[random_int(0, strlen($chars) - 1)];
			$w = 120; $h = 44;
			$img = imagecreatetruecolor($w, $h);
			$bg = imagecolorallocate($img, 246, 247, 250);
			imagefilledrectangle($img, 0, 0, $w, $h, $bg);
			for ($i = 0; $i < 6; $i++) {
				$line = imagecolorallocate($img, random_int(170, 220), random_int(170, 220), random_int(170, 220));
				imageline($img, random_int(0, $w), random_int(0, $h), random_int(0, $w), random_int(0, $h), $line);
			}
			$font = function_exists('get_template_directory') ? get_template_directory() . '/fonts/img-code.ttf' : '';
			for ($i = 0; $i < 4; $i++) {
				$color = imagecolorallocate($img, random_int(30, 120), random_int(30, 120), random_int(30, 120));
				if ($font && is_file($font) && function_exists('imagettftext')) {
					imagettftext($img, 20, random_int(-18, 18), 10 + $i * 26, 31, $color, $font, $code[$i]);
				} else {
					imagestring($img, 5, 12 + $i * 26, 14, $code[$i], $color);
				}
			}
			ob_start();
			imagejpeg($img, null, 86);
			$raw = ob_get_clean();
			imagedestroy($img);
			set_transient('mcp_' . $scope . '_captcha_' . $token, array('kind' => 'image', 'answer' => strtolower($code), 'exp' => time() + 300), 300);
			self::ok(array(
				'type' => 'image', 'token' => $token,
				'img' => 'data:image/jpeg;base64,' . base64_encode((string)$raw),
				'hint' => '请输入图片中的 4 位字符',
			));
		}

		/* 滑块拼图：278x170 背景 + 42x42 拼图块；只下发缺口纵坐标，不下发横坐标 */
		$w = 278; $h = 170; $side = 42;
		$clean = imagecreatetruecolor($w, $h);
		$src = null;
		if (function_exists('get_template_directory')) {
			$files = glob(get_template_directory() . '/img/captcha/*.jpg');
			if (is_array($files) && $files) $src = @imagecreatefromjpeg($files[array_rand($files)]);
		}
		if ($src) {
			imagecopyresampled($clean, $src, 0, 0, 0, 0, $w, $h, imagesx($src), imagesy($src));
			imagedestroy($src);
		} else {
			$c1 = imagecolorallocate($clean, random_int(120, 200), random_int(140, 210), random_int(180, 230));
			imagefilledrectangle($clean, 0, 0, $w, $h, $c1);
			for ($i = 0; $i < 8; $i++) {
				$col = imagecolorallocate($clean, random_int(80, 200), random_int(80, 200), random_int(80, 200));
				imagefilledellipse($clean, random_int(0, $w), random_int(0, $h), random_int(30, 90), random_int(30, 90), $col);
			}
		}
		$x = random_int(70, $w - $side - 10);
		$y = random_int(20, $h - $side - 20);
		$piece = imagecreatetruecolor($side, $side);
		imagecopy($piece, $clean, 0, 0, $x, $y, $side, $side);
		$border = imagecolorallocate($piece, 255, 255, 255);
		imagerectangle($piece, 0, 0, $side - 1, $side - 1, $border);
		$hole = imagecolorallocate($clean, 35, 38, 48);
		imagefilledrectangle($clean, $x, $y, $x + $side - 1, $y + $side - 1, $hole);
		ob_start(); imagejpeg($clean, null, 82); $bg_raw = ob_get_clean();
		ob_start(); imagepng($piece); $piece_raw = ob_get_clean();
		imagedestroy($clean); imagedestroy($piece);
		set_transient('mcp_' . $scope . '_captcha_' . $token, array('kind' => 'slider', 'x' => $x, 'exp' => time() + 300, 'attempts' => 0), 300);
		self::ok(array(
			'type' => 'slider', 'token' => $token,
			'bg' => 'data:image/jpeg;base64,' . base64_encode((string)$bg_raw),
			'piece' => 'data:image/png;base64,' . base64_encode((string)$piece_raw),
			'y' => $y, 'x' => 0, 'width' => $w, 'height' => $h, 'pieceSize' => $side,
			'hint' => '拖动滑块，将拼图块对齐缺口',
		));
	}

	private static function signup_captcha_check() { return self::captcha_check('signup'); }
	private static function signin_captcha_check() { return self::captcha_check('signin'); }

	/** 校验人机验证（一次性消费），$scope=signup|signin；返回 true 或错误消息。 */
	private static function captcha_check($scope) {
		$token = sanitize_text_field(wp_unslash($_REQUEST['captcha_token'] ?? ''));
		if ($token === '') return '请先完成人机验证';
		$key = 'mcp_' . $scope . '_captcha_' . $token;
		$st = get_transient($key);
		if (!is_array($st)) return '人机验证已过期，请刷新后重试';
		if ((int)($st['exp'] ?? 0) < time()) { delete_transient($key); return '人机验证已过期，请刷新后重试'; }
		if (($st['kind'] ?? '') === 'image') {
			$answer = strtolower(trim((string)($_REQUEST['captcha_answer'] ?? '')));
			if ($answer === '' || !hash_equals((string)($st['answer'] ?? ''), $answer)) return '图形验证码错误';
			delete_transient($key);
			return true;
		}
		if (($st['kind'] ?? '') === 'slider') {
			$offset = isset($_REQUEST['captcha_offset']) ? (int)$_REQUEST['captcha_offset'] : -999;
			if (abs($offset - (int)($st['x'] ?? -100)) > 8) {
				$st['attempts'] = (int)($st['attempts'] ?? 0) + 1;
				if ($st['attempts'] >= 5) delete_transient($key);
				else set_transient($key, $st, max(1, (int)$st['exp'] - time()));
				return '滑块位置不正确，请重试';
			}
			delete_transient($key);
			return true;
		}
		delete_transient($key);
		return '人机验证类型不支持';
	}

	/** App 原生注册：邀请码 + 邮箱/手机验证码 + 协议勾选 + 人机验证。 */
	public static function app_register() {
		if (is_user_logged_in()) self::err('你已经登录了', 400);
		$account = self::account_capabilities();
		if (!empty($account['closeSign']) || !empty($account['closeSignup'])) {
			self::err('本站暂未开放注册', 403, array('account' => $account));
		}
		if (!get_option('users_can_register') || empty($account['signupOpen'])) self::err('本站暂未开放注册', 403, array('account' => $account));

		$name  = sanitize_user(wp_unslash($_REQUEST['name'] ?? ''), true);
		$pass  = (string)wp_unslash($_REQUEST['password2'] ?? '');
		$pass2 = (string)wp_unslash($_REQUEST['repassword'] ?? '');
		$emailInput = sanitize_email(wp_unslash($_REQUEST['email'] ?? ''));
		$type = $account['signupCaptchaType'] === 'phone' ? 'phone' : 'email';
		$signupCaptcha = !empty($account['signupCaptcha']);

		if ($name === '') self::err('请填写用户名', 400);
		$passLen = function_exists('mb_strlen') ? mb_strlen($pass) : strlen($pass);
		if ($passLen < 6) self::err('密码至少 6 位', 400);
		$needConfirm = !(!empty($account['signupNoRepass']) && $signupCaptcha);
		if ($needConfirm && $pass !== $pass2) self::err('两次输入的密码不一致', 400);

		/* 邮箱/手机：验证码模式按主题 captch_type 选择目标 */
		$target = '';
		if ($signupCaptcha) {
			if ($type === 'email') {
				$target = $emailInput;
				if ($target === '' || !is_email($target)) self::err('请填写有效的邮箱', 400);
				if (email_exists($target)) self::err('该邮箱已注册，请登录', 400);
			} else {
				$target = trim((string)wp_unslash($_REQUEST['phone'] ?? ''));
				if ($target === '') self::err('请填写手机号', 400);
				if (class_exists('ZibSMS') && method_exists('ZibSMS', 'is_phonenumber')) {
					$ok_phone = (bool)ZibSMS::is_phonenumber($target);
					if (!$ok_phone) self::err('手机号码格式有误', 400);
				} elseif (!preg_match('/^1[3-9]\d{9}$/', $target)) {
					self::err('手机号码格式有误', 400);
				}
				if (self::find_user_by_target('phone', $target)) self::err('该手机号已注册，请登录', 400);
				if ($emailInput === '' || !is_email($emailInput)) self::err('请填写有效的邮箱', 400);
				if (email_exists($emailInput)) self::err('该邮箱已注册，请登录', 400);
			}
			$signupCode = trim((string)wp_unslash($_REQUEST['signup_code'] ?? ''));
			if ($signupCode === '') self::err($type === 'email' ? '请输入邮箱验证码' : '请输入短信验证码', 400);
			$email = $emailInput;
		} else {
			$email = $emailInput;
			if ($email === '' || !is_email($email)) self::err('请填写有效的邮箱', 400);
			if (email_exists($email)) self::err('该邮箱已注册，请登录', 400);
		}

		if (username_exists($name)) self::err('这个用户名已被占用', 400);

		/* 用户协议勾选 */
		if (!empty($account['agreement']) && empty($_REQUEST['agree'])) {
			self::err('请先阅读并同意用户协议和隐私政策', 400);
		}

		/* 邀请码 */
		$inviteObj = false;
		$inviteCode = trim((string)wp_unslash($_REQUEST['invite_code'] ?? ''));
		if (!empty($account['inviteRequired']) && $inviteCode === '') self::err('请输入邀请码', 400);
		if ($inviteCode !== '') {
			if (!function_exists('zib_get_valid_invit_code')) self::err('邀请码验证组件不可用，请稍后再试', 500);
			$code_sql = function_exists('esc_sql') ? esc_sql($inviteCode) : addslashes($inviteCode);
			$inviteObj = zib_get_valid_invit_code($code_sql);
			if (empty($inviteObj->id)) self::err('邀请码无效或已使用', 400);
		}

		/* 人机验证（图形验证码 / 滑块） */
		if (!empty($account['signupVerify'])) {
			$v = self::signup_captcha_check();
			if ($v !== true) self::err((string)$v, 400);
		}

		/* 邮箱/手机验证码放在其他校验之后消费，避免邀请码/协议错误时浪费验证码 */
		if ($signupCaptcha) {
			$code = isset($signupCode) ? $signupCode : '';
			$ckey = 'mcp_signup_code_' . $type . '_' . md5(strtolower($target));
			$stored = get_transient($ckey);
			if (!is_array($stored) || empty($stored['hash'])) self::err('请先获取验证码', 400);
			if ((int)($stored['exp'] ?? 0) < time()) { delete_transient($ckey); self::err('验证码已过期，请重新获取', 400); }
			if (strcasecmp((string)($stored['target'] ?? ''), $target) !== 0) self::err('验证码与账号不匹配', 400);
			if (!password_verify($code, (string)$stored['hash'])) {
				$stored['attempts'] = (int)($stored['attempts'] ?? 0) + 1;
				if ($stored['attempts'] >= 5) delete_transient($ckey);
				else set_transient($ckey, $stored, max(1, (int)$stored['exp'] - time()));
				self::err('验证码错误', 400);
			}
			delete_transient($ckey);
		}

		$uid = wp_create_user($name, $pass, $email);
		if (is_wp_error($uid)) self::err($uid->get_error_message(), 400);
		if (!$uid) self::err('注册失败，请稍后再试', 500);

		$role = get_option('default_role') ?: 'subscriber';
		$u = new WP_User($uid);
		$u->set_role($role);

		if ($inviteObj && function_exists('zib_use_invit_code')) {
			zib_use_invit_code($uid, $inviteObj);
		}
		if ($type === 'phone' && $signupCaptcha) {
			update_user_meta($uid, 'phone_number', $target);
		}

		wp_set_current_user($uid);
		wp_set_auth_cookie($uid, true, is_ssl());
		do_action('wp_login', $name, get_user_by('id', $uid));
		self::ok(array(
			'id' => (int)$uid, 'name' => $name, 'logged' => 1,
			'msg' => '注册成功，欢迎您：' . $name, 'account' => $account,
		));
	}

	/**
	 * 删除自己的评论（对齐主题 trash_comment：
	 * 权限判定用 zib_current_user_can('comment_delete')，进回收站而不是物理删除）
	 */
	public static function del_comment() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) return;
		$cid = absint($_REQUEST['comment_id'] ?? 0);
		if (!$cid) self::err('参数错误', 400);
		$comment = get_comment($cid);
		if (!$comment) self::err('评论不存在', 404);

		$uid = get_current_user_id();
		$can = false;
		if (function_exists('zib_current_user_can')) {
			$can = zib_current_user_can('comment_delete', $comment);
		} else {
			/* 回退判定：作者本人或管理员 */
			$can = ((int)$comment->user_id === $uid) || current_user_can('moderate_comments');
		}
		if (!$can) self::err('没有权限删除这条评论', 403);
		if ($comment->comment_approved === 'trash') self::err('评论已删除', 400);

		if (!wp_trash_comment($cid)) self::err('删除失败', 500);
		self::ok(array('id' => $cid));
	}

	/* ================================================================
	   收货地址簿（直接复用主题的 shop_addresses user meta）
	   ================================================================ */
	private static function human_size($bytes) {
		$b = (float)$bytes;
		if ($b >= 1073741824) return round($b / 1073741824, 1) . ' GB';
		if ($b >= 1048576)    return round($b / 1048576, 1) . ' MB';
		if ($b >= 1024)       return round($b / 1024, 1) . ' KB';
		return $b > 0 ? (int)$b . ' B' : '';
	}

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

	public static function get_forum_tabs() {
		self::$t0 = microtime(true);
		$tabs = array();
		if (function_exists('_pz')) {
			$cfg = _pz('bbs_home_tab', array());
			if (!is_array($cfg)) $cfg = array();
			// ① 固定栏目：follow / synthesis / plate
			foreach (array('follow' => '关注', 'synthesis' => '综合', 'plate' => '版块') as $k => $defaultTitle) {
				if (!empty($cfg[$k])) {
					$tabs[] = array(
						'key'   => $k,
						'title' => !empty($cfg[$k]['title']) ? $cfg[$k]['title'] : $defaultTitle,
						'type'  => $k,
					);
				}
			}
			// ② 可排序子栏目：tabs[]（热门/精华/问答/投票/最新回复…）
			if (!empty($cfg['tabs']) && is_array($cfg['tabs'])) {
				foreach ($cfg['tabs'] as $i => $t) {
					if (!is_array($t)) continue;
					$tabs[] = array(
						'key'      => 'tab' . ($i + 1),
						'title'    => isset($t['title']) ? (string)$t['title'] : ('栏目' . ($i + 1)),
						'type'     => 'posts',
						'style'    => isset($t['style']) ? (string)$t['style'] : 'detail',
						'orderby'  => isset($t['orderby']) ? (string)$t['orderby'] : 'modified',
						'filter'   => isset($t['filter']) && is_array($t['filter']) ? array_values($t['filter']) : array(),
						'bbs_type' => isset($t['bbs_type']) && is_array($t['bbs_type']) ? array_values($t['bbs_type']) : array(),
					);
				}
			}
		}
		// 主题未启用论坛时给最小可用集合，避免前端空
		if (!$tabs) {
			$tabs = array(
				array('key' => 'synthesis', 'title' => '综合', 'type' => 'synthesis'),
				array('key' => 'posts', 'title' => '最新', 'type' => 'posts', 'orderby' => 'modified', 'filter' => array(), 'bbs_type' => array()),
			);
		}
		$active = function_exists('_pz') ? intval(_pz('bbs_home_tab_active_index', 1)) : 1;
		self::ok(array('tabs' => $tabs, 'activeIndex' => $active, 'enabled' => (bool)(function_exists('_pz') ? _pz('bbs_s', true) : false)));
	}

	/**
	 * 商城轮播：插件后台配了就用插件的；没配则读子比主题「幻灯片」小工具（跟随主题）。
	 */
	/**
	 * 给图片地址加版本参数，绕过浏览器/WebView 的长缓存。
	 *
	 * 【背景】WordPress uploads 目录的图片带 `Cache-Control: max-age=14400`（4 小时），
	 * 后台换掉轮播图后 App 仍显示旧图直到缓存过期 —— 表现为「后台换了不生效」。
	 * 这里按「图片地址 + 配置内容」算短哈希拼到 URL：
	 *   配置或图片变了 → 哈希变 → URL 变 → 缓存失效，立即拉新图
	 *   没变 → URL 不变 → 继续吃缓存，不浪费流量
	 */
	public static function bust_img($url, $ctx = null) {
		$url = (string)$url;
		if ($url === '' || strpos($url, 'data:') === 0) return $url;
		/* 只给本站 uploads 的图片加，避免破坏外链图床的签名 URL */
		if (strpos($url, 'uploads') === false) return $url;
		$seed = $url . '|' . (is_array($ctx) ? wp_json_encode($ctx) : (string)$ctx);
		return add_query_arg('mcpv', substr(md5($seed), 0, 8), $url);
	}

	public static function shop_slides_payload($o) {
		$out = array();
		// ① 插件独立配置优先
		if (!empty($o['shop_slides']) && is_array($o['shop_slides'])) {
			foreach ($o['shop_slides'] as $r) {
				$img = isset($r['img']) ? $r['img'] : '';
				if (is_array($img)) $img = isset($img['url']) ? $img['url'] : '';
				if (!$img) continue;
				$out[] = array('img' => self::bust_img($img, $r), 'text' => $r['title'] ?? '', 'url' => $r['url'] ?? '');
			}
		}
		// ② 兜底：读子比幻灯片小工具（主题已有内容时自动跟随）
		if (!$out) {
			$widgets = get_option('widget_ui_slider', array());
			foreach ((array)$widgets as $inst) {
				if (!is_array($inst) || empty($inst['img_ids']) || !is_array($inst['img_ids'])) continue;
				foreach ($inst['img_ids'] as $sl) {
					if (!is_array($sl) || empty($sl['link'])) continue;
					$out[] = array(
						'img'  => self::bust_img($sl['link'], $sl),
						'text' => isset($sl['title']) ? $sl['title'] : '',
						'url'  => isset($sl['url']) ? $sl['url'] : '',
					);
				}
				if ($out) break;   // 用第一个有内容的幻灯片实例
			}
		}
		return $out;
	}

	/** App 开屏广告：游客可访问（启动页在登录前就要展示） */
	public static function splash_ad() {
		$o = mcp_get_opt();
		$on = !empty($o['splash_ad_on']);
		$img = isset($o['splash_ad_img']) ? $o['splash_ad_img'] : '';
		if (is_array($img)) $img = isset($img['url']) ? $img['url'] : '';
		$secs = isset($o['splash_ad_secs']) ? intval($o['splash_ad_secs']) : 3;
		if ($secs < 0) $secs = 0;
		if ($secs > 15) $secs = 15;   /* 上限 15 秒，避免广告太霸道 */
		$data = array(
			'on'   => $on ? 1 : 0,
			'img'  => $on ? (string)$img : '',
			'url'  => $on ? (string)($o['splash_ad_url'] ?? '') : '',
			'text' => $on ? (string)($o['splash_ad_text'] ?? '') : '',
			'secs' => $on ? $secs : 0,     /* 展示秒数：0 = 不自动跳，只能手动跳过 */
		);
		/* 游客接口：走统一缓存头，避免每次冷启动都打一次 */
		if (class_exists('MCP_Security')) MCP_Security::browser_cache_headers();
		wp_send_json(array('code' => 200, 'msg' => 'success', 'data' => $data, 'has_more' => false, 'total' => 0));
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

	/** 商城金刚区：后台配置优先，未配置给默认五项（每项带真实动作） */
	public static function shop_nav_payload($o) {
		$rows = isset($o['shop_nav']) && is_array($o['shop_nav']) ? $o['shop_nav'] : array();
		$list = array();
		foreach ($rows as $r) {
			if (!is_array($r)) continue;
			$name = trim((string)($r['name'] ?? ''));
			if ($name === '' || $name === '新入口') continue;
			$list[] = array(
				'icon'   => $r['icon'] ?? 'grid',
				'name'   => $name,
				'action' => $r['action'] ?? 'filter_all',
				'url'    => $r['url'] ?? '',
				'sort'   => intval($r['sort'] ?? 0),
			);
		}
		if (!$list) {
			$list = array(
				array('icon' => 'fire',  'name' => '热卖榜',   'action' => 'filter_hot', 'url' => '', 'sort' => 1),
				array('icon' => 'star',  'name' => '新品',     'action' => 'filter_new', 'url' => '', 'sort' => 2),
				array('icon' => 'shop',  'name' => '全部商品', 'action' => 'filter_all', 'url' => '', 'sort' => 3),
				array('icon' => 'inbox', 'name' => '我的订单', 'action' => 'go_orders',  'url' => '', 'sort' => 4),
				array('icon' => 'heart', 'name' => '我的收藏', 'action' => 'go_fav',     'url' => '', 'sort' => 5),
			);
		}
		usort($list, function ($a, $b) { return $a['sort'] - $b['sort']; });
		return $list;
	}

	/** DIY 频道：规范化 + 排序 + 补 key（未配置时给一套默认） */
	public static function channels_payload($o) {
		$defaults = array(
			array('on' => 1, 'name' => '首页', 'icon' => 'home', 'type' => 'feed',  'tax' => 0, 'sort' => 1),
			array('on' => 1, 'name' => '论坛', 'icon' => 'chat', 'type' => 'forum', 'tax' => 0, 'sort' => 2),
			array('on' => 1, 'name' => '商城', 'icon' => 'shop', 'type' => 'shop',  'tax' => 0, 'sort' => 3),
			array('on' => 1, 'name' => '我的', 'icon' => 'user', 'type' => 'me',    'tax' => 0, 'sort' => 4),
		);
		$rows = isset($o['channels']) && is_array($o['channels']) ? $o['channels'] : array();

		/* 清洗：CSF repeater 首次保存会把字段默认值写成多行「新频道」，
		   这类脏数据会让底部导航变成一排「新频道」。全部剔除。 */
		$JUNK = array('新频道', '频道', '', 'New', 'new');
		$clean = array();
		foreach ($rows as $r) {
			if (!is_array($r)) continue;
			if (isset($r['on']) && !$r['on']) continue;              // 关闭的跳过
			$name = isset($r['name']) ? trim((string)$r['name']) : '';
			if (in_array($name, $JUNK, true)) continue;              // 垃圾名剔除
			$type = isset($r['type']) ? (string)$r['type'] : '';
			if (!in_array($type, array('feed', 'forum', 'shop', 'cat', 'msg', 'me'), true)) continue;
			$clean[] = array(
				'name' => $name,
				'icon' => isset($r['icon']) && $r['icon'] !== '' ? (string)$r['icon'] : 'grid',
				'type' => $type,
				'tax'  => intval($r['tax'] ?? 0),
				'sort' => intval($r['sort'] ?? 0),
			);
		}

		/* 只有「一个有效频道都没有」才回退默认。
		   原先写的是 count($clean) < 2 —— 用户删到只剩 1 个频道时会被强制回退成 4 个，
		   在后台看起来就是「删不掉」。现在允许 1 个频道生效。 */
		if (count($clean) === 0) $clean = $defaults;

		/* key 一律按类型重新生成（忽略库里可能存坏的 ch1/ch2），
		   这样底部导航的 data-page 始终是 home/forum/shop/msg/me 这类语义值，
		   原有交互、深链、书签都不会失效。 */
		$base = array('feed' => 'home', 'forum' => 'forum', 'shop' => 'shop', 'msg' => 'msg', 'me' => 'me');
		$out = array(); $seen = array();
		foreach ($clean as $i => $r) {
			$baseKey = $r['type'] === 'cat' ? ('cat' . intval($r['tax'])) : (isset($base[$r['type']]) ? $base[$r['type']] : ('ch' . ($i + 1)));
			$key = $baseKey; $n = 1;
			while (isset($seen[$key])) { $n++; $key = $baseKey . $n; }
			$seen[$key] = 1;
			$out[] = array(
				'key'  => $key,
				'name' => $r['name'],
				'icon' => $r['icon'],
				'type' => $r['type'],
				'tax'  => $r['tax'],
				'sort' => $r['sort'],
			);
		}
		usort($out, function ($a, $b) { return $a['sort'] - $b['sort']; });

		/* 不再强制补「我的」入口。
		   【重要】旧实现在这里自动把「我的」加回来（sort=99），用户明明在后台删掉了，
		   App 里却还在 —— 这就是「删除不掉」的直接原因。
		   个人中心改由顶栏固定头像入口进入（见前端 mcmMeBtn），所以删掉底栏「我的」也不影响可用性。 */
		return $out;
	}

	/**
	 * 功能开关守卫：后台关闭某项时，接口直接拒绝（不是只在前端藏按钮）。
	 * $feat 与 mcp_defaults() 的 feat_* 键一一对应。
	 */
	private static function require_feat($feat, $label) {
		$o = mcp_get_opt();
		if (empty($o[$feat])) self::err('站点已关闭' . $label, 403);
	}

	/* ================================================================ 子比原生：资料隐私（privacy user meta） */
	public static function set_privacy() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('privacy', 20, 60)) self::err('操作太快，稍后再试', 429);
		$uid = get_current_user_id();
		// 子比 privacy meta 结构：array('hide_list'=>1,'hide_follow'=>1,...)
		$old = (array)mcp_umeta_get($uid, 'privacy', true);
		$new = is_array($old) ? $old : array();
		// 允许的字段白名单
		$allow = array('hide_list', 'hide_follow', 'hide_like', 'hide_favorite', 'hide_message', 'hide_privacy');
		foreach ($allow as $k) {
			if (isset($_REQUEST[$k])) $new[$k] = intval($_REQUEST[$k]) ? 1 : 0;
		}
		mcp_umeta_set($uid, 'privacy', $new);
		self::ok(array('privacy' => $new));
	}

	/* ================================================================ 子比原生：自定义头像（custom_avatar meta） */
	public static function set_avatar() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('avatar', 10, 60)) self::err('操作太快，稍后再试', 429);
		$url = trim((string)($_REQUEST['url'] ?? ''));
		$uid = get_current_user_id();
		if ($url === '') {
			mcp_umeta_delete($uid, 'custom_avatar');
			mcp_umeta_delete($uid, 'custom_avatar_id');
			self::ok(array('avatar' => ''));
		}
		$url = esc_url_raw($url);
		if (!wp_http_validate_url($url)) self::err('头像地址无效', 400);
		// 必须是本站上传的附件，避免外链盗链
		$att = attachment_url_to_postid($url);
		if (!$att || !get_post($att)) self::err('请先在站内上传图片', 400);
		mcp_umeta_set($uid, 'custom_avatar', $url);
		mcp_umeta_set($uid, 'custom_avatar_id', $att);
		self::ok(array('avatar' => $url));
	}

	/* ================================================================ 编辑资料（昵称 / 签名 / 头像） */
	public static function update_profile() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('update_profile', 10, 60)) self::err('操作太快，稍后再试', 429);
		$uid = get_current_user_id();
		$user = get_userdata($uid);
		if (!$user) self::err('用户不存在', 404);

		$update = array('ID' => $uid);
		$changed = false;

		/* 昵称 → display_name：去空白，长度 2–30（插件无重名限制，直接沿用 WP 显示名） */
		if (array_key_exists('name', $_REQUEST)) {
			$name = trim(sanitize_text_field(wp_unslash((string)$_REQUEST['name'])));
			$len = mb_strlen($name, 'UTF-8');
			if ($len < 2 || $len > 30) self::err('昵称需为 2-30 个字符', 400);
			$update['display_name'] = $name;
			$changed = true;
		}

		/* 签名：子比主题使用 WP 自带 user description（user meta 'description'，
		   见 zibll/inc/functions/user/page.php 与 get_user_desc()），写入同一处 */
		$bioRaw = null;
		if (array_key_exists('desc', $_REQUEST)) {
			$bioRaw = $_REQUEST['desc'];
		} elseif (array_key_exists('bio', $_REQUEST)) {
			$bioRaw = $_REQUEST['bio'];
		}
		if ($bioRaw !== null) {
			$bio = trim(sanitize_textarea_field(wp_unslash((string)$bioRaw)));
			if (mb_strlen($bio, 'UTF-8') > 200) $bio = mb_substr($bio, 0, 200, 'UTF-8');
			$update['description'] = $bio;
			$changed = true;
		}

		$avatar = null;
		/* 头像：必须是本站上传的附件（与 set_avatar 同一套校验与 meta） */
		if (array_key_exists('avatar', $_REQUEST)) {
			$url = trim((string)$_REQUEST['avatar']);
			if ($url === '') {
				mcp_umeta_delete($uid, 'custom_avatar');
				mcp_umeta_delete($uid, 'custom_avatar_id');
				$avatar = '';
			} else {
				$url = esc_url_raw($url);
				if (!wp_http_validate_url($url)) self::err('头像地址无效', 400);
				$att = attachment_url_to_postid($url);
				if (!$att || !get_post($att)) self::err('请先在站内上传图片', 400);
				mcp_umeta_set($uid, 'custom_avatar', $url);
				mcp_umeta_set($uid, 'custom_avatar_id', $att);
				$avatar = $url;
			}
		}

		if ($changed) {
			$ret = wp_update_user($update);
			if (is_wp_error($ret)) self::err('保存失败：' . $ret->get_error_message(), 400);
		}

		if ($avatar === null) {
			$custom = (string)mcp_umeta_get($uid, 'custom_avatar', true);
			$avatar = $custom !== '' ? $custom : mcp_avatar_url($uid, 120);
		}
		$fresh = get_userdata($uid);
		self::ok(array(
			'name'   => $fresh ? $fresh->display_name : $user->display_name,
			'desc'   => (string)mcp_umeta_get($uid, 'description', true),
			'avatar' => $avatar,
		));
	}

	/* ================================================================ 子比原生：签到（直接调 zib_user_checkin，积分与钩子全部生效） */
	public static function user_checkin() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('checkin', 5, 60)) self::err('操作太快，稍后再试', 429);
		$uid = get_current_user_id();
		if (!function_exists('zib_user_checkin')) self::err('站点未启用子比签到功能', 400);
		if (function_exists('zib_user_is_checkined') && zib_user_is_checkined($uid)) {
			self::ok(array('checked' => true, 'msg' => '今日已签到', 'detail' => self::checkin_detail($uid)));
		}
		zib_user_checkin($uid);   // 子比原生签到：写 checkin_detail、连续天数、积分、触发 user_checkined
		self::ok(array('checked' => true, 'msg' => '签到成功', 'detail' => self::checkin_detail($uid)));
	}

	private static function checkin_detail($uid) {
		$max = function_exists('zib_get_user_checkin_reward_continuous_max_day') ? (int)zib_get_user_checkin_reward_continuous_max_day() : 7;
		/* 【修正】旧实现 continuous = count(checkin_reward_days)，那是「本周期内已奖励的天数」
		   （满 7 天会被主题重置），不是连续签到天数。连续天数主题单独存在 checkin_continuous_day，
		   用 zib_get_user_checkin_continuous_day() 读取，与网站端「已连续签到 N 天」口径一致。 */
		$continuous = function_exists('zib_get_user_checkin_continuous_day')
			? (int)zib_get_user_checkin_continuous_day($uid)
			: (int)self::checkin_meta($uid, 'checkin_continuous_day');
		$today = self::checkin_today_reward($uid);
		return array(
			'all'        => function_exists('zib_get_user_checkin_all_day') ? (int)zib_get_user_checkin_all_day($uid) : (int)self::checkin_meta($uid, 'checkin_all_day'),
			'continuous' => $continuous,
			'max'        => $max,
			'today'      => $today,   // 本次签到所得奖励 {points, integral, day}；未签到时为今天可得
		);
	}

	/* ================================================================ 签到页数据（mobile_community_checkin_info，登录 + 游客） */

	/** 读签到相关 user meta：优先走主题 zib_get_user_meta（与主题读写路径一致），主题不在时退回 WP 原生 */
	private static function checkin_meta($uid, $key) {
		$v = function_exists('zib_get_user_meta') ? zib_get_user_meta($uid, $key, true) : mcp_umeta_get($uid, $key, true);
		return $v;
	}

	/** 连续奖励周期天数（主题固定 7） */
	private static function checkin_cycle_max() {
		return function_exists('zib_get_user_checkin_reward_continuous_max_day') ? (int)zib_get_user_checkin_reward_continuous_max_day() : 7;
	}

	/**
	 * 奖励表：第 1 天取 checkin_reward_points / checkin_reward_integral，
	 * 第 2..max 天取 continuous_checkin_reward 的 points_N / integral_N（与主题 zib_get_user_checkin_should_reward 同源）。
	 * 游客也按配置下发，供登录页预览。
	 */
	private static function checkin_reward_table() {
		$max  = self::checkin_cycle_max();
		$list = array();
		for ($day = 1; $day <= $max; $day++) {
			if ($day === 1) {
				$points   = (int)self::theme_pz('checkin_reward_points', 0);
				$integral = (int)self::theme_pz('checkin_reward_integral', 0);
			} else {
				$points   = (int)self::theme_pz('continuous_checkin_reward', 0, 'points_' . $day);
				$integral = (int)self::theme_pz('continuous_checkin_reward', 0, 'integral_' . $day);
			}
			$list[] = array('day' => $day, 'points' => $points, 'integral' => $integral);
		}
		return $list;
	}

	/**
	 * 下一次签到的奖励与「周期第几天」。
	 * 主题逻辑：day = zib_get_user_checkin_reward_continuous_day($uid) + 1，大于 max 则回到 1。
	 * 已签到时该值即「明天」在周期中的位置；未签到时即今天的位置。
	 */
	private static function checkin_next_reward($uid, $fallback_day = 1) {
		$day = (int)$fallback_day;
		if ($uid && function_exists('zib_get_user_checkin_reward_continuous_day')) {
			$day = (int)zib_get_user_checkin_reward_continuous_day($uid) + 1;
		}
		$max = self::checkin_cycle_max();
		if ($day > $max || $day < 1) $day = 1;

		$reward = array('points' => 0, 'integral' => 0);
		if ($uid && function_exists('zib_get_user_checkin_should_reward')) {
			$sr    = zib_get_user_checkin_should_reward($uid);
			$reward = array(
				'points'   => (int)($sr['points'] ?? 0),
				'integral' => (int)($sr['integral'] ?? 0),
			);
			$day = isset($sr['continuous_day']) ? (int)$sr['continuous_day'] : $day;
			if ($day > $max || $day < 1) $day = 1;
		} else {
			/* 主题函数缺失：按配置表自己算 */
			$table = self::checkin_reward_table();
			if (isset($table[$day - 1])) {
				$reward = array('points' => $table[$day - 1]['points'], 'integral' => $table[$day - 1]['integral']);
			}
		}
		return array('points' => $reward['points'], 'integral' => $reward['integral'], 'day' => $day);
	}

	/**
	 * 今日奖励：已签到 → checkin_detail[今天] 实得；未签到 → 今天签到可得（should_reward）。
	 * 返回 {points, integral, day}，day 为今天在周期中的位置。
	 */
	private static function checkin_today_reward($uid) {
		$today = date('Y-m-d', strtotime((string)current_time('mysql')));
		$detail = (array)self::checkin_meta($uid, 'checkin_detail');
		$row = (is_array($detail) && isset($detail[$today]) && is_array($detail[$today])) ? $detail[$today] : null;
		if ($row) {
			/* 今天已签：周期位置 = 本周期已奖励天数（含今天） */
			$day = function_exists('zib_get_user_checkin_reward_continuous_day') ? (int)zib_get_user_checkin_reward_continuous_day($uid) : 0;
			if ($day < 1) $day = 1;
			return array('points' => (int)($row['points'] ?? 0), 'integral' => (int)($row['integral'] ?? 0), 'day' => $day);
		}
		return self::checkin_next_reward($uid, 1);
	}

	/** 最近签到记录：checkin_detail = ['Y-m-d' => {integral, points, time}]，按日期倒序，最多 30 条 */
	private static function checkin_records($uid) {
		$detail = self::checkin_meta($uid, 'checkin_detail');
		if (!is_array($detail) || !$detail) return array();
		krsort($detail, SORT_STRING);   // 键是 Y-m-d，字符串倒序即日期倒序
		$out = array();
		foreach ($detail as $date => $row) {
			if (!is_array($row)) continue;
			$out[] = array(
				'date'     => (string)$date,
				'points'   => (int)($row['points'] ?? 0),
				'integral' => (int)($row['integral'] ?? 0),
				'time'     => (string)($row['time'] ?? ''),
			);
			if (count($out) >= 30) break;
		}
		return $out;
	}

	/**
	 * mobile_community_checkin_info（登录 + 游客）
	 *
	 * data 字段（原生签到页按此渲染）：
	 *   isLogin    是否登录
	 *   enabled    主题是否开启签到（checkin_s）
	 *   checked    今日是否已签到
	 *   all        累计签到天数            zib_get_user_checkin_all_day
	 *   continuous 当前连续签到天数        zib_get_user_checkin_continuous_day
	 *   max        连续奖励周期（7）        zib_get_user_checkin_reward_continuous_max_day
	 *   today      {points, integral, day} 今日已得奖励；未签到时为今天可得
	 *   next       {points, integral, day} 下一次签到（已签到=明天）的奖励与周期位置
	 *   rewards    [{day, points, integral}] × max  周期内每天奖励
	 *   records    [{date, points, integral, time}] 最近 30 条，日期倒序
	 *   points     积分余额 zibpay_get_user_points
	 *   integral   经验值   zib_get_user_integral
	 *   level      等级     zib_get_user_level
	 * 游客：isLogin=false，checked=false，数值字段为 0，records 为空，rewards / max / enabled 仍按配置下发。
	 */
	public static function checkin_info() {
		self::$t0 = microtime(true);
		$uid      = get_current_user_id();
		$is_login = ($uid && is_user_logged_in());

		$enabled = (bool)self::theme_pz('checkin_s', false);
		$max     = self::checkin_cycle_max();
		$rewards = self::checkin_reward_table();

		if (!$is_login) {
			$first = isset($rewards[0]) ? $rewards[0] : array('points' => 0, 'integral' => 0);
			self::ok(apply_filters('mcp_checkin_info', array(
				'isLogin'    => false,
				'enabled'    => $enabled,
				'checked'    => false,
				'all'        => 0,
				'continuous' => 0,
				'max'        => $max,
				'today'      => array('points' => 0, 'integral' => 0, 'day' => 1),
				'next'       => array('points' => $first['points'], 'integral' => $first['integral'], 'day' => 1),
				'rewards'    => $rewards,
				'records'    => array(),
				'points'     => 0,
				'integral'   => 0,
				'level'      => 0,
			), 0));
		}

		if (function_exists('zib_get_user_the_checkin_details')) {
			$checked = (bool)zib_get_user_the_checkin_details($uid);
		} else {
			/* 主题函数缺失：直接看 checkin_detail 里有没有今天 */
			$today  = date('Y-m-d', strtotime((string)current_time('mysql')));
			$detail = (array)self::checkin_meta($uid, 'checkin_detail');
			$checked = isset($detail[$today]);
		}

		$all = function_exists('zib_get_user_checkin_all_day') ? (int)zib_get_user_checkin_all_day($uid) : (int)self::checkin_meta($uid, 'checkin_all_day');
		$continuous = function_exists('zib_get_user_checkin_continuous_day')
			? (int)zib_get_user_checkin_continuous_day($uid)
			: (int)self::checkin_meta($uid, 'checkin_continuous_day');

		$points   = function_exists('zibpay_get_user_points') ? (int)zibpay_get_user_points($uid) : (int)mcp_umeta_get($uid, 'points', true);
		$integral = function_exists('zib_get_user_integral') ? (int)zib_get_user_integral($uid) : (int)mcp_umeta_get($uid, 'level_integral', true);
		if (function_exists('zib_get_user_level')) {
			$level = (int)zib_get_user_level($uid);
		} else {
			$level = (int)mcp_umeta_get($uid, 'level', true);
		}
		if ($level < 1) $level = 1;

		self::ok(apply_filters('mcp_checkin_info', array(
			'isLogin'    => true,
			'enabled'    => $enabled,
			'checked'    => $checked,
			'all'        => $all,
			'continuous' => $continuous,
			'max'        => $max,
			'today'      => self::checkin_today_reward($uid),
			'next'       => self::checkin_next_reward($uid, 1),
			'rewards'    => $rewards,
			'records'    => self::checkin_records($uid),
			'points'     => $points,
			'integral'   => $integral,
			'level'      => $level,
		), $uid));
	}

	/* ================================================================ 子比原生：获赞 / 关注 / 粉丝 列表 */
	public static function get_user_list() {
		self::$t0 = microtime(true);
		$type = sanitize_key($_REQUEST['type'] ?? 'follow');
		$uid  = absint($_REQUEST['uid'] ?? 0);
		if (!$uid) $uid = get_current_user_id();
		if (!$uid) self::err('请先登录', 401);
		$me  = get_current_user_id();
		$own = ($uid === $me);

		$ids = array(); $metaKey = '';
		switch ($type) {
			case 'follow':   $metaKey = 'follow-user';   break;
			case 'followed': $metaKey = 'followed-user'; break;
			case 'liked':    $metaKey = 'like-posts';    break;
			case 'fav':      $metaKey = 'favorite-posts'; break;
			default: self::err('类型无效', 400);
		}
		$ids = array_values(array_filter(array_map('intval', (array)mcp_umeta_get($uid, $metaKey, true))));

		// 获赞/收藏是帖子列表
		if ($type === 'liked' || $type === 'fav') {
			$posts = $ids ? get_posts(array('post__in' => $ids, 'post_type' => 'post', 'posts_per_page' => 30, 'post_status' => 'publish')) : array();
			$items = array();
			foreach ($posts as $p) {
				$items[] = array(
					'id'    => $p->ID,
					'title' => $p->post_title,
					'desc'  => wp_trim_words(wp_strip_all_tags($p->post_content), 40, '…'),
					'cover' => self::post_cover_url($p, 'thumbnail'),
					'time'  => mysql2date('m/d H:i', $p->post_date),
					'likes' => intval(get_post_meta($p->ID, 'like', true)),
				);
			}
			self::ok(array('type' => $type, 'items' => $items, 'isPost' => true));
		}

		// 关注/粉丝是用户列表
		$users = $ids ? get_users(array('include' => $ids, 'number' => 50, 'orderby' => 'display_name')) : array();
		$items = array();
		foreach ($users as $u) {
			$items[] = array(
				'id'     => (int)$u->ID,
				'name'   => $u->display_name,
				'avatar' => mcp_avatar_url($u->ID, 96),
				'lv'     => (int)mcp_umeta_get($u->ID, 'level', true),
				'desc'   => (string)mcp_umeta_get($u->ID, 'description', true),
			);
		}
		self::ok(array('type' => $type, 'items' => $items, 'isPost' => false));
	}

	/* ================================================================ 子比原生点赞/收藏切换（可直接复用其 meta 与钩子） */
	private static function zibll_toggle($userMeta, $countKey, $pid) {
		$uid  = get_current_user_id();
		$list = (array)mcp_umeta_get($uid, $userMeta, true);
		$list = array_values(array_filter(array_map('intval', $list)));
		$has  = in_array($pid, $list, true);
		$g    = intval(get_post_meta($pid, $countKey, true));

		if ($has) {
			$list  = array_values(array_diff($list, array($pid)));
			$count = max(0, $g - 1);
			mcp_umeta_set($uid, $userMeta, $list);
			update_post_meta($pid, $countKey, $count);
		} else {
			$list[] = $pid;
			$count  = $g + 1;
			mcp_umeta_set($uid, $userMeta, $list);
			update_post_meta($pid, $countKey, $count);
			// 关键：触发子比钩子 → 积分/等级/消息通知/第三方扩展全部生效
			do_action($userMeta, $pid, $count, $uid);
		}
		return array('active' => !$has, 'count' => $count);
	}

	/* ================================================================ 收藏（子比 favorite-posts） */
	public static function favorite_post() {
		self::require_feat('feat_fav', '收藏');
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('登录后才能收藏', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('fav', 30, 60)) self::err('操作太快，稍后再试', 429);
		$pid = absint($_REQUEST['id'] ?? 0);
		$post = $pid ? get_post($pid) : null;
		if (!$post) self::err('内容不存在', 404);
		$r = self::zibll_toggle('favorite-posts', 'favorite', $pid);
		self::ok(array('faved' => $r['active'], 'count' => $r['count']));
	}

	/* ================================================================ 关注用户（子比 follow-user / followed-user） */
	/**
	 * 当前登录用户是否已关注目标用户。
	 * 与 follow_user() 共用同一份存储：关注者 meta `follow-user`（元素为目标用户 ID）。
	 * 未登录、目标无效或查看自己时恒为 false；结果按请求实时计算，不进入缓存。
	 */
	private static function is_following($target) {
		$target = (int)$target;
		$me     = (int)get_current_user_id();
		if (!$me || !$target || $me === $target) return false;
		$mine = (array)mcp_umeta_get($me, 'follow-user', true);
		$mine = array_values(array_filter(array_map('intval', $mine)));
		return in_array($target, $mine, true);
	}

	public static function follow_user() {
		self::require_feat('feat_follow', '关注');
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('登录后才能关注', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('follow', 30, 60)) self::err('操作太快，稍后再试', 429);
		$uid    = get_current_user_id();
		$target = absint($_REQUEST['id'] ?? 0);
		if (!$target || $target === $uid) self::err('不能关注自己', 400);
		if (!get_userdata($target)) self::err('用户不存在', 404);

		$mine   = (array)mcp_umeta_get($uid, 'follow-user', true);
		$theirs = (array)mcp_umeta_get($target, 'followed-user', true);
		$mine   = array_values(array_filter(array_map('intval', $mine)));
		$theirs = array_values(array_filter(array_map('intval', $theirs)));
		$has    = in_array($target, $mine, true);

		if ($has) {
			$mine   = array_values(array_diff($mine, array($target)));
			$theirs = array_values(array_diff($theirs, array($uid)));
			$active = false;
		} else {
			$mine[]   = $target;
			$theirs[] = $uid;
			$active   = true;
		}
		mcp_umeta_set($uid, 'follow-user', array_unique($mine));
		mcp_umeta_set($target, 'followed-user', array_unique($theirs));
		// 清掉主题的关注/粉丝计数缓存，下一次主题侧读取立即拿到新数字
		if (function_exists('wp_cache_delete')) {
			wp_cache_delete($uid, 'user_follow_count');
			wp_cache_delete($target, 'user_followed_count');
		}
		if ($active) {
			// 触发子比钩子 → 新粉丝消息、积分、等级
			do_action('follow-user', $uid, $target, count(array_unique($mine)), count(array_unique($theirs)));
		}
		self::ok(array('following' => $active, 'follow' => count(array_unique($mine)), 'fans' => count(array_unique($theirs))));
	}

	/* ================================================================ App 功能：图片上传（发布封面） */
	public static function upload_image() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('upload', 20, 300)) self::err('上传过于频繁', 429);
		if (empty($_FILES['file'])) self::err('未选择文件', 400);

		require_once ABSPATH . 'wp-admin/includes/file.php';
		require_once ABSPATH . 'wp-admin/includes/image.php';
		require_once ABSPATH . 'wp-admin/includes/media.php';

		$ft = wp_check_filetype_and_ext($_FILES['file']['tmp_name'], $_FILES['file']['name']);
		if (empty($ft['type']) || strpos($ft['type'], 'image/') !== 0) self::err('仅支持图片文件', 400);
		if ($_FILES['file']['size'] > 8 * 1024 * 1024) self::err('图片不能超过 8MB', 400);

		$up = wp_handle_upload($_FILES['file'], array('test_form' => false));
		if (!is_array($up) || isset($up['error'])) self::err('上传失败：' . (is_array($up) ? $up['error'] : '未知错误'), 400);

		$aid = wp_insert_attachment(array(
			'post_mime_type' => $up['type'],
			'post_title'     => sanitize_file_name(basename($up['file'])),
			'post_status'    => 'inherit',
		), $up['file']);
		if (is_wp_error($aid)) self::err('附件写入失败', 400);
		wp_update_attachment_metadata($aid, wp_generate_attachment_metadata($aid, $up['file']));
		self::ok(array('id' => intval($aid), 'url' => wp_get_attachment_url($aid)));
	}

	/* ================================================================ App 原生化：发布帖子 */
	public static function create_post() {
		self::require_feat('feat_publish', '发布');
		/* 发布类型白名单：后台开放哪些类型，就只能发哪些 */
		$reqType = isset($_REQUEST['type']) ? sanitize_key($_REQUEST['type']) : 'post';
		/* 开放类型：以三个独立开关为准（pub_post / pub_forum / pub_shop）。
		   旧版 publish_types 数组作为兜底，保证升级后老配置不失效。 */
		$o2 = mcp_get_opt();
		$allowKeys = array();
		if (isset($o2['pub_post']) || isset($o2['pub_forum']) || isset($o2['pub_shop'])) {
			if (!empty($o2['pub_post']))  $allowKeys[] = 'post';
			if (!empty($o2['pub_forum'])) $allowKeys[] = 'forum';
			if (!empty($o2['pub_shop']))  $allowKeys[] = 'shop';
		} else {
			$allowTypes = (array)mcp_get_opt('publish_types');
			foreach ($allowTypes as $k => $v) {
				if (is_string($k)) { if ($v) $allowKeys[] = $k; }
				elseif (is_string($v)) { $allowKeys[] = $v; }
			}
		}
		/* 不再兜底放行「文章」：三个开关全关（或旧版 publish_types 为空）时直接拒绝。
		   零配置保护由 mcp_defaults() 的 pub_post => 1 保证。 */
		if (!$allowKeys) self::err('站点未开放任何发布类型', 403);
		if (!in_array($reqType, $allowKeys, true)) {
			self::err('站点未开放该发布类型', 403);
		}
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('post', 3, 3600)) self::err('发布过于频繁，每小时最多 3 篇', 429);
		$title = sanitize_text_field(wp_unslash($_REQUEST['title'] ?? ''));
		$content = trim((string)wp_kses_post(wp_unslash($_REQUEST['content'] ?? '')));
		$cat = absint($_REQUEST['cat'] ?? 0);
		if ($title === '' || $content === '') self::err('标题和正文不能为空', 400);
		// 发布类型：post=文章 / forum=论坛帖(forum_post) / shop=商品(shop_product)
		$ptype = sanitize_key($_REQUEST['type'] ?? 'post');
		if (!in_array($ptype, array('post', 'forum', 'shop'), true)) $ptype = 'post';
		$postType = 'post';
		if ($ptype === 'forum') {
			if (!post_type_exists('forum_post')) self::err('本站未启用子比论坛模块', 400);
			$postType = 'forum_post';
		} elseif ($ptype === 'shop') {
			if (!post_type_exists('shop_product')) self::err('本站未启用子比商城模块', 400);
			$postType = 'shop_product';
		}
		// 文章按权限决定发布/待审；论坛帖与商品要求具备对应权限
		if ($ptype === 'post') {
			$status = current_user_can('publish_posts') ? 'publish' : 'pending';
		} else {
			$status = current_user_can('publish_posts') ? 'publish' : 'pending';
		}

		$ins = array(
			'post_title'   => $title,
			'post_content' => $content,
			'post_status'  => $status,
			'post_author'  => get_current_user_id(),
			'post_type'    => $postType,
		);
		/* 商品：对齐子比 product_config 的全部可用字段
		   （后台有 17 个键，这里覆盖 App 端能合理编辑的那部分） */
		if ($ptype === 'shop') {
			$price = isset($_REQUEST['price']) ? (float)$_REQUEST['price'] : 0;
			if ($price < 0) $price = 0;

			$cfg = array(
				'start_price' => $price,
				'pay_modo'    => (isset($_REQUEST['shop_pay_modo']) && sanitize_key($_REQUEST['shop_pay_modo']) === 'points') ? 'points' : 'money',
				'stock_type'  => (isset($_REQUEST['stock_type']) && sanitize_key($_REQUEST['stock_type']) === 'opts') ? 'opts' : 'all',
				'stock_all'   => isset($_REQUEST['stock_all']) ? max(0, intval($_REQUEST['stock_all'])) : 999,
				'shipping_type' => sanitize_key($_REQUEST['shipping_type'] ?? 'virtual'),
			);
			if (!in_array($cfg['shipping_type'], array('express', 'virtual', 'self'), true)) {
				$cfg['shipping_type'] = 'virtual';
			}
			/* 配送说明 */
			if (!empty($_REQUEST['shipping_desc'])) {
				$cfg['shipping_delivery_desc'] = sanitize_textarea_field(wp_unslash($_REQUEST['shipping_desc']));
			}
			/* 主图与描述 */
			if (!empty($_REQUEST['shop_desc'])) {
				$cfg['desc'] = sanitize_textarea_field(wp_unslash($_REQUEST['shop_desc']));
			}
			/* 自动发货 + 固定内容（卡密/网盘链接等） */
			if (!empty($_REQUEST['auto_delivery'])) {
				$cfg['auto_delivery'] = 1;
				if (!empty($_REQUEST['fixed_content'])) {
					$cfg['fixed_content'] = wp_kses_post(wp_unslash($_REQUEST['fixed_content']));
				}
			}
			/* 商品规格：与子比后台完全一致的存储结构
			   product_options = [ {name:'颜色', opts:[{name:'红', price_change:0, image:''}]}, ... ]
			   stock_opts      = [ '|0_0|1_0' => 库存 ]   ← 组合键由 规格索引_选项索引 拼成
			   这里既支持「每个选项各自的库存」，也支持 App 传来的整卡 SKU 表（更精确）。 */
			if (isset($_REQUEST['product_options']) && is_array($_REQUEST['product_options'])) {
				$opts = array();
				foreach ($_REQUEST['product_options'] as $gi => $grp) {
					if (!is_array($grp)) continue;
					$gname = sanitize_text_field(wp_unslash($grp['name'] ?? ''));
					if ($gname === '') continue;
					$items = array();
					$ii = 0;
					foreach ((array)($grp['opts'] ?? array()) as $it) {
						$iname = is_array($it)
							? sanitize_text_field(wp_unslash($it['name'] ?? ''))
							: sanitize_text_field(wp_unslash($it));
						if ($iname === '') continue;
						$items[] = array(
							'name'         => $iname,
							'price_change' => is_array($it) ? floatval($it['price_change'] ?? 0) : 0,
							'image'        => is_array($it) ? esc_url_raw($it['image'] ?? '') : '',
						);
						$ii++;
					}
					if ($items) $opts[] = array('name' => $gname, 'opts' => $items);
				}
				if ($opts) {
					$cfg['product_options'] = $opts;
					$cfg['stock_type'] = 'opts';

					/* App 传来的 SKU 行：[{ key:'|0_0|1_0', stock:N }, ...] */
					$stockOpts = array();
					$totalStock = 0;
					if (isset($_REQUEST['skus']) && is_array($_REQUEST['skus'])) {
						foreach ($_REQUEST['skus'] as $row) {
							if (!is_array($row)) continue;
							$k = (string)($row['key'] ?? '');
							/* 组合键只允许 |数字_数字 的形式，防脏数据 */
							if (!preg_match('/^(\|\d+_\d+)+$/', $k)) continue;
							$st = max(0, intval($row['stock'] ?? 0));
							$stockOpts[$k] = $st;
							$totalStock += $st;
						}
					}
					if ($stockOpts) {
						$cfg['stock_opts'] = $stockOpts;
						$cfg['stock_all'] = $totalStock;
					}
				}
			}
			$ins['meta_input'] = array('product_config' => $cfg);
		}
		$pid = wp_insert_post($ins, true);
		if (is_wp_error($pid)) self::err($pid->get_error_message(), 400);
		if ($video_url !== '') update_post_meta($pid, 'video', esc_url_raw($video_url));

		/* 自有特色：资源模板字段（mcp_resource） */
		self::save_resource($pid, self::resource_from_request());

		// 分类/版块归属
		if ($cat) {
			if ($ptype === 'post') {
				wp_set_post_categories($pid, array($cat));
			} elseif ($ptype === 'shop' && taxonomy_exists('shop_cat')) {
				wp_set_object_terms($pid, array($cat), 'shop_cat');
			}
		}
		// 论坛帖：子比用 meta plate_id 记录所属版块
		if ($ptype === 'forum' && $cat) {
			update_post_meta($pid, 'plate_id', $cat);
		}

		/* ---- 对齐子比编辑器的可选字段 ---- */
		// 摘要（子比 desc）
		$desc = isset($_REQUEST['desc']) ? sanitize_textarea_field(wp_unslash($_REQUEST['desc'])) : '';
		if ($desc !== '') update_post_meta($pid, 'desc', $desc);

		// 论坛帖类型（子比 bbs_type：空/普通 · question · vote）
		if ($ptype === 'forum') {
			$bbsType = isset($_REQUEST['bbs_type']) ? sanitize_key($_REQUEST['bbs_type']) : '';
			if (in_array($bbsType, array('question', 'vote'), true)) {
				update_post_meta($pid, 'bbs_type', $bbsType);
			}
		}

		// 隐藏内容（子比 hidecontent 短代码）：追加到正文末尾
		$hideType = isset($_REQUEST['hide_type']) ? sanitize_key($_REQUEST['hide_type']) : '';
		$hideBody = isset($_REQUEST['hide_content']) ? trim((string)wp_unslash($_REQUEST['hide_content'])) : '';
		if ($hideType && $hideBody !== '' && in_array($hideType, array('reply', 'logged', 'payshow'), true)) {
			$sc = "

[hidecontent type=\"" . $hideType . "\"]" . wp_kses_post($hideBody) . "[/hidecontent]";
			wp_update_post(array('ID' => $pid, 'post_content' => $content . $sc));
		}

		/* ---- 话题 / 标签（论坛分类法）与文章标签 ---- */
		if ($ptype === 'forum') {
			$topicIds = isset($_REQUEST['topics']) ? (array)$_REQUEST['topics'] : array();
			$topicIds = array_filter(array_map('absint', $topicIds));
			if ($topicIds && taxonomy_exists('forum_topic')) {
				wp_set_object_terms($pid, $topicIds, 'forum_topic');
			}
			$tagIds = isset($_REQUEST['tags']) ? (array)$_REQUEST['tags'] : array();
			$tagIds = array_filter(array_map('absint', $tagIds));
			if ($tagIds && taxonomy_exists('forum_tag')) {
				wp_set_object_terms($pid, $tagIds, 'forum_tag');
			}
		} else {
			/* 文章标签：支持已有 tag id 或新标签文本 */
			$tagIds = isset($_REQUEST['tags']) ? (array)$_REQUEST['tags'] : array();
			$tagIds = array_filter(array_map('absint', $tagIds));
			if ($tagIds) wp_set_post_tags($pid, $tagIds, false);
		}

		/* ---- 付费：金额 / 积分 / 免费部分 ---- */
		$payAmount  = isset($_REQUEST['pay_amount']) ? (float)$_REQUEST['pay_amount'] : 0;
		$pointsPrice = isset($_REQUEST['points_price']) ? (int)$_REQUEST['points_price'] : 0;
		$payFree    = isset($_REQUEST['pay_free']) ? trim((string)wp_unslash($_REQUEST['pay_free'])) : '';
		if (($payAmount > 0 || $pointsPrice > 0) && $ptype !== 'shop') {
			$payMode = isset($_REQUEST['pay_mode']) ? sanitize_key($_REQUEST['pay_mode']) : 'money';
			$zb = array('pay_type' => '1', 'pay_modo' => ($payMode === 'points' ? 'points' : 'money'));
			if ($payMode === 'points') {
				$zb['points_price'] = max(0, $pointsPrice);
			} else {
				$zb['pay_price'] = round($payAmount, 2);
			}
			/* 免费可见部分：子比用 pay_free 存前段内容 */
			if ($payFree !== '') $zb['pay_free'] = wp_kses_post($payFree);
			update_post_meta($pid, 'posts_zibpay', $zb);
		}

		/* ---- 投票（bbs_type=vote）：选项存 bbs_vote meta ---- */
		if ($ptype === 'forum' && isset($_REQUEST['bbs_type']) && sanitize_key($_REQUEST['bbs_type']) === 'vote') {
			$opts = isset($_REQUEST['vote_options']) ? (array)$_REQUEST['vote_options'] : array();
			$clean = array();
			foreach ($opts as $op) {
				$op = sanitize_text_field(wp_unslash($op));
				if ($op !== '') $clean[] = $op;
			}
			$clean = array_slice($clean, 0, 20);
			if (count($clean) >= 2) {
				update_post_meta($pid, 'bbs_vote', array(
					'options' => $clean,
					'multiple' => !empty($_REQUEST['vote_multiple']) ? 1 : 0,
				));
			}
		}

		$attach = absint($_REQUEST['attach_id'] ?? 0);
		if ($attach && get_post($attach) && get_post_meta($attach, '_wp_attachment_metadata', true)) {
			set_post_thumbnail($pid, $attach); // App 上传的封面图
		}
		self::ok(array('id' => intval($pid), 'status' => $status, 'url' => get_permalink($pid)));
	}

	/* ================================================================ App：账号注销（个人信息删除） */
	public static function delete_account() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) return;
		if (!MCP_Security::rate_limit('delete_account', 3, 3600)) self::err('操作太频繁，请稍后再试', 429);

		$uid  = get_current_user_id();
		$user = get_userdata($uid);
		if (!$user) self::err('用户不存在', 404);
		/* 管理员账号不允许在 App 内自助注销，避免误删站点唯一管理员导致后台失联 */
		if (user_can($uid, 'manage_options') || in_array('administrator', (array)$user->roles, true)) {
			self::err('管理员账号不能在 App 内注销，请在 WordPress 后台「用户」中处理', 403);
		}

		$password = isset($_REQUEST['password']) ? (string)wp_unslash($_REQUEST['password']) : '';
		if ($password === '' || !wp_check_password($password, $user->user_pass, $uid)) {
			self::err('密码不正确', 403);
		}
		$confirm = isset($_REQUEST['confirm']) ? trim((string)wp_unslash($_REQUEST['confirm'])) : '';
		if ($confirm !== '注销' && strtoupper($confirm) !== 'DELETE') {
			self::err('请输入「注销」确认', 400);
		}

		if (!function_exists('wp_delete_user')) {
			require_once ABSPATH . 'wp-admin/includes/user.php';
		}
		if (!function_exists('wp_delete_user')) self::err('当前环境不支持注销用户', 500);

		/* 删除用户及其名下内容（WordPress：$reassign 为 null 时删除该用户的文章/链接）。
		   同时清理认证 Cookie，旧登录态立即失效。 */
		$deleted = wp_delete_user($uid);
		if (!$deleted) self::err('注销失败，请稍后重试或联系管理员', 500);
		wp_clear_auth_cookie();
		self::ok(array('deleted' => true, 'msg' => '账号已注销，感谢你的使用'));
	}

	/* ================================================================ App 协议：用户资料（落叶社区 App「我的」页） */
	public static function get_user() {
		self::$t0 = microtime(true);
		global $wpdb;

		// uid 参数：查看他人公开主页（不带则返回当前登录用户）
		$target = absint($_REQUEST['uid'] ?? 0);
		$self   = get_current_user_id();

		if (!$target && !$self) {
			self::ok(array('logged' => false, 'name' => '', 'avatar' => '', 'lv' => 0, 'uid' => '',
				'likes' => 0, 'follow' => 0, 'fans' => 0, 'bg' => '', 'works' => 0, 'isSelf' => false,
				'following' => false, 'medal' => array()));
		}
		if (!$target) $target = $self;
		$tu = get_userdata($target);
		if (!$tu) self::err('用户不存在', 404);
		$isSelf = ($target === (int)$self && $self);

		$likesK = 'mcp_user_likes_' . $target;
		$likes = get_transient($likesK);
		if ($likes === false) {
			$likes = (int)$wpdb->get_var($wpdb->prepare(
				"SELECT SUM(CAST(pm.meta_value AS UNSIGNED))
				   FROM {$wpdb->postmeta} pm
				   INNER JOIN {$wpdb->posts} p ON p.ID = pm.post_id
				  WHERE pm.meta_key = 'like' AND p.post_author = %d AND p.post_status = 'publish'",
				$target
			));
			set_transient($likesK, $likes, HOUR_IN_SECONDS);
		}
		$lv = (int)mcp_umeta_get($target, 'level', true);
		$lv = max(1, min((int)$lv, self::user_level_max()));
		list($follow, $fans) = self::user_follow_stats($target);
		/* 跟随子比主题：用户封面 cover_image；主题默认封面 user_cover_img */
		$bg     = mcp_umeta_get($target, 'cover_image', true);
		if (!$bg) $bg = mcp_umeta_get($target, 'mcp_cover', true); // App 内用户自定义背景
		if (!$bg) $bg = mcp_umeta_get($target, 'cover', true);
		if (!$bg && function_exists('get_user_cover_img_url')) $bg = get_user_cover_img_url($target);
		if (!$bg) $bg = mcp_get_opt('default_cover');
		$works  = (int)$wpdb->get_var($wpdb->prepare(
			"SELECT COUNT(*) FROM {$wpdb->posts} WHERE post_author = %d AND post_status = 'publish' AND post_type IN ('post','forum_post')",
			$target
		));

		/* 能力位：只描述「当前登录者」$self 能做什么，不是被查看的 $target；
		   判定口径与 audit_list（posts_audit || manage_options）、plate_admin_data（plate_add）保持一致。
		   未登录访问他人主页（$self=0）给 null，前端据此不显示管理类入口。 */
		$caps = $self ? array(
			'audit'      => (function_exists('zib_bbs_user_can') && zib_bbs_user_can($self, 'posts_audit')) || current_user_can('manage_options'),
			'plateAdmin' => function_exists('zib_bbs_current_user_can') ? (bool)zib_bbs_current_user_can('plate_add') : true,
		) : null;

		self::ok(apply_filters('mcp_user_data', array(
			'logged' => true,
			'isSelf' => $isSelf,
			'following' => self::is_following($target),
			'id'     => intval($target),
			'name'   => $tu->display_name,
			'desc'   => (string)mcp_umeta_get($target, 'description', true),
			'avatar' => mcp_avatar_url($target, 120),
			'lv'     => $lv,
			'uid'    => $tu->user_login,
			'likes'  => max(0, $likes),
			'follow' => $follow,
			'fans'   => $fans,
			'bg'     => $bg ? $bg : '',
			'works'  => $works,
			'medal'  => self::wear_medal_payload($target),
			/* 资料隐私只对本人返回（子比 privacy user meta）。
			   【问题】原来完全没返回这个字段，导致 App 里每次打开「资料隐私」弹窗
			   读到的都是空对象 —— 已保存的勾选状态丢失，看起来「每次都要重新设置」。 */
			'privacy' => $isSelf ? (function ($u) {
				$p = mcp_umeta_get($u, 'privacy', true);
				return is_array($p) ? $p : array();
			})($target) : new stdClass(),
			/* 当前登录者的能力位（见上方 $caps 说明）；未登录时为 null */
			'caps'   => $caps,
		), $target));
	}

	/**
	 * 关注 / 粉丝数：与子比一致，读 follow-user / followed-user（合并 user meta）。
	 * 主题没有 follow_count / fans_count 这两个键，直接数名单最稳，也不受主题 30 天缓存影响。
	 * @return array [关注数, 粉丝数]
	 */
	private static function user_follow_stats($uid) {
		$uid = (int)$uid;
		if ($uid <= 0) return array(0, 0);
		$follow = array_filter(array_map('intval', (array)mcp_umeta_get($uid, 'follow-user', true)));
		$fans   = array_filter(array_map('intval', (array)mcp_umeta_get($uid, 'followed-user', true)));
		return array(count(array_unique($follow)), count(array_unique($fans)));
	}

	/** 登录用户资料组装（get_user 与 app_login 共用） */
	private static function user_payload($uid) {
		$u = wp_get_current_user();
		if (!$u || !$u->ID) $u = get_userdata($uid);
		global $wpdb;

		// 获赞：本人已发布文章的 like meta 求和（子比点赞 meta 键：like）——1 小时瞬态缓存
		$likes = get_transient('mcp_user_likes_' . $uid);
		if ($likes === false) {
			$likes = (int)$wpdb->get_var($wpdb->prepare(
				"SELECT SUM(CAST(pm.meta_value AS UNSIGNED))
				   FROM {$wpdb->postmeta} pm
				   INNER JOIN {$wpdb->posts} p ON p.ID = pm.post_id
				  WHERE pm.meta_key = 'like' AND p.post_author = %d AND p.post_status = 'publish'",
				$uid
			));
			set_transient('mcp_user_likes_' . $uid, $likes, HOUR_IN_SECONDS);
		}

		$lv = (int)mcp_umeta_get($uid, 'level', true);
		$lv = max(1, min((int)$lv, self::user_level_max()));

		// 关注/粉丝：与子比同源（follow-user / followed-user）
		list($follow, $fans) = self::user_follow_stats($uid);
		/* 跟随子比主题：用户封面 cover_image；主题默认封面 user_cover_img */
		$bg     = mcp_umeta_get($uid, 'cover_image', true);
		if (!$bg) $bg = mcp_umeta_get($uid, 'mcp_cover', true);
		if (!$bg) $bg = mcp_umeta_get($uid, 'cover', true);
		if (!$bg && function_exists('get_user_cover_img_url')) $bg = get_user_cover_img_url($uid);
		if (!$bg) $bg = mcp_get_opt('default_cover');

		$works = (int)$wpdb->get_var($wpdb->prepare(
			"SELECT COUNT(*) FROM {$wpdb->posts} WHERE post_author = %d AND post_status = 'publish' AND post_type IN ('post','forum_post')",
			$uid
		));

		return apply_filters('mcp_user_data', array(
			'logged' => true,
			'id'     => intval($uid),
			'name'   => $u ? $u->display_name : '',
			'desc'   => (string)mcp_umeta_get($uid, 'description', true),
			'avatar' => mcp_avatar_url($uid, 120),
			'lv'     => $lv,
			'uid'    => $u ? $u->user_login : '',
			'likes'  => max(0, $likes),
			'follow' => $follow,
			'fans'   => $fans,
			'bg'     => $bg ? $bg : '',
			'works'  => $works,
			/* 资料隐私：登录/刷新用户资料时一并带回，弹窗才能显示已保存的勾选状态 */
			'privacy' => (function ($u) {
				$p = mcp_umeta_get($u, 'privacy', true);
				return is_array($p) ? $p : array();
			})($uid),
		), $uid);
	}

	/* ================================================================ App 内登录（SPA 弹窗直连，无页面跳转） */
	public static function app_login() {
		self::$t0 = microtime(true);

		/* 统一账号能力：主题关闭注册/登录或关闭账号密码登录时，App 登录接口也必须拦住 */
		$account = self::account_capabilities();
		if (!empty($account['closeSign'])) {
			self::err('站点已关闭注册/登录功能', 403, array('account' => $account));
		}
		if (!empty($account['closeSignin'])) {
			self::err('站点已关闭账号密码登录', 403, array('account' => $account));
		}

		// 已登录直接返回资料（幂等）
		if (is_user_logged_in()) {
			$payload = self::user_payload(get_current_user_id());
			$payload['account'] = $account;
			self::ok($payload);
		}

		if (!MCP_Security::rate_limit('login', 10, 600)) self::err('尝试过于频繁，请 10 分钟后再试', 429);
		$log = isset($_REQUEST['log']) ? wp_unslash($_REQUEST['log']) : '';
		$pwd = isset($_REQUEST['pwd']) ? (string)$_REQUEST['pwd'] : '';
		if ($log === '' || $pwd === '') self::err('请输入账号和密码', 400);

		/* 登录人机验证：遵循主题 user_verification_type 与 verification_signin_exclude；
		   排除账号仍显示验证（与主题一致），但后端跳过校验。 */
		if (!empty($account['signinVerify'])) {
			$exclude = function_exists('_pz') ? (string)_pz('verification_signin_exclude', '') : '';
			if ($exclude === '' || $exclude !== $log) {
				$cap = self::captcha_check('signin');
				if ($cap !== true) self::err((string)$cap, 400, array('account' => $account));
			}
		}

		// 记住我：前端可传 0/1，默认记住（App 场景下不记住等于每次都重登）
		$remember = isset($_REQUEST['remember']) ? (bool)intval($_REQUEST['remember']) : true;
		// 第二个参数传 null = 由 WordPress 自动判定 secure cookie。
		// 传 true 会在反向代理/混合协议环境下强制 secure scheme，导致 Cookie 落不下、每次都要重登。
		$u = wp_signon(array(
			'user_login'    => $log,
			'user_password' => $pwd,
			'remember'      => $remember,
		), null);

		if (is_wp_error($u)) {
			$code = $u->get_error_code();
			$map = array(
				'invalid_username' => '用户名不存在',
				'invalid_email'    => '邮箱未注册',
				'incorrect_password' => '密码不正确',
				'empty_username'   => '请输入用户名',
				'empty_password'   => '请输入密码',
			);
			$msg = isset($map[$code]) ? $map[$code] : $u->get_error_message();

			/* 封禁登录失败：把 user_id 与封禁信息带回 App，登录页才能直接进入申诉
			   只有密码校验通过才附带，避免仅凭账号探测封禁状态/用户 ID。 */
			$target = get_user_by('login', $log);
			if (!$target) $target = get_user_by('email', $log);
			if ($target && !empty($target->user_pass) && function_exists('wp_check_password')
				&& wp_check_password($pwd, $target->user_pass, (int)$target->ID)) {
				$ban = self::ban_status_payload((int)$target->ID);
				if (!empty($ban['banned'])) {
					self::err($msg, 401, array('user_id' => (int)$target->ID, 'ban' => $ban, 'account' => $account));
				}
			}
			self::err($msg, 401);
		}

		/* 子比主题的「禁止登录(2)」在前台由 template_redirect 拦截；
		   admin-ajax 不走该钩子，所以 App 登录成功后必须主动识别并拦截，
		   同时清掉刚建立的登录 Cookie，返回 user_id + 封禁信息供申诉页使用。 */
		$login_ban = self::ban_status_payload((int)$u->ID);
		if (!empty($login_ban['banned']) && (int)$login_ban['type'] === 2) {
			if (function_exists('wp_clear_auth_cookie')) wp_clear_auth_cookie();
			if (function_exists('wp_set_current_user')) wp_set_current_user(0);
			self::err('您的账号已被禁封，暂时无法登录', 423, array('user_id' => (int)$u->ID, 'ban' => $login_ban, 'account' => $account));
		}
		// 确保认证 Cookie 对站点根路径有效（App 从 /app/ 加载，路径不匹配就会退化为未登录）
		if (!headers_sent() && defined('COOKIEPATH') && COOKIEPATH !== '/') {
			foreach ($_COOKIE as $ck => $cv) {
				if (strpos($ck, 'wordpress_logged_in') === 0) {
					$_COOKIE[$ck] = $cv;
				}
			}
		}
		$payload = self::user_payload($u->ID);
		$payload['account'] = $account;
		self::ok($payload);
	}

	/** 免密登录：发送邮箱/手机验证码（按主题 user_signin_nopas_s/type）。 */
	public static function signin_send() {
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('signin_send', 5, 600)) self::err('操作过于频繁，请稍后再试', 429);
		$account = self::account_capabilities();
		if (empty($account['nopassLoginOpen'])) self::err('站点未开启免密登录', 403, array('account' => $account));
		$type = $account['signinNopassType'] === 'phone' ? 'phone' : 'email';
		$target = trim((string)($_REQUEST['target'] ?? ''));
		if ($target === '') self::err($type === 'email' ? '请输入邮箱' : '请输入手机号', 400);
		$user = null;
		if ($type === 'email') {
			if (!filter_var($target, FILTER_VALIDATE_EMAIL)) self::err('邮箱格式错误', 400);
			$user = get_user_by('email', $target);
		} else {
			if (class_exists('ZibSMS') && method_exists('ZibSMS', 'is_phonenumber')) {
				$phone_ok = (bool)ZibSMS::is_phonenumber($target);
				if (!$phone_ok) self::err('手机号码格式有误', 400);
			} elseif (!preg_match('/^1[3-9]\d{9}$/', $target)) {
				self::err('手机号码格式有误', 400);
			}
			if (function_exists('zib_get_user_by')) $user = zib_get_user_by('phone', $target);
			if (!$user) {
				$q = new WP_User_Query(array('meta_key' => 'phone_number', 'meta_value' => $target, 'number' => 1));
				$rows = $q->get_results();
				if (!empty($rows)) $user = $rows[0];
			}
		}
		if (!$user) self::err($type === 'email' ? '未找到此邮箱注册账户' : '未找到此手机号注册账户', 404);
		$ban = self::ban_status_payload((int)$user->ID);
		if (!empty($ban['banned']) && (int)$ban['type'] === 2) {
			self::err('您的账号已被禁封，暂时无法登录', 423, array('user_id' => (int)$user->ID, 'ban' => $ban, 'account' => $account));
		}
		$cdkey = 'mcp_signin_cd_' . $type . '_' . md5(strtolower($target));
		if (get_transient($cdkey)) self::err('验证码发送过于频繁，请稍后再试', 429);
		$code = function_exists('zib_get_captcha') ? (string)zib_get_captcha(6) : (string)random_int(100000, 999999);
		$sent = self::bind_send_code($type, $target, $code, 'signin');
		if (!empty($sent['error'])) self::err((string)($sent['msg'] ?? '验证码发送失败'), 400);
		set_transient('mcp_signin_code_' . $type . '_' . md5(strtolower($target)), array(
			'hash' => password_hash($code, PASSWORD_DEFAULT),
			'target' => $target,
			'exp' => time() + 600,
			'attempts' => 0,
		), 600);
		set_transient($cdkey, 1, 60);
		self::ok(array('sent' => 1, 'type' => $type, 'msg' => $type === 'email' ? '验证码已发送至邮箱' : '验证码已发送至手机'));
	}

	/** 免密登录：校验邮箱/手机验证码并建立登录态。 */
	public static function signin_nopass() {
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('signin_verify', 10, 600)) self::err('操作过于频繁，请稍后再试', 429);
		$account = self::account_capabilities();
		if (empty($account['nopassLoginOpen'])) self::err('站点未开启免密登录', 403, array('account' => $account));
		$type = $account['signinNopassType'] === 'phone' ? 'phone' : 'email';
		$target = trim((string)($_REQUEST['target'] ?? ''));
		$code = trim((string)($_REQUEST['code'] ?? ''));
		if ($target === '' || $code === '') self::err('请输入账号和验证码', 400);
		$key = 'mcp_signin_code_' . $type . '_' . md5(strtolower($target));
		$stored = get_transient($key);
		if (!is_array($stored) || empty($stored['hash'])) self::err('请先获取验证码', 400);
		if ((int)($stored['exp'] ?? 0) < time()) { delete_transient($key); self::err('验证码已过期，请重新获取', 400); }
		if (strcasecmp((string)($stored['target'] ?? ''), $target) !== 0) self::err('验证码与账号不匹配', 400);
		if (!password_verify($code, (string)$stored['hash'])) {
			$stored['attempts'] = (int)($stored['attempts'] ?? 0) + 1;
			if ($stored['attempts'] >= 5) delete_transient($key);
			else set_transient($key, $stored, max(1, (int)$stored['exp'] - time()));
			self::err('验证码错误', 400);
		}
		delete_transient($key);
		$user = null;
		if ($type === 'email') {
			$user = get_user_by('email', $target);
		} else {
			if (function_exists('zib_get_user_by')) $user = zib_get_user_by('phone', $target);
			if (!$user) {
				$q = new WP_User_Query(array('meta_key' => 'phone_number', 'meta_value' => $target, 'number' => 1));
				$rows = $q->get_results();
				if (!empty($rows)) $user = $rows[0];
			}
		}
		if (!$user || empty($user->ID)) self::err('未找到该账号', 404);
		$ban = self::ban_status_payload((int)$user->ID);
		if (!empty($ban['banned']) && (int)$ban['type'] === 2) {
			self::err('您的账号已被禁封，暂时无法登录', 423, array('user_id' => (int)$user->ID, 'ban' => $ban, 'account' => $account));
		}
		wp_set_current_user((int)$user->ID, isset($user->user_login) ? $user->user_login : '');
		wp_set_auth_cookie((int)$user->ID, true, is_ssl());
		do_action('wp_login', isset($user->user_login) ? $user->user_login : '', $user);
		$payload = self::user_payload((int)$user->ID);
		$payload['account'] = $account;
		self::ok($payload);
	}

	/** 找回密码：发送验证码（按主题 user_repas_captch_type）。 */
	public static function reset_send() {
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('reset_send', 5, 600)) self::err('操作过于频繁，请稍后再试', 429);
		$account = self::account_capabilities();
		$type = $account['resetCaptchaType'] === 'phone' ? 'phone' : 'email';
		$target = trim((string)($_REQUEST['target'] ?? ''));
		if ($target === '') self::err($type === 'email' ? '请输入邮箱' : '请输入手机号', 400);
		$user = self::find_user_by_target($type, $target);
		if (!$user || empty($user->ID)) self::err($type === 'email' ? '该邮箱尚未注册或绑定账号' : '该手机号尚未注册或绑定账号', 404);
		if (function_exists('apply_filters') && !apply_filters('allow_password_reset', true, (int)$user->ID)) {
			self::err('此用户不允许重置密码', 400);
		}
		$current = get_current_user_id();
		if ($current && (int)$current !== (int)$user->ID) self::err('登录状态下只能重置当前账号密码', 403);
		$cdkey = 'mcp_reset_cd_' . $type . '_' . md5(strtolower($target));
		if (get_transient($cdkey)) self::err('验证码发送过于频繁，请稍后再试', 429);
		$code = function_exists('zib_get_captcha') ? (string)zib_get_captcha(6) : (string)random_int(100000, 999999);
		$sent = self::bind_send_code($type, $target, $code, 'reset');
		if (!empty($sent['error'])) self::err((string)($sent['msg'] ?? '验证码发送失败'), 400);
		set_transient('mcp_reset_code_' . $type . '_' . md5(strtolower($target)), array(
			'hash' => password_hash($code, PASSWORD_DEFAULT),
			'target' => $target,
			'exp' => time() + 600,
			'attempts' => 0,
		), 600);
		set_transient($cdkey, 1, 60);
		self::ok(array('sent' => 1, 'type' => $type, 'msg' => '验证码已发送'));
	}

	/** 找回密码：校验验证码、重置密码并建立登录态。 */
	public static function reset_password() {
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('reset_verify', 10, 600)) self::err('操作过于频繁，请稍后再试', 429);
		$account = self::account_capabilities();
		$type = $account['resetCaptchaType'] === 'phone' ? 'phone' : 'email';
		$target = trim((string)($_REQUEST['target'] ?? ''));
		$code = trim((string)($_REQUEST['code'] ?? ''));
		$new = (string)($_REQUEST['new_password'] ?? '');
		$confirm = (string)($_REQUEST['confirm_password'] ?? '');
		if ($target === '' || $code === '') self::err('请输入账号和验证码', 400);
		$len = function_exists('mb_strlen') ? mb_strlen($new) : strlen($new);
		if ($len < 6) self::err('密码至少 6 位', 400);
		if ($new !== $confirm) self::err('两次输入的密码不一致', 400);
		$key = 'mcp_reset_code_' . $type . '_' . md5(strtolower($target));
		$stored = get_transient($key);
		if (!is_array($stored) || empty($stored['hash'])) self::err('请先获取验证码', 400);
		if ((int)($stored['exp'] ?? 0) < time()) { delete_transient($key); self::err('验证码已过期，请重新获取', 400); }
		if (strcasecmp((string)($stored['target'] ?? ''), $target) !== 0) self::err('验证码与账号不匹配', 400);
		if (!password_verify($code, (string)$stored['hash'])) {
			$stored['attempts'] = (int)($stored['attempts'] ?? 0) + 1;
			if ($stored['attempts'] >= 5) delete_transient($key);
			else set_transient($key, $stored, max(1, (int)$stored['exp'] - time()));
			self::err('验证码错误', 400);
		}
		delete_transient($key);
		$user = self::find_user_by_target($type, $target);
		if (!$user || empty($user->ID)) self::err('未找到该账号', 404);
		$current = get_current_user_id();
		if ($current && (int)$current !== (int)$user->ID) self::err('登录状态下只能重置当前账号密码', 403);
		$r = wp_update_user(array('ID' => (int)$user->ID, 'user_pass' => $new));
		if (is_wp_error($r)) self::err($r->get_error_message(), 400);
		if (!$current) {
			wp_set_current_user((int)$user->ID, isset($user->user_login) ? $user->user_login : '');
			wp_set_auth_cookie((int)$user->ID, true, is_ssl());
			do_action('wp_login', isset($user->user_login) ? $user->user_login : '', $user);
		}
		self::ok(array('reset' => 1, 'logged' => 1, 'user_id' => (int)$user->ID, 'msg' => '密码重设成功！请牢记新密码', 'account' => $account));
	}

	/** 修改密码（登录用户）：oauth_new 用户无需原密码，普通用户校验原密码。 */
	public static function change_password() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('change_password', 10, 600)) self::err('操作过于频繁，请稍后再试', 429);
		$uid = get_current_user_id();
		$old = (string)($_REQUEST['old_password'] ?? '');
		$new = (string)($_REQUEST['new_password'] ?? '');
		$confirm = (string)($_REQUEST['confirm_password'] ?? '');
		$len = function_exists('mb_strlen') ? mb_strlen($new) : strlen($new);
		if ($len < 6) self::err('密码至少 6 位', 400);
		if ($new !== $confirm) self::err('两次输入的密码不一致', 400);
		$oauth_new = get_user_meta($uid, 'oauth_new', true);
		if (!$oauth_new) {
			if ($old === '') self::err('请输入原密码', 400);
			if ($old === $new) self::err('新密码和原密码不能相同', 400);
			$user = get_userdata($uid);
			if (!$user || empty($user->user_pass) || !wp_check_password($old, $user->user_pass, $uid)) self::err('原密码错误', 400);
		}
		$r = wp_update_user(array('ID' => $uid, 'user_pass' => $new));
		if (is_wp_error($r)) self::err($r->get_error_message(), 400);
		delete_user_meta($uid, 'oauth_new');
		self::ok(array('changed' => 1, 'msg' => '修改成功，下次请使用新密码登录', 'account' => self::account_capabilities()));
	}

	/** 按邮箱/手机号查用户（找回密码/免密登录共用）。 */
	private static function find_user_by_target($type, $target) {
		if ($type === 'email') return get_user_by('email', $target);
		if (function_exists('zib_get_user_by')) {
			$u = zib_get_user_by('phone', $target);
			if ($u) return $u;
		}
		$q = new WP_User_Query(array('meta_key' => 'phone_number', 'meta_value' => $target, 'number' => 1));
		$rows = $q->get_results();
		return !empty($rows) ? $rows[0] : null;
	}

	/* ================================================================ App 内登出 */
	public static function app_logout() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('尚未登录', 400);
		wp_logout();
		self::ok(array('logged' => false));
	}

	/* ================================================================ App 图片代理 */

	/** 取图体积上限：8MB（中转垃圾/大文件一律不发） */
	const IMG_MAX_BYTES = 8388608;
	/** 缓存有效天数：超过就重新取（防盗链策略变了也能自愈） */
	const IMG_TTL = 604800;

	/** 允许中转的图片类型（不含 svg：同源 svg 能带脚本执行） */
	private static $img_types = array('image/jpeg', 'image/png', 'image/gif', 'image/webp', 'image/bmp');
	/** 类型 → 扩展名（缓存文件名用） */
	private static $img_exts = array('image/jpeg' => 'jpg', 'image/png' => 'png', 'image/gif' => 'gif',
		'image/webp' => 'webp', 'image/bmp' => 'bmp');
	/** 最近一次 upsteam 请求参数（自测断言「没有发 Referer」用） */
	public static $img_last_args = array();

	/**
	 * mobile_community_img（登录 + 游客）：同源图片代理
	 *
	 * 【为什么必须有这个接口】
	 *  1. 站点自带的 hlx_img_proxy 只注册了 wp_ajax_（没有 nopriv），匿名请求 WP 直接 400；
	 *  2. 葫芦侠 CDN 按 Referer 防盗链：带 Referer 一律 403（实测 no-referer=200 / referer=403）。
	 *     WebView 里的 <img> 必然带 Referer，所以「还原成 CDN 直连」也一定裂图。
	 *  服务端取图时【不发 Referer】，取到后同源输出 —— 两个问题一起解决。
	 *
	 * 入参 u：目标图片地址（rawurlencode 后传入）
	 * 失败一律返回 1×1 透明 PNG（前端不能出现红叉），失败结果不落缓存。
	 */
	public static function img() {
		$u = isset($_GET['u']) ? wp_unslash($_GET['u']) : '';
		$u = is_string($u) ? trim($u) : '';
		/* 兼容二次编码（前端若自己又 encode 了一次） */
		if (stripos($u, 'http') !== 0 && stripos($u, 'http%3A') === 0) $u = rawurldecode($u);

		/* SSRF 防线：不合法直接返回占位图，绝不发起请求 */
		$bad = MCP_Content::img_url_reject($u);
		if ($bad !== '') self::img_placeholder($bad, $u);

		$cache = self::img_cache_find($u);
		if ($cache !== '' && (time() - (int)filemtime($cache)) < self::IMG_TTL) {
			self::img_send_file($cache, 'HIT');
		}

		$r = self::img_fetch($u);
		if (!empty($r['ok'])) {
			$save = self::img_cache_path($u, $r['mime']);
			if ($save !== '') {
				$dir = dirname($save);
				if (!is_dir($dir) && function_exists('wp_mkdir_p')) @wp_mkdir_p($dir);
				@file_put_contents($save, $r['body']);
			}
			self::img_send_body($r['body'], $r['mime'], 'MISS');
		}

		/* 取新失败：旧缓存还在就先用（上游策略变化时不至于整片裂图） */
		if ($cache !== '' && is_file($cache)) self::img_send_file($cache, 'STALE');
		self::img_placeholder($r['why'], $u);
	}

	/**
	 * 服务端取图。【关键：请求头里不放 Referer】
	 * @return array ok/body/mime/why
	 */
	public static function img_fetch($u) {
		$args = array(
			'timeout'     => 20,
			'redirection' => 3,
			'sslverify'   => false,
			/* 故意不设 Referer：葫芦侠 CDN 看到 Referer 就 403，这是本接口存在的全部理由 */
			'headers'     => array('Accept' => 'image/*,*/*;q=0.8'),
			'user-agent'  => 'Mozilla/5.0 (compatible; MCPanel/' . (defined('MCP_VER') ? MCP_VER : '0') . ')',
		);
		self::$img_last_args = $args;

		if (!function_exists('wp_remote_get')) {
			return array('ok' => false, 'body' => '', 'mime' => '', 'why' => 'no-http-api');
		}
		$resp = wp_remote_get($u, $args);
		if (function_exists('is_wp_error') && is_wp_error($resp)) {
			$msg = method_exists($resp, 'get_error_message') ? $resp->get_error_message() : 'wp-error';
			return array('ok' => false, 'body' => '', 'mime' => '', 'why' => 'wp-error: ' . $msg);
		}

		$code = (int)wp_remote_retrieve_response_code($resp);
		/* 先看声明体积，超限连 body 都不用处理 */
		$len = (int)wp_remote_retrieve_header($resp, 'content-length');
		$mime = self::img_mime_normalize((string)wp_remote_retrieve_header($resp, 'content-type'));
		$body = (string)wp_remote_retrieve_body($resp);

		if ($code !== 200) {
			/* 400/403 这类失败响应绝不落缓存（防盗链策略变化后还能自动重试） */
			return array('ok' => false, 'body' => '', 'mime' => '', 'why' => 'http-' . $code);
		}
		if ($len > self::IMG_MAX_BYTES || strlen($body) > self::IMG_MAX_BYTES) {
			return array('ok' => false, 'body' => '', 'mime' => '', 'why' => 'too-large');
		}
		if (!in_array($mime, self::$img_types, true)) {
			return array('ok' => false, 'body' => '', 'mime' => '', 'why' => 'content-type: ' . $mime);
		}
		if ($body === '') return array('ok' => false, 'body' => '', 'mime' => '', 'why' => 'empty-body');
		return array('ok' => true, 'body' => $body, 'mime' => $mime, 'why' => '');
	}

	/** content-type 归一：'image/jpeg; charset=x' → 'image/jpeg' */
	public static function img_mime_normalize($type) {
		$type = strtolower(trim((string)$type));
		if ($type === '') return '';
		$type = trim(explode(';', $type)[0]);
		return $type === 'image/jpg' ? 'image/jpeg' : $type;
	}

	/** 缓存根目录：wp-content/uploads/mcp-img/ */
	private static function img_cache_dir() {
		$up = function_exists('wp_upload_dir') ? wp_upload_dir() : array();
		$base = !empty($up['basedir']) ? (string)$up['basedir'] : '';
		if ($base === '') return '';
		return rtrim($base, '/') . '/mcp-img';
	}

	/** 找已存在的缓存文件（扩展名未知，逐个试） */
	private static function img_cache_find($u) {
		$dir = self::img_cache_dir();
		if ($dir === '') return '';
		$key = $dir . '/' . md5((string)$u);
		foreach (self::$img_exts as $ext) {
			if (is_file($key . '.' . $ext)) return $key . '.' . $ext;
		}
		return '';
	}

	/** 本次要写入的缓存路径 */
	private static function img_cache_path($u, $mime) {
		$dir = self::img_cache_dir();
		if ($dir === '') return '';
		$ext = isset(self::$img_exts[$mime]) ? self::$img_exts[$mime] : 'jpg';
		return $dir . '/' . md5((string)$u) . '.' . $ext;
	}

	/** 1×1 透明 PNG（取图失败时返回，前端不会出现红叉） */
	public static function img_placeholder_png() {
		return base64_decode('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==');
	}

	/** 失败兜底：记日志 + 输出占位 PNG（不缓存） */
	private static function img_placeholder($why, $u) {
		@error_log('[mcp-img] ' . $why . ' ' . (string)$u);
		$png = self::img_placeholder_png();
		if (!headers_sent()) {
			header('Content-Type: image/png');
			header('Content-Length: ' . strlen($png));
			/* 失败结果不缓存：别把「暂时取不到」钉成长期状态 */
			header('Cache-Control: no-store, max-age=0');
			header('X-MCP-Img: FAIL');
			header('X-Content-Type-Options: nosniff');
		}
		echo $png;
		exit;
	}

	/** 输出 body */
	private static function img_send_body($body, $mime, $hint) {
		if (!headers_sent()) {
			header('Content-Type: ' . $mime);
			header('Content-Length: ' . strlen($body));
			header('Cache-Control: public, max-age=2592000');
			header('X-MCP-Img: ' . $hint);
			header('X-Content-Type-Options: nosniff');
		}
		echo $body;
		exit;
	}

	/** 输出缓存文件 */
	private static function img_send_file($file, $hint) {
		if (!headers_sent()) {
			$ext  = strtolower((string)pathinfo($file, PATHINFO_EXTENSION));
			$map  = array_flip(self::$img_exts);
			$mime = isset($map[$ext]) ? $map[$ext] : 'image/jpeg';
			header('Content-Type: ' . $mime);
			header('Content-Length: ' . (string)filesize($file));
			header('Cache-Control: public, max-age=2592000');
			header('X-MCP-Img: ' . $hint);
			header('X-Content-Type-Options: nosniff');
		}
		readfile($file);
		exit;
	}

	/* ================================================================
	   App 原生支付：pay_info（订单 + 可用支付方式）/ pay_initiate（发起支付）
	   ================================================================ */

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

/* =========================================================================
 * App 内支付页（完整 HTML 页面，走主题 header/footer）
 *   /?mcp_pay=1&order_id=123&payment_id=456
 * 主题 admin-ajax 的 order_pay_modal 只返回弹窗片段（无样式/无脚本，WebView 里必坏），
 * 这里用主题 get_header()/get_footer() 输出整页（带主题 CSS/JS/登录态），
 * 正文区放主题收银台内容（zibpay_get_order_pay_modal_content），按钮走主题 main.js 的 ajax。
 * ========================================================================= */
add_action('template_redirect', function () {
	if (empty($_GET['mcp_pay'])) return;
	if (!is_user_logged_in()) { auth_redirect(); }
	$order_id   = absint($_GET['order_id'] ?? 0);
	$payment_id = absint($_GET['payment_id'] ?? 0);
	global $wpdb;
	$table = $wpdb->prefix . 'zibpay_order';
	$order = $order_id ? $wpdb->get_row($wpdb->prepare("SELECT * FROM {$table} WHERE id = %d", $order_id), ARRAY_A) : null;
	if ($order && !$payment_id) $payment_id = (int)($order['payment_id'] ?? 0);
	$uid = get_current_user_id();
	if (!$order || !$payment_id || !class_exists('zibpay')
		|| ((int)($order['user_id'] ?? 0) !== $uid && !current_user_can('manage_options'))) {
		status_header(403);
		wp_die('订单不存在或无权查看');
	}
	$payment = zibpay::get_payment($payment_id);
	if (!$payment) {
		status_header(404);
		wp_die('支付数据不存在');
	}
	nocache_headers();
	header('Content-Type: text/html; charset=' . get_bloginfo('charset'));
	get_header();
	echo '<main class="container" style="padding:16px;max-width:680px;margin:0 auto;">';
	if (function_exists('zibpay_get_order_pay_modal_content')) {
		echo zibpay_get_order_pay_modal_content($payment);
	} else {
		echo '<p>当前主题版本不支持收银台</p>';
	}
	echo '</main>';
	get_footer();
	exit;
}, 1);
