# 原生 App 架构约定（阶段 1 公共底座）

> 范围：`app/src/main/java/com/maizll/leafcommunity/` 下的 Kotlin 源码。
> 本阶段只搭底座与 5 个一级 tab 骨架，页面内容由后续 5 个并行任务填充。
> 不做：`build.gradle.kts` / `AndroidManifest.xml` / keystore 的任何改动；不新增第三方依赖。

## 1. 包结构

```
com.maizll.leafcommunity
├── MainActivity.kt                    # Session.init() + Session.refreshMe() + McmApp()
├── data
│   ├── ApiClient.kt                   # admin-ajax POST、CookieManager、envelope 解析、写接口 nonce
│   ├── CommunityApi.kt                # 阶段 0 的 getList / getPost（保留）
│   ├── Models.kt                      # PostItem（19 字段宽容解析）/ ApiEnvelope / PostDetail
│   ├── User.kt                        # User 模型 + fromJson（logged/id/uid/name/avatar/...）
│   ├── UrlUtils.kt                    # absoluteUrl()：// 协议相对地址补 https:
│   └── session
│       ├── PersistentCookieStore.kt   # CookieStore 落盘（SharedPreferences）
│       ├── NonceStore.kt              # _mcp_nonce 获取/缓存（6h）/作废
│       └── Session.kt                 # 会话单例：state / login / logout / getMe / getUser
├── ui
│   ├── theme/                         # Tokens.kt / Theme.kt（阶段 0，勿改名）
│   ├── common/                        # 公共组件（见 §4）
│   │   ├── McmIcons.kt                # 24dp 线性图标（Home/Forum/Shop/Message/Me/Plus/Image/Back/Close）
│   │   ├── StateView.kt               # 加载/空/错误+重试
│   │   ├── McmCard.kt                 # 列表卡片 + CategoryChip
│   │   ├── McmImage.kt                # McmImage + McmAvatar（失败灰底占位）
│   │   ├── McmTabBar.kt               # 顶部横滑二级 tab
│   │   ├── McmToast.kt                # 轻提示状态/宿主/LocalMcmToast
│   │   ├── HtmlContent.kt             # 正文最小渲染
│   │   └── PlaceholderScreen.kt       # 「建设中」占位
│   ├── nav
│   │   ├── BottomTab.kt               # 一级 tab 枚举（顺序：首页 论坛 商城 消息 我的）
│   │   ├── McmTopBar.kt               # 通用顶栏（50dp）
│   │   ├── McmBottomBar.kt            # 底栏 5 tab + 中间悬浮「+」
│   │   ├── McmNavigator.kt            # tab + overlay 栈状态机、LocalMcmNavigator
│   │   └── McmApp.kt                  # 根壳：Scaffold + 一级页面分发 + overlay + Toast
│   ├── home/                          # 首页（阶段 0 已完成，已接底座）
│   ├── forum/ForumScreen.kt           # 论坛一级页（当前占位）
│   ├── shop/ShopScreen.kt             # 商城一级页（当前占位）
│   ├── message/MessageScreen.kt       # 消息一级页（当前占位）
│   ├── profile/ProfileScreen.kt       # 我的 一级页（当前占位）
│   └── publish/PublishScreen.kt       # 发布页（底栏「+」打开，占位）
└── ...
```

约定：
- 接口基址只有 `ApiClient.ENDPOINT` 一处字面量；其它地方用 `ApiClient.SITE_ROOT`（由 ENDPOINT 推导）或 `absoluteUrl()`。**新代码不允许再写域名**。
- 页面图片/跳转地址以接口返回为准；接口参数名一律先 grep `mobile-community/js/mcm.js` 的 `ACTIONS` 与调用点，再到 `mobile-community-panel/includes/class-mcp-ajax.php` 核对 `$_REQUEST`，不要自造。

## 2. 导航约定

- **一级页面**：`BottomTab` 枚举（HOME / FORUM / SHOP / MESSAGE / ME），顺序固定为首页、论坛、商城、消息、我的；底栏由 `McmBottomBar` 渲染。
- **中间悬浮「+」**：`McmBottomBar(onAddClick = { navigator.push("发布") { PublishScreen() } })`，对应 H5 `#mcmAddBtn`；圆形 46dp、`offsetY(-12dp)`、底色 `McmColors.text`。
- **顶栏**：`McmApp` 统一提供 `McmTopBar`（高 `McmSize.header = 50dp`，首页标题「落叶社区」，其它 tab 用 tab label）。**页面内不要再套一层顶栏 / Scaffold 顶栏**，内容区直接铺满 `McmApp` 给的 padding 内空间。
- **二级页面**：全屏 overlay 栈（不引 navigation-compose）。页面自己 push 自己的 Composable，无需注册路由表：

  ```kotlin
  val nav = LocalMcmNavigator.current
  nav.push("帖子详情") { PostDetailScreen(postId = item.id) }   // 顶栏自动带返回，底栏隐藏
  nav.back()                                                     // 返回上一级
  nav.switchTab(BottomTab.SHOP)                                  // 切一级 tab，清空 overlay
  nav.popToTab()                                                 // 清空 overlay 回到当前 tab
  ```

- 系统返回键：`McmApp` 在 overlay 非空时 `BackHandler { navigator.back() }`；tab 根页返回交给系统默认（退出 App）。
- 跨页共享登录/发布/详情入口：`LocalMcmNavigator` 在任何 `McmApp` 子树内可用；登录状态读 `Session.state`（`collectAsState`）。
- 二级页里再 push 三级页是允许的（例：列表 → 详情 → 用户主页）。

## 3. Session / Cookie / Nonce 约定

### 3.1 Cookie 持久化

- `ApiClient` 的 `CookieManager` 底层换成 `SessionCookieStore`（实现 `java.net.CookieStore`）。
- `Session.init(context)` → `ApiClient.init(context)` → `SessionCookieStore.init(context)`，从 `SharedPreferences("mcm_session")` 的 `cookies_v1` 回填 cookie；之后登录响应里的 `Set-Cookie` 通过 CookieManager 写入并自动落盘（`apply()`）。
- 存字段：name/value/domain/path/secure/httpOnly/version/expiresAt；带 Expires 的按其剩余寿命恢复，会话 cookie 以 maxAge=-1 恢复。无 Domain 的 host-only cookie 用请求 host 固化。
- `Session.logout()` 无论接口成败都会 `clearAuthCookies()`（清 `wordpress_logged_in*` / `wordpress_sec*` / `wp-settings*` / `PHPSESSID`）并重置 state。
- 启动流程（`MainActivity`）：`Session.init(applicationContext)`（同步、幂等）→ `lifecycleScope.launch { Session.refreshMe() }` → `setContent { McmApp() }`。

### 3.2 `_mcp_nonce` 真实来源（已核对源码）

1. **H5**：`mobile-community/js/mcm.js` `ACTIONS.getNonce = 'mobile_community_get_nonce'`（第 58 行）。动态入口 `?mcp_app=1` 由 app_shell 注入 `window.MCM_NONCE`；静态入口没有，所以 `mcm.js` 163–240 行 `ensureNonce()` 自己 POST `action=mobile_community_get_nonce`，取 `resp.data.nonce`，缓存 6 小时（`NONCE_TTL`）；登录/登出会 `refreshNonce()`。
2. **后端**：`mobile-community-panel/includes/class-mcp-ajax.php`
   - 146–148 行：`mobile_community_get_nonce` 同时注册 `wp_ajax_` 与 `wp_ajax_nopriv_`（游客可拿）；
   - 1353–1358 行 `get_nonce()` 返回 `{code:200,data:{nonce: wp_create_nonce('mcp_write')}}`；
   - 186–190 行 `MCP_Security::verify_write_nonce()` 校验 `$_REQUEST['_mcp_nonce']` 的 action 为 `mcp_write`。
3. nonce 与「当前用户 ID + 会话 token」绑定，所以**登录、登出后旧值立即失效**。

**原生实现（`NonceStore`）**：
- `suspend fun ensure(force: Boolean = false): String`：Mutex 内检查缓存（6h TTL），失效则 `ApiClient.post("mobile_community_get_nonce")` 取 `data.nonce`；空值抛 `ApiException`，不缓存空串。
- `fun invalidate()`：清缓存。
- `Session.login()` / `Session.logout()` 内都会 `invalidate()`。
- **写接口统一用 `ApiClient.postWrite(action, params)`**：内部 `NonceStore.ensure()` 后附加 `_mcp_nonce`；遇到 `code==403` 或消息含 `过期|校验失败|刷新页面|csrf|nonce` 时作废重取并重试一次（对齐 H5 `isNonceFailure` / `apiWrite`）。
- **读接口用 `ApiClient.post(action, params)`**（不附加 nonce，后端读接口不校验）。

### 3.3 Session API

```kotlin
object Session {
    val state: StateFlow<SessionState>             // ready / user / refreshing / error
    val isLoggedIn: Boolean                        // userId 快捷判断
    val userId: Long                               // 数字 ID；未登录 0
    fun init(context: Context)                     // 启动一次性；加载 cookie，不发网络请求
    suspend fun refreshMe()                        // 启动/下拉刷新；内部吞异常写 error，不覆盖已有 user
    suspend fun getMe(): User?                     // 网络拉当前用户并更新 state；失败抛 ApiException
    suspend fun getUser(uid: Long): User?          // 他人公开主页；失败抛 ApiException
    suspend fun login(log: String, pwd: String, remember: Boolean = true): User  // 失败抛 ApiException(msg)
    suspend fun logout()                           // 幂等；无论接口成败都本地重置
}
data class SessionState(ready, user, refreshing, error)
data class User(logged, id, login /* 后端 uid = user_login 字符串 */, name, avatar,
                lv, likes, follow, fans, bg, works, isSelf, raw /* 原始 JSONObject */)
```

对应 action（均来自 `mcm.js ACTIONS` / 后端）：
- 当前用户资料：`mobile_community_get_user`（不带 `uid`；游客返回 `logged=false`，`User.fromJson` 返回 null）
- 他人主页：`mobile_community_get_user` + `uid=数字ID`
- 登录：`mobile_community_app_login`，参数 `log / pwd / remember(0|1)`，成功后服务端 Set-Cookie
- 登出：`mobile_community_app_logout`（写接口，走 `postWrite`）
- nonce：`mobile_community_get_nonce`

页面不要自己发这四个 action 的组织逻辑；直接用 `Session`。

## 4. 通用组件签名清单（`ui/common`）

| 组件 | 签名 | 说明 |
| --- | --- | --- |
| `StateUi` | `sealed interface StateUi { Loading; Empty(message); Error(message) }` | 三态数据 |
| `StateView` | `StateView(state: StateUi, modifier: Modifier = Modifier, onRetry: (() -> Unit)? = null)` | 三态展示；Error 传 onRetry 出按钮 |
| `LoadingState` / `EmptyState` / `ErrorState` | 单独三态 Composable | 列表底部/局部区域复用 |
| `McmCard` | `McmCard(item: PostItem, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null)` | 封面 180dp + 标题 + 描述 + 头像 + 元信息 + 分类胶囊 |
| `CategoryChip` | `CategoryChip(cat: String, modifier: Modifier = Modifier)` | 分类胶囊 |
| `McmImage` | `McmImage(model: Any?, contentDescription: String?, modifier, contentScale = Crop, shape = RectangleShape, background = bg2, errorPlaceholder: (@Composable () -> Unit)? = null)` | Coil 封装；空/失败显示灰底占位（默认 48dp 破图图标 #b6bac2） |
| `McmAvatar` | `McmAvatar(url: String?, name: String, modifier, size: Dp = McmSize.avatar)` | 圆形头像；失败/空首字母色块 |
| `McmTabItem` | `data class McmTabItem(key: String, label: String)` | 顶部二级 tab 项 |
| `McmTabBar` | `McmTabBar(tabs: List<McmTabItem>, selectedIndex: Int, onSelect: (Int) -> Unit, modifier)` | 横滑二级 tab（选中 18sp 粗体+品牌下划线） |
| `McmToastState` | `rememberMcmToastState()`; `state.show(text, durationMs = 2200)`; `dismiss()` | 轻提示状态 |
| `LocalMcmToast` | `LocalMcmToast.current.show("...")` | `McmApp` 已提供 |
| `McmToastHost` | `McmToastHost(state, modifier)` | 已挂在 McmApp 根层（顶栏下 14dp），页面无需再挂 |
| `HtmlContent` | `HtmlContent(html: String, modifier: Modifier = Modifier, onLinkClick: ((String) -> Unit)? = null)` | 文本+图片+可点链接；无 WebView、不执行脚本；复杂标签留给阅读页任务替换内部实现 |
| `McmPlaceholderScreen` | `McmPlaceholderScreen(title: String, modifier = Modifier, hint = "建设中")` | 占位页 |
| `McmIcons` | `Home / Forum / Shop / Message / Me / Plus / Image / Back / Close` | 24dp 线性 ImageVector |
| `McmTopBar`（`ui/nav`） | `McmTopBar(title: String, modifier = Modifier, onBack: (() -> Unit)? = null, right: (@Composable () -> Unit)? = null)` | 高 50dp，底部 1dp 线；`McmApp` 已用，页面内不要重复 |
| `McmBottomBar`（`ui/nav`） | `McmBottomBar(tabs, selected, onSelect, onAddClick, modifier)` | 底栏 + 悬浮「+」 |

令牌/尺寸/颜色一律用 `ui/theme/Tokens.kt`（`McmColors / McmSpace / McmRadius / McmFont / McmSize`），不要写新色值（H5 的 rgba 例外已在组件里注明）。

## 5. 给后续 5 个页面任务的接入说明（防冲突切分）

**总原则：一个任务只写自己的 `ui/<page>/` 包 + 自己的 `data/api/<feature>/`（或 `data/api/<Feature>Api.kt`）文件。共享文件只读。**

| 任务 | 只允许写/替换的目录 | 一级入口（已有签名，只替换实现） | 建议新增数据层 | H5 参考 |
| --- | --- | --- | --- | --- |
| 首页 | `ui/home/**`（保留 `HomeScreen(vm: HomeViewModel = viewModel())`）+ `data/api/home/` | `HomeScreen.kt` | `data/api/home/HomeApi.kt`（可扩展 get_list 的 type/tax/sort 参数） | `renderHome`、`homeTabs`、`getList` 调用点；列表 `get_list` 参数 `page/per_page/type/tax/sort` |
| 论坛 | `ui/forum/**` + `data/api/forum/` | `ForumScreen(modifier: Modifier = Modifier)` | `ForumApi.kt` | `mobile_community_get_forum_tabs`（data.tabs / activeIndex）、`mobile_community_get_forum_plates`（data.groups/enabled）、列表 `type=forum`、`per_page=15`、`sort=latest` |
| 商城 | `ui/shop/**` + `data/api/shop/` | `ShopScreen(modifier)` | `ShopApi.kt` | 列表 `type=shop`；购物车/下单 action 见 `mcm.js ACTIONS` 的 `getCart/cartAdd/.../shopNonce`；**下单相关 nonce 用 `mobile_community_shop_nonce` 返回的 `submit/pay/action`，与 `_mcp_nonce` 不是一回事** |
| 消息 | `ui/message/**` + `data/api/message/` | `MessageScreen(modifier)` | `MessageApi.kt` | `mobile_community_get_msg`（data.isLogin / cats / chats；`cat=posts|like|system|private` 取列表）、`get_msg_history`（peer）、`get_msg_detail`（id）、`send_msg`（to/content，写接口） |
| 我的 | `ui/profile/**` + `data/api/profile/` | `ProfileScreen(modifier)` | `ProfileApi.kt` | 资料 `Session.state` / `get_user`；登录 `Session.login`；登出 `Session.logout`；资料/签到/收藏等 action 查 `ACTIONS` |
| 发布（若单独派） | `ui/publish/**` + `data/api/publish/` | `PublishScreen(modifier)`，已由「+」push | `PublishApi.kt` | `get_publish_meta` / `create_post` / `update_post` / `upload_image`（写接口走 postWrite） |

规则细化：

1. **不要改** `MainActivity.kt`、`ui/nav/**`、`ui/common/**`、`data/ApiClient.kt`、`data/Models.kt`、`data/CommunityApi.kt`、`data/User.kt`、`data/session/**`、`build.gradle.kts`、`AndroidManifest.xml`、token 文件。需要公共组件扩展时先在任务结果里提出，由 lead 合并，避免并行冲突。
2. 每个页面包内自建：
   - `XxxScreen.kt`：一级入口 Composable，签名保持不变（`modifier: Modifier = Modifier`；Home 保留 viewModel 默认参数）。
   - `XxxViewModel.kt`：`StateFlow<XxxUiState>`，用 `viewModelScope` 调接口；不要复用一个全局 ViewModel。
   - `XxxApi.kt`（放 `data/api/<page>/`）：每个接口一个 `suspend fun`，只做参数拼接与模型映射；读 `ApiClient.post`，写 `ApiClient.postWrite`。
   - 详情页 / 子页也放本包（如 `ui/forum/PostDetailScreen.kt`），通过 `LocalMcmNavigator.current.push("标题") { ... }` 打开，**不要改 McmApp**。
3. **登录态**：页面读 `Session.state.collectAsState()`；游客态显示登录引导，点击 `nav.push("登录") { ... }` 或用 `Session.login()`。登录/登出后 nonce 已由 Session 作废，写操作直接用 `postWrite` 即可。
4. **图片**：统一 `McmImage` / `McmAvatar`，URL 用接口原值（组件内部 `absoluteUrl` 处理 `//`）。不要直接 `AsyncImage`（会出裂图）。
5. **三态**：列表整页用 `StateView(StateUi.Loading/Empty/Error, onRetry=...)`；底部分页状态参考 `HomeScreen` 的 `ListFooter`（本包内实现，勿抽公共）。
6. **Toast**：`LocalMcmToast.current.show("...")`；不要自己建 Snackbar 宿主。
7. **列表卡片复用**：`McmCard(item) { nav.push("详情") { ... } }`；商城/论坛需要的特殊卡片可在本包另写，不改 `McmCard`。
8. **HTML 正文**：阅读页用 `HtmlContent(html) { url -> ... }`；若需视频/代码块等复杂渲染，在自己的包内新建 `PostContent.kt` 并保留 `HtmlContent` 的调用语义，别改 `HtmlContent` 文件（其它任务还在用）。
9. **接口参数核对**：先在 `mobile-community/js/mcm.js` grep `ACTIONS.<name>` 与真实调用，再到 `mobile-community-panel/includes/class-mcp-ajax.php` 找同名 `public static function`。不要只看本文件列出的示例参数。
10. **构建**：每个任务自己跑 `./gradlew assembleDebug --console=plain`（同一时刻只跑一个 gradle 进程）；不要 `git commit/push`。

### 并行派发建议（5 片互不重叠）

- 片 1：`ui/home/**` + `data/api/home/**`
- 片 2：`ui/forum/**` + `data/api/forum/**`
- 片 3：`ui/shop/**` + `data/api/shop/**`
- 片 4：`ui/message/**` + `data/api/message/**`
- 片 5：`ui/profile/**` + `data/api/profile/**`

（发布页 `ui/publish/**` 若纳入，作为片 6；接口层 `data/api/publish/**`。）

每片的写入范围天然不重叠；`McmApp.kt` 已按固定入口名分发，五片可以同时改各自 `XxxScreen.kt` 而不会产生文本冲突。若某人确实需要改公共组件/导航壳，先停手，把需求交给 lead 串行处理。
