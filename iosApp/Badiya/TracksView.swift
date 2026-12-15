import SwiftUI
import BadiyaKit

struct TracksView: View {
    @StateObject private var live = Live<[TrackRowUi]>([])
    var body: some View {
        let tracks = live.value
        Group {
            if tracks.isEmpty {
                VStack { EmptyStateView(title: L("no_tracks_title"), message: L("no_tracks_body")); Spacer() }
            } else {
                List(tracks, id: \.id) { t in
                    NavigationLink(value: Route.track(id: t.id)) {
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(t.name).font(Typeface.bodyLarge)
                                Text(t.recording ? L("recording_now") : t.date).font(Typeface.caption)
                                    .foregroundStyle(t.recording ? Palette.saduLight : Palette.ash)
                            }
                            Spacer()
                            VStack(alignment: .trailing, spacing: 2) {
                                Text(t.distance.display).font(Typeface.readex(16))
                                Text(t.duration).font(Typeface.caption).foregroundStyle(Palette.ash)
                            }
                        }
                    }.listRowBackground(Palette.night)
                }
                .listStyle(.plain).scrollContentBackground(.hidden)
            }
        }
        .background(Palette.night)
        .navigationTitle(L("my_tracks"))
        .onAppear { live.start { sdk.watch(flow: sdk.tracksFlow, onEach: $0) } }
    }
}

struct TrackDetailView: View {
    let trackId: String
    @StateObject private var live = Live<TrackStatsState?>(nil)
    @State private var gpxURL: URL?
    @State private var confirmDelete = false
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        let stats = live.value?.stats
        VStack(alignment: .leading, spacing: 18) {
            if let s = stats {
                HStack { Stat(label: L("distance"), value: s.distance.value, unit: s.distance.unit); Spacer(); Stat(label: L("duration"), value: s.duration) }
                HStack { Stat(label: L("average_speed"), value: s.averageSpeed.value, unit: s.averageSpeed.unit); Spacer()
                         Stat(label: L("max_speed"), value: s.maxSpeed.value, unit: s.maxSpeed.unit) }
                HStack { Stat(label: L("ascent"), value: "\(s.ascentM)", unit: L("unit_m")); Spacer(); Stat(label: L("descent"), value: "\(s.descentM)", unit: L("unit_m")) }
                Text(L("track_safety_note")).font(Typeface.caption).foregroundStyle(Palette.sand)
            }
            Spacer()
            NavigationLink(value: Route.trackback(trackId: trackId)) { Label(L("back_along_track"), systemImage: "arrow.uturn.backward") }
                .buttonStyle(BigButtonStyle(height: 56))
            HStack(spacing: 10) {
                if let gpxURL { ShareLink(item: gpxURL) { Label(L("export_gpx"), systemImage: "square.and.arrow.up") }.buttonStyle(BigButtonStyle(kind: .outline)) }
                Button(L("delete")) { confirmDelete = true }.buttonStyle(BigButtonStyle(kind: .danger))
            }
        }
        .padding(20)
        .background(Palette.night)
        .navigationTitle(stats?.name ?? "")
        .confirmationDialog(L("delete_track_title"), isPresented: $confirmDelete, titleVisibility: .visible) {
            Button(L("delete"), role: .destructive) { _ = sdk.deleteTrack(id: trackId); dismiss() }
        } message: { Text(L("delete_track_body")) }
        .onAppear { live.start { sdk.watch(flow: sdk.trackStats(trackId: trackId), onEach: $0) } }
        .task {
            if let xml = try? await sdk.exportGpx(trackId: trackId) {
                let url = FileManager.default.temporaryDirectory.appendingPathComponent("badiya-\(trackId.prefix(8)).gpx")
                try? xml.write(to: url, atomically: true, encoding: .utf8)
                gpxURL = url
            }
        }
    }
}
