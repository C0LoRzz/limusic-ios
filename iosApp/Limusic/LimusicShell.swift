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
    @Published var showingFiles = false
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

        func openFiles() {
            DispatchQueue.main.async { [weak self] in
                self?.owner?.showingFiles = true
            }
        }
    }
}

struct LimusicShell: View {
    @StateObject private var shell = ShellState()
    @Environment(\.horizontalSizeClass) private var size
    private var state: ShellSnapshot { shell.snapshot }
    private var wide: Bool { size == .regular }
    private var tabs: [ShellTab] {
        state.tabs + [ShellTab(id: "files", title: String(localized: "Files"))]
    }

    var body: some View {
        ZStack {
            // Keep a single controller mounted across rotations, Split View resizing, sheets, and tab changes.
            // On regular-width iPad, Compose renders the desktop sidebar, floating panels, and bottom player bar.
            VStack(spacing: 0) {
                ComposeRoot(navigation: shell.navigation)
                    .ignoresSafeArea(.container, edges: state.visible && !wide ? [.top] : [.top, .bottom])
                if !wide && state.visible {
                    Divider()
                    HStack(spacing: 0) {
                        ForEach(tabs) { tab in item(tab) }
                    }
                    .padding(.horizontal, 4)
                    .background(.regularMaterial)
                }
            }

            if wide {
                // Hardware keyboard shortcuts for the iPad desktop shell. Only Cmd-modified keys
                // are bound so typing inside Search and text fields is never intercepted.
                Group {
                    Button("") { shell.navigation.shortcut(command: "search") }
                        .keyboardShortcut("k", modifiers: .command)
                    Button("") { shell.navigation.shortcut(command: "lyrics") }
                        .keyboardShortcut("l", modifiers: .command)
                    Button("") { shell.navigation.shortcut(command: "queue") }
                        .keyboardShortcut("u", modifiers: .command)
                    Button("") { shell.navigation.shortcut(command: "fullscreen") }
                        .keyboardShortcut(.return, modifiers: .command)
                    Button("") { shell.navigation.shortcut(command: "next") }
                        .keyboardShortcut(.rightArrow, modifiers: .command)
                    Button("") { shell.navigation.shortcut(command: "previous") }
                        .keyboardShortcut(.leftArrow, modifiers: .command)
                }
                .opacity(0)
                .frame(width: 0, height: 0)
                .accessibilityHidden(true)
            }
        }
        .background(state.dark ? Color.black : Color.white)
        .tint(state.tint)
        .preferredColorScheme(state.dark ? .dark : .light)
        .sheet(isPresented: $shell.showingFiles) {
            DeviceLibrary(navigation: shell.navigation)
                .tint(state.tint)
                .presentationDragIndicator(.visible)
        }
    }

    private func item(_ tab: ShellTab) -> some View {
        let active = tab.id == state.selected
        return Button {
            if tab.id == "files" { shell.showingFiles = true }
            else { shell.navigation.select(key: tab.id) }
        } label: {
            VStack(spacing: 4) {
                Image(systemName: tab.symbol)
                    .font(.system(size: 20, weight: active ? .semibold : .regular))
                    .symbolVariant(active ? .fill : .none)
                    .frame(width: 25, height: 23)
                if !state.compact && tabs.count <= 5 {
                    Text(tab.title)
                        .font(.caption2)
                        .fontWeight(active ? .semibold : .regular)
                        .lineLimit(1).minimumScaleFactor(0.72)
                }
            }
            .padding(.horizontal, 1)
            .frame(maxWidth: .infinity, minHeight: state.compact ? 46 : 56, alignment: .center)
            .foregroundStyle(active ? state.tint : Color.secondary)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(tab.title)
        .accessibilityAddTraits(active ? .isSelected : [])
        .accessibilityIdentifier("limusic.tab." + tab.id)
    }
}
