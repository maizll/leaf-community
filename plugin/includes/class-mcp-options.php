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
	 * 这样即使旧版本代码里还有指向它们的 wp_safe_redirect、旧书签、
	 * 或第三方插件残留链接，也不会出现「抱歉，您无权访问此页面」。
	 */
	public static function legacy_redirect() {
		if (empty($_GET['page'])) return;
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

		CSF::createOptions(self::KEY, array(
			'menu_title'         => '移动端社区',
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

		// 父级 tab 必须先建（只放 id/title/icon，不能放 fields，否则子 section 会覆盖它）
		CSF::createSection(self::KEY, array('id' => 'mcp_basic',    'title' => '基础',   'icon' => 'fas fa-fw fa-sliders-h'));
		CSF::createSection(self::KEY, array('id' => 'mcp_front',    'title' => '前端',   'icon' => 'fas fa-fw fa-mobile-alt'));
		CSF::createSection(self::KEY, array('id' => 'mcp_publish',  'title' => '发布',   'icon' => 'fas fa-fw fa-pen-nib'));
		CSF::createSection(self::KEY, array('id' => 'mcp_control',  'title' => '控制',   'icon' => 'fas fa-fw fa-shield-alt'));
		CSF::createSection(self::KEY, array('id' => 'mcp_tools',    'title' => '维护',   'icon' => 'fas fa-fw fa-tools'));

		if (!self::need_fields()) return;

		self::section_basic();
		self::section_front();
		self::section_publish();
		self::section_control();
		self::section_tools();
		self::section_update();
	}

	/* ---------------------------------------------------------- 基础 */
	private static function section_basic() {
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_basic',
			'title'  => '开关与外观',
			'fields' => array(
				array(
					'id' => 'enabled', 'type' => 'switcher', 'title' => '启用移动端面板',
					'desc' => '关闭后 App 与 ?mcp_app=1 入口均停用', 'default' => 1,
					'sanitize' => 'absint',
				),
				array(
					'type'    => 'subheading',
					'content' => '<b>外观跟随子比主题</b>：主色、圆角、深色模式全部直接读取子比主题设置'
						. '（主题设置 → 外观 / 配色），App 不再单独维护一套，避免两处不一致。'
						. '要改颜色请到子比主题设置里改。',
				),
			),
		));
	}

	/* ---------------------------------------------------------- 前端 */
	private static function section_front() {
		/* DIY 频道：底部 Tab 与页面由这份配置驱动 */
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_front',
			'title'  => '频道（DIY）',
			'fields' => array(
				array(
					'type'    => 'subheading',
					'content' => '<b>建议配置偶数个频道（2 / 4 / 6 个）</b>：底部中间的发布按钮固定绝对居中，'
						. '偶数时左右完全等分对称；奇数时按钮仍在正中，但两侧数量会差一个。<br>'
						. '底部导航与页面完全由下面这份列表驱动。改名、换图标、调顺序、增删频道都不用改代码。'
						. '<br><b>类型</b>：<code>feed</code>=内容流(瀑布流) · <code>forum</code>=列表式帖子 · <code>shop</code>=商品网格 · <code>cat</code>=指定分类 · <code>msg</code>=消息 · <code>me</code>=我的',
				),
				array(
					'id'     => 'channels',
					'type'   => 'repeater',
					'title'  => '频道列表',
					'button_title' => '添加频道',
					'max'    => 6,
					'fields' => array(
						array('id' => 'on',   'type' => 'switcher', 'title' => '显示', 'default' => 1, 'sanitize' => 'absint'),
						array('id' => 'name', 'type' => 'text',     'title' => '名称', 'default' => '新频道', 'sanitize' => 'sanitize_text_field'),
						array('id' => 'icon', 'type' => 'select',   'title' => '图标', 'default' => 'grid',
							'options' => array(
								'home' => '首页', 'chat' => '对话', 'grid' => '网格', 'shop' => '购物袋',
								'bell' => '铃铛', 'user' => '用户', 'star' => '星标', 'heart' => '爱心',
								'eye' => '眼睛', 'compass' => '罗盘', 'fire' => '火焰', 'book' => '书本',
							),
							'sanitize' => 'sanitize_key'),
						array('id' => 'type', 'type' => 'select', 'title' => '类型', 'default' => 'feed',
							'options' => array(
								'feed'  => '内容流（瀑布流）',
								'forum' => '列表式帖子',
								'shop'  => '商品网格',
								'cat'   => '指定分类内容流',
								'msg'   => '消息（系统）',
								'me'    => '我的（系统）',
							),
							'sanitize' => 'sanitize_key'),
						array('id' => 'tax', 'type' => 'text', 'title' => '分类ID', 'desc' => '仅「指定分类内容流」需要填写', 'default' => '', 'sanitize' => 'absint'),
						array('id' => 'sort', 'type' => 'number', 'title' => '排序', 'default' => 1, 'min' => 1, 'max' => 99, 'sanitize' => 'absint'),
					),
					'sanitize' => function ($v) {
						$allowType = array('feed', 'forum', 'shop', 'cat', 'msg', 'me');
						$out = array();
						foreach ((array)$v as $row) {
							if (!is_array($row)) continue;
							$type = isset($row['type']) && in_array($row['type'], $allowType, true) ? $row['type'] : 'feed';
							$out[] = array(
								'on'   => empty($row['on']) ? 0 : 1,
								'name' => sanitize_text_field($row['name'] ?? ''),
								'icon' => sanitize_key($row['icon'] ?? 'grid'),
								'type' => $type,
								'tax'  => absint($row['tax'] ?? 0),
								'sort' => absint($row['sort'] ?? 0),
							);
						}
						return $out;
					},
				),
			),
		));

		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_front',
			'title'  => '列表与交互',
			'fields' => array(
				array(
					'id' => 'per_page', 'type' => 'number', 'title' => '每页条数',
					'default' => 10, 'min' => 5, 'max' => 30,
					'sanitize' => 'absint',
				),
				array(
					'id' => 'lazy', 'type' => 'switcher', 'title' => '图片懒加载', 'default' => 1,
					'sanitize' => 'absint',
				),
				array(
					'id' => 'pull_refresh', 'type' => 'switcher', 'title' => '下拉刷新', 'default' => 1,
					'sanitize' => 'absint',
				),
				array(
					'id' => 'home_tabs', 'type' => 'switcher', 'title' => '首页显示顶部分类',
					'desc' => '关闭后首页只显示「推荐」一个 Tab', 'default' => 1,
					'sanitize' => 'absint',
				),
				array(
					'id' => 'empty_text_home', 'type' => 'text', 'title' => '首页空态文案',
					'default' => '还没有内容', 'sanitize' => 'sanitize_text_field',
				),
				array(
					'id' => 'empty_text_msg', 'type' => 'text', 'title' => '消息空态文案',
					'default' => '暂无私聊消息', 'sanitize' => 'sanitize_text_field',
				),
			),
		));

		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_front',
			'title'  => '公告',
			'fields' => array(
				array(
					'id' => 'notice_on', 'type' => 'switcher', 'title' => '显示公告横幅',
					'desc' => '显示在圈子页顶部', 'default' => 0, 'sanitize' => 'absint',
				),
				array(
					'id' => 'notice_content', 'type' => 'text', 'title' => '公告文字',
					'default' => '', 'sanitize' => 'sanitize_text_field',
				),
				array(
					'id' => 'notice_url', 'type' => 'text', 'title' => '公告跳转链接',
					'desc' => '可留空', 'default' => '', 'sanitize' => 'esc_url_raw',
				),
			),
		));

		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_front',
			'title'  => '接口地址',
			'fields' => array(
				array(
					'id' => 'api_mode', 'type' => 'select', 'title' => '地址模式',
					'default' => 'local',
					'options' => array(
						'local'  => '本站 admin-ajax（推荐）',
						'proxy'  => 'Nginx 代理路径',
						'custom' => '自定义完整地址',
					),
					'sanitize' => function ($v) { return in_array($v, array('local', 'proxy', 'custom'), true) ? $v : 'local'; },
				),
				array(
					'id' => 'api_base', 'type' => 'text', 'title' => '自定义接口地址',
					'desc' => '仅「自定义完整地址」模式生效', 'default' => '',
					'dependency' => array('api_mode', '==', 'custom'),
					'sanitize' => 'esc_url_raw',
				),
			),
		));
	}

	/* ---------------------------------------------------------- 发布 */
	private static function section_publish() {
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_publish',
			'title'  => '发布能力',
			'fields' => array(
				array(
					'id' => 'feat_publish', 'type' => 'switcher', 'title' => '允许 App 内发布',
					'default' => 1, 'sanitize' => 'absint',
				),
				array(
					'id' => 'publish_types', 'type' => 'checkbox', 'title' => '开放哪些类型',
					'desc' => '仅当站点启用了对应模块时才生效（论坛需子比论坛、商品需子比商城）',
					'default' => array('post' => 1),
					'options' => array('post' => '文章', 'forum' => '论坛帖', 'shop' => '商品'),
					'sanitize' => function ($v) {
						$allow = array('post', 'forum', 'shop');
						$out = array();
						foreach ((array)$v as $k => $on) if ($on && in_array($k, $allow, true)) $out[$k] = 1;
						return $out ? $out : array('post' => 1);
					},
				),
				array(
					'id' => 'rate_post', 'type' => 'number', 'title' => '发帖频率上限（次/小时）',
					'default' => 3, 'min' => 1, 'max' => 60, 'sanitize' => 'absint',
				),
				array(
					'id' => 'min_lv_publish', 'type' => 'number', 'title' => '发帖最低等级',
					'desc' => '0 = 不限制', 'default' => 0, 'min' => 0, 'max' => 6, 'sanitize' => 'absint',
				),
				array(
					'id' => 'audit_post', 'type' => 'select', 'title' => '新帖状态',
					'default' => 'auto',
					'options' => array('auto' => '按用户权限自动判定', 'pending' => '一律待审核'),
					'sanitize' => function ($v) { return in_array($v, array('auto', 'pending'), true) ? $v : 'auto'; },
				),
				array(
					'id' => 'upload_max_mb', 'type' => 'number', 'title' => '单图大小上限(MB)',
					'default' => 5, 'min' => 1, 'max' => 50, 'sanitize' => 'absint',
				),
			),
		));
	}

	/* ---------------------------------------------------------- 控制 */
	private static function section_control() {
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_control',
			'title'  => '功能开关',
			'fields' => array(
				array('id' => 'feat_comment', 'type' => 'switcher', 'title' => '允许评论', 'default' => 1, 'sanitize' => 'absint'),
				array('id' => 'feat_like',    'type' => 'switcher', 'title' => '允许点赞', 'default' => 1, 'sanitize' => 'absint'),
				array('id' => 'feat_fav',     'type' => 'switcher', 'title' => '允许收藏', 'default' => 1, 'sanitize' => 'absint'),
				array('id' => 'feat_follow',  'type' => 'switcher', 'title' => '允许关注', 'default' => 1, 'sanitize' => 'absint'),
				array('id' => 'feat_dm',      'type' => 'switcher', 'title' => '允许私信', 'default' => 1, 'sanitize' => 'absint'),
				array('id' => 'feat_search',  'type' => 'switcher', 'title' => '允许搜索', 'default' => 1, 'sanitize' => 'absint'),
			),
		));
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_control',
			'title'  => '频率与审核',
			'fields' => array(
				array('id' => 'rate_comment', 'type' => 'number', 'title' => '评论频率（次/分钟）', 'default' => 20, 'min' => 1, 'max' => 120, 'sanitize' => 'absint'),
				array('id' => 'rate_dm',      'type' => 'number', 'title' => '私信频率（次/分钟）', 'default' => 30, 'min' => 1, 'max' => 120, 'sanitize' => 'absint'),
				array('id' => 'audit_comment', 'type' => 'switcher', 'title' => '评论需审核', 'default' => 0, 'sanitize' => 'absint'),
				array('id' => 'min_lv_comment', 'type' => 'number', 'title' => '评论最低等级', 'default' => 0, 'min' => 0, 'max' => 6, 'sanitize' => 'absint'),
				array(
					'id' => 'word_filter', 'type' => 'textarea', 'title' => '敏感词（每行一个）',
					'default' => '',
					'sanitize' => function ($v) {
						$lines = preg_split('/\\r\\n|\\r|\\n/', (string)$v);
						$out = array();
						foreach ($lines as $l) { $l = sanitize_text_field($l); if ($l !== '') $out[] = $l; }
						return implode("\n", array_slice($out, 0, 500));
					},
				),
				array(
					'id' => 'word_filter_action', 'type' => 'select', 'title' => '命中敏感词时',
					'default' => 'pending',
					'options' => array('pending' => '转为待审核', 'reject' => '直接拒绝'),
					'sanitize' => function ($v) { return in_array($v, array('pending', 'reject'), true) ? $v : 'pending'; },
				),
			),
		));
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_control',
			'title'  => '维护模式',
			'fields' => array(
				array('id' => 'maintain_on', 'type' => 'switcher', 'title' => '开启维护模式', 'default' => 0, 'sanitize' => 'absint'),
				array('id' => 'maintain_text', 'type' => 'textarea', 'title' => '维护提示文案', 'default' => '系统维护中，请稍后再来', 'sanitize' => 'sanitize_textarea_field'),
				array('id' => 'cache_on', 'type' => 'switcher', 'title' => '列表缓存', 'desc' => '仅对未登录访客生效', 'default' => 1, 'sanitize' => 'absint'),
				array('id' => 'cache_ttl', 'type' => 'number', 'title' => '缓存时长(秒)', 'default' => 300, 'min' => 0, 'max' => 3600, 'sanitize' => 'absint'),
				array('id' => 'debug', 'type' => 'switcher', 'title' => '调试模式', 'desc' => '正式环境请关闭', 'default' => 0, 'sanitize' => 'absint'),
			),
		));
	}

	/* ---------------------------------------------------------- 维护 */
	private static function section_tools() {
		$cacheSize = '—';
		CSF::createSection(self::KEY, array(
			'parent' => 'mcp_tools',
			'title'  => '缓存与诊断',
			'fields' => array(
				array(
					'type' => 'content',
					'content' => '<div class="mcp-tools-box">'
						. '<p><b>当前版本</b>：v' . esc_html(MCP_VER) . '</p>'
						. '<p><b>接口均值</b>：见下方诊断</p>'
						. '<p><button type="button" class="button" id="mcp-clear-cache">清空列表缓存</button>'
						. '</p>'
						. '</div>',
				),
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
			'parent' => 'mcp_tools',
			'title'  => '在线更新',
			'fields' => array(
				array('type' => 'content', 'content' => $panel),
				array(
					'id' => 'update_url', 'type' => 'text', 'title' => '自定义更新源',
					'desc' => '留空则自动使用 GitHub Release 固定资产 + 国内加速镜像', 'default' => '',
					'sanitize' => 'esc_url_raw',
				),
				array('type' => 'content', 'content' => $ajax ? '' : self::mirror_table()),
			),
		));
	}

	private static function mirror_table() {
		if (!class_exists('MCP_Update')) return '';
		$rows = '';
		foreach (MCP_Update::probe_mirrors() as $m) {
			$st = $m['ok']
				? '<span style="color:#0a7a3f;font-weight:600">可达</span>'
				: '<span style="color:#b32d2e">失败</span>';
			$ver = $m['ok'] ? esc_html(($m['ver'] ?: '-') . ' / ' . ($m['apk'] ?: '-')) : '<span style="color:#8d939b">' . esc_html($m['err']) . '</span>';
			$rows .= '<tr><td style="width:60px">' . $st . '</td><td style="width:110px">' . $ver . '</td><td><code style="font-size:11px;word-break:break-all">' . esc_html($m['url']) . '</code></td></tr>';
		}
		return '<h4 style="margin:16px 0 6px">更新源探测</h4>'
			. '<p style="color:#646970;margin:0 0 8px">只要有一行「可达」即可正常更新；全部失败时请用上方「手动上传」。</p>'
			. '<table class="widefat striped" style="max-width:900px"><tbody>' . $rows . '</tbody></table>';
	}

	/** 迁移：把旧散装 option 归入 mcp_options（升级后自动执行一次） */
	public static function migrate() {
		$done = get_option('mcp_migrated_v3');
		if ($done) return;
		$o = get_option(self::KEY, array());
		$o = is_array($o) ? $o : array();
		$legacy = array(
			'mcp_update_url'    => 'update_url',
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
