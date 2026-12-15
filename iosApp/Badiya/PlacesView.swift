import SwiftUI
import BadiyaKit

@MainActor
final class PlacesModel: ObservableObject {
    @Published var rows: [PlaceRowUi] = []
    @Published var filter = "ALL" { didSet { reload() } }
    @Published var query = "" { didSet { reload() } }
    private var watch: Watch?

    init() { reload() }

    func reload() {
        watch?.cancel()
        watch = sdk.watch(flow: sdk.nearbyPlaces(filterId: filter, query: query)) { v in
            MainActor.assumeIsolated { if let r = v as? [PlaceRowUi] { self.rows = r } }
        }
    }
}

struct PlacesView: View {
    @EnvironmentObject var model: AppModel
    @StateObject private var places = PlacesModel()

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                ScreenTitle(title: L("tab_places"))
                Spacer()
                NavigationLink(value: Route.tracks) { Image(systemName: "point.topleft.down.curvedto.point.bottomright.up").frame(width: 44, height: 44) }
                    .accessibilityLabel(L("my_tracks"))
                NavigationLink(value: Route.coords(text: "")) { Image(systemName: "number").frame(width: 44, height: 44) }
                    .accessibilityLabel(L("enter_coordinates"))
                if let l = model.location {
                    NavigationLink(value: Route.newPlace(lat: l.lat, lon: l.lon)) { Image(systemName: "plus").frame(width: 44, height: 44) }
                        .foregroundStyle(Palette.turquoise).accessibilityLabel(L("add_place_here"))
                }
            }
            .foregroundStyle(Palette.ashLight).padding(.horizontal, 20).frame(height: 64)

            HStack(spacing: 12) {
                Image(systemName: "magnifyingglass").foregroundStyle(Palette.ash)
                TextField(L("places_search_hint"), text: $places.query).font(Typeface.body).foregroundStyle(Palette.star)
            }
            .padding(.horizontal, 16).frame(height: 52).background(Capsule().fill(Palette.night2)).padding(.horizontal, 16)

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    Chip(title: L("all"), selected: places.filter == "ALL") { places.filter = "ALL" }
                    Chip(title: L("my_places"), selected: places.filter == "MINE") { places.filter = "MINE" }
                    Chip(title: L("favorites"), selected: places.filter == "FAVORITES") { places.filter = "FAVORITES" }
                    Chip(title: L("recent"), selected: places.filter == "RECENT") { places.filter = "RECENT" }
                }.padding(.horizontal, 16)
            }.padding(.vertical, 12)

            if places.rows.isEmpty {
                EmptyStateView(title: L(places.query.isEmpty ? "no_places_title" : "no_search_results"),
                               message: L(places.query.isEmpty ? "no_places_body" : "no_search_results_body"))
                Spacer()
            } else {
                List(places.rows, id: \.id) { r in
                    NavigationLink(value: Route.navigate(lat: r.lat, lon: r.lon, name: r.name)) { PlaceRow(row: r) }
                        .listRowBackground(Palette.night)
                        .swipeActions {
                            if r.isMine {
                                Button(L("delete"), role: .destructive) { _ = sdk.deletePlace(id: r.id) }
                                NavigationLink(value: Route.editPlace(id: r.id, name: r.name, lat: r.lat, lon: r.lon)) { Text(L("rename")) }
                            }
                            Button(L("favorites")) { _ = sdk.toggleFavorite(id: r.id) }.tint(Palette.sand)
                        }
                }
                .listStyle(.plain).scrollContentBackground(.hidden)
            }
        }
        .background(Palette.night)
        .toolbar(.hidden, for: .navigationBar)
        .badiyaDestinations()
    }
}

struct PlaceRow: View {
    @EnvironmentObject var model: AppModel
    let row: PlaceRowUi
    var body: some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(row.name).font(Typeface.bodyLarge).foregroundStyle(Palette.star)
                Text(row.subtitle).font(Typeface.caption).foregroundStyle(row.isMine ? Palette.saduLight : Palette.ash)
            }
            Spacer()
            if let d = row.distance {
                VStack(alignment: .trailing, spacing: 2) {
                    Text(d.display).font(Typeface.readex(16))
                    Text(row.cardinal ?? "").font(Typeface.caption).foregroundStyle(Palette.ashLight)
                }
                DirectionArrow(degrees: row.bearing - (model.heading.available ? model.heading.degrees : 0), size: 22,
                               color: model.heading.available ? Palette.turquoise : Palette.ash)
            }
        }
        .padding(.vertical, 6)
    }
}

/// Search sheet used by the map.
struct PlaceSearchView: View {
    @StateObject private var places = PlacesModel()
    @Environment(\.dismiss) private var dismiss
    let onPick: (Double, Double, String) -> Void

    var body: some View {
        List {
            if let c = sdk.parseCoordinates(text: places.query) {
                let lat = c.hasSwap ? c.swapLat : c.lat, lon = c.hasSwap ? c.swapLon : c.lon
                Button { onPick(lat, lon, "") } label: {
                    VStack(alignment: .leading) {
                        Text(L("coordinate_result")).font(Typeface.bodyLarge)
                        Text(ltr(String(format: "%.5f, %.5f", lat, lon))).font(Typeface.caption).foregroundStyle(Palette.ash)
                    }
                }.listRowBackground(Palette.night)
            }
            ForEach(places.rows, id: \.id) { r in
                Button { onPick(r.lat, r.lon, r.name) } label: { PlaceRow(row: r) }.listRowBackground(Palette.night)
            }
        }
        .listStyle(.plain).scrollContentBackground(.hidden).background(Palette.night)
        .searchable(text: $places.query, placement: .navigationBarDrawer(displayMode: .always), prompt: L("map_search_hint"))
        .toolbar { ToolbarItem(placement: .cancellationAction) { Button(L("close")) { dismiss() } } }
    }
}

struct PlaceEditorView: View {
    let placeId: String?
    @State var name: String
    @State var lat: Double
    @State var lon: Double
    @State private var notes = ""
    @State private var kind = "CAMP"
    @Environment(\.dismiss) private var dismiss

    init(placeId: String?, name: String, lat: Double, lon: Double) {
        self.placeId = placeId
        _name = State(initialValue: name); _lat = State(initialValue: lat); _lon = State(initialValue: lon)
    }

    var body: some View {
        Form {
            Section { TextField(L("place_name"), text: $name) }
            Section(L("place_kind")) {
                Picker(L("place_kind"), selection: $kind) {
                    ForEach(sdk.placeKindIds, id: \.self) { k in Text(sdk.kindLabelOf(id: k)).tag(k) }
                }.pickerStyle(.menu)
            }
            Section(L("coordinates")) { Text(ltr(String(format: "%.5f, %.5f", lat, lon))) }
            Section(L("notes")) { TextField(L("notes"), text: $notes, axis: .vertical).lineLimit(3...6) }
            Section {
                Button(L("save")) {
                    _ = sdk.savePlace(id: placeId, name: name.trimmingCharacters(in: .whitespaces), kindId: kind, lat: lat, lon: lon, notes: notes)
                    dismiss()
                }.disabled(name.trimmingCharacters(in: .whitespaces).isEmpty)
                if let placeId {
                    Button(L("delete"), role: .destructive) { _ = sdk.deletePlace(id: placeId); dismiss() }
                }
            }
        }
        .scrollContentBackground(.hidden).background(Palette.night)
        .navigationTitle(L(placeId == nil ? "new_place" : "edit_place"))
    }
}
