import SwiftUI
import MapLibre
import Network
import BadiyaKit

struct MapTap: Equatable { var lat: Double; var lon: Double; var name: String; var kind: String?; var placeId: String? }

/// MapLibre over local PMTiles; no network needed once packs are on the device (MAP-01).
/// The bundled overview map draws below zoom 9; regions not on the device can be previewed online.
struct BadiyaMapView: UIViewRepresentable {
    let styleJSON: String
    var regionsGeoJSON: String = ""
    var navLine: [CLLocationCoordinate2D] = []
    var track: [CLLocationCoordinate2D] = []
    var focus: CLLocationCoordinate2D?
    var onTap: (MapTap?) -> Void = { _ in }

    func makeCoordinator() -> Coordinator { Coordinator(self) }

    func makeUIView(context: Context) -> MLNMapView {
        let map = MLNMapView(frame: .zero)
        map.delegate = context.coordinator
        map.compassView.isHidden = true
        map.logoView.isHidden = true
        map.attributionButton.isHidden = true
        map.showsUserLocation = true
        map.tintColor = UIColor(Palette.turquoise)
        // The whole Gulf on the overview map until the user moves or asks for their location.
        map.setCenter(CLLocationCoordinate2D(latitude: 24.0, longitude: 48.0), zoomLevel: 4.5, animated: false)
        map.addGestureRecognizer(UITapGestureRecognizer(target: context.coordinator, action: #selector(Coordinator.tapped(_:))))
        return map
    }

    func updateUIView(_ map: MLNMapView, context: Context) {
        context.coordinator.parent = self
        if context.coordinator.loadedStyle != styleJSON {
            context.coordinator.loadedStyle = styleJSON
            let url = FileManager.default.temporaryDirectory.appendingPathComponent("badiya-style-\(abs(styleJSON.hashValue)).json")
            try? styleJSON.data(using: .utf8)?.write(to: url)
            map.styleURL = url
        }
        context.coordinator.applyShapes(map)
        if let focus, context.coordinator.lastFocus.map({ $0.latitude != focus.latitude || $0.longitude != focus.longitude }) ?? true {
            context.coordinator.lastFocus = focus
            map.setCenter(focus, zoomLevel: max(map.zoomLevel, 12), animated: true)
        }
    }

    final class Coordinator: NSObject, MLNMapViewDelegate {
        var parent: BadiyaMapView
        var loadedStyle: String?
        var lastFocus: CLLocationCoordinate2D?
        init(_ p: BadiyaMapView) { parent = p }

        func mapView(_ mapView: MLNMapView, didFinishLoading style: MLNStyle) { applyShapes(mapView); reportCamera(mapView) }

        func mapView(_ mapView: MLNMapView, regionDidChangeAnimated animated: Bool) { reportCamera(mapView) }

        /// The shared offer logic needs the map centre and zoom (MapRegions.offer).
        private func reportCamera(_ map: MLNMapView) {
            sdk.setCamera(lat: map.centerCoordinate.latitude, lon: map.centerCoordinate.longitude, zoom: map.zoomLevel)
        }

        func applyShapes(_ map: MLNMapView) {
            guard let style = map.style else { return }
            if let regions = style.source(withIdentifier: "regions") as? MLNShapeSource, !parent.regionsGeoJSON.isEmpty,
               let data = parent.regionsGeoJSON.data(using: .utf8) {
                regions.shape = try? MLNShape(data: data, encoding: String.Encoding.utf8.rawValue)
            }
            if let nav = style.source(withIdentifier: "nav") as? MLNShapeSource {
                var c = parent.navLine
                nav.shape = c.count >= 2 ? MLNPolylineFeature(coordinates: &c, count: UInt(c.count)) : nil
            }
            if let tr = style.source(withIdentifier: "track") as? MLNShapeSource {
                var c = parent.track
                tr.shape = c.count >= 2 ? MLNPolylineFeature(coordinates: &c, count: UInt(c.count)) : nil
            }
        }

        @objc func tapped(_ g: UITapGestureRecognizer) {
            guard let map = g.view as? MLNMapView, let style = map.style else { return }
            let pt = g.location(in: map)
            let ids = Set(style.layers.map(\.identifier).filter { $0.hasPrefix("landmarks-") || $0.hasPrefix("gazetteer-") || $0.hasPrefix("user-places-") || $0.hasPrefix("park-label-") })
            let rect = CGRect(x: pt.x - 22, y: pt.y - 22, width: 44, height: 44)
            if let f = map.visibleFeatures(in: rect, styleLayerIdentifiers: ids).first {
                let name = (f.attribute(forKey: "name_ar") ?? f.attribute(forKey: "name:ar") ?? f.attribute(forKey: "name")) as? String ?? ""
                parent.onTap(MapTap(lat: f.coordinate.latitude, lon: f.coordinate.longitude, name: name,
                                    kind: f.attribute(forKey: "kind") as? String, placeId: f.attribute(forKey: "place_id") as? String))
            } else {
                let c = map.convert(pt, toCoordinateFrom: map)
                parent.onTap(MapTap(lat: c.latitude, lon: c.longitude, name: "", kind: nil, placeId: nil))
            }
        }
    }
}

@MainActor
final class MapModel: ObservableObject {
    @Published var style = ""
    @Published var hasMap = true
    @Published var hillshade = true
    @Published var contours = true
    @Published var imagery = false { didSet { restyle() } }
    @Published var onlinePreview = true { didSet { restyle() } }
    @Published var offer: OfferUi?
    @Published var regionsGeoJSON = ""
    let hasOverview: Bool
    private var styleWatch: Watch?
    private var mapWatch: Watch?
    private var offerWatch: Watch?
    private var regionsWatch: Watch?
    private let monitor = NWPathMonitor()
    let glyphs = Bundle.main.bundlePath + "/Glyphs"

    init() {
        // The overview map ships in the bundle when the build could fetch it (see project.yml).
        let overview = Bundle.main.path(forResource: "overview", ofType: "pmtiles", inDirectory: "Overview")
        hasOverview = overview != nil
        sdk.setOverviewPath(path: overview)
        monitor.pathUpdateHandler = { path in
            let on = path.status == .satisfied
            DispatchQueue.main.async { sdk.setOnline(on: on) }
        }
        monitor.start(queue: DispatchQueue(label: "badiya.network"))
        restyle()
        mapWatch = sdk.watchHasMap { v in MainActor.assumeIsolated { self.hasMap = v.on } }
        offerWatch = sdk.watchOffer { v in MainActor.assumeIsolated { self.offer = v.offer } }
        regionsWatch = sdk.watchRegionsGeoJson { v in MainActor.assumeIsolated { self.regionsGeoJSON = v } }
    }

    deinit { monitor.cancel() }

    func restyle() {
        styleWatch?.cancel()
        styleWatch = sdk.watchMapStyle(hillshade: hillshade, contours: contours, imagery: imagery, onlinePreview: onlinePreview, glyphsDir: glyphs) { v in
            MainActor.assumeIsolated { self.style = v }
        }
    }
}

/// The region under the map centre is not on the device: offer it, or show its download (MAP-01, PCK-05).
struct OfferCard: View {
    let offer: OfferUi

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(alignment: .top) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(offer.name).font(Typeface.name)
                    if !offer.areas.isEmpty { Text(offer.areas).font(Typeface.label).foregroundStyle(Palette.ash) }
                }
                Spacer()
                Button { sdk.dismissOffer(regionId: offer.regionId) } label: { Image(systemName: "xmark").frame(width: 44, height: 44) }
                    .foregroundStyle(Palette.ash).accessibilityLabel(L("close"))
            }
            if offer.previewOnline {
                Text(L("online_preview")).font(Typeface.label).foregroundStyle(Palette.sand)
                    .padding(.horizontal, 10).padding(.vertical, 4)
                    .background(RoundedRectangle(cornerRadius: 10).fill(Palette.sand.opacity(0.16)))
            }
            Text(L(offer.previewOnline ? "map_offer_preview" : "map_offer_offline")).font(Typeface.body).foregroundStyle(Palette.ashLight)
            if offer.downloading {
                ProgressLine(value: offer.fraction, color: Palette.turquoise)
                HStack {
                    Text(L("downloading_progress", size(offer.doneBytes), size(offer.totalBytes))).font(Typeface.caption).foregroundStyle(Palette.ash)
                    Spacer()
                    Button(L("pause")) { _ = sdk.pauseRegion(regionId: offer.regionId) }.buttonStyle(BigButtonStyle(kind: .outline, height: 44))
                }
            } else {
                Button { _ = sdk.downloadNearestOr(regionId: offer.regionId, freeBytes: freeBytes()) } label: {
                    Label(L("download_size", size(offer.remainingBytes)), systemImage: "arrow.down.circle")
                }.buttonStyle(BigButtonStyle())
            }
        }
        .padding(.leading, 20).padding(.trailing, 12).padding(.top, 14).padding(.bottom, 18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(UnevenRoundedRectangle(topLeadingRadius: 28, topTrailingRadius: 28).fill(Palette.night).ignoresSafeArea(edges: .bottom))
    }

    private func size(_ bytes: Int64) -> String { sdk.sizeText(bytes: bytes) }
}

func freeBytes() -> Int64 {
    let values = try? URL(fileURLWithPath: NSHomeDirectory()).resourceValues(forKeys: [.volumeAvailableCapacityForImportantUsageKey])
    return values?.volumeAvailableCapacityForImportantUsage ?? 0
}

struct MapScreen: View {
    @EnvironmentObject var model: AppModel
    @StateObject private var map = MapModel()
    @State private var selection: MapTap?
    @State private var searching = false
    @State private var focus: CLLocationCoordinate2D?
    @State private var path = [Route]()

    var body: some View {
        ZStack(alignment: .bottom) {
            if !map.style.isEmpty {
                BadiyaMapView(styleJSON: map.style, regionsGeoJSON: map.regionsGeoJSON,
                              navLine: selection.flatMap { s in model.location.map { [CLLocationCoordinate2D(latitude: $0.lat, longitude: $0.lon),
                                                                                       CLLocationCoordinate2D(latitude: s.lat, longitude: s.lon)] } } ?? [],
                              focus: focus, onTap: { selection = $0 })
                    .ignoresSafeArea(edges: .top)
            }
            // A night band behind the status bar so the clock and icons stay readable over the map.
            VStack(spacing: 0) {
                LinearGradient(colors: [Palette.night, Palette.night.opacity(0.0)], startPoint: .top, endPoint: .bottom)
                    .frame(height: 24).ignoresSafeArea(edges: .top)
                Spacer()
            }.allowsHitTesting(false)
            VStack(spacing: 10) {
                Button { searching = true } label: {
                    HStack(spacing: 12) {
                        Image(systemName: "magnifyingglass").foregroundStyle(Palette.ash)
                        Text(L("map_search_hint")).font(Typeface.body).foregroundStyle(Palette.ash)
                        Spacer()
                        Menu {
                            Toggle(L("layer_hillshade"), isOn: Binding(get: { map.hillshade }, set: { map.hillshade = $0; map.restyle() }))
                            Toggle(L("layer_contours"), isOn: Binding(get: { map.contours }, set: { map.contours = $0; map.restyle() }))
                            Toggle(L("layer_imagery"), isOn: $map.imagery)
                            Toggle(L("layer_online_preview"), isOn: $map.onlinePreview)
                            NavigationLink(L("manage_map_packs"), value: Route.packs)
                        } label: { Image(systemName: "square.3.layers.3d").foregroundStyle(Palette.star).frame(width: 44, height: 44) }
                            .accessibilityLabel(L("map_layers"))
                    }
                    .padding(.leading, 18).padding(.trailing, 6).frame(height: 56)
                    .background(Capsule().fill(Palette.night2))
                }
                Spacer()
                HStack {
                    NavigationLink(value: Route.recording) {
                        Image(systemName: model.recording?.active == true ? "point.topleft.down.curvedto.point.bottomright.up" : "record.circle")
                            .font(.system(size: 22)).foregroundStyle(.white)
                            .frame(width: 56, height: 56).background(RoundedRectangle(cornerRadius: 18).fill(Palette.sadu))
                    }
                    .simultaneousGesture(TapGesture().onEnded {
                        if model.recording?.active != true { _ = sdk.startRecording(name: L("default_track_name")) }
                    })
                    .accessibilityLabel(L(model.recording?.active == true ? "open_recording" : "start_recording"))
                    Spacer()
                    Button { if let l = model.location { focus = CLLocationCoordinate2D(latitude: l.lat, longitude: l.lon) } } label: {
                        Image(systemName: "location.fill").foregroundStyle(Palette.turquoise).frame(width: 48, height: 48)
                            .background(Circle().fill(Palette.night2))
                    }.accessibilityLabel(L("my_location"))
                }
            }
            .padding(.horizontal, 12).padding(.top, 8).padding(.bottom, 16)

            if let offer = map.offer, selection == nil {
                OfferCard(offer: offer)
            } else if !map.hasMap && !map.hasOverview && selection == nil {
                VStack(alignment: .leading, spacing: 10) {
                    Text(L("no_map_title")).font(Typeface.name)
                    Text(L("no_map_body")).font(Typeface.body).foregroundStyle(Palette.ashLight)
                    NavigationLink(value: Route.packs) { Label(L("download_region_map"), systemImage: "arrow.down.circle") }
                        .buttonStyle(BigButtonStyle())
                }
                .padding(20).frame(maxWidth: .infinity, alignment: .leading)
                .background(UnevenRoundedRectangle(topLeadingRadius: 28, topTrailingRadius: 28).fill(Palette.night))
            }
            if let s = selection { PlaceSheet(tap: s, onClose: { selection = nil }) }
        }
        .background(Palette.land)
        .toolbar(.hidden, for: .navigationBar)
        .sheet(isPresented: $searching) {
            NavigationStack { PlaceSearchView { lat, lon, name in
                searching = false
                selection = MapTap(lat: lat, lon: lon, name: name, kind: nil, placeId: nil)
                focus = CLLocationCoordinate2D(latitude: lat, longitude: lon)
            } }
        }
        .badiyaDestinations()
    }
}

struct PlaceSheet: View {
    @EnvironmentObject var model: AppModel
    let tap: MapTap
    let onClose: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Capsule().fill(Palette.outline).frame(width: 32, height: 4).frame(maxWidth: .infinity)
            HStack(alignment: .top) {
                VStack(alignment: .leading, spacing: 4) {
                    Text(tap.name.isEmpty ? L("dropped_pin") : tap.name).font(Typeface.sheetTitle)
                    Text(ltr(String(format: "%.5f, %.5f", tap.lat, tap.lon))).font(Typeface.label).foregroundStyle(Palette.ash)
                }
                Spacer()
                Button(action: onClose) { Image(systemName: "xmark").frame(width: 44, height: 44) }
                    .foregroundStyle(Palette.ash).accessibilityLabel(L("close"))
            }
            if let l = model.location {
                let b = sdk.bearingBetween(aLat: l.lat, aLon: l.lon, bLat: tap.lat, bLon: tap.lon)
                HStack(spacing: 10) {
                    DirectionArrow(degrees: b - (model.heading.available ? model.heading.degrees : 0))
                    Text(ltr(sdk.distanceText(meters: sdk.distanceBetween(aLat: l.lat, aLon: l.lon, bLat: tap.lat, bLon: tap.lon))))
                        .font(Typeface.readex(20, .semibold))
                    Text(sdk.cardinalOf(bearing: b)).font(Typeface.bodyLarge).foregroundStyle(Palette.ashLight)
                }
            }
            HStack(spacing: 10) {
                NavigationLink(value: Route.navigate(lat: tap.lat, lon: tap.lon, name: tap.name)) { Text(L("go_there")) }
                    .buttonStyle(BigButtonStyle()).layoutPriority(1)
                if tap.placeId == nil {
                    NavigationLink(value: Route.newPlace(lat: tap.lat, lon: tap.lon)) { Text(L("save")) }.buttonStyle(BigButtonStyle(kind: .outline))
                }
                ShareLink(item: "\(tap.name)\n\(String(format: "%.5f, %.5f", tap.lat, tap.lon))") { Text(L("share")) }
                    .buttonStyle(BigButtonStyle(kind: .outline))
            }
            Button(L("open_in_other_app")) {
                let q = tap.name.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? ""
                if let url = URL(string: String(format: "maps://?ll=%.6f,%.6f&q=%@", tap.lat, tap.lon, q)) { UIApplication.shared.open(url) }
            }.font(Typeface.label).foregroundStyle(Palette.turquoiseLight)
        }
        .padding(.horizontal, 20).padding(.top, 10).padding(.bottom, 18)
        .background(UnevenRoundedRectangle(topLeadingRadius: 28, topTrailingRadius: 28).fill(Palette.night).ignoresSafeArea(edges: .bottom))
    }
}
