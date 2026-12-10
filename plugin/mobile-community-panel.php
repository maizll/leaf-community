<?php
/**
 * Plugin Name: 移动端社区面板
 * Description: 轻 App 风格移动端面板，适配子比主题（Zibll）。底部固定 Tab + 中间悬浮发布按钮，桌面端自动隐藏。AJAX 接口复用子比原生权限/付费/VIP 判断，不修改子比文件、不新建任何表。
 * Version: 3.0.2
 * Author: YG
 * Text Domain: mcp-panel
 * Requires PHP: 7.0
 *
 * 目录结构（标准化）：
 *   mobile-community-panel.php        入口：常量 + 加载顺序 + 钩子（仅编排，不写业务）
 *   includes/functions.php             公共函数（mcp_* 前缀）：主题检测/当前URL/前端发布
 *   includes/class-mcp-security.php    安全层：写接口 nonce + 限流 + 缓存响应头
 *   includes/class-mcp-ajax.php        接口层：全部 mobile_community_* action
 *   includes/class-mcp-admin.php       后台设置页（CSF）
 *   includes/class-mcp-frontend.php    前台输出：面板壳 + ?mcp_app=1 App 入口
 *   includes/class-mcp-update.php      在线更新：版本源比对 + 一键升级 + APK 检查
 *   includes/class-mcp-icons.php       SVG 图标库
 *   assets/app/                        App 前端 SPA（随插件升级自动发布到 /app/）
 */

if (!defined('ABSPATH')) exit;

define('MCP_VER', '3.0.2');
define('MCP_DIR', plugin_dir_path(__FILE__));
define('MCP_URL', plugin_dir_url(__FILE__));

/* 公共函数（必须最先加载：后续所有文件都可能调用 mcp_*） */
require_once MCP_DIR . 'includes/functions.php';

/* 在线更新（不依赖子比主题，任何环境都可用） */
require_once MCP_DIR . 'includes/class-mcp-update.php';
add_action('plugins_loaded', array('MCP_Update', 'init'), 11);

/* 主题依赖检测（兼容父主题与子主题）：非 zibll 时停止加载后续模块 */
add_action('plugins_loaded', function () {
	if (mcp_is_zibll_theme()) return;
	add_action('admin_notices', function () {
		echo '<div class="notice notice-error"><p><b>移动端社区面板</b>：本插件依赖子比（Zibll）主题，当前主题不是 zibll，插件已停止加载。</p></div>';
	});
}, 5);

/* 子比相关模块（依赖主题加载顺序，必须挂在 after_setup_theme） */
add_action('after_setup_theme', 'mcp_bootstrap', 1);
function mcp_bootstrap() {
	if (!mcp_is_zibll_theme()) return; // 双保险
	require_once MCP_DIR . 'includes/class-mcp-icons.php';
	require_once MCP_DIR . 'includes/class-mcp-security.php';
	require_once MCP_DIR . 'includes/class-mcp-content.php';
	require_once MCP_DIR . 'includes/class-mcp-admin.php';
	require_once MCP_DIR . 'includes/class-mcp-ajax.php';
	require_once MCP_DIR . 'includes/class-mcp-frontend.php';
	require_once MCP_DIR . 'includes/class-mcp-options.php';   // CSF 后台设置（唯一入口）
	MCP_Ajax::init();
	MCP_Frontend::init();
	MCP_Options::init();
	add_action('admin_notices', array('MCP_Options', 'diagnose_notice'));
	MCP_Options::migrate();          // 旧散装 option 一次性归并
	// 兜底：CSF 不可用（或非子比主题）时，用旧设置页保证后台始终有入口，
	// 绝不会出现「菜单不存在 → 抱歉，您无权访问此页面」。
	add_action('admin_menu', function () {
		if (!MCP_Options::$csf_ready) { MCP_Admin::init(); }
	}, 5);
}

/* 前端发布触发：版本变化自动发布 /app/（后台请求时自动执行） */
add_action('admin_init', 'mcp_maybe_sync_frontend');
add_action('upgrader_process_complete', function () { mcp_maybe_sync_frontend(); }, 10, 0);
add_action('admin_notices', 'mcp_sync_admin_notice');

/* ---------------------------------------------------------------------------
 * 默认配置（全部后台可视化配置，无硬编码 ID/链接/文字）
 * ------------------------------------------------------------------------- */
function mcp_defaults() {
	return array(
		'enabled'            => 1,
		'desktop_hide'       => 1,
		'max_tabs'           => 6,
		'accent'             => '',           // 空=跟随子比 --theme-color
		'radius'             => 0,            // 0=跟随子比 --main-radius
		'gap'                => 10,           // 卡片间距 px
		'per_page'           => 10,
		'pull_refresh'       => 1,
		'home_tabs'          => 1,
		'lazy'               => 1,            // 图片懒加载
		'notice_on'          => 0,            // 圈子页公告开关
		'notice_content'     => '',           // 公告内容
		'notice_url'         => '',           // 公告跳转（可空）
		'debug'              => 0,            // 调试模式：接口返回 debug 信息 + 前端控制台打印
		'api_mode'           => 'local',      // 接口地址模式：local=本站 admin-ajax | proxy=Nginx 代理路径 | custom=自定义完整地址
		'api_base'           => '',           // custom 模式的完整接口地址（如 https://api.xxx.com/wp-admin/admin-ajax.php）
		'cache_on'           => 1,            // 列表缓存（游客请求，5 分钟 transient）
		'placeholder'        => '',           // 占位图 URL（空=内置 data-svg）
		'sale_meta_key'      => 'zibpay_paycount',
		'post_contribute'    => '',
		'msg_page_id'        => 0,
		'user_center_page_id'=> 0,
		'tabs'               => array(
			array('id' => 'home',  'on' => 1, 'name' => '首页', 'icon' => 'home', 'sort' => 1),
			array('id' => 'boards','on' => 1, 'name' => '圈子', 'icon' => 'grid', 'sort' => 2),
			array('id' => 'shop',  'on' => 1, 'name' => '商城', 'icon' => 'shop', 'sort' => 4),
			array('id' => 'msg',   'on' => 1, 'name' => '消息', 'icon' => 'msg',  'sort' => 5),
			array('id' => 'me',    'on' => 1, 'name' => '我的', 'icon' => 'me',   'sort' => 6),
		),
		'custom_tabs'        => array(),  // {on,name,icon,page_id,url,sort}
		'boards'             => array(),  // {on,name,icon,src(cat/shop/forum/page/url),tid,url,sort}
		'home_page_tabs'     => array('all'=>1,'post'=>1,'pay'=>1,'shop'=>1,'forum'=>1),
	);
}

function mcp_get_opt($key = null) {
	$o = get_option('mcp_options', array());
	$o = wp_parse_args(is_array($o) ? $o : array(), mcp_defaults());
	return $key === null ? $o : (isset($o[$key]) ? $o[$key] : null);
}

function mcp_current_url() {
	$host = isset($_SERVER['HTTP_HOST']) ? sanitize_text_field(wp_unslash($_SERVER['HTTP_HOST'])) : '';
	$uri  = isset($_SERVER['REQUEST_URI']) ? sanitize_text_field(wp_unslash($_SERVER['REQUEST_URI'])) : '';
	return esc_url_raw('http' . (is_ssl() ? 's' : '') . '://' . $host . $uri);
}

/* 激活/停用 */
register_activation_hook(__FILE__, function () {
	if (false === get_option('mcp_options', false)) add_option('mcp_options', mcp_defaults());
	mcp_sync_frontend();                       // 激活即发布前端到 /app/
	update_option('mcp_sync_ver', MCP_VER);
});
register_deactivation_hook(__FILE__, function () {
	// 清理本插件全部 transient 缓存（不留无效数据）
	global $wpdb;
	$wpdb->query("DELETE FROM {$wpdb->options} WHERE option_name LIKE '_transient_mcp_%' OR option_name LIKE '_transient_timeout_mcp_%'");
});
