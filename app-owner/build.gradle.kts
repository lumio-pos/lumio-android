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
        versionCode = 45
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
    // The texts stay in one place in the repository, and the page of the licences reads them from the app.
    sourceSets.getByName("main").assets.directories.add("../licenses")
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

tasks.withType<Test>().configureEach {
    // LicensesTest reads them. Without this a stored result would hide a text that is missing.
    inputs.files("../licenses", "src/main/assets").withPathSensitivity(PathSensitivity.RELATIVE)
}

// Fails when licenses.txt misses a library of the release app or names one that is gone.
val checkLicenses = tasks.register("checkLicenses")
androidComponents.onVariants(androidComponents.selector().withBuildType("release")) { variant ->
    val used = variant.runtimeConfiguration.incoming
        .artifactView { componentFilter { it is ModuleComponentIdentifier } }
        .artifacts.resolvedArtifacts
        .map { all ->
            all.map { (it.id.componentIdentifier as ModuleComponentIdentifier).run { "$group:$module" } }.toSortedSet()
        }
    val list = layout.projectDirectory.file("src/main/assets/licenses.txt")
    checkLicenses.configure {
        inputs.property("used", used)
        inputs.file(list)
        doLast {
            val listed = list.asFile.readLines().map { it.substringBefore(" = ") }.filter { ":" in it }.toSet()
            val missing = used.get() - listed
            val gone = listed - used.get()
            if (missing.isNotEmpty() || gone.isNotEmpty()) {
                throw GradleException("licenses.txt: add $missing, remove $gone")
            }
        }
    }
}
tasks.named("check") { dependsOn(checkLicenses) }
