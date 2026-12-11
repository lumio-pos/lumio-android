# Design system

## Decision

The owner decided on 11 December 2026 that the Android apps are written in Kotlin and follow the Neutral theme of Meta's Astryx design system. The UI is minimalist and shows product photos. The Neutral theme is re-created in Jetpack Compose. No WebView runs the Astryx React components. The cashier app and the read-only owner app use the same UI stack, as decided by the owner on 10 December 2026. The full stack is in [stack.md](stack.md).

This plan uses route A below as the default: a native Compose theme that re-implements Neutral from its tokens, on top of wrapped Material 3 1.5.0 components. The decision of the owner fixed Compose and Neutral. It did not fix the component base. The Android developer may switch to route B and states the reason in the pull request (D4 in [open-questions.md](open-questions.md)).

## What Astryx provides

The evidence behind this plan is in [research/astryx-and-compose-theming.md](research/astryx-and-compose-theming.md).

- Astryx is a Beta, MIT-licensed React 19+ and StyleX web library.
- The newest release is 0.7.22 (2026-12-09). 0.7.23 exists only as a canary build and on main.
- The home and getting-started pages name no Android, Kotlin, Compose or Figma.
- The tokens and browser-support pages describe only web use (StyleX, CSS custom properties, Chrome tiers).
- The packages folder has 10 entries (build, charts, cli, core, lab, native, richtext, template-icons, themes, vega). It has no kotlin, android or compose package.
- The only native work is packages/native 0.1.0. It is private and canary-only. Its README says "Nothing here is supported for production apps" and that the Android bindings are not built yet. Its reference screens are hand-built in Jetpack Compose. It maps Android icons to Material Symbols, not Lucide.
- Three open draft PRs touch Android. None is merged.
  - #14179: Kotlin generation waits for an Android package.
  - #14615: Android Neutral rules. Element sizes 32/40/48 and Material 3 type roles body 16/24, headings 28/24/22, label 14/20. defineTheme accepts no platform field, so no Neutral output carries them.
  - #14685: a web/ios/android platform condition.
- Tokens exist only as TypeScript built to CSS custom properties. No JSON, DTCG or Compose export is documented.
- The only port found is the unofficial Flutter package astryx_ui 0.0.8-dev (pre-alpha, unverified uploader).
- The changelog shows pre-1.0 churn: export removals and default changes inside 0.7.x patches, and a required "drag" icon announced for 0.8.0.

Astryx ships nothing for Android. There is nothing to install. Following Astryx can only mean visual and token fidelity re-created in Kotlin.

Every token value in this plan was read from main (0.7.23 unreleased), not from the 0.7.22 tag.

## Routes considered

| Route | What it means | For | Against | Status |
|---|---|---|---|---|
| A. Native Jetpack Compose theme that re-implements Neutral from its tokens, on top of wrapped Material 3 1.5.0 components | Hand-port the Neutral values into a Kotlin theme. Wrap the Material 3 components the apps use. Write custom components only where Astryx differs (stepper, keypad, segmented control, selectable cards, badge). | One language and one UI runtime. The documented Compose lazy-grid and bitmap rules apply directly. Google documents this route (extend or replace Material systems). Fits the decision of the owner, as route B does. Matches Meta's own experiment (Compose reference screens, Material 3 type roles in the draft Android rules). Least code of the native routes for one developer (assessment). | Material defaults leak unless wrapped. Neutral shadows may not be exact. Upkeep is manual. Performance on target hardware is unmeasured. See [Risks and upkeep](#risks-and-upkeep). | **Default**. The Android developer decides (D4 in [open-questions.md](open-questions.md)). |
| B. Fully custom Compose design system on foundation only (no Material components) | Same token port, but buttons, text fields, switches, dialogs and sheets are built from androidx.compose.foundation primitives. | Closest visual match to Astryx. No Material colour-role, shape or state-layer leak to police. | The team must supply its own Indication, text-selection colours and accessibility semantics for every component. The effort gap against A is an assessment, not measured. Foundation-only kits such as Compose Unstyled were named but not researched, so the real cost of B is not established. Same manual token upkeep as A. | Alternative (D4) |
| C. Kotlin shell around a WebView that runs the Astryx React components | Screens in React with Astryx. Kotlin hosts a WebView and bridges printer, scanner, database, Keystore and sync. | Exact Astryx look. Shared UI code with the web back office. | Astryx guarantees only "does not crash" below Chrome 114, and no Sunmi or iMin page states the WebView version. WebView memory is mostly native and may fall back to a single process on low-RAM devices. | Closed by the decision of 11 December 2026 |
| D. Native Compose for the till, WebView for report screens | Route A on the sale path plus embedded web pages for read-only views. | Keeps WebView risk off the cashier path. | Two UI systems to keep consistent, and the WebView risks on the screens that use it. | Closed by the decision of 11 December 2026 |
| E. Wait for Meta's native Android package | Build nothing until @astryxdesign/native ships Kotlin output. | Would give an official Android look. | No release, no date. The README says nothing is production-supported. The Android PRs are unmerged drafts. | Not viable |

## Tokens

All values were read from main (0.7.23 unreleased) and are not verified against the 0.7.22 tag. Every dp and sp value converted from rem assumes 1 rem = 16 px (assessment).

The Neutral palette comes from [neutralPalettes.generated.ts](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralPalettes.generated.ts). The other Neutral values come from [neutralTheme.ts](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts). The core defaults come from the [Astryx tokens page](https://astryx.atmeta.com/docs/tokens). The draft Android values come from [PR #14615](https://github.com/meta/astryx/pull/14615).

### Neutral palette

Light and dark use the same palette. Compose target: `object NeutralPalette` with `Color(0xFF...)` constants, private to the design-system module. The chromatic ramps (red to pink) were not read.

| Stop | Value | Stop | Value | Stop | Value |
|---|---|---|---|---|---|
| 0 | #000000 | 35 | #525252 | 70 | #ababab |
| 5 | #111111 | 40 | #5e5e5e | 75 | #b9b9b9 |
| 10 | #1b1b1b | 45 | #6a6a6a | 80 | #c6c6c6 |
| 15 | #262626 | 50 | #777777 | 85 | #d4d4d4 |
| 20 | #303030 | 55 | #848484 | 90 | #e2e2e2 |
| 25 | #3b3b3b | 60 | #919191 | 95 | #f1f1f1 |
| 30 | #474747 | 65 | #9e9e9e | 100 | #ffffff |

### Semantic colours

Compose target: `@Immutable AstryxColors`, provided through `staticCompositionLocalOf`, and a full `lightColorScheme` with no role left at the Material baseline. The dark `AstryxColors` and a `darkColorScheme` with the same role mapping are built only if O18 in [open-questions.md](open-questions.md) chooses dark mode.

| Astryx token | Light | Dark | Material 3 role (assessment) |
|---|---|---|---|
| accent | #1b1b1b (neutral 10) | #f1f1f1 (neutral 95) | primary, secondary |
| accent-muted (selected fill) | #d4d4d4 (neutral 85) | #474747 (neutral 30) | primaryContainer, secondaryContainer |
| background-surface | #ffffff (neutral 100) | #262626 (neutral 15) | surface |
| background-body, background-muted | #f1f1f1 (neutral 95) | #1b1b1b (neutral 10) | background |
| background-card, background-popover | #ffffff (neutral 100) | #1b1b1b (neutral 10) | none set |
| text-primary | #000000 (neutral 0) | #ffffff (neutral 100) | onSurface, the on-container roles |
| text-secondary | #474747 (neutral 30) | #9e9e9e (neutral 65) | onSurfaceVariant |
| text-disabled | #919191 (neutral 60) | #525252 (neutral 35) | none set |
| border-emphasized | #d4d4d4 (neutral 85) | #525252 (neutral 35) | outlineVariant |
| border-control | #848484 (neutral 55) | #777777 (neutral 50) | outline |
| border (default) | black at alpha 0x14 (about 8%) | white at alpha 0x1A (about 10%) | `Color(0x14000000)` and `Color(0x1AFFFFFF)` as `AstryxColors.border`, used in `Modifier.border` |

Other Material roles (assessment):

- onPrimary = #ffffff in light. In dark, onPrimary = #000000 or the text on accent chosen by contrast.
- surfaceContainer roles (Lowest to Highest) and surfaceVariant come from the neutral ramp around 90 to 100.
- inverseSurface and inverseOnSurface come from neutral 15 and 95.
- scrim is black.
- surfaceTint is Transparent.

The Material role mapping is an assessment. So are the on-colours.

In dark mode, background-card equals background-body (#1b1b1b). Product cards then separate only by border or inset ring. Whether dark mode ships is an open owner decision (O18 in [open-questions.md](open-questions.md)). The recommendation is light only for the first release.

### Status colours

Compose target: `AstryxColors.info`, `success`, `warning`, `error`, plus explicit on-colours. Error also goes into `ColorScheme.error` and `errorContainer`. The text colours on these fills are not in the research.

| Token | Light | Dark |
|---|---|---|
| info | #0074e2 | #6d9cfe |
| success | #198100 | #64af4c |
| warning | #ffce2f | #ffce2f |
| error | #c9303a | #ff705d |

### Computed contrast

All ratios below are computed (assessment).

| Pair | Ratio | Consequence (assessment) |
|---|---|---|
| white on accent (light) | 17.2:1 | |
| text-secondary on white | 9.3:1 | |
| text-disabled on white | 3.15:1 | |
| border-control on white | 3.74:1 | Meets 3:1 for control edges. Use it for input edges. |
| accent-muted on white | 1.48:1 | Too faint to mark a selected tender card on its own. |
| border-emphasized on white | 1.48:1 | Too faint to mark an input edge on its own. |
| accent-muted on body (dark) | 1.85:1 | A selected fill alone does not meet 3:1. |
| text-disabled on body (dark) | 2.2:1 | |
| border-control on body (dark) | 3.85:1 | |
| default border on white | about 1.2:1 | Decorative only. Never the sole edge of an input or the sole marker of selection. |
| default border on #1b1b1b | about 1.3:1 | Decorative only. |
| warning on white | 1.49:1 | Use warning only as a fill with dark text. |
| black on warning | 14.1:1 | |
| info on white | 4.57:1 | |
| info on background-body | 4.05:1 | Below 4.5:1 for small text on the body colour. |
| success on white | 5.02:1 | |
| success on background-body | 4.45:1 | Below 4.5:1 for small text on the body colour. |
| error on white | 5.29:1 | |
| error on background-body | 4.69:1 | |
| dark-mode status colours on #1b1b1b | above 6:1 | |

Alpha borders over photos also look different from opaque ones.

### Type: family and weights

| Token | Value | Compose target |
|---|---|---|
| font.body, font.heading | Figtree, with fallbacks -apple-system, BlinkMacSystemFont, Segoe UI, Roboto, Helvetica, Arial, sans-serif. Heading levels 3 and 4 bold. | `FontFamily(Font(R.font.figtree_regular, W400), ... W500, W600, W700)` bundled in res/font. Set on every `TextStyle`, because the M3 Typography class has no defaultFontFamily. |
| font.code | ui-monospace, with fallbacks SF Mono, Monaco, Consolas, Liberation Mono, Courier New, monospace | `FontFamily.Monospace` |
| Weights | normal 400, medium 500, semibold 600, bold 700 | `FontWeight` W400, W500, W600, W700 |
| Amounts | not an Astryx token | `AstryxType.amount` with `fontFeatureSettings "tnum"` if the files carry tabular figures |

Neutral ships Figtree as woff2 files for Latin and Latin Extended at weights 400, 500, 600 and 700, with the font licence file, in `@astryxdesign/theme-neutral` 0.7.22 (package file list read on 11 December 2026: <https://data.jsdelivr.com/v1/packages/npm/@astryxdesign/theme-neutral@0.7.22>). Whether Compose loads woff2 files was not checked. Whether the files include tabular figures was not checked. Tabular figures are needed so Rupiah columns align (assessment). If they are absent, pick a numeric fallback and record it as a deviation from Neutral.

### Type: scale and roles

Neutral uses base 14 with ratio 1.2 by default. On coarse pointers narrower than the lg breakpoint it uses base 16 with ratio 1.1736. The lg value was not read.

Core size steps:

| Step | rem |
|---|---|
| 4xs | 0.375 |
| 3xs | 0.4375 |
| 2xs | 0.5 |
| xs | 0.625 |
| sm | 0.75 |
| base | 0.875 |
| lg | 1.0625 |
| xl | 1.25 |
| 2xl | 1.5 |
| 3xl | 1.8125 |
| 4xl | 2.1875 |
| 5xl | 2.625 |

Core roles:

| Role | rem | Weight |
|---|---|---|
| H1 | 1.5 | |
| H2 | 1.25 | |
| H3 | 1.0625 | |
| H4 | 0.875 | |
| H5 | 0.75 | |
| H6 | 0.625 | semibold |
| Display 1 | 2.625 | |
| Display 2 | 2.1875 | |
| Display 3 | 1.8125 | |
| Body | 0.875 | 400 |
| Label | 0.875 | 500 |
| Supporting | 0.75 | |

Draft Android roles from PR #14615 (unmerged), as size/line height in sp:

| Role | Size/line height |
|---|---|
| Body | 16/24 |
| Headings | 28/24/22 |
| Label | 14/20 |
| Display (keeps the touch values) | 42/52, 36/44, 30/44 |

Compose target: M3 Typography (15 styles) in sp, plus an `AstryxType` object for roles Material lacks. The draft Android roles above are the only sourced sp values available now. Which scale the theme uses is T1 in [open-questions.md](open-questions.md). Values computed from the touch scale are not in the research. Derive them and mark them as computed.

The rem steps come from the 14 px web base. The touch scale applies only on coarse pointers below lg. Web line heights are not in the research.

Font-scale policy (assessment): test at 1.3x and 2x. Let grid cells grow in height. Use weights rather than fixed widths in table cells.

### Radius

| Token | Neutral | Core default | Compose (assessment) |
|---|---|---|---|
| none | 0px | 0 | |
| inner | 0.375rem | 8px | `Shapes.extraSmall` 6.dp |
| element | 0.625rem | 12px | `Shapes.small` 10.dp |
| container | 0.75rem | 16px | `Shapes.medium` 12.dp and `Shapes.large` 12.dp (no Neutral value between 12 and 28) |
| page | 1.75rem | 32px | `Shapes.extraLarge` 28.dp |
| chat | 28px | 28px | |
| full | 9999px | 9999px | `CircleShape` |

Set every Shapes slot and keep an `AstryxShapes` object (assessment). Some M3 components use their own default shapes (assessment), so wrappers pass the shape explicitly. Which radius Astryx dialogs and sheets use is not established. Record it per component once the components page is read.

### Spacing

Neutral sets no spacing scale of its own. These are the core steps. Compose target: `object AstryxSpacing` in dp.

| Step | rem | dp |
|---|---|---|
| 0 | 0 | 0 |
| 0-5 | 0.125 | 2 |
| 1 | 0.25 | 4 |
| 1-5 | 0.375 | 6 |
| 2 | 0.5 | 8 |
| 3 | 0.75 | 12 |
| 4 | 1 | 16 |
| 5 | 1.25 | 20 |
| 6 | 1.5 | 24 |
| 7 | 1.75 | 28 |
| 8 | 2 | 32 |
| 9 | 2.25 | 36 |
| 10 | 2.5 | 40 |
| 11 | 2.75 | 44 |
| 12 | 3 | 48 |

### Size and focus

| Token | Value | Compose target |
|---|---|---|
| Control heights (core) | sm 28, md 32, lg 36 px | `AstryxSize` object for visual heights |
| Element sizes (draft Android, PR #14615) | 32/40/48 | `AstryxSize` |
| Border width (core) | 1px | |
| Focus ring (core) | 2px solid accent with 3px offset | Focus indicator via `Modifier.border` on focus state. `LocalRippleConfiguration`, or `LocalRippleThemeConfiguration` (material3 1.5.0) for an inset focus look. |
| Touch target | not an Astryx token | `LocalMinimumInteractiveComponentSize` kept at 48 dp |

Visual height and touch target are separate (assessment). Visible controls may follow Neutral or the draft 32/40/48. The touch target never drops below 48 dp. Keypad keys and the stepper should be larger (assessment).

### Shadow

| Level | Light | Dark |
|---|---|---|
| low | 0 2px 4px black 5%, 0 4px 8px black 10% | 0 2px 4px black 25%, 0 4px 8px black 40%, inset 1px ring white 8% |
| med | 0 2px 4px black 5%, 0 4px 12px black 10% | 0 2px 4px black 35%, 0 4px 12px black 50%, inset 1px ring white 12% |
| high | 0 4px 6px black 10%, 0 12px 24px black 15% | 0 4px 6px black 50%, 0 12px 24px black 70%, inset 1px ring white 15% |

Starting approximation (assessment): `Modifier.shadow` per level in light mode. In dark mode, a 1 dp border in white at 8/12/15% alpha for the inset ring. `shadowElevation` and `Modifier.shadow` probably cannot reproduce two stacked drops exactly (assessment). Other Compose drawing or shadow APIs were not checked. Check them before accepting the approximation, then compare on a device against the web.

### Motion

| Token | Neutral | Core default |
|---|---|---|
| fast | 125 ms | 130/175/230 ms |
| medium | 300 ms | 310/410/550 ms |
| slow | 700 ms | 730/975/1300 ms |
| exit | | 175 ms |
| ratio | 0.75 | |
| Easing standard, entrance, move | none defined | cubic-bezier(0.24, 1, 0.4, 1) |
| Easing exit | none defined | cubic-bezier(0.3, 0, 0.6, 0.6) |

Compose target: `object AstryxMotion` with `tween(125/300/700, easing = CubicBezierEasing(0.24f, 1f, 0.4f, 1f))`, and an exit tween with `CubicBezierEasing(0.3f, 0f, 0.6f, 0.6f)`. Neutral starts from core defaults, so core easing applies (assessment from the spec). What ratio 0.75 controls is not stated in the research.

## Components

The Astryx component catalogue was not read. "Not established" below means the matching Astryx component is not known yet.

| Need of the point of sale | Astryx component | Compose building block | Notes |
|---|---|---|---|
| Product grid with photos | Card. Neutral has a card override. Its values were not read. | `LazyVerticalGrid` with stable keys, `contentType` and `LazyLayoutCacheWindow` (stable in 1.13). Each cell a custom `ProductCard` with Coil `AsyncImage`. Column count from window size class. | Photo spec (assessment): fixed cell aspect ratio (for example 1:1) with `ContentScale.Crop`, neutral placeholder while loading, an error tile, and a no-photo tile (initials or icon on accent-muted). Request thumbnail-sized images. Android's bitmap guide states that decoding at full width costs 4x the pixel memory. Thumbnails must be on disk before the till goes offline. All states go into the Roborazzi gallery. |
| Compact-width cashier layout (6-inch handheld) | Not established | Compact window size class layout. Charge, tender confirm and keypad anchored at the bottom. Search and category tabs reachable without regripping. Cart as an expandable bottom bar. | Assessment. Validate one-handed use on the handheld during device tests. |
| Cart list | Not established | `LazyColumn` with keys for long carts. A plain `Column` for small bounded lists. | Google advises against lazy layouts for small bounded lists. The open cart is a draft order row written in the database on every change (see [research/local-data-and-sync.md](research/local-data-and-sync.md)). Amounts right-aligned with tabular figures (assessment). |
| Quantity stepper | Not established | Custom `Row` of two icon buttons (Lucide minus and plus) and a `Text`, touch targets at least 48 dp | Custom component styled from `AstryxColors` and `AstryxShapes`, with semantics describing the value and actions. |
| Numeric keypad (tender amount, PIN) | Not established | Custom fixed `Grid` (Grid is stable in 1.13) of key buttons larger than 48 dp, no system keyboard | Semantics and `contentDescription` on each key. `FLAG_SECURE` on the PIN screen but not on a customer-facing display. Amount display uses tabular figures if available. |
| Tender selection | Selectable card group pattern. SelectableCardGroup appears in the changelog as a lab component changed in 0.7.20. | Custom selectable cards with `Modifier.selectable` in a `FlowRow` or `Row`, or a custom segmented control | Lab components change between patches, so copy the look, not an API. Mark the selected card with an accent border or check icon. The accent-muted fill alone is 1.48:1 (light) and 1.85:1 (dark) by calculation. |
| Dialog | Not established. A background-popover colour token exists. Whether Dialog uses it is not established. | Wrapped M3 `AlertDialog` or `BasicAlertDialog` (names and stability not checked) | Wrapper passes colours, shape and Figtree explicitly. |
| Bottom sheet | Not established | Wrapped M3 `ModalBottomSheet` on phones. A side pane from the adaptive layout on tablets (assessment). | The standalone static `BottomSheet` is experimental in material3 1.5.0. `ModalBottomSheet` stability was not checked. |
| Search | Not established | Stable M3 `SearchBar` (not the experimental `AppBarWithSearch`), backed by a Room FTS5 query | Debounce input. FTS5 is documented with the bundled SQLite driver. Other drivers (platform, SQLCipher) are not confirmed. |
| Tabs (categories, report periods) | Not established. Route A lists a segmented control as a custom component. | Wrapped M3 tab row or a custom segmented control (tab-row composable names and stability not checked) | Selection marked by more than fill alone. Which Astryx component the till mirrors needs the Astryx components page. |
| Toast or snackbar | Not established | Wrapped M3 `SnackbarHost` with Neutral colours (stability not checked) | Avoid the system Toast so the style stays consistent (assessment). |
| Table (sales history, shift report) | Not established | `LazyColumn` of `Row`s with weighted cells. Paging 3.5.3 for long history. | Weights rather than fixed widths so large font scales do not clip amounts (assessment). No Compose table component is in the research. |
| Empty, error, offline and lock states | Not established | Custom composable: Lucide icon, `Text` in text-secondary, one action `Button`. Error colour token for errors. | The 7-day lock screen says only to contact the administrator, shows no prices or links, and keeps sync running behind it. |
| Buttons, badges, switches, progress | Button, Badge, Switch, Progress bar (all have Neutral overrides) | Wrapped M3 `Button`, `Badge` or custom badge, `Switch`, `LinearProgressIndicator` | Neutral override values were not read. Read them at the 0.7.22 tag first. Avoid the experimental `LoadingIndicator`. |
| Text input (search, notes, references) | Not established | State-based M3 `TextField` or `OutlinedTextField` (`TextFieldState`) | Google recommends state-based text fields. Value-based ones are not deprecated yet in 1.5.0. Input edge uses border-control (3.74:1), not the alpha border. |

## Fonts and icons

### Fonts

Neutral uses Figtree for body and headings and system monospace for code. Figtree is under the SIL Open Font License 1.1. That licence allows bundling with software, but not selling the font alone. Include the OFL text in the open-source notices of each app.

Bundle Figtree in res/font. The reasons:

- Downloadable fonts need Google Play services 11 or higher.
- Compose supports only the Google Fonts provider.
- Variable fonts cannot be downloaded.
- The tills must work offline and may lack GMS.

Whether Figtree is on the Google Fonts provider was not confirmed. Variable fonts work on API 26+. Static weights 400, 500, 600, 700 or the variable file both work on the proposed API 29 floor (O2 in [open-questions.md](open-questions.md)).

The Neutral package says its font files ship with their licence. Its fonts folder was not opened. Whether the files carry tabular figures (tnum) was not checked.

### Icons

Neutral uses Lucide. Lucide is under ISC, with Feather-derived icons under MIT. Both licences allow copying and redistribution. lucide-static is at 1.89.0.

The Compose ports are third-party: com.composables icons-lucide-cmp 2.2.1 (December 2025) and icons-lucide 1.1.0 (December 2024). Both are stale (assessment).

Recommended, pending T2 in [open-questions.md](open-questions.md): export only the icons the apps use into vector drawables and keep the ISC and MIT notices. Alternative: Material Symbols, which Meta's native experiment maps Android icons to. The Material Symbols licence was not checked. Which Lucide icons Neutral registers (icons.tsx) was not read.

Consistency with the web back office and desktop is a reason to follow Neutral there only if those also adopt Astryx Neutral. The web back office does: the owner decided that on 11 December 2026. For the desktop cashier no decision says that yet (O17 in [open-questions.md](open-questions.md)).

## Order of work

Steps 1 to 3 come before any component is built. Steps 4 to 15 are build rules. They are assessments unless a step states a fact.

1. Re-read the Neutral theme, its chromatic ramps, its component overrides (button, badge, card, switch, progress bar) and the Astryx components page at the 0.7.22 tag. Every value in this plan was read from main. Record the tag in the token file.
2. Count the real token set. The token mapping above already holds well over 100 values (assessment). The estimate of 60 tokens from the earlier project research is dropped.
3. After that count, decide between a hand-written Tokens.kt and a generator. Style Dictionary 5.8.0 only pays if a token file is shared (assessment). That depends on whether the clients share one token table. The web back office uses Astryx Neutral as the library itself, decided on 11 December 2026. The design system of the desktop cashier is not decided (O17 in [open-questions.md](open-questions.md)).
4. Fill every ColorScheme role for light from the Neutral ramp. Fill the dark scheme only if the owner chooses dark mode (O18 in [open-questions.md](open-questions.md)). Set surfaceTint to Transparent, or disable tonal elevation in the wrappers.
5. Set every Shapes slot.
6. Pass shape, colours and text style explicitly in each wrapper.
7. Keep a 48 dp minimum touch target (`LocalMinimumInteractiveComponentSize`) on every control, even where the visible height follows Neutral or the draft Android sizes.
8. Give every custom component (keypad, stepper, selectable cards) semantics and `contentDescription`.
9. Keep a contrast table for every foreground and background pair, and assert it in a unit test.
10. Mark selection with an accent border or check icon, not with fill alone.
11. Use tabular figures for amounts if the Figtree files carry them.
12. Guard the look with a Roborazzi 1.81.0 gallery. It covers every wrapped and custom component in light, at large font scale, and the product photo states. It adds the dark variants only if O18 chooses dark mode. Add a check that fails on any non-neutral colour where none is expected.
13. Set a re-sync rule: a pinned Astryx tag, a named person responsible, a cadence, and a small script that diffs neutralTheme.ts between tags. This replaces "diff every release". Who re-syncs and how often is T4 in [open-questions.md](open-questions.md).
14. Watch PRs #14615 and #14685.
15. Do not use the experimental Compose Styles API. It had two redesigns in under a year.

## Risks and upkeep

- **Material defaults leak unless wrapped (assessment).** ColorScheme roles left unset fall back to Material baseline colours. Ripple, state layers, tonal elevation and default component shapes also leak. Material's 48 dp minimum touch target is not a leak. Keep it.
- **Shadows.** `shadowElevation` may not reproduce the two-layer Neutral shadows and the dark inset ring exactly (assessment). No Compose shadow page was read.
- **Manual upkeep.** Each Astryx release must be diffed against the pinned tag. Meta may later publish Android rules that differ from web Neutral. The draft rules in PR #14615 already use other sizes (element sizes 32/40/48, body 16/24) than web Neutral.
- **Pre-1.0 churn.** The changelog shows export removals and default changes inside 0.7.x patches. A required "drag" icon is announced for 0.8.0. Lab components such as SelectableCardGroup change between patches.
- **Values from an unreleased branch.** Every token here was read from main (0.7.23 unreleased), not from the 0.7.22 tag.
- **Performance.** Performance on Advan and Sunmi class hardware is unmeasured. Google's benchmarks are on a Pixel 6.
- **Contrast.** Neutral leans on faint greys. accent-muted, border-emphasized and the default alpha border are all below 3:1 by calculation. Info and success fall below 4.5:1 for small text on the body colour. Warning needs dark text.
- **Dark mode.** background-card equals background-body in dark, so cards depend on borders or the inset ring.
- **Stale icon ports.** The Lucide Compose ports lag behind lucide-static (assessment). Exporting vector drawables avoids depending on them.

## Not established

- The chromatic ramps (red to pink).
- The Neutral component override values for button, badge, card, switch and progress bar.
- The Astryx components page, and with it the Astryx component for most needs in [Components](#components).
- The radius that Astryx dialogs and sheets use.
- The value of the lg breakpoint and the web line heights.
- What the motion ratio 0.75 controls.
- The text colours on the status fills.
- Whether the Figtree files Neutral ships carry tabular figures, and whether Compose loads those woff2 files.
- Whether Figtree is on the Google Fonts provider.
- Which Lucide icons Neutral registers (icons.tsx).
- The licence of Material Symbols.
- Other Compose drawing or shadow APIs that might reproduce two stacked drops.
- The names and stability of the M3 dialog, `ModalBottomSheet`, tab row and `SnackbarHost` APIs.
- FTS5 support with drivers other than the bundled SQLite driver (platform, SQLCipher).
- The real cost of route B. Foundation-only kits such as Compose Unstyled were not researched.
- Performance on Advan and Sunmi class hardware.
- Whether dark mode ships. This is an open owner decision (O18).
- Whether the desktop cashier adopts Astryx Neutral, and whether the clients share one token table (O17). The web back office uses Astryx Neutral, decided on 11 December 2026.

## Sources

Checked on 11 December 2026.

- Decision of the owner on 11 December 2026 (Android UI stack).
- https://github.com/meta/astryx
- https://api.github.com/repos/meta/astryx/releases?per_page=5
- https://registry.npmjs.org/-/package/@astryxdesign/core/dist-tags
- https://astryx.atmeta.com/
- https://astryx.atmeta.com/docs/getting-started
- https://astryx.atmeta.com/docs/tokens
- https://astryx.atmeta.com/docs/browser-support
- https://astryx.atmeta.com/changelog
- https://github.com/meta/astryx/tree/main/packages
- https://raw.githubusercontent.com/meta/astryx/main/packages/native/README.md
- https://raw.githubusercontent.com/meta/astryx/main/packages/native/package.json
- https://github.com/meta/astryx/pull/14179
- https://github.com/meta/astryx/pull/14615
- https://github.com/meta/astryx/pull/14685
- https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts
- https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralPalettes.generated.ts
- https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/README.md
- https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/neutral.spec.md
- https://pub.dev/packages/astryx_ui
- https://developer.android.com/develop/ui/compose/designsystems/custom
- https://developer.android.com/develop/ui/compose/designsystems/anatomy
- https://developer.android.com/develop/ui/compose/designsystems/material3
- https://developer.android.com/jetpack/androidx/releases/compose-material3
- https://developer.android.com/jetpack/androidx/releases/compose-foundation
- https://developer.android.com/develop/ui/compose/text/fonts
- https://developer.android.com/develop/ui/views/text-and-emoji/downloadable-fonts
- https://raw.githubusercontent.com/erikdkennedy/figtree/master/OFL.txt
- https://raw.githubusercontent.com/lucide-icons/lucide/main/LICENSE
- https://registry.npmjs.org/-/package/lucide-static/dist-tags
- https://repo1.maven.org/maven2/com/composables/icons-lucide-cmp/maven-metadata.xml
- https://developer.android.com/topic/performance/memory/bitmaps
- https://developer.android.com/develop/ui/views/layout/webapps/manage-webview-memory
- https://styledictionary.com/reference/hooks/formats/predefined/
