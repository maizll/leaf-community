<?php
/**
 * 移动端社区面板 - 公共函数（mcp_* 唯一前缀）
 * 从入口文件迁移归位：保持全局函数不变，调用方零改动
 */
if (!defined('ABSPATH')) exit;

/* 主题检测（兼容父/子主题） */
function mcp_is_zibll_theme() {
	return get_template() === 'zibll' || get_stylesheet() === 'zibll';
}

/* 前端自动发布：把 assets/app 发布到站点根 /app/（App 静态入口） */
function mcp_rcopy($src, $dst, &$n) {
	@mkdir($dst, 0755, true);
	foreach (scandir($src) as $f) {
		if ($f === '.' || $f === '..') continue;
		$s = $src . '/' . $f; $d = $dst . '/' . $f;
		if (is_dir($s)) mcp_rcopy($s, $d, $n);
		elseif (@copy($s, $d)) $n++;
	}
}

function mcp_sync_frontend() {
	$src = MCP_DIR . 'assets/app';
	$dst = ABSPATH . 'app';
	if (!is_dir($src)) return array('ok' => false, 'files' => 0, 'msg' => '插件内前端源目录缺失');
	if (!is_dir($dst) && !wp_is_writable(ABSPATH)) return array('ok' => false, 'files' => 0, 'msg' => '站点根目录不可写，请在宝塔手动上传 app 文件夹（app-upload.zip）');
	$n = 0;
	mcp_rcopy($src, $dst, $n);
	update_option('mcp_frontend_ver', MCP_VER);
	// 同步发布版本清单：让站点本地副本始终与插件版本一致（远程更新源不可达时的兜底）
	if (is_readable($src . '/update.json') && is_writable($dst)) {
		@copy($src . '/update.json', $dst . '/update.json');
	}
	// 校验压缩产物：index.html 优先加载 mcm.min.js。
	// 若压缩版「不含当前构建号」→ 视为过期（旧版 min 未随本次发布更新），自动改指向源文件，确保界面立刻生效。
	$notice = '';
	$indexFile = $dst . '/index.html';
	$minJs = $dst . '/js/mcm.min.js';
	if (is_readable($indexFile) && is_readable($minJs)) {
		$html = (string)file_get_contents($indexFile);
		if (strpos($html, 'js/mcm.min.js') !== false) {
			$minBody = (string)file_get_contents($minJs);
			// 压缩版必须包含与 index.html 一致的版本戳
			if (strpos($minBody, 'MCM_BUILD') === false && strpos($minBody, 'mcmBuild') === false) {
				$notice = '（压缩版较旧，已自动切换为源文件，界面立即生效）';
				$html = str_replace('js/mcm.min.js', 'js/mcm.js', $html);
				file_put_contents($indexFile, $html);
			}
		}
	}
	if ($notice && isset($msg)) { $msg .= $notice; }
	return array('ok' => true, 'files' => $n, 'msg' => '已发布 ' . $n . ' 个文件到 /app/' . $notice);
}

/* 版本变化时（后台请求）自动发布一次；失败 5 分钟内不重试，走后台提示 */
function mcp_maybe_sync_frontend() {
	if (!current_user_can('manage_options') || wp_doing_ajax()) return;
	// 只有在「上次确实发布成功」时才跳过；失败过的必须重试（否则站点永久停在旧前端）
	if (get_option('mcp_sync_ver') === MCP_VER && get_option('mcp_sync_ok') === MCP_VER) return;
	$r = mcp_sync_frontend();
	update_option('mcp_sync_ver', MCP_VER);
	// 落地校验：关键文件必须存在且非空，否则视为失败（不写成功标记，下次请求会重试）
	$okFiles = array('index.html', 'js/mcm.min.js', 'css/mcm.min.css');
	$miss = array();
	foreach ($okFiles as $f) {
		$fp = $dst . '/' . $f;
		if (!is_readable($fp) || filesize($fp) < 100) $miss[] = $f;
	}
	if ($miss) {
		delete_option('mcp_sync_ok');
		return array('ok' => false, 'files' => $n, 'msg' => '发布不完整，缺失或为空：' . implode(', ', $miss) . '（下次访问会自动重试）');
	}
	update_option('mcp_sync_ok', MCP_VER);
	if (empty($r['ok'])) set_transient('mcp_sync_notice', $r['msg'], 300);
}

/* 同步失败后台提示 */
function mcp_sync_admin_notice() {
	if (!current_user_can('manage_options')) return;
	$msg = get_transient('mcp_sync_notice');
	if (!$msg) return;
	echo '<div class="notice notice-warning"><p><b>移动端社区面板</b>：前端未能自动发布到 /app/（' . esc_html($msg) . '）。App 仍可通过插件动态入口访问；也可在 <a href="' . esc_url(admin_url('admin.php?page=mcp-update')) . '">在线更新页</a> 重试。</p></div>';
}
