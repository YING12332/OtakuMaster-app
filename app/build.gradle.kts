plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.jetbrains.kotlin.android)

    id("com.google.devtools.ksp") version "1.9.23-1.0.20"
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

android {
    namespace = "com.example.otakumaster"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.otakumaster"
        minSdk = 33
        targetSdk = 34
        versionCode = 30100
        versionName = "3.1.0"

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
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    kotlinOptions {
        jvmTarget = "1.8"
    }
    buildFeatures {
        compose = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.11"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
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

    // 👇 新增：Room（最小必需）
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // 👇 Compose Navigation（底部导航 + 页面切换）
    implementation("androidx.navigation:navigation-compose:2.7.7")

    // 👇（推荐）Compose + Lifecycle，后面 ViewModel 会用
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")

    //Material icons图标库
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.compose.foundation:foundation")

    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
}
