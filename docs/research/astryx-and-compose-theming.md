# Astryx design system and the Neutral theme in Jetpack Compose

**Superseded.** The owner replaced Astryx with the Lumio Design System on 18 December 2026 ([design-system.md](../design-system.md)). This file is kept as a record. Do not build from its Astryx, Neutral theme, Figtree or Lucide parts.

Checked on 11 December 2026 for the Lumio Android apps. Each fact links to the page it comes from. A sentence marked "assessment" is a judgement, not a sourced fact.

## Takeaway

- Astryx is a Beta web library built on React 19 and StyleX, so it ships no Android code ([GitHub](https://github.com/meta/astryx)). The Android developer re-creates the Neutral theme by hand in Compose, as the owner decided on 11 December 2026.
- The repository has no kotlin, android or compose package ([packages folder](https://github.com/meta/astryx/tree/main/packages)). Meta's own native package is private, canary-only and has no Android binding yet ([README](https://raw.githubusercontent.com/meta/astryx/main/packages/native/README.md)).
- Astryx moves fast. Releases 0.7.18 to 0.7.22 landed between 4 and 9 December 2026 ([releases](https://api.github.com/repos/meta/astryx/releases?per_page=5)), and the changelog says 0.8.0 will make a `drag` entry required in IconRegistry ([changelog](https://astryx.atmeta.com/changelog)). Assessment: keep a dated copy of the token values used and treat Astryx as a style guide, not a dependency.
- The Neutral values below were read from the main branch, which is version 0.7.23 and not released. They are not pinned to the 0.7.22 tag ([Neutral theme file](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts)). The Android developer should re-check them against the tag before freezing a Kotlin token file.
- Tokens exist only as TypeScript and CSS. The token page lists no JSON or Compose export ([tokens](https://astryx.atmeta.com/docs/tokens)). Assessment: a hand-written Kotlin token file is cheaper than a generator for a set this small.
- Figtree is under the SIL Open Font License 1.1 and can be bundled ([licence](https://raw.githubusercontent.com/erikdkennedy/figtree/master/OFL.txt)). Downloadable fonts need Google Play services ([Android docs](https://developer.android.com/develop/ui/views/text-and-emoji/downloadable-fonts)). Assessment: bundle the font, because the cashier is offline-first and some POS devices may lack Play services.
- Lucide is ISC licensed ([licence](https://raw.githubusercontent.com/lucide-icons/lucide/main/LICENSE)). The Compose ports are community packages with no recent release. Assessment: export only the icons the apps use as vector drawables.
- Google documents three ways to build a design system in Compose ([Android docs](https://developer.android.com/develop/ui/compose/designsystems/custom)). The Compose Styles API is experimental and its styleable() modifier API was replaced in November 2026 ([release notes](https://developer.android.com/jetpack/androidx/releases/compose-foundation)). Assessment: use a CompositionLocal theme object and keep the Styles API out of the first release.

## Versions checked

| Component | Latest stable | Released | Maturity |
|---|---|---|---|
| Astryx core (@astryxdesign/core) | 0.7.22 | 2026-12-09 | Beta |
| Neutral theme (@astryxdesign/theme-neutral) | 0.7.22 | 2026-12-09 | Beta |
| @astryxdesign/native | none (0.1.0 canary only) | not established | experimental, private |
| Lucide (lucide-static on npm) | 1.89.0 | not established | stable |
| Lucide Compose port (icons-lucide-cmp) | 2.2.1 | 2025-12-18 | stable, community |
| Compose Material 3 | 1.5.0 | 2026-11-18 | stable |
| Compose foundation and ui groups | 1.13.1 (alpha 1.14.0-alpha02) | alpha: 2026-12-02, stable: not established | stable, alpha line exists |
| Compose BOM | 2026.12.00 | not established | stable status not shown |
| Android Gradle Plugin (AGP) | 9.5.3 (newest overall 9.6.0-alpha08) | not established | stable |
| Compose Styles API (foundation) | none | not established | experimental |
| Style Dictionary | 5.8.0 | 3 November, year not shown | stable |
| Compose Preview Screenshot Testing | none (plugin 0.0.1-alpha16) | not established | alpha |
| Roborazzi | 1.81.0 | 2026-12-02 | stable |
| Paparazzi | 1.3.5 | 2024-11-07 | stable, 2.0 line is alpha |
| Showkase | 1.0.5 | 2025-08-04 | not established |
| Figtree, Figma library, Compose design system pattern, community ports | no version | not established | not applicable |

## Findings

### Astryx core

What it is for: the source design system the owner wants the apps to follow. On Android it serves as a visual and token reference.

- The repository is public and MIT licensed. The README says it is in Beta and built on React 19+ and StyleX ([GitHub](https://github.com/meta/astryx)).
- The newest GitHub release is v0.7.22, published 2026-12-09, and GitHub does not flag it as a pre-release ([releases](https://api.github.com/repos/meta/astryx/releases?per_page=5)). npm latest is 0.7.22. Version 0.7.23 exists only as a canary build ([npm dist-tags](https://registry.npmjs.org/-/package/@astryxdesign/core/dist-tags)).
- The repository was created on 2026-01-09, was last pushed on 2026-12-10, is not archived and has 949 open issues ([repository data](https://api.github.com/repos/meta/astryx)).
- The getting-started page requires React 19 and mentions no Figma, Android or React Native ([getting started](https://astryx.atmeta.com/docs/getting-started)). The home page names no native platform ([home](https://astryx.atmeta.com/)).
- The changelog says 0.8.0 will make a `drag` entry required in IconRegistry. Several 0.7.x patch releases remove exports from lab or change defaults. The page does not label these as breaking, so they are breaking-style changes rather than officially tagged ones ([changelog](https://astryx.atmeta.com/changelog)).
- A search of Astryx issues and pull requests for Android finds web fixes for Chrome on Android and spec drafts for React Native, Swift and Android. None is a Compose implementation ([search](https://api.github.com/search/issues?q=repo:meta/astryx+android&per_page=10)).

Concerns:
- Values copied into Kotlin tokens may drift because of the pre-1.0 churn.
- Every component must be built by hand, because no Compose artifact exists.

Assessment: use Astryx as a visual and token reference. Pin the values to one release and do not depend on it, because it ships no Android code and still moves fast.

Alternatives: Material 3 in Compose with Astryx-Neutral tokens mapped on top (lowest effort). A fully custom Compose design system built on CompositionLocal tokens (closest match, more code).

### Meta's native package and the Android drafts

What it is for: Meta's own research toward native Astryx. It is the only place in the repository that names Android, Kotlin and Jetpack Compose.

- @astryxdesign/native is version 0.1.0, private and published only under the canary tag ([package.json](https://raw.githubusercontent.com/meta/astryx/main/packages/native/package.json)).
- The README says nothing in the package is supported for production apps. The React Native and Android bindings do not exist yet. Only a Swift binding is built ([README](https://raw.githubusercontent.com/meta/astryx/main/packages/native/README.md)).
- Reference screens are hand-built in Jetpack Compose. Android icons map to Material Symbols, not Lucide ([README](https://raw.githubusercontent.com/meta/astryx/main/packages/native/README.md)).
- Draft PR 14179, opened 1 December 2026, says Kotlin generation waits for an Android package that does not exist yet. It is not merged ([PR 14179](https://github.com/meta/astryx/pull/14179)).
- Draft PR 14615, opened 9 December 2026, proposes Android rules for Neutral: element sizes 32, 40 and 48, and Material 3 type roles with body 16/24, headings 28/24/22 and label 14/20. The theme validator accepts no platform field, so no Neutral output carries these rules yet ([PR 14615](https://github.com/meta/astryx/pull/14615)).
- Draft PR 14685, opened 9 December 2026, proposes a theme platform condition for web, ios and android. It says only iOS and Android are planned native platforms ([PR 14685](https://github.com/meta/astryx/pull/14685)).

Concerns:
- Meta's Android work is at design stage only, and its Android theme rules are unmerged drafts.
- If the drafts land, the official Android look of Neutral may differ from the web Neutral values.

Assessment: this is a signal that Meta plans Material 3 roles with Astryx colours on Android. It is not something to depend on today. Watch PRs 14615 and 14685 so the Android tokens stay compatible.

Alternatives: the unofficial Flutter port astryx_ui. This option is closed by the 11 December 2026 decision to use Kotlin with Jetpack Compose. The package is at 0.0.8-dev, pre-alpha and from an unverified uploader ([pub.dev](https://pub.dev/packages/astryx_ui)).

### Neutral theme

What it is for: the visual theme the owner chose. It has grey surfaces, Figtree type and Lucide icons, and its values are the source for the Android tokens.

- On main the package is 0.7.23, unreleased. npm latest for the family is 0.7.22. It depends on lucide-react at runtime and needs React 19 or later as a peer ([package.json](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/package.json)).
- The README describes Neutral as muted and minimal. Body and heading use Figtree and code uses the system monospace font. Font files ship in the package with their licence ([README](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/README.md)).
- A theme is written in TypeScript with defineTheme and built to CSS custom properties with the Astryx CLI ([neutralTheme.ts](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts)).
- The colour ramps are the same greys in light and dark. Semantic tokens pick different stops per mode ([palette file](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralPalettes.generated.ts)).
- On coarse pointers narrower than the lg breakpoint, Neutral switches the type scale to base 16 and ratio 1.1736 ([neutralTheme.ts](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts)).
- Neutral overrides motion durations and defines radius, shadow and component overrides for button, badge, card, switch and progress bar ([neutralTheme.ts](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts)).
- The Neutral spec says it starts from Astryx core defaults and overrides selected values. It does not extend another published theme ([spec](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/neutral.spec.md)).
- The palette, accent, surface, body, muted, card, secondary text and error values below match the source file on main ([palette file](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralPalettes.generated.ts)).

Concerns:
- Values are CSS oriented: light-dark(), oklch shadows, rem sizes and a 14 px web base. Each needs a manual conversion to dp, sp and Compose shadows.
- Shadows use two stacked drops plus a 1 px inner ring in dark mode.
- The web base is 14 px and the touch base is 16 on coarse pointers below lg.

Assessment: Compose shadowElevation cannot reproduce the stacked shadows exactly. The tablet cashier UI should use the touch scale.

Assessment: the theme is small and readable, with a grey ramp, a few semantic roles and one typeface. Porting about 60 tokens to a Compose theme is feasible for one developer. Keep a dated note of the values used.

Alternatives: a Material 3 neutral colour scheme with Figtree. It is faster and the look drifts from Astryx.

### Token reference and format

What it is for: it defines the tokens (colour, spacing, size, radius, shadow, motion, type) that the Android theme mirrors.

- Token categories are Color, Data Visualization, Syntax, Spacing, Size, Border, Focus, Radius, Shadow, Duration, Easing, Font Family, Font Size, Font Weight and Type Scale. The page describes web use only ([tokens](https://astryx.atmeta.com/docs/tokens)).
- The core spacing scale runs in rem steps from 0 to 3 rem, with step 4 at 1 rem. Control heights are sm 28, md 32 and lg 36 px. The focus ring is 2 px with a 3 px offset ([tokens](https://astryx.atmeta.com/docs/tokens)).
- The page lists no JSON, DTCG, Android or Compose export ([tokens](https://astryx.atmeta.com/docs/tokens)).

Concerns:
- Converting to Kotlin means a small script or typing the values by hand.

Assessment: a hand-written Kotlin file is cheaper than a generator for this token set. Add a one-off script only if the tokens keep changing.

Alternatives: Style Dictionary with a hand-made tokens.json. It pays off only if the web back office needs the same tokens.

### Style Dictionary

What it is for: an optional generator that turns a tokens.json into Kotlin Compose objects and Android resource XML.

- npm latest is 5.8.0. A 5.0.0-rc.2 tag also exists ([npm dist-tags](https://registry.npmjs.org/-/package/style-dictionary/dist-tags)).
- Predefined formats include compose/object, which writes a Kotlin object of vals, plus android/colors, android/dimens and android/fontDimens ([formats](https://styledictionary.com/reference/hooks/formats/predefined/)).
- Predefined transform groups exist for compose and android ([transform groups](https://styledictionary.com/reference/hooks/transform-groups/predefined/)).
- The release notes from 5.7.0 to 5.8.0 do not mention removing the Android or Compose formats ([releases](https://github.com/style-dictionary/style-dictionary/releases)).

Concerns:
- Astryx publishes no JSON tokens, so the tokens.json would be hand-made. The Node toolchain is an extra build dependency for an Android project.

Assessment: not needed for about 60 stable tokens.

Alternatives: a hand-written Tokens.kt.

### Figtree typeface

What it is for: the body and heading font of Neutral. It must be bundled into the Android app.

- Figtree is under the SIL Open Font License 1.1, copyright 2022 The Figtree Project Authors. The licence allows bundling and embedding with software. The font cannot be sold alone ([OFL](https://raw.githubusercontent.com/erikdkennedy/figtree/master/OFL.txt)).
- Compose supports bundled fonts in res/font. Variable fonts work only on Android O and above and not through downloadable fonts ([Compose fonts](https://developer.android.com/develop/ui/compose/text/fonts)).
- Compose downloadable fonts use the Google Play services provider and only Google Fonts. Custom providers are not supported. A fallback chain can end in a bundled R.font file ([Compose fonts](https://developer.android.com/develop/ui/compose/text/fonts)).
- The Google Fonts provider needs Google Play services 11 or higher on the device ([downloadable fonts](https://developer.android.com/develop/ui/views/text-and-emoji/downloadable-fonts)).
- Google Fonts takes months to make new fonts available through the Android downloadable API ([Compose fonts](https://developer.android.com/develop/ui/compose/text/fonts)).

Concerns:
- Offline-first use on POS devices that may lack Play services means a downloadable font is not dependable.
- Variable fonts are not available through downloads, so the app bundles static weights (400, 500, 600, 700) or the variable file.

Assessment: bundle Figtree in res/font and keep the OFL text in the app's open-source notices.

Alternatives: Roboto, the system default. It costs no size and loses the Neutral look.

### Lucide icons and Compose ports

What it is for: the Neutral icon set, needed as vector drawables or ImageVectors.

- Lucide is ISC licensed, with Feather-derived icons under MIT. Both permit use, copy, modification and distribution ([licence](https://raw.githubusercontent.com/lucide-icons/lucide/main/LICENSE)).
- npm lucide-static latest is 1.89.0, so the upstream set is active ([npm dist-tags](https://registry.npmjs.org/-/package/lucide-static/dist-tags)).
- The Composables icons-lucide port offers 1,695 Lucide icons as ImageVector, Android Vector Drawable XML and SVG under ISC ([Composables](https://composables.com/icons/icon-libraries/lucide.md)).
- Maven Central icons-lucide-cmp has one version, 2.2.1, last updated 2025-12-18 ([metadata](https://repo1.maven.org/maven2/com/composables/icons-lucide-cmp/maven-metadata.xml)).
- Maven Central icons-lucide (Android) has versions 0.0.1, 1.0.0 and 1.1.0, last updated 2024-12-18 ([metadata](https://repo1.maven.org/maven2/com/composables/icons-lucide/maven-metadata.xml)).
- The official Lucide static package page lists no Android, Compose or Kotlin package ([Lucide](https://lucide.dev/guide/packages/lucide-static)).
- Meta's native README maps Android icons to Material Symbols ([README](https://raw.githubusercontent.com/meta/astryx/main/packages/native/README.md)).

Concerns:
- The Compose ports are community packages with no release for about a year.
- Meta's Android look may not use Lucide.

Assessment: the whole library adds many icons to the APK unless the build minifies it.

Assessment: export only the 40 to 60 Lucide SVGs the apps use into vector drawables. The ISC licence allows it and the app avoids a stale port.

Alternatives: Material Symbols as vector drawables. Composables icons-lucide-cmp 2.2.1 gives ready ImageVectors and is stale.

### Astryx Figma library

What it is for: the design source for screens and components, used by the designer and the Android developer for specs.

- A Figma community file called Astryx Library (Community) is described as the Meta-created listing. Several unofficial community kits also exist ([Figma community](https://www.figma.com/community/file/1659998707120781098/astryx-library-community)).
- Figma returned HTTP 403 when the file was fetched, so its publisher, licence and version could not be opened. The Astryx home page and getting-started page do not link to Figma ([home](https://astryx.atmeta.com/)).
- The Figma Variables REST API needs a Full seat in an Enterprise organisation ([Figma API](https://developers.figma.com/docs/rest-api/variables/)).

Concerns:
- It is unknown whether the library matches 0.7.22. Token export through the REST API needs Enterprise.

Assessment: use the Figma file as a visual reference only. The TypeScript source and the token page are the truth. Do not plan on automatic Figma to Compose export.

Alternatives: read the tokens from neutralTheme.ts, which is public.

### Compose design system pattern and Material 3

What it is for: the pattern for the Astryx-Neutral design system module, and the component base it may wrap.

- Google lists three approaches: extend MaterialTheme, replace one or more Material systems (ColorScheme, Typography, Shapes), or build a fully custom system ([custom design systems](https://developer.android.com/develop/ui/compose/designsystems/custom)).
- A fully custom theme uses @Immutable classes, CompositionLocals made with staticCompositionLocalOf, a theme function with CompositionLocalProvider and a theme object with @Composable getters ([anatomy](https://developer.android.com/develop/ui/compose/designsystems/anatomy)).
- Without MaterialTheme, Material components lose ripple (LocalIndication), text selection colours and defaults. Google advises wrapping them in your own composables ([custom design systems](https://developer.android.com/develop/ui/compose/designsystems/custom)).
- M3 ripple is configured with LocalRippleConfiguration. LocalRippleThemeConfiguration exists since material3 1.5.0-beta01 ([custom design systems](https://developer.android.com/develop/ui/compose/designsystems/custom)).
- M3 typography has 15 default styles. The Typography class has no defaultFontFamily, so the font family is set on each TextStyle ([Material 3 docs](https://developer.android.com/develop/ui/compose/designsystems/material3)).
- Material 3 stable is 1.5.0, released 18 November 2026. The latest alpha is 1.6.0-alpha02 from 2 December 2026, with no beta or RC ([release page](https://developer.android.com/jetpack/androidx/releases/compose-material3)). Maven metadata agrees ([Google Maven](https://dl.google.com/android/maven2/androidx/compose/material3/material3/maven-metadata.xml)).
- The Compose groups ui, foundation, runtime and animation have stable 1.13.1 and alpha 1.14.0-alpha02 from 2 December 2026. Compose Material 2 is marked deprecated ([Compose releases](https://developer.android.com/jetpack/androidx/releases/compose)).
- Compose BOM 2026.12.00 is the newest entry on the mapping page. The page shows no date ([BOM mapping](https://developer.android.com/develop/ui/compose/bom/bom-mapping)).

Concerns:
- A fully custom system means writing buttons, text fields, switches, dialogs and sheets from foundation primitives. That is heavy for one developer.
- Wrapping Material components keeps the work small. Assessment: Material defaults such as state layers, ripple and minimum touch targets can leak into the Astryx styling.
- Some M3 APIs are experimental and need the ExperimentalMaterial3Api opt-in.

Assessment: for one developer the best trade is a thin theme object with CompositionLocal tokens, plus wrapped Material 3 components that use Astryx colours, shapes and Figtree. Build custom components only where Astryx differs, such as segmented control, badge and card. Pin the BOM and avoid alpha lines.

Alternatives: Compose Unstyled or foundation-only components. They are named here as an option and were not researched.

### Compose Styles API

What it is for: a new Google API for styling composables, a possible future basis for token-driven design systems.

- It was introduced as experimental in foundation 1.11.0-alpha06 on 25 February 2026 and is described as under active development ([release notes](https://developer.android.com/jetpack/androidx/releases/compose-foundation)).
- In 1.14.0-alpha01 on 18 November 2026 the styleable() API was deprecated and replaced by a styleResolver based API ([release notes](https://developer.android.com/jetpack/androidx/releases/compose-foundation)).

Concerns:
- Assessment: the API changed its main modifier design within nine months of its introduction, so it is not safe for a production design system yet.

Assessment: do not use it in the first release. Stay with CompositionLocal tokens.

Alternatives: the CompositionLocal theme object, a documented and stable pattern.

### Screenshot testing for the design system

What it is for: golden image tests of components and tokens in CI, on the JVM with no emulator.

- Google's standalone com.android.compose.screenshot plugin (0.0.1-alpha16) is no longer maintained ([Google](https://developer.android.com/studio/preview/compose-screenshot-testing)).
- Google's recommended route is AGP test suites. It is marked experimental and needs AGP 9.5.0-alpha03 or higher and engine 0.0.1-alpha16 or higher, with experimental gradle properties ([test suites](https://developer.android.com/studio/preview/compose-screenshot-testing-with-testsuites)).
- The older plugin needs AGP 8.5.0 or higher, Kotlin 1.9.20 or higher and JDK 17, and uses an experimental flag ([Google](https://developer.android.com/studio/preview/compose-screenshot-testing)).
- AGP 9.5.3 is the latest stable and the release notes show no date. 9.6.0-alpha08 is the newest overall. AGP 9.5 needs Gradle 9.6.0 at minimum ([AGP releases](https://developer.android.com/build/releases/gradle-plugin)).
- Roborazzi 1.81.0 was released on 2026-12-02. The previous releases were 1.80.0 on 30 November and 1.79.0 on 12 November ([Maven](https://repo1.maven.org/maven2/io/github/takahirom/roborazzi/roborazzi/maven-metadata.xml)). GitHub shows the same version and date ([GitHub](https://api.github.com/repos/takahirom/roborazzi/releases?per_page=5)).
- Roborazzi release notes show active Compose Preview support and robolectric-daemon support ([releases](https://github.com/takahirom/roborazzi/releases)).
- Paparazzi's newest stable is 1.3.5, with files dated 2024-11-07. The latest overall is 2.0.0-alpha05, last updated 2026-09-28 ([Maven](https://repo1.maven.org/maven2/app/cash/paparazzi/paparazzi/maven-metadata.xml), [1.3.5 files](https://repo1.maven.org/maven2/app/cash/paparazzi/paparazzi/1.3.5/)).
- Paparazzi 2.0.0-alpha05.1 lists Android Gradle Plugin 9.0.0 support ([releases](https://github.com/cashapp/paparazzi/releases)).
- Showkase 1.0.5 was last updated on 2025-08-04, and its GitHub Releases section is empty ([Maven](https://repo1.maven.org/maven2/com/airbnb/android/showkase/maven-metadata.xml)).
- The Showkase README badge cites compatibility with Compose 1.6.7. It uses kapt by default and states no maintenance policy ([README](https://github.com/airbnb/Showkase)).

Concerns:
- Google's tool is alpha and its recommended route needs AGP 9.5.0-alpha03 or higher, a floor that stable AGP 9.5.3 already meets. The route itself stays experimental.
- Roborazzi depends on Robolectric rendering, which can differ slightly from a real device.
- Paparazzi's stable line is over a year old and new work is in a 2.0 alpha.
- Showkase has had no release for 16 months, and its Compose compatibility badge is far behind Compose 1.13.

Assessment: Roborazzi is the best maintained option and fits token and component regression tests in CI. Google's tool is too unstable to be the only gate for a POS app. Showkase is a risky dependency.

Alternatives: Paparazzi, which uses layoutlib without Robolectric. Android Studio previews with a dedicated gallery screen, which add no third-party dependency.

### WebView and browser support

What it is for: it matters only if Astryx web UI runs inside an Android WebView. This option is closed by the 11 December 2026 decision to write the apps in Kotlin with Jetpack Compose.

- Astryx tier 1 is Chrome 125 or higher and tier 2 is Chrome 114 or higher. The page never mentions WebView ([browser support](https://astryx.atmeta.com/docs/browser-support)).
- A POS vendor guide says the usable system WebView depends on the OS version and that updating it needs a system-signed build ([guide](https://smartpossdk.gitbook.io/cloudpossdk/faq/firmware/update-pos-webview)).

Assessment: not a blocker for a native Kotlin build. Keep any web content out of the cashier path.

### Community ports of Astryx

What it is for: any ready-made Compose or Kotlin version of Astryx.

- No Compose or Kotlin port exists. The only port is the unofficial Flutter package astryx_ui ([pub.dev](https://pub.dev/packages/astryx_ui)). Flutter is closed by the decision to use Kotlin with Jetpack Compose.

Assessment: no usable port exists for Kotlin. The Android developer builds the Compose layer.

## Theme tokens read

Values come from the main branch of the Astryx repository, version 0.7.23 and unreleased, unless the Source column points to the token page, which shows core defaults. Neutral sets no spacing scale of its own. Only the palette, accent, surface, body, muted, card, secondary text and error rows were checked against the source file. The other rows still need that check.

| Token | Light | Dark | Source |
|---|---|---|---|
| palette.neutral stops 0, 5, 10, 15, 20, 25, 30 | #000000, #111111, #1b1b1b, #262626, #303030, #3b3b3b, #474747 | same | [palette file](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralPalettes.generated.ts) |
| palette.neutral stops 35, 40, 45, 50, 55, 60, 65 | #525252, #5e5e5e, #6a6a6a, #777777, #848484, #919191, #9e9e9e | same | [palette file](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralPalettes.generated.ts) |
| palette.neutral stops 70, 75, 80, 85, 90, 95, 100 | #ababab, #b9b9b9, #c6c6c6, #d4d4d4, #e2e2e2, #f1f1f1, #ffffff | same | [palette file](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralPalettes.generated.ts) |
| --color-accent | neutral[10] = #1b1b1b | neutral[95] = #f1f1f1 | [neutralTheme.ts](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts) |
| --color-accent-muted (selected fill) | neutral[85] = #d4d4d4 | neutral[30] = #474747 | [neutralTheme.ts](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts) |
| --color-background-surface | neutral[100] = #ffffff | neutral[15] = #262626 | [neutralTheme.ts](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts) |
| --color-background-body and --color-background-muted | neutral[95] = #f1f1f1 | neutral[10] = #1b1b1b | [neutralTheme.ts](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts) |
| --color-background-card and --color-background-popover | neutral[100] = #ffffff | neutral[10] = #1b1b1b | [neutralTheme.ts](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts) |
| --color-text-primary | neutral[0] = #000000 | neutral[100] = #ffffff | [neutralTheme.ts](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts) |
| --color-text-secondary | neutral[30] = #474747 | neutral[65] = #9e9e9e | [neutralTheme.ts](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts) |
| --color-text-disabled | neutral[60] = #919191 | neutral[35] = #525252 | [neutralTheme.ts](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts) |
| --color-border (default) | black at alpha 0x14 (about 8%) | white at alpha 0x1A (about 10%) | [neutralTheme.ts](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts) |
| --color-border-emphasized | neutral[85] = #d4d4d4 | neutral[35] = #525252 | [neutralTheme.ts](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts) |
| --color-border-control | neutral[55] = #848484 | neutral[50] = #777777 | [neutralTheme.ts](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts) |
| --color-info | #0074e2 | #6d9cfe | [neutralTheme.ts](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts) |
| --color-success | #198100 | #64af4c | [neutralTheme.ts](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts) |
| --color-warning | #ffce2f | same | [neutralTheme.ts](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts) |
| --color-error | #c9303a | #ff705d | [neutralTheme.ts](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts) |
| font.body and font.heading | Figtree, then -apple-system, BlinkMacSystemFont, Segoe UI, Roboto, Helvetica, Arial, sans-serif. Heading levels 3 and 4 are bold | same | [neutralTheme.ts](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts) |
| font.code | ui-monospace, then SF Mono, Monaco, Consolas, Liberation Mono, Courier New, monospace | same | [neutralTheme.ts](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts) |
| Type scale (Neutral) base and ratio | base 14, ratio 1.2. On coarse pointer below lg: base 16, ratio 1.1736 | same | [neutralTheme.ts](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts) |
| Font size steps (core default, rem) | 4xs 0.375, 3xs 0.4375, 2xs 0.5, xs 0.625, sm 0.75, base 0.875, lg 1.0625, xl 1.25, 2xl 1.5, 3xl 1.8125, 4xl 2.1875, 5xl 2.625 | same | [tokens](https://astryx.atmeta.com/docs/tokens) |
| Font weights (core default) | normal 400, medium 500, semibold 600, bold 700 | same | [tokens](https://astryx.atmeta.com/docs/tokens) |
| Type roles (core default, rem) | H1 1.5, H2 1.25, H3 1.0625, H4 0.875, H5 0.75, H6 0.625 (semibold). Display 1, 2, 3 at 2.625, 2.1875, 1.8125. Body and Label 0.875 (weights 400 and 500). Supporting 0.75 | same | [tokens](https://astryx.atmeta.com/docs/tokens) |
| Radius (Neutral override) | none 0px, inner 0.375rem, element 0.625rem, container 0.75rem, page 1.75rem, chat 28px, full 9999px | same | [neutralTheme.ts](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts) |
| Radius (core default, for comparison) | none 0, inner 8px, element 12px, container 16px, chat 28px, page 32px, full 9999px | same | [tokens](https://astryx.atmeta.com/docs/tokens) |
| Spacing (core default, rem) | steps 0, 0-5, 1, 1-5, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12 map to 0, 0.125, 0.25, 0.375, 0.5, 0.75, 1, 1.25, 1.5, 1.75, 2, 2.25, 2.5, 2.75, 3 | same | [tokens](https://astryx.atmeta.com/docs/tokens) |
| Control sizes and focus (core default) | heights sm 28, md 32, lg 36 px. Border width 1px. Focus ring 2px solid --color-accent with 3px offset | same | [tokens](https://astryx.atmeta.com/docs/tokens) |
| --shadow-low | 0 2px 4px black 5%, 0 4px 8px black 10% | 0 2px 4px black 25%, 0 4px 8px black 40%, inset 1px ring white 8% | [neutralTheme.ts](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts) |
| --shadow-med | 0 2px 4px black 5%, 0 4px 12px black 10% | 0 2px 4px black 35%, 0 4px 12px black 50%, inset 1px ring white 12% | [neutralTheme.ts](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts) |
| --shadow-high | 0 4px 6px black 10%, 0 12px 24px black 15% | 0 4px 6px black 50%, 0 12px 24px black 70%, inset 1px ring white 15% | [neutralTheme.ts](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts) |
| Motion durations (Neutral override, ms) | fast 125, medium 300, slow 700, ratio 0.75. Neutral defines no easing | same | [neutralTheme.ts](https://raw.githubusercontent.com/meta/astryx/main/packages/themes/neutral/src/neutralTheme.ts) |
| Motion durations and easing (core default) | fast 130, 175, 230 ms. Medium 310, 410, 550 ms. Slow 730, 975, 1300 ms. Exit 175 ms. Easing standard, entrance and move cubic-bezier(0.24, 1, 0.4, 1). Exit cubic-bezier(0.3, 0, 0.6, 0.6) | same | [tokens](https://astryx.atmeta.com/docs/tokens) |
| Android adaptation (draft, unmerged PR) | element sizes 32, 40, 48. Type roles body 16/24, headings 28/24/22, label 14/20. Display roles keep touch values 42/52, 36/44, 30/44 | same | [PR 14615](https://github.com/meta/astryx/pull/14615) |

## Changed since the earlier project research

- The earlier research said the Astryx documentation pages read on 11 December 2026 name no native Android support. That holds for the site pages ([home](https://astryx.atmeta.com/)). It is incomplete for the repository. The packages/native folder is a private, canary-only experiment that names Android, Kotlin and Jetpack Compose. It says the Android bindings are not built yet and that nothing is supported for production ([README](https://raw.githubusercontent.com/meta/astryx/main/packages/native/README.md)). Draft pull requests propose Android rules. Meta has an unreleased Android design experiment, not a supported Android product.
- The earlier research said the Astryx packages are at version 0.7.22 or 0.7.23. Stable on npm and GitHub is 0.7.22. Version 0.7.23 exists as a canary build and in the main branch package.json only ([npm dist-tags](https://registry.npmjs.org/-/package/@astryxdesign/core/dist-tags)).
- The earlier research said none of the 14 pages read mentions React Native, Kotlin, Compose or native Android. The site pages do not. The repository's native package and draft pull requests do name them ([PR 14179](https://github.com/meta/astryx/pull/14179)). The changelog mentions Android browsers only.
- The earlier research said a Figma community library exists. A community file listed as Meta-created and several unofficial kits appear in search, but the file could not be opened and the Astryx site does not link to it ([Figma community](https://www.figma.com/community/file/1659998707120781098/astryx-library-community)).

## Not established

- Whether the Astryx Figma community file is official, who published it, under which licence and at which version. Figma returned HTTP 403.
- Whether the Figma library matches Astryx 0.7.22.
- The system WebView version and update method on Sunmi or iMin devices (V2s, Swan, Falcon). No such page was found. The Chrome 139 floor for Android 10 comes from a news report ([9to5Google](https://9to5google.com/2025/06/26/google-chrome-android-versions-no-longer-supported-2025/)) and no primary page on WebView's minimum Android version was opened. This matters little now that WebView is closed by the owner's decision.
- The full chromatic colour ramps (red to pink) of Neutral and the component overrides for button, badge, card and switch.
- Whether these token rows match the source file: border, border-emphasized, border-control, info, success, warning, text-primary, text-disabled, accent-muted, shadows, radius, motion and the type scale. Only the palette, accent, surface, body, muted, card, secondary text and error rows were checked.
- Neutral's icon registry (which Lucide icons it registers) and its fonts folder (which Figtree files ship).
- Whether the Neutral values on the 0.7.22 tag equal the values read on main.
- The date of Showkase's last commit.
- The release date of the Compose Preview Screenshot Testing plugin. Its Maven metadata returned 404.
- The release dates of Compose BOM 2026.12.00 and AGP 9.5.3, and the release date of Compose foundation and ui 1.13.1.
- The year of Style Dictionary 5.8.0. The releases page shows 3 November without a year.
- Whether Meta will publish an Android (Kotlin or Compose) Astryx package, and when. PRs 14615 and 14685 are open drafts and could change.
- Whether the Lucide Compose ports cover the icons Neutral actually uses.
- Whether Figtree is available through the Google Fonts downloadable provider. The Google Fonts licence page returned no content.
- Which Compose BOM maps to Material 3 1.5.0. The mapping page lists 2026.12.00 as the newest entry without a date or stable status.
- Whether the Compose foundation release notes say later that the Styles API is stable.
- Whether the changelog has more announced breaking changes than the ones listed above.
