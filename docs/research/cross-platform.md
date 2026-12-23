# Sharing code with other platforms: Kotlin Multiplatform, Compose Multiplatform and a shared Rust core

**Partly superseded.** The owner replaced Astryx with the Lumio Design System on 18 December 2026 ([design-system.md](../design-system.md)). The parts of this file about Astryx no longer apply. The rest stands.

Checked on 11 December 2026 for the Lumio Android apps. Each fact links to the page it comes from. A sentence marked "assessment" is a judgement, not a sourced fact.

## Takeaway

- The owner decided on 11 December 2026 that the Android apps use Kotlin and Jetpack Compose. Kotlin Multiplatform and Compose Multiplatform desktop are both listed Stable for Desktop (JVM) ([supported platforms](https://kotlinlang.org/docs/multiplatform/supported-platforms.html)). Assessment: sharing Android code with a Windows and Linux cashier pays off only if that cashier is also written in Kotlin, and that stack is not decided. On 11 December 2026 the owner chose GPUI, a Rust UI framework, for that cashier, so the Kotlin Multiplatform and Compose Multiplatform routes in this file no longer apply to it.
- The Compose Multiplatform compatibility page lists Windows 10 (x86-64, arm64), Ubuntu 20.04 (x86-64, arm64) and macOS 13 arm64, and a desktop build bundles a JVM ([compatibility](https://kotlinlang.org/docs/multiplatform/compose-compatibility-and-versioning.html)). Other Linux distributions are not listed there. No official memory or installer-size figure was found in the pages read ([release notes](https://api.github.com/repos/JetBrains/compose-multiplatform/releases/tags/v1.13.0)). Assessment: low-end Windows PC behaviour needs a measurement before the owner relies on it.
- Native Wayland support in Compose Desktop is unconfirmed ([see Not established](#not-established)). Assessment: test on the real Linux image first.
- The Gradle plugin cannot cross-compile, builds only .deb and .rpm on Linux, and has no built-in updater ([distribution page](https://kotlinlang.org/docs/multiplatform/compose-native-distribution.html)). Assessment: with the Gradle plugin alone, a Kotlin desktop cashier needs a CI runner per OS and a separate update plan. Conveyor avoids the runner per OS but needs a commercial licence and its Linux update path is narrow.
- Room 3.0.3 is stable and runs on Android and JVM desktop, but 3.0.0 shipped only on 1 July 2026 ([Room 3 releases](https://developer.android.com/jetpack/androidx/releases/room3)). No page read says whether encryption works with it. Assessment: the 7-day offline ledger makes this the first thing to prove.
- A shared Rust core through UniFFI has had breaking changes in 0.32 and 0.33 ([changelog](https://raw.githubusercontent.com/mozilla/uniffi-rs/main/CHANGELOG.md)). Gobley has had no release since 8 October 2025 ([releases](https://api.github.com/repos/gobley/gobley/releases?per_page=5)). Assessment: this is the heaviest sharing route and the least proven.
- The OpenAPI document is the shared contract on every route. The Kotlin generator documents old dependency versions ([generator docs](https://openapi-generator.tech/docs/generators/kotlin/)). Assessment: generated models plus a small hand-written Ktor client is the safer layer.
- Published precedent for one Kotlin codebase on Android and Windows POS exists but is thin, and no account found covers Linux ([case studies](https://kotlinlang.org/case-studies/?type=multiplatform)).

## Versions checked

| Component | Latest stable | Released | Maturity |
|---|---|---|---|
| Kotlin | 2.5.0 | 2 December 2026 | stable |
| Compose Multiplatform | 1.13.0 | 1 December 2026 | stable (Desktop JVM stable, Wasm beta) |
| Gradle | 9.9.4 | 10 December 2026 | stable |
| Android Gradle Plugin (AGP) | 9.5.3 | not established | stable |
| KSP | 2.3.15 | 3 December 2026 | stable |
| Room 3 (androidx.room3) | 3.0.3 | 9 September 2026 | stable |
| Room 2.8 | 2.8.5 | 9 September 2026 | stable |
| androidx.sqlite | 2.7.1 | 9 September 2026 | stable |
| SQLCipher for Android | 4.21.0 | 1 December 2026 | not established |
| DataStore | 1.3.0 | 21 October 2026 | stable |
| Lifecycle and ViewModel | 2.11.1 | 18 November 2026 | stable |
| Navigation 2.10 | 2.10.2 | 23 September 2026 | stable, maintenance mode |
| Navigation 3 | 1.2.2 | 18 November 2026 | stable |
| Paging | 3.5.3 | 12 October 2026 | stable |
| Ktor client | 3.6.2 | 25 November 2026 | stable |
| kotlinx-serialization-json | 1.13.0 | not established | not established |
| OkHttp | 5.5.1 | not established | not established |
| SQLDelight | 2.4.1 | 6 October 2026 | stable |
| jSerialComm | 2.11.4 | 4 November 2025 | stable |
| escpos-coffee | 4.1.0 | 21 June 2021 | not established |
| usb4java | 1.3.0 | 21 October 2018 | not established |
| hid4java | 0.8.0 | 14 April 2024 | stable |
| JNA | 5.19.1 | not established | not established |
| UniFFI | 0.33.0 | 25 November 2026 (the changelog heading says 20 November) | stable, version 0.x |
| Gobley | 0.3.7 | 8 October 2025 | not established |
| utoipa | 6.0.0 | 22 September 2026 | stable |
| OpenAPI Generator | 7.28.0 on Maven Central and GitHub, a newer 8.x line is reported but not checked | 26 November 2026 | stable |
| Fabrikt | 30.0.0 | 8 December 2026 | not established |
| Style Dictionary | 5.8.0 | not established | not established |

## Findings

### Kotlin Multiplatform and the Kotlin toolchain

Language and build toolchain for sharing code between the Android apps and a possible Kotlin desktop cashier. It is also the base of the multiplatform Jetpack libraries below.

- Kotlin 2.5.0 is the newest stable release. Maven Central shows it as the release, and the what's-new page says "Released: December 2, 2026" ([Maven metadata](https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-stdlib/maven-metadata.xml), [what's new](https://kotlinlang.org/docs/whatsnew25.html)).
- The what's-new page footer shows 8 December 2026 ([what's new](https://kotlinlang.org/docs/whatsnew25.html)).
- Kotlin 2.5.0 is fully compatible with Gradle 8.14 through 9.8.1 and needs AGP 8.8.2 or newer. Running the compiler on a JDK below 17 is a compilation error that the flag -Xallow-pre-17-runtime-jdk bypasses until Kotlin 2.5.20, where JDK 17 becomes mandatory ([what's new](https://kotlinlang.org/docs/whatsnew25.html)).
- The newest Gradle is 9.9.4, built on 10 December 2026 ([Gradle versions](https://services.gradle.org/versions/current)). The newest AGP listed is 9.5.3, which needs Gradle 9.6.0 or newer ([AGP release notes](https://developer.android.com/build/releases/gradle-plugin)).
- The supported-platforms page, dated 10 September 2025, lists KMP core as Stable on Android, iOS, Desktop (JVM) and Web via Kotlin/JS, and Beta on Web via Kotlin/Wasm. It has one Desktop (JVM) row and no separate Windows or Linux rows ([supported platforms](https://kotlinlang.org/docs/multiplatform/supported-platforms.html)).
- The same page says KMP supports more native platforms than it lists ([supported platforms](https://kotlinlang.org/docs/multiplatform/supported-platforms.html)).
- The Kotlin 2.5.0 notes mark the new multiplatform compilation scheme and the new publication format as Experimental ([what's new](https://kotlinlang.org/docs/whatsnew25.html)).
- The supported-platforms page still shows Wasm as Beta, while Kotlin 2.5.0 announces Wasm as Stable, so the page lags the release notes. This does not affect Android or desktop ([supported platforms](https://kotlinlang.org/docs/multiplatform/supported-platforms.html)).

Concerns:
- The Stable Desktop (JVM) entry does not say whether Windows and Linux are tested equally.
- Kotlin 2.5.0 shipped one day after Compose Multiplatform 1.13.0, which is built on Kotlin 2.4.20, so the pair must be checked at project start.
- Kotlin 2.5 raises the AGP floor to 8.8.2, so the Android build needs a deliberate Gradle, AGP and Kotlin version matrix. The newest Gradle (9.9.4) sits above the range Kotlin 2.5.0 lists.

Assessment: KMP on the JVM and Android is stable and fits one developer who wants to share a domain and sync layer with a Kotlin desktop cashier. It does nothing for a Tauri and React desktop.

Alternatives: a Rust core through UniFFI, or contract-only sharing (OpenAPI, tokens, test vectors) with no shared runtime code.

### Compose Multiplatform for Android and desktop

UI toolkit that would let the Android cashier and a Windows or Linux cashier share one Compose UI. On Android alone it is plain Jetpack Compose, which the owner has already chosen. Running the React components of Astryx in a WebView as a way to share UI is closed by the 11 December decision.

- Version 1.13.0 is a normal GitHub release published 2026-12-01. Version 1.13.0-rc01 was 2026-11-18 and 1.12.2 was 2026-10-15 ([releases](https://api.github.com/repos/JetBrains/compose-multiplatform/releases?per_page=6)).
- Version 1.13.0 upgrades Kotlin to 2.4.20 and bundles Lifecycle 2.11.0, Navigation 2.10.0, Navigation3 1.2.0, Material3 1.5.0 and Material3 Adaptive 1.4.0-alpha01 ([1.13.0 notes](https://api.github.com/repos/JetBrains/compose-multiplatform/releases/tags/v1.13.0)).
- The 1.13.0 note raises the Android minimum SDK to 24 and requires compileSdk 37.1. The compatibility page still lists Android 5.0 (API 21), so the two pages disagree ([1.13.0 notes](https://api.github.com/repos/JetBrains/compose-multiplatform/releases/tags/v1.13.0), [compatibility](https://kotlinlang.org/docs/multiplatform/compose-compatibility-and-versioning.html)). Both values are below the project's Android 10 floor.
- Desktop breaking changes in 1.13.0: AlignedToScreen and CenteredOnScreen were renamed, libraries using the experimental DragAndDropTransferAction need recompiling, and JRE fonts are stripped from distributables by default. Skottie is no longer bundled ([1.13.0 notes](https://api.github.com/repos/JetBrains/compose-multiplatform/releases/tags/v1.13.0)).
- Version 1.13 adds AppCDS and AOT start-up caches for desktop and an opt-in smoother live resize on Windows (Direct3D) that "will eventually become the default" ([what's new in 1.13](https://kotlinlang.org/docs/multiplatform/whats-new-compose-113.html)).
- The compatibility page lists Windows 10 (x86-64, arm64), Ubuntu 20.04 (x86-64, arm64) and macOS 13 arm64, JDK 11 or later to run, JDK 17 or later to package, and 64-bit only ([compatibility](https://kotlinlang.org/docs/multiplatform/compose-compatibility-and-versioning.html)).
- Desktop (JVM) is Stable and Web via Kotlin/Wasm is Beta ([supported platforms](https://kotlinlang.org/docs/multiplatform/supported-platforms.html)).
- Version 1.12 added an experimental v2 window and dialog API for desktop, so desktop window APIs are still moving ([what's new in 1.12](https://kotlinlang.org/docs/multiplatform/whats-new-compose-112.html)).
- The only official memory statement is that 1.13 disables Swing double buffering to reduce memory use ([1.13.0 notes](https://api.github.com/repos/JetBrains/compose-multiplatform/releases/tags/v1.13.0)).

Concerns:
- A desktop build bundles a JVM and no official idle-memory or installer-size figure was found, so low-end Windows PC behaviour is unmeasured.
- The page lists Windows 10 and Ubuntu 20.04 as the Windows and Linux systems, so other Linux distributions are not covered by the page.

Assessment: this is stable on Android and desktop JVM and fits if the whole Kotlin side is one Compose UI. It conflicts with a Tauri and React desktop and brings a bundled JVM, so it is a real option only while the Windows and Linux stack stays open.

Alternatives: Tauri v2 with React on desktop, sharing only contracts with the Kotlin apps. Flutter for the desktop was not re-checked, and Flutter as the Android stack is closed by the 11 December decision.

### Compose Desktop on Linux: Wayland and X11

Decides whether a Compose desktop cashier runs natively on current Linux desktops.

- The 1.13 and 1.12 desktop sections of the release notes do not mention Linux, X11 or Wayland ([1.13](https://kotlinlang.org/docs/multiplatform/whats-new-compose-113.html), [1.12](https://kotlinlang.org/docs/multiplatform/whats-new-compose-112.html)).
- The compatibility page lists Ubuntu 20.04 on x86-64 and arm64 and says nothing about Wayland ([compatibility](https://kotlinlang.org/docs/multiplatform/compose-compatibility-and-versioning.html)).
- The Skiko repository is active, with issues updated on 2026-12-09 and 2026-12-10. The issues in that list were about web, Android and tests, not Wayland ([Skiko issues](https://api.github.com/repos/JetBrains/skiko/issues?state=all&per_page=5&q=wayland)).

Concerns:
- No official 2026 page confirms or denies native Wayland for Compose Desktop.
- Whether a Compose app runs through XWayland, and how it handles fractional scaling, is not established.

Assessment: for a cashier on a fixed Linux image, an X11 or XWayland route may be acceptable. It must be proven on the actual target Linux build.

Alternatives: Tauri v2 on WebKitGTK, whose Wayland behaviour was not checked.

### Compose Desktop packaging, installers and Conveyor

How a Compose desktop cashier becomes a Windows and Linux installer.

- The Gradle plugin produces Windows .exe and .msi, Linux .deb and .rpm, and macOS .dmg and .pkg through jpackage. AppImage is not mentioned ([distribution page](https://kotlinlang.org/docs/multiplatform/compose-native-distribution.html)).
- Packaging needs JDK 17 or later ([distribution page](https://kotlinlang.org/docs/multiplatform/compose-native-distribution.html)).
- Cross-compilation is not supported. Each format must be built on its own OS ([distribution page](https://kotlinlang.org/docs/multiplatform/compose-native-distribution.html)).
- The plugin does not detect needed jlink modules, so a missing one shows up as ClassNotFoundException at runtime. The setting includeAllModules = true avoids it at a size cost ([distribution page](https://kotlinlang.org/docs/multiplatform/compose-native-distribution.html)).
- ProGuard is built in. Release builds optimise with obfuscation off by default. AppCDS and AOT start-up modes need JDK 19, 21 and 25 ([distribution page](https://kotlinlang.org/docs/multiplatform/compose-native-distribution.html)).
- The plugin has no auto-updater. It offers an upgradeUuid for Windows installer upgrades and points to Conveyor for online updates ([distribution page](https://kotlinlang.org/docs/multiplatform/compose-native-distribution.html)).
- Conveyor builds self-upgrading packages for Windows, macOS and Linux for JVM, Electron and Flutter apps, and can build and sign for every OS from one machine ([Conveyor](https://conveyor.hydraulic.dev/)).
- The site lists silent background updates, update on launch and delta updates ([Conveyor](https://conveyor.hydraulic.dev/)).
- The JVM tutorial shows a Compose Desktop project path and the commands make windows-app and make linux-app ([tutorial](https://conveyor.hydraulic.dev/latest/tutorial/hare/jvm/)).
- The same tutorial says Linux updates work through apt on Debian-derived distributions and otherwise there is no automatic update. The page is an older docs version and may be out of date ([tutorial](https://conveyor.hydraulic.dev/latest/tutorial/hare/jvm/)).
- Conveyor is free for projects under an OSI-approved licence. Commercial use needs a licence once the update-site URL is not localhost ([pricing](https://hydraulic.dev/pricing.html)). JetBrains says the same about non-open-source projects ([distribution page](https://kotlinlang.org/docs/multiplatform/compose-native-distribution.html)).

Concerns:
- With the Gradle plugin alone, Windows and Linux installers force a CI matrix with a runner for each OS. Conveyor avoids this but needs a commercial licence.
- Only .deb and .rpm exist for Linux, so the target distribution must be fixed in advance.
- No current Conveyor version or release date was readable, so its maintenance pace is unknown.
- Conveyor's Linux update path on the page read is limited to apt on Debian-derived systems.

Assessment: this is workable for a small team with CI runners for both OSes. It is more build and update plumbing than the Tauri bundler.

Alternatives: a Squirrel-style updater, which one published Compose desktop POS uses on Windows only, or the Tauri updater.

### Room 3, Room 2.8 and androidx.sqlite

Local database for the offline-first cashier. Room 3 is the multiplatform line that also runs on a JVM desktop.

- The Room 3 release page shows 3.0.3 as stable and 3.1.0-alpha04 (18 November 2026) as the only pre-release. Version 3.0.0 shipped on 1 July 2026, 3.0.1 on 29 July, 3.0.2 on 26 August and 3.0.3 on 9 September ([Room 3 releases](https://developer.android.com/jetpack/androidx/releases/room3)).
- Room 3 breaks from Room 2.x. It has a new package androidx.room3, no SupportSQLite APIs except through room3-sqlite-wrapper, coroutine-based operations, Kotlin code generation only, and KSP required. A SQLiteDriver is required to build a database ([Room 3 releases](https://developer.android.com/jetpack/androidx/releases/room3)).
- The KMP guide shows a JVM desktop database builder and recommends BundledSQLiteDriver, which includes SQLite compiled from source ([KMP guide](https://developer.android.com/kotlin/multiplatform/room)).
- Outside Android all DAO functions must be suspend or return a Flow. createFromAsset, createFromFile, createFromInputStream, setAutoCloseTimeout, enableMultiInstanceInvalidation and setQueryCallback are not available ([KMP guide](https://developer.android.com/kotlin/multiplatform/room)).
- The guide's dependency snippet pins room3 at 3.1.0-alpha04. The guide has no encryption section. Room KMP is therefore not alpha only, because stable 3.0.3 exists ([KMP guide](https://developer.android.com/kotlin/multiplatform/room), [Room 3 releases](https://developer.android.com/jetpack/androidx/releases/room3)).
- Room 2.8.5 (9 September 2026) is the newest stable 2.x. Room 2.7.0 (9 April 2025) made Room a KMP library for Android, iOS, JVM desktop, native Mac and native Linux ([Room 2 releases](https://developer.android.com/jetpack/androidx/releases/room)).
- With Room 3, a PagingSource return type needs the converter from room3-paging ([Room 3 releases](https://developer.android.com/jetpack/androidx/releases/room3)).
- androidx.sqlite 2.7.1 is stable (9 September 2026). Version 2.6.0 raised the library minSdk from 21 to 23 and added BundledSQLiteDriver.addExtension. The bundled driver supports Linux ARM64 on JVM desktop and can load its native library from a path set by a system property ([sqlite releases](https://developer.android.com/jetpack/androidx/releases/sqlite)).
- Gradle metadata problems that resolved the JVM target to the Android variant were fixed in 2.5.0-rc01 ([sqlite releases](https://developer.android.com/jetpack/androidx/releases/sqlite)).
- SQLCipher for Android is at 4.21.0 (2026-12-01) ([Maven metadata](https://repo1.maven.org/maven2/net/zetetic/sqlcipher-android/maven-metadata.xml)). KSP is at 2.3.15 (2026-12-03) ([KSP releases](https://api.github.com/repos/google/ksp/releases?per_page=5)).

Concerns:
- Room 3 drops SupportSQLite, so an encryption layer built on it needs the wrapper artifact or a driver-based path. No page read says which works.
- Room 3 is five months stable and the guide still shows an alpha version.
- Autoclose, multi-instance invalidation and pre-packaged database APIs are Android-only.

Assessment: Room 3.0.3 is a reasonable choice for one developer and shares with a Kotlin desktop if that is ever chosen. How much a young major version is tolerable for a 7-day offline ledger is the owner's risk call, with Room 2.8.5 as the older line.

Alternatives: Room 2.8.5 or SQLDelight 2.4.1.

### SQLDelight

SQL-first multiplatform database layer and an alternative to Room on Android and JVM desktop.

- Maven Central lists 2.4.1 (2026-10-06) for the runtime and the sqlite-driver artifacts. The version 2.4.0 had rc1 and rc2 before it ([Maven metadata](https://repo1.maven.org/maven2/app/cash/sqldelight/runtime/maven-metadata.xml)).
- The changelog dates 2.4.1 at 2026-10-06, needs Gradle 8.2.1 or newer and does not state a Kotlin version ([changelog](https://raw.githubusercontent.com/sqldelight/sqldelight/master/CHANGELOG.md)).
- The docs list SQLite targets for Android, Native, JVM and JavaScript and an experimental H2 dialect. The page footer shows 2023, so the docs site is not freshly dated ([docs](https://sqldelight.github.io/sqldelight/latest/)).

Concerns:
- Repository health (open issues, last commit) and current maintainers were not established.

Assessment: this is a credible alternative, but Room 3 is the first-party route and SQLDelight adds a second SQL tooling system for one developer.

Alternatives: Room 3.

### DataStore, Lifecycle, Navigation and Paging

Settings storage, state holders, screen navigation and paged lists. All have multiplatform targets that matter only if a Kotlin desktop is chosen.

- DataStore 1.3.0 is stable (21 October 2026) with no pre-release current. It has worked in Kotlin Multiplatform projects since the 1.1 line. The datastore-tink artifact with AeadSerializer encrypts content on JVM and Android ([DataStore releases](https://developer.android.com/jetpack/androidx/releases/datastore)).
- Lifecycle 2.11.1 is stable (18 November 2026). ViewModel-Compose and ViewModel-Navigation3 support all KMP targets since 2.11.0. JVM targets arrived in 2.9.2, and on non-JVM platforms ViewModelProvider without a factory throws. The 2.12.0 line deprecates the lifecycle-compiler annotation processor ([Lifecycle releases](https://developer.android.com/jetpack/androidx/releases/lifecycle)).
- Navigation 2.10.2 is stable (23 September 2026) and the library "is in maintenance mode". Version 2.10.0 added desktop, linux, macOS, iOS, javascript, WASM, watchos and tvos to the common, runtime and testing modules. Version 2.9.0-rc01 had removed non-Android targets because they did not work ([Navigation releases](https://developer.android.com/jetpack/androidx/releases/navigation)).
- Navigation 3 1.2.2 is stable (18 November 2026) with 1.3.0-alpha06 as the alpha. Its release page shows a latest-update date of 2 December 2026, which is a different date from the 1.2.2 entry. The runtime has JVM, Linux, iOS, macOS, MinGW and web targets ([Navigation 3 releases](https://developer.android.com/jetpack/androidx/releases/navigation3)).
- The note that the androidx Navigation3 UI artifact has no KMP targets comes from an entry dated 27 August 2025 and concerns the androidx artifact only. JetBrains publishes org.jetbrains.androidx.navigation3:navigation3-ui 1.2.0 as stable (Maven lastUpdated 2026-10-23) ([Navigation 3 releases](https://developer.android.com/jetpack/androidx/releases/navigation3), [JetBrains artifact](https://repo1.maven.org/maven2/org/jetbrains/androidx/navigation3/navigation3-ui/maven-metadata.xml)).
- Compose Multiplatform 1.13.0 lists Navigation3 1.2.0 in its bundled libraries ([1.13.0 notes](https://api.github.com/repos/JetBrains/compose-multiplatform/releases/tags/v1.13.0)).
- Paging 3.5.3 is stable (12 October 2026). paging-common, paging-testing and paging-compose support JVM, Native and Web, while paging-runtime stays Android only ([Paging releases](https://developer.android.com/jetpack/androidx/releases/paging)).

Concerns:
- Lifecycle 2.11 needs Compose UI 1.7.0 or newer for LocalLifecycleOwner.
- Navigation 2.10 is the legacy line.
- Whether Navigation 3 works on Compose desktop was not tested.
- The newest Paging build is the 3.6.0-alpha01 line, and the stable pairing is 3.5.3.

Assessment: Navigation 3 is the sensible default for a new Compose app. Paging suits large catalogues, while a few thousand products may need only a plain limited query, which is lighter on 3 GB devices. DataStore fits settings and counters but not the sale queue.

Alternatives: Navigation 2.10, Voyager or Decompose (third-party, not researched), plain LIMIT and OFFSET queries with Flow, or a Room table for settings.

### Ktor client and the OpenAPI contract

HTTP client for the REST API and server-sent events, and the generated client from the OpenAPI document.

- Ktor 3.6.2 is the release on Maven Central (2026-11-25). Backports 3.1.4, 3.2.4 and 3.5.3 followed on 2026-12-02 ([Maven metadata](https://repo1.maven.org/maven2/io/ktor/ktor-client-core/maven-metadata.xml)). The 3.1.4 notes list security fixes, so older 3.x lines still get backports ([releases](https://api.github.com/repos/ktorio/ktor/releases?per_page=4)).
- CIO and OkHttp engines support both JVM and Android. Java and Apache5 engines are JVM only. WebSockets work on CIO, OkHttp and Java, not Apache5 ([engines](https://ktor.io/docs/client-engines.html)).
- The client has an SSE plugin that needs only ktor-client-core. The page shows it with CIO and does not state its stability or supported engines ([SSE page](https://ktor.io/docs/client-server-sent-events.html)).
- utoipa 6.0.0 is the newest stable (2026-09-22) and generates OpenAPI 3.1 ([crates.io](https://crates.io/api/v1/crates/utoipa), [README](https://raw.githubusercontent.com/juhaku/utoipa/master/README.md)).
- OpenAPI Generator 7.28.0 is the release on Maven Central (2026-11-26) ([Maven metadata](https://repo1.maven.org/maven2/org/openapitools/openapi-generator/maven-metadata.xml)). Other sources, not checked, report a newer 8.x line ([GitHub releases](https://api.github.com/repos/OpenAPITools/openapi-generator/releases?per_page=5)).
- The kotlin generator is listed as stable. Its multiplatform library is documented as Ktor 1.6.7 with Kotlinx Serialization 1.2.1. The default jvm-okhttp4 library uses OkHttp 4.2.0 with Moshi 1.8.0 ([generator docs](https://openapi-generator.tech/docs/generators/kotlin/)).
- The current releases are Ktor 3.6.2, kotlinx-serialization-json 1.13.0 and OkHttp 5.5.1 ([Ktor](https://repo1.maven.org/maven2/io/ktor/ktor-client-core/maven-metadata.xml), [serialization](https://repo1.maven.org/maven2/org/jetbrains/kotlinx/kotlinx-serialization-json/maven-metadata.xml), [OkHttp](https://repo1.maven.org/maven2/com/squareup/okhttp3/okhttp/maven-metadata.xml)).
- Fabrikt 30.0.0 (2026-12-08) is a further Kotlin generator. It was not assessed ([Fabrikt releases](https://api.github.com/repos/cjbooms/fabrikt/releases?per_page=5)).

Concerns:
- Whether the SSE plugin is stable and which engines support it is not stated, and the live owner dashboard on the phone depends on SSE.
- The generator's documented dependencies are years behind current ones, so generated clients may need overrides or custom templates.
- OpenAPI 3.1 output from utoipa was not tested against the Kotlin generators.

Assessment: Ktor fits Android and a JVM desktop. Reconnect behaviour and background limits against the backend's stream must be tested on OkHttp and CIO. A hand-written Ktor client over generated models is safer than the generated HTTP layer.

Alternatives: OkHttp with okhttp-sse (Android-native, not multiplatform, not researched) or the generated client.

### Printer and peripheral libraries for a JVM desktop cashier

These matter only if the Windows and Linux cashier is a JVM app. The Android apps need their own printer paths anyway.

- jSerialComm 2.11.4 (2025-11-04) is the Maven release. It ships a JAR with native code included and can load a pre-extracted native library from a folder. Its README lists Windows and Linux notes and ARM architectures but gives no support statement ([Maven metadata](https://repo1.maven.org/maven2/com/fazecast/jSerialComm/maven-metadata.xml), [README](https://raw.githubusercontent.com/Fazecast/jSerialComm/master/README.md)).
- escpos-coffee 4.1.0 was last updated 2021-06-21 ([Maven metadata](https://repo1.maven.org/maven2/com/github/anastaciocintra/escpos-coffee/maven-metadata.xml)). It writes to any OutputStream, has PrinterOutputStream for Java print services, and supports images with dithering. It does not mention serial ([README](https://raw.githubusercontent.com/anastaciocintra/escpos-coffee/master/README.md)).
- usb4java 1.3.0 was last updated 2018-10-21. It is a libusb 1.0 library with pre-compiled native libraries for Linux, Windows and macOS ([Maven metadata](https://repo1.maven.org/maven2/org/usb4java/usb4java/maven-metadata.xml), [README](https://raw.githubusercontent.com/usb4java/usb4java/master/README.md)).
- hid4java 0.8.0 (2024-04-14) supports USB HID devices through JNA and does not say whether printers work ([Maven metadata](https://repo1.maven.org/maven2/org/hid4java/hid4java/maven-metadata.xml), [README](https://raw.githubusercontent.com/gary-rowe/hid4java/develop/README.md)). JNA is at 5.19.1 ([JNA metadata](https://repo1.maven.org/maven2/net/java/dev/jna/jna/maven-metadata.xml)).
- javax.print offers an octet-stream DocFlavor for raw bytes, but the printer decides how to interpret the data and the service need not support any flavor ([DocFlavor](https://docs.oracle.com/en/java/javase/21/docs/api/java.desktop/javax/print/DocFlavor.html)).

Concerns:
- escpos-coffee and usb4java have had no release for over four and eight years. Their repository activity was not checked.
- jSerialComm's newest release is more than 13 months old, and its README does not state a licence.
- On Windows, libusb needs a WinUSB-style driver, which the usb4java README does not discuss.
- Printers are generally not HID, so hid4java is a scanner library.

Assessment: javax.print is the lowest-dependency route for printers installed as OS queues and needs a per-OS test with the actual printers. A small own ESC/POS encoder in the shared layer, tested with golden byte vectors, avoids depending on a 2021 library.

Alternatives: keyboard-wedge scanner mode for scanners, and jSerialComm for direct serial printers.

### UniFFI and Gobley (shared Rust core)

A shared Rust core called from Kotlin on Android, and from a JVM desktop through JNA, as well as from Tauri.

- UniFFI 0.33.0 is the newest stable. The changelog dates it 2026-11-20, crates.io shows it created 2026-11-25, and the tags page shows 25 November 2026. The changelog and crates.io therefore differ on the date by five days ([changelog](https://raw.githubusercontent.com/mozilla/uniffi-rs/main/CHANGELOG.md), [crates.io](https://crates.io/api/v1/crates/uniffi), [tags](https://github.com/mozilla/uniffi-rs/tags)).
- Version 0.32.2 was 2026-09-23 on crates.io and 0.32.1 was 2026-09-09. Version 0.32.0 was 2026-06-30 ([crates.io](https://crates.io/api/v1/crates/uniffi)).
- Version 0.33.0 breaks three things. The binding module name follows the library name. The Kotlin option disable_java_cleaner is renamed java_8_compatible and now controls features that need Java 9 (minSdk 28 on Android). The library-mode bindgen API is removed ([changelog](https://raw.githubusercontent.com/mozilla/uniffi-rs/main/CHANGELOG.md)).
- Version 0.32.0 breaks three things. Async primary constructors fail generation for Kotlin and Python. The option --config expects a global config file. A [ByRef] bytes argument needs a direct ByteBuffer from Kotlin ([changelog](https://raw.githubusercontent.com/mozilla/uniffi-rs/main/CHANGELOG.md)).
- The changelog calls the new experimental Kotlin JNI bindgen very fresh and says to use it at your own risk ([changelog](https://raw.githubusercontent.com/mozilla/uniffi-rs/main/CHANGELOG.md)).
- The manual says UniFFI has full support for Kotlin, Swift and Python and warns that third-party bindings may need older UniFFI versions ([manual](https://mozilla.github.io/uniffi-rs/latest/)).
- Gobley embeds a Rust crate in a KMP project. Its newest release is v0.3.7 (2025-10-08), with v0.3.6 on 2025-10-05 ([releases](https://api.github.com/repos/gobley/gobley/releases?per_page=5)).
- The gobley/gobley repository was last pushed 2026-10-02, has 88 open issues (counting pull requests) and 449 stars, and is not archived ([repository](https://api.github.com/repos/gobley/gobley)).
- The last Gobley changelog entry that names a UniFFI version is 0.3.1 (2025-08-10), which upgraded from 0.29.4. UniFFI is now four minor versions later ([changelog](https://raw.githubusercontent.com/gobley/gobley/main/CHANGELOG.md)).
- The README says Android, Kotlin/JVM and Kotlin/Native are supported and WASM is not, and that development continues a fork of an unmaintained original ([README](https://raw.githubusercontent.com/gobley/gobley/main/README.md)).
- The repository's version catalog on main pins Kotlin 2.1.10 and Compose Multiplatform 1.7.3 ([version catalog](https://raw.githubusercontent.com/gobley/gobley/main/gradle/libs.versions.toml)).

Concerns:
- Two minor releases in 2026 each had breaking changes.
- The Java 9 requirement means minSdk 28 unless java_8_compatible is set. The project floor is Android 10, so this is manageable but needs a deliberate setting.
- Gobley has had no release for 14 months, and its own files do not prove compatibility with Kotlin 2.4 or 2.5.

Assessment: UniFFI is viable only if a Rust core is chosen. For one Android developer it adds a Rust and NDK build chain and a fast-moving 0.x generator, so it is the heaviest sharing option. Gobley is too stale to be the base of a new shared core, and plain UniFFI Kotlin bindings with cargo-ndk are the safer path.

Alternatives: OpenAPI contract only, with no shared binary.

### Sharing without a shared core: contract, tokens and test vectors

What a Kotlin Android app and a Tauri and React desktop can share when no shared runtime exists.

- The OpenAPI 3.1 document from utoipa is the shared contract. The Kotlin generator is stable ([generator docs](https://openapi-generator.tech/docs/generators/kotlin/)). A TypeScript generator was not researched.
- The W3C Design Tokens Format Module current page is a Draft Community Group Report dated 8 September 2026 that says not to implement it. The latest published version is 2025.10 ([DTCG draft](https://www.designtokens.org/tr/drafts/format/)).
- Style Dictionary 5.8.0 is the latest on npm. Its page says the latest format 2025.10 does not have full support yet and mentions no Android or Compose output ([Style Dictionary](https://styledictionary.com/info/dtcg/)).
- Astryx is in Beta, built on React 19 or later and StyleX, ships a neutral theme package and is MIT licensed. Its README gives no Android or Kotlin support ([Astryx README](https://raw.githubusercontent.com/meta/astryx/main/README.md)).
- Business logic cannot be shared at runtime without a core. UniFFI Kotlin works through JNA and has 0.x breaking changes in 0.32 and 0.33 ([changelog](https://raw.githubusercontent.com/mozilla/uniffi-rs/main/CHANGELOG.md)).

Concerns:
- The Kotlin design system must re-implement the Neutral values from Astryx, because no native token export is documented.
- No source on shared test-vector tooling was found. The idea rests on general practice.

Assessment: sharing the OpenAPI contract, generated models, a token table and JSON test vectors (money, tax rounding, receipt bytes, sync ordering) is the lowest-risk way to keep two clients consistent with one Android developer. A small token file copied or generated into the Kotlin theme is realistic, and a manually mirrored token table with a test is the cheapest check.

Alternatives: a shared Rust core through UniFFI, or Kotlin everywhere with Compose Multiplatform desktop.

### Published accounts of one Kotlin codebase on Android and desktop

Evidence that the approach works for point-of-sale apps.

- PhonePe's Pincode seller app began as Android Kotlin and Compose, then added a Compose Multiplatform desktop app, mainly for Windows, that grew into a full POS with offline sales and billing. Business logic and UI were shared. The post is dated 4 August 2025 ([PhonePe post](https://tech.phonepe.com/pincode-migration-journey-with-compose-multiplatform/)).
- The same post says installation uses a setup.exe with Squirrel handling first installs and silent updates. It does not mention Linux, memory or printing ([PhonePe post](https://tech.phonepe.com/pincode-migration-journey-with-compose-multiplatform/)).
- TechCrunch reported on 5 December 2025 that PhonePe shut down the Pincode consumer app and moved toward B2B services for offline merchants ([TechCrunch](https://techcrunch.com/2025/12/05/walmart-backed-phonepe-winds-down-its-pincode-app-in-yet-another-e-commerce-step-back/)).
- Kotlin's case-study page lists Meituan using KMP for a restaurant management system across Android, iOS and Windows since 2020, sharing data, domain and presentation layers ([case studies](https://kotlinlang.org/case-studies/?type=multiplatform)).
- The same page lists Pincode Business sharing business logic with KMP and UI with Compose Multiplatform across Android and desktop ([case studies](https://kotlinlang.org/case-studies/?type=multiplatform)).
- A CodeCanyon listing for a commercial POS claims a Kotlin Multiplatform client for Android, iOS and desktop. It is vendor marketing ([listing](https://codecanyon.net/item/vendease-complete-modern-pos-solution/62138364)).

Concerns:
- The only Compose desktop POS account read is Windows-focused, comes from a vendor blog, and describes a product wound down in December 2025.
- The Meituan entry is a vendor-hosted summary without architecture detail and shows shared data, domain and presentation layers rather than a Compose UI.
- No account found covers Linux desktop POS, memory on low-end hardware or receipt-printer drivers.

Assessment: there is precedent for a Kotlin codebase serving Android and Windows POS, but no independent account for Linux or for 3 GB tablets, so the evidence is supportive but thin.

Alternatives: Meituan's approach of sharing data and domain through KMP. The case study does not state which UI toolkit Meituan uses.

## Changed since the earlier project research

- The earlier research named Compose Multiplatform 1.12.2 (15 October 2026) as the latest release. This is out of date. Version 1.13.0 is the latest stable, published 2026-12-01 ([releases](https://api.github.com/repos/JetBrains/compose-multiplatform/releases?per_page=6)).
- The earlier research said Gobley's UniFFI version was not stated. Its changelog names UniFFI 0.29.4 in the 0.3.1 entry (2025-08-10) and no later entry names a version. UniFFI is at 0.33.0 ([Gobley changelog](https://raw.githubusercontent.com/gobley/gobley/main/CHANGELOG.md)).
- The earlier research placed Gobley at github.com/ovitrif/gobley. The project's own repository reads gobley/gobley. The ovitrif address could not be read, so cite gobley/gobley ([README](https://raw.githubusercontent.com/gobley/gobley/main/README.md)).
- The earlier research gave UniFFI 0.33.0 as released on 20 November 2026, 0.32.2 on 22 September and 0.32.1 on 8 September. Those are the changelog dates. Crates.io shows 25 November, 23 September and 9 September, so publish dates differ by a few days ([crates.io](https://crates.io/api/v1/crates/uniffi)).
- The earlier research said Room KMP was still alpha in the docs seen. The guide's snippet pins 3.1.0-alpha04, but Room 3.0.0 shipped stable on 1 July 2026 and 3.0.3 is the stable release (9 September 2026) ([Room 3 releases](https://developer.android.com/jetpack/androidx/releases/room3)).
- The earlier research left SQLDelight and a Room encryption path unverified. SQLDelight is now checked at 2.4.1 (2026-10-06) ([SQLDelight changelog](https://raw.githubusercontent.com/sqldelight/sqldelight/master/CHANGELOG.md)). A Room 3 encryption path is still undocumented on the pages read. DataStore has an encrypted serializer for JVM and Android.
- The earlier research named only PhonePe and a marketplace listing as POS examples. Kotlin's case-study page also lists Meituan (restaurant management on Android, iOS and Windows since 2020). PhonePe's Pincode consumer app was wound down per TechCrunch on 5 December 2025 ([case studies](https://kotlinlang.org/case-studies/?type=multiplatform)).
- The earlier research said only Flutter and Compose Multiplatform have first-party stable support for all four targets (Windows, Linux, Android, iOS). The Kotlin page lists Android, iOS and Desktop (JVM) as Stable with no per-OS rows, and the compatibility page lists Windows 10, Ubuntu 20.04 and macOS 13 arm64. Flutter was not re-checked ([compatibility](https://kotlinlang.org/docs/multiplatform/compose-compatibility-and-versioning.html)).
- The earlier research said Skiko's Linux backend depends on X11 and Wayland is unsupported. The 1.12 and 1.13 desktop notes do not mention Wayland, so nothing contradicts it, but the claim could not be re-confirmed. See Not established ([1.13 notes](https://kotlinlang.org/docs/multiplatform/whats-new-compose-113.html)).
- The earlier research said UniFFI Kotlin calls no longer allocate a JNA structure unless a call fails. That detail was not re-opened. JNA is at 5.19.1 ([JNA metadata](https://repo1.maven.org/maven2/net/java/dev/jna/jna/maven-metadata.xml)).

## Not established

- Whether Compose Desktop runs natively on Wayland in 2026. The statement that Skiko depends on X11 and that SKIKO-28 is open comes only from undated community posts that could not be read.
- Reports say JetBrains IDEs use the JetBrains Runtime Wayland toolkit by default from the 2026.1 EAP. This concerns the IDEs, not Compose or Skiko rendering, and the blog page could not be read.
- Measured idle memory, start-up time and installer size of a Compose 1.13 desktop cashier on a low-end Windows PC. No official figures were found in the pages read.
- Conveyor's current version, release dates, Linux package formats beyond apt on Debian-derived systems, and whether Linux self-update has improved. The latest docs pages did not load.
- Whether the Kotlin 2.5.0 deprecation of direct AGP integration and the dropped macosX64, tvosX64, watchosX64 and watchosArm32 targets are exact. Not confirmed.
- Whether SQLCipher or another encryption layer works with Room 3 or with SQLDelight.
- Room 3's minimum Android SDK, and how room3 behaves on JVM desktop in practice, since the guide still uses an alpha version.
- Whether the Navigation 3 UI layer works on Compose desktop. The JetBrains artifact exists but was not tested.
- Repository health of SQLDelight and Ktor (open issues, last commit, maintainers). The GitHub pages could not be read.
- Whether the Ktor SSE plugin is stable and which engines support it.
- Whether javax.print raw ESC/POS jobs behave the same on Windows and Linux drivers for 58 mm and 80 mm printers.
- Whether usb4java and escpos-coffee are still maintained. Only their last Maven release dates (2018 and 2021) are known.
- Independent accounts of one Kotlin codebase on Android and a Linux desktop POS, with printer drivers or memory numbers on 3 GB devices.
- Tooling for shared test vectors between Tauri and React and Kotlin. That part of the sharing assessment rests on general practice.
- Whether the Kotlin OpenAPI generators accept the OpenAPI 3.1 output of utoipa, and the TypeScript client generator for it. Other sources, not checked, suggest OpenAPI Generator has a newer 8.x line ([GitHub releases](https://api.github.com/repos/OpenAPITools/openapi-generator/releases?per_page=5)).
- Whether the Astryx Neutral theme is a set of CSS custom property overrides. Not confirmed.
- The stability and release date of DTCG format 2025.10. The page shows only a draft dated 8 September 2026.
