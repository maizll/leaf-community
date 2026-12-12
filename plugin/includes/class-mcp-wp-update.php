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
	/** 缓存时长（秒）：避免每次后台请求都联网 */
	const TTL = 900;

	public static function init() {
		add_filter('pre_set_site_transient_update_plugins', array(__CLASS__, 'inject_update'));
		add_filter('plugins_api', array(__CLASS__, 'plugin_info'), 20, 3);
		add_action('upgrader_process_complete', array(__CLASS__, 'after_upgrade'), 10, 2);
	}

	/* ------------------------------------------------------------------ 远程清单 */

	/** 官方清单地址（GitHub Release 固定资产，永不缓存） */
	private static function manifest_urls() {
		$base = 'https://github.com/maizll/leaf-community/releases/latest/download/';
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
				'timeout'     => 5,
				'redirection' => 3,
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

	/** 插件包下载地址（带版本号，不可变地址；同时给站点代理兜底） */
	private static function package_url($version) {
		$tag = 'v' . $version;
		return 'https://github.com/maizll/leaf-community/releases/download/' . $tag . '/mobile-community-panel.zip';
	}

	/* ------------------------------------------------------------------ 1. 注入更新 */

	public static function inject_update($transient) {
		if (!is_object($transient) || empty($transient->checked)) return $transient;

		$info = self::remote();
		if (empty($info['plugin']['version'])) return $transient;

		$remote  = (string)$info['plugin']['version'];
		$local   = defined('MCP_VER') ? MCP_VER : '0';
		$file    = defined('MCP_BASENAME') ? MCP_BASENAME : plugin_basename(MCP_FILE);

		// 远程不比本地新 → 明确标记「无需更新」，避免 WordPress 误判
		if (!version_compare($remote, $local, '>')) {
			unset($transient->response[$file]);
			$transient->no_update[$file] = (object)array(
				'id'          => 'github.com/maizll/leaf-community',
				'slug'        => 'mobile-community-panel',
				'plugin'      => $file,
				'new_version' => $local,
				'url'         => 'https://github.com/maizll/leaf-community',
				'package'     => '',
			);
			return $transient;
		}

		$transient->response[$file] = (object)array(
			'id'            => 'github.com/maizll/leaf-community',
			'slug'          => 'mobile-community-panel',
			'plugin'        => $file,
			'new_version'   => $remote,
			'url'           => 'https://github.com/maizll/leaf-community',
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

		return (object)array(
			'name'          => '移动端社区面板',
			'slug'          => 'mobile-community-panel',
			'version'       => $ver,
			'author'        => '<a href="https://github.com/maizll">YG</a>',
			'homepage'      => 'https://github.com/maizll/leaf-community',
			'download_link' => self::package_url($ver),
			'requires'      => '5.5',
			'requires_php'  => '7.0',
			'tested'        => get_bloginfo('version'),
			'last_updated'  => !empty($info['plugin']['updated']) ? $info['plugin']['updated'] : '',
			'sections'      => array(
				'description' => '<p>子比主题配套的移动端社区面板：H5 独立入口 <code>?mcp_app=1</code>，不介入站点正常页面。</p>',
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
