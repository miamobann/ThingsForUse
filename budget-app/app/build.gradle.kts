plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "budget.app"
    compileSdk = 35

    defaultConfig {
        minSdk = 26
        targetSdk = 35
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "0.1.${System.getenv("GITHUB_RUN_NUMBER") ?: "0"}"
    }

    // 업데이트 설치가 되려면 매번 같은 키로 서명해야 한다.
    // 공개 저장소라 키는 저장소에 두지 않는다. CI가 시크릿에서 키 파일을 꺼내 경로·비밀번호를 환경변수로 넘긴다.
    // 환경변수가 없으면(로컬 빌드) 디버그 키로 서명한다.
    // personal = Min이 쓰는 앱, share = 다른 사람에게 주는 범용판 (앱 id와 키가 달라 따로 설치된다)
    val personalKeystore = System.getenv("BUDGET_KEYSTORE")
    val shareKeystore = System.getenv("BUDGET_SHARE_KEYSTORE")
    signingConfigs {
        if (personalKeystore != null) {
            create("shared") {
                storeFile = file(personalKeystore)
                storePassword = System.getenv("BUDGET_KEYSTORE_PASSWORD")
                keyAlias = "budget"
                keyPassword = System.getenv("BUDGET_KEYSTORE_PASSWORD")
            }
        }
        if (shareKeystore != null) {
            create("share") {
                storeFile = file(shareKeystore)
                storePassword = System.getenv("BUDGET_SHARE_KEYSTORE_PASSWORD")
                keyAlias = "share"
                keyPassword = System.getenv("BUDGET_SHARE_KEYSTORE_PASSWORD")
            }
        }
    }

    flavorDimensions += "edition"
    productFlavors {
        create("personal") {
            dimension = "edition"
            applicationId = "com.thingsforuse.budget"
            signingConfig = signingConfigs.findByName("shared") ?: signingConfigs.getByName("debug")
        }
        create("share") {
            dimension = "edition"
            applicationId = "com.thingsforuse.gagyebu"
            signingConfig = signingConfigs.findByName("share") ?: signingConfigs.getByName("debug")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
    implementation(project(":core"))

    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.fragment:fragment-ktx:1.8.5")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.core:core-ktx:1.15.0")
}
