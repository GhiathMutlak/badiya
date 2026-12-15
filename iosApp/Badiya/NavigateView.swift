import SwiftUI
import BadiyaKit
import CoreLocation

/// Straight-line go-to and trackback (NAV-01..05, TRK-06, TRK-07).
struct NavigateView: View {
    @EnvironmentObject var model: AppModel
    let target: (Double, Double)?
    let name: String
    let trackId: String?
    @State private var start: (Double, Double)?
    @State private var trackback: Trackback?
    @StateObject private var points = Live<[GeoPoint]>([])
    @StateObject private var map = MapModel()
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        let g: GuidanceUi? = target.flatMap { t in start.flatMap { s in sdk.guidance(lat: t.0, lon: t.1, startLat: s.0, startLon: s.1) } }
        let tb: TrackbackUi? = trackback.flatMap { sdk.trackbackUi(tb: $0) }
        let _ = model.now // refresh every second
        ZStack(alignment: .bottom) {
            if !map.style.isEmpty {
                BadiyaMapView(styleJSON: map.style, navLine: navLine(g, tb),
                              track: points.value.map { CLLocationCoordinate2D(latitude: $0.lat, longitude: $0.lon) }).ignoresSafeArea()
            }
            VStack {
                let off = tb?.offTrack == true
                let ink = off ? Color.white : Palette.turquoiseInk
                HStack(spacing: 14) {
                    if let deg = g?.arrowDeg ?? tb?.arrowDeg { DirectionArrow(degrees: deg, size: 44, color: ink) }
                    VStack(alignment: .leading, spacing: 4) {
                        Text(title(g, tb)).font(Typeface.readex(17, .semibold))
                        if trackId != nil { Text(L("trackback_hint")).font(Typeface.label) }
                        else if g != nil && g?.hasHeading == false { Text(L("hold_phone_flat")).font(Typeface.label) }
                    }
                    Spacer()
                }
                .foregroundStyle(ink).padding(16)
                .background(RoundedRectangle(cornerRadius: 20).fill(off ? Palette.sadu : Palette.turquoise))
                .padding(12)
                Spacer()
            }
            VStack(alignment: .leading, spacing: 12) {
                if !name.isEmpty { Text(name).font(Typeface.name) }
                if let d = g?.distance ?? tb?.remaining {
                    HStack(alignment: .lastTextBaseline, spacing: 6) {
                        Text(ltr(d.value)).font(Typeface.numberLarge)
                        Text(d.unit).font(Typeface.readex(17))
                        Text(g?.cardinal ?? tb?.cardinal ?? "").font(Typeface.bodyLarge).foregroundStyle(Palette.ashLight)
                        Spacer()
                        if let eta = g?.eta, let clock = g?.arrivalClock {
                            VStack(alignment: .trailing) {
                                Text(L("arrival")).font(Typeface.label).foregroundStyle(Palette.ashLight)
                                Text(ltr(clock)).font(Typeface.number)
                                Text(eta).font(Typeface.caption).foregroundStyle(Palette.ash)
                            }
                        }
                    }
                }
                if let tb { ProgressLine(value: tb.progress, color: Palette.turquoise) }
                Text(L("straight_line_warning")).font(Typeface.caption).foregroundStyle(Palette.sand)
                Button { dismiss() } label: { Label(L("end_navigation"), systemImage: "xmark") }
                    .buttonStyle(BigButtonStyle(kind: .danger, height: 56))
            }
            .padding(.horizontal, 20).padding(.top, 16).padding(.bottom, 16)
            .background(UnevenRoundedRectangle(topLeadingRadius: 28, topTrailingRadius: 28).fill(Palette.night).ignoresSafeArea(edges: .bottom))
        }
        .toolbar(.hidden, for: .navigationBar)
        .task {
            if start == nil, let l = model.location { start = (l.lat, l.lon) }
            if let trackId {
                points.start { sdk.watch(flow: sdk.trackLine(trackId: trackId), onEach: $0) }
                trackback = try? await sdk.trackback(trackId: trackId)
            }
        }
        .onChange(of: model.location?.lat) { _ in if start == nil, let l = model.location { start = (l.lat, l.lon) } }
        .onChange(of: tb?.offTrack) { off in if off == true { UINotificationFeedbackGenerator().notificationOccurred(.warning) } }
        .onChange(of: g?.arrived) { a in if a == true { UINotificationFeedbackGenerator().notificationOccurred(.success) } }
    }

    private func title(_ g: GuidanceUi?, _ tb: TrackbackUi?) -> String {
        if let tb {
            if tb.arrived { return L("arrived") }
            if tb.offTrack { return L("off_track", ltr(tb.offBy.text)) }
            return L("head_towards", tb.cardinal)
        }
        guard let g else { return L("waiting_for_gps") }
        if g.arrived { return L("arrived") }
        if let r = g.relative { return L("target_is", r) }
        return L("head_towards", g.cardinal)
    }

    private func navLine(_ g: GuidanceUi?, _ tb: TrackbackUi?) -> [CLLocationCoordinate2D] {
        guard let l = model.location else { return [] }
        let here = CLLocationCoordinate2D(latitude: l.lat, longitude: l.lon)
        if let t = target { return [here, CLLocationCoordinate2D(latitude: t.0, longitude: t.1)] }
        if let tb { return [here, CLLocationCoordinate2D(latitude: tb.nextLat, longitude: tb.nextLon)] }
        return []
    }
}
