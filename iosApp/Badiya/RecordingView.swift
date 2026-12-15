import SwiftUI
import BadiyaKit
import CoreLocation

/// Track recording that keeps going with the screen off (TRK-01..03).
struct RecordingView: View {
    @EnvironmentObject var model: AppModel
    @StateObject private var map = MapModel()
    @State private var line: [CLLocationCoordinate2D] = []
    @State private var started = Date()
    @Environment(\.dismiss) private var dismiss
    @State private var finishedId: String?

    var body: some View {
        let r = model.recording
        ZStack(alignment: .bottom) {
            if !map.style.isEmpty { BadiyaMapView(styleJSON: map.style, track: line).ignoresSafeArea() }
            VStack {
                HStack(spacing: 10) {
                    Circle().fill(r?.paused == true ? Palette.sand : Palette.sadu).frame(width: 10, height: 10)
                    Text(L(r?.paused == true ? "recording_paused" : "recording_now")).font(Typeface.body)
                    if let a = model.location?.accuracy { Text(ltr(a)).font(Typeface.label).foregroundStyle(Palette.turquoiseLight) }
                }
                .padding(.horizontal, 16).frame(height: 48).background(Capsule().fill(Palette.night2)).padding(12)
                Spacer()
            }
            VStack(alignment: .leading, spacing: 14) {
                HStack {
                    if let d = r?.distance { Stat(label: L("distance"), value: d.value, unit: d.unit) }
                    Spacer()
                    Stat(label: L("altitude"), value: model.location?.altitude ?? "—", unit: L("unit_m"))
                }
                HStack {
                    Text(String(format: NSLocalizedString("stops", comment: ""), Int64(r?.stops ?? 0))).font(Typeface.label).foregroundStyle(Palette.sand)
                    Spacer()
                    Text(L("continues_screen_off")).font(Typeface.label).foregroundStyle(Palette.ash)
                }
                if r?.active == true {
                    HStack(spacing: 10) {
                        Button { _ = r?.paused == true ? sdk.resumeRecording() : sdk.pauseRecording() } label: {
                            Image(systemName: r?.paused == true ? "play.fill" : "pause.fill")
                        }
                        .buttonStyle(BigButtonStyle(kind: .quiet, height: 56)).frame(width: 56)
                        .accessibilityLabel(L(r?.paused == true ? "resume" : "pause"))
                        if let l = model.location {
                            NavigationLink(value: Route.newPlace(lat: l.lat, lon: l.lon)) { Label(L("mark_here"), systemImage: "flag") }
                                .buttonStyle(BigButtonStyle(kind: .outline, height: 56))
                        }
                        Button(L("finish_and_save")) {
                            _ = sdk.stopRecording { id in DispatchQueue.main.async { finishedId = id } }
                        }.buttonStyle(BigButtonStyle(kind: .record, height: 56))
                    }
                } else {
                    Button { _ = sdk.startRecording(name: L("default_track_name")) } label: { Label(L("start_recording"), systemImage: "record.circle") }
                        .buttonStyle(BigButtonStyle(kind: .record, height: 56))
                }
            }
            .padding(.horizontal, 20).padding(.top, 16).padding(.bottom, 16)
            .background(UnevenRoundedRectangle(topLeadingRadius: 28, topTrailingRadius: 28).fill(Palette.night).ignoresSafeArea(edges: .bottom))
        }
        .navigationDestination(item: $finishedId) { id in TrackDetailView(trackId: id) }
        .task(id: r?.trackId) {
            guard let id = r?.trackId else { return }
            for await pts in sdk.trackLine(trackId: id) { line = pts.map { CLLocationCoordinate2D(latitude: $0.lat, longitude: $0.lon) } }
        }
    }
}
