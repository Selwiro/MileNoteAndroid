# 致谢

这个应用能跑起来，靠的是很多开源项目、公开数据与参考资料。感谢所有维护者和贡献者。

随 APK 分发的运行期依赖与许可证全文见应用内「我的 → 关于 → 开源许可」；第三方组件清单见 [third-party-notices.txt](../app/src/main/assets/licenses/third-party-notices.txt)。

## 核心运行库

| 项目 | 许可证 | 用途 |
|---|---|---|
| [Kotlin](https://kotlinlang.org/) / [kotlinx.coroutines](https://github.com/Kotlin/kotlinx.coroutines) / [kotlinx.serialization](https://github.com/Kotlin/kotlinx.serialization) | Apache-2.0 | 开发语言、协程与 JSON 序列化 |
| [AndroidX](https://developer.android.com/jetpack/androidx)（Core / Activity / Lifecycle / Navigation / DataStore / SplashScreen） | Apache-2.0 | 应用基础能力、页面导航、设置持久化、启动画面 |
| [Jetpack Compose](https://developer.android.com/jetpack/compose)（UI / Foundation / Material 3） | Apache-2.0 | 声明式界面与 Material 3 Expressive 主题 |
| [Material Icons](https://fonts.google.com/icons) | Apache-2.0 | 界面图标 |
| [Coil 3](https://coil-kt.github.io/coil/) | Apache-2.0 | 车辆图片等图片加载与缓存 |
| [OkHttp](https://square.github.io/okhttp/) / [Okio](https://square.github.io/okio/) | Apache-2.0 | 网络请求（WebDAV、更新检查、油价） |

## OCR 与文字识别

| 项目 | 许可证 | 用途 |
|---|---|---|
| [Tesseract4Android](https://github.com/adaptech-cz/Tesseract4Android) | Apache-2.0 | Android 上的 Tesseract 封装（JNI） |
| [Tesseract OCR](https://github.com/tesseract-ocr/tesseract) | Apache-2.0 | 中英文文字识别引擎 |
| [Leptonica](https://github.com/DanBloomberg/leptonica) | BSD-2-Clause | 图像处理（Tesseract 依赖） |
| libjpeg / libpng | IJG 许可证 / libpng 许可证 | 图片编解码（随 Tesseract4Android 内置） |
| [tessdata_fast](https://github.com/tesseract-ocr/tessdata_fast) | Apache-2.0 | 内置 `chi_sim` / `eng` 语言模型 |

七段数码管（加油机屏幕）的几何解码是自研代码，按公开的 a–g 七段排布实现，没有使用第三方 OCR 模型或代码。

## 开发、构建与测试

| 项目 | 许可证 | 用途 |
|---|---|---|
| [Gradle](https://gradle.org/) / [Android Gradle Plugin](https://developer.android.com/build) | Apache-2.0 | 构建系统 |
| Kotlin Gradle Plugin / Compose Compiler / Serialization Plugin | Apache-2.0 | 编译与代码生成 |
| [OpenJDK](https://openjdk.org/) | GPLv2 + Classpath Exception | 构建与运行 JDK |
| [JUnit 4](https://junit.org/junit4/) | Eclipse Public License 1.0 | 单元测试 |
| [kotlinx-coroutines-test](https://github.com/Kotlin/kotlinx.coroutines) | Apache-2.0 | 协程测试 |
| [Android SDK / Build Tools](https://developer.android.com/studio) | Android SDK 许可（非开源） | Android 平台与构建工具 |

## 数据与信息服务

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

## 参考与规范

- [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0) 官方文本。
- [Developer Certificate of Origin (DCO) 1.1](https://developercertificate.org/)：外部贡献的签署约定。
- [Material Design](https://m3.material.io/) / Material 3 Expressive 设计指南：界面与动效的参考。
- [Android 开发者文档](https://developer.android.com/docs)：Compose、DataStore、网络与平台能力的使用参考。

## 产品与设计参考

以下应用在功能设计与页面布局上提供了参考（仅参考信息架构与交互思路，未使用其代码、图标或素材）：

- [小熊油耗](https://www.xiaoxiongyouhao.com/app_download)：油耗统计与车辆记账的信息架构参考。
- [CarNote](https://github.com/Kaiyuan/CarNote)：车辆记录类应用的结构与记录组织方式参考。
- [iCar · 车辆记录助手](https://apps.apple.com/cn/app/icar-%E8%BD%A6%E8%BE%86%E8%AE%B0%E5%BD%95%E5%8A%A9%E6%89%8B-%E8%AE%B0%E6%B2%B9%E8%80%97-%E8%AE%B0%E4%BF%9D%E5%85%BB-%E8%AE%B0%E6%94%AF%E5%87%BA-%E4%BF%9D%E5%85%BB%E8%AE%A1%E6%97%B6/id6532600650)：iOS 端车辆记录、油耗与保养功能的交互参考。

## 完整依赖清单

App 内「我的 → 关于 → 开源许可」列出随 APK 分发的全部运行期依赖（当前 183 项）及其许可证全文；本页只列直接使用的项目与数据来源。第三方组件清单见 [app/src/main/assets/licenses/third-party-notices.txt](../app/src/main/assets/licenses/third-party-notices.txt)。

## README 徽章

- [Kunzisoft/Github-badge](https://github.com/Kunzisoft/Github-badge)：「Get it on GitHub」徽章，原徽章作者 @flocke，CC-BY-SA 3.0。
- [Obtainium](https://github.com/ImranR98/Obtainium)：Obtainium 官方徽章（自托管）。
