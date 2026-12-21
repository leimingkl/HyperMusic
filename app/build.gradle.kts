plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.hyper.player"

    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.hyper.player"
        minSdk = 30
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    // Miuix（Compose Multiplatform 版 Android 构件）
    implementation("top.yukonga.miuix.kmp:miuix-ui-android:0.9.5-rc06")
    // 设置行 / 下拉菜单等 preference 组件（设置页迁移用）
    implementation("top.yukonga.miuix.kmp:miuix-preference-android:0.9.5-rc06")
    // 可变字重符号图标；直接调用 MiuixIcons.Symbol.* 时必须显式声明（miuix-ui 只是内部 implementation）
    implementation("top.yukonga.miuix.kmp:miuix-icons-symbol-android:0.9.5-rc06")

    implementation("androidx.core:core-ktx:1.20.0")
    implementation("androidx.activity:activity-compose:1.13.1")

    // 基础播放能力
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-common:1.5.1")

    // 媒体通知：MediaSessionCompat + MediaStyle 通知栏播控
    implementation("androidx.media:media:1.7.0")
}
