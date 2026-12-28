import CoreImage
import XCTest
@testable import Limusic

final class RoomCodesTests: XCTestCase {
    @MainActor func testGeneratedModuleGridDecodesAsRoomLink() throws {
        let link = "limusic://listen?room=TEST0001"
        let bits = try XCTUnwrap(RoomCodes.shared.modules(text: link))
        let side = Int(sqrt(Double(bits.utf8.count)))
        XCTAssertEqual(side * side, bits.utf8.count)
        let width = side + 8
        var bytes = Data(repeating: 255, count: width * width)
        for (index, bit) in bits.utf8.enumerated() where bit == 49 {
            bytes[(index / side + 4) * width + index % side + 4] = 0
        }
        let provider = try XCTUnwrap(CGDataProvider(data: bytes as CFData))
        let image = try XCTUnwrap(CGImage(width: width, height: width, bitsPerComponent: 8,
            bitsPerPixel: 8, bytesPerRow: width, space: CGColorSpaceCreateDeviceGray(),
            bitmapInfo: CGBitmapInfo(rawValue: CGImageAlphaInfo.none.rawValue), provider: provider,
            decode: nil, shouldInterpolate: false, intent: .defaultIntent))
        let enlarged = CIImage(cgImage: image).samplingNearest().transformed(by: .init(scaleX: 8, y: 8))
        let detector = try XCTUnwrap(CIDetector(ofType: CIDetectorTypeQRCode, context: nil, options: nil))
        let result = detector.features(in: enlarged).compactMap { ($0 as? CIQRCodeFeature)?.messageString }
        XCTAssertEqual(result, [link])
    }
}
