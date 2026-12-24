plugins {
    // An application needs an id, and that of the cashier app is not decided yet (O8 in docs/open-questions.md).
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.app.lumio.cashier"
}

dependencies {
    testImplementation(project(":core-model"))
    testImplementation(libs.junit)
}
