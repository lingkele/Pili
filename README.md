# PiliL-Glass

PiliL 第三方客户端的 **Compose 真折射液态玻璃** 改造。当前主线版本：`2.0.0-compose`（路线 B：全站纯 Compose，零 WebView、零 UiBridge）。上一代 WebView 混合玻璃版停在 `1.0.3-glass`（路线 A），源码保留在 `pilil-compose/` 供对照，不再追加功能。

首页、动态、我的、设置、搜索、播放六个页面全部由 Jetpack Compose 绘制，列表自身作为 Haze 采样源；玻璃节点用 [Haze 2.3.0](https://github.com/chrisbanes/haze) 绘制真折射，播放器用 Media3 ExoPlayer 1.5.1 直出视频流；B 站接口封装 `Bili.java` 与本机回环代理 `LocalServer.java` 沿用 A 路线，数据获取方式未变。

## 版本线

| 版本 | 路线 | 包名 | 形态 |
| --- | --- | --- | --- |
| `2.0.0-compose`（当前） | B | `com.pilil.app.compose` | 全站六页纯 Compose，可与 A 包同机共存 |
| `1.0.3-glass`（冻结） | A | `com.pilil.app` | Compose 玻璃外壳 + WebView 前端，最后一个 A 版本 |

## 主要特性

- **真折射玻璃 chrome**：顶栏、悬浮底栏、分段选择与独立玻璃按钮均为独立 `hazeGlass` 节点；`LazyColumn` / 占位页自身挂 `hazeSource(state, inputSharing = HazeInputSharing.Auto)`，多块玻璃并存时共享一次离屏渲染、单玻璃/无玻璃场景自动释放显存。
- **物理按压反馈与速度色散**：`PressInteraction` 驱动缩镜、跟随手指的凹坑高光与光斑；滚动速度逐帧衰减驱动分光边缘；底栏 52dp ↔ 40dp 随滚动收起。
- **顶栏按页切换**：首页分段（推荐 / 热门 / 影视 / 知识）、动态分段 + 发布钮、我的齿轮、搜索玻璃输入框、设置返回钮；搜索与设置页隐藏底栏并保留页面级 `hazeSource`。
- **首页**：双列卡片、封面 `LruCache` 加载、分区切换、按行提前触发的自动分页、下拉刷新。
- **动态**：全部 / 视频 / 图文 / 转发分区、游客引导、视频/图文/转发/点赞卡片、游标分页与下拉刷新；扫码登录弹窗用 zxing 3.5.3 本地渲染真二维码，每 2 秒轮询 `/api/login/poll`。
- **我的与设置**：登录态头部、统计、常用功能、最近观看；6 组设置（外观 / 播放 / 弹幕 / 手势 / 导航 / 存储与关于）以及清晰度、屏蔽等级、长按倍速、清缓存确认弹窗，偏好与登录态持久化在 `pili.state.v1`。
- **搜索**：搜索历史与热门词、360ms 防抖自动搜索、空态 / 错误重试、分页追加、清空历史二次确认。
- **播放页**：SurfaceView 直挂 ExoPlayer（不依赖 media3-ui）；`/api/stream` 主线路与 `/api/playurl` 的 `backup_url` 备线、出错或 15 秒首帧超时按序回退并恢复进度/倍速；播放位置驱动的 Canvas 真弹幕与暂停定格；玻璃控制条含进度拖动、倍速、弹幕开关与发送、清晰度切换、横屏全屏，以及单击显隐 / 双击暂停 / 横拖进度 / 左右半屏亮度音量 / 中央上下全屏手势；简介与评论双 tab、热门/最新排序、评论分页与楼中楼、7 项三连操作、相关推荐、自动连播。
- **数据与本地状态**：`/api/home`、`/api/rank`、`/api/feed`、`/api/me`、`/api/upstat`、`/api/view`、`/api/playurl`、`/api/related`、`/api/replies`、`/api/reply/sub`、`/api/danmaku`、`/api/search`、`/api/login/qr`、`/api/login/poll`、`/api/logout`、`/api/img`、`/api/stream` 均走本机 `127.0.0.1` 回环；明文流量只对 `127.0.0.1` / `localhost` 放行；图片与流地址统一归一化为 `https://`。

## 工程结构

```
pilil-compose-b/               路线 B（当前主线，2.0.0-compose）
  app/src/main/java/com/pilil/app/
    MainActivity.kt            六页状态机、主题联动、返回栈、横屏全屏
    PiliLGlass.kt              玻璃外壳：顶栏/底栏/分段/按钮/色散/按压反馈
    HomeScreen.kt / HomeRepository.kt
    FeedScreen.kt / LoginSheet.kt / QrBitmap.kt
    MeScreen.kt / SettingsScreen.kt / SearchScreen.kt
    PlayerScreen.kt / PlayerStage.kt / PlayerComments.kt
    AppStore.kt                本地偏好、搜索历史、点赞/收藏/关注、最近观看
    PiliIcons.kt               自带线性图标集
    Bili.java / LocalServer.java   沿用自 A 路线的数据层与本地代理
  app/src/main/res/xml/network_security_config.xml
pilil-compose/                 路线 A（1.0.3-glass，WebView 混合，已冻结）
verify/                        路线 A 的 15 个 CDP 回归脚本 + README
docs/
  PiliL真折射液态玻璃路线AB对比.docx   路线决策文档 + 终态章节 + 改道记录
  screenshots/                 路线 A 验证截图
  screenshots-b/               路线 B 关键截图（首页深浅色、动态、扫码、我的、设置、搜索、播放、评论、全屏）
release/                       当前版本交付包（PiliL-2.0.0-compose.apk）
```

## 构建

需要 JDK 17 与 Android SDK（minSdk 24 / targetSdk 34，compileSdk 见 `app/build.gradle.kts`），以及 Gradle Wrapper 对应发行版：

```bash
cd pilil-compose-b
./gradlew :app:assembleRelease
```

产物在 `app/build/outputs/apk/release/app-release.apk`（release 配置使用 debug 签名，仅用于本地调试）。依赖中的 `androidx.media3:media3-exoplayer:1.5.1` 若本机 Gradle 缓存不完整，首次构建需联网解析一次，之后可离线构建。

## 发布包

`release/PiliL-2.0.0-compose.apk` 是当前主线版本的 release 构建（12,328,616 字节 / 约 11.8 MB，SHA-256 `b8f372ce547c51edc9aa883fa1429b69f10ababbc245346eb7e6c928a6f8feae`，versionCode 202，applicationId `com.pilil.app.compose`，debug 签名，仅用于本地调试与效果演示），对应源码即本仓库的 `pilil-compose-b/`，可按上面的命令自行重建。它是基于第三方客户端的技术演示产物，请勿分发或商用。

历史版本保留在 GitHub Release 页面，其 tag 指向各自旧提交，不再改写：`v1.0.3-glass`（10,363,731 字节，SHA-256 `f0a8791d7b33aae843b80da57cd4295d9b986d1e27c1a897d332800a90f504a7`）、`v1.0.2-glass`（10,363,343 字节，SHA-256 `63db3b5199de61dbca9cf014a3e62feacf3ce782a7c3127d9b4e87af88b70f1a`）、`v1.0.1-glass`（10,362,711 字节，SHA-256 `4b2198e9c5bbce2ac100ed186ec2dede374056441bd9ec79e6d5fbeb5286e17f`）。

## 验证与性能基线

- 回归方式：release 包在 MuMu 模拟器（Android 15，1080×1920 @280dpi，游客态）逐页黑盒回归，截图归档在 `shots/b-slice/`（22 张）、`shots/b-pages/`（15 张）、`shots/b-player/`（34 张），关键截图入库 `docs/screenshots-b/`。
- 已实测：首页深浅色滚动真折射与色散、推荐 10 页收敛、热门 20 条到底、下拉刷新；动态游客引导与分区切换、二维码真生成；我的页与设置 6 组、深色开关与选择弹窗；搜索历史/热词与「机械臂」真实结果（1000 条）；播放页从首页 / 搜索 / 最近观看三入口真流起播、真实弹幕与本机发送弹幕、720P→360P 切换续播、评论与楼中楼真实加载、横屏全屏与返回、深浅色与进度续播。
- 帧率：首页静止 3 秒 `dumpsys gfxinfo` Total frames 0 / Janky 0；播放中静止 2 秒 17 frames / 0 janky。无 FATAL EXCEPTION / ANR。
- 内存：冷启动首页 `dumpsys meminfo` TOTAL PSS 193 MB（首版切片稳态 159 MB、峰值 227 MB）；播放中峰值约 425 MB（含解码器与画面缓冲；MuMu 为模拟器环境，非真机数据）。

## 已知限制

- **播放备线切换未在设备上注入故障验证**：`/api/playurl` 的 `backup_url` 归一化与 `PlayerController` 的 15 秒首帧超时、按序回退逻辑已实现，但回归时只验证了正常主线路起播与清晰度切换；错误态与备线切换表现沿用静态检查结论。
- **登录后页面未用真实账号回归**：扫码弹窗能真实生成二维码并轮询，但设备回归全程为游客态；动态流、登录态我的页与已登录评论发送未实测。
- **写操作仅本地记录**：点赞 / 点踩 / 投币 / 收藏 / 关注、评论与回复发布、最近观看、搜索历史均保存在 `pili.state.v1`，不回写 B 站服务器；我的页「历史 / 收藏 / 稍后看 / 收藏夹」入口目前为本地态或提示。
- **部分设置项只保存偏好未接入运行时**：长按加速与长按倍速、仅 Wi-Fi 下缓存、弹幕屏蔽等级、左右半屏滑动调节开关尚未驱动播放器行为（滑动调亮度/音量当前始终生效）；深色、跟随系统、默认清晰度、自动连播、双击暂停、弹幕显示、左右滑切页、重复点击底栏刷新已接入。
- 动态图片 / 视频封面仅走内存 `LruCache`，未做磁盘缓存；清缓存只清内存与计数。
- SharedPreferences 中的登录凭据仍为明文，未接入 Keystore 加密（演示定位，不处理）。
- release 使用 debug 签名，未启用 R8 / 混淆；release 包无 WebView，`verify/` 的 CDP 脚本只适用于路线 A 的 debug 包。
- Haze 共享离屏层显存成本 Haze 文档称约 25–33 MiB，未在设备上量化。

## 上游与说明

- 上游策略：冻结在以 PiliL v1.0.0（原始 `base(5).apk`）为基线，不主动合并原版后续更新；仅当原版修复安全漏洞或 B 站接口失效时才 cherry-pick。本仓库代码为独立演进的分支。
- 本仓库只包含两条路线的改造源码、Gradle 配置、路线对比文档、`verify/` 脚本与少量验证截图；原始 APK、反编译产物、构建缓存、过程截图与工作日志均未纳入。
- 这是基于第三方客户端的学习性改造，请勿用于分发或商用；接口调用需遵守对应平台的服务条款。
