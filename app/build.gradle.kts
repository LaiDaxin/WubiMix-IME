plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.ldx.wubimix"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ldx.wubimix"
        minSdk = 33
        targetSdk = 34
        versionCode = 15
        versionName = "1.2.5"
    }

    signingConfigs {
        create("release") {
            storeFile = rootProject.file(providers.gradleProperty("WUBIMIX_STORE_FILE").getOrElse("keystore/wubimix-release.jks"))
            storePassword = providers.gradleProperty("WUBIMIX_STORE_PASSWORD").getOrElse("")
            keyAlias = providers.gradleProperty("WUBIMIX_KEY_ALIAS").getOrElse("wubimix")
            keyPassword = providers.gradleProperty("WUBIMIX_KEY_PASSWORD").getOrElse("")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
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
        buildConfig = false
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}