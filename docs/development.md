# 开发文档

面向希望自行构建、研究代码或参与开发的人。首次上手见 [README](../README.md)，开发约定见 [AGENTS.md](../AGENTS.md)。

## 技术栈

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

## 项目结构

```text
MileNoteAndroid/
├── app/                  # Android 应用模块
│   └── src/test/         # App 单元测试
├── domain/               # 纯 Kotlin 领域模块
│   └── src/test/         # 领域单元测试
├── gradle/               # Gradle Wrapper 配置
├── docs/
│   ├── development.md    # 本开发文档
│   ├── credits.md        # 致谢与许可说明
│   └── manual/           # 用户手册源文件（MkDocs）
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

## 构建环境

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

## 获取源码

```bash
git clone https://github.com/Selwiro/MileNoteAndroid.git
cd MileNoteAndroid
```

可以直接使用 Android Studio 打开仓库根目录。

命令行构建时，通过 `ANDROID_HOME` 指定 Android SDK 路径，或使用 Android Studio 自动生成 `local.properties`。

## 构建 Debug APK

```bash
./gradlew :app:assembleDebug
```

构建结果位于：

```text
app/build/outputs/apk/debug/app-debug.apk
```

## 运行测试

```bash
./gradlew :domain:test :app:testDebugUnitTest
```

## 构建 Release APK

```bash
./build.sh release
```

脚本会执行包含 R8 的 Release 构建，并将产物归档到仓库的 `dist/` 目录，同时生成 `.sha256` 校验文件。

可以通过环境变量修改归档位置：

```bash
MILENOTE_OUT_DIR=/path/to/output ./build.sh release
```

## 配置构建镜像

中国大陆网络环境下，可以使用仓库提供的阿里云镜像配置：

```bash
export MILENOTE_ALIYUN=1
```

如果 Gradle Wrapper 发行包下载缓慢，也可以修改 `gradle/wrapper/gradle-wrapper.properties` 中的 `distributionUrl`，替换为可用的镜像地址，例如：

```text
https://mirrors.cloud.tencent.com/gradle/gradle-9.6.0-bin.zip
```

使用第三方镜像时，请自行确认文件来源与完整性。

## Release 签名

Release 签名是可选的。没有配置签名密钥时，仍然可以完成构建，但产出的是 `app-release-unsigned.apk`。

GitHub Release APK 使用正式应用签名密钥；Google Play 上传的 AAB 使用另一把独立的 upload key：

| 用途 | 签名密钥 | 配置 |
|---|---|---|
| GitHub Release APK | 正式应用签名密钥 | `keystore/keystore.properties` |
| Play 上传 AAB | 独立 upload key | `keystore/upload.properties`，构建参数 `-PmilenoteSigning=upload` |

两个 properties 文件格式相同：

```properties
storeFile=keystore/xxx.jks
storePassword=...
keyAlias=...
keyPassword=...
```

也可以通过环境变量提供密码：

- 应用签名密钥：`MILENOTE_STORE_PASSWORD` / `MILENOTE_KEY_PASSWORD`
- upload key：`MILENOTE_UPLOAD_STORE_PASSWORD` / `MILENOTE_UPLOAD_KEY_PASSWORD`

签名密钥、密码及相关敏感文件不得提交到 Git 仓库。

### 上传 Google Play 的 AAB

```bash
./build.sh bundle
```

脚本调用 `:app:bundleRelease -PmilenoteSigning=upload -PmilenoteDist=play`，用 upload key 签名 AAB，校验 AAB 签名后归档到
`${MILENOTE_PLAY_OUT_DIR:-<APK 输出目录的同级 play/>}/milenote-<versionName>-android.aab` 并生成 `.sha256`。
可以用 `MILENOTE_PLAY_OUT_DIR` 指定归档目录；设置 `MILENOTE_EXPECT_UPLOAD_CERT_SHA256` 时会比对上传证书指纹，
不一致直接失败。

### 分发开关（GitHub / Google Play）

`-PmilenoteDist` 控制分发渠道，默认 `github`，可取值 `github` / `play`（其他值构建直接失败）：

- `github`（默认，`./build.sh release` / `debug`）：保留「检查更新」，会请求 GitHub Releases API。
- `play`：`BuildConfig.IS_PLAY_BUILD = true`，关于页隐藏「检查更新」入口、代码不发 `api.github.com` 请求，
  隐私说明改述为「应用更新由 Google Play 管理」；更新只能经 Google Play。

`./build.sh bundle` 固定使用 `play`。本地看 Play 版界面：

```bash
./dev-gradle.sh :app:assembleDebug -PmilenoteDist=play
```

**Play 签名已完成配置（2026-12-31）**：在 Play Console 的「Play 应用签名 → 更改密钥」中，用官方 `pepk.jar`
把**正式应用签名密钥**（不是 upload key）加密上传为 App Signing Key，并登记 upload key 证书。Play 会用同一把
正式应用签名密钥给商店分发的包重新签名，因此商店版与 GitHub 版同包名、同签名，可以互相覆盖更新。

之后发版固定分工：GitHub Release APK 用 `./build.sh release`（`milenote-release.jks`），Play 上传 AAB 用
`./build.sh bundle`（`milenote-upload.jks`）。两把密钥不要混用；不要重置或轮换应用签名密钥。
`MILENOTE_EXPECT_CERT_SHA256` / `MILENOTE_EXPECT_UPLOAD_CERT_SHA256` 可让 `./build.sh` 在归档前强制校验证书指纹
（维护者本机 `local.env` 已配置）；upload key 丢失可以向 Google 申请重置，不影响正式签名。

## 版本与发布

项目在 `main` 分支持续迭代，使用 `vX.Y.Z` 格式的 Git Tag 标记发布版本。

每个发布 Tag 对应 GitHub Release，包含 APK 与 SHA-256 校验文件。

版本说明和安装文件统一维护在 [GitHub Releases](https://github.com/Selwiro/MileNoteAndroid/releases)。

## 官网与静态资源

官网、截图与静态资源维护在 `gh-pages` 分支，Android 应用源码与用户手册源文件维护在 `main` 分支。
