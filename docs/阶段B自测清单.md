# 阶段 B 自测清单（v3.89.99 / App 5.0.80-native）

> 说明：阶段 B 目前只有 **B1 的一部分**可以测试；B2（账号注销/合规）、B3（安全审计/兼容层）、B4（CI）尚未开发，测不到。
> 当前可测版本：插件 **3.89.99** · App **5.0.80-native（206，release 构建）**

## 一、可测内容

### 1. App 运行时站点地址切换
入口：App → 我的 → 设置 → 通用 → 站点地址

| 步骤 | 预期 |
| --- | --- |
| 填入你的站点根地址（`https://your-site.com`）→ 保存并切换 | 提示切换成功；当前登录态被清除；AppConfig 与用户资料从新站点重新拉取 |
| 关掉 App 重开 | 站点地址仍是刚设置的（SharedPreferences 持久化） |
| 填一个错误地址（如 `https://bad.invalid`） | 能保存但接口请求失败并给出网络错误；不影响 App 启动 |
| 点「恢复默认」 | 回到构建默认站点（默认 https://www.maizll.com），清登录态 |
| 粘贴带 `/wp-admin/admin-ajax.php` 或 `/wp-admin` 的地址 | 自动归一为站点根 + `/wp-admin/admin-ajax.php` |

### 2. 买家自有签名构建
```bash
cd app-source
./gradlew :app:assembleRelease \
  -PmcmStoreFile=/path/to/your.jks -PmcmStorePassword=*** \
  -PmcmKeyAlias=your-alias -PmcmKeyPassword=***
```
验收：
- 产物 `app/build/outputs/apk/release/app-release.apk`
- `apksigner verify --print-certs` 的证书 DN 是你的（不是 maizll）
- `aapt dump xmltree ... AndroidManifest.xml` 中无 `android:debuggable`
- 安装后版本为 5.0.80-native（206）

### 3. 白标基础项（当前需手工改）
- `app-source/app/src/main/res/values/strings.xml` 改 `app_name`
- `app-source/app/build.gradle.kts` 改 `versionCode` / `versionName`
- 必改项：图标替换 `app-source/app/src/main/res/mipmap-*`
- 注意：改 `applicationId` 需要同步改 `namespace` 与 Kotlin 包路径（当前没有一键脚本）

### 4. 从干净源码构建
- `app-source/` 目录应可直接 `./gradlew :app:assembleRelease`（不依赖仓库外的文件）
- 检查 `app-source/` 不含 `keystore/`、`local.properties`、`build/`
- **权威源码是仓库内 `app-source/`**（受 git 跟踪）。服务器上的 `/root/app/mobile-community-app-native` 只是**当前构建树**（工作副本，不在 git 内），只用来产出 APK；**不要在构建树里改代码**，否则改动不会进版本库。构建路径计划在下一轮随发版切到仓库树。

### 5. 插件与发布包
- 上传 `mobile-community-panel-v3.89.99.zip`（从 GitHub Release 下载）到 WP 后台
- 后台「社区面板」8 个页签显示正常，**开始** 页签有说明与 10 张演示图；网络能加载 `assets/admin/preview/*.png`
- 论坛设置三种样式（卡片/动态九宫格/单列图文流）切换后 App 重新进入生效
- 「设置 → 检查更新」能识别 3.89.99；APK 下载命中内置包（32MB 以内/2.33MB）

### 6. 更新与下载校验
- 插件内置 APK md5：`f8318bfe5d70fc9a6b4b5a39f832ca4c`（2,333,829 B）
- 更新清单 `update.json` 中 `plugin.version=3.89.99`、`apk.versionCode=206`

## 二、尚未开发（阶段 B 剩余项）

| 项 | 状态 |
| --- | --- |
| 一键白标脚本（包名/应用名/图标/版本/默认站点） | 未开发（当前只能手改） |
| 插件安装向导 / 环境检测（WP 版本、子比、zibpay、PHP 扩展） | 未开发 |
| AAB 打包与产物命名规范 | 未开发 |
| **账号注销**（App + 插件） | 已开发（待自测）：设置 → 账号与安全 → 注销账号 |
| 数据导出/清除、隐私政策/用户协议页、SDK 清单、权限说明 | 协议链接已实现（后台配置 `org_privacy_url`/`org_agreement_url`）；权限/SDK 清单见 `docs/合规与隐私说明.md` |
| 安全审计（AJAX 权限/nonce/限流、上传、SQL、XSS、越权、OAuth、WebView、支付回调） | 未开发 |
| 统一错误码/日志（脱敏）、子比/zibpay 兼容降级层 | 未开发 |
| CI（PHP lint + Gradle 构建 + 单元测试） | 未开发 |
| 发布脚本自动化（构建 → 更新 update.json → 上传 Release） | 部分手工（tools/release.sh 仅覆盖插件侧） |
| 真机验证记录与截图 | 待你测试 |

## 三、问题反馈模板

```text
环境：手机型号 / Android 版本 / WP 版本 / 子比版本 / zibpay 是否启用
版本：插件 3.89.99 / App 5.0.80-native(206)
步骤：
1.
2.
实际结果：
预期结果：
附件：截图或 logcat
```
