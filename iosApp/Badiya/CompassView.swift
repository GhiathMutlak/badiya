import SwiftUI
import BadiyaKit

struct CompassView: View {
    @EnvironmentObject var model: AppModel

    var body: some View {
        ScrollView {
            VStack(spacing: 0) {
                HStack {
                    ScreenTitle(title: L("tab_compass"))
                    Spacer()
                    GpsChip(quality: model.quality, accuracy: model.location?.accuracy)
                    NavigationLink(value: Route.settings) {
                        Image(systemName: "gearshape").foregroundStyle(Palette.ashLight).frame(width: 44, height: 44)
                    }.accessibilityLabel(L("settings"))
                }
                .padding(.horizontal, 20).frame(height: 64)

                if let t = model.today {
                    HStack(alignment: .bottom) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("\(t.weekday) \(t.hijriShort)").font(Typeface.name).foregroundStyle(Palette.star)
                            Text(t.gregorian).font(Typeface.label).foregroundStyle(Palette.ash)
                        }
                        Spacer()
                        VStack(alignment: .trailing, spacing: 2) {
                            Text(L("tali")).font(Typeface.label)
                            Text(t.tali.name).font(Typeface.name)
                        }.foregroundStyle(Palette.sand)
                    }.padding(.horizontal, 20)
                }

                CompassDial(heading: model.heading.available ? model.heading.degrees : nil,
                            qibla: model.location.map { sdk.bearingBetween(aLat: $0.lat, aLon: $0.lon, bLat: 21.422487, bLon: 39.826206) },
                            taliIndex: Int(model.today?.taliIndex ?? 0))
                    .frame(width: 300, height: 300).padding(.top, 8)

                if let t = model.today { PrayerCard(today: t, now: model.now).padding(.horizontal, 16).padding(.top, 12) }

                if let s = model.today?.season {
                    VStack(spacing: 6) {
                        HStack {
                            Text(s.name).font(Typeface.body).foregroundStyle(Palette.star)
                            Spacer()
                            Text(L("day_x_of_y", ltr("\(s.day)"), ltr("\(s.length)"))).font(Typeface.body).foregroundStyle(Palette.ash)
                        }
                        ProgressLine(value: s.progress)
                    }.padding(.horizontal, 20).padding(.top, 12)
                }

                Divider().overlay(Palette.hairline).padding(.horizontal, 16).padding(.top, 14)
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(ltr(model.location?.coordinates ?? "—")).font(Typeface.readex(17, .medium)).foregroundStyle(Palette.star)
                        if let alt = model.location?.altitude { Text(L("altitude_m", ltr(alt))).font(Typeface.caption).foregroundStyle(Palette.ash) }
                    }
                    Spacer()
                    if let loc = model.location {
                        Button { UIPasteboard.general.string = loc.coordinates } label: {
                            Image(systemName: "doc.on.doc").frame(width: 44, height: 44)
                        }.accessibilityLabel(L("copy_coordinates"))
                        ShareLink(item: L("share_location_text", loc.coordinates, "https://maps.apple.com/?ll=\(loc.lat),\(loc.lon)")) {
                            Image(systemName: "square.and.arrow.up").frame(width: 44, height: 44)
                        }.accessibilityLabel(L("share_location"))
                    }
                }
                .foregroundStyle(Palette.ashLight).padding(.horizontal, 20).padding(.vertical, 6)

                HStack(spacing: 10) {
                    if let loc = model.location {
                        NavigationLink(value: Route.newPlace(lat: loc.lat, lon: loc.lon)) {
                            Label(L("save_this_location"), systemImage: "mappin.and.ellipse")
                        }.buttonStyle(BigButtonStyle(kind: .record)).layoutPriority(1)
                    }
                    NavigationLink(value: Route.car) { Label(L("my_car"), systemImage: "car") }
                        .buttonStyle(BigButtonStyle(kind: .outline))
                }
                .padding(.horizontal, 16).padding(.vertical, 8)
            }
        }
        .background(Palette.night)
        .toolbar(.hidden, for: .navigationBar)
        .badiyaDestinations()
    }
}

struct PrayerCard: View {
    let today: TodayUi
    let now: Date

    var body: some View {
        Card {
            VStack(spacing: 12) {
                HStack(alignment: .lastTextBaseline) {
                    if let next = today.nextPrayerName {
                        Text(L("prayer_in", next)).font(Typeface.body).foregroundStyle(Palette.star)
                        Spacer()
                        let left = max(0, Int(today.nextPrayerAt) - Int(now.timeIntervalSince1970))
                        Text(ltr(String(format: "%d:%02d:%02d", left / 3600, left % 3600 / 60, left % 60)))
                            .font(Typeface.number).foregroundStyle(Palette.sand).monospacedDigit()
                    } else {
                        Text(L("prayers_done_today")).font(Typeface.body).foregroundStyle(Palette.star)
                        Spacer()
                    }
                }
                ZStack(alignment: .top) {
                    ProgressLine(value: today.dayProgress, track: Palette.track, height: 2).padding(.horizontal, 6).padding(.top, 4)
                    HStack {
                        ForEach(Array(today.prayers.enumerated()), id: \.offset) { i, p in
                            VStack(spacing: 4) {
                                Circle()
                                    .fill(p.isNext ? Palette.night : (p.isPast ? Palette.sand : Palette.track))
                                    .overlay(Circle().stroke(p.isNext ? Palette.sand : .clear, lineWidth: 2))
                                    .frame(width: 10, height: 10)
                                Text(p.name).font(Typeface.readex(11, p.isNext ? .semibold : .regular))
                                Text(ltr(p.time)).font(Typeface.readex(11, p.isNext ? .semibold : .regular))
                            }
                            .foregroundStyle(p.isNext ? Palette.star : Palette.ash)
                            if i < today.prayers.count - 1 { Spacer(minLength: 0) }
                        }
                    }
                }
            }
        }
    }
}

/// The 28 anwa' ring with today's tali' lit under the pointer, around a card that turns with the phone.
struct CompassDial: View {
    let heading: Double?
    let qibla: Double?
    let taliIndex: Int

    var body: some View {
        Canvas { ctx, size in
            let u = min(size.width, size.height) / 300
            let c = CGPoint(x: size.width / 2, y: size.height / 2)
            let seg = 360.0 / 28
            for i in 0..<28 {
                let start = -90 - seg / 2 + Double(i - taliIndex) * seg + 0.6
                var p = Path()
                p.addArc(center: c, radius: 140 * u, startAngle: .degrees(start), endAngle: .degrees(start + seg - 1.2), clockwise: false)
                ctx.stroke(p, with: .color(i == taliIndex ? Palette.sand : Palette.hairline), lineWidth: 14 * u)
            }
            var pointer = Path()
            pointer.move(to: CGPoint(x: c.x, y: 18 * u)); pointer.addLine(to: CGPoint(x: c.x - 7 * u, y: 31 * u)); pointer.addLine(to: CGPoint(x: c.x + 7 * u, y: 31 * u))
            ctx.fill(pointer, with: .color(Palette.turquoise))
            ctx.fill(Path(ellipseIn: CGRect(x: c.x - 116 * u, y: c.y - 116 * u, width: 232 * u, height: 232 * u)), with: .color(Palette.night2))

            var card = ctx
            card.translateBy(x: c.x, y: c.y)
            card.rotate(by: .degrees(-(heading ?? 0)))
            for d in stride(from: 0, to: 360, by: 5) {
                let major = d % 30 == 0
                let a = Double(d - 90) * .pi / 180
                let r1 = (major ? 103 : 107) * u, r2 = 113 * u
                var t = Path()
                t.move(to: CGPoint(x: r1 * cos(a), y: r1 * sin(a))); t.addLine(to: CGPoint(x: r2 * cos(a), y: r2 * sin(a)))
                card.stroke(t, with: .color(major ? Palette.ash : Palette.outline), lineWidth: (major ? 2 : 1.2) * u)
            }
            let letters = [(0, L("letter_n")), (90, L("letter_e")), (180, L("letter_s")), (270, L("letter_w"))]
            for (deg, l) in letters {
                var lc = card
                lc.rotate(by: .degrees(Double(deg)))
                lc.draw(Text(l).font(Typeface.kufi((deg == 0 ? 20 : 17) * u, deg == 0 ? .bold : .semibold))
                    .foregroundColor(deg == 0 ? Palette.saduLight : Palette.ashLight), at: CGPoint(x: 0, y: -88 * u))
            }
            if let qibla {
                var q = card
                q.rotate(by: .degrees(qibla))
                q.fill(Path(CGRect(x: -9 * u, y: -95 * u, width: 18 * u, height: 18 * u)), with: .color(Palette.star))
                q.fill(Path(CGRect(x: -9 * u, y: -90 * u, width: 18 * u, height: 3 * u)), with: .color(Palette.sand))
            }
            ctx.fill(Path(ellipseIn: CGRect(x: c.x - 62 * u, y: c.y - 62 * u, width: 124 * u, height: 124 * u)), with: .color(Palette.night))
            let text = heading.map { "\(Int($0.rounded()) % 360)°" } ?? "—"
            ctx.draw(Text(text).font(Typeface.readex(40 * u, .semibold)).foregroundColor(Palette.star), at: CGPoint(x: c.x, y: c.y - 8 * u))
            if let heading {
                ctx.draw(Text(sdk.cardinalOf(bearing: heading)).font(Typeface.readex(14 * u)).foregroundColor(Palette.ash), at: CGPoint(x: c.x, y: c.y + 24 * u))
            }
        }
        .environment(\.layoutDirection, .leftToRight)
        .accessibilityElement()
        .accessibilityLabel(L("compass_description", heading.map { "\(Int($0))°" } ?? "—", heading.map { sdk.cardinalOf(bearing: $0) } ?? ""))
    }
}
