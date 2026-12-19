plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "ir.flowfile.app"
    compileSdk = 34
    defaultConfig {
        applicationId = "ir.flowfile.app"
        minSdk = 24
        targetSdk = 34
        // هر بیلد در گیت‌هاب شماره بالاتری می‌گیرد تا آپدیت روی نسخه قبلی نصب شود
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionName = "0.1.$versionCode"
    }
    signingConfigs {
        create("flow") {
            // کلید ثابت: باعث می‌شود آپدیت بدون حذف برنامه نصب شود
            storeFile = file("flowfile.jks")
            storePassword = "flowfile2026"
            keyAlias = "flowfile"
            keyPassword = "flowfile2026"
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("flow")
        }
        debug { signingConfig = signingConfigs.getByName("flow") }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    lint { abortOnError = false; checkReleaseBuilds = false }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    implementation("com.google.zxing:core:3.5.3")
}
