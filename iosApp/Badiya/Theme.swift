import SwiftUI

/// "ليل البادية": the night palette from the approved v2 design.
enum Palette {
    static let night = Color(hex: 0x121B33)
    static let night2 = Color(hex: 0x1C2744)
    static let bar = Color(hex: 0x172039)
    static let hairline = Color(hex: 0x25304F)
    static let track = Color(hex: 0x2C3958)
    static let outline = Color(hex: 0x3A476A)
    static let selected = Color(hex: 0x2A3656)
    static let star = Color(hex: 0xEEF0F5)
    static let ash = Color(hex: 0x9AA3BA)
    static let ashLight = Color(hex: 0xC9CEDC)
    static let sadu = Color(hex: 0xC4402A)
    static let saduLight = Color(hex: 0xF0A08F)
    static let turquoise = Color(hex: 0x4CC2B0)
    static let turquoiseLight = Color(hex: 0x7FD8CA)
    static let turquoiseInk = Color(hex: 0x0E2A27)
    static let sand = Color(hex: 0xD9C29A)
    static let sandInk = Color(hex: 0x1A1408)
    static let sandLight = Color(hex: 0xE6D4B0)
    static let land = Color(hex: 0x1A2440)
    static let sky = Color(hex: 0x0F1730)
}

extension Color {
    init(hex: UInt32) {
        self.init(red: Double((hex >> 16) & 0xFF) / 255, green: Double((hex >> 8) & 0xFF) / 255, blue: Double(hex & 0xFF) / 255)
    }
}

enum Typeface {
    static func kufi(_ size: CGFloat, _ weight: Font.Weight = .semibold) -> Font { .custom("Reem Kufi", size: size).weight(weight) }
    static func readex(_ size: CGFloat, _ weight: Font.Weight = .regular) -> Font { .custom("Readex Pro", size: size).weight(weight) }
    static let screenTitle = kufi(28, .bold)
    static let sheetTitle = kufi(26, .bold)
    static let name = kufi(20)
    static let nameLarge = kufi(24)
    static let body = readex(15)
    static let bodyLarge = readex(16)
    static let label = readex(13)
    static let caption = readex(12)
    static let button = readex(15, .semibold)
    static let number = readex(22, .semibold)
    static let numberLarge = readex(34, .semibold)
}

/// Localized string from the shared table (tools/strings.py).
func L(_ key: String, _ args: CVarArg...) -> String {
    let format = NSLocalizedString(key, comment: "")
    return args.isEmpty ? format : String(format: format, arguments: args)
}

/// Keeps numbers and coordinates left to right inside Arabic text.
func ltr(_ s: String) -> String { "\u{2066}\(s)\u{2069}" }

struct BigButtonStyle: ButtonStyle {
    enum Kind { case go, record, outline, quiet, danger, sand }
    var kind: Kind = .go
    var height: CGFloat = 52

    func makeBody(configuration: Configuration) -> some View {
        let (bg, fg, border): (Color, Color, Color?) = {
            switch kind {
            case .go: return (Palette.turquoise, Palette.turquoiseInk, nil)
            case .record: return (Palette.sadu, .white, nil)
            case .sand: return (Palette.sand, Palette.sandInk, nil)
            case .quiet: return (Palette.night2, Palette.star, nil)
            case .outline: return (.clear, Palette.star, Palette.outline)
            case .danger: return (.clear, Palette.saduLight, Palette.sadu.opacity(0.5))
            }
        }()
        return configuration.label
            .font(Typeface.button)
            .foregroundStyle(fg)
            .frame(maxWidth: .infinity, minHeight: height)
            .background(RoundedRectangle(cornerRadius: height >= 56 ? 16 : 14).fill(bg))
            .overlay { if let border { RoundedRectangle(cornerRadius: height >= 56 ? 16 : 14).stroke(border, lineWidth: 1) } }
            .opacity(configuration.isPressed ? 0.8 : 1)
    }
}

struct Chip: View {
    let title: String
    let selected: Bool
    var sand = false
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            Text(title)
                .font(Typeface.readex(13, selected ? .semibold : .regular))
                .foregroundStyle(selected ? (sand ? Palette.sandInk : Palette.star) : Palette.ashLight)
                .padding(.horizontal, 14).frame(height: 34)
                .background(Capsule().fill(selected ? (sand ? Palette.sand : Palette.selected) : Palette.bar))
                .overlay(Capsule().stroke(selected ? .clear : Palette.outline, lineWidth: 1))
        }
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

struct ProgressLine: View {
    let value: Double
    var color: Color = Palette.sand
    var track: Color = Palette.hairline
    var height: CGFloat = 4
    var body: some View {
        GeometryReader { g in
            ZStack(alignment: .leading) {
                Capsule().fill(track)
                Capsule().fill(color).frame(width: g.size.width * min(max(value, 0), 1))
            }
        }.frame(height: height)
    }
}

/// An up arrow turned to the target. Never mirrored in Arabic.
struct DirectionArrow: View {
    let degrees: Double
    var size: CGFloat = 26
    var color: Color = Palette.turquoise
    var body: some View {
        Image(systemName: "arrow.up")
            .font(.system(size: size * 0.8, weight: .bold))
            .foregroundStyle(color)
            .rotationEffect(.degrees(degrees))
            .frame(width: size, height: size)
            .environment(\.layoutDirection, .leftToRight)
            .accessibilityHidden(true)
    }
}

struct Card<Content: View>: View {
    @ViewBuilder let content: Content
    var body: some View {
        content.frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 16).padding(.vertical, 14)
            .background(RoundedRectangle(cornerRadius: 14).fill(Palette.night2))
    }
}

struct GpsChip: View {
    let quality: String // "strong" | "weak" | "lost"
    let accuracy: String?
    var body: some View {
        let (bg, fg, label): (Color, Color, String) = {
            switch quality {
            case "strong": return (Palette.turquoise.opacity(0.14), Palette.turquoiseLight, L("gps_strong"))
            case "weak": return (Palette.sand.opacity(0.14), Palette.sand, L("gps_weak"))
            default: return (Palette.sadu.opacity(0.18), Palette.saduLight, L("gps_lost"))
            }
        }()
        HStack(spacing: 8) {
            Circle().fill(quality == "strong" ? fg : .clear).overlay(Circle().stroke(fg, lineWidth: 2)).frame(width: 9, height: 9)
            Text(label).font(Typeface.readex(13, .medium))
            if let accuracy, quality != "lost" { Text(ltr(accuracy)).font(Typeface.readex(13, .medium)) }
        }
        .foregroundStyle(fg).padding(.horizontal, 12).frame(height: 32)
        .background(Capsule().fill(bg))
    }
}

struct Stat: View {
    let label: String
    let value: String
    var unit: String? = nil
    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(label).font(Typeface.caption).foregroundStyle(Palette.ash)
            HStack(alignment: .lastTextBaseline, spacing: 4) {
                Text(ltr(value)).font(Typeface.number).foregroundStyle(Palette.star)
                if let unit { Text(unit).font(Typeface.readex(14)).foregroundStyle(Palette.ashLight) }
            }
        }
    }
}

struct ScreenTitle: View {
    let title: String
    var body: some View {
        Text(title).font(Typeface.screenTitle).foregroundStyle(Palette.star)
    }
}

struct EmptyStateView: View {
    let title: String
    let message: String
    var action: String? = nil
    var onAction: () -> Void = {}
    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(title).font(Typeface.name).foregroundStyle(Palette.star)
            Text(message).font(Typeface.body).foregroundStyle(Palette.ashLight)
            if let action { Button(action, action: onAction).buttonStyle(BigButtonStyle()).padding(.top, 6) }
        }.padding(24)
    }
}
