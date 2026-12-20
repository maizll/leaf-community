# 移动端社区面板 v2.1.0

轻 App 风格移动端面板，适配 **子比主题（Zibll V9.x，兼容 V8+）**。底部固定 Tab + 中间悬浮加号，桌面端自动隐藏，SPA 局部切换。

**原则**：绝不修改子比原始文件；不新建用户/权限/订单/消息表；权限、VIP、付费、下载、私信通知全部复用子比原生体系。自建页面只做跳转，权限由子比控制。

---

## 文件结构

```
mobile-community-panel/
├── mobile-community-panel.php        # 入口：依赖检测、默认配置、模块加载
├── includes/
│   ├── class-mcp-icons.php           # 内置 SVG 图标
│   ├── class-mcp-admin.php           # 后台设置页（拖拽排序、公告、缓存、调试）
│   ├── class-mcp-ajax.php            # ★ AJAX 接口层（4 个接口，固定 JSON）
│   └── class-mcp-frontend.php        # 前端注入（仅移动端）
├── assets/
│   ├── css/mcp-panel.css             # mcp- 前缀隔离；跟随子比 CSS 变量（含暗色模式）
│   └── js/mcp-panel.js              # 零依赖 vanilla JS；fetch admin-ajax
└── README.md
```

## 安装

1. 后台 → 插件 → 安装插件 → 上传 `mobile-community-panel.zip` → 启用。
2. 激活后进左侧菜单 **「社区面板」** 配置（见下）。
3. 手机访问站点，底部出现 Tab 面板即生效。电脑端自动隐藏（`wp_is_mobile()` + CSS 媒体查询双保险）。

> 需要主题为 zibll（父主题或子主题均可）；非子比环境插件自动停用并提示，不会报错。

## 配置教程（后台「社区面板」）

| 区块 | 内容 |
|---|---|
| 基础 | 总开关、Tab 上限（建议 ≤6）、发布按钮跳转（空=子比原生投稿页） |
| 首页 | 每页条数、下拉刷新、顶部标签栏 + 五个标签逐一开关、图片懒加载 |
| 公告 | 圈子页公告横幅开关、内容、跳转链接 |
| 样式 | 强调色（清空保存=跟随子比主色）、圆角（0=跟随子比）、卡片间距、占位图 |
| 缓存调试 | 游客列表缓存开关（5 分钟）、**清除缓存** 按钮、调试模式（正式环境关闭） |
| Tab 管理 | 5 个默认 Tab 改名/换图标/开关，**拖拽行排序**；自定义 Tab 绑定独立页面或外链 |
| 圈子板块 | 新增/删除板块，数据源选 文章分类/商城分类/论坛版块/独立页面/外链，**拖拽排序** |
| 页面绑定 | 消息中心页、个人中心页（留空=子比原生虚拟页） |

## AJAX 接口（强制接口，全部已实现）

统一走 `admin-ajax.php`，POST，返回固定 JSON：

```json
{"code":200, "msg":"success", "data":[], "has_more":true, "total":0}
```

出错时 code 非 200（401 未登录 / 403 nonce 校验失败 / 400 参数错误），`msg` 带错误信息。

| action | 权限 | 参数 | 说明 |
|---|---|---|---|
| `mobile_community_get_list` | 登录 + nopriv（游客） | `page, per_page, type(all/post/pay/shop/forum), tax, min_price, max_price, in_stock, _mcp_nonce` | 资源列表。`tax`：文章时为分类 ID、论坛时为版块 ID。接口层调用 **`zibpay_is_paid()`**（子比原生）标记付费权益（`unlocked` 字段），VIP 专属（`pay_limit`）标记 `vip`；商城价格区间/库存筛选在接口 PHP 层过滤 |
| `mobile_community_get_circles` | 登录 + nopriv | `_mcp_nonce` | 板块配置 + 公告 + 顶部标签 + Tab 列表 + 发布权限（无投稿权限 `postUrl` 为空 → 前端隐藏加号） |
| `mobile_community_get_me` | 登录（游客返回 401） | `_mcp_nonce` | 头像/昵称/VIP/统计（子比原生余额 `zibpay_get_user_balance`、积分 `zibpay_get_user_points`）/切换入口（作品/收藏/订单/VIP/余额全走子比原生页） |
| `mobile_community_get_msg` | 登录（游客返回 401） | `_mcp_nonce` | 子比原生消息分类 + 未读数（`zibmsg_get_user_new_msg_counts`） |

**加购**：直接调用子比原生 `cart_add` action（`zib_shop_ajax_cart_add`，内部做 `zib_shop_can_add_cart` 校验），nonce 由插件注入（`cartNonce`），插件不自建加购逻辑。

### 接口测试方法（curl）

```bash
# 1. 圈子板块配置（游客）
curl -s -X POST https://你的域名/wp-admin/admin-ajax.php \
  -d "action=mobile_community_get_circles" | head -c 500

# 2. 资源列表（游客，第二页商城）
curl -s -X POST https://你的域名/wp-admin/admin-ajax.php \
  -d "action=mobile_community_get_list&type=shop&page=2&per_page=10" | head -c 500

# 3. 论坛帖（按版块 ID 筛选）
curl -s -X POST https://你的域名/admin-ajax.php \
  -d "action=mobile_community_get_list&type=forum&tax=12"

# 4. 付费资源 + 价格区间（商城）
curl -s -X POST https://你的域名/admin-ajax.php \
  -d "action=mobile_community_get_list&type=shop&min_price=10&max_price=99&in_stock=1"

# 5. 未登录调用登录接口 → code 401
curl -s -X POST https://你的域名/admin-ajax.php \
  -d "action=mobile_community_get_me"

# 带 nonce 校验时，浏览器开发者工具 → Network → 复制 _mcp_nonce 一起 POST
```

调试模式开启后，每个响应多一个 `debug` 字段（耗时 ms / SQL 次数 / 用户 ID / 缓存命中 / 内存），前端控制台打印 `[MCP]` 前缀日志。**正式环境关闭。**

## 缓存说明

- 仅对**游客**且**无价格/库存筛选**的列表请求缓存（transient 5 分钟）；登录用户实时查询，保证 VIP/已购状态准确。
- 后台「清除缓存」按钮、每次保存设置、插件停用时自动清空。

## 接口地址统一管理（切换后端的三种情况）

**架构前提**：前端 JS 全部请求（列表/配置/加购）只读 `MCP_BOOT.ajax` 这一个变量；它由插件 PHP `MCP_Frontend::api_base()` 唯一生成。接口路径、参数、返回格式在后端不变的前提下，前端零改动。

### 情况 1：后端只换 IP / 域名（路径、参数、返回格式不变）

后台「社区面板 → 接口地址」：
- 若前端仍与本站部署 → 不用改任何东西（默认 local 模式自动跟随站点域名）。
- 若接口搬到独立域名/IP → 切到「自定义完整地址」模式，填新地址保存即可。插件、前端 JS、后端业务代码全部不动。
- **跨域检查**：后端需允许跨域（`Access-Control-Allow-Origin` 等），或在后端 Nginx 加：

```nginx
add_header Access-Control-Allow-Origin  "<前端域名>" always;
add_header Access-Control-Allow-Credentials true always;
add_header Access-Control-Allow-Headers  "Content-Type" always;
if ($request_method = OPTIONS) { return 204; }
```

### 情况 2：接口路由 / 入参 / 返回字段变更（三方同步）

必须同时改三处，本插件的三方边界清晰：
1. **后端**：改 `class-mcp-ajax.php` 对应接口（或独立后端服务改路由/字段）。
2. **插件 PHP**：`includes/class-mcp-ajax.php`（查询与过滤逻辑）+ `class-mcp-frontend.php` 的 `MCP_BOOT` 注入字段。
3. **前端 JS**：`assets/js/mcp-panel.js` 里 `api(action, params)` 的调用参数与 `j.data.items` 等字段消费。

同步清单：字段名 `code/msg/data/has_more/total` 是前后端契约，尽量保持；新增字段向后兼容（老前端忽略即可）；删除字段先废弃一个版本。

### 情况 3：Nginx 代理方案（推荐，一劳永逸）

后台接口地址模式切到 **「Nginx 代理路径 /mcp-api/」** 并保存。前端/插件固定请求 `https://前端域名/mcp-api/admin-ajax.php`，真实后端由 Nginx 决定——以后换后端**只改 Nginx 转发**，前端、插件、后端业务代码全都不动，且天然同源无跨域。

前端站 Nginx 配置（location 与插件的 `/mcp-api/` 路径一致）：

```nginx
# 移动端社区面板：接口代理（固定路径，与插件 proxy 模式对应）
location /mcp-api/ {
    # 以后换后端：只改下面 proxy_pass 这一行
    proxy_pass https://真实后端域名或IP/wp-admin/;

    proxy_set_header Host              $host;          # 或写后端域名，按后端要求
    proxy_set_header X-Real-IP         $remote_addr;
    proxy_set_header X-Forwarded-For   $proxy_add_x_forwarded_for;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_set_header Cookie            $http_cookie;   # 关键：透传登录 Cookie，登录态不丢
    client_max_body_size 10m;
}
```

要点：`proxy_pass` 末尾带 `/wp-admin/`（路径替换语义）；`Cookie` 必须透传，否则 WordPress 登录态丢失、接口全部按游客处理；后端是 HTTPS 时证书校验按需加 `proxy_ssl_server_name on`。

## 常见冲突排查清单

1. **面板不显示**：检查总开关 → 是否电脑端访问 → 有无缓存插件缓存了页面（需按 UA 分变体）。
2. **列表 403 nonce 校验失败**：页面被强缓存导致 `MCP_BOOT` 的 nonce 过期 → 排除 admin-ajax 与页面缓存，或关闭页面缓存。
3. **付费标/价格不对**：确认子比版本 ≥8；`posts_zibpay` 结构以你版本源码为准（V9.2 已实证），可用 `mcp_list_args` filter 调整查询。
4. **加购按钮不出现**：加购仅登录用户显示；需确认子比商城功能已开启且商品可加购。
5. **加号按钮不出现**：游客无权限（正常）；登录后仍无 → 子比投稿功能未开启（`_pz('post_article_s')`）或无 `posts_create` 权限。
6. **消息未读数不显示**：子比消息中心功能需开启（`message_s`）。
7. **样式错乱**：确认 `mcp-panel.css` 正常加载（Network 查 200）；子比重度改版后 CSS 变量名变化可在此文件顶部调整 fallback。
8. **与子比右下角悬浮按钮重叠**：已处理（面板打开时自动隐藏 `.float-btn`）；若子比新增其他悬浮元素，按同法在 CSS 加 `body.mcp-body-open .类名{display:none}`。

## 扩展 Filter

`mcp_list_args`（列表查询参数）、`mcp_me_stats`（个人中心统计项）、`mcp_me_switches`（切换入口）、`mcp_msg_cats`（消息分类）、`mcp_forum_post_type`（论坛帖子类型）。
