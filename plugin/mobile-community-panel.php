<?php
/**
 * Plugin Name: 移动端社区面板
 * Description: 轻 App 风格移动端面板，适配子比主题（Zibll）。底部固定 Tab + 中间悬浮发布按钮，桌面端自动隐藏。AJAX 接口复用子比原生权限/付费/VIP 判断，不修改子比文件、不新建任何表。
 * Version: 2.4.0
 * Author: YG
 * Text Domain: mcp-panel
 * Requires PHP: 7.0
 */

if (!defined('ABSPATH')) exit;

define('MCP_VER', '2.4.0');
define('MCP_DIR', plugin_dir_path(__FILE__));
define('MCP_URL', plugin_dir_url(__FILE__));

/* 主题依赖检测（兼容子比父主题与子主题） */
function mcp_is_zibll_theme() {
	return get_template() === 'zibll' || get_stylesheet() === 'zibll';
}

require_once MCP_DIR . 'includes/class-mcp-update.php';
add_action('plugins_loaded', array('MCP_Update', 'init'), 11);

add_action('plugins_loaded', function () {
	if (mcp_is_zibll_theme()) return;
	add_action('admin_notices', function () {
		echo '<div class="notice notice-error"><p><b>移动端社区面板</b>：本插件依赖子比（Zibll）主题，当前主题不是 zibll，插件已停止加载。</p></div>';
	});
}, 5);

add_action('after_setup_theme', 'mcp_bootstrap', 1);

/* ── 前端自动发布：把 assets/app 发布到站点根 /app/（App 静态入口） ── */
function mcp_rcopy($src, $dst, &$n) {
	@mkdir($dst, 0755, true);
	foreach (scandir($src) as $f) {
		if ($f === '.' || $f === '..') continue;
		$s = $src . '/' . $f; $d = $dst . '/' . $f;
		if (is_dir($s)) mcp_rcopy($s, $d, $n);
		elseif (@copy($s, $d)) $n++;
	}
}
function mcp_sync_frontend() {
	$src = MCP_DIR . 'assets/app';
	$dst = ABSPATH . 'app';
	if (!is_dir($src)) return array('ok' => false, 'files' => 0, 'msg' => '插件内前端源目录缺失');
	if (!is_dir($dst) && !wp_is_writable(ABSPATH)) return array('ok' => false, 'files' => 0, 'msg' => '站点根目录不可写，请在宝塔手动上传 app 文件夹（app-upload.zip）');
	$n = 0;
	mcp_rcopy($src, $dst, $n);
	update_option('mcp_frontend_ver', MCP_VER);
	return array('ok' => true, 'files' => $n, 'msg' => '已发布 ' . $n . ' 个文件到 /app/');
}
function mcp_maybe_sync_frontend() {
	if (!current_user_can('manage_options') || wp_doing_ajax()) return;
	if (get_option('mcp_sync_ver') === MCP_VER) return;
	$r = mcp_sync_frontend();
	update_option('mcp_sync_ver', MCP_VER);
	if (empty($r['ok'])) set_transient('mcp_sync_notice', $r['msg'], 300);
}
add_action('upgrader_process_complete', function () {
	if (get_option('mcp_sync_ver') !== MCP_VER) {
		$r = mcp_sync_frontend();
		update_option('mcp_sync_ver', MCP_VER);
	}
}, 10, 0);
register_activation_hook(__FILE__, function () {
	mcp_sync_frontend();
	update_option('mcp_sync_ver', MCP_VER);
});
add_action('admin_notices', function () {
	if (!current_user_can('manage_options')) return;
	$msg = get_transient('mcp_sync_notice');
	if (!$msg) return;
	echo '<div class="notice notice-warning"><p><b>移动端社区面板</b>：前端未能自动发布到 /app/（' . esc_html($msg) . '）。App 仍可通过插件动态入口访问；也可在 <a href="' . esc_url(admin_url('admin.php?page=mcp-update')) . '">在线更新页</a> 重试。</p></div>';
});
function mcp_bootstrap() {
	if (!mcp_is_zibll_theme()) return; // 双保险
	require_once MCP_DIR . 'includes/class-mcp-icons.php';
	require_once MCP_DIR . 'includes/class-mcp-admin.php';
	require_once MCP_DIR . 'includes/class-mcp-ajax.php';
	require_once MCP_DIR . 'includes/class-mcp-frontend.php';
	MCP_Admin::init();
	MCP_Ajax::init();
	MCP_Frontend::init();
}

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
});
register_deactivation_hook(__FILE__, function () {
	// 清理本插件全部 transient 缓存（不留无效数据）
	global $wpdb;
	$wpdb->query("DELETE FROM {$wpdb->options} WHERE option_name LIKE '_transient_mcp_list_%' OR option_name LIKE '_transient_timeout_mcp_list_%'");
});
