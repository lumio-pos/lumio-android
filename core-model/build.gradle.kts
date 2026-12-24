plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.app.lumio.model"
}

dependencies {
    testImplementation(libs.junit)
}
