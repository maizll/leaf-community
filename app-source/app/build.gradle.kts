import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val mcmSiteUrl: String = (findProperty("mcmSiteUrl") as String?)?.takeIf { it.isNotBlank() }
    ?: "https://www.maizll.com"
val mcmStoreFile: String? = (findProperty("mcmStoreFile") as String?)?.takeIf { it.isNotBlank() }
    ?: System.getenv("MCM_KS_FILE")

android {
    namespace = "com.maizll.leafcommunity"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.maizll.leafcommunity"
        minSdk = 24
        targetSdk = 34
        versionCode = 331
        versionName = "5.0.205-native"
        vectorDrawables { useSupportLibrary = true }
        buildConfigField(
            "String",
            "DEFAULT_SITE_URL",
            "\"${mcmSiteUrl.trim().replace("\\", "\\\\").replace("\"", "\\\"")}\"",
        )
    }

    signingConfigs {
        create("maizll") {
            /*
             * 买家自有签名：在 ~/.gradle/gradle.properties 或命令行 -P 指定
             *   mcmStoreFile=/path/to/your.jks   mcmStorePassword=***
             *   mcmKeyAlias=your-alias           mcmKeyPassword=***
             * 也可用环境变量 MCM_KS_FILE / MCM_KS_PASS。
             * 未配置时回退到项目内的 keystore/maizll.jks（原作者发行包用，买家请勿直接使用）。
             */
            storeFile = mcmStoreFile?.let { rootProject.file(it) } ?: rootProject.file("keystore/maizll.jks")
            storePassword = (findProperty("mcmStorePassword") as String?)?.takeIf { it.isNotBlank() }
                ?: (findProperty("mcmKsStorePassword") as String?)?.takeIf { it.isNotBlank() }
                ?: System.getenv("MCM_KS_PASS") ?: ""
            keyAlias = (findProperty("mcmKeyAlias") as String?)?.takeIf { it.isNotBlank() } ?: "maizll"
            keyPassword = (findProperty("mcmKeyPassword") as String?)?.takeIf { it.isNotBlank() }
                ?: (findProperty("mcmKsKeyPassword") as String?)?.takeIf { it.isNotBlank() }
                ?: System.getenv("MCM_KS_PASS") ?: ""
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("maizll")
        }
        release {
            signingConfig = signingConfigs.getByName("maizll")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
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

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                // Roborazzi + Robolectric 原生图形渲染（JVM 端静态截图）
                it.systemProperty("robolectric.graphicsMode", "NATIVE")
                // 直接调用 captureRoboImage(filePath) 时需要显式开启录制
                it.systemProperty("roborazzi.test.record", "true")
                // 截图输出目录：绝对路径，避免仓库树相对路径指向不存在的目录
                it.systemProperty("mcm.shot.dir", "/root/app/design-mockups/emu-shots")
                it.maxHeapSize = "3g"
            }
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.06.01"))

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.1")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")

    // 视频播放：AndroidX Media3 ExoPlayer（Google 开源播放器内核）
    implementation("androidx.media3:media3-exoplayer:1.9.2")
    implementation("androidx.media3:media3-ui:1.9.2")

    // 图片加载：Coil 2.x（内部用 OkHttp，不引入额外网络栈）
    implementation("io.coil-kt:coil-compose:2.7.0")
    // 子比勋章图标是 SVG（zibll/img/medal/*.svg），Coil 需要 SVG 解码器才能加载
    implementation("io.coil-kt:coil-svg:2.7.0")

    debugImplementation("androidx.compose.ui:ui-tooling")

    // JVM 端静态截图（无真机/模拟器）：Roborazzi + Robolectric 原生图形渲染
    testImplementation("junit:junit:4.13.2")
    testImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation("org.robolectric:robolectric:4.15.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.51.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.51.0")
    testImplementation(platform("androidx.compose:compose-bom:2025.06.01"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
