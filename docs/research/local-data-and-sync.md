# Local database, offline-first storage and background sync

Checked on 11 December 2026 for the Lumio Android apps. Each fact links to the page it comes from, except where a note says the page is not established. A sentence marked "assessment" is a judgement, not a sourced fact.

## Takeaway

- Room 3.0.3 is the newest stable release ([Room 3 release notes](https://developer.android.com/jetpack/androidx/releases/room3)). Google recommends the bundled driver ([Room KMP guide](https://developer.android.com/kotlin/multiplatform/room)). Assessment: the proposed local database for the cashier app is Room 3.0.3 with the bundled SQLite driver, KSP and suspend DAOs, and Room 2.8.5 is the fallback.
- The Room KMP guide snippet pins 3.1.0-alpha04, so copying it gives a pre-release ([Room KMP guide](https://developer.android.com/kotlin/multiplatform/room)). Assessment: pin Room 3.0.x, not the 3.1 alpha.
- Sales writes depend on transactions, and the first Room 3 patch releases fixed transaction bugs ([Room 3 release notes](https://developer.android.com/jetpack/androidx/releases/room3)). Assessment: spike the sales write path and the sync queue early.
- The phone's own SQLite ranges from 3.22 on Android 10 to 3.44 on Android 16, and OEM builds may differ ([Android SQLite package summary](https://developer.android.com/reference/android/database/sqlite/package-summary)). Room 3 says FTS5 is supported on Android by the bundled driver ([Room 3 Fts5](https://developer.android.com/reference/kotlin/androidx/room3/Fts5)). Assessment: do not rely on the phone's own SQLite.
- Android advises storing an ID in saved state and keeping complex objects in local storage ([saving UI state](https://developer.android.com/topic/libraries/architecture/saving-states)). Saved state is written only when the Activity stops ([saving UI state](https://developer.android.com/topic/libraries/architecture/saving-states)). Assessment: the sync queue and the open cart belong in the database, and the open cart is saved as a draft order row on every change.
- The minimum periodic interval of WorkManager is 15 minutes ([define work](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work)). WorkManager does not run during Doze ([Doze and standby](https://developer.android.com/training/monitoring-device-state/doze-standby)). Assessment: drain the queue with WorkManager 2.12.0 one-time work.
- The wall clock can jump either way and elapsedRealtime restarts at boot ([SystemClock](https://developer.android.com/reference/android/os/SystemClock)). Assessment: the 7-day offline limit has no single reliable clock, so combine anchors and treat the lock as a deterrent. The owner must decide the reboot rule.
- SQLCipher for Android 4.21.0 documents a Room 3 path ([README](https://raw.githubusercontent.com/sqlcipher/sqlcipher-android/master/README.md)). FTS5 and 16 KB alignment in that build are not established. Assessment: encryption beyond Android file-based encryption is a security decision for the owner.

## Versions checked

| Component | Latest stable | Released | Maturity |
|---|---|---|---|
| Room 3 (androidx.room3) | 3.0.3 | September 09, 2026 | stable |
| Room 2.x (androidx.room) | 2.8.5 | September 09, 2026 | stable |
| SQLDelight | 2.4.1 | 2026-10-06 | stable |
| androidx.sqlite (sqlite-bundled, sqlite-framework) | 2.7.1 | September 09, 2026 | stable |
| Paging 3 (androidx.paging) | 3.5.3 | October 12, 2026 | stable |
| DataStore | 1.3.0 | October 21, 2026 | stable |
| SQLCipher for Android (net.zetetic:sqlcipher-android) | 4.21.0 | 2026-12-01 | stable |
| WorkManager (androidx.work) | 2.12.0 | September 23, 2026 | stable |
| Google Play services Time API (play-services-time) | 16.0.1 | not established | stable |
| Lifecycle (includes viewmodel-savedstate) | 2.11.1 | November 18, 2026 | stable |
| Compose runtime-saveable | 1.13.1 | not established | stable |
| kotlinx-datetime | 0.8.0 | 2026-05-07 | stable, version is still 0.x |
| kotlinx.coroutines | 1.11.0 | 2026-05-07 | stable |
| KSP Gradle plugin | 2.3.15 | 2026-12-03 | stable |
| Kotlin (kotlin-stdlib) | 2.5.0 | 2026-12-02 | stable |

The sources give two dates for coroutines 1.11.0. See the coroutines section. The Paging 3.5.3 date comes from a page summary and is unverified line by line. The KSP and Kotlin versions that Room 3.0.3 accepts are not established.

## Findings

### Room 3 (androidx.room3)

What it is for: the local SQLite layer for catalogue, carts, sales and the sync queue.

- Room 3.0.3 is the newest stable (09 Sep 2026). 3.1.0-alpha04 (18 Nov 2026) is the only alpha in the release table, with no rc or beta open. 3.0.0 went stable on 01 Jul 2026 ([release notes](https://developer.android.com/jetpack/androidx/releases/room3)). Google Maven metadata for room3-runtime agrees. The metadata page is not established, so this sentence has no link.
- Room 3 is a new package, androidx.room3. It drops SupportSQLite unless room3-sqlite-wrapper is added. It generates Kotlin only. It requires KSP, so KAPT and Java annotation processing are gone. It requires a SQLiteDriver ([release notes](https://developer.android.com/jetpack/androidx/releases/room3)).
- DAO functions must be suspending unless they return a reactive type such as Flow ([release notes](https://developer.android.com/jetpack/androidx/releases/room3)). The Room KMP guide still says androidMain DAOs are exempt, so the two Google pages disagree. Assessment: follow the release notes.
- @Fts5 is supported, with ASCII and trigram tokenizer constants added in 3.0.0-alpha02 ([release notes](https://developer.android.com/jetpack/androidx/releases/room3)).
- Paging sources come from a DAO return type converter in the separate room3-paging artifact. It uses LIMIT/OFFSET ([release notes](https://developer.android.com/jetpack/androidx/releases/room3)).
- Patch releases fixed transaction bugs: a deadlock with AndroidSQLiteDriver in 3.0.2 (26 Aug 2026) and an IllegalMonitorStateException regression in 3.0.3 (09 Sep 2026) ([release notes](https://developer.android.com/jetpack/androidx/releases/room3)).
- The Room KMP guide recommends the bundled driver and lists Android, iOS and JVM desktop targets in its examples ([Room KMP guide](https://developer.android.com/kotlin/multiplatform/room)). Google recommends bundling SQLite instead of using the platform copy ([Room KMP guide](https://developer.android.com/kotlin/multiplatform/room)).
- The 3.1 alpha line raises the toolchain floor to Kotlin 2.2 ([release notes](https://developer.android.com/jetpack/androidx/releases/room3)).
- Room 3 also targets JS and WasmJS ([release notes](https://developer.android.com/jetpack/androidx/releases/room3)). The stack of the Windows and Linux cashier is not decided, so this is context only. On 11 December 2026 the owner chose GPUI, a Rust UI framework, for that cashier, so no Room code is shared with it.
- KSP Gradle plugin 2.3.15 (2026-12-03) and Kotlin 2.5.0 (2026-12-02) are the latest stable ([KSP releases](https://api.github.com/repos/google/ksp/releases?per_page=5), [Kotlin metadata](https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-stdlib/maven-metadata.xml)). Which KSP and Kotlin versions Room 3.0.3 accepts is not established.

Concerns:
- Room 3.0 is five months old and its first patch releases touched transaction handling. Sales writes depend on transactions.
- Room 2 samples and blog posts do not apply directly because of KSP and suspend-only DAOs.
- The Room KMP guide says nothing about encryption. An encrypted setup needs a third-party driver (see SQLCipher).
- Anything that still needs SupportSQLiteOpenHelper needs the room3-sqlite-wrapper artifact or a driver.
- 3.1.0 is alpha and needs Kotlin 2.2.

Assessment: Room 3.0.x with BundledSQLiteDriver, KSP and suspend DAOs fits one Kotlin developer. It is first-party and includes FTS5 and Paging. The young 3.0.x line is the main risk.

Alternatives: Room 2.8.5 (mature line with SupportSQLite, which most SQLCipher examples target) and SQLDelight 2.4.1.

### Room 2.x (androidx.room)

What it is for: the previous Room line and the fallback if Room 3 proves unstable.

- Room 2.8.5 is the stable release listed on 09 Sep 2026. No alpha, beta or RC is open on the 2.x page ([Room 2 release notes](https://developer.android.com/jetpack/androidx/releases/room)).
- Room 2.7.0 made Room a KMP library for Android, iOS, JVM desktop, Mac and Linux native ([Room 2 release notes](https://developer.android.com/jetpack/androidx/releases/room)).
- Kotlin projects must use KSP on 2.x too. KAPT remains available for Java or KAPT projects ([Room 2 release notes](https://developer.android.com/jetpack/androidx/releases/room)).
- Room 3 uses a new package so that libraries that depend on Room 2, WorkManager named among them, keep working beside it ([Room 3 release notes](https://developer.android.com/jetpack/androidx/releases/room3)).

Concerns:
- The 2.x release page shows no deprecation notice. New features (FTS5, custom DAO return types) are announced only for Room 3. Assessment: 2.x is the maintenance line in practice.

Assessment: use Room 2.8.5 only if the Room 3 spike fails. WorkManager brings a Room 2 dependency into the app anyway, which is harmless because the packages differ.

Alternatives: Room 3.0.3.

### androidx.sqlite drivers (sqlite-bundled, sqlite-framework)

What it is for: the driver layer under Room 3. BundledSQLiteDriver ships its own SQLite and AndroidSQLiteDriver uses the phone's SQLite.

- 2.7.1 (09 Sep 2026) is the newest stable. 2.8.0-alpha04 (18 Nov 2026) is the only alpha. minSdk went from 21 to 23 in 2.6.0 (10 Sep 2025). 2.8.0-alpha03 (21 Oct 2026) requires kotlinc 2.2 ([sqlite release notes](https://developer.android.com/jetpack/androidx/releases/sqlite)).
- Google recommends BundledSQLiteDriver for consistency and a current SQLite ([sqlite KMP guide](https://developer.android.com/kotlin/multiplatform/sqlite)).
- The bundled SQLite is compiled in multi-thread mode. Connections are not thread-safe, so a pool is needed and Room provides one. The bundled driver is a native component and adds a .so library per ABI ([BundledSQLiteDriver reference](https://developer.android.com/reference/kotlin/androidx/sqlite/driver/bundled/BundledSQLiteDriver)).
- 2.6.1 (24 Sep 2025) reduced native dependencies for loading compatibility, and 2.6.2 improved JNI speed ([sqlite release notes](https://developer.android.com/jetpack/androidx/releases/sqlite)).

Concerns:
- The native library per ABI adds APK size and must be 16 KB aligned (see the 16 KB entry). Size was not measured.
- The exact SQLite version inside sqlite-bundled 2.7.1 is not stated.
- Do not use the driver directly without Room's pool.

Assessment: use BundledSQLiteDriver so Android 10 to 16 devices run the same SQLite. Measure APK size and cold start on a 3 GB device in the spike.

Alternatives: AndroidSQLiteDriver (smaller, but the SQLite version differs per Android release) and the SQLCipher driver.

### Platform SQLite versions on Android 10 to 16

What it is for: what SQL features the OS-provided SQLite offers if the bundled driver is not used.

- The official table gives API 28 = 3.22, API 30 = 3.28, API 31 to 33 = 3.32, API 35 = 3.44, API 36.1 = 3.50. API 34 has two rows (3.42 and 3.39) ([package summary](https://developer.android.com/reference/android/database/sqlite/package-summary)).
- Releases not in the table inherit the next-lower listed version. So Android 10 (API 29) gets 3.22 and Android 16 (API 36) gets 3.44 ([package summary](https://developer.android.com/reference/android/database/sqlite/package-summary)).
- SQLite can change inside one API level, and OEMs may ship other versions ([package summary](https://developer.android.com/reference/android/database/sqlite/package-summary)).

Concerns:
- Android 10 has SQLite 3.22, so behaviour varies across the fleet unless SQLite is bundled.
- Sunmi, iMin and Advan SQLite versions are not documented.

Assessment: do not depend on the platform SQLite. The spread from 3.22 to 3.50 is wide. Bundle SQLite through Room 3 or SQLCipher.

Alternatives: bundled SQLite (androidx.sqlite-bundled), the same version on every device.

### Full-text search (FTS4 and FTS5)

What it is for: fast name and barcode-prefix search over about 10,000 catalogue rows without LIKE scans.

- Room 3 supports @Fts5. Availability depends on the driver. For Android the bundled driver supports FTS5 ([Fts5 reference](https://developer.android.com/reference/kotlin/androidx/room3/Fts5)). The page does not say whether the OS driver or the SQLCipher driver supports FTS5.
- Built-in FTS5 tokenizers in Room 3 are unicode61, porter, ascii and trigram ([Fts5 reference](https://developer.android.com/reference/kotlin/androidx/room3/Fts5)).
- External-content mode keeps the FTS table in sync with triggers and saves space. The triggers are dropped during migrations and recreated after, so migrated data may need writes to both tables ([Fts5 reference](https://developer.android.com/reference/kotlin/androidx/room3/Fts5)).
- @Fts4 also exists in Room 3, with tokenizers simple, porter and unicode61 ([Fts4 reference](https://developer.android.com/reference/kotlin/androidx/room3/Fts4)).
- An undated third-party page says FTS5 is only likely to be available on API 24 and higher devices ([CommonsWare](https://commonsware.com/Room/pages/chap-roomfts-001)). The source is secondary, and it does not settle Android 10 and later.

Concerns:
- FTS5 with the OS driver may fail on some devices.
- No benchmark for 10,000 rows on a 3 GB tablet was found.
- External-content FTS needs care in migrations.

Assessment: for 10,000 rows, FTS5 with unicode61 or trigram on bundled SQLite is the right tool. FTS4 is a fallback if the OS driver is used. Spike it with Indonesian product names and barcodes.

Alternatives: FTS4 via @Fts4, or indexed LIKE prefix search (enough for barcodes and SKU prefixes, weak for mid-word name search).

### SQLDelight

What it is for: an alternative typed SQLite layer that generates Kotlin from .sq files.

- 2.4.1 (2026-10-06, not a pre-release) is the newest release. Maven Central metadata also shows 2.4.1 as latest ([GitHub releases](https://api.github.com/repos/sqldelight/sqldelight/releases?per_page=5), [Maven metadata](https://repo1.maven.org/maven2/app/cash/sqldelight/android-driver/maven-metadata.xml)).
- 2.3.2 (2026-03-16) raised the Android minSdk to 23. 2.4.0 (2026-09-18) raised the minimum Gradle to 8.2.1 and added SQLite 3.44 syntax support ([GitHub releases](https://api.github.com/repos/sqldelight/sqldelight/releases?per_page=5)).
- 2.1.0 (2025-05-16) was a breaking change to generated insert, update and delete return values ([GitHub releases](https://api.github.com/repos/sqldelight/sqldelight/releases?per_page=5)).
- No built-in encryption was found in the sources. Community threads describe passing an SQLCipher open helper to the Android driver, and one thread reports an error with that pattern ([discussion 5193](https://www.github.com/cashapp/sqldelight/discussions/5193)).

Concerns:
- Release gap: 2.2.1 (2025-11-14) to 2.3.2 (2026-03-16), with 2.3.0 and 2.3.1 skipped.
- The encryption path rests on community threads.
- No FTS5 or bundled-SQLite statement was found for 2.4.1.

Assessment: a credible alternative, but Room 3 gives first-party bundled SQLite, FTS5 and Paging with less glue for one developer. Choose SQLDelight only if hand-written SQL and generated types are preferred.

Alternatives: Room 3.0.3.

### Paging 3 (androidx.paging)

What it is for: loading large catalogue or sales-history lists in pages into Compose lists.

- 3.5.3 (12 Oct 2026) is the newest stable and 3.6.0-alpha01 (18 Nov 2026) the newest alpha ([Paging release notes](https://developer.android.com/jetpack/androidx/releases/paging)).
- The default minSdk moved from 21 to 23 in 3.4.0-alpha03. Paging has KMP support since 3.3.0 ([Paging release notes](https://developer.android.com/jetpack/androidx/releases/paging)).
- 3.5.3 fixed page dropping when loaded pages exceed maxSize ([Paging release notes](https://developer.android.com/jetpack/androidx/releases/paging)).
- With Room 3 the PagingSource is made by a converter that uses a LIMIT/OFFSET strategy ([Room 3 release notes](https://developer.android.com/jetpack/androidx/releases/room3)).

Concerns:
- OFFSET paging re-scans rows on deep pages. With 10,000 rows this is probably fine but is unmeasured.
- Paging with photo thumbnails needs a bounded maxSize on 3 GB devices.

Assessment: optional. A 10,000-row catalogue can also be shown with a filtered Flow and LIMIT. Use Paging for sales history and long searches if memory on the 3 GB tablet matters.

Alternatives: plain Flow with LIMIT and a keyset query.

### DataStore (Preferences and Proto)

What it is for: small device settings such as device id, outlet, selected printer and UI preferences. Not for sales or the sync queue.

- 1.3.0 is stable (21 Oct 2026) with no pre-release open. Maven metadata also shows 1.3.0 as latest ([DataStore release notes](https://developer.android.com/jetpack/androidx/releases/datastore)).
- 1.3.0 adds an encryption artifact built on Tink (AEAD) and a Builder API with a corruption handler hook ([DataStore release notes](https://developer.android.com/jetpack/androidx/releases/datastore)).
- Preferences and Proto are two serialization choices, one per store ([DataStore release notes](https://developer.android.com/jetpack/androidx/releases/datastore)).
- Android's guidance names a database or DataStore as persistent local storage that survives process death ([saving UI state](https://developer.android.com/topic/libraries/architecture/saving-states)).

Concerns:
- No source found supports DataStore as a queue for thousands of sales.
- Preferences DataStore is not encrypted by default. The Tink artifact is new in 1.3.0.

Assessment: use it for small settings only. The sync queue and the lock anchors belong in the Room database (encrypted if the owner chooses SQLCipher) so they commit with the sale.

Alternatives: a settings table in the Room database (one store, one key, one transaction scope).

### SQLCipher for Android (net.zetetic:sqlcipher-android)

What it is for: optional encryption of the local SQLite file with a key held in Android Keystore.

- Maven Central shows latest and release 4.21.0, last updated 01 Dec 2026, with 27 versions from 4.5.2 ([Maven metadata](https://repo1.maven.org/maven2/net/zetetic/sqlcipher-android/maven-metadata.xml)).
- Core SQLCipher 4.20.0 (October 2026) updated the SQLite baseline to 3.54.1. 4.21.0 is listed for December 2026 ([changelog](https://raw.githubusercontent.com/sqlcipher/sqlcipher/master/CHANGELOG.md)).
- The README documents Room 2 integration (SupportOpenHelperFactory) and Room 3 integration (a SQLCipherDriver passed to setDriver). It supports API 23 and up on armeabi-v7a, x86, x86_64 and arm64-v8a. It pairs with androidx.sqlite 2.7.0 ([README](https://raw.githubusercontent.com/sqlcipher/sqlcipher-android/master/README.md)).
- The modern library supports 16 KB pages since 4.6.1. The old android-database-sqlcipher is unmaintained ([Zetetic blog](https://www.zetetic.net/blog/2025/06/26/sqlcipher-for-android-16kb-page-size-support/)).
- Commercial and Enterprise packages need a license code, and without one the database fails to open. The page does not describe the Community terms ([Zetetic page](https://www.zetetic.net/sqlcipher/sqlcipher-for-android/)).

Concerns:
- The Room 3 path is a README sample only. Its maturity and the 16 KB alignment of 4.21.0 are not verified.
- SQLCipher ships its own SQLite, so it replaces the bundled driver. FTS5 availability in that build is not documented.
- Community edition licence terms and the cost on 3 GB devices are not established.

Assessment: maintained and current. Whether encryption beyond file-based encryption is worth the extra native dependency and licence check is a product security decision. If yes, plan it as part of the Room 3 spike, not a retrofit.

Alternatives: Android file-based encryption only (zero code, but protection depends on device lock state) and the DataStore Tink artifact (encrypts only DataStore files).

### Android file-based encryption (baseline at rest)

What it is for: OS-level encryption of app storage, the baseline protection of the local database.

- All devices launching with Android 10 and higher are required to use file-based encryption ([Android Source](https://source.android.com/docs/security/features/encryption/file-based)).
- App data lives in credential-encrypted storage by default, unlocked by the user's credentials ([Android Source](https://source.android.com/docs/security/features/encryption/file-based)).
- The on-disk format cannot be changed by an OTA ([Android Source](https://source.android.com/docs/security/features/encryption/file-based)). The page does not say whether upgraded devices lack file-based encryption.

Concerns:
- A shared counter device that stays unlocked after boot keeps credential-encrypted storage open, so this gives limited protection against a person using the device.
- Whether Sunmi, iMin and Advan devices report file-based encryption is not verified.

Assessment: treat it as a free baseline, not a control for devices stolen while unlocked. Check each target device model in the spike.

Alternatives: SQLCipher (the file stays encrypted even when the device is unlocked).

### WorkManager (androidx.work)

What it is for: background upload of the sync queue, retries with backoff and periodic housekeeping.

- 2.12.0 (23 Sep 2026) is the newest stable with no rc, beta or alpha listed. Its minSdk is API 24, raised from 23, which still covers Android 10 or later ([WorkManager release notes](https://developer.android.com/jetpack/androidx/releases/work)).
- The minimum periodic interval is 15 minutes. A periodic run can be skipped when constraints are not met ([define work](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work)).
- Constraints include network type, battery not low, charging, device idle and storage not low. A running worker is stopped when a constraint becomes unmet ([define work](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work)).
- Default backoff is exponential from 30 s, with a minimum of 10 s ([define work](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work)).
- Expedited work suits short tasks and is limited by a quota. Before Android 12 it may run as a foreground service, and getForegroundInfo must be implemented or the app can crash, which applies to Android 10 and 11 ([define work](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work)).
- WorkManager does not run during Doze ([Doze and standby](https://developer.android.com/training/monitoring-device-state/doze-standby)).
- Android 16 changes the quota: jobs, WorkManager included, that run alongside a foreground service follow the runtime quota ([Android 16 behavior changes](https://developer.android.com/about/versions/16/behavior-changes-all)).
- 2.11.1, 2.11.2 and 2.12.0-alpha01 fixed network failures from the background on Android 15 ([WorkManager release notes](https://developer.android.com/jetpack/androidx/releases/work)).

Concerns:
- 15 minutes is too coarse for near-real-time upload, so each sale needs a one-time request with a network constraint.
- Uploads are not guaranteed in Doze or a restricted bucket. An unplugged handheld could delay uploads.
- A 7-day backlog uploaded while a foreground service runs may be cut by the Android 16 quota.
- WorkManager's per-run time limit is not established.

Assessment: right tool for draining the sync queue. Use one unique one-time worker with a network constraint and exponential backoff, plus sync on app open. Do not rely on periodic work for timeliness.

Alternatives: an in-app coroutine sync loop while the app is in the foreground, and a user-initiated data transfer job (named by Android, not researched).

### Doze and App Standby buckets

What it is for: platform power rules that decide when background sync, jobs and network are allowed.

- Doze starts only when the device is unplugged, stationary and the screen is off. Connecting a charger exits it ([Doze and standby](https://developer.android.com/training/monitoring-device-state/doze-standby)).
- Bucket limits apply only on battery, but the restricted bucket still applies while charging ([App Standby buckets](https://developer.android.com/topic/performance/appstandby)).
- On Android 13 and later, an app with no user interaction for 8 days goes to the restricted bucket. Jobs then run once per day in a 10-minute session ([App Standby buckets](https://developer.android.com/topic/performance/appstandby)).
- Device-owner apps and apps the user sets to unrestricted are exempt ([App Standby buckets](https://developer.android.com/topic/performance/appstandby)).
- Google Play policy prohibits requesting a battery-optimisation exemption unless the core function breaks ([Doze and standby](https://developer.android.com/training/monitoring-device-state/doze-standby)).

Concerns:
- The owner phone app is opened rarely and can fall into the restricted bucket after 8 days.
- Handhelds with a built-in printer run on battery and can enter Doze.

Assessment: a plugged-in counter tablet used daily is mostly unaffected. The owner app should not depend on background work. Refresh on open instead.

Alternatives: device-owner or kiosk provisioning (exempts the app, needs MDM-style setup, not researched).

### Foreground services on Android 14, 15 and 16

What it is for: platform rules for a service that keeps syncing or printing while the app is not on screen.

- From Android 14 every foreground service needs a declared type and the matching permission. Apps targeting Android 14 or later must declare types in Play Console app content ([service types](https://developer.android.com/develop/background-work/services/fgs/service-types)).
- dataSync is capped at 6 hours in 24 for apps targeting Android 15 or higher. The timer resets when the user brings the app to the foreground. After the limit, starting another dataSync service throws ForegroundServiceStartNotAllowedException ([timeouts](https://developer.android.com/develop/background-work/services/fgs/timeout)). The page itself suggests WorkManager or the data-transfer alternatives instead of dataSync.
- Apps targeting Android 15 cannot start dataSync from a BOOT_COMPLETED receiver ([service types](https://developer.android.com/develop/background-work/services/fgs/service-types)).
- connectedDevice covers Bluetooth, NFC, IR, USB and network peripherals and has runtime prerequisites, such as BLUETOOTH_CONNECT or a USB permission request. No printing-specific type is listed ([service types](https://developer.android.com/develop/background-work/services/fgs/service-types)).
- shortService lasts about 3 minutes and cannot be sticky. specialUse is the catch-all and is reviewed in Play Console ([service types](https://developer.android.com/develop/background-work/services/fgs/service-types)).
- Apps targeting Android 12 or later cannot start a foreground service from the background except in listed cases ([background start restrictions](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start)).
- Android 16: jobs started from a foreground service follow job runtime quotas ([FGS changes](https://developer.android.com/develop/background-work/services/fgs/changes)).

Concerns:
- An always-on sync service cannot use dataSync past 6 hours in 24.
- Printing over Bluetooth or USB from a service fits connectedDevice but needs its runtime prerequisites granted.
- Boot-time start of sync is restricted for dataSync.

Assessment: a foreground service is probably unnecessary for a counter tablet that stays on the cashier screen. Sync in the app plus WorkManager. If print or sync must continue off screen, use connectedDevice for printing and avoid long-lived dataSync.

Alternatives: WorkManager one-time work (no notification, subject to quotas) and the specialUse type (needs a written Play justification).

### Network state callbacks (ConnectivityManager.NetworkCallback)

What it is for: detecting connection changes to trigger sync and show an offline badge.

- A NetworkRequest with INTERNET capability and transports (Wi-Fi, Ethernet, cellular) is registered with registerNetworkCallback ([connectivity status](https://developer.android.com/training/monitoring-device-state/connectivity-status-type)).
- onAvailable reports a connected network that matches the request, not that the backend is reachable. onLost and onCapabilitiesChanged report loss and changes such as metered state ([connectivity status](https://developer.android.com/training/monitoring-device-state/connectivity-status-type)).

Concerns:
- The callback says a network is present, not that the API answers, so a failed request must still drive the offline state.

Assessment: use callbacks only as a trigger to attempt sync. Treat a failed or successful API call as the real online signal.

Alternatives: the WorkManager NetworkType constraint (same signal, applied to queued work).

### Trustworthy time for the 7-day offline lock

What it is for: measuring elapsed offline time when the user can change the wall clock.

- The wall clock can be changed by the user or network and can jump backwards or forwards unpredictably ([SystemClock](https://developer.android.com/reference/android/os/SystemClock)).
- elapsedRealtime counts since boot, includes deep sleep and is monotonic, so it restarts at 0 after a reboot. uptimeMillis stops in deep sleep and is unsuitable for long intervals ([SystemClock](https://developer.android.com/reference/android/os/SystemClock)).
- SystemClock.currentNetworkTimeClock() cannot be adjusted by the user. It returns a valid time or throws, and the page says it should not be used for security purposes ([SystemClock](https://developer.android.com/reference/android/os/SystemClock)).
- currentNetworkTimeClock is only available on API 33 and above, so Android 10 to 12 cannot use it ([Time API](https://developers.google.com/location-context/time)).
- The platform suggests listening to time-change broadcasts when using the wall clock ([SystemClock](https://developer.android.com/reference/android/os/SystemClock)).

Concerns:
- A lock built only on elapsedRealtime can reset on restart.
- Network time needs an earlier successful sync.
- No source gives a tamper-proof offline clock. An offline device can only combine anchors.

Assessment: no single clock is enough. A sound design stores the last server time with the elapsedRealtime at that moment, accumulates elapsed time across detected restarts, and compares with the wall clock to flag tampering. Treat the lock as a deterrent, not a security boundary, and decide the reboot rule with the owner.

Alternatives: a server-issued signed lease with an expiry (a design suggestion, not from a source) and the Play services Time API. Using the server time at each sync works on every device.

### Google Play services Time API (TrustedTime)

What it is for: an optional Google-backed trusted time source to cross-check the offline lock.

- Only two versions exist, 16.0.0 and 16.0.1. The latest is 16.0.1 and the Maven metadata was last updated 09 Jan 2025 ([Maven metadata](https://dl.google.com/android/maven2/com/google/android/gms/play-services-time/maven-metadata.xml)). The release date is not shown.
- If the device has not connected to the internet since booting, the API returns no timestamps. It does not guarantee complete safety. It works on devices with Google Play services on Android 5 and above ([Android Developers blog](https://android-developers.googleblog.com/2025/02/trustedtime-api-introducing-reliable-approach-to-time-keeping-for-apps.html)).
- Minimum SDK is 21, and each timestamp carries an error estimate ([Time API](https://developers.google.com/location-context/time)).

Concerns:
- It requires Google Play services. The status of Sunmi, iMin and Advan Tab devices was not found.
- It returns no timestamp after boot until online, which is exactly the offline case.

Assessment: useful only as an online cross-check on devices with Google Play services. Do not make it the only mechanism.

Alternatives: SystemClock.currentNetworkTimeClock() (no Google services needed, API 33 and above) and the server's own time at sync.

### Saving UI state for an open cart

What it is for: restoring the screen and cart after process death on 3 GB devices.

- Lifecycle 2.11.1 is stable (18 Nov 2026) and 2.12.0-alpha07 (02 Dec 2026) is the alpha ([Lifecycle release notes](https://developer.android.com/jetpack/androidx/releases/lifecycle)). Maven shows runtime-saveable stable 1.13.1 and 1.14.0-alpha02. The Maven page for that artifact is not established, so this sentence has no link.
- Lifecycle minSdk is 23 since 2.10.0 ([Lifecycle release notes](https://developer.android.com/jetpack/androidx/releases/lifecycle)).
- Saved state survives process death but only holds small primitive data. It is written only when the Activity stops ([saving UI state](https://developer.android.com/topic/libraries/architecture/saving-states)).
- Android's advice is to store an ID in saved state and keep complex objects in local storage. SavedStateHandle supports kotlinx serialization through saved {} ([saving UI state](https://developer.android.com/topic/libraries/architecture/saving-states)).

Concerns:
- A 50-line cart does not fit the small-objects guidance.
- A crash or kill before the Activity stops loses unsaved changes, so a cashier could lose a sale.

Assessment: persist the open cart as a draft order in the database on every change. Keep only the draft id and screen route in SavedStateHandle.

Alternatives: a draft order row in Room (survives process death and reboot).

### kotlinx-datetime

What it is for: date and time zone logic for business days, shift reports and WIB, WITA and WIT display.

- Maven Central lists 0.8.0 and 0.8.0-0.6.x-compat. The metadata latest is the compat variant, so plain 0.8.0 is the stable to use. The version is still 0.x ([Maven metadata](https://repo1.maven.org/maven2/org/jetbrains/kotlinx/kotlinx-datetime/maven-metadata.xml)).
- 0.7.0 removed kotlinx.datetime.Instant and Clock in favour of kotlin.time. 0.7.1 added type aliases for easier migration. 0.8.0 deprecates TimeZone serialization ([changelog](https://raw.githubusercontent.com/Kotlin/kotlinx-datetime/master/CHANGELOG.md)).

Concerns:
- Pre-1.0 library with a breaking Instant move between 0.6 and 0.7, so API churn is possible.
- The minimum Kotlin version is not established.

Assessment: fine for date arithmetic and time zones. If the apps stay Android-only, java.time may also serve, but desugaring was not checked.

Alternatives: java.time with core library desugaring (not verified for this project).

### kotlinx.coroutines

What it is for: the async base for Room 3, DataStore, sync loops and Flow.

- 1.11.0 is not a pre-release and Maven shows it as latest. It was built against Kotlin 2.2.20. The previous stable 1.10.2 was published 2025-04-08 ([GitHub releases](https://api.github.com/repos/Kotlin/kotlinx.coroutines/releases?per_page=4)).
- The notable breaking change is for JS and Wasm/JS Promise functions, which does not affect Android ([GitHub releases](https://api.github.com/repos/Kotlin/kotlinx.coroutines/releases?per_page=4)).
- The sources give two dates for 1.11.0. GitHub releases give 2026-05-08 ([GitHub releases](https://api.github.com/repos/Kotlin/kotlinx.coroutines/releases?per_page=4)). The Maven pom listing gives 2026-05-07 ([Maven metadata](https://repo1.maven.org/maven2/org/jetbrains/kotlinx/kotlinx-coroutines-core/maven-metadata.xml)). The table shows the Maven value. The difference is one day and does not change a choice.

Concerns:
- The Kotlin 2.2.20 build level means very old Kotlin toolchains need pinning.

Assessment: take the current 1.11.0. Room 3 and DataStore already require coroutines.

Alternatives: none listed.

### 16 KB page-size requirement

What it is for: the Play rule that affects the bundled SQLite and SQLCipher native libraries.

- From 1 Feb 2027, app updates that target API 35 or higher and do not support 16 KB pages cannot be released on Google Play. Apps with only Kotlin or Java code already comply, but any bundled native library must be 16 KB aligned. Check with APK Analyzer, zipalign -P 16, and AGP 8.5.1 or higher ([page sizes](https://developer.android.com/guide/practices/page-sizes)).
- Android 16 has a compatibility mode for 4 KB-aligned apps on 16 KB devices ([Android 16 behavior changes](https://developer.android.com/about/versions/16/behavior-changes-all)).

Concerns:
- Bundled SQLite and SQLCipher are native, so each needs its alignment checked. The alignment of androidx sqlite-bundled was not verified.

Assessment: add an APK Analyzer or zipalign check to CI so a bundled-SQLite update cannot break the Play release.

Alternatives: none listed.

## Changed since the earlier project research

- The earlier research said Room KMP guide shows androidx.room3 3.1.0-alpha04 with sqlite-bundled 2.7.1. The guide still shows those versions, but 3.1.0-alpha04 is an alpha. The newest stable Room 3 is 3.0.3 and 3.0.0 went stable on 01 Jul 2026. sqlite 2.7.1 is stable. [Source](https://developer.android.com/jetpack/androidx/releases/room3).
- The earlier research said the Room KMP guide targets Android, iOS and JVM desktop. Room 3 also targets JS and WasmJS. The bundled driver table lists Android, iOS, Mac, Linux and JVM desktop. [Source](https://developer.android.com/kotlin/multiplatform/sqlite).
- The earlier research said Room KMP requires suspend DAOs off Android. Google's pages now disagree. The KMP guide still exempts androidMain DAOs, but the Room 3.0 notes say DAO functions must be suspending unless they return a reactive type. [Source](https://developer.android.com/jetpack/androidx/releases/room3).
- The earlier research said it had no 2026 source on encrypted SQLite and had not researched WorkManager-style background sync. Both are now covered for Kotlin. The SQLCipher README documents Room 2 and Room 3, and WorkManager 2.12.0 is stable (23 Sep 2026). [Source](https://raw.githubusercontent.com/sqlcipher/sqlcipher-android/master/README.md).
- The earlier research said third-party SQLCipher libraries exist for KMP but none plug into Room. For Android this is out of date. The vendor's sqlcipher-android 4.21.0 documents Room 2 integration (SupportOpenHelperFactory) and Room 3 integration (a SQLCipherDriver). The README is Android only (API 23 and up). Whether any KMP-wide SQLCipher library plugs into Room is not established. [Source](https://raw.githubusercontent.com/sqlcipher/sqlcipher-android/master/README.md).
- The earlier research said the SQLDelight releases API returned 403 and its versions were unverified. The API now answers and lists 2.4.1 (2026-10-06, not a pre-release) as newest. Maven Central metadata for the Android driver also shows 2.4.1. [Source](https://api.github.com/repos/sqldelight/sqldelight/releases?per_page=5).
- The earlier research said Doze and battery optimisation for a plugged-in POS tablet were not researched. Doze starts only when the device is unplugged, stationary and screen off, and plugging in exits it. Bucket limits apply only on battery, except the restricted bucket (8 days without interaction on Android 13 and later). [Source](https://developer.android.com/topic/performance/appstandby).
- The earlier research said the 7-day lock uses the local clock plus the last sync time, and that a clock change must not extend the limit. The platform says the wall clock can jump either way. elapsedRealtime is monotonic but counts since boot. The network time clock cannot be changed by the user but needs API 33 and is not for security. TrustedTime needs the device to be online after boot. [Source](https://developer.android.com/reference/android/os/SystemClock).
- The earlier research said the sync queue would be drained with WorkManager and exponential backoff, with the queue persisted in Room or DataStore. WorkManager default backoff is exponential from 30 s. Room fits a queue, and no source supports DataStore for a queue of thousands of sales. [Source](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work).
- The earlier research also weighed a Tauri-based Android app. The owner's decision of 11 December 2026 for Kotlin with Jetpack Compose closes that option, so the Tauri notes on foreground services remain only as platform facts, which are covered above.

## Not established

- The SQLite version inside androidx.sqlite sqlite-bundled 2.7.1 and its compile options are not stated in the sources. FTS5 support is stated by the Room 3 Fts5 page.
- No primary source shows whether the OS SQLite on Android 10 to 16 includes FTS5. An undated third-party page says FTS5 is only likely on API 24 and higher, which does not settle Android 10 and later. FTS5 in SQLCipher builds is also not established.
- No measurements exist for FTS5 on 10,000 rows, Room or Paging on a 3 GB tablet, APK size of bundled SQLite or SQLCipher per ABI, or SQLCipher overhead. The volumes of 10,000 catalogue items and 3,500 queued sales for a 7-day backlog are unsourced.
- The minSdk of Room 3 and Room 2.8 is not established.
- WorkManager's per-run time limit for uploading a 7-day backlog is not established. User-initiated data transfer jobs were only named, not researched.
- For sqlcipher-android 4.21.0, the release date from GitHub, the 16 KB alignment (only "since 4.6.1" from a June 2025 post), the Community Edition licence terms and the stability of the Room 3 SQLCipherDriver sample are unverified.
- For SQLDelight, the primary docs for the Android driver, FTS5 support and the encryption path with 2.4.1 are unverified. Only community threads exist in the sources.
- Whether Sunmi V2s, iMin and Advan Tab VX Neo ship Google Play services, use file-based encryption, or apply vendor background-kill rules is not established.
- Whether devices that launched on older Android and were upgraded lack file-based encryption is not stated on the Android Source page.
- How to detect a device reboot reliably for elapsedRealtime anchoring, for example with a boot-count setting, is not established.
- Android 17 behaviour is not established. Android 16 foreground-service rules beyond the job-quota change were not found.
- The release date and minimum Kotlin version of kotlinx-datetime 0.8.0 are not on the changelog, and java.time desugaring on Android is not established. The release date of the Play services Time API 16.0.1 and of Compose runtime-saveable 1.13.1 is not shown. Which KSP and Kotlin versions Room 3.0.3 accepts is not established.
- Proto DataStore specifics, such as the protobuf or kotlinx serialization artifacts, are not established.
