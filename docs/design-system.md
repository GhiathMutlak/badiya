# Design system: "ليل البادية" (desert night), v2

Desert trips start in the afternoon and end under the stars, so the interface is dark by design and must still read in sunlight. Two colours do the work: **sadu** (red) for actions and recording, **turquoise** for anything that leads you to a target.

The approved design lives on the Claude Design canvas (https://claude.ai/artifact/NrBrMNFUgFmmbTV4Zqs1Tk, page "v2"). Copies of its screen files are in `docs/design/screens/`. They are HTML components: open them in a browser to read the markup and styles (fonts load from Google Fonts, and `support.js` belongs to the canvas, so rendering is approximate). Treat them as the visual reference; the tokens below are the rules.

Code: Android `androidApp/.../ui/theme/Theme.kt` (`Badiya` colours, `Type` scale) and `ui/components/`; iOS `iosApp/Badiya/Theme.swift` (`Palette`, `Typeface`, components).

## Colour

| Token | Arabic name | Hex | Use |
|---|---|---|---|
| Night | ليل | `#121B33` | Background |
| Night 2 | ليل ثانٍ | `#1C2744` | Panels, sheets, cards |
| Bar | | `#172039` | Bottom bar, unselected chips |
| Hairline | | `#25304F` | Dividers, ring segments |
| Track | | `#2C3958` | Progress tracks, inactive dots |
| Outline | | `#3A476A` | Outlined buttons and chips |
| Selected | | `#2A3656` | Selected chip |
| Star | نجم | `#EEF0F5` | Text |
| Ash | رماد | `#9AA3BA` | Secondary text |
| Ash light | | `#C9CEDC` | Tertiary emphasis, icons |
| Sadu | سدو | `#C4402A` | Actions, recording, danger (light `#F0A08F` for text on dark) |
| Turquoise | فيروز | `#4CC2B0` | Navigation, targets, strong GPS; text on it `#0E2A27` (light `#7FD8CA`) |
| Sand | رمل | `#D9C29A` | Time, seasons, anwa', weak GPS; text on it `#1A1408` |
| Map land | | `#1A2440` | Map background |
| Wadis | | `#24486A` | Wadis and water lines (labels `#7FA6C2`) |
| Tracks | | `#A8916A` | Dirt tracks, dashed (labels `#C9B48E`) |
| Sky | | `#0F1730` | Sky map background |

Recorded track: sadu. Route to the target: turquoise, dotted. The map and the UI share one night tone, so there is no white flash when the app opens in the dark.

## Type

- **Reem Kufi** for titles and names: screen title 28/36 bold, sheet title 26 bold, place name 20 semibold, large name 24, the day name on the calendar 52 bold.
- **Readex Pro** for UI and numbers: body 15/22 (16/24 large), label 13, caption 12, button 15 semibold, numbers 22 semibold, large numbers 34 semibold.
- Arabic needs generous line height (about 1.5–1.75) to stay readable while moving.
- Both are variable fonts bundled in the apps: `res/font/` on Android, `iosApp/Badiya/Fonts` on iOS.

## Fixed rules

1. No shadows on the dark ground; layers are separated by tone.
2. Corner radii by level: sheets 28 (iOS 22), panels 14 (iOS 12), chips fully round.
3. Numbers and coordinates always read left to right.
4. The compass, map and sky are never mirrored in Arabic.
5. Touch targets are at least 48 dp / 44 pt, and 56 for driving controls.
6. Direction is always a **rotated arrow plus an Arabic cardinal word** ("3.6 كم شمال شرقي"), never degrees alone.
7. Every date, tali' and season shows its place in its span: "اليوم 3 من 13", with a sand progress line.
8. GPS state is a chip with shape and word, not colour alone: filled dot "إشارة قوية ±4 m", hollow dot "إشارة ضعيفة", hollow sadu dot "لا إشارة".
9. Lists use dividers, not stacks of identical cards. No middle-dot meta strings, no all-caps, no emoji.
10. One bold element per screen. The signature is the compass ring whose outer band holds the 28 anwa', with today's tali' lit in sand under the pointer.

## Navigation

Five tabs: الخريطة (map), الأماكن (places), البوصلة (compass, the start screen), المطر (rain), التقويم (calendar). Android uses a Material 3 bar with a tinted pill; iOS uses a tab bar with tinted icons and labels.

## Screens

| Screen | On the approved canvas | Android | iOS |
|---|---|---|---|
| Compass | V2AndroidCompass, V2IosCompass | ✓ | ✓ |
| Map + place sheet | V2AndroidMap, V2IosMap | ✓ | ✓ |
| Places | V2AndroidPlaces, V2IosPlaces | ✓ | ✓ |
| Navigate (go-to) | V2AndroidNavigate | ✓ | ✓ |
| Recording | V2AndroidRecording | ✓ | ✓ |
| My car | V2AndroidCar | ✓ | ✓ |
| Rain | V2AndroidRain | ✓ (data in v1.1) | ✓ |
| Calendar | V2AndroidCalendar | ✓ | ✓ |
| Sky | V2AndroidSky | ✓ | ✓ (simple) |
| Coordinates | V2AndroidCoords | ✓ | ✓ |
| Tracks list and detail | **not designed**, built from the foundations | ✓ | ✓ |
| Place editor | **not designed** | ✓ | ✓ |
| Map packs | **not designed** | ✓ | ✓ |
| Settings | **not designed** | ✓ | ✓ |
| Onboarding | **not designed** | ✓ | ✓ |
| Emergency card, wildlife, attributions page | not designed, not built | | |

Current Android renders of every screen are on the `screenshots` branch (CI updates it on each push).

## Interaction details worth keeping

- Coordinates: when latitude and longitude look swapped, nothing is used until the user picks "use the corrected order" or "keep it as typed".
- The compass header shows the weekday, Hijri date and today's tali'. The prayer card counts down to the next prayer and shows the day's six times on a timeline.
- Navigation keeps a sand warning line: "a straight line, not a known route".
