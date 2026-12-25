# Android stack, checked on 11 December 2026

This file records the stack of the two Android apps: the cashier app for tablets and all-in-one point-of-sale devices, and the read-only owner app for phones. The owner decided on 11 December 2026 that both apps are written in Kotlin with Jetpack Compose, with no WebView. The owner decided on 18 December 2026 that the UI follows the Lumio Design System. The versions below were looked up on 11 December 2026. Items marked "not verified", "not checked" or "not shown" were not confirmed. The gaps are listed under [Not established](#not-established).

The stack of the API was fixed by the owner on 10 December 2026. A few backend choices, such as the live dashboard transport, are still working defaults that the owner has not confirmed. The API is written in Rust. This file names axum (its web framework), Caddy (the server in front of it, which renews its certificates) and utoipa (the library that generates its OpenAPI document). SSE means server-sent events, the one-way live stream the API offers to the owner app. What the apps need from the API is listed after the layer notes. The questions that hold back a pick are in [open-questions.md](open-questions.md), and the status lines name them by ID.

A sentence marked "assessment" is a judgement, not a sourced fact. Nothing here was measured on a device.

## How to read a pick

Every layer has a status. When the parts of a layer differ, the Status bullet names the status of each part.

- **Fixed.** Set by a decision of the owner or the design owner, with its date. A requirement that the platform, Google Play or a Fixed pick forces is called a constraint in the Status bullet. It is not a decision.
- **Default.** The recommended pick. The Android developer may change it and states the reason in the pull request.
- **Open.** Waits on a question in [open-questions.md](open-questions.md). The pick shown is the recommendation until that question is answered. Do not build feature code on an Open layer before then (see [CONTRIBUTING.md](../CONTRIBUTING.md#docs)), and ask the person who decides it.

## The stack at a glance

| # | Layer | Pick in a few words | Version checked | Status |
|---|---|---|---|---|
| 1 | Language and build toolchain | Kotlin on AGP 9 built-in Kotlin, JDK 25, KSP, R8 | Kotlin 2.5.0 (2026-12-02), AGP 9.4.1 (9.5.3 is current), Gradle 9.9.4, KSP 2.3.16 (2026-12-16), JDK 25 | Fixed for Kotlin. AGP 9 and the JDK 17 floor are constraints. R8, exact versions and JDK Default (chosen), KSP and catalogue Default (D1) |
| 2 | SDK levels and device floor | compileSdk 37.1, targetSdk 37, 16 KB check, minSdk 28 until O2, 3 GB, arm64-v8a | API levels 28 / 37.1 / 37 (platform levels, not library versions) | Open (O2), compileSdk and the 16 KB check are constraints, targetSdk Default |
| 3 | UI toolkit | Jetpack Compose through the BOM, wrapped Material 3 | Compose BOM 2026.12.00 (ui, foundation, runtime, animation 1.13.1, material3 1.5.0) | Fixed, component base Default (chosen) |
| 4 | Design system implementation | Lumio Design System: tokens generated from Figma, Plus Jakarta Sans, Phosphor icons | Lumio Design System 0.1 (2026-12-19), Plus Jakarta Sans 2.071, Material 3 1.5.0, Roborazzi 1.81.0 | Fixed, component base Default (chosen), theme internals Default (D1) |
| 5 | Navigation and adaptive layout | Navigation 3, window size classes, no orientation lock | navigation3 1.2.2 (2026-11-18), material3-adaptive 1.3.0, androidx.window 1.5.1 | Navigation 3 Default (chosen), rest Default (D1) |
| 6 | App architecture and state | Layered, local database as source of truth, five coarse modules | Lifecycle 2.11.1 (2026-11-18), kotlinx-coroutines 1.11.0 (2026-05-07 or 2026-05-08) | The database as source of truth is a constraint of the offline-first decision. Modules and folders Default (chosen), rest Default |
| 7 | Sync contract | Custom operation log: client ids, per-device sequence, ack before delete, server quarantine | not a versioned component | Fixed for the custom operation log, contract details Default |
| 8 | Dependency injection | Hilt with KSP | Dagger/Hilt 2.61 (2026-12-02), androidx.hilt 1.4.0 (2026-07-01) | Default (chosen) |
| 9 | Local database | Room 3 with the bundled SQLite driver and FTS5 | Room 3.0.3 (2026-09-09), androidx.sqlite 2.7.1 (2026-09-09), Paging 3.5.3 (2026-10-12), sqlcipher-android 4.21.0 (2026-12-01) if chosen | Room line Default (D2), driver, encryption and FTS5 search Open (O14) |
| 10 | Settings and key-value storage | Preferences DataStore for small settings | DataStore 1.3.0 (2026-10-21) | Default |
| 11 | Background work and sync scheduling | One unique WorkManager drainer | WorkManager 2.12.0 (2026-09-23), androidx.hilt hilt-work 1.4.0 | Default |
| 12 | Networking and serialisation | Ktor client on OkHttp, kotlinx.serialization, cleartext off | Ktor 3.6.3 (2026-12-16), kotlinx-serialization-json 1.13.0 (2026-11-11), OkHttp 5.5.1 (2026-10-22) through Ktor | Libraries Default (chosen), cleartext off Default |
| 13 | API client generation from the OpenAPI document | Generated models, thin hand-written Ktor client | Fabrikt 30.0.0 (Maven 2026-12-09, GitHub 2026-12-08), OpenAPI Generator 7.28.0 (2026-11-26) | Default (D3) |
| 14 | Live updates for the owner app | A streaming GET with Ktor while the dashboard is on screen | Ktor 3.6.3 (2026-12-16) | Default |
| 15 | Token storage and device key | Android Keystore signing key and wrapping key | platform API (no library), optional Tink 1.24.0 | Default |
| 16 | Staff PIN and the 7-day offline lock | Profile pick and 6-digit PIN, device checks server-made PIN verifiers, lock on powered-on time | platform APIs (PBKDF2WithHmacSHA256 since API 26, elapsedRealtime) | PIN rules and 7-day limit Fixed, lock threshold Open (T6), time rule Open (O13) |
| 17 | Kiosk and shift operation | Screen pinning, lock task only on managed devices | platform APIs | Open (O19) |
| 18 | Localisation, money and time | Indonesian strings, Long rupiah, outlet time zone | platform APIs (java.time) | UI language and tax rule Fixed, cash rounding pending O15, rest Default |
| 19 | Images and product photos | Coil 3 with sized caches and offline thumbnails in app storage | Coil 3.7.0 (2026-12-08) | Default (D1) |
| 20 | Receipt printing | One Printer interface, Sunmi and ESC/POS drivers, iMin if O2 adds it | com.sunmi:printerx 1.0.20 (2026-06-24), com.sunmi:printerlibrary 1.0.24 (2025-05-06), com.github.iminsoftware:IminPrinterLibrary V2.0.0.18 and V1.0.0.15 (dates not shown) | Default, vendor drivers Open (O2) |
| 21 | Barcode scanning | Keyboard wedge, vendor broadcasts, then CameraX with ML Kit | CameraX 1.7.0 (2026-11-18), ML Kit barcode-scanning 17.3.0 (Maven 2024-08-07) | Default, vendor broadcasts Open (O2) |
| 22 | Testing | JUnit 4, fakes, Robolectric, Roborazzi, Macrobenchmark, Kover | JUnit 4.13.2, kotlinx-coroutines-test 1.11.0, MockK 1.14.13, Turbine 1.2.1, Robolectric 4.18.1, Compose ui-test-junit4 1.13.1, AndroidX Test runner 1.7.0, ext.junit 1.3.0, espresso 3.7.0, Roborazzi 1.81.0, benchmark-macro-junit4 1.5.0, profileinstaller 1.4.1 minimum (latest not checked), Kover 0.9.11 | Default (D1) |
| 23 | Static analysis and formatting | Android Lint, Spotless with ktfmt, no detekt | AGP 9.4.1 lint, Spotless 8.12.0 (Gradle plugin repository 2026-11-21), ktfmt 0.64 (2026-06-24), ktlint not verified (1.8.0, Maven 2025-12-15, or 2.0.0, GitHub 2026-12-07, confirm before use), detekt 1.23.8 stable, 2.0.0-alpha.7 pre-release | Default (D1) |
| 24 | Continuous integration | GitHub Actions, R8 release build with 16 KB check | gradle/actions setup-gradle v6.5.0 (2026-12-11), android-emulator-runner v2.38.0 (alternative) | Default (chosen), the 16 KB check is a constraint, release files and signing Open (O8) |
| 25 | Crash reporting and logging | Sentry Android 8.x, small logging facade | Sentry Android 8.68.0 (2026-12-10) | Open (O20) |
| 26 | Distribution and updates | Play for the owner app, Play plus one fallback for the cashier | Play in-app updates com.google.android.play:app-update 2.1.0 (Maven 2023-05-22) | Open (O8), no prices or purchase links Fixed, developer verification a constraint |
| 27 | Code shared with the Windows and Linux cashier | Contracts and test vectors only | not a versioned component | Default |
| 28 | Push alerts for the owner app | Firebase Cloud Messaging, owner app only | not checked | Default |
| 29 | Owner sign-in | Email and password, Sign in with Google through Credential Manager | androidx.credentials 1.6.0 (2026-04-08), googleid 1.2.1 (Google Maven 2026-09-16) | Default |

## Layer notes

### 1. Language and build toolchain

- **Status.** Fixed for Kotlin, decided by the owner on 11 December 2026. AGP 9 with built-in Kotlin support, JDK 17 as the minimum that AGP 9.5, Kotlin 2.5 and Hilt need (this project builds with JDK 25) and the Compose compiler plugin on the Kotlin version ref are constraints, which the platform forces. Default for R8 on release builds, because only R8-built artefacts count as tested. Default, chosen by the Android developer on 11 December 2026, for the latest stable releases: JDK 25 on every machine, Java 25 source and target, and the exact Kotlin, AGP and Gradle wrapper versions. Default (D1) for KSP instead of kapt, the KSP version and one version catalogue.
- **Pick.** Kotlin with AGP 9 built-in Kotlin support (no kotlin-android plugin), JDK 25 (the latest LTS) on every machine and in CI as the Gradle daemon JVM, Java 25 source and target, KSP (no kapt), Compose compiler plugin on the same Kotlin version ref, one gradle/libs.versions.toml, R8 on from the first release build. Versions: Kotlin 2.5.0, AGP 9.4.1, Gradle wrapper 9.9.4, KSP 2.3.16.
- **Version.** Kotlin 2.5.0 (2026-12-02), AGP 9.4.1 (9.5.3 is current, date not shown), Gradle 9.9.4 (current), KSP 2.3.16 (2026-12-16), JDK 25 (the latest LTS. JDK 27 is the latest feature release and is not LTS)
- **Maturity.** stable. Kotlin 2.5.0 was 9 days old on 11 December 2026.
- **Why.** Compose 1.12+ requires AGP 9, Kotlin 2.5.0 deprecates the old kotlin-android integration, and JDK 17 is the floor for AGP 9.5, Kotlin 2.5 and Hilt. Room 3 and Dagger need KSP. Kotlin 2.5.0 is fully compatible with Gradle 8.14 through 9.8.1. Newer Gradle is allowed but may give deprecation warnings. The first build on Gradle 9.9.4 (assembleDebug, assembleRelease, lint and test with `--warning-mode=all`) printed one deprecation from AGP 9.4.1 (`Configuration.setVisible`, removed in Gradle 11) on 11 December 2026. AGP stays on 9.4.1 because Android Studio Rabbit 1 (2026.2.1) supports AGP up to 9.4, and AGP 9.5 needs Rabbit 2 (2026.2.2) or later. Move to the current AGP once every machine runs Rabbit 2 or later. OSV listed no advisory for any library version in that build.
- **Risk.** Hilt, androidx.hilt, Coil 3.7.0 (built with Kotlin 2.5.0, minimum language 2.3) and the Compose BOM all couple to this toolchain, so upgrades move as a set. R8 can strip reflection used by printer SDKs, so only R8-built artefacts count as tested.
- **Alternative.** Kotlin 2.4.21 if KSP or a library lags behind 2.5.0
- **Sources.** <https://kotlinlang.org/docs/whatsnew25.html>, <https://api.adoptium.net/v3/info/available_releases>, <https://developer.android.com/studio/releases>, <https://osv.dev>, <https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-stdlib/maven-metadata.xml>, <https://developer.android.com/build/releases/gradle-plugin>, <https://developer.android.com/build/releases/about-agp>, <https://services.gradle.org/versions/current>, <https://api.github.com/repos/google/ksp/releases?per_page=5>, <https://docs.gradle.org/current/userguide/version_catalogs.html>, <https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler>, <https://developer.android.com/topic/performance/app-optimization/enable-app-optimization>

### 2. SDK levels and device floor

- **Status.** Open (O2) for minSdk, the RAM floor and the ABI set. All three wait on O2 in [open-questions.md](open-questions.md). compileSdk 37.1, which Compose 1.13 forces, and the 16 KB alignment check, because Play blocks misaligned updates from 1 February 2027, are constraints. Default for targetSdk 37, chosen by the Android developer on 11 December 2026. The build uses minSdk 28 from the project template until the owner answers O2.
- **Pick.** compileSdk 37.1 (forced by Compose 1.13), targetSdk 37 from the first build, a CI check that every native .so is 16 KB aligned. minSdk, RAM floor and ABI set are three owner decisions, all inside O2, which is open. Proposed default if the owner accepts the excluded devices: minSdk 29, 3 GB RAM, arm64-v8a only (plus x86_64 for emulators).
- **Version.** API levels 28 / 37.1 / 37 (platform levels, not library versions)
- **Maturity.** stable platform levels. Android 17 (API 37) is a stable platform: the SDK platform android-37.0 carries no preview codename (SDK Manager, checked 11 December 2026).
- **Why.** Google Play has required target 36 for new apps and updates since 31 August 2026. The Android developer chose target 37 to start on the newest stable platform. No minSdk above 24 was found in the pages read (Room 3 and sqlite 23, WorkManager 24, Coil 24, CameraX 23). The minSdk of Navigation 3 is 24 (manifest of the 1.2.2 AAR, checked on 24 December 2026). Compose and Material 3 minSdk were not established, and several libraries (Hilt, Ktor) were not checked for minSdk, so 29 is a product floor. API 28 and higher get Play install-time and Cloud baseline profiles, while 26 and 27 rely on profileinstaller at first run. A Kotlin-only app has no ABI, and Play requires 64-bit code when native code ships, not the absence of 32-bit code, so arm64-only is a choice.
- **Risk.** The floor excludes named devices. Sunmi's own V2s Plus page gives 2 GB RAM (seller listings claim 3 GB, possibly another SKU), and the iMin Swift 2 is 32-bit with 2 GB, so an arm64-only build cannot install on it. Adding armeabi-v7a means every native library must ship armv7. SQLCipher does, and the others were not checked. The Sunmi V2s family is discontinued. Target 37 changes RFCOMM read() at socket close, ends the orientation opt-out on sw600dp screens and needs ACCESS_LOCAL_NETWORK. A target 37 requirement by August 2027 is reported only by press. From 1 February 2027 Play blocks updates whose native libraries are not 16 KB aligned. iMin's printer SDK covers Android 11 and below or 13 and above, not 12.
- **Alternative.** minSdk 26 (adds Android 8 and 9 devices), arm64-v8a plus armeabi-v7a, or a 2 GB RAM floor
- **Sources.** <https://developer.android.com/guide/topics/manifest/uses-sdk-element>, <https://developer.android.com/blog/posts/jetpack-compose-november-2026-release>, <https://developer.android.com/google/play/requirements/target-sdk>, <https://9to5google.com/2026/11/18/android-foldable-apps-google-play/>, <https://developer.android.com/google/play/requirements/64-bit>, <https://developer.android.com/guide/practices/page-sizes>, <https://developer.android.com/topic/performance/baselineprofiles/overview>, <https://developer.android.com/about/versions/17/behavior-changes-17>, <http://www.sunmi.com/en/v2s-plus/>, <https://www.imin.com/product/swift-2/>, <https://oss-sg.imin.sg/docs/en/Printer.html>

### 3. UI toolkit

- **Status.** Fixed. The owner decided on Jetpack Compose on 11 December 2026. Default, chosen by the Android developer on 24 December 2026, for Material 3 as the wrapped component base. The accessibility baseline is Default.
- **Pick.** Jetpack Compose through the BOM, Material 3 as the wrapped component base, edge-to-edge from day one, BackHandler or PredictiveBackHandler for back, strong skipping at its default, the lazy-layout rules (stable keys, contentType, cache window). Accessibility baseline (assessment): 48 dp touch targets, semantics on custom components, layouts checked at large font scale.
- **Version.** Compose BOM 2026.12.00 (ui, foundation, runtime, animation 1.13.1, material3 1.5.0)
- **Maturity.** stable
- **Why.** Google's UI development is Compose-first and Compose Material 2 is deprecated. The owner chose Compose on 11 December 2026.
- **Risk.** Google's 1.13 benchmarks ran on a Pixel 6 with R8 and baseline profiles, not on 3 GB tablets, so smoothness on the floor devices is unproven. The BOM drags compileSdk and AGP with it, so update it every month or two instead of in big jumps.
- **Alternative.** Android Views. There is no reason to choose them for new code (assessment).
- **Sources.** <https://dl.google.com/android/maven2/androidx/compose/compose-bom/2026.12.00/compose-bom-2026.12.00.pom>, <https://developer.android.com/jetpack/androidx/releases/compose>, <https://developer.android.com/blog/posts/jetpack-compose-november-2026-release>, <https://developer.android.com/develop/ui/compose/performance/bestpractices>, <https://developer.android.com/develop/ui/compose/performance/stability/strongskipping>, <https://developer.android.com/develop/ui/compose/system/system-bars>, decided by the owner on 11 December 2026

### 4. Design system implementation

- **Status.** Fixed for the Lumio Design System, decided by the owner on 18 December 2026. Fixed for the type scale, the icon set and light mode only, decided by the design owner on 19 December 2026. Default (D1) for the theme internals. Default, chosen by the Android developer on 24 December 2026, for the wrapped Material 3 base: the look follows the Figma library, Figma wins where the two differ, and every color, size and text style comes from the Lumio tokens. Where the design system lives is in [design-system.md](design-system.md).
- **Pick.** The Lumio tokens as `LumioTokens.kt`, generated from the Figma variables. The Lumio text styles as the type scale, in Plus Jakarta Sans (OFL) bundled in res/font. Elevation drawn with `Modifier.dropShadow`. Phosphor icons (MIT) as vector drawables, Regular style, with Fill for the active navigation destination. A core-designsystem module with `LumioTheme` setting every ColorScheme role, Typography style and Shapes slot from the Lumio tokens, the tokens read directly as plain objects because the apps have one light theme, wrapped Material 3 components with explicit shape, colours and text style, a few custom components, a contrast table asserted in a unit test, and a Roborazzi gallery (light, large font scale and photo states).
- **Version.** Lumio Design System 0.1 (2026-12-19), Plus Jakarta Sans 2.071, Material 3 1.5.0, Roborazzi 1.81.0. The Phosphor version was not checked.
- **Maturity.** The Lumio Design System is version 0.1 and work in progress. The Compose theme pattern is documented and stable.
- **Why.** Every Lumio app has one visual style. Generated tokens keep the names and values in the code the same as in Figma. Bundled fonts work offline and on devices without Google Play services.
- **Risk.** The "No outside libraries" rule in the library (Get Started) still allows only the Phosphor icons from outside, and the design owner has not confirmed Material 3 in it. The components have not been tested on a real app screen, so sizes and variants may still change. Unmapped colour roles, default shapes and tonal elevation leak Material looks unless wrapped (assessment). `Modifier.dropShadow` matched the Figma shadows on an emulator with API 37 and was not tested on the minSdk (O2).
- **Alternative.** Fully custom foundation-only components.
- **Sources.** <https://www.figma.com/design/1uZvrveIPF9qCKn9s6m3pY/Lumio-Design-System>, <https://kerkom.youtrack.cloud/articles/LUM-A-31>, <https://github.com/tokotype/PlusJakartaSans/tree/18d1cd2f7ea10481919d2f05c1f7064b7307fc26>, <https://developer.android.com/develop/ui/compose/designsystems/custom>, <https://developer.android.com/develop/ui/compose/designsystems/anatomy>, <https://repo1.maven.org/maven2/io/github/takahirom/roborazzi/roborazzi/maven-metadata.xml>, decided by the owner on 18 December 2026 and by the design owner on 19 December 2026

### 5. Navigation and adaptive layout

- **Status.** Default for Navigation 3, chosen by the Android developer on 24 December 2026. Default (D1) for the rest.
- **Pick.** Navigation 3 with an app-owned back stack. Window size classes from currentWindowAdaptiveInfo(supportLargeAndXLargeWidth = true) for the 8-inch tablet versus the handheld and phone. A compact-width cashier layout for handhelds. material3-adaptive list-detail scenes only where needed. No orientation lock. The owner app has one back stack for the signed-out part and one for each tab of the signed-in part. They end with their part, so the screens of one session never come back in the next.
- **Version.** navigation3 1.2.2 (2026-11-18), material3-adaptive 1.3.0, androidx.window 1.5.1
- **Maturity.** stable
- **Why.** Navigation 3 is stable and Compose-first, and a back stack as plain state suits PIN lock and offline-lock screens. At target 36 and higher the system ignores orientation limits on sw600dp screens, so layouts must adapt.
- **Risk.** Fewer tutorials and answers than Navigation Compose. The material3-adaptive 1.3.0 release date is not settled: 12 August 2026, or 7 October 2026, which is the page's latest-update date. The version number is the same in both. Size classes follow the window, so test split screen.
- **Alternative.** Navigation Compose 2.10.2. The androidx.navigation release page carries a maintenance-mode caution, but it does not name navigation-compose or mention Navigation 3.
- **Sources.** <https://developer.android.com/jetpack/androidx/releases/navigation3>, <https://developer.android.com/jetpack/androidx/releases/navigation>, <https://developer.android.com/jetpack/androidx/releases/compose-material3-adaptive>, <https://developer.android.com/develop/ui/compose/layouts/adaptive/use-window-size-classes>, <https://developer.android.com/jetpack/androidx/releases/window>, <https://developer.android.com/about/versions/17/behavior-changes-17>

### 6. App architecture and state

- **Status.** The local database as the source of truth is a constraint. It only follows from the offline-first cashier decided by the owner on 10 December 2026. Default for the layered architecture and the open cart as a draft order row. Default, chosen by the Android developer on 23 December 2026, for the modules and the folder layout.
- **Pick.** Google's layered architecture with the local database as the source of truth, unidirectional data flow, ViewModel state holders, a thin domain layer for sale, tender and lock rules, and the open cart as a draft order row written on every change (SavedStateHandle keeps only its id and route). Coarse modules: app-cashier, app-owner, core-designsystem, core-model, core-network. What each one holds, the folders inside an app and the import rules are in [architecture.md](architecture.md).
- **Version.** Lifecycle 2.11.1 (2026-11-18), kotlinx-coroutines 1.11.0 (2026-05-07 or 2026-05-08)
- **Maturity.** stable
- **Why.** Google names the database as the source of truth for offline-first apps and lists coroutines, flows, state holders and DI. Saved state holds only small data and is written when the Activity stops, so a cart in saved state could be lost. Two apps sharing the API client, the models and the design code justify coarse modules, not per-feature ones.
- **Risk.** The UI-state page that recommends StateFlow was not opened. Google gives no pattern for the outbox or the 7-day lock. That is project design. No Kotlin code is shared with the desktop cashier, so the modules need not avoid Android-only APIs for that reason (assessment).
- **Alternative.** MVI libraries (not researched)
- **Sources.** <https://developer.android.com/topic/architecture>, <https://developer.android.com/topic/modularization>, <https://developer.android.com/jetpack/androidx/releases/lifecycle>, <https://developer.android.com/topic/libraries/architecture/saving-states>, <https://repo1.maven.org/maven2/org/jetbrains/kotlinx/kotlinx-coroutines-core/maven-metadata.xml>

### 7. Sync contract

- **Status.** Fixed for the approach: the cashier syncs through a custom operation log built in the Rust API on the current VM, not PowerSync, decided by the owner on 11 December 2026. Default for the contract details below, which the Android developer agrees with the backend.
- **Pick.** A client-generated id on every sale and op so retries are idempotent. A per-device sequence and per-device receipt numbering. A row leaves the outbox only after the server acknowledges it. Permanent errors are quarantined on the server, which advances the sequence and alerts, never dropping a sale. Defined behaviour for unsynced sales when a device is revoked or the tenant goes read-only (push allowed, selling blocked). A refresh-token grace window agreed with the backend for a lost refresh response (assessment). The locked till still syncs and unlocks after one successful contact.
- **Version.** not a versioned component
- **Maturity.** not a versioned component
- **Why.** The earlier project research requires one sequential drainer for firm ordering and a quarantine path because a sale is a fact that already happened. Odoo upserts whole orders by client-generated UUID. A strict refresh-token reuse check after a lost response could revoke a till holding a week of sales (assessment).
- **Risk.** The exact contract depends on the backend's op-version rules. None of it is tested yet. Assessment: the research names conditions for looking at the approach again, such as shared open bills in phase 2.
- **Alternative.** PowerSync, which the owner decided against on 11 December 2026.
- **Sources.** [research/local-data-and-sync.md](research/local-data-and-sync.md), the stack of the API, fixed on 10 December 2026, decided by the owner on 11 December 2026

### 8. Dependency injection

- **Status.** Default, chosen by the Android developer on 23 December 2026
- **Pick.** Hilt with KSP, plus androidx.hilt for hiltViewModel in Compose (hilt-lifecycle-viewmodel-compose) and HiltWorker (hilt-work)
- **Version.** Dagger/Hilt 2.61 (2026-12-02), androidx.hilt 1.4.0 (2026-07-01)
- **Maturity.** stable. Dagger KSP has been stable since 2.60 with KSP 2.3.9+.
- **Why.** Google's recommended DI for Android with compile-time graph checks, so a missing binding fails the build instead of a till that has been offline for days.
- **Risk.** Hilt can lag behind Kotlin: 2.61 reads the metadata of Kotlin up to 2.4, so `app-owner` raises `kotlin-metadata-jvm` to the Kotlin version for the annotation processor ([dagger#5415](https://github.com/google/dagger/issues/5415)). The Hilt Gradle plugin needs AGP 9.0+ (since 2.59.1) and androidx.hilt 1.4 needs AGP 9.2+ with Compose, so versions move together. 2.61 rejects private Kotlin classes in validation. Build time cost on one developer's machine. No APK size or memory comparison with Koin was found in the pages read.
- **Alternative.** Koin 4.2.2 (runtime DI, simpler) or manual DI
- **Sources.** <https://api.github.com/repos/google/dagger/releases?per_page=5>, <https://dagger.dev/dev-guide/ksp.html>, <https://developer.android.com/training/dependency-injection/hilt-android>, <https://developer.android.com/jetpack/androidx/releases/hilt>, <https://api.github.com/repos/InsertKoinIO/koin/releases?per_page=6>

### 9. Local database

- **Status.** Default (D2) for Room 3.0.3, with Room 2.8.5 as the fallback, because the owner chose the custom operation log on 11 December 2026. Open (O14 in [open-questions.md](open-questions.md)) for the SQLite driver, FTS5 search and encryption beyond file-based encryption, because SQLCipher would replace the bundled driver.
- **Pick.** Room 3 with BundledSQLiteDriver: catalogue, carts, sales and the outbox in one database, the outbox row written in the same transaction as the sale, FTS5 (@Fts5, unicode61 or trigram) for product search, room3-paging with Paging 3 for sales history. Migrations (assessment): exported schemas in the repo, a migration test for every version step, destructive fallback disabled in release builds, outbox tables only changed additively, and an upgrade never drops unsynced rows. SQLCipher for Android through its Room 3 SQLCipherDriver only if the owner chooses encryption beyond file-based encryption (O14).
- **Version.** Room 3.0.3 (2026-09-09), androidx.sqlite 2.7.1 (2026-09-09), Paging 3.5.3 (2026-10-12), sqlcipher-android 4.21.0 (2026-12-01) if chosen
- **Maturity.** stable. Room 3.0.0 has been stable since 2026-07-01.
- **Why.** First-party, KSP and coroutines, FTS5 documented with the bundled driver, and one SQLite version on all devices (platform SQLite ranges from 3.22 on Android 10 to 3.50, and OEMs may differ). SQLCipher's README documents Room 3 integration. A device can hold 7 days of sales that exist nowhere else and the iMin store can force upgrades, so a bad migration would lose data.
- **Risk.** Room 3.0.x is young and patches 3.0.2 and 3.0.3 fixed transaction bugs that the sale write depends on, so spike the sale path and the outbox early. Room's KMP guide pins the alpha 3.1.0-alpha04, do not copy it. FTS5 sync triggers are dropped during migrations and recreated after. The bundled driver and SQLCipher are native, so 16 KB alignment and APK size must be checked. FTS5 in a SQLCipher build is not documented.
- **Alternative.** Room 2.8.5 if the Room 3 spike fails. SQLDelight 2.4.1.
- **Sources.** <https://developer.android.com/jetpack/androidx/releases/room3>, <https://developer.android.com/kotlin/multiplatform/room>, <https://developer.android.com/jetpack/androidx/releases/sqlite>, <https://developer.android.com/reference/kotlin/androidx/sqlite/driver/bundled/BundledSQLiteDriver>, <https://developer.android.com/reference/kotlin/androidx/room3/Fts5>, <https://developer.android.com/reference/android/database/sqlite/package-summary>, <https://developer.android.com/jetpack/androidx/releases/paging>, <https://raw.githubusercontent.com/sqlcipher/sqlcipher-android/master/README.md>, <https://repo1.maven.org/maven2/net/zetetic/sqlcipher-android/maven-metadata.xml>, [research/local-data-and-sync.md](research/local-data-and-sync.md)

### 10. Settings and key-value storage

- **Status.** Default
- **Pick.** Preferences DataStore for small device settings (outlet, selected printer, UI preferences). Nothing that must commit with a sale goes here. Secrets go to the Keystore-wrapped store, not here.
- **Version.** DataStore 1.3.0 (2026-10-21)
- **Maturity.** stable
- **Why.** Survives process death and fits small settings. 1.3.0 adds datastore-tink for encryption if a setting is sensitive.
- **Risk.** No source supports DataStore as an outbox for thousands of sales. The lock anchors must commit with sync results. Both therefore belong in the database (assessment).
- **Alternative.** A settings table in the Room database (one store, one transaction scope)
- **Sources.** <https://developer.android.com/jetpack/androidx/releases/datastore>, <https://developer.android.com/topic/libraries/architecture/saving-states>

### 11. Background work and sync scheduling

- **Status.** Default. The owner chose the custom operation log on 11 December 2026, so this drainer owns the outbox.
- **Pick.** Exactly one drainer owns the outbox: a unique WorkManager one-time job (network constraint, exponential backoff) drains sequentially. Policy (assessment): APPEND_OR_REPLACE, or KEEP with the worker checking the outbox again before it returns success. The in-app loop while the cashier screen is open, ConnectivityManager callbacks and API results only enqueue or expedite that job. They never drain in parallel. No long-lived dataSync foreground service.
- **Version.** WorkManager 2.12.0 (2026-09-23), androidx.hilt hilt-work 1.4.0
- **Maturity.** stable
- **Why.** The earlier project research requires a single sequential drainer for ordering. WorkManager's 15-minute periodic minimum is too coarse, so each sale schedules one-time work. A plugged-in counter tablet is outside Doze and bucket limits while charging. dataSync foreground services are capped at 6 hours in 24 and cannot start from BOOT_COMPLETED at target 15+.
- **Risk.** Battery handhelds (Sunmi class) can enter Doze, where WorkManager does not run. Android 13+ moves apps unused for 8 days into the restricted bucket, even while charging. Android 16 applies job quotas to jobs started with a foreground service. Expedited work on Android 10 and 11 needs getForegroundInfo or it can crash. WorkManager's per-run time limit for a 7-day backlog was not read. A network callback says a network exists, not that the API answers. With plain APPEND, new work fails when an earlier job in the chain failed or was cancelled (assessment). With plain KEEP, a sale saved after a running job's last empty-outbox check waits for the next trigger (assessment).
- **Alternative.** A shared lock if both an in-app loop and a worker must drain. User-initiated data transfer jobs (named by Android, not researched).
- **Sources.** <https://developer.android.com/jetpack/androidx/releases/work>, <https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work>, <https://developer.android.com/training/monitoring-device-state/doze-standby>, <https://developer.android.com/topic/performance/appstandby>, <https://developer.android.com/develop/background-work/services/fgs/timeout>, <https://developer.android.com/develop/background-work/services/fgs/service-types>, <https://developer.android.com/about/versions/16/behavior-changes-all>, <https://developer.android.com/training/monitoring-device-state/connectivity-status-type>, [research/local-data-and-sync.md](research/local-data-and-sync.md)

### 12. Networking and serialisation

- **Status.** Default, chosen by the Android developer on 23 December 2026, for Ktor with the OkHttp engine and kotlinx.serialization. Default for the Network Security Configuration with cleartext off, the platform default from Android 9 (API 28). Default for the pinning policy: no leaf-certificate pinning, and either CA or intermediate SPKI pins with spare pins or no pinning, agreed with the backend.
- **Pick.** Ktor client with the OkHttp engine. `core-network` calls kotlinx.serialization itself, without Ktor's content negotiation, which throws on a malformed `Content-Type` header. Network Security Configuration with cleartext off. No leaf-certificate pinning. Pin the CA or intermediate SPKI with spare pins, or do not pin.
- **Version.** Ktor 3.6.3 (2026-12-16), kotlinx-serialization-json 1.13.0 (2026-11-11), OkHttp 5.5.1 (2026-10-22), which ktor-client-okhttp 3.6.3 pulls in
- **Maturity.** stable
- **Why.** Coroutine-native and active security backports. The OkHttp engine supports HTTP/2 and WebSockets and shares OkHttp's security fixes. Ktor's Android engine lacks HTTP/2 and WebSockets. CIO is listed for Android but was not compared. Skip Ktor 3.6.1 and 3.6.2 (a crash at app start on Android, KTOR-10160, fixed in 3.6.3) and kotlinx.serialization 1.12.0 (exception-propagation change reverted in 1.13.0).
- **Risk.** Ktor adds a layer over OkHttp. A device offline for 7 days could miss a pin rotation, so pins need spares or no pinning.
- **Alternative.** Retrofit 3.0.0 over OkHttp 5.5.1 (no release since 2025-05-15)
- **Sources.** <https://api.github.com/repos/ktorio/ktor/releases?per_page=4>, <https://ktor.io/docs/client-engines.html>, <https://api.github.com/repos/Kotlin/kotlinx.serialization/releases?per_page=3>, <https://raw.githubusercontent.com/square/okhttp/master/CHANGELOG.md>, <https://api.github.com/repos/square/retrofit/releases?per_page=3>, <https://developer.android.com/privacy-and-security/security-config>

### 13. API client generation from the OpenAPI document

- **Status.** Default (D3). The Android developer chooses the generator in a spike on the real spec. Until then the models are written by hand in `core-network`, which holds all that the owner app reads.
- **Pick.** Generate Kotlin models (kotlinx.serialization) from the utoipa spec and call them through a thin hand-written Ktor client. Choose the generator in a spike on the real spec: Fabrikt or OpenAPI Generator's kotlin generator with kotlinx_serialization.
- **Version.** Fabrikt 30.0.0 (Maven 2026-12-09, GitHub 2026-12-08), OpenAPI Generator 7.28.0 (2026-11-26)
- **Maturity.** stable releases. OpenAPI 3.1 support is beta in OpenAPI Generator and unstated in Fabrikt.
- **Why.** The backend's spec is the shared contract. OpenAPI Generator marks oneOf, anyOf, allOf and polymorphism unsupported for Kotlin and documents coroutines only for retrofit2. Fabrikt supports sealed-class polymorphism and a Ktor client. A cashier's API surface is small enough to hand-write the HTTP calls (assessment).
- **Risk.** No generator has been run on the real utoipa 6.0.0 output, and which OpenAPI version it declares is unclear (docs say 3.1, the openapi module says V3.2). Fabrikt ships major versions often, so pin it. OpenAPI Generator's multiplatform library documents Ktor 1.6.7, far behind 3.6.2. An 8.x OpenAPI Generator line is mentioned in one source but was not verified.
- **Alternative.** Fully hand-written DTOs and client
- **Sources.** <https://github.com/OpenAPITools/openapi-generator/blob/master/README.md>, <https://openapi-generator.tech/docs/generators/kotlin/>, <https://repo1.maven.org/maven2/io/fabrikt/fabrikt/maven-metadata.xml>, <https://raw.githubusercontent.com/fabrikt-io/fabrikt/master/README.md>, <https://docs.rs/utoipa/latest/utoipa/>, <https://raw.githubusercontent.com/juhaku/utoipa/master/README.md>

### 14. Live updates for the owner app

- **Status.** Default
- **Pick.** Built in the owner app. A plain streaming GET with the Ktor client on the OkHttp engine. `core-network` reads the server-sent events from the body itself and the repository connects again, open only while the dashboard is on screen. Every event holds the whole dashboard, so nothing resumes from an event id.
- **Version.** Ktor 3.6.3 (2026-12-16)
- **Maturity.** stable
- **Why.** The backend's working default for the live dashboard is SSE with a capped number of open streams. Polling with ETag is its fallback, and the owner has not confirmed the choice. The owner phone app is opened rarely and can fall into the restricted bucket, so it must not depend on background work. The SSE plugin of Ktor connects in a job of the client, so a screen that closes while it connects does not cancel it, and the stream could hold one of the 50 places of the API for up to 15 minutes (read in the source of 3.6.3 on 24 December 2026, not reproduced). A GET ends with its caller and shares the error handling of the other calls.
- **Risk.** A past ticket reports OkHttp connections staying open after cancel, so test cancel and reconnect on a device. The API sends a comment every 15 seconds and OkHttp gives up after 10 silent ones, so a stream needs its own timeouts.
- **Alternative.** The Ktor SSE plugin. okhttp-sse 5.5.1 EventSource. Polling the dashboard endpoint with ETag, if the backend settles on polling.
- **Sources.** <https://ktor.io/docs/client-server-sent-events.html>, <https://ktor.io/changelog/3.1/>, <https://repo1.maven.org/maven2/com/squareup/okhttp3/okhttp-sse/maven-metadata.xml>, <https://developer.android.com/topic/performance/appstandby>, the stack of the API, fixed on 10 December 2026

### 15. Token storage and device key

- **Status.** Default
- **Pick.** Android Keystore. A non-exportable EC P-256 signing key created at enrolment (StrongBox requested opportunistically, fall back on StrongBoxUnavailableException) signs refresh requests, and an AES-GCM Keystore key wraps the refresh token and PIN verifiers stored in the database. The security level and an attestation chain are sent at enrolment as a risk signal. The token store, PIN table and sales database are excluded from cloud backup and device transfer with both dataExtractionRules and fullBackupContent. Keystore calls run off the main thread. The owner app has no database, so it keeps its wrapped tokens in a file in the no-backup folder, which cloud backup and device transfer skip.
- **Version.** platform API (no library), optional Tink 1.24.0
- **Maturity.** stable platform feature. security-crypto is deprecated.
- **Why.** Google deprecated security-crypto 1.1.0 and points to the platform Keystore. Key material never enters the app process. P-256 works even in StrongBox.
- **Risk.** Hardware backing silently falls back to software if the secure hardware lacks the algorithm. TEE, StrongBox and the attestation root on Sunmi, iMin and Advan units are unknown. A non-Google root means the attestation does not prove secure hardware. A restored backup could duplicate unsynced sales, and whether Keystore keys survive restore is not stated. Play Integrity needs Play services and Play Store, so it cannot be the enrolment gate. A lost refresh response with strict rotation could lock out a till, so a grace window is needed (assessment).
- **Alternative.** Tink 1.24.0 AEAD with a Keystore-held key (minimum API not confirmed)
- **Sources.** <https://developer.android.com/privacy-and-security/keystore>, <https://developer.android.com/privacy-and-security/cryptography>, <https://developer.android.com/jetpack/androidx/releases/security>, <https://developer.android.com/privacy-and-security/security-key-attestation>, <https://developer.android.com/identity/data/autobackup>, <https://developer.android.com/google/play/integrity/error-codes>, <https://repo1.maven.org/maven2/com/google/crypto/tink/tink-android/maven-metadata.xml>

### 16. Staff PIN and the 7-day offline lock

- **Status.** Fixed for the PIN rules decided by the owner on 11 December 2026: 6 digits for all staff, a profile pick and then the PIN, easily guessed PINs rejected, a PIN that works only on a device enrolled to the outlet, and a lock after repeated wrong PINs. Open (T6) for the number of wrong PINs before the lock and how a locked profile is released. Open (O13) for the rule for a wall clock that looks tampered across a reboot. Both are in [open-questions.md](open-questions.md). The PIN verifier format is agreed with the backend, as listed under [What the apps need from the API](#what-the-apps-need-from-the-api). Fixed: a device may sell offline for 7 days before it locks, decided by the owner on 10 December 2026.
- **Pick.** PIN: staff are managed in the web back office, as decided by the owner on 11 December 2026, so PINs are set and reset online there, and the cashier checks them offline against synced data. The server therefore creates each verifier and the device only checks it, with the algorithm, parameters and salt encoding the server uses. Recommended algorithm for that agreement (assessment): platform PBKDF2WithHmacSHA256 with a random salt, because it needs no native code. If the backend picks Argon2id for PIN verifiers, the device must check Argon2id too, through a native library such as Argon2kt with its 16 KB check. Verifiers sit inside the Keystore-wrapped store. The staff member picks their profile, then enters a 6-digit PIN. A per-staff failure counter locks the profile, with the threshold and the release from T6 (the earlier project research recommends 5 failures then a timed lock, 10 then disable until a manager reset). Easily guessed PINs such as 123456 and 000000 are rejected when a PIN is set, through a blocklist (the earlier project research suggests around 10% of the space). Verifiers reach only devices enrolled to an outlet the staff member is assigned to, so a PIN works only there (assessment). A staff member can work in several outlets, decided by the owner on 17 December 2026. Random PIN offered by default. FLAG_SECURE on the PIN pad. Lock (assessment): track three numbers. (1) Powered-on time since last server contact, summed from elapsedRealtime deltas and saved to the database at intervals and at each sale. Changing the wall clock cannot shrink it. (2) Wall-clock time across a reboot, accepted only if it moves forward from the last saved wall time and stays plausible. (3) A rule for when (2) looks tampered (count as lock, or count as zero), which is the owner's call in O13. Lock at 7 days. The lock screen shows no prices or links, keeps syncing and unlocks after one successful contact.
- **Version.** platform APIs (PBKDF2WithHmacSHA256 since API 26, elapsedRealtime)
- **Maturity.** stable platform features. The lock design is project design.
- **Why.** The wall clock can jump either way and is user-adjustable. elapsedRealtime is monotonic and includes deep sleep but restarts at 0 after a reboot, so time while the device is off cannot be measured from the evidence. currentNetworkTimeClock is API 33+ only and 'not for security', and TrustedTime needs GMS and an online connection after every boot. The earlier project research found no security advantage of 6-digit over 4-digit PINs against a throttled guesser, and offline resistance comes from the Keystore-wrapped store and the counter, not PIN length.
- **Risk.** The lock is a deterrent, not a security boundary (assessment). Reliable reboot detection was not researched. A device powered off for days and set back in time can only be caught by rule (2). PBKDF2 is not memory-hard. The lock threshold and release are open (T6). The earlier project research on the backend plans a bounded Argon2id pool for staff profiles, so the verifier algorithm is not settled until the backend states it. Argon2kt is native, last released 2024-09-06, with unverified 16 KB alignment.
- **Alternative.** A server-signed lease with expiry (gives integrity to the deadline, does not measure off time across a reboot, design suggestion, not sourced). Argon2kt 1.6.0 for hashing, if the backend picks Argon2id for PIN verifiers.
- **Sources.** <https://developer.android.com/reference/android/os/SystemClock>, <https://developers.google.com/location-context/time>, <https://android-developers.googleblog.com/2025/02/trustedtime-api-introducing-reliable-approach-to-time-keeping-for-apps.html>, <https://developer.android.com/reference/javax/crypto/SecretKeyFactory>, <https://repo1.maven.org/maven2/com/lambdapioneer/argon2kt/argon2kt/maven-metadata.xml>, <https://developer.android.com/reference/android/view/WindowManager.LayoutParams#FLAG_SECURE>, <https://support.google.com/googleplay/android-developer/answer/10281818>, the earlier project research on staff PINs and device authentication, [features.md](features.md)

### 17. Kiosk and shift operation

- **Status.** Open. It waits on O19 in [open-questions.md](open-questions.md).
- **Pick.** Screen pinning by default, lock task mode only on devices provisioned with a device policy controller. A documented relaunch path after a power cut or reboot (a manual step unless the device is managed). A screen-on policy while a shift is open. Vendor kiosk or launcher settings on Sunmi and iMin tested per model.
- **Version.** platform APIs
- **Maturity.** stable platform features
- **Why.** Only DPC-allowlisted apps can run in lock task mode, and screen pinning lets staff exit. A dataSync foreground service cannot start from BOOT_COMPLETED at target 15+. Recovery after a reboot therefore needs a design (assessment).
- **Risk.** Vendor kiosk tools on Sunmi and iMin were not researched. Device-owner provisioning may be impractical for small shops.
- **Alternative.** MDM or device-owner provisioning for managed shops
- **Sources.** <https://developer.android.com/work/dpc/dedicated-devices/lock-task-mode>, <https://developer.android.com/develop/background-work/services/fgs/service-types>

### 18. Localisation, money and time

- **Status.** Fixed for the UI language: Indonesian, decided by the design owner on 19 December 2026. Fixed for the PBJT rule, decided by the owner on 17 and 18 December 2026: a rate per tenant with an outlet override, one tenant switch for prices with or without PBJT, and a PBJT flag per item. No default cash rounding, decided by the owner on 10 December 2026 and pending confirmation (O15). Default for the rest.
- **Pick.** The pick is an assessment, apart from the PBJT rule and the UI language. Indonesian UI strings as the default resource set. Amounts as Long whole rupiah in core-model. One in-house formatter for screen and receipt covered by the shared test vectors. PBJT rate from the tenant setting or the outlet override. Business day and receipt time in the outlet time zone from device configuration, not the device time zone. Date arithmetic with java.time, which minSdk 28 has without desugaring. The formatters for rupiah, quantities, dates and times are in `core-model` and write the digits and names by hand, so they do not follow the language of the phone.
- **Version.** platform APIs (java.time since API 26)
- **Maturity.** stable
- **Why.** Shops span WIB, WITA and WIT, and the tenant enters its own PBJT rate with no default cash rounding. A fixed formatter avoids differences in platform id-ID locale output across Android 10 to 17 (not checked, assessment).
- **Risk.** A minSdk below 26 (O2) would need desugaring for java.time, which was not checked. The earlier project research does not cover rupiah formatting.
- **Alternative.** Platform NumberFormat for id-ID. kotlinx-datetime 0.8.0, still before 1.0.
- **Sources.** <https://repo1.maven.org/maven2/org/jetbrains/kotlinx/kotlinx-datetime/maven-metadata.xml>, <https://raw.githubusercontent.com/Kotlin/kotlinx-datetime/master/CHANGELOG.md>, decided by the owner on 10 December 2026

### 19. Images and product photos

- **Status.** Default (D1)
- **Pick.** Coil 3 coil-compose with coil-network-okhttp, one shared ImageLoader per process, a memory cache sized explicitly from the ActivityManager memory class on every device (the bitmap guide's formula), memoryCacheMaxSizePercentWhileInBackground set, server thumbnails sized to the grid cell, and a new URL or key whenever a photo changes. Offline thumbnails (assessment): sized for the whole catalogue, prefetched during sync so the grid renders offline, and kept in app-managed storage under filesDir or noBackupFilesDir, either as the Coil DiskCache directory or as files written during sync. Photo upload from the app is not in the release 1 screens of [features.md](features.md), because the web back office holds the catalogue. Build it only if the owner adds a catalogue screen to the apps. If it is added, it is online only: PickVisualMedia, ImageDecoder scaled to a target size on a worker thread, Bitmap.compress with WEBP_LOSSY on API 30+ and the legacy WEBP constant (quality below 100) or JPEG on API 29.
- **Version.** Coil 3.7.0 (2026-12-08)
- **Maturity.** stable
- **Why.** Compose-first and stable, hardware bitmaps on API 26+, and explicit cache control for 3 GB devices. WebP is the only modern format Bitmap.compress writes on every supported version, but WEBP_LOSSY and WEBP_LOSSLESS replaced the WEBP constant only from API 30. The photo picker needs no storage permission.
- **Risk.** The API 29 upload path needs a device test. Coil 3 ignores Cache-Control and always writes to disk cache by default, so stale photos persist unless URLs change. Coil's default disk cache sits in the app cache directory, which Android can clear when storage runs low, so thumbnails kept there could vanish while the till is offline (assessment). Whether isLowRamDevice is true on the floor devices is unknown, and Coil's default cache sizes were not read. A foreground service keeps caches pinned because TRIM_MEMORY_BACKGROUND is never sent. On Android 10 without GMS the picker falls back to the document picker. EXIF orientation handling was not researched.
- **Alternative.** Glide 5.0.10 (its Compose artifact is still 1.0.0-beta11)
- **Sources.** <https://api.github.com/repos/coil-kt/coil/releases?per_page=6>, <https://coil-kt.github.io/coil/changelog/>, <https://coil-kt.github.io/coil/getting_started/>, <https://coil-kt.github.io/coil/network/>, <https://developer.android.com/topic/performance/memory/bitmaps>, <https://developer.android.com/training/data-storage/shared/photo-picker>, <https://developer.android.com/media/platform/supported-formats>, <https://developer.android.com/reference/android/graphics/Bitmap.CompressFormat>, <https://developer.android.com/reference/android/graphics/ImageDecoder>, <https://bumptech.github.io/glide/int/compose.html>

### 20. Receipt printing

- **Status.** Default for the Printer interface, the print-job model and the generic ESC/POS driver. Open (O2) for which vendor drivers ship in release 1. The iMin driver is built only if O2 adds iMin devices.
- **Pick.** One Kotlin Printer interface with drivers. Recommended for release 1, pending O2: Sunmi built-in (printerx or printerlibrary, chosen on a real device) and generic ESC/POS over Bluetooth Classic and USB host with a small in-house encoder. An order ticket (order number and notes) prints as a second slip on the same printer unless the outlet switches it off, decided by the owner on 11 December 2026. Only if O2 adds iMin devices: iMin built-in (IminPrinterLibrary V2 for Android 13+, V1 for Android 11 and below). Cash drawer behind one openDrawer function with a per-device strategy. Print-job model (assessment): the sale commits first, the print job is stored with its state, failures (paper out, cover open, Bluetooth dropped, USB detached) show an error with retry and reprint from history, never a second sale. An encoding and fallback rule for non-ASCII product names. Permissions: legacy BLUETOOTH and BLUETOOTH_ADMIN with maxSdkVersion 30, ACCESS_FINE_LOCATION with maxSdkVersion 30 for in-app scanning on Android 10 and 11, BLUETOOTH_CONNECT and BLUETOOTH_SCAN (neverForLocation) at runtime on 12+. Or list only printers already paired in system settings, or pair through CompanionDeviceManager, to avoid scanning. USB attach intent filter with vendor and product ids.
- **Version.** com.sunmi:printerx 1.0.20 (2026-06-24), com.sunmi:printerlibrary 1.0.24 (2025-05-06), com.github.iminsoftware:IminPrinterLibrary V2.0.0.18 and V1.0.0.15 (dates not shown)
- **Maturity.** vendor SDKs, maturity not stated by the vendors
- **Why.** Each vendor exposes a different API and the generic printers need ESC/POS bytes. One interface keeps the till code clean. On Android 11 and lower, ACCESS_FINE_LOCATION is still needed for Bluetooth scans, and the floor is Android 10. DantSu ESCPOS 3.4.0 has had no release since October 2023, so use it only as a command reference.
- **Risk.** Sunmi's portal pages could not be read, so which library current Sunmi OS expects is unknown. Sunmi's openDrawer is documented for desktop devices only. iMin's repository URL is not on its page and no SDK line covers Android 12. Vendor SDK native libraries need 16 KB checks and R8 keep rules. Target 37 changes RFCOMM read() at close. Printing from the background needs a connectedDevice foreground service with its runtime prerequisites. Code pages differ per printer (assessment).
- **Alternative.** Sunmi's built-in virtual Bluetooth printer with the generic ESC/POS driver
- **Sources.** <https://repo1.maven.org/maven2/com/sunmi/printerx/maven-metadata.xml>, <https://repo1.maven.org/maven2/com/sunmi/printerlibrary/maven-metadata.xml>, <https://file.cdn.sunmi.com/SUNMIDOCS/SunmiPrinter-Developer-Docs-1-1.pdf>, <https://github.com/shangmisunmi/SunmiPrinterXSample>, <https://oss-sg.imin.sg/docs/en/Printer.html>, <https://oss-sg.imin.sg/docs/en/PrinterSDK.html>, <https://oss-sg.imin.sg/docs/en/_sources/GeneralFunctionModules.rst.txt>, <https://api.github.com/repos/DantSu/ESCPOS-ThermalPrinter-Android/releases?per_page=6>, <https://developer.android.com/develop/connectivity/bluetooth/bt-permissions>, <https://developer.android.com/develop/connectivity/usb/host>, <https://developer.android.com/develop/background-work/services/fgs/service-types>

### 21. Barcode scanning

- **Status.** Default for the scan-input abstraction, keyboard-wedge input and camera scanning. Open (O2) for the vendor broadcast receivers. The iMin receiver is built only if O2 adds iMin devices.
- **Pick.** One scan-input abstraction: keyboard-wedge key events first (any USB, Bluetooth HID or built-in scanner in keyboard mode), then broadcast receivers for Sunmi (com.sunmi.scanner.ACTION_DATA_CODE_RECEIVED, extra 'data') and, only if O2 adds iMin devices, iMin (com.imin.scanner.api.RESULT_ACTION, key decode_data_str), then camera scanning with CameraX and the bundled ML Kit model at low analysis resolution
- **Version.** CameraX 1.7.0 (2026-11-18), ML Kit barcode-scanning 17.3.0 (Maven 2024-08-07)
- **Maturity.** stable
- **Why.** Hardware scanners are faster at a counter. The bundled ML Kit model works offline without Google Play services, which many POS builds may lack. It adds about 2.4 MB.
- **Risk.** The Sunmi guide read covers external USB and serial scanners, not the V2s built-in engine. The iMin scanner PDF was not read. ML Kit barcode has had no release since August 2024. CameraX 1.7.0's Compose AGP 9.2.0 note is unclear. Camera plus ML Kit over a photo grid is the heaviest memory spike on the till and is unmeasured. The Google code scanner needs Play services, so it can only be an optional extra.
- **Alternative.** Google code scanner 16.1.0 on GMS devices only
- **Sources.** <https://file.cdn.sunmi.com/SUNMIDOCS/Barcode-Scanner-User-Guide-20201202.pdf>, <https://oss-sg.imin.sg/docs/en/_sources/GeneralFunctionModules.rst.txt>, <https://developers.google.com/ml-kit/vision/barcode-scanning/android>, <https://developers.google.com/ml-kit/release-notes>, <https://developer.android.com/jetpack/androidx/releases/camera>, <https://developers.google.com/ml-kit/vision/barcode-scanning/code-scanner>, <http://www.sunmi.com/en/v3-family>

### 22. Testing

- **Status.** Default (D1)
- **Pick.** JUnit 4 everywhere. kotlinx-coroutines-test with injected dispatchers. Hand-written fakes first, MockK where a fake is awkward. Turbine for flow tests. Robolectric for Room, WorkManager and permission tests. Room migration tests for every schema step. Compose UI tests for the checkout flow. Roborazzi for design-system screenshots. Macrobenchmark plus Baseline Profiles for start-up and grid scrolling. A few instrumented smoke tests on Gradle Managed Devices. The token store has instrumented tests, because the Android Keystore exists only on a device. Kover measures the line coverage of the unit tests of all modules together, and `check` fails below 50%. Design tokens, generated code, `di/` and composables do not count. Code that only instrumented tests reach counts as not covered. Real-device runs on a Sunmi handheld (RAM and ABI confirmed first) and an Advan-class tablet for printing, scanning and the pass-fail spike criteria.
- **Version.** JUnit 4.13.2, kotlinx-coroutines-test 1.11.0, MockK 1.14.13, Turbine 1.2.1, Robolectric 4.18.1, Compose ui-test-junit4 1.13.1, AndroidX Test runner 1.7.0, ext.junit 1.3.0, espresso 3.7.0, Roborazzi 1.81.0, benchmark-macro-junit4 1.5.0, profileinstaller 1.4.1 minimum (latest not checked), Kover 0.9.11 (2026-09-29)
- **Maturity.** stable
- **Why.** Google's guides, Robolectric and Compose UI tests assume JUnit 4. JUnit 6 instrumented tests need Android 15, which excludes the floor devices. Baseline profiles give about 30% faster code from first launch, which matters on slow tablets.
- **Risk.** Google's own Compose screenshot tool is alpha and its recommended route needs an alpha AGP. Turbine has not released for about 18 months. Robolectric rendering differs from real devices. Outside Play, baseline profiles may only apply after background dexopt. Maestro 2.13.0 documents API 29 to 34 only. On AGP 9, Kover fails for some projects while Gradle configures the build ([kotlinx-kover#815](https://github.com/Kotlin/kotlinx-kover/issues/815)).
- **Alternative.** Paparazzi 1.3.5 for screenshots. Maestro 2.13.0 for end-to-end flows. The unit test coverage of AGP (`enableUnitTestCoverage`) in place of Kover.
- **Sources.** <https://developer.android.com/training/testing/local-tests>, <https://api.github.com/repos/Kotlin/kotlinx.coroutines/releases?per_page=4>, <https://api.github.com/repos/mockk/mockk/releases?per_page=4>, <https://api.github.com/repos/cashapp/turbine/releases?per_page=4>, <https://api.github.com/repos/robolectric/robolectric/releases?per_page=4>, <https://dl.google.com/android/maven2/androidx/compose/ui/ui-test-junit4/maven-metadata.xml>, <https://developer.android.com/jetpack/androidx/releases/test>, <https://developer.android.com/jetpack/androidx/releases/benchmark>, <https://developer.android.com/topic/performance/baselineprofiles/overview>, <https://developer.android.com/studio/test/gradle-managed-devices>, <https://github.com/mannodermaus/android-junit5>, <https://github.com/Kotlin/kotlinx-kover/releases>, <https://developer.android.com/studio/preview/compose-screenshot-testing>, the earlier project research on Android devices and spike criteria

### 23. Static analysis and formatting

- **Status.** Default (D1)
- **Pick.** Android Lint run in CI through `./gradlew check` and Spotless running ktfmt. detekt left out until 2.0 is stable.
- **Version.** AGP 9.4.1 lint, Spotless 8.12.0 (Gradle plugin repository 2026-11-21), ktfmt 0.64 (2026-06-24), ktlint not verified (1.8.0, Maven 2025-12-15, or 2.0.0, GitHub 2026-12-07, confirm before use), detekt 1.23.8 stable, 2.0.0-alpha.7 pre-release
- **Maturity.** stable, except detekt 2.x (alpha)
- **Why.** `./gradlew build` and `check` run lint, but `assembleDebug` does not. ktfmt needs almost no configuration for one developer. detekt forces a choice between a February 2025 stable and an alpha.
- **Risk.** ktfmt is 0.x and can change formatting between versions, so pin it. If ktlint is preferred, confirm its current version first, because the sources disagree.
- **Alternative.** ktlint (version not verified) via Spotless
- **Sources.** <https://developer.android.com/studio/write/lint>, <https://plugins.gradle.org/m2/com/diffplug/spotless/spotless-plugin-gradle/maven-metadata.xml>, <https://repo1.maven.org/maven2/com/facebook/ktfmt/maven-metadata.xml>, <https://repo1.maven.org/maven2/com/pinterest/ktlint/ktlint-cli/maven-metadata.xml>, <https://api.github.com/repos/pinterest/ktlint/releases?per_page=5>, <https://github.com/detekt/detekt/releases>

### 24. Continuous integration

- **Status.** Default for GitHub Actions and the two jobs, chosen by the Android developer on 23 December 2026. The 16 KB alignment check is a constraint of Play. Open (O8) for what a GitHub Release carries and for the signing key.
- **Pick.** `.github/workflows/ci.yml` with two jobs, both required by the ruleset of develop: `check` (lint, unit tests, debug build, compiling the device tests) and `release-build` (R8 release build, 16 KB check). `.github/workflows/pr.yml` has the third required job, `pr-rules`, for the rules in [CLAUDE.md, section Releases](../CLAUDE.md#releases). The ruleset also wants a branch up to date before the merge, so that two pull requests never share a version code. spotlessCheck and the Robolectric, Room migration and Roborazzi tests join `check` with the code they need. Optional: emulator smoke tests via Gradle Managed Devices with swiftshader_indirect. A release is an annotated tag plus a GitHub Release created by hand, as set out in [CONTRIBUTING.md](../CONTRIBUTING.md). Which files a release carries, whether CI builds and signs them, and where the signing key is kept wait on O8. O8 recommends one app signing key per app for all channels (assessment).
- **Version.** gradle/actions setup-gradle v6.5.0 (2026-12-11), android-emulator-runner v2.38.0 (alternative)
- **Maturity.** stable
- **Why.** The project is on GitHub, and it publishes through GitHub releases and tags. The repository is public for now, because the standard runners are free for public repositories. Google recommends Lint in CI and the managed-device flag for runners without GPUs.
- **Risk.** Once the repository is private again, the runner minutes are limited and the GitHub Free plan does not enforce rulesets, so a red check no longer blocks a merge. The repository settings allow only the actions of GitHub itself and `gradle/actions/*`. A workflow that uses any other action, such as android-emulator-runner, does not start until the settings allow it. Whether GitHub's hardware-accelerated Android emulators apply to private repositories is not stated. Release assets of a private repository are not downloadable by shop devices without credentials (assessment). GitHub releases can therefore record builds but cannot be the device update source (assessment).
- **Alternative.** android-emulator-runner v2.38.0 for emulator tests
- **Sources.** <https://github.com/gradle/actions/releases>, <https://github.com/gradle/actions/blob/main/docs/setup-gradle.md>, <https://docs.github.com/en/billing/concepts/product-billing/github-actions>, <https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-rulesets/about-rulesets>, <https://developer.android.com/studio/test/gradle-managed-devices>, <https://developer.android.com/studio/write/lint>, <https://github.com/ReactiveCircus/android-emulator-runner/releases>, <https://blog.github.com/changelog/2024-04-02-github-actions-hardware-accelerated-android-virtualization-now-available/>, <https://developer.android.com/guide/practices/page-sizes>

### 25. Crash reporting and logging

- **Status.** Open (O20). The service is a data-residency call for the owner.
- **Pick.** Sentry Android 8.x with R8 mapping upload, if sending crash data to a hosted service in the US or EU fits the owner's data-residency position. Logging through a small in-house facade over android.util.Log that also adds breadcrumbs (assessment).
- **Version.** Sentry Android 8.68.0 (2026-12-10)
- **Maturity.** stable. 9.0.0-alpha.1 is a pre-release.
- **Why.** Sentry lets the team choose a US or EU data region, and the backend already lists sentry as optional. One tool could therefore cover both sides (assessment). Crashlytics has no fixed region stated. Timber's last release was 2021.
- **Risk.** How many crashes Sentry or Crashlytics keep on a device during 7 days offline is not documented in the pages read. No Asia region is stated on the pages read. Sentry 9 will raise minSdk to 24 (fine at 29).
- **Alternative.** Firebase Crashlytics 21.1.0 (BoM 35.2.0, no Play services needed, region not fixed, 90-day retention). ACRA 5.14.2 to the project's own endpoint.
- **Sources.** <https://github.com/getsentry/sentry-java/releases>, <https://docs.sentry.io/platforms/android/>, <https://docs.sentry.io/organization/data-storage-location/>, <https://firebase.google.com/support/release-notes/android>, <https://firebase.google.com/docs/android/android-play-services>, <https://firebase.google.com/support/privacy>, <https://github.com/ACRA/acra/releases>, <https://repo1.maven.org/maven2/com/jakewharton/timber/timber/maven-metadata.xml>, the stack of the API, fixed on 10 December 2026

### 26. Distribution and updates

- **Status.** Open (O8) for the channels and the signing key. It is a constraint that the organisation must register with Android developer verification, because it is live in Indonesia and unregistered apps cannot be newly installed on certified devices. The registration names the package names and the signing key, so it waits on O8. Fixed for no prices or purchase links in either app, decided by the owner on 10 December 2026.
- **Pick.** Register the organisation, both package names and the signing key for Android developer verification before any pilot. Choose one app signing key per app that works across every channel before the first release. A Google-generated Play App Signing key would stop a device moving between Play and other channels (assessment). Owner app through Google Play (internal and closed tracks, in-app updates). Cashier app: start with Google Play plus one fallback channel, add the iMin AppStore or Sunmi partner store only when a customer's devices need it. Build flavours per channel, with PackageInstaller self-update code only in non-Play builds after checking Play policy. A device below the minimum client version may still push its outbox before it must update. No prices or purchase links in either app.
- **Version.** Play in-app updates com.google.android.play:app-update 2.1.0 (Maven 2023-05-22)
- **Maturity.** stable store channels. Developer verification has been live in Indonesia since 30 September 2026.
- **Why.** Developer verification is live in Indonesia on certified devices. In the first phase the system checks installs from listed stores (Google Play, Honor, OPPO, Samsung, Transsion, vivo, Xiaomi), and the Sunmi and iMin stores are not listed. Unregistered apps are unavailable for new installation on certified devices, an advanced sideload flow exists, and apps from an organisation's own store on managed devices are exempt. Play accepts consumption-only apps with web billing as long as the app does not lead users to another payment method. iMin documents grayscale deployment and forced upgrades.
- **Risk.** Four channels is a lot of release work for one developer (assessment). The signing key is fixed once an app reaches an open track. Whether Sunmi and iMin units are certified devices, and whether updates of unregistered apps are blocked, is not stated. Whether a Play build may contain self-update code was not checked. Silent self-update depends on Android version and target API. Android 10 devices may still prompt, and Play Protect may prompt for unknown apps. Sunmi store rules and iMin review times were not found. Baseline profiles may not install at install time outside Play.
- **Alternative.** Vendor stores and self-update only, with no Play listing
- **Sources.** <https://developer.android.com/developer-verification/guides>, <https://support.google.com/android-developer-console/answer/16561738>, <https://support.google.com/googleplay/android-developer/answer/9859348>, <https://support.google.com/googleplay/android-developer/answer/9845334>, <https://developer.android.com/guide/playcore/in-app-updates>, <https://oss-sg.imin.sg/docs/en/AppStore.html>, <https://developer.sunmi.com/en/>, <https://developer.android.com/reference/android/content/pm/PackageInstaller.SessionParams>, <https://support.google.com/android/answer/2812853>, <https://support.google.com/googleplay/android-developer/answer/10281818>

### 27. Code shared with the Windows and Linux cashier

- **Status.** Default for contract-only sharing. The owner decided on 11 December 2026 that the Windows and Linux cashier is not in release 1. It lives in its own repository, `lumio-desktop`, where Claude Code sessions build it in parallel, and it is released after release 1. Its UI toolkit is GPUI, the Rust UI framework of the Zed editor, chosen by the owner on 11 December 2026, and one repository holds it for both Windows and Linux. It is written in Rust, so it shares no Kotlin code with the Android apps.
- **Pick.** Contract-only sharing: the utoipa OpenAPI document and shared JSON test vectors (money and tax rounding, receipt bytes, sync ordering) that both clients must pass. No shared runtime code. The look is shared through the Lumio Design System, not through code: the token files are generated from the same Figma variables.
- **Version.** not a versioned component
- **Maturity.** not a versioned component
- **Why.** The desktop cashier is written in Rust, so it shares no Kotlin code with the Android apps. The existing desktop is Tauri and React, which cannot reuse Kotlin. The owner decision of 11 December 2026 on Kotlin and Compose covers only the Android apps. A Rust core via UniFFI adds a Rust and NDK chain and a 0.x generator with breaking changes in 0.32 and 0.33, and Gobley has not released since October 2025.
- **Risk.** No source covers shared test-vector tooling (general practice).
- **Alternative.** Rust core via UniFFI 0.33.0.
- **Sources.** <https://raw.githubusercontent.com/juhaku/utoipa/master/README.md>, <https://raw.githubusercontent.com/mozilla/uniffi-rs/main/CHANGELOG.md>, <https://api.github.com/repos/gobley/gobley/releases?per_page=5>, <https://api.github.com/repos/JetBrains/compose-multiplatform/releases/tags/v1.13.0>, <https://kotlinlang.org/docs/multiplatform/compose-native-distribution.html>, <https://conveyor.hydraulic.dev/>, <https://tech.phonepe.com/pincode-migration-journey-with-compose-multiplatform/>, <https://styledictionary.com/info/dtcg/>, decided by the owner on 11 December 2026

### 28. Push alerts for the owner app

- **Status.** Default
- **Pick.** Firebase Cloud Messaging in the owner app only, for the alerts in the proposed "Read alerts" screen of [features.md](features.md): shift closed, low stock, and a device that has gone too long without syncing. The app registers its FCM token with the API after sign-in and updates it when it changes (assessment). Tapping an alert opens the app, which loads fresh data (assessment). The cashier app does not use FCM.
- **Version.** not checked
- **Maturity.** not checked
- **Why.** The earlier project research on the backend plans FCM pushes for low stock, shift close and stale devices. The owner phone app is opened rarely and can fall into the restricted bucket, so it must not depend on background work. Push is therefore the only way an alert reaches a closed owner app (assessment).
- **Risk.** The Firebase Cloud Messaging client version, its minSdk and what it needs on the phone were not checked. Whether alerts reach phones without Google Play services was not researched. The alert screen is a proposal the owner has not confirmed.
- **Alternative.** No push: alerts load only when the owner opens the app (assessment).
- **Sources.** <https://developer.android.com/topic/performance/appstandby>, [features.md](features.md), the earlier project research on the backend

### 29. Owner sign-in

- **Status.** Default
- **Pick.** Owner app only. Email and password against the API, plus Sign in with Google through Credential Manager (androidx.credentials with googleid) on phones with Google Play services. The Google ID token goes to the API, which validates it. Pin the stable 1.6.0 line, not the 1.7.0-alpha03 in Google's guide snippet (assessment). The cashier app signs staff in with a PIN and does not depend on Credential Manager.
- **Version.** androidx.credentials 1.6.0 (2026-04-08), googleid 1.2.1 (Google Maven 2026-09-16)
- **Maturity.** stable. 1.7.0-alpha03 (2026-07-29) is a pre-release.
- **Why.** The proposed owner sign-in screen in [features.md](features.md) offers email and password or Google, and the owner has not confirmed it. Sign in with Google through Credential Manager works on API 19 and higher. The apps are native Kotlin, so Credential Manager is used directly with no UI-stack wrapper.
- **Risk.** On Android 13 (API 33) and lower it needs the credentials-play-services-auth module and so Google Play services. Assessment: email and password must always work, because phones without Google Play services cannot rely on Sign in with Google. The ID token must be validated on the server. Brand verification is required for the app name to show on the consent screen. A TransactionTooLargeException on Android 14+ with several Google accounts is fixed in Play services 24.40 and later. 1.6.0-alpha05 moved the default minSdk from 21 to 23.
- **Alternative.** Backend-driven OAuth with the system browser and PKCE (not covered by the sources read, so its behaviour without Google Play services is unverified)
- **Sources.** <https://developer.android.com/jetpack/androidx/releases/credentials>, <https://developer.android.com/identity/sign-in/credential-manager-siwg>, <https://developer.android.com/identity/sign-in/credential-manager-siwg-implementation>, <https://developer.android.com/identity/sign-in/credential-manager-troubleshooting-guide>, <https://dl.google.com/android/maven2/com/google/android/libraries/identity/googleid/googleid/maven-metadata.xml>, [research/network-and-auth.md](research/network-and-auth.md)

## What the apps need from the API

| What | Why |
|---|---|
| Idempotent sync ingest: client-generated id per sale and op, per-device sequence, acknowledgement per op, and server-side quarantine of permanently failing ops | The device deletes an outbox row only after an ack and retries freely, so the server must upsert by id and never drop a sale. |
| Per-device receipt numbering scheme | Offline tills issue receipt numbers without the server, so numbers must be unique per device (assessment). |
| Refresh-token grace window for a lost refresh response | With strict rotating refresh tokens, a response lost on a flaky network would make the next refresh look like reuse and revoke a till holding unsynced sales (assessment). |
| Revoked devices and read-only tenants may still push their outbox | Unsynced sales on a revoked or lapsed device must not be lost. Selling is blocked, upload is not (assessment). This matches the owner decision of 10 December 2026 that read-only blocks selling while reports stay available. |
| Minimum supported client version that still accepts outbox pushes from older clients | A device below the minimum version must be able to push its backlog before it is forced to update, and the backend must keep accepting old op versions. Source: <https://developer.android.com/reference/android/content/pm/PackageInstaller.SessionParams>. |
| PIN verifier format synced to devices: algorithm, parameters and salt encoding, agreed with the backend | PINs are set and reset online, and the cashier checks them offline, so the device must check exactly what the server creates. The earlier project research on the backend plans a bounded Argon2id pool for staff profiles. The device-side recommendation is PBKDF2WithHmacSHA256 (assessment). |
| Staff profiles with 6-digit PIN verifiers synced to the devices of every outlet the staff member is assigned to and to no others, rejection of easily guessed PINs when a PIN is set, and a profile lock with its release (T6) | The owner decided on 11 December 2026 that a PIN works only on a device enrolled to the outlet, that PINs such as 123456 and 000000 are rejected, and that repeated wrong PINs lock the profile. PINs are set in the web back office, so the server checks them when they are set (assessment). |
| Shift records per till, with who opened and who closed the shift | The owner decided on 11 December 2026 that a shift belongs to the till and that selling needs an open shift. |
| A day-close report per outlet and business date, with totals per tender and the reference numbers of non-cash tenders | Till close in release 1 is the shift close, this report and manual matching of non-cash tenders by reference number, decided by the owner on 11 December 2026. |
| Product photo storage, upload endpoint, thumbnails and a thumbnail list for prefetch | The grid needs thumbnail-sized images available offline. Coil 3 ignores Cache-Control, so a changed photo needs a new URL or key. If the apps upload photos (see layer 19), they upload WebP (or JPEG on API 29). Where photos are stored is not decided. Sources: <https://coil-kt.github.io/coil/network/>, <https://developer.android.com/topic/performance/memory/bitmaps>. |
| Explicit body limit on the photo upload route | axum's default body limit is 2 MB, so uploads need their own limit and a size cap. Source: <https://docs.rs/axum/latest/axum/extract/struct.DefaultBodyLimit.html>. |
| Server time on every sync response, and optionally a signed lease with expiry | The offline lock anchors to the last server contact because the device wall clock can be changed and network time is API 33+ only. Source: <https://developer.android.com/reference/android/os/SystemClock>. |
| Declared OpenAPI version and schema shape that a Kotlin generator accepts | OpenAPI Generator has only beta 3.1 support and no Kotlin oneOf, anyOf or allOf. Fabrikt needs distinguishing required fields for subtypes. utoipa's docs are ambiguous about 3.1 versus 3.2. Prefer discriminated enums and avoid untagged unions. Sources: <https://github.com/OpenAPITools/openapi-generator/blob/master/README.md>, <https://openapi-generator.tech/docs/generators/kotlin/>, <https://docs.rs/utoipa/latest/utoipa/>. |
| Authentication and resume for the SSE stream | Access tokens are short-lived, so the stream must accept a bearer token, close cleanly when it expires, and support resuming by event id because Ktor does not resume by itself (assessment). |
| Device enrolment that accepts an EC P-256 public key, its security level and an optional attestation chain, plus a documented signature format for the device-signed refresh | The Android device key lives in Keystore. Attestation must be verified on the server, Google's verifier library is Kotlin, and no Rust crate was checked. Source: <https://developer.android.com/privacy-and-security/security-key-attestation>. |
| Owner sign-in by email and password, and by a Google ID token | Sign in with Google through Credential Manager gives the app an ID token, and the ID token must be validated on the server. Source: <https://developer.android.com/identity/sign-in/credential-manager-siwg>. |
| FCM token registration for owner phones, and FCM pushes for shift closed, low stock and a device that has gone too long without syncing | The owner app must not depend on background work, so alerts arrive as push messages (assessment). The earlier project research on the backend plans these pushes. |
| A place to serve APKs if self-update is used | Release assets in a private GitHub repository need credentials, so devices cannot fetch them directly (assessment). |
| Subscription state for the app (trial, active, grace, read-only) without prices or links | The app must block selling in read-only and show only an administrator message to stay within Play's payments policy. Source: <https://support.google.com/googleplay/android-developer/answer/10281818>. |
| Sync push pages sized for one background run, and a throttled push still counting as contact | A 7-day backlog must drain through WorkManager runs whose time limit was not read, and a 429 must not push a device toward its lock (assessment). The API stack already flags the contact rule. |
| Outlet time zone, the PBJT settings (rate and price switch) and the order ticket switch in the device configuration, and a PBJT flag on each catalogue item | Business days and shift reports differ across WIB, WITA and WIT. The tenant sets the PBJT rate and an outlet can override it, decided by the owner on 17 December 2026. The till totals a sale offline, so it needs the price switch and the item flag, decided by the owner on 18 December 2026. The outlet can switch the order ticket off, decided by the owner on 11 December 2026. |
| Certificate rotation plan if the app pins keys | Caddy renews certificates automatically, and a device offline for 7 days could miss a pin change. No leaf-certificate pinning. Pin the CA or intermediate SPKI with spare pins, or do not pin. Source: <https://developer.android.com/privacy-and-security/security-config>. |
| A crash ingest endpoint, only if ACRA is chosen | ACRA sends reports to an HTTP endpoint the project runs itself. Source: <https://www.acra.ch/docs/Setup>. |

## Measure on a real device

1. **Product grid scrolling and memory with photos.**
   - Why. Google's benchmarks are on a Pixel 6, and bitmap memory is the main cause of low-memory kills on small devices.
   - How. Macrobenchmark on an R8 release build with a baseline profile, on an Advan-class tablet and a Sunmi handheld, with a realistic catalogue. Pass line (proposed in the earlier project research, not by Google): zero frames over 700 ms during a scripted checkout, no ANR over an 8-hour run. Watch memory and lmkd kills.
2. **Camera scanning over the product grid.**
   - Why. CameraX plus the bundled ML Kit model while the photo grid is in memory is the heaviest spike on the till.
   - How. Scan repeatedly from the cashier screen with the grid loaded, watching memory and lmkd kills.
3. **Cold, warm and hot start through the real install channel.**
   - Why. Outside Play, baseline profiles may only apply after background dexopt.
   - How. Macrobenchmark startup from each channel. Pass line (proposed in the earlier project research): cold TTFD at most 5 s (ideally 3 s), warm at most 2 s, hot at most 1.5 s.
4. **Offline process death with an open cart.**
   - Why. Keeping the cart through process death is a core claim of the architecture.
   - How. Airplane mode, add items, kill the app, relaunch, finish the sale, then sync. Pass or fail.
5. **FTS5 search latency on about 10,000 products with Indonesian names and barcodes.**
   - Why. No benchmark at that volume was found.
   - How. Seed the bundled-SQLite database and time queries with unicode61 and trigram tokenizers.
6. **Room 3 sale write and outbox drain under a 7-day backlog of about 3,500 sales.**
   - Why. Room 3.0.x had transaction fixes, and WorkManager limits and Doze affect drain time.
   - How. Write sales offline, then drain through the single WorkManager drainer on battery and on charger. Verify order and no duplicates.
7. **App upgrade with an unsynced outbox.**
   - Why. A failed migration would delete sales that exist nowhere else.
   - How. Install version N, sell offline, upgrade to N+1 (including a forced vendor-store upgrade), confirm every sale in the outbox survives and syncs.
8. **APK size and 16 KB alignment of native libraries.**
   - Why. Bundled SQLite, SQLCipher, ML Kit and printer SDKs are native and Play blocks misaligned updates from 1 February 2027.
   - How. APK Analyzer and zipalign -P 16 on each release build.
9. **Which Sunmi printer library the current Sunmi OS expects, and iMin SDK lines per Android version.**
   - Why. Sunmi's portal could not be read, and iMin has no SDK line for Android 12.
   - How. Print a 58 mm and an 80 mm receipt on each target device with printerx, printerlibrary and the iMin V1 or V2 SDK.
10. **Printer failure mid-receipt.**
    - Why. A print failure must never undo or duplicate a sale.
    - How. Pull paper, open the cover, power off a Bluetooth printer and unplug a USB printer during a job. Check the sale stays committed and reprint works.
11. **Generic Bluetooth and USB ESC/POS printing, discovery and the cash drawer.**
    - Why. Android 10 and 11 need location for Bluetooth scans, RFCOMM changes at target 37, and drawer calls differ per device.
    - How. Discover, pair and print on Android 10 or 11 and on 12+, open the drawer, at target 37.
12. **Built-in scanner output mode on Sunmi and iMin units.**
    - Why. The V2s built-in scanner and iMin keyboard settings are not documented in the sources read.
    - How. Scan into a text field and into a broadcast receiver on each device.
13. **RAM, ABI, GMS presence, file-based encryption, isLowRamDevice, Keystore security level, StrongBox and attestation root per model.**
    - Why. These decide the device floor, cache sizing, Play Integrity, TrustedTime and how much the device key proves.
    - How. Read total RAM and supported ABIs, check Play services, the encryption state, ActivityManager.isLowRamDevice(), KeyInfo.getSecurityLevel() and the attestation chain root on each model.
14. **Whether the floor devices count as certified for developer verification.**
    - Why. Unregistered apps cannot be newly installed on certified devices in Indonesia.
    - How. Install a registered and an unregistered test build on each model, from each channel.
15. **Offline-lock time accounting across reboots and clock changes.**
    - Why. elapsedRealtime resets at reboot and reliable reboot detection was not researched.
    - How. Go offline, sell, reboot, set the wall clock back and forward, power off for hours, and check the computed offline time and lock behaviour, including sync while locked.
16. **PBKDF2 iteration count.**
    - Why. The PIN check must stay fast on the slowest tablet while the cost stays high.
    - How. Time PBKDF2WithHmacSHA256 at several iteration counts on the slowest floor device.
17. **WebP upload path on Android 10.**
    - Why. WEBP_LOSSY exists only from API 30, so API 29 uses the legacy constant or JPEG.
    - How. Upload a product photo from an Android 10 device and check format, size and quality on the server.
18. **SSE cancel and reconnect on the OkHttp engine on the owner phone.**
    - Why. A past Ktor ticket reported OkHttp connections left open after cancel.
    - How. Open and close the dashboard repeatedly, toggle networks, check open connections on the server.
19. **FLAG_SECURE and the customer-facing display on dual-screen devices.**
    - Why. The flag blanks non-secure displays.
    - How. Show the PIN pad and a customer display at the same time on a dual-screen unit.
20. **Large-screen, orientation, compact handheld layout and large font scale on Sunmi OS and iMin builds.**
    - Why. Vendor builds at these targets were not researched, and fixed-size cells may clip at large font scales.
    - How. Run cashier layouts in both orientations, in split screen, one-handed on the handheld, and at 1.3x and 2x font scale.
21. **Kiosk recovery after a power cut.**
    - Why. Screen pinning can be exited and boot-time foreground services are restricted.
    - How. Cut power mid-shift and time how the till returns to the cashier screen with each vendor's kiosk or launcher setting.
22. **Self-update prompts on Android 10 devices.**
    - Why. Silent update depends on Android version and target API, and Play Protect may prompt.
    - How. Push an update through PackageInstaller on each Android version in the fleet.
23. **Visual match between the Compose components and the Lumio Design System.**
    - Why. Material roles, shapes and shadows can drift.
    - How. Compare Roborazzi screenshots side by side with the same components in the Figma library.
24. **Offline thumbnails under low storage.**
    - Why. Thumbnails needed offline must stay on the till while it is offline, also when storage runs low (assessment).
    - How. Prefetch the catalogue, go offline, fill the device storage until the system reports low storage, and check that the grid still shows every thumbnail.

## Not established

- Whether Gradle 9.9.x works cleanly with Kotlin 2.5.0.
- Android 17 stable status and date. Neither could be verified, although the OkHttp changelog says API 37 was released in June 2026.
- The exact day of Google Play's API 37 target requirement in 2027 (press report only).
- Compose, Material 3, Hilt and Ktor minSdk values.
- ktlint's current version: 1.8.0 or 2.0.0.
- The OpenAPI Generator 8.x line, mentioned once and not verified.
- Which OpenAPI version utoipa 6.0.0 declares, and whether any Kotlin generator handles the real spec.
- Which M3 component defaults (shape, colour role, type role) each wrapped component reads.
- Stability and exact names of M3 AlertDialog, ModalBottomSheet, tab rows and SnackbarHost in material3 1.5.0 (only SearchBar was confirmed stable).
- How `Modifier.dropShadow` draws the Lumio elevation tokens on the minSdk (O2).
- The current Phosphor version.
- Real RAM and ABI of the Sunmi handheld that will be tested (vendor page says 2 GB, sellers say 3 GB).
- GMS, FBE, TEE or StrongBox, attestation root, isLowRamDevice and certified-device status of the Sunmi, iMin and Advan floor devices.
- Coil's default memory and disk cache sizes.
- Which Sunmi printer library current Sunmi OS expects, the V2s built-in scanner interface, and the iMin repository URL and release dates.
- 16 KB alignment and armv7 availability of sqlite-bundled 2.7.1, ML Kit, Argon2kt and the vendor printer SDKs (SQLCipher ships armeabi-v7a).
- FTS5 support in SQLCipher builds and in the platform SQLite.
- WorkManager's per-run time limit for a long upload.
- How to detect a reboot reliably for offline-time accounting.
- Whether Keystore keys survive Auto Backup restore or device transfer.
- Offline crash-report caching limits in Sentry, Crashlytics and ACRA during 7 days offline.
- Which engines Ktor's SSE plugin supports, and whether CIO supports HTTP/2.
- Whether GitHub's hardware-accelerated Android emulators apply to private repositories.
- Whether a Play-distributed build may contain PackageInstaller self-update code, and how Play App Signing interacts with distribution through other channels.
- Sunmi store review rules, iMin approval times, and whether developer verification blocks updates of already installed unregistered apps.
- Whether platform id-ID number and currency formatting is identical across Android 10 to 17.
- Whether the StateFlow recommendation on Google's UI-state page applies as assumed (page not opened).
- Vendor kiosk or launcher tools on Sunmi and iMin.
- Any measured performance figure for Compose, Room, FTS5, Coil, CameraX with ML Kit, or SQLCipher on 3 GB devices.
- The Firebase Cloud Messaging client version, its minSdk, and whether alerts reach owner phones without Google Play services.
- Which algorithm and parameters the backend uses for PIN verifiers.
