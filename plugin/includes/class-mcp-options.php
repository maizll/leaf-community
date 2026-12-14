<?php
/**
 * 移动端社区面板 · 后台设置（基于子比内置 CSF / Codestar Framework v2.2.0）
 *
 * 设计要点（对齐子比规范）：
 *  1. 必须挂在 after_setup_theme（插件先于主题加载，顶层调用会 class CSF not found）
 *  2. $options_key 全局唯一：mcp_options（与 mcp_get_opt() 读取的键一致，存量数据零迁移）
 *  3. 只在「本插件设置页」或「本插件自己的 CSF ajax 保存」时构建 section，避免每个后台请求都构建上千行数组
 *  4. 子比把这个版本的 wp_kses 自动清洗注释掉了，所以每个字段都显式提供 sanitize
 */
if (!defined('ABSPATH')) exit;

class MCP_Options {

	const KEY = 'mcp_options';
	/** CSF 是否成功注册；false 时由入口回退旧设置页，保证后台永远有入口 */
	public static $csf_ready = false;

	/** 兼容保留：注册已移到入口文件顶层，这里只做旧地址跳转 */
	public static function init() {
		add_action('admin_init', array(__CLASS__, 'legacy_redirect'));
	}

	/** CSF 页面上的更新面板脚本（AJAX，无整页刷新） */
	public static function admin_scripts($hook) {
		if (strpos((string)$hook, self::KEY) === false) return;
		$nonce = wp_create_nonce('mcp_admin_upd');
		$js = "(function(){var N=" . json_encode($nonce) . ",A=" . json_encode(admin_url('admin-ajax.php')) . ";
function post(act,i){var d=new FormData();d.append('action',act);d.append('nonce',N);if(i){for(var k in i)d.append(k,i[k]);}
return fetch(A,{method:'POST',body:d,credentials:'include'}).then(function(r){return r.json();});}
function say(el,t,ok){var n=document.getElementById(el);if(!n)return;n.textContent=t;n.style.color=ok?'#0a7a3f':'#b32d2e';}
document.addEventListener('click',function(e){
 var t=e.target;
 if(t.id==='mcpUpdCheck'){say('mcpUpdMsg','检查中…',true);post('mcp_admin_check').then(function(r){var d=r.data||{};say('mcpUpdMsg',r.success?('本地 v'+(d.local||'?')+' / 远程 v'+(d.remote||'?')+(d.has_new?'（有新版，去插件页更新）':'（已是最新）')):(d.msg||d||'检查失败'),r.success);}).catch(function(){say('mcpUpdMsg','网络异常',false);});}
 if(t.id==='mcpUpdUpload'){var f=document.getElementById('mcpUpdFile');if(!f||!f.files[0]){say('mcpUpdUpMsg','请先选择 zip 文件',false);return;}
  say('mcpUpdUpMsg','上传升级中…',true);var d=new FormData();d.append('action','mcp_admin_upload');d.append('nonce',N);d.append('file',f.files[0]);
  fetch(A,{method:'POST',body:d,credentials:'include'}).then(function(r){return r.json();}).then(function(r){say('mcpUpdUpMsg',r.success?((r.data&&r.data.msg)||'已升级'):(r.data||'失败'),r.success);}).catch(function(){say('mcpUpdUpMsg','网络异常',false);});}
});
})();";
		wp_add_inline_script('jquery', $js);
	}

	/**
	 * 旧/已删菜单 slug 自动跳到当前真实页面。
	 * 覆盖：mcp-panel（旧设置页）、mcp-update（已并入 CSF 的更新页）。
	 * 「生成 APP」「授权」已从后台移除，不再注册对应页面与菜单。
	 * 这样即使旧版本代码里还有指向它们的 wp_safe_redirect、旧书签、
	 * 或第三方插件残留链接，也不会出现「抱歉，您无权访问此页面」。
	 */
	public static function legacy_redirect() {
		if (empty($_GET['page'])) return;

		/* 旧 tab id → 新 tab id 的映射。
		   v3.26.0 把后台按 App 页面重组成 7 个 tab，
		   旧的 mcp_front / mcp_publish / mcp_control / mcp_tools 已删除。
		   这里做一次跳转，让旧书签/文档链接仍然落到正确的位置，而不是空页。 */
		$tabMap = array(
			'mcp_front'   => 'mcp_home',     // 前端 → 首页（当年大部分字段都在这）
			'mcp_publish' => 'mcp_home',     // 发布（H5 旧 tab 已移除） → 首页
			'mcp_control' => 'mcp_system',   // 控制 → 系统
			'mcp_tools'   => 'mcp_system',   // 维护 → 系统
			'mcp_basic'   => 'mcp_home',     // 基础 tab 已移除 → 首页
		);
		if (($_GET['page'] ?? '') === self::KEY && !empty($_GET['tab']) && isset($tabMap[$_GET['tab']])) {
			if (!current_user_can('manage_options')) return;
			wp_safe_redirect(add_query_arg(array(
				'page' => self::KEY,
				'tab'  => $tabMap[$_GET['tab']],
			), admin_url('admin.php')));
			exit;
		}

		$legacy = array('mcp-panel', 'mcp-update', 'mcp-options', 'mcp-settings');
		if (!in_array($_GET['page'], $legacy, true)) return;
		if (!current_user_can('manage_options')) return;

		// 目标页必须在当前环境真实存在，否则回退到兜底页
		$target = class_exists('CSF') ? self::KEY : 'mcp-panel';
		// 若目标就是当前 slug，避免自跳死循环
		if ($_GET['page'] === $target) return;
		wp_safe_redirect(add_query_arg('page', $target, admin_url('admin.php')));
		exit;
	}

	/** 诊断：CSF 可用但菜单未注册时给出明确提示（而不是让用户看到"无权访问"） */
	public static function diagnose_notice() {
		if (!current_user_can('manage_options')) return;
		if (!function_exists('mcp_is_zibll_theme') || !mcp_is_zibll_theme()) {
			echo '<div class="notice notice-error"><p><b>移动端社区</b>：当前未启用子比(zibll)主题，后台设置不可用。</p></div>';
			return;
		}
		if (!class_exists('CSF')) {
			echo '<div class="notice notice-error"><p><b>移动端社区</b>：未检测到子比内置 CSF 框架，已回退到简易设置页。</p></div>';
		}
	}

	/** 是否处于 ajax 保存上下文（此时不构建任何会联网的 content 字段） */
	private static function is_ajax_save() {
		return wp_doing_ajax() && !empty($_POST['action']) && strpos((string)$_POST['action'], 'csf_' . self::KEY) !== false;
	}

	/** 是否处于需要构建字段的上下文（照抄子比 admin-options.php 的 $no_create 守卫） */
	private static function need_fields() {
		if (wp_doing_ajax()) {
			return !empty($_POST['action']) && strpos((string)$_POST['action'], 'csf_' . self::KEY) !== false;
		}
		return !empty($_GET['page']) && $_GET['page'] === self::KEY;
	}

	public static function register() {
		self::$csf_ready = false;
		// 规范：回调内第一件事是 if (!is_admin()) return;
		if (!is_admin() && !wp_doing_ajax()) return;
		if (!function_exists('mcp_is_zibll_theme') || !mcp_is_zibll_theme()) return;
		if (!class_exists('CSF')) return;
		self::$csf_ready = true;

		CSF::createOptions(self::KEY, array(
			/* 菜单名与旧回退菜单、与用户习惯的叫法保持一致。
			   之前 CSF 显示「移动端社区」、回退页叫「社区面板」，两个名字
			   让用户在后台找「社区面板」时找不到。 */
			'menu_title'         => '社区面板',
			'menu_slug'          => self::KEY,
			'menu_icon'          => 'dashicons-smartphone',
			'menu_position'      => 59,
			'menu_type'          => 'menu',
			'menu_capability'    => 'manage_options',
			'framework_title'    => '移动端社区面板 <small>v' . MCP_VER . '</small>',
			'framework_class'    => 'mcp-csf',
			'show_in_customizer' => false,
			'ajax_save'          => true,
			'save_defaults'      => true,
			'footer_text'        => '落叶社区 · 移动端社区面板',
			'theme'              => 'light',
		));

		/* 父级 tab 按「App 里的页面」组织，而不是按技术模块 ——
		   管理员改东西时的思路是「我要改首页 / 商城 / 我的」，
		   不是「我要改前端 / 控制 / 维护」。
		   父级 tab 只放 id/title/icon，不能放 fields（否则子 section 会覆盖它）。 */
		CSF::createSection(self::KEY, array('id' => 'mcp_home',    'title' => '首页',   'icon' => 'fas fa-fw fa-home'));
		CSF::createSection(self::KEY, array('id' => 'mcp_forum',   'title' => '论坛',   'icon' => 'fas fa-fw fa-comments'));
		CSF::createSection(self::KEY, array('id' => 'mcp_shop',    'title' => '商城',   'icon' => 'fas fa-fw fa-shopping-bag'));
		CSF::createSection(self::KEY, array('id' => 'mcp_theme',   'title' => '外观',   'icon' => 'fas fa-fw fa-palette'));
		CSF::createSection(self::KEY, array('id' => 'mcp_system',  'title' => '系统',   'icon' => 'fas fa-fw fa-cog'));
		/* 旧的 mcp_front / mcp_publish / mcp_control / mcp_tools 已全部并入上面的页面 tab。
		   不再建空父级 —— 空的「前端(旧)」这类 tab 只会让后台显得乱。
		   旧书签跳到不存在的 tab 时 CSF 会自动落到第一个 tab。 */

		if (!self::need_fields()) return;

		self::section_theme();
		self::section_forum();
		self::section_front();
		self::section_update();
	}

	/**
	 * 外观 / DIY。
	 * 配色、圆角、明暗一律从子比主题读取（theme_skin_custom / theme_main_radius），
	 * 插件不再重复造一套 —— 同一个站点的网站和 App 必须同一套视觉。
	 * 这里只放子比没有的：品牌名、主体信息与原生会读取的模块开关。
	 */
	private static function section_theme() {
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_theme',
			'title'  => '品牌设置',
			'fields' => array(
				array(
					'id' => 'brand_name', 'type' => 'text', 'title' => 'App 品牌名',
					'desc' => '留空则使用 WordPress 站点名（登录页、分享文案等处使用）',
					'default' => '', 'sanitize' => 'sanitize_text_field',
				),
			),
		));
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_theme',
			'title'  => '品牌与主体信息',
			'fields' => array(
				array(
					'type'    => 'submessage', 'style' => 'info',
					'content' => '这些信息会出现在 App 的「关于」页、启动页和版权声明里。留空则用站点默认值。',
				),
				array(
					'id' => 'org_name', 'type' => 'text', 'title' => '产品名',
					'desc' => '关于页标题、启动页显示的名字。留空=站点名',
					'default' => '', 'sanitize' => 'sanitize_text_field',
				),
				array(
					'id' => 'org_company', 'type' => 'text', 'title' => '公司 / 主体名称',
					'desc' => '如「深圳市某某科技有限公司」，展示在关于页',
					'default' => '', 'sanitize' => 'sanitize_text_field',
				),
				array(
					'id' => 'org_contact', 'type' => 'text', 'title' => '联系方式',
					'desc' => '邮箱或电话，展示在关于页供用户反馈',
					'default' => '', 'sanitize' => 'sanitize_text_field',
				),
				array(
					'id' => 'org_privacy_url', 'type' => 'text', 'title' => '隐私政策链接',
					'desc' => '上架应用商店通常要求提供，展示在关于页',
					'default' => '', 'sanitize' => 'esc_url_raw',
				),
				array(
					'id' => 'org_icp', 'type' => 'text', 'title' => '备案号',
					'desc' => '如「粤ICP备xxxxxxxx号」，展示在关于页底部',
					'default' => '', 'sanitize' => 'sanitize_text_field',
				),
				array(
					'id' => 'org_copyright', 'type' => 'text', 'title' => '版权声明',
					'desc' => '留空自动生成「© 年份 站点名」',
					'default' => '', 'sanitize' => 'sanitize_text_field',
				),
			),
		));
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_theme',
			'title'  => '功能模块开关',
			'fields' => array(
				array(
					'id' => 'mod_drafts', 'type' => 'switcher', 'title' => '云端草稿箱',
					'desc' => '关闭后原生 App「我的」页隐藏草稿入口',
					'default' => 1, 'sanitize' => 'absint',
				),
			),
		));
	}

	/* ---------------------------------------------------------- 论坛 */
	private static function section_forum() {
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_forum',
			'title'  => '说明与跳转',
			'fields' => array(
				array(
					'type'    => 'content',
					'content' => '<b>论坛栏目直接读取子比主题配置</b><br>'
						. 'App 论坛页顶部的「关注 / 综合 / 版块 / 热门 …」栏目，以及「版块」里的分组，'
						. '全部来自子比主题的 <code>论坛 → 论坛首页栏目</code> 与 <code>版块分类</code>。'
						. '<br><br>在主题里改完这里自动同步，本插件不重复维护一份，避免两处配置打架。',
				),
				array(
					'type'    => 'content',
					'content' => '<a class="button button-secondary" href="' . esc_url(admin_url('admin.php?page=zibll_options#tab=bbs')) . '">前往主题论坛设置</a>',
				),
			),
		));
	}

	/* ---------------------------------------------------------- 前端 */
	private static function section_front() {
		/* 列表体验（这几项前端确实读取） */
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_home',
			'title'  => '列表与加载',
			'fields' => array(
				array('id' => 'per_page', 'type' => 'number', 'title' => '每页条数', 'default' => 10, 'min' => 5, 'max' => 30, 'sanitize' => 'absint'),
				array('id' => 'pull_refresh', 'type' => 'switcher', 'title' => '下拉刷新', 'default' => 1, 'sanitize' => 'absint'),
				array('id' => 'home_tabs', 'type' => 'switcher', 'title' => '首页显示分类 Tab', 'desc' => '关闭后首页只显示「推荐」', 'default' => 1, 'sanitize' => 'absint'),
				array(
					/* 首页顶部频道条：5 个 switcher 嵌套在 fieldset 里，
					   表单提交为 mcp_options[home_page_tabs][all|post|pay|shop|forum]，
					   保存后仍是 $o['home_page_tabs'][$k] 的关联数组，
					   与 mcp_defaults()、get_circles() 及旧回退页读取方式保持一致。 */
					'id'       => 'home_page_tabs',
					'type'     => 'fieldset',
					'title'    => '首页频道 Tab',
					'desc'     => '控制首页顶部频道条显示哪些 tab；至少留一个',
					'default'  => array('all' => 1, 'post' => 1, 'pay' => 1, 'shop' => 1, 'forum' => 1),
					'fields'   => array(
						array('id' => 'all',   'type' => 'switcher', 'title' => '全部(all)',   'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
						array('id' => 'post',  'type' => 'switcher', 'title' => '文章(post)',  'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
						array('id' => 'pay',   'type' => 'switcher', 'title' => '付费(pay)',   'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
						array('id' => 'shop',  'type' => 'switcher', 'title' => '商城(shop)',  'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
						array('id' => 'forum', 'type' => 'switcher', 'title' => '论坛(forum)', 'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
					),
					'sanitize' => function ($v) {
						$in  = is_array($v) ? $v : array();
						$out = array();
						foreach (array('all', 'post', 'pay', 'shop', 'forum') as $k) {
							$out[$k] = !empty($in[$k]) ? 1 : 0;
						}
						return $out;
					},
				),
			),
		));

		/* 首页轮播 */
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_home',
			'title'  => '首页轮播图',
			'fields' => array(
				array(
					'type'    => 'subheading',
					'content' => '首页顶部的轮播图。<b>不配置任何图片时不会显示轮播区</b>（不会渲染一个空的渐变色块）。'
						. '公告文字会作为轮播文案之一。',
				),
				array('id' => 'home_banner_on', 'type' => 'switcher', 'title' => '启用首页轮播', 'default' => 0, 'sanitize' => 'absint'),
				array(
					'id'     => 'home_slides',
					'type'   => 'repeater',
					'title'  => '轮播项',
					'button_title' => '添加轮播',
					'max'    => 8,
					'fields' => array(
						array('id' => 'img', 'type' => 'upload', 'title' => '图片', 'library' => 'image', 'sanitize' => 'esc_url_raw'),
						array('id' => 'text', 'type' => 'text', 'title' => '文案', 'default' => '', 'sanitize' => 'sanitize_text_field'),
						array('id' => 'url', 'type' => 'text', 'title' => '跳转链接', 'desc' => '可留空', 'default' => '', 'sanitize' => 'esc_url_raw'),
						array('id' => 'sort', 'type' => 'number', 'title' => '排序', 'default' => 1, 'min' => 1, 'max' => 99, 'sanitize' => 'absint'),
					),
					'sanitize' => function ($v) {
						$out = array();
						foreach ((array)$v as $r) {
							if (!is_array($r)) continue;
							$img = isset($r['img']) ? $r['img'] : '';
							if (is_array($img)) $img = isset($img['url']) ? $img['url'] : '';
							$txt = sanitize_text_field($r['text'] ?? '');
							/* 没图也没文案的行直接丢弃，避免渲染空块 */
							if (!$img && $txt === '') continue;
							$out[] = array(
								'img'  => esc_url_raw($img),
								'text' => $txt,
								'url'  => esc_url_raw($r['url'] ?? ''),
								'sort' => absint($r['sort'] ?? 0),
							);
						}
						usort($out, function ($a, $b) { return $a['sort'] - $b['sort']; });
						return $out;
					},
				),
			),
		));

		/* 商城轮播：插件可独立控制，同时支持读取主题幻灯片作为兜底 */
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_shop',
			'title'  => '商城轮播图',
			'fields' => array(
				array(
					'type'    => 'subheading',
					'content' => '商城页顶部的轮播图。留空则自动读取子比主题「幻灯片」小工具的内容（跟随主题）；'
						. '填了就只用这里配置的（插件独立控制）。',
				),
				array(
					'id'     => 'shop_slides',
					'type'   => 'repeater',
					'title'  => '轮播项',
					'button_title' => '添加轮播',
					'max'    => 6,
					'fields' => array(
						array('id' => 'img', 'type' => 'upload', 'title' => '图片', 'library' => 'image', 'sanitize' => 'esc_url_raw'),
						array('id' => 'title', 'type' => 'text', 'title' => '标题', 'sanitize' => 'sanitize_text_field'),
						array('id' => 'url', 'type' => 'text', 'title' => '跳转链接', 'desc' => '可留空', 'sanitize' => 'esc_url_raw'),
					),
					'sanitize' => function ($v) {
						$out = array();
						foreach ((array)$v as $r) {
							if (!is_array($r)) continue;
							$img = isset($r['img']) ? $r['img'] : '';
							// upload 字段可能返回数组，取 url
							if (is_array($img)) $img = isset($img['url']) ? $img['url'] : '';
							if (!$img) continue;
							$out[] = array(
								'img'   => esc_url_raw($img),
								'title' => sanitize_text_field($r['title'] ?? ''),
								'url'   => esc_url_raw($r['url'] ?? ''),
							);
						}
						return $out;
					},
				),
				array('id' => 'shop_banner_on', 'type' => 'switcher', 'title' => '商城页显示轮播', 'default' => 1, 'sanitize' => 'absint'),
			),
		));

		/* 商城金刚区：商城页顶部快捷入口（后台配置后覆盖内置默认五项） */
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_shop',
			'title'  => '商城分类入口',
			'fields' => array(
				array(
					'type'    => 'subheading',
					'content' => '商城页顶部的快捷入口（金刚区），按「排序」从小到大从左到右排列。'
						. '<br><b>动作</b>：<code>filter_hot</code>=热卖筛选 · <code>filter_new</code>=新品筛选 · <code>filter_all</code>=全部商品 · '
						. '<code>go_orders</code>=我的订单 · <code>go_fav</code>=我的收藏 · <code>link</code>=打开「自定义链接」。'
						. '<br><b>自定义链接</b>：动作选 <code>link</code> 时必填；<code>go_orders</code> 填了也优先跳该地址。'
						. '<br><span style="color:#b32d2e"><b>注意</b>：名称为空的行保存时会被丢弃</span>，添加后请填写名称。'
						. '全部行都被丢弃时自动回退内置五项（热卖榜 / 新品 / 全部商品 / 我的订单 / 我的收藏）。',
				),
				array(
					'id'     => 'shop_nav',
					'type'   => 'repeater',
					'title'  => '金刚区入口',
					'button_title' => '添加入口',
					'max'    => 10,
					'min'    => 0,    /* 允许删到 0（删空自动回退内置五项） */
					'fields' => array(
						array('id' => 'icon', 'type' => 'select', 'title' => '图标', 'default' => 'grid',
							'options' => array(
								'fire' => '火焰', 'star' => '星标', 'shop' => '购物袋', 'inbox' => '收件箱',
								'heart' => '爱心', 'grid' => '网格', 'home' => '首页', 'chat' => '对话',
								'bell' => '铃铛', 'user' => '用户', 'eye' => '眼睛', 'compass' => '罗盘',
								'book' => '书本', 'link' => '链接', 'clock' => '时钟', 'bookmark' => '书签',
							),
							'sanitize' => 'sanitize_key'),
						array('id' => 'name', 'type' => 'text', 'title' => '名称', 'default' => '', 'sanitize' => 'sanitize_text_field'),
						array('id' => 'action', 'type' => 'select', 'title' => '动作', 'default' => 'filter_all',
							'options' => array(
								'filter_hot' => '热卖筛选（filter_hot）',
								'filter_new' => '新品筛选（filter_new）',
								'filter_all' => '全部商品（filter_all）',
								'go_orders'  => '我的订单（go_orders）',
								'go_fav'     => '我的收藏（go_fav）',
								'link'       => '自定义链接（link）',
							),
							'sanitize' => 'sanitize_key'),
						array('id' => 'url', 'type' => 'text', 'title' => '自定义链接', 'desc' => '动作选「自定义链接」时生效；「我的订单」填写后优先跳该地址', 'default' => '', 'sanitize' => 'esc_url_raw'),
						array('id' => 'sort', 'type' => 'number', 'title' => '排序', 'default' => 1, 'min' => 1, 'max' => 99, 'sanitize' => 'absint'),
					),
					/* 与 mcp_defaults() 的 shop_nav 默认值保持一致：首次保存 / 恢复默认时写入内置五项 */
					'default' => array(
						array('icon' => 'fire',  'name' => '热卖榜',   'action' => 'filter_hot', 'url' => '', 'sort' => 1),
						array('icon' => 'star',  'name' => '新品',     'action' => 'filter_new', 'url' => '', 'sort' => 2),
						array('icon' => 'shop',  'name' => '全部商品', 'action' => 'filter_all', 'url' => '', 'sort' => 3),
						array('icon' => 'inbox', 'name' => '我的订单', 'action' => 'go_orders',  'url' => '', 'sort' => 4),
						array('icon' => 'heart', 'name' => '我的收藏', 'action' => 'go_fav',     'url' => '', 'sort' => 5),
					),
					'sanitize' => function ($v) {
						/* 动作白名单必须与 shop_nav_payload() / 前端点击处理判断的键一致 */
						$allowAction = array('filter_hot', 'filter_new', 'filter_all', 'go_orders', 'go_fav', 'link');
						$out = array();
						foreach ((array)$v as $row) {
							if (!is_array($row)) continue;
							$name = sanitize_text_field($row['name'] ?? '');
							/* 名称为空的行直接丢弃，避免保存出看不见的占位入口 */
							if ($name === '') continue;
							$action = isset($row['action']) && in_array($row['action'], $allowAction, true) ? $row['action'] : 'filter_all';
							$out[] = array(
								'icon'   => sanitize_key($row['icon'] ?? 'grid'),
								'name'   => $name,
								'action' => $action,
								'url'    => esc_url_raw($row['url'] ?? ''),
								'sort'   => absint($row['sort'] ?? 0),
							);
						}
						return $out;
					},
				),
			),
		));

		/* 公告 */
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_home',
			'title'  => '公告条',
			'fields' => array(
				array('id' => 'notice_on', 'type' => 'switcher', 'title' => '显示公告横幅', 'desc' => '显示在圈子页顶部', 'default' => 0, 'sanitize' => 'absint'),
				array('id' => 'notice_content', 'type' => 'text', 'title' => '公告文字', 'default' => '', 'dependency' => array('notice_on', '==', '1'), 'sanitize' => 'sanitize_text_field'),
				array('id' => 'notice_url', 'type' => 'text', 'title' => '公告跳转链接', 'desc' => '可留空', 'default' => '', 'dependency' => array('notice_on', '==', '1'), 'sanitize' => 'esc_url_raw'),
			),
		));

	}

	/* ---------------------------------------------------------- 在线更新（并入 CSF，无独立页面） */
	private static function section_update() {
		/* 保存时绝不能跑网络探测：CSF 的 ajax_save 会重建 section，
		   如果这里同步请求 9 个镜像，保存按钮会「卡住」几十秒。 */
		$ajax = self::is_ajax_save();
		$panel = $ajax ? '<p>保存中…</p>' : (class_exists('MCP_Update') ? MCP_Update::render_panel() : '<p>更新模块未加载</p>');
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_system',
			'title'  => '在线更新',
			'fields' => array(
				array('type' => 'content', 'content' => $panel),
			),
		));
	}

	/** 迁移：把旧散装 option 归入 mcp_options（升级后自动执行一次） */
	public static function migrate() {
		$done = get_option('mcp_migrated_v3');
		if ($done) return;
		$o = get_option(self::KEY, array());
		$o = is_array($o) ? $o : array();
		$legacy = array(
		);
		foreach ($legacy as $old => $new) {
			if (!isset($o[$new])) {
				$v = get_option($old);
				if ($v !== false && $v !== '') $o[$new] = $v;
			}
		}
		update_option(self::KEY, $o);
		update_option('mcp_migrated_v3', 1);
	}
}
