# CLAUDE.md

The Android apps of Lumio, a multi-tenant cloud point of sale for retail and counter-service F&B in Indonesia. Written in Kotlin with Jetpack Compose by the Android developer, who works with Claude Code. The backend is the `lumio-api` repository.

@CONTRIBUTING.md

## Fixed

Decided by the owner on 10 December 2026. The UI line was decided on 11 December 2026.

- Two apps with one UI stack: a cashier app for tablets and all-in-one point-of-sale devices, and an owner app for phones that is read-only at launch.
- Launch covers retail and counter-service F&B only. Tables, kitchen routing and courses wait for phase 2.
- The cashier is offline-first: a local database and background sync with the API. A device may sell offline for 7 days, then it locks. Refunds, catalogue edits and staff management are online-only at first.
- No LAN mode at launch. Each device syncs with the API only. LAN mode is decided in phase 2 with tables and kitchen display.
- A lapsed tenant becomes read-only after a grace period: selling is blocked, reports and export stay available.
- Tenant model: tenant, optional legal entity, outlet, device. No brand level.
- Payments are manual tenders only: cash, plus configurable non-cash tenders (EDC card, EDC QRIS, static QRIS, bank transfer) that the cashier confirms, with an optional reference number. No payment gateway at launch. Dynamic QRIS and ECR-linked EDC are phase 2.
- F&B stock: deduct at payment, allow and flag negative stock, moving-average cost, recipes versioned from the first release.
- Tax: the tenant enters its own PBJT rate and there is no default cash rounding. The owner marked this answer as not yet confirmed. See O15 in [docs/open-questions.md](docs/open-questions.md).
- No prices or purchase links in the apps. Billing is web-only.
- UI: minimalist, shows product photos, follows Meta's Astryx design system with the Neutral theme. Astryx is a React web library in beta and names no native Android support, so the Neutral theme is re-created as a Jetpack Compose design system (theme and shared components). No WebView.

## Docs

The index is [docs/README.md](docs/README.md).

- [docs/stack.md](docs/stack.md): the stack of both apps. Every pick has a status (Fixed, Default or Open), defined in that file.
- [docs/design-system.md](docs/design-system.md): the plan for the Astryx Neutral theme in Compose.
- [docs/features.md](docs/features.md): the proposed features and release 1 screens. It is a proposal the owner has not confirmed. Confirm scope with the owner before building a feature.
- [docs/open-questions.md](docs/open-questions.md): every point not decided yet. Open points live only there.

## API contract

The API is REST. Its contract is `openapi.json`, generated from the API code, kept in the `lumio-api` repository and served at `GET /openapi.json`. Requests and models follow that file. When the app needs something the file does not describe, ask the owner for the API change instead of guessing. How the Android developer gets the file is O6 in [docs/open-questions.md](docs/open-questions.md).

## UI language

Not decided yet. It is O16 in [docs/open-questions.md](docs/open-questions.md).

## Checks

Run from the repository root. Gradle runs on JDK 25, set in `gradle/gradle-daemon-jvm.properties`.

```
./gradlew assembleDebug assembleRelease lint test
```

The gates in `CONTRIBUTING.md` use this command. Whether CI runs them is T3 in [docs/open-questions.md](docs/open-questions.md).

## Releases

`versionName` and `versionCode` are set in `defaultConfig` of `app/build.gradle.kts`. Which files the GitHub Release carries, the version code scheme and the signing key are O8 in [docs/open-questions.md](docs/open-questions.md).

## Claude Code

- Always loaded: `.claude/rules/git-workflow.md`, `code-quality.md`, `subagents.md`.
- No path rules yet. A path rule is added when the code it governs exists.
- Agents: researcher, research-lead, implementer, designer, reviewer. When to use each is in `.claude/rules/subagents.md`.
