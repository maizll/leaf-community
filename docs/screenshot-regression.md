# 截图回归记录（v3.89.97 / App 5.0.78-native）

## 结论

- **Android 模拟器截图回归：未完成（环境限制）**。
  - 本机无 `/dev/kvm`（`ls /dev/kvm` → `no-kvm`），Android Emulator 37.3.10
    拒绝硬件加速缺失的启动；按官方提示设 `ANDROID_I_WANT_MY_TCG=yes` 强制软件模拟（QEMU TCG）后，
    AVD（`mcm_test`，android-35 google_apis x86_64）两次启动均在 boot 过程中出现
    `detected a hanging thread 'QEMU2 CPU0 thread' / 'QEMU2 main loop'` 并退出（进程消失、adb offline）。
  - 因此没有产出原生 App 的真机/模拟器页面截图；需要在有 KVM 的宿主机或真机上补做。

## 已执行的替代验证

| 项 | 命令 | 结果 |
| --- | --- | --- |
| App 编译 | `cd mobile-community-app-native && ./gradlew :app:assembleDebug --offline` | 成功，产出 APK（versionCode 204 / 5.0.78-native） |
| 成品验收 | `bash verify_artifacts.sh` | 127 / 127 通过 |
| H5 前端回归 | `cd test-rig && node ./regress.js` | 48 / 48 通过（含 420x420 视口、页面渲染与交互断言） |
| PHP 自测 | `php tools/selftest.php` | 8 / 8 通过 |
| 支付矩阵 | `php tools/test-payment-methods.php` | 36 / 36 通过 |
| 兼容层守卫 | `php tools/check-lite-guard.php` | 通过 |
| 离线 APK 下载 | `php tools/test-offline-apk.php` | 3 / 3 通过 |

## 待补（有 KVM/真机时）

1. 安装 APK：`adb install -r mobile-community-app-native/app/build/outputs/apk/debug/app-debug.apk`
2. 截图：首页 / 论坛 / 商城（商品详情+规格弹层）/ 购物车（多选）/ 确认订单 / 订单 / 我的 / 登录（OAuth 入口）/ 阅读页（编辑入口）/ 草稿箱（HTML 保留）
3. 重点回归：规格库存联动禁用、多件结算金额与后端一致、编辑已发布内容后原 HTML 保留、OAuth 回调自动登录。

## 环境探测记录

```
uname -m                        -> x86_64
ls -la /dev/kvm                 -> no-kvm
ANDROID_I_WANT_MY_TCG=yes emulator -avd mcm_test -no-window -no-audio -no-boot-anim \
  -gpu swiftshader_indirect -no-snapshot -accel off -cores 1 -memory 1536
# 日志：detected a hanging thread 'QEMU2 CPU0 thread' / 'QEMU2 main loop'，进程退出
```
