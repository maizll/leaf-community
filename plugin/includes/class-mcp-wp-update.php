<?php
/**
 * 标准 WordPress 插件更新集成
 *
 * 遵循 WordPress 官方机制（不是自制一套）：
 *   1. 插件头声明 `Update URI:`（WP 5.5+ 官方字段）
 *   2. `pre_set_site_transient_update_plugins` 注入更新信息 → 后台「插件」列表直接显示「有新版本」
 *   3. `plugins_api` 提供「查看版本详情」弹窗数据
 *   4. `upgrader_process_complete` 升级后清理缓存
 *
 * 关键点：下载 + 解压 + 替换文件全部由 WordPress 的 Plugin_Upgrader 完成，
 * 本类只负责「告诉 WordPress 有新版本、包在哪」。这样不会再出现自制解包的各种问题。
 */
if (!defined('ABSPATH')) exit;

class MCP_WP_Update {

	/** 远程清单缓存 key */
	const CACHE = 'mcp_remote_info';
	/** 缓存时长（秒）：避免每次后台请求都联网。
	   原来 900（15 分钟）太长，新版本发布后后台要等很久才提示，改成 300。 */
	const TTL = 300;

	public static function init() {
		add_filter('pre_set_site_transient_update_plugins', array(__CLASS__, 'inject_update'));
		add_filter('plugins_api', array(__CLASS__, 'plugin_info'), 20, 3);
		/* 主动提醒：后台任意页面顶部显示更新提示，不用进插件页检测 */
		add_action('admin_notices', array(__CLASS__, 'notice_update'));
		/* 菜单红点：后台左侧菜单「插件」旁显示数字角标 */
		add_action('admin_menu', array(__CLASS__, 'menu_badge'), 999);
		/* 主动同步更新状态：不等 WordPress 自己检查（默认 12 小时一次），
		   否则新版本发布后后台一直显示「已是最新」，点更新也没用。 */
		add_action('admin_init', array(__CLASS__, 'sync_transient'));
		add_action('upgrader_process_complete', array(__CLASS__, 'after_upgrade'), 10, 2);
	}

	/* ------------------------------------------------------------------ 远程清单 */

	/** 官方清单地址（GitHub Release 固定资产，永不缓存） */
	private static function manifest_urls() {
		$base = 'https://github.com/' . mcp_update_repo() . '/releases/latest/download/';
		$list = array(
			$base . 'update.json',
			'https://ghproxy.net/' . $base . 'update.json',
			'https://gh-proxy.com/' . $base . 'update.json',
			'https://ghfast.top/' . $base . 'update.json',
		);
		$custom = trim((string)get_option('mcp_update_url'));
		if ($custom) array_unshift($list, $custom);
		return $list;
	}

	/** 拉取远程清单（带缓存；失败返回空数组，绝不阻塞后台） */
	public static function remote($force = false) {
		if (!$force) {
			$c = get_transient(self::CACHE);
			if (is_array($c)) return $c;
		}
		$best = array();
		foreach (self::manifest_urls() as $url) {
			$r = wp_remote_get($url, array(
				/* 单个镜像 3 秒超时：4 个镜像最坏 12 秒，比原来 20 秒好；
				   国内访问 GitHub 经常超时，超时太久会导致「永远检测不到更新」 */
				'timeout'     => 3,
				'redirection' => 2,
				'headers'     => array('Cache-Control' => 'no-cache'),
				'user-agent'  => 'WordPress/' . get_bloginfo('version') . '; ' . home_url(),
			));
			if (is_wp_error($r) || wp_remote_retrieve_response_code($r) !== 200) continue;
			$d = json_decode(wp_remote_retrieve_body($r), true);
			if (!is_array($d) || empty($d['plugin']['version'])) continue;
			// 多源取最高版本（防止某个镜像缓存旧清单）
			if (empty($best) || version_compare($d['plugin']['version'], $best['plugin']['version'], '>')) {
				$best = $d;
			}
		}
		if ($best) {
			set_transient(self::CACHE, $best, self::TTL);
		}
		return $best;
	}

	/**
	 * 插件包来源解析（按「越靠前越不依赖外网」排序）。
	 *
	 * 【为什么要多源】站点服务器取不到 GitHub（实测 download 接口 502），
	 * 只盯着 GitHub 就永远升级不了。这里给三条路，管理员不用改代码：
	 *   ① 站点本地离线包：uploads/mcp-package/ 里有 zip 就直接用本站 URL —— 零外网
	 *   ② 后台选项 mcp_package_base：自建/镜像站前缀（CDN、OSS、私有镜像都行）
	 *   ③ GitHub Release：默认兜底（保留原行为）
	 *
	 * @param string $version 目标版本号
	 * @return array{url:string,via:string}
	 */
	public static function package_source($version) {
		$version = (string)$version;
		$up      = function_exists('wp_upload_dir') ? wp_upload_dir() : array();
		$baseDir = isset($up['basedir']) ? rtrim((string)$up['basedir'], '/') : '';
		$baseUrl = isset($up['baseurl']) ? rtrim((string)$up['baseurl'], '/') : '';
		if ($baseDir !== '' && $baseUrl !== '') {
			$dir = $baseDir . '/mcp-package';
			/* 先认带版本号的包（不会被下一次误覆盖），再认不带版本号的固定名 */
			foreach (array('mobile-community-panel-v' . $version . '.zip', 'mobile-community-panel.zip') as $name) {
				$file = $dir . '/' . $name;
				if (is_readable($file) && (int)@filesize($file) > 1024) {
					return array(
						'url' => $baseUrl . '/mcp-package/' . $name,
						'via' => '站点本地离线包 uploads/mcp-package/',
					);
				}
			}
		}
		$custom = trim((string)get_option('mcp_package_base'));
		if ($custom !== '') {
			return array(
				'url' => rtrim($custom, '/') . '/mobile-community-panel-v' . $version . '.zip',
				'via' => '自定义源（后台选项 mcp_package_base）',
			);
		}
		return array(
			'url' => 'https://github.com/' . mcp_update_repo() . '/releases/download/v' . $version . '/mobile-community-panel.zip',
			'via' => 'GitHub Release',
		);
	}

	/** 插件包下载地址（带版本号，不可变地址；来源见 package_source()） */
	private static function package_url($version) {
		$src = self::package_source($version);
		return $src['url'];
	}

	/* ------------------------------------------------------------------ 1. 注入更新 */

	/** 本地记录的「已知最新版」，远程拉不到时用它兜底提示 */
	const SEEN = 'mcp_update_seen';

	/**
	 * 后台全局提示条：检测到新版本就在所有后台页面顶部提示。
	 * 【为什么需要】只在「插件」列表页显示更新，用户不点进去就永远看不到；
	 * 而且原来还得手动点「检查更新」再跳转，体验割裂。
	 */
	public static function notice_update() {
		if (!current_user_can('update_plugins')) return;
		$v = self::pending_version();
		if (!$v) return;
		$local = defined('MCP_VER') ? MCP_VER : '0';
		$updateUrl = wp_nonce_url(
			admin_url('update.php?action=upgrade-plugin&plugin=' . urlencode(defined('MCP_BASENAME') ? MCP_BASENAME : '')),
			'upgrade-plugin_' . (defined('MCP_BASENAME') ? MCP_BASENAME : '')
		);
		echo '<div class="notice notice-warning" style="display:flex;align-items:center;gap:12px;padding:12px 14px">'
			. '<span style="font-size:20px;line-height:1">🎉</span>'
			. '<div style="flex:1">'
			. '<b>移动端社区面板有新版本 ' . esc_html($v) . '</b>'
			. '（当前 ' . esc_html($local) . '）'
			. '<div style="color:#646970;margin-top:2px">更新后 App 端会同步获得新功能，建议尽快升级。</div>'
			. '</div>'
			. '<a class="button button-primary" href="' . esc_url($updateUrl) . '">立即更新</a>'
			. '<a class="button" href="' . esc_url(admin_url('plugins.php')) . '">去插件页</a>'
			. '</div>';
	}

	/** 左侧菜单「插件」加数字角标 */
	public static function menu_badge() {
		if (!current_user_can('update_plugins')) return;
		if (!self::pending_version()) return;
		global $menu;
		foreach ((array)$menu as $k => $m) {
			if (isset($m[2]) && $m[2] === 'plugins.php') {
				$menu[$k][0] .= ' <span class="update-plugins count-1"><span class="plugin-count">1</span></span>';
				break;
			}
		}
	}

	/**
	 * 返回「待更新的版本号」，没有则返回空串。
	 * 顺序：远程清单 → 本地记录的上次检测结果（远程拉不到时仍能提示）。
	 */
	private static function pending_version() {
		$local = defined('MCP_VER') ? MCP_VER : '0';
		$info  = self::remote();
		$remote = !empty($info['plugin']['version']) ? (string)$info['plugin']['version'] : '';
		if ($remote) {
			/* 记下见过的最新版，作为网络失败时的兜底 */
			if (version_compare($remote, (string)get_option(self::SEEN, '0'), '>')) {
				update_option(self::SEEN, $remote, false);
			}
		} else {
			$remote = (string)get_option(self::SEEN, '');
		}
		if (!$remote) return '';
		return version_compare($remote, $local, '>') ? $remote : '';
	}

	/**
	 * 主动把「有没有新版本」写进 WordPress 的 update_plugins transient。
	 *
	 * 【为什么必须这么做】
	 * pre_set_site_transient_update_plugins 只在 WordPress【自己检查更新】时触发，
	 * 而它默认 12 小时才查一次。也就是说新版本发布后：
	 *   · 后台插件页仍然显示「已是最新」（读的是旧 transient）
	 *   · 点「立即更新」也升级不了（Plugin_Upgrader 从 transient 读 package，
	 *     没有 response 项就会告诉你「已是最新」）
	 * 用户必须先手动点一次「检查更新」才恢复正常 —— 这就是被反馈的问题。
	 *
	 * 这里在每次进后台时同步一次（远程清单有 300 秒缓存，不会频繁联网）。
	 */
	public static function sync_transient() {
		if (!current_user_can('update_plugins')) return;
		/* 60 秒节流：避免每次进后台都跑一遍（remote() 自带 300 秒缓存，
		   但没有缓存时首次会联网，最多 12 秒，不能每次都等它） */
		$last = (int)get_option('mcp_sync_last', 0);
		if (time() - $last < 60) return;
		update_option('mcp_sync_last', time(), false);

		$file   = defined('MCP_BASENAME') ? MCP_BASENAME : plugin_basename(MCP_FILE);
		$local  = defined('MCP_VER') ? MCP_VER : '0';
		$remote = self::pending_version();

		$t = get_site_transient('update_plugins');
		if (!is_object($t)) {
			$t = new stdClass();
			$t->last_checked = time();
			$t->checked      = array();
			$t->response     = array();
			$t->no_update    = array();
			$t->translations = array();
		}
		if (!isset($t->checked) || !is_array($t->checked))     $t->checked = array();
		if (!isset($t->response) || !is_array($t->response))   $t->response = array();
		if (!isset($t->no_update) || !is_array($t->no_update)) $t->no_update = array();

		/* 让 WordPress 知道本地装的是哪个版本 */
		$t->checked[$file] = $local;

		if ($remote && version_compare($remote, $local, '>')) {
			$cur = isset($t->response[$file]->new_version) ? $t->response[$file]->new_version : '';
			if ($cur !== $remote) {
				$t->response[$file] = (object)array(
					'id'            => 'github.com/' . mcp_update_repo() . '',
					'slug'          => 'mobile-community-panel',
					'plugin'        => $file,
					'new_version'   => $remote,
					'url'           => 'https://github.com/' . mcp_update_repo() . '',
					'package'       => self::package_url($remote),
					'icons'         => array(),
					'banners'       => array(),
					'tested'        => get_bloginfo('version'),
					'requires'      => '5.5',
					'requires_php'  => '7.0',
					'compatibility' => new stdClass(),
				);
				unset($t->no_update[$file]);
				set_site_transient('update_plugins', $t);
			}
		} else {
			/* 已是最新：清掉可能残留的旧 response，避免一直显示「有更新」 */
			if (isset($t->response[$file])) {
				unset($t->response[$file]);
				$t->no_update[$file] = (object)array(
					'id'          => 'github.com/' . mcp_update_repo() . '',
					'slug'        => 'mobile-community-panel',
					'plugin'      => $file,
					'new_version' => $local,
					'url'         => 'https://github.com/' . mcp_update_repo() . '',
					'package'     => '',
				);
				set_site_transient('update_plugins', $t);
			}
		}
	}

	public static function inject_update($transient) {
		if (!is_object($transient)) return $transient;
		/* 不再要求 checked 非空 —— 全新站点或 transient 被清过时也要能注入，
		   否则 WordPress 自己那次检查会被直接跳过 */
		if (!isset($transient->checked) || !is_array($transient->checked)) $transient->checked = array();

		$info = self::remote();
		if (empty($info['plugin']['version'])) return $transient;

		$remote  = (string)$info['plugin']['version'];
		$local   = defined('MCP_VER') ? MCP_VER : '0';
		$file    = defined('MCP_BASENAME') ? MCP_BASENAME : plugin_basename(MCP_FILE);

		// 远程不比本地新 → 明确标记「无需更新」，避免 WordPress 误判
		if (!version_compare($remote, $local, '>')) {
			unset($transient->response[$file]);
			$transient->no_update[$file] = (object)array(
				'id'          => 'github.com/' . mcp_update_repo() . '',
				'slug'        => 'mobile-community-panel',
				'plugin'      => $file,
				'new_version' => $local,
				'url'         => 'https://github.com/' . mcp_update_repo() . '',
				'package'     => '',
			);
			return $transient;
		}

		$transient->response[$file] = (object)array(
			'id'            => 'github.com/' . mcp_update_repo() . '',
			'slug'          => 'mobile-community-panel',
			'plugin'        => $file,
			'new_version'   => $remote,
			'url'           => 'https://github.com/' . mcp_update_repo() . '',
			'package'       => self::package_url($remote),
			'icons'         => array(),
			'banners'       => array(),
			'tested'        => get_bloginfo('version'),
			'requires'      => '5.5',
			'requires_php'  => '7.0',
			'compatibility' => new stdClass(),
		);
		return $transient;
	}

	/* ------------------------------------------------------------------ 2. 版本详情弹窗 */

	public static function plugin_info($result, $action, $args) {
		if ($action !== 'plugin_information') return $result;
		if (empty($args->slug) || $args->slug !== 'mobile-community-panel') return $result;

		$info = self::remote();
		$ver  = !empty($info['plugin']['version']) ? $info['plugin']['version'] : (defined('MCP_VER') ? MCP_VER : '');
		/* 把「这次真正会用的下载地址」摊开显示：排查「更新失败」时不用再抓包猜 */
		$pkg  = self::package_source($ver);

		return (object)array(
			'name'          => '移动端社区面板',
			'slug'          => 'mobile-community-panel',
			'version'       => $ver,
			'author'        => '<a href="https://github.com/maizll">YG</a>',
			'homepage'      => 'https://github.com/' . mcp_update_repo() . '',
			'download_link' => $pkg['url'],
			'requires'      => '5.5',
			'requires_php'  => '7.0',
			'tested'        => get_bloginfo('version'),
			'last_updated'  => !empty($info['plugin']['updated']) ? $info['plugin']['updated'] : '',
			'sections'      => array(
				'description' => '<p>子比主题配套的移动端社区面板：H5 独立入口 <code>?mcp_app=1</code>，不介入站点正常页面。</p>'
					. '<p><b>本次实际使用的下载地址</b>（来源：' . esc_html($pkg['via']) . '）<br>'
					. '<code style="word-break:break-all">' . esc_html($pkg['url']) . '</code></p>'
					. '<p>想让升级完全不走外网：把 <code>mobile-community-panel-v' . esc_html($ver) . '.zip</code> 上传到 '
					. '<code>wp-content/uploads/mcp-package/</code>，这里就会自动变成站点本地地址。</p>',
				'changelog'   => '<pre style="white-space:pre-wrap">' . esc_html(!empty($info['plugin']['changelog']) ? $info['plugin']['changelog'] : '暂无更新日志') . '</pre>',
			),
		);
	}

	/* ------------------------------------------------------------------ 3. 升级后清理 */

	public static function after_upgrade($upgrader, $options) {
		if (!is_array($options) || ($options['action'] ?? '') !== 'update' || ($options['type'] ?? '') !== 'plugin') return;
		if (empty($options['plugins']) || !in_array(MCP_BASENAME, (array)$options['plugins'], true)) return;
		delete_transient(self::CACHE);
		delete_transient('mcp_probe_mirrors');
	}

	/* ------------------------------------------------------------------ 手动检查（给后台按钮用） */

	public static function check_now() {
		delete_transient(self::CACHE);
		delete_site_transient('update_plugins');   // 让 WordPress 立刻重新检查
		$info = self::remote(true);
		return array(
			'ok'      => !empty($info['plugin']['version']),
			'local'   => defined('MCP_VER') ? MCP_VER : '',
			'remote'  => !empty($info['plugin']['version']) ? $info['plugin']['version'] : '',
			'has_new' => !empty($info['plugin']['version']) && version_compare($info['plugin']['version'], MCP_VER, '>'),
		);
	}
}
