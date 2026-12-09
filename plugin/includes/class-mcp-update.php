<?php
/**
 * 移动端社区面板 - 在线更新（后台页 + App 版本查询）
 * 三件套一键更新：
 *  1. 前端：插件版本变化自动发布到 /app/（main.php 触发）+ 本页「重新发布」按钮
 *  2. 插件：远程 update.json 比对版本 → 一键下载安装（Plugin_Upgrader）
 *  3. APK：mobile_community_check_update 公开接口 → App 内检查更新弹窗 → 下载
 * 更新源：后台可配置 URL（默认站点自身 /app/update.json），JSON 结构：
 * { "plugin": {"version":"x.y.z","zip_url":"https://...","changelog":""},
 *   "apk":    {"versionCode":15,"versionName":"1.5.0","url":"https://...apk","changelog":""} }
 */
if (!defined('ABSPATH')) exit;

class MCP_Update {

	public static function init() {
		add_action('admin_menu', array(__CLASS__, 'menu'), 20);
		add_action('wp_ajax_mcp_admin_sync', array(__CLASS__, 'ajax_sync'));
		add_action('wp_ajax_mcp_admin_seturl', array(__CLASS__, 'ajax_seturl'));
		add_action('wp_ajax_mcp_admin_check', array(__CLASS__, 'ajax_check'));
		add_action('wp_ajax_mcp_admin_upgrade', array(__CLASS__, 'ajax_upgrade'));
		// App / 前端版本查询（公开只读）
		add_action('wp_ajax_mobile_community_check_update', array(__CLASS__, 'app_check'));
		add_action('wp_ajax_nopriv_mobile_community_check_update', array(__CLASS__, 'app_check'));
	}

	public static function menu() {
		add_submenu_page('mcp-panel', '在线更新', '在线更新', 'manage_options', 'mcp-update', array(__CLASS__, 'page'));
	}

	/* ---------------------------------------------------------------- 数据源 */
	/** 更新源地址：后台设置项 mcp_update_url，缺省用站点自身 /app/update.json */
	public static function source_url() {
		$u = trim((string)get_option('mcp_update_url'));
		return $u !== '' ? $u : 'https://raw.githubusercontent.com/maizll/leaf-community/main/update.json';
	}

	public static function fetch_source() {
		$url = self::source_url();
		$r = wp_remote_get($url, array('timeout' => 8));
		if (is_wp_error($r)) return array('ok' => false, 'msg' => '拉取失败：' . $r->get_error_message());
		if (wp_remote_retrieve_response_code($r) !== 200) return array('ok' => false, 'msg' => '更新源返回 ' . wp_remote_retrieve_response_code($r));
		$d = json_decode(wp_remote_retrieve_body($r), true);
		if (!is_array($d)) return array('ok' => false, 'msg' => '更新源 JSON 解析失败');
		return array('ok' => true, 'data' => $d);
	}

	/* ---------------------------------------------------------------- 后台页 */
	public static function page() {
		if (!current_user_can('manage_options')) return;
		$published = get_option('mcp_frontend_ver');
		$nonce = wp_create_nonce('mcp_admin_upd');
		?>
		<div class="wrap">
			<h1>移动端社区面板 · 在线更新</h1>
			<p>当前插件 <b>v<?php echo esc_html(MCP_VER); ?></b> ·
				前端已发布版本 <b><?php echo esc_html($published ?: '未发布'); ?></b> ·
				更新源 <code><?php echo esc_html(self::source_url()); ?></code></p>

			<div style="background:#fff;border:1px solid #ccd0d4;padding:16px;max-width:640px;">
				<h3 style="margin-top:0">1. 前端发布</h3>
				<p class="description">插件版本变化会自动发布前端到 <code>/app/</code>；也可手动重新发布（覆盖站点根目录 app 文件夹）。</p>
				<button class="button button-primary" id="mcpSync">重新发布前端到 /app/</button>
				<span id="mcpSyncOut" style="margin-left:10px;"></span>

				<hr>
				<h3>2. 更新源</h3>
				<p class="description">JSON 格式：<code>{"plugin":{"version":"..","zip_url":".."},"apk":{"versionCode":15,"versionName":"..","url":".."}}</code></p>
				<input type="url" id="mcpSrcUrl" style="width:100%" value="<?php echo esc_attr(get_option('mcp_update_url')); ?>" placeholder="https://raw.githubusercontent.com/maizll/leaf-community/main/update.json">
				<p><button class="button" id="mcpSrcSave">保存更新源</button></p>

				<hr>
				<h3>3. 插件一键升级</h3>
				<p><button class="button button-primary" id="mcpCheck">检查更新</button>
					<button class="button" id="mcpUpgrade" style="display:none;">一键升级到 <span id="mcpUpdVer"></span></button></p>
				<div id="mcpChkOut"></div>

				<hr>
				<h3>4. APK（安卓客户端）</h3>
				<p class="description">App 内「我的 → 检查更新」会读本页配置的更新源中 <code>apk</code> 字段，新版本弹窗引导下载安装。APK 文件请上传至更新源 <code>apk.url</code> 指向的地址。</p>
			</div>
		</div>
		<script>
		(function () {
			var N = <?php echo json_encode($nonce); ?>;
			var A = <?php echo json_encode(admin_url('admin-ajax.php')); ?>;
			function post(action, extra) {
				var fd = new FormData();
				fd.append('action', action);
				fd.append('nonce', N);
				if (extra) Object.keys(extra).forEach(function (k) { fd.append(k, extra[k]); });
				return fetch(A, { method: 'POST', body: fd, credentials: 'same-origin' }).then(function (r) { return r.json(); });
			}
			document.getElementById('mcpSync').onclick = function () {
				var o = document.getElementById('mcpSyncOut');
				o.textContent = '发布中…';
				post('mcp_admin_sync').then(function (j) {
					o.textContent = (j.success ? '✓ ' + j.data.msg : '✗ ' + (j.data || j).msg || '失败');
				});
			};
			document.getElementById('mcpSrcSave').onclick = function () {
				post('mcp_admin_seturl', { url: document.getElementById('mcpSrcUrl').value }).then(function (j) {
					alert(j.success ? '已保存' : '保存失败');
				});
			};
			document.getElementById('mcpCheck').onclick = function () {
				var o = document.getElementById('mcpChkOut');
				o.textContent = '检查中…';
				post('mcp_admin_check').then(function (j) {
					if (!j.success) { o.textContent = '✗ ' + (j.data || '失败'); return; }
					if (!j.data.has) { o.textContent = '✓ 已是最新版本 v' + <?php echo json_encode(MCP_VER); ?>; return; }
					o.innerHTML = '发现新版本 <b>v' + j.data.latest + '</b>：' + (j.data.changelog || '') ;
					var btn = document.getElementById('mcpUpgrade');
					btn.style.display = '';
					document.getElementById('mcpUpdVer').textContent = 'v' + j.data.latest;
				});
			};
			document.getElementById('mcpUpgrade').onclick = function () {
				this.disabled = true; this.textContent = '升级中…请勿关闭页面';
				post('mcp_admin_upgrade').then(function (j) {
					alert(j.success ? '升级完成，请刷新页面' : ('升级失败：' + (j.data || '')));
					if (j.success) location.reload();
				});
			};
		})();
		</script>
		<?php
	}

	/* ---------------------------------------------------------------- AJAX（管理员） */
	private static function guard() {
		if (!current_user_can('manage_options')) wp_send_json_error('权限不足', 403);
		check_ajax_referer('mcp_admin_upd', 'nonce');
	}

	public static function ajax_sync() {
		self::guard();
		wp_send_json_success(mcp_sync_frontend());
	}

	public static function ajax_seturl() {
		self::guard();
		update_option('mcp_update_url', esc_url_raw($_POST['url'] ?? ''));
		wp_send_json_success();
	}

	public static function ajax_check() {
		self::guard();
		$r = self::fetch_source();
		if (!$r['ok']) wp_send_json_error($r['msg']);
		$latest = isset($r['data']['plugin']['version']) ? (string)$r['data']['plugin']['version'] : '';
		$has = $latest !== '' && version_compare($latest, MCP_VER, '>');
		wp_send_json_success(array(
			'latest' => $latest,
			'has' => $has,
			'changelog' => isset($r['data']['plugin']['changelog']) ? $r['data']['plugin']['changelog'] : '',
			'zip_url' => isset($r['data']['plugin']['zip_url']) ? $r['data']['plugin']['zip_url'] : '',
		));
	}

	public static function ajax_upgrade() {
		self::guard();
		$r = self::fetch_source();
		if (!$r['ok']) wp_send_json_error($r['msg']);
		$latest = isset($r['data']['plugin']['version']) ? (string)$r['data']['plugin']['version'] : '';
		$zipUrl = isset($r['data']['plugin']['zip_url']) ? (string)$r['data']['plugin']['zip_url'] : '';
		if ($latest === '' || $zipUrl === '') wp_send_json_error('更新源缺少版本或 zip_url');
		if (!version_compare($latest, MCP_VER, '>')) wp_send_json_error('已是最新版本');

		$body = wp_remote_get($zipUrl, array('timeout' => 60));
		if (is_wp_error($body)) wp_send_json_error('下载失败：' . $body->get_error_message());
		$tmp = get_temp_dir() . 'mcp-update-' . $latest . '.zip';
		file_put_contents($tmp, wp_remote_retrieve_body($body));
		if (!filesize($tmp)) { @unlink($tmp); wp_send_json_error('下载内容为空'); }

		WP_Filesystem();
		require_once ABSPATH . 'wp-admin/includes/class-wp-upgrader.php';
		require_once ABSPATH . 'wp-admin/includes/plugin.php';
		$skin  = new Automatic_Upgrader_Skin();
		$upg   = new Plugin_Upgrader($skin);
		$result = $upg->install($tmp);
		@unlink($tmp);
		if ($result === true || !is_wp_error($result)) {
			if (function_exists('MCP_Ajax') && method_exists('MCP_Ajax', 'flush_circles_cache')) MCP_Ajax::flush_circles_cache();
			if (function_exists('mcp_sync_frontend')) mcp_sync_frontend();
			update_option('mcp_sync_ver', MCP_VER);
			wp_send_json_success(array('upgraded' => true));
		}
		wp_send_json_error(is_wp_error($result) ? $result->get_error_message() : '安装失败（文件系统权限）');
	}

	/* ---------------------------------------------------------------- App 公开接口 */
	public static function app_check() {
		self::$t0 = 0;
		$data = array('plugin' => MCP_VER, 'frontend' => get_option('mcp_frontend_ver') ?: MCP_VER, 'update' => null);
		// 优先读本地 /app/update.json（插件发布前端时同步写入，最新、无 CDN 缓存延迟）
		$paths = array(ABSPATH . 'app/update.json', MCP_DIR . 'assets/app/update.json');
		$src = self::source_url();
		if (!in_array($src, $paths, true)) $paths[] = $src;
		foreach ($paths as $p) {
			$body = null;
			if (preg_match('#^https?://#i', (string)$p)) {
				$r = wp_remote_get($p, array('timeout' => 5));
				if (!is_wp_error($r) && wp_remote_retrieve_response_code($r) === 200) $body = wp_remote_retrieve_body($r);
			} elseif (is_readable($p)) {
				$body = file_get_contents($p);
			}
			if ($body) { $d = json_decode($body, true); if (is_array($d)) { $data['update'] = $d; break; } }
		}
		if (class_exists('MCP_Ajax')) {
			// 复用统一信封（含游客缓存头）
			MCP_Ajax::browser_cache_headers_public();
		}
		wp_send_json(array('code' => 200, 'msg' => 'success', 'data' => $data, 'has_more' => false, 'total' => 0));
	}
}
