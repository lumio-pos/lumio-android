# Networking, the OpenAPI client, authentication, token storage and device security

Checked on 11 December 2026 for the Lumio Android apps. Each fact links to the page it comes from. A sentence marked "assessment" is a judgement, not a sourced fact.

## Takeaway

- The HTTP layer has two sound paths. One is Ktor with the OkHttp engine. The other is OkHttp 5 directly, with Retrofit as an optional wrapper. The Ktor Android engine has no HTTP/2 or WebSocket support, so it is out on Android.
- Client generation from the OpenAPI document is unproven. OpenAPI Generator marks 3.1 support as beta and marks oneOf, anyOf, allOf and polymorphism as unsupported for Kotlin. Fabrikt states no 3.1 matrix. The backend document may declare 3.1 or 3.2. The first task is a generator spike on the real document.
- Do not start new code on `androidx.security:security-crypto`. Google deprecated all of it and ships no more releases. Use an AES-GCM key held in Android Keystore. Tink with a Keystore-held key is an unconfirmed option, because Tink's minimum Android API and Keystore integration are not confirmed.
- PIN hashing has a low-risk default in platform PBKDF2, which needs no native code. Argon2kt is a native library with no release since September 2024. If the apps ship through Google Play, Google Play requires 16 KB page-size support from 1 February 2027, which native libraries must meet.
- Sign in with Google through Credential Manager needs Google Play services on Android 13 and lower. The cashier signs in with a PIN, so the cashier should not depend on it. The owner app can use it on Google-certified phones.
- Play Integrity and key attestation depend on whether the target tablets and handhelds are Google-certified. That is not established for Sunmi, iMin or Advan units.
- Offline selling for up to 7 days makes certificate pinning risky. A tablet that misses a pin rotation cannot sync. Backup and device transfer must exclude the sales database, token store and PIN table.
- Real kiosk lock needs a device policy controller. Without one, only screen pinning is possible, and the user can leave it.
- The apps are Kotlin with Compose, so UI-stack wrappers for Credential Manager are not needed. Everything in this file is Android only. The Windows and Linux cashier stack is not decided, so Keystore, StrongBox and Android attestation findings do not carry over to it. On 11 December 2026 the owner chose GPUI, a Rust UI framework, for that cashier. The findings still do not carry over.

## Versions checked

| Component | Latest stable | Released | Maturity |
|---|---|---|---|
| Ktor client (ktor-client-core, ktor-client-okhttp) | 3.6.2 | 2026-11-25 | stable |
| Ktor SSE plugin | 3.6.2 (ships with Ktor) | 2026-11-25 | stable |
| Retrofit | 3.0.0 | 2025-05-15 | stable |
| OkHttp | 5.5.1 | 2026-10-22 | stable |
| okhttp-sse | 5.5.1 | 2026-10-22 | stable |
| kotlinx-serialization-json | 1.13.0 | 2026-11-11 | stable |
| OpenAPI Generator | 7.28.0 | 2026-11-26 | stable |
| Fabrikt | 30.0.0 | 2026-12-08 | stable |
| androidx.security:security-crypto | 1.1.0 | 2025-07-30 | deprecated |
| Tink (tink-android) | 1.24.0 | 2026-10-16 | stable |
| Play Integrity (com.google.android.play:integrity) | 1.6.0 | 2025-11-20 | stable |
| androidx.credentials | 1.6.0 | 2026-04-08 | stable |
| googleid | 1.2.1 | 2026-09-16 | stable |
| Argon2kt | 1.6.0 | 2024-09-06 | not established |

The Fabrikt date is the GitHub release date. Maven Central shows 2026-12-09, see the Fabrikt section.

## Findings

### Ktor client

Kotlin HTTP client for the REST API, with coroutines, kotlinx.serialization content negotiation and the OkHttp engine on Android.

- Ktor 3.6.2 was published on 2026-11-25 and is not a pre-release. Maven Central lists it as latest for ktor-client-core, updated 2026-11-26. [GitHub releases](https://api.github.com/repos/ktorio/ktor/releases?per_page=4), [Maven Central](https://repo1.maven.org/maven2/io/ktor/ktor-client-core/maven-metadata.xml)
- Older lines are still patched. Ktor published 3.1.4, 3.2.4 and 3.5.3 on 2026-12-02. [GitHub releases](https://api.github.com/repos/ktorio/ktor/releases?per_page=4)
- The 3.6.2 notes mention an OkHttp WebSocket send hang. [GitHub releases](https://api.github.com/repos/ktorio/ktor/releases?per_page=4)
- The OkHttp engine needs Android 5.0+ and Java 8+, and supports HTTP/2 and WebSockets. The Android engine supports neither. [Ktor engines](https://ktor.io/docs/client-engines.html)
- The Ktor 3.1.3 changelog lists a ticket about OkHttp connections that stay active after the request is cancelled, even after the 3.1.2 SSE fix. [Ktor 3.1 changelog](https://ktor.io/changelog/3.1/)

Concerns:
- Only the OkHttp engine is a candidate on Android. [Ktor engines](https://ktor.io/docs/client-engines.html)
- The cancel-after-connection ticket concerns the SSE path. Test cancel and reconnect on the dashboard stream. [Ktor 3.1 changelog](https://ktor.io/changelog/3.1/)

Assessment: Workable and actively maintained. It pairs naturally with kotlinx.serialization and coroutines for one Kotlin developer. It adds a layer on top of OkHttp, so it costs a little more memory and has more moving parts than OkHttp alone.

Alternatives: OkHttp 5 directly with a thin hand-written or generated client. Retrofit 3, which is annotation based over OkHttp but has had no release since 2025-05-15.

### Ktor SSE plugin and OkHttp SSE

Receives the live owner-dashboard server-sent event stream in the owner app. The dashboard is the only SSE consumer.

- The Ktor docs install the plugin with `install(SSE)`. The page example uses the CIO engine and lists no supported engines. [Ktor SSE docs](https://ktor.io/docs/client-server-sent-events.html)
- Automatic reconnection works when `maxReconnectionAttempts` is above 0. The page warns about long-lived streams with the All buffer policy. [Ktor SSE docs](https://ktor.io/docs/client-server-sent-events.html)
- The Ktor 3.1.2 changelog references an `OkHttpSSESession` implementation, so the OkHttp engine has SSE support. [Ktor 3.1 changelog](https://ktor.io/changelog/3.1/)
- Maven Central lists okhttp-sse 5.5.1 as latest, updated 2026-10-22, in step with OkHttp. [Maven Central](https://repo1.maven.org/maven2/com/squareup/okhttp3/okhttp-sse/maven-metadata.xml)
- The OkHttp changelog for 5.0.0-alpha.11 records a fix to stop logging response bodies for server-sent events. [OkHttp changelog](https://raw.githubusercontent.com/square/okhttp/master/CHANGELOG.md)

Concerns:
- The Ktor docs page does not say which engines support SSE. Use the OkHttp engine and verify on a device. [Ktor SSE docs](https://ktor.io/docs/client-server-sent-events.html)
- The okhttp-sse module docs page returned 404, so any experimental status is not checked.

Assessment: The Ktor plugin fits the owner app if Ktor is chosen, with reconnect built in. The stream still needs a last-event position to resume from, because Ktor does not do that. okhttp-sse is simple and small for a single read-only stream.

Alternatives: okhttp-sse EventSource with plain OkHttp. The Ktor plugin offers a coroutine Flow API.

### OkHttp

HTTP and TLS client engine, used directly or under Ktor and Retrofit.

- OkHttp 5.5.1 is the newest stable release, dated 2026-10-22. It blocks eight compromised eMudhra intermediate certificates. [OkHttp changelog](https://raw.githubusercontent.com/square/okhttp/master/CHANGELOG.md)
- OkHttp works on Android 5.0+ (API 21+) and Java 8+. [OkHttp README](https://github.com/square/okhttp)
- 5.0.0 (2025-07-02) is the first stable 5.x. OkHttp is now packaged as separate JVM and Android artifacts. [OkHttp changelog](https://raw.githubusercontent.com/square/okhttp/master/CHANGELOG.md)
- 5.5.0 added opt-in Encrypted Client Hello. It needs platform ECH support, which today only Android 17 (API 37, released June 2026) has. It does not apply on an Android 10 floor. [OkHttp changelog](https://raw.githubusercontent.com/square/okhttp/master/CHANGELOG.md)

Concerns:
- The OpenAPI Generator kotlin generator defaults to `jvm-okhttp4` and lists no okhttp5 library, so generated code and OkHttp 5 can diverge. [Generator docs](https://openapi-generator.tech/docs/generators/kotlin/)

Assessment: The sound base layer for networking, SSE and the certificate checks of this product. Android 5.0+ is far below the Android 10 floor.

Alternatives: Ktor Android or CIO engine. Not recommended here, because the Android engine has no HTTP/2.

### Retrofit

Annotation-based REST interface layer over OkHttp. It is the target of the OpenAPI Generator `jvm-retrofit2` library.

- Retrofit 3.0.0 was published on 2025-05-15, the same day as 2.12.0. There has been no release since, about 19 months as of 11 December 2026. [GitHub releases](https://api.github.com/repos/square/retrofit/releases?per_page=3)
- Maven Central lists 3.0.0 as latest and release, last updated 2025-05-15. [Maven Central](https://repo1.maven.org/maven2/com/squareup/retrofit2/retrofit/maven-metadata.xml)

Concerns:
- OkHttp shipped 5.2 to 5.5.1 in the same period, per its Maven metadata. This is a slow cadence, not a deprecation.

Assessment: Fine and widely understood, but it offers little over Ktor for a coroutines-only app. Choose it mainly if the generator you pick targets it.

Alternatives: Ktor client, which is Kotlin native with a more active release cadence.

### kotlinx.serialization

JSON encoding and decoding of DTOs and sync payloads.

- 1.13.0 was published on 2026-11-11 and built with Kotlin 2.4.10. It reverts a breaking exception-propagation change in the Json encoder and decoder from 1.12.0 (2026-10-19). [GitHub releases](https://api.github.com/repos/Kotlin/kotlinx.serialization/releases?per_page=3)
- The 1.12.0 notes say to update to 1.13.0 instead. [GitHub releases](https://api.github.com/repos/Kotlin/kotlinx.serialization/releases?per_page=3)
- Maven Central lists 1.13.0 as latest and release. The 1.12.0-RC tag is marked non-pre-release by the API despite its name. [Maven Central](https://repo1.maven.org/maven2/org/jetbrains/kotlinx/kotlinx-serialization-json/maven-metadata.xml)

Concerns:
- Pin 1.13.0 or later and avoid 1.12.0. [GitHub releases](https://api.github.com/repos/Kotlin/kotlinx.serialization/releases?per_page=3)

Assessment: The default choice. It is Kotlin native, needs no reflection, has a small footprint and is supported by the Ktor, Retrofit and generator options in this file.

Alternatives: Moshi with codegen, which is the OpenAPI Generator default for Kotlin. It is not needed if kotlinx is chosen.

### OpenAPI Generator (kotlin client)

Generates a Kotlin API client and models from the OpenAPI document that the Rust backend serves.

- 7.28.0 is the latest stable release, dated 2026-11-26. The README lists OpenAPI 3.1 as beta support. [README](https://github.com/OpenAPITools/openapi-generator/blob/master/README.md)
- The kotlin generator is marked STABLE. The library option offers `jvm-okhttp4` (default), `jvm-ktor`, `jvm-retrofit2`, `multiplatform`, `jvm-vertx` and others. `jvm-okhttp5` is not listed. [Generator docs](https://openapi-generator.tech/docs/generators/kotlin/)
- `serializationLibrary` offers moshi (default), gson, jackson and kotlinx_serialization. `useCoroutines` is documented for the retrofit2 library only. [Generator docs](https://openapi-generator.tech/docs/generators/kotlin/)
- The feature table marks oneOf, anyOf, allOf and polymorphism as not supported for kotlin. [Generator docs](https://openapi-generator.tech/docs/generators/kotlin/)
- The roadmap page names only OAS 3.0 features (anyOf, oneOf, callbacks) as short-term work and does not mention 3.1. [Roadmap](https://openapi-generator.tech/docs/roadmap/)

Concerns:
- OpenAPI 3.1 is beta and composition keywords are unsupported for kotlin, so a document that uses composition may generate poorly. [README](https://github.com/OpenAPITools/openapi-generator/blob/master/README.md), [Generator docs](https://openapi-generator.tech/docs/generators/kotlin/)
- Coroutine support is documented only for `jvm-retrofit2`. Suspend functions in `jvm-ktor` are not checked.

Assessment: The most maintained option. The 3.1 and polymorphism caveats mean the first step is a spike that generates from the real document. If a generator is used, pair it with `jvm-ktor` or `jvm-retrofit2` and kotlinx_serialization.

Alternatives: Fabrikt. A hand-written Ktor client over shared DTOs, since the API surface for two apps may be small.

### Fabrikt

Alternative generator for Kotlin models and a Ktor client from an OpenAPI 3 document.

- Maven Central lists io.fabrikt:fabrikt 30.0.0 as latest and release, last updated 2026-12-09. [Maven Central](https://repo1.maven.org/maven2/io/fabrikt/fabrikt/maven-metadata.xml)
- The GitHub release for 30.0.0 is dated 2026-12-08, so the table shows 2026-12-08. [GitHub releases](https://api.github.com/repos/cjbooms/fabrikt/releases?per_page=5)
- The README lists a Ktor client with Jackson or kotlinx.serialization models, an OkHttp client and Spring HTTP interface clients. [README](https://github.com/fabrikt-io/fabrikt)
- It is built for OpenAPI 3. The README mentions 3.1 only for JSON Schema input conversion and gives no 3.0 versus 3.1 matrix. It makes no Android claim. [README](https://raw.githubusercontent.com/fabrikt-io/fabrikt/master/README.md)
- It supports sealed-class polymorphism and discriminated allOf. Subtype deduction needs distinguishing required fields. The `SUSPEND_MODIFIER` option is documented for OpenFeign clients only. [README](https://raw.githubusercontent.com/fabrikt-io/fabrikt/master/README.md)
- The README Gradle examples use `jvmTarget = "17"`. [README](https://raw.githubusercontent.com/fabrikt-io/fabrikt/master/README.md)

Disagreement between sources: the two sources disagree on the date, 2026-12-09 on Maven Central and 2026-12-08 on the GitHub release. They also name different repositories, `fabrikt-io/fabrikt` for the README and `cjbooms/fabrikt` for the release list. Both dates are close, and the difference does not change any choice.

Concerns:
- Major version 30 follows 29.0.0 to 29.3.0, so generated output and options may change between releases. [Maven Central](https://repo1.maven.org/maven2/io/fabrikt/fabrikt/maven-metadata.xml)
- There is no stated OpenAPI 3.1 matrix and no confirmed suspend functions for the Ktor client.

Assessment: Likely a better fit for Kotlin-only output with kotlinx.serialization than the generic generator, if it handles the real document. It needs the same spike. Pin the version, because majors move fast.

Alternatives: OpenAPI Generator kotlin, which has a larger community and weaker polymorphism. openapi-kgen by kroegerama, whose README says OpenAPI 3.0.0 and higher with coroutines and Moshi on Retrofit and OkHttp, with no releases shown on its page.

### utoipa document (the generator input)

The OpenAPI document produced by the backend. Every client generator must accept it.

- The utoipa 6.0.0 docs list OpenAPI 3.1 in the features list. The same page describes its `openapi` module as an implementation of Spec V3.2. The page does not say which version the generated document declares. [docs.rs](https://docs.rs/utoipa/latest/utoipa/)
- Generator support for 3.1 is beta in OpenAPI Generator and unstated in Fabrikt. [OpenAPI Generator README](https://github.com/OpenAPITools/openapi-generator/blob/master/README.md)

Concerns:
- A 3.1 document, with type arrays containing null and the JSON Schema dialect, is the weakest-supported input for both generators.

Assessment: Treat generation as unproven until a run on the real output succeeds. Generate the document and read its `openapi` field before choosing a generator. Keep the option to hand-write DTOs.

### Token storage: security-crypto and Tink

What stores the refresh token and the PIN verifiers at rest.

- Google states that all APIs in security-crypto were deprecated at stable 1.1.0 and that no further releases are coming. [Cryptography page](https://developer.android.com/privacy-and-security/cryptography)
- The 1.1.0-beta01 release note gives the replacement: platform APIs and direct use of Android Keystore. [Security release notes](https://developer.android.com/jetpack/androidx/releases/security)
- 1.1.0 is the only stable release and the group page shows no alpha, beta or rc. It is dated 2025-07-30. [Security release notes](https://developer.android.com/jetpack/androidx/releases/security)
- Maven Central lists tink-android 1.24.0 as latest and release, last updated 2026-10-16. [Maven Central](https://repo1.maven.org/maven2/com/google/crypto/tink/tink-android/maven-metadata.xml)
- The Tink known-issues page defers the minimum Android version to a Setup page, which returned 404. [Tink known issues](https://developers.google.com/tink/known-issues)

Concerns:
- Security-crypto is deprecated with no future fixes. Do not start new code on it. [Cryptography page](https://developer.android.com/privacy-and-security/cryptography)
- Tink's minimum Android API and its Keystore integration are not confirmed from an opened page.

Assessment: Avoid security-crypto. Store the refresh token and PIN verifiers under an AES-GCM key generated in Android Keystore. Tink with a Keystore-held key is an unconfirmed option. For a few secrets, direct Keystore is simpler and adds no dependency.

Alternatives: Android Keystore AES/GCM key plus a Room or DataStore blob, which is Google's stated replacement. Tink (tink-android), unconfirmed as above.

### Android Keystore, StrongBox and key attestation

Holds the key that wraps stored secrets. Key attestation can let a server check that a key is hardware-backed.

- Key material never enters the app process and can be bound to a TEE or a secure element. `KeyInfo.getSecurityLevel()` (API 29+) reports TRUSTED_ENVIRONMENT or STRONGBOX. [Keystore](https://developer.android.com/privacy-and-security/keystore)
- Hardware binding is enabled only if the secure hardware supports the algorithm combination, so a key can end up in software. [Keystore](https://developer.android.com/privacy-and-security/keystore)
- Apps should avoid using `AndroidKeyStore` on the main thread. [Keystore](https://developer.android.com/privacy-and-security/keystore)
- Devices on Android 9+ can include StrongBox. It is optional per device. Check `FEATURE_STRONGBOX_KEYSTORE`. [Keystore](https://developer.android.com/privacy-and-security/keystore)
- StrongBox supports ECDSA P-256, AES 128 and 256 and HMAC-SHA256. If it cannot serve a request, `StrongBoxUnavailableException` is thrown and the app should generate the key without the flag. [Keystore](https://developer.android.com/privacy-and-security/keystore)
- Google says StrongBox is not necessary for most apps. [Keystore](https://developer.android.com/privacy-and-security/keystore)
- Tokens that must be backed up should not sit in shared preferences or a file. Use Block Store. [Auto Backup](https://developer.android.com/identity/data/autobackup)
- Hardware attestation is trusted only if the chain roots in the Google attestation root and `attestationSecurityLevel` is TrustedEnvironment or StrongBox, with revocation checked. Validation must run on a separate trusted server. [Key attestation](https://developer.android.com/privacy-and-security/security-key-attestation)
- Attestation was not required until Android 8.0 (API 26). [Key attestation](https://developer.android.com/privacy-and-security/security-key-attestation)
- If the root is not a Google attestation root, Google makes no claim about the hardware. The attestation does not prove the key is in secure hardware, but that does not mean the key is compromised. Software attestation is signed with a key hardcoded in Android source, so it can be forged. For non-Play devices the maker may define its own root, and the page adds that Google is not aware of any maker doing so. [Key attestation](https://developer.android.com/privacy-and-security/security-key-attestation)
- The page still says in the future tense that a second Google root begins signing on 1 February 2026, a date now past. Devices that launch with Android 16 support only Remote Key Provisioning. [Key attestation](https://developer.android.com/privacy-and-security/security-key-attestation)
- Google recommends its Kotlin verifier at `github.com/android/keyattestation`, which shows no releases on its page. [Key attestation library](https://github.com/android/keyattestation)
- The revocation list is a JSON file at a Google URL, and the `Cache-Control` header sets how often to refresh it. [Key attestation](https://developer.android.com/privacy-and-security/security-key-attestation)

Concerns:
- A compromised OS can still use any app key on the device. Only extraction is prevented. The device key proves possession, not that the cashier is honest. [Keystore](https://developer.android.com/privacy-and-security/keystore)
- The recommended verifier is Kotlin and the backend is Rust, so the server needs its own chain, revocation and extension parsing.
- A tablet on a non-Google root yields no hardware proof. The enrolment policy must say whether to enrol it anyway.
- The code must catch `StrongBoxUnavailableException` and fall back. StrongBox availability on the target tablets is unknown.

Assessment: Keystore fits well for wrapping stored secrets. A non-exportable ECDSA P-256 device key that signs refresh requests is a design proposal, not a sourced fact. Hardware backing on Sunmi and iMin units is not established. Request StrongBox opportunistically and record the resulting security level at enrolment, but do not make it a requirement. Use attestation as a risk signal at enrolment, not a gate, until the real tablets and handhelds are tested.

Alternatives: Play Integrity API for attestation (next section).

### Play Integrity API

Optional device and app integrity verdict at enrolment or refresh.

- Google Maven lists com.google.android.play:integrity 1.6.0 as latest, last updated 2025-11-20. The library has no alpha or beta suffix. [Google Maven](https://dl.google.com/android/maven2/com/google/android/play/integrity/maven-metadata.xml)
- The verdict covers a genuine app on a genuine certified device. The default quota is 10,000 requests per day across all installs. [Overview](https://developer.android.com/google/play/integrity/overview)
- A quota increase needs the app to be on Google Play and the Cloud project linked in Play Console. [Setup](https://developer.android.com/google/play/integrity/setup)
- Play services and the Play Store are hard requirements. Without the Play Store app, no verdict is returned. [Error codes](https://developer.android.com/google/play/integrity/error-codes)
- Standard requests need API 23+ for library 1.4.0 and later. App licensing returns UNLICENSED for sideloaded installs. [Setup](https://developer.android.com/google/play/integrity/setup)
- Device recall is beta, and pricing for high-scale usage may apply after general release. [Setup](https://developer.android.com/google/play/integrity/setup)

Concerns:
- Devices without Google Play services and the Play Store cannot return a verdict. [Error codes](https://developer.android.com/google/play/integrity/error-codes)
- Sideloaded or MDM-installed builds return UNLICENSED for the licensing verdict. [Setup](https://developer.android.com/google/play/integrity/setup)

Assessment: Only useful if the product ships through Google Play on certified devices. Sunmi and iMin Play certification is unknown, so do not depend on it for enrolment.

Alternatives: Key attestation verified on the Rust server. The key attestation page trusts hardware attestation only when the chain roots in a Google attestation root, and says the attestation does not prove secure hardware otherwise. [Key attestation](https://developer.android.com/privacy-and-security/security-key-attestation)

### Sign in with Google (androidx.credentials and googleid)

Sign in with Google for owner and manager sign-in, through Credential Manager and the ID token parser.

- Stable androidx.credentials is 1.6.0, released 2026-04-08. The only other line is 1.7.0-alpha03 (2026-07-29), and Google Maven's latest tag is that alpha. [Release notes](https://developer.android.com/jetpack/androidx/releases/credentials)
- Google's Sign in with Google implementation guide shows `1.7.0-alpha03` in its dependency snippet, an alpha. [Implementation guide](https://developer.android.com/identity/sign-in/credential-manager-siwg-implementation)
- Sign in with Google through Credential Manager works on Android 4.4 (API 19) and higher. The guide recommends both the bottom sheet and a distinct button. A server client ID and a nonce are set in the request. [Guide](https://developer.android.com/identity/sign-in/credential-manager-siwg)
- `credentials-play-services-auth` is needed on devices running Android API level 33 and lower. [Release notes](https://developer.android.com/jetpack/androidx/releases/credentials)
- A minimum Google Play services APK version is baked into the library from 1.3.0-alpha01. [Release notes](https://developer.android.com/jetpack/androidx/releases/credentials)
- The troubleshooting guide documents a `TransactionTooLargeException` on Android 14+ with multiple Google accounts, fixed in Play services 24.40 and later. [Troubleshooting](https://developer.android.com/identity/sign-in/credential-manager-troubleshooting-guide)
- The ID token must be validated on the server. Brand verification is required for the app name to show on the consent screen. [Guide](https://developer.android.com/identity/sign-in/credential-manager-siwg)
- 1.6.0-alpha05 moved the default minSdk from 21 to 23. [Release notes](https://developer.android.com/jetpack/androidx/releases/credentials)
- Google Maven lists googleid 1.2.1 as latest, updated 2026-09-16. Versions run 1.0.1, 1.1.0, 1.1.1, 1.2.0, 1.2.1. [Google Maven](https://dl.google.com/android/maven2/com/google/android/libraries/identity/googleid/googleid/maven-metadata.xml)
- If parsing fails with `GoogleIdTokenParsingException`, the guide says to update this library. The guide leaves its version as a placeholder. [Implementation guide](https://developer.android.com/identity/sign-in/credential-manager-siwg-implementation)

Concerns:
- On Android 10 to 13 it needs the `credentials-play-services-auth` module, and so Google Play services on the device. [Release notes](https://developer.android.com/jetpack/androidx/releases/credentials)
- Without Google Play services there is no Sign in with Google. Email or PIN-plus-device paths must exist for those units.

Assessment: Use stable 1.6.0 on Google-certified phones and tablets, with googleid 1.2.1. Pin stable and ignore the alpha in the guide snippet. The cashier app should not depend on it, because staff sign in with a PIN. googleid is required if Google sign-in is used.

Alternatives: Backend-driven OAuth with the system browser and PKCE. No source in this file covers it, so its behaviour without Google Play services is unverified.

### Staff PIN hashing (PBKDF2 and Argon2kt)

Hashes the staff PIN on the device, with a random salt and a per-staff failure counter.

- PBKDF2withHmacSHA256 and the SHA-512 variant are available from API 26. PBKDF2withHmacSHA1 is available from API 10. The product floor is Android 10 (API 29). [SecretKeyFactory](https://developer.android.com/reference/javax/crypto/SecretKeyFactory)
- Google's cryptography page recommends SHA-2 family primitives and AES in CBC or GCM mode with 256-bit keys. [Cryptography page](https://developer.android.com/privacy-and-security/cryptography)
- Maven Central lists argon2kt 1.3.0 to 1.6.0, latest 1.6.0, last updated 2024-09-06. That is about 27 months without a release. [Maven Central](https://repo1.maven.org/maven2/com/lambdapioneer/argon2kt/argon2kt/maven-metadata.xml)
- The Argon2kt README describes an Android and Kotlin binding for the Argon2 hash. It lists no ABIs or minSdk, shows no release list and shows 5 open issues. [README](https://github.com/lambdapioneer/argon2kt)
- Apps targeting API 35 and higher must support 16 KB memory page sizes on 64-bit devices on Google Play. From 2027-02-01, updates that do not support them are blocked. Pure Kotlin or Java apps are compliant by default, and any native library must be rebuilt or checked for alignment. [Page sizes](https://developer.android.com/guide/practices/page-sizes)

Concerns:
- Assessment: PBKDF2 is not memory-hard, so a 4 to 6 digit PIN can be brute-forced offline at any iteration cost. The failure counter and encryption at rest carry the defence.
- Argon2kt is a JNI library. The 16 KB alignment of its 1.6.0 `.so` files is not established, and its last release predates the Play rule. [Maven Central](https://repo1.maven.org/maven2/com/lambdapioneer/argon2kt/argon2kt/maven-metadata.xml), [Page sizes](https://developer.android.com/guide/practices/page-sizes)
- Argon2 memory cost must fit a 3 GB device while other apps run. Measured figures are not established.
- Whether the product is distributed through Google Play at all is not stated, so the 16 KB rule applies only if it is.

Assessment: Platform PBKDF2 is the lower-risk default on 3 GB devices. Put the verifier table inside a Keystore-wrapped store and use a high iteration count tuned on the slowest tablet. Use Argon2kt only if its libraries are verified 16 KB aligned. The 16 KB rule is also a reason to prefer platform PBKDF2 over native bindings. Pure-Kotlin alternatives such as Tink through JCA are not verified.

Alternatives: Bouncy Castle `bcprov-jdk18on` 1.87 (2026-11-11 per Maven) is pure Java, but Argon2 support in it is not verified.

### Kiosk mode and FLAG_SECURE

Stop staff leaving the cashier app on a shared tablet, and block screenshots on sensitive screens such as PIN entry and owner reports.

- Only apps allowlisted by a device policy controller (DPC) can run in lock task mode. [Lock task mode](https://developer.android.com/work/dpc/dedicated-devices/lock-task-mode)
- Screen pinning looks similar, but the person using the device can exit it whenever they want. If the package is not allowlisted, `startLockTask()` puts the activity into screen pinning mode. [Lock task mode](https://developer.android.com/work/dpc/dedicated-devices/lock-task-mode)
- On Android 9 or later a DPC can start any app's activity in lock task mode. Lock task is available from Android 5.0. [Lock task mode](https://developer.android.com/work/dpc/dedicated-devices/lock-task-mode)
- `FLAG_SECURE` treats the window as secure, so it cannot appear in screenshots or on non-secure displays. [WindowManager.LayoutParams](https://developer.android.com/reference/android/view/WindowManager.LayoutParams#FLAG_SECURE)

Concerns:
- Real lock task needs the app to be a device owner or on an MDM allowlist. Without that, only screen pinning is possible. [Lock task mode](https://developer.android.com/work/dpc/dedicated-devices/lock-task-mode)
- Non-secure displays are blocked, so a customer-facing second screen may show blank. Test on dual-screen handhelds. [WindowManager.LayoutParams](https://developer.android.com/reference/android/view/WindowManager.LayoutParams#FLAG_SECURE)

Assessment: Offer screen pinning as the default and document lock task as optional hardening for shops with a managed device. Set `FLAG_SECURE` on the PIN pad and owner screens, not on the receipt or customer display window. Whether Sunmi or iMin units ship with their own kiosk mode is not established.

Alternatives: Vendor kiosk or MDM tools on Sunmi and iMin, which are not researched.

### Backup, device transfer and offline data

Controls whether the offline database, tokens and PIN table are copied to Google Drive or another device.

- Apps targeting API 23+ take part in Auto Backup by default. It covers shared preferences, files and databases, up to 25 MB per app user. [Auto Backup](https://developer.android.com/identity/data/autobackup)
- `android:allowBackup` defaults to true. On some Android 12+ makers, `allowBackup=false` stops cloud backup but not device-to-device transfer. [Auto Backup](https://developer.android.com/identity/data/autobackup)
- Apps targeting API 31+ control backup with `android:dataExtractionRules`, which has cloud-backup and device-transfer sections. Android 11 and lower use `fullBackupContent`. [Auto Backup](https://developer.android.com/identity/data/autobackup)
- Files in `getCacheDir()`, `getCodeCacheDir()` and `getNoBackupFilesDir()` are always excluded. [Auto Backup](https://developer.android.com/identity/data/autobackup)

Concerns:
- A restored or transferred database could duplicate unsynced offline sales on a second device. The page does not say whether Keystore keys move, so restored ciphertext may be unreadable.

Assessment: Exclude the sales database, token store and PIN table from both cloud backup and device transfer, and keep a server-side re-enrolment path. Set both rule sets because of the Android 11 and lower format.

### Network Security Configuration and certificate pinning

Enforces HTTPS only and, if chosen, pins the API certificate or CA keys.

- Pinning uses SHA-256 hashes of the SPKI in a pin-set per domain-config. A pin set should always include a backup key. [Network security config](https://developer.android.com/privacy-and-security/security-config)
- Without a backup pin, a CA change forces an app update to restore connectivity. [Network security config](https://developer.android.com/privacy-and-security/security-config)
- Pin expiry avoids lockout for old app versions, but setting an expiration time may let attackers bypass pinning. [Network security config](https://developer.android.com/privacy-and-security/security-config)
- Cleartext support is disabled by default from Android 9 (API 28). Certificate transparency is opt-in on Android 16 and default on Android 17. [Network security config](https://developer.android.com/privacy-and-security/security-config)
- Google's guidance is to use Network Security Configuration instead of custom TrustManager code. [Unsafe TrustManager](https://developer.android.com/privacy-and-security/risks/unsafe-trustmanager)

Concerns:
- A shop tablet kept offline for 7 days, or not updated, could miss a pin rotation and fail to sync. Pin to a long-lived key set with spares, or do not pin.
- Interaction with the backend's certificate renewal (Caddy) is not checked.

Assessment: Turn cleartext off. Optionally pin the CA or intermediate SPKI with two spare pins. Skip leaf-certificate pinning for an auto-renewing certificate.

Alternatives: No pinning, system CAs only. This has the lowest operational risk.

## Changed since the earlier project research

- The earlier research said Android can optionally use Credential Manager natively, and that wrappers for each UI stack were not verified. Credential Manager is available natively on Android. Stable androidx.credentials is 1.6.0 (2026-04-08), 1.7.0-alpha03 is the pre-release, and Sign in with Google through it works on API 19+. Google Play services are needed on API 33 and lower through `credentials-play-services-auth`. The note on per-stack wrappers is still unverified, and it does not apply to a native Kotlin app. [Credential Manager guide](https://developer.android.com/identity/sign-in/credential-manager-siwg)
- The earlier research said that on devices with a non-Google attestation root, software attestation "proves nothing". The page does not say that. It says the attestation does not prove the key is in secure hardware, but this does not mean the key is compromised. Software attestation can be forged. For non-Play devices the maker may define its own root, and Google says it is not aware of any maker doing so. Reword the earlier line. [Key attestation](https://developer.android.com/privacy-and-security/security-key-attestation)
- The earlier backend research said the utoipa 6.0.0 crate serves a JSON document and that the client generator for it was not researched, for TypeScript only. Kotlin generators are now researched. The utoipa docs list OpenAPI 3.1 as the format and also describe an `openapi` module for V3.2, so the version the document declares is not settled. The utoipa 6.0.0 release is dated 2026-09-22 on crates.io. Generators support 3.1 as beta or leave it unstated. [utoipa docs](https://docs.rs/utoipa/latest/utoipa/)
- The earlier research found no Sunmi or iMin documentation on TEE, StrongBox or Google Play certification. No such documentation is cited here either, so the gap stands. [Keystore](https://developer.android.com/privacy-and-security/keystore)

## Not established

- Whether the Sunmi V2s, iMin units and the Advan Tab VX Neo are Google-certified, have Google Play services, a TEE or StrongBox, or a Google attestation root. This decides Play Integrity, Credential Manager and attestation.
- Whether the apps are distributed through Google Play. This affects the Play Integrity quota and the 16 KB rule.
- The exact OpenAPI version utoipa 6.0.0 emits, and whether OpenAPI Generator kotlin or Fabrikt can generate a working client from the real document. Generation from the real document is unproven.
- The openapi-kgen generator is known only from its README. No releases are shown on its page.
- Suspend-function support and kotlinx_serialization quality in OpenAPI Generator `jvm-ktor` and `multiplatform`. Only the retrofit2 coroutine option is documented.
- Fabrikt's Ktor client suspend support and a stated OpenAPI 3.1 matrix. Its releases page and changelog were empty or 404.
- Whether the 7.25 to 7.28 OpenAPI Generator release notes contain OAS 3.1 fixes.
- Whether `generateOneOfAnyOfWrappers` works only for `jvm-retrofit2` with gson or kotlinx_serialization.
- Whether an 8.x line of OpenAPI Generator exists. 7.28.0 is the latest release confirmed above.
- The okhttp-sse module docs page returned 404, so any experimental status is not checked. Which OkHttp version `ktor-client-okhttp` 3.6.2 depends on is not checked. Ktor SSE on the Android engine is not checked.
- Argon2kt: ABIs, minSdk, last commit date and 16 KB alignment of its `.so` files. Whether Bouncy Castle 1.87 includes Argon2 on Android. Argon2 timing on a 3 GB tablet.
- Tink's minimum Android API and Keystore integration. Its Setup and key-management pages returned 404.
- `FLAG_SECURE`: the API level that added it, and its behaviour on built-in secondary displays of Sunmi handhelds.
- Vendor kiosk tooling on Sunmi and iMin, and whether device-owner provisioning is practical for shops.
- Whether Keystore keys survive an Auto Backup or device transfer restore. The backup page does not say.
- Rust-side parsing and revocation checking of key attestation chains. No Rust crate was checked.
- Retrofit 3.0.0 release notes and its kotlinx.serialization converter.
- Certificate pinning with the backend's TLS setup and Caddy certificate renewal.
- Backend-driven OAuth with the system browser and PKCE, which no source here covers.
