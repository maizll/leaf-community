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

/* 按业务域拆分的 trait（ajax/ 子目录）；require 必须在 class MCP_Ajax 定义之前 */
require_once __DIR__ . '/ajax/trait-ajax-system.php';
require_once __DIR__ . '/ajax/trait-ajax-message.php';
require_once __DIR__ . '/ajax/trait-ajax-forum.php';
require_once __DIR__ . '/ajax/trait-ajax-asset.php';
require_once __DIR__ . '/ajax/trait-ajax-auth.php';
require_once __DIR__ . '/ajax/trait-ajax-user.php';
require_once __DIR__ . '/ajax/trait-ajax-content.php';
require_once __DIR__ . '/ajax/trait-ajax-shop.php';
require_once __DIR__ . '/rest/class-mcp-rest-bridge.php';   /* REST 薄层捕获模式（ok/err 用） */

class MCP_Ajax {
	/* System 域（站点配置 / nonce / 热搜 / 开屏 / 图片代理）——见 includes/ajax/trait-ajax-system.php */
	use MCP_Ajax_System;
	use MCP_Ajax_Message;
	use MCP_Ajax_Forum;
	use MCP_Ajax_Asset;
	use MCP_Ajax_Auth;
	use MCP_Ajax_User;
	use MCP_Ajax_Content;
	use MCP_Ajax_Shop;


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
		/* REST 薄层：捕获模式下不发 JSON、不 exit，抛给 MCP_Rest_Bridge（admin-ajax 路径不受影响） */
		if (class_exists('MCP_Rest_Bridge') && MCP_Rest_Bridge::isCapturing()) {
			throw new MCP_Rest_Capture($resp);
		}
		MCP_Security::browser_cache_headers();
		wp_send_json($resp);
	}
	/* public：MCP_Security::verify_write_nonce() 校验失败时也要调用它。
	   旧实现是 private，外部调用会直接致命错误（Fatal error）而不是返回 403。 */
	public static function err($msg, $code = 400, $extra = array()) {
		$resp = array('code' => (int)$code, 'msg' => $msg, 'data' => is_array($extra) ? $extra : array(), 'has_more' => false, 'total' => 0);
		if (mcp_get_opt('debug')) $resp['debug'] = self::debug_info();
		/* REST 薄层：捕获模式下不发 JSON、不 exit，抛给 MCP_Rest_Bridge（admin-ajax 路径不受影响） */
		if (class_exists('MCP_Rest_Bridge') && MCP_Rest_Bridge::isCapturing()) {
			throw new MCP_Rest_Capture($resp);
		}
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
			/* 商城未标价（price=null）按 0 元比较：免费商品应落在 ¥0–N 区间，不能因无价格被筛掉 */
			$cmpPrice = ($price === null) ? 0.0 : (float)$price;
			if ($minP !== null && $cmpPrice < $minP) return null;
			if ($maxP !== null && $cmpPrice > $maxP) return null;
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
		delete_transient('mcp_circles_cfg_v3');
	}

	/** option 变更时自动清缓存（CSF 面板保存也走这里） */
	public static function on_option_saved($old = null, $new = null, $opt = '') {
		self::flush_circles_cache();
		/* 列表缓存同样要清，否则首页内容也是旧的 */
		global $wpdb;
		$wpdb->query("DELETE FROM {$wpdb->options} WHERE option_name LIKE '\_transient\_mcp\_list\_%' OR option_name LIKE '\_transient\_timeout\_mcp\_list\_%'");
	}

	/* 消息域已迁至 includes/ajax/trait-ajax-message.php（use MCP_Ajax_Message） */

	/**
	 * 论坛首页栏目：直接读子比主题的 bbs_home_tab 配置，
	 * 与网站 /论坛 页面的 Tab 完全一致（含跟随/综合/版块/热门/精华/问答/投票/最新回复）。
	 */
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

	/* ================================================================
	   售后（对齐主题 after-sale：5 种类型 + 5 种状态，可申请类型由主题判定）
	   ================================================================ */

	/* ================================================================
	   内容评分（对齐主题 score_extra / score_deduct）
	   score_detail = {user_id: 分数}，score = 总和；每人最多 ±5
	   ================================================================ */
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

	/**
	 * 商品的优惠活动（对齐主题 shop_discount 分类法）。
	 * 只做「展示可用优惠」，抵扣金额一律由主题的 submit_order 自己算 ——
	 * 优惠的门槛/用户限制/时间限制组合很多，前端重算必错。
	 */
	/**
	 * 商城轮播：插件后台配了就用插件的；没配则读子比主题「幻灯片」小工具（跟随主题）。
	 */
	/**
	 * 功能开关守卫：后台关闭某项时，接口直接拒绝（不是只在前端藏按钮）。
	 * $feat 与 mcp_defaults() 的 feat_* 键一一对应。
	 */
	private static function require_feat($feat, $label) {
		$o = mcp_get_opt();
		if (empty($o[$feat])) self::err('站点已关闭' . $label, 403);
	}

	/* ================================================================ 签到页数据（mobile_community_checkin_info，登录 + 游客） */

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

	/* ================================================================
	   App 原生支付：pay_info（订单 + 可用支付方式）/ pay_initiate（发起支付）
	   ================================================================ */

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
