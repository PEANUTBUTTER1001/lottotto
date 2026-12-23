import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// 비밀값·환경값은 저장소에 커밋하지 않는 local.properties에서만 읽는다 (AGENTS.md 수정 금지 영역)
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun localProp(key: String): String = localProps.getProperty(key, "").trim()

android {
    namespace = "kr.lottotto.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "kr.lottotto.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "1.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // D1: 운영자가 검증해 올린 회차 JSON 주소 (비어 있으면 번들 데이터만 사용)
        buildConfigField("String", "DRAWS_URL", "\"${localProp("lottotto.drawsUrl")}\"")
        // D2: 카카오 네이티브 앱 키 (비어 있으면 Android 기본 공유로 대체)
        buildConfigField("String", "KAKAO_NATIVE_APP_KEY", "\"${localProp("kakao.nativeAppKey")}\"")
    }

    signingConfigs {
        // 서명 정보는 local.properties에만 둔다. 값이 없으면 release는 서명 없이 빌드된다.
        if (localProp("release.storeFile").isNotEmpty()) {
            create("release") {
                storeFile = file(localProp("release.storeFile"))
                storePassword = localProp("release.storePassword")
                keyAlias = localProp("release.keyAlias")
                keyPassword = localProp("release.keyPassword")
            }
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.zxing.core)
    implementation(libs.kakao.share)
    // 앱을 닫은 상태의 당첨 결과 확인(R15)·홈 화면 위젯(R20)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.glance.appwidget)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
