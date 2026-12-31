import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.milenote.android"
    compileSdk = 37

    // 分发开关：./build.sh bundle 会传 -PmilenoteDist=play，生成 Google Play 版
    // （隐藏「检查更新」、不请求 api.github.com）；默认 github 版保留 GitHub 自更新。
    // 与签名（milenoteSigning）相互独立。
    val distribution = (findProperty("milenoteDist") as String?)?.trim()?.lowercase() ?: "github"
    require(distribution == "github" || distribution == "play") {
        "milenoteDist 只支持 github（默认，GitHub 版）或 play（Google Play 版）"
    }

    defaultConfig {
        applicationId = "com.milenote.android"
        minSdk = 26
        targetSdk = 36
        versionCode = 114
        versionName = "1.2.1"
        vectorDrawables.useSupportLibrary = true

        // Play 版由 Google Play 管理更新，应用内不做 GitHub 更新检查（Play 政策要求）。
        buildConfigField("boolean", "IS_PLAY_BUILD", (distribution == "play").toString())

        // 只带 ARM 的 native 库：Tesseract4Android 同样按 ABI 分发 .so，x86 只用于模拟器调试，
        // 不进正式包；本机模拟器是 arm64 镜像，无需 x86 也能跑。
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    // 签名可选：口令与密钥都不入库。提供 keystore/keystore.properties 或
    // MILENOTE_STORE_PASSWORD / MILENOTE_KEY_PASSWORD 时才启用签名，否则 assembleRelease 产出未签名 APK。
    // release（正式应用签名密钥）签 GitHub Release APK；upload（独立的 upload key）只签上传 Google Play 的 AAB。
    // 两把密钥都只放在已被 .gitignore 排除的 keystore/ 目录，绝不入库。
    signingConfigs {
        create("release") {
            val keystoreProps = Properties()
            val propsFile = rootProject.file("keystore/keystore.properties")
            if (propsFile.exists()) propsFile.inputStream().use { stream -> keystoreProps.load(stream) }
            storeFile = rootProject.file(
                keystoreProps.getProperty("storeFile") ?: "keystore/milenote-release.jks"
            )
            storePassword = keystoreProps.getProperty("storePassword")
                ?: System.getenv("MILENOTE_STORE_PASSWORD")
            keyAlias = keystoreProps.getProperty("keyAlias") ?: "milenote"
            keyPassword = keystoreProps.getProperty("keyPassword")
                ?: System.getenv("MILENOTE_KEY_PASSWORD")
        }
        create("upload") {
            val uploadProps = Properties()
            val propsFile = rootProject.file("keystore/upload.properties")
            if (propsFile.exists()) propsFile.inputStream().use { stream -> uploadProps.load(stream) }
            storeFile = rootProject.file(
                uploadProps.getProperty("storeFile") ?: "keystore/milenote-upload.jks"
            )
            storePassword = uploadProps.getProperty("storePassword")
                ?: System.getenv("MILENOTE_UPLOAD_STORE_PASSWORD")
            keyAlias = uploadProps.getProperty("keyAlias") ?: "milenote-upload"
            keyPassword = uploadProps.getProperty("keyPassword")
                ?: System.getenv("MILENOTE_UPLOAD_KEY_PASSWORD")
        }
    }

    // 只有密钥文件存在且口令齐全才给该用途挂签名；否则 APK 产出 unsigned，保证任何人 clone 后能构建。
    val releaseSigningConfig = signingConfigs.getByName("release")
    val hasReleaseSigning = releaseSigningConfig.storeFile?.exists() == true &&
        !releaseSigningConfig.storePassword.isNullOrBlank() &&
        !releaseSigningConfig.keyPassword.isNullOrBlank()
    val uploadSigningConfig = signingConfigs.getByName("upload")
    val hasUploadSigning = uploadSigningConfig.storeFile?.exists() == true &&
        !uploadSigningConfig.storePassword.isNullOrBlank() &&
        !uploadSigningConfig.keyPassword.isNullOrBlank()

    // ./build.sh bundle 会传 -PmilenoteSigning=upload，让 AAB 用 upload key 签名。
    // 显式指定 upload 但缺密钥时直接失败，绝不悄悄退回正式应用签名密钥或未签名包。
    val signingMode = (findProperty("milenoteSigning") as String?)?.trim()?.lowercase() ?: "release"
    require(signingMode == "release" || signingMode == "upload") {
        "milenoteSigning 只支持 release（默认，GitHub APK）或 upload（Google Play AAB）"
    }
    if (signingMode == "upload" && !hasUploadSigning) {
        throw GradleException(
            "milenoteSigning=upload 需要 keystore/upload.properties（storePassword / keyPassword）" +
                "或 MILENOTE_UPLOAD_STORE_PASSWORD / MILENOTE_UPLOAD_KEY_PASSWORD"
        )
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = when {
                signingMode == "upload" -> uploadSigningConfig
                hasReleaseSigning -> releaseSigningConfig
                else -> null
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources.excludes += setOf(
            "/META-INF/{AL2.0,LGPL2.1}",
            "META-INF/DEPENDENCIES",
            "META-INF/LICENSE*",
            "META-INF/NOTICE*",
        )
    }
}

dependencies {
    implementation(project(":domain"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.datastore.preferences)

    implementation(libs.cz.adaptech.tesseract4android)

    implementation(libs.io.coil.coil.compose)
    implementation(libs.io.coil.coil.network.okhttp)
    implementation(libs.com.squareup.okhttp)
    implementation(libs.org.jetbrains.kotlinx.serialization.json)
    implementation(libs.org.jetbrains.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.org.jetbrains.kotlinx.coroutines.test)
}
