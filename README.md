# 里程志 MileNote

![Release](https://img.shields.io/github/v/release/Selwiro/MileNoteAndroid?include_prereleases&label=release&color=55758b)
![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?logo=kotlin&logoColor=white)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203%20Expressive-4285F4?logo=jetpackcompose&logoColor=white)

**简体中文** · [English](README.en.md)

里程志（MileNote）是一款**开源、原生、本地优先的 Android 用车小助手**，支持多车管理、日常费用记录、油耗与电耗分析、保养计划和用车成本统计。

应用无需注册账号，数据默认保存在手机本地，不依赖开发者服务器。需要在不同设备之间同步时，也可以连接自己的 WebDAV 存储服务，并可选开启加密上传（默认关闭）。

无论是加油、充电、停车，还是保险、维修与定期保养，都可以集中记录和管理，并通过统计图表了解车辆的使用情况与长期支出。

[**官网与下载**](https://selwiro.github.io/MileNoteAndroid/)  · [**用户手册**](https://selwiro.github.io/MileNoteAndroid/manual/)  · [问题反馈](https://github.com/Selwiro/MileNoteAndroid/issues)

## 应用特点

- **本地优先，无需账号：** 数据默认只保存在设备上，没有订阅、广告或埋点统计。
- **燃油车、插电混动与纯电动车：** 分别提供油耗、油耗 + 电耗双口径、电耗分析，以及对应的保养方案。
- **多车独立管理：** 不同车辆的费用、能耗和保养记录相互独立，完整备份包含全部车辆。
- **分类与项目库可自定义：** 内置费用分类和保养项目都可以改名或隐藏（加油/保险/保养/维修 4 类不可删除）；隐藏只影响新建记录的候选，历史记录与统计不变。
- **数据方便迁移：** 支持从小熊油耗、钱迹导入记录；费用 CSV 可导出、改完再导回（按记录编号原位更新），另有 JSON 完整备份和可选的 WebDAV 同步（可加密上传）。
- **设备之间能对齐：** WebDAV 上按记录做三向合并，两台设备互相同步，删除也能正确传播，不会把对方的记录覆盖掉。
- **账目能自查：** 数据体检用 16 条规则找出里程倒挂、重复记录、日期与金额异常，可直接删除重复或修复提醒。

## 界面预览

截图取自内置演示数据（全部为合成示例）。界面会随版本迭代调整；具体怎么操作以[用户手册](https://selwiro.github.io/MileNoteAndroid/manual/)为准，最新截图见[官方网站](https://selwiro.github.io/MileNoteAndroid/#screens)。

| 用车总览 | 记一笔 | 用车报告 | 维修保养 |
|:---:|:---:|:---:|:---:|
| <img src="https://raw.githubusercontent.com/Selwiro/MileNoteAndroid/gh-pages/assets/screens/dashboard.webp" width="180" alt="用车总览"> | <img src="https://raw.githubusercontent.com/Selwiro/MileNoteAndroid/gh-pages/assets/screens/editor.webp" width="180" alt="记一笔"> | <img src="https://raw.githubusercontent.com/Selwiro/MileNoteAndroid/gh-pages/assets/screens/report.webp" width="180" alt="用车报告"> | <img src="https://raw.githubusercontent.com/Selwiro/MileNoteAndroid/gh-pages/assets/screens/maintenance.webp" width="180" alt="维修保养"> |

## 用户手册

功能怎么用、字段怎么填、计算口径和已知限制，都放到[用户手册](https://selwiro.github.io/MileNoteAndroid/manual/)里了。手册按「开始使用」「日常使用」「数据与同步」「设置与其它」分组，顶部可以直接搜索。

先看[开始使用](https://selwiro.github.io/MileNoteAndroid/manual/getting-started/)和[常见问题与限制](https://selwiro.github.io/MileNoteAndroid/manual/faq/)能解决多数问题。WebDAV 仅前台同步、当前不支持日历导出等限制，也都写在那里。

## 下载与安装

当前发布版本为 **v1.1.0（versionCode 112，导入体验更新）**，2026-12-01 起通过 GitHub Releases 发布；从 0.43.0 / 0.44.x / 1.0.0 / 1.0.1 可直接覆盖安装，数据保留。

可通过以下渠道下载：

- [官方网站与下载页](https://selwiro.github.io/MileNoteAndroid/)
- [GitHub Releases](https://github.com/Selwiro/MileNoteAndroid/releases)

GitHub Releases 提供 APK、版本说明与 SHA-256 校验文件。官网也会从 GitHub Releases 读取最新版本、安装包大小及校验值。

### 系统要求

| 项目 | 要求 |
|---|---|
| Android 版本 | Android 8.0（API 26）及以上 |
| CPU 架构 | arm64-v8a / armeabi-v7a |
| APK 大小 | 约 19 MB |
| 安装方式 | 自签名 APK |

首次安装时，Android 可能要求允许浏览器或文件管理器「安装未知应用」。

安装后可以先体验内置演示模式，再添加车辆并开始正式记账。建议在使用初期导出一次完整 JSON 备份，熟悉备份与恢复流程。

**注意：** 使用不同签名密钥构建的 APK 无法互相覆盖安装。卸载应用、清除应用数据或更换设备前，请先备份数据。

## 数据与隐私

里程志不提供账号体系，也不在开发者服务器上保存用户数据。

应用的数据处理遵循以下方式：

| 项目 | 处理方式 |
|---|---|
| 数据存储 | 保存在应用私有目录下的单文件 `version:2` JSON |
| 写入方式 | 原子写入，降低写入中断造成文件损坏的风险 |
| 车辆图片 | 以 dataURL 形式包含在数据中 |
| 文件导入 | 在设备端解析，不上传原始导入文件 |
| 小票 OCR | 在设备端识别，不上传或保存识别用图片 |
| WebDAV | 由用户自行配置，仅使用 HTTPS；默认上传明文 JSON，可开启加密上传（远端为 AES-256-GCM 密文） |
| 账号与统计 | 无账号、无订阅、无广告、无埋点统计 |

应用使用的权限只有网络和粗略定位。其中，粗略定位仅用于今日油价功能。

数据默认不会上传到开发者服务器；但使用今日油价、检查更新或自行配置 WebDAV 等联网功能时，应用仍会与相应外部服务通信。

油价抓取全部走 HTTPS，只发送省份名称，不发送记录、图片或定位坐标。

### 数据备份

数据保存在应用私有目录，卸载应用或清除应用数据可能使其丢失。

因此，建议定期导出完整 JSON 备份，并保存到手机以外的位置。

完整备份包含车辆图片和全部记录，请像保管其他个人文件一样妥善保管。

## 已知限制

- 没有账号式实时同步，WebDAV 只在应用前台运行。
- 保养到期只在应用内提示，不发系统通知，也不能导出到系统日历。
- 固定竖屏，没有平板或横屏双栏布局。
- 纯电暂不支持充电小票 OCR、电池健康分析或续航估算。
- 今日油价和调价方向仅供参考；成本只算已录入的数据，不包括折旧、贷款利息等。
- WebDAV 未加密时远端是明文 JSON；加密密码只在本机、无法找回；不同签名的 APK 不能覆盖安装。

更完整的说明见[用户手册的「常见问题与限制」](https://selwiro.github.io/MileNoteAndroid/manual/faq/)。

## 开发计划

**1.1.0 已发布**（2026-12-01，vc 112），小熊 xlsx 多表导入、目标车辆、多表会话与按分类编辑；并修复多表撤销 / 插混充电行等导入问题。

**版本计划：**

- **1.0.0：** 首个正式版（已发布，2026-11-20），包含多车管理、能耗分析、保养计划、用车报告、数据体检、固定目录备份与双设备同步。
- **1.0.1：** 修复「元/升」单价漏识别（表单里出现 8.669267… 这类长尾）与「量 × 价」覆盖实付的问题（已发布，2026-11-24）。
- **1.1.0：** 小熊油耗 XLSX 多表与费用记录导入、导入目标车辆、多工作表逐张继续/跳过/撤销、按分类行编辑（已发布，2026-12-01）。
- **1.1.x：** 问题修复与小改进。
- **后续 1.x：** 复杂表头导入、自定义日期报告等；**1.2：** 快速更新里程、车辆事项到期。
- 之后按语义化版本规则（SemVer）管理版本号。

其他功能需求可以通过 [GitHub Issues](https://github.com/Selwiro/MileNoteAndroid/issues) 提交和讨论。尚未明确安排的功能不代表已经进入开发计划。

具体更新内容以 [Releases](https://github.com/Selwiro/MileNoteAndroid/releases) 为准。

---

## 开发者文档

以下内容面向希望自行构建、研究代码或参与开发的用户。

### 技术栈

里程志使用 Kotlin 开发，采用 Android 原生技术栈。

| 技术 | 用途 |
|---|---|
| Kotlin | 主要开发语言 |
| Jetpack Compose | 声明式 UI |
| Material 3 Expressive | 界面组件与主题 |
| Compose Navigation | 页面导航 |
| DataStore | 应用设置持久化 |
| JSON Snapshot | 数据存储 |
| Tesseract4Android | 设备端中英文文字识别（Apache-2.0，内置 tessdata_fast 模型） |
| OkHttp | WebDAV 网络通信 |
| Android Keystore | 连接密码安全存储 |

架构采用单 Activity + Compose Navigation。业务计算与数据模型主要放在独立的纯 Kotlin 领域模块中，便于测试和复用。

### 项目结构

```text
MileNoteAndroid/
├── app/                  # Android 应用模块
│   └── src/test/         # App 单元测试
├── domain/               # 纯 Kotlin 领域模块
│   └── src/test/         # 领域单元测试
├── gradle/               # Gradle Wrapper 配置
├── docs/manual/          # 用户手册源文件（MkDocs）
├── build.sh              # Release 构建与归档
├── dev-gradle.sh         # 开发构建辅助脚本
├── AGENTS.md             # 项目开发约定
├── README.md             # 中文说明
└── README.en.md          # English README
```

各模块主要职责如下：

- **`app/`：** Compose 界面、ViewModel、数据读写、OCR、文件导入导出、WebDAV 和 Android 平台集成。
- **`domain/`：** 数据模型、满箱法与满电法、保养计划、统计计算、备份合并及导入解析等领域逻辑。
- **`app/src/test/`：** App 层单元测试。
- **`domain/src/test/`：** 领域层 JVM 单元测试。

### 构建环境

项目需要 JDK 17 或更高版本，以及 Android SDK Platform 37 与 Build-Tools 36.0.0（AGP 9.5.0 默认版本）。

Gradle 由仓库中的 Wrapper 提供，首次构建时自动下载，无需单独安装全局 Gradle。

以下是目前通过构建与测试的版本组合：

| 组件 | 版本 |
|---|---|
| Gradle | 9.6.0 |
| Android Gradle Plugin | 9.5.0 |
| Kotlin | 2.4.21 |
| Compose BOM | 2026.09.00 |
| Material 3 | 1.5.0-beta02 |
| compileSdk / targetSdk | 37 / 36 |
| minSdk | 26 |

建议优先使用以上组合，升级依赖前先验证构建和测试结果。

### 获取源码

```bash
git clone https://github.com/Selwiro/MileNoteAndroid.git
cd MileNoteAndroid
```

可以直接使用 Android Studio 打开仓库根目录。

命令行构建时，通过 `ANDROID_HOME` 指定 Android SDK 路径，或使用 Android Studio 自动生成 `local.properties`。

### 构建 Debug APK

```bash
./gradlew :app:assembleDebug
```

构建结果位于：

```text
app/build/outputs/apk/debug/app-debug.apk
```

### 运行测试

```bash
./gradlew :domain:test :app:testDebugUnitTest
```

当前包含 **543 项领域层单元测试**和 **454 项 App 层单元测试**。

### 构建 Release APK

```bash
./build.sh release
```

脚本会执行包含 R8 的 Release 构建，并将产物归档到仓库的 `dist/` 目录，同时生成 `.sha256` 校验文件。

可以通过环境变量修改归档位置：

```bash
MILENOTE_OUT_DIR=/path/to/output ./build.sh release
```

### 配置构建镜像

中国大陆网络环境下，可以使用仓库提供的阿里云镜像配置：

```bash
export MILENOTE_ALIYUN=1
```

如果 Gradle Wrapper 发行包下载缓慢，也可以修改 `gradle/wrapper/gradle-wrapper.properties` 中的 `distributionUrl`，替换为可用的镜像地址，例如：

```text
https://mirrors.cloud.tencent.com/gradle/gradle-9.6.0-bin.zip
```

使用第三方镜像时，请自行确认文件来源与完整性。

### Release 签名

Release 签名是可选的。没有配置签名密钥时，仍然可以完成构建，但产出的是 `app-release-unsigned.apk`。

如需签名，请自行准备密钥，并在以下路径配置：

```text
keystore/keystore.properties
```

配置内容包括：

```properties
storePassword=...
keyAlias=...
keyPassword=...
```

也可以通过环境变量提供密码：

- `MILENOTE_STORE_PASSWORD`
- `MILENOTE_KEY_PASSWORD`

签名密钥、密码及相关敏感文件不得提交到 Git 仓库。

### 版本与发布

项目在 `main` 分支持续迭代，使用 `vX.Y.Z` 格式的 Git Tag 标记发布版本。

每个发布 Tag 对应 GitHub Release，包含 APK 与 SHA-256 校验文件。


版本说明和安装文件统一维护在 [GitHub Releases](https://github.com/Selwiro/MileNoteAndroid/releases)。

## 反馈与贡献

欢迎通过 GitHub Issues 反馈 Bug、提出建议，或通过 Pull Request 参与开发。

### 提交问题

请在 [Issues](https://github.com/Selwiro/MileNoteAndroid/issues) 中描述问题。Bug 报告建议包含：

- 应用版本号（我的 → 关于）。
- 手机型号及 Android 版本。
- 复现步骤与实际表现。
- 必要的截图或错误信息。

请注意保护隐私，不要上传包含真实个人信息的数据或小票。

### 提交代码

对于较大的功能修改，建议先创建 Issue 讨论实现方案。

提交 Pull Request 前，请至少运行：

```bash
./gradlew :domain:test :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

项目的开发约定详见 [AGENTS.md](AGENTS.md)，其中包含数据格式、权限、测试和发布等规则。

提交信息采用以下格式：

```text
type(范围): 摘要
```

所有演示和测试数据应使用合成数据。请勿提交真实数据、小票、签名密钥、密码或构建产物。

## 致谢

这个应用能跑起来，靠的是很多开源项目、公开数据与参考资料。感谢所有维护者和贡献者。

### 核心运行库

| 项目 | 许可证 | 用途 |
|---|---|---|
| [Kotlin](https://kotlinlang.org/) / [kotlinx.coroutines](https://github.com/Kotlin/kotlinx.coroutines) / [kotlinx.serialization](https://github.com/Kotlin/kotlinx.serialization) | Apache-2.0 | 开发语言、协程与 JSON 序列化 |
| [AndroidX](https://developer.android.com/jetpack/androidx)（Core / Activity / Lifecycle / Navigation / DataStore / SplashScreen） | Apache-2.0 | 应用基础能力、页面导航、设置持久化、启动画面 |
| [Jetpack Compose](https://developer.android.com/jetpack/compose)（UI / Foundation / Material 3） | Apache-2.0 | 声明式界面与 Material 3 Expressive 主题 |
| [Material Icons](https://fonts.google.com/icons) | Apache-2.0 | 界面图标 |
| [Coil 3](https://coil-kt.github.io/coil/) | Apache-2.0 | 车辆图片等图片加载与缓存 |
| [OkHttp](https://square.github.io/okhttp/) / [Okio](https://square.github.io/okio/) | Apache-2.0 | 网络请求（WebDAV、更新检查、油价） |

### OCR 与文字识别

| 项目 | 许可证 | 用途 |
|---|---|---|
| [Tesseract4Android](https://github.com/adaptech-cz/Tesseract4Android) | Apache-2.0 | Android 上的 Tesseract 封装（JNI） |
| [Tesseract OCR](https://github.com/tesseract-ocr/tesseract) | Apache-2.0 | 中英文文字识别引擎 |
| [Leptonica](https://github.com/DanBloomberg/leptonica) | BSD-2-Clause | 图像处理（Tesseract 依赖） |
| libjpeg / libpng | IJG 许可证 / libpng 许可证 | 图片编解码（随 Tesseract4Android 内置） |
| [tessdata_fast](https://github.com/tesseract-ocr/tessdata_fast) | Apache-2.0 | 内置 `chi_sim` / `eng` 语言模型 |

七段数码管（加油机屏幕）的几何解码是自研代码，按公开的 a–g 七段排布实现，没有使用第三方 OCR 模型或代码。

### 开发、构建与测试

| 项目 | 许可证 | 用途 |
|---|---|---|
| [Gradle](https://gradle.org/) / [Android Gradle Plugin](https://developer.android.com/build) | Apache-2.0 | 构建系统 |
| Kotlin Gradle Plugin / Compose Compiler / Serialization Plugin | Apache-2.0 | 编译与代码生成 |
| [OpenJDK](https://openjdk.org/) | GPLv2 + Classpath Exception | 构建与运行 JDK |
| [JUnit 4](https://junit.org/junit4/) | Eclipse Public License 1.0 | 单元测试 |
| [kotlinx-coroutines-test](https://github.com/Kotlin/kotlinx.coroutines) | Apache-2.0 | 协程测试 |
| [Android SDK / Build Tools](https://developer.android.com/studio) | Android SDK 许可（非开源） | Android 平台与构建工具 |

### 数据与信息服务

| 来源 | 许可证/性质 | 用途 |
|---|---|---|
| [wangzhaolong616-byte/oil-price](https://github.com/wangzhaolong616-byte/oil-price) | MIT | 主数据集：省级油价 + 调价方向（公开静态 JSON） |
| [ZhangHowie/oilpulse-cn](https://github.com/ZhangHowie/oilpulse-cn) | MIT | 省级油价快照的备用数据集 |
| 中石化销售公司油价查询平台（`cx.sinopecsales.com`） | 官方公开网页接口（未公开文档） | 按省份返回各价区今日零售价（按城市本地映射价区；只发送省份数字编号） |
| [immoke/china-oil-ics](https://github.com/immoke/china-oil-ics) | 公开日历数据 | 调价窗口日历（按国务院官方调休表推算），只用来显示「下次调价」日期 |
| ~~[fanzbus/oil-price](https://github.com/fanzbus/oil-price)~~ | MIT（已停用） | 原城市级价格与预测方向来源；2026-12-21 实测仓库与账号均 404，已移出默认优先序列 |
| [jsDelivr](https://www.jsdelivr.com/) | CDN 服务 | 分发上述公开静态数据（请求不携带任何参数） |
| vvhan / oioweb / tenapi 公共接口 | 免费公开接口（条款以各站为准） | 油价兜底查询（仅发送省份名） |
| 各数据集的上游公开油价站点（如汽油价格网、东方财富等） | 公开数据 | 数据集的价格来源；应用只读取价格数字与调价方向 |
| [国家发展改革委](https://www.ndrc.gov.cn/) 成品油定价机制与调价公告 | 官方公开信息 | 调价窗口与涨跌规则的参考（最终以官方公告为准） |
| Android 系统 Geocoder | 系统服务 | 把粗略坐标换成省市名（不保存坐标） |

### 参考与规范

- [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0) 官方文本。
- [Developer Certificate of Origin (DCO) 1.1](https://developercertificate.org/)：外部贡献的签署约定。
- [Material Design](https://m3.material.io/) / Material 3 Expressive 设计指南：界面与动效的参考。
- [Android 开发者文档](https://developer.android.com/docs)：Compose、DataStore、网络与平台能力的使用参考。

### 产品与设计参考

以下应用在功能设计与页面布局上提供了参考（仅参考信息架构与交互思路，未使用其代码、图标或素材）：

- [小熊油耗](https://www.xiaoxiongyouhao.com/app_download)：油耗统计与车辆记账的信息架构参考。
- [CarNote](https://github.com/Kaiyuan/CarNote)：车辆记录类应用的结构与记录组织方式参考。
- [iCar · 车辆记录助手](https://apps.apple.com/cn/app/icar-%E8%BD%A6%E8%BE%86%E8%AE%B0%E5%BD%95%E5%8A%A9%E6%89%8B-%E8%AE%B0%E6%B2%B9%E8%80%97-%E8%AE%B0%E4%BF%9D%E5%85%BB-%E8%AE%B0%E6%94%AF%E5%87%BA-%E4%BF%9D%E5%85%BB%E8%AE%A1%E6%97%B6/id6532600650)：iOS 端车辆记录、油耗与保养功能的交互参考。

### 完整依赖清单

App 内「我的 → 关于 → 开源许可」列出随 APK 分发的全部运行期依赖（当前 183 项）及其许可证全文；本页只列直接使用的项目与数据来源。第三方组件清单见 [app/src/main/assets/licenses/third-party-notices.txt](app/src/main/assets/licenses/third-party-notices.txt)。

## 许可与贡献

- **源码许可**：本仓库源代码以 [Apache License 2.0](LICENSE) 授权，版权行见 [NOTICE](NOTICE)。你可以阅读、修改、自行构建并再分发（包括免费再分发），只需保留版权与许可声明，并遵守 Apache-2.0 的条款。
- **外部贡献（DCO）**：欢迎 Pull Request，但提交需带 Developer Certificate of Origin 签署（`git commit -s`，即提交信息末尾带 `Signed-off-by: 你的名字 <你的邮箱>`），表示你有权按 Apache-2.0 提交该贡献；提交前请先开 Issue 讨论，并跑通单测与编译。

## 相关链接

- [官方网站与下载](https://selwiro.github.io/MileNoteAndroid/)
- [English Site](https://selwiro.github.io/MileNoteAndroid/en/)
- [GitHub Releases](https://github.com/Selwiro/MileNoteAndroid/releases)
- [Issues / 问题反馈](https://github.com/Selwiro/MileNoteAndroid/issues)

网站页面与截图资源维护在 `gh-pages` 分支，Android 应用源码主要维护在 `main` 分支。

## 赞助

给作者喂点 token。

<img src="https://raw.githubusercontent.com/Selwiro/MileNoteAndroid/gh-pages/assets/donate/wechat.png" width="200" alt="微信赞赏码">
