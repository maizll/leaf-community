<?php
/** 前端注入：仅移动端输出 SPA 容器；数据全部走 admin-ajax（wp_ajax_mobile_community_* 接口） */
if (!defined('ABSPATH')) exit;

class MCP_Frontend {
	public static function init() {
		/* 已移除对前台页面的全局注入（wp_enqueue_scripts / wp_footer）。
		   旧行为会在每个移动端页面注入 mcp-panel.css/js + 浮动 Tab 栏 + 发布按钮，
		   会改变站点正常页面结构与视觉，与「不影响主站运行」相冲突。
		   现在只保留 ?mcp_app=1 的独立入口，其余页面插件完全不介入。 */
		add_action('template_redirect', array(__CLASS__, 'app_shell'), 1);
	}

	/** 内置占位图（data URI，无任何外部依赖） */
	public static function placeholder_data_uri() {
		return 'data:image/svg+xml;charset=utf-8,' . rawurlencode(
			'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 400 300"><rect width="400" height="300" fill="#f2f3f5"/><g fill="none" stroke="#c9ccd4" stroke-width="8" stroke-linecap="round"><rect x="120" y="90" width="160" height="120" rx="12"/><circle cx="160" cy="130" r="14"/><path d="M130 196l50-44 34 30 26-22 30 36"/></g></svg>'
		);
	}

	public static function assets() {
		if (!self::should_output()) return;
		wp_enqueue_style('mcp-panel', MCP_URL . 'assets/css/mcp-panel.css', array(), MCP_VER);
		// 零依赖 vanilla JS，不声明任何依赖（不含 jQuery），不与子比脚本冲突
		wp_enqueue_script('mcp-panel', MCP_URL . 'assets/js/mcp-panel.js', array(), MCP_VER, true);
		wp_localize_script('mcp-panel', 'MCP_BOOT', array(
			'ajax'        => self::api_base(), // ★ 接口地址唯一出口：JS 只读这一个变量
			'nonce'       => wp_create_nonce('mcp_front'),
			'debug'       => (bool)mcp_get_opt('debug'),
			'placeholder' => mcp_get_opt('placeholder') ?: self::placeholder_data_uri(),
			'ver'         => MCP_VER,
		));
	}

	/**
	 * 接口地址统一管理（只改一处即可切换后端）：
	 *  - local  （默认）：本站 admin-ajax.php，插件和后端同站部署
	 *  - proxy  ：固定代理路径 /mcp-api/admin-ajax.php，真实后端由 Nginx 转发配置决定；
	 *             换后端只改 Nginx，前端/插件/后端代码全不动，且天然无跨域问题
	 *  - custom ：后台填完整地址（后端独立域名/IP，需后端允许 CORS）
	 */
	public static function api_base() {
		$mode = mcp_get_opt('api_mode');
		if ($mode === 'proxy')  return home_url('/mcp-api/admin-ajax.php');   // 固定代理路径，不写死后端
		if ($mode === 'custom') return esc_url_raw(mcp_get_opt('api_base'));  // 自定义完整地址
		return esc_url_raw(admin_url('admin-ajax.php'));                      // 默认本站
	}

	public static function should_output() {
		// App 内打开的站内页（mcp_clean=1）保持纯净：不输出面板壳，避免覆盖/回跳
		if (isset($_GET['mcp_clean'])) return false;
		$o = mcp_get_opt();
		if (!$o['enabled']) return false;
		if ($o['desktop_hide'] && !wp_is_mobile()) return false;
		if (is_admin() || wp_doing_ajax()) return false;
		return true;
	}

	public static function shell() {
		if (!self::should_output()) return;
		?>
<div id="mcp-app" class="mcp-app" aria-hidden="true">
	<div class="mcp-view" id="mcp-view"></div>
	<button class="mcp-fab" id="mcp-fab" type="button" aria-label="发布" hidden><?php echo MCP_Icons::get('plus'); ?></button>
	<nav class="mcp-tabbar" id="mcp-tabbar" aria-label="底部导航"></nav>
</div>
<div id="mcp-sheet" class="mcp-sheet" hidden>
	<div class="mcp-sheet-mask" id="mcp-sheet-mask"></div>
	<div class="mcp-sheet-body" id="mcp-sheet-body"></div>
</div>
		<?php
	}

	/** App 在线模式：?mcp_app=1 站点同源承载「落叶社区」独立 SPA。
	 *  WebView 加载本页后，页面内 fetch admin-ajax.php 属同源请求，自动携带登录 Cookie，
	 *  私聊/我的等登录态接口直接可用；旧版 nopriv nonce 闸门已移除（只读接口公开访问，
	 *  nonce 对无会话的 App 本地壳没有意义，写入类操作仍走子比自身 nonce）。 */
	/**
	 * 从子比主题读取外观变量，转换成 App 的 --mcm-* 变量。
	 * 与子比 inc/functions/zib-head.php 的 --theme-color / --main-radius 同源，
	 * 保证 App 与网站视觉一致，插件不再单独维护配色。
	 */
	public static function theme_vars_css() {
		$css = '';
		// 主色：优先自定义皮肤，其次默认
		$color = '';
		if (function_exists('_pz')) {
			$custom = (string)_pz('theme_skin_custom');
			if ($custom) $color = ltrim($custom, '#');
		}
		if (!$color) $color = 'f04494';   // 子比默认色
		if (preg_match('/^[0-9a-fA-F]{6}$/', $color)) {
			$css .= '--mcm-brand:#' . $color . ';';
			$css .= '--mcm-brand-press:#' . $color . ';';
		}
		// 圆角
		$radius = function_exists('_pz') ? (int)_pz('theme_main_radius', 8) : 8;
		if ($radius > 0) {
			$css .= '--mcm-r-xs:' . max(2, (int)round($radius * 0.4)) . 'px;';
			$css .= '--mcm-r-sm:' . max(4, (int)round($radius * 0.7)) . 'px;';
			$css .= '--mcm-r-md:' . $radius . 'px;';
			$css .= '--mcm-r-lg:' . (int)round($radius * 1.2) . 'px;';
			$css .= '--mcm-r-xl:' . (int)round($radius * 1.5) . 'px;';
		}
		/* 必须包在选择器里：裸的 --var:value; 是无效 CSS，浏览器会整条丢弃，
		   导致「改了子比主题颜色，App 没跟着变」。作用域与 mcm-tokens.css 一致。 */
		return $css === '' ? '' : '.mcm-app{' . $css . '}';
	}

	/** 模块开关：options 里没有这个键 = 用户没配过 = 默认开启 */
	private static function mod_state(array $o, $key) {
		if (!array_key_exists($key, $o)) return 1;
		return empty($o[$key]) ? 0 : 1;
	}

	public static function app_shell() {
		/* 只认 mcp_app=1：避免 URL 上误带该参数（?mcp_app=0）时覆盖正常页面 */
		if (!isset($_GET['mcp_app']) || (string)$_GET['mcp_app'] !== '1') return;
		if (is_admin() || wp_doing_ajax() || wp_doing_cron() || (defined('REST_REQUEST') && REST_REQUEST)) return;
		// 注意：App 入口不受面板 enabled 开关影响，保证 App 永远可用
		$file = MCP_DIR . 'assets/app/index.html';
		if (!is_readable($file)) return;
		$html = (string)file_get_contents($file);
		$base = MCP_URL . 'assets/app/';
		// 资源路径归一：把相对路径换成插件目录，并把版本参数统一为当前版本（避免 ?v=A?v=B 叠加）
		$assets = array(
			'css/mcm-tokens.min.css',
			'css/mcm.min.css',
			'css/mcm.css',
			'js/mcm-icons.js',
			'js/mcm.min.js',
			'js/mcm.js',
		);
		foreach ($assets as $rel) {
			$html = preg_replace(
				'#' . preg_quote($rel, '#') . '(\?v=[^"\']*)?#',
				$base . $rel . '?v=' . MCP_VER,
				$html
			);
		}
		// 注入构建号：幂等（已存在则不重复注入）
		if (strpos($html, 'window.MCM_BUILD=') === false) {
			$html = str_replace('<script src="' . $base . 'js/mcm-icons.js', '<script>window.MCM_BUILD="' . MCP_VER . '";</script><script src="' . $base . 'js/mcm-icons.js', $html);
		}
		// 注入写操作 nonce：SPA 对 评论/发帖 等写接口自动携带（服务端 verify_write_nonce 校验）
		/* 首屏配置直接内联进 HTML：省掉一次 get_circles 请求（线上要 3-5 秒）。
		   前端启动时若发现 window.MCM_BOOT_CFG 有值，就不再等接口即可渲染底栏与首屏。 */
		$bootCfg = '';
		/* 从子比主题取配色与圆角，与上面生成 CSS 变量的口径一致 */
		$themeBrand = '#f04494';
		if (function_exists('_pz')) {
			$c = ltrim((string)_pz('theme_skin_custom'), '#');
			if (preg_match('/^[0-9a-fA-F]{6}$/', $c)) $themeBrand = '#' . $c;
		}
		$themeRadius = function_exists('_pz') ? (int)_pz('theme_main_radius', 8) : 8;
		if (class_exists('MCP_Ajax')) {
			try {
				$o = mcp_get_opt();
				$bootCfg = array(
					'channels' => MCP_Ajax::channels_payload($o),
					'gap'      => intval($o['gap'] ?? 10),
					'lazy'     => (bool)($o['lazy'] ?? 1),
					'per_page' => intval($o['per_page'] ?? 10),
					'homeTabsOn'  => (bool)($o['home_tabs'] ?? 1),
					'pullRefresh' => (bool)($o['pull_refresh'] ?? 1),
					'shopNav'  => MCP_Ajax::shop_nav_payload($o),
					'shopSlides' => ($o['shop_banner_on'] ?? 1) ? MCP_Ajax::shop_slides_payload($o) : array(),
					'profileTpl' => mcp_get_opt('profile_tpl') ?: 'immersive',
					/* 外观 / DIY：
					   配色、圆角、明暗全部取自子比主题（网站与 App 必须同一套视觉），
					   插件只补充子比没有的品牌名与信息密度。 */
					'theme' => array(
						'brandName' => (string)($o['brand_name'] ?? '') ?: get_bloginfo('name'),
						'brand'     => $themeBrand,
						'radius'    => $themeRadius,
						'density'   => (string)($o['density'] ?? '') ?: 'normal',
						/* 列表布局 / 封面比例在未授权时回落到默认值 —— 只是用不上高级布局，
						   不影响内容展示本身。 */
						'layout'    => ((string)($o['list_layout'] ?? '') ?: 'waterfall'),
						'coverRatio' => ((string)($o['cover_ratio'] ?? '') ?: 'auto'),
					),
					/* 功能模块开关：前端据此决定是否渲染入口。
					   注意「未配置 = 开启」：老用户升级上来 options 里没有这些键，
					   用 !empty() 会统统判成 0，一升级所有功能入口集体消失。
					   用 array_key_exists 判断「是否显式关闭」才对。 */
					'mods' => array(
						'attachment' => self::mod_state($o, 'mod_attachment'),
						'score'      => self::mod_state($o, 'mod_score'),
						'report'     => self::mod_state($o, 'mod_report'),
						'toc'        => self::mod_state($o, 'mod_toc'),
						'drafts'     => self::mod_state($o, 'mod_drafts'),
						'blacklist'  => self::mod_state($o, 'mod_blacklist'),
						/* 分享长图是付费能力：开关开着也还要有授权 */
						'poster'     => self::mod_state($o, 'mod_poster'),
					),
					/* 客户基础信息：关于页、版权、联系方式等，全部来自后台配置 */
					'org' => array(
						'name'       => (string)($o['org_name'] ?? '') ?: get_bloginfo('name'),
						'company'    => (string)($o['org_company'] ?? ''),
						'contact'    => (string)($o['org_contact'] ?? ''),
						'privacyUrl' => (string)($o['org_privacy_url'] ?? ''),
						'copyright'  => (string)($o['org_copyright'] ?? '') ?: ('© ' . date('Y') . ' ' . get_bloginfo('name')),
						'icp'        => (string)($o['org_icp'] ?? ''),
					),
					'isLogin'  => is_user_logged_in(),
				);
			} catch (Exception $e) { $bootCfg = ''; }
		}
		$inject = '<script>window.MCM_NONCE=' . json_encode(wp_create_nonce('mcp_write')) . ';';
		if ($bootCfg) $inject .= 'window.MCM_BOOT_CFG=' . wp_json_encode($bootCfg) . ';';
		$inject .= '</script>';
		$html = str_replace('</head>', $inject . '</head>', $html);
		/* 维护模式：直接输出维护页（App 内所有页面都被挡住，网站不受影响） */
		$opts = mcp_get_opt();
		if (!empty($opts['maintain_on'])) {
			$txt = !empty($opts['maintain_text']) ? $opts['maintain_text'] : '系统维护中，请稍后再来';
			nocache_headers();
			header('Content-Type: text/html; charset=utf-8');
			header('Cache-Control: no-cache');
			echo '<!doctype html><html lang="zh-CN"><head><meta charset="utf-8">'
				. '<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">'
				. '<title>维护中</title><style>'
				. 'html,body{height:100%;margin:0}body{display:flex;align-items:center;justify-content:center;'
				. 'background:#f7f8fa;font-family:-apple-system,"PingFang SC",sans-serif;padding:24px;box-sizing:border-box}'
				. '.box{text-align:center;max-width:420px}.icon{font-size:44px;line-height:1;margin-bottom:16px}'
				. 'h1{font-size:19px;color:#16181c;margin:0 0 10px;font-weight:600}'
				. 'p{font-size:15px;color:#6e747c;line-height:1.7;margin:0;white-space:pre-wrap}'
				. '</style></head><body><div class="box"><div class="icon">🛠</div><h1>维护中</h1><p>'
				. esc_html($txt) . '</p></div></body></html>';
			exit;
		}

		/* 外观跟随子比主题：主色/圆角/深色模式直接读主题配置，插件不另存一套 */
		$themeCss = self::theme_vars_css();
		if ($themeCss !== '') {
			$html = str_replace('</head>', '<style id="mcm-theme-vars">' . $themeCss . '</style></head>', $html);
		}
		nocache_headers();
		header('Content-Type: text/html; charset=utf-8');
		header('Cache-Control: no-cache');
		echo $html;
		exit;
	}
}

