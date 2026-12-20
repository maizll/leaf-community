# 落叶社区 · 原生 App（阶段 0 骨架）

把现有 H5 外壳 App（`/root/app/mobile-community-app/`，Java + WebView）改写为 **Kotlin + Jetpack Compose** 的原生应用。
本仓库当前只交付**阶段 0**：可编译、可安装、能显示首页数据的原生骨架；其它页面留给阶段 1。

## 当前状态（阶段 0）

- 包名 `com.maizll.leafcommunity`，`applicationId` 相同（与 H5 壳一致，**可覆盖安装**；若想与旧版并存，把 `app/build.gradle.kts` 的 `applicationId` 改成 `com.maizll.leafcommunity.native` 重新编译即可）
- 版本 `versionCode 126` / `versionName 5.0.0-native`（高于 H5 壳的 125），应用名「麦麦」
- minSdk 24 / targetSdk 34 / compileSdk 35
- 首页：列表 + 下拉刷新（Material3 `PullToRefreshBox`）+ 滑到底自动加载更多 + 加载失败重试
- 图片：Coil 2.7.0（`AsyncImage`）
- 网络：`HttpURLConnection` POST `application/x-www-form-urlencoded` 到 `https://www.maizll.com/wp-admin/admin-ajax.php`，
  用 `java.net.CookieManager` 自动收发 cookie；只开了 `INTERNET` / `ACCESS_NETWORK_STATE` 权限
- 明文流量：`android:usesCleartextTraffic="false"`，站点全程 https
- 只实现了两个读接口：`mobile_community_get_list`（首页列表）、`mobile_community_get_post`（详情，包装好但 UI 未用）
- 设计令牌 `ui/theme/Tokens.kt` 逐条对应 `mobile-community/css/mcm-tokens.css`

## 技术选型

- **Jetpack Compose**（没有退化到传统 View）：本机到 `dl.google.com` 与 Maven Central 可达，Compose BOM 2025.06.01 下载正常。
- **AGP 8.13.1**（本机 Gradle 缓存里已有）、**Kotlin 2.2.20** + `org.jetbrains.kotlin.plugin.compose` 2.2.20
- **Gradle wrapper 8.14.6**；`gradle-wrapper.properties` 的 `distributionUrl` 用腾讯镜像（本机 `~/.gradle/wrapper/dists/` 已有该分发包缓存）；
  若你的机器能直连官方源，可改回 `https://services.gradle.org/distributions/gradle-8.14.6-all.zip`
- 网络层没引 OkHttp/Ktor，直接用 `HttpURLConnection` + `org.json`，零额外依赖
- 依赖清单见 `app/build.gradle.kts`

## 编译

要求：JDK 17+（本机 JDK 21）、Android SDK（`platforms/android-35`、`build-tools` 35+）。
`local.properties` 里 `sdk.dir=/opt/android-sdk`（该文件在 `.gitignore` 里，换机需自己写）。

```bash
cd /root/app/mobile-community-app-native
./gradlew assembleDebug            # 首次需要联网拉 Compose 依赖
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

验证 APK：

```bash
BT=/opt/android-sdk/build-tools/35.0.0
$BT/aapt2 dump badging app/build/outputs/apk/debug/app-debug.apk | grep -E "package:|application-label"
$BT/apksigner verify --verbose app/build/outputs/apk/debug/app-debug.apk
```

安装：

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.maizll.leafcommunity/.MainActivity
```

> debug 与 release 均复用 H5 壳的签名（别名 `maizll`，证书 SHA-256 `889f5c23dddae8b3697f3f9690267b0467274c68207b11a2e4559c720631edac`），以便覆盖安装旧包。签名库副本在 `keystore/maizll.jks`，来源为 `mobile-community-app/debug.keystore`；本项目没有 CI 密钥管理，口令沿用仓库中既有值 `maizll123`。该文件被 `.gitignore` 的 `*.jks` 忽略，提交工程时需随发布工程一并纳入。

## 目录

```
mobile-community-app-native/
├── settings.gradle.kts / build.gradle.kts / gradle.properties
├── gradlew / gradlew.bat / gradle/wrapper/
├── local.properties           # sdk.dir（不入库）
├── .gitignore
└── app/
    ├── build.gradle.kts
    └── src/main/
        ├── AndroidManifest.xml
        ├── res/               # strings(麦麦) / theme / colors / 矢量图标
        └── java/com/maizll/leafcommunity/
            ├── MainActivity.kt
            ├── data/
            │   ├── ApiClient.kt        # POST + cookie + 信封解析 + 异常
            │   ├── CommunityApi.kt     # getList(page,type,tax) / getPost(id)
            │   └── Models.kt           # PostItem / ApiEnvelope / PostDetail
            └── ui/
                ├── theme/Tokens.kt     # 颜色/间距/圆角/字号/固定尺寸
                ├── theme/Theme.kt      # MaterialTheme 映射
                └── home/HomeViewModel.kt / HomeScreen.kt
```

## 接口约定（阶段 0 用到）

- `POST https://www.maizll.com/wp-admin/admin-ajax.php`，`Content-Type: application/x-www-form-urlencoded`
- 列表：`action=mobile_community_get_list&page=1&per_page=10&type=post&tax=`
  返回 `{code:200, msg:"success", data:[...], has_more:true, total:10}`；`data[]` 含
  `id/title/desc/cover/thumb/avatar/user/cat/time/views/likes/comments/pay/price/vip/topic/plate_name/...`
- 详情：`action=mobile_community_get_post&id=<postId>`，返回 `{code:200, data:{id,title,content,user,avatar,likes,comments,...}}`
- 失败：`code != 200` 时抛 `ApiException(msg, code)`，UI 显示错误态和重试按钮

## 已知限制

- 没有登录态：CookieManager 会在同一进程内保留服务端 `Set-Cookie`，但没有登录页、没有 `_mcp_nonce`，写接口不可用（阶段 1 处理）
- 只做了首页；`HomeViewModel` 固定 `type = "post"`，没有分类/圈子切换
- 详情接口只封装未渲染；正文 HTML 的白名单渲染（`get_post` 返回的 `content`）留给阶段 1
- 没有深色主题（设计令牌只有浅色一套）
- 没做进程重启后的 cookie 持久化（阶段 1 用 `CookieManager` 落盘或 OkHttp CookieJar）

## 下一步：阶段 1 建议拆成 5 个并行任务

1. **阅读页**：`mobile_community_get_post` + 正文 HTML 白名单渲染（Compose `AndroidView(TextView)` 或手写轻量 HTML 解析器）+ 评论区 `mobile_community_get_comments`
2. **分类/圈子**：顶部 Tab（`mobile_community_get_circles` / `mobile_community_get_cats`）+ `get_list` 的 `type/tax/orderby/filter` 参数化 + 搜索 `s=`
3. **登录与会话**：登录表单 + cookie 持久化 + `_mcp_nonce` 获取 + 用户中心 `mobile_community_get_me` / `get_user`
4. **互动**：点赞/收藏/关注（`like_post` / `favorite_post` / `follow_user`）+ 消息列表 `get_msg`
5. **商城与支付**：`get_list` `type=shop`、购物车、下单/订单列表（依赖登录态，排在 3 之后）

每个任务都自带 UI + ViewModel + Api 封装，文件边界互不重叠；3 需要先定好 `Session`（CookieJar + nonce）这个共享组件。
