import Foundation
import ComposeApp
import SwiftUI
import UniformTypeIdentifiers

struct DeviceLibrary: View {
    let navigation: ShellNavigation
    @Environment(\.dismiss) private var dismiss
    @State private var songs = [DeviceSong]()
    @State private var query = ""
    @State private var grouping = Grouping.songs
    @State private var picking = false
    @State private var importing = false
    @State private var removing: DeviceSong?
    @State private var failure: String?

    enum Grouping: String, CaseIterable {
        case songs = "Songs", artists = "Artists", albums = "Albums"
    }

    private var filtered: [DeviceSong] {
        songs.filter { song in
            query.isEmpty || [song.title, song.artist, song.album].contains { $0.localizedCaseInsensitiveContains(query) }
        }
    }

    var body: some View {
        NavigationStack {
            Group {
                if songs.isEmpty {
                    ContentUnavailableView {
                        Label("On My Device", systemImage: "music.note.house")
                    } description: {
                        Text("Import audio from Files. Limusic keeps a copy here for offline listening.")
                    } actions: {
                        Button("Import Audio") { picking = true }.buttonStyle(.borderedProminent)
                    }
                } else {
                    List {
                        Picker("Group by", selection: $grouping) {
                            ForEach(Grouping.allCases, id: \.self) { group in
                                Text(LocalizedStringKey(group.rawValue)).tag(group)
                            }
                        }.pickerStyle(.segmented).listRowInsets(EdgeInsets())
                        if grouping == .songs {
                            rows(filtered)
                        } else {
                            let groups = Dictionary(grouping: filtered) { song in
                                grouping == .artists ? song.displayArtist :
                                    (song.album.isEmpty ? String(localized: "Unknown Album") : song.album)
                            }
                            ForEach(groups.keys.sorted(), id: \.self) { key in
                                NavigationLink {
                                    List { rows(groups[key] ?? []) }.navigationTitle(key)
                                } label: {
                                    Label(key, systemImage: grouping == .artists ? "person" : "square.stack")
                                }
                            }
                        }
                    }
                    .searchable(text: $query, prompt: "Search imported music")
                }
            }
            .navigationTitle("On My Device")
            .toolbar {
                ToolbarItem(placement: .confirmationAction) { Button("Done") { dismiss() } }
                ToolbarItem(placement: .primaryAction) {
                    Button { picking = true } label: { Label("Import Audio", systemImage: "plus") }
                }
            }
            .disabled(importing)
            .overlay { if importing { ProgressView("Importing…").padding().background(.regularMaterial, in: .rect(cornerRadius: 16)) } }
            .interactiveDismissDisabled(importing)
            .task { await reload() }
            .fileImporter(isPresented: $picking, allowedContentTypes: [.audio], allowsMultipleSelection: true) { result in
                switch result {
                case .failure(let error): failure = error.localizedDescription
                case .success(let urls):
                    importing = true
                    Task {
                        defer { importing = false }
                        var rejected = [String]()
                        for url in urls {
                            do { try await DeviceAudioStore.shared.importFile(url) }
                            catch { rejected.append(url.lastPathComponent + " — " + error.localizedDescription) }
                        }
                        await reload()
                        if !rejected.isEmpty { failure = rejected.joined(separator: "\n") }
                    }
                }
            }
            .alert("Local audio", isPresented: Binding(get: { failure != nil }, set: { if !$0 { failure = nil } })) {
                Button("OK") { failure = nil }
            } message: { Text(failure ?? "") }
            .confirmationDialog("Remove the imported copy? The original file will stay in Files.",
                isPresented: Binding(get: { removing != nil }, set: { if !$0 { removing = nil } }),
                titleVisibility: .visible, presenting: removing) { song in
                Button("Remove Copy", role: .destructive) {
                    Task {
                        do { try await DeviceAudioStore.shared.remove(song) }
                        catch { failure = error.localizedDescription }
                        await reload()
                    }
                }
            }
        }
    }

    @ViewBuilder private func rows(_ tracks: [DeviceSong]) -> some View {
        ForEach(tracks.indices, id: \.self) { index in
            let track = tracks[index]
            Button {
                let queue = tracks.map { item in
                    let cover = DeviceAudioStore.folder.appending(path: item.id.uuidString + ".art")
                    return ImportedAudio(filename: item.filename, title: item.title, artist: item.artist,
                        album: item.album, seconds: Int32(item.seconds),
                        cover: FileManager.default.fileExists(atPath: cover.path) ? cover.absoluteString : "")
                }
                if navigation.play(songs: queue, index: Int32(index)) { dismiss() }
                else { failure = String(localized: "Couldn’t start the queue.") }
            } label: {
                HStack(spacing: 12) {
                    Image(systemName: "music.note").foregroundStyle(.tint)
                        .frame(width: 40, height: 40).background(.quaternary, in: .rect(cornerRadius: 8))
                    VStack(alignment: .leading, spacing: 4) {
                        Text(track.title).fontWeight(.medium)
                        Text(track.displayArtist).font(.subheadline).foregroundStyle(.secondary)
                    }.lineLimit(1)
                    Spacer()
                    Text(String(format: "%d:%02d", track.seconds / 60, track.seconds % 60))
                        .font(.caption.monospacedDigit()).foregroundStyle(.secondary)
                }
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .swipeActions {
                Button("Remove", role: .destructive) { removing = track }
            }
        }
    }

    private func reload() async {
        do { songs = try await DeviceAudioStore.shared.songs() }
        catch { failure = error.localizedDescription }
    }
}
