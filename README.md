# 落叶社区（maizll.com）

移动端社区 App 三件套源码仓库：

- `plugin/` —— WordPress 附加插件（后端接口 + 移动面板 + 在线更新）
- `app-spa/` —— App 前端 SPA（原生 JS，build.sh 生成 min 版）
- `update.json` —— **在线更新源**（App 与插件后台读取此文件比对版本）

## 发布流程
1. 更新 `update.json` 中 plugin.version / apk.versionCode·versionName
2. GitHub Release 上传三个附件（文件名固定）：
   - `mobile-community-panel.zip`
   - `maizll-leaf-community.apk`
   - （可选）`app-upload.zip`
3. 站点后台「社区面板 → 在线更新」一键升级；App 内「我的 → 检查更新」下载新 APK

> 下载地址使用 `releases/latest/download/<文件名>` 固定模式，无需每次改 update.json 的 URL。
