<?php
/**
 * Plugin Name: 移动端社区面板
 * Description: 轻 App 风格移动端面板，适配子比主题（Zibll）。底部固定 Tab + 中间悬浮发布按钮，桌面端自动隐藏。AJAX 接口复用子比原生权限/付费/VIP 判断，不修改子比文件、不新建任何表。
 * Version: 3.89.1
 * Author: YG
 * Text Domain: mcp-panel
 * Requires PHP: 7.0
 * Requires at least: 5.5
 * Update URI: https://github.com/maizll/leaf-community
 *
 * 目录结构（标准化）：
 *   mobile-community-panel.php        入口：常量 + 加载顺序 + 钩子（仅编排，不写业务）
 *   includes/functions.php             公共函数（mcp_* 前缀）：主题检测/当前URL
 *   includes/class-mcp-security.php    安全层：写接口 nonce + 限流 + 缓存响应头
 *   includes/class-mcp-ajax.php        接口层：全部 mobile_community_* action
 *   includes/class-mcp-admin.php       后台设置页（CSF）
 *   includes/class-mcp-frontend.php    仅 ?mcp_app=1 的 H5 独立入口（不注入任何前台页面）
 *   includes/class-mcp-update.php      在线更新：版本源比对 + 一键升级 + APK 检查
 *   includes/class-mcp-icons.php       SVG 图标库
 *   assets/app/                        App 前端 SPA（随插件升级自动发布到 /app/）
 */

if (!defined('ABSPATH')) exit;

define('MCP_VER', '3.89.1');
define('MCP_FILE', __FILE__);                    // WordPress 更新机制需要插件主文件路径
define('MCP_BASENAME', plugin_basename(__FILE__)); // 形如 mobile-community-panel/mobile-community-panel.php
define('MCP_DIR', plugin_dir_path(__FILE__));
define('MCP_URL', plugin_dir_url(__FILE__));

/* 公共函数（必须最先加载：后续所有文件都可能调用 mcp_*） */
require_once MCP_DIR . 'includes/functions.php';

/* 在线更新（不依赖子比主题，任何环境都可用） */
require_once MCP_DIR . 'includes/class-mcp-update.php';
add_action('plugins_loaded', array('MCP_Update', 'init'), 11);

/* WordPress 标准更新机制（后台「插件」列表原生提示 + 原生升级流程） */
require_once MCP_DIR . 'includes/class-mcp-wp-update.php';
MCP_WP_Update::init();

/* ---------------------------------------------------------------------------
 * 主题依赖检测（按子比附加插件规范）
 *   非 zibll 时：仅 admin_notices 提示，并终止后续所有模块加载。
 * ------------------------------------------------------------------------- */
if (!mcp_is_zibll_theme()) {
	add_action('admin_notices', function () {
		echo '<div class="notice notice-error"><p><b>移动端社区面板</b>：本插件依赖子比（Zibll）主题。'
			. '当前主题 <code>' . esc_html(get_stylesheet()) . '</code> 不是 zibll，插件已停止加载。</p></div>';
	});
	return;   // 规范要求：直接终止，不留半加载状态
}

/* ---------------------------------------------------------------------------
 * 文件作用域注册 after_setup_theme 回调（规范要求）
 *   绝不能在 after_setup_theme 的回调里再往 after_setup_theme 加回调——
 *   此时 WP_Hook 迭代可能已越过该优先级，新回调不会执行（这正是 CSF 菜单注册不上、'
 *   后台报「抱歉，您无权访问此页面」的根因）。
 * ------------------------------------------------------------------------- */
add_action('after_setup_theme', 'mcp_bootstrap', 1);

function mcp_bootstrap() {
	/* zibpay 兜底层：只有真插件（主题的 zibpay/functions.php）不在时才加载。
	   必须放在 after_setup_theme —— 主题的 functions.php 在那之前已经 include
	   完 zibpay/functions.php，此时真插件定义的函数/类才在；
	   放文件顶部会因为插件先于主题加载而误判为「不存在」。

	   注意：判断真插件不能靠 class_exists('zibpay')，因为兼容层自己就声明了这个类，
	   PHP 会在编译期提前绑定它，class_exists 必然为真。兼容层内部改用
	   zibpay_get_payment_methods() / ZibCardPass 探测，详见该文件顶部注释。 */
	require_once MCP_DIR . 'includes/class-zibpay-lite.php';
	require_once MCP_DIR . 'includes/class-mcp-icons.php';
	require_once MCP_DIR . 'includes/class-mcp-license.php';
	require_once MCP_DIR . 'includes/class-mcp-security.php';
	require_once MCP_DIR . 'includes/class-mcp-content.php';
	require_once MCP_DIR . 'includes/class-mcp-admin.php';
	require_once MCP_DIR . 'includes/class-mcp-ajax.php';
	require_once MCP_DIR . 'includes/class-mcp-frontend.php';
	MCP_Ajax::init();
	MCP_Frontend::init();
}

/* ---------------------------------------------------------------------------
 * CSF 后台设置（唯一入口）
 *   规范：在文件顶层 require + 顶层 add_action('after_setup_theme', cb)
 *   回调内第一件事是 if (!is_admin()) return;
 * ------------------------------------------------------------------------- */
require_once MCP_DIR . 'includes/class-mcp-options.php';
add_action('after_setup_theme', array('MCP_Options', 'register'), 10);
add_action('admin_init', array('MCP_Options', 'migrate'));
add_action('admin_init', array('MCP_Options', 'legacy_redirect'));
/* 一键恢复默认四频道（不依赖 CSF，后台预览区的按钮会用到） */
add_action('admin_post_mcp_restore_channels', array('MCP_Options', 'restore_channels'));
add_action('admin_notices', array('MCP_Options', 'diagnose_notice'));
add_action('admin_enqueue_scripts', array('MCP_Options', 'admin_scripts'));
/* 兜底：CSF 不可用时回退旧设置页，保证后台永远有入口 */
add_action('admin_menu', function () {
	if (!MCP_Options::$csf_ready) { MCP_Admin::init(); }
}, 5);

/**
 * 「生成 APP」子菜单必须独立注册。
 *
 * 【原来的 bug】它写在 MCP_Admin::menu() 里，而 menu() 只在
 * `!MCP_Options::$csf_ready` 时才会被调用 —— 也就是只在 CSF 坏了、
 * 回退旧设置页的时候。CSF 正常时这个子菜单根本不存在，
 * 用户找遍后台也找不到「生成 APP」。
 *
 * 另外 CSF 的菜单 slug 是 mcp_options，不是 mcp-panel，
 * 挂错父级同样不会显示。
 *
 * 现在：无论 CSF 是否可用，都挂到当前真正生效的父菜单下。
 */
add_action('admin_menu', function () {
	$parent = MCP_Options::$csf_ready ? 'mcp_options' : 'mcp-panel';
	$cap    = 'manage_options';
	add_submenu_page($parent, '生成 APP', '生成 APP', $cap, 'mcp-build-app', array('MCP_Admin', 'build_page'));
}, 20);


/* ---------------------------------------------------------------------------
 * 默认配置（全部后台可视化配置，无硬编码 ID/链接/文字）
 * ------------------------------------------------------------------------- */
function mcp_defaults() {
	return array(
		'enabled'            => 1,
		'desktop_hide'       => 1,
		'max_tabs'           => 6,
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

		/* DIY 频道：底部 Tab 与页面完全由这里驱动，改名字/换图标/调顺序/增删都不用改源码。
		   type: feed=内容流(瀑布流) | forum=列表式帖子 | shop=商品网格 | cat=指定分类内容流
		         msg=消息 | me=我的（msg/me 为系统频道，建议保留） */
		/* 默认 4 个频道：左右各 2，发布按钮绝对居中，完全对称（大厂标准布局）。
		   消息入口在「我的」页顶部与首页右上角，不占底部栏。 */
		'channels'           => array(
			array('on' => 1, 'key' => 'home',  'name' => '首页', 'icon' => 'home',  'type' => 'feed',  'tax' => 0, 'sort' => 1),
			array('on' => 1, 'key' => 'forum', 'name' => '论坛', 'icon' => 'chat',  'type' => 'forum', 'tax' => 0, 'sort' => 2),
			array('on' => 1, 'key' => 'shop',  'name' => '商城', 'icon' => 'shop',  'type' => 'shop',  'tax' => 0, 'sort' => 3),
			array('on' => 1, 'key' => 'me',    'name' => '我的', 'icon' => 'user',  'type' => 'me',    'tax' => 0, 'sort' => 4),
		),
		'boards'             => array(),  // {on,name,icon,src(cat/shop/forum/page/url),tid,url,sort}

		/* 商城金刚区（商城页顶部快捷入口）：后台「前端 → 商城金刚区」可配置（repeater）。
		   action: filter_hot=热卖 | filter_new=新品 | filter_all=全部商品
		           go_orders=我的订单 | go_fav=我的收藏 | link=打开自定义链接 url */
		'shop_nav'           => array(
			array('icon' => 'fire',  'name' => '热卖榜',   'action' => 'filter_hot', 'url' => '', 'sort' => 1),
			array('icon' => 'star',  'name' => '新品',     'action' => 'filter_new', 'url' => '', 'sort' => 2),
			array('icon' => 'shop',  'name' => '全部商品', 'action' => 'filter_all', 'url' => '', 'sort' => 3),
			array('icon' => 'inbox', 'name' => '我的订单', 'action' => 'go_orders',  'url' => '', 'sort' => 4),
			array('icon' => 'heart', 'name' => '我的收藏', 'action' => 'go_fav',     'url' => '', 'sort' => 5),
		),
		'home_page_tabs'     => array('all'=>1,'post'=>1,'pay'=>1,'shop'=>1,'forum'=>1),
		// ---- v3.0 CSF 新增字段默认值（缺失会导致 mcp_get_opt 返回 null → 功能被误判关闭）----
		'empty_text_home'     => '还没有内容',
		'empty_text_msg'      => '暂无私聊消息',
		'feat_publish'        => 1,
		'pub_post'            => 1,   // 开放文章
		'profile_tpl'         => 'immersive',   // 「我的」页默认布局
		'pub_forum'           => 0,   // 开放论坛帖
		'pub_shop'            => 0,   // 开放商品
		'rate_post'           => 3,
		'min_lv_publish'      => 0,
		'audit_post'          => 'auto',
		'upload_max_mb'       => 5,
		'feat_comment'        => 1,
		'feat_like'           => 1,
		'feat_fav'            => 1,
		'feat_follow'         => 1,
		'feat_dm'             => 1,
		'feat_search'         => 1,
		'rate_comment'        => 20,
		'rate_dm'             => 30,
		'audit_comment'       => 0,
		'min_lv_comment'      => 0,
		'word_filter'         => '',
		'word_filter_action'  => 'pending',
		'maintain_on'         => 0,
		'maintain_text'       => '系统维护中，请稍后再来',
		'cache_ttl'           => 300,
		'update_url'          => '',
	);
}

/**
 * 读取选项（规范：static 缓存，只 get_option 一次）
 * $options_key 与 MCP_Options::KEY 必须一致。
 */
function mcp_get_opt($key = null, $default = null) {
	static $opts = null;
	if ($opts === null) {
		$o = get_option('mcp_options', array());
		$opts = wp_parse_args(is_array($o) ? $o : array(), mcp_defaults());
	}
	if ($key === null) return $opts;
	return array_key_exists($key, $opts) ? $opts[$key] : $default;
}

function mcp_current_url() {
	$host = isset($_SERVER['HTTP_HOST']) ? sanitize_text_field(wp_unslash($_SERVER['HTTP_HOST'])) : '';
	$uri  = isset($_SERVER['REQUEST_URI']) ? sanitize_text_field(wp_unslash($_SERVER['REQUEST_URI'])) : '';
	return esc_url_raw('http' . (is_ssl() ? 's' : '') . '://' . $host . $uri);
}

/* 激活/停用 */
register_activation_hook(__FILE__, function () {
	if (false === get_option('mcp_options', false)) add_option('mcp_options', mcp_defaults());
	// 前端发布已移除：整站即 H5，App 走 ?mcp_app=1 动态入口
});
register_deactivation_hook(__FILE__, function () {
	// 清理本插件全部 transient 缓存（不留无效数据）
	global $wpdb;
	$wpdb->query("DELETE FROM {$wpdb->options} WHERE option_name LIKE '_transient_mcp_%' OR option_name LIKE '_transient_timeout_mcp_%'");
});
