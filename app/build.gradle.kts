plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// A release APK must use the same dedicated key on every test build.
val testKeystorePath = providers.environmentVariable("BOUNCE_TEST_KEYSTORE_PATH").orNull
val testStorePassword = providers.environmentVariable("BOUNCE_TEST_STORE_PASSWORD").orNull
require(testKeystorePath.isNullOrBlank() == testStorePassword.isNullOrBlank()) {
    "Provide both the test keystore path and its password, or neither."
}
val hasTestSigning = !testKeystorePath.isNullOrBlank()

android {
    namespace = "com.mire.bounce"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.mire.bounce"
        minSdk = 21
        targetSdk = 34
        versionCode = providers.gradleProperty("bounceTestVersionCode").orNull?.toInt() ?: 12
        versionName = "1.9"
    }

    signingConfigs {
        if (hasTestSigning) {
            create("permanentTest") {
                storeFile = file(requireNotNull(testKeystorePath))
                storeType = "PKCS12"
                storePassword = requireNotNull(testStorePassword)
                keyAlias = "bounce-ball-test"
                keyPassword = requireNotNull(testStorePassword)
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Local release builds without the private key remain unsigned;
            // never silently publish a new debug-signed release.
            signingConfig = if (hasTestSigning) signingConfigs.getByName("permanentTest") else null
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}
