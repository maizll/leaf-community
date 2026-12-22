<?php
/**
 * MCP REST 薄层（收尾阶段 B / 第二阶段）：wp-json/mcp/v1/* → 现有 admin-ajax handler
 *
 * 路由（命名空间 mcp/v1）：
 *   GET/POST /wp-json/mcp/v1/circles    → MCP_Ajax::get_circles()   公开只读
 *   GET/POST /wp-json/mcp/v1/hot-search → MCP_Ajax::hot_search()    公开只读
 *   GET/POST /wp-json/mcp/v1/splash-ad  → MCP_Ajax::splash_ad()     公开只读
 *   GET      /wp-json/mcp/v1/msg        → MCP_Ajax::get_msg()       公开只读（匿名返回 isLogin=false）
 *   GET      /wp-json/mcp/v1/msg/detail → MCP_Ajax::get_msg_detail() 需登录
 *   GET      /wp-json/mcp/v1/msg/history→ MCP_Ajax::msg_history()    需登录
 *   POST     /wp-json/mcp/v1/msg/read   → MCP_Ajax::msg_read()       需登录 + 写 nonce + 限流（handler 内既有逻辑）
 *   POST     /wp-json/mcp/v1/msg/send   → MCP_Ajax::send_msg()       需登录 + 写 nonce + 限流（handler 内既有逻辑）
 *
 * Forum 域（第三阶段）：
 *   GET      /wp-json/mcp/v1/forum/plates           → get_forum_plates()    公开只读
 *   GET      /wp-json/mcp/v1/forum/tabs             → get_forum_tabs()      公开只读
 *   GET      /wp-json/mcp/v1/forum/follow-plates    → get_follow_plates()   需登录（admin-ajax 无 nopriv）
 *   GET      /wp-json/mcp/v1/forum/plate-admin-data → plate_admin_data()    需登录（admin-ajax 无 nopriv）
 *   GET      /wp-json/mcp/v1/forum/moderator-status → moderator_status()    需登录（admin-ajax 无 nopriv）
 *   POST     /wp-json/mcp/v1/forum/plate/follow     → follow_plate()        需登录 + 写 nonce
 *   POST     /wp-json/mcp/v1/forum/plate/save       → save_plate()          需登录 + 写 nonce
 *   GET      /wp-json/mcp/v1/forum/audit-list       → audit_list()          需登录
 *   POST     /wp-json/mcp/v1/forum/audit-post       → audit_post()          需登录 + 写 nonce
 *   POST     /wp-json/mcp/v1/forum/post-moderate    → post_moderate()       需登录 + 写 nonce + 限流（handler 内）
 *   POST     /wp-json/mcp/v1/forum/apply-moderator  → apply_moderator()     需登录 + 写 nonce + 限流（handler 内）
 *
 * Asset 域（第四阶段）：
 *   GET      /wp-json/mcp/v1/asset/wallet             → get_wallet()               需登录（admin-ajax 无 nopriv）
 *   GET      /wp-json/mcp/v1/asset/charge-info        → charge_info()              需登录
 *   POST     /wp-json/mcp/v1/asset/charge-card        → charge_card()              需登录 + 写 nonce + 限流（handler 内）
 *   POST     /wp-json/mcp/v1/asset/charge-offline     → charge_offline()           需登录 + 写 nonce + 限流（handler 内）
 *   GET      /wp-json/mcp/v1/asset/vip                → get_vip()                  公开（匿名 logged=0）
 *   GET      /wp-json/mcp/v1/asset/earnings           → get_earnings()             需登录
 *   GET      /wp-json/mcp/v1/asset/rewards            → get_rewards()              需登录（admin-ajax 无 nopriv）
 *   POST     /wp-json/mcp/v1/asset/rewards/save       → save_rewards()             需登录 + 写 nonce
 *   GET      /wp-json/mcp/v1/asset/withdraw           → get_withdraw()             需登录
 *   POST     /wp-json/mcp/v1/asset/withdraw/collection → save_withdraw_collection() 需登录 + 写 nonce + 限流（handler 内）
 *   GET      /wp-json/mcp/v1/asset/user-rewards       → user_rewards()             公开只读（id）
 *
 * User 域（第五阶段）：
 *   GET      /wp-json/mcp/v1/user/me                 → get_me()          需登录
 *   GET      /wp-json/mcp/v1/user                    → get_user()        公开（uid 可选；匿名无 uid 返回 logged=false）
 *   GET      /wp-json/mcp/v1/user/profile            → get_user_profile() 公开（id 或 name）
 *   GET      /wp-json/mcp/v1/user/blacklist          → get_blacklist()   需登录（admin-ajax 无 nopriv）
 *   GET      /wp-json/mcp/v1/user/notify-prefs       → get_notify_prefs() 需登录（admin-ajax 无 nopriv）
 *   GET      /wp-json/mcp/v1/user/ban-status         → ban_status()      公开（user_id 可选）
 *   GET      /wp-json/mcp/v1/user/auth/status        → auth_status()     需登录（admin-ajax 无 nopriv）
 *   GET      /wp-json/mcp/v1/user/level              → get_level()       公开（匿名 logged=0）
 *   GET      /wp-json/mcp/v1/user/medals             → get_medals()      需登录（admin-ajax 无 nopriv）
 *   GET      /wp-json/mcp/v1/user/checkin-info       → checkin_info()    公开（匿名 isLogin=false）
 *   GET      /wp-json/mcp/v1/user/list               → get_user_list()   需登录（admin-ajax 无 nopriv）
 *   POST     /wp-json/mcp/v1/user/ban-appeal         → ban_appeal()      公开（游客可申诉）+ 写 nonce + 限流（handler 内）
 *   POST     /wp-json/mcp/v1/user/profile/update     → update_profile()  需登录 + 写 nonce + 限流（handler 内）
 *   POST     /wp-json/mcp/v1/user/avatar             → set_avatar()      需登录 + 写 nonce + 限流（handler 内）
 *   POST     /wp-json/mcp/v1/user/cover              → set_cover()       需登录 + 写 nonce
 *   POST     /wp-json/mcp/v1/user/blacklist/toggle   → toggle_blacklist() 需登录 + 写 nonce
 *   POST     /wp-json/mcp/v1/user/notify-prefs/save  → set_notify_prefs() 需登录 + 写 nonce
 *   POST     /wp-json/mcp/v1/user/privacy            → set_privacy()     需登录 + 写 nonce + 限流（handler 内）
 *   POST     /wp-json/mcp/v1/user/delete             → delete_account()  需登录 + 写 nonce + 限流（handler 内）
 *   POST     /wp-json/mcp/v1/user/auth/apply         → auth_apply()      需登录 + 写 nonce + 限流（handler 内）
 *   POST     /wp-json/mcp/v1/user/medals/wear        → wear_medal()      需登录 + 写 nonce
 *   POST     /wp-json/mcp/v1/user/checkin            → user_checkin()    需登录 + 写 nonce + 限流（handler 内）
 *
 * Auth 域（第六阶段）：
 *   GET      /wp-json/mcp/v1/auth/oauth-url       → oauth_url()        公开（type 必填）
 *   GET      /wp-json/mcp/v1/auth/bindings        → get_bindings()    需登录（admin-ajax 无 nopriv）
 *   GET      /wp-json/mcp/v1/auth/reg-status      → reg_status()      公开
 *   POST     /wp-json/mcp/v1/auth/login           → app_login()       公开（handler 内限流 login）
 *   POST     /wp-json/mcp/v1/auth/register        → app_register()    公开（站点关闭注册时 handler 403）
 *   POST     /wp-json/mcp/v1/auth/logout          → app_logout()      需登录（admin-ajax 无 nopriv）
 *   POST     /wp-json/mcp/v1/auth/signup/send     → signup_send()     公开 + 写 nonce + 限流（handler 内）
 *   POST     /wp-json/mcp/v1/auth/signup/captcha  → signup_captcha()  公开 + 写 nonce + 限流（handler 内）
 *   POST     /wp-json/mcp/v1/auth/signin/captcha  → signin_captcha()  公开 + 写 nonce + 限流（handler 内）
 *   POST     /wp-json/mcp/v1/auth/signin/send     → signin_send()     公开 + 写 nonce + 限流（handler 内）
 *   POST     /wp-json/mcp/v1/auth/signin/nopass   → signin_nopass()   公开 + 写 nonce + 限流（handler 内）
 *   POST     /wp-json/mcp/v1/auth/reset/send      → reset_send()      公开 + 写 nonce + 限流（handler 内）
 *   POST     /wp-json/mcp/v1/auth/reset/password  → reset_password()  公开 + 写 nonce + 限流（handler 内）
 *   POST     /wp-json/mcp/v1/auth/oauth-untying   → oauth_untying()   需登录 + 写 nonce + 限流（handler 内）
 *   POST     /wp-json/mcp/v1/auth/bind/send       → bind_send()       需登录 + 写 nonce + 限流（handler 内）
 *   POST     /wp-json/mcp/v1/auth/bind/verify-old → bind_verify_old() 需登录 + 写 nonce + 限流（handler 内）
 *   POST     /wp-json/mcp/v1/auth/bind/commit     → bind_commit()     需登录 + 写 nonce + 限流（handler 内）
 *   POST     /wp-json/mcp/v1/auth/change-password → change_password() 需登录 + 写 nonce + 限流（handler 内）
 *
 * Content 域（第七阶段）：
 *   GET      /wp-json/mcp/v1/content/list                   → get_list()               公开（mine=private/fav/liked 需登录）
 *   GET      /wp-json/mcp/v1/content/post                   → get_post()               公开（id）
 *   POST     /wp-json/mcp/v1/content/post/create            → create_post()            需登录（admin-ajax 无 nopriv）
 *   POST     /wp-json/mcp/v1/content/post/update            → update_post()            需登录 + 写 nonce + 限流（handler 内）
 *   POST     /wp-json/mcp/v1/content/draft/save             → save_draft()             需登录 + 写 nonce
 *   GET      /wp-json/mcp/v1/content/drafts                 → get_drafts()             需登录（admin-ajax 无 nopriv）
 *   GET      /wp-json/mcp/v1/content/post/edit              → get_post_edit()          需登录（id）
 *   POST     /wp-json/mcp/v1/content/draft/delete           → del_draft()              需登录 + 写 nonce
 *   GET      /wp-json/mcp/v1/content/cats                   → get_cats()               公开只读
 *   GET      /wp-json/mcp/v1/content/topics                 → get_topics()             需登录（admin-ajax 无 nopriv）
 *   GET      /wp-json/mcp/v1/content/publish-meta           → get_publish_meta()       需登录
 *   POST     /wp-json/mcp/v1/content/upload-image           → upload_image()           需登录 + 写 nonce + 限流 + multipart 文件（$_FILES）
 *   GET      /wp-json/mcp/v1/content/comments               → get_comments()           公开（id）
 *   POST     /wp-json/mcp/v1/content/comment/add            → add_comment()            需登录（admin-ajax 无 nopriv）+ 写 nonce + 限流
 *   POST     /wp-json/mcp/v1/content/comment/delete         → del_comment()            需登录 + 写 nonce
 *   POST     /wp-json/mcp/v1/content/comment/like           → like_comment()           需登录 + 写 nonce + 限流（handler 内）
 *   POST     /wp-json/mcp/v1/content/like                   → like_post()              公开（handler 先查功能开关，再要求登录 → 401）+ 写 nonce + 限流
 *   POST     /wp-json/mcp/v1/content/favorite               → favorite_post()          需登录（admin-ajax 无 nopriv）+ 写 nonce + 限流
 *   POST     /wp-json/mcp/v1/content/score                  → score_post()             需登录（admin-ajax 无 nopriv）+ 写 nonce
 *   POST     /wp-json/mcp/v1/content/vote                   → submit_vote()            需登录 + 写 nonce
 *   POST     /wp-json/mcp/v1/content/answer/adopt           → adopt_answer()           需登录 + 写 nonce
 *   GET      /wp-json/mcp/v1/content/report-reasons         → report_reasons()         公开只读
 *   POST     /wp-json/mcp/v1/content/report                 → submit_report()          需登录 + 写 nonce
 *   GET      /wp-json/mcp/v1/content/poster                 → get_poster()             公开（id）
 *   POST     /wp-json/mcp/v1/content/resource/download      → resource_download()      公开 + 限流（handler 内，id、index）
 *   GET      /wp-json/mcp/v1/content/resource/downloads     → get_resource_downloads() 需登录
 *   GET      /wp-json/mcp/v1/content/post/rewards           → post_rewards()           公开（id）
 *   GET      /wp-json/mcp/v1/content/post/pay-info          → post_pay_info()          需登录（id）
 *   POST     /wp-json/mcp/v1/content/follow                 → follow_user()            需登录（admin-ajax 无 nopriv）+ 写 nonce + 限流
 *
 * Shop 域（第八阶段，最后业务域）：
 *   GET      /wp-json/mcp/v1/shop/orders               → get_orders()            需登录
 *   GET      /wp-json/mcp/v1/shop/order                → get_order_detail()      需登录（id）
 *   GET      /wp-json/mcp/v1/shop/latest-pending-order → latest_pending_order() 需登录（payment_id 可选）
 *   GET      /wp-json/mcp/v1/shop/cart                 → get_cart()              需登录（admin-ajax 无 nopriv）
 *   GET      /wp-json/mcp/v1/shop/addresses            → get_addresses()         需登录（admin-ajax 无 nopriv）
 *   GET      /wp-json/mcp/v1/shop/favorites            → get_shop_favorites()    公开（匿名 logged=0）
 *   GET      /wp-json/mcp/v1/shop/ready                → shop_ready()            公开
 *   GET      /wp-json/mcp/v1/shop/contacts             → shop_contacts()         公开
 *   GET      /wp-json/mcp/v1/shop/discounts            → get_discounts()         公开（id）
 *   GET      /wp-json/mcp/v1/shop/after-sale           → get_after_sale()        需登录（id）
 *   GET      /wp-json/mcp/v1/shop/after-sale/records   → after_sale_records()    需登录（id）
 *   GET      /wp-json/mcp/v1/shop/order/preview        → order_preview()         需登录（items[] 或 id/qty/options）
 *   GET      /wp-json/mcp/v1/shop/pay-info             → pay_info()              需登录（order_id）
 *   GET      /wp-json/mcp/v1/shop/nonce                → shop_nonce()            公开
 *   POST     /wp-json/mcp/v1/shop/cart/add             → cart_add()              需登录 + 写 nonce
 *   POST     /wp-json/mcp/v1/shop/cart/update          → cart_update()           需登录 + 写 nonce
 *   POST     /wp-json/mcp/v1/shop/cart/delete          → cart_del()              需登录 + 写 nonce
 *   POST     /wp-json/mcp/v1/shop/address/save         → save_address()          需登录 + 写 nonce
 *   POST     /wp-json/mcp/v1/shop/address/delete       → del_address()           需登录 + 写 nonce
 *   POST     /wp-json/mcp/v1/shop/order/comment        → submit_order_comment()  需登录 + 写 nonce
 *   POST     /wp-json/mcp/v1/shop/after-sale/apply     → apply_after_sale()      需登录 + 写 nonce
 *   POST     /wp-json/mcp/v1/shop/favorite             → shop_favorite()         需登录 + 写 nonce + 限流（handler 内）
 *   POST     /wp-json/mcp/v1/shop/coupon-check         → shop_coupon_check()     需登录 + 写 nonce + 限流（handler 内）
 *   POST     /wp-json/mcp/v1/shop/pay/initiate         → pay_initiate()          需登录 + 写 nonce（真实发起支付，测试只断言门禁/404）
 *
 * 至此 8 个业务域的 125 个 admin-ajax action 中 123 个有对应 REST 路由（`get_nonce`、`img` 2 个保留 admin-ajax）；
 * update 域 2 个 action（`check_update`、`download_apk`）未接。REST 公开/需登录口径与 admin-ajax 的 nopriv 注册保持一致。
 *
 * nonce 获取：admin-ajax `mobile_community_get_nonce` 返回 `data.nonce`（mcp_write，写接口 `_mcp_nonce`）
 *   与 `data.restNonce`（wp_rest，作为请求头 `X-WP-Nonce` 让 WP 核心识别 Cookie 登录态）。
 *
 * 响应 body 与 admin-ajax 完全一致：
 *   {"code":200,"msg":"success","data":...,"has_more":false,"total":0}
 * HTTP 状态码：code 200 → 200；code 为 4xx/5xx 时沿用该 code；其它情况 200。
 * 过渡期旧 admin-ajax action 保持不变（App/H5 无需改动）。
 *
 * 登录态：WordPress REST 的 Cookie 登录由核心 `rest_cookie_check_errors` 处理——
 *   带登录 Cookie 的请求必须同时带 `X-WP-Nonce: wp_create_nonce('wp_rest')`，核心才会把请求识别为已登录；
 *   缺 nonce 会被当匿名（permission_login 返回 401），nonce 错误核心直接 403。
 *   本控制器只按 `is_user_logged_in()` 做「公开只读 / 需登录」判定；写接口的 `_mcp_nonce`（action=mcp_write）
 *   仍由 handler 内部 `MCP_Security::verify_write_nonce()` + `rate_limit()` 校验（参数经桥接写入 $_REQUEST）。
 *
 * 缓存头：捕获模式下 ok()/err() 不再直接发 HTTP 头，这里在 WP_REST_Response 上补等价头
 *   （匿名：`Cache-Control: public, max-age=60`；所有响应：`X-MCP-Cache: HIT|MISS`）。
 */
if (!defined('ABSPATH')) exit;

require_once __DIR__ . '/class-mcp-rest-bridge.php';

class MCP_Rest {

	const NS = 'mcp/v1';

	public static function init() {
		add_action('rest_api_init', array(__CLASS__, 'register_routes'));
	}

	public static function register_routes() {
		if (!function_exists('register_rest_route')) return;

		/* ---------- System 域：公开只读 ---------- */
		register_rest_route(self::NS, '/circles', array(
			'methods'             => array('GET', 'POST'),
			'callback'            => array(__CLASS__, 'cb_circles'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/hot-search', array(
			'methods'             => array('GET', 'POST'),
			'callback'            => array(__CLASS__, 'cb_hot_search'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/splash-ad', array(
			'methods'             => array('GET', 'POST'),
			'callback'            => array(__CLASS__, 'cb_splash_ad'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));

		/* ---------- Message 域 ---------- */
		register_rest_route(self::NS, '/msg', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_msg'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/msg/detail', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_msg_detail'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/msg/history', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_msg_history'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/msg/read', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_msg_read'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/msg/send', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_msg_send'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));

		/* ---------- Forum 域：公开只读（plates/tabs）；follow-plates/plate-admin-data/moderator-status 需登录（admin-ajax 无 nopriv） ---------- */
		register_rest_route(self::NS, '/forum/plates', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_forum_plates'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/forum/tabs', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_forum_tabs'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/forum/follow-plates', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_forum_follow_plates'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/forum/plate-admin-data', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_forum_plate_admin_data'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/forum/moderator-status', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_forum_moderator_status'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));

		/* ---------- Forum 域：写接口 / 审核（需登录；nonce 与限流在 handler 内） ---------- */
		register_rest_route(self::NS, '/forum/plate/follow', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_forum_follow_plate'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/forum/plate/save', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_forum_save_plate'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/forum/audit-list', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_forum_audit_list'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/forum/audit-post', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_forum_audit_post'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/forum/post-moderate', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_forum_post_moderate'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/forum/apply-moderator', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_forum_apply_moderator'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));

		/* ---------- Asset 域：公开读（vip / user-rewards）；wallet / rewards 需登录（admin-ajax 无 nopriv） ---------- */
		register_rest_route(self::NS, '/asset/wallet', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_asset_wallet'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/asset/vip', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_asset_vip'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/asset/rewards', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_asset_rewards'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/asset/user-rewards', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_asset_user_rewards'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));

		/* ---------- Asset 域：需登录读 ---------- */
		register_rest_route(self::NS, '/asset/charge-info', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_asset_charge_info'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/asset/earnings', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_asset_earnings'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/asset/withdraw', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_asset_withdraw'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));

		/* ---------- Asset 域：写接口（需登录；nonce 与限流在 handler 内） ---------- */
		register_rest_route(self::NS, '/asset/charge-card', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_asset_charge_card'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/asset/charge-offline', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_asset_charge_offline'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/asset/rewards/save', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_asset_save_rewards'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/asset/withdraw/collection', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_asset_save_withdraw_collection'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));

		/* ---------- User 域：公开读（user / profile / ban-status / level / checkin-info）；blacklist / notify-prefs / auth/status / medals / list 需登录（admin-ajax 无 nopriv） ---------- */
		register_rest_route(self::NS, '/user', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_user_get_user'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/user/profile', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_user_profile'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/user/blacklist', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_user_blacklist'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/user/notify-prefs', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_user_notify_prefs'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/user/ban-status', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_user_ban_status'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/user/auth/status', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_user_auth_status'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/user/level', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_user_level'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/user/medals', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_user_medals'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/user/checkin-info', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_user_checkin_info'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/user/list', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_user_list'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));

		/* ---------- User 域：公开写（游客可提交申诉；nonce 与限流在 handler 内） ---------- */
		register_rest_route(self::NS, '/user/ban-appeal', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_user_ban_appeal'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));

		/* ---------- User 域：需登录 ---------- */
		register_rest_route(self::NS, '/user/me', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_user_me'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/user/profile/update', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_user_update_profile'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/user/avatar', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_user_set_avatar'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/user/cover', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_user_set_cover'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/user/blacklist/toggle', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_user_toggle_blacklist'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/user/notify-prefs/save', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_user_set_notify_prefs'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/user/privacy', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_user_privacy'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/user/delete', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_user_delete'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/user/auth/apply', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_user_auth_apply'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/user/medals/wear', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_user_wear_medal'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/user/checkin', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_user_checkin'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));

		/* ---------- Auth 域：公开读（oauth-url / reg-status）；bindings 需登录（admin-ajax 无 nopriv） ---------- */
		register_rest_route(self::NS, '/auth/oauth-url', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_auth_oauth_url'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/auth/bindings', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_auth_bindings'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/auth/reg-status', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_auth_reg_status'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));

		/* ---------- Auth 域：公开写（登录/注册/验证码/找回；nonce 与限流在 handler 内）；logout 需登录（admin-ajax 无 nopriv） ---------- */
		register_rest_route(self::NS, '/auth/login', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_auth_login'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/auth/register', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_auth_register'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/auth/logout', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_auth_logout'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/auth/signup/send', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_auth_signup_send'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/auth/signup/captcha', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_auth_signup_captcha'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/auth/signin/captcha', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_auth_signin_captcha'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/auth/signin/send', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_auth_signin_send'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/auth/signin/nopass', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_auth_signin_nopass'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/auth/reset/send', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_auth_reset_send'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/auth/reset/password', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_auth_reset_password'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));

		/* ---------- Auth 域：需登录（绑定/解绑/改密） ---------- */
		register_rest_route(self::NS, '/auth/oauth-untying', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_auth_oauth_untying'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/auth/bind/send', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_auth_bind_send'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/auth/bind/verify-old', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_auth_bind_verify_old'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/auth/bind/commit', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_auth_bind_commit'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/auth/change-password', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_auth_change_password'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));

		/* ---------- Content 域：公开读（list/post/cats/comments/report-reasons/poster/post-rewards/resource-download）；drafts/topics 需登录（admin-ajax 无 nopriv） ---------- */
		register_rest_route(self::NS, '/content/list', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_content_list'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/content/post', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_content_post'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/content/drafts', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_content_drafts'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/content/cats', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_content_cats'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/content/topics', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_content_topics'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/content/comments', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_content_comments'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/content/report-reasons', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_content_report_reasons'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/content/poster', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_content_poster'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/content/post/rewards', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_content_post_rewards'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));

		/* ---------- Content 域：公开写（仅 like：admin-ajax 有 nopriv；功能开关在 handler 内先判，随后要求登录 → 401；写 nonce/限流在 handler 内） ---------- */
		register_rest_route(self::NS, '/content/post/create', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_content_create_post'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/content/comment/add', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_content_add_comment'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/content/like', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_content_like_post'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/content/favorite', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_content_favorite_post'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/content/score', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_content_score_post'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/content/follow', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_content_follow_user'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/content/resource/download', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_content_resource_download'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));

		/* ---------- Content 域：需登录 ---------- */
		register_rest_route(self::NS, '/content/post/update', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_content_update_post'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/content/draft/save', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_content_save_draft'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/content/post/edit', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_content_post_edit'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/content/draft/delete', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_content_del_draft'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/content/publish-meta', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_content_publish_meta'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/content/upload-image', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_content_upload_image'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/content/comment/delete', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_content_del_comment'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/content/comment/like', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_content_like_comment'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/content/vote', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_content_submit_vote'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/content/answer/adopt', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_content_adopt_answer'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/content/report', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_content_submit_report'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/content/resource/downloads', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_content_resource_downloads'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/content/post/pay-info', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_content_post_pay_info'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));

		/* ---------- Shop 域：公开读（favorites / ready / contacts / discounts / nonce）；cart / addresses 需登录（admin-ajax 无 nopriv） ---------- */
		register_rest_route(self::NS, '/shop/cart', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_shop_cart'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/shop/addresses', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_shop_addresses'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/shop/favorites', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_shop_favorites'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/shop/ready', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_shop_ready'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/shop/contacts', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_shop_contacts'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/shop/discounts', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_shop_discounts'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));
		register_rest_route(self::NS, '/shop/nonce', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_shop_nonce'),
			'permission_callback' => array(__CLASS__, 'permission_public'),
		));

		/* ---------- Shop 域：需登录读 ---------- */
		register_rest_route(self::NS, '/shop/orders', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_shop_orders'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/shop/order', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_shop_order'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/shop/latest-pending-order', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_shop_latest_pending_order'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/shop/after-sale', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_shop_after_sale'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/shop/after-sale/records', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_shop_after_sale_records'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/shop/order/preview', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_shop_order_preview'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/shop/pay-info', array(
			'methods'             => array('GET'),
			'callback'            => array(__CLASS__, 'cb_shop_pay_info'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));

		/* ---------- Shop 域：写接口（需登录；写 nonce 与限流在 handler 内） ---------- */
		register_rest_route(self::NS, '/shop/cart/add', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_shop_cart_add'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/shop/cart/update', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_shop_cart_update'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/shop/cart/delete', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_shop_cart_del'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/shop/address/save', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_shop_save_address'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/shop/address/delete', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_shop_del_address'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/shop/order/comment', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_shop_order_comment'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/shop/after-sale/apply', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_shop_apply_after_sale'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/shop/favorite', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_shop_favorite'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/shop/coupon-check', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_shop_coupon_check'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
		register_rest_route(self::NS, '/shop/pay/initiate', array(
			'methods'             => array('POST'),
			'callback'            => array(__CLASS__, 'cb_shop_pay_initiate'),
			'permission_callback' => array(__CLASS__, 'permission_login'),
		));
	}

	/* ---------------------------------------------------------------- 权限回调 */

	/** 公开只读路由：任何人可访问（匿名等同于 admin-ajax 游客态） */
	public static function permission_public($request = null) {
		return true;
	}

	/**
	 * 需登录路由：依赖 WP 核心的 Cookie + X-WP-Nonce(wp_rest) 登录识别（见文件头说明）。
	 * 未登录返回 WP_Error 401（WP 会以 401 状态码返回 REST 错误，不会进入 handler）。
	 */
	public static function permission_login($request = null) {
		if (is_user_logged_in()) return true;
		if (class_exists('WP_Error')) {
			return new WP_Error('mcp_rest_unauthorized', '请先登录', array('status' => 401));
		}
		return false;
	}

	/* ---------------------------------------------------------------- 回调 */

	/** GET/POST /wp-json/mcp/v1/circles */
	public static function cb_circles($request) {
		return self::respond(array('MCP_Ajax', 'get_circles'), $request);
	}

	/** GET/POST /wp-json/mcp/v1/hot-search */
	public static function cb_hot_search($request) {
		return self::respond(array('MCP_Ajax', 'hot_search'), $request);
	}

	/** GET/POST /wp-json/mcp/v1/splash-ad */
	public static function cb_splash_ad($request) {
		return self::respond(array('MCP_Ajax', 'splash_ad'), $request);
	}

	/** GET /wp-json/mcp/v1/msg（cat 可选；匿名返回 isLogin=false 空列表） */
	public static function cb_msg($request) {
		return self::respond(array('MCP_Ajax', 'get_msg'), $request);
	}

	/** GET /wp-json/mcp/v1/msg/detail?id= */
	public static function cb_msg_detail($request) {
		return self::respond(array('MCP_Ajax', 'get_msg_detail'), $request);
	}

	/** GET /wp-json/mcp/v1/msg/history?peer= */
	public static function cb_msg_history($request) {
		return self::respond(array('MCP_Ajax', 'msg_history'), $request);
	}

	/** POST /wp-json/mcp/v1/msg/read（id | cat | peer + _mcp_nonce） */
	public static function cb_msg_read($request) {
		return self::respond(array('MCP_Ajax', 'msg_read'), $request);
	}

	/** POST /wp-json/mcp/v1/msg/send（to + content + _mcp_nonce） */
	public static function cb_msg_send($request) {
		return self::respond(array('MCP_Ajax', 'send_msg'), $request);
	}

	/* ---------------- Forum 域 ---------------- */

	/** GET /wp-json/mcp/v1/forum/plates（无入参；版块按分类分组） */
	public static function cb_forum_plates($request) {
		return self::respond(array('MCP_Ajax', 'get_forum_plates'), $request);
	}

	/** GET /wp-json/mcp/v1/forum/tabs（无入参；论坛页栏目） */
	public static function cb_forum_tabs($request) {
		return self::respond(array('MCP_Ajax', 'get_forum_tabs'), $request);
	}

	/** GET /wp-json/mcp/v1/forum/follow-plates（需登录） */
	public static function cb_forum_follow_plates($request) {
		return self::respond(array('MCP_Ajax', 'get_follow_plates'), $request);
	}

	/** GET /wp-json/mcp/v1/forum/plate-admin-data（需登录） */
	public static function cb_forum_plate_admin_data($request) {
		return self::respond(array('MCP_Ajax', 'plate_admin_data'), $request);
	}

	/** GET /wp-json/mcp/v1/forum/moderator-status（需登录） */
	public static function cb_forum_moderator_status($request) {
		return self::respond(array('MCP_Ajax', 'moderator_status'), $request);
	}

	/** POST /wp-json/mcp/v1/forum/plate/follow（id + _mcp_nonce） */
	public static function cb_forum_follow_plate($request) {
		return self::respond(array('MCP_Ajax', 'follow_plate'), $request);
	}

	/** POST /wp-json/mcp/v1/forum/plate/save（plate_id、cat、title、desc、type、icon_id + _mcp_nonce） */
	public static function cb_forum_save_plate($request) {
		return self::respond(array('MCP_Ajax', 'save_plate'), $request);
	}

	/** GET /wp-json/mcp/v1/forum/audit-list（page 可选；需审核权限） */
	public static function cb_forum_audit_list($request) {
		return self::respond(array('MCP_Ajax', 'audit_list'), $request);
	}

	/** POST /wp-json/mcp/v1/forum/audit-post（id、method=reject|pass、msg、_mcp_nonce） */
	public static function cb_forum_audit_post($request) {
		return self::respond(array('MCP_Ajax', 'audit_post'), $request);
	}

	/** POST /wp-json/mcp/v1/forum/post-moderate（id、act=essence|topping|comments、cancel、_mcp_nonce） */
	public static function cb_forum_post_moderate($request) {
		return self::respond(array('MCP_Ajax', 'post_moderate'), $request);
	}

	/** POST /wp-json/mcp/v1/forum/apply-moderator（plate_id、desc + _mcp_nonce） */
	public static function cb_forum_apply_moderator($request) {
		return self::respond(array('MCP_Ajax', 'apply_moderator'), $request);
	}

	/* ---------------- Asset 域 ---------------- */

	/** GET /wp-json/mcp/v1/asset/wallet（无入参；需登录） */
	public static function cb_asset_wallet($request) {
		return self::respond(array('MCP_Ajax', 'get_wallet'), $request);
	}

	/** GET /wp-json/mcp/v1/asset/charge-info（需登录） */
	public static function cb_asset_charge_info($request) {
		return self::respond(array('MCP_Ajax', 'charge_info'), $request);
	}

	/** POST /wp-json/mcp/v1/asset/charge-card（code + _mcp_nonce） */
	public static function cb_asset_charge_card($request) {
		return self::respond(array('MCP_Ajax', 'charge_card'), $request);
	}

	/** POST /wp-json/mcp/v1/asset/charge-offline（amount、note + _mcp_nonce） */
	public static function cb_asset_charge_offline($request) {
		return self::respond(array('MCP_Ajax', 'charge_offline'), $request);
	}

	/** GET /wp-json/mcp/v1/asset/vip（无入参；匿名 logged=0） */
	public static function cb_asset_vip($request) {
		return self::respond(array('MCP_Ajax', 'get_vip'), $request);
	}

	/** GET /wp-json/mcp/v1/asset/earnings（需登录） */
	public static function cb_asset_earnings($request) {
		return self::respond(array('MCP_Ajax', 'get_earnings'), $request);
	}

	/** GET /wp-json/mcp/v1/asset/rewards（匿名 logged=0） */
	public static function cb_asset_rewards($request) {
		return self::respond(array('MCP_Ajax', 'get_rewards'), $request);
	}

	/** POST /wp-json/mcp/v1/asset/rewards/save（title、wechat、alipay + _mcp_nonce） */
	public static function cb_asset_save_rewards($request) {
		return self::respond(array('MCP_Ajax', 'save_rewards'), $request);
	}

	/** GET /wp-json/mcp/v1/asset/withdraw（需登录） */
	public static function cb_asset_withdraw($request) {
		return self::respond(array('MCP_Ajax', 'get_withdraw'), $request);
	}

	/** POST /wp-json/mcp/v1/asset/withdraw/collection（wechat_id、alipay_id、alipay_account + _mcp_nonce） */
	public static function cb_asset_save_withdraw_collection($request) {
		return self::respond(array('MCP_Ajax', 'save_withdraw_collection'), $request);
	}

	/** GET /wp-json/mcp/v1/asset/user-rewards（id；公开只读） */
	public static function cb_asset_user_rewards($request) {
		return self::respond(array('MCP_Ajax', 'user_rewards'), $request);
	}

	/* ---------------- User 域 ---------------- */

	/** GET /wp-json/mcp/v1/user/me（需登录） */
	public static function cb_user_me($request) {
		return self::respond(array('MCP_Ajax', 'get_me'), $request);
	}

	/** GET /wp-json/mcp/v1/user（uid 可选；匿名无 uid 返回 logged=false） */
	public static function cb_user_get_user($request) {
		return self::respond(array('MCP_Ajax', 'get_user'), $request);
	}

	/** GET /wp-json/mcp/v1/user/profile（id 或 name） */
	public static function cb_user_profile($request) {
		return self::respond(array('MCP_Ajax', 'get_user_profile'), $request);
	}

	/** POST /wp-json/mcp/v1/user/profile/update（name、desc|bio、avatar + _mcp_nonce） */
	public static function cb_user_update_profile($request) {
		return self::respond(array('MCP_Ajax', 'update_profile'), $request);
	}

	/** POST /wp-json/mcp/v1/user/avatar（url + _mcp_nonce） */
	public static function cb_user_set_avatar($request) {
		return self::respond(array('MCP_Ajax', 'set_avatar'), $request);
	}

	/** POST /wp-json/mcp/v1/user/cover（url + _mcp_nonce） */
	public static function cb_user_set_cover($request) {
		return self::respond(array('MCP_Ajax', 'set_cover'), $request);
	}

	/** GET /wp-json/mcp/v1/user/blacklist（匿名 logged=0） */
	public static function cb_user_blacklist($request) {
		return self::respond(array('MCP_Ajax', 'get_blacklist'), $request);
	}

	/** POST /wp-json/mcp/v1/user/blacklist/toggle（user_id + _mcp_nonce） */
	public static function cb_user_toggle_blacklist($request) {
		return self::respond(array('MCP_Ajax', 'toggle_blacklist'), $request);
	}

	/** GET /wp-json/mcp/v1/user/notify-prefs（匿名 logged=0） */
	public static function cb_user_notify_prefs($request) {
		return self::respond(array('MCP_Ajax', 'get_notify_prefs'), $request);
	}

	/** POST /wp-json/mcp/v1/user/notify-prefs/save（receive_posts、receive_like、receive_system + _mcp_nonce） */
	public static function cb_user_set_notify_prefs($request) {
		return self::respond(array('MCP_Ajax', 'set_notify_prefs'), $request);
	}

	/** POST /wp-json/mcp/v1/user/privacy（hide_list、hide_follow、hide_like、hide_favorite、hide_message、hide_privacy + _mcp_nonce） */
	public static function cb_user_privacy($request) {
		return self::respond(array('MCP_Ajax', 'set_privacy'), $request);
	}

	/** POST /wp-json/mcp/v1/user/delete（password、confirm + _mcp_nonce） */
	public static function cb_user_delete($request) {
		return self::respond(array('MCP_Ajax', 'delete_account'), $request);
	}

	/** GET /wp-json/mcp/v1/user/ban-status（user_id 可选） */
	public static function cb_user_ban_status($request) {
		return self::respond(array('MCP_Ajax', 'ban_status'), $request);
	}

	/** POST /wp-json/mcp/v1/user/ban-appeal（user_id、data[] + _mcp_nonce；游客可提交） */
	public static function cb_user_ban_appeal($request) {
		return self::respond(array('MCP_Ajax', 'ban_appeal'), $request);
	}

	/** POST /wp-json/mcp/v1/user/auth/apply（name、desc、msg、img[] + _mcp_nonce） */
	public static function cb_user_auth_apply($request) {
		return self::respond(array('MCP_Ajax', 'auth_apply'), $request);
	}

	/** GET /wp-json/mcp/v1/user/auth/status（需登录） */
	public static function cb_user_auth_status($request) {
		return self::respond(array('MCP_Ajax', 'auth_status'), $request);
	}

	/** GET /wp-json/mcp/v1/user/level（匿名 logged=0） */
	public static function cb_user_level($request) {
		return self::respond(array('MCP_Ajax', 'get_level'), $request);
	}

	/** GET /wp-json/mcp/v1/user/medals（匿名 logged=0） */
	public static function cb_user_medals($request) {
		return self::respond(array('MCP_Ajax', 'get_medals'), $request);
	}

	/** POST /wp-json/mcp/v1/user/medals/wear（name + _mcp_nonce） */
	public static function cb_user_wear_medal($request) {
		return self::respond(array('MCP_Ajax', 'wear_medal'), $request);
	}

	/** POST /wp-json/mcp/v1/user/checkin（handler user_checkin；_mcp_nonce） */
	public static function cb_user_checkin($request) {
		return self::respond(array('MCP_Ajax', 'user_checkin'), $request);
	}

	/** GET /wp-json/mcp/v1/user/checkin-info（匿名 isLogin=false） */
	public static function cb_user_checkin_info($request) {
		return self::respond(array('MCP_Ajax', 'checkin_info'), $request);
	}

	/** GET /wp-json/mcp/v1/user/list（type、uid；匿名必须传 uid，否则 handler 401） */
	public static function cb_user_list($request) {
		return self::respond(array('MCP_Ajax', 'get_user_list'), $request);
	}

	/* ---------------- Auth 域 ---------------- */

	/** GET /wp-json/mcp/v1/auth/oauth-url（type、rurl 可选、bind 可选） */
	public static function cb_auth_oauth_url($request) {
		return self::respond(array('MCP_Ajax', 'oauth_url'), $request);
	}

	/** GET /wp-json/mcp/v1/auth/bindings（需登录） */
	public static function cb_auth_bindings($request) {
		return self::respond(array('MCP_Ajax', 'get_bindings'), $request);
	}

	/** GET /wp-json/mcp/v1/auth/reg-status */
	public static function cb_auth_reg_status($request) {
		return self::respond(array('MCP_Ajax', 'reg_status'), $request);
	}

	/** POST /wp-json/mcp/v1/auth/login（log、pwd、remember 可选、验证码字段；handler 内限流 login） */
	public static function cb_auth_login($request) {
		return self::respond(array('MCP_Ajax', 'app_login'), $request);
	}

	/** POST /wp-json/mcp/v1/auth/register（name、password2、repassword、email、phone、signup_code、invite_code、agree、captcha_*） */
	public static function cb_auth_register($request) {
		return self::respond(array('MCP_Ajax', 'app_register'), $request);
	}

	/** POST /wp-json/mcp/v1/auth/logout（需登录；未登录 WP_Error 401） */
	public static function cb_auth_logout($request) {
		return self::respond(array('MCP_Ajax', 'app_logout'), $request);
	}

	/** POST /wp-json/mcp/v1/auth/signup/send（target + _mcp_nonce） */
	public static function cb_auth_signup_send($request) {
		return self::respond(array('MCP_Ajax', 'signup_send'), $request);
	}

	/** POST /wp-json/mcp/v1/auth/signup/captcha（无参数 + _mcp_nonce） */
	public static function cb_auth_signup_captcha($request) {
		return self::respond(array('MCP_Ajax', 'signup_captcha'), $request);
	}

	/** POST /wp-json/mcp/v1/auth/signin/captcha（无参数 + _mcp_nonce） */
	public static function cb_auth_signin_captcha($request) {
		return self::respond(array('MCP_Ajax', 'signin_captcha'), $request);
	}

	/** POST /wp-json/mcp/v1/auth/signin/send（target + _mcp_nonce） */
	public static function cb_auth_signin_send($request) {
		return self::respond(array('MCP_Ajax', 'signin_send'), $request);
	}

	/** POST /wp-json/mcp/v1/auth/signin/nopass（target、code + _mcp_nonce） */
	public static function cb_auth_signin_nopass($request) {
		return self::respond(array('MCP_Ajax', 'signin_nopass'), $request);
	}

	/** POST /wp-json/mcp/v1/auth/reset/send（target + _mcp_nonce） */
	public static function cb_auth_reset_send($request) {
		return self::respond(array('MCP_Ajax', 'reset_send'), $request);
	}

	/** POST /wp-json/mcp/v1/auth/reset/password（target、code、new_password、confirm_password + _mcp_nonce） */
	public static function cb_auth_reset_password($request) {
		return self::respond(array('MCP_Ajax', 'reset_password'), $request);
	}

	/** POST /wp-json/mcp/v1/auth/oauth-untying（type + _mcp_nonce） */
	public static function cb_auth_oauth_untying($request) {
		return self::respond(array('MCP_Ajax', 'oauth_untying'), $request);
	}

	/** POST /wp-json/mcp/v1/auth/bind/send（type=email|phone、purpose=old|new、target、_mcp_nonce） */
	public static function cb_auth_bind_send($request) {
		return self::respond(array('MCP_Ajax', 'bind_send'), $request);
	}

	/** POST /wp-json/mcp/v1/auth/bind/verify-old（type、code + _mcp_nonce） */
	public static function cb_auth_bind_verify_old($request) {
		return self::respond(array('MCP_Ajax', 'bind_verify_old'), $request);
	}

	/** POST /wp-json/mcp/v1/auth/bind/commit（type、target、code + _mcp_nonce） */
	public static function cb_auth_bind_commit($request) {
		return self::respond(array('MCP_Ajax', 'bind_commit'), $request);
	}

	/** POST /wp-json/mcp/v1/auth/change-password（old_password、new_password、confirm_password + _mcp_nonce） */
	public static function cb_auth_change_password($request) {
		return self::respond(array('MCP_Ajax', 'change_password'), $request);
	}

	/* ---------------- Content 域 ---------------- */

	/** GET /wp-json/mcp/v1/content/list（page、per_page、type、tax、s、sort、filter、bbs_type、mine、topic…） */
	public static function cb_content_list($request) {
		return self::respond(array('MCP_Ajax', 'get_list'), $request);
	}

	/** GET /wp-json/mcp/v1/content/post（id） */
	public static function cb_content_post($request) {
		return self::respond(array('MCP_Ajax', 'get_post'), $request);
	}

	/** POST /wp-json/mcp/v1/content/post/create（type、title、content、cat、cover 等 + _mcp_nonce） */
	public static function cb_content_create_post($request) {
		return self::respond(array('MCP_Ajax', 'create_post'), $request);
	}

	/** POST /wp-json/mcp/v1/content/post/update（id、title、content、cat、video_url、attach_id、resource[] + _mcp_nonce） */
	public static function cb_content_update_post($request) {
		return self::respond(array('MCP_Ajax', 'update_post'), $request);
	}

	/** POST /wp-json/mcp/v1/content/draft/save（id、title、content、type + _mcp_nonce） */
	public static function cb_content_save_draft($request) {
		return self::respond(array('MCP_Ajax', 'save_draft'), $request);
	}

	/** GET /wp-json/mcp/v1/content/drafts（无入参；需登录） */
	public static function cb_content_drafts($request) {
		return self::respond(array('MCP_Ajax', 'get_drafts'), $request);
	}

	/** GET /wp-json/mcp/v1/content/post/edit（id） */
	public static function cb_content_post_edit($request) {
		return self::respond(array('MCP_Ajax', 'get_post_edit'), $request);
	}

	/** POST /wp-json/mcp/v1/content/draft/delete（id + _mcp_nonce） */
	public static function cb_content_del_draft($request) {
		return self::respond(array('MCP_Ajax', 'del_draft'), $request);
	}

	/** GET /wp-json/mcp/v1/content/cats */
	public static function cb_content_cats($request) {
		return self::respond(array('MCP_Ajax', 'get_cats'), $request);
	}

	/** GET /wp-json/mcp/v1/content/topics */
	public static function cb_content_topics($request) {
		return self::respond(array('MCP_Ajax', 'get_topics'), $request);
	}

	/** GET /wp-json/mcp/v1/content/publish-meta */
	public static function cb_content_publish_meta($request) {
		return self::respond(array('MCP_Ajax', 'get_publish_meta'), $request);
	}

	/** POST /wp-json/mcp/v1/content/upload-image（multipart 文件字段 file + _mcp_nonce；文件经 $_FILES 传入 handler） */
	public static function cb_content_upload_image($request) {
		return self::respond(array('MCP_Ajax', 'upload_image'), $request);
	}

	/** GET /wp-json/mcp/v1/content/comments（id、number、page、corderby） */
	public static function cb_content_comments($request) {
		return self::respond(array('MCP_Ajax', 'get_comments'), $request);
	}

	/** POST /wp-json/mcp/v1/content/comment/add（id、content、parent + _mcp_nonce） */
	public static function cb_content_add_comment($request) {
		return self::respond(array('MCP_Ajax', 'add_comment'), $request);
	}

	/** POST /wp-json/mcp/v1/content/comment/delete（comment_id + _mcp_nonce） */
	public static function cb_content_del_comment($request) {
		return self::respond(array('MCP_Ajax', 'del_comment'), $request);
	}

	/** POST /wp-json/mcp/v1/content/comment/like（id + _mcp_nonce） */
	public static function cb_content_like_comment($request) {
		return self::respond(array('MCP_Ajax', 'like_comment'), $request);
	}

	/** POST /wp-json/mcp/v1/content/like（id + _mcp_nonce） */
	public static function cb_content_like_post($request) {
		return self::respond(array('MCP_Ajax', 'like_post'), $request);
	}

	/** POST /wp-json/mcp/v1/content/favorite（id + _mcp_nonce） */
	public static function cb_content_favorite_post($request) {
		return self::respond(array('MCP_Ajax', 'favorite_post'), $request);
	}

	/** POST /wp-json/mcp/v1/content/score（id、dir=up|down + _mcp_nonce） */
	public static function cb_content_score_post($request) {
		return self::respond(array('MCP_Ajax', 'score_post'), $request);
	}

	/** POST /wp-json/mcp/v1/content/vote（id、voted[] + _mcp_nonce） */
	public static function cb_content_submit_vote($request) {
		return self::respond(array('MCP_Ajax', 'submit_vote'), $request);
	}

	/** POST /wp-json/mcp/v1/content/answer/adopt（comment_id、desc + _mcp_nonce） */
	public static function cb_content_adopt_answer($request) {
		return self::respond(array('MCP_Ajax', 'adopt_answer'), $request);
	}

	/** GET /wp-json/mcp/v1/content/report-reasons */
	public static function cb_content_report_reasons($request) {
		return self::respond(array('MCP_Ajax', 'report_reasons'), $request);
	}

	/** POST /wp-json/mcp/v1/content/report（user_id|post_id、reason、reason_other、desc、url + _mcp_nonce） */
	public static function cb_content_submit_report($request) {
		return self::respond(array('MCP_Ajax', 'submit_report'), $request);
	}

	/** GET /wp-json/mcp/v1/content/poster（id） */
	public static function cb_content_poster($request) {
		return self::respond(array('MCP_Ajax', 'get_poster'), $request);
	}

	/** POST /wp-json/mcp/v1/content/resource/download（id、index；handler 内限流 resource_dl） */
	public static function cb_content_resource_download($request) {
		return self::respond(array('MCP_Ajax', 'resource_download'), $request);
	}

	/** GET /wp-json/mcp/v1/content/resource/downloads */
	public static function cb_content_resource_downloads($request) {
		return self::respond(array('MCP_Ajax', 'get_resource_downloads'), $request);
	}

	/** GET /wp-json/mcp/v1/content/post/rewards（id） */
	public static function cb_content_post_rewards($request) {
		return self::respond(array('MCP_Ajax', 'post_rewards'), $request);
	}

	/** GET /wp-json/mcp/v1/content/post/pay-info（id） */
	public static function cb_content_post_pay_info($request) {
		return self::respond(array('MCP_Ajax', 'post_pay_info'), $request);
	}

	/** POST /wp-json/mcp/v1/content/follow（id + _mcp_nonce） */
	public static function cb_content_follow_user($request) {
		return self::respond(array('MCP_Ajax', 'follow_user'), $request);
	}

	/* ---------------- Shop 域 ---------------- */

	/** GET /wp-json/mcp/v1/shop/orders */
	public static function cb_shop_orders($request) {
		return self::respond(array('MCP_Ajax', 'get_orders'), $request);
	}

	/** GET /wp-json/mcp/v1/shop/order（id） */
	public static function cb_shop_order($request) {
		return self::respond(array('MCP_Ajax', 'get_order_detail'), $request);
	}

	/** GET /wp-json/mcp/v1/shop/latest-pending-order（payment_id 可选） */
	public static function cb_shop_latest_pending_order($request) {
		return self::respond(array('MCP_Ajax', 'latest_pending_order'), $request);
	}

	/** GET /wp-json/mcp/v1/shop/cart（匿名 logged=0） */
	public static function cb_shop_cart($request) {
		return self::respond(array('MCP_Ajax', 'get_cart'), $request);
	}

	/** POST /wp-json/mcp/v1/shop/cart/add（product_id、count、options + _mcp_nonce） */
	public static function cb_shop_cart_add($request) {
		return self::respond(array('MCP_Ajax', 'cart_add'), $request);
	}

	/** POST /wp-json/mcp/v1/shop/cart/update（product_id、options、count + _mcp_nonce） */
	public static function cb_shop_cart_update($request) {
		return self::respond(array('MCP_Ajax', 'cart_update'), $request);
	}

	/** POST /wp-json/mcp/v1/shop/cart/delete（product_id、options + _mcp_nonce） */
	public static function cb_shop_cart_del($request) {
		return self::respond(array('MCP_Ajax', 'cart_del'), $request);
	}

	/** GET /wp-json/mcp/v1/shop/addresses（需登录） */
	public static function cb_shop_addresses($request) {
		return self::respond(array('MCP_Ajax', 'get_addresses'), $request);
	}

	/** POST /wp-json/mcp/v1/shop/address/save（id、name、phone、province、city、address、is_default + _mcp_nonce） */
	public static function cb_shop_save_address($request) {
		return self::respond(array('MCP_Ajax', 'save_address'), $request);
	}

	/** POST /wp-json/mcp/v1/shop/address/delete（id + _mcp_nonce） */
	public static function cb_shop_del_address($request) {
		return self::respond(array('MCP_Ajax', 'del_address'), $request);
	}

	/** POST /wp-json/mcp/v1/shop/order/comment（order_id、comment、score_product、score_service、score_shipping、img_ids + _mcp_nonce） */
	public static function cb_shop_order_comment($request) {
		return self::respond(array('MCP_Ajax', 'submit_order_comment'), $request);
	}

	/** POST /wp-json/mcp/v1/shop/after-sale/apply（order_id、type、price、reason、remark + _mcp_nonce） */
	public static function cb_shop_apply_after_sale($request) {
		return self::respond(array('MCP_Ajax', 'apply_after_sale'), $request);
	}

	/** GET /wp-json/mcp/v1/shop/after-sale（id） */
	public static function cb_shop_after_sale($request) {
		return self::respond(array('MCP_Ajax', 'get_after_sale'), $request);
	}

	/** GET /wp-json/mcp/v1/shop/after-sale/records（id） */
	public static function cb_shop_after_sale_records($request) {
		return self::respond(array('MCP_Ajax', 'after_sale_records'), $request);
	}

	/** GET /wp-json/mcp/v1/shop/favorites（匿名 logged=0） */
	public static function cb_shop_favorites($request) {
		return self::respond(array('MCP_Ajax', 'get_shop_favorites'), $request);
	}

	/** POST /wp-json/mcp/v1/shop/favorite（id + _mcp_nonce） */
	public static function cb_shop_favorite($request) {
		return self::respond(array('MCP_Ajax', 'shop_favorite'), $request);
	}

	/** POST /wp-json/mcp/v1/shop/coupon-check（coupon、product_id、price + _mcp_nonce） */
	public static function cb_shop_coupon_check($request) {
		return self::respond(array('MCP_Ajax', 'shop_coupon_check'), $request);
	}

	/** GET /wp-json/mcp/v1/shop/ready */
	public static function cb_shop_ready($request) {
		return self::respond(array('MCP_Ajax', 'shop_ready'), $request);
	}

	/** GET /wp-json/mcp/v1/shop/contacts */
	public static function cb_shop_contacts($request) {
		return self::respond(array('MCP_Ajax', 'shop_contacts'), $request);
	}

	/** GET /wp-json/mcp/v1/shop/discounts（id） */
	public static function cb_shop_discounts($request) {
		return self::respond(array('MCP_Ajax', 'get_discounts'), $request);
	}

	/** GET /wp-json/mcp/v1/shop/order/preview（items[] 或 id/qty/options） */
	public static function cb_shop_order_preview($request) {
		return self::respond(array('MCP_Ajax', 'order_preview'), $request);
	}

	/** GET /wp-json/mcp/v1/shop/pay-info（order_id） */
	public static function cb_shop_pay_info($request) {
		return self::respond(array('MCP_Ajax', 'pay_info'), $request);
	}

	/** POST /wp-json/mcp/v1/shop/pay/initiate（order_id、method + _mcp_nonce；有真实支付副作用） */
	public static function cb_shop_pay_initiate($request) {
		return self::respond(array('MCP_Ajax', 'pay_initiate'), $request);
	}

	/** GET /wp-json/mcp/v1/shop/nonce */
	public static function cb_shop_nonce($request) {
		return self::respond(array('MCP_Ajax', 'shop_nonce'), $request);
	}

	/* ---------------------------------------------------------------- 响应 */

	/**
	 * 调 handler → 捕获 envelope → 包装 WP_REST_Response。
	 * 参数取 $request->get_params()（GET query / POST form / JSON body 由 WP 合并），
	 * 由 MCP_Rest_Bridge 写入 $_REQUEST 再还原。
	 */
	private static function respond($callable, $request) {
		$params = array();
		$files = array();
		$method = 'GET';
		if (is_object($request)) {
			if (method_exists($request, 'get_params')) {
				$p = $request->get_params();
				if (is_array($p)) $params = $p;
			}
			if (method_exists($request, 'get_file_params')) {
				$f = $request->get_file_params();
				if (is_array($f)) $files = $f;
			}
			if (method_exists($request, 'get_method')) {
				$method = (string) $request->get_method();
			}
		}
		try {
			$envelope = MCP_Rest_Bridge::invoke($callable, $params, $method, $files);
		} catch (Throwable $e) {
			$envelope = null;
		}
		if (!is_array($envelope) || !array_key_exists('code', $envelope)) {
			$envelope = array('code' => 500, 'msg' => '接口暂不可用', 'data' => array(), 'has_more' => false, 'total' => 0);
		}
		$status = 200;
		$code = (int) $envelope['code'];
		if ($code >= 400 && $code < 600) $status = $code;
		$response = class_exists('WP_REST_Response') ? new WP_REST_Response($envelope, $status) : $envelope;

		/* 等价 MCP_Security::browser_cache_headers()（捕获模式下 ok()/err() 不再直接发 HTTP 头） */
		if (is_object($response) && method_exists($response, 'header')) {
			if (!is_user_logged_in()) $response->header('Cache-Control', 'public, max-age=60');
			$hit = (class_exists('MCP_Ajax') && method_exists('MCP_Ajax', 'cache_hit')) ? (bool) MCP_Ajax::cache_hit() : false;
			$response->header('X-MCP-Cache', $hit ? 'HIT' : 'MISS');
		}
		return $response;
	}
}
