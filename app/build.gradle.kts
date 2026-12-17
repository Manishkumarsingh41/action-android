plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "app.action"
    compileSdk = 35

    val releaseVersion = System.getenv("GITHUB_REF_NAME")
        ?.takeIf { System.getenv("GITHUB_REF_TYPE") == "tag" }
        ?.removePrefix("v")

    defaultConfig {
        applicationId = "app.action.android"
        minSdk = 30 // AccessibilityService.takeScreenshot
        targetSdk = 35
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionName = releaseVersion ?: "0.1.0"
    }

    // A release key from the environment (GitHub secrets) when there is one;
    // otherwise builds are signed with the debug key.
    val keystore = System.getenv("ACTION_KEYSTORE_FILE")
    signingConfigs {
        if (keystore != null && file(keystore).exists()) {
            create("release") {
                storeFile = file(keystore)
                storePassword = System.getenv("ACTION_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ACTION_KEY_ALIAS")
                keyPassword = System.getenv("ACTION_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    lint {
        abortOnError = false
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
