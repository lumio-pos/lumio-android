plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.hilt)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.app.lumio.owner"

    defaultConfig {
        applicationId = "com.app.lumio"
        targetSdk = 37
        versionCode = 34
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            optimization {
                enable = true
            }
        }
    }
    buildFeatures {
        compose = true
    }
    // The app is Indonesian on every phone. With a split, Google Play would leave the Indonesian texts of
    // the libraries out on a phone in another language.
    bundle {
        language {
            enableSplit = false
        }
    }
}

dependencies {
    implementation(project(":core-designsystem"))
    implementation(project(":core-model"))
    implementation(project(":core-network"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.hilt.android)
    implementation(libs.kotlinx.serialization.json)

    ksp(libs.hilt.compiler)
    constraints {
        ksp(libs.kotlin.metadata.jvm) {
            because("Hilt 2.61 brings the version for Kotlin 2.4: https://github.com/google/dagger/issues/5415")
        }
    }

    testImplementation(libs.junit)

    androidTestImplementation(libs.androidx.test.runner)
}