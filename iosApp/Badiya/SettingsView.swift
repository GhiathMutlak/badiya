import SwiftUI
import BadiyaKit

struct PacksView: View {
    @EnvironmentObject var model: AppModel
    @StateObject private var regionsLive = Live<[RegionUi]>([])
    @StateObject private var attributionsLive = Live<[String]>([])
    @State private var watching = Set<String>()
    @State private var justReady: String?

    var body: some View {
        let regions = regionsLive.value
        let attributions = attributionsLive.value
        List {
            Text(L("packs_intro")).font(Typeface.body).foregroundStyle(Palette.ashLight).listRowBackground(Palette.night)
            if let name = justReady {
                VStack(alignment: .leading, spacing: 8) {
                    Text(L("region_ready_title", name)).font(Typeface.name).foregroundStyle(Palette.turquoiseLight)
                    Text(L("region_ready_body")).font(Typeface.body).foregroundStyle(Palette.ashLight)
                    Button(L("close")) { justReady = nil }.buttonStyle(BigButtonStyle(kind: .outline, height: 40))
                }
                .padding(16).background(RoundedRectangle(cornerRadius: 14).fill(Palette.turquoise.opacity(0.14)))
                .listRowBackground(Palette.night).listRowSeparator(.hidden)
            }
            if regions.isEmpty {
                VStack(alignment: .leading, spacing: 8) {
                    Text(L("catalog_unavailable")).font(Typeface.name)
                    Text(L("catalog_unavailable_body")).font(Typeface.body).foregroundStyle(Palette.ashLight)
                    Button(L("try_again")) { _ = sdk.refreshCatalog() }.buttonStyle(BigButtonStyle(kind: .outline))
                }.listRowBackground(Palette.night)
            }
            ForEach(Array(regions.enumerated()), id: \.element.id) { i, r in
                // Parts of a split country sit under the country's name (PCK-01).
                if !r.countryName.isEmpty && (i == 0 || regions[i - 1].countryId != r.countryId) {
                    Text(r.countryName).font(Typeface.label).foregroundStyle(Palette.sand)
                        .listRowBackground(Palette.night).listRowSeparator(.hidden)
                }
                VStack(alignment: .leading, spacing: 10) {
                    HStack {
                        VStack(alignment: .leading) {
                            Text(r.name).font(Typeface.name)
                            if !r.areas.isEmpty { Text(r.areas).font(Typeface.label).foregroundStyle(Palette.ash) }
                            if r.here { Text(L("you_are_here")).font(Typeface.label).foregroundStyle(Palette.sand) }
                            Text(ByteCountFormatter.string(fromByteCount: r.totalBytes, countStyle: .file)).font(Typeface.label).foregroundStyle(Palette.ash)
                        }
                        Spacer()
                        if r.ready { Label(L("ready_offline"), systemImage: "checkmark").font(Typeface.label).foregroundStyle(Palette.turquoise) }
                    }
                    if r.downloading { ProgressLine(value: Double(r.doneBytes) / Double(max(r.totalBytes, 1)), color: Palette.turquoise) }
                    if r.failed { Text(L("download_failed")).font(Typeface.caption).foregroundStyle(Palette.saduLight) }
                    HStack(spacing: 10) {
                        if !r.ready && !r.downloading {
                            Button { _ = sdk.downloadNearestOr(regionId: r.id, freeBytes: freeBytes()) } label: {
                                Label(L(r.anyReady ? "complete_download" : "download"), systemImage: "arrow.down.circle")
                            }.buttonStyle(BigButtonStyle(height: 44))
                        }
                        if r.anyReady { Button(L("delete")) { _ = sdk.removeRegion(regionId: r.id) }.buttonStyle(BigButtonStyle(kind: .danger, height: 44)) }
                    }
                }
                .padding(16).background(RoundedRectangle(cornerRadius: 14).fill(Palette.night2))
                .listRowBackground(Palette.night).listRowSeparator(.hidden)
            }
            if !attributions.isEmpty {
                Section(L("attributions")) {
                    ForEach(attributions, id: \.self) { Text($0).font(Typeface.caption).foregroundStyle(Palette.ash) }
                }.listRowBackground(Palette.night)
            }
        }
        .listStyle(.plain).scrollContentBackground(.hidden).background(Palette.night)
        .navigationTitle(L("map_packs"))
        .task { _ = sdk.refreshCatalog() }
        .onChange(of: regions.map { "\($0.id):\($0.ready):\($0.downloading)" }) { _ in
            // A region downloading while this screen is open has just finished: say so (PCK-05).
            if let done = regions.first(where: { watching.contains($0.id) && $0.ready }) { justReady = done.name }
            watching = Set(regions.filter { $0.downloading }.map(\.id)).union(watching.subtracting(regions.filter { $0.ready }.map(\.id)))
        }
        .onAppear {
            regionsLive.start { sdk.watchRegions(onEach: $0) }
            attributionsLive.start { sdk.watchAttributions(onEach: $0) }
        }
    }
}

struct SettingsView: View {
    @State private var format = sdk.coordinateFormatId
    var body: some View {
        Form {
            Section(L("coordinate_format")) {
                Picker(L("coordinate_format"), selection: $format) {
                    Text(L("fmt_decimal")).tag("DECIMAL")
                    Text(L("fmt_dms")).tag("DMS")
                    Text(L("fmt_ddm")).tag("DDM")
                    Text(L("fmt_utm")).tag("UTM")
                }
                .onChange(of: format) { f in _ = sdk.setCoordinateFormat(formatId: f) }
            }
            Section(L("language")) {
                Button(L("follow_device")) { if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) } }
            }
            Section {
                NavigationLink(L("map_packs"), value: Route.packs)
                NavigationLink(L("my_tracks"), value: Route.tracks)
            }
            Section(L("safety")) {
                Text(L("safety_body")).font(Typeface.body).foregroundStyle(Palette.ashLight)
                Text(L("privacy_body")).font(Typeface.caption).foregroundStyle(Palette.ash)
            }
        }
        .scrollContentBackground(.hidden).background(Palette.night)
        .navigationTitle(L("settings"))
    }
}

struct OnboardingView: View {
    @EnvironmentObject var model: AppModel
    @State private var page = 0

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            ProgressLine(value: Double(page + 1) / 3, color: Palette.turquoise)
            Spacer()
            if page == 0 { CompassDial(heading: 312, qibla: 245, taliIndex: 16).frame(width: 220, height: 220).frame(maxWidth: .infinity) }
            Text(L(["onb_title_1", "onb_title_2", "onb_title_3"][page])).font(Typeface.screenTitle)
            Text(L(["onb_body_1", "onb_body_2", "onb_body_3"][page])).font(Typeface.bodyLarge).foregroundStyle(Palette.ashLight)
            Spacer()
            switch page {
            case 0: Button(L("onb_understood")) { page = 1 }.buttonStyle(BigButtonStyle(height: 56))
            case 1:
                Button(L("allow_location")) { sdk.requestLocationPermission(); page = 2 }.buttonStyle(BigButtonStyle(height: 56))
                Button(L("not_now")) { page = 2 }.buttonStyle(BigButtonStyle(kind: .outline))
            default:
                HStack(spacing: 10) {
                    Button(L("download_region_map")) {
                        _ = sdk.downloadNearestOr(regionId: nil, freeBytes: 4_000_000_000)
                        _ = sdk.setOnboardingDone()
                    }.buttonStyle(BigButtonStyle(height: 56)).layoutPriority(1)
                    Button(L("later")) { _ = sdk.setOnboardingDone() }.buttonStyle(BigButtonStyle(kind: .outline, height: 56))
                }
            }
        }
        .padding(24)
        .foregroundStyle(Palette.star)
        .background(Palette.night.ignoresSafeArea())
    }
}
