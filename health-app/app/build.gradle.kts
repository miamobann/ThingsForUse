plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "health.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.thingsforuse.health"
        // Health Connect가 OS에 들어간 Android 14부터. 그 아래는 지원하지 않는다.
        minSdk = 34
        targetSdk = 35
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "0.1.${System.getenv("GITHUB_RUN_NUMBER") ?: "0"}"
    }

    // 공개 저장소라 서명 키는 저장소에 두지 않는다. CI가 시크릿에서 키를 꺼내 경로·비밀번호를 환경변수로 넘긴다.
    // 시크릿이 없으면 CI가 빌드마다 임시 키를 만든다 (이 경우 업데이트 설치가 안 되고 지운 뒤 다시 설치해야 함).
    val keystorePath = System.getenv("HEALTH_KEYSTORE")
    signingConfigs {
        if (keystorePath != null) {
            create("shared") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("HEALTH_KEYSTORE_PASSWORD")
                keyAlias = "health"
                keyPassword = System.getenv("HEALTH_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // 연동 테스트 단계라 난독화는 끈다
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("shared") ?: signingConfigs.getByName("debug")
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
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.health.connect:connect-client:1.1.0")
}
