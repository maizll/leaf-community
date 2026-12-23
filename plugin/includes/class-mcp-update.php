<?php
/**
 * 移动端社区面板 - 在线更新（后台页 + App 版本查询）
 *
 * 更新源（update.json）结构：
 * { "plugin": {"version":"2.7.0","zip_url":"https://...","changelog":"..."},
 *   "apk":    {"versionCode":19,"versionName":"1.7.0","url":"https://...apk","changelog":"...","force":false} }
 *
 * 关键设计：
 *  1. 镜像链：jsDelivr(国内可达) → raw.githubusercontent → 后台自定义 → 站点本地文件
 *     —— 服务器在国内时直连 GitHub 常超时，镜像链保证可用
 *  2. 远程优先：App 检查更新读取「远程」update.json（带 5 分钟瞬态缓存），
 *     即使站点插件还是旧版，也能告知用户有新 APK（避免先有鸡还是先有蛋）
 *  3. 升级安装：逐个镜像尝试下载插件包，Plugin_Upgrader 自动安装
 */
if (!defined('ABSPATH')) exit;

class MCP_Update {

	/* ------------------------------------------------------------ 常量 */
	const OPT_URL   = 'mcp_update_url';        // 后台自定义更新源
	const CACHE_KEY = 'mcp_update_remote';     // 远程 update.json 缓存
	const CACHE_TTL = 300;                     // 5 分钟

	/**
	 * 插件内置 APK 的版本号（与 assets/app/update.json 的 apk.versionCode 必须一致）。
	 *
	 * 【换 APK 时必须同时做三件事，否则版本会错位】
	 *   1) 用新构建的 APK 覆盖 mobile-community-panel/assets/app/maizll-leaf-community.apk
	 *   2) 把本常量改成新 APK 的 versionCode
	 *   3) 同步 assets/app/update.json（以及站点/APK 内/仓库里的副本）的 apk.versionCode、versionName
	 * 只改其中一处会出现「update.json 说有新版、下载下来还是旧版」或反过来的死循环。
	 */
	const BUNDLED_APK_CODE = 325;              // 当前内置：5.0.199-native / versionCode 325（原生版）

	public static function init() {
		add_action('admin_menu', array(__CLASS__, 'menu'), 20);
		add_action('admin_post_mcp_update_check', array(__CLASS__, 'do_check'));
		add_action('admin_post_mcp_update_upgrade', array(__CLASS__, 'do_upgrade'));
		// 手动上传插件 zip：彻底绕开"远程不可达 → 显示已是最新 → 无法升级"的死锁
		add_action('admin_post_mcp_update_upload', array(__CLASS__, 'do_upload'));
		// APK 下载代理：手机从本站域名下载，不依赖 GitHub 是否可达
		add_action('wp_ajax_mobile_community_download_apk', array(__CLASS__, 'proxy_apk'));
		add_action('wp_ajax_nopriv_mobile_community_download_apk', array(__CLASS__, 'proxy_apk'));
		add_action('wp_ajax_mcp_admin_check', array(__CLASS__, 'ajax_check'));
		add_action('wp_ajax_mcp_admin_upgrade', array(__CLASS__, 'ajax_upgrade'));
		add_action('wp_ajax_mcp_admin_upload', array(__CLASS__, 'ajax_upload'));
		add_action('wp_ajax_mcp_admin_cache_flush', array(__CLASS__, 'ajax_cache_flush'));
		// 逐镜像探测（后台「更新源探测」折叠区，按需触发）
		add_action('wp_ajax_mcp_admin_probe', array(__CLASS__, 'ajax_probe'));
		// 本站更新仓库（uploads/mcp-package）：后台上传与清单维护
		add_action('wp_ajax_mcp_repo_upload_zip', array(__CLASS__, 'ajax_repo_upload_zip'));
		add_action('wp_ajax_mcp_repo_upload_apk', array(__CLASS__, 'ajax_repo_upload_apk'));
		add_action('wp_ajax_mcp_repo_save_manifest', array(__CLASS__, 'ajax_repo_save_manifest'));
		add_action('wp_ajax_mobile_community_check_update', array(__CLASS__, 'app_check'));
		add_action('wp_ajax_nopriv_mobile_community_check_update', array(__CLASS__, 'app_check'));
	}

	public static function menu() {
		// 父菜单跟随 CSF（mcp_options）；若 CSF 不可用则回退旧父级 mcp-panel
		// CSF 可用时，更新界面并进 CSF 的「维护 → 在线更新」分组，不再单独注册页面
		if (class_exists('CSF')) return;
		add_submenu_page('mcp-panel', '在线更新', '在线更新', 'manage_options', 'mcp-update', array(__CLASS__, 'page'));
	}

	/* ------------------------------------------------------------ 镜像链 */
	/** 候选更新源（按优先级） */
	public static function mirrors() {
		$custom = trim((string)get_option(self::OPT_URL));
		$list = array();
		if ($custom !== '') $list[] = $custom;
		$gh  = 'https://github.com/' . mcp_update_repo() . '/releases/latest/download/update.json';
		$raw = 'https://raw.githubusercontent.com/' . mcp_update_repo() . '/main/update.json';
		// ① Release 固定资产（每次发版自动指向最新，不吃 CDN 缓存）
		// ② 国内可达的 GitHub 代理（实测可用，优先于直连）
		$list[] = 'https://gh-proxy.com/' . $gh;
		$list[] = 'https://ghproxy.net/' . $gh;
		$list[] = 'https://ghfast.top/' . $gh;
		// ③ 直连 GitHub（境外服务器可用，国内常不通）
		$list[] = $gh;
		$list[] = $raw;
		// ④ jsDelivr 最后兜底：@main 被 CDN 缓存得很厉害（实测会返回旧版本），只在前面全失败时用
		$list[] = 'https://cdn.jsdelivr.net/gh/' . mcp_update_repo() . '@main/update.json';
		return array_values(array_unique($list));
	}

	/** 逐镜像探测（后台可见，解决"到底哪个源能用、返回什么版本"的黑箱） */
	/**
	 * 破 CDN 缓存：对会发生缓存的源加时间戳。
	 * 实测：GitHub 的 releases/latest/download 会被下载 CDN 缓存数分钟，
	 * 加 ?t= 可立即拿到新版（no-cache 请求头无效）。
	 */
	private static function bust_cache($url) {
		$need = array('cdn.jsdelivr.net', 'github.com', 'ghproxy', 'gh-proxy', 'ghfast', 'gitmirror');
		$hit = false;
		foreach ($need as $k) { if (strpos($url, $k) !== false) { $hit = true; break; } }
		if (!$hit) return $url;
		return $url . (strpos($url, '?') === false ? '?' : '&') . 't=' . time();
	}

	/** 带超时与 UA 的 GET（返回 body 或 WP_Error） */
	private static function http_get($url, $timeout = 10) {
		$r = wp_remote_get($url, array(
			'timeout'   => $timeout,
			'redirection' => 3,
			'user-agent' => 'Mozilla/5.0 (compatible; MCPanel-Updater/' . MCP_VER . ')',
			'sslverify' => false,
		));
		if (is_wp_error($r)) return $r;
		if (wp_remote_retrieve_response_code($r) !== 200) return new WP_Error('http', 'HTTP ' . wp_remote_retrieve_response_code($r));
		return wp_remote_retrieve_body($r);
	}

	/**
	 * 取得远程 update.json（带缓存）。
	 * 逐个镜像尝试；全部失败则回退本地 /app/update.json。
	 * @return array|null
	 */
	public static function remote_info($force = false) {
		if (!$force) {
			$c = get_transient(self::CACHE_KEY);
			if (is_array($c)) return $c;
		}
		/* 逐个镜像取回，取「最高版本」而非「第一个成功」——
		   任一镜像（尤其 GitHub 下载 CDN / jsDelivr）都可能短时缓存旧版本，
		   只信第一个会导致明明有新版本却判定为已是最新。 */
		$best = null;
		$bestVer = '';
		$bestCode = 0;
		$found = false;
		/* 总时间预算：App 端等超过几秒就会判定「网络异常」。
		   一旦拿到可用结果且预算将尽，立即停止后续镜像探测。 */
		$budget = 4.0;
		$t0 = microtime(true);
		foreach (self::mirrors() as $u) {
			$elapsed = microtime(true) - $t0;
			if ($found && $elapsed > $budget * 0.5) break;      // 有结果且已用一半预算 → 收工
			if ($elapsed > $budget) break;                       // 超预算 → 立刻返回已有结果
			$left = max(1, (int)ceil($budget - $elapsed));
			$body = self::http_get(self::bust_cache($u), min(5, $left));
			if (is_wp_error($body) || !is_string($body)) continue;
			$d = json_decode((string)$body, true);
			if (!is_array($d) || (!isset($d['plugin']) && !isset($d['apk']))) continue;
			$found = true;
			$ver = isset($d['plugin']['version']) ? (string)$d['plugin']['version'] : '';
			$code = isset($d['apk']['versionCode']) ? intval($d['apk']['versionCode']) : 0;
			if ($best === null
				|| ($ver !== '' && ($bestVer === '' || version_compare($ver, $bestVer, '>')))
				|| ($ver === $bestVer && $code > $bestCode)) {
				$d['_source'] = $u;
				$best = $d; $bestVer = $ver; $bestCode = $code;
			}
			// 已经拿到比本地新的版本就没必要继续探测
			if ($ver !== '' && version_compare($ver, MCP_VER, '>')) break;
		}
		if ($best) set_transient(self::CACHE_KEY, $best, self::CACHE_TTL);
		return $found ? $best : null;
	}

	/** 本地 update.json（插件自带/已发布到 /app/） */
	public static function local_info() {
		$paths = array(MCP_DIR . 'assets/app/update.json');
		foreach ($paths as $p) {
			if (is_readable($p)) {
				$d = json_decode((string)file_get_contents($p), true);
				if (is_array($d)) { $d['_source'] = '本地'; return $d; }
			}
		}
		return null;
	}

	/* ------------------------------------------------------------ 本站更新仓库 */

	/**
	 * 本站更新仓库目录（uploads/mcp-package）的路径与 URL。
	 * 站点自己当更新仓库：清单、插件 zip、APK 都放这里，全程不依赖 GitHub。
	 */
	public static function repo_paths() {
		$up      = function_exists('wp_upload_dir') ? wp_upload_dir() : array();
		$baseDir = isset($up['basedir']) ? rtrim((string)$up['basedir'], '/') : '';
		$baseUrl = isset($up['baseurl']) ? rtrim((string)$up['baseurl'], '/') : '';
		$dir     = $baseDir !== '' ? $baseDir . '/mcp-package' : '';
		return array(
			'dir'      => $dir,
			'url'      => $baseUrl !== '' ? $baseUrl . '/mcp-package' : '',
			'manifest' => $dir !== '' ? $dir . '/update.json' : '',
			'zip'      => $dir !== '' ? $dir . '/mobile-community-panel.zip' : '',
			'apk'      => $dir !== '' ? $dir . '/maizll-leaf-community.apk' : '',
		);
	}

	/** 读取本站仓库 update.json 原始内容（不联网、不改写 URL） */
	private static function repo_manifest_raw() {
		$p = self::repo_paths();
		if ($p['manifest'] === '' || !is_readable($p['manifest'])) return null;
		$raw = @file_get_contents($p['manifest']);
		if (!is_string($raw) || trim($raw) === '') return null;
		$d = json_decode($raw, true);
		if (!is_array($d)) return null;
		if (empty($d['plugin']) && empty($d['apk'])) return null;
		return $d;
	}

	/**
	 * 本站仓库清单（只读本地文件，绝不联网）。
	 * 下载地址在读取时动态改写成本站 URL，站点换域名/路径后清单不会失效。
	 * @return array|null
	 */
	public static function repo_info() {
		$d = self::repo_manifest_raw();
		if (!is_array($d)) return null;
		$p = self::repo_paths();
		$d['_source'] = '本站仓库';
		if ($p['url'] !== '') {
			if (isset($d['plugin']) && is_array($d['plugin'])) {
				$d['plugin']['zip_url'] = $p['url'] . '/mobile-community-panel.zip';
			}
			if (isset($d['apk']) && is_array($d['apk'])) {
				$d['apk']['url'] = $p['url'] . '/maizll-leaf-community.apk';
			}
		}
		return $d;
	}

	/** 仓库状态：供后台面板展示（三个必需文件是否就位、大小、修改时间） */
	public static function repo_status() {
		$p     = self::repo_paths();
		$rows  = array();
		$files = array(
			'update.json'                  => $p['manifest'],
			'mobile-community-panel.zip'   => $p['zip'],
			'maizll-leaf-community.apk'    => $p['apk'],
		);
		foreach ($files as $name => $file) {
			$exists = ($file !== '' && is_file($file));
			$rows[$name] = array(
				'name'   => $name,
				'exists' => $exists,
				'size'   => $exists ? size_format((int)@filesize($file)) : '—',
				'mtime'  => $exists ? date('Y-m-d H:i', (int)@filemtime($file)) : '—',
			);
		}
		$manifest = self::repo_info();
		return array(
			'paths'    => $p,
			'rows'     => $rows,
			'manifest' => $manifest,
			'active'   => is_array($manifest),
		);
	}

	/** 仓库内容变更后清掉远程缓存与更新检查节流，让后台立即重新读取本站清单 */
	private static function repo_flush_caches() {
		delete_transient(self::CACHE_KEY);
		delete_transient('mcp_remote_info');
		delete_site_transient('update_plugins');
		update_option('mcp_sync_last', 0, false);
	}

	/**
	 * 合并：本站仓库 → 远程镜像 → 插件自带，取新不取旧。
	 *
	 * ① 本站仓库（uploads/mcp-package/update.json）存在且合法 → 直接返回，
	 *    不发起任何远程请求，也不写入远程缓存（mcp_update_remote）。
	 *    本站仓库是运营者自己维护的权威来源，不再按「远程 5 分钟缓存」限制。
	 * ② 没有本站清单才走原来的远程镜像链（GitHub / jsDelivr / ghproxy 兜底）。
	 * ③ 远程与本地插件自带清单都有时按版本取较大者，防止镜像缓存旧版本。
	 */
	public static function merged_info($force = false) {
		$repo = self::repo_info();
		if (is_array($repo)) return $repo;

		$remote = self::remote_info($force);
		$local  = self::local_info();
		if (!$remote) return $local;
		if (!$local)  return $remote;

		$out = $remote;

		// 插件：version_compare 取较大者
		$rv = isset($remote['plugin']['version']) ? (string)$remote['plugin']['version'] : '';
		$lv = isset($local['plugin']['version'])  ? (string)$local['plugin']['version']  : '';
		if ($lv !== '' && ($rv === '' || version_compare($lv, $rv, '>'))) {
			$out['plugin'] = $local['plugin'];
			$out['_source'] = '本地（远程版本较旧）';
		}

		// APK：versionCode 取较大者
		$rc = isset($remote['apk']['versionCode']) ? intval($remote['apk']['versionCode']) : 0;
		$lc = isset($local['apk']['versionCode'])  ? intval($local['apk']['versionCode'])  : 0;
		if ($lc > $rc) {
			$out['apk'] = $local['apk'];
			$out['_source'] = '本地（远程版本较旧）';
		}

		// 补齐缺失字段
		foreach (array('plugin', 'apk') as $k) {
			if (!isset($out[$k]) && isset($local[$k])) $out[$k] = $local[$k];
		}
		return $out;
	}

	/* ------------------------------------------------------------ 后台页 */

	/**
	 * 离线包目录巡检（给后台面板显示「本地已有哪些包」）。
	 * 只读文件系统，不联网：服务器出口有问题时也能看出到底缺什么。
	 */
	private static function offline_report() {
		$up   = function_exists('wp_upload_dir') ? wp_upload_dir() : array();
		$base = isset($up['basedir']) ? rtrim((string)$up['basedir'], '/') : '';
		$url  = isset($up['baseurl']) ? rtrim((string)$up['baseurl'], '/') : '';
		$out  = array('basedir' => $base, 'baseurl' => $url, 'package' => array(), 'apk' => array());
		foreach (array('package' => 'mcp-package', 'apk' => 'mcp-apk') as $key => $rel) {
			$dir     = $base !== '' ? $base . '/' . $rel : '';
			$pattern = ($key === 'apk') ? '/*.apk' : '/*.zip';
			$list    = array();
			if ($dir !== '' && is_dir($dir)) {
				foreach ((array)glob($dir . $pattern) as $f) { $list[] = $f; }
				sort($list);
			}
			$rows = array();
			foreach ($list as $f) {
				$name = basename($f);
				$ver  = '';
				if (preg_match('#-v?([0-9]+\.[0-9]+\.[0-9]+)\.zip$#i', $name, $m)) $ver = 'v' . $m[1];
				elseif (preg_match('#^leaf-community-([0-9]+)\.apk$#i', $name, $m)) $ver = 'versionCode ' . $m[1];
				$rows[] = array(
					'name'  => $name,
					'ver'   => $ver,
					'size'  => size_format((int)@filesize($f)),
					'mtime' => date('Y-m-d H:i', (int)@filemtime($f)),
				);
			}
			$out[$key] = array('dir' => $dir, 'exists' => ($dir !== '' && is_dir($dir)), 'rows' => $rows);
		}
		return $out;
	}

	/** CSF 内嵌面板（不注册独立页面；不使用 form，避免嵌在 CSF form 内） */
	public static function render_panel() {
		if (!current_user_can('manage_options')) return '';
		$info   = self::merged_info(false);
		$plugin = isset($info['plugin']) ? $info['plugin'] : array('version' => '', 'changelog' => '');
		$apk    = isset($info['apk']) ? $info['apk'] : array('versionCode' => 0, 'versionName' => '');
		$onDisk = self::plugin_version_on_disk();
		$local  = $onDisk ?: MCP_VER;
		$remote = !empty($plugin['version']) ? (string)$plugin['version'] : '';
		$hasNew = (bool)($remote && version_compare($remote, $local, '>'));
		$reach  = !empty($remote);
		$off       = self::offline_report();
		$bundleRel = 'assets/app/maizll-leaf-community.apk';
		$hasBundle = is_readable(MCP_DIR . $bundleRel);
		$repo      = self::repo_status();
		$repoInfo  = $repo['manifest'];
		$repoSrc   = isset($info['_source']) ? (string)$info['_source'] : '不可达';
		$repoPaths = $repo['paths'];
		$repoVer   = ($repoInfo && isset($repoInfo['plugin']['version'])) ? (string)$repoInfo['plugin']['version'] : '';
		$repoCode  = ($repoInfo && isset($repoInfo['apk']['versionCode'])) ? intval($repoInfo['apk']['versionCode']) : 0;
		$repoApkName = ($repoInfo && isset($repoInfo['apk']['versionName'])) ? (string)$repoInfo['apk']['versionName'] : '';

		/* —— 展示层派生数据：纯计算，不新增任何网络请求 —— */
		$apkName  = isset($apk['versionName']) ? (string)$apk['versionName'] : '';
		$apkCode  = isset($apk['versionCode']) ? intval($apk['versionCode']) : 0;
		$apkLog   = isset($apk['changelog']) ? (string)$apk['changelog'] : '';
		$plugLog  = isset($plugin['changelog']) ? (string)$plugin['changelog'] : '';
		$proxyUrl = admin_url('admin-ajax.php?action=mobile_community_download_apk');
		$repoApkUrl = '';
		if ($repoPaths['url'] !== '' && !empty($repo['rows']['maizll-leaf-community.apk']['exists'])) {
			$repoApkUrl = $repoPaths['url'] . '/maizll-leaf-community.apk';
		}
		/* 更新源胶囊：本站仓库（绿）/ 远程镜像（蓝）/ 本地副本（黄）/ 不可达（红） */
		if ($repo['active']) {
			$srcKind = 'ok'; $srcLabel = '本站仓库';
		} elseif (!$reach) {
			$srcKind = 'bad'; $srcLabel = '不可达';
		} elseif (preg_match('#^https?://#i', $repoSrc)) {
			$srcKind = 'info'; $srcLabel = '远程镜像';
		} else {
			$srcKind = 'warn'; $srcLabel = '本地副本';
		}
		$sumState  = !$reach ? '不可达' : ($hasNew ? '有新版' : '已是最新');
		$customUrl = (string)get_option(self::OPT_URL);
		$pluginDir = defined('MCP_DIR') ? MCP_DIR : WP_PLUGIN_DIR . '/mobile-community-panel';
		$envChecks = array(
			array('插件目录', $pluginDir, is_dir($pluginDir)),
			array('插件目录可写（升级必需）', $pluginDir, is_writable($pluginDir)),
			array('站点根目录可写', ABSPATH, is_writable(ABSPATH)),
			array('ZipArchive 扩展（解包必需）', 'PHP 扩展', class_exists('ZipArchive')),
			array('临时目录可写', get_temp_dir(), is_writable(get_temp_dir())),
			array('上传大小上限', ini_get('upload_max_filesize') . ' / post_max_size ' . ini_get('post_max_size'), true),
		);

		ob_start(); ?>
		<style>
		/* ===== MCP 在线更新面板（作用域全部限定在 .mcp-upd 内，不污染 CSF） ===== */
		.mcp-upd{--mcp-fg:#1d2327;--mcp-fg2:#646970;--mcp-fg3:#8c8f94;--mcp-blue:#2271b1;--mcp-blue-d:#135e96;--mcp-bg:#f6f7f7;--mcp-line:#dcdcde;--mcp-ok:#007017;--mcp-ok-bg:#edfaef;--mcp-ok-line:#b8e6c1;--mcp-info:#0a4b78;--mcp-info-bg:#e5f5ff;--mcp-info-line:#bcdff7;--mcp-warn:#8a6d00;--mcp-warn-bg:#fcf9e8;--mcp-warn-line:#f0e3a8;--mcp-bad:#b32d2e;--mcp-bad-bg:#fcf0f1;--mcp-bad-line:#f3c3c4;--mcp-r:10px;max-width:1100px;margin:0;color:var(--mcp-fg);font-size:13px;line-height:1.6;-webkit-font-smoothing:antialiased}
		.mcp-upd *,.mcp-upd *::before,.mcp-upd *::after{box-sizing:border-box}
		.mcp-upd h2,.mcp-upd h3,.mcp-upd p{margin:0}
		.mcp-upd code{font-family:Menlo,Consolas,"Liberation Mono",monospace;font-size:12px;background:var(--mcp-bg);border:1px solid var(--mcp-line);border-radius:4px;padding:1px 5px;word-break:break-all}
		.mcp-upd .button{border-radius:6px;font-weight:500}
		.mcp-upd .button-primary{background:var(--mcp-blue);border-color:var(--mcp-blue)}
		.mcp-upd .button-primary:hover,.mcp-upd .button-primary:focus{background:var(--mcp-blue-d);border-color:var(--mcp-blue-d)}
		.mcp-upd .button[disabled]{opacity:.6;cursor:default}

		/* —— 顶部概览条 —— */
		.mcp-upd-top{background:#fff;border:1px solid var(--mcp-line);border-radius:var(--mcp-r);padding:16px 20px;margin:0 0 16px}
		.mcp-upd-top-row{display:flex;align-items:flex-start;justify-content:space-between;gap:16px;flex-wrap:wrap}
		.mcp-upd-top-main{min-width:260px;flex:1 1 380px}
		.mcp-upd-title{display:flex;align-items:center;gap:10px;flex-wrap:wrap;font-size:18px;font-weight:600;line-height:1.4;color:var(--mcp-fg)}
		.mcp-upd-summary{margin-top:6px!important;color:var(--mcp-fg2);font-variant-numeric:tabular-nums}
		.mcp-upd-summary b{color:var(--mcp-fg);font-weight:600}
		.mcp-upd-top-act{display:flex;align-items:center;gap:8px;flex-wrap:wrap}

		/* —— 状态胶囊 / 徽章 —— */
		.mcp-pill{display:inline-flex;align-items:center;gap:6px;height:24px;padding:0 10px;border-radius:999px;font-size:12px;font-weight:600;border:1px solid transparent;white-space:nowrap;line-height:1}
		.mcp-pill::before{content:"";width:6px;height:6px;border-radius:50%;background:currentColor;flex:0 0 6px}
		.mcp-pill-ok{color:var(--mcp-ok);background:var(--mcp-ok-bg);border-color:var(--mcp-ok-line)}
		.mcp-pill-info{color:var(--mcp-info);background:var(--mcp-info-bg);border-color:var(--mcp-info-line)}
		.mcp-pill-warn{color:var(--mcp-warn);background:var(--mcp-warn-bg);border-color:var(--mcp-warn-line)}
		.mcp-pill-bad{color:var(--mcp-bad);background:var(--mcp-bad-bg);border-color:var(--mcp-bad-line)}
		.mcp-tag{display:inline-block;font-size:12px;line-height:20px;padding:0 8px;border-radius:10px;background:#f0f0f1;color:#50575e;white-space:nowrap}
		.mcp-tag-ok{background:var(--mcp-ok-bg);color:var(--mcp-ok)}
		.mcp-tag-new{background:var(--mcp-info-bg);color:var(--mcp-info);font-weight:600}
		.mcp-tag-warn{background:var(--mcp-warn-bg);color:var(--mcp-warn)}

		/* —— 两张并排状态卡 —— */
		.mcp-upd-grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(320px,1fr));gap:16px;margin:0 0 16px}
		.mcp-upd-card{background:#fff;border:1px solid var(--mcp-line);border-radius:var(--mcp-r);padding:18px 20px;display:flex;flex-direction:column;gap:14px;min-width:0}
		.mcp-upd-card-h{display:flex;align-items:center;gap:8px;font-size:14px;font-weight:600;color:var(--mcp-fg)}
		.mcp-upd-card-h .dashicons{font-size:18px;width:18px;height:18px;color:var(--mcp-fg3)}
		.mcp-upd-card-h .mcp-pill{margin-left:auto}
		.mcp-upd-kv{display:grid;grid-template-columns:repeat(auto-fit,minmax(120px,1fr));gap:12px}
		.mcp-upd-kv-i{min-width:0}
		.mcp-upd-k{display:block;font-size:12px;color:var(--mcp-fg2);margin-bottom:2px}
		.mcp-upd-v{display:block;font-size:22px;font-weight:600;line-height:1.3;letter-spacing:-.01em;font-variant-numeric:tabular-nums;word-break:break-all}
		.mcp-upd-v small{font-size:12px;font-weight:400;color:var(--mcp-fg2);letter-spacing:0}
		.mcp-upd-card-f{display:flex;align-items:center;gap:8px;flex-wrap:wrap;margin-top:auto}
		.mcp-upd-hint{font-size:12.5px;color:var(--mcp-fg2);line-height:1.65}
		.mcp-upd-hint code{font-size:12px}

		/* —— changelog 折叠 —— */
		.mcp-upd-log{border:1px solid var(--mcp-line);border-radius:8px;background:var(--mcp-bg)}
		.mcp-upd-log>summary{cursor:pointer;padding:8px 12px;font-size:12.5px;color:var(--mcp-blue);list-style:none;display:flex;align-items:center;gap:6px}
		.mcp-upd-log>summary::-webkit-details-marker{display:none}
		.mcp-upd-log>summary::before{content:"\25B8";font-size:11px;color:var(--mcp-fg3)}
		.mcp-upd-log[open]>summary::before{content:"\25BE"}
		.mcp-upd-log>summary:hover{text-decoration:underline}
		.mcp-upd-log-b{padding:0 12px 10px;font-size:12.5px;color:var(--mcp-fg2);white-space:pre-wrap;word-break:break-word;max-height:160px;overflow:auto}

		/* —— 分区（本站更新仓库） —— */
		.mcp-upd-sec{background:#fff;border:1px solid var(--mcp-line);border-radius:var(--mcp-r);margin:0 0 16px;overflow:hidden}
		.mcp-upd-sec-h{display:flex;align-items:center;gap:10px;flex-wrap:wrap;padding:14px 20px;border-bottom:1px solid var(--mcp-line)}
		.mcp-upd-sec-h h3{display:flex;align-items:center;gap:8px;font-size:14px;font-weight:600;color:var(--mcp-fg);margin:0}
		.mcp-upd-sec-h .dashicons{font-size:18px;width:18px;height:18px;color:var(--mcp-fg3)}
		.mcp-upd-sec-note{margin-left:auto}
		.mcp-upd-sec-b{padding:16px 20px 20px}
		.mcp-upd-sub{font-size:12px;font-weight:600;color:var(--mcp-fg2);letter-spacing:.04em;margin:0 0 8px}
		.mcp-upd-sec-b>.mcp-upd-sub:not(:first-child){margin-top:18px}
		.mcp-upd-paths{display:grid;grid-template-columns:repeat(auto-fit,minmax(260px,1fr));gap:8px;margin-bottom:16px}
		.mcp-upd-path{background:var(--mcp-bg);border:1px solid var(--mcp-line);border-radius:8px;padding:8px 12px;min-width:0}
		.mcp-upd-path>span{display:block;font-size:11.5px;color:var(--mcp-fg2);margin-bottom:2px}
		.mcp-upd-path code{background:#fff}

		/* —— 文件状态表 —— */
		.mcp-upd-tablewrap{border:1px solid var(--mcp-line);border-radius:8px;overflow:auto}
		.mcp-upd-table{width:100%;border-collapse:collapse;font-size:13px;background:#fff}
		.mcp-upd-table th{text-align:left;font-weight:600;font-size:12px;color:var(--mcp-fg2);background:var(--mcp-bg);padding:9px 14px;border-bottom:1px solid var(--mcp-line);white-space:nowrap}
		.mcp-upd-table td{padding:10px 14px;border-bottom:1px solid #f0f0f1;vertical-align:middle;font-variant-numeric:tabular-nums}
		.mcp-upd-table tbody tr:last-child td{border-bottom:0}
		.mcp-upd-table .mcp-fn{font-family:Menlo,Consolas,"Liberation Mono",monospace;font-size:12.5px;word-break:break-all}
		.mcp-upd-table .mcp-num{white-space:nowrap;color:var(--mcp-fg2)}

		/* —— 上传槽 —— */
		.mcp-upd-slots{display:grid;grid-template-columns:repeat(auto-fit,minmax(300px,1fr));gap:12px}
		.mcp-upd-slot{border:1px dashed #c3c4c7;border-radius:var(--mcp-r);padding:14px 16px;background:#fff;display:flex;flex-direction:column;gap:10px;min-width:0}
		.mcp-upd-slot-h{display:flex;align-items:center;gap:8px;font-weight:600}
		.mcp-upd-slot-h .dashicons{font-size:18px;width:18px;height:18px;color:var(--mcp-fg3)}
		.mcp-upd-slot-row{display:flex;align-items:center;gap:8px;flex-wrap:wrap;margin-top:auto}
		.mcp-upd input[type=file]{font-size:12.5px;max-width:100%}

		/* —— 版本与 changelog 表单 —— */
		.mcp-upd-form{display:grid;grid-template-columns:repeat(auto-fit,minmax(300px,1fr));gap:16px}
		.mcp-upd-fset{border:1px solid var(--mcp-line);border-radius:var(--mcp-r);padding:14px 16px;min-width:0}
		.mcp-upd-fset-h{display:flex;align-items:center;gap:8px;font-weight:600;margin-bottom:12px}
		.mcp-upd-fset-h .dashicons{font-size:18px;width:18px;height:18px;color:var(--mcp-fg3)}
		.mcp-upd-f{margin-bottom:12px;min-width:0}
		.mcp-upd-f:last-child{margin-bottom:0}
		.mcp-upd-f>label{display:block;font-size:12.5px;font-weight:500;color:var(--mcp-fg);margin-bottom:4px}
		.mcp-upd-f input[type=text],.mcp-upd-f input[type=number],.mcp-upd-f input[type=url],.mcp-upd-f textarea{display:block;width:100%;max-width:100%;border:1px solid #8c8f94;border-radius:6px;padding:6px 10px;font-size:13px;line-height:1.5;background:#fff;color:var(--mcp-fg);box-shadow:none}
		.mcp-upd-f textarea{min-height:64px;resize:vertical}
		.mcp-upd-f input:focus,.mcp-upd-f textarea:focus{border-color:var(--mcp-blue);box-shadow:0 0 0 2px rgba(34,113,177,.18);outline:0}
		.mcp-upd-f .mcp-upd-hint{margin-top:4px}
		.mcp-upd-inline{display:flex;gap:10px;flex-wrap:wrap}
		.mcp-upd-inline>.mcp-upd-f{flex:1 1 130px;min-width:0}

		/* —— 操作行 / 消息 —— */
		.mcp-upd-actions{display:flex;align-items:center;gap:10px;flex-wrap:wrap}
		.mcp-upd-msg{font-size:13px;line-height:20px}
		.mcp-upd-top>.mcp-upd-msg{display:block;margin-top:8px}
		.mcp-upd-top>.mcp-upd-msg:empty{display:none}
		.mcp-upd-upload{display:flex;align-items:center;gap:10px;flex-wrap:wrap;margin:12px 0 8px}

		/* —— 次要信息折叠 —— */
		.mcp-upd-more{display:grid;gap:8px}
		.mcp-upd-more>details{border:1px solid var(--mcp-line);border-radius:var(--mcp-r);background:#fff;overflow:hidden}
		.mcp-upd-more>details>summary{cursor:pointer;padding:12px 20px;font-size:13px;font-weight:600;color:var(--mcp-fg);display:flex;align-items:center;gap:8px;list-style:none}
		.mcp-upd-more>details>summary::-webkit-details-marker{display:none}
		.mcp-upd-more>details>summary::before{content:"\25B8";font-size:11px;color:var(--mcp-fg3)}
		.mcp-upd-more>details[open]>summary::before{content:"\25BE"}
		.mcp-upd-more>details>summary .dashicons{font-size:18px;width:18px;height:18px;color:var(--mcp-fg3)}
		.mcp-upd-more>details>summary .mcp-upd-hint{font-weight:400;margin-left:auto;text-align:right}
		.mcp-upd-more-b{padding:14px 20px 18px;border-top:1px solid #f0f0f1}
		.mcp-upd-off-row{display:flex;align-items:flex-start;gap:10px;flex-wrap:wrap;padding:10px 0;border-top:1px solid #f0f0f1}
		.mcp-upd-off-row:first-child{border-top:0;padding-top:0}
		.mcp-upd-off-path{flex:1 1 100%;font-size:12px;color:var(--mcp-fg2);line-height:1.7}
		.mcp-upd-off-path b{color:var(--mcp-fg);font-weight:600}
		.mcp-upd-chips{display:flex;gap:6px;flex-wrap:wrap}
		@media (max-width:782px){
			.mcp-upd-top{padding:14px 16px}
			.mcp-upd-sec-h,.mcp-upd-sec-b,.mcp-upd-more-b{padding-left:16px;padding-right:16px}
			.mcp-upd-more>details>summary{padding-left:16px;padding-right:16px}
			.mcp-upd-more>details>summary .mcp-upd-hint{display:none}
		}
		</style>
		<div class="mcp-upd" id="mcpUpdPanel">

			<!-- ① 顶部概览条 -->
			<div class="mcp-upd-top">
				<div class="mcp-upd-top-row">
					<div class="mcp-upd-top-main">
						<h2 class="mcp-upd-title">在线更新<span class="mcp-pill mcp-pill-<?php echo esc_attr($srcKind); ?>" title="<?php echo esc_attr($repoSrc); ?>">更新源：<?php echo esc_html($srcLabel); ?></span></h2>
						<p class="mcp-upd-summary">
							当前插件 <b>v<?php echo esc_html($local); ?></b> ・
							最新 <b><?php echo $reach ? 'v' . esc_html($remote) : '—'; ?></b>（<?php echo esc_html($sumState); ?>） ・
							安卓客户端 <b><?php echo esc_html($apkName !== '' ? $apkName : '—'); ?></b>（versionCode <?php echo $apkCode > 0 ? intval($apkCode) : '—'; ?>）
						</p>
					</div>
					<div class="mcp-upd-top-act">
						<button type="button" class="button" id="mcpUpdCheck">重新检查</button>
						<?php if ($hasNew): ?>
							<button type="button" class="button button-primary" id="mcpUpdUpgradeTop" data-mcp-upgrade="1">更新到 v<?php echo esc_html($remote); ?></button>
						<?php else: ?>
							<button type="button" class="button" disabled>已是最新</button>
						<?php endif; ?>
					</div>
				</div>
				<span class="mcp-upd-msg" id="mcpUpdMsg"></span>
			</div>

			<!-- ② 两张并排状态卡 -->
			<div class="mcp-upd-grid">
				<div class="mcp-upd-card">
					<h3 class="mcp-upd-card-h">
						<span class="dashicons dashicons-admin-plugins"></span>插件后端
						<?php if (!$reach): ?>
							<span class="mcp-pill mcp-pill-bad">不可达</span>
						<?php elseif ($hasNew): ?>
							<span class="mcp-pill mcp-pill-info">可升级</span>
						<?php else: ?>
							<span class="mcp-pill mcp-pill-ok">已是最新</span>
						<?php endif; ?>
					</h3>
					<div class="mcp-upd-kv">
						<div class="mcp-upd-kv-i"><span class="mcp-upd-k">当前版本</span><span class="mcp-upd-v">v<?php echo esc_html($local); ?></span></div>
						<div class="mcp-upd-kv-i"><span class="mcp-upd-k">最新版本</span><span class="mcp-upd-v"><?php echo $reach ? 'v' . esc_html($remote) : '—'; ?></span></div>
					</div>
					<?php if ($plugLog !== ''): ?>
						<details class="mcp-upd-log"><summary>更新日志</summary><div class="mcp-upd-log-b"><?php echo esc_html($plugLog); ?></div></details>
					<?php endif; ?>
					<?php if (!$reach): ?>
						<p class="mcp-upd-hint">服务器无法访问更新源（GitHub 及其镜像均不可达）。可在下方「离线包与兜底升级」里手动上传 zip 升级，或在「本站更新仓库」上传新包。</p>
					<?php elseif ($hasNew): ?>
						<p class="mcp-upd-hint">「一键升级」会下载 v<?php echo esc_html($remote); ?> 并覆盖当前插件目录；也可以去插件页由 WordPress 完成更新。</p>
					<?php else: ?>
						<p class="mcp-upd-hint">当前已是最新版本，无需操作。</p>
					<?php endif; ?>
					<div class="mcp-upd-card-f">
						<?php if ($hasNew): ?>
							<button type="button" class="button button-primary" id="mcpUpdUpgrade" data-mcp-upgrade="1">一键升级到 v<?php echo esc_html($remote); ?></button>
						<?php endif; ?>
						<a class="button" href="<?php echo esc_url(admin_url('plugins.php')); ?>">去插件页</a>
					</div>
				</div>

				<div class="mcp-upd-card">
					<h3 class="mcp-upd-card-h">
						<span class="dashicons dashicons-smartphone"></span>安卓客户端
						<span class="mcp-pill mcp-pill-info">App 内自动更新</span>
					</h3>
					<div class="mcp-upd-kv">
						<div class="mcp-upd-kv-i"><span class="mcp-upd-k">versionName</span><span class="mcp-upd-v"><?php echo esc_html($apkName !== '' ? $apkName : '—'); ?></span></div>
						<div class="mcp-upd-kv-i"><span class="mcp-upd-k">versionCode</span><span class="mcp-upd-v"><?php echo $apkCode > 0 ? intval($apkCode) : '—'; ?></span></div>
					</div>
					<?php if ($apkLog !== ''): ?>
						<details class="mcp-upd-log"><summary>更新日志</summary><div class="mcp-upd-log-b"><?php echo esc_html($apkLog); ?></div></details>
					<?php endif; ?>
					<p class="mcp-upd-hint">客户端在 App 内「我的 → 检查更新」中自动下载安装，无需人工干预。下方链接可直接下载当前 APK。</p>
					<div class="mcp-upd-card-f">
						<a class="button" href="<?php echo esc_url($proxyUrl); ?>" target="_blank" rel="noopener">下载 APK</a>
						<?php if ($repoApkUrl !== ''): ?>
							<a class="button" href="<?php echo esc_url($repoApkUrl); ?>" target="_blank" rel="noopener">仓库直链</a>
						<?php endif; ?>
					</div>
				</div>
			</div>

			<!-- ③ 本站更新仓库 -->
			<div class="mcp-upd-sec" id="mcpRepoCard">
				<div class="mcp-upd-sec-h">
					<h3><span class="dashicons dashicons-archive"></span>本站更新仓库</h3>
					<?php if ($repo['active']): ?>
						<span class="mcp-pill mcp-pill-ok">已启用</span>
					<?php else: ?>
						<span class="mcp-pill mcp-pill-warn">未启用 · 回退远程源</span>
					<?php endif; ?>
					<?php if ($repoVer !== ''): ?><span class="mcp-tag mcp-tag-ok">清单插件 v<?php echo esc_html($repoVer); ?></span><?php endif; ?>
					<?php if ($repoCode > 0): ?><span class="mcp-tag mcp-tag-ok">清单 APK <?php echo esc_html($repoApkName ?: '—'); ?> / build <?php echo intval($repoCode); ?></span><?php endif; ?>
					<span class="mcp-upd-sec-note mcp-upd-hint">站点自己当更新源，不依赖 GitHub。</span>
				</div>
				<div class="mcp-upd-sec-b">
					<div class="mcp-upd-paths">
						<div class="mcp-upd-path"><span>仓库目录</span><code><?php echo esc_html($repoPaths['dir'] !== '' ? $repoPaths['dir'] : '（找不到 uploads 目录）'); ?></code></div>
						<div class="mcp-upd-path"><span>访问前缀</span><code><?php echo esc_html($repoPaths['url'] !== '' ? $repoPaths['url'] : '—'); ?></code></div>
					</div>
					<p class="mcp-upd-hint" style="margin-bottom:16px">清单与包都由站点自己提供。只要 <code>update.json</code> 存在且合法，App 检查更新与插件升级就<b>直接读本站文件，不再请求 GitHub</b>；清单里的下载地址读取时会自动改写为上面的访问前缀。</p>

					<div class="mcp-upd-sub">文件状态</div>
					<div class="mcp-upd-tablewrap">
						<table class="mcp-upd-table">
							<thead><tr><th>文件</th><th style="width:110px">状态</th><th style="width:110px">大小</th><th style="width:150px">修改时间</th></tr></thead>
							<tbody>
							<?php foreach ($repo['rows'] as $rr): ?>
								<tr>
									<td class="mcp-fn"><?php echo esc_html($rr['name']); ?></td>
									<td><span class="mcp-pill <?php echo $rr['exists'] ? 'mcp-pill-ok' : 'mcp-pill-bad'; ?>"><?php echo $rr['exists'] ? '已就位' : '缺失'; ?></span></td>
									<td class="mcp-num"><?php echo esc_html($rr['size']); ?></td>
									<td class="mcp-num"><?php echo esc_html($rr['mtime']); ?></td>
								</tr>
							<?php endforeach; ?>
							</tbody>
						</table>
					</div>

					<div class="mcp-upd-sub">上传安装包</div>
					<div class="mcp-upd-slots">
						<div class="mcp-upd-slot">
							<div class="mcp-upd-slot-h"><span class="dashicons dashicons-media-archive"></span>插件包 zip</div>
							<p class="mcp-upd-hint">保存为 <code>mcp-package/mobile-community-panel.zip</code>（zip 内需含 <code>mobile-community-panel/</code> 目录）。</p>
							<div class="mcp-upd-slot-row">
								<input type="file" id="mcpRepoZip" accept=".zip">
								<button type="button" class="button" id="mcpRepoUploadZip">上传 zip 到仓库</button>
							</div>
						</div>
						<div class="mcp-upd-slot">
							<div class="mcp-upd-slot-h"><span class="dashicons dashicons-smartphone"></span>安卓 APK</div>
							<p class="mcp-upd-hint">保存为 <code>mcp-package/maizll-leaf-community.apk</code>；下方填了 versionCode 时同时生成 <code>uploads/mcp-apk/leaf-community-&lt;code&gt;.apk</code> 缓存。</p>
							<div class="mcp-upd-slot-row">
								<input type="file" id="mcpRepoApkFile" accept=".apk">
								<button type="button" class="button" id="mcpRepoUploadApk">上传 APK 到仓库</button>
							</div>
						</div>
					</div>

					<div class="mcp-upd-sub">版本与更新日志（写入 update.json）</div>
					<div class="mcp-upd-form mcp-upd-repo-form">
						<div class="mcp-upd-fset">
							<div class="mcp-upd-fset-h"><span class="dashicons dashicons-admin-plugins"></span>插件后端</div>
							<div class="mcp-upd-f">
								<label for="mcpRepoPluginVer">插件 version</label>
								<input type="text" id="mcpRepoPluginVer" value="<?php echo esc_attr($repoVer !== '' ? $repoVer : $remote); ?>" placeholder="3.89.8">
								<p class="mcp-upd-hint">写入 update.json 的 <code>plugin.version</code>，需与 zip 里插件头版本一致。</p>
							</div>
							<div class="mcp-upd-f">
								<label for="mcpRepoPluginLog">插件 changelog</label>
								<textarea id="mcpRepoPluginLog" rows="3"><?php echo esc_textarea(($repoInfo && isset($repoInfo['plugin']['changelog'])) ? (string)$repoInfo['plugin']['changelog'] : $plugLog); ?></textarea>
							</div>
						</div>
						<div class="mcp-upd-fset">
							<div class="mcp-upd-fset-h"><span class="dashicons dashicons-smartphone"></span>安卓客户端</div>
							<div class="mcp-upd-inline">
								<div class="mcp-upd-f">
									<label for="mcpRepoApkCode">APK versionCode</label>
									<input type="number" min="1" id="mcpRepoApkCode" value="<?php echo esc_attr($repoCode > 0 ? $repoCode : ($apkCode > 0 ? $apkCode : '')); ?>" placeholder="130">
								</div>
								<div class="mcp-upd-f">
									<label for="mcpRepoApkName">APK versionName</label>
									<input type="text" id="mcpRepoApkName" value="<?php echo esc_attr($repoApkName !== '' ? $repoApkName : $apkName); ?>" placeholder="5.0.5-native">
								</div>
							</div>
							<div class="mcp-upd-f">
								<label for="mcpRepoApkLog">APK changelog</label>
								<textarea id="mcpRepoApkLog" rows="3"><?php echo esc_textarea(($repoInfo && isset($repoInfo['apk']['changelog'])) ? (string)$repoInfo['apk']['changelog'] : $apkLog); ?></textarea>
							</div>
						</div>
					</div>

					<div class="mcp-upd-actions" style="margin-top:18px">
						<button type="button" class="button button-primary" id="mcpRepoSave">保存并生成 update.json</button>
						<button type="button" class="button" id="mcpRepoRebuild">重建清单</button>
						<span class="mcp-upd-msg" id="mcpRepoMsg"></span>
					</div>
					<p class="mcp-upd-hint" style="margin-top:8px">先上传 zip / APK，填好版本与更新日志，再点「保存并生成 update.json」。全程只读写本站 uploads 目录。</p>
				</div>
			</div>

			<!-- ④ 次要信息（默认折叠） -->
			<div class="mcp-upd-more">

				<details class="mcp-upd-fallback" id="mcpUpdOffline">
					<summary><span class="dashicons dashicons-media-archive"></span>离线包与兜底升级<span class="mcp-upd-hint">内置 APK、uploads 目录、手动上传 zip，全程不访问外网</span></summary>
					<div class="mcp-upd-more-b">
						<div class="mcp-upd-off-row">
							<div class="mcp-upd-off-path"><b>内置 APK</b> <code><?php echo esc_html($bundleRel); ?></code></div>
							<div class="mcp-upd-chips">
								<?php if ($hasBundle): ?>
									<span class="mcp-pill mcp-pill-ok">已内置 · build <?php echo intval(self::BUNDLED_APK_CODE); ?></span>
								<?php else: ?>
									<span class="mcp-pill mcp-pill-bad">缺少 <?php echo esc_html($bundleRel); ?></span>
								<?php endif; ?>
							</div>
						</div>
						<div class="mcp-upd-off-row">
							<div class="mcp-upd-off-path"><b>手机下载地址</b> <code><?php echo esc_html($proxyUrl); ?></code><br>命中内置 APK 时，服务器<b>不会</b>访问 GitHub 或任何外部主机，直接从插件目录读出文件。</div>
						</div>
						<?php foreach (array('package' => '插件包目录 uploads/mcp-package/', 'apk' => 'APK 缓存目录 uploads/mcp-apk/') as $offKey => $offLabel): $d = $off[$offKey]; ?>
							<div class="mcp-upd-off-row">
								<div class="mcp-upd-off-path"><b><?php echo esc_html($offLabel); ?></b> <code><?php echo esc_html($d['dir'] !== '' ? $d['dir'] : '（找不到 uploads 目录）'); ?></code></div>
								<div class="mcp-upd-chips">
									<?php if (!empty($d['rows'])): ?>
										<?php foreach ($d['rows'] as $r): ?>
											<span class="mcp-tag mcp-tag-ok"><?php echo esc_html($r['name'] . ' · ' . ($r['ver'] !== '' ? $r['ver'] : '版本未知') . ' · ' . $r['size'] . ' · ' . $r['mtime']); ?></span>
										<?php endforeach; ?>
									<?php elseif (!empty($d['exists'])): ?>
										<span class="mcp-tag mcp-tag-warn">目录为空</span>
									<?php else: ?>
										<span class="mcp-tag mcp-tag-warn">目录不存在</span>
									<?php endif; ?>
								</div>
							</div>
						<?php endforeach; ?>
						<p class="mcp-upd-hint" style="margin-top:12px">
							离线放包（FTP/宝塔上传即可，无需联网）：插件包 <code>mobile-community-panel-v版本号.zip</code> 放进<b>插件包目录</b> → 后台升级直接改用本站地址，不再连 GitHub；APK 命名为 <code>leaf-community-&lt;versionCode&gt;.apk</code> 放进<b>APK 缓存目录</b> → 手机下载命中该文件。
						</p>
						<div class="mcp-upd-upload">
							<input type="file" id="mcpUpdFile" accept=".zip">
							<button type="button" class="button" id="mcpUpdUpload">上传并升级</button>
							<span class="mcp-upd-msg" id="mcpUpdUpMsg"></span>
						</div>
						<p class="mcp-upd-hint">
							这里上传的是<b>插件包 zip</b>（文件名如 <code>mobile-community-panel-v<?php echo esc_html($local); ?>.zip</code>），上传后立即解包覆盖当前插件目录，全程不访问外网。<br>
							也可以不走这里：用 SFTP/宝塔把同一个 zip 放进 <code><?php echo esc_html(!empty($off['package']['dir']) ? $off['package']['dir'] : 'wp-content/uploads/mcp-package/'); ?></code>，效果相同且打包体不占用上传大小限制。
						</p>
					</div>
				</details>

				<details id="mcpUpdProbeBox">
					<summary><span class="dashicons dashicons-networking"></span>更新源探测<span class="mcp-upd-hint">逐个测试各镜像可达性与返回版本</span></summary>
					<div class="mcp-upd-more-b">
						<p class="mcp-upd-hint">哪个是绿色就用哪个；全部失败说明服务器访问不了 GitHub，请用上面的「离线包与兜底升级」。本站仓库已启用时，后台升级与 App 检查更新直接读本站文件，不会走这些镜像。</p>
						<div class="mcp-upd-actions" style="margin:12px 0">
							<button type="button" class="button" id="mcpUpdProbe">开始探测</button>
							<span class="mcp-upd-msg" id="mcpProbeMsg"></span>
						</div>
						<div class="mcp-upd-tablewrap" id="mcpProbeWrap" hidden>
							<table class="mcp-upd-table">
								<thead><tr><th style="width:90px">状态</th><th style="width:190px">返回版本</th><th>镜像地址</th><th style="width:90px">耗时</th></tr></thead>
								<tbody id="mcpProbeBody"></tbody>
							</table>
						</div>
					</div>
				</details>

				<details id="mcpUpdEnvBox">
					<summary><span class="dashicons dashicons-yes-alt"></span>环境自检<span class="mcp-upd-hint">升级所需的目录权限与 PHP 扩展</span></summary>
					<div class="mcp-upd-more-b">
						<div class="mcp-upd-tablewrap">
							<table class="mcp-upd-table">
								<thead><tr><th style="width:240px">检查项</th><th style="width:100px">结果</th><th>值</th></tr></thead>
								<tbody>
								<?php foreach ($envChecks as $c): ?>
									<tr>
										<td><?php echo esc_html($c[0]); ?></td>
										<td><span class="mcp-pill <?php echo $c[2] ? 'mcp-pill-ok' : 'mcp-pill-bad'; ?>"><?php echo $c[2] ? '正常' : '异常'; ?></span></td>
										<td class="mcp-fn"><?php echo esc_html($c[1]); ?></td>
									</tr>
								<?php endforeach; ?>
								</tbody>
							</table>
						</div>
						<p class="mcp-upd-hint" style="margin-top:10px">若「插件目录可写」为异常，一键升级必然失败（会显示失败原因，但无法写入）。此时请用服务器面板改权限，或用手动上传（同一目录仍需可写）。</p>
					</div>
				</details>

				<details id="mcpUpdSrcBox">
					<summary><span class="dashicons dashicons-admin-links"></span>自定义更新源<span class="mcp-upd-hint">留空则使用内置镜像链</span></summary>
					<div class="mcp-upd-more-b">
						<div class="mcp-upd-f">
							<label for="mcpUpdCustomUrl">自定义源（可选）</label>
							<input type="url" id="mcpUpdCustomUrl" value="<?php echo esc_attr($customUrl); ?>" placeholder="留空则使用内置镜像链（gh-proxy → ghproxy → ghfast → GitHub → jsDelivr）">
							<p class="mcp-upd-hint">内置镜像链会自动依次尝试，服务器在国内也能用。当前实际取数源：<code><?php echo esc_html($repoSrc); ?></code></p>
						</div>
						<div class="mcp-upd-actions">
							<button type="button" class="button" id="mcpUpdSaveSource">保存并刷新</button>
							<span class="mcp-upd-msg" id="mcpSrcMsg"></span>
						</div>
					</div>
				</details>

			</div>

		</div>
		<script>
		(function(){
			/* 防止面板被重复渲染时重复绑定（重复绑定会导致一次点击发两次上传） */
			if (window.__mcpUpdBound) return;
			window.__mcpUpdBound = true;
			var N = <?php echo wp_json_encode(wp_create_nonce('mcp_admin_upd')); ?>,
				A = <?php echo wp_json_encode(admin_url('admin-ajax.php')); ?>,
				P = <?php echo wp_json_encode(admin_url('admin-post.php')); ?>,
				NS = <?php echo wp_json_encode(wp_create_nonce('mcp_update_check')); ?>,
				UP_VER = <?php echo wp_json_encode($remote); ?>;
			function byId(i){ return document.getElementById(i); }
			function say(id, t, ok){ var n = byId(id); if (!n) return; n.textContent = t; n.style.color = ok ? '#007017' : '#b32d2e'; }
			function post(act, fields){
				var d = new FormData(); d.append('action', act); d.append('nonce', N);
				if (fields) { for (var k in fields) d.append(k, fields[k]); }
				return fetch(A, {method:'POST', body:d, credentials:'include'}).then(function(r){ return r.json(); });
			}
			function upload(fileId, act, btn){
				var f = byId(fileId);
				if (!f || !f.files || !f.files[0]) { say('mcpRepoMsg', '请先选择文件', false); return; }
				var d = new FormData(); d.append('action', act); d.append('nonce', N); d.append('file', f.files[0]);
				var code = byId('mcpRepoApkCode');
				if (act === 'mcp_repo_upload_apk' && code && code.value) d.append('apk_code', code.value);
				if (btn) btn.disabled = true;
				say('mcpRepoMsg', '上传中…', true);
				fetch(A, {method:'POST', body:d, credentials:'include'}).then(function(r){ return r.json(); }).then(function(r){
					if (btn) btn.disabled = false;
					if (r.success) {
						var dd = r.data || {}, extra = '';
						if (dd.version) { extra = '（检测到插件 v' + dd.version + '）'; var pv = byId('mcpRepoPluginVer'); if (pv && !pv.value) pv.value = dd.version; }
						say('mcpRepoMsg', (dd.msg || '上传成功') + extra, true);
					} else { say('mcpRepoMsg', (r.data && r.data.msg) || r.data || '上传失败', false); }
				}).catch(function(){ if (btn) btn.disabled = false; say('mcpRepoMsg', '网络异常', false); });
			}
			function saveManifest(){
				var fields = {
					plugin_version: (byId('mcpRepoPluginVer') || {}).value || '',
					plugin_changelog: (byId('mcpRepoPluginLog') || {}).value || '',
					apk_code: (byId('mcpRepoApkCode') || {}).value || '',
					apk_name: (byId('mcpRepoApkName') || {}).value || '',
					apk_changelog: (byId('mcpRepoApkLog') || {}).value || ''
				};
				say('mcpRepoMsg', '保存中…', true);
				post('mcp_repo_save_manifest', fields).then(function(r){
					if (r.success) { say('mcpRepoMsg', (r.data && r.data.msg) || '已生成 update.json', true); setTimeout(function(){ location.reload(); }, 600); }
					else { say('mcpRepoMsg', (r.data && r.data.msg) || r.data || '保存失败', false); }
				}).catch(function(){ say('mcpRepoMsg', '网络异常', false); });
			}
			function upgrade(btn){
				if (!confirm('将下载 v' + UP_VER + ' 并覆盖当前插件目录，确定继续？')) return;
				if (btn) btn.disabled = true;
				say('mcpUpdMsg', '升级中，请勿关闭页面…', true);
				post('mcp_admin_upgrade').then(function(r){
					if (r.success) { say('mcpUpdMsg', '升级完成，正在刷新…', true); setTimeout(function(){ location.reload(); }, 800); }
					else { if (btn) btn.disabled = false; say('mcpUpdMsg', (r.data && r.data.msg) || r.data || '升级失败', false); }
				}).catch(function(){ if (btn) btn.disabled = false; say('mcpUpdMsg', '网络异常', false); });
			}
			function probe(btn){
				if (btn) btn.disabled = true;
				say('mcpProbeMsg', '探测中（逐个镜像，最长约 20 秒）…', true);
				post('mcp_admin_probe').then(function(r){
					if (btn) btn.disabled = false;
					var rows = (r.data && r.data.rows) || [], wrap = byId('mcpProbeWrap'), body = byId('mcpProbeBody');
					if (!wrap || !body) return;
					body.textContent = '';
					var okCount = 0;
					rows.forEach(function(m){
						if (m.ok) okCount++;
						var tr = document.createElement('tr');
						var td1 = document.createElement('td'), pill = document.createElement('span');
						pill.className = 'mcp-pill ' + (m.ok ? 'mcp-pill-ok' : 'mcp-pill-bad');
						pill.textContent = m.ok ? '可达' : '失败';
						td1.appendChild(pill);
						var td2 = document.createElement('td'); td2.className = 'mcp-num';
						td2.textContent = m.ok ? ((m.ver || '-') + ' / ' + (m.apk || '-')) : (m.err || '失败');
						var td3 = document.createElement('td'); td3.className = 'mcp-fn'; td3.textContent = m.url || '';
						var td4 = document.createElement('td'); td4.className = 'mcp-num'; td4.textContent = (m.ms || 0) + ' ms';
						tr.appendChild(td1); tr.appendChild(td2); tr.appendChild(td3); tr.appendChild(td4);
						body.appendChild(tr);
					});
					wrap.hidden = false;
					say('mcpProbeMsg', r.success ? ('探测完成：' + okCount + '/' + rows.length + ' 个源可达') : ((r.data && r.data.msg) || r.data || '探测失败'), !!r.success);
				}).catch(function(){ if (btn) btn.disabled = false; say('mcpProbeMsg', '网络异常', false); });
			}
			function saveSource(){
				var u = byId('mcpUpdCustomUrl'), url = u ? (u.value || '').trim() : '';
				var d = new FormData();
				d.append('action', 'mcp_update_check'); d.append('_wpnonce', NS); d.append('url', url); d.append('save', '1');
				say('mcpSrcMsg', '保存中…', true);
				fetch(P, {method:'POST', body:d, credentials:'include'}).then(function(){
					say('mcpSrcMsg', '已保存，正在刷新…', true);
					setTimeout(function(){ location.reload(); }, 600);
				}).catch(function(){ say('mcpSrcMsg', '网络异常', false); });
			}
			document.addEventListener('click', function(e){
				var t = (e.target && e.target.closest) ? e.target.closest('button') : e.target;
				if (!t || !t.id) return;
				if (t.id === 'mcpRepoUploadZip') { e.preventDefault(); upload('mcpRepoZip', 'mcp_repo_upload_zip', t); return; }
				if (t.id === 'mcpRepoUploadApk') { e.preventDefault(); upload('mcpRepoApkFile', 'mcp_repo_upload_apk', t); return; }
				if (t.id === 'mcpRepoSave' || t.id === 'mcpRepoRebuild') { e.preventDefault(); saveManifest(); return; }
				if (t.id === 'mcpUpdProbe') { e.preventDefault(); probe(t); return; }
				if (t.id === 'mcpUpdSaveSource') { e.preventDefault(); saveSource(); return; }
				if (t.getAttribute && t.getAttribute('data-mcp-upgrade')) { e.preventDefault(); upgrade(t); }
			});
		})();
		</script>
		<?php return ob_get_clean();
	}

	/**
	 * 逐镜像探测（后台可见，解决"到底哪个源能用、返回什么版本"的黑箱）。
	 * 只在后台点击「开始探测」时执行，单个镜像 3 秒超时、总预算 20 秒，
	 * 避免探测期间 PHP 执行超时。
	 * @return array 每行：url / ok / ver / apk / err / ms
	 */
	private static function probe_mirrors() {
		$rows = array();
		$t0   = microtime(true);
		foreach (self::mirrors() as $u) {
			if (microtime(true) - $t0 > 20) break;   // 超总预算：剩余镜像不再探测
			$s    = microtime(true);
			$body = self::http_get(self::bust_cache($u), 3);
			$ms   = (int)round((microtime(true) - $s) * 1000);
			if (is_wp_error($body)) {
				$rows[] = array('url' => $u, 'ok' => false, 'ver' => '', 'apk' => '', 'err' => $body->get_error_message(), 'ms' => $ms);
				continue;
			}
			$d = json_decode((string)$body, true);
			if (!is_array($d)) {
				$rows[] = array('url' => $u, 'ok' => false, 'ver' => '', 'apk' => '', 'err' => '返回内容不是 JSON', 'ms' => $ms);
				continue;
			}
			$rows[] = array(
				'url' => $u,
				'ok'  => true,
				'ver' => isset($d['plugin']['version']) ? (string)$d['plugin']['version'] : '',
				'apk' => isset($d['apk']['versionName']) ? (string)$d['apk']['versionName'] : '',
				'err' => '',
				'ms'  => $ms,
			);
		}
		return $rows;
	}

	/** AJAX：逐镜像探测（后台「更新源探测」折叠区） */
	public static function ajax_probe() {
		if (!current_user_can('manage_options')) wp_send_json_error('权限不足', 403);
		check_ajax_referer('mcp_admin_upd', 'nonce');
		wp_send_json_success(array('rows' => self::probe_mirrors()));
	}
	public static function page() {
		if (!current_user_can('manage_options')) wp_die('权限不足');
		$info   = self::merged_info(true);
		$plugin = isset($info['plugin']) ? $info['plugin'] : array('version' => '', 'changelog' => '');
		$apk    = isset($info['apk']) ? $info['apk'] : array('versionCode' => 0, 'versionName' => '', 'changelog' => '');
		$has_new = !empty($plugin['version']) && version_compare($plugin['version'], MCP_VER, '>');
		$src    = isset($info['_source']) ? $info['_source'] : '不可达';
		$remote = self::remote_info(true);   // 单独探测远程（不回落到本地副本）
		?>
		<div class="wrap mcp-update-wrap">
			<h1 class="wp-heading-inline">在线更新</h1>
			<a href="<?php echo esc_url(admin_url('admin.php?page=mcp-panel')); ?>" class="page-title-action">返回设置</a>
			<hr class="wp-header-end">

			<?php if (!$remote): ?>
				<div class="notice notice-warning inline" style="margin:16px 0 0;padding:10px 14px;">
					<p style="margin:0"><b>远程更新源不可达</b>：服务器无法访问 GitHub，当前显示的是本地副本（<code>/app/update.json</code>）。请上传新插件 zip，或在下方「自定义源」填写可访问的地址。</p>
				</div>
			<?php elseif (strpos((string)$src, 'cdn.jsdelivr.net') !== false): ?>
				<div class="notice notice-info inline" style="margin:16px 0 0;padding:10px 14px;">
					<p style="margin:0">当前取数源为 jsDelivr 镜像（可能存在 CDN 缓存延迟）。</p>
				</div>
			<?php endif; ?>

			<div class="mcm-update-cards">
				<div class="mcm-update-card">
					<div class="mcm-update-card-h">
						<span class="dashicons dashicons-admin-plugins"></span>
						插件后端
					</div>
					<div class="mcm-update-ver">
						当前 <code><?php echo esc_html(MCP_VER); ?></code>
						<?php if ($has_new): ?>
							<span class="mcm-badge mcm-badge-new">可升级 v<?php echo esc_html($plugin['version']); ?></span>
						<?php else: ?>
							<span class="mcm-badge mcm-badge-ok">已是最新</span>
						<?php endif; ?>
					</div>
					<?php if (!empty($plugin['changelog'])): ?>
						<div class="mcm-update-note"><?php echo esc_html($plugin['changelog']); ?></div>
					<?php endif; ?>
					<form method="post" action="<?php echo esc_url(admin_url('admin-post.php')); ?>">
						<input type="hidden" name="action" value="mcp_update_upgrade">
						<?php wp_nonce_field('mcp_update_upgrade'); ?>
						<button class="button button-primary" <?php echo $has_new ? '' : 'disabled'; ?>>
							<?php echo $has_new ? '一键升级到 v' . esc_html($plugin['version']) : '无需升级'; ?>
						</button>
					</form>
				</div>

				<div class="mcm-update-card">
					<div class="mcm-update-card-h">
						<span class="dashicons dashicons-smartphone"></span>
						安卓客户端
					</div>
					<div class="mcm-update-ver">
						最新 <code><?php echo esc_html($apk['versionName'] ?: '-'); ?></code>
						<span class="mcm-badge">versionCode <?php echo intval($apk['versionCode']); ?></span>
					</div>
					<?php if (!empty($apk['changelog'])): ?>
						<div class="mcm-update-note"><?php echo esc_html($apk['changelog']); ?></div>
					<?php endif; ?>
					<p class="description">客户端在「我的 → 检查更新」中自行下载安装。</p>
				</div>

			</div>

			<?php $msg = isset($_GET['mcp_msg']) ? sanitize_key($_GET['mcp_msg']) : '';
				$msgMap = array(
					'upload_ok' => array('notice-success', '手动上传升级成功。'),
					'upload_fail' => array('notice-error', '上传升级失败：请确认压缩包是标准插件包（含 mobile-community-panel/ 目录）。'),
					'upload_empty' => array('notice-error', '没有选择文件。'),
					'upload_notzip' => array('notice-error', '只接受 .zip 文件。'),
					'upgraded' => array('notice-success', '一键升级完成。'),
					'upgrade_fail' => array('notice-error', '一键升级失败，请改用下方「手动上传」。'),
				);
				$detail = isset($_GET['mcp_detail']) ? sanitize_text_field(rawurldecode(wp_unslash($_GET['mcp_detail']))) : '';
				if (isset($msgMap[$msg])): ?>
				<div class="notice <?php echo esc_attr($msgMap[$msg][0]); ?> is-dismissible" style="margin:12px 0;">
					<p><?php echo esc_html($msgMap[$msg][1]); ?></p>
					<?php if ($detail): ?><p><code><?php echo esc_html($detail); ?></code></p><?php endif; ?>
				</div>
			<?php endif; ?>

			<h2>更新源探测</h2>
			<p class="description" style="max-width:820px;margin-bottom:8px;">
				逐个测试各镜像可达性与返回版本。<b>哪个是绿色就用哪个</b>；若全部失败，说明服务器完全无法访问 GitHub，请用「手动上传升级」。
			</p>
			<table class="widefat striped" style="max-width:1000px;">
				<thead><tr><th style="width:70px">状态</th><th style="width:130px">返回版本</th><th>镜像地址</th></tr></thead>
				<tbody>
				<?php foreach (self::probe_mirrors() as $mi): ?>
					<tr>
						<td><?php echo $mi['ok'] ? '<span style="color:#0a7a3f;font-weight:600;">可达</span>' : '<span style="color:#d01b42;font-weight:600;">失败</span>'; ?></td>
						<td><?php echo $mi['ok'] ? esc_html(($mi['ver'] ?: '-') . ' / ' . ($mi['apk'] ?: '-')) : '<span style="color:#8d939b">' . esc_html($mi['err']) . '</span>'; ?></td>
						<td style="word-break:break-all;"><code style="font-size:11.5px;"><?php echo esc_html($mi['url']); ?></code></td>
					</tr>
				<?php endforeach; ?>
				</tbody>
			</table>

			<h2>环境自检</h2>
			<table class="widefat striped" style="max-width:820px;">
				<tbody>
				<?php
				$pluginDir = defined('MCP_DIR') ? MCP_DIR : WP_PLUGIN_DIR . '/mobile-community-panel';
				$checks = array(
					array('插件目录', $pluginDir, is_dir($pluginDir)),
					array('插件目录可写（升级必需）', $pluginDir, is_writable($pluginDir)),
					array('站点根目录可写（发布前端必需）', ABSPATH, is_writable(ABSPATH)),
					array('ZipArchive 可用（解包必需）', 'PHP 扩展', class_exists('ZipArchive')),
					array('临时目录可写', get_temp_dir(), is_writable(get_temp_dir())),
					array('文件上传上限', ini_get('upload_max_filesize') . ' / post_max_size ' . ini_get('post_max_size'), true),
				);
				foreach ($checks as $c): ?>
					<tr>
						<td style="width:280px;"><b><?php echo esc_html($c[0]); ?></b></td>
						<td style="width:60px;"><?php echo $c[2] ? '<span style="color:#0a7a3f;font-weight:600;">正常</span>' : '<span style="color:#d01b42;font-weight:600;">异常</span>'; ?></td>
						<td><code style="word-break:break-all;"><?php echo esc_html($c[1]); ?></code></td>
					</tr>
				<?php endforeach; ?>
				</tbody>
			</table>
			<p class="description" style="max-width:820px;margin-top:8px;">
				若「插件目录可写」为异常，一键升级必然失败（会显示失败原因，但无法写入）。此时请用服务器面板改权限，或用下方手动上传（同一目录仍需可写）。
			</p>

			<h2>手动上传升级</h2>
			<p class="description" style="max-width:680px;margin-bottom:10px;">
				当服务器无法访问 GitHub（更新源显示「已是最新」但实际有新版本）时，用这里直接上传插件压缩包即可完成升级，绕开远程检测。
			</p>
			<form method="post" action="<?php echo esc_url(admin_url('admin-post.php')); ?>" enctype="multipart/form-data">
				<input type="hidden" name="action" value="mcp_update_upload">
				<?php wp_nonce_field('mcp_update_upload'); ?>
				<table class="form-table" role="presentation">
					<tr>
						<th scope="row"><label for="plugin_zip">插件压缩包</label></th>
						<td>
							<input type="file" id="plugin_zip" name="plugin_zip" accept=".zip">
							<p class="description">选择 <code>mobile-community-panel-vX.Y.Z.zip</code>（不要解压）。</p>
						</td>
					</tr>
				</table>
				<p class="submit"><button class="button button-primary">上传并升级</button></p>
			</form>

			<h2>安卓客户端直链</h2>
			<p class="description" style="max-width:680px;">
				本站代理下载（手机访问本站域名即可，不依赖 GitHub）：
				<code><?php echo esc_html(admin_url('admin-ajax.php?action=mobile_community_download_apk')); ?></code>
			</p>

			<h2>更新源</h2>
			<form method="post" action="<?php echo esc_url(admin_url('admin-post.php')); ?>">
				<input type="hidden" name="action" value="mcp_update_check">
				<?php wp_nonce_field('mcp_update_check'); ?>
				<table class="form-table" role="presentation">
					<tr>
						<th scope="row"><label for="mcp_update_url">自定义源（可选）</label></th>
						<td>
							<input type="url" class="regular-text" id="mcp_update_url" name="url"
								value="<?php echo esc_attr(get_option(self::OPT_URL)); ?>"
								placeholder="留空则使用内置镜像链（jsDelivr → raw）">
							<p class="description">
								内置镜像链会自动依次尝试，服务器在国内也能用。
								当前实际取数源：<code><?php echo esc_html($src); ?></code>
							</p>
						</td>
					</tr>
				</table>
				<p class="submit">
					<button class="button button-primary" name="save" value="1">保存并刷新</button>
					<button class="button" name="check" value="1">仅检查更新</button>
				</p>
			</form>
		</div>
		<style>
		.mcp-update-wrap .mcm-update-cards { display: grid; grid-template-columns: repeat(auto-fit, minmax(280px, 1fr)); gap: 16px; margin: 20px 0 28px; }
		.mcp-update-wrap .mcm-update-card { background: #fff; border: 1px solid #dcdcde; border-radius: 8px; padding: 18px 20px; box-shadow: 0 1px 1px rgba(0,0,0,.04); }
		.mcp-update-wrap .mcm-update-card-h { display: flex; align-items: center; gap: 8px; font-size: 15px; font-weight: 600; color: #1d2327; margin-bottom: 12px; }
		.mcp-update-wrap .mcm-update-card-h .dashicons { font-size: 18px; width: 18px; height: 18px; color: #787c82; }
		.mcp-update-wrap .mcm-update-ver { font-size: 13px; color: #50575e; margin-bottom: 10px; display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
		.mcp-update-wrap .mcm-update-note { font-size: 13px; color: #50575e; background: #f6f7f7; border-left: 3px solid #2271b1; padding: 8px 12px; border-radius: 3px; margin-bottom: 12px; line-height: 1.6; }
		.mcp-update-wrap .mcm-badge { display: inline-block; font-size: 11px; padding: 2px 8px; border-radius: 10px; background: #f0f0f1; color: #50575e; }
		.mcp-update-wrap .mcm-badge-new { background: #d5f5e3; color: #0a6b2d; }
		.mcp-update-wrap .mcm-badge-ok { background: #e5f5ff; color: #0a4b78; }
		</style>
		<?php
	}

	/* ------------------------------------------------------------ 表单动作 */
	public static function do_check() {
		if (!current_user_can('manage_options')) wp_die('权限不足');
		check_admin_referer('mcp_update_check');
		if (isset($_POST['save'])) {
			update_option(self::OPT_URL, esc_url_raw($_POST['url'] ?? ''));
		}
		delete_transient(self::CACHE_KEY);
		$info = self::merged_info(true);
		$msg  = $info ? 'checked' : 'unreachable';
		wp_safe_redirect(add_query_arg(array('page' => self::admin_page_slug(), 'mcp_msg' => $msg), admin_url('admin.php')));
		exit;
	}

	public static function do_upgrade() {
		if (!current_user_can('manage_options')) wp_die('权限不足');
		check_admin_referer('mcp_update_upgrade');
		$r = self::upgrade_plugin();
		$args = array('page' => self::admin_page_slug(), 'mcp_msg' => $r['ok'] ? 'upgraded' : 'upgrade_fail');
		if (empty($r['ok']) && !empty($r['msg'])) $args['mcp_detail'] = rawurlencode((string)$r['msg']);
		wp_safe_redirect(add_query_arg($args, admin_url('admin.php')));
		exit;
	}

	/* ------------------------------------------------------------ 升级执行 */
	/** 逐镜像尝试下载插件包并安装 */
	private static function upgrade_plugin() {
		$info = self::merged_info(true);
		if (!$info || empty($info['plugin']['version']) || empty($info['plugin']['zip_url'])) {
			return array('ok' => false, 'msg' => '更新源不可达或缺少插件包地址');
		}
		$latest = (string)$info['plugin']['version'];
		if (!version_compare($latest, MCP_VER, '>')) {
			return array('ok' => false, 'msg' => '已是最新版本');
		}
		// 候选下载地址：配置的 zip_url + 其镜像替换
		$urls = array((string)$info['plugin']['zip_url']);
		$urls = array_merge($urls, self::zip_mirrors((string)$info['plugin']['zip_url']));

		$tmp = '';
		foreach (array_unique($urls) as $u) {
			$body = self::http_get($u, 60);
			if (is_wp_error($body) || strlen($body) < 1000) continue;
			$tmp = get_temp_dir() . 'mcp-update-' . $latest . '.zip';
			file_put_contents($tmp, $body);
			break;
		}
		if (!$tmp || !file_exists($tmp)) return array('ok' => false, 'msg' => '所有镜像下载失败（服务器无法访问 GitHub）。请用下方「手动上传升级」直接上传 zip。');

		WP_Filesystem();
		require_once ABSPATH . 'wp-admin/includes/class-wp-upgrader.php';
		require_once ABSPATH . 'wp-admin/includes/plugin.php';
		$skin   = new Automatic_Upgrader_Skin();
		// 优先直接解包覆盖（确定性最高，不受升级器隐性条件影响）
		$direct = self::unzip_over_plugin($tmp, $latest);
		if (!empty($direct['ok'])) {
			@unlink($tmp);
			delete_transient(self::CACHE_KEY);

			return array('ok' => true, 'msg' => $direct['msg'] . '，请刷新页面');
		}
		// 直接覆盖失败 → 再试 WordPress 升级器
		WP_Filesystem();
		require_once ABSPATH . 'wp-admin/includes/class-wp-upgrader.php';
		require_once ABSPATH . 'wp-admin/includes/plugin.php';
		$upgrader = new Plugin_Upgrader($skin);
		// 已安装插件必须用 upgrade()（覆盖式升级）；install() 对新装语义，对已存在目录不保证覆盖
		$result = $upgrader->upgrade($tmp);
		if (is_wp_error($result) || $result === false) {
			$result = $upgrader->install($tmp);   // 兜底：目录确实不存在时走新装
		}
		@unlink($tmp);
		if (is_wp_error($result)) return array('ok' => false, 'msg' => $result->get_error_message());

		// 落地校验：升级器说成功不代表文件真的换了，必须读磁盘上的插件头版本号
		clearstatcache(true);
		$onDisk = self::plugin_version_on_disk();
		if ($onDisk === '' ) {
			return array('ok' => false, 'msg' => '升级后读不到插件版本，可能目录结构不符（压缩包内需为 mobile-community-panel/）');
		}
		if (version_compare($onDisk, $latest, '<')) {
			return array('ok' => false, 'msg' => '升级未生效：磁盘版本仍是 v' . $onDisk . '，目标 v' . $latest . '。请检查插件目录写权限，或改用「手动上传升级」');
		}
		// 升级后刷新版本缓存（前端直接读插件目录，无需发布）
		delete_transient(self::CACHE_KEY);
		return array('ok' => true, 'msg' => '升级完成');
	}

	/** 由 releases 链接推导 jsDelivr/ghproxy 镜像 */
	private static function zip_mirrors($url) {
		$out = array();
		if (preg_match('#github\.com/([^/]+)/([^/]+)/releases/[^/]+/download/(.+)$#', $url, $m)) {
			$out[] = 'https://cdn.jsdelivr.net/gh/' . $m[1] . '/' . $m[2] . '@' . rawurldecode($m[3]);
			$out[] = 'https://ghproxy.net/' . $url;
			$out[] = 'https://gh-proxy.com/' . $url;
		}
		return $out;
	}

	/**
	 * 直接解包覆盖（绕过 Plugin_Upgrader 的隐性条件，结果确定）
	 * @return array ok/msg
	 */
	private static function unzip_over_plugin($zipPath, $expectVer = '') {
		if (!class_exists('ZipArchive')) return array('ok' => false, 'msg' => '服务器缺少 ZipArchive 扩展');
		$dest = WP_PLUGIN_DIR . '/mobile-community-panel';
		if (!is_dir($dest)) return array('ok' => false, 'msg' => '插件目录不存在：' . $dest);
		if (!is_writable($dest)) return array('ok' => false, 'msg' => '插件目录不可写，请先修正权限：' . $dest);

		$zip = new ZipArchive();
		if ($zip->open($zipPath) !== true) return array('ok' => false, 'msg' => '压缩包无法打开（可能下载不完整）');

		// 校验包内结构：必须包含 mobile-community-panel/mobile-community-panel.php
		$hasMain = false;
		for ($i = 0; $i < $zip->numFiles; $i++) {
			$n = $zip->getNameIndex($i);
			if ($n === 'mobile-community-panel/mobile-community-panel.php') { $hasMain = true; break; }
		}
		if (!$hasMain) { $zip->close(); return array('ok' => false, 'msg' => '压缩包结构不符：需包含 mobile-community-panel/mobile-community-panel.php'); }

		// 解到临时目录，再整目录覆盖（避免半覆盖）
		$tmpDir = trailingslashit(get_temp_dir()) . 'mcp-up-' . wp_generate_password(8, false);
		if (!@mkdir($tmpDir, 0755, true)) { $zip->close(); return array('ok' => false, 'msg' => '无法创建临时目录'); }
		$zip->extractTo($tmpDir);
		$zip->close();
		$src = $tmpDir . '/mobile-community-panel';
		if (!is_dir($src)) { self::rmdir($tmpDir); return array('ok' => false, 'msg' => '解包后未找到插件目录'); }

		$n = 0;
		self::copy_tree($src, $dest, $n);
		self::rmdir($tmpDir);
		clearstatcache(true);

		$onDisk = self::plugin_version_on_disk();
		if ($onDisk === '') return array('ok' => false, 'msg' => '覆盖完成但读不到版本号，请检查目录内容');
		if ($expectVer !== '' && version_compare($onDisk, $expectVer, '<')) {
			return array('ok' => false, 'msg' => '覆盖后磁盘版本仍为 v' . $onDisk . '（期望 v' . $expectVer . '），共覆盖 ' . $n . ' 个文件');
		}
		return array('ok' => true, 'msg' => '已覆盖 ' . $n . ' 个文件，磁盘版本 v' . $onDisk);
	}

	private static function copy_tree($src, $dst, &$n) {
		@mkdir($dst, 0755, true);
		foreach ((array)scandir($src) as $f) {
			if ($f === '.' || $f === '..') continue;
			$s = $src . '/' . $f; $d = $dst . '/' . $f;
			if (is_dir($s)) self::copy_tree($s, $d, $n);
			elseif (@copy($s, $d)) $n++;
		}
	}

	private static function rmdir($dir) {
		if (!is_dir($dir)) return;
		foreach ((array)scandir($dir) as $f) {
			if ($f === '.' || $f === '..') continue;
			$p = $dir . '/' . $f;
			if (is_dir($p)) self::rmdir($p); else @unlink($p);
		}
		@rmdir($dir);
	}

	/** 后台落地页：CSF 可用时是 mcp_options，否则是旧的 mcp-panel 兜底页 */
	public static function admin_page_slug() {
		return class_exists('CSF') ? 'mcp_options' : 'mcp-panel';
	}

	/** 读取磁盘上插件文件的头部版本号（判断升级是否真的落地） */
	public static function plugin_version_on_disk() {
		$file = WP_PLUGIN_DIR . '/mobile-community-panel/mobile-community-panel.php';
		if (!is_readable($file)) return '';
		$head = (string)file_get_contents($file, false, null, 0, 8192);
		if (preg_match('/^[\s\/*#]*Version:\s*([0-9.]+)/mi', $head, $m)) return trim($m[1]);
		// 兜底读常量定义
		if (preg_match("#define\('MCP_VER',\s*'([0-9.]+)'\)#", $head, $m2)) return trim($m2[1]);
		return '';
	}

	/* ------------------------------------------------------------ 手动上传插件 zip */
	public static function do_upload() {
		if (!current_user_can('manage_options')) wp_die('权限不足');
		check_admin_referer('mcp_update_upload');
		if (empty($_FILES['plugin_zip']['tmp_name'])) {
			wp_safe_redirect(add_query_arg(array('page' => self::admin_page_slug(), 'mcp_msg' => 'upload_empty'), admin_url('admin.php')));
			exit;
		}
		$f = $_FILES['plugin_zip'];
		if (!preg_match('#\.zip$#i', (string)$f['name'])) {
			wp_safe_redirect(add_query_arg(array('page' => self::admin_page_slug(), 'mcp_msg' => 'upload_notzip'), admin_url('admin.php')));
			exit;
		}
		if (!empty($f['error'])) {
			wp_safe_redirect(add_query_arg(array('page' => self::admin_page_slug(), 'mcp_msg' => 'upload_fail'), admin_url('admin.php')));
			exit;
		}
		$tmp = get_temp_dir() . 'mcp-upload-' . time() . '.zip';
		if (!@move_uploaded_file($f['tmp_name'], $tmp)) {
			wp_safe_redirect(add_query_arg(array('page' => self::admin_page_slug(), 'mcp_msg' => 'upload_fail'), admin_url('admin.php')));
			exit;
		}
		WP_Filesystem();
		require_once ABSPATH . 'wp-admin/includes/class-wp-upgrader.php';
		require_once ABSPATH . 'wp-admin/includes/plugin.php';
		$expect = '';
		if (preg_match('#-v?([0-9]+\.[0-9]+\.[0-9]+)\.zip$#i', (string)$f['name'], $mm)) $expect = $mm[1];
		$direct = self::unzip_over_plugin($tmp, $expect);
		if (!empty($direct['ok'])) {
			@unlink($tmp);
			delete_transient(self::CACHE_KEY);
	
			wp_safe_redirect(add_query_arg(array('page' => self::admin_page_slug(), 'mcp_msg' => 'upload_ok',
				'mcp_detail' => rawurlencode($direct['msg'] . '，请刷新页面')), admin_url('admin.php')));
			exit;
		}
		$directMsg = isset($direct['msg']) ? $direct['msg'] : '';
		WP_Filesystem();
		require_once ABSPATH . 'wp-admin/includes/class-wp-upgrader.php';
		require_once ABSPATH . 'wp-admin/includes/plugin.php';
		$upgrader = new Plugin_Upgrader(new Automatic_Upgrader_Skin());
		$result = $upgrader->upgrade($tmp);
		if (is_wp_error($result) || $result === false) {
			$result = $upgrader->install($tmp);
		}
		@unlink($tmp);
		$ok = !is_wp_error($result) && $result !== false;
		$detail = '';
		if (!$ok) {
			$detail = is_wp_error($result) ? $result->get_error_message() : '升级器未返回成功（压缩包结构可能不是插件根目录）';
		} else {
			clearstatcache(true);
			$onDisk = self::plugin_version_on_disk();
			$expect = '';
			if (preg_match('#-v?([0-9]+\.[0-9]+\.[0-9]+)\.zip$#i', (string)$f['name'], $mm)) $expect = $mm[1];
			if ($onDisk === '') { $ok = false; $detail = '上传成功但读不到插件版本，压缩包内需为 mobile-community-panel/ 目录'; }
			elseif ($expect && version_compare($onDisk, $expect, '<')) { $ok = false; $detail = '未生效：磁盘版本仍是 v' . $onDisk . '，期望 v' . $expect; }
			else { $detail = ''; }
		}
		delete_transient(self::CACHE_KEY);

		$args = array('page' => self::admin_page_slug(), 'mcp_msg' => $ok ? 'upload_ok' : 'upload_fail');
		if ($detail) $args['mcp_detail'] = rawurlencode($detail);
		wp_safe_redirect(add_query_arg($args, admin_url('admin.php')));
		exit;
	}

	/* ------------------------------------------------------------ APK 下载代理（手机从本站下载） */

	/**
	 * 当前要下载的 APK 版本号（versionCode）。
	 *
	 * 【为什么不用 merged_info()】merged_info() 会走 remote_info()，即可能
	 * wp_remote_get 联网。而「服务器出口出不去」正是 APK 下载失败的根本原因，
	 * 所以取版本号这一步必须零网络：只读插件自带的 update.json，
	 * 再叠加「已经成功拉过并缓存过」的远程清单（瞬态命中，不联网）。
	 */
	private static function apk_target_code() {
		$code = 0;
		$local = self::local_info();               // 只读 assets/app/update.json
		if (is_array($local) && !empty($local['apk']['versionCode'])) {
			$code = intval($local['apk']['versionCode']);
		}
		$cached = get_transient(self::CACHE_KEY);  // 瞬态读取，不联网
		if (is_array($cached) && !empty($cached['apk']['versionCode'])) {
			$code = max($code, intval($cached['apk']['versionCode']));
		}
		return $code;
	}

	/**
	 * APK 下载代理（手机只访问本站域名）。
	 *
	 * 命中顺序（越靠前越「零外网」）：
	 *   1) wp-content/uploads/mcp-apk/leaf-community-<versionCode>.apk（按版本号缓存）
	 *   2) 插件自带 assets/app/maizll-leaf-community.apk  ← 关键：完全不联网
	 *   3) 远程抓取链（update.json 的 url + jsDelivr/ghproxy 镜像 + GitHub 兜底）
	 *   4) 自带 APK 兜底（3 全挂时：宁可吐一个能装的旧包，也不要 502）
	 */
	/**
	 * 校验文件是“完整 APK”（ZIP 头 + 末尾 EOCD 中央目录结束标记）。
	 * 用来识别半截下载 / 损坏的缓存文件 —— 只看大小会把坏包发给用户，导致 App「下载失败/解析失败」。
	 */
	private static function is_valid_apk($path) {
		if (!is_file($path) || filesize($path) < 1024 * 100) return false;
		$fh = @fopen($path, 'rb');
		if (!$fh) return false;
		$head = fread($fh, 4);
		fclose($fh);
		if ($head !== "PK\x03\x04") return false;
		$fh = @fopen($path, 'rb');
		if (!$fh) return false;
		$size = filesize($path);
		fseek($fh, max(0, $size - 65557));
		$tail = fread($fh, 65557);
		fclose($fh);
		return strpos((string)$tail, "PK\x05\x06") !== false;
	}

	/** APK 下载代理（手机只用访问站点；uploads/mcp-apk 里按版本号缓存完整 APK）。 */
	public static function proxy_apk() {
		$cacheDir = WP_CONTENT_DIR . '/uploads/mcp-apk';
		$bundle   = MCP_DIR . 'assets/app/maizll-leaf-community.apk';
		$ver      = self::apk_target_code();

		/* 缓存按版本号命名（leaf-community-125.apk）。
		   【重要】旧实现用固定文件名 leaf-community.apk 且命中即返回，
		   导致只要服务器下载过一次，之后永远吐旧版 —— 这就是「下载的都是旧版」的原因。
		   现在缓存名带版本号：版本不变走缓存（秒下），版本变了自动重新拉取。 */
		$cacheFile = $cacheDir . '/leaf-community-' . $ver . '.apk';
		// ?force=1：强制清掉当前版本缓存，重新从自带包/远端取（站点装新版插件后也能手动清坏缓存）
		if (!empty($_GET['force']) && is_file($cacheFile)) @unlink($cacheFile);
		if ($ver > 0 && is_readable($cacheFile) && filesize($cacheFile) > 1024 * 100) {
			if (self::is_valid_apk($cacheFile)) self::stream_file($cacheFile);
			// 半截/损坏缓存：删掉，走后面的自带包或远端重新拉取
			@unlink($cacheFile);
		}

		/* ② 插件自带 APK：零网络。只要自带包的 versionCode 够新就直接吐。
		   目标版本比自带新（说明远程已有更新 APK 但还没打进插件）时跳过，
		   交给下面的远程链，避免永远下载旧包。 */
		$hasBundle = is_readable($bundle) && filesize($bundle) > 1024 * 100;
		$bundleOk  = $hasBundle && ($ver <= 0 || $ver <= self::BUNDLED_APK_CODE);
		if ($bundleOk) {
			self::stream_file($bundle, null, 'maizll-leaf-community.apk');
		}

		/* ③ 远程抓取链（未来发布新 APK、还没打进插件时的兜底；保留镜像不删） */
		$info = self::merged_info(false);
		$urls = array();
		if (!empty($info['apk']['url'])) $urls[] = (string)$info['apk']['url'];
		foreach ($urls as $u) $urls = array_merge($urls, self::zip_mirrors($u));
		$urls[] = 'https://github.com/' . mcp_update_repo() . '/releases/latest/download/maizll-leaf-community.apk';
		$urls[] = 'https://ghproxy.net/https://github.com/' . mcp_update_repo() . '/releases/latest/download/maizll-leaf-community.apk';
		$urls[] = 'https://gh-proxy.com/https://github.com/' . mcp_update_repo() . '/releases/latest/download/maizll-leaf-community.apk';
		foreach (array_unique($urls) as $u) {
			$r = wp_remote_get($u, array('timeout' => 60, 'redirection' => 5, 'sslverify' => false,
				'user-agent' => 'Mozilla/5.0 (compatible; MCPanel/' . MCP_VER . ')'));
			if (is_wp_error($r)) continue;
			if (wp_remote_retrieve_response_code($r) !== 200) continue;
			$body = wp_remote_retrieve_body($r);
			if (strlen($body) < 1024 * 100) continue;
			// 校验下载内容确为完整 APK 后再落盘，避免把半截文件缓存成坏包
			if (!is_dir($cacheDir)) @wp_mkdir_p($cacheDir);
			$tmp = $cacheFile . '.part';
			@file_put_contents($tmp, $body);
			if (!self::is_valid_apk($tmp)) { @unlink($tmp); continue; }
			@rename($tmp, $cacheFile);
			/* 清掉旧版本缓存，避免 uploads 目录堆积多个 APK */
			foreach ((array)glob($cacheDir . '/leaf-community-*.apk') as $old) {
				if ($old !== $cacheFile) @unlink($old);
			}
			/* 兼容清理：历史上那个不带版本号的缓存文件 */
			@unlink($cacheDir . '/leaf-community.apk');
			self::stream_file($cacheFile, $body);
		}

		/* ④ 自带 APK 兜底：远程全挂时仍能装（客户端会按 versionCode 自己判断要不要更新） */
		if ($hasBundle) {
			self::stream_file($bundle, null, 'maizll-leaf-community.apk');
		}

		status_header(502);
		header('Content-Type: text/plain; charset=utf-8');
		echo 'APK 暂时无法获取，请稍后重试或到站点下载。';
		exit;
	}

	private static function stream_file($path, $body = null, $filename = 'leaf-community.apk') {
		$size = $body !== null ? strlen($body) : filesize($path);
		nocache_headers();
		header('Content-Type: application/vnd.android.package-archive');
		header('Content-Disposition: attachment; filename="' . $filename . '"');
		header('Content-Length: ' . $size);
		header('X-Content-Type-Options: nosniff');
		if ($body !== null) { echo $body; }
		else { readfile($path); }
		exit;
	}

	/* ------------------------------------------------------------ AJAX */
	public static function ajax_check() {
		if (!current_user_can('manage_options')) wp_send_json_error('权限不足', 403);
		check_ajax_referer('mcp_admin_upd', 'nonce');
		// 走 WordPress 标准更新检查（清缓存 + 重算 update_plugins 瞬态）
		if (!class_exists('MCP_WP_Update')) wp_send_json_error('标准更新模块未加载');
		$r = MCP_WP_Update::check_now();
		if (empty($r['ok'])) wp_send_json_error('更新源不可达（服务器无法访问镜像），可用下方「手动上传 zip」离线升级');
		wp_send_json_success(array(
			'local'   => $r['local'],
			'remote'  => $r['remote'],
			'has_new' => $r['has_new'],
			'latest'  => $r['remote'],
			'has'     => $r['has_new'],
		));
	}

	/** 清空列表缓存 */
	public static function ajax_cache_flush() {
		if (!current_user_can('manage_options')) wp_send_json_error('权限不足', 403);
		check_ajax_referer('mcp_admin_upd', 'nonce');
		global $wpdb;
		$n = (int)$wpdb->query("DELETE FROM {$wpdb->options} WHERE option_name LIKE '_transient_mcp_list_%' OR option_name LIKE '_transient_timeout_mcp_list_%'");
		delete_transient(self::CACHE_KEY);
		wp_send_json_success(array('msg' => '已清理 ' . $n . ' 条缓存'));
	}

	/** 上传插件 zip 并升级（AJAX） */
	public static function ajax_upload() {
		if (!current_user_can('manage_options')) wp_send_json_error('权限不足', 403);
		check_ajax_referer('mcp_admin_upd', 'nonce');
		if (empty($_FILES['file']['tmp_name'])) wp_send_json_error('没有收到文件');
		$f = $_FILES['file'];
		if (!preg_match('#\.zip$#i', (string)$f['name'])) wp_send_json_error('只接受 .zip');
		$tmp = get_temp_dir() . 'mcp-up-' . time() . '.zip';
		if (!@move_uploaded_file($f['tmp_name'], $tmp)) wp_send_json_error('写入临时文件失败');
		$expect = '';
		if (preg_match('#-v?([0-9]+\.[0-9]+\.[0-9]+)\.zip$#i', (string)$f['name'], $mm)) $expect = $mm[1];
		$r = self::unzip_over_plugin($tmp, $expect);
		@unlink($tmp);
		delete_transient(self::CACHE_KEY);
		if (empty($r['ok'])) wp_send_json_error($r['msg']);
		wp_send_json_success(array('msg' => $r['msg'] . '，请刷新页面'));
	}

	public static function ajax_upgrade() {
		if (!current_user_can('manage_options')) wp_send_json_error('权限不足', 403);
		check_ajax_referer('mcp_admin_upd', 'nonce');
		$r = self::upgrade_plugin();
		if (empty($r['ok'])) wp_send_json_error($r['msg']);
		wp_send_json_success(array('upgraded' => true));
	}

	/* ------------------------------------------------------------ App 公开接口 */
	/**
	 * App 检查更新。
	 * 返回远程优先的版本信息 —— 这样即使站点插件未升级，App 也能得知新版本。
	 */
	public static function app_check() {
		$info = self::merged_info(false);
		// APK 下载地址改走本站代理：手机只需能访问站点域名，不依赖 GitHub 可达性
		if (is_array($info)) {
			$proxy = admin_url('admin-ajax.php?action=mobile_community_download_apk');
			if (!isset($info['apk']) || !is_array($info['apk'])) $info['apk'] = array();
			$origin = isset($info['apk']['url']) ? (string)$info['apk']['url'] : '';
			$info['apk']['origin_url'] = $origin;
			$urls = array($proxy);
			if ($origin !== '') {
				// 国内可达的 GitHub 代理（实测 200）；站内代理失败时 App 会自动换源
				$urls[] = 'https://gh-proxy.com/' . $origin;
				$urls[] = 'https://ghproxy.net/' . $origin;
				$urls[] = $origin;
			}
			$info['apk']['urls'] = array_values(array_unique(array_filter($urls)));
			$info['apk']['url'] = $proxy;
		}
		// 远程不可达时仍返回本地副本，并在 source 字段标明来源，前端可提示用户
		$data = array(
			'plugin'       => MCP_VER,
			'pluginLatest' => ($info && isset($info['plugin']['version'])) ? (string)$info['plugin']['version'] : MCP_VER,
			'apkVer'       => ($info && isset($info['apk']['versionName'])) ? (string)$info['apk']['versionName'] : '',
			'update'       => $info,
			'source'       => $info ? (isset($info['_source']) ? $info['_source'] : '') : '',
		);
		if (class_exists('MCP_Security')) MCP_Security::browser_cache_headers();
		wp_send_json(array('code' => 200, 'msg' => 'success', 'data' => $data, 'has_more' => false, 'total' => 0));
	}
}
