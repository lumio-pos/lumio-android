# Android toolchain and UI toolkit

**Partly superseded.** The owner replaced Astryx with the Lumio Design System on 18 December 2026 ([design-system.md](../design-system.md)). The parts of this file about Astryx no longer apply. The rest stands.

Checked on 11 December 2026 for the Lumio Android apps. Each fact links to the page it comes from. A sentence marked "assessment" is a judgement, not a sourced fact.

## Takeaway

- The build floor is Kotlin 2.5.0, Android Gradle plugin (AGP) 9.5.3, Gradle 9.6.0 or newer and JDK 17. AGP 9.5 requires Gradle 9.6.0 and JDK 17 ([AGP release page](https://developer.android.com/build/releases/gradle-plugin)). Kotlin 2.5.0 makes JDK 17 the compiler minimum ([Kotlin 2.5.0](https://kotlinlang.org/docs/whatsnew25.html)).
- Current Compose is tied to the newest platform. Compose 1.12 and later require compileSdk 37 and AGP 9 ([Compose setup](https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler)). Compose 1.13 needs compileSdk 37.1 and Kotlin 2.2 or newer ([Compose November 2026 release](https://developer.android.com/blog/posts/jetpack-compose-november-2026-release)).
- Kotlin 2.5.0 is fully compatible with Gradle 8.14 through 9.8.1, and newer Gradle may give warnings ([Kotlin 2.5.0](https://kotlinlang.org/docs/whatsnew25.html)). No page states that KSP 2.3.15 is tested with Kotlin 2.5.0 ([KSP releases](https://api.github.com/repos/google/ksp/releases?per_page=5)). Assessment: the first build should test this pair.
- The owner has chosen Compose with a re-created Astryx Neutral design system, so the WebView route is closed. Material 3 1.5.0 is stable ([Material 3 releases](https://developer.android.com/jetpack/androidx/releases/compose-material3)). Assessment: it is a likely base layer to theme, and building on foundation alone is the other route. The Compose Styles API, meant for customising components, is still experimental ([Compose November 2026 release](https://developer.android.com/blog/posts/jetpack-compose-november-2026-release)).
- Navigation 3 is stable at 1.2.2 and is the Compose-first library ([Navigation 3 releases](https://developer.android.com/jetpack/androidx/releases/navigation3)). Window size classes and the adaptive library are stable ([Adaptive releases](https://developer.android.com/jetpack/androidx/releases/compose-material3-adaptive)). Assessment: one codebase can serve the 8-inch cashier tablet and the phone owner app.
- Layouts must be adaptive. At target SDK 36, orientation and resizability limits are ignored on screens of 600dp or wider, with a temporary opt-out that goes away at target 37 ([Android 17 behaviour changes](https://developer.android.com/about/versions/17/behavior-changes-17)).
- Google Play requires target SDK 36 for new apps and updates from 31 August 2026 ([Play target API page](https://developer.android.com/google/play/requirements/target-sdk)). Whether the apps ship on Google Play is not decided, so this rule may or may not apply.
- At target 37, a Bluetooth RFCOMM socket read returns -1 when the socket closes, which can break printer code that waits only for an IOException ([Android 17 behaviour changes](https://developer.android.com/about/versions/17/behavior-changes-17)). No Compose guidance for 3 GB devices was found and the published benchmarks use a Pixel 6. Assessment: the product grid must be measured on the real tablets.

## Versions checked

| Component | Latest stable | Released | Maturity |
|---|---|---|---|
| Kotlin | 2.5.0 | 2 December 2026 | stable |
| Android Gradle plugin | 9.5.3 | not established | stable |
| Gradle | 9.9.4 | 10 December 2026 (build time) | stable |
| KSP | 2.3.15 | 3 December 2026 | stable |
| Compose BOM | 2026.12.00 (ui, foundation, runtime, animation 1.13.1) | 2 December 2026 (Maven metadata update) | stable |
| Compose compiler plugin | 2.5.0 (same as Kotlin) | 2 December 2026 (Maven metadata update) | stable |
| Material 3 for Compose | 1.5.0 | 18 November 2026 | stable |
| Material 3 adaptive | 1.3.0 | 12 August 2026 or 7 October 2026 (sources differ, see below) | stable |
| androidx.window | 1.5.1 | 19 November 2025 | stable |
| Material 3 window size class | 1.5.0 | not established | stable |
| Navigation 3 | 1.2.2 | 18 November 2026 | stable |
| Navigation Compose | 2.10.2 | 23 September 2026 | stable, page carries a maintenance-mode caution (scope unclear) |
| Macrobenchmark (benchmark-macro-junit4) | 1.5.0 | 9 September 2026 | stable |
| Android 17 (API 37) | not established | not established | not established |

## Findings

### Kotlin and the K2 compiler

Kotlin is the language of both apps. It also supplies the Compose compiler plugin.

- Kotlin 2.5.0 is the newest GitHub release and is not a pre-release ([GitHub releases](https://api.github.com/repos/JetBrains/kotlin/releases?per_page=8)). The what's-new page says "Released: December 2, 2026" ([Kotlin 2.5.0](https://kotlinlang.org/docs/whatsnew25.html)).
- Kotlin 2.5.0 is fully compatible with Gradle 8.14 through 9.8.1. Newer Gradle versions up to the latest release are allowed but can give deprecation warnings, and some new Gradle features may not work ([Kotlin 2.5.0](https://kotlinlang.org/docs/whatsnew25.html)).
- Kotlin 2.5.0 raises the minimum AGP to 8.8.2. It deprecates direct integration with AGP, so users of the `kotlin-android` plugin should move to AGP 9 or later and its built-in Kotlin support ([Kotlin 2.5.0](https://kotlinlang.org/docs/whatsnew25.html)).
- The compiler runtime minimum is JDK 17. Older JDKs give an error in 2.5.0, and the bypass flag is removed in 2.5.20 ([Kotlin 2.5.0](https://kotlinlang.org/docs/whatsnew25.html)).
- The Compose compiler Gradle plugin `org.jetbrains.kotlin.plugin.compose` is published for 2.5.0 on Maven Central ([Maven metadata](https://repo1.maven.org/maven2/org/jetbrains/kotlin/plugin/compose/org.jetbrains.kotlin.plugin.compose.gradle.plugin/maven-metadata.xml)).
- K2 has been the default compiler since Kotlin 2.0.0 and is listed as Stable for 2.0.0 to 2.5.0 ([K2 migration guide](https://kotlinlang.org/docs/k2-compiler-migration-guide.html)).
- There is no way back to the old compiler from Kotlin 2.4.0, and Kotlin 2.5.0 drops language versions 2.0 and 2.1 ([K2 migration guide](https://kotlinlang.org/docs/k2-compiler-migration-guide.html), [Kotlin 2.5.0](https://kotlinlang.org/docs/whatsnew25.html)).

Concerns:
- Kotlin 2.5.0 is 9 days old on 11 December 2026.
- Compose 1.13 needs Kotlin 2.2 or newer ([Compose November 2026 release](https://developer.android.com/blog/posts/jetpack-compose-november-2026-release)), so the allowed Kotlin window is wide. The exact version is a free choice.
- A new project has no K1 fallback, so a library or compiler plugin that does not work with K2 cannot be used.

Assessment: Use Kotlin 2.5.0 on JDK 17 with AGP 9.5. For one developer the main risk is dependency lag right after a new minor release, not language features. K2 costs nothing in a new app.

Alternatives: Kotlin 2.4.21 is the previous line and a fallback if KSP or a library does not yet support 2.5.0.

### Android Gradle plugin, Gradle and JDK

These tools build both apps.

- Google Maven lists AGP 9.5.0 to 9.5.3 as non-pre-release. The next line, 9.6.0, is still alpha (alpha08) ([Google Maven](https://dl.google.com/android/maven2/com/android/tools/build/gradle/maven-metadata.xml)).
- AGP 9.5 requires Gradle 9.6.0, JDK 17 and SDK Build Tools 36.0.0, and supports up to API 37 ([AGP release page](https://developer.android.com/build/releases/gradle-plugin)).
- The minimum AGP per API level is 9.1.1 for API 37.0, 9.3.1 for 37.1 and 9.4.0 for 37.2. Android Studio Rabbit 3 (2026.2.3) supports AGP 7.1 to 9.5 ([About AGP](https://developer.android.com/build/releases/about-agp)).
- The AGP release notes show no date for 9.5.3 ([AGP release page](https://developer.android.com/build/releases/gradle-plugin)).
- Gradle's current release is 9.9.4, with build time 2026-12-10 13:31 UTC, not a snapshot and with no active release candidate ([Gradle services](https://services.gradle.org/versions/current)).
- A Gradle 9.9.4 fixed issue names Kotlin Gradle plugin 2.5.0 as the fix for a deprecation warning ([Gradle release notes](https://docs.gradle.org/current/release-notes.html)).
- JDK 17 is the minimum and default JDK for AGP 9.5 ([AGP release page](https://developer.android.com/build/releases/gradle-plugin)). It is also the compiler runtime minimum for Kotlin 2.5.0 ([Kotlin 2.5.0](https://kotlinlang.org/docs/whatsnew25.html)).
- The Compose Gradle snippet sets Java 11 source and target compatibility for app code ([Compose releases](https://developer.android.com/jetpack/androidx/releases/compose)).
- Compose 1.12.0 and later require compileSdk 37 and AGP 9 ([Compose setup](https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler)).
- The Gradle release notes page shows no date for 9.9.4 and gives only 2026-12-10 for the base 9.9.0 release ([Gradle release notes](https://docs.gradle.org/current/release-notes.html)). The services endpoint gives the build time 2026-12-10 ([Gradle services](https://services.gradle.org/versions/current)), and a GitHub page gave a different hour for the same version. The table uses the build time and the day is the same in all sources.

Concerns:
- AGP 9 is mandatory for current Compose, so the project starts on the AGP 9 line with built-in Kotlin. Older guides that apply `kotlin-android` are outdated.
- The 9.5.2 notes list a Compose preview task problem that was fixed. The 9.5.x notes are thin, so a fresh patch release may still carry bugs.
- Gradle 9.9 is outside the range Kotlin 2.5.0 calls fully compatible, though newer Gradle is allowed.
- Java 17 is a build-machine floor, not a device floor. The language target for app code is set separately.

Assessment: Start on AGP 9.5.3 with JDK 17 on every dev machine and CI image. Pinning Gradle between 9.6.0 and 9.8.1 is a cautious choice, not a requirement. Move to 9.9.x after a trial build. The release date of 9.5.3 is unknown, so treat it as recent.

Alternatives: none researched.

### KSP and Gradle version catalogs

KSP runs annotation processors such as Room's and replaces kapt. A version catalog keeps all versions in one file.

- Maven Central lists KSP 2.3.15 as latest and release, last updated 2026-12-02 ([Maven metadata](https://repo1.maven.org/maven2/com/google/devtools/ksp/symbol-processing-gradle-plugin/maven-metadata.xml)).
- GitHub marks 2.3.15 as not a pre-release, published 2026-12-03. It enforces Gradle 8.13 or newer and Kotlin Gradle plugin 2.2.10 or newer ([KSP releases](https://api.github.com/repos/google/ksp/releases?per_page=5)).
- Release 2.3.13 was flagged for possible problems with concurrent KSP runs and 2.3.14 fixed it ([KSP releases](https://api.github.com/repos/google/ksp/releases?per_page=5)).
- KSP ships a 2.3.x release every 2 to 4 weeks, from 2.3.11 on 2026-08-03 to 2.3.15 on 2026-12-03 ([KSP releases](https://api.github.com/repos/google/ksp/releases?per_page=5)).
- The default catalog is `gradle/libs.versions.toml` with four sections, and Gradle imports it automatically ([Gradle version catalogs](https://docs.gradle.org/current/userguide/version_catalogs.html)).
- The Android Compose setup guide itself uses a version catalog, with the Compose compiler plugin sharing the Kotlin version reference ([Compose setup](https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler)).

Concerns:
- None of the five newest KSP release notes (2.3.11 to 2.3.15) mentions Kotlin 2.5, so compatibility with Kotlin 2.5.0 is not documented.
- A processor written for KSP1 would not work, because KSP1 is being deprecated.
- The Gradle page carries no stability label for version catalogs.

Assessment: KSP suits Room and similar processors. Test KSP 2.3.15 against Kotlin 2.5.0 in the first build before committing to the pair. Use one catalog per repo with a single Kotlin version reference for the Kotlin and Compose compiler plugins.

Alternatives: kapt is the legacy option and slower, and it was not researched. Convention plugins or `buildSrc` can sit on top of the catalog if the two Android repos share build logic.

### Android API levels, Google Play rules and device floors

These choices decide which devices can install the apps and which platform rules apply.

- Android 17 is API level 37, Android 16 is 36, Android 10 is 29 and Android 8.0 is 26 ([uses-sdk element](https://developer.android.com/guide/topics/manifest/uses-sdk-element)).
- compileSdk and targetSdk are separate. Setting targetSdk tells the system the app was tested against that behaviour set ([uses-sdk element](https://developer.android.com/guide/topics/manifest/uses-sdk-element), [Compose setup](https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler)).
- Compose 1.12 requires compileSdk 37 ([Compose setup](https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler)). Compose 1.13 requires compileSdk 37.1 ([Compose November 2026 release](https://developer.android.com/blog/posts/jetpack-compose-november-2026-release)).
- From 31 August 2026 new apps and updates must target Android 16 (API 36) or higher to be submitted to Google Play. Permanently private apps restricted to one organisation for internal distribution are an exception ([Play target API page](https://developer.android.com/google/play/requirements/target-sdk)).
- The extension window for 2026 ended on 1 November 2026, and apps with an older target are hidden from devices on a newer Android version ([Play Help](https://support.google.com/googleplay/android-developer/answer/11926878)).
- The official Google pages checked do not mention API 37 or any 2027 target date. Press reporting says new and updated apps must target Android 17 (API 37) by August 2027 ([9to5Google](https://9to5google.com/2026/11/18/android-foldable-apps-google-play/)). That date is reported but unconfirmed.
- From 1 February 2027, updates that do not support 16 KB memory pages cannot be released for apps that target API 35 or higher on 64-bit devices ([Page sizes](https://developer.android.com/guide/practices/page-sizes)).
- Apps written only in Java or Kotlin, including all libraries and SDKs, already support 16 KB. Any third-party native library or SDK counts as native code ([Page sizes](https://developer.android.com/guide/practices/page-sizes)).
- With AGP 8.5.1 or newer and NDK r28 or newer, native code is 16 KB compatible by default ([Page sizes](https://developer.android.com/guide/practices/page-sizes)).
- A Kotlin-only app with no native libraries already supports 64-bit devices. If a 32-bit native ABI ships, the matching 64-bit ABI must ship too. ABI choice uses `ndk.abiFilters`, and emulator system images from API 31 are 64-bit only ([64-bit requirement](https://developer.android.com/google/play/requirements/64-bit)).
- `minSdkVersion` blocks installation on a lower API level ([uses-sdk element](https://developer.android.com/guide/topics/manifest/uses-sdk-element)).
- Baseline profile install paths differ by API level. Levels 24 to 27 rely on profileinstaller at first run, and level 28 and up use Play install-time delivery and Cloud Profiles ([Baseline Profiles](https://developer.android.com/topic/performance/baselineprofiles/overview)).
- R8 line-number retracing no longer depends on minSdk 26 since AGP 8.6 ([Enable app optimization](https://developer.android.com/topic/performance/app-optimization/enable-app-optimization)).
- androidx.benchmark has minSdk 24 in recent notes, and the Compose UI 1.13 notes mention no minSdk change for Compose UI ([Compose UI releases](https://developer.android.com/jetpack/androidx/releases/compose-ui)).

Concerns:
- Compose 1.13 forces compileSdk 37.1, which needs AGP 9.3.1 or newer.
- A first release in 2027 must target at least 36 if it ships on Google Play. Press reports an API 37 requirement around August 2027, and that report is unconfirmed.
- Every native dependency, such as printer SDKs, a local database engine or camera and barcode libraries, needs a 16 KB alignment check in APK Analyzer before a release after 1 February 2027.
- A 64-bit-only rule means 32-bit-only devices cannot install the app.
- No documented behaviour difference between minSdk 29 and 26 was found for Compose or Material 3 itself.

Assessment: compileSdk 37.1 is forced by Compose 1.13. A targetSdk of 36 is enough for the first release, with a tested move to 37 in the first year. minSdk 29 is a product floor and not a technical need of the libraries checked. It drops Android 8 and 9 devices. A 64-bit-only build is simple for a Kotlin-only app because only `arm64-v8a` and `x86_64` for the emulator are needed. The 16 KB work is low risk for Kotlin code and sits in auditing third-party `.so` files.

Alternatives: minSdk 26 adds Android 8 and 9 devices. Distribution outside Google Play, such as Sunmi or iMin stores or a direct APK, would not fall under the Play rules, and that route was not researched.

### R8 and baseline profiles

R8 shrinks and optimises the release build. Baseline and startup profiles pre-compile hot paths so a cold tablet starts and scrolls faster.

- Google recommends R8 on every release build and lists faster startup and lower memory use as benefits ([Enable app optimization](https://developer.android.com/topic/performance/app-optimization/enable-app-optimization)).
- AGP 9.3 and newer use a new optimization block with keep rules in `src/<variant>/keepRules/*.keep` files. In AGP 9.0 optimized resource shrinking is on by default and `proguard-android.txt` is no longer supported ([Enable app optimization](https://developer.android.com/topic/performance/app-optimization/enable-app-optimization)).
- Google reports about a 30% code speed-up from first launch with baseline profiles ([Baseline Profiles](https://developer.android.com/topic/performance/baselineprofiles/overview)).
- The minimum recommended stable versions are AGP 8.0.0, Macrobenchmark 1.5.0 and Profile Installer 1.4.1. The profile must be generated from an unobfuscated variant while the release build uses R8 ([Baseline Profiles](https://developer.android.com/topic/performance/baselineprofiles/overview)).
- The latest stable Macrobenchmark (`benchmark-macro-junit4`) is 1.5.0 from 9 September 2026, and the newest overall is 1.6.0-alpha03 ([Benchmark releases](https://developer.android.com/jetpack/androidx/releases/benchmark)).
- Non-Play channels may not install profiles at install time ([Baseline Profiles](https://developer.android.com/topic/performance/baselineprofiles/overview)).

Concerns:
- Optimisation can strip code that is reached by reflection, so libraries that use reflection (JSON, dependency injection, printer SDKs) need keep rules and a release-build test on a real device.
- On a store other than Google Play the profile is only used after background dexopt, which the page says is likely overnight.
- Behaviour of Macrobenchmark on Sunmi OS builds is untested.

Assessment: Turn R8 on from the first release build and test only R8-built artefacts on the 3 GB devices. Printer SDK keep rules are the most likely trouble. Baseline profiles are worth adding before the first pilot because the target devices are slow. Check the install channel for the Sunmi and iMin devices first.

Alternatives: none researched.

### Jetpack Compose, compiler plugin and performance guidance

Compose is the UI toolkit of both apps. The BOM keeps all Compose library versions in step.

- The newest BOM on Google Maven is 2026.12.00 ([Maven metadata](https://dl.google.com/android/maven2/androidx/compose/compose-bom/maven-metadata.xml)). It maps ui, foundation, runtime, animation and material to 1.13.1, material3 to 1.5.0 and material3 adaptive to 1.3.0 ([BOM POM](https://dl.google.com/android/maven2/androidx/compose/compose-bom/2026.12.00/compose-bom-2026.12.00.pom)).
- The Compose group table shows stable 1.13.1 and alpha 1.14.0-alpha02, both updated 2 December 2026 ([Compose releases](https://developer.android.com/jetpack/androidx/releases/compose)).
- Compose 1.13.0 came out on 18 November 2026 and needs Kotlin 2.2 or newer and compileSdk 37.1 ([Compose November 2026 release](https://developer.android.com/blog/posts/jetpack-compose-november-2026-release)).
- FlexBox, Grid layouts and `LazyLayoutCacheWindow` became stable in 1.13. Compose Material 2, ConstraintLayout-compose and MotionLayout-compose are deprecated, and the Styles API stays experimental ([Compose November 2026 release](https://developer.android.com/blog/posts/jetpack-compose-november-2026-release)).
- The Compose compiler is applied as a Gradle plugin whose version equals the Kotlin version ([Compose setup](https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler)). The old `androidx.compose.compiler` artefact line ended at 1.5.15 on 7 August 2024 ([Compose releases](https://developer.android.com/jetpack/androidx/releases/compose)).
- Strong skipping is on by default since Kotlin 2.0.20 and adds only a little code size. Google warns that `@Stable` on models that hold collections can make lazy list comparisons slower ([Strong skipping](https://developer.android.com/develop/ui/compose/performance/stability/strongskipping)).
- Lazy layouts should use stable unique keys and `contentType`. Keys must be Bundle-saveable and unique, and small bounded lists should not use lazy layouts ([Compose best practices](https://developer.android.com/develop/ui/compose/performance/bestpractices)).
- `LazyLayoutCacheWindow` sets prefetch and retained off-screen items for lists, grids and staggered grids. The Compose 1.13 benchmarks ran on a Pixel 6 with R8 and baseline profiles ([Compose November 2026 release](https://developer.android.com/blog/posts/jetpack-compose-november-2026-release)).

Concerns:
- Compose 1.13 needs compileSdk 37.1 and Kotlin 2.2 or newer, which pins AGP to 9.3.1 or newer.
- The Styles API is still experimental, and it matters for a custom design system.
- Examples on the Android pages still show Kotlin 2.4.10, and the plugin version must follow the project's Kotlin version.
- The best-practices page has no memory rules for 3 GB devices, and the benchmark device is a Pixel 6, not the project's hardware.

Assessment: Compose through the BOM is the clear choice for one Android developer. Pin the BOM and update every month or two to avoid a big jump, given the compileSdk coupling. Apply the compiler plugin with the Kotlin version reference and keep strong skipping at its default. Follow the key, contentType and cache-window rules, keep image decoding small, and measure the product grid on a 3 GB Advan-class tablet and a Sunmi handheld.

Alternatives: Android Views (XML). Android's own blog calls UI development Compose-first ([Compose November 2026 release](https://developer.android.com/blog/posts/jetpack-compose-november-2026-release)). Assessment: Views is not a sensible choice for new code. Running the Astryx React components in a WebView is closed by the owner's decision of 11 December 2026.

### Material 3 and Material 3 Expressive

Material 3 is the component library that could carry the Astryx Neutral tokens. Assessment: it is the likely base layer, and building on foundation alone is the other route.

- Material 3 1.5.0 is stable. The alpha 1.6.0-alpha02 is dated 2 December 2026 and rc01 was 4 November 2026 ([Material 3 releases](https://developer.android.com/jetpack/androidx/releases/compose-material3)).
- Version 1.5.0 has source-breaking changes in Slider, RangeSlider and the top app bar scroll behaviours ([Material 3 releases](https://developer.android.com/jetpack/androidx/releases/compose-material3)).
- Material 2 for Compose is deprecated. Value-based M3 text fields are not yet deprecated, but state-based ones are recommended. Experimental annotations were cut from 120 to 58 in this release ([Compose November 2026 release](https://developer.android.com/blog/posts/jetpack-compose-november-2026-release)).
- All new Expressive components are stable in 1.5.0 apart from a short list. Still experimental are LoadingIndicator, MaterialShapes, AppBarWithSearch, the carousel parallax effect and the standalone static BottomSheet ([Material 3 releases](https://developer.android.com/jetpack/androidx/releases/compose-material3)).

Concerns:
- AppBarWithSearch and MaterialShapes are experimental.
- Some experimental APIs remain, so core cashier screens should avoid them.

Assessment: Use Material 3 1.5.0 as the base and override it with the Astryx Neutral tokens, keeping to stable components on the till screens. Expressive is stable enough to use, though a minimal Astryx-style UI may not need most of it.

Alternatives: build every component from `androidx.compose.foundation` alone in the Astryx style. Assessment: that is more work for one developer and gives no Material look to override.

### Adaptive layouts and window size classes

These switch layouts between an 8-inch cashier tablet and a 6-inch phone.

- Material 3 adaptive 1.3.0 is stable. The latest alpha is 1.4.0-alpha03 ([Adaptive releases](https://developer.android.com/jetpack/androidx/releases/compose-material3-adaptive)).
- Version 1.3.0 adds `adaptive-navigation3` with list-detail and supporting-pane scene strategies ([Adaptive releases](https://developer.android.com/jetpack/androidx/releases/compose-material3-adaptive)).
- Window size class breakpoints are compact under 600dp, medium 600 to 840dp, expanded 840 to 1200dp, large 1200 to 1600dp and extra-large 1600dp or more. The recommended call is `currentWindowAdaptiveInfo` with an opt-in for large widths ([Window size classes](https://developer.android.com/develop/ui/compose/layouts/adaptive/use-window-size-classes)).
- The large and extra-large breakpoints were added to androidx.window in 1.5.0 on 24 September 2025. The latest stable is 1.5.1 ([Window releases](https://developer.android.com/jetpack/androidx/releases/window)).
- The adaptive release page gives both 12 August 2026 and 7 October 2026 as dates tied to adaptive 1.3.0 ([Adaptive releases](https://developer.android.com/jetpack/androidx/releases/compose-material3-adaptive)). The date 7 October 2026 is also the "Latest Update" of the alpha line. The table shows both dates.

Concerns:
- Size classes follow the window, not the device. A tablet in split screen must be tested at several widths.

Assessment: Use width-only window size classes for the cashier layout switching. Add the adaptive list-detail scaffold only if the cashier needs it. Both are stable.

Alternatives: `BoxWithConstraints` with custom breakpoints is less to learn but loses the standard size-class names.

### Navigation

Navigation keeps the back stack and screen changes.

- Navigation 3 became stable at 1.0.0 on 19 November 2025. Version 1.2.0 (23 September 2026) is stable and adds a Result API, and 1.2.2 is the newest stable ([Navigation 3 releases](https://developer.android.com/jetpack/androidx/releases/navigation3)).
- The release table shows stable 1.2.2 and alpha 1.3.0-alpha06, updated 2 December 2026. Version 1.2.1 lowered compileSdk from 37 to 36 because 1.2 depends on Compose 1.10 ([Navigation 3 releases](https://developer.android.com/jetpack/androidx/releases/navigation3)).
- Material 3 adaptive 1.3.0 ships Navigation 3 scene strategies ([Adaptive releases](https://developer.android.com/jetpack/androidx/releases/compose-material3-adaptive)).
- Navigation Compose has latest stable 2.10.2 from 23 September 2026 with no rc, beta or alpha. The release page carries a maintenance-mode caution that says only critical fixes will ship ([Navigation releases](https://developer.android.com/jetpack/androidx/releases/navigation)).
- That page does not name navigation-compose specifically and does not mention Navigation 3. Whether the caution covers navigation-compose or only the fragment libraries is not stated. That Navigation 3 replaces it is an inference from the separate Navigation 3 page ([Navigation releases](https://developer.android.com/jetpack/androidx/releases/navigation)).

Concerns:
- The Navigation 3 1.2.2 release fixed a shared-element bug ([Navigation 3 releases](https://developer.android.com/jetpack/androidx/releases/navigation3)).

Assessment: Navigation 3 is stable and is Google's direction, so it suits a new app. A back stack held as plain state fits an offline-first till with PIN lock screens. Choose Navigation Compose only if a needed library depends on it.

Alternatives: Navigation Compose 2.10.2 is older and stable. The androidx.navigation page carries a maintenance-mode caution but does not say whether it covers navigation-compose.

### Platform behaviour at target SDK 36 and 37

These rules apply when the apps raise targetSdk.

- Edge-to-edge is enforced from target 35. At target 36 the opt-out attribute is disabled ([Android 16 behaviour changes](https://developer.android.com/about/versions/16/behavior-changes-16)). In Compose, call `enableEdgeToEdge` for older Android versions ([System bars](https://developer.android.com/develop/ui/compose/system/system-bars)).
- At target 36 on Android 16, predictive back animations are on by default, and `onBackPressed` and `KEYCODE_BACK` are not delivered ([Android 16 behaviour changes](https://developer.android.com/about/versions/16/behavior-changes-16)). In Compose use `BackHandler` or `PredictiveBackHandler` ([Predictive back](https://developer.android.com/guide/navigation/custom-back/predictive-back-gesture)).
- At target 36, orientation, resizability and aspect-ratio limits are ignored on screens of 600dp or wider, with a temporary opt-out. The opt-out goes away at target 37 ([Android 17 behaviour changes](https://developer.android.com/about/versions/17/behavior-changes-17)).
- At target 37, an RFCOMM `BluetoothSocket` `read()` returns -1 when the socket closes ([Android 17 behaviour changes](https://developer.android.com/about/versions/17/behavior-changes-17)).
- At target 37, local network access needs the `ACCESS_LOCAL_NETWORK` runtime permission ([Android 17 behaviour changes](https://developer.android.com/about/versions/17/behavior-changes-17)).

Concerns:
- Bluetooth ESC/POS printers use RFCOMM, so the target 37 change reaches the print code. Read loops that rely only on an IOException must change.
- On tablets of 600dp or wider, a fixed-landscape cashier layout is not honoured at target 36 or 37.
- The local network permission may matter for any LAN printer or LAN sync. That link was not researched.

Assessment: Build edge-to-edge and `BackHandler`-based back from day one and make layouts adaptive instead of orientation-locked. Handle the RFCOMM change when raising targetSdk to 37.

Alternatives: none.

## Changed since the earlier project research

- The earlier research said Compose Multiplatform 1.13.0 (1 December 2026) is stable on desktop and Android and depends on WindowManager 1.5.1 and Material3 1.5.0. Now: the GitHub releases page marks 1.13.0 as Latest, dated 01 Dec with no pre-release label, and its migration notes mention Kotlin 2.4.20. Material3 1.5.0 and WindowManager 1.5.1 are visible only in the 1.13.0-rc01 table and not in the final 1.13.0 notes ([Compose Multiplatform releases](https://github.com/JetBrains/compose-multiplatform/releases)). The Android-side versions still agree, since androidx.window is 1.5.1 and material3 is 1.5.0 ([Material 3 releases](https://developer.android.com/jetpack/androidx/releases/compose-material3)). The Android apps are plain Kotlin with Jetpack Compose. The stack of the Windows and Linux cashier is not decided, so this note is not closed for that app. On 11 December 2026 the owner chose GPUI, a Rust UI framework, for that cashier, so the note is closed.
- The earlier research said Capacitor 9 uses AGP 9.4.1, Gradle 9.8.2, compileSdk and targetSdk 37, minSdk 26 and R8 on by default. Now: AGP 9.5.3 is the latest stable, so 9.4.1 is no longer the newest ([AGP release page](https://developer.android.com/build/releases/gradle-plugin)). Gradle 9.9.4 is current ([Gradle services](https://services.gradle.org/versions/current)). Capacitor's own pins are not established here, so the old claim is not shown to be wrong. A WebView wrapper is closed by the owner's decision of 11 December 2026.
- The earlier research said AGP 9 brings its own Kotlin Gradle plugin, that a duplicate `kotlin-android` plugin breaks the build, and that Capacitor pages disagree on the Kotlin version. Now: Kotlin 2.5.0 says direct AGP integration is deprecated and users of `kotlin-android` should move to AGP 9 built-in Kotlin ([Kotlin 2.5.0](https://kotlinlang.org/docs/whatsnew25.html)). The Kotlin version disagreement between Capacitor pages is not established.
- The earlier research said Tauri 2.12 moves its Android template to Gradle 9, Kotlin 2 and target SDK 37. Now: Tauri's pins are not established. API 37 exists as Android 17 ([uses-sdk element](https://developer.android.com/guide/topics/manifest/uses-sdk-element)) and is above the Play minimum of 36 ([Play target API page](https://developer.android.com/google/play/requirements/target-sdk)). Tauri's web-view approach is closed by the owner's decision of 11 December 2026.
- The earlier research said Macrobenchmark's minimum Android API, and whether it runs on Sunmi Android 11 builds, was not verified. Now: the Compose UI notes say androidx.benchmark has minSdk 24 ([Compose UI releases](https://developer.android.com/jetpack/androidx/releases/compose-ui)). Behaviour on Sunmi OS builds is still untested.

## Not established

- The release date of AGP 9.5.3. The release page lists it without a date.
- Whether Gradle 9.9.x works with Kotlin 2.5.0 beyond the statement that newer Gradle is allowed with possible warnings. The exact hour of the Gradle 9.9.4 release differs between sources.
- Whether KSP 2.3.15 is tested with Kotlin 2.5.0. Only the lower bound Kotlin Gradle plugin 2.2.10 is stated.
- The August 2027 Play target API 37 deadline. Only press reporting gives it, the official Google pages checked do not mention it, and the exact day is not published.
- The Android 17 stable release date. The Android 17 setup page still shows a Preview SDK label and an old Android Studio name, so it looks stale. Google's platform pages still list Android 16 as newest.
- What minSdk 29 versus 26 changes for Compose and Material 3. Their own minSdk values are not established.
- The latest versions of the Baseline Profile Gradle plugin and profileinstaller. Only their minimum recommended versions were checked.
- Compose guidance for 3 GB or low-RAM devices. None was found. Published benchmarks use a Pixel 6, and no benchmarks on Advan or Sunmi class hardware were found.
- Whether the Material 3 adaptive 1.4.0 alpha line and Navigation 3 1.3.0 alpha contain changes that matter. Their notes are not covered here.
- Whether the apps ship through Google Play or through the Sunmi and iMin stores. This decides whether the Play target rules and install-time baseline profile delivery apply.
- How Sunmi OS and iMin builds behave at targetSdk 36 or 37 for the large-screen and back rules.
