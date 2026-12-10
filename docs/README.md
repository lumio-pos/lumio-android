# Docs

## Start here

- [stack.md](stack.md): the stack of the cashier app and the owner app, layer by layer. Each pick has its version as checked, a status (Fixed, Default or Open), risks and sources. The file also lists what the apps need from the API, what to measure on a real device and what is not established.
- [design-system.md](design-system.md): the plan for re-creating the Astryx Neutral theme in Jetpack Compose. It covers the routes considered, every token value read with its Compose target, computed contrast, the components a point of sale needs, fonts, icons, the order of work and the risks.
- [features.md](features.md): the proposed feature scope. It sorts the owner's suggestions F1 to F22 into releases, details release 1 and lists the release 1 screens of both apps. The owner confirmed the release split on 11 December 2026. A first slice is confirmed only where the file names a decision.
- [open-questions.md](open-questions.md): every point not decided yet, grouped by who decides it (the owner, the Android developer, the team). Each question has options, a recommendation and the work that waits on it.

## First steps

Assessment: the order below starts with the work that no open question holds back.

1. Read the Fixed list in [CLAUDE.md](../CLAUDE.md). It holds the decisions of the owner.
2. Create the Gradle project with the toolchain of layer 1 in [stack.md](stack.md): its Fixed parts, plus KSP and the Default versions unless the Android developer changes them (D1). No page states that KSP 2.3.15 works with Kotlin 2.5.0, so test that pair in the first build.
3. Start the design-system module in the order of work in [design-system.md](design-system.md). The Neutral values there were read from main, so re-read them at the 0.7.22 tag first. Steps 1 and 2 there wait on no question. The token generator waits on O17, the component base on D4, the type scale on T1, the icon set on T2 and the dark theme on O18.

Work that waits on an open question:

- The database driver setup waits on O14 (database encryption) and the database library line (D2). The sync approach is fixed as a custom operation log in [CLAUDE.md](../CLAUDE.md).
- The PIN failure lock waits on T6 (threshold and release).
- minSdk, the ABI filter and the first printer and scanner drivers wait on O2 (device floor and day-one hardware).
- The generated API client waits on O6 (how the Android developer gets openapi.json), then on the generator spike (D3).
- The signing key, the distribution channels and the registration for Android developer verification wait on O8.
- CI and its required checks wait on T3.

These docs do not name who registers the organisation for Android developer verification or who supplies the test devices. Ask the owner.

## Research

- [research/toolchain-and-ui.md](research/toolchain-and-ui.md): Kotlin, the Android Gradle plugin, Gradle, JDK and KSP, API levels and Google Play rules, R8 and baseline profiles, Jetpack Compose, Material 3, adaptive layouts, navigation, and platform behaviour at target SDK 36 and 37.
- [research/astryx-and-compose-theming.md](research/astryx-and-compose-theming.md): what Astryx ships, Meta's native package and its Android drafts, the Neutral theme tokens, Figtree, Lucide icons, the Compose design system pattern, screenshot testing and the WebView route.
- [research/local-data-and-sync.md](research/local-data-and-sync.md): Room 3 and Room 2, SQLite drivers and full-text search, SQLDelight, Paging, DataStore, SQLCipher and file-based encryption, WorkManager, Doze and foreground services, trustworthy time for the 7-day offline lock, the open cart, kotlinx-datetime and the 16 KB page-size rule.
- [research/network-and-auth.md](research/network-and-auth.md): Ktor, OkHttp, Retrofit and kotlinx.serialization, OpenAPI client generators and the utoipa document, token storage, Android Keystore and key attestation, Play Integrity, Sign in with Google, staff PIN hashing, kiosk mode, backup and certificate pinning.
- [research/hardware-and-media.md](research/hardware-and-media.md): Sunmi and iMin printer SDKs and scanners, generic ESC/POS over Bluetooth and USB, the cash drawer, barcode scanning with ML Kit and CameraX, Google Play services on point-of-sale devices, Coil and Glide, the photo picker and photo resizing.
- [research/architecture-quality-and-delivery.md](research/architecture-quality-and-delivery.md): Google's architecture and modularization guidance, dependency injection (Hilt, Koin, Metro, manual), testing tools, Gradle Managed Devices, Lint, detekt, ktlint, ktfmt and Spotless, CI on GitHub Actions, crash reporting and delivery paths.
- [research/cross-platform.md](research/cross-platform.md): sharing code with a Windows and Linux cashier through Kotlin Multiplatform, Compose Multiplatform desktop or a Rust core with UniFFI, and sharing by contract, tokens and test vectors only.

## How to read

- A sentence marked "assessment" is a judgement, not a sourced fact.
- The stack and its sources were checked on 11 December 2026. The feature suggestions of the owner were sorted on the same day.
- In [open-questions.md](open-questions.md), the team means the owner and the Android developer together.
- Phrases such as "the earlier project research", "the earlier project research on the backend" and "the stack of the API" point to planning notes that this repository does not hold. Read the sentence as context. If it blocks your work, ask the owner.
- The Windows/Linux cashier is the desktop cashier for Windows and Linux PCs. It is not in release 1 and is released after it. The team's existing cashier app is a desktop app built with Tauri and React, which this repository does not hold (O25).
- The web back office and the desktop cashier are separate repositories, `lumio-web` and `lumio-desktop`. This repository holds neither.
