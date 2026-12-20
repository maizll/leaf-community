# 麦麦 App + 插件 · 买家部署指南（源码授权版）

> 本包包含：WordPress 插件 `mobile-community-panel`（含 H5 资源）、原生 Android App 源码（Kotlin + Compose）、构建与验收脚本。
> **本包不包含子比主题本身**，需自备正版子比主题（Zibll V9.x，兼容 V8+）；本包也不包含任何作者私有的签名证书、发布仓库或更新服务。

## 1. 环境要求
- WordPress 5.5+ / PHP 7.0+
- 子比主题 Zibll V8+（推荐 V9.x）
- 安装插件目录：`wp-content/plugins/mobile-community-panel/`，启用即可（后台菜单：社区面板）
- 依赖插件：无（REST/权限/付费/勋章/消息等全部复用子比主题体系）

## 2. 插件安装
1. 将 `mobile-community-panel.zip` 上传到「插件 → 安装插件 → 上传插件」并启用
2. 后台进入「社区面板」，按页面分组配置：首页 / 论坛 / 商城 / 外观（DIY）/ 系统
3. 后台改动即时生效（插件会在保存设置时清理配置缓存；App 端重新拉取 `get_circles` 配置）

## 3. 更新源（必须改成你自己的）
- 优先在后台「外观 → 功能模块开关 → 更新源仓库（owner/repo）」填你自己的 GitHub 仓库（插件与 APK 的 update.json / 安装包地址都据此生成，无需改代码）
- 如需彻底改名：`includes/class-mcp-update.php` / 主文件 `Update URI` 里指向原作者的 GitHub 仓库 → 换成你的仓库地址
- App 内检查更新：`mobile-community-app-native` 内 `update` 相关配置与站点 `update.json` 需指向你自己的发布地址
- 发布资产约定：`update.json`、`maizll-leaf-community.apk`（或改名后的 APK）

## 4. 原生 App 重新签名与改名
- 签名：`mobile-community-app-native/app/build.gradle.kts` 中 `signingConfigs` 的 keystore 路径/别名需换成**你自己的 keystore**（原作者的 keystore 不随包提供）
- 签名口令**不在仓库里**：改读 Gradle 属性 `mcmKsStorePassword` / `mcmKsKeyPassword`（写在 `~/.gradle/gradle.properties` 或构建时 `-PmcmKsStorePassword=… -PmcmKsKeyPassword=…`），或环境变量 `MCM_KS_PASS`
- 品牌：应用名、包名（`applicationId`）、图标、启动图、`brandName`、`org_*` 主体信息全部换成你的
- 构建：`cd mobile-community-app-native && ./gradlew assembleDebug`（或 `assembleRelease`）

## 5. 第三方依赖与许可
- 原生端：AndroidX Compose、OkHttp、Coil（Apache-2.0）、coil-svg（Apache-2.0）
- 图标：全部来自 Remix Icon 4.6.0（Apache-2.0，可商用），映射与许可声明见 `docs/iconfont-sources.md`；可用 `tools/remix_fetch.py` 复现或替换
- 子比主题相关：本插件不复制、不分发子比主题文件

## 6. 不随包交付的内容（请自行替换）
- 子比主题源码/授权（含任何解密副本）
- 原作者的 keystore、Git 凭据/token；**交付源码时排除 `.git` 目录**（其中的 remote 可能带有访问凭据，买家应使用自己的仓库）（授权空壳模块 class-mcp-license.php 已移除）
- 原作者的 GitHub/Gitee 仓库、演示站、更新服务
- 站点数据、用户数据、历史版本 APK/压缩包

## 7. 自检
- PHP：`php -l` 检查插件文件；`bash verify_artifacts.sh`（需在完整仓库结构中运行，会校验 APK 哈希与各项回归）
- PHP 回归：`selftest.php`、`test-payment-methods.php`、`test-img-url.php`、`test-umeta.php`、`test-app-tokens.php`、`test-offline-apk.php`
- App：`./gradlew assembleDebug`

## 8. 已完成 DIY 配置清单（后台「社区面板」）
- **自有特色·资源模板**：帖子可填写版本/平台/大小/类型/更新日志/最多 8 个下载方式（名称+链接+提取码）；帖子详情显示「资源信息」卡片，点下载自动计数、复制提取码并打开链接；列表接口带资源摘要（`is_resource`/`resource`）；付费内容未解锁时隐藏下载链接
- **账号注销与协议链接**：App「设置 → 账号与安全 → 注销账号」支持密码 + 确认词删除账号及名下内容（管理员账号需后台处理）；后台「外观 → 品牌与主体信息」可配置隐私政策/用户协议链接，登录页与关于页可点击打开
- **后台设置向导与演示图**：新增「开始」页签（30 秒上手说明 + 全部样式演示图）；论坛/首页/商城/卡片风格的每个样式选项旁都配有 App 真实排版的演示图；设置按 App 页面重新分组（首页/论坛/商城/用户/发布/外观/系统），字段 ID 不变、旧配置不丢
- **底部导航 DIY**：拖拽排序 + 开关显示 + 自定义名称 + 「显示文字」开关（纯图标底栏）
- **首页模块顺序 DIY**：公告条 / 频道条 / 轮播图 可排序、可隐藏
- **商城页模块顺序 DIY**：搜索条 / 轮播图 / 金刚区 / 排序栏 可排序、可隐藏
- **「我的」页入口 DIY**：8 个入口排序、每行 3/4/5 个、可隐藏文字；入口显隐开关
- **消息页入口 DIY**：4 个分类入口排序与显隐
- **搜索筛选 / 个人主页内容 Tab**：排序与显隐
- **全局设计令牌 DIY**：字号缩放 90/100/110/120%、布局密度 紧凑/标准/宽松、圆角（跟随子比主题圆角）、卡片风格 无边框/细描边/轻投影
- **外观预设 + 令牌 JSON 导入导出**：4 套预设一键切换，后台显示当前生效令牌
- **功能模块开关**：草稿箱、文章附件、内容评分、举报、长文目录、黑名单、分享长图
- **作者页 / 帖子详情页区块顺序 DIY**：后台拖拽排序 + 单独显隐（作者页：背景/简介/数据/关注/作品；详情页：作者/时间/分类/相关推荐/评论）
- **数据源 DIY**：作者作品列表可选内容类型（全部/文章/论坛帖/商品）与排序（最新/浏览/评论）；详情页「相关推荐」可选数据源（同分类/最新/最多浏览）
- **帖子编辑与草稿 HTML 保真**：阅读页「编辑」可改已发布内容（标题/正文/分类/封面，走 update_post）；草稿箱「继续编辑」和编辑页会保留原始 HTML，富文本标签与短代码原样提交，不支持的复杂块只读保留
- **第三方 OAuth 登录**：登录页微信/QQ/微博按钮在 App 内 WebView 打开主题授权页，回调后自动同步 Cookie 并刷新登录态（插件 `oauth_url` 封装主题 `zib_get_oauth_login_url`）
- **商城多件结算**：购物车支持勾选多件一起结算；插件 `order_preview` 支持 `items` 多商品，App 一次提交 `products[id][options][count]` 多件
- **规格-库存联动**：按商品 `stock_opts`（SKU 库存表）实时校验当前规格组合库存，售罄组合禁用选项、数量上限=该规格库存
- **交易页视觉统一**：购物车 / 确认订单 / 地址 / 订单 / 支付统一使用设计令牌与卡片化布局（含全选、合计实时计算、多件清单）
- 已有页面区块开关：帖子详情底部操作、商城卡片字段与商品详情区块、搜索历史/热搜、各页空态文案等
- **App 原生支付**：下单后 / 订单详情「去支付」进入原生支付页（选择支付方式 → 原生展示二维码或跳转支付 → 自动轮询结果）；插件接口 `pay_info` / `pay_initiate`（封装主题 `zibpay_initiate_pay`）；WebView 整页 `?mcp_pay=1` 仅兜底
- **内容分流**：首页只出文章（post），论坛页只出论坛帖（forum_post），商城只出商品（shop_product）
- **论坛三种列表样式**：卡片列表 / 动态九宫格（QQ空间式）/ 单列图文流；首页支持瀑布流与动态九宫格，样式选项在后台均带演示图
- **更新源可配置**：后台「更新源仓库（owner/repo）」→ 更新清单与安装包地址动态生成

## 9. 未完成 / 限制（供买家评估）
（已实现）长文目录：App 阅读页按 h1~h6 拆章节，弹窗列出目录并可进入该章节专注阅读
- 第三方 OAuth 登录依赖主题已启用对应登录方式并配置好回调域名；微信客户端内打开可能受第三方页面限制，可在系统浏览器完成授权后回到 App
- 商城支付：App 原生支付页（插件 `pay_info` / `pay_initiate` 接口：支付方式列表、二维码、跳转链接、轮询订单状态）；主题收银台整页 `?mcp_pay=1` 仅作兜底
- 规格-库存联动依赖商品配置了 SKU 库存表（stock_opts）；未配置时按商品总库存校验
- 帖子编辑支持标题/正文/分类/封面（与 update_post 能力一致）；商品价格等其他字段仍需网页端后台修改
- 原生 App 的真机/模拟器截图回归未完成（本机无 `/dev/kvm`，软件模拟 QEMU TCG 启动崩溃，详见 `docs/screenshot-regression.md`）；已完成构建、verify_artifacts 127 项与 H5 回归 48/48

- **商品购买流程**：规格弹层（仅选规格/数量）→ 全屏确认订单（地址簿/支付方式/价格明细/提交订单）→ 收银台（已选支付方式自动发起，可更换）→ 支付成功可查看发货信息；自动发货内容/卡密/网盘链接、快递单号与物流轨迹在「发货信息」页展示
