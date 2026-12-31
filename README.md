# 里程志 MileNote

![Release](https://img.shields.io/github/v/release/Selwiro/MileNoteAndroid?include_prereleases&label=release&color=55758b)
![Downloads](https://img.shields.io/github/downloads/Selwiro/MileNoteAndroid/total?label=downloads&color=55758b)
![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?logo=kotlin&logoColor=white)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203%20Expressive-4285F4?logo=jetpackcompose&logoColor=white)

**简体中文** · [English](README.en.md)

![里程志 MileNote：Android 用车小助手界面预览](https://raw.githubusercontent.com/Selwiro/MileNoteAndroid/gh-pages/assets/img/readme-cover-zh.webp)

<p align="center">
  <a href="https://selwiro.github.io/MileNoteAndroid/">官方网站</a> ·
  <a href="https://selwiro.github.io/MileNoteAndroid/manual/">用户手册</a> ·
  <a href="https://github.com/Selwiro/MileNoteAndroid/issues">问题反馈</a> ·
  <a href="#反馈与贡献">QQ 交流群</a>
</p>

里程志（MileNote）是一款**开源、原生、本地优先的 Android 用车小助手**，支持多车管理、日常费用记录、油耗与电耗分析、保养计划和用车成本统计。

应用无需注册账号，数据默认保存在手机本地，不依赖开发者服务器。需要在不同设备之间同步时，也可以连接自己的 WebDAV 存储服务，并可选开启加密上传。

## 主要功能

- **费用管理**：记录加油、充电、停车、保险、维修、保养等支出，统计费用构成、支出趋势与用车成本。
- **能耗分析**：根据加油、充电记录统计平均油耗、电耗与油费、电费，并按时间查看历史变化。
- **保养管理**：设置保养计划，按日期或里程跟踪到期项目，完成保养后自动安排下一次，并记录维修保养历史。
- **用车报告**：查看月报、年报与累计报告，包含费用、里程和能耗，可保存或分享图片；年报可查看年度回顾。
- **小票识别**：在本机识别加油小票和加油机屏幕，辅助填写实付金额、加油量、油价和日期，识别后可核对修改。
- **多车管理**：支持燃油、插电混动和纯电多车，每辆车独立记账，费用、能耗与保养分别统计。
- **数据管理**：导入小熊油耗、钱迹和 CSV，导出 CSV / Excel；完整备份与还原，WebDAV 同步。

## 安装与更新

[<img src="https://selwiro.github.io/MileNoteAndroid/assets/img/get-it-on-github.png?v=20261225" alt="Get it on GitHub" height="56">](https://github.com/Selwiro/MileNoteAndroid/releases/latest) [<img src="https://selwiro.github.io/MileNoteAndroid/assets/img/obtainium-badge.png" alt="Get it on Obtainium" height="56">](https://selwiro.github.io/MileNoteAndroid/obtainium/)

## 开发

需要 JDK 17+ 与 Android SDK 37。克隆后可直接用 Android Studio 打开仓库根目录，或在命令行运行：

```bash
git clone https://github.com/Selwiro/MileNoteAndroid.git
cd MileNoteAndroid
./gradlew :domain:test :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

构建环境、镜像、Release 签名与发布流程等完整说明见 [docs/development.md](docs/development.md)；开发约定见 [AGENTS.md](AGENTS.md)。

## 反馈与贡献

使用交流、功能讨论，欢迎加入 QQ 交流群：**1139816682**（[点击加群](https://qun.qq.com/universal-share/share?ac=1&authKey=42sZeX0IJIr0xkKnqyZLFndo7iW3rxbZmTtPctzCZZy13EwaCRmbKXn7xUA0Eswg&busi_data=eyJncm91cENvZGUiOiIxMTM5ODE2NjgyIiwidG9rZW4iOiJTQmFQQW5PUDg1TkxOays3OS9SQXJNRjcyNjlTMG5pbjZqVnBYTTNYdThtRzFVeis3d0g2bHBNWEphK0g3enZ5IiwidWluIjoiMTk5MzE1Njk0MiJ9&data=lPVtn2TKYKn_A-zvBf1wNjlTJOua30AnhUj93T_LPHm1y98mPSmx1dnV9sl_2kNprtHmdSiB6HxOluvbPXFeWQ&svctype=4&tempid=h5_group_info)）。

Bug 与正式功能建议请优先到 [Issues](https://github.com/Selwiro/MileNoteAndroid/issues) 反馈，方便长期追踪；Bug 请附应用版本（我的 → 关于）、手机型号与 Android 版本、复现步骤与实际表现，必要时附截图。请勿上传真实数据、小票或含个人信息的截图，演示与测试请使用合成数据。

较大的功能修改请先开 Issue 讨论实现方案。提交的 PR 需带 [Developer Certificate of Origin](https://developercertificate.org/) 签署（`git commit -s`，即提交信息末尾带 `Signed-off-by: 你的名字 <你的邮箱>`，表示你有权按 Apache-2.0 提交该贡献），并跑通上方的单测和编译。提交信息格式为 `type(范围): 摘要`；请勿提交真实数据、小票、签名密钥、密码或构建产物。

## 许可

本仓库源代码以 [Apache License 2.0](LICENSE) 授权，版权行见 [NOTICE](NOTICE)。你可以阅读、修改、自行构建并再分发（包括免费再分发），只需保留版权与许可声明，并遵守 Apache-2.0 的条款。

## 致谢

完整名单与许可说明见 [docs/credits.md](docs/credits.md)；随 APK 分发的运行期依赖及许可证全文见应用内「我的 → 关于 → 开源许可」，组件清单见 [third-party-notices.txt](app/src/main/assets/licenses/third-party-notices.txt)。

## 赞助

给作者喂点 token。

<img src="https://raw.githubusercontent.com/Selwiro/MileNoteAndroid/gh-pages/assets/donate/wechat.png" width="200" alt="微信赞赏码">
