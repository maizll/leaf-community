# 阅读页（帖子详情，`ui/reader` + `data/api/reader`）

## 入口

`ReaderScreen.Open(postId, modifier, inlineTopBar = false, onRequireLogin = null)`。

其他页面（首页 / 论坛卡片点击、搜索结果等）只在自己的文件里加一行，**不需要改 `McmApp.kt` / `McmNavigator.kt`**：

```kotlin
val nav = LocalMcmNavigator.current
// 例：McmCard(item) { nav.push("帖子详情") { ReaderScreen.Open(postId = item.id) } }
nav.push("帖子详情") { ReaderScreen.Open(postId = item.id) }
```

需要登录的写操作（点赞/收藏/关注/评论/回复）：游客点击时默认弹 `LocalMcmToast` 提示「请先登录」。
宿主有登录页时传入回调即可：

```kotlin
nav.push("帖子详情") {
    ReaderScreen.Open(
        postId = item.id,
        onRequireLogin = { nav.push("登录") { LoginScreen(...) } },
    )
}
```

### 顶栏说明（重要）

`McmApp` 的 overlay 外壳已经为每个二级页渲染
`McmTopBar(title = overlay.title, onBack = { navigator.back() })`。
因此 `Open` 默认 `inlineTopBar = false`，**不重复画第二条返回栏**。
当前调用方在 `nav.push("帖子详情") { ... }` 时，顶栏就是这个 `McmTopBar`。

如果宿主不是 nav overlay（独立预览、自建全屏容器），传 `inlineTopBar = true`，
本页会自己渲染 `McmTopBar(title = 帖子标题, onBack = { nav.back() })`。

## 用到的真实接口（核对自 `mcm.js` 与 `class-mcp-ajax.php`）

| 用途 | action | 参数 | 读/写 | 说明 |
| --- | --- | --- | --- | --- |
| 帖子详情 | `mobile_community_get_post` | `id` | 读 `post` | data 为帖对象；`content` 已由后端去脚本/样式/事件属性并做付费替换 |
| 评论列表 | `mobile_community_get_comments` | `id`, `number`（5..50，默认 30） | 读 `post` | data `{items:[...], total}`；游客可读 |
| 发评论 | `mobile_community_add_comment` | `id`, `content`, `parent`（0=直接评论） | 写 `postWrite` | data `{posted, comments}`；需登录、带 `_mcp_nonce` |
| 删评论 | `mobile_community_del_comment` | `comment_id` | 写 `postWrite` | 仅自己的评论显示删除；后端再校验权限 |
| 点赞/取消 | `mobile_community_like_post` | `id` | 写 `postWrite` | data `{liked, count}`（切换式） |
| 收藏/取消 | `mobile_community_favorite_post` | `id` | 写 `postWrite` | data `{faved, count}`（切换式） |
| 关注/取消关注作者 | `mobile_community_follow_user` | `id`（作者用户 ID） | 写 `postWrite` | data `{following, follow, fans}`（切换式）；由 `ReaderViewModel.toggleFollow()` 直接调 `ApiClient.postWrite`，未改 data 层 |
| 分类名 | `mobile_community_get_cats` | 无 | 读 `post` | `get_post` 只有 `cat_id`；用分类表补出分类名（论坛帖优先用 `forum.plate_name`） |

> H5 中阅读页的函数名实际是 `openReader` / `renderReaderBody` / `renderReaderComments`（没有 `Wt` 这个符号）。
> 点赞接口后端返回字段是 `count`，H5 个别位置读 `res.data.likes` 是笔误；原生以 `count` 为准，并兼容 `likes` 兜底。

## 行为

- 首屏加载：`ReaderSkeleton` 骨架（封面灰块 + 作者/标题/正文/评论灰条，呼吸式淡入淡出）；错误/空态仍是 `StateView`。
- 顶部图片：`ReaderGallery` 全宽沉浸式轮播，高度跟随 Coil 回调的图片真实比例（4:3 占位，加载后平滑过渡），
  最高屏高 70%、超高图 Crop；多图显示右上角 `1/N` 胶囊与底部圆点；点击任意图片打开 `ReaderImageViewer`
  全屏黑底查看（左右滑、点击/返回/关闭按钮退出）。
- 正文：作者行（`McmAvatar` 32dp / 昵称 / 关注按钮，作者行可跳 `AuthorScreen.Open(uid)`）在标题上方 →
  标题 17sp Bold → `PostContent` 渲染 HTML（段落、h1-h3、引用、代码块、图片 8dp 圆角、`hr`、链接）→
  时间 / 阅读数 → 分类胶囊 + `#问答#` 等话题文字。关注按钮走真实接口 `mobile_community_follow_user`。
- 底部操作栏：浅灰 full 圆角「说点什么…」胶囊 + 点赞/收藏/评论图标与计数（计数过万缩写为 `x.x万`）；
  点赞/收藏激活态为实心品牌红图标。
- 评论输入：点击「说点什么…」或任意「回复」后，底部固定操作栏切换为固定输入条（`BasicTextField` + 品牌红发送按钮，
  禁用态灰底灰字）；系统返回先收起输入条。游客点击走登录拦截。
- 评论区：列表（头像 28dp、昵称灰字、正文 14sp、时间小字、右侧回复/删除）；子回复（`parent != 0`）缩进 + 浅灰圆角气泡
  + `回复 @xxx：` 内联；自己的评论可删除，已采纳标记保留。
- 登录态读取 `Session.state`；正文/评论游客可读，写操作需登录。
- 发送成功后清空输入、刷新评论；正文含 `reply-show`（评论可见）时静默重拉正文解锁。
- 401/403 等错误按后端中文消息用 Toast 展示。

## 已知限制

- `get_post` 不返回「我是否已赞/已藏/已关注」，`liked/faved/following` 从 false 起步，首次点击后以服务端返回为准（与 H5 一致）。
- 评论区一次最多取 50 条（后端 `number` 上限），没有分页加载更多；后端评论项不含 `likes` 字段与子回复分页信息，
  因此评论点赞与「展开更多回复」未做。
- 全屏看图只做左右滑 + 点击退出，没有双指缩放；正文 `<video>` 不做点击全屏。
- `get_post` 不下发 tags/topics，`#话题#` 目前主要展示论坛类型与精华；若 raw 后续带 `tags/topics/tag_list/topic_list`
  会自动渲染为 `#话题#` 文字。
- 未实现问答帖「采纳回答」（`mobile_community_adopt_answer`）、商品购买/购物车、视频播放。
- 正文 `<video>` / `<iframe>` 不播放（工程未引入播放器依赖）。
- 未修改共享文件；`CategoryChip` 等复用 `ui/common`。
