plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "androidx.leanback"
    compileSdk = 37

    defaultConfig {
        minSdk = 23
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.androidx.annotation)
    implementation(libs.androidx.core)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.media)
    implementation(libs.androidx.interpolator)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.activity)
}
