# Design system

Both apps follow the Lumio Design System, the one visual style of every Lumio app. The owner decided this on 18 December 2026. It lives in Figma, and this page does not copy its values.

## Where things are

| What | Where |
|---|---|
| The library | [Lumio Design System](https://www.figma.com/design/1uZvrveIPF9qCKn9s6m3pY/Lumio-Design-System) in the Figma team Lumio |
| Principles, rules, how to use, writing | [Get Started](https://www.figma.com/design/1uZvrveIPF9qCKn9s6m3pY/Lumio-Design-System?node-id=7-2) |
| Color, typography, spacing, radius, elevation, icons | [Foundation](https://www.figma.com/design/1uZvrveIPF9qCKn9s6m3pY/Lumio-Design-System?node-id=7-3) |
| Components | [Actions](https://www.figma.com/design/1uZvrveIPF9qCKn9s6m3pY/Lumio-Design-System?node-id=7-4), [Inputs](https://www.figma.com/design/1uZvrveIPF9qCKn9s6m3pY/Lumio-Design-System?node-id=7-5), [Navigation](https://www.figma.com/design/1uZvrveIPF9qCKn9s6m3pY/Lumio-Design-System?node-id=7-6), [Feedback](https://www.figma.com/design/1uZvrveIPF9qCKn9s6m3pY/Lumio-Design-System?node-id=7-7), [Data display](https://www.figma.com/design/1uZvrveIPF9qCKn9s6m3pY/Lumio-Design-System?node-id=140-209), [Kasir](https://www.figma.com/design/1uZvrveIPF9qCKn9s6m3pY/Lumio-Design-System?node-id=7-8) |
| Screen layouts built from the components | [Patterns](https://www.figma.com/design/1uZvrveIPF9qCKn9s6m3pY/Lumio-Design-System?node-id=7-9) |
| App screens (cashier and owner) | The file "Android-Lumio" in the Figma team Lumio |
| Overview for the whole team | [UI/UX (LUM-A-31)](https://kerkom.youtrack.cloud/articles/LUM-A-31) |

The library is version 0.1 and work in progress. The screens of the owner app use its components. Those that only the cashier app needs have not been tested on a real screen yet, so their sizes and variants may still change.

## Decisions

The design owner runs the design system. Light mode and the UI language are recorded in [CLAUDE.md](../CLAUDE.md), the type scale and the icon set in [stack.md](stack.md), layer 4.

## Tokens

- The tokens are in [`LumioTokens.kt`](../core-designsystem/src/main/java/com/app/lumio/designsystem/LumioTokens.kt). The script [`build.py`](../core-designsystem/tokens/build.py) generates it from `figma-export.json` in the same folder, which holds the variables, text styles and effect styles of the Figma library.
- Never edit `LumioTokens.kt` by hand. The design owner changes the library first. Then change the same entries in `figma-export.json`, set `exported` to the date, and run the script from the repository root. It needs Python 3 and no packages:

  ```
  python core-designsystem/tokens/build.py
  ```

- The script also writes `core-designsystem/build/tokens/lumio-tokens.css`. It is not committed here. `lumio-web` takes it over unchanged as `src/styles/lumio-tokens.css`.
- Product code uses the semantic names (`LumioColors`).
- Every app wraps its content in [`LumioTheme`](../core-designsystem/src/main/java/com/app/lumio/designsystem/LumioTheme.kt). It gives every color, text and shape role of Material 3 a Lumio value. It also makes `textPrimary` the default content color. Product code still reads the tokens, never `MaterialTheme`.
- The names match Figma Dev Mode. The Android developer agreed on them on 23 December 2026 ([LUM-81](https://kerkom.youtrack.cloud/issue/LUM-81)).
- The font files are in `core-designsystem/src/main/res/font`. Their license is [PlusJakartaSans-OFL.txt](../licenses/PlusJakartaSans-OFL.txt).

## Components

- Components follow the library. Names and variant properties (`Variant`, `Size`, `State`) match Figma.
- A component is built when a real screen needs it.
- When a color, text style or component is missing, ask the design owner. It is designed in the library first, then built.
- The shared components of `core-designsystem` wrap Material 3 and look as the library draws them. Where Material 3 and Figma differ, Figma wins. Every color, size and text style comes from the Lumio tokens. The Android developer decided this on 24 December 2026.
- Screens use the Lumio component, never the Material one.

The implementation picks are in [stack.md](stack.md), layer 4.
