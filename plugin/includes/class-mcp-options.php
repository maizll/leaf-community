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

	/** 一键把默认四频道写入配置（解决「列表里只有新频道，改不了当前布局」） */
	public static function restore_channels() {
		if (!current_user_can('manage_options')) wp_die('无权限');
		check_admin_referer('mcp_restore_channels');

		$o = mcp_get_opt();
		$o['channels'] = array(
			array('on' => 1, 'name' => '首页', 'icon' => 'home', 'type' => 'feed',  'tax' => 0, 'sort' => 1),
			array('on' => 1, 'name' => '论坛', 'icon' => 'chat', 'type' => 'forum', 'tax' => 0, 'sort' => 2),
			array('on' => 1, 'name' => '商城', 'icon' => 'shop', 'type' => 'shop',  'tax' => 0, 'sort' => 3),
			array('on' => 1, 'name' => '我的', 'icon' => 'user', 'type' => 'me',    'tax' => 0, 'sort' => 4),
		);
		update_option(self::KEY, $o);
		if (class_exists('MCP_Ajax')) MCP_Ajax::flush_circles_cache();

		wp_safe_redirect(admin_url('admin.php?page=mcp_options&tab=mcp_home&mcp_restored=1'));
		exit;
	}

	/**
	 * 底栏实时预览：把当前保存的频道按真实布局画出来
	 * （左组 / 中间发布按钮 / 右组），让用户一眼看出「排序几」对应底栏哪个位置。
	 */
	public static function tabbar_preview() {
		$o = mcp_get_opt();
		$rows = isset($o['channels']) && is_array($o['channels']) ? $o['channels'] : array();
		$list = array();
		$ignored = array();   /* 被忽略的行：明确告诉管理员，而不是静默丢弃 */
		foreach ($rows as $idx => $r) {
			if (empty($r['on'])) { $ignored[] = '第 ' . ($idx + 1) . ' 条：已关闭显示'; continue; }
			$name = isset($r['name']) ? trim((string)$r['name']) : '';
			if ($name === '' || $name === '新频道' || $name === '频道') {
				$ignored[] = '第 ' . ($idx + 1) . ' 条：名称还是「新频道」/为空，App 里不会显示';
				continue;
			}
			$list[] = array('name' => $name, 'icon' => $r['icon'] ?? 'grid', 'type' => $r['type'] ?? 'feed', 'sort' => intval($r['sort'] ?? 0));
		}
		$ignoredCount = count($ignored);
		usort($list, function ($a, $b) { return $a['sort'] - $b['sort']; });
		/* 只在「一个有效频道都没有」时才画默认四频道。
		   旧实现是 count($list) < 2 —— 只剩 1 个频道时预览画 4 个，
		   而 App 实际显示 1 个，管理员会以为「还是删不掉」。 */
		if (count($list) === 0) {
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
		/* 被忽略的行必须明说 —— 否则管理员看到「列表 2 条、预览 4 个」会一头雾水 */
		if ($ignoredCount > 0) {
			$h .= '<div class="mcm-pv-warn"><b>有 ' . $ignoredCount . ' 条频道没有生效：</b><br>';
			foreach (array_slice($ignored, 0, 6) as $ig) {
				$h .= '· ' . esc_html($ig) . '<br>';
			}
			$h .= '<span style="color:#646970">把名称改成实际名字（如「首页」「论坛」）即可生效。</span></div>';
		}
		/* 一键恢复：把默认四频道真正写进列表，之后就能在下方直接改名/换图标/排序 */
		$restoreUrl = wp_nonce_url(admin_url('admin-post.php?action=mcp_restore_channels'), 'mcp_restore_channels');
		$h .= '<div class="mcm-pv-hint">'
			. '<a class="button" href="' . esc_url(home_url('/?mcp_app=1')) . '" target="_blank" rel="noopener">在新窗口预览 App</a> &nbsp;'
			/* 打包入口在子菜单里不好找，这里再给一个直达按钮 */
			. '<a class="button button-primary" href="' . esc_url(admin_url('admin.php?page=mcp-build-app')) . '">生成 APP</a> &nbsp;'
			. '<a class="button" href="' . esc_url($restoreUrl) . '" onclick="return confirm(\'会把底栏重置为「首页/论坛/商城/我的」四个频道，你现有的频道配置会被覆盖。确定吗？\')">重置为默认四频道</a>'
			. '<br><span style="color:#646970">保存后才会同步到这里和 App。「重置为默认四频道」会把四个频道真正写进下方列表，之后就能直接改名、换图标、调顺序。</span>'
			. '</div>';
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
		.mcm-pv-warn{margin-top:10px;padding:10px 12px;background:#fff8e5;border-left:3px solid #dba617;font-size:12px;line-height:1.8;color:#50575e}
		.mcm-pv-warn b{color:#b32d2e}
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

		/* 旧 tab id → 新 tab id 的映射。
		   v3.26.0 把后台按 App 页面重组成 7 个 tab，
		   旧的 mcp_front / mcp_publish / mcp_control / mcp_tools 已删除。
		   这里做一次跳转，让旧书签/文档链接仍然落到正确的位置，而不是空页。 */
		$tabMap = array(
			'mcp_front'   => 'mcp_home',     // 前端 → 首页（当年大部分字段都在这）
			'mcp_publish' => 'mcp_app',      // 发布 → App
			'mcp_control' => 'mcp_system',   // 控制 → 系统
			'mcp_tools'   => 'mcp_system',   // 维护 → 系统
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
		CSF::createSection(self::KEY, array('id' => 'mcp_basic',   'title' => '基础',   'icon' => 'fas fa-fw fa-sliders-h'));
		CSF::createSection(self::KEY, array('id' => 'mcp_home',    'title' => '首页',   'icon' => 'fas fa-fw fa-home'));
		CSF::createSection(self::KEY, array('id' => 'mcp_forum',   'title' => '论坛',   'icon' => 'fas fa-fw fa-comments'));
		CSF::createSection(self::KEY, array('id' => 'mcp_shop',    'title' => '商城',   'icon' => 'fas fa-fw fa-shopping-bag'));
		CSF::createSection(self::KEY, array('id' => 'mcp_mine',    'title' => '我的',   'icon' => 'fas fa-fw fa-user-circle'));
		CSF::createSection(self::KEY, array('id' => 'mcp_app',     'title' => 'App',    'icon' => 'fas fa-fw fa-mobile-alt'));
		CSF::createSection(self::KEY, array('id' => 'mcp_theme',   'title' => '外观',   'icon' => 'fas fa-fw fa-palette'));
		CSF::createSection(self::KEY, array('id' => 'mcp_system',  'title' => '系统',   'icon' => 'fas fa-fw fa-cog'));
		/* 旧的 mcp_front / mcp_publish / mcp_control / mcp_tools 已全部并入上面的页面 tab。
		   不再建空父级 —— 空的「前端(旧)」这类 tab 只会让后台显得乱。
		   旧书签跳到不存在的 tab 时 CSF 会自动落到第一个 tab。 */

		if (!self::need_fields()) return;

		self::section_basic();
		self::section_theme();
		self::section_forum();
		self::section_mine();
		self::section_front();
		self::section_publish();
		self::section_control();
		self::section_tools();
		self::section_update();
	}

	/**
	 * 外观 / DIY。
	 * 配色、圆角、明暗一律从子比主题读取（theme_skin_custom / theme_main_radius），
	 * 插件不再重复造一套 —— 同一个站点的网站和 App 必须同一套视觉。
	 * 这里只放子比没有的：品牌名、信息密度、模块开关。
	 */
	private static function section_theme() {
		/* 授权状态实时显示在页头，站长一眼能看到是否已激活、还剩多久 */
		/* 注意：插件端只有 info()（格式检查），没有 verify()（验签）。
		   验签需要密钥，只能在打包服务端做 —— 这里调 verify 会直接致命错误。 */
		$lic = class_exists('MCP_License') ? MCP_License::info() : null;
		$licText = '';
		if ($lic) {
			if ($lic['valid']) {
				$exp = $lic['expire'] === 'lifetime' ? '永久' : $lic['expire'];
				$licText = '<span style="color:#0a7a3f;font-weight:600">● 已授权（到期：' . esc_html($exp)
					. '）</span>　<span style="color:#6e747c">可自助打包 APP</span>';
			} else {
				$licText = '<span style="color:#d01b42;font-weight:600">● 未授权</span>　'
					. '<span style="color:#6e747c">' . esc_html($lic['reason'])
					. '　（只影响「生成 APP」，App 功能不受影响）</span>';
			}
		}
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_theme',
			'title'  => '品牌与配色',
			'fields' => array(
				array(
					'type'    => 'submessage',
					'style'   => $lic && $lic['valid'] ? 'success' : 'warning',
					'content' => $licText,
				),
			),
		));
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_theme',
			'title'  => '品牌设置',
			'fields' => array(
				array(
					'id' => 'brand_name', 'type' => 'text', 'title' => 'App 品牌名',
					'desc' => '留空则使用 WordPress 站点名（登录页、分享文案等处使用）',
					'default' => '', 'sanitize' => 'sanitize_text_field',
				),
				array(
					'id' => 'list_layout', 'type' => 'select', 'title' => '列表布局',
					'desc' => '瀑布流适合图片内容，列表式适合文字多的站，网格适合纯图浏览',
					'default' => 'waterfall',
					'options' => array(
						'waterfall' => '双列瀑布流（默认）',
						'list'      => '单列列表式（图左文右）',
						'grid'      => '三列网格（纯图）',
					),
				),
				array(
					'id' => 'cover_ratio', 'type' => 'select', 'title' => '封面比例',
					'desc' => '瀑布流下控制封面高宽比',
					'default' => 'auto',
					'options' => array(
						'auto'  => '自适应（按原图）',
						'1x1'   => '正方形 1:1',
						'4x3'   => '横版 4:3',
						'16x9'  => '宽屏 16:9',
					),
				),
				array(
					'id' => 'density', 'type' => 'select', 'title' => '信息密度',
					'desc' => '紧凑适合内容多的站，宽松适合图多的站',
					'default' => 'normal',
					'options' => array(
						'compact' => '紧凑（边距小）',
						'normal'  => '标准',
						'loose'   => '宽松（边距大）',
					),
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
					'id' => 'org_slogan', 'type' => 'text', 'title' => '启动标语',
					'desc' => '启动页名称下面那行小字，如「汇聚好资源」',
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
			'title'  => '授权',
			'fields' => array(
				array(
					'type'    => 'submessage',
					'style'   => 'info',
					'content' => '授权码只用于「生成 APP」（自助打包）功能，<b>不影响 App 内任何现有功能</b>。<br>'
						. '如果你用子比的卡密商品售卖：<b>把客户买到的卡密直接填在这里</b>即可，'
						. '首次使用会自动绑定当前域名，之后只能在这个站使用。',
				),
				array(
					'id' => 'packer_url', 'type' => 'text', 'title' => '自助打包服务地址',
					'desc' => '留空则关闭「自助打包」。填写你的打包服务根地址，例如 https://pack.yoursite.com（需已授权）',
					'default' => '', 'sanitize' => 'esc_url_raw',
				),
				array(
					'id' => 'license_code', 'type' => 'text', 'title' => '授权码 / 卡密',
					'desc' => '购买后收到的卡密，或商家发放的授权码（一长串字母数字）',
					'default' => '', 'sanitize' => 'sanitize_text_field',
				),
			),
		));
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_theme',
			'title'  => '功能模块开关',
			'fields' => array(
				array(
					'id' => 'mod_attachment', 'type' => 'switcher', 'title' => '文章附件下载',
					'default' => 1, 'sanitize' => 'absint',
				),
				array(
					'id' => 'mod_score', 'type' => 'switcher', 'title' => '内容评分（顶/踩）',
					'default' => 1, 'sanitize' => 'absint',
				),
				array(
					'id' => 'mod_report', 'type' => 'switcher', 'title' => '举报',
					'default' => 1, 'sanitize' => 'absint',
				),
				array(
					'id' => 'mod_poster', 'type' => 'switcher', 'title' => '分享长图',
					'default' => 1, 'sanitize' => 'absint',
				),
				array(
					'id' => 'mod_toc', 'type' => 'switcher', 'title' => '长文目录',
					'default' => 1, 'sanitize' => 'absint',
				),
				array(
					'id' => 'mod_drafts', 'type' => 'switcher', 'title' => '云端草稿箱',
					'default' => 1, 'sanitize' => 'absint',
				),
				array(
					'id' => 'mod_blacklist', 'type' => 'switcher', 'title' => '黑名单',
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

	/* ---------------------------------------------------------- 我的 */
	private static function section_mine() {
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_mine',
			'title'  => '页面布局',
			'fields' => array(
				array('id' => 'profile_tpl', 'type' => 'select', 'title' => '「我的」页默认布局',
					'desc' => '用户在 App 内「我的 → 布局」里也能自行切换，这里只是首次的默认值。',
					'default' => 'immersive',
					'options' => array(
						'immersive' => '沉浸式（背景图 + 浮层卡片）',
						'centered'  => '居中式（头像居中 + 数据三栏）',
						'compact'   => '极简式（紧凑列表，一屏看更多）',
					),
					'sanitize' => 'sanitize_text_field'),
			),
		));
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
			'parent' => 'mcp_home',
			'title'  => '底部频道与导航',
			'fields' => array(
				array(
					'type'    => 'subheading',
					'content' => '<b>建议配置偶数个频道（2 / 4 / 6 个）</b>：中间发布按钮绝对居中，偶数时左右完全等分对称。'
						. '<br><span style="color:#b32d2e"><b>注意</b>：新添加的频道如果没改名字，仍叫「新频道」，'
						. '它在 App 里<b>不会显示</b>（防止误保存产生一排占位频道）。添加后请改成实际名称。</span>'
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
					'max'    => 10,   /* 原先 6 个上限，偏紧；放宽到 10 */
					'min'    => 0,    /* 明确允许删到 0（删空会自动回退默认四频道） */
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
			'parent' => 'mcp_home',
			'title'  => '列表与加载',
			'fields' => array(
				array('id' => 'per_page', 'type' => 'number', 'title' => '每页条数', 'default' => 10, 'min' => 5, 'max' => 30, 'sanitize' => 'absint'),
				array('id' => 'lazy', 'type' => 'switcher', 'title' => '图片懒加载', 'default' => 1, 'sanitize' => 'absint'),
				array('id' => 'pull_refresh', 'type' => 'switcher', 'title' => '下拉刷新', 'default' => 1, 'sanitize' => 'absint'),
				array('id' => 'home_tabs', 'type' => 'switcher', 'title' => '首页显示分类 Tab', 'desc' => '关闭后首页只显示「推荐」', 'default' => 1, 'sanitize' => 'absint'),
				array('id' => 'gap', 'type' => 'number', 'title' => '卡片间距(px)', 'default' => 10, 'min' => 4, 'max' => 30, 'sanitize' => 'absint'),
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

		/* App 开屏广告 */
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_app',
			'title'  => '开屏广告',
			'fields' => array(
				array(
					'type'    => 'subheading',
					'content' => 'App 启动页底部的广告位。关闭时启动页只显示图标与名称。',
				),
				array('id' => 'splash_ad_on', 'type' => 'switcher', 'title' => '启用开屏广告', 'default' => 0, 'sanitize' => 'absint'),
				array('id' => 'splash_ad_img', 'type' => 'upload', 'title' => '广告图片', 'library' => 'image', 'sanitize' => 'esc_url_raw'),
				array('id' => 'splash_ad_url', 'type' => 'text', 'title' => '跳转链接', 'desc' => '点击广告后打开的地址，留空则仅展示', 'default' => '', 'sanitize' => 'esc_url_raw'),
				array('id' => 'splash_ad_text', 'type' => 'text', 'title' => '广告文案', 'desc' => '图片加载失败时显示的文字', 'default' => '', 'sanitize' => 'sanitize_text_field'),
				array('id' => 'splash_ad_secs', 'type' => 'number', 'title' => '展示时长（秒）',
					'desc' => '广告展示几秒后自动进入 App，右上角同时显示「跳过」按钮。填 0 表示不自动跳（需手动点跳过）。默认 3 秒。',
					'default' => 3, 'min' => 0, 'max' => 15, 'sanitize' => 'absint'),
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

		/* 接口地址 */
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_system',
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
			'parent' => 'mcp_app',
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
			'parent' => 'mcp_system',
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
			'parent' => 'mcp_system',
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
