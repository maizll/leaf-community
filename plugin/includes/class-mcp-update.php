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

	public static function init() {
		add_action('admin_menu', array(__CLASS__, 'menu'), 20);
		add_action('admin_post_mcp_update_sync', array(__CLASS__, 'do_sync'));   // 表单提交（无 JS 也能用）
		add_action('admin_post_mcp_update_check', array(__CLASS__, 'do_check'));
		add_action('admin_post_mcp_update_upgrade', array(__CLASS__, 'do_upgrade'));
		// 手动上传插件 zip：彻底绕开"远程不可达 → 显示已是最新 → 无法升级"的死锁
		add_action('admin_post_mcp_update_upload', array(__CLASS__, 'do_upload'));
		// APK 下载代理：手机从本站域名下载，不依赖 GitHub 是否可达
		add_action('wp_ajax_mobile_community_download_apk', array(__CLASS__, 'proxy_apk'));
		add_action('wp_ajax_nopriv_mobile_community_download_apk', array(__CLASS__, 'proxy_apk'));
		add_action('wp_ajax_mcp_admin_check', array(__CLASS__, 'ajax_check'));
		add_action('wp_ajax_mcp_admin_upgrade', array(__CLASS__, 'ajax_upgrade'));
		add_action('wp_ajax_mcp_admin_sync', array(__CLASS__, 'ajax_sync'));
		add_action('wp_ajax_mcp_admin_upload', array(__CLASS__, 'ajax_upload'));
		add_action('wp_ajax_mcp_admin_cache_flush', array(__CLASS__, 'ajax_cache_flush'));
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
		$gh  = 'https://github.com/maizll/leaf-community/releases/latest/download/update.json';
		$raw = 'https://raw.githubusercontent.com/maizll/leaf-community/main/update.json';
		// ① Release 固定资产（每次发版自动指向最新，不吃 CDN 缓存）
		$list[] = $gh;
		// ② 国内可达的 GitHub 代理（多个，任一通即可）
		$list[] = 'https://ghproxy.net/' . $gh;
		$list[] = 'https://gh-proxy.com/' . $gh;
		$list[] = 'https://ghfast.top/' . $gh;
		$list[] = 'https://gh.llkk.cc/' . $gh;
		// ③ raw 与免缓存镜像
		$list[] = $raw;
		$list[] = 'https://ghproxy.net/' . $raw;
		// ④ jsDelivr 最后兜底：@main 会被 CDN 缓存到旧版本
		$list[] = 'https://cdn.jsdelivr.net/gh/maizll/leaf-community@main/update.json';
		return array_values(array_unique($list));
	}

	/** 逐镜像探测（后台可见，解决"到底哪个源能用、返回什么版本"的黑箱） */
	public static function probe_mirrors($force = false) {
		$ck = 'mcp_probe_mirrors';
		if (!$force) {
			$c = get_transient($ck);
			if (is_array($c)) return $c;
		}
		$out = array();
		foreach (self::mirrors() as $u) {
			$body = self::http_get(self::bust_cache($u), 6);
			if (is_wp_error($body) || !is_string($body) || strlen($body) < 10) {
				$out[] = array('url' => $u, 'ok' => false, 'ver' => '', 'apk' => '',
					'err' => is_wp_error($body) ? $body->get_error_message() : '空响应');
				continue;
			}
			$d = json_decode((string)$body, true);
			if (!is_array($d)) { $out[] = array('url' => $u, 'ok' => false, 'ver' => '', 'apk' => '', 'err' => '非 JSON'); continue; }
			$out[] = array('url' => $u, 'ok' => true,
				'ver' => isset($d['plugin']['version']) ? (string)$d['plugin']['version'] : '',
				'apk' => isset($d['apk']['versionName']) ? (string)$d['apk']['versionName'] : '',
				'err' => '');
		}
		set_transient($ck, $out, 300);
		return $out;
	}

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
		foreach (self::mirrors() as $u) {
			$body = self::http_get(self::bust_cache($u), 5);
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
		$paths = array(ABSPATH . 'app/update.json', MCP_DIR . 'assets/app/update.json');
		foreach ($paths as $p) {
			if (is_readable($p)) {
				$d = json_decode((string)file_get_contents($p), true);
				if (is_array($d)) { $d['_source'] = '本地'; return $d; }
			}
		}
		return null;
	}

	/**
	 * 合并：取新不取旧。
	 * 远程镜像（尤其 jsDelivr）可能缓存旧版本；若远程版本低于本地副本，
	 * 必须沿用本地，否则会出现「明明有新版本却显示已是最新」。
	 */
	public static function merged_info($force = false) {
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
	/** CSF 内嵌面板（不注册独立页面；不使用 form，避免嵌在 CSF form 内） */
	public static function render_panel() {
		if (!current_user_can('manage_options')) return '';
		$info   = self::merged_info(false);   // 用瞬态缓存，避免每次渲染都联网（否则保存会卡死）
		$plugin = isset($info['plugin']) ? $info['plugin'] : array('version' => '', 'changelog' => '');
		$apk    = isset($info['apk']) ? $info['apk'] : array('versionCode' => 0, 'versionName' => '');
		$hasNew = !empty($plugin['version']) && version_compare($plugin['version'], MCP_VER, '>');
		$onDisk = self::plugin_version_on_disk();
		$src    = isset($info['_source']) ? $info['_source'] : '不可达';

		ob_start(); ?>
		<div class="mcp-upd">
			<div class="mcp-upd-row">
				<div class="mcp-upd-k">已安装插件</div>
				<div class="mcp-upd-v"><b>v<?php echo esc_html($onDisk ?: MCP_VER); ?></b>
					<?php if (!empty($plugin['version'])): ?>
						<?php if ($hasNew): ?><span class="mcp-tag mcp-tag-new">可升级 v<?php echo esc_html($plugin['version']); ?></span>
						<?php else: ?><span class="mcp-tag mcp-tag-ok">已是最新</span><?php endif; ?>
					<?php endif; ?>
				</div>
			</div>
			<div class="mcp-upd-row">
				<div class="mcp-upd-k">安卓客户端</div>
				<div class="mcp-upd-v"><b>v<?php echo esc_html($apk['versionName'] ?: '-'); ?></b>
					<span class="mcp-tag">code <?php echo intval($apk['versionCode']); ?></span></div>
			</div>
			<div class="mcp-upd-row">
				<div class="mcp-upd-k">取数来源</div>
				<div class="mcp-upd-v"><code><?php echo esc_html($src); ?></code></div>
			</div>
			<div class="mcp-upd-btns">
				<button type="button" class="button button-primary" id="mcpUpdGo" <?php echo $hasNew ? '' : 'disabled'; ?>>
					<?php echo $hasNew ? '一键升级到 v' . esc_html($plugin['version']) : '无需升级'; ?>
				</button>
				<button type="button" class="button" id="mcpUpdCheck">重新检查</button>
				<button type="button" class="button" id="mcpUpdSync">重新发布前端</button>
			</div>
			<div class="mcp-upd-msg" id="mcpUpdMsg"></div>
			<hr>
			<p><b>手动上传升级</b>（远程不可达时用这个，不受网络影响）</p>
			<p><input type="file" id="mcpUpdFile" accept=".zip">
				<button type="button" class="button" id="mcpUpdUpload">上传并升级</button></p>
			<div class="mcp-upd-msg" id="mcpUpdUpMsg"></div>
		</div>
		<?php return ob_get_clean();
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

				<div class="mcm-update-card">
					<div class="mcm-update-card-h">
						<span class="dashicons dashicons-admin-links"></span>
						前端发布
					</div>
					<div class="mcm-update-ver">
						已发布版本 <code><?php echo esc_html(get_option('mcp_frontend_ver') ?: '未发布'); ?></code>
					</div>
					<p class="description">插件升级时自动把内置前端发布到站点根目录 <code>/app/</code>。</p>
					<form method="post" action="<?php echo esc_url(admin_url('admin-post.php')); ?>">
						<input type="hidden" name="action" value="mcp_update_sync">
						<?php wp_nonce_field('mcp_update_sync'); ?>
						<button class="button">重新发布前端</button>
					</form>
				</div>
			</div>

			<?php $msg = isset($_GET['mcp_msg']) ? sanitize_key($_GET['mcp_msg']) : '';
				$msgMap = array(
					'upload_ok' => array('notice-success', '手动上传升级成功，前端已重新发布。'),
					'upload_fail' => array('notice-error', '上传升级失败：请确认压缩包是标准插件包（含 mobile-community-panel/ 目录）。'),
					'upload_empty' => array('notice-error', '没有选择文件。'),
					'upload_notzip' => array('notice-error', '只接受 .zip 文件。'),
					'upgraded' => array('notice-success', '一键升级完成。'),
					'upgrade_fail' => array('notice-error', '一键升级失败，请改用下方「手动上传」。'),
					'synced' => array('notice-success', '前端已重新发布到 /app/。'),
					'sync_fail' => array('notice-error', '前端发布失败，请检查站点根目录是否可写。'),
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

			<h2>前端发布（可选）</h2>
			<div class="notice notice-info inline" style="margin:8px 0 12px;padding:10px 14px;max-width:900px;">
				<p style="margin:0 0 6px;"><b>App 已经不依赖这里了。</b>新版客户端直接读取插件目录里的前端（<code>?mcp_app=1</code>），永远是最新版本，不需要复制文件。</p>
				<p style="margin:0;">仅在「用浏览器 / PC 访问 <code>/app/</code>」这一场景下才需要发布。之前的「界面不更新」问题正是由这里复制半更新引起，现已不再影响 App。</p>
			</div>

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
	public static function do_sync() {
		if (!current_user_can('manage_options')) wp_die('权限不足');
		check_admin_referer('mcp_update_sync');
		$r = mcp_sync_frontend();
		wp_safe_redirect(add_query_arg(array('page' => 'mcp-update', 'mcp_msg' => $r['ok'] ? 'synced' : 'sync_fail'), admin_url('admin.php')));
		exit;
	}

	public static function do_check() {
		if (!current_user_can('manage_options')) wp_die('权限不足');
		check_admin_referer('mcp_update_check');
		if (isset($_POST['save'])) {
			update_option(self::OPT_URL, esc_url_raw($_POST['url'] ?? ''));
		}
		delete_transient(self::CACHE_KEY);
		$info = self::merged_info(true);
		$msg  = $info ? 'checked' : 'unreachable';
		wp_safe_redirect(add_query_arg(array('page' => 'mcp-update', 'mcp_msg' => $msg), admin_url('admin.php')));
		exit;
	}

	public static function do_upgrade() {
		if (!current_user_can('manage_options')) wp_die('权限不足');
		check_admin_referer('mcp_update_upgrade');
		$r = self::upgrade_plugin();
		$args = array('page' => 'mcp-update', 'mcp_msg' => $r['ok'] ? 'upgraded' : 'upgrade_fail');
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
			if (function_exists('mcp_sync_frontend')) { mcp_sync_frontend(); update_option('mcp_sync_ver', MCP_VER); }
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
		// 升级后刷新缓存并发布前端
		delete_transient(self::CACHE_KEY);
		if (function_exists('mcp_sync_frontend')) { mcp_sync_frontend(); update_option('mcp_sync_ver', MCP_VER); }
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
			wp_safe_redirect(add_query_arg(array('page' => 'mcp-update', 'mcp_msg' => 'upload_empty'), admin_url('admin.php')));
			exit;
		}
		$f = $_FILES['plugin_zip'];
		if (!preg_match('#\.zip$#i', (string)$f['name'])) {
			wp_safe_redirect(add_query_arg(array('page' => 'mcp-update', 'mcp_msg' => 'upload_notzip'), admin_url('admin.php')));
			exit;
		}
		if (!empty($f['error'])) {
			wp_safe_redirect(add_query_arg(array('page' => 'mcp-update', 'mcp_msg' => 'upload_fail'), admin_url('admin.php')));
			exit;
		}
		$tmp = get_temp_dir() . 'mcp-upload-' . time() . '.zip';
		if (!@move_uploaded_file($f['tmp_name'], $tmp)) {
			wp_safe_redirect(add_query_arg(array('page' => 'mcp-update', 'mcp_msg' => 'upload_fail'), admin_url('admin.php')));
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
			if (function_exists('mcp_sync_frontend')) mcp_sync_frontend();
			wp_safe_redirect(add_query_arg(array('page' => 'mcp-update', 'mcp_msg' => 'upload_ok',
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
		if ($ok && function_exists('mcp_sync_frontend')) mcp_sync_frontend();
		$args = array('page' => 'mcp-update', 'mcp_msg' => $ok ? 'upload_ok' : 'upload_fail');
		if ($detail) $args['mcp_detail'] = rawurlencode($detail);
		wp_safe_redirect(add_query_arg($args, admin_url('admin.php')));
		exit;
	}

	/* ------------------------------------------------------------ APK 下载代理（手机从本站下载） */
	public static function proxy_apk() {
		$cacheDir = WP_CONTENT_DIR . '/uploads/mcp-apk';
		$cacheFile = $cacheDir . '/leaf-community.apk';
		// 命中缓存直接吐出
		if (is_readable($cacheFile) && filesize($cacheFile) > 1024 * 100) {
			self::stream_file($cacheFile);
		}
		$info = self::merged_info(false);
		$urls = array();
		if (!empty($info['apk']['url'])) $urls[] = (string)$info['apk']['url'];
		foreach ($urls as $u) $urls = array_merge($urls, self::zip_mirrors($u));
		$urls[] = 'https://github.com/maizll/leaf-community/releases/latest/download/maizll-leaf-community.apk';
		$urls[] = 'https://ghproxy.net/https://github.com/maizll/leaf-community/releases/latest/download/maizll-leaf-community.apk';
		$urls[] = 'https://gh-proxy.com/https://github.com/maizll/leaf-community/releases/latest/download/maizll-leaf-community.apk';
		foreach (array_unique($urls) as $u) {
			$r = wp_remote_get($u, array('timeout' => 60, 'redirection' => 5, 'sslverify' => false,
				'user-agent' => 'Mozilla/5.0 (compatible; MCPanel/' . MCP_VER . ')'));
			if (is_wp_error($r)) continue;
			if (wp_remote_retrieve_response_code($r) !== 200) continue;
			$body = wp_remote_retrieve_body($r);
			if (strlen($body) < 1024 * 100) continue;
			// 落盘缓存，后续秒开
			if (!is_dir($cacheDir)) @wp_mkdir_p($cacheDir);
			@file_put_contents($cacheFile, $body);
			self::stream_file($cacheFile, $body);
		}
		status_header(502);
		header('Content-Type: text/plain; charset=utf-8');
		echo 'APK 暂时无法获取，请稍后重试或到站点下载。';
		exit;
	}

	private static function stream_file($path, $body = null) {
		$size = $body !== null ? strlen($body) : filesize($path);
		nocache_headers();
		header('Content-Type: application/vnd.android.package-archive');
		header('Content-Disposition: attachment; filename="leaf-community.apk"');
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
		$info = self::merged_info(true);
		if (!$info) wp_send_json_error('更新源不可达（服务器无法访问镜像）');
		$latest = isset($info['plugin']['version']) ? (string)$info['plugin']['version'] : '';
		wp_send_json_success(array(
			'latest'    => $latest,
			'has'       => $latest !== '' && version_compare($latest, MCP_VER, '>'),
			'changelog' => isset($info['plugin']['changelog']) ? (string)$info['plugin']['changelog'] : '',
			'source'    => isset($info['_source']) ? (string)$info['_source'] : '',
		));
	}

	/** 重新发布前端（AJAX，无页面跳转） */
	public static function ajax_sync() {
		if (!current_user_can('manage_options')) wp_send_json_error('权限不足', 403);
		check_ajax_referer('mcp_admin_upd', 'nonce');
		$r = function_exists('mcp_sync_frontend') ? mcp_sync_frontend() : array('ok' => false, 'msg' => '同步函数缺失');
		if (empty($r['ok'])) wp_send_json_error($r['msg']);
		wp_send_json_success(array('msg' => $r['msg']));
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
			$info['apk']['origin_url'] = isset($info['apk']['url']) ? $info['apk']['url'] : '';
			$info['apk']['urls'] = array_values(array_unique(array_filter(array(
				$proxy,
				isset($info['apk']['url']) ? $info['apk']['url'] : '',
			))));
			$info['apk']['url'] = $proxy;
		}
		// 远程不可达时仍返回本地副本，并在 source 字段标明来源，前端可提示用户
		$data = array(
			'plugin'       => MCP_VER,
			'frontend'     => get_option('mcp_frontend_ver') ?: MCP_VER,
			'pluginLatest' => ($info && isset($info['plugin']['version'])) ? (string)$info['plugin']['version'] : MCP_VER,
			'apkVer'       => ($info && isset($info['apk']['versionName'])) ? (string)$info['apk']['versionName'] : '',
			'update'       => $info,
			'source'       => $info ? (isset($info['_source']) ? $info['_source'] : '') : '',
		);
		if (class_exists('MCP_Security')) MCP_Security::browser_cache_headers();
		wp_send_json(array('code' => 200, 'msg' => 'success', 'data' => $data, 'has_more' => false, 'total' => 0));
	}
}
