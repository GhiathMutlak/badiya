# Market research

Collected 2026-12-02 to 2026-12-09 from store listings and public pages, not from using the apps. "Not mentioned" means a listing did not mention a feature, not that the feature is missing. Prices and figures change; check them again before relying on them.

## Starting point: the plan review

The original plan (solo developer, navigation scope, budget under $10,000, some trail testers) was sound on project management but missed five things:

1. **The market is crowded.** Desert Maps, Al-Khalawi, SAR and Al-Dalilah already cover most of a basic offline map + GPX + compass app.
2. **Market testing came too late** (week 15). Tester interviews are the cheapest test and should come first.
3. **Payments.** Syria is not a supported Google Play merchant location; Germany, Saudi Arabia and the UAE are. A legal route is needed before revenue (decision B2).
4. **Data was the weak point.** OSM is sparse in the dunes. Free sources that allow commercial use fill the gap: Sentinel-2 imagery (10 m), Copernicus DEM GLO-30 (contours), and club GPX tracks with written permission.
5. **Missing basics:** Arabic UI and search, trackback / back to the car, SMS coordinate sharing, coordinate formats, and recording with the screen off despite Samsung and Xiaomi battery savers.

Unit economics at $9.99 a year: about $8.50 after store fees, so about 980 yearly subscribers to recover $8,350, not counting the developer's time.

## Competitors

| | Desert Maps | Al-Khalawi (الخلاوي) | SAR (ترحال) | Al-Dalilah (الدليلة) |
|---|---|---|---|---|
| Android | Yes, 100,000+ installs | None found | Yes | Seems so |
| iOS | Yes | Yes | iPhone only | Yes |
| Price | $9.99 a year (3-day trial) | About $9.99 one-time (SAR 39.99) | $0.99 a month or $9.99 a year | $12.99–14.99 a year |
| App Store rating | 4.5 (488) | 3.9 (17) | Too few | 2.2 (6, "Plus" version) |
| Data | OSM, worldwide | 60,000+ own locations | Vector maps + preloaded places | Thousands of desert locations |
| Track recording and trackback | Yes | Yes, with stops and "my car" | Yes, continues with the screen locked | Yes |
| GPX/KML import and export | Yes | Not mentioned | Not mentioned | Not mentioned |
| Coordinate formats | Yes | The strongest: extracts coordinates from mixed text, fixes swapped ones | Google and Garmin | Not mentioned |
| Contours and elevation | Yes | No | No | No |
| Satellite imagery | Mentioned; unclear whether offline | No | No | No |
| Guidance | Roads, straight line, compass, CarPlay | Compass and points | Route with recalculation and voice | Compass |
| Group navigation without network | No | No | No | No |
| Track source and verification date | No | No | No | No |

Notes:
- **Desert Maps** is the benchmark: GPX/KML/KMZ, contours and profiles, CarPlay, speed cameras, reserve boundaries, Qibla, location sharing. Updated often. Weak on Arabic until recently.
- **Al-Khalawi** wins on local knowledge: rain over the last 84 days with distance to rain areas, a tawali' calendar with countdowns to Al-Wasm and Suhail, the best coordinate converter. Small reach (about 1,000 downloads), iOS only.
- **SAR** is closest to what Badiya builds: bilingual, Arabic search, screen-locked recording and voice guidance. New, few ratings.
- **Al-Dalilah** is the weakest; reviews report it stopped opening after an update.

## The gap Badiya targets

1. **Verified tracks with a known source and date.** No competitor has them; they need club partnerships and are hard to copy.
2. **Offline satellite imagery** (Sentinel-2 packs), if testers confirm Desert Maps' imagery does not work offline.
3. **Seasonal desert knowledge on Android and iOS** (rain, anwa', Suhail), which Al-Khalawi offers only on iOS.
4. Group navigation without a network: later, hard and short-range.

Positioning: verified tracks plus offline satellite imagery for one region, Android first, at about $10 a year or as one-time track packs.

## Questions for testers

1. Does Desert Maps' satellite layer work without internet?
2. Have you been caught out by a track on a map that was old or impassable?
3. Would you pay for tracks verified by a club you know?
4. What app do you use today, and where does it let you down?

If the answer to 1 is yes and to 2 is no, the gap is much smaller.

## Data sources for local place names

| Source | Gives | Cost | Catch |
|---|---|---|---|
| OpenStreetMap | Roads, tracks, wadis, wells, settlements with local Arabic names (`name`, `name:ar`) | Free (ODbL) | Patchy in the deep desert; attribution and share-alike for changes to OSM data |
| NGA GNS | Official names of wadis, dunes, wells and hills, with Arabic-script spellings | Free | Approximate coordinates ("for finding purposes") |
| GeoNames | Worldwide gazetteer, largely from GNS, with alternate names | Free (CC BY 4.0) | Same accuracy; attribution |
| GEOSA (Saudi survey authority) | 135,000+ official names; a national gazetteer in progress | Unknown; ask them | Unclear whether it can be licensed |
| Testers and partner clubs | Camps, real wells, local names in no database | Time | Needs a written agreement |

Avoid Google Maps or Places (no offline storage allowed), Overture places (mostly businesses), and copying competitors' databases. Desert Maps builds on OSM. Al-Khalawi does not say where its data comes from.

Costs: data $0, processing $0 (free tools), hosting a few dollars a month at most (now GitHub releases, $0). The real cost is merging sources and field-checking names.

## Monetization

| App | Model |
|---|---|
| Desert Maps | Free + Pro $9.99 a year, 3-day trial, 100,000+ installs |
| SAR | Free + $0.99 a month or $9.99 a year |
| Al-Dalilah | Free + $12.99 a year plus monthly plans |
| Al-Khalawi | Paid up front, SAR 39.99, about 1,000 downloads |

Recommendation (decision B1): free download, Pro subscription, no ads, no upfront price.
- Free forever: trackback, find my car, emergency card, basic go-to.
- Pro: all regions, satellite imagery, unlimited saved items, GPX export, offline routing, full rain and sky tools.
- Prices to start: $9.99 a year, $1.99 a month, lifetime $29.99–39.99 to test, a 7-day trial (open: B4).
- No charge during the beta; switch Pro on at public launch.
- Later: club-verified track packs, private track sets for guides, sponsored region packs.

## Budget notes from the review

- Map processing does not need $900: Planetiler and GDAL are free, and hosting is free on GitHub releases.
- $1,000 for GPS accessories is probably unnecessary.
- The original plan held two reserves (about a third of the budget).
- Travel from Syria to the Gulf was not budgeted. If travel is not possible, field tests must be run fully by remote testers.
- Time: the plan assumes 20–25 hours a week alongside other projects. Decide which project slows down.

## Go/No-Go conditions from the review

Continue past a 3–4 week, under-$300 test only if:
1. **Payments:** a legal route to receive store payments exists.
2. **Need:** at least 8 of 15 testers say their current app fails them on a specific problem Badiya can solve, and 5 say they would pay.
3. **Data:** a test-area pack combining Sentinel-2, DEM and licensed club tracks, opened on a real phone in airplane mode, is clearer than Desert Maps in the same area.
