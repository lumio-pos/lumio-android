# App architecture, testing, code quality and delivery for the Lumio Android apps

Checked on 11 December 2026 for the Lumio Android apps. Each fact links to the page it comes from. A sentence marked "assessment" is a judgement, not a sourced fact.

## Takeaway

- Google's architecture guidance fits an offline-first cashier: a UI layer, a data layer with the local database as the single source of truth, and a domain layer only where needed. The guidance gives no pattern for a 7-day offline limit or a sync queue, so that part is project design work.
- Google says modularization does not always pay off and warns against modules that are too fine. Assessment: two apps that share a design system, model and data code justify a few coarse modules.
- Hilt 2.61 is the documented dependency injection choice, with stable KSP support from Dagger 2.60. Assessment: it ties the AGP, Kotlin, KSP and Hilt versions together, so they are upgraded as one set.
- Google's local-test guide writes tests with JUnit 4. Robolectric's JUnit Jupiter support is experimental. JUnit 6 instrumented tests need Android 15 or newer and do not run on the Android 10 to 14 target devices.
- Assessment: emulators cannot reproduce Sunmi or iMin printer hardware, so printing needs runs on real devices. No vendor statement on this was read.
- Detekt has no stable 2.x release (only alphas). Assessment: Android Lint with a baseline, plus a formatter run through Spotless, is the lighter route.
- Crashlytics needs no Google Play services but names no data region. Sentry offers a US or EU region. Crash reporting during 7 days offline is not documented for any of the three options read.
- Delivery has three paths: Google Play (needs API 36 target and Play App Signing), vendor stores (Sunmi and iMin) and APKs installed outside Play with self-update. Android developer verification is enforced in Indonesia from 30 September 2026. Assessment: it must be settled before any APK pilot outside Play.

## Versions checked

| Component | Latest stable | Released | Maturity |
|---|---|---|---|
| Android Gradle Plugin | 9.5.3 | not established | stable |
| Kotlin | 2.5.0 | 2 Dec 2026 | stable |
| Gradle | 9.9.4 | 10 Dec 2026 | stable |
| KSP Gradle plugin | 2.3.15 | 3 Dec 2026 | stable |
| AndroidX Lifecycle | 2.11.1 | 18 Nov 2026 | stable |
| Hilt (Dagger) | 2.61 | 2 Dec 2026 | stable |
| androidx.hilt | 1.4.0 | 1 Jul 2026 | stable |
| Koin | 4.2.2 | 15 Jun 2026 | stable |
| Metro | 1.6.1 | 2 Dec 2026 | stable, tracks Kotlin 2.5 closely |
| Room runtime | 2.8.5 | 9 Sep 2026 | stable |
| WorkManager runtime | 2.12.0 | 23 Sep 2026 | stable |
| DataStore | 1.3.0 | 21 Oct 2026 | stable |
| Navigation Compose | 2.10.2 | 23 Sep 2026 | stable |
| Navigation 3 runtime | 1.2.2 | 18 Nov 2026 | stable, 1.3.0-alpha06 is newest overall |
| Paging runtime | 3.5.3 | 12 Oct 2026 | stable, 3.6.0-alpha01 is newest overall |
| Compose Material 3 | 1.5.0 | 18 Nov 2026 | stable, 1.6.0-alpha02 is newest overall |
| Compose BOM | 2026.12.00 | not established | listed as a release |
| JUnit 4 | 4.13.2 | 13 Feb 2021 | stable, no release since |
| junit-jupiter | 6.1.3 | not established | stable |
| android-junit5 plugin | 2.0.2 | not established | stable |
| kotlinx-coroutines-test | 1.11.0 | 7 May 2026 | stable |
| Turbine | 1.2.1 | 11 Jun 2025 | stable |
| MockK | 1.14.13 | 1 Dec 2026 | stable |
| Robolectric | 4.18.1 | 18 Nov 2026 | stable |
| Compose UI test (ui-test-junit4) | 1.13.1 | 2 Dec 2026 | stable |
| AndroidX Test | runner 1.7.0, ext.junit 1.3.0, core 1.7.0, espresso 3.7.0 | 30 Jul 2025 | stable |
| Maestro CLI | 2.13.0 | 27 Nov 2026 | stable |
| Roborazzi | 1.81.0 | 2 Dec 2026 | stable |
| Paparazzi | 1.3.5 | 7 Nov 2024 | stable, newest GitHub release 2.0.0-alpha05.1 is an alpha |
| detekt | 1.23.8 | 21 Feb 2025 (Maven last-updated, the changelog gives 20 Feb 2025) | stable, 2.0 is alpha only |
| ktlint | 2.0.0 | 7 Dec 2026 | stable |
| ktfmt | 0.64 | 24 Jun 2026 | stable |
| Spotless Gradle plugin | 8.12.0 | 21 Nov 2026 | stable |
| gradle/actions (setup-gradle) | v6.4.1 | 28 Oct, year not shown | stable |
| android-emulator-runner | v2.38.0 | 5 Jul, year not shown | stable |
| Firebase Crashlytics SDK | 21.1.0 (BoM 35.2.0, plugin 3.0.8) | 11 Nov 2026 | stable |
| Sentry Android SDK | 8.68.0 | 10 Dec 2026 | stable |
| ACRA | 5.14.2 | 1 Oct 2026 | stable |
| Timber | 5.0.1 | 13 Aug 2021 | stable, no release since |
| Kermit | 2.2.1 | 9 Dec 2026 | stable |
| Play in-app updates (app-update) | 2.1.0 | not established | stable |

## Findings

### Google app architecture guidance

For: the reference structure of both apps.

- Google recommends at least two layers (UI and data) with an optional domain layer used only when needed. [source](https://developer.android.com/topic/architecture)
- For offline-first apps the guidance names the database as the single source of truth. [source](https://developer.android.com/topic/architecture)
- Unidirectional data flow is a stated principle, listed with coroutines and flows, state holders and dependency injection as modern techniques. [source](https://developer.android.com/topic/architecture)
- The UI layer uses Compose plus state holders such as ViewModel that live as long as the screen's back stack entry. [source](https://developer.android.com/topic/architecture)
- The page tells apps to use dependency injection and names Hilt, with the service locator as the alternative pattern. [source](https://developer.android.com/topic/architecture)

Concerns:
- The page names ViewModel and flows but does not itself prescribe StateFlow. The dedicated UI-state page was not read.
- The guidance says persistent models keep the app working without a network. It gives no pattern for a 7-day offline lock or a sync queue.

Assessment: Fits well. Offline-first with a database as source of truth is the documented path. One developer can keep to two layers plus a thin domain layer for sale and tender rules.

Alternatives: MVI libraries such as Orbit or Molecule were not checked. Google's plain ViewModel plus state holder is the documented default.

### Modularization

For: deciding whether to split the two apps into Gradle modules.

- Modularization lets several apps be built from the same foundation, which suits a cashier app and an owner app. [source](https://developer.android.com/topic/modularization)
- Too many fine modules add build overhead, and a small project may keep the data layer in one module. [source](https://developer.android.com/topic/modularization)
- Google says modularization does not always pay off. [source](https://developer.android.com/topic/modularization)

Concerns:
- Over-splitting adds Gradle configuration cost for a small team. The page itself warns of modules that are too fine-grained.

Assessment: A few coarse modules fit, for example app-cashier, app-owner, core-data, core-ui and core-model. A module per feature does not.

Alternatives: one module with package boundaries. It is valid for one app and weaker for sharing code between the cashier and owner apps.

### AndroidX Lifecycle (ViewModel and Compose state collection)

For: ViewModel and lifecycle-aware state collection in Compose screens.

- Lifecycle 2.11.1 (18 Nov 2026) is the newest stable. 2.12.0-alpha07 (2 Dec 2026) is an alpha and the page lists no beta or rc for 2.12. [source](https://developer.android.com/jetpack/androidx/releases/lifecycle)
- A ViewModel can be scoped to a composable or a navigation back stack entry. [source](https://developer.android.com/topic/libraries/architecture/viewmodel/viewmodel-apis)

Assessment: Standard, current and the documented base for ViewModel plus StateFlow.

Alternatives: none named.

### Toolchain: AGP, Kotlin, Gradle, KSP

For: the build versions that Hilt, Compose and Play rules depend on.

- AGP 9.5 needs Gradle 9.6.0 (minimum and default), JDK 17 and SDK Build Tools 36.0.0 or newer, and supports up to API 37. 9.5.3 is the newest 9.5 entry and has no pre-release suffix. The page shows no release dates. [source](https://developer.android.com/build/releases/gradle-plugin)
- Google Maven lists 9.6.0-alpha08 as the newest AGP overall, a pre-release (last updated 3 Dec 2026). [source](https://developer.android.com/build/releases/gradle-plugin)
- Kotlin 2.5.0 was published 2 Dec 2026. [source](https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-stdlib/maven-metadata.xml)
- Gradle 9.9.4 is the current version, built 10 Dec 2026. The exact hour differs between two pages read. [source](https://services.gradle.org/versions/current)
- KSP 2.3.15 is the newest release, published 3 Dec 2026, not a pre-release. [source](https://api.github.com/repos/google/ksp/releases?per_page=5)

Concerns:
- The AGP page shows no dates, so the release date of 9.5.3 is not established.

Alternatives: none named.

### Hilt (Dagger) with KSP

For: compile-time dependency injection for the Application, ViewModels, WorkManager workers and services.

- Dagger and Hilt 2.61 is the newest release (2 Dec 2026, not a pre-release). 2.60.1 was 6 Jul 2026. [source](https://api.github.com/repos/google/dagger/releases?per_page=5)
- Since 2.59.1 the Hilt Gradle plugin needs AGP 9.0.0 or newer. [source](https://api.github.com/repos/google/dagger/releases?per_page=5)
- Dagger 2.61 validation also rejects private Kotlin classes and members. [source](https://api.github.com/repos/google/dagger/releases?per_page=5)
- Dagger's KSP support is stable from Dagger 2.60 with KSP 2.3.9 or newer. The same page says KSP support for androidx.hilt:hilt-compiler is available in 1.4.x. [source](https://dagger.dev/dev-guide/ksp.html)
- Dagger KSP cannot see types generated by kapt or javac processors, so every annotation processor in the build must be on KSP. [source](https://dagger.dev/dev-guide/ksp.html)
- Google documents Hilt as the recommended DI library and shows ksp(...) setup. Its example snippet still shows version 2.57.1, so its version numbers are stale. [source](https://developer.android.com/training/dependency-injection/hilt-android)
- Hilt requires Java 17 per Google's setup page. [source](https://developer.android.com/training/dependency-injection/hilt-android)

Concerns:
- AGP, Kotlin, KSP and Hilt versions are coupled and must be upgraded together.
- The private-class validation in 2.61 may produce new compile errors on upgrade.

Assessment: The best-supported option for one Android developer. It has official guidance, compile-time graph validation, first-class ViewModel and WorkManager integration and stable KSP. The cost is build time and strict version coupling.

Alternatives: Koin, Metro, manual DI (see below).

### androidx.hilt (hilt-navigation-compose, hilt-work, hilt-lifecycle-viewmodel-compose)

For: hiltViewModel() in Compose and HiltWorker for WorkManager sync jobs.

- androidx.hilt 1.4.0 (1 Jul 2026) is the latest stable with no newer rc, beta or alpha. [source](https://developer.android.com/jetpack/androidx/releases/hilt)
- The AGP 9.2.0 minimum when using Compose was introduced in 1.4.0-beta01 (22 Apr 2026) and carries into 1.4.0. 1.4.x compiles Compose against API 37. [source](https://developer.android.com/jetpack/androidx/releases/hilt)
- hiltViewModel() for Compose moved to hilt-lifecycle-viewmodel-compose in 1.3.0. [source](https://developer.android.com/jetpack/androidx/releases/hilt)
- androidx.hilt supports KSP since 1.1.0. [source](https://dagger.dev/dev-guide/ksp.html)

Concerns:
- The AGP 9.2.0 minimum forces a recent toolchain.

Assessment: Needed only if Hilt is chosen. It is stable and current.

Alternatives: none named.

### Koin

For: a runtime dependency injection alternative.

- Koin 4.2.2 (15 Jun 2026) is the newest stable. 4.3.0-Beta1 (4 Nov 2026) is a pre-release and its notes say to stay on 4.2.2 for production. [source](https://api.github.com/repos/InsertKoinIO/koin/releases?per_page=6)
- Koin 4.2.0 raised the Android minSdk to 23 and lists Kotlin 2.3.20. [source](https://api.github.com/repos/InsertKoinIO/koin/releases?per_page=6)
- Maven Central metadata for koin-android also lists 4.3.0-Beta1 as latest. [source](https://repo1.maven.org/maven2/io/insert-koin/koin-android/maven-metadata.xml)
- The 4.2.2 notes mention fixing resolver regressions from 4.2.0. [source](https://api.github.com/repos/InsertKoinIO/koin/releases?per_page=6)

Concerns:
- Assessment: resolution errors surface at runtime unless the Koin compiler plugin is used. No Koin documentation page was read on this.

Assessment: Workable and simple. For a cashier that sells offline for up to 7 days, a missing binding found at runtime is a worse failure than a compile error.

Alternatives: Hilt.

### Metro

For: compile-time dependency injection as a Kotlin compiler plugin.

- Metro 1.6.1 (2 Dec 2026, not a pre-release) is the newest. Five non-pre-release versions shipped from 1.5.0 on 26 Oct to 1.6.1 on 2 Dec. [source](https://api.github.com/repos/ZacSweers/metro/releases?per_page=5)
- 1.6.0 adds experimental graph lifecycle callbacks and experimental derived bindings that are off by default. [source](https://api.github.com/repos/ZacSweers/metro/releases?per_page=5)
- 1.6.1 supports Kotlin 2.5.0 and 1.6.0 supports a 2.5.20 dev build, so it follows Kotlin 2.5 closely. [source](https://api.github.com/repos/ZacSweers/metro/releases?per_page=5)

Concerns:
- The release cadence is weekly and couples tightly to compiler versions. Google does not document it.

Assessment: Interesting but outside Google's guidance. For one developer the extra compiler coupling buys little over Hilt.

Alternatives: Hilt.

### Manual dependency injection

For: building the graph by hand with no library.

- Google documents manual DI as the baseline and the reason Hilt exists. [source](https://developer.android.com/training/dependency-injection/hilt-android)
- Google lists DI and the service locator as the two accepted patterns. [source](https://developer.android.com/topic/architecture)

Concerns:
- Per-ViewModel and per-worker factories must be written by hand and grow with the app.

Assessment: Possible for a small owner app. For the cashier app with workers, ViewModels and printer drivers a library is likely cheaper.

Alternatives: Hilt.

### Jetpack data and UI libraries

For: the libraries the architecture guidance builds on, covering the database, background work, preferences, navigation, paging and UI.

- Room 2.8.5 (9 Sep 2026) is the newest Room runtime. A separate Room 3 line (3.0.3 stable) exists but is not room-runtime. [source](https://developer.android.com/jetpack/androidx/releases/room)
- WorkManager 2.12.0 (23 Sep 2026) is the newest. The last pre-release was 2.12.0-rc01 on 12 Aug 2026. [source](https://developer.android.com/jetpack/androidx/releases/work)
- DataStore 1.3.0 (21 Oct 2026) is the newest stable, and Google Maven also shows 1.3.0 as the newest release. [source](https://developer.android.com/jetpack/androidx/releases/datastore)
- Navigation Compose 2.10.2 (23 Sep 2026) is the newest stable and the newest overall version. [source](https://developer.android.com/jetpack/androidx/releases/navigation)
- Navigation 3 runtime 1.2.2 (18 Nov 2026) is the newest stable. 1.3.0-alpha06 (2 Dec 2026) is an alpha. [source](https://developer.android.com/jetpack/androidx/releases/navigation3)
- Paging runtime 3.5.3 (12 Oct 2026) is the newest stable. 3.6.0-alpha01 is an alpha. [source](https://developer.android.com/jetpack/androidx/releases/paging)
- Compose Material 3 1.5.0 (18 Nov 2026) is the newest stable. 1.6.0-alpha02 (2 Dec 2026) is a pre-release. [source](https://developer.android.com/jetpack/androidx/releases/compose-material3)
- The Compose BOM mapping page lists 2026.12.00 as the newest entry but shows no date or stable status. Google Maven lists it as a release, last updated 2 Dec 2026. [source](https://developer.android.com/develop/ui/compose/bom/bom-mapping)

Concerns:
- The Paging release date comes from a page summary that was not checked line by line.

### JUnit 4 and JUnit 5 or 6

For: the unit-test runner.

- Google's local-test guide still writes tests with JUnit 4. [source](https://developer.android.com/training/testing/local-tests)
- junit:junit 4.13.2 is the last release, and the metadata was last updated in February 2021. [source](https://repo1.maven.org/maven2/junit/junit/maven-metadata.xml)
- The junit-jupiter stable line is 6.1.3. 6.2.0-M1 is a milestone. [source](https://repo1.maven.org/maven2/org/junit/jupiter/junit-jupiter/maven-metadata.xml)
- The android-junit5 plugin is at 2.0.2 and needs AGP 8.2 or later. JUnit 5 instrumented tests need devices on Android 8.0 (API 26) or later. JUnit 6 needs Java 17 and devices on Android 15 (API 35) or later, so JUnit 6 instrumented tests would not run on Android 10 to 14 devices. [source](https://github.com/mannodermaus/android-junit5)
- Robolectric's JUnit Jupiter support is experimental and appears only in 4.19-beta-1. [source](https://api.github.com/repos/robolectric/robolectric/releases?per_page=4)

Concerns:
- JUnit 4 has had no release since 2021.
- Assessment: Robolectric and Compose UI tests use JUnit 4 rules, so a JUnit 5 setup would run two engines side by side. No source read states this directly.

Assessment: JUnit 4 everywhere avoids the dual-engine setup. JUnit 5 only pays off for JVM-only modules.

Alternatives: JUnit 4 is the default. JUnit 5 or 6 through android-junit5 is optional.

### kotlinx-coroutines-test and Turbine

For: testing ViewModels, repositories and flows.

- kotlinx-coroutines 1.11.0 is the newest stable. The previous stable, 1.10.2, was 8 Apr 2025. [source](https://api.github.com/repos/Kotlin/kotlinx.coroutines/releases?per_page=4)
- 1.11.0 raised the deprecation levels of kotlinx-coroutines-test APIs (#4604). [source](https://api.github.com/repos/Kotlin/kotlinx.coroutines/releases?per_page=4)
- Turbine 1.2.1 is the newest release, published June 2025. 1.2.0 was October 2024. [source](https://api.github.com/repos/cashapp/turbine/releases?per_page=4)
- Turbine 1.0.0 made turbineScope required for testIn so exceptions are not lost. [source](https://api.github.com/repos/cashapp/turbine/releases?per_page=4)

The two sources disagree on the coroutines release date. The GitHub release shows 8 May 2026 ([link](https://api.github.com/repos/Kotlin/kotlinx.coroutines/releases?per_page=4)). Maven metadata shows 7 May 2026 ([link](https://repo1.maven.org/maven2/org/jetbrains/kotlinx/kotlinx-coroutines-core/maven-metadata.xml)). The table shows the Maven date.

Concerns:
- Test code written against older APIs may need updates after the deprecation-level raise.
- Turbine has had no release for about 18 months.

Assessment: coroutines-test is required and maintained, so use runTest with injected dispatchers. The Turbine gap may mean stability rather than abandonment. Turbine is small and stable, and plain runTest with first() or toList() can replace it.

Alternatives: plain coroutines-test collection with no extra dependency.

### MockK and fakes

For: mocking in JVM and instrumented tests.

- MockK 1.14.13 was published 1 Dec 2026 and adds a Maven BOM. 1.14.12 was 7 Nov 2026. [source](https://api.github.com/repos/mockk/mockk/releases?per_page=4)
- Google's local-test guide lists MockK as optional and prefers fakes over complex mocks. [source](https://developer.android.com/training/testing/local-tests)

Assessment: Actively maintained and fine for the few mocks left after using fakes. Fakes suit a repository over a local database.

Alternatives: Mockito-Kotlin (also listed by Google) and hand-written fakes (Google's preferred approach).

### Robolectric

For: JVM tests that need Android framework classes without an emulator.

- Robolectric 4.18.1 (18 Nov 2026) is the newest stable. 4.19-beta-1 (29 Nov 2026) is a beta. [source](https://api.github.com/repos/robolectric/robolectric/releases?per_page=4)
- 4.18 removed SDK 23, so the minimum simulated SDK is 24, and the notes reference SDK 37 behaviour. [source](https://api.github.com/repos/robolectric/robolectric/releases?per_page=4)
- Google suggests Robolectric shadows instead of complex mocks. [source](https://developer.android.com/training/testing/local-tests)

Concerns:
- The release notes do not state a maximum SDK, so support for newer SDK levels must be checked per release.

Assessment: Useful for fast Room, WorkManager and permission tests. A real-device run on a Sunmi or Advan unit is still needed for printing.

Alternatives: instrumented tests on an emulator (real framework, slower).

### Compose UI tests and AndroidX Test

For: UI tests of Compose screens, on the JVM with Robolectric or on devices.

- compose-ui 1.13.1 (2 Dec 2026) is the stable release. 1.14.0-alpha02 is the newest alpha. [source](https://developer.android.com/jetpack/androidx/releases/compose-ui)
- Google Maven metadata for ui-test-junit4 lists 1.13.1 then 1.14.0-alpha02. [source](https://dl.google.com/android/maven2/androidx/compose/ui/ui-test-junit4/maven-metadata.xml)
- Stable AndroidX Test versions are runner 1.7.0, ext.junit 1.3.0, core 1.7.0 and espresso 3.7.0, with 1.8.0-alpha04 and similar alphas from November 2026. [source](https://developer.android.com/jetpack/androidx/releases/test)

Concerns:
- The artifact name ui-test-junit4 points to JUnit 4 rules.
- The AndroidX Test stable line is about 16 months old with alphas in flight. Its release date comes from a page summary that was not checked line by line.

Assessment: Standard for Compose. Keep UI tests few and focused on the checkout flow. For AndroidX Test, pinning the stable versions is enough.

Alternatives: Maestro for black-box flows.

### Screenshot tests

- Roborazzi 1.81.0 was published 2 Dec 2026 and is not a pre-release. [source](https://api.github.com/repos/takahirom/roborazzi/releases?per_page=5)
- Paparazzi 1.3.5 (Nov 2024) is the newest stable on Maven. The newest GitHub release, 2.0.0-alpha05.1 (28 Sep 2026), is an alpha. Release notes were not read. [source](https://repo1.maven.org/maven2/app/cash/paparazzi/paparazzi/maven-metadata.xml)

### Gradle Managed Devices

For: defining emulators in Gradle so CI runs instrumented tests without emulator scripts.

- Managed devices work for API 27 and higher. [source](https://developer.android.com/studio/test/gradle-managed-devices)
- On servers without hardware rendering, such as GitHub Actions, a GPU flag is required. [source](https://developer.android.com/studio/test/gradle-managed-devices)
- ATD images are headless. The page says they support only API 30, and screenshot tests are unsupported on them. [source](https://developer.android.com/studio/test/gradle-managed-devices)
- The Firebase Test Lab device plugin shown in the docs is an alpha (0.0.1-alpha05). [source](https://developer.android.com/studio/test/gradle-managed-devices)

Concerns:
- The ATD limit and the Test Lab alpha status on that page may be stale.

Assessment: Good for a few CI instrumented smoke tests on API 30-ish images. Emulators cannot reproduce Sunmi or iMin printer hardware, so vendor printer behaviour still needs real devices.

Alternatives: the android-emulator-runner action.

### Maestro

For: YAML end-to-end flows for sale, sync and PIN screens.

- Maestro CLI 2.13.0 (27 Nov 2026) is the newest and is not a pre-release. Four releases shipped between 29 Sep and 27 Nov 2026. [source](https://api.github.com/repos/mobile-dev-inc/maestro/releases?per_page=4)
- The quickstart lists supported Android API levels and says 35 and 36 were expected in Q2 2026. [source](https://docs.maestro.dev/getting-started/installing-maestro)

Concerns:
- The docs list API 29 to 34 only. Whether that was updated after Q2 2026 is unconfirmed.
- Release notes only point to a changelog file.

Assessment: Handy for a handful of golden-path flows. Check that it runs on the target Android 10 to 14 tablets before relying on it.

Alternatives: Compose UI tests (in-process, less setup).

### Android Lint

For: the built-in static analysis run in CI.

- Lint is not run automatically by a build, and Google recommends a CI step. [source](https://developer.android.com/studio/write/lint)
- A lint baseline lets CI fail only on new issues. [source](https://developer.android.com/studio/write/lint)

Assessment: Run lintRelease in CI with a baseline.

Alternatives: none named.

### detekt

For: Kotlin static analysis for code smells and complexity.

- The newest dev.detekt (2.x) release is 2.0.0-alpha.7 (29 Nov 2026). Maven Central lists only alphas 2.0.0-alpha.0 to alpha.7. [source](https://repo1.maven.org/maven2/dev/detekt/detekt-cli/maven-metadata.xml)
- The old io.gitlab.arturbosch.detekt group tops out at 1.23.8, whose Maven last-updated date is 21 Feb 2025. GitHub marks it Latest and not a pre-release. [source](https://repo1.maven.org/maven2/io/gitlab/arturbosch/detekt/detekt-cli/maven-metadata.xml)
- The changelog gives 20 Feb 2025 for 1.23.8. [source](https://github.com/detekt/detekt/releases/latest)
- The GitHub releases page shows alphas since January 2026. [source](https://github.com/detekt/detekt/releases)

Concerns:
- A team must choose between a stable release from February 2025 and a 2.0 alpha.

Assessment: Optional for a one-person team. Android Lint plus a formatter cover most needs, and detekt can wait for 2.0 stable.

Alternatives: Android Lint plus ktlint or ktfmt.

### ktlint, ktfmt and Spotless

For: formatting and style checks in the Gradle build and CI.

- ktfmt 0.64 is the latest on Maven Central, with steady releases through 2026. [source](https://repo1.maven.org/maven2/com/facebook/ktfmt/maven-metadata.xml)
- The com.diffplug.spotless plugin 8.12.0 is the latest on the Gradle plugin repository. [source](https://plugins.gradle.org/m2/com/diffplug/spotless/spotless-plugin-gradle/maven-metadata.xml)
- ktlint 2.0.0 was published 7 Dec 2026 and is not a pre-release. Newer pre-releases such as 2.0.0-ALPHA-5 exist. [source](https://api.github.com/repos/pinterest/ktlint/releases?per_page=5)

The two sources disagree on ktlint. Maven metadata shows 1.8.0 (Dec 2025) as the latest, with no release in 12 months ([link](https://repo1.maven.org/maven2/com/pinterest/ktlint/ktlint-cli/maven-metadata.xml)). A GitHub release shows 2.0.0 on 7 Dec 2026 ([link](https://api.github.com/repos/pinterest/ktlint/releases?per_page=5)). The table shows the GitHub value. The changes in 2.0.0 and the Maven state of 2.0.0 were not checked.

Concerns:
- ktfmt has 0.x version numbering, and formatting output can change between versions.

Assessment: ktfmt gives low-config formatting suited to one developer, and pinning its version in Spotless keeps output stable. Spotless is a good wrapper with one spotlessCheck task in CI. For ktlint, check compatibility with the Kotlin version in use.

Alternatives: direct ktlint or ktfmt Gradle plugins (fewer features).

### gradle/actions (setup-gradle)

For: Gradle setup, caching and build summaries on GitHub Actions.

- v6.4.1 is marked Latest and fixes a security issue in the dependency-submission action. v6.4.0 added cache-provider external. [source](https://github.com/gradle/actions/releases)
- v6.3.0 changed the cache protocol and invalidated existing caches. [source](https://github.com/gradle/actions/releases)
- Older v6 notes say caching moved into a separate component with its own terms. [source](https://github.com/gradle/actions/releases)

Concerns:
- The separate caching terms should be read before adopting.

Assessment: The standard choice for cached Gradle builds on GitHub Actions.

Alternatives: actions/cache with manual Gradle paths (more manual).

### android-emulator-runner and GitHub hardware acceleration

For: running instrumented tests on an emulator in a GitHub Actions job.

- v2.38.0 is Latest and updates build tools to 37.0.0. [source](https://github.com/ReactiveCircus/android-emulator-runner/releases)
- GitHub announced hardware acceleration for 2-vCPU Linux runners. [source](https://blog.github.com/changelog/2024-04-02-github-actions-hardware-accelerated-android-virtualization-now-available/)

Concerns:
- The changelog does not say whether private repositories are included.

Assessment: Workable for a few smoke tests. Gradle Managed Devices cover the same need with less YAML.

Alternatives: Gradle Managed Devices.

### Firebase Crashlytics

For: crash and ANR reporting for both apps.

- BoM 35.2.0 (11 Nov 2026) maps to Crashlytics SDK 21.1.0 and Gradle plugin 3.0.8. Crashlytics 21.0.0 (7 Oct 2026) raised minSdk to API 24. [source](https://firebase.google.com/support/release-notes/android)
- Crashlytics 21.1.0 is marked as not requiring Google Play services. [source](https://firebase.google.com/docs/android/android-play-services)
- Google says Firebase may process data anywhere Google operates. No region is named for Crashlytics and no setting is given. [source](https://firebase.google.com/support/privacy)
- Retention of stack traces and identifiers is 90 days. [source](https://firebase.google.com/support/privacy)
- Setup requires Gradle 8.0, AGP 8.1.0 and Google services plugin 4.4.1. The page does not describe offline behaviour. [source](https://firebase.google.com/docs/crashlytics/android/get-started)
- The troubleshooting page implies unsent reports are cached on the device. [source](https://firebase.google.com/docs/crashlytics/troubleshooting)

Concerns:
- No fixed data region is stated, so the location of Indonesian shop data cannot be pinned.
- Behaviour during a 7-day offline period (cache size, send timing) is not documented on the pages read.

Assessment: Works on devices without Play services and is the lowest-effort option. Data location is not controllable.

Alternatives: Sentry (US or EU region), ACRA (self-hosted).

### Sentry Android SDK

For: crash reporting with R8 mapping upload and breadcrumbs.

- 8.68.0 is Latest (10 Dec 2026). 9.0.0-alpha.1 (9 Dec) is a pre-release that raises minSdk from 21 to 24 and the JVM build from Java 8 to Java 11. [source](https://github.com/getsentry/sentry-java/releases)
- The docs say minSdk is Android 5.0 for the 8.x line. [source](https://docs.sentry.io/platforms/android/)
- The SaaS service stores data in the US or the EU, and the choice cannot be changed later. [source](https://docs.sentry.io/organization/data-storage-location/)
- The Android page does not mention a Play services dependency or offline caching. [source](https://docs.sentry.io/platforms/android/)

Concerns:
- Offline caching is not documented on the page read. No Asia region is stated.

Assessment: Reasonable if a stated data region matters. Stay on 8.x.

Alternatives: Crashlytics (simpler, region not fixed).

### ACRA

For: a self-hosted crash reporter that sends to your own HTTP endpoint or mail.

- 5.14.2 is the newest. 5.14.0 and 5.14.1 failed to publish and should not be used. [source](https://github.com/ACRA/acra/releases)
- The setup page lists HTTP and mail senders, says nothing about Play services or minSdk, and still says Java 11. [source](https://www.acra.ch/docs/Setup)

Concerns:
- The setup page and the 5.14.2 release note disagree on the Java version.
- It needs your own report endpoint, which is extra backend work.

Assessment: Gives full data control but needs an ingest backend. Likely more than is needed at first.

Alternatives: Sentry (hosted or self-hosted), Crashlytics.

### Timber and Kermit

For: logging.

- Timber 5.0.1 is the latest stable. The README mentions only a 5.1.0-SNAPSHOT. [source](https://github.com/JakeWharton/timber)
- Timber's Maven metadata shows the last update in August 2021. [source](https://repo1.maven.org/maven2/com/jakewharton/timber/timber/maven-metadata.xml)
- Kermit 2.2.1 is the latest on Maven Central, updated 9 Dec 2026. [source](https://repo1.maven.org/maven2/co/touchlab/kermit/maven-metadata.xml)
- The Kermit site describes multiplatform logging with log writers and crash-reporter integration, without Android details. [source](https://kermit.touchlab.co/)

Concerns:
- Timber has had no release since 2021 and the README states no maintenance commitment.
- Kermit's Android behaviour is not documented on the landing page read.

Assessment: Timber is tiny and works, and a 20-line wrapper is the alternative if an unreleased-for-years dependency is not wanted. Kermit helps only if shared Kotlin logging across platforms is wanted. The stack of the Windows and Linux cashier is not decided, so that benefit is open. On 11 December 2026 the owner chose GPUI, a Rust UI framework, for that cashier, so no Kotlin code is shared with it and that benefit does not apply.

Alternatives: Kermit or Timber, whichever the apps do not pick.

### Google Play target API and 16 KB page size

For: the deadlines that decide the targetSdk and native-library packaging of releases on Play.

- Since 31 Aug 2026, new apps and updates must target API 36 or higher on Google Play. Existing apps must target API 35 or higher to stay available to new users on newer Android. The extension limit of 1 Nov 2026 has passed. [source](https://developer.android.com/google/play/requirements/target-sdk)
- Permanently private organisation-only apps are an exception. A multi-tenant product sold to many shops does not clearly qualify. [source](https://developer.android.com/google/play/requirements/target-sdk)
- From 1 Feb 2027 the 16 KB rule applies to apps targeting API 35 or higher on 64-bit devices. Updates without 16 KB support cannot be released on Play. [source](https://developer.android.com/guide/practices/page-sizes)
- A pure Kotlin or Java app, including all libraries and SDKs, already supports 16 KB. Any native library, for example a printer vendor SDK or an SQLite build, must be 16 KB aligned. [source](https://developer.android.com/guide/practices/page-sizes)
- AGP 9.5 lists API 37 as its maximum supported level. The Android 17 page exists but does not state a stable status or release date. [source](https://developer.android.com/about/versions/17)

Concerns:
- A Kotlin-only app avoids the 16 KB work unless a native dependency is added.

Assessment: A native Kotlin app can target API 36 or higher without trouble. Check that vendor SDKs and any native libraries are 16 KB aligned.

Alternatives: none named.

### Google Play publishing

For: how the apps reach production and testers on Play.

- Play releases are App Bundles. APKs are allowed only for apps created before August 2021. [source](https://support.google.com/googleplay/android-developer/answer/9859348)
- The first release enrols the app in Play App Signing, and the signing key is locked after an open-track release. [source](https://support.google.com/googleplay/android-developer/answer/9859348)
- Internal testing allows up to 100 testers per app. Closed testing uses lists or Groups. [source](https://support.google.com/googleplay/android-developer/answer/9845334)
- Personal accounts created after 13 Nov 2023 need 12 testers opted in for 14 days. The page does not mention organisation accounts. [source](https://support.google.com/googleplay/android-developer/answer/14151465)

Concerns:
- A sideload-only POS fleet may not use Play at all. The signing key choice must be made before the first release.

Assessment: Use internal and closed tracks for staged rollout to Play-enabled devices. Sideload channels need a separate update path.

Alternatives: vendor stores and sideload.

### Play in-app updates API

For: prompting users on Play-installed devices to update.

- It is supported on Android 5.0 or higher for phones, tablets and ChromeOS. [source](https://developer.android.com/guide/playcore/in-app-updates)
- Library version 2.1.0 is shown as latest on Maven. Maven lists only 2.0.0, 2.0.1 and 2.1.0, and its last-updated date is 22 May 2023. [source](https://dl.google.com/android/maven2/com/google/android/play/app-update/maven-metadata.xml)
- Updates can carry a priority from 0 to 5 set through the Play Developer API. [source](https://developer.android.com/guide/playcore/in-app-updates/kotlin-java)

Concerns:
- The pages read do not say it works only for Play-installed apps, but it is described as a Play Core feature. It will not update sideloaded or vendor-store installs.

Assessment: Useful only on Play-enabled devices. The cashier fleet likely needs a second path.

Alternatives: PackageInstaller self-update for APK installs.

### Sunmi app store and developer portal

For: distribution and device management for Sunmi all-in-one POS.

- Sunmi's developer journey starts by registering as a partner, and the page links to an App Release store. [source](https://developer.sunmi.com/en/)
- The portal lists Remote Management but does not say whether it covers APK install or OTA. [source](https://developer.sunmi.com/en/)

Concerns:
- Review steps, gray release and fees are not on the page read.

Assessment: Plan a partner account and treat the store as a secondary channel until its rules are confirmed.

Alternatives: sideload with self-update, which is subject to developer verification.

### iMin AppStore

For: distribution to iMin devices, with forced upgrade.

- Devices are bound to a partner account at sale. [source](https://oss-sg.imin.sg/docs/en/AppStore.html)
- Submissions are reviewed and can be deployed to all models or through grayscale by serial number. [source](https://oss-sg.imin.sg/docs/en/AppStore.html)
- Upgrades are manual, with a Note mode and a Force mode. [source](https://oss-sg.imin.sg/docs/en/AppStore.html)

Concerns:
- The page does not describe fees, approval times or remote install.

Assessment: A workable channel for iMin units, including forced upgrades. Fees are unknown.

Alternatives: sideload with self-update, which is subject to developer verification.

### Self-update of an APK installed outside Play

For: how an app updates itself when installed from a vendor store or sideloaded.

- Any app can stream APKs through a PackageInstaller session, but the commit may need user action. [source](https://developer.android.com/reference/android/content/pm/PackageInstaller)
- The install-unknown-apps permission is REQUEST_INSTALL_PACKAGES. [source](https://developer.android.com/reference/android/Manifest.permission)
- Silent self-update needs setRequireUserAction(NOT_REQUIRED), updating itself, the UPDATE_PACKAGES_WITHOUT_USER_ACTION permission, and a minimum target API of the installed app that depends on the Android version. The docs say the user-action exemption can change. [source](https://developer.android.com/reference/android/content/pm/PackageInstaller.SessionParams)
- Play Protect checks apps from other sources and may ask to send unknown apps to Google. [source](https://support.google.com/android/answer/2812853)
- The PackageInstaller reference includes developer-verification failure statuses that can force a user-action prompt for REQUEST_INSTALL_PACKAGES installers. [source](https://developer.android.com/reference/android/content/pm/PackageInstaller)
- Device owner sessions install without user action per the PackageInstaller page. [source](https://developer.android.com/reference/android/content/pm/PackageInstaller)

Concerns:
- Silent update depends on the Android version and the target API of the installed app, so Android 10 devices may still show a prompt.
- Play Protect may show prompts for an app it does not know.

Assessment: Feasible with signed APKs and a version check against the backend. Cashier staff may see install prompts on some devices.

Alternatives: vendor-store forced upgrade (iMin, Sunmi), MDM or device owner.

### Android developer verification

For: the platform rule that affects installing and updating any app, including sideloaded APKs, on certified devices.

- Since 30 Sep 2026 verification is live in Indonesia, Brazil, Singapore and Thailand on certified Android devices, with global expansion in 2027. [source](https://developer.android.com/developer-verification/guides)
- In the first phase the system checks installs from the listed stores (Google Play, Honor, OPPO, Samsung, Transsion, vivo, Xiaomi). The Sunmi and iMin stores are not listed. [source](https://developer.android.com/developer-verification/guides)
- Apps distributed only outside Play register in the Android Developer Console with identity verification and package-name registration. [source](https://developer.android.com/developer-verification/guides)
- Unregistered apps are unavailable for new installation on certified devices in those countries. An advanced sideload flow exists, and the support page does not say whether updates to already-installed apps are blocked. [source](https://support.google.com/android-developer-console/answer/16561738)
- The limited distribution path (50 devices, no identity check) is for students and hobbyists. [source](https://developer.android.com/developer-verification/guides)
- Apps from an organisation's own store on managed devices are exempt. [source](https://support.google.com/android-developer-console/answer/16561738)

Concerns:
- The package name and signing key must be registered, or sideloaded installs on certified devices may fail in Indonesia.
- Whether Sunmi and iMin units count as certified devices is not established.

Assessment: Handle this before any APK pilot outside Play in Indonesia. Register the organisation, the packages and the signing key.

Alternatives: distribute through Google Play, where registration is automatic through Play Console.

### Google Play Payments policy and web-only billing

For: deciding what the Android apps may say about the web subscription. Payments inside the apps are manual tenders at launch, so no payment gateway is involved.

- Apps may be consumption-only even when part of a paid service. [source](https://support.google.com/googleplay/android-developer/answer/10281818)
- Communicating about other purchase options outside the app is allowed. Inside the app, do not lead users to another payment method. Platform parity is not required. [source](https://support.google.com/googleplay/android-developer/answer/10281818)
- The article has no text on business versus consumer apps. The policy lists business productivity software among categories that generally use billing. [source](https://support.google.com/googleplay/android-developer/answer/10281818)

Concerns:
- Administrative links are allowed only if they do not lead to an alternate payment method, so even an account page needs care.
- No business-customer exception is stated.

Assessment: The owner decision (no prices, no purchase links, sign-in only) matches the documented consumption-only route. A locked-device screen should say only "contact your administrator".

Alternatives: none named.

## Changed since the earlier project research

- Play Protect. The earlier research did not look at Play Protect friction for sideloaded APKs. Now: Play Protect scans apps from other sources and may ask to send unknown apps to Google ([link](https://support.google.com/android/answer/2812853)). The larger new item is Android developer verification, enforced from 30 Sep 2026 in Indonesia ([link](https://developer.android.com/developer-verification/guides)).
- Sunmi App Store. The earlier research said, from a search summary only, that submission needs a partner account with review and gray release. Now: the developer portal confirms partner registration, but review and gray release were not on the page opened ([link](https://developer.sunmi.com/en/)).
- iMin App Store. The earlier research found no submission rules, fees or approval time. Now: the rules are found (partner account, review, grayscale deployment, force upgrade). Fees and approval time are still not shown ([link](https://oss-sg.imin.sg/docs/en/AppStore.html)).
- Play in-app updates in Tauri. The earlier research found no Play in-app updates plugin for Tauri. This was not rechecked, and Tauri is closed by the 11 December 2026 decision for Kotlin and Jetpack Compose. For the native Play library, com.google.android.play:app-update 2.1.0 has a Maven last-updated date of 22 May 2023 ([link](https://dl.google.com/android/maven2/com/google/android/play/app-update/maven-metadata.xml)).

## Not established

- Whether Hilt 2.61 and androidx.hilt 1.4.0 work with Kotlin 2.5.0 and KSP 2.3.15 together was not checked. Only the separate minimums were read.
- The UI-state page that names StateFlow as the recommended holder was not read. Only the architecture overview and the ViewModel scoping page were read.
- Release dates for several GitHub entries (Sentry, ACRA, gradle/actions, android-emulator-runner) show day and month only. The year is not shown on the pages read.
- The GitHub API returned 403 for detekt, ktlint, ktfmt, Spotless, JUnit and android-junit5 release lists. Versions for those come from Maven metadata, so their release dates are Maven last-updated values.
- The JUnit Jupiter 6.1.3 release date and changelog were not read.
- The detekt 2.0.0-alpha.7 breaking changes (Java 17, Gradle 8.14, AGP 8.8.2 and removal of the compiler plugin) were not verified on a page read.
- What changed in ktlint 2.0.0, and which Kotlin versions it supports, was not read.
- Crashlytics offline caching limits during 7 days offline, Sentry offline caching and ACRA offline behaviour were not found in the pages read.
- No vendor statement was found on whether Sunmi or iMin devices are certified Android devices for developer verification. Whether updates to already installed unregistered apps are blocked is not stated.
- No vendor statement was read on whether emulators can reproduce Sunmi or iMin printer hardware.
- No source was read on whether Robolectric and Compose UI tests require JUnit 4 rules, or on Koin resolution errors appearing at runtime.
- Sunmi App Store review rules, fees and gray release, and iMin store fees and approval times were not found.
- Whether GitHub's hardware-accelerated emulator runners apply to private repositories was not stated in the changelog.
- Maestro support for API 35 and 36 after Q2 2026 is not confirmed. Its license and runtime requirements were not on the page read.
- No Hilt, Koin or Metro APK size or memory comparison for 3 GB devices was found.
- Play Console behaviour for private or enterprise-only distribution of a multi-tenant business app was not researched.
- Whether the Metro 1.6.0 release includes companion blocks was not confirmed on the release list.
- The release date of AGP 9.5.3 and the stable status and release date of Android 17 (API 37) are not shown on the pages read.
