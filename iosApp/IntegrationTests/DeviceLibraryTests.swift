import Foundation
import XCTest
@testable import Limusic

final class DeviceLibraryTests: XCTestCase {
    func testMetadataOverridesFilename() {
        let labels = DeviceSong.labels(name: "Other - Name", title: "  Track ", artist: " Artist ")
        XCTAssertEqual(labels.0, "Track")
        XCTAssertEqual(labels.1, "Artist")
        let fallback = DeviceSong.labels(name: "Group - Title - Remix", title: nil, artist: nil)
        XCTAssertEqual(fallback.0, "Title - Remix")
        XCTAssertEqual(fallback.1, "Group")
        XCTAssertTrue(DeviceSong.labels(name: "01 - Song", title: nil, artist: nil).1.isEmpty)
    }

    func testLocalFilenamesCannotEscapeTheirDirectory() {
        XCTAssertTrue(DeviceSong.validExtension("m4a"))
        for name in ["", "../flac", "a/b", "mp3?token", "wave.", "toolongextension"] {
            XCTAssertFalse(DeviceSong.validExtension(name))
        }
    }

    func testBrokenImportLeavesNoLibraryEntry() async throws {
        let folder = FileManager.default.temporaryDirectory.appending(path: UUID().uuidString)
        let target = folder.appending(path: "Imports")
        let store = DeviceAudioStore(directory: target)
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        defer { try? FileManager.default.removeItem(at: folder) }
        let file = folder.appending(path: "invalid.m4a")
        try Data([1, 2, 3]).write(to: file)
        do {
            try await store.importFile(file)
            XCTFail("Non-audio was accepted")
        } catch {
            let songs = try await store.songs()
            XCTAssertTrue(songs.isEmpty)
            XCTAssertTrue(try FileManager.default.contentsOfDirectory(atPath: target.path).isEmpty)
            XCTAssertEqual(try Data(contentsOf: file), Data([1, 2, 3]))
        }
    }

    func testStoredImportSurvivesReloadAndCanBeRemoved() async throws {
        let folder = FileManager.default.temporaryDirectory.appending(path: UUID().uuidString)
        defer { try? FileManager.default.removeItem(at: folder) }
        let fixture = try XCTUnwrap(Bundle(for: Self.self).url(forResource: "overlong-aac", withExtension: "m4a"))
        let store = DeviceAudioStore(directory: folder)
        try await store.importFile(fixture)
        let reloaded = DeviceAudioStore(directory: folder)
        let saved = try await reloaded.songs()
        XCTAssertEqual(saved.count, 1)
        let song = try XCTUnwrap(saved.first)
        XCTAssertTrue(FileManager.default.fileExists(atPath: folder.appending(path: song.filename).path))
        try await reloaded.remove(song)
        let empty = try await store.songs()
        XCTAssertTrue(empty.isEmpty)
        XCTAssertTrue(FileManager.default.fileExists(atPath: fixture.path))
    }
}
