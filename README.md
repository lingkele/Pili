# PiliL-Glass

PiliL 第三方客户端的 **Compose 真折射液态玻璃** 改造，以及首页推荐流 / 动态页的增量分页。当前收口版本：`1.0.3-glass`。

原生侧用 Jetpack Compose + [Haze 2.3.0](https://github.com/chrisbanes/haze) 绘制真实的折射玻璃顶栏与悬浮底栏；前端仍是原有的 WebView 混合架构（ES Module + CSS），不做重写。`hazeSource` 挂在 WebView 外层容器即可采样，不需要 Android 17 QPR2 的平台 backdrop。

## 主要特性

- **真折射玻璃 chrome**：首页 / 动态 / 设置 / 我的 / 搜索顶栏与悬浮底栏、搜索钮均为独立 `hazeGlass` 节点，`HazeInputSharing.Always` 共享离屏层，静止时零帧重绘；搜索框支持 Compose 输入与 Web 热词/历史双向同步。
- **物理按压反馈**：`PressInteraction` 驱动 `refractionMultiplier` 缩镜、跟随手指的凹坑高光、按下光斑与微缩。
- **速度色散**：滚动速度经 `onScrollDelta` 回传并逐帧衰减，驱动 `chromaticAberrationStrength` 与 RGB 分光边缘。
- **滚动收起底栏**：52dp ↔ 40dp、图标与玻璃圆同步缩放；指示器临界阻尼弹簧（stiffness 340）跟手到位。
- **ProgressiveTopBar**：上方导航栏渐进材质，配合分段可拖动吸附、两端露字。
- **增量分页**：首页推荐流用 `fresh_idx` 递增游标，动态页用 `offset` 游标，均为 `IntersectionObserver` 预加载 + 去重追加 + 收敛到底提示；动态页已在登录态下实测 10 页 200 条收敛。
- **播放页交互**：单击立即显隐控制条、双击 350ms 暂停/继续；控制行内 B 站式细线进度条 + 小电视拖拽把手；清晰度切换、默认清晰度与首次缓冲超时兜底均已修复。
- **健壮性与体积**：Web 请求增加 12 秒超时兜底避免骨架屏永久挂起；release 关闭 `setWebContentsDebuggingEnabled`（仅 debug 开启）；内置演示视频压缩至 199KB。
- **明文流量收窄（1.0.2）**：移除全局 `usesCleartextTraffic`，改由 `res/xml/network_security_config.xml` 仅对 `127.0.0.1` / `localhost` 放行明文；`Bili.pic()` / `Bili.proxyStream()` 将上游 `http://` 与 `//` 地址统一升级为 `https://`，封面、头像与视频流均经 https 代理。
- **显存按需释放（1.0.3）**：`hazeSource` 输入共享由 `Always` 调整为 `Auto`——多块玻璃同时采样时仍共享一次离屏渲染，播放页等无玻璃/单玻璃场景自动释放约 25–33 MiB 峰值显存。
- **播放备线容错（1.0.3）**：`Bili.playurl()` 保留上游已签名的 `backup_url` 并经 `/api/stream` 归一化；主线路 `<video>` error 或 15 秒首帧超时时按序切换备线并保留播放进度，全部失败才显示错误态。

## 工程结构

```
pilil-compose/                 Compose 工程（包名 com.pilil.app）
  app/src/main/java/com/pilil/app/   MainActivity / PiliLGlass / PiliIcons / Bili / LocalServer / UiBridge
  app/src/main/assets/web/    前端（js/ screens/ css/ index.html）
  app/src/main/res/xml/       network_security_config.xml（仅本机回环放行明文）
verify/                       可复现回归脚本（15 个 CDP 脚本 + README）
docs/
  PiliL真折射液态玻璃路线AB对比.docx   路线 A/B 决策文档 + 第九章「收口时的最终状态」
  screenshots/               关键验证截图（指示器修复、触底提示、排行榜到底）
release/                      当前版本交付包（PiliL-1.0.3-glass.apk）
```

## 构建

需要 JDK 17、Android SDK（compileSdk 37.2）与 Gradle Wrapper 对应发行版：

```bash
cd pilil-compose
./gradlew :app:assembleRelease
```

产物在 `app/build/outputs/apk/release/app-release.apk`（release 配置使用 debug 签名，仅用于本地调试）。

## 发布包

`release/PiliL-1.0.3-glass.apk` 是当前收口版本的 release 构建（10,363,731 字节 / 约 9.9MB，SHA-256 `f0a8791d7b33aae843b80da57cd4295d9b986d1e27c1a897d332800a90f504a7`，versionCode 103，使用 debug 签名，仅用于本地调试与效果演示），对应源码即本仓库的 `pilil-compose/`，可按上面的命令自行重建。它是基于第三方客户端的技术演示产物，请勿分发或商用。

历史版本 `v1.0.2-glass`（10,363,343 字节，SHA-256 `63db3b5199de61dbca9cf014a3e62feacf3ce782a7c3127d9b4e87af88b70f1a`）与 `v1.0.1-glass`（10,362,711 字节，SHA-256 `4b2198e9c5bbce2ac100ed186ec2dede374056441bd9ec79e6d5fbeb5286e17f`）保留在 GitHub Release 页面，其 tag 仍指向各自旧提交，不再改写。

## 验证与性能基线

- 回归方式：`verify/` 下的 CDP 脚本（需 debug 包，release 已关闭 WebView 远程调试）；用法见 `verify/README.md`。收口时另用 release 包在 MuMu 模拟器（Android 15，1080×1920 @280dpi，游客态）做了全路径黑盒回归：首页推荐流 10 页收敛、热门 20 条到底提示、我的/设置深色切换、搜索热词出结果、播放开播/暂停/全屏/评论/相关推荐、冷启动 5 次无骨架屏。
- 静止 3 秒 `dumpsys gfxinfo`：Total frames 0、Janky 0。
- 连续滑动 6 次：Total frames 213、Janky 39（18.31%）、p50 25ms / p90 53ms / p95 65ms / p99 73ms、Missed Vsync 17（模拟器软件渲染基线，非真机数据）。
- 内存：`dumpsys meminfo` TOTAL PSS 133–141 MB（Java 3.8–11.5 MB、Native ≈ 12 MB、Code ≈ 60 MB、System ≈ 39 MB）；MuMu 上 Graphics 项报 0，Haze 共享离屏层的 GPU 显存无法量化。

## 已知限制

- SharedPreferences 中的登录凭据仍为明文，未接入 Keystore 加密（演示定位，不处理）。
- release 使用 debug 签名，未启用 R8 / 混淆。
- Haze 共享离屏层显存成本 Haze 文档称约 25–33 MiB，未在设备上量化；仅在出现 OOM 或掉帧时降级（关闭 `HazeInputSharing` 或退回 `Performance` 模式）。
- release 包无 WebView 调试套接字，CDP 回归脚本只能在 debug 包上运行。
- 播放错误态与重试：`v1.0.2` 收口时因模拟器卡死未复测，沿用上一轮 debug 包 CDP 结论；`1.0.3` 新增的主备线路自动切换已验证 `playurl` 返回的 `backups` 字段及主/备线路经 `/api/stream` 均返回 HTTP 206，但未在设备上实际注入线路故障验证前端切换动画与进度恢复。

## 上游与说明

- 上游策略：冻结在以 PiliL v1.0.0（原始 `base(5).apk`）为基线，不主动合并原版后续更新；仅当原版修复安全漏洞或 B 站接口失效时才 cherry-pick。本仓库代码为独立演进的分支。
- 仓库只包含项目自有改造源码、Gradle 配置、路线对比文档、`verify/` 脚本与少量验证截图；原始 APK、反编译产物、构建缓存、大量过程截图与工作日志均未纳入。
- 这是基于第三方客户端的学习性改造，请勿用于分发或商用；接口调用需遵守对应平台的服务条款。
