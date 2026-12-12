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
	 * 底栏实时预览：把当前保存的频道按真实布局画出来
	 * （左组 / 中间发布按钮 / 右组），让用户一眼看出「排序几」对应底栏哪个位置。
	 */
	public static function tabbar_preview() {
		$o = mcp_get_opt();
		$rows = isset($o['channels']) && is_array($o['channels']) ? $o['channels'] : array();
		$list = array();
		foreach ($rows as $r) {
			if (empty($r['on'])) continue;
			$name = isset($r['name']) ? trim((string)$r['name']) : '';
			if ($name === '' || $name === '新频道' || $name === '频道') continue;
			$list[] = array('name' => $name, 'icon' => $r['icon'] ?? 'grid', 'type' => $r['type'] ?? 'feed', 'sort' => intval($r['sort'] ?? 0));
		}
		usort($list, function ($a, $b) { return $a['sort'] - $b['sort']; });
		if (count($list) < 2) {
			$list = array(
				array('name' => '首页', 'icon' => 'home', 'type' => 'feed', 'sort' => 1),
				array('name' => '论坛', 'icon' => 'chat', 'type' => 'forum', 'sort' => 2),
				array('name' => '商城', 'icon' => 'shop', 'type' => 'shop', 'sort' => 3),
				array('name' => '我的', 'icon' => 'user', 'type' => 'me', 'sort' => 4),
			);
		}
		$half  = (int)floor(count($list) / 2);
		$left  = array_slice($list, 0, $half);
		$right = array_slice($list, $half);
		$odd   = (count($list) % 2) !== 0;

		$emap = array('home'=>'🏠','chat'=>'💬','grid'=>'▦','shop'=>'🛍','bell'=>'🔔','user'=>'👤','star'=>'⭐','heart'=>'❤','eye'=>'👁','compass'=>'🧭','fire'=>'🔥','book'=>'📖');
		$tmap = array('feed'=>'内容流','forum'=>'论坛','shop'=>'商品','cat'=>'分类','msg'=>'消息','me'=>'我的');

		$cell = function ($c, $pos) use ($emap, $tmap) {
			$ico = isset($emap[$c['icon']]) ? $emap[$c['icon']] : '▦';
			return '<div class="mcm-pv-cell">'
				. '<div class="mcm-pv-ico">' . $ico . '</div>'
				. '<div class="mcm-pv-name">' . esc_html($c['name']) . '</div>'
				. '<div class="mcm-pv-pos">' . $pos . '</div>'
				. '<div class="mcm-pv-type">' . esc_html(isset($tmap[$c['type']]) ? $tmap[$c['type']] : $c['type']) . '</div>'
				. '</div>';
		};

		$h  = '<div class="mcm-pv-wrap">';
		$h .= '<div class="mcm-pv-title">底栏当前效果（按「排序」从小到大，从左到右）</div>';
		$h .= '<div class="mcm-pv-bar"><div class="mcm-pv-side">';
		foreach ($left as $i => $c) $h .= $cell($c, '第 ' . ($i + 1) . ' 位');
		$h .= '</div><div class="mcm-pv-plus">＋<span>发布</span></div><div class="mcm-pv-side">';
		foreach ($right as $i => $c) $h .= $cell($c, '第 ' . ($half + $i + 1) . ' 位');
		$h .= '</div></div>';
		$h .= '<div class="mcm-pv-hint">上方就是 App 底栏的真实排布：<b>左边 ' . count($left) . ' 个</b> · 中间发布按钮 · <b>右边 ' . count($right) . ' 个</b>。';
		$h .= $odd
			? '当前 <b style="color:#b32d2e">奇数（' . count($list) . ' 个）</b>，右侧会多一个，建议改成 2/4/6 个。'
			: '当前 <b style="color:#007017">偶数（' . count($list) . ' 个）</b>，左右完全对称。';
		$h .= '</div>';
		$h .= '<div class="mcm-pv-hint"><a class="button" href="' . esc_url(home_url('/?mcp_app=1')) . '" target="_blank" rel="noopener">在新窗口预览 App</a> &nbsp;保存后才会同步到这里和 App。</div>';
		$h .= '<style>
		.mcm-pv-wrap{margin:6px 0 16px;padding:14px 16px;background:#fff;border:1px solid #e3e5e8;border-radius:8px;max-width:900px}
		.mcm-pv-title{font-size:13px;font-weight:600;color:#50575e;margin-bottom:12px}
		.mcm-pv-bar{display:flex;align-items:flex-end;gap:6px;background:#f7f8fa;border-radius:10px;padding:12px 10px 8px}
		.mcm-pv-side{flex:1;display:flex;gap:4px;min-width:0}
		.mcm-pv-side:first-child{justify-content:flex-end}
		.mcm-pv-side:last-child{justify-content:flex-start}
		.mcm-pv-cell{flex:1;min-width:0;text-align:center;padding:4px 2px}
		.mcm-pv-ico{font-size:19px;line-height:1.1}
		.mcm-pv-name{font-size:11px;color:#1d2327;font-weight:600;margin-top:3px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
		.mcm-pv-pos{font-size:10px;color:#8c8f94;margin-top:1px}
		.mcm-pv-type{font-size:10px;color:#2271b1;margin-top:1px}
		.mcm-pv-plus{flex:none;width:44px;height:44px;border-radius:50%;background:#1d2327;color:#fff;display:flex;flex-direction:column;align-items:center;justify-content:center;font-size:17px;line-height:1;margin-bottom:6px}
		.mcm-pv-plus span{font-size:9px;margin-top:1px;opacity:.85}
		.mcm-pv-hint{font-size:12px;color:#646970;margin-top:10px;line-height:1.7}
		</style></div>';
		return $h;
	}

	/**
	 * 旧/已删菜单 slug 自动跳到当前真实页面。
	 * 覆盖：mcp-panel（旧设置页）、mcp-update（已并入 CSF 的更新页）。
	 * 这样即使旧版本代码里还有指向它们的 wp_safe_redirect、旧书签、
	 * 或第三方插件残留链接，也不会出现「抱歉，您无权访问此页面」。
	 */
	public static function legacy_redirect() {
		if (empty($_GET['page'])) return;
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
			'menu_title'         => '移动端社区',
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

		// 父级 tab 必须先建（只放 id/title/icon，不能放 fields，否则子 section 会覆盖它）
		CSF::createSection(self::KEY, array('id' => 'mcp_basic',    'title' => '基础',   'icon' => 'fas fa-fw fa-sliders-h'));
		CSF::createSection(self::KEY, array('id' => 'mcp_front',    'title' => '前端',   'icon' => 'fas fa-fw fa-mobile-alt'));
		CSF::createSection(self::KEY, array('id' => 'mcp_publish',  'title' => '发布',   'icon' => 'fas fa-fw fa-pen-nib'));
		CSF::createSection(self::KEY, array('id' => 'mcp_control',  'title' => '控制',   'icon' => 'fas fa-fw fa-shield-alt'));
		CSF::createSection(self::KEY, array('id' => 'mcp_tools',    'title' => '维护',   'icon' => 'fas fa-fw fa-tools'));

		if (!self::need_fields()) return;

		self::section_basic();
		self::section_front();
		self::section_publish();
		self::section_control();
		self::section_tools();
		self::section_update();
	}

	/* ---------------------------------------------------------- 基础 */
	private static function section_basic() {
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_basic',
			'title'  => '开关',
			'fields' => array(
				array(
					'id' => 'enabled', 'type' => 'switcher', 'title' => '启用移动端面板',
					'desc' => '关闭后 ?mcp_app=1 入口停用（App 内 H5 打不开）', 'default' => 1,
					'sanitize' => 'absint',
				),
				array(
					'id' => 'maintain_on', 'type' => 'switcher', 'title' => '维护模式',
					'desc' => '开启后 App 内所有页面显示维护提示（后台与网站不受影响）', 'default' => 0,
					'sanitize' => 'absint',
				),
				array(
					'id' => 'maintain_text', 'type' => 'textarea', 'title' => '维护提示文案',
					'default' => '系统维护中，请稍后再来', 'dependency' => array('maintain_on', '==', '1'),
					'sanitize' => 'sanitize_textarea_field',
				),
			),
		));
	}

	/* ---------------------------------------------------------- 前端 */
	private static function section_front() {
		/* DIY 频道 */
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_front',
			'title'  => '频道（DIY）',
			'fields' => array(
				array(
					'type'    => 'subheading',
					'content' => '<b>建议配置偶数个频道（2 / 4 / 6 个）</b>：中间发布按钮绝对居中，偶数时左右完全等分对称。'
						. '<br>改名、换图标、调顺序、增删频道都不用改代码。<br>'
						. '<b>类型</b>：<code>feed</code>=内容流(瀑布流) · <code>forum</code>=论坛栏目 · <code>shop</code>=商品网格 · <code>cat</code>=指定分类 · <code>msg</code>=消息 · <code>me</code>=我的',
				),
				array(
					'type'    => 'content',
					'content' => self::tabbar_preview(),
				),
				array(
					'id'     => 'channels',
					'type'   => 'repeater',
					'title'  => '频道列表',
					'button_title' => '添加频道',
					'max'    => 6,
					'fields' => array(
						array('id' => 'on',   'type' => 'switcher', 'title' => '显示', 'default' => 1, 'sanitize' => 'absint'),
						array('id' => 'name', 'type' => 'text',     'title' => '名称', 'default' => '新频道', 'sanitize' => 'sanitize_text_field'),
						array('id' => 'icon', 'type' => 'select',   'title' => '图标', 'default' => 'grid',
							'options' => array(
								'home' => '首页', 'chat' => '对话', 'grid' => '网格', 'shop' => '购物袋',
								'bell' => '铃铛', 'user' => '用户', 'star' => '星标', 'heart' => '爱心',
								'eye' => '眼睛', 'compass' => '罗盘', 'fire' => '火焰', 'book' => '书本',
							),
							'sanitize' => 'sanitize_key'),
						array('id' => 'type', 'type' => 'select', 'title' => '类型', 'default' => 'feed',
							'options' => array(
								'feed'  => '内容流（瀑布流）',
								'forum' => '论坛栏目（读子比论坛设置）',
								'shop'  => '商品网格',
								'cat'   => '指定分类内容流',
								'msg'   => '消息（系统）',
								'me'    => '我的（系统）',
							),
							'sanitize' => 'sanitize_key'),
						array('id' => 'tax', 'type' => 'text', 'title' => '分类ID', 'desc' => '仅「指定分类内容流」需要', 'default' => '', 'sanitize' => 'absint'),
						array('id' => 'sort', 'type' => 'number', 'title' => '排序', 'default' => 1, 'min' => 1, 'max' => 99, 'sanitize' => 'absint'),
					),
					'sanitize' => function ($v) {
						$allowType = array('feed', 'forum', 'shop', 'cat', 'msg', 'me');
						$out = array();
						foreach ((array)$v as $row) {
							if (!is_array($row)) continue;
							$type = isset($row['type']) && in_array($row['type'], $allowType, true) ? $row['type'] : 'feed';
							$out[] = array(
								'on'   => empty($row['on']) ? 0 : 1,
								'name' => sanitize_text_field($row['name'] ?? ''),
								'icon' => sanitize_key($row['icon'] ?? 'grid'),
								'type' => $type,
								'tax'  => absint($row['tax'] ?? 0),
								'sort' => absint($row['sort'] ?? 0),
							);
						}
						return $out;
					},
				),
			),
		));

		/* 列表体验（这几项前端确实读取） */
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_front',
			'title'  => '列表体验',
			'fields' => array(
				array('id' => 'per_page', 'type' => 'number', 'title' => '每页条数', 'default' => 10, 'min' => 5, 'max' => 30, 'sanitize' => 'absint'),
				array('id' => 'lazy', 'type' => 'switcher', 'title' => '图片懒加载', 'default' => 1, 'sanitize' => 'absint'),
				array('id' => 'pull_refresh', 'type' => 'switcher', 'title' => '下拉刷新', 'default' => 1, 'sanitize' => 'absint'),
				array('id' => 'home_tabs', 'type' => 'switcher', 'title' => '首页显示分类 Tab', 'desc' => '关闭后首页只显示「推荐」', 'default' => 1, 'sanitize' => 'absint'),
				array('id' => 'gap', 'type' => 'number', 'title' => '卡片间距(px)', 'default' => 10, 'min' => 4, 'max' => 30, 'sanitize' => 'absint'),
			),
		));

		/* 商城金刚区（快捷入口） */
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_front',
			'title'  => '商城金刚区',
			'fields' => array(
				array(
					'type'    => 'subheading',
					'content' => '商城页轮播下方的快捷入口。每个入口可选<b>筛选商品</b>（按销量/最新/分类）或<b>跳转链接</b>。'
						. '留空则使用默认五项（热卖榜/新品/全部商品/我的订单/我的收藏）。',
				),
				array(
					'id'     => 'shop_nav',
					'type'   => 'repeater',
					'title'  => '快捷入口',
					'button_title' => '添加入口',
					'max'    => 10,
					'fields' => array(
						array('id' => 'icon', 'type' => 'select', 'title' => '图标', 'default' => 'grid',
							'options' => array(
								'fire' => '火焰(热卖)', 'star' => '星标(新品)', 'shop' => '购物袋(全部)',
								'inbox' => '收件箱(订单)', 'heart' => '爱心(收藏)', 'grid' => '网格',
								'eye' => '眼睛', 'compass' => '罗盘', 'book' => '书本', 'bell' => '铃铛',
							),
							'sanitize' => 'sanitize_key'),
						array('id' => 'name', 'type' => 'text', 'title' => '名称', 'default' => '新入口', 'sanitize' => 'sanitize_text_field'),
						array('id' => 'action', 'type' => 'select', 'title' => '动作', 'default' => 'filter',
							'options' => array(
								'filter_hot'  => '筛选：热卖（按销量）',
								'filter_new'  => '筛选：新品（按最新）',
								'filter_all'  => '筛选：全部商品',
								'go_orders'   => '跳转：我的订单',
								'go_fav'      => '跳转：我的收藏',
								'link'        => '跳转：自定义链接',
							),
							'sanitize' => 'sanitize_key'),
						array('id' => 'url', 'type' => 'text', 'title' => '自定义链接', 'desc' => '仅「跳转：自定义链接」需要', 'default' => '', 'sanitize' => 'esc_url_raw'),
						array('id' => 'sort', 'type' => 'number', 'title' => '排序', 'default' => 1, 'min' => 1, 'max' => 99, 'sanitize' => 'absint'),
					),
					'sanitize' => function ($v) {
						$acts = array('filter_hot', 'filter_new', 'filter_all', 'go_orders', 'go_fav', 'link');
						$out = array();
						foreach ((array)$v as $r) {
							if (!is_array($r)) continue;
							$name = sanitize_text_field($r['name'] ?? '');
							if ($name === '' || $name === '新入口') continue;
							$act = isset($r['action']) && in_array($r['action'], $acts, true) ? $r['action'] : 'filter_all';
							$out[] = array(
								'icon'   => sanitize_key($r['icon'] ?? 'grid'),
								'name'   => $name,
								'action' => $act,
								'url'    => esc_url_raw($r['url'] ?? ''),
								'sort'   => absint($r['sort'] ?? 0),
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
			'parent' => 'mcp_front',
			'title'  => '商城轮播',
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

		/* 公告 */
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_front',
			'title'  => '公告',
			'fields' => array(
				array('id' => 'notice_on', 'type' => 'switcher', 'title' => '显示公告横幅', 'desc' => '显示在圈子页顶部', 'default' => 0, 'sanitize' => 'absint'),
				array('id' => 'notice_content', 'type' => 'text', 'title' => '公告文字', 'default' => '', 'dependency' => array('notice_on', '==', '1'), 'sanitize' => 'sanitize_text_field'),
				array('id' => 'notice_url', 'type' => 'text', 'title' => '公告跳转链接', 'desc' => '可留空', 'default' => '', 'dependency' => array('notice_on', '==', '1'), 'sanitize' => 'esc_url_raw'),
			),
		));

		/* 接口地址 */
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_front',
			'title'  => '接口地址',
			'fields' => array(
				array('id' => 'api_mode', 'type' => 'select', 'title' => '地址模式', 'default' => 'local',
					'options' => array('local' => '本站 admin-ajax（推荐）', 'proxy' => 'Nginx 代理路径', 'custom' => '自定义完整地址'),
					'sanitize' => function ($v) { return in_array($v, array('local', 'proxy', 'custom'), true) ? $v : 'local'; }),
				array('id' => 'api_base', 'type' => 'text', 'title' => '自定义接口地址', 'default' => '',
					'dependency' => array('api_mode', '==', 'custom'), 'sanitize' => 'esc_url_raw'),
			),
		));
	}

	/* ---------------------------------------------------------- 发布 */
	private static function section_publish() {
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_publish',
			'title'  => '发布权限与类型',
			'fields' => array(
				array('id' => 'feat_publish', 'type' => 'switcher', 'title' => '允许 App 内发布', 'desc' => '关闭后发布按钮隐藏且接口拒绝', 'default' => 1, 'sanitize' => 'absint'),
				/* 用三个独立开关代替 checkbox：switcher 存 0/1，不存在数组格式兼容问题
				   （checkbox 曾出现「勾上保存后刷新又变回未勾选」） */
				array('id' => 'pub_post',  'type' => 'switcher', 'title' => '开放「文章」',   'default' => 1, 'sanitize' => 'absint'),
				array('id' => 'pub_forum', 'type' => 'switcher', 'title' => '开放「论坛帖」', 'desc' => '站点需启用子比论坛模块', 'default' => 0, 'sanitize' => 'absint'),
				array('id' => 'pub_shop',  'type' => 'switcher', 'title' => '开放「商品」',   'desc' => '站点需启用子比商城模块', 'default' => 0, 'sanitize' => 'absint'),
			),
		));
	}

	/* ---------------------------------------------------------- 控制 */
	private static function section_control() {
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_control',
			'title'  => '功能开关',
			'fields' => array(
				array(
					'type'    => 'subheading',
					'content' => '关闭后：前端隐藏入口 <b>且</b> 对应接口直接拒绝，不是只藏起来。'
						. '<br>审核 / 等级 / 敏感词等规则请用子比主题自带的用户权限设置，这里不重复。',
				),
				array('id' => 'feat_comment', 'type' => 'switcher', 'title' => '允许评论', 'default' => 1, 'sanitize' => 'absint'),
				array('id' => 'feat_like',    'type' => 'switcher', 'title' => '允许点赞', 'default' => 1, 'sanitize' => 'absint'),
				array('id' => 'feat_fav',     'type' => 'switcher', 'title' => '允许收藏', 'default' => 1, 'sanitize' => 'absint'),
				array('id' => 'feat_follow',  'type' => 'switcher', 'title' => '允许关注', 'default' => 1, 'sanitize' => 'absint'),
				array('id' => 'feat_dm',      'type' => 'switcher', 'title' => '允许私信', 'default' => 1, 'sanitize' => 'absint'),
				array('id' => 'feat_search',  'type' => 'switcher', 'title' => '允许搜索', 'default' => 1, 'sanitize' => 'absint'),
			),
		));
	}

	/* ---------------------------------------------------------- 维护 */
	private static function section_tools() {
		$cacheSize = '—';
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_tools',
			'title'  => '缓存与诊断',
			'fields' => array(
				array(
					'type' => 'content',
					'content' => '<div class="mcp-tools-box">'
						. '<p><b>当前版本</b>：v' . esc_html(MCP_VER) . '</p>'
						. '<p><b>接口均值</b>：见下方诊断</p>'
						. '<p><button type="button" class="button" id="mcp-clear-cache">清空列表缓存</button>'
						. '</p>'
						. '</div>',
				),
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
			'parent' => 'mcp_tools',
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
