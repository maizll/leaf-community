/*! 移动端社区面板 v2.0.0 — 零依赖 vanilla JS；admin-ajax 驱动；IIFE 隔离 */
(function () {
	'use strict';
	if (!window.MCP_BOOT) return;

	var AJAX = MCP_BOOT.ajax;
	var NONCE = MCP_BOOT.nonce;
	var DEBUG = !!MCP_BOOT.debug;
	var PLACEHOLDER = MCP_BOOT.placeholder || '';
	var CFG = null; // get_circles 结果
	var state = { tab: 'home', feedType: 'all', tax: 0, page: 1, loading: false, hasMore: true };
	var view, tabbar, fabEl, appEl;
	var esc = function (s) { return String(s == null ? '' : s).replace(/[&<>"']/g, function (c) { return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]; }); };

	function log() { if (DEBUG) console.log.apply(console, ['[MCP]'].concat([].slice.call(arguments))); }

	/** 调用 admin-ajax 接口（固定 JSON：code/msg/data/has_more/total） */
	function api(action, params) {
		var fd = new FormData();
		fd.append('action', action);
		fd.append('_mcp_nonce', NONCE);
		Object.keys(params || {}).forEach(function (k) { fd.append(k, params[k]); });
		var t0 = performance.now();
		return fetch(AJAX, { method: 'POST', credentials: 'same-origin', body: fd })
			.then(function (r) { return r.json(); })
			.then(function (j) {
				log(action, Math.round(performance.now() - t0) + 'ms', j);
				if (j.code !== 200) return Promise.reject(new Error(j.msg || '接口错误 code=' + j.code));
				return j;
			});
	}

	function icon(v) {
		if (/^https?:\/\//.test(v || '')) return '<img class="mcp-ic" src="' + esc(v) + '" alt="" />';
		return v ? '<span class="mcp-ic" data-mcp-ic="' + esc(v) + '"></span>' : '';
	}

	document.addEventListener('DOMContentLoaded', init);
	function init() {
		appEl = document.getElementById('mcp-app');
		if (!appEl) return;
		view = document.getElementById('mcp-view');
		tabbar = document.getElementById('mcp-tabbar');
		fabEl = document.getElementById('mcp-fab');

		api('mobile_community_get_circles').then(function (j) {
			CFG = j.data;
			applyStyle();
			renderTabs();
			renderHome(true);
			bindFab();
			bindShopFilters();
			appEl.classList.add('mcp-open');
			document.body.classList.add('mcp-body-open');
			appEl.setAttribute('aria-hidden', 'false');
		}).catch(function (e) { console.error('[MCP] 配置加载失败', e); appEl.style.display = 'none'; });

		view.addEventListener('click', delegate);
		tabbar.addEventListener('click', delegate);
		view.addEventListener('scroll', onScrollMore);
	}

	function applyStyle() {
		appEl.style.setProperty('--mcp-radius', (CFG.radius || 0) + 'px');
		appEl.style.setProperty('--mcp-gap', (CFG.gap || 10) + 'px');
		if (CFG.accent) appEl.style.setProperty('--mcp-accent', CFG.accent);
		if (CFG.placeholder) PLACEHOLDER = CFG.placeholder;
	}

	/* ---------------------------------------------------------------- 底部 Tab */
	function renderTabs() {
		var html = '';
		CFG.tabs.forEach(function (t, i) {
			if (i === 2) html += '<span class="mcp-tab-fab-gap" aria-hidden="true"></span>';
			html += '<a class="mcp-tab' + (i === 0 ? ' mcp-on' : '') + '" href="javascript:;" data-tab="' + esc(t.id) + '" data-url="' + esc(t.url || '') + '">' + icon(t.icon) + '<span>' + esc(t.name) + '</span></a>';
		});
		tabbar.innerHTML = html;
		// 游客隐藏加号；有权限时显示（postUrl 由接口按子比投稿权限过滤）
		fabEl.hidden = !CFG.isLogin || !CFG.postUrl;
	}

	function delegate(e) {
		var a = e.target.closest('[data-tab],[data-url],[data-page]');
		if (!a) return;
		if (a.dataset.page) { window.location.href = a.dataset.page; return; }
		if (a.dataset.url) { e.preventDefault(); window.location.href = a.dataset.url; return; }
		var tab = a.dataset.tab;
		if (!tab) return;
		e.preventDefault();
		switchTab(tab);
	}

	function switchTab(tab) {
		state.tab = tab;
		tabbar.querySelectorAll('.mcp-tab').forEach(function (el) { el.classList.toggle('mcp-on', el.dataset.tab === tab); });
		view.scrollTop = 0;
		if (tab === 'home') { state.feedType = CFG.homeTabs[0] ? CFG.homeTabs[0].id : 'all'; renderHome(true); }
		else if (tab === 'boards') renderBoards();
		else if (tab === 'shop') { state.feedType = 'shop'; renderHome(true, true); }
		else if (tab === 'msg') renderMsg();
		else if (tab === 'me') renderMe();
		else {
			var el = tabbar.querySelector('[data-tab="' + tab + '"]');
			if (el && el.dataset.url) window.location.href = el.dataset.url;
			else renderHome(true);
		}
	}

	/* ---------------------------------------------------------------- 首页/商城：瀑布流 */
	function topTabsHtml() {
		if (!CFG.homeTabsOn) return '';
		var h = '<div class="mcp-hometabs">';
		CFG.homeTabs.forEach(function (t) {
			h += '<button class="mcp-htab' + (t.id === state.feedType ? ' mcp-on' : '') + '" data-htab="' + t.id + '">' + esc(t.name) + '</button>';
		});
		return h + '</div>';
	}

	function renderHome(reset, isShop) {
		if (reset) { state.page = 1; state.hasMore = true; }
		var html = topTabsHtml();
		if (isShop) html += shopFiltersHtml();
		html += '<div class="mcp-waterfall" id="mcp-wf"></div><div class="mcp-more" id="mcp-more"></div>';
		view.innerHTML = html;
		view.querySelectorAll('[data-htab]').forEach(function (b) {
			b.addEventListener('click', function () {
				state.feedType = b.dataset.htab;
				view.querySelectorAll('.mcp-htab').forEach(function (x) { x.classList.toggle('mcp-on', x === b); });
				state.page = 1; state.hasMore = true;
				var wf = document.getElementById('mcp-wf'); if (wf) wf.innerHTML = '';
				loadFeed();
			});
		});
		if (CFG.pullRefresh && state.feedType !== 'shop') bindPull();
		loadFeed();
	}

	/** 商城筛选条：价格区间 + 库存（服务端接口过滤） */
	function shopFiltersHtml() {
		return '<div class="mcp-shopfilter">'
			+ '<input type="number" id="mcp-pmin" placeholder="最低价" inputmode="decimal"> '
			+ '<span class="mcp-sf-sep">—</span> '
			+ '<input type="number" id="mcp-pmax" placeholder="最高价" inputmode="decimal"> '
			+ '<label class="mcp-sf-stock"><input type="checkbox" id="mcp-stock"> 有库存</label> '
			+ '<button class="mcp-sf-btn" id="mcp-apply">筛选</button></div>';
	}

	function bindShopFilters() {
		view.addEventListener('click', function (e) {
			if (e.target.id !== 'mcp-apply') return;
			state.page = 1; state.hasMore = true;
			var wf = document.getElementById('mcp-wf'); if (wf) wf.innerHTML = '';
			loadFeed();
		});
	}

	function loadFeed() {
		if (state.loading) return;
		state.loading = true;
		var more = document.getElementById('mcp-more');
		var wf = document.getElementById('mcp-wf');
		if (more) more.innerHTML = '<span class="mcp-spin"></span>加载中…';
		var params = {
			type: state.feedType,
			page: state.page,
			per_page: 10
		};
		if (state.feedType === 'shop') {
			var pmin = document.getElementById('mcp-pmin'), pmax = document.getElementById('mcp-pmax'), stk = document.getElementById('mcp-stock');
			if (pmin && pmin.value !== '') params.min_price = pmin.value;
			if (pmax && pmax.value !== '') params.max_price = pmax.value;
			if (stk && stk.checked) params.in_stock = 1;
		}
		api('mobile_community_get_list', params).then(function (j) {
			state.hasMore = !!j.has_more;
			var html = '';
			(j.data || []).forEach(function (it) { html += cardHtml(it); });
			if (wf && html) wf.insertAdjacentHTML('beforeend', html);
			bindCartBtns();
			if (more) {
				if (!(j.data || []).length && state.page === 1) more.innerHTML = '<span class="mcp-empty">这里还没有内容</span>';
				else more.innerHTML = state.hasMore ? '' : '— 没有更多了 —';
			}
			state.page++;
			state.loading = false;
			if (CFG.lazy) lazyWatch();
		}).catch(function (e) {
			state.loading = false;
			if (more) more.innerHTML = '<span class="mcp-err">加载失败：' + esc(e.message) + '</span> <button class="mcp-retry" onclick="document.dispatchEvent(new CustomEvent(\'mcp-retry\'))">重试</button>';
		});
	}
	document.addEventListener('mcp-retry', function () { loadFeed(); });

	/** 懒加载：IntersectionObserver，图片进入视口再赋 src */
	var lazyIO = null;
	function lazyWatch() {
		if (!('IntersectionObserver' in window) || !CFG.lazy) {
			view.querySelectorAll('img[data-mcp-src]').forEach(function (img) { img.src = img.dataset.mcpSrc; });
			return;
		}
		if (!lazyIO) {
			lazyIO = new IntersectionObserver(function (entries) {
				entries.forEach(function (en) {
					if (en.isIntersecting) { en.target.src = en.target.dataset.mcpSrc; en.target.removeAttribute('data-mcp-src'); lazyIO.unobserve(en.target); }
				});
			}, { root: view, rootMargin: '200px' });
		}
		view.querySelectorAll('img[data-mcp-src]').forEach(function (img) { lazyIO.observe(img); });
	}

	function cardHtml(it) {
		var isShop = it.type === 'shop';
		var meta = '';
		if (it.cat) meta += '<span class="mcp-badge mcp-cat">' + esc(it.cat) + '</span>';
		if (it.vip) meta += '<span class="mcp-badge mcp-vip">VIP</span>';
		if (it.price != null && it.price > 0) meta += '<span class="mcp-price">' + (it.priceUnit === 'points' ? it.price + ' 积分' : (it.price % 1 ? it.price.toFixed(2) : it.price)) + '</span>';
		else if (it.pay) meta += '<span class="mcp-badge mcp-pay">付费</span>';
		else meta += '<span class="mcp-free">免费</span>';
		if (isShop) meta += '<span class="mcp-card-sales">' + it.sales + ' 销量' + (it.stock >= 0 ? ' · 库存 ' + it.stock : '') + '</span>';
		else if (it.views > 0) meta += '<span class="mcp-card-sales">' + it.views + ' 阅读</span>';
		var thumbAttr = CFG.lazy ? ' data-mcp-src="' + esc(it.thumb || PLACEHOLDER) + '" src="' + esc(PLACEHOLDER) + '"' : ' src="' + esc(it.thumb || PLACEHOLDER) + '"';
		var cartBtn = isShop && CFG.isLogin && CFG.cartNonce
			? '<button class="mcp-cartbtn" data-cart="' + it.id + '" type="button">加入购物车</button>' : '';
		return '<div class="mcp-card" data-id="' + it.id + '">'
			+ '<a class="mcp-card-link" href="' + esc(it.url) + '" data-page="1">'
			+ '<img class="mcp-card-thumb" loading="' + (CFG.lazy ? 'lazy' : 'eager') + '" alt=""' + thumbAttr
			+ ' onerror="this.onerror=null;this.src=\'' + esc(PLACEHOLDER) + '\'"/>'
			+ '<div class="mcp-card-body"><div class="mcp-card-title">' + esc(it.title) + '</div><div class="mcp-card-meta">' + meta + '</div></div></a>'
			+ cartBtn + '</div>';
	}

	/** 加购：直接调用子比原生 cart_add action（zib_shop_ajax_cart_add 内部做权限与库存校验） */
	function bindCartBtns() {
		view.querySelectorAll('[data-cart]').forEach(function (btn) {
			if (btn.dataset.bound) return;
			btn.dataset.bound = 1;
			btn.addEventListener('click', function (e) {
				e.preventDefault(); e.stopPropagation();
				var pid = btn.dataset.cart;
				var fd = new FormData();
				fd.append('action', 'cart_add');
				fd.append('_wpnonce', CFG.cartNonce);
				fd.append('product_id', pid);
				fd.append('count', 1);
				btn.disabled = true; btn.textContent = '加购中…';
				fetch(AJAX, { method: 'POST', credentials: 'same-origin', body: fd })
					.then(function (r) { return r.json(); })
					.then(function (j) {
						btn.disabled = false; btn.textContent = '加入购物车';
						log('cart_add', j);
						var ok = j && (j.success === true || (j.data && j.data.success) || j.code === 200 || j.code === 0);
						if (typeof notyf === 'function') notyf(ok ? '已加入购物车' : ((j.data && j.data.msg) || '加购失败'), ok ? 'success' : 'danger');
						else btn.textContent = ok ? '已加购 ✓' : '加购失败';
					}).catch(function () { btn.disabled = false; btn.textContent = '加购失败'; });
			});
		});
	}

	function onScrollMore() {
		if (state.loading || !state.hasMore || !CFG) return;
		if (state.tab !== 'home' && state.tab !== 'shop') return;
		if (view.scrollTop + view.clientHeight < view.scrollHeight - 300) return;
		loadFeed();
	}

	function bindPull() {
		var tip = document.createElement('div');
		tip.className = 'mcp-pulltip';
		view.insertBefore(tip, view.firstChild);
		var sy = 0, pulling = false;
		view.addEventListener('touchstart', function (e) { sy = e.touches[0].clientY; pulling = view.scrollTop <= 0; }, { passive: true });
		view.addEventListener('touchmove', function (e) {
			if (!pulling) return;
			var d = e.touches[0].clientY - sy;
			if (d > 0 && view.scrollTop <= 0) { tip.style.height = Math.min(48, d * 0.4) + 'px'; tip.textContent = d > 60 ? '松手刷新' : '下拉刷新'; }
		}, { passive: true });
		view.addEventListener('touchend', function () {
			if (!pulling) return;
			var go = tip.offsetHeight >= 40;
			tip.style.height = '0';
			pulling = false;
			if (go) { tip.textContent = '刷新中…'; state.page = 1; state.hasMore = true; var wf = document.getElementById('mcp-wf'); if (wf) wf.innerHTML = ''; loadFeed(); setTimeout(function () { tip.textContent = ''; }, 600); }
		});
	}

	/* ---------------------------------------------------------------- 圈子页 */
	function renderBoards() {
		var b = CFG.boards || [];
		var banner = '';
		if (CFG.notice) banner = '<a class="mcp-banner"' + (CFG.notice.url ? ' href="' + esc(CFG.notice.url) + '"' : ' href="javascript:;"') + '><b>公告</b><span>' + esc(CFG.notice.text) + '</span></a>';
		var html = banner + '<div class="mcp-grid">';
		b.forEach(function (x) {
			html += '<a class="mcp-grid-item" href="' + esc(x.url) + '" data-page="1"><span class="mcp-gic">' + icon(x.icon) + '</span><span>' + esc(x.name) + '</span></a>';
		});
		view.innerHTML = '<div class="mcp-page">' + html + '</div>';
	}

	/* ---------------------------------------------------------------- 消息页 */
	function renderMsg() {
		if (!CFG.isLogin) { view.innerHTML = loginHtml('登录后查看消息'); return; }
		view.innerHTML = '<div class="mcp-page"><div class="mcp-more"><span class="mcp-spin"></span>加载中…</div></div>';
		api('mobile_community_get_msg').then(function (j) {
			var d = j.data;
			var h = '<div class="mcp-page"><div class="mcp-section"><h3>消息分类</h3>';
			(d.cats || []).forEach(function (c) {
				if (!c.url) return;
				h += '<a class="mcp-row" href="' + esc(c.url) + '"><span class="mcp-rn">' + esc(c.name) + '</span>' + (c.count > 0 ? '<span class="mcp-count">' + c.count + '</span>' : '') + '<span class="mcp-rb">›</span></a>';
			});
			if (CFG.msgUrl) h += '<a class="mcp-row" href="' + esc(CFG.msgUrl) + '"><span class="mcp-rn">查看全部消息</span>' + (d.total > 0 ? '<span class="mcp-count">' + d.total + '</span>' : '') + '<span class="mcp-rb">›</span></a>';
			h += '</div>';
			if (!(d.cats || []).length) h += '<div class="mcp-empty">暂无消息分类</div>';
			h += '</div>';
			view.innerHTML = h;
			// 底部 Tab 角标
			var tabMsg = tabbar.querySelector('[data-tab="msg"]');
			if (tabMsg) {
				var old = tabMsg.querySelector('.mcp-count'); if (old) old.remove();
				if (d.total > 0) { tabMsg.style.position = 'relative'; tabMsg.insertAdjacentHTML('beforeend', '<span class="mcp-count" style="position:absolute;margin-left:6px;margin-top:-22px;">' + d.total + '</span>'); }
			}
		}).catch(function (e) { view.innerHTML = '<div class="mcp-page"><div class="mcp-empty">' + esc(e.message) + '</div></div>'; });
	}

	/* ---------------------------------------------------------------- 我的 */
	function renderMe() {
		if (!CFG.isLogin) { view.innerHTML = loginHtml('登录 / 注册后使用'); return; }
		view.innerHTML = '<div class="mcp-page"><div class="mcp-more"><span class="mcp-spin"></span>加载中…</div></div>';
		api('mobile_community_get_me').then(function (j) {
			var d = j.data;
			var h = '<div class="mcp-page">';
			h += '<div class="mcp-section"><div class="mcp-me-head"><img src="' + esc(d.avatar) + '" alt=""/>'
				+ '<div><div class="mcp-me-name">' + esc(d.name) + (d.vipName ? '<span class="mcp-vip-tag">' + esc(d.vipName) + '</span>' : '') + '</div>'
				+ (d.centerUrl ? '<a href="' + esc(d.centerUrl) + '" class="mcp-login-tip">进入个人中心 ›</a>' : '')
				+ '</div></div><div class="mcp-stats">';
			d.stats.forEach(function (s) { h += '<div class="mcp-stat"><b>' + s.n + '</b><span>' + esc(s.name) + '</span></div>'; });
			h += '</div></div><div class="mcp-section"><h3>我的内容</h3>';
			(d.switches || []).forEach(function (s) { h += '<a class="mcp-row" href="' + esc(s.url) + '"><span class="mcp-rn">' + esc(s.name) + '</span><span class="mcp-rb">›</span></a>'; });
			h += '<a class="mcp-row" href="' + esc(d.logoutUrl) + '"><span class="mcp-rn">退出登录</span></a></div></div>';
			view.innerHTML = h;
		}).catch(function (e) { view.innerHTML = '<div class="mcp-page"><div class="mcp-empty">' + esc(e.message) + '</div></div>'; });
	}

	function loginHtml(txt) {
		return '<div class="mcp-page"><div class="mcp-section" style="text-align:center;padding:36px 14px">'
			+ '<div class="mcp-login-tip" style="margin-bottom:16px">' + esc(txt) + '</div>'
			+ '<a class="mcp-htab mcp-on" style="text-decoration:none" href="' + esc(CFG.loginUrl) + '">去登录</a>'
			+ (CFG.regUrl ? ' <a class="mcp-htab" style="text-decoration:none" href="' + esc(CFG.regUrl) + '">注册</a>' : '')
			+ '</div></div>';
	}

	/* ---------------------------------------------------------------- 发布按钮：游客/无权限隐藏（接口已过滤），有权限唤起子比投稿 */
	function bindFab() {
		fabEl.addEventListener('click', function () {
			if (!CFG.postUrl) return;
			window.location.href = CFG.postUrl; // 子比原生投稿页（zib_get_new_post_url）
		});
	}
})();
