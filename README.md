# PiliL-Glass

PiliL 第三方客户端的 **Compose 真折射液态玻璃** 改造，以及首页推荐流 / 动态页的增量分页。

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

## 工程结构

```
pilil-compose/                 Compose 工程（包名 com.pilil.app）
  app/src/main/java/com/pilil/app/   MainActivity / PiliLGlass / PiliIcons / Bili / LocalServer / UiBridge
  app/src/main/assets/web/    前端（js/ screens/ css/ index.html）
docs/
  PiliL真折射液态玻璃路线AB对比.docx
  screenshots/               关键验证截图（指示器修复、触底提示、排行榜到底）
```

## 构建

需要 JDK 17、Android SDK（compileSdk 37.2）与 Gradle Wrapper 对应发行版：

```bash
cd pilil-compose
./gradlew :app:assembleRelease
```

产物在 `app/build/outputs/apk/release/app-release.apk`（release 配置使用 debug 签名，仅用于本地调试）。

## 发布包

`release/PiliL-1.0.1-glass.apk` 是本改造的 release 构建（10,362,711 字节 / 约 9.9MB，SHA-256 `4b2198e9c5bbce2ac100ed186ec2dede374056441bd9ec79e6d5fbeb5286e17f`，使用 debug 签名，仅用于本地调试与效果演示），对应源码即本仓库的 `pilil-compose/`，可按上面的命令自行重建。它是基于第三方客户端的技术演示产物，请勿分发或商用。

## 说明

- 仓库只包含项目自有改造源码、Gradle 配置、路线对比文档与少量验证截图；原始 APK、反编译产物、构建缓存与大量过程截图均未纳入。
- 这是基于第三方客户端的学习性改造，请勿用于分发或商用；接口调用需遵守对应平台的服务条款。
