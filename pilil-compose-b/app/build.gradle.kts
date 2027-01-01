plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.pilil.app"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        // 独立 applicationId，便于与 A 路线包同机共存对比；namespace 仍为 com.pilil.app 以复用 Java 层
        applicationId = "com.pilil.app.compose"
        minSdk = 24
        targetSdk = 34
        versionCode = 202
        versionName = "2.0.0-compose"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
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
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.core:core-ktx:1.20.0")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // Haze 2.3.0：路线 B 由 LazyColumn 自身作为 hazeSource 提供折射采样源
    implementation("dev.chrisbanes.haze:haze:2.3.0")
    implementation("dev.chrisbanes.haze:haze-blur:2.3.0")
    implementation("dev.chrisbanes.haze:haze-glass:2.3.0")

    // 扫码登录二维码渲染（纯 Compose，不依赖 WebView canvas）
    implementation("com.google.zxing:core:3.5.3")

    // 播放页：Media3 ExoPlayer（无 WebView、无 media3-ui，SurfaceView 直挂）
    implementation("androidx.media3:media3-exoplayer:1.5.1")
}
