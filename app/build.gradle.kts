plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val buildNumber = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

android {
    namespace = "com.family.wordbuddy"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.family.wordbuddy"
        minSdk = 24
        targetSdk = 35
        versionCode = buildNumber
        versionName = "1.0.$buildNumber"

        // 실제 안드로이드 폰용(ARM)만 포함해서 설치 파일 크기를 줄입니다.
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    // 빌드할 때마다 같은 키로 서명해야 폰에서 앱을 지우지 않고 업데이트할 수 있습니다.
    signingConfigs {
        create("family") {
            storeFile = rootProject.file("keystore/wordbuddy.jks")
            storePassword = "wordbuddy"
            keyAlias = "wordbuddy"
            keyPassword = "wordbuddy"
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("family")
        }
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("family")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")

    // 사진 속 글자 인식(한글과 영어 모두) - 폰 안에서 동작
    implementation("com.google.mlkit:text-recognition-korean:16.0.0")
    // 뜻이 없는 단어를 한국어로 자동 번역
    implementation("com.google.mlkit:translate:17.0.2")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1")
}
