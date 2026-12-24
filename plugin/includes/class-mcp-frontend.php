<?php
/** 前端注入：仅移动端输出 SPA 容器；数据全部走 admin-ajax（wp_ajax_mobile_community_* 接口） */
if (!defined('ABSPATH')) exit;

class MCP_Frontend {
	/**
	 * 本请求内 MCP_Ajax::boot_config() 的实际调用次数（可测）。
	 * v3.92.29：修复同一请求内 boot_config 被调两次（:169 首屏配置 + :97 品牌色）。
	 * 现在首屏配置算好后由 theme_vars_css($bootCfg) 复用 → 全请求只算一次 → 计数应为 1。
	 *
	 * 计数语义：**仅本进程/本请求**有效（PHP 每请求新进程，计数随请求重置）。
	 * 不要把 boot_config() 的结果跨请求缓存 —— account_capabilities 与当前登录用户有关，
	 * 跨请求复用会把 A 用户的能力对象串给 B 用户；同请求内缓存则安全（用户不会中途变）。
	 */
	public static $boot_cfg_calls = 0;

	/**
	 * 取 boot 配置（统一入口 + 调用计数）。
	 *
	 * 这里刻意**不做 static 缓存**：boot_config() 的输入不只来自插件选项 ——
	 * brand 还取决于子比主题的 theme_skin_custom（_pz），而 _pz 不在 mcp_get_opt() 里，
	 * 按选项指纹做键会漏掉主题色变化 → 缓存到过期配置（后台改主题色后 H5 仍显示旧色）。
	 * 请求内重复计算的问题改由「调用方复用已算好的 $bootCfg」解决（app_shell 即如此），
	 * 既拿到一次计算的收益，又不引入过期缓存。
	 *
	 * @return array 空数组表示不可用。
	 */
	public static function boot_cfg($opt = null) {
		if (!class_exists('MCP_Ajax') || !method_exists('MCP_Ajax', 'boot_config')) return array();
		try {
			self::$boot_cfg_calls++;
			$cfg = MCP_Ajax::boot_config($opt === null ? mcp_get_opt() : $opt);
		} catch (Exception $e) {
			return array();
		}
		return is_array($cfg) ? $cfg : array();
	}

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
	 * 有效品牌色（唯一来源，与原生 App / get_circles 完全同源）。
	 *
	 * 口径说明（v3.92.28 修复）：
	 *  旧实现在这里另写了一套判定 —— 读子比 theme_skin_custom，为空回退硬编码 f04494，
	 *  并同时注入 --mcm-brand 与 --mcm-brand-press。结果是同一份配置出现三层品牌色来源：
	 *    ① assets/app/css/mcm-tokens.css 的 .mcm-app{--mcm-brand:#e35d6a}
	 *    ② 本方法注入的 .mcm-app{--mcm-brand:#f04494 或主题色}
	 *    ③ assets/app/js/mcm.js 的 applyBrandVars()（写到 .mcm-app 元素 inline，优先级最高）
	 *  后台「App 品牌色」app_brand_color（缺省 #FF2442）与「跟随子比主题主色」
	 *  app_follow_theme_brand 对本层完全无效 → H5 与原生 App 走两套解释。
	 *
	 * 现在直接取 MCP_Ajax::boot_config()['theme']['brand']（get_circles 用的就是它，见
	 * includes/ajax/trait-ajax-system.php:353 → :799），不再另写一套判定：
	 *  follow=1 且主题色有效 → 主题色；否则 → app_brand_color；都没配 → #FF2442。
	 *
	 * @param array|null $cfg 已算好的 boot 配置（app_shell 已算过一次）。
	 *   传 null 时才自行调用 MCP_Ajax::boot_config()。
	 *
	 * 性能（v3.92.29 修复）：boot_config() 内含 channels_payload / shop_nav_payload /
	 *   shop_slides_payload / mcp_app_tokens / account_capabilities，无任何缓存，
	 *   同一请求内算两次 = 这些 payload 全部重复计算一遍（account_capabilities 还要再读一次
	 *   当前用户权限）。改为把 app_shell() 已算好的 $bootCfg 传进来，全请求只算一次。
	 */
	public static function effective_brand_color($cfg = null) {
		if ($cfg === null) {
			$cfg = self::boot_cfg();
			if (!$cfg) return '';
		}
		$b = (string)(($cfg['theme']['brand'] ?? ''));
		return preg_match('/^#[0-9a-fA-F]{6}$/', $b) ? strtoupper($b) : '';
	}

	/**
	 * 从子比主题读取外观变量，转换成 App 的 --mcm-* 变量。
	 * 与子比 inc/functions/zib-head.php 的 --theme-color / --main-radius 同源，
	 * 保证 App 与网站视觉一致，插件不再单独维护配色。
	 *
	 * @param array|null $cfg 已算好的 boot 配置（app_shell 已算过一次）；为 null 时自行取。
	 */
	public static function theme_vars_css($cfg = null) {
		$css = '';
		/* 主色：与 get_circles 的 theme.brand 同源（有效品牌色），不再回退子比硬编码粉色。
		   保持「改了子比主题颜色，App 跟着变」的能力：跟随开关打开时 boot_config 返回主题色。 */
		$color = self::effective_brand_color($cfg);
		if ($color === '') $color = '#FF2442';   // 兜底与原生 App 一致（不再是 f04494）
		$css .= '--mcm-brand:' . $color . ';';
		/* press / soft / vivid 三个派生档一律由 CSS 用 color-mix() 从 --mcm-brand 派生，
		   本层不再注入，避免第三层遮蔽再次出现（前端 css/mcm-tokens.css 已按此实现）。 */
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
		/* 首屏配置由 MCP_Ajax::boot_config() 统一生成，与 get_circles 接口共用同一份实现 */
		$bootCfg = self::boot_cfg();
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

		/* 外观跟随子比主题：主色/圆角/深色模式直接读主题配置，插件不另存一套。
		   传入已算好的 $bootCfg：品牌色与首屏配置同源，且避免同请求内重复计算
		   boot_config()（v3.92.29 性能修复）。 */
		$themeCss = self::theme_vars_css($bootCfg);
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

