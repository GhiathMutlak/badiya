import SwiftUI
import BadiyaKit

let sdk = BadiyaSdk.shared

/// Live state shared by all screens: position, compass, today, recording.
@MainActor
final class AppModel: ObservableObject {
    @Published var location: LocationUi?
    @Published var heading = HeadingUi(degrees: 0, available: false)
    @Published var quality = "lost"
    @Published var today: TodayUi?
    @Published var now = Date()
    @Published var recording: RecordingUi?
    @Published var onboardingDone: Bool?

    private var watches: [Watch] = []
    private var ticker: Task<Void, Never>?

    init() {
        let catalog = Bundle.main.object(forInfoDictionaryKey: "BadiyaCatalogURL") as? String
            ?? "https://github.com/GhiathMutlak/badiya/releases/download/catalog/catalog.json"
        sdk.start(catalogUrl: catalog, proEnabled: false)
        today = sdk.today()
        watches = [
            sdk.watchLocation { v in MainActor.assumeIsolated { self.location = v.location } },
            sdk.watchHeading { v in MainActor.assumeIsolated { self.heading = v } },
            sdk.watchGpsQuality { v in MainActor.assumeIsolated { self.quality = v } },
            sdk.watchRecording { v in MainActor.assumeIsolated { self.recording = v } },
            sdk.watchOnboarding { v in MainActor.assumeIsolated { self.onboardingDone = v.on } },
        ]
        ticker = Task {
                while !Task.isCancelled {
                    self.now = Date()
                    if Int(self.now.timeIntervalSince1970) % 60 == 0 || self.today == nil { self.today = sdk.today() }
                    try? await Task.sleep(nanoseconds: 1_000_000_000)
                }
            }
    }

    deinit {
        watches.forEach { $0.cancel() }
        ticker?.cancel()
    }
}

/// The latest value of a shared Kotlin flow, for SwiftUI. Stops watching when released.
@MainActor
final class Live<T>: ObservableObject {
    @Published private(set) var value: T
    private var watch: Watch?

    init(_ initial: T) { value = initial }

    /// `begin` starts the watch with the callback it is given, e.g. `{ sdk.watchTracks(onEach: $0) }`.
    func start(_ begin: (@escaping (T) -> Void) -> Watch) {
        watch?.cancel()
        watch = begin { [weak self] v in
            MainActor.assumeIsolated { self?.value = v }
        }
    }

    func stop() { watch?.cancel(); watch = nil }

    deinit { watch?.cancel() }
}

/// The places a screen can push to.
enum Route: Hashable {
    case navigate(lat: Double, lon: Double, name: String)
    case trackback(trackId: String)
    case recording
    case car
    case coords(text: String)
    case sky
    case tracks
    case track(id: String)
    case packs
    case settings
    case newPlace(lat: Double, lon: Double)
    case editPlace(id: String, name: String, lat: Double, lon: Double)
}

extension View {
    func badiyaDestinations() -> some View {
        navigationDestination(for: Route.self) { route in
            switch route {
            case let .navigate(lat, lon, name): NavigateView(target: (lat, lon), name: name, trackId: nil)
            case let .trackback(id): NavigateView(target: nil, name: "", trackId: id)
            case .recording: RecordingView()
            case .car: CarView()
            case let .coords(text): CoordsView(text: text)
            case .sky: SkyView()
            case .tracks: TracksView()
            case let .track(id): TrackDetailView(trackId: id)
            case .packs: PacksView()
            case .settings: SettingsView()
            case let .newPlace(lat, lon): PlaceEditorView(placeId: nil, name: "", lat: lat, lon: lon)
            case let .editPlace(id, name, lat, lon): PlaceEditorView(placeId: id, name: name, lat: lat, lon: lon)
            }
        }
        .toolbarBackground(Palette.night, for: .navigationBar)
        .toolbarColorScheme(.dark, for: .navigationBar)
    }
}

extension DistanceUi { var display: String { "\(ltr(value)) \(unit)" } }
