import SwiftUI
import BadiyaKit

struct CalendarView: View {
    @EnvironmentObject var model: AppModel

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                HStack {
                    ScreenTitle(title: L("tab_calendar"))
                    Spacer()
                    NavigationLink(value: Route.sky) { Image(systemName: "sparkles").foregroundStyle(Palette.sand).frame(width: 44, height: 44) }
                        .accessibilityLabel(L("sky_tonight"))
                }.frame(height: 64)
                if let t = model.today {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(t.weekday).font(Typeface.kufi(52, .bold))
                        Text(t.hijri).font(Typeface.kufi(20, .medium))
                        Text(t.gregorian).font(Typeface.body).foregroundStyle(Palette.ash)
                    }
                    SpanCard(title: L("tali"), span: t.tali, note: L("next_in_days", t.tali.nextName, ltr("\(t.tali.daysToNext)")))
                    SpanCard(title: L("season"), span: t.season, note: nil)
                    SpanCard(title: L("astronomical_season"), span: t.astronomical,
                             note: L("next_in_days", t.astronomical.nextName, ltr("\(t.astronomical.daysToNext)")))
                    Card {
                        VStack(alignment: .leading, spacing: 4) {
                            Text(t.moonPhase).font(Typeface.body)
                            Text(L("moon_details", t.moonMansion, ltr("\(t.moonIlluminationPct)"), ltr("\(t.daysToNewMoon)")))
                                .font(Typeface.label).foregroundStyle(Palette.ash)
                        }
                    }
                    HStack {
                        ForEach(Array(t.prayers.enumerated()), id: \.offset) { i, p in
                            VStack(spacing: 2) {
                                Text(p.name).font(Typeface.readex(11)).foregroundStyle(p.isNext ? Palette.sand : Palette.ash)
                                Text(ltr(p.time)).font(Typeface.readex(14)).foregroundStyle(p.isNext ? Palette.sand : Palette.star)
                            }
                            if i < t.prayers.count - 1 { Spacer(minLength: 0) }
                        }
                    }
                    Text(L("prayer_method_note")).font(Typeface.caption).foregroundStyle(Palette.ash)
                    Card {
                        VStack(alignment: .leading, spacing: 6) {
                            Text(L("durur")).font(Typeface.label).foregroundStyle(Palette.sand)
                            Text(L("durur_day", ltr("\(t.dururDay)"))).font(Typeface.name)
                            Text(L("durur_note")).font(Typeface.caption).foregroundStyle(Palette.ash)
                        }
                    }
                    Text(L("season_note")).font(Typeface.caption).foregroundStyle(Palette.ash)
                }
            }.padding(.horizontal, 16)
        }
        .background(Palette.night)
        .toolbar(.hidden, for: .navigationBar)
        .badiyaDestinations()
    }
}

struct SpanCard: View {
    let title: String
    let span: SpanUi
    let note: String?
    var body: some View {
        Card {
            VStack(alignment: .leading, spacing: 6) {
                HStack(alignment: .bottom) {
                    VStack(alignment: .leading) {
                        Text(title).font(Typeface.label).foregroundStyle(Palette.sand)
                        Text(span.name).font(Typeface.nameLarge)
                    }
                    Spacer()
                    Text(L("day_x_of_y", ltr("\(span.day)"), ltr("\(span.length)"))).font(Typeface.label).foregroundStyle(Palette.ash)
                }
                ProgressLine(value: span.progress)
                if let note { Text(note).font(Typeface.caption).foregroundStyle(Palette.ash) }
            }
        }
    }
}

struct RainView: View {
    @State private var period = 1
    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            ScreenTitle(title: L("tab_rain")).padding(.horizontal, 20).frame(height: 64)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    Chip(title: L("last_24h"), selected: period == 0) { period = 0 }
                    Chip(title: L("last_week"), selected: period == 1) { period = 1 }
                    Chip(title: L("last_84_days"), selected: period == 2) { period = 2 }
                }.padding(.horizontal, 16)
            }
            Card {
                VStack(alignment: .leading, spacing: 8) {
                    Text(L("rain_coming_title")).font(Typeface.name)
                    Text(L("rain_coming_body")).font(Typeface.body).foregroundStyle(Palette.ashLight)
                }
            }.padding(.horizontal, 16)
            Text(L("rain_disclaimer")).font(Typeface.caption).foregroundStyle(Palette.ash).padding(.horizontal, 20)
            Spacer()
        }
        .background(Palette.night)
        .toolbar(.hidden, for: .navigationBar)
    }
}

/// Bright stars in tonight's sky with Arabic names (SKY-06). Positions come from the shared almanac.
struct SkyView: View {
    @EnvironmentObject var model: AppModel
    var body: some View {
        let stars = sdk.visibleStars()
        let rotation = -(model.heading.available ? model.heading.degrees : 0)
        Canvas { ctx, size in
            let r = min(size.width, size.height) / 2, c = CGPoint(x: size.width / 2, y: size.height / 2)
            ctx.fill(Path(ellipseIn: CGRect(x: c.x - r, y: c.y - r, width: 2 * r, height: 2 * r)), with: .color(Palette.night))
            for alt in [30.0, 60.0] {
                let rr = r * (90 - alt) / 90
                ctx.stroke(Path(ellipseIn: CGRect(x: c.x - rr, y: c.y - rr, width: 2 * rr, height: 2 * rr)), with: .color(Palette.hairline))
            }
            for s in stars {
                let d = r * (90 - s.altitude) / 90
                let a = (s.azimuth + rotation - 90) * .pi / 180
                let p = CGPoint(x: c.x + d * cos(a), y: c.y + d * sin(a))
                let size = max(1.5, min(7.5, 6.5 - s.magnitude * 1.6))
                ctx.fill(Path(ellipseIn: CGRect(x: p.x - size, y: p.y - size, width: 2 * size, height: 2 * size)), with: .color(Palette.star))
                if s.magnitude < 1.0 || s.labelAlways {
                    ctx.draw(Text(s.name).font(Typeface.readex(11)).foregroundColor(Palette.ashLight), at: CGPoint(x: p.x, y: p.y + size + 9))
                }
            }
        }
        .environment(\.layoutDirection, .leftToRight)
        .aspectRatio(1, contentMode: .fit)
        .padding(12)
        .frame(maxHeight: .infinity)
        .background(Palette.sky)
        .navigationTitle(L("sky_tonight"))
        .accessibilityLabel(L("sky_description", stars.count))
    }
}
