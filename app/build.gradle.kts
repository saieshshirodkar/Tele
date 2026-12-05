import java.util.Properties
import org.gradle.api.tasks.testing.Test

plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.saiesh.tele"
    compileSdk {
        version = release(37)
    }

    val localPropertiesFile = rootProject.file("local.properties")
    val localProperties =
        providers.provider {
            Properties().apply {
                if (localPropertiesFile.isFile) {
                    localPropertiesFile.inputStream().use(::load)
                }
            }
        }

    fun configValue(name: String): String =
        localProperties.get().getProperty(name)?.trim()
            ?: providers.gradleProperty(name).orNull?.trim()
            ?: System.getenv(name)?.trim()
            ?: ""

    val releaseStoreFile = configValue("RELEASE_STORE_FILE")
    val releaseStorePassword = configValue("RELEASE_STORE_PASSWORD")
    val releaseKeyAlias = configValue("RELEASE_KEY_ALIAS")
    val releaseKeyPassword = configValue("RELEASE_KEY_PASSWORD")

    signingConfigs {
        create("release") {
            if (releaseStoreFile.isNotBlank()) {
                storeFile = file(releaseStoreFile)
            }
            storePassword = releaseStorePassword
            keyAlias = releaseKeyAlias
            keyPassword = releaseKeyPassword
        }
    }

    defaultConfig {
        applicationId = "com.saiesh.tele"
        minSdk = 23
        targetSdk = 36
        versionCode = 3
        versionName = "0.1"

        val apiId = configValue("TELEGRAM_API_ID")
        val apiHash = configValue("TELEGRAM_API_HASH")
        buildConfigField("String", "TELEGRAM_API_ID", "\"$apiId\"")
        buildConfigField("String", "TELEGRAM_API_HASH", "\"$apiHash\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (releaseStoreFile.isNotBlank()) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("armeabi-v7a", "arm64-v8a")
            isUniversalApk = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.recyclerview)
    implementation(project(":leanback-1.0.0"))
    implementation(libs.glide)
    testImplementation(libs.kotlin.test.junit5)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
