import SwiftUI
import BadiyaKit

@main
struct BadiyaApp: App {
    @StateObject private var model = AppModel()

    var body: some Scene {
        WindowGroup {
            RootView()
                .environmentObject(model)
                .preferredColorScheme(.dark)
                .tint(Palette.turquoise)
        }
    }
}

struct RootView: View {
    @EnvironmentObject var model: AppModel
    @State private var tab = 0  // the map opens first
    @State private var incoming: String?

    var body: some View {
        Group {
            switch model.onboardingDone {
            case .none: Palette.night.ignoresSafeArea()
            case .some(false): OnboardingView()
            case .some(true):
                TabView(selection: $tab) {
                    NavigationStack { MapScreen() }.tabItem { Label(L("tab_map"), systemImage: "map") }.tag(0)
                    NavigationStack { PlacesView() }.tabItem { Label(L("tab_places"), systemImage: "mappin.and.ellipse") }.tag(1)
                    NavigationStack { CompassView() }.tabItem { Label(L("tab_compass"), systemImage: "safari") }.tag(2)
                    NavigationStack { RainView() }.tabItem { Label(L("tab_rain"), systemImage: "cloud.rain") }.tag(3)
                    NavigationStack { CalendarView() }.tabItem { Label(L("tab_calendar"), systemImage: "moon") }.tag(4)
                }
                .onAppear {
                    let a = UITabBarAppearance()
                    a.configureWithOpaqueBackground()
                    a.backgroundColor = UIColor(Palette.bar)
                    UITabBar.appearance().standardAppearance = a
                    UITabBar.appearance().scrollEdgeAppearance = a
                }
            }
        }
        .background(Palette.night.ignoresSafeArea())
        .onOpenURL { url in incoming = url.absoluteString }
        .sheet(item: Binding(get: { incoming.map { IdentifiedText(text: $0) } }, set: { incoming = $0?.text })) { item in
            NavigationStack { CoordsView(text: item.text).badiyaDestinations() }
        }
    }
}

struct IdentifiedText: Identifiable { let text: String; var id: String { text } }
