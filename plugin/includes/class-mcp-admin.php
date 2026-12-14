<?php
/** 后台设置页：全部可视化配置 + 拖拽排序 + 缓存清除 + 调试开关 */
if (!defined('ABSPATH')) exit;

class MCP_Admin {
	public static function init() {
		add_action('admin_menu', array(__CLASS__, 'menu'));
		add_action('admin_enqueue_scripts', array(__CLASS__, 'assets'));
		add_action('admin_init', array(__CLASS__, 'save'));
	}

	public static function menu() {
		/* 顶层菜单这里注册（CSF 不可用时的回退）。
		   「生成 APP」子菜单统一在主文件里注册 —— 那里会根据 CSF 是否可用
		   选择正确的父菜单 slug，避免挂到不存在的父级上导致菜单不显示。 */
		add_menu_page('移动端社区面板', '社区面板', 'manage_options', 'mcp-panel', array(__CLASS__, 'page'), 'dashicons-smartphone', 59);
	}

	public static function assets($hook) {
		if ($hook !== 'toplevel_page_mcp-panel' && strpos((string)$hook, 'mcp-build-app') === false) return;
		// 拖拽排序：仅 8 行原生 JS（HTML5 draggable），不引第三方库
		$js = "
		document.addEventListener('DOMContentLoaded', function(){
			document.querySelectorAll('.mcp-sortable').forEach(function(tb){
				tb.addEventListener('mousedown', function(e){
					var tr = e.target.closest('tr[data-idx]'); if (!tr) return;
					tr.draggable = true;
				});
				tb.addEventListener('dragstart', function(e){ var tr = e.target.closest('tr[data-idx]'); if (tr) e.dataTransfer.setData('text/plain', tr.dataset.idx); });
				tb.addEventListener('dragover', function(e){ e.preventDefault(); });
				tb.addEventListener('drop', function(e){
					e.preventDefault();
					var from = e.dataTransfer.getData('text/plain');
					var trTo = e.target.closest('tr[data-idx]'); if (!trTo || from === '') return;
					var tb = e.currentTarget; var rows = Array.from(tb.querySelectorAll('tr[data-idx]'));
					var trFrom = tb.querySelector('tr[data-idx=\"' + from + '\"]');
					if (trFrom === trTo) return;
					tb.insertBefore(trFrom, trTo);
					// 重写排序权重输入框
					rows.forEach(function(){});
					Array.from(tb.querySelectorAll('tr[data-idx]')).forEach(function(r, i){ var inp = r.querySelector('.mcp-sort'); if (inp) inp.value = i + 1; });
				});
			});
		});";
		wp_add_inline_script('jquery', $js);
	}

	public static function pages() {
		static $p = null;
		if ($p === null) {
			$p = array(0 => '— 不选 —');
			foreach (get_pages(array('number' => 500)) as $pg) $p[$pg->ID] = $pg->post_title . " (ID:{$pg->ID})";
		}
		return $p;
	}

	/**
	 * 生成 APP：客户自己点按钮，服务端构建，拿到的只有 APK。
	 * 页面上如实显示授权状态与打包服务连通性，避免客户对着按钮猜。
	 */
	public static function build_page() {
		$o = mcp_get_opt();
		$lic = class_exists('MCP_License') ? MCP_License::info() : array('valid' => 0, 'label' => '未授权', 'expire' => '', 'reason' => '');
		$packer = rtrim((string)($o['packer_url'] ?? ''), '/');
		$siteName = get_bloginfo('name');
		$brand = (string)($o['brand_name'] ?? '') ?: $siteName;
		$nonce = wp_create_nonce('mcp_write');
		$ajax = admin_url('admin-ajax.php');

		echo '<div class="wrap"><h1>生成 APP</h1>';

		/* 前置条件检查 */
		$blockers = array();
		if (!$lic['valid']) $blockers[] = '授权未激活（' . esc_html($lic['reason'] ?: '请到「外观 → 授权」填写授权码') . '）——仅影响打包，App 功能不受影响';
		if ($packer === '') $blockers[] = '未配置「自助打包服务地址」（外观 → 授权）';

		if ($blockers) {
			echo '<div class="notice notice-warning"><p><b>还不能打包：</b></p><ul style="margin-left:20px;list-style:disc">';
			foreach ($blockers as $b) echo '<li>' . $b . '</li>';
			echo '</ul></div>';
		} else {
			echo '<div class="notice notice-success inline"><p>前置条件已满足，可以开始打包。</p></div>';
		}

		echo '<table class="form-table"><tbody>';
		echo '<tr><th>站点地址</th><td><code>' . esc_html(home_url()) . '</code> <span class="description">自动使用，不需要填</span></td></tr>';
		echo '<tr><th>授权状态</th><td>' . ($lic['valid']
			? '<span style="color:#0a7a3f">● 已授权（到期：' . esc_html($lic['expire'] === 'lifetime' ? '永久' : $lic['expire']) . '）</span>'
			: '<span style="color:#d01b42">● 未授权</span> <span class="description">不影响 App 内功能，只是不能打包</span>') . '</td></tr>';
		echo '<tr><th><label for="mcp-app-name">应用名</label></th><td>'
			. '<input type="text" id="mcp-app-name" class="regular-text" maxlength="20" value="' . esc_attr($brand) . '">'
			. ' <span class="description">桌面显示的名字，最多 20 字</span></td></tr>';
		echo '<tr><th>应用图标</th><td>'
			. '<input type="file" id="mcp-app-icon" accept="image/png">'
			. ' <span class="description">建议 512×512 PNG，不传则用默认图标</span></td></tr>';
		echo '<tr><th><label for="mcp-app-slogan">启动标语</label></th><td>'
			. '<input type="text" id="mcp-app-slogan" class="regular-text" maxlength="24" value="' . esc_attr((string)($o['org_slogan'] ?? '')) . '">'
			. ' <span class="description">启动页名称下面那行小字</span></td></tr>';
		echo '<tr><th><label for="mcp-app-company">公司 / 主体</label></th><td>'
			. '<input type="text" id="mcp-app-company" class="regular-text" value="' . esc_attr((string)($o['org_company'] ?? '')) . '">'
			. ' <span class="description">展示在 App「关于」页</span></td></tr>';
		echo '<tr><th><label for="mcp-app-contact">联系方式</label></th><td>'
			. '<input type="text" id="mcp-app-contact" class="regular-text" value="' . esc_attr((string)($o['org_contact'] ?? '')) . '">'
			. ' <span class="description">邮箱或电话</span></td></tr>';
		echo '<tr><th><label for="mcp-app-privacy">隐私政策链接</label></th><td>'
			. '<input type="url" id="mcp-app-privacy" class="regular-text" value="' . esc_attr((string)($o['org_privacy_url'] ?? '')) . '">'
			. ' <span class="description">上架应用商店通常要求</span></td></tr>';
		echo '<tr><th><label for="mcp-app-copyright">版权声明</label></th><td>'
			. '<input type="text" id="mcp-app-copyright" class="regular-text" value="' . esc_attr((string)($o['org_copyright'] ?? '')) . '">'
			. ' <span class="description">留空自动生成「© 年份 站点名」</span></td></tr>';
		echo '<tr><th><label for="mcp-app-ver">版本号</label></th><td>'
			. '<input type="text" id="mcp-app-ver" class="small-text" placeholder="1.0.0" value="">'
			. ' <input type="number" id="mcp-app-build" class="small-text" placeholder="1" min="1">'
			. ' <span class="description">版本名 + 构建号，留空沿用模板版本</span></td></tr>';
		echo '</tbody></table>';

		echo '<p><button type="button" class="button button-primary" id="mcp-build-go"' . ($blockers ? ' disabled' : '') . '>开始打包</button>'
			. ' <span id="mcp-build-state" style="margin-left:10px"></span></p>';
		echo '<div id="mcp-build-result"></div>';

		echo '</div>';

		/* 交互：上传图标 → 提交 → 轮询 → 出下载按钮 */
		echo '<script>
		(function(){
			var AJAX = ' . wp_json_encode($ajax) . ', NONCE = ' . wp_json_encode($nonce) . ';
			var go = document.getElementById("mcp-build-go");
			if (!go) return;
			var st = document.getElementById("mcp-build-state");
			var res = document.getElementById("mcp-build-result");
			var iconData = "";

			document.getElementById("mcp-app-icon").addEventListener("change", function(){
				var f = this.files[0];
				if (!f) { iconData = ""; return; }
				var r = new FileReader();
				r.onload = function(){ iconData = r.result; };
				r.readAsDataURL(f);
			});

			function post(action, data){
				var b = new URLSearchParams();
				b.append("action", action);
				b.append("_mcp_nonce", NONCE);
				for (var k in data) b.append(k, data[k]);
				return fetch(AJAX, { method: "POST", credentials: "include",
					headers: {"Content-Type":"application/x-www-form-urlencoded"}, body: b.toString()
				}).then(function(r){ return r.json(); });
			}

			go.addEventListener("click", function(){
				go.disabled = true;
				st.textContent = "提交中…";
				res.innerHTML = "";
				post("mobile_community_build_app", {
					name:      document.getElementById("mcp-app-name").value,
					icon:      iconData,
					slogan:    document.getElementById("mcp-app-slogan").value,
					company:   document.getElementById("mcp-app-company").value,
					contact:   document.getElementById("mcp-app-contact").value,
					privacy:   document.getElementById("mcp-app-privacy").value,
					copyright: document.getElementById("mcp-app-copyright").value,
					version:   document.getElementById("mcp-app-ver").value,
					build:     document.getElementById("mcp-app-build").value
				}).then(function(r){
					if (!r || r.code !== 200) {
						st.textContent = "";
						res.innerHTML = "<div class=\"notice notice-error inline\"><p>" + ((r && r.msg) || "提交失败") + "</p></div>";
						go.disabled = false;
						return;
					}
					poll(r.data.task);
				}).catch(function(){
					st.textContent = "";
					res.innerHTML = "<div class=\"notice notice-error inline\"><p>网络异常</p></div>";
					go.disabled = false;
				});
			});

			function poll(task){
				var tries = 0;
				var tick = function(){
					tries++;
					post("mobile_community_build_status", { task: task }).then(function(r){
						var d = (r && r.data) || {};
						if (d.state === "building" || d.state === "queued") {
							st.textContent = (d.state === "queued" ? "排队中" : "构建中") + " " + (d.progress || 0) + "%（约需 40-60 秒）";
						}
						if (d.state === "done") {
							st.textContent = "";
							res.innerHTML = "<div class=\"notice notice-success\"><p><b>打包完成</b>（" +
								Math.round((d.size || 0) / 1024) + " KB）</p><p>" +
								"<a class=\"button button-primary\" href=\"" + d.download + "\" target=\"_blank\">下载 APK</a></p>" +
								"<p class=\"description\">把这个 APK 发给用户安装即可。Android 首次安装需要允许「未知来源」。</p></div>";
							go.disabled = false;
							return;
						}
						if (d.state === "failed") {
							st.textContent = "";
							res.innerHTML = "<div class=\"notice notice-error\"><p>构建失败：" + (d.msg || "") + "</p></div>";
							go.disabled = false;
							return;
						}
						if (tries > 100) {
							st.textContent = "";
							res.innerHTML = "<div class=\"notice notice-error inline\"><p>超时，请到打包服务查看日志</p></div>";
							go.disabled = false;
							return;
						}
						setTimeout(tick, 3000);
					}).catch(function(){ setTimeout(tick, 5000); });
				};
				tick();
			}
		})();
		</script>';
	}

	public static function page() {
		$o = mcp_get_opt();
		$nonce = wp_create_nonce('mcp_save');
		$icons = array('home','grid','shop','msg','me','star','link','file','cat','vip');
		$cleared = isset($_GET['mcp_cache_cleared']) ? '<div class="notice notice-success is-dismissible"><p>缓存已清除</p></div>' : '';
		echo '<div class="wrap"><h1>移动端社区面板 <code>v' . esc_html(MCP_VER) . '</code></h1>' . $cleared . '
		<p class="description">适配子比主题；AJAX 接口复用子比原生权限/付费/VIP 判断；不修改子比文件、不建表。自建页面权限由子比控制，插件只做跳转。</p>
		<form method="post"><input type="hidden" name="mcp_nonce" value="' . $nonce . '">';

		echo '<h2 class="title">基础</h2><table class="form-table">';
		echo '<tr><th>总开关</th><td><label><input type="checkbox" name="o[enabled]" value="1" ' . checked($o['enabled'], 1, false) . '> 启用移动端面板（电脑端自动隐藏）</label></td></tr>';
		echo '<tr><th>Tab 数量上限</th><td><input type="number" name="o[max_tabs]" min="3" max="8" value="' . esc_attr($o['max_tabs']) . '"> <span class="description">防止底部排版挤坏，建议 ≤6</span></td></tr>';
		echo '<tr><th>发布按钮</th><td><input type="url" class="regular-text" name="o[post_contribute]" value="' . esc_attr($o['post_contribute']) . '" placeholder="留空=子比原生投稿 URL"> <span class="description">游客与无投稿权限用户自动隐藏加号</span></td></tr>';
		echo '</table>';

		echo '<h2 class="title">首页</h2><table class="form-table">';
		echo '<tr><th>每页条数</th><td><input type="number" name="o[per_page]" min="4" max="40" value="' . esc_attr($o['per_page']) . '"></td></tr>';
		echo '<tr><th>下拉刷新</th><td><label><input type="checkbox" name="o[pull_refresh]" value="1" ' . checked($o['pull_refresh'], 1, false) . '> 开启</label></td></tr>';
		echo '<tr><th>顶部标签栏</th><td><label><input type="checkbox" name="o[home_tabs]" value="1" ' . checked($o['home_tabs'], 1, false) . '> 开启首页顶部标签切换</label></td></tr>';
		foreach (array('all'=>'全部','post'=>'文章','pay'=>'付费资源','shop'=>'商城商品','forum'=>'论坛帖子') as $k => $l) {
			echo '<tr><th>标签：' . $l . '</th><td><label><input type="checkbox" name="o[home_page_tabs][' . $k . ']" value="1" ' . checked(!empty($o['home_page_tabs'][$k]), true, false) . '> 展示</label></td></tr>';
		}
		echo '<tr><th>图片懒加载</th><td><label><input type="checkbox" name="o[lazy]" value="1" ' . checked($o['lazy'], 1, false) . '> 卡片封面懒加载</label></td></tr>';
		echo '</table>';

		echo '<h2 class="title">公告（圈子页顶部横幅）</h2><table class="form-table">';
		echo '<tr><th>公告开关</th><td><label><input type="checkbox" name="o[notice_on]" value="1" ' . checked($o['notice_on'], 1, false) . '> 显示公告横幅</label></td></tr>';
		echo '<tr><th>公告内容</th><td><input type="text" class="regular-text" name="o[notice_content]" value="' . esc_attr($o['notice_content']) . '"></td></tr>';
		echo '<tr><th>公告跳转</th><td><input type="url" class="regular-text" name="o[notice_url]" value="' . esc_attr($o['notice_url']) . '" placeholder="可空"></td></tr>';
		echo '</table>';

		echo '<h2 class="title">样式</h2><table class="form-table">';
		echo '<tr><th>强调色</th><td><input type="color" name="o[accent]" value="' . esc_attr($o['accent'] ?: '#409eff') . '"> <span class="description">清空保存=跟随子比主题主色</span></td></tr>';
		echo '<tr><th>卡片圆角(px)</th><td><input type="number" name="o[radius]" min="0" max="30" value="' . esc_attr($o['radius']) . '"> <span class="description">0=跟随子比 --main-radius</span></td></tr>';
		echo '<tr><th>卡片间距(px)</th><td><input type="number" name="o[gap]" min="6" max="24" value="' . esc_attr($o['gap']) . '"></td></tr>';
		echo '<tr><th>占位图 URL</th><td><input type="url" class="regular-text" name="o[placeholder]" value="' . esc_attr($o['placeholder']) . '"> <span class="description">无特色图时使用；空=内置占位图</span></td></tr>';
		echo '</table>';

		echo '<h2 class="title">接口地址（切换后端只改这里）</h2><table class="form-table">';
		echo '<tr><th>地址模式</th><td><select name="o[api_mode]">
			<option value="local"' . selected($o['api_mode'], 'local', false) . '>本站 admin-ajax（默认，插件与后端同站）</option>
			<option value="proxy"' . selected($o['api_mode'], 'proxy', false) . '>Nginx 代理路径 /mcp-api/（推荐：换后端只改 Nginx）</option>
			<option value="custom"' . selected($o['api_mode'], 'custom', false) . '>自定义完整地址（后端独立域名/IP，需后端开 CORS）</option>
		</select></td></tr>';
		echo '<tr><th>自定义地址</th><td><input type="url" class="regular-text" name="o[api_base]" value="' . esc_attr($o['api_base']) . '" placeholder="https://api.xxx.com/wp-admin/admin-ajax.php"> <span class="description">仅“自定义完整地址”模式生效；其余两种此栏留空</span></td></tr>';
		echo '</table>';

		echo '<h2 class="title">缓存与调试</h2><table class="form-table">';
		echo '<tr><th>列表缓存</th><td><label><input type="checkbox" name="o[cache_on]" value="1" ' . checked($o['cache_on'], 1, false) . '> 开启（游客列表请求缓存 5 分钟）</label> <a class="button" href="' . wp_nonce_url(admin_url('admin.php?page=mcp-panel&mcp_clear_cache=1'), 'mcp_clear_cache') . '">清除缓存</a></td></tr>';
		echo '<tr><th>调试模式</th><td><label><input type="checkbox" name="o[debug]" value="1" ' . checked($o['debug'], 1, false) . '> 开启（接口返回 debug 信息 + 前端控制台打印；<b style="color:#d63638">正式环境务必关闭</b>）</label></td></tr>';
		echo '</table>';

		echo '<h2 class="title">底部 Tab 管理（拖拽行排序，排序即生效）</h2>
		<table class="widefat striped"><thead><tr><th style="width:36px">⇅</th><th>名称</th><th>图标</th><th>排序</th><th>启用</th></tr></thead><tbody class="mcp-sortable">';
		foreach ($o['tabs'] as $i => $t) {
			echo '<tr data-idx="' . $i . '"><td style="cursor:grab">⠿</td>
				<td><input type="text" name="o[tabs][' . $i . '][name]" value="' . esc_attr($t['name']) . '"></td>
				<td><select name="o[tabs][' . $i . '][icon]">';
			foreach ($icons as $ic) echo '<option value="' . $ic . '" ' . selected($t['icon'], $ic, false) . '>' . $ic . '</option>';
			echo '</select></td>
				<td><input type="number" class="mcp-sort" name="o[tabs][' . $i . '][sort]" value="' . esc_attr($t['sort'] ?? $i + 1) . '" style="width:64px"></td>
				<td><input type="hidden" name="o[tabs][' . $i . '][id]" value="' . esc_attr($t['id']) . '"><label><input type="checkbox" name="o[tabs][' . $i . '][on]" value="1" ' . checked($t['on'], 1, false) . '> 显示</label></td></tr>';
		}
		echo '</tbody></table>';

		echo '<h2 class="title" style="margin-top:18px">自定义 Tab（页面 / 外部链接）</h2>
		<table class="widefat striped"><thead><tr><th style="width:36px">⇅</th><th>名称</th><th>图标(名称/图片URL)</th><th>类型</th><th>绑定</th><th>排序</th><th>启用</th><th>删除</th></tr></thead><tbody class="mcp-sortable" id="mcp-custom-tabs">';
		$pagesJs = array();
		foreach (self::pages() as $pid => $pt) if ($pid) $pagesJs[$pid] = $pt;
		foreach ((array)$o['custom_tabs'] as $i => $t) {
			self::custom_tab_row($i, $t, $pagesJs);
		}
		echo '</tbody></table><p><button type="button" class="button" onclick="mcpAddCustomTab()">+ 新增自定义 Tab</button> <span class="description">新增页面后刷新本页即可在下拉中选择；页面列表实时读取，无硬编码</span></p>';

		echo '<h2 class="title" style="margin-top:18px">圈子板块管理（拖拽行排序；数据源：文章分类/商城分类/论坛版块/独立页面/外链）</h2>
		<table class="widefat striped"><thead><tr><th style="width:36px">⇅</th><th>名称</th><th>图标</th><th>数据源</th><th>目标</th><th>排序</th><th>启用</th><th>删除</th></tr></thead><tbody class="mcp-sortable" id="mcp-boards">';
		foreach ((array)$o['boards'] as $i => $b) self::board_row($i, $b);
		echo '</tbody></table><p><button type="button" class="button button-primary" onclick="mcpAddBoard()">+ 新增板块</button></p>';

		echo '<h2 class="title" style="margin-top:18px">页面 ID 绑定</h2><table class="form-table">';
		echo '<tr><th>消息中心页面</th><td>' . wp_dropdown_pages(array('name'=>'o[msg_page_id]','selected'=>$o['msg_page_id'],'echo'=>0,'show_option_none'=>'— 不选（用子比原生消息中心）—')) . '</td></tr>';
		echo '<tr><th>个人中心页面</th><td>' . wp_dropdown_pages(array('name'=>'o[user_center_page_id]','selected'=>$o['user_center_page_id'],'echo'=>0,'show_option_none'=>'— 不选 —')) . '</td></tr>';
		echo '</table>';

		echo '<p style="margin-top:24px"><button type="submit" class="button button-primary button-hero">保存全部设置</button></p></form></div>';
		// 前端交互脚本（新增行）
		$pagesJson = wp_json_encode($pagesJs);
		$iconsJson = wp_json_encode($icons);
		echo "<script>
		var MCP_PAGES = $pagesJson, MCP_ICONS = $iconsJson, MCP_TIDS = " . wp_json_encode(array(
			'forum' => self::term_list('forum'), 'cat' => self::term_list('cat'), 'shop' => self::term_list('shop'),
		)) . ";
		function mcpOpts(list, cur){ var h=''; for (var k in list) h += '<option value=\"'+k+'\"'+(String(cur)===String(k)?' selected':'')+'>'+list[k]+'</option>'; return h; }
		function mcpNextIdx(id){ var tb=document.getElementById(id); return tb.querySelectorAll('tr[data-idx]').length; }
		function mcpCustomRow(i,t){
			return '<tr data-idx=\"'+i+'\"><td style=\"cursor:grab\">⠿</td>'
			+'<td><input type=\"text\" name=\"o[custom_tabs]['+i+'][name]\" value=\"'+(t.name||'新 Tab')+'\"></td>'
			+'<td><input type=\"text\" name=\"o[custom_tabs]['+i+'][icon]\" value=\"'+(t.icon||'link')+'\" size=\"12\"></td>'
			+'<td><select onchange=\"this.closest(\\'tr\\').querySelector(\\'.mcp-bind\\').style.display=this.value===\\'url\\'?\\'\\':\\'none\\';this.closest(\\'tr\\').querySelector(\\'.mcp-bindp\\').style.display=this.value===\\'page\\'?\\'\\':\\'none\\'\">'
			+'<option value=\"page\"'+(t.url?'':' selected')+'>独立页面</option><option value=\"url\"'+(t.url?' selected':'')+'>外部链接</option></select></td>'
			+'<td><span class=\"mcp-bindp\" style=\"display:'+(t.url?'none':'')+'\"><select name=\"o[custom_tabs]['+i+'][page_id]\">'+mcpOpts(MCP_PAGES, t.page_id||0)+'</select></span>'
			+'<span class=\"mcp-bind\" style=\"display:'+(t.url?'':'none')+'\"><input type=\"url\" name=\"o[custom_tabs]['+i+'][url]\" value=\"'+(t.url||'')+'\" size=\"24\" placeholder=\"https://\"></span></td>'
			+'<td><input type=\"number\" class=\"mcp-sort\" name=\"o[custom_tabs]['+i+'][sort]\" value=\"'+(t.sort||i+1)+'\" style=\"width:60px\"></td>'
			+'<td><input type=\"checkbox\" name=\"o[custom_tabs]['+i+'][on]\" value=\"1\"'+(t.on?' checked':'')+'></td>'
			+'<td><button type=\"button\" class=\"button\" onclick=\"this.closest(\\'tr\\').remove()\">删除</button></td></tr>';
		}
		function mcpAddCustomTab(){ var i = mcpNextIdx('mcp-custom-tabs'); document.getElementById('mcp-custom-tabs').insertAdjacentHTML('beforeend', mcpCustomRow(i, {})); }
		function mcpBoardRow(i,b){
			var tids = MCP_TIDS[b.src] || {};
			return '<tr data-idx=\"'+i+'\"><td style=\"cursor:grab\">⠿</td>'
			+'<td><input type=\"text\" name=\"o[boards]['+i+'][name]\" value=\"'+(b.name||'新板块')+'\"></td>'
			+'<td><input type=\"text\" name=\"o[boards]['+i+'][icon]\" value=\"'+(b.icon||'cat')+'\" size=\"12\"></td>'
			+'<td><select name=\"o[boards]['+i+'][src]\" onchange=\"var s=this.closest(\\'tr\\').querySelector(\\'.mcp-tid\\'); s.innerHTML=mcpOpts(this.value===\\'url\\'?{}:this.value===\\'page\\'?MCP_PAGES:(MCP_TIDS[this.value]||{}), 0); s.closest(\\'td\\').querySelector(\\'.mcp-url\\').style.display=this.value===\\'url\\'?\\'\\':\\'none\\'\">'
			+'<option value=\"cat\"'+(b.src==='cat'?' selected':'')+'>文章分类</option>'
			+'<option value=\"shop\"'+(b.src==='shop'?' selected':'')+'>商城分类</option>'
			+'<option value=\"forum\"'+(b.src==='forum'?' selected':'')+'>论坛版块</option>'
			+'<option value=\"page\"'+(b.src==='page'?' selected':'')+'>独立页面</option>'
			+'<option value=\"url\"'+(b.src==='url'?' selected':'')+'>外部链接</option></select></td>'
			+'<td><select class=\"mcp-tid\" name=\"o[boards]['+i+'][tid]\">'+mcpOpts(b.src==='url'?{}:(b.src==='page'?MCP_PAGES:(MCP_TIDS[b.src]||{})), b.tid||0)+'</select>'
			+'<input type=\"url\" class=\"mcp-url\" name=\"o[boards]['+i+'][url]\" value=\"'+(b.url||'')+'\" size=\"22\" placeholder=\"https://\" style=\"display:'+(b.src==='url'?'':'none')+'\"></td>'
			+'<td><input type=\"number\" class=\"mcp-sort\" name=\"o[boards]['+i+'][sort]\" value=\"'+(b.sort||i+1)+'\" style=\"width:60px\"></td>'
			+'<td><input type=\"checkbox\" name=\"o[boards]['+i+'][on]\" value=\"1\"'+(b.on?' checked':'')+'></td>'
			+'<td><button type=\"button\" class=\"button\" onclick=\"this.closest(\\'tr\\').remove()\">删除</button></td></tr>';
		}
		function mcpAddBoard(){ var i = mcpNextIdx('mcp-boards'); document.getElementById('mcp-boards').insertAdjacentHTML('beforeend', mcpBoardRow(i, {})); }
		</script>";
	}

	private static function custom_tab_row($i, $t, $pagesJs) {
		$isUrl = !empty($t['url']);
		echo '<tr data-idx="' . $i . '"><td style="cursor:grab">⠿</td>
		<td><input type="text" name="o[custom_tabs][' . $i . '][name]" value="' . esc_attr($t['name'] ?? '') . '"></td>
		<td><input type="text" name="o[custom_tabs][' . $i . '][icon]" value="' . esc_attr($t['icon'] ?? 'link') . '" size="12"></td>
		<td><select onchange="var b=this.closest(\'tr\');b.querySelector(\'.mcp-bindp\').style.display=this.value===\'page\'?\'\':\'none\';b.querySelector(\'.mcp-bind\').style.display=this.value===\'url\'?\'\':\'none\'">
			<option value="page"' . (!$isUrl ? ' selected' : '') . '>独立页面</option><option value="url"' . ($isUrl ? ' selected' : '') . '>外部链接</option></select></td>
		<td><span class="mcp-bindp" style="display:' . ($isUrl ? 'none' : '') . '">' . wp_dropdown_pages(array('name' => "o[custom_tabs][$i][page_id]", 'selected' => $t['page_id'] ?? 0, 'echo' => 0, 'show_option_none' => '— 不选 —')) . '</span>
			<span class="mcp-bind" style="display:' . ($isUrl ? '' : 'none') . '"><input type="url" name="o[custom_tabs][' . $i . '][url]" value="' . esc_attr($t['url'] ?? '') . '" size="24"></span></td>
		<td><input type="number" class="mcp-sort" name="o[custom_tabs][' . $i . '][sort]" value="' . esc_attr($t['sort'] ?? $i + 1) . '" style="width:60px"></td>
		<td><input type="checkbox" name="o[custom_tabs][' . $i . '][on]" value="1" ' . checked(!empty($t['on']), true, false) . '></td>
		<td><button type="button" class="button" onclick="this.closest(\'tr\').remove()">删除</button></td></tr>';
	}

	private static function board_row($i, $b) {
		$src = $b['src'] ?? 'cat';
		echo '<tr data-idx="' . $i . '"><td style="cursor:grab">⠿</td>
		<td><input type="text" name="o[boards][' . $i . '][name]" value="' . esc_attr($b['name'] ?? '') . '"></td>
		<td><input type="text" name="o[boards][' . $i . '][icon]" value="' . esc_attr($b['icon'] ?? 'cat') . '" size="12"></td>
		<td><select name="o[boards][' . $i . '][src]" onchange="var b=this.closest(\'tr\');var s=b.querySelector(\'.mcp-tid\');s.innerHTML=mcpOpts(this.value===\'url\'?{}:(this.value===\'page\'?MCP_PAGES:(MCP_TIDS[this.value]||{})),0);b.querySelector(\'.mcp-url\').style.display=this.value===\'url\'?\'\':\'none\'">';
		foreach (array('cat' => '文章分类', 'shop' => '商城分类', 'forum' => '论坛版块', 'page' => '独立页面', 'url' => '外部链接') as $k => $l) {
			echo '<option value="' . $k . '"' . selected($src, $k, false) . '>' . $l . '</option>';
		}
		echo '</select></td>
		<td><select class="mcp-tid" name="o[boards][' . $i . '][tid]">' . self::tid_options($src, $b['tid'] ?? 0) . '</select>
			<input type="url" class="mcp-url" name="o[boards][' . $i . '][url]" value="' . esc_attr($b['url'] ?? '') . '" size="22" style="display:' . ($src === 'url' ? '' : 'none') . '"></td>
		<td><input type="number" class="mcp-sort" name="o[boards][' . $i . '][sort]" value="' . esc_attr($b['sort'] ?? $i + 1) . '" style="width:60px"></td>
		<td><input type="checkbox" name="o[boards][' . $i . '][on]" value="1" ' . checked(!empty($b['on']), true, false) . '></td>
		<td><button type="button" class="button" onclick="this.closest(\'tr\').remove()">删除</button></td></tr>';
	}

	public static function term_list($type) {
		$out = array();
		if ($type === 'forum') {
			foreach (get_posts(array('post_type' => 'plate', 'posts_per_page' => 300, 'post_status' => 'publish', 'orderby' => 'menu_order')) as $pl) {
				$out[$pl->ID] = $pl->post_title . " (版块)";
			}
			return $out;
		}
		$tax = $type === 'shop' ? 'shop_cat' : 'category';
		if (!taxonomy_exists($tax)) return $out;
		foreach (get_terms(array('taxonomy' => $tax, 'hide_empty' => false, 'number' => 300)) as $t) {
			if (is_wp_error($t)) continue;
			$out[$t->term_id] = $t->name . " ($tax)";
		}
		return $out;
	}

	public static function tid_options($src, $cur) {
		$list = $src === 'page' ? self::pages() : self::term_list($src);
		unset($list[0]);
		$h = '';
		foreach ($list as $id => $label) $h .= '<option value="' . esc_attr($id) . '"' . selected((string)$cur, (string)$id, false) . '>' . esc_html($label) . '</option>';
		return $h ?: '<option value="0">— 暂无可选目标 —</option>';
	}

	public static function save() {
		// 清除缓存独立动作
		if (isset($_GET['mcp_clear_cache']) && current_user_can('manage_options') && wp_verify_nonce($_GET['_wpnonce'] ?? '', 'mcp_clear_cache')) {
			self::clear_cache();
			wp_safe_redirect(admin_url('admin.php?page=mcp-panel&mcp_cache_cleared=1'));
			exit;
		}
		if (!isset($_POST['mcp_nonce']) || !wp_verify_nonce($_POST['mcp_nonce'], 'mcp_save')) return;
		if (!current_user_can('manage_options')) return;

		$in = isset($_POST['o']) && is_array($_POST['o']) ? wp_unslash($_POST['o']) : array();
		$o = mcp_get_opt();
		foreach (array('enabled','desktop_hide','pull_refresh','home_tabs','lazy','notice_on','cache_on','debug') as $k) $o[$k] = !empty($in[$k]) ? 1 : 0;
		foreach (array('max_tabs','per_page','radius','gap') as $k) $o[$k] = max(0, intval($in[$k] ?? $o[$k]));
		foreach (array('accent','placeholder','post_contribute','notice_url') as $k) $o[$k] = esc_url_raw(trim($in[$k] ?? $o[$k]));
		$o['api_mode'] = in_array($in['api_mode'] ?? 'local', array('local','proxy','custom'), true) ? $in['api_mode'] : 'local';
		$o['notice_content'] = sanitize_text_field($in['notice_content'] ?? $o['notice_content']);
		$o['sale_meta_key']  = sanitize_key($in['sale_meta_key'] ?? $o['sale_meta_key']);
		$o['msg_page_id']         = intval($in['msg_page_id'] ?? 0);
		$o['user_center_page_id'] = intval($in['user_center_page_id'] ?? 0);

		if (isset($in['tabs']) && is_array($in['tabs'])) {
			foreach ($in['tabs'] as $i => $t) {
				$o['tabs'][$i]['name'] = sanitize_text_field($t['name'] ?? '');
				$o['tabs'][$i]['icon'] = sanitize_key($t['icon'] ?? 'link');
				$o['tabs'][$i]['sort'] = intval($t['sort'] ?? $i + 1);
				$o['tabs'][$i]['on']   = !empty($t['on']) ? 1 : 0;
			}
		}
		$o['custom_tabs'] = self::clean_rows($in['custom_tabs'] ?? array());
		$o['boards']      = self::clean_rows($in['boards'] ?? array());
		if (isset($in['home_page_tabs']) && is_array($in['home_page_tabs'])) {
			foreach (array('all','post','pay','shop','forum') as $k) $o['home_page_tabs'][$k] = !empty($in['home_page_tabs'][$k]) ? 1 : 0;
		}
		update_option('mcp_options', $o);
		if (class_exists('MCP_Ajax')) MCP_Ajax::flush_circles_cache(); // 设置变更即刻清配置缓存
		self::clear_cache(); // 配置变更即清列表缓存，保证板块/Tab 立即生效
		add_settings_error('mcp', 'saved', '设置已保存，缓存已刷新', 'updated');
	}

	public static function clear_cache() {
		global $wpdb;
		$wpdb->query("DELETE FROM {$wpdb->options} WHERE option_name LIKE '\\_\\_transient\\_mcp\\_list\\_%' OR option_name LIKE '\\_\\_transient\\_timeout\\_mcp\\_list\\_%'");
		$wpdb->query("DELETE FROM {$wpdb->options} WHERE option_name LIKE '_transient_mcp_list_%' OR option_name LIKE '_transient_timeout_mcp_list_%'");
	}

	private static function clean_rows($rows) {
		$out = array();
		foreach ((array)$rows as $r) {
			if (!is_array($r)) continue;
			$out[] = array(
				'name'    => sanitize_text_field($r['name'] ?? ''),
				'icon'    => ($r['icon'] ?? ''),
				'src'     => in_array($r['src'] ?? '', array('cat','shop','forum','page','url'), true) ? $r['src'] : 'cat',
				'tid'     => intval($r['tid'] ?? 0),
				'page_id' => intval($r['page_id'] ?? 0),
				'url'     => esc_url_raw($r['url'] ?? ''),
				'sort'    => intval($r['sort'] ?? 0),
				'on'      => !empty($r['on']) ? 1 : 0,
			);
		}
		usort($out, function ($a, $b) { return $a['sort'] - $b['sort']; });
		return $out;
	}
}
