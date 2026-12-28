import AVFoundation
import Foundation

struct DeviceSong: Codable, Identifiable, Equatable, Sendable {
    let id: UUID
    let ext: String
    let title: String
    let artist: String
    let album: String
    let seconds: Int

    var filename: String { id.uuidString + "." + ext }
    var displayArtist: String { artist.isEmpty ? String(localized: "Unknown Artist") : artist }

    static func validExtension(_ value: String) -> Bool {
        (1...10).contains(value.utf8.count) &&
        value.utf8.allSatisfy { (97...122).contains($0) || (48...57).contains($0) }
    }

    static func labels(name: String, title: String?, artist: String?) -> (String, String) {
        let parts = name.components(separatedBy: " - ")
        let guess = parts.count > 1 && Int(parts[0]) == nil
        let resolvedTitle = title?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let resolvedArtist = artist?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        return (resolvedTitle.isEmpty ? (guess ? parts.dropFirst().joined(separator: " - ") : name) : resolvedTitle,
                resolvedArtist.isEmpty && guess ? parts[0] : resolvedArtist)
    }
}

actor DeviceAudioStore {
    static let shared = DeviceAudioStore()
    static let folder = URL.documentsDirectory.appending(path: "ImportedAudio", directoryHint: .isDirectory)

    private let directory: URL
    private let files = FileManager.default
    init(directory: URL = DeviceAudioStore.folder) { self.directory = directory }

    // UUIDs, never absolute sandbox paths, survive a new install container after an upgrade.
    func songs() throws -> [DeviceSong] {
        try files.createDirectory(at: directory, withIntermediateDirectories: true)
        return try files.contentsOfDirectory(at: directory, includingPropertiesForKeys: nil)
            .filter { $0.pathExtension == "json" }
            .compactMap { url -> DeviceSong? in
                guard let data = try? Data(contentsOf: url),
                      let song = try? JSONDecoder().decode(DeviceSong.self, from: data),
                      song.id.uuidString == url.deletingPathExtension().lastPathComponent,
                      DeviceSong.validExtension(song.ext), song.seconds >= 0,
                      song.seconds <= Int(Int32.max),
                      files.fileExists(atPath: directory.appending(path: song.filename).path) else { return nil }
                return song
            }
            .sorted { $0.title.localizedStandardCompare($1.title) == .orderedAscending }
    }

    func importFile(_ source: URL) async throws {
        let ext = source.pathExtension.lowercased()
        guard source.isFileURL, DeviceSong.validExtension(ext) else { throw CocoaError(.fileReadUnsupportedScheme) }
        try files.createDirectory(at: directory, withIntermediateDirectories: true)
        let id = UUID()
        let audio = directory.appending(path: id.uuidString + "." + ext)
        let cover = directory.appending(path: id.uuidString + ".art")
        let metadata = directory.appending(path: id.uuidString + ".json")
        let accessed = source.startAccessingSecurityScopedResource()
        defer { if accessed { source.stopAccessingSecurityScopedResource() } }
        do {
            var problem: NSError?
            var copied: Result<Void, Error>?
            NSFileCoordinator(filePresenter: nil).coordinate(readingItemAt: source, options: [], error: &problem) { url in
                copied = Result { try FileManager.default.copyItem(at: url, to: audio) }
            }
            if let problem { throw problem }
            guard let copied else { throw CocoaError(.fileReadUnknown) }
            try copied.get()
            let asset = AVURLAsset(url: audio)
            let playable = try await asset.load(.isPlayable)
            let tracks = try await asset.loadTracks(withMediaType: .audio)
            guard playable, !tracks.isEmpty else {
                throw CocoaError(.fileReadCorruptFile)
            }
            let length = try await asset.load(.duration).seconds
            guard length.isFinite, length > 0, length < Double(Int32.max) else { throw CocoaError(.fileReadCorruptFile) }
            let tags = (try? await asset.load(.commonMetadata)) ?? []
            func tag(_ key: AVMetadataKey) -> AVMetadataItem? { tags.first { $0.commonKey == key } }
            let title = try? await tag(.commonKeyTitle)?.load(.stringValue)
            let artist = try? await tag(.commonKeyArtist)?.load(.stringValue)
            let album = try? await tag(.commonKeyAlbumName)?.load(.stringValue)
            let labels = DeviceSong.labels(name: source.deletingPathExtension().lastPathComponent,
                                           title: title, artist: artist)
            if let data = try? await tag(.commonKeyArtwork)?.load(.dataValue), data.count <= 8 * 1024 * 1024 {
                try data.write(to: cover, options: .atomic)
            }
            let song = DeviceSong(id: id, ext: ext, title: labels.0, artist: labels.1,
                                  album: album ?? "", seconds: Int(length.rounded()))
            try Task.checkCancellation()
            // The metadata is the commit marker. Partial copies never appear as playable songs.
            try JSONEncoder().encode(song).write(to: metadata, options: .atomic)
        } catch {
            try? files.removeItem(at: audio)
            try? files.removeItem(at: cover)
            throw error
        }
    }

    func remove(_ song: DeviceSong) throws {
        guard DeviceSong.validExtension(song.ext) else { throw CocoaError(.fileReadCorruptFile) }
        for name in [song.filename, song.id.uuidString + ".art", song.id.uuidString + ".json"] {
            let url = directory.appending(path: name)
            if files.fileExists(atPath: url.path) { try files.removeItem(at: url) }
        }
    }
}
