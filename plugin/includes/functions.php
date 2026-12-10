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
	return array('ok' => true, 'files' => $n, 'msg' => '已发布 ' . $n . ' 个文件到 /app/');
}

/* 版本变化时（后台请求）自动发布一次；失败 5 分钟内不重试，走后台提示 */
function mcp_maybe_sync_frontend() {
	if (!current_user_can('manage_options') || wp_doing_ajax()) return;
	if (get_option('mcp_sync_ver') === MCP_VER) return;
	$r = mcp_sync_frontend();
	update_option('mcp_sync_ver', MCP_VER);
	if (empty($r['ok'])) set_transient('mcp_sync_notice', $r['msg'], 300);
}

/* 同步失败后台提示 */
function mcp_sync_admin_notice() {
	if (!current_user_can('manage_options')) return;
	$msg = get_transient('mcp_sync_notice');
	if (!$msg) return;
	echo '<div class="notice notice-warning"><p><b>移动端社区面板</b>：前端未能自动发布到 /app/（' . esc_html($msg) . '）。App 仍可通过插件动态入口访问；也可在 <a href="' . esc_url(admin_url('admin.php?page=mcp-update')) . '">在线更新页</a> 重试。</p></div>';
}
