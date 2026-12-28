import Foundation
import SwiftUI
import ComposeApp

struct ShellTab: Identifiable, Equatable {
    let id: String
    let title: String

    var symbol: String {
        switch id {
        case "home": return "house"
        case "search": return "magnifyingglass"
        case "library": return "square.stack"
        case "liked_songs": return "heart"
        case "mix": return "waveform"
        case "playlists": return "music.note.list"
        case "albums": return "square.stack.fill"
        case "artists": return "music.mic"
        case "downloads": return "arrow.down.circle"
        case "podcasts": return "antenna.radiowaves.left.and.right"
        case "files": return "folder"
        default: return "music.note"
        }
    }
}

struct ShellSnapshot: Equatable {
    var tabs: [ShellTab] = []
    var selected = ""
    var visible = false
    var dark = true
    var accent: Int32 = 0
    var compact = false

    var tint: Color {
        let value = UInt32(bitPattern: accent)
        return Color(red: Double((value >> 16) & 255) / 255,
                     green: Double((value >> 8) & 255) / 255,
                     blue: Double(value & 255) / 255)
    }
}

// SwiftUI owns this state. The Kotlin collector retains only the weak forwarding observer.
final class ShellState: ObservableObject {
    @Published var snapshot = ShellSnapshot()
    lazy var navigation = ShellNavigation(observer: TabObserver(self))

    private final class TabObserver: NSObject, ShellObserver {
        weak var owner: ShellState?
        init(_ owner: ShellState) { self.owner = owner; super.init() }

        func render(keys: [String], titles: [String], selected: String, visible: Bool,
                    dark: Bool, accent: Int32, compact: Bool) {
            let tabs = zip(keys, titles).map { ShellTab(id: $0.0, title: $0.1) }
            let next = ShellSnapshot(tabs: tabs, selected: selected, visible: visible,
                                     dark: dark, accent: accent, compact: compact)
            DispatchQueue.main.async { [weak self] in
                guard let owner = self?.owner, owner.snapshot != next else { return }
                owner.snapshot = next
            }
        }
    }
}

struct LimusicShell: View {
    @StateObject private var shell = ShellState()
    @State private var showingFiles = false
    @Environment(\.horizontalSizeClass) private var size
    private var state: ShellSnapshot { shell.snapshot }
    private var wide: Bool { size == .regular }
    private var tabs: [ShellTab] {
        state.tabs + [ShellTab(id: "files", title: String(localized: "Files"))]
    }

    var body: some View {
        HStack(spacing: 0) {
            if wide && state.visible {
                VStack(alignment: .leading, spacing: 20) {
                    Text("Limusic")
                        .font(.title.bold()).padding(.horizontal, 14)
                        .accessibilityAddTraits(.isHeader)
                    ScrollView {
                        VStack(spacing: 6) {
                            ForEach(tabs) { tab in item(tab, sidebar: true) }
                        }
                    }
                }
                .padding(.horizontal, 10)
                .padding(.top, 24)
                .frame(width: 186)
                .background(.regularMaterial)
                Divider()
            }

            // Keep a single controller mounted across rotations, sheets, and tab changes.
            VStack(spacing: 0) {
                ComposeRoot(navigation: shell.navigation)
                    .ignoresSafeArea(.container, edges: state.visible && !wide ? [.top] : [.top, .bottom])
                if !wide && state.visible {
                    Divider()
                    HStack(spacing: 0) {
                        ForEach(tabs) { tab in item(tab, sidebar: false) }
                    }
                    .padding(.horizontal, 4)
                    .background(.regularMaterial)
                }
            }
        }
        .background(state.dark ? Color.black : Color.white)
        .tint(state.tint)
        .preferredColorScheme(state.dark ? .dark : .light)
        .sheet(isPresented: $showingFiles) {
            DeviceLibrary(navigation: shell.navigation)
                .tint(state.tint)
                .presentationDragIndicator(.visible)
        }
    }

    private func item(_ tab: ShellTab, sidebar: Bool) -> some View {
        let active = tab.id == state.selected
        return Button {
            if tab.id == "files" { showingFiles = true }
            else { shell.navigation.select(key: tab.id) }
        } label: {
            let layout = sidebar ? AnyLayout(HStackLayout(spacing: 12)) : AnyLayout(VStackLayout(spacing: 4))
            layout {
                Image(systemName: tab.symbol)
                    .font(.system(size: 20, weight: active ? .semibold : .regular))
                    .symbolVariant(active ? .fill : .none)
                    .frame(width: 25, height: 23)
                if sidebar || (!state.compact && tabs.count <= 5) {
                    Text(tab.title)
                        .font(sidebar ? .subheadline : .caption2)
                        .fontWeight(active ? .semibold : .regular)
                        .lineLimit(1).minimumScaleFactor(0.72)
                }
            }
            .padding(.horizontal, sidebar ? 12 : 1)
            .frame(maxWidth: .infinity, minHeight: sidebar || state.compact ? 46 : 56,
                   alignment: sidebar ? .leading : .center)
            .foregroundStyle(active ? state.tint : Color.secondary)
            .background(active && sidebar ? state.tint.opacity(0.13) : .clear,
                        in: RoundedRectangle(cornerRadius: 12, style: .continuous))
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(tab.title)
        .accessibilityAddTraits(active ? .isSelected : [])
        .accessibilityIdentifier("limusic.tab." + tab.id)
    }
}
