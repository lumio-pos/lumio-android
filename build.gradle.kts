import com.android.build.api.dsl.CommonExtension

plugins {
    // Gives the root project the check task, which runs koverVerify.
    base
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kover)
    alias(libs.plugins.ksp) apply false
}

subprojects {
    apply(plugin = "org.jetbrains.kotlinx.kover")
    plugins.withId("com.android.base") {
        extensions.configure<CommonExtension>("android") {
            compileSdk {
                version = release(37) { minorApiLevel = 1 }
            }
            defaultConfig.minSdk = 28
            compileOptions.sourceCompatibility = JavaVersion.VERSION_25
            compileOptions.targetCompatibility = JavaVersion.VERSION_25
        }
    }
}

dependencies {
    subprojects.forEach { kover(project(it.path)) }
}

kover {
    reports {
        filters.excludes {
            // What is left is the logic, so the number shows how well that is tested.
            annotatedBy("androidx.compose.runtime.Composable", "dagger.internal.DaggerGenerated")
            classes("*Hilt_*", "*_HiltModules*", "com.app.lumio.designsystem.Lumio*")
            packages("com.app.lumio.*.di", "dagger.hilt", "hilt_aggregated_deps")
        }
        verify.rule("Line coverage of all modules together") { minBound(50) }
    }
}
