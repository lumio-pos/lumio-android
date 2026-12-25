# CLAUDE.md

The Android apps of Lumio, a multi-tenant cloud point of sale for retail and counter-service F&B in Indonesia. Written in Kotlin with Jetpack Compose by the Android developer, who works with Claude Code. The backend is the `lumio-api` repository.

@CONTRIBUTING.md

## Fixed

Decided by the owner on 10 December 2026, unless a line says otherwise.

- Two apps with one UI stack: a cashier app for tablets and all-in-one point-of-sale devices, and an owner app for phones that is read-only at launch.
- Launch covers retail and counter-service F&B only. Tables, kitchen routing and courses wait for phase 2.
- The cashier is offline-first: a local database and background sync with the API. A device may sell offline for 7 days, then it locks. Refunds, catalogue edits and staff management are online-only at first.
- No LAN mode at launch. Each device syncs with the API only. LAN mode is decided in phase 2 with tables and kitchen display.
- A lapsed tenant becomes read-only after a grace period: selling is blocked, reports and export stay available.
- Tenant model: tenant, optional legal entity, outlet, device. No brand level.
- Payments are manual tenders only: cash, plus configurable non-cash tenders (EDC card, EDC QRIS, static QRIS, bank transfer) that the cashier confirms, with an optional reference number. No payment gateway at launch. Dynamic QRIS and ECR-linked EDC are phase 2.
- F&B stock: deduct at payment, allow and flag negative stock, moving-average cost, recipes versioned from the first release.
- Tax: the tenant enters its own PBJT rate and there is no default cash rounding. The owner marked the rounding answer as not yet confirmed. See O15 in [docs/open-questions.md](docs/open-questions.md).
- No prices or purchase links in the apps. Billing is web-only.
- UI: Jetpack Compose, minimalist, shows product photos. No WebView. Decided on 11 December 2026.
- Design system: the Lumio Design System, built in this repository from its [Figma library](https://www.figma.com/design/1uZvrveIPF9qCKn9s6m3pY/Lumio-Design-System). Decided on 18 December 2026. The apps are light mode only, decided by the design owner on 19 December 2026.

Decided by the owner on 11 December 2026:

- Release 1 clients: the Android cashier app, the read-only Android owner app, and the web back office for the owner. The web back office is the full back office (reports, outlets, catalogue, staff, devices, billing), built with React and the Lumio Design System in its own repository, `lumio-web`, by the web developer.
- No desktop cashier in release 1. The Windows and Linux cashier, with cable printing on Windows, is built in parallel in its own repository, `lumio-desktop`, by Claude Code sessions and released after release 1. Its UI toolkit is GPUI, the Rust UI framework of the Zed editor. One repository holds it for both Windows and Linux. It is written in Rust, so it shares no Kotlin code with the Android apps.
- The release split in [docs/features.md](docs/features.md) is confirmed. GoFood is the first integration after release 1, ahead of the payment gateway, digital receipts and accounting export. Release 1 recipes are mixed per order only. Stocked prep items wait for phase 2.
- Sync: the cashier syncs through a custom operation log built in the Rust API on the current VM. No PowerSync.
- Staff PIN: 6 digits for all staff. On the cashier a staff member picks their profile name and enters the PIN, with no email. An email is required only for back-office sign-in (owner, manager). Easily guessed PINs such as 123456 and 000000 are rejected. A PIN works only on a device enrolled to the outlet. Repeated wrong PINs lock the profile.
- Shift: one per till (the cashier device), recording who opened and who closed it. Selling needs an open shift.
- Order ticket: the order number and notes print as a second slip on the same counter printer. The outlet can switch it off. A kitchen display comes in phase 2 with F5.
- Queue: a short daily order number printed large on the receipt and called out. A screen that shows or calls numbers is phase 2. A waiting list comes with tables.
- Till close: the shift close, a day-close report per outlet and business date with totals per tender, and manual matching of non-cash tenders by reference number against the bank statement or EDC slip. A day lock and automatic matching come later.
- Retail is simple: single items, one unit and one barcode per item, no customer debt (kasbon). No variants, several units or price levels in release 1.
- Roles: generic templates (Owner, Manager, Cashier) that a tenant clones and edits. The cafe defaults are tuned after the head bar interview.
- The payment gateway and digital receipts are switched on for a tenant by Lumio customer service on request. A tenant cannot switch them on alone.

Decided by the owner on 17 and 18 December 2026, for every Lumio client:

- No action needs a supervisor approval. An action the staff member's role lacks is refused.
- A staff member can work in several outlets.
- PBJT: the rate is set per tenant, and an outlet can override it. One switch per tenant says whether item prices include PBJT or PBJT is added on top. Each item has a PBJT flag, on by default.
- Discounts have no ceiling. A manager creates the discounts and a cashier picks from them. A manual discount is a permission in the role, and the Cashier template does not have it. These discounts are the promotions of release 1. Automatic promotions wait for a later phase.
- A refund is made in the web back office, or in the cashier app while it is online, by a staff member whose role has the refund permission.

## Docs

The index is [docs/README.md](docs/README.md).

- [docs/stack.md](docs/stack.md): the stack of both apps. Every pick has a status (Fixed, Default or Open), defined in that file.
- [docs/architecture.md](docs/architecture.md): the Gradle modules, the folders inside an app and the import rules. Read it before adding a file, folder or module.
- [docs/design-system.md](docs/design-system.md): the Lumio Design System: where it lives, how its tokens reach the code and the rules for components.
- [docs/features.md](docs/features.md): the feature scope and release 1 screens. The owner confirmed the release split on 11 December 2026. A first slice is confirmed only where the file names a decision. Confirm the rest with the owner before building it.
- [docs/open-questions.md](docs/open-questions.md): every point not decided yet. Open points live only there.

## API contract

The API is REST. Its contract is `openapi.json`, generated from the API code, kept in the `lumio-api` repository and served at `GET /openapi.json`. Requests and models follow that file. When the app needs something the file does not describe, ask the owner for the API change instead of guessing. How the Android developer gets the file is O6 in [docs/open-questions.md](docs/open-questions.md).

## UI language

Indonesian. Decided by the design owner on 19 December 2026. The writing rules are on the Get Started page of the Figma library, under "Writing" (linked in [docs/design-system.md](docs/design-system.md)).

## Checks

Run from the repository root. Gradle runs on JDK 25, set in `gradle/gradle-daemon-jvm.properties`. Tests in `src/androidTest` need a device or an emulator. Run them with `./gradlew connectedDebugAndroidTest` when the code they test changes. `build` does not compile them, so the command below names their compile task. The build fails when the unit tests cover less than 50% of the lines. `./gradlew :koverHtmlReport` shows which lines.

```
./gradlew build compileDebugAndroidTestKotlin
```

The gates in `CONTRIBUTING.md` use this command. CI (`.github/workflows/ci.yml`) runs the same tasks on every pull request, and checks that the release APK is aligned to 16 KB.

## Epic branches

The epics LUM-253 to LUM-256 have no epic branch, and their sub-issues go into `develop`. The screens of the other epics wait for the components of LUM-253, and a work branch has to find them on its base. Decided by the owner on 24 December 2026. Later epics follow `CONTRIBUTING.md`, "Epic branches".

## Releases

`versionName` and `versionCode` are set in `defaultConfig` of `app-owner/build.gradle.kts`. Which files the GitHub Release carries and the signing key are O8 in [docs/open-questions.md](docs/open-questions.md).

The version code leads from a build to its pull request. Decided by the owner on 24 December 2026:

- Every pull request into `develop` raises `versionCode` by one and adds a line on top of the newest section of [CHANGELOG.md](CHANGELOG.md): the new version code and the exact title of the pull request.
- When another pull request is merged first, rebase, take the next number and move the line back to the top.
- An epic branch is never rebased. It takes the number and the line in the branch that merges `develop` into it.
- `versionName` changes only in the version commit of a release. After a release, new lines go under `## Unreleased`, and the next version commit gives that section its version. It does not raise `versionCode`.
- The `N` in the release tag is the version code of the newest line.

The job `pr-rules` (`.github/workflows/pr.yml`) checks the number, the line, the title, the issue id and the commit messages, and that no older line is lost. A pull request into an epic branch has no number and no line to check. In a back-merge it checks only the older lines. It does not run for release pull requests.

## Claude Code

- Always loaded: `.claude/rules/git-workflow.md`, `code-quality.md`, `subagents.md`.
- No path rules yet. A path rule is added when the code it governs exists.
- Agents: researcher, research-lead, implementer, designer, reviewer. When to use each is in `.claude/rules/subagents.md`.
