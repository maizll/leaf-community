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

		/* 消息页分类从旧 4 类（posts/like/system/private）升级为 8 类后，
		   先迁移 mcp_options 里已保存的旧 key，否则 CSF sortable 渲染旧 key 会报
		   Undefined array key /「未找到字段！」 */
		self::migrate_message_tabs();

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
		CSF::createSection(self::KEY, array('id' => 'mcp_guide',   'title' => '开始',   'icon' => 'fas fa-fw fa-book-open'));
		CSF::createSection(self::KEY, array('id' => 'mcp_home',    'title' => '首页',   'icon' => 'fas fa-fw fa-home'));
		CSF::createSection(self::KEY, array('id' => 'mcp_forum',   'title' => '论坛',   'icon' => 'fas fa-fw fa-comments'));
		CSF::createSection(self::KEY, array('id' => 'mcp_shop',    'title' => '商城',   'icon' => 'fas fa-fw fa-shopping-bag'));
		CSF::createSection(self::KEY, array('id' => 'mcp_user',    'title' => '用户',   'icon' => 'fas fa-fw fa-user'));
		CSF::createSection(self::KEY, array('id' => 'mcp_publish', 'title' => '发布',   'icon' => 'fas fa-fw fa-pen-to-square'));
		CSF::createSection(self::KEY, array('id' => 'mcp_theme',   'title' => '外观',   'icon' => 'fas fa-fw fa-palette'));
		CSF::createSection(self::KEY, array('id' => 'mcp_system',  'title' => '系统',   'icon' => 'fas fa-fw fa-cog'));
		/* 旧的 mcp_front / mcp_publish / mcp_control / mcp_tools 已全部并入上面的页面 tab。
		   不再建空父级 —— 空的「前端(旧)」这类 tab 只会让后台显得乱。
		   旧书签跳到不存在的 tab 时 CSF 会自动落到第一个 tab。 */

		if (!self::need_fields()) return;

		self::section_guide();
		self::section_forum();
		self::section_theme();
		self::section_front();
		self::section_update();
	}

	/**
	 * 开始：给第一次配置的人看的说明与全部样式演示图。
	 * 字段 id 不参与保存，仅用于展示；新增/调整指南不会影响已保存的 mcp_options。
	 */
	private static function section_guide() {
		$tabs = array(
			'外观' => '外观预设、字号/间距/卡片风格、品牌与主体信息、底部导航、笔记卡片字段、文案',
			'首页' => '首页列表样式（瀑布流/动态九宫格，带演示图）、列数、封面比例、频道与模块顺序、轮播图、公告条',
			'论坛' => '论坛列表样式（圈子图文九宫格/动态九宫格/单列图文流，带演示图）、论坛页区块、帖子详情页区块与评论排序',
			'商城' => '商城列表列数与商品卡片字段、商品详情页区块、商城轮播、分类入口、排序栏',
			'用户' => '「我的」页入口与头部、个人主页/作者页区块与作品数据源、消息页、搜索页',
			'发布' => '发布页字段与默认发布类型/分类',
			'系统' => '功能模块开关（隐藏 App 入口）、更新源仓库、在线更新',
		);
		$rows = '';
		foreach ( $tabs as $name => $desc ) {
			$rows .= '<tr><td style="padding:6px 12px 6px 0;vertical-align:top;white-space:nowrap"><b>' . esc_html( $name ) . '</b></td><td style="padding:6px 0">' . esc_html( $desc ) . '</td></tr>';
		}
		$html = '<div style="max-width:860px;font-size:13px;line-height:1.7">'
			. '<h3 style="margin-top:0">后台怎么用（30 秒版）</h3>'
			. '<p>左侧「社区面板」按 App 页面分成 8 个页签，每个页签只放这一页相关的设置；改完记得点页面底部 <b>保存设置</b>。</p>'
			. '<table style="border-collapse:collapse">' . $rows . '</table>'
			. '<h3>先改哪几项？</h3>'
			. '<ol style="padding-left:20px">'
			. '<li><b>只想换样子</b>：去「外观 → 全局设计令牌」，选一个预设即可；论坛列表样式去「论坛」，首页样式去「首页」。</li>'
			. '<li><b>想隐藏某个功能</b>：去「系统 → 功能模块开关」，关闭后 App 对应入口消失，不影响网页端。</li>'
			. '<li><b>不知道某个样式是什么意思</b>：直接看样式选项下的演示图——每张图都是 App 里的真实排版。</li>'
			. '<li><b>颜色和圆角</b>：跟随子比主题（主题设置 → 外观），本插件不重复设置，保证网页和 App 视觉一致。</li>'
			. '</ol>'
			. '<p style="color:#6e747c">提示：后台所有设置保存在同一个选项 <code>mcp_options</code> 中；本页重组了设置项的位置与说明，但<b>没有改名任何字段</b>，升级不会丢失之前的配置。</p>'
			. '</div>';
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_guide',
			'title'  => '先读这里：后台怎么用',
			'fields' => array(
				array('type' => 'content', 'content' => $html),
			),
		));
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
			'title'  => '全局设计令牌 DIY（App 外观）',
			'desc'   => '一键切换外观预设，或单独调整字号缩放、间距密度、卡片风格。圆角自动跟随子比主题「外观 → 圆角」设置。',
			'fields' => array(
				array(
					'id'       => 'app_preset',
					'type'     => 'radio',
					'title'    => 'App 外观预设（一键切换）',
					'desc'     => '选「自定义」时使用下方三项单独设置；选某个预设时整套令牌按预设生效（下方单项设置不生效）',
					'options'  => array(
						'custom'   => '自定义（使用下方各项）',
						'default'  => '默认（小红书）',
						'compact'  => '紧凑高效（小字 + 紧凑间距）',
						'large'    => '大字号舒适（大字 + 宽松间距 + 轻投影）',
						'bordered' => '描边卡片',
					),
					'default'  => 'custom',
					'sanitize' => function ($v) { return in_array($v, array('custom','default','compact','large','bordered'), true) ? $v : 'custom'; },
				),
				array(
					'id'       => 'app_token_json',
					'type'     => 'textarea',
					'title'    => '导入模板 JSON（高级）',
					'desc'     => '粘贴模板 JSON 覆盖以上设置（仅接受 fontScale / density / cardStyle，非法值忽略）；留空则不用。例：{"fontScale":110,"density":"loose","cardStyle":"shadow"}',
					'default'  => '',
					'sanitize' => function ($v) {
						$v = trim((string)$v);
						if ($v === '') return '';
						$json = json_decode($v, true);
						return is_array($json) ? wp_json_encode($json, JSON_UNESCAPED_UNICODE) : '';
					},
				),
				array(
					'type'    => 'content',
					'title'   => '当前生效令牌（复制导出 / 分享模板）',
					'content' => '<pre style="margin:0;user-select:all;white-space:pre-wrap">' . esc_html(wp_json_encode(function_exists('mcp_app_tokens') ? mcp_app_tokens() : array(), JSON_UNESCAPED_UNICODE)) . '</pre>',
				),
				array(
					'id'       => 'app_font_scale',
					'type'     => 'radio',
					'title'    => 'App 字号缩放',
					'desc'     => '全局文字缩放（与系统字体大小叠加）',
					'options'  => array(90 => '小 90%', 100 => '标准 100%', 110 => '大 110%', 120 => '特大 120%'),
					'default'  => 100,
					'sanitize' => function ($v) { $v = (int)$v; return in_array($v, array(90, 100, 110, 120), true) ? $v : 100; },
				),
				array(
					'id'       => 'app_density',
					'type'     => 'radio',
					'title'    => 'App 布局密度',
					'desc'     => '间距整体缩放：紧凑 0.88× / 标准 1× / 宽松 1.12×',
					'options'  => array('compact' => '紧凑', 'normal' => '标准', 'loose' => '宽松'),
					'default'  => 'normal',
					'sanitize' => function ($v) { return in_array($v, array('compact', 'normal', 'loose'), true) ? $v : 'normal'; },
				),
				array(
					'id'       => 'app_card_style',
					'type'     => 'radio',
					'title'    => 'App 卡片风格',
					'desc'     => '细描边（默认）/ 无边框 / 轻投影',
					'options'  => array('flat' => '无边框', 'border' => '细描边（默认）', 'shadow' => '轻投影'),
					'default'  => 'border',
					'sanitize' => function ($v) { return in_array($v, array('flat', 'border', 'shadow'), true) ? $v : 'border'; },
				),
				array(
					'type' => 'content',
					'content' => '<div style="display:flex;gap:14px;flex-wrap:wrap;align-items:flex-start"><figure style="margin:0;flex:1 1 170px;min-width:170px;max-width:230px"><img src="' . esc_url(MCP_URL . 'assets/admin/preview/card-style.png') . '" alt="三种卡片风格" style="display:block;width:100%;border:1px solid #e2e5ea;border-radius:8px" /><figcaption style="margin-top:6px;font-size:12px;line-height:1.55;color:#4a4f58"><b style="color:#16181c">三种卡片风格</b><br>细描边（默认）边界清晰 / 无边框更轻盈 / 轻投影有悬浮感。</figcaption></figure></div><p style="margin:10px 0 0;font-size:12px;line-height:1.6;color:#6e747c">卡片风格全局生效（首页、论坛、商城、作者页的卡片都会跟着变）。</p>',
				)
			),
		));

		
				CSF::createSection(self::KEY, array(
			'parent' => 'mcp_theme',
			'title'  => '品牌与主体信息',
			'desc'   => '显示在 App 登录页、关于页、启动页与版权声明里；留空使用站点默认值。',
			'fields' => array(
				array(
					'type'    => 'submessage', 'style' => 'info',
					'content' => '这些信息会出现在 App 的「关于」页、启动页和版权声明里。留空则用站点默认值。',
				),
				array(
					'id' => 'brand_name', 'type' => 'text', 'title' => 'App 品牌名',
					'desc' => '留空则使用 WordPress 站点名（登录页、分享文案等处使用）',
					'default' => '', 'sanitize' => 'sanitize_text_field',
				),
				array(
					'id'       => 'app_brand_color',
					'type'     => 'text',
					'title'    => 'App 品牌色',
					'desc'     => 'App 内 Tab 短横、选中态、价格、主按钮、角标等强调色（#RRGGBB，默认 #FF2442）。关闭下方「跟随子比主题主色」时使用本颜色；非法值回落 #FF2442',
					'default'  => '#FF2442',
					'sanitize' => function ($v) {
						$v = trim((string)$v);
						if ($v !== '' && $v[0] !== '#') $v = '#' . $v;
						return preg_match('/^#[0-9a-fA-F]{6}$/', $v) ? strtoupper($v) : '#FF2442';
					},
				),
				array(
					'id'       => 'app_follow_theme_brand',
					'type'     => 'switcher',
					'title'    => 'App 品牌色跟随子比主题主色',
					'desc'     => '关闭（默认）用上方「App 品牌色」；开启则取子比主题的「主题主色」（theme_skin_custom），主题色无效时回落 App 品牌色',
					'default'  => 0,
					'text_on'  => '跟随',
					'text_off' => '不跟随',
					'sanitize' => 'absint',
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
					'desc' => '上架应用商店通常要求提供，展示在关于页与登录页「隐私政策」',
					'default' => '', 'sanitize' => 'esc_url_raw',
				),
				array(
					'id' => 'org_agreement_url', 'type' => 'text', 'title' => '用户协议链接',
					'desc' => '登录页「用户协议」点击后打开的地址；建议与隐私政策一起准备',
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
				)
			),
		));

				CSF::createSection(self::KEY, array(
			'parent' => 'mcp_system',
			'title'  => '功能模块开关（隐藏 App 入口）',
			'desc'   => '关闭某一项后，App 里对应入口/功能隐藏；不影响网页端与已发布数据。新手建议全部保持开启。',
			'fields' => array(
				array(
					'id' => 'mod_drafts', 'type' => 'switcher', 'title' => '云端草稿箱',
					'desc' => '关闭后原生 App「我的」页隐藏草稿入口',
					'default' => 1, 'sanitize' => 'absint',
				),
				array(
					'type' => 'content',
					'content' => '<div style="margin:6px 0 14px;padding:12px;border:1px solid #e2e5ea;border-radius:10px;background:#fafbfc"><div style="font-size:12px;color:#6e747c;margin-bottom:8px">开启后的 App 演示效果</div><img src="' . esc_url(MCP_URL . 'assets/admin/preview/mod-drafts.png') . '" alt="开启后的演示效果" style="display:block;width:180px;max-width:100%;border:1px solid #e2e5ea;border-radius:8px" /></div>',
				),
				array(
					'id' => 'mod_attachment', 'type' => 'switcher', 'title' => '文章附件下载',
					'desc' => '关闭后 App 阅读页不显示附件下载区',
					'default' => 1, 'sanitize' => 'absint',
				),
				array(
					'type' => 'content',
					'content' => '<div style="margin:6px 0 14px;padding:12px;border:1px solid #e2e5ea;border-radius:10px;background:#fafbfc"><div style="font-size:12px;color:#6e747c;margin-bottom:8px">开启后的 App 演示效果</div><img src="' . esc_url(MCP_URL . 'assets/admin/preview/mod-attachment.png') . '" alt="开启后的演示效果" style="display:block;width:180px;max-width:100%;border:1px solid #e2e5ea;border-radius:8px" /></div>',
				),
				array(
					'id' => 'mod_score', 'type' => 'switcher', 'title' => '内容评分（顶/踩）',
					'desc' => '关闭后 App 阅读页不显示评分按钮',
					'default' => 1, 'sanitize' => 'absint',
				),
				array(
					'type' => 'content',
					'content' => '<div style="margin:6px 0 14px;padding:12px;border:1px solid #e2e5ea;border-radius:10px;background:#fafbfc"><div style="font-size:12px;color:#6e747c;margin-bottom:8px">开启后的 App 演示效果</div><img src="' . esc_url(MCP_URL . 'assets/admin/preview/mod-score.png') . '" alt="开启后的演示效果" style="display:block;width:180px;max-width:100%;border:1px solid #e2e5ea;border-radius:8px" /></div>',
				),
				array(
					'id' => 'mod_report', 'type' => 'switcher', 'title' => '举报',
					'desc' => '关闭后 App 阅读页不显示举报入口',
					'default' => 1, 'sanitize' => 'absint',
				),
				array(
					'type' => 'content',
					'content' => '<div style="margin:6px 0 14px;padding:12px;border:1px solid #e2e5ea;border-radius:10px;background:#fafbfc"><div style="font-size:12px;color:#6e747c;margin-bottom:8px">开启后的 App 演示效果</div><img src="' . esc_url(MCP_URL . 'assets/admin/preview/mod-report.png') . '" alt="开启后的演示效果" style="display:block;width:180px;max-width:100%;border:1px solid #e2e5ea;border-radius:8px" /></div>',
				),
				array(
					'id' => 'mod_toc', 'type' => 'switcher', 'title' => '长文目录',
					'desc' => '关闭后 App 阅读页不显示目录按钮',
					'default' => 1, 'sanitize' => 'absint',
				),
				array(
					'type' => 'content',
					'content' => '<div style="margin:6px 0 14px;padding:12px;border:1px solid #e2e5ea;border-radius:10px;background:#fafbfc"><div style="font-size:12px;color:#6e747c;margin-bottom:8px">开启后的 App 演示效果</div><img src="' . esc_url(MCP_URL . 'assets/admin/preview/mod-toc.png') . '" alt="开启后的演示效果" style="display:block;width:180px;max-width:100%;border:1px solid #e2e5ea;border-radius:8px" /></div>',
				),
				array(
					'id' => 'mod_blacklist', 'type' => 'switcher', 'title' => '黑名单',
					'desc' => '关闭后 App 设置页隐藏黑名单管理',
					'default' => 1, 'sanitize' => 'absint',
				),
				array(
					'type' => 'content',
					'content' => '<div style="margin:6px 0 14px;padding:12px;border:1px solid #e2e5ea;border-radius:10px;background:#fafbfc"><div style="font-size:12px;color:#6e747c;margin-bottom:8px">开启后的 App 演示效果</div><img src="' . esc_url(MCP_URL . 'assets/admin/preview/mod-blacklist.png') . '" alt="开启后的演示效果" style="display:block;width:180px;max-width:100%;border:1px solid #e2e5ea;border-radius:8px" /></div>',
				),
				array(
					'id' => 'mod_poster', 'type' => 'switcher', 'title' => '分享长图',
					'desc' => '关闭后 App 阅读页不显示生成分享长图',
					'default' => 1, 'sanitize' => 'absint',
				)
			),
		));
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_system',
			'title'  => '更新源仓库',
			'desc'   => '填写 owner/repo（例如 yourname/your-repo），插件与 APK 的更新清单/安装包地址将从这里生成；留空使用默认仓库。',
			'fields' => array(
				array(
					'id'       => 'update_repo',
					'type'     => 'text',
					'title'    => '更新源仓库（owner/repo）',
					'desc'     => '插件 / APK 更新清单与安装包的来源仓库；留空或非法用默认 maizll/leaf-community，换成你自己的 GitHub 仓库即可',
					'default'  => 'maizll/leaf-community',
					'sanitize' => function ($v) { $v = trim((string)$v); return preg_match('#^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$#', $v) ? $v : 'maizll/leaf-community'; },
				)
			),
		));
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_theme',
			'title'  => '底部导航与角标（DIY）',
			'desc'   => '控制 App 底部导航有哪些 Tab、顺序、名称以及是否显示文字与消息角标。',
			'fields' => array(
				array(
					'id'       => 'bottom_tabs',
					'type'     => 'sortable',
					'title'    => '底部导航 DIY（拖拽排序 + 开关显示）',
					'desc'     => '拖动调整顺序；关闭开关即隐藏该 Tab（至少保留两个；首页/商城/消息/我的 默认开，论坛默认关：论坛从首页「论坛」入口进入；打开后首页入口自动隐藏，避免重复）',
					'fields'   => array(
						array('id' => 'home', 'type' => 'switcher', 'title' => '首页', 'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
						array('id' => 'shop', 'type' => 'switcher', 'title' => '商城', 'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
						array('id' => 'message', 'type' => 'switcher', 'title' => '消息', 'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
						array('id' => 'me', 'type' => 'switcher', 'title' => '我的', 'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
						array('id' => 'forum', 'type' => 'switcher', 'title' => '论坛', 'default' => 0, 'text_on' => '显示', 'text_off' => '隐藏'),
					),
					'default'  => array('home' => 1, 'shop' => 1, 'message' => 1, 'me' => 1, 'forum' => 0),
				),
				array(
					'id'       => 'bottom_tab_text',
					'type'     => 'switcher',
					'title'    => '底部导航显示文字',
					'desc'     => '关闭后只显示图标（纯图标底栏，更简洁）',
					'default'  => 1,
					'sanitize' => 'absint',
				),
				array(
					'type' => 'content',
					'content' => '<div style="margin:6px 0 14px;padding:12px;border:1px solid #e2e5ea;border-radius:10px;background:#fafbfc"><div style="font-size:12px;color:#6e747c;margin-bottom:8px">开启后的 App 演示效果</div><img src="' . esc_url(MCP_URL . 'assets/admin/preview/mod-poster.png') . '" alt="开启后的演示效果" style="display:block;width:180px;max-width:100%;border:1px solid #e2e5ea;border-radius:8px" /></div>',
				),
				array(
					'id'       => 'bottom_tab_labels',
					'type'     => 'fieldset',
					'title'    => '底部导航名称 DIY',
					'desc'     => '留空使用默认名称',
					'fields'   => array(
						array('id' => 'home', 'type' => 'text', 'title' => '首页名称', 'default' => ''),
						array('id' => 'shop', 'type' => 'text', 'title' => '商城名称', 'default' => ''),
						array('id' => 'message', 'type' => 'text', 'title' => '消息名称', 'default' => ''),
						array('id' => 'me', 'type' => 'text', 'title' => '我的名称', 'default' => ''),
						array('id' => 'forum', 'type' => 'text', 'title' => '论坛名称', 'default' => ''),
					),
					'default'  => array('home' => '', 'shop' => '', 'message' => '', 'me' => '', 'forum' => ''),
				),
				array(
					'id' => 'bottom_badge_on', 'type' => 'switcher', 'title' => '底部导航消息角标',
					'desc' => '关闭后原生 App 底部「消息」tab 不显示未读数字',
					'default' => 1, 'sanitize' => 'absint',
				),
			),
		));
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_theme',
			'title'  => '笔记卡片字段（首页 / 论坛 / 作者页共用）',
			'desc'   => '控制笔记卡片上显示哪些附加信息：作者头像昵称、等级小字、点赞心形与数量、角标。',
			'fields' => array(
				array(
					'id'       => 'note_card_fields',
					'type'     => 'fieldset',
					'title'    => '笔记卡片字段（DIY）',
					'desc'     => '控制原生 App 笔记卡片上显示哪些元素',
					'default'  => array('author'=>1,'lv'=>1,'likes'=>1,'badges'=>1),
					'fields'   => array(
						array('id'=>'author','type'=>'switcher','title'=>'作者头像与昵称','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'lv','type'=>'switcher','title'=>'等级小字','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'likes','type'=>'switcher','title'=>'点赞心形与数量','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'badges','type'=>'switcher','title'=>'角标（多图/视频/付费/置顶）','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
					),
					'sanitize' => function ($v) {
						$in = is_array($v) ? $v : array();
						$out = array();
						foreach (array('author','lv','likes','badges') as $k) {
							$out[$k] = !empty($in[$k]) ? 1 : 0;
						}
						return $out;
					},
				)
			),
		));
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_theme',
			'title'  => '空态与提示文案',
			'desc'   => '自定义空列表、评论框等位置的提示文字，留空使用默认文案。',
			'fields' => array(
				array(
					'id'    => 'empty_text_home',
					'type'  => 'text',
					'title' => '首页空态文案',
					'desc'  => '首页没有任何内容时显示的标题文案，留空用默认「这里还没有笔记」',
					'default' => '还没有内容',
					'sanitize' => 'sanitize_text_field',
				),
				array(
					'id'    => 'empty_text_msg',
					'type'  => 'text',
					'title' => '消息空态文案',
					'desc'  => '消息页没有内容时的文案，留空用默认「暂无相关消息」',
					'default' => '暂无私聊消息',
					'sanitize' => 'sanitize_text_field',
				),
				array(
					'id'    => 'text_comment_placeholder',
					'type'  => 'text',
					'title' => '评论输入框占位文案',
					'desc'  => '阅读页底部「说点什么…」提示文案，留空用默认',
					'default' => '说点什么…',
					'sanitize' => 'sanitize_text_field',
				)
			),
		));
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_user',
			'title'  => '「我的」页与个人主页（DIY）',
			'desc'   => '控制「我的」页功能入口、内容 Tab、头部资料区，以及他人主页/作者页的区块、顺序与作品数据源。',
			'fields' => array(
				array(
					'id'       => 'profile_entries',
					'type'     => 'fieldset',
					'title'    => '「我的」页功能入口（DIY）',
					'desc'     => '控制「我的」页 8 个功能入口显示哪些',
					'default'  => array('wallet'=>1,'orders'=>1,'cart'=>1,'address'=>1,'drafts'=>1,'rewards'=>1,'checkin'=>1,'settings'=>1),
					'fields'   => array(
						array('id'=>'wallet',   'type'=>'switcher','title'=>'钱包','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'orders',   'type'=>'switcher','title'=>'订单','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'cart',     'type'=>'switcher','title'=>'购物车','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'address',  'type'=>'switcher','title'=>'地址','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'drafts',   'type'=>'switcher','title'=>'草稿','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'rewards',  'type'=>'switcher','title'=>'打赏','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'checkin',  'type'=>'switcher','title'=>'签到','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'settings', 'type'=>'switcher','title'=>'设置','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
					),
					'sanitize' => function ($v) {
						$in = is_array($v) ? $v : array();
						$out = array();
						foreach (array('wallet','orders','cart','address','drafts','rewards','checkin','settings') as $k) {
							$out[$k] = !empty($in[$k]) ? 1 : 0;
						}
						return $out;
					},
				),
				array(
					'id'       => 'profile_entry_order',
					'type'     => 'sortable',
					'title'    => '「我的」页功能入口顺序（DIY）',
					'desc'     => '拖动排序；关闭开关即隐藏该入口（与上方「我的页功能入口」开关同时生效）',
					'fields'   => array(
						array('id' => 'wallet', 'type' => 'switcher', 'title' => '钱包', 'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
						array('id' => 'orders', 'type' => 'switcher', 'title' => '订单', 'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
						array('id' => 'cart', 'type' => 'switcher', 'title' => '购物车', 'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
						array('id' => 'address', 'type' => 'switcher', 'title' => '地址', 'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
						array('id' => 'drafts', 'type' => 'switcher', 'title' => '草稿', 'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
						array('id' => 'rewards', 'type' => 'switcher', 'title' => '打赏', 'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
						array('id' => 'checkin', 'type' => 'switcher', 'title' => '签到', 'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
						array('id' => 'settings', 'type' => 'switcher', 'title' => '设置', 'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
					),
					'default'  => array('wallet' => 1, 'orders' => 1, 'cart' => 1, 'address' => 1, 'drafts' => 1, 'rewards' => 1, 'checkin' => 1, 'settings' => 1),
				),
				array(
					'id'       => 'profile_entry_labels',
					'type'     => 'switcher',
					'title'    => '「我的」页功能入口显示文字',
					'desc'     => '关闭后只显示图标，更紧凑',
					'default'  => 1,
					'sanitize' => 'absint',
				),
				array(
					'id'       => 'profile_tabs',
					'type'     => 'fieldset',
					'title'    => '「我的」页内容 Tab（DIY）',
					'desc'     => '控制原生「我的」页 Tab 显示哪些',
					'default'  => array('works'=>1,'private'=>1,'fav'=>1,'liked'=>1),
					'fields'   => array(
						array('id'=>'works','type'=>'switcher','title'=>'作品','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'private','type'=>'switcher','title'=>'私密','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'fav','type'=>'switcher','title'=>'收藏','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'liked','type'=>'switcher','title'=>'赞过','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
					),
					'sanitize' => function ($v) {
						$in = is_array($v) ? $v : array();
						$out = array();
						foreach (array('works','private','fav','liked') as $k) {
							$out[$k] = !empty($in[$k]) ? 1 : 0;
						}
						return $out;
					},
				),
				array(
					'id'       => 'profile_tab_order',
					'type'     => 'sortable',
					'title'    => '个人主页内容 Tab 顺序（DIY）',
					'desc'     => '拖动排序；关闭开关即隐藏该 Tab（与上方「内容 Tab」开关同时生效）',
					'fields'   => array(
						array('id' => 'works', 'type' => 'switcher', 'title' => '作品', 'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
						array('id' => 'private', 'type' => 'switcher', 'title' => '私密', 'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
						array('id' => 'fav', 'type' => 'switcher', 'title' => '收藏', 'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
						array('id' => 'liked', 'type' => 'switcher', 'title' => '赞过', 'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
					),
					'default'  => array('works' => 1, 'private' => 1, 'fav' => 1, 'liked' => 1),
				),
				array(
					'id'       => 'profile_default_tab',
					'type'     => 'radio',
					'title'    => '「我的」页默认 Tab',
					'desc'     => '打开「我的」页时默认选中的内容 Tab（需在 Tab 开关中开启）',
					'options'  => array('works' => '作品', 'private' => '私密', 'fav' => '收藏', 'liked' => '赞过'),
					'default'  => 'works',
					'sanitize' => function ($v) { return in_array($v, array('works','private','fav','liked'), true) ? $v : 'works'; },
				),
				array(
					'id'       => 'profile_header_blocks',
					'type'     => 'fieldset',
					'title'    => '「我的」页头部区块（DIY）',
					'desc'     => '控制原生「我的」页个人资料头部显示哪些区块',
					'default'  => array('bio'=>1,'stats'=>1,'buttons'=>1),
					'fields'   => array(
						array('id'=>'bio','type'=>'switcher','title'=>'简介','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'stats','type'=>'switcher','title'=>'关注/粉丝/获赞','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'buttons','type'=>'switcher','title'=>'编辑资料/分享主页按钮','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
					),
					'sanitize' => function ($v) {
						$in = is_array($v) ? $v : array();
						$out = array();
						foreach (array('bio','stats','buttons') as $k) {
							$out[$k] = !empty($in[$k]) ? 1 : 0;
						}
						return $out;
					},
				),
				array(
					'id'       => 'author_blocks',
					'type'     => 'sortable',
					'title'    => '作者主页区块顺序与显示（DIY）',
					'desc'     => '拖动调整区块顺序；关闭开关即隐藏该区块（默认顺序：背景图/简介/数据/关注/作品）',
					'fields'   => array(
						array('id'=>'banner','type'=>'switcher','title'=>'背景图区域','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'bio','type'=>'switcher','title'=>'简介','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'stats','type'=>'switcher','title'=>'关注/粉丝/获赞','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'follow','type'=>'switcher','title'=>'关注按钮','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'works','type'=>'switcher','title'=>'作品列表','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
					),
					'default'  => array('banner'=>1,'bio'=>1,'stats'=>1,'follow'=>1,'works'=>1),
				),
				array(
					'id'       => 'author_works_type',
					'type'     => 'radio',
					'title'    => '作者作品数据源（内容类型）',
					'desc'     => '作者主页作品列表只拉取所选类型的内容',
					'options'  => array('all' => '全部', 'post' => '文章', 'forum' => '论坛帖', 'shop' => '商品'),
					'default'  => 'all',
					'sanitize' => function ($v) { return in_array($v, array('all','post','forum','shop'), true) ? $v : 'all'; },
				),
				array(
					'id'       => 'author_works_sort',
					'type'     => 'radio',
					'title'    => '作者作品数据源（排序）',
					'desc'     => '作者主页作品列表的排序方式',
					'options'  => array('latest' => '最新发布', 'views' => '浏览最多', 'comment' => '评论最多'),
					'default'  => 'latest',
					'sanitize' => function ($v) { return in_array($v, array('latest','views','comment'), true) ? $v : 'latest'; },
				)
			),
		));
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_user',
			'title'  => '消息页（DIY）',
			'desc'   => '控制消息页顶部分类入口（评论/点赞/关注/收藏/订单/资产/系统/私信）的显示与顺序。',
			'fields' => array(
				array(
					'id'       => 'message_tabs',
					'type'     => 'fieldset',
					'title'    => '消息页分类入口（DIY）',
					'desc'     => '控制原生 App 消息页顶部的分类入口显示哪些',
					'default'  => array('comment'=>1,'praise'=>1,'follow'=>1,'favorite'=>1,'order'=>1,'finance'=>1,'notice'=>1,'private'=>1),
					'fields'   => array(
						array('id'=>'comment','type'=>'switcher','title'=>'评论回复','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'praise','type'=>'switcher','title'=>'点赞','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'follow','type'=>'switcher','title'=>'关注','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'favorite','type'=>'switcher','title'=>'收藏','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'order','type'=>'switcher','title'=>'订单/售后','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'finance','type'=>'switcher','title'=>'资产/会员','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'notice','type'=>'switcher','title'=>'系统/审核','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'private','type'=>'switcher','title'=>'私信','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
					),
					'sanitize' => function ($v) {
						$in = is_array($v) ? $v : array();
						$out = array();
						foreach (array('comment','praise','follow','favorite','order','finance','notice','private') as $k) {
							$out[$k] = !empty($in[$k]) ? 1 : 0;
						}
						return $out;
					},
				),
			),
		));
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_user',
			'title'  => '搜索页（DIY）',
			'desc'   => '控制搜索页筛选、默认筛选、落地页内容（历史/热搜）与搜索框占位文案。',
			'fields' => array(
				array(
					'id'       => 'search_filter_order',
					'type'     => 'sortable',
					'title'    => '搜索筛选顺序（DIY）',
					'desc'     => '拖动排序；关闭开关即隐藏该筛选（与上方「搜索页筛选」开关同时生效）',
					'fields'   => array(
						array('id' => 'all', 'type' => 'switcher', 'title' => '全部', 'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
						array('id' => 'article', 'type' => 'switcher', 'title' => '文章', 'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
						array('id' => 'video', 'type' => 'switcher', 'title' => '视频', 'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
						array('id' => 'goods', 'type' => 'switcher', 'title' => '商品', 'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
					),
					'default'  => array('all' => 1, 'article' => 1, 'video' => 1, 'goods' => 1),
				),
				array(
					'id'       => 'search_filters',
					'type'     => 'fieldset',
					'title'    => '搜索页筛选（DIY）',
					'desc'     => '控制原生 App 搜索结果页的筛选 tab 显示哪些',
					'default'  => array('all'=>1,'article'=>1,'video'=>1,'goods'=>1),
					'fields'   => array(
						array('id'=>'all','type'=>'switcher','title'=>'全部','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'article','type'=>'switcher','title'=>'文章','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'video','type'=>'switcher','title'=>'视频','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'goods','type'=>'switcher','title'=>'商品','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
					),
					'sanitize' => function ($v) {
						$in = is_array($v) ? $v : array();
						$out = array();
						foreach (array('all','article','video','goods') as $k) {
							$out[$k] = !empty($in[$k]) ? 1 : 0;
						}
						return $out;
					},
				),
				array(
					'id'       => 'search_default_filter',
					'type'     => 'radio',
					'title'    => '搜索默认筛选',
					'desc'     => '搜索结果显示时默认选中的 tab（需在筛选开关中开启）',
					'options'  => array('all' => '全部', 'article' => '文章', 'video' => '视频', 'goods' => '商品'),
					'default'  => 'all',
					'sanitize' => function ($v) { return in_array($v, array('all','article','video','goods'), true) ? $v : 'all'; },
				),
				array(
					'id'       => 'search_sections',
					'type'     => 'fieldset',
					'title'    => '搜索页落地内容（DIY）',
					'desc'     => '控制原生 App 搜索落地页显示最近搜索 / 热门搜索',
					'default'  => array('history'=>1,'hot'=>1),
					'fields'   => array(
						array('id'=>'history','type'=>'switcher','title'=>'最近搜索（历史记录）','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'hot','type'=>'switcher','title'=>'热门搜索','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
					),
					'sanitize' => function ($v) {
						$in = is_array($v) ? $v : array();
						return array('history' => !empty($in['history']) ? 1 : 0, 'hot' => !empty($in['hot']) ? 1 : 0);
					},
				),
				array(
					'id'    => 'text_search_placeholder',
					'type'  => 'text',
					'title' => '搜索框占位文案',
					'desc'  => '搜索页输入框为空时的提示文案，留空用默认「搜索你感兴趣的内容」',
					'default' => '搜索你感兴趣的内容',
					'sanitize' => 'sanitize_text_field',
				)
			),
		));
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_publish',
			'title'  => '发布页设置',
			'desc'   => '控制发布页显示哪些字段（话题/标签/投票/付费/商品设置等）以及默认发布类型、默认分类。',
			'fields' => array(
				array(
					'id'       => 'publish_fields',
					'type'     => 'fieldset',
					'title'    => '发布页字段（DIY）',
					'desc'     => '控制原生 App 发布页显示哪些可选字段',
					'default'  => array('topics'=>1,'tags'=>1,'bbs'=>1,'vote'=>1,'desc'=>1,'hide'=>1,'pay'=>1,'shop'=>1),
					'fields'   => array(
						array('id'=>'topics','type'=>'switcher','title'=>'话题（论坛帖）','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'tags','type'=>'switcher','title'=>'标签（论坛帖）','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'bbs','type'=>'switcher','title'=>'帖子类型（普通/问答/投票）','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'vote','type'=>'switcher','title'=>'投票设置','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'desc','type'=>'switcher','title'=>'摘要','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'hide','type'=>'switcher','title'=>'隐藏内容','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'pay','type'=>'switcher','title'=>'付费阅读','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'shop','type'=>'switcher','title'=>'商品设置（商品类型）','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
					),
					'sanitize' => function ($v) {
						$in = is_array($v) ? $v : array();
						$out = array();
						foreach (array('topics','tags','bbs','vote','desc','hide','pay','shop') as $k) {
							$out[$k] = !empty($in[$k]) ? 1 : 0;
						}
						return $out;
					},
				),
				array(
					'id'       => 'publish_default_type',
					'type'     => 'text',
					'title'    => '发布页默认类型',
					'desc'     => '填写发布类型 key（如 post / forum / shop）；留空自动（优先 post）',
					'default'  => '',
					'sanitize' => 'sanitize_key',
				),
				array(
					'id'       => 'publish_default_cat',
					'type'     => 'text',
					'title'    => '发布页默认分类',
					'desc'     => '填写分类/版块名称或 ID（按默认发布类型的分类项匹配）；留空不默认选中',
					'default'  => '',
					'sanitize' => 'sanitize_text_field',
				)
			),
		));
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_forum',
			'title'  => '论坛列表样式（三选一，带演示图）',
			'desc'   => '决定论坛帖子列表长什么样；下方三张演示图就是 App 里的真实排版。',
			'fields' => array(
				array(
					'id'       => 'forum_style',
					'type'     => 'radio',
					'title'    => '论坛列表样式（DIY）',
					'desc'     => '圈子图文九宫格（默认：单列白卡，标题+置顶/公告角标、楼主说摘要、九宫格 1–3 张横排 / 4–8 张只露前 3 张并标「N张」/ 9 张及以上 3×3 并标「+N」、有视频优先显示视频，底部作者/版块/浏览/评论/点赞）、QQ空间式动态九宫格（头像/文字/最多9张图）或单列图文流（大图+标题+摘要）',
					'options'  => array('card' => '圈子图文九宫格（默认）', 'moment' => '动态九宫格（QQ空间式）', 'feed' => '单列图文流'),
					'default'  => 'card',
					'sanitize' => function ($v) { return in_array($v, array('card', 'moment', 'feed'), true) ? $v : 'card'; },
				),
				array(
					'type' => 'content',
					'content' => '<div style="display:flex;gap:14px;flex-wrap:wrap;align-items:flex-start"><figure style="margin:0;flex:1 1 170px;min-width:170px;max-width:230px"><img src="' . esc_url(MCP_URL . 'assets/admin/preview/forum-card.png') . '" alt="圈子图文九宫格（默认）" style="display:block;width:100%;border:1px solid #e2e5ea;border-radius:8px" /><figcaption style="margin-top:6px;font-size:12px;line-height:1.55;color:#4a4f58"><b style="color:#16181c">圈子图文九宫格（默认）</b><br>单列白卡：标题+置顶/公告角标 → 楼主说摘要 → 九宫格配图（1–3 张横排、4–8 张只露前 3 张并标「N张」、9 张及以上 3×3 并标「+N」，有视频优先显示视频）→ 作者/版块/浏览/评论/点赞。</figcaption></figure><figure style="margin:0;flex:1 1 170px;min-width:170px;max-width:230px"><img src="' . esc_url(MCP_URL . 'assets/admin/preview/forum-moment.png') . '" alt="动态九宫格（QQ空间式）" style="display:block;width:100%;border:1px solid #e2e5ea;border-radius:8px" /><figcaption style="margin-top:6px;font-size:12px;line-height:1.55;color:#4a4f58"><b style="color:#16181c">动态九宫格（QQ空间式）</b><br>头像 + 昵称 + 时间 + 文字 + 最多 9 张图，像刷动态；适合短内容与图片分享。</figcaption></figure><figure style="margin:0;flex:1 1 170px;min-width:170px;max-width:230px"><img src="' . esc_url(MCP_URL . 'assets/admin/preview/forum-feed.png') . '" alt="单列图文流" style="display:block;width:100%;border:1px solid #e2e5ea;border-radius:8px" /><figcaption style="margin-top:6px;font-size:12px;line-height:1.55;color:#4a4f58"><b style="color:#16181c">单列图文流</b><br>整行宽卡片：标题 + 摘要 + 16:9 大图；无图不留空，多图显示「共 N 图」。</figcaption></figure></div><p style="margin:10px 0 0;font-size:12px;line-height:1.6;color:#6e747c">三种样式只影响论坛列表（含论坛首页与版块页），不影响帖子详情页；改完点页面底部「保存设置」后重新进入 App 生效。</p>',
				)
			),
		));
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_forum',
			'title'  => '论坛页区块（DIY）',
			'desc'   => '控制论坛页顶部栏目条、版块分组网格、帖子列表三个大区块的显示。',
			'fields' => array(
				array(
					'id'       => 'forum_blocks',
					'type'     => 'fieldset',
					'title'    => '论坛页区块（DIY）',
					'desc'     => '控制原生 App 论坛页显示哪些区块',
					'default'  => array('tabs'=>1,'plates'=>1,'posts'=>1),
					'fields'   => array(
						array('id'=>'tabs','type'=>'switcher','title'=>'顶部栏目条','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'plates','type'=>'switcher','title'=>'版块分组网格','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'posts','type'=>'switcher','title'=>'帖子列表','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
					),
					'sanitize' => function ($v) {
						$in = is_array($v) ? $v : array();
						$out = array();
						foreach (array('tabs','plates','posts') as $k) {
							$out[$k] = !empty($in[$k]) ? 1 : 0;
						}
						return $out;
					},
				)
			),
		));
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_forum',
			'title'  => '帖子详情页（DIY）',
			'desc'   => '控制阅读页的区块顺序与显示、底部操作栏、评论区默认排序及相关推荐数据源。',
			'fields' => array(
				array(
					'id'       => 'reader_blocks',
					'type'     => 'sortable',
					'title'    => '帖子详情页区块顺序与显示（DIY）',
					'desc'     => '拖动调整区块顺序；关闭开关即隐藏该区块（默认顺序：作者/时间/分类/评论）',
					'fields'   => array(
						array('id'=>'author',   'type'=>'switcher','title'=>'作者行（头像/昵称/关注）','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'meta',     'type'=>'switcher','title'=>'时间与阅读数','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'tags',     'type'=>'switcher','title'=>'分类与话题','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'related',  'type'=>'switcher','title'=>'相关推荐','default'=>0,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'comments', 'type'=>'switcher','title'=>'评论区','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
					),
					'default'  => array('author'=>1,'meta'=>1,'tags'=>1,'related'=>0,'comments'=>1),
				),
				array(
					'id'       => 'reader_related_source',
					'type'     => 'radio',
					'title'    => '相关推荐数据源',
					'desc'     => '详情页「相关推荐」区块从哪里取内容（同分类优先 / 全站最新 / 最多浏览）',
					'options'  => array('same' => '同分类', 'latest' => '最新发布', 'views' => '最多浏览'),
					'default'  => 'same',
					'sanitize' => function ($v) { return in_array($v, array('same','latest','views'), true) ? $v : 'same'; },
				),
				array(
					'id'       => 'reader_actions',
					'type'     => 'fieldset',
					'title'    => '帖子详情底部操作栏（DIY）',
					'desc'     => '控制原生阅读页底部固定操作栏显示哪些按钮',
					'default'  => array('like'=>1,'fav'=>1,'comment'=>1,'say'=>1),
					'fields'   => array(
						array('id'=>'like','type'=>'switcher','title'=>'点赞','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'fav','type'=>'switcher','title'=>'收藏','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'comment','type'=>'switcher','title'=>'评论图标','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'say','type'=>'switcher','title'=>'「说点什么…」输入条','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
					),
					'sanitize' => function ($v) {
						$in = is_array($v) ? $v : array();
						$out = array();
						foreach (array('like','fav','comment','say') as $k) {
							$out[$k] = !empty($in[$k]) ? 1 : 0;
						}
						return $out;
					},
				),
				array(
					'id'       => 'comment_default_sort',
					'type'     => 'radio',
					'title'    => '评论区默认排序',
					'desc'     => '打开帖子详情时评论区默认按最新还是最热排序',
					'options'  => array('new' => '最新', 'hot' => '最热'),
					'default'  => 'new',
					'sanitize' => function ($v) { return $v === 'hot' ? 'hot' : 'new'; },
				)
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
			'title'  => '首页列表与样式（带演示图）',
			'desc'   => '决定首页内容怎么排：每页条数、是否下拉刷新、列表样式、列数、封面比例。',
			'fields' => array(
				array('id' => 'per_page', 'type' => 'number', 'title' => '每页条数', 'default' => 10, 'min' => 5, 'max' => 30, 'sanitize' => 'absint'),
				array('id' => 'pull_refresh', 'type' => 'switcher', 'title' => '下拉刷新', 'default' => 1, 'sanitize' => 'absint'),
				array('id' => 'home_tabs', 'type' => 'switcher', 'title' => '首页显示分类 Tab', 'desc' => '关闭后首页只显示「推荐」', 'default' => 1, 'sanitize' => 'absint'),
				array(
					'id'       => 'home_style',
					'type'     => 'radio',
					'title'    => '首页列表样式（DIY）',
					'desc'     => '小红书瀑布流（默认）或 QQ空间式动态九宫格（单列：头像/文字/最多9张图）',
					'options'  => array('waterfall' => '小红书瀑布流', 'moment' => '动态九宫格（QQ空间式）'),
					'default'  => 'waterfall',
					'sanitize' => function ($v) { return in_array($v, array('waterfall', 'moment'), true) ? $v : 'waterfall'; },
				),
				array(
					'type' => 'content',
					'content' => '<div style="display:flex;gap:14px;flex-wrap:wrap;align-items:flex-start"><figure style="margin:0;flex:1 1 170px;min-width:170px;max-width:230px"><img src="' . esc_url(MCP_URL . 'assets/admin/preview/home-waterfall.png') . '" alt="小红书瀑布流（默认）" style="display:block;width:100%;border:1px solid #e2e5ea;border-radius:8px" /><figcaption style="margin-top:6px;font-size:12px;line-height:1.55;color:#4a4f58"><b style="color:#16181c">小红书瀑布流（默认）</b><br>双列错落卡片，封面占主导，信息密度高。</figcaption></figure><figure style="margin:0;flex:1 1 170px;min-width:170px;max-width:230px"><img src="' . esc_url(MCP_URL . 'assets/admin/preview/home-moment.png') . '" alt="动态九宫格（QQ空间式）" style="display:block;width:100%;border:1px solid #e2e5ea;border-radius:8px" /><figcaption style="margin-top:6px;font-size:12px;line-height:1.55;color:#4a4f58"><b style="color:#16181c">动态九宫格（QQ空间式）</b><br>单列动态流：头像 + 正文 + 最多 9 张图，适合社区动态。</figcaption></figure></div><p style="margin:10px 0 0;font-size:12px;line-height:1.6;color:#6e747c">首页列表样式决定「首页/发现」内容怎么排；与上方的「首页列表列数」配合使用。</p>',
				),
				array(
					'id'       => 'home_columns',
					'type'     => 'radio',
					'title'    => '首页列表列数',
					'desc'     => '双列瀑布流（小红书式）或单列大图',
					'options'  => array(2 => '双列瀑布流', 1 => '单列大图'),
					'default'  => 2,
					'sanitize' => function ($v) { return ((int)$v === 1) ? 1 : 2; },
				),
				array(
					'type' => 'content',
					'content' => '<div style="display:flex;gap:14px;flex-wrap:wrap;align-items:flex-start"><figure style="margin:0;flex:1 1 170px;min-width:170px;max-width:230px"><img src="' . esc_url(MCP_URL . 'assets/admin/preview/home-columns-2.png') . '" alt="双列" style="display:block;width:100%;border:1px solid #e2e5ea;border-radius:8px" /><figcaption style="margin-top:6px;font-size:12px;line-height:1.55;color:#4a4f58"><b style="color:#16181c">双列</b><br>两列并排，一屏看到更多内容（默认）。</figcaption></figure><figure style="margin:0;flex:1 1 170px;min-width:170px;max-width:230px"><img src="' . esc_url(MCP_URL . 'assets/admin/preview/home-columns-1.png') . '" alt="单列大图" style="display:block;width:100%;border:1px solid #e2e5ea;border-radius:8px" /><figcaption style="margin-top:6px;font-size:12px;line-height:1.55;color:#4a4f58"><b style="color:#16181c">单列大图</b><br>一屏一张大卡，封面更大、读起来更舒服。</figcaption></figure></div><p style="margin:10px 0 0;font-size:12px;line-height:1.6;color:#6e747c">列数只在「小红书瀑布流」样式下生效；动态九宫格本身就是单列。</p>',
				),
				array(
					'id'       => 'cover_ratio',
					'type'     => 'radio',
					'title'    => '笔记封面比例',
					'desc'     => '自适应按图片真实比例显示，或强制统一比例',
					'options'  => array('auto' => '自适应（真实比例）', '1x1' => '1:1 方形', '4x3' => '4:3', '16x9' => '16:9'),
					'default'  => 'auto',
					'sanitize' => function ($v) { return in_array($v, array('auto','1x1','4x3','16x9'), true) ? $v : 'auto'; },
				)
			),
		));

		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_home',
			'title'  => '首页模块与频道（DIY）',
			'desc'   => '控制首页顶部显示哪些模块（公告条/频道条/轮播图）与顺序，以及频道的内容来源。',
			'fields' => array(
				array(
					'id'       => 'home_modules',
					'type'     => 'sortable',
					'title'    => '首页模块顺序（DIY）',
					'desc'     => '拖动排序；关闭开关即隐藏该模块（公告条 / 频道条 / 轮播图）',
					'fields'   => array(
						array('id' => 'notice', 'type' => 'switcher', 'title' => '顶部公告条', 'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
						array('id' => 'channels', 'type' => 'switcher', 'title' => '频道条', 'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
						array('id' => 'banner', 'type' => 'switcher', 'title' => '轮播图', 'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
					),
					'default'  => array('notice' => 1, 'channels' => 1, 'banner' => 1),
				),
				array(
					'id'       => 'home_forum_entry',
					'type'     => 'switcher',
					'title'    => '首页显示「论坛」入口',
					'desc'     => '在首页顶部主 Tab 行最左侧显示「论坛」入口（点开进入论坛页）；底栏已启用「论坛」Tab 时首页入口自动隐藏，避免两处重复',
					'default'  => 1,
					'text_on'  => '显示',
					'text_off' => '隐藏',
					'sanitize' => 'absint',
				),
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
				array(
					'id'    => 'home_channels',
					'type'  => 'repeater',
					'title' => '首页频道（DIY）',
					'desc'  => '留空则使用上面的默认频道开关；这里配置后优先生效。可自定义频道名、内容源（全部/文章/付费/商城/论坛/关注/指定分类）与排序。',
					'default' => array(),
					'fields' => array(
						array('id' => 'on', 'type' => 'switcher', 'title' => '启用', 'default' => 1, 'label' => '启用'),
						array('id' => 'name', 'type' => 'text', 'title' => '频道名', 'default' => '新频道', 'sanitize' => 'sanitize_text_field'),
						array('id' => 'type', 'type' => 'select', 'title' => '内容源', 'default' => 'post', 'options' => array(
							'all' => '全部', 'post' => '文章', 'pay' => '付费', 'shop' => '商城', 'forum' => '论坛', 'follow' => '关注', 'cat' => '指定分类',
						)),
						array('id' => 'cat_id', 'type' => 'text', 'title' => '分类 ID', 'desc' => '内容源选「指定分类」时填写文章分类 ID（数字）；其它情况可留空', 'default' => ''),
						array('id' => 'sort', 'type' => 'number', 'title' => '排序', 'desc' => '小的在前', 'default' => 1, 'min' => 0, 'max' => 99, 'sanitize' => 'absint'),
					),
					'sanitize' => function ($v) {
						$allow = array('all', 'post', 'pay', 'shop', 'forum', 'follow', 'cat');
						$rows = array();
						foreach ((array)$v as $row) {
							if (!is_array($row)) continue;
							$name = sanitize_text_field($row['name'] ?? '');
							if ($name === '') continue;
							$type = isset($row['type']) && in_array($row['type'], $allow, true) ? $row['type'] : 'post';
							$cat  = isset($row['cat_id']) ? preg_replace('/[^0-9]/', '', (string)$row['cat_id']) : '';
							if ($type === 'cat' && $cat === '') $type = 'post';
							$rows[] = array(
								'on'     => !empty($row['on']) ? 1 : 0,
								'name'   => $name,
								'type'   => $type,
								'cat_id' => $cat,
								'sort'   => absint($row['sort'] ?? 0),
							);
						}
						return $rows;
					},
				)
			),
		));


		/* 首页轮播 */
				CSF::createSection(self::KEY, array(
			'parent' => 'mcp_home',
			'title'  => '首页轮播图与播放设置',
			'desc'   => '首页顶部轮播图内容，以及自动播放/圆点/高度比例（播放设置对首页和商城轮播都生效）。',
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
				array(
					'id'       => 'banner_options',
					'type'     => 'fieldset',
					'title'    => '轮播设置',
					'desc'     => '首页/商城轮播的播放行为',
					'default'  => array('autoplay'=>1,'dots'=>1),
					'fields'   => array(
						array('id'=>'autoplay','type'=>'switcher','title'=>'自动播放（4 秒）','default'=>1,'text_on'=>'开','text_off'=>'关'),
						array('id'=>'dots','type'=>'switcher','title'=>'显示圆点指示','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'ratio','type'=>'radio','title'=>'轮播高度比例','desc'=>'首页/商城轮播图宽高比','options'=>array('2.2'=>'默认 2.2:1','16:9'=>'16:9','4:3'=>'4:3','3:1'=>'3:1'),'default'=>'2.2'),
					),
					'sanitize' => function ($v) {
						$in = is_array($v) ? $v : array();
						$ratio = isset($in['ratio']) ? (string)$in['ratio'] : '2.2';
						return array(
							'autoplay' => !empty($in['autoplay']) ? 1 : 0,
							'dots'     => !empty($in['dots']) ? 1 : 0,
							'ratio'    => in_array($ratio, array('2.2','16:9','4:3','3:1'), true) ? $ratio : '2.2',
						);
					},
				)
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
				array(
					'id'       => 'shop_modules',
					'type'     => 'sortable',
					'title'    => '商城页模块顺序（DIY）',
					'desc'     => '拖动排序；关闭开关即隐藏该模块（搜索条 / 轮播图 / 金刚区 / 排序栏）',
					'fields'   => array(
						array('id' => 'search', 'type' => 'switcher', 'title' => '搜索条', 'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
						array('id' => 'banner', 'type' => 'switcher', 'title' => '轮播图', 'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
						array('id' => 'nav', 'type' => 'switcher', 'title' => '金刚区', 'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
						array('id' => 'sort', 'type' => 'switcher', 'title' => '排序栏', 'default' => 1, 'text_on' => '显示', 'text_off' => '隐藏'),
					),
					'default'  => array('search' => 1, 'banner' => 1, 'nav' => 1, 'sort' => 1),
				),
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

		/* 商品卡片字段（DIY） */
				CSF::createSection(self::KEY, array(
			'parent' => 'mcp_shop',
			'title'  => '商城列表与商品卡片（带演示图）',
			'desc'   => '决定商城列表是几列、封面比例、卡片上显示哪些字段。',
			'fields' => array(
				array(
					'id'       => 'shop_columns',
					'type'     => 'radio',
					'title'    => '商城列表列数',
					'desc'     => '双列瀑布流（小红书式）或单列大图',
					'options'  => array(2 => '双列瀑布流', 1 => '单列大图'),
					'default'  => 2,
					'sanitize' => function ($v) { return ((int)$v === 1) ? 1 : 2; },
				),
				array(
					'type' => 'content',
					'content' => '<div style="display:flex;gap:14px;flex-wrap:wrap;align-items:flex-start"><figure style="margin:0;flex:1 1 170px;min-width:170px;max-width:230px"><img src="' . esc_url(MCP_URL . 'assets/admin/preview/shop-columns-2.png') . '" alt="双列商品卡" style="display:block;width:100%;border:1px solid #e2e5ea;border-radius:8px" /><figcaption style="margin-top:6px;font-size:12px;line-height:1.55;color:#4a4f58"><b style="color:#16181c">双列商品卡</b><br>两列并排，适合 SKU 多、图片规整的商品。</figcaption></figure><figure style="margin:0;flex:1 1 170px;min-width:170px;max-width:230px"><img src="' . esc_url(MCP_URL . 'assets/admin/preview/shop-columns-1.png') . '" alt="单列商品卡" style="display:block;width:100%;border:1px solid #e2e5ea;border-radius:8px" /><figcaption style="margin-top:6px;font-size:12px;line-height:1.55;color:#4a4f58"><b style="color:#16181c">单列商品卡</b><br>一列大图，价格/标题/销量更清楚，适合客单价较高的商品。</figcaption></figure></div><p style="margin:10px 0 0;font-size:12px;line-height:1.6;color:#6e747c">列数影响商城首页和商品分类列表；商品详情页布局不受影响。</p>',
				),
				array(
					'id'       => 'shop_card_ratio',
					'type'     => 'radio',
					'title'    => '商品卡片封面比例',
					'desc'     => '自动（按商品 ID 派生错落比例），或强制统一比例',
					'options'  => array('auto' => '自动', '1x1' => '1:1 方形', '4x3' => '4:3', '16x9' => '16:9'),
					'default'  => 'auto',
					'sanitize' => function ($v) { return in_array($v, array('auto','1x1','4x3','16x9'), true) ? $v : 'auto'; },
				),
				array(
					'id'       => 'shop_card_fields',
					'type'     => 'fieldset',
					'title'    => '商品卡片显示字段',
					'desc'     => '控制商城列表商品卡片上显示哪些小字/角标',
					'default'  => array('sales'=>1,'category'=>1,'badge'=>1),
					'fields'   => array(
						array('id'=>'sales','type'=>'switcher','title'=>'已售/新品','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'category','type'=>'switcher','title'=>'商品分类','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'badge','type'=>'switcher','title'=>'售罄/仅剩角标','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
					),
					'sanitize' => function ($v) {
						$in = is_array($v) ? $v : array();
						$out = array();
						foreach (array('sales','category','badge') as $k) {
							$out[$k] = !empty($in[$k]) ? 1 : 0;
						}
						return $out;
					},
				)
			),
		));

		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_shop',
			'title'  => '商品详情页区块（DIY）',
			'desc'   => '控制商品详情页显示哪些区块：大图、原价、销量、库存、规格、图文详情、底部购买栏。',
			'fields' => array(
				array(
					'id'       => 'shop_detail_blocks',
					'type'     => 'fieldset',
					'title'    => '商品详情页区块（DIY）',
					'desc'     => '控制原生 App 商品详情页显示哪些区块',
					'default'  => array('gallery'=>1,'origin'=>1,'sales'=>1,'stock'=>1,'specs'=>1,'content'=>1,'buybar'=>1),
					'fields'   => array(
						array('id'=>'gallery','type'=>'switcher','title'=>'顶部大图轮播','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'origin','type'=>'switcher','title'=>'划线原价','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'sales','type'=>'switcher','title'=>'已买人数','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'stock','type'=>'switcher','title'=>'库存/售罄','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'specs','type'=>'switcher','title'=>'规格选择','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'content','type'=>'switcher','title'=>'图文详情','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'buybar','type'=>'switcher','title'=>'底部购买栏','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
					),
					'sanitize' => function ($v) {
						$in = is_array($v) ? $v : array();
						$out = array();
						foreach (array('gallery','origin','sales','stock','specs','content','buybar') as $k) {
							$out[$k] = !empty($in[$k]) ? 1 : 0;
						}
						return $out;
					},
				)
			),
		));


		/* 商城排序栏（DIY） */
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_shop',
			'title'  => '排序栏',
			'fields' => array(
				array(
					'id'       => 'shop_sorts',
					'type'     => 'fieldset',
					'title'    => '商城排序栏显示项',
					'desc'     => '勾选商城页排序栏要显示的项；全不选则不显示排序栏',
					'default'  => array('all'=>1,'date'=>1,'views'=>1,'sales_volume'=>1,'favorite_count'=>1,'score'=>1),
					'fields'   => array(
						array('id'=>'all','type'=>'switcher','title'=>'综合','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'date','type'=>'switcher','title'=>'最新','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'views','type'=>'switcher','title'=>'最热','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'sales_volume','type'=>'switcher','title'=>'销量','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'favorite_count','type'=>'switcher','title'=>'收藏','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
						array('id'=>'score','type'=>'switcher','title'=>'评分','default'=>1,'text_on'=>'显示','text_off'=>'隐藏'),
					),
					'sanitize' => function ($v) {
						$in = is_array($v) ? $v : array();
						$out = array();
						foreach (array('all','date','views','sales_volume','favorite_count','score') as $k) {
							$out[$k] = !empty($in[$k]) ? 1 : 0;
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

	/**
	 * 消息页分类配置迁移（旧 4 类 → 新 8 类）。
	 * 旧:
	 *   posts(文章评论) → comment + favorite
	 *   like(赞和关注)   → praise + follow
	 *   system(系统)     → order + finance + notice
	 *   private          保持
	 * 迁移 message_tabs（fieldset）与 message_tab_order（sortable 的关联数组）两处 key。
	 */
	public static function migrate_message_tabs() {
		if (get_option('mcp_message_tabs_migrated_v2')) return;
		$o = get_option(self::KEY, array());
		if (!is_array($o)) $o = array();
		$all = array('comment','praise','follow','favorite','order','finance','notice','private');
		$map = array(
			'posts'   => array('comment', 'favorite'),
			'like'    => array('praise', 'follow'),
			'system'  => array('order', 'finance', 'notice'),
			'private' => array('private'),
		);
		$oldKeys = array('posts','like','system');
		$changed = false;

		/* message_tabs: 旧 fieldset 保存为 ['posts'=>1,...]；有旧 key 就重建为 8 个新 key */
		if (!empty($o['message_tabs']) && is_array($o['message_tabs'])) {
			$src = $o['message_tabs'];
			$hasOld = false;
			foreach ($oldKeys as $k) if (array_key_exists($k, $src)) { $hasOld = true; break; }
			if ($hasOld) {
				$out = array();
				foreach ($all as $k) $out[$k] = 1;
				foreach ($map as $old => $targets) {
					if (array_key_exists($old, $src)) {
						$val = !empty($src[$old]) ? 1 : 0;
						foreach ($targets as $t) $out[$t] = $val;
					}
				}
				$o['message_tabs'] = $out;
				$changed = true;
			}
		}

		/* message_tab_order: 旧 sortable 保存为 ['posts'=>1,'like'=>1,...]（或 key 列表） */
		if (!empty($o['message_tab_order']) && is_array($o['message_tab_order'])) {
			$src = $o['message_tab_order'];
			$isList = true;
			foreach (array_keys($src) as $k) { if (!is_int($k)) { $isList = false; break; } }
			$entries = array();
			if ($isList) {
				foreach ($src as $v) if (is_string($v) && $v !== '') $entries[] = array($v, 1);
			} else {
				foreach ($src as $k => $v) if (is_string($k)) $entries[] = array($k, !empty($v) ? 1 : 0);
			}
			$out = array();
			foreach ($entries as $pair) {
				$k = $pair[0]; $v = $pair[1];
				if (isset($map[$k])) {
					foreach ($map[$k] as $t) if (!isset($out[$t])) $out[$t] = $v;
				} elseif (in_array($k, $all, true)) {
					if (!isset($out[$k])) $out[$k] = $v;
				}
			}
			foreach ($all as $k) if (!isset($out[$k])) $out[$k] = 1;
			$o['message_tab_order'] = $out;
			$changed = true;
		}

		if ($changed) update_option(self::KEY, $o);
		update_option('mcp_message_tabs_migrated_v2', 1);
	}

	/**
	 * 迁移：App 卡片风格默认值从 flat 改为 border（一次性，带版本标记）。
	 * 只把已保存的 flat 改为 border，shadow 不动，不碰其它设置；app_preset 预设值本身在 mcp_app_presets() 已改。
	 */
	public static function migrate_card_style_border() {
		if (get_option('mcp_card_style_migrated_border_v1')) return;
		$o = get_option(self::KEY, array());
		if (!is_array($o)) $o = array();
		$changed = false;
		if (isset($o['app_card_style']) && $o['app_card_style'] === 'flat') {
			$o['app_card_style'] = 'border';
			$changed = true;
		}
		if ($changed) update_option(self::KEY, $o);
		update_option('mcp_card_style_migrated_border_v1', 1);
	}

	/**
	 * 迁移：商城页模块「金刚区(nav) / 排序栏(sort)」旧站点遗留关闭（一次性，带版本标记）。
	 *
	 * 背景：网页版商城页无条件渲染金刚区与排序栏（assets/app/js/mcm.js:2243 / 3224），
	 * 原生 App 按 shop_modules 开关显示；线上站点 nav 与 sort 两个键同时是关闭状态，
	 * 导致真机商城比网页少金刚区与排序/筛选行。
	 *
	 * 触发条件全部由 mcp_shop_modules_legacy_nav_sort_fix() 判定（见 includes/functions.php）：
	 * nav 与 sort 同时硬关闭 + search/banner 仍开启 + 站点配置了金刚区内容与排序项。
	 * 只改 shop_modules 的 nav/sort 两个键，其它设置不动；
	 * 回滚：删除 option mcp_shop_modules_nav_sort_migrated_v1 并把 shop_modules 的 nav/sort 改回 0。
	 */
	public static function migrate_shop_modules_legacy_nav_sort() {
		if (get_option('mcp_shop_modules_nav_sort_migrated_v1')) return;
		$o = get_option(self::KEY, array());
		if (!is_array($o)) $o = array();
		$res = function_exists('mcp_shop_modules_legacy_nav_sort_fix')
			? mcp_shop_modules_legacy_nav_sort_fix(
				isset($o['shop_modules']) ? $o['shop_modules'] : null,
				isset($o['shop_nav']) ? $o['shop_nav'] : null,
				isset($o['shop_sorts']) ? $o['shop_sorts'] : null
			)
			: array('changed' => false, 'modules' => array());
		if (!empty($res['changed'])) {
			$o['shop_modules'] = $res['modules'];
			update_option(self::KEY, $o);
		}
		/* 清 get_circles 配置缓存：升级后立刻用新逻辑重算 payload（transient 本身 10 分钟过期，
		   这里主动清掉，避免升级后 10 分钟内仍下发旧值）。 */
		if (class_exists('MCP_Ajax')) MCP_Ajax::flush_circles_cache();
		update_option('mcp_shop_modules_nav_sort_migrated_v1', 1);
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
