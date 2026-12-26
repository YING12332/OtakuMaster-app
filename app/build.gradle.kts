plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

android {
    namespace = "com.example.otakumaster"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        // 安装标识独立于源码命名空间，允许与旧签名的 com.example.otakumaster 共存。
        applicationId = "com.ying.otakumaster"
        minSdk = 33
        targetSdk = 37
        versionCode = 30200
        versionName = "3.2.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    // 真机自动化测试统一使用独立的构建类型，避免 Gradle 测试清理误卸载日常使用的 App。
    testBuildType = "instrumented"

    buildTypes {
        create("instrumented") {
            // 沿用 debug 的编译与签名配置，仅改变测试目标的应用 ID。
            initWith(getByName("debug"))
            applicationIdSuffix = ".instrumented"

            // 依赖模块没有 instrumented 构建类型时，优先使用 debug 版本。
            matchingFallbacks += listOf("debug")
        }

        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }

        // 本地验收使用与旧包相同的签名和应用 ID，运行时关闭调试器及预览工具。
        val optimized = create("optimized") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
        create("optimizedPreview") {
            initWith(optimized)
            applicationIdSuffix = ".instrumented"
            matchingFallbacks += "release"
        }
    }
    sourceSets.getByName("optimizedPreview").setRoot("src/instrumented")
    // 历史 Room 结构仅打入测试 APK，供升级验收使用。
    sourceSets.getByName("androidTest").assets.srcDir("schemas")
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

// AGP 9 默认仅为 testBuildType 启用单元测试。保留原有 debug/release 测试入口。
androidComponents {
    onVariants { variant ->
        // 调试和自动化包保留完整代码，只压缩传输体积。优化包保留可直接映射的 DEX。
        if (variant.buildType == "debug" || variant.buildType == "instrumented") {
            variant.packaging.dex.useLegacyPackaging.set(true)
        }
    }
    beforeVariants { variant ->
        variant.hostTests[com.android.build.api.variant.HostTestBuilder.UNIT_TEST_TYPE]?.enable = true
    }
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.backdrop)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)

    // 自定义构建类型不会自动继承 debugImplementation 依赖。
    // 本项目大量 Compose UI 测试使用 createComposeRule()，必须提供测试 Activity。
    add("instrumentedImplementation", libs.androidx.ui.test.manifest)
    add("instrumentedImplementation", libs.androidx.ui.tooling)

    implementation(libs.androidx.room.runtime)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.material.icons)
    implementation(libs.androidx.foundation)

    implementation(libs.retrofit.core)
    implementation(libs.retrofit.gson)
    implementation(libs.okhttp)
}
