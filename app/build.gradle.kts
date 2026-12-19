plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "ma.noor.launcher"
    compileSdk = 34

    defaultConfig {
        applicationId = "ma.noor.launcher"
        minSdk = 21
        targetSdk = 34
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "2").toInt() + 1
        versionName = "1.1." + (System.getenv("GITHUB_RUN_NUMBER") ?: "0")
    }

    buildFeatures { buildConfig = true }

    // نسختان من نفس الكود: الكاملة (ma.noor.launcher) والخفيفة للأجهزة الضعيفة (ma.noor.launcher.lite)
    flavorDimensions += "edition"
    productFlavors {
        create("full") {
            dimension = "edition"
            buildConfigField("boolean", "LITE", "false")
        }
        create("lite") {
            dimension = "edition"
            applicationIdSuffix = ".lite"
            // 28: يسمح لصفحة الويفي الخاصة بنور بالاتصال بالشبكات على أجهزة TV Box
            targetSdk = 28
            versionName = "2.0." + (System.getenv("GITHUB_RUN_NUMBER") ?: "0")
            buildConfigField("boolean", "LITE", "true")
        }
    }

    signingConfigs {
        create("noor") {
            storeFile = rootProject.file("signing/noor.jks")
            storePassword = "noorlauncher2026"
            keyAlias = "noor"
            keyPassword = "noorlauncher2026"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // مفتاح توقيع ثابت حتى تُثبَّت التحديثات فوق النسخة القديمة
            signingConfig = if (rootProject.file("signing/noor.jks").exists())
                signingConfigs.getByName("noor") else signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.4.1")
    testImplementation("junit:junit:4.13.2")
}
