# Open questions

Points that are not decided yet and that affect the cashier app, the owner app or both. The stack points were checked on 11 December 2026. The feature points come from the owner's feature suggestions, sorted on 11 December 2026, and their IDs (F1 to F22) are those of [features.md](features.md). How an open question is handled is set in [CONTRIBUTING.md, section Docs](../CONTRIBUTING.md#docs).

Questions that concern only the API or the web back office are kept in their own repositories.

The letter in a question ID says who decides: O the owner, D the Android developer, T the team. F IDs are features in [features.md](features.md).

## The owner decides

### O2. What is the device floor, and which hardware must work on day one?

- **Options:**
  - Minimum Android version: minSdk 29 (Android 10) or minSdk 26 (Android 8).
  - RAM: 3 GB minimum (4 GB recommended), or 2 GB to admit the Sunmi V2s Plus (2 GB per Sunmi's page) and the iMin Swift 2.
  - ABI: arm64-v8a only, or arm64-v8a plus armeabi-v7a.
  - Day-one hardware: one Sunmi family, one Bluetooth printer and one USB printer. Or that list plus iMin devices. Or a broader list per first customer.
- **Recommendation:** Assessment: minSdk 29, 3 GB RAM after the real RAM of the Sunmi test handheld is confirmed, arm64-v8a only if the owner accepts that 32-bit units such as the iMin Swift 2 cannot install the app, and a short hardware list (one Sunmi family, one Bluetooth printer, one USB printer) fixed before the Android work starts. Sunmi's own V2s Plus page gives 2 GB RAM, while seller listings claim 3 GB. Bitmap memory and lmkd kills are the main failure on small devices. Play does not require dropping 32-bit. Adding armeabi-v7a means every native library (bundled SQLite, SQLCipher, ML Kit, printer SDKs) must ship an armv7 build, which was checked only for SQLCipher. No minSdk above 24 was found in the pages read, but the minSdk of Compose, Material 3, Hilt, Navigation 3 and Ktor was not established. On 11 December 2026 the owner said the day-one hardware is not known yet: a plain Android tablet with a separate Bluetooth printer, or an all-in-one point-of-sale device with a built-in printer. The owner will ask the first prospective customers.
- **Waits on it:** minSdk and the ABI filter in the build files, and the 16 KB check of each native library. Memory cache sizing for product photos. Which printer and scanner drivers are built and tested first: Sunmi built-in, iMin built-in, and generic ESC/POS over Bluetooth and USB (F10). The real-device runs in [stack.md](stack.md) and the per-model checks of RAM, ABI, GMS, file-based encryption, isLowRamDevice and Keystore security level. Database encryption (O14) and distribution (O8) also depend on what the floor devices support.
- **Read more:** [research/toolchain-and-ui.md](research/toolchain-and-ui.md), [research/hardware-and-media.md](research/hardware-and-media.md), [stack.md](stack.md)

### O3. Which actions need a supervisor by default, and which approvals must work offline?

- **Options:**
  - The default list of actions that need a supervisor, set from the owner's interview with a cafe head bar.
  - A short generic list shipped now (discounts above the role's ceiling, the employee discount, cash pay-outs, and a shift close with a cash difference) and tuned after the interview.
  - For each such action, an approval that works offline on the device, or an approval that needs a connection.
  - Also open: whether one staff member may work in several outlets at launch. In the proposed first slice of multiple outlets (F2), roles and staff are shared at tenant level and staff are assigned to outlets.
- **Recommendation:** Assessment: set both from the head bar interview, which the owner said on 10 December 2026 comes first. The owner decided on 11 December 2026 on generic role templates (Owner, Manager, Cashier) that tenants clone and edit, with the cafe defaults tuned after the interview. That part is recorded in [CLAUDE.md](../CLAUDE.md), "Fixed". No recommendation exists yet for staff in several outlets. The same question is open for the API and the web back office, where the recommendation is the short generic list if the interview comes after the roles work. The owner decides them together.
- **Waits on it:** Role checks and supervisor override on the cashier (F9). Blind close and variance approval (F6). Discount ceilings (F17, F20). Refund approval. The role and permission snapshot synced to devices for offline checks. The staff screens (F19). Assessment: this is the most shared dependency in release 1.
- **Read more:** [features.md](features.md)

### O6. How does the Android developer get the API contract (openapi.json)?

- **Options:**
  - Read access to the API repository, with a copy of openapi.json committed here and refreshed by a script.
  - openapi.json attached to every API GitHub Release.
  - A copy of the file in this repository, updated by hand.
  - Fetch GET /openapi.json from a running API, local or on a test server.
  - The owner sends each new version of the file.
- **Recommendation:** Assessment: read access now, with a copy committed here and refreshed by a script, because it always shows the current develop contract while the API is built, and the release attachment from the first API release, so each app version can name the contract version it targets. Today the Android developer is a collaborator on this repository only. The same question is open for the API, the web back office and the desktop cashier, and the owner decides them together. It is O8 in the API repository.
- **Waits on it:** The API client generator spike (D3). Every request and response model and the thin Ktor client around them.
- **Read more:** [research/network-and-auth.md](research/network-and-auth.md), [stack.md](stack.md)

### O8. How do builds reach devices, what does a GitHub Release carry, and which signing key is used?

- **Options:**
  - Google Play only.
  - Google Play for the owner app, a signed APK for the cashier.
  - A signed APK on each GitHub Release for both apps.
  - Vendor stores (Sunmi, iMin).
  - A self-hosted APK with self-update.
  - A mix of these.
- **Recommendation:** Assessment: Google Play for the owner app, Google Play plus one fallback channel for the cashier, vendor stores only when a customer's devices need them, and one signing key per app for all channels, chosen before the first release. Android developer verification now covers Indonesia. GMS presence differs by model, and many all-in-one point-of-sale devices ship without Play. Assessment: each extra channel is release work for one developer, a private GitHub repository cannot serve APKs to shop devices without credentials, and a Google-generated Play App Signing key would stop a device moving between Play and other channels.
- **Waits on it:** The version code scheme and the files a GitHub Release carries. Build flavours per channel, with PackageInstaller self-update code only in non-Play builds after checking Play policy. A download host for APKs if self-update is used. Registration of the organisation, both package names and the signing key for Android developer verification before any pilot. The signing step in CI (T3).
- **Read more:** [research/architecture-quality-and-delivery.md](research/architecture-quality-and-delivery.md), [stack.md](stack.md)

### O13. How does the 7-day offline lock treat time across a reboot?

- **Options:**
  - When the wall clock across a reboot looks tampered, lock the device.
  - Or count the gap as zero and rely on saved powered-on time.
  - Either way, optionally add a server-signed lease for deadline integrity.
- **Recommendation:** Assessment: always count saved powered-on time, accept forward wall-clock gaps that look plausible, and lock when the clock looks set back. The 7-day limit was decided by the owner on 10 December 2026. Only the time rule is open. elapsedRealtime resets at reboot. Network time is API 33+ and not for security. TrustedTime needs GMS and internet after boot. Assessment: requiring the device to go online after every reboot would stop sales after a power cut.
- **Waits on it:** The lock time accounting in the domain layer and the lock screen. Server time on every sync response, and the signed lease if chosen. The device test of reboots and clock changes.
- **Read more:** [research/local-data-and-sync.md](research/local-data-and-sync.md), [stack.md](stack.md)

### O14. Is the local database encrypted beyond Android's file-based encryption?

- **Options:**
  - File-based encryption only.
  - SQLCipher for Android 4.21.0 through its Room 3 driver.
- **Recommendation:** Assessment: decide after the per-model file-based encryption check and before the Room 3 spike. Assessment: SQLCipher protects against someone copying the database file from a lost or rooted device, but not against misuse at an unlocked counter, because the app holds the key. File-based encryption is required only for devices launching with Android 10 or later, and the floor models were not checked. SQLCipher adds a native library, and its FTS5 support is unknown.
- **Waits on it:** The database driver setup and the Room 3 spike (D2). FTS5 product search. The native library list for the ABI and 16 KB checks (O2).
- **Read more:** [research/local-data-and-sync.md](research/local-data-and-sync.md), [stack.md](stack.md)

### O15. Is the tax rule final, and is the PBJT rate set per outlet or once per tenant?

- **Options:**
  - Confirm the rule decided by the owner on 10 December 2026: nationwide, the tenant enters its own PBJT rate, and there is no default cash rounding. The owner added the note "samar", meaning not yet confirmed.
  - The PBJT rate set once per tenant, or per outlet.
  - Also open: whether PBJT or the service charge is applied first. The sources conflict.
- **Recommendation:** Assessment: the tenant enters the PBJT rate per outlet, because outlets in different regions can have different rates. No recommendation exists yet on the order of PBJT and service charge. The same question is open for the API, the web back office and the desktop cashier, and the owner decides them together.
- **Waits on it:** Receipt totals and content (F10). The in-house rupiah formatter and the shared test vectors for money and tax rounding. The PBJT setting in the device configuration. Discounts in promotions (F17). The day-close report (F7).
- **Read more:** [features.md](features.md), [stack.md](stack.md)

### O16. Which languages does the app UI use at launch?

- **Options:**
  - Indonesian only.
  - Indonesian by default, with English as a second locale.
  - English by default, with Indonesian as a second locale.
- **Recommendation:** Assessment: Indonesian only, as the default resource set, since the apps serve shops across Indonesia and adding English later stays cheap. The team's existing apps use Indonesian UI text. Every UI string lives in string resources either way. The research does not cover the language question. The same question is open for the web back office, where the recommendation is Indonesian by default with English second, and for the desktop cashier. The owner decides them together.
- **Waits on it:** The default string resource set.
- **Read more:** [stack.md](stack.md)

### O17. Does the desktop cashier also follow Astryx Neutral, and do the clients share one token table and icon set?

- **Options:**
  - Share one token table and icon set between the Android apps and the web back office, and the desktop cashier if it follows Neutral.
  - The Android apps keep their own token file and icons.
- **Recommendation:** Assessment: decide before a token generator is chosen. The owner decided on 11 December 2026 that the web back office uses Astryx with the Neutral theme, as the library itself. The design system of the desktop cashier is not decided. That cashier is written in Rust and Astryx is a React library, so a Neutral look there would be re-created in Rust, as the Android apps re-create it in Compose. Token-file sharing, Style Dictionary and the argument for icons that match web and desktop all depend on this.
- **Waits on it:** The choice between a hand-written token file and a generator such as Style Dictionary. The icon set (T2). A shared token table in the code-sharing layer (layer 27 in [stack.md](stack.md)).
- **Read more:** [design-system.md](design-system.md), [research/astryx-and-compose-theming.md](research/astryx-and-compose-theming.md), [research/cross-platform.md](research/cross-platform.md)

### O18. Do the cashier and owner apps get a dark mode?

- **Options:**
  - Light only.
  - Follow the system setting.
  - Follow the system setting by default, with a per-device switch for light, dark or system.
- **Recommendation:** Assessment: light only for the first release, revisit later. Dark Neutral uses the same colour for card and body, so product cards separate only by a border or an inset ring. That adds card and shadow work and doubles the screenshot gallery. The same question is open for the web back office, where the recommendation is to follow the system with a switch, and for the desktop cashier, where it is light first. The owner decides them together.
- **Waits on it:** The dark colour scheme of the theme, the dark product card and the dark half of the screenshot gallery.
- **Read more:** [design-system.md](design-system.md), [research/astryx-and-compose-theming.md](research/astryx-and-compose-theming.md)

### O19. How do shared tablets stay in the cashier app, and how does the app come back after a reboot?

- **Options:**
  - Screen pinning, which staff can exit, with a documented relaunch step.
  - Lock task mode with device-owner or MDM provisioning.
- **Recommendation:** Assessment: screen pinning by default, lock task mode for managed shops. Lock task mode needs a device policy controller. Vendor kiosk tools on Sunmi and iMin were not researched.
- **Waits on it:** The relaunch path after a power cut or reboot. The screen-on policy while a shift is open. Vendor kiosk and launcher settings tested per model.
- **Read more:** [research/network-and-auth.md](research/network-and-auth.md), [stack.md](stack.md)

### O20. Which crash reporting service do the apps use?

- **Options:**
  - Sentry (US or EU region).
  - Firebase Crashlytics (region not fixed).
  - ACRA to an own endpoint.
- **Recommendation:** Assessment: Sentry, if a hosted service fits the owner's data-residency position. All three work without Play services. ACRA needs a crash ingest endpoint on the backend. No Asia region is stated on the pages read.
- **Waits on it:** The crash reporting layer and the R8 mapping upload. The logging facade that adds breadcrumbs.
- **Read more:** [research/architecture-quality-and-delivery.md](research/architecture-quality-and-delivery.md), [stack.md](stack.md)

### O21. Which promotions run today that must work at launch?

- **Options:**
  - Manual discounts per line and per cart, in percent or rupiah, with a ceiling per role and supervisor override above it.
  - Named preset discounts, set up in the back office and picked by the cashier.
  - The full engine (automatic rules, buy X get Y, bundle price, happy hour, minimum spend, member price), which is phase 2.
- **Recommendation:** Assessment: manual and preset discounts in release 1, the full engine in phase 2. The owner's head bar interview asks this too.
- **Waits on it:** Promotions on the cashier (F17). The discount data on the sale line: list price, applied price, discount and approver. Presets synced to devices (F11). Discount ceilings per role (O3).
- **Read more:** [features.md](features.md)

### O22. What are the rules for an employee discount: which staff, how much, how often, and who approves?

- **Options:**
  - A preset discount for staff, with the staff member picked from the staff list and the usual permission or supervisor PIN.
  - Caps per person per day or month.
  - A staff price level.
  - Payroll deduction.
- **Recommendation:** Assessment: a preset discount in release 1, with a free staff meal logged as waste with the staff-meal reason, and caps, a staff price level and payroll deduction later.
- **Waits on it:** The employee discount (F20), built on preset discounts (F17) and the staff list (F19). Approvals (O3).
- **Read more:** [features.md](features.md)

### O23. Is drink size a modifier or a separate variant item?

- **Options:**
  - A modifier option with a price change and an optional recipe change.
  - A separate variant item.
- **Recommendation:** The proposed first slice of modifiers (F12) lists size as a modifier group, next to hot or iced, sugar level and add-ons. The owner decided on 11 December 2026 that retail in release 1 has no variants. Assessment: that points to size as a modifier, but the decision names retail only.
- **Waits on it:** Modifier groups on the order screen (F12). Recipe changes per size.
- **Read more:** [features.md](features.md)

### O24. When is the launch, and what does release 1 drop if it must shrink?

- **Options:**
  - Keep release 1 as confirmed in [features.md](features.md).
  - Defer the day-close print on the cashier (F7 stays in the back office) and multi-outlet beyond one outlet in the UI (F2 keeps the data model).
- **Recommendation:** Assessment: release 1 is large for one Android developer, so the two items in the second option are the safest to defer if it must shrink. The owner confirmed the release split on 11 December 2026, put the desktop cashier after release 1 and kept role templates that tenants clone and edit in release 1. The launch date, the team and support have not been put to the owner yet.
- **Waits on it:** The release plan and milestone order for both apps.
- **Read more:** [features.md](features.md)

### O25. What is ported from the team's existing cashier app?

- **Options:** The question has not been put to the owner yet. These options are an assessment.
  - Nothing. The Android apps are written fresh.
  - The receipt layout and the ESC/POS printing logic.
  - That, plus support for the printers the existing app already drives.
- **Recommendation:** Assessment: put the question to the owner before the printing work (F10) starts, and share any part chosen for porting with the Android developer as code or a written description. The same question is open for the API and the desktop cashier, and the owner decides them together.
- **Waits on it:** Receipt printing (F10), which lists this question as a dependency in [features.md](features.md).
- **Read more:** [features.md](features.md)

### O26. Should GitHub enforce that only the owner merges Android pull requests?

- **Options:**
  - Keep 0 approvals and treat owner-only merging as a convention.
  - Require 1 approval in both Android rulesets, given by the owner.
- **Recommendation:** Assessment: require 1 approval, if the owner wants to review every Android change before it lands. The Android developer has write access and the rulesets need 0 approvals, so the Android developer can merge their own work and release pull requests. The approval count is a separate ruleset value per repository.
- **Waits on it:** The rulesets of develop and main in this repository.
- **Read more:** [CONTRIBUTING.md](../CONTRIBUTING.md)

### O29. Is a PIN clock-in enough for attendance, or is photo or location proof needed?

- **Options:**
  - PIN clock-in on the cashier device.
  - A selfie or face check.
  - A location check.
- **Recommendation:** Assessment: PIN only. The earlier project research calls biometric data specific personal data under UU 27/2022. A location check processes location data. Assessment: either check may count as high-risk processing that needs a DPIA under PP 33/2026 (Art. 120-121).
- **Waits on it:** Clock in and out on the cashier (F8, phase 2).
- **Read more:** [features.md](features.md)

### O30. Is loyalty points only, or also a deposit wallet and member tiers?

- **Options:**
  - Points only.
  - Points and a deposit wallet.
  - Points, a deposit wallet and member tiers.
- **Recommendation:** Assessment: points only in the first slice, wallet and tiers later, with customer data arriving together with the privacy tools. Customer data brings controller and processor duties under PP 33/2026 from 16 January 2027.
- **Waits on it:** Customer management and loyalty on the cashier (F18, phase 2).
- **Read more:** [features.md](features.md)

### O31. Is a voucher a discount code, a gift voucher paid in advance, or both?

- **Options:**
  - A discount code.
  - A gift voucher with prepaid value.
  - Both.
- **Recommendation:** Assessment: discount codes first, as a promo type in the phase 2 engine, gift vouchers later. Single-use codes cannot be enforced across devices offline, so they are checked online only. Multi-use codes can be checked on the device from synced data.
- **Waits on it:** Vouchers on the cashier (F21, phase 2) and their offline rules.
- **Read more:** [features.md](features.md)

### O32. For digital receipts, is a WhatsApp link opened on the cashier device enough, or must the system send the message itself?

- **Options:**
  - A wa.me link that opens WhatsApp on the device, or an email with a link to a hosted receipt page.
  - Sending through the WhatsApp Business API via a provider.
- **Recommendation:** Assessment: the wa.me link first, API sending later. A plain wa.me link needs no API.
- **Waits on it:** The receipt-sharing step after a synced sale (F22, phase 2). The owner decided on 11 December 2026 that Lumio customer service switches digital receipts on for a tenant on request.
- **Read more:** [features.md](features.md)

### O33. What should bring-your-own-key AI or speech to text do, on which screen, and must it work offline?

- **Options:**
  - Speech to text for order notes or item search on the cashier.
  - AI summaries of reports.
  - Invoice reading.
- **Recommendation:** Assessment: keep it unscheduled until the owner names a use case. The earlier project research asks for a DPIA before any AI feature. Assessment: cloud speech would not work offline, which clashes with an offline-first cashier.
- **Waits on it:** Nothing in release 1. Any voice input on the cashier (F13).
- **Read more:** [features.md](features.md)

### O34. Will the counsel review before launch also cover the funds-flow question for the payment gateway?

- **Options:**
  - Yes, the same review covers the funds flow of the gateway.
  - No, the funds flow gets its own legal view before the gateway work starts in phase 2.
- **Recommendation:** The owner decided on 11 December 2026 that GoFood is the first integration after release 1, ahead of the payment gateway. Assessment: the funds-flow view can then get its own review before the gateway work starts. The owner decided on 10 December 2026 to engage counsel for a review before the paid launch. With no gateway at launch, the funds-flow question under PBI 10/2025 does not arise in release 1. The payment gateway (F16) depends on a legal view on the funds flow.
- **Waits on it:** The payment gateway on the cashier (F16, phase 2). Automatic matching against gateway data in till close (F7), which comes after release 1. QR table ordering with instant payment (F1, phase 3), which also depends on a legal view on the funds flow.
- **Read more:** [features.md](features.md)

### O35. Must the QR page refuse orders when no till of the outlet is online, or may orders wait until a till reconnects?

- **Options:**
  - Refuse orders when no till of the outlet is online.
  - Accept orders and let them wait until a till reconnects.
- **Recommendation:** None yet. QR table ordering (F1) is phase 3. Assessment: the question can wait until the phase 3 work starts.
- **Waits on it:** How the cashier receives a paid QR order (F1, phase 3), and the live server-to-cashier push channel it needs.
- **Read more:** [features.md](features.md)

### O36. May retail sell into negative stock?

- **Options:**
  - Allow and flag negative stock, as for F&B.
  - Block a sale that would take a stock-tracked retail item below zero.
- **Recommendation:** None yet. For F&B the owner decided on 10 December 2026 to allow and flag negative stock. The owner's decision of 11 December 2026 on simple retail does not cover negative stock.
- **Waits on it:** The stock deduction for retail items on the cashier (F3) and the negative-stock flag on the order screen.
- **Read more:** [features.md](features.md)

### O37. What happens to an open shift when selling is blocked by the 7-day lock or a lapsed subscription?

- **Options:**
  - The open shift can still be closed and its report printed.
  - The shift stays open until selling is allowed again.
- **Recommendation:** Assessment: the shift can still be closed and its report printed. The sources do not state this case yet. The owner decided on 11 December 2026 that a shift belongs to the till and that selling needs an open shift.
- **Waits on it:** The "Selling is blocked" screen and the shift close on a blocked device (F6).
- **Read more:** [features.md](features.md)

## The Android developer decides

### D1. Which developer defaults does the Android developer keep?

- **Options:** Each of these can change: exact Kotlin, AGP and Gradle-wrapper versions. Navigation 3. Coil. The five-module split (app-cashier, app-owner, core-model, core-data, core-designsystem). Theme internals. JUnit 4, MockK and Turbine. Hilt, versus Koin 4.2.2 or manual DI. Ktor, versus Retrofit 3.0.0. ktfmt and no detekt.
- **Recommendation:** Assessment: keep the defaults unless the Android developer has a reason to change them. They are working preferences, not constraints. The owner decided Kotlin and Compose on 11 December 2026. The owner decided an offline-first cashier on a local database, and no prices or links in the apps, on 10 December 2026. Google Play forces the 16 KB check, because it blocks updates with misaligned native libraries from 1 February 2027. Assessment: the device fleet adds two more constraints, no GMS-only dependency on the till and R8-tested builds. Many all-in-one point-of-sale devices ship without Play. R8 can strip reflection used by printer SDKs.
- **Waits on it:** The first Gradle project: the version catalog, the module layout, and whether both apps live in one Gradle project. No page states that KSP 2.3.15 works with Kotlin 2.5.0, so the first build tests the pair.
- **Read more:** [stack.md](stack.md), [research/architecture-quality-and-delivery.md](research/architecture-quality-and-delivery.md), [research/toolchain-and-ui.md](research/toolchain-and-ui.md)

### D2. Which database library line: Room 3, Room 2 or SQLDelight?

- **Options:**
  - Room 3.0.3.
  - Room 2.8.5.
  - SQLDelight 2.4.1.
- **Recommendation:** Assessment: Room 3.0.3, with 2.8.5 as the fallback if the spike fails. Room 3 has FTS5 and the bundled driver, but its 3.0.x patches fixed transaction bugs. The owner chose the custom operation log on 11 December 2026, so PowerSync does not replace Room 3.
- **Waits on it:** The sale write with its queue row in one transaction, FTS5 product search, exported schemas and migration tests. O14 comes first.
- **Read more:** [research/local-data-and-sync.md](research/local-data-and-sync.md), [stack.md](stack.md)

### D3. Which tool generates the API client models?

- **Options:**
  - Fabrikt 30.0.0.
  - OpenAPI Generator 7.28.0 kotlin.
  - Hand-written DTOs.
- **Recommendation:** Assessment: run both generators on the real utoipa spec and keep whichever produces correct models. Neither has been tested on the spec, and their 3.1 and polymorphism support is weak or unstated. Which OpenAPI version utoipa 6.0.0 declares is not settled.
- **Waits on it:** Every request and response model and the thin Ktor client around them. The spike needs the real spec first (O6).
- **Read more:** [research/network-and-auth.md](research/network-and-auth.md), [stack.md](stack.md)

### D4. Is the design system built on wrapped Material 3 components or on foundation-only custom components?

- **Options:**
  - Wrapped Material 3 components.
  - Foundation-only custom components.
- **Recommendation:** Assessment: wrapped Material 3, which is less code for one developer. Foundation-only avoids Material leaks but needs its own Indication, selection colours and semantics. Unstyled kits were not researched.
- **Waits on it:** Every shared component in core-designsystem and the screenshot gallery.
- **Read more:** [design-system.md](design-system.md), [research/astryx-and-compose-theming.md](research/astryx-and-compose-theming.md)

### D5. Which targetSdk does the first release use?

- **Options:**
  - 36.
  - 37.
- **Recommendation:** Assessment: 36, then a tested move to 37 within the first year. 36 is Play's current minimum. 37 changes Bluetooth RFCOMM reads, large-screen orientation and local network access. The exact day of Play's API 37 target requirement in 2027 is known only from a press report.
- **Waits on it:** Printer code that reads Bluetooth sockets, and the printer tests at target 36 and again at 37.
- **Read more:** [research/toolchain-and-ui.md](research/toolchain-and-ui.md), [stack.md](stack.md)

## The team decides

### T1. Which type scale does the Android theme use?

- **Options:**
  - The Neutral touch scale (base 16, ratio 1.1736, applied only on coarse pointers below lg).
  - The draft Android Material 3 roles from Astryx PR #14615.
- **Recommendation:** Assessment: the draft Android roles as the sourced sp values now, revisited if PR #14615 changes or merges. The draft roles give concrete sp sizes and line heights. The touch-scale steps and the lg value are not in the evidence.
- **Waits on it:** The Typography of the theme and the text style of every wrapped component. The screenshot baselines.
- **Read more:** [design-system.md](design-system.md), [research/astryx-and-compose-theming.md](research/astryx-and-compose-theming.md)

### T2. Which icon set do the apps use?

- **Options:**
  - Lucide, as Astryx Neutral uses on the web.
  - Material Symbols, as Meta's native experiment maps Android icons.
- **Recommendation:** Assessment: Lucide, exported as vector drawables, because it follows the Neutral theme the owner chose. The owner decided on 11 December 2026 that the web back office uses Astryx Neutral, so Lucide also matches the web. Assessment: matching the desktop matters only if it adopts Neutral too (O17). The Material Symbols licence was not checked.
- **Waits on it:** The icon assets in core-designsystem.
- **Read more:** [design-system.md](design-system.md), [research/astryx-and-compose-theming.md](research/astryx-and-compose-theming.md)

### T3. Does this repository get CI once the Gradle project exists?

- **Options:**
  - None. The checks run locally before `/open-pr`.
  - A GitHub Actions workflow that runs the checks and is required on develop.
  - Jenkins.
- **Recommendation:** Assessment: GitHub Actions. Without CI the develop ruleset can require no status check, and the gates rest on the Android developer alone. Two scopes remain open for publishing. In the first, CI runs only the checks and has no publishing step. In the second, tagged builds on main also attach signed artefacts to a GitHub Release, with the signing key in CI secrets. [stack.md](stack.md) leaves which files a release carries and where the signing key is kept to O8.
- **Waits on it:** Required status checks on develop. The jobs listed in [stack.md](stack.md): spotlessCheck, lintRelease, unit, Robolectric, Room migration and Roborazzi checks, and an R8 release build with a 16 KB alignment check. Signed release builds (O8).
- **Read more:** [stack.md](stack.md), [research/architecture-quality-and-delivery.md](research/architecture-quality-and-delivery.md)

### T4. Who re-syncs the theme with new Astryx releases, and how often?

- **Options:**
  - On every Astryx release.
  - On a fixed cadence.
  - Only on minor versions.
- **Recommendation:** Assessment: one named person, a fixed cadence, and a script that diffs neutralTheme.ts between tags. Astryx shipped 0.7.18 to 0.7.22 in five days, and 0.8.0 already announces a break.
- **Waits on it:** The Astryx tag recorded in the token file and every later token update.
- **Read more:** [design-system.md](design-system.md), [research/astryx-and-compose-theming.md](research/astryx-and-compose-theming.md)

### T5. What does a contributor without Claude Code do for the `/simplify` and `/code-review high` gates?

- **Options:**
  - Every change goes through Claude Code.
  - Self-review the diff against `.claude/rules/code-quality.md`, write "manual review" under Testing, and the owner runs `/code-review high` on the pull request before the merge.
- **Recommendation:** Assessment: every change goes through Claude Code for now, and the question is revisited when someone without it joins. The Android developer works with Claude Code.
- **Waits on it:** Small fixes by the owner, and any contributor who joins without Claude Code.
- **Read more:** [CONTRIBUTING.md](../CONTRIBUTING.md)

### T6. How many wrong PINs lock a staff profile, and how is a locked profile released?

- **Options:**
  - 5 wrong PINs then a timed lock, 10 then disabled until a manager resets the PIN, as the earlier project research recommends.
  - Another threshold or release rule chosen by the team.
- **Recommendation:** Assessment: the rule of the earlier project research. The owner decided on 11 December 2026 that repeated wrong PINs lock the profile, and left the number of attempts and the release to the team.
- **Waits on it:** The failure counter in the Keystore-wrapped store and the locked state of the PIN screen (layer 16 in [stack.md](stack.md)). How a lock and its release reach the server and other devices (F19).
- **Read more:** [research/network-and-auth.md](research/network-and-auth.md), [stack.md](stack.md), [features.md](features.md)
