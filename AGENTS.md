# AGENTS.md · MileNoteAndroid

本文件给在本仓库工作的 AI 编码工具与贡献者阅读。**本机专有环境说明见未入库的
`AGENTS.local.md`**（若存在，其内容优先于本文件）。仓库外的项目现状、决策记录、更早版本历史
不在本仓库，只有作者本机工作区有。

## 现状

- **1.2.0（versionCode 113，年度回顾 / 市级油价 / 手册入口，2026-12-23 已发布）**；**1.2.1（versionCode 114，含 Play 分发开关）已就绪、未发版**；之后按 semver（`1.2.x` 修 bug、`1.3.0` 加功能）。包名 `com.milenote.android`，
  minSdk 26 / targetSdk 36 / compileSdk 37（Android 17 局域网 WebDAV 授权留到 1.1）。界面中英双语（我的 → 外观 → 语言）。
- Kotlin 2.4.21 + Jetpack Compose（BOM 2026.09.00、material3 1.5.0-beta02）+ Material 3 Expressive；
  AGP 9.5.0 / Gradle 9.6.0。**版本矩阵是实测跑通的，不要随手升级。**
- `domain/` = 纯 Kotlin 领域层（算法、备份、导入、OCR 解析，JVM 单测）；Web 版已停更，domain 以本仓库实现为准，不再对照 Web。
  `app/` = Compose 界面、数据层（单文件 JSON 账本快照）、平台能力（OCR/SAF/WebDAV）。
- **i18n**：用户可见文案用 `tr("中文", "English")`（带占位符用 `tr(zh, en, args)`）；domain 用
  `com.milenote.android.domain.i18n.tr`。分类名/项目名/皮肤 id/presetKey 等**数据值不翻译**，
  显示走 `i18n/DataLabels`。新增用户可见文案必须同时给中文与英文两版。

## 硬规则

- 账本保持 **`version:2` 单文件 JSON**（图片 base64 dataURL 内嵌；历史 Web 备份仍可导入）。
  改结构先谈兼容；破坏性结构升级归 2.0.0。
- **不新增权限**（现有：网络、粗略定位，共 2 项；拍照已移除，OCR 只从系统照片选择器选图）；不加回系统通知、应用锁、WorkManager
  后台任务、动态取色。
- WebDAV **只在前台同步**（打开时一次 + 本地修改后防抖），退出应用即结束；不要引入后台周期同步。
- 非代码产物（APK、截图、构建日志）**不进仓库**；构建日志写 `/tmp/*.log` 再 grep 关键行。
- **官网只放在 `gh-pages` 分支**（GitHub Pages Source = gh-pages /(root)），`main` 保持纯代码，
  不要在 main 放官网页面资源。**例外：`docs/manual/` 是用户手册的源文件**（Markdown、主题、构建配置和品牌小图），
  可以提交；构建后的站点只写进 `gh-pages/manual/`，`docs/manual/site/` 不入库。手册优先用文字说明，
  图能不用就不用；确实需要时只用合成演示数据。站点是**滚动式单页**（首屏 / 功能 / 界面预览 / 隐私与数据 /
  下载 + 页脚；2026-11-17 起不再 `100dvh` 整屏翻页，正常滚动 + `data-reveal` 入场动效）。
  **页面里不写版本号**：下载按钮（顶栏 + 首屏 + 下载区）静态指向 `.../releases` 页面，
  JS 取到最新 Release 时才升级成 APK 直链、并填 `data-release-version` 版本行（API 失败就保持 Releases 页），
  所以发版后无需改站点；站点维护步骤属维护者本机文档（`docs/website.md`，不入库）。
- 样例数据一律合成：车牌、加油站、订单号、行程等，**不得**使用真实小票/真实账本内容。

## 构建与测试

仓库自带 Gradle wrapper（9.6.0），**无需全局 Gradle**；需要 JDK 17+ 与 Android SDK Platform 37
（`ANDROID_HOME` 或 `local.properties`）。任何人 clone 后 `./gradlew assembleDebug` 即可出 APK。

```bash
./gradlew :domain:test :app:testDebugUnitTest  # 领域 + app 单测（557 + 461），必须全绿
./gradlew :app:assembleDebug                   # 编译检查，产物在 app/build/outputs/apk/debug/
./build.sh debug                               # 编译 + 归档到 dist/
./build.sh release                             # R8 +（有密钥时）签名，归档到 dist/ 并生成 .sha256
./build.sh bundle                              # Play 版 AAB：upload key 签名 + 去 GitHub 自更新，归档 + .sha256
./dev-gradle.sh :app:assembleDebug -PmilenoteDist=play  # 本地看 Play 版界面（隐藏「检查更新」）
```

首次构建会下载 Gradle 9.6.0 与依赖；中国大陆网络可 `export MILENOTE_ALIYUN=1` 走阿里云镜像，
wrapper 发行包下载慢时改 `gradle/wrapper/gradle-wrapper.properties` 的 `distributionUrl`。

`dev-gradle.sh` 只是 `gradlew` 的薄封装：本机走系统标准安装（JDK 17 + `ANDROID_HOME`，见 `AGENTS.local.md`）；
设 `TOOLCHAIN=<目录>` 时仍可从 `<目录>/{jdk-*,sdk,gradle-home}` 取环境（离线/容器用）；仓库根的不入库
`local.env` 会被自动 source 用来固化本机路径。归档目录默认仓库内 `dist/`，`MILENOTE_OUT_DIR` 可覆盖。

**签名（可选）**：`keystore/milenote-release.jks` 与口令**都不入库**。口令放 `keystore/keystore.properties`
（该目录已被 `.gitignore` 排除）或环境变量 `MILENOTE_STORE_PASSWORD` / `MILENOTE_KEY_PASSWORD`，
密钥路径可用 `storeFile` 覆盖。未提供时 release 构建产出 `app-release-unsigned.apk`，不影响任何人 clone 后构建。
**绝不**把口令写进代码、文档或提交信息。换签名会导致老用户无法覆盖安装，密钥需单独备份。

**Google Play 上传包**另用一把 upload key：`keystore/milenote-upload.jks` + `keystore/upload.properties`（同样不入库，
口令可用 `MILENOTE_UPLOAD_STORE_PASSWORD` / `MILENOTE_UPLOAD_KEY_PASSWORD`）。`./build.sh bundle` 会传
`-PmilenoteSigning=upload -PmilenoteDist=play`，用 upload key 签 AAB、用 keytool 验签后归档 `milenote-<版本>-android.aab`；
`-PmilenoteDist=play` 生成 Play 版（`BuildConfig.IS_PLAY_BUILD=true`：隐藏「检查更新」、不请求 `api.github.com`），
默认 `github` 版保留 GitHub 更新检查；

**Play 签名分工已定并已验证（2026-12-31）**：Play App Signing 的**应用签名密钥就是正式应用签名密钥**
（`milenote-release.jks`，不是 upload key）；Play 收到 upload key 签名的 AAB 后，用应用签名密钥重新签名再分发。因此：

- GitHub Release APK 只用 `./build.sh release`（`milenote-release.jks`）签；这同时也是 Play 分发 APK 的签名证书。
- Play AAB 只用 `./build.sh bundle`（`milenote-upload.jks`）签，只上传 AAB；AAB 的上传密钥证书与最终 APK 的
  应用签名证书**本来就不同**，不要为了让两者相同而换密钥。
- 两把密钥不得混用，不得重置/轮换应用签名密钥；upload key 丢失才向 Google 申请重置，并同步更新本机证书指纹配置。
- 发布前复核：APK 用 `apksigner verify --print-certs`，AAB 用 `keytool -printcert -jarfile`；本机 `local.env` 设置
  `MILENOTE_EXPECT_CERT_SHA256`（GitHub APK）与 `MILENOTE_EXPECT_UPLOAD_CERT_SHA256`（Play AAB），`./build.sh` 归档前会强制比对，
  不一致直接失败。正式密钥必须离线多份加密备份。

## 验收（每次 UI 改动）

1. `./dev-gradle.sh :domain:test :app:testDebugUnitTest` 全绿（2026-12-23 基线 domain 572 + app 487）；
2. `./dev-gradle.sh :app:assembleDebug` 通过；
3. **只要动了界面，就按「1.0× / 1.3× / 2.0× 字号 × 中 / 英」至少各看一眼**（模拟器
   `adb shell settings put system font_scale 1.0|1.3|2.0` + 我的 → 外观 → 语言），
   重点看：文字有没有被裁、按钮是否仍可点（≥48dp）、单位/金额是否串行；
4. 涉及触控/无障碍的改动，用 `uiautomator dump` 核对点击区（≥48dp）或逐点语义节点；
5. 涉及数据的改动，走一遍「改完重启仍在」；涉及同步/备份的，至少覆盖一次失败态。

> 这条清单是 UX9 的落点：以前只有报告页验 1.3×，其他页面靠自觉；现在所有 UI 改动都要过字号/中英两关。

## 版本管理

- 分支 `main`；**仓库历史自 0.27.0 起**（更早的 0.26.x / 1.26.x 不在本仓库）。
- **提交时机**：一小步改完、测试通过就提交，不要攒。
- **提交信息**：`type(范围): 中文摘要`，type 用 `feat` / `fix` / `ui` / `docs` / `chore` / `release`；
  正文 1–3 行写「为什么」。例：`ui(保养): 计划页改为平铺表格`。
- **发版**：`versionCode +1`、`versionName` 更新后单独提交 `release: x.y.z (vc n)`，并打 annotated tag
  `git tag -a vX.Y.Z -m "..."`。beta 期版本号用 `0.x`；第一个正式版 `1.0.0`，之后 semver
  （`1.0.x` 修 bug / `1.1.0` 加功能 / `2.0.0` 破坏性变更）。
- **发布 Release**：`gh release create vX.Y.Z --title "..." --notes-file notes.md --prerelease --verify-tag`
  建页面，再 `gh release upload vX.Y.Z <apk> <apk>.sha256 --clobber` 传资产（2026-12-23 实测同代理 20 MB <20 秒；
  **不要用 curl `--data-binary` 直传 assets API，曾建出资产后挂 11+ 分钟停在 starter**）；正文首行必须写
  `versionCode: <n>`（官网 `assets/app.js` 从正文里读它）。`gh auth login` 一次，token 由 gh 自己保管，
  **绝不**写进代码、文档或提交信息。维护者本机另有一键脚本 `scripts/publish-release.sh`（不入库，见 `AGENTS.local.md`）。
- **回滚**：优先 `git revert <hash>`（保留历史）；只撤未提交改动用 `git restore <file>`。
  **不要**用 `git reset --hard` 抹掉已提交的历史。
- **APK 命名**：release 为 `milenote-<versionName>-android.apk`（同名 `.sha256` 一起产出，可直接做
  GitHub Release 资产）；debug 为 `milenote-<versionName>-android-debug-<时间戳>.apk`，只留本机。
  全小写 ASCII、连字符分隔、不带空格/中文/括号/时间戳（debug 除外）。

## 隐私自查（推送前）

```bash
git grep -n -i -E "storePassword|keyPassword|口令|token|secret"
git log -p | grep -n -i -E "storePassword|keyPassword|milenote"   # 确认历史里没有明文
```

`.gitignore` 覆盖 `.gradle/`、`build/`、`.kotlin/`、`local.properties`、`keystore/`、`*.log`、`*.apk`、
IDE 文件。`git clean -xdf` 会连 `keystore/` 一起删，跑之前先确认。
