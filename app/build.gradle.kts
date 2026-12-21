plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "com.achu.stockscreener"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.achu.stockscreener"
        minSdk = 26
        targetSdk = 36
        versionCode = 19
        versionName = "2.0.10"
    }

    androidComponents {
        onVariants { variant ->
            variant.outputs.forEach { output ->
                val version = output.versionName.orNull ?: "2.0.10"
                (output as com.android.build.api.variant.impl.VariantOutputImpl)
                    .outputFileName
                    .set("Streener-$version.apk")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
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
}

dependencies {
    implementation(project(":core"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.coroutines.android)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.okhttp)
    debugImplementation(libs.compose.ui.tooling)
}
