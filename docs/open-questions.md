# Open questions

Points that are not decided yet and that affect the cashier app, the owner app or both. The stack points were checked on 11 December 2026. The feature points come from the owner's feature suggestions, sorted on 11 December 2026, and their IDs (F1 to F22) are those of [features.md](features.md). How an open question is handled is set in [CONTRIBUTING.md, section Docs](../CONTRIBUTING.md#docs).

Questions that concern only the API or the web back office are kept in their own repositories.

The letter in a question ID says who decides: O the owner, D the Android developer, T the team. F IDs are features in [features.md](features.md).

## The owner decides

### O1. Which sync approach does the cashier use: a custom operation log or PowerSync?

- **Options:**
  - A custom operation log over Room 3 and WorkManager, with the server side in Rust on the one VM with 1 vCPU and 1 GB RAM.
  - Self-hosted PowerSync. Its Kotlin SDK is GA on Android. It uses its own SQLite and raw tables with app-owned migrations, and encrypts through SQLite3MultipleCiphers. The earlier project research estimates that it needs at least 2 vCPU and 4 GB, so it reopens the hosting decision of 10 December 2026.
  - PowerSync Cloud. It has no Indonesian or Singapore region, so sales data would leave Indonesia and needs a PP 33/2026 view.
- **Recommendation:** Assessment: the custom operation log, settled with team input before the Android database code starts, and revisited when shared open bills arrive in phase 2. The owner asked for more research on 10 December 2026. That research is done and no decision is recorded yet. Its assessment is that the documented development footprint of PowerSync's service (512 MiB) alone takes half of the 1 GB VM, and that PowerSync would not remove most server work: ingest, idempotency, enrolment and the 7-day lock.
- **Waits on it:** The local database layer: Room 3 with the bundled driver, or PowerSync's own SQLite, which replaces Room 3 and SQLCipher. The sync queue and its single WorkManager drainer. Offline selling with sync (F11) and every offline feature on it: stock (F3), shifts (F6), queue numbers (F14) and promotions (F17). The database library line (D2) and database encryption (O14). The sync contract in [stack.md](stack.md) holds either way. If PowerSync is chosen, its Kotlin SDK version, minSdk and 16 KB alignment still need checking.
- **Read more:** [stack.md](stack.md), [research/local-data-and-sync.md](research/local-data-and-sync.md), [features.md](features.md)

### O2. What is the device floor, and which hardware must work on day one?

- **Options:**
  - Minimum Android version: minSdk 29 (Android 10) or minSdk 26 (Android 8).
  - RAM: 3 GB minimum (4 GB recommended), or 2 GB to admit the Sunmi V2s Plus (2 GB per Sunmi's page) and the iMin Swift 2.
  - ABI: arm64-v8a only, or arm64-v8a plus armeabi-v7a.
  - Day-one hardware: one Sunmi family, one Bluetooth printer and one USB printer. Or that list plus iMin devices. Or a broader list per first customer.
- **Recommendation:** Assessment: minSdk 29, 3 GB RAM after the real RAM of the Sunmi test handheld is confirmed, arm64-v8a only if the owner accepts that 32-bit units such as the iMin Swift 2 cannot install the app, and a short hardware list (one Sunmi family, one Bluetooth printer, one USB printer) fixed before the Android work starts. Sunmi's own V2s Plus page gives 2 GB RAM, while seller listings claim 3 GB. Bitmap memory and lmkd kills are the main failure on small devices. Play does not require dropping 32-bit. Adding armeabi-v7a means every native library (bundled SQLite, SQLCipher, ML Kit, printer SDKs) must ship an armv7 build, which was checked only for SQLCipher. No minSdk above 24 was found in the pages read, but the minSdk of Compose, Material 3, Hilt, Navigation 3 and Ktor was not established.
- **Waits on it:** minSdk and the ABI filter in the build files, and the 16 KB check of each native library. Memory cache sizing for product photos. Which printer and scanner drivers are built and tested first: Sunmi built-in, iMin built-in, and generic ESC/POS over Bluetooth and USB (F10). The real-device runs in [stack.md](stack.md) and the per-model checks of RAM, ABI, GMS, file-based encryption, isLowRamDevice and Keystore security level. Database encryption (O14) and distribution (O8) also depend on what the floor devices support.
- **Read more:** [research/toolchain-and-ui.md](research/toolchain-and-ui.md), [research/hardware-and-media.md](research/hardware-and-media.md), [stack.md](stack.md)

### O3. Which roles and supervisor-approved actions do a cafe and a retail shop get by default, and which approvals must work offline?

- **Options:**
  - Run the owner's interview with a cafe head bar now and seed the roles from it.
  - Ship generic templates (Owner, Manager, Cashier) that tenants clone and edit.
  - Both: generic templates now, cafe defaults tuned after the interview.
  - Also open: whether one staff member may work in several outlets at launch. In the proposed first slice of multiple outlets (F2), roles and staff are shared at tenant level and staff are assigned to outlets.
- **Recommendation:** Assessment: both, because the clone-and-edit design works whatever the interview shows, and the interview then sets the defaults. The owner said on 10 December 2026 that the head bar interview comes first. No recommendation exists yet for staff in several outlets.
- **Waits on it:** Role checks and supervisor override on the cashier (F9). Blind close and variance approval (F6). Discount ceilings (F17, F20). Refund approval. The role and permission snapshot synced to devices for offline checks. The staff screens (F19). Assessment: this is the most shared dependency in release 1.
- **Read more:** [features.md](features.md)

### O4. May staff exist with only a PIN and no email, and how long is a PIN?

- **Options:**
  - PIN-only staff allowed, 4 digits for cashiers and 6 for approvers.
  - Every staff member needs an email.
  - PIN-only staff with one PIN length for all.
  - In each case the length is fixed or a per-tenant setting.
- **Recommendation:** The earlier project research recommends, as an assessment, PIN-only staff with 4 digits for cashiers and 6 for approvers, the length a per-tenant setting, a random PIN offered by default, a blocklist of about 10% of the PIN space, and 5 failures then a timed lock, 10 then disable until a manager reset. That research found no security advantage of 6 digits against a throttled guesser. Offline resistance comes from the Keystore-wrapped store and the counter, not from PIN length.
- **Waits on it:** The till unlock screen and PIN pad. Supervisor override (F9, F6). The offline PIN verifier in the Keystore-wrapped store and the failure counter. The staff list on the device (F19). Clock-in for attendance later (F8).
- **Read more:** [research/network-and-auth.md](research/network-and-auth.md), [stack.md](stack.md), [features.md](features.md)

### O5. Does a Windows or Linux cashier ship in release 1, on which stack, and what does it share with the Android apps?

- **Options:**
  - Scope: Android only in release 1, desktop after. Or Android and Windows in release 1, Linux later. Or Android, Windows and Linux in release 1.
  - Sharing: contracts only. Or Kotlin everywhere with Compose Multiplatform on desktop. Or a Rust core shared through UniFFI.
  - Also open: on Windows, is Bluetooth printing needed, or is a cable printer enough?
- **Recommendation:** Assessment: ask which devices the first customers use at the till, ship Windows in release 1 with its stack chosen first only if Windows PCs are common, and share contracts only until the desktop stack is chosen. On 11 December 2026 the owner left the stack of the Windows and Linux cashier undecided. The existing desktop cashier is Tauri and React. The owner's feature suggestions mention cable printing on Windows. Assessment: with Android in Kotlin, the sync client, printing and PIN logic are written a second time unless the desktop shares code with one of them.
- **Waits on it:** The code-sharing layer in [stack.md](stack.md): the OpenAPI document and shared JSON test vectors (money and tax rounding, receipt bytes, sync ordering) that both clients must pass. Every Windows/Linux cashier entry in [features.md](features.md). A shared token table and icon set (O17).
- **Read more:** [research/cross-platform.md](research/cross-platform.md), [stack.md](stack.md), [features.md](features.md)

### O6. How does the Android developer get the API contract (openapi.json)?

- **Options:**
  - Read access to the API repository.
  - openapi.json attached to every API GitHub Release.
  - A copy of the file in this repository, updated by hand.
- **Recommendation:** Assessment: read access now, because it always shows the current develop contract while the API is built, and the release attachment from the first API release, so each app version can name the contract version it targets. Today the Android developer is a collaborator on this repository only.
- **Waits on it:** The API client generator spike (D3). Every request and response model and the thin Ktor client around them.
- **Read more:** [research/network-and-auth.md](research/network-and-auth.md), [stack.md](stack.md)

### O7. What does retail need at launch: barcodes, variants, several units, price levels and customer debt (kasbon)?

- **Options:**
  - Simple retail: single items, one unit, one barcode per item, no kasbon.
  - Grocery level: several units, several barcodes per item, price levels, kasbon. This is phase 1 in the earlier project research.
  - Fashion level: grocery level plus a variant matrix.
  - Also open: whether retail may sell into negative stock. For F&B the owner decided on 10 December 2026 to allow and flag negative stock.
- **Recommendation:** Assessment: simple or grocery level, since a grocery counter needs scanning either way, and kasbon would pull customer records and privacy tooling into release 1. The owner paused this question on 10 December 2026.
- **Waits on it:** The stock model on the device, per variant and per unit (F3). Barcode scanning on the order screen. The price order in promotions (F17). Whether a customer record (F18) comes into release 1 for kasbon. Whether drink size is a modifier or a variant (O23).
- **Read more:** [features.md](features.md), [research/hardware-and-media.md](research/hardware-and-media.md)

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

### O9. Does a shift belong to the till or to the person, and must selling wait for an open shift?

- **Options:**
  - Shift per till, with the person who opened and closed it recorded. Selling needs an open shift.
  - Shift per person, several per till.
  - Shift per till as in the first option, but selling is allowed without an open shift.
  - Also open: what happens to an open shift when the subscription lapses to read-only or the device reaches the 7-day lock.
- **Recommendation:** Assessment: a shift per till, with selling only in an open shift, and an open shift that can still be closed and its report printed when selling is blocked by the lock or a lapse. The sources do not state the lapse and lock case yet.
- **Waits on it:** The shift data model on the cashier (F6). The "Open a shift" screen and handover when people swap on one till. The "Selling is blocked" screen. The screen-on policy while a shift is open.
- **Read more:** [features.md](features.md)

### O10. What does "tutup kasir/settlement" mean for the owner?

- **Options:**
  - Shift close plus a day-close report per outlet.
  - That, plus a day lock that blocks later edits.
  - That, plus manual matching of non-cash tenders by reference number against the bank statement or EDC slip.
  - Automatic matching against gateway data, which needs the payment gateway (F16, phase 2).
- **Recommendation:** Assessment: the day-close report and manual matching in release 1, the day lock and automatic matching later. No document defines settlement.
- **Waits on it:** Till close and settlement (F7), including the day-close print on the cashier when online. The tender model with reference and fee fields. The business-day cut-off per outlet and the last-sync time per device.
- **Read more:** [features.md](features.md)

### O11. At the counter, how does an order reach the barista at launch?

- **Options:**
  - Receipt plus an order ticket on the same counter printer, without station routing.
  - A second printer at the bar. This is kitchen routing, which the owner put in phase 2 on 10 December 2026.
  - Call-out by name or number from the receipt, with no ticket.
- **Recommendation:** Assessment: the counter ticket or the call-out for release 1, the bar printer in phase 2. The owner's head bar interview asks this too.
- **Waits on it:** Whether release 1 prints an order ticket at all (F10). Where order notes print (F12) and the order number (F14). How much of kitchen routing (F5) is wanted before phase 2.
- **Read more:** [features.md](features.md)

### O12. What does "fitur antrian" (queue feature) mean for the owner?

- **Options:**
  - A number printed on the receipt and called out.
  - A screen that shows or calls numbers.
  - A waiting list for tables.
- **Recommendation:** Assessment: the printed number in release 1, the calling screen in phase 2, the waiting list with tables. A calling screen needs a second device and LAN mode, which the owner moved to phase 2 on 10 December 2026.
- **Waits on it:** The queue feature (F14): a daily order number per device on the receipt, and on the order ticket if O11 chooses one. Whether F14 stays in release 1.
- **Read more:** [features.md](features.md)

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
- **Waits on it:** The database driver setup and the Room 3 spike (D2). FTS5 product search. The native library list for the ABI and 16 KB checks (O2). If O1 chooses PowerSync, encryption goes through SQLite3MultipleCiphers instead.
- **Read more:** [research/local-data-and-sync.md](research/local-data-and-sync.md), [stack.md](stack.md)

### O15. Is the tax rule final, and is the PBJT rate set per outlet or once per tenant?

- **Options:**
  - Confirm the rule decided by the owner on 10 December 2026: nationwide, the tenant enters its own PBJT rate, and there is no default cash rounding. The owner added the note "samar", meaning not yet confirmed.
  - The PBJT rate set once per tenant, or per outlet.
  - Also open: whether PBJT or the service charge is applied first. The sources conflict.
- **Recommendation:** Assessment: the tenant enters the PBJT rate per outlet, because outlets in different regions can have different rates. No recommendation exists yet on the order of PBJT and service charge.
- **Waits on it:** Receipt totals and content (F10). The in-house rupiah formatter and the shared test vectors for money and tax rounding. The PBJT setting in the device configuration. Discounts in promotions (F17). The day-close report (F7).
- **Read more:** [features.md](features.md), [stack.md](stack.md)

### O16. Which languages does the app UI use at launch?

- **Options:**
  - Indonesian only.
  - Indonesian by default, with English as a second locale.
- **Recommendation:** Assessment: Indonesian only, as the default resource set, since the apps serve shops across Indonesia and adding English later stays cheap. The team's existing apps use Indonesian UI text. Every UI string lives in string resources either way. The research does not cover the language question.
- **Waits on it:** The default string resource set.
- **Read more:** [stack.md](stack.md)

### O17. Do the web back office and the desktop cashier also follow Astryx Neutral?

- **Options:**
  - Yes, sharing a token table and icon set with the Android apps.
  - Android only.
- **Recommendation:** Assessment: decide before a token generator is chosen. The owner's decision of 11 December 2026 covers only the Android apps. Token-file sharing, Style Dictionary and the argument for icons that match web and desktop all depend on this.
- **Waits on it:** The choice between a hand-written token file and a generator such as Style Dictionary. The icon set (T2). A shared token table in the code-sharing layer (O5).
- **Read more:** [design-system.md](design-system.md), [research/astryx-and-compose-theming.md](research/astryx-and-compose-theming.md), [research/cross-platform.md](research/cross-platform.md)

### O18. Do the cashier and owner apps get a dark mode?

- **Options:**
  - Off.
  - Follow the system setting.
  - A per-device toggle.
- **Recommendation:** Assessment: light only for the first release, revisit later. Dark Neutral uses the same colour for card and body, so product cards separate only by a border or an inset ring. That adds card and shadow work and doubles the screenshot gallery.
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
- **Recommendation:** The proposed first slice of modifiers (F12) lists size as a modifier group, next to hot or iced, sugar level and add-ons. The answer depends on the variant decision (O7).
- **Waits on it:** Modifier groups on the order screen (F12). Recipe changes per size.
- **Read more:** [features.md](features.md)

### O24. When is the launch, and what does release 1 drop if it must shrink?

- **Options:**
  - Keep release 1 as proposed in [features.md](features.md).
  - Defer the desktop cashier, custom role editing beyond templates (F9), the day-close print on the cashier (F7 stays in the back office), and multi-outlet beyond one outlet in the UI (F2 keeps the data model).
- **Recommendation:** Assessment: release 1 is large for one Android developer, and larger once its prerequisites and a possible Windows cashier are counted, so the four items in the second option are the safest to defer if it must shrink. The launch date, the team, the first integrations and support have not been put to the owner yet.
- **Waits on it:** The release plan and milestone order for both apps.
- **Read more:** [features.md](features.md)

### O25. What is ported from the team's existing cashier app?

- **Options:** The question has not been put to the owner yet. These options are an assessment.
  - Nothing. The Android apps are written fresh.
  - The receipt layout and the ESC/POS printing logic.
  - That, plus support for the printers the existing app already drives.
- **Recommendation:** Assessment: put the question to the owner before the printing work (F10) starts, and share any part chosen for porting with the Android developer as code or a written description.
- **Waits on it:** Receipt printing (F10), which lists this question as a dependency in [features.md](features.md).
- **Read more:** [features.md](features.md)

### O26. Should GitHub enforce that only the owner merges Android pull requests?

- **Options:**
  - Keep 0 approvals and treat owner-only merging as a convention.
  - Require 1 approval in both Android rulesets, given by the owner.
- **Recommendation:** Assessment: require 1 approval, if the owner wants to review every Android change before it lands. The Android developer has write access and the rulesets need 0 approvals, so the Android developer can merge their own work and release pull requests. The approval count is a separate ruleset value per repository.
- **Waits on it:** The rulesets of develop and main in this repository.
- **Read more:** [CONTRIBUTING.md](../CONTRIBUTING.md)

### O27. Which integration comes first after launch, and which delivery platform matters most?

- **Options:**
  - Dynamic QRIS gateway.
  - WhatsApp receipts.
  - GoFood.
  - Accounting export.
  - For delivery: GoFood through the GoBiz partner programme first, GrabFood and ShopeeFood later.
- **Recommendation:** Assessment: the dynamic QRIS gateway or WhatsApp receipts first, since both are phase 2 in the earlier project research, while GoFood is phase 3 and needs a partner agreement. Assessment: until a delivery integration exists, a tenant can ring delivery orders by hand with a manual tender named after the platform.
- **Waits on it:** The order of phase 2 and 3 work on the cashier: the payment gateway (F16), digital receipts (F22) and delivery orders (F15).
- **Read more:** [features.md](features.md)

### O28. Is a per-order mix enough at launch, or do the first cafes need stocked batches (syrup, sambal) from day one?

- **Options:**
  - A per-order mix at launch, stocked batches in phase 2.
  - Stocked batches at launch, which pulls production logging into release 1.
- **Recommendation:** Assessment: add it to the head bar interview, and keep stocked prep items (F4) in phase 2 unless most target cafes need batches.
- **Waits on it:** Stocked prep items and production batches (F4). Where a batch is logged, on the cashier or in the back office, which the sources do not state. Assessment: an is_stocked flag on items belongs in the release 1 schema either way.
- **Read more:** [features.md](features.md)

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
- **Waits on it:** The receipt-sharing step after a synced sale (F22, phase 2). Whether digital receipts are an add-on is in the last section.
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
- **Recommendation:** Assessment: cover it in the same review if the dynamic QRIS gateway comes first after launch (O27). The owner decided on 10 December 2026 to engage counsel for a review before the paid launch. With no gateway at launch, the funds-flow question under PBI 10/2025 does not arise in release 1. The payment gateway (F16) depends on a legal view on the funds flow.
- **Waits on it:** The payment gateway on the cashier (F16, phase 2). Automatic matching against gateway data in settlement (O10). QR table ordering with instant payment (F1, phase 3), which also depends on a legal view on the funds flow.
- **Read more:** [features.md](features.md)

### O35. Must the QR page refuse orders when no till of the outlet is online, or may orders wait until a till reconnects?

- **Options:**
  - Refuse orders when no till of the outlet is online.
  - Accept orders and let them wait until a till reconnects.
- **Recommendation:** None yet. QR table ordering (F1) is phase 3. Assessment: the question can wait until the phase 3 work starts.
- **Waits on it:** How the cashier receives a paid QR order (F1, phase 3), and the live server-to-cashier push channel it needs.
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
- **Recommendation:** Assessment: Room 3.0.3, with 2.8.5 as the fallback if the spike fails. Room 3 has FTS5 and the bundled driver, but its 3.0.x patches fixed transaction bugs. This applies only if O1 chooses the custom operation log, because PowerSync replaces Room 3.
- **Waits on it:** The sale write with its queue row in one transaction, FTS5 product search, exported schemas and migration tests. O1 and O14 come first.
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
- **Recommendation:** Assessment: Lucide, exported as vector drawables, because it follows the Neutral theme the owner chose. Assessment: matching web and desktop matters only if they adopt Neutral too (O17). The Material Symbols licence was not checked.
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

## Earlier decisions that the feature list touches

### Payment gateway as an add-on (F16)

- **Decision as it stands:** One plan, everything included. No gating, and integrations are included when they exist. Decided by the owner on 10 December 2026. The same day the owner chose manual tenders only at launch, with no gateway. Dynamic QRIS and ECR-linked EDC are phase 2.
- **What the suggestion asks:** "payment gateway (add-on) karena perlu setup agak ribet", a gateway offered as an add-on because setup is involved.
- **Options:**
  - Included and opt-in. Every tenant may switch it on and complete its own merchant onboarding. This needs a per-tenant feature switch, not an entitlement, and keeps the one-plan decision. Guided onboarding in the back office can be added under this option.
  - Sold separately as an add-on. This reopens the one-plan decision and brings back an entitlement per tenant. Billing stays web-only either way, so the apps show no price or purchase link for it.
- **Recommendation:** Assessment: included and opt-in, because "add-on" may only mean opt-in, which fits the one-plan decision and keeps the launch free of an entitlement matrix. Ask the owner which meaning was meant.
- **Read more:** [features.md](features.md)

### Digital receipts as an add-on (F22)

- **Decision as it stands:** One plan, everything included. No gating, and integrations are included when they exist. Decided by the owner on 10 December 2026.
- **What the suggestion asks:** "notifikasi struk lewat email dan whatsapp (add-on)", receipt notifications by email and WhatsApp as an add-on.
- **Options:**
  - Included and opt-in per tenant: wa.me link and email receipts for every tenant that switches them on. This keeps the one-plan decision.
  - Sold separately as an add-on. This reopens the one-plan decision.
- **Recommendation:** Assessment: included and opt-in, and if WhatsApp API sending comes later, it runs as an integration with its own provider setup. A plain wa.me link needs no API. Ask the owner whether "add-on" meant opt-in.
- **Read more:** [features.md](features.md)
