# verify/ — 可复现回归脚本

这 15 个 Node 脚本通过 **Chrome DevTools Protocol (CDP)** 连接 App 内 WebView，对 PiliL 玻璃化改版做自动化回归验证（搜索、播放、手势、清晰度、动态分页、启动骨架屏等）。它们是 `v1.0.1-glass` / `v1.0.2-glass` 收口验收所用的原始脚本。

## 前置条件

- Node.js（需内置 `fetch` 与 `WebSocket`，即 Node 22+），无需 `npm install`。
- **debug 包**：release 包按 `BuildConfig.DEBUG` 关闭了 WebView 远程调试（无 `webview_devtools_remote_*` 套接字），CDP 脚本只能在 debug 包上运行：
  ```bash
  ./gradlew :app:assembleDebug
  adb -s "$ANDROID_SERIAL" install -r app/build/outputs/apk/debug/app-debug.apk
  adb -s "$ANDROID_SERIAL" shell am start -n com.pilil.app/.MainActivity
  ```
- 把 WebView 调试套接字转发到本地端口（`$PID` 为 App 进程号，默认端口 9222）：
  ```bash
  PID=$(adb -s "$ANDROID_SERIAL" shell pidof com.pilil.app)
  adb -s "$ANDROID_SERIAL" forward tcp:9222 localabstract:webview_devtools_remote_${PID}
  ```
- 端口可被 `CDP_PORT` 环境变量覆盖（脚本内为 `http://127.0.0.1:${CDP_PORT:-9222}/json/list`）：
  ```bash
  CDP_PORT=9333 node verify/cdp_search_verify.mjs
  ```

> 验证环境约定：只在模拟器上跑（如 MuMu `127.0.0.1:16384` 或 `emulator-5554`），不要拿真机做破坏性测试。

## 脚本清单

| 脚本 | 用途 |
| --- | --- |
| `cdp_test.mjs` | 基础冒烟：遍历路由并收集控制台日志与网络事件 |
| `cdp_func.mjs` / `cdp_func2.mjs` | 早期功能探测（首页/播放/搜索/我的 渲染与交互） |
| `cdp_net.mjs` | 网络请求观测 |
| `cdp_boot_check.mjs` | 冷启动 / 骨架屏检查 |
| `cdp_search_verify.mjs` | 搜索页验证：输入、热词、历史、提交、取消、结果 |
| `cdp_play_diag.mjs` | 播放诊断：打开真实视频，收集 `playurl`/`stream` 请求与 `<video>` 状态 |
| `cdp_play_probe.mjs` | 播放页结构探测：`playurl` 字段、清晰度面板、DOM 结构 |
| `cdp_quality_verify.mjs` | 清晰度面板与档位切换验证（含默认清晰度） |
| `cdp_tap_probe.mjs` | 探测播放页单击/双击/手势的真实行为（修复前对照） |
| `cdp_tap_verify.mjs` | 播放页交互断言套件：单击显隐、双击暂停、进度条拖拽、按钮、长按 3x、全屏 |
| `cdp_feed_verify.mjs` | 动态页登录态分页验证（`/api/feed` 游标翻页、去重、收敛） |
| `cdp_feed_ui.mjs` | 动态页「加载更多」按钮路径验证 |
| `cdp_feed_converge.mjs` | 动态页到底提示与不再发请求的收敛验证 |
| `cdp_feed_observer2.mjs` | 动态页 `IntersectionObserver` 自动触底加载路径验证 |

## 备注

- 脚本输出 PASS/FAIL 行，退出码不代表断言结果，请读完整输出。
- 含登录态的用例（动态分页、点赞）需要 App 内已扫码登录；游客态下这些用例会走登录引导分支。
- `shots/` 截图、`base(5).apk`、`.tools/`、`decompiled/`、`parsed/`、`spike-webview-glass/` 属于过程资料，不入库。
