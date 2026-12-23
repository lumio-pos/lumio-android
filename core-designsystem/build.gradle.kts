plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.app.lumio.designsystem"
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
}
