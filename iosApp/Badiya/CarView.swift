import SwiftUI
import BadiyaKit

/// Where is my car (CAR-01..04).
struct CarView: View {
    @EnvironmentObject var model: AppModel
    @StateObject private var state = Live<CarState?>(nil)
    // Optional so the screen can tell "not loaded yet" from "no car saved".

    var body: some View {
        let loaded = state.value != nil
        let ui = state.value?.car.map { sdk.carUi(c: $0) }
        let _ = model.now
        VStack(spacing: 14) {
            if !loaded {
                Spacer()
            } else if let ui {
                Text(ui.guidance?.relative.map { L("car_is", $0) } ?? L("hold_phone_flat"))
                    .font(Typeface.bodyLarge).foregroundStyle(Palette.ashLight)
                ZStack {
                    Circle().fill(Palette.night2)
                    Circle().stroke(Palette.hairline, lineWidth: 2).padding(12)
                    Circle().fill(Palette.turquoise.opacity(0.12)).padding(40)
                    VStack {
                        DirectionArrow(degrees: ui.guidance?.arrowDeg ?? 0, size: 96,
                                       color: ui.guidance?.hasHeading == true ? Palette.turquoise : Palette.ash)
                        if let d = ui.guidance?.distance { Text(d.display).font(Typeface.numberLarge) }
                    }
                }.frame(width: 260, height: 260)
                if let g = ui.guidance {
                    HStack {
                        VStack(alignment: .leading) { Text(L("direction")).font(Typeface.caption).foregroundStyle(Palette.ash); Text(g.cardinal).font(Typeface.name) }
                        Spacer()
                        if let w = ui.walking {
                            VStack(alignment: .leading) { Text(L("walking")).font(Typeface.caption).foregroundStyle(Palette.ash); Text(L("about_x", w)).font(Typeface.name) }
                        }
                    }.padding(.horizontal, 16)
                }
                Card {
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(L("saved_at", ltr(ui.savedAt), ltr("\(ui.accuracyM)"))).font(Typeface.label).foregroundStyle(Palette.ashLight)
                            Text(ltr(ui.coordinates)).font(Typeface.bodyLarge)
                        }
                        Spacer()
                        Button { UIPasteboard.general.string = ui.coordinates } label: { Image(systemName: "doc.on.doc").frame(width: 44, height: 44) }
                            .accessibilityLabel(L("copy_coordinates"))
                        NavigationLink(value: Route.navigate(lat: ui.lat, lon: ui.lon, name: L("my_car"))) {
                            Image(systemName: "location.north.fill").foregroundStyle(Palette.turquoise).frame(width: 44, height: 44)
                        }.accessibilityLabel(L("go_there"))
                    }
                }.padding(.horizontal, 16)
                if let tid = ui.trackId {
                    Card {
                        HStack {
                            Text(L("walked_since_car")).font(Typeface.label).foregroundStyle(Palette.ashLight)
                            Spacer()
                            NavigationLink(value: Route.trackback(trackId: tid)) { Text(L("back_on_your_steps")) }
                                .buttonStyle(BigButtonStyle(height: 40)).frame(maxWidth: 170)
                        }
                    }.padding(.horizontal, 16)
                }
                Spacer()
                HStack(spacing: 10) {
                    Button(L("save_car_again")) { _ = sdk.saveCarHere() }.buttonStyle(BigButtonStyle(kind: .quiet, height: 56)).layoutPriority(1)
                    Button(L("delete")) { _ = sdk.clearCar() }.buttonStyle(BigButtonStyle(kind: .danger, height: 56))
                }.padding(16)
            } else {
                EmptyStateView(title: L("no_car_title"), message: L("no_car_body"), action: L("save_car_here")) { _ = sdk.saveCarHere() }
                Spacer()
            }
        }
        .frame(maxWidth: .infinity)
        .background(Palette.night)
        .navigationTitle(L("my_car"))
        .toolbar { ToolbarItem(placement: .topBarTrailing) { GpsChip(quality: model.quality, accuracy: model.location?.accuracy) } }
        .onAppear { state.start { cb in sdk.watchCar { cb($0) } } }
    }
}

struct CoordsView: View {
    @EnvironmentObject var model: AppModel
    @State var text: String
    /// nil until the user picks the typed order or the corrected one.
    @State private var useSwap: Bool? = nil

    var body: some View {
        let parsed = sdk.parseCoordinates(text: text)
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                TextField(L("paste_hint"), text: $text, axis: .vertical)
                    .lineLimit(3...6).font(Typeface.bodyLarge).padding(14)
                    .background(RoundedRectangle(cornerRadius: 14).stroke(Palette.outline))
                    .onChange(of: text) { _ in useSwap = nil }
                if !text.isEmpty && parsed == nil {
                    Text(L("coordinates_not_understood")).font(Typeface.body).foregroundStyle(Palette.saduLight)
                }
                if let p = parsed {
                    if p.hasSwap && useSwap == nil {
                        VStack(alignment: .leading, spacing: 10) {
                            Text(L("swap_warning")).font(Typeface.body).foregroundStyle(Palette.sandLight)
                            HStack(spacing: 10) {
                                Button(L("use_corrected_order")) { useSwap = true }.buttonStyle(BigButtonStyle(kind: .sand, height: 40))
                                Button(L("keep_as_typed")) { useSwap = false }.buttonStyle(BigButtonStyle(kind: .outline, height: 40))
                            }
                        }.padding(14).background(RoundedRectangle(cornerRadius: 14).fill(Palette.sand.opacity(0.12)))
                    }
                    let decided = !p.hasSwap || useSwap != nil
                    let lat = p.hasSwap && useSwap == true ? p.swapLat : p.lat
                    let lon = p.hasSwap && useSwap == true ? p.swapLon : p.lon
                    if decided { CoordsResult(lat: lat, lon: lon) }
                }
            }.padding(16)
        }
        .background(Palette.night)
        .navigationTitle(L("coordinates"))
    }
}

struct CoordsResult: View {
    @EnvironmentObject var model: AppModel
    let lat: Double
    let lon: Double
    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
                    if let l = model.location {
                        Card {
                            VStack(alignment: .leading, spacing: 4) {
                                Text(L("understood_location")).font(Typeface.label).foregroundStyle(Palette.ash)
                                Text(L("from_you", ltr(sdk.distanceText(meters: sdk.distanceBetween(aLat: l.lat, aLon: l.lon, bLat: lat, bLon: lon))))).font(Typeface.name)
                            }
                        }
                    }
                    ForEach(sdk.formats(lat: lat, lon: lon), id: \.label) { f in
                        HStack {
                            VStack(alignment: .leading) {
                                Text(f.label).font(Typeface.caption).foregroundStyle(Palette.ash)
                                Text(ltr(f.value)).font(Typeface.bodyLarge)
                            }
                            Spacer()
                            Button { UIPasteboard.general.string = f.value } label: { Image(systemName: "doc.on.doc").frame(width: 44, height: 44) }
                                .foregroundStyle(Palette.ashLight).accessibilityLabel(L("copy_coordinates"))
                        }
                        Divider().overlay(Palette.hairline)
                    }
                    HStack(spacing: 10) {
                        NavigationLink(value: Route.navigate(lat: lat, lon: lon, name: "")) { Text(L("go_to_it")) }
                            .buttonStyle(BigButtonStyle(height: 56)).layoutPriority(1)
                        NavigationLink(value: Route.newPlace(lat: lat, lon: lon)) { Text(L("save_it")) }
                            .buttonStyle(BigButtonStyle(kind: .outline, height: 56))
                    }
        }
    }
}
