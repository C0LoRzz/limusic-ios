import AVFoundation
import ComposeApp
import CoreImage
import UIKit

final class RoomCodes: NSObject, RoomCodeHost {
    static let shared = RoomCodes()
    private let context = CIContext()

    func preview(events: RoomCodeEvents) -> UIView {
        RoomCamera(events: events)
    }

    func modules(text: String) -> String? {
        guard let filter = CIFilter(name: "CIQRCodeGenerator") else { return nil }
        filter.setValue(Data(text.utf8), forKey: "inputMessage")
        filter.setValue("H", forKey: "inputCorrectionLevel")
        guard let output = filter.outputImage else { return nil }
        let size = Int(output.extent.width)
        guard (21...192).contains(size), output.extent.height == output.extent.width else { return nil }
        var pixels = [UInt8](repeating: 255, count: size * size)
        pixels.withUnsafeMutableBytes { buffer in
            context.render(output, toBitmap: buffer.baseAddress!, rowBytes: size,
                           bounds: output.extent, format: .L8, colorSpace: CGColorSpaceCreateDeviceGray())
        }
        // Detect Core Image's border instead of assuming a fixed quiet zone or row orientation.
        guard let start = pixels.firstIndex(where: { $0 < 128 }) else { return nil }
        let border = start / size
        let width = size - 2 * border
        guard (21...177).contains(width), (width - 21) % 4 == 0 else { return nil }
        func dark(_ x: Int, _ y: Int) -> Bool { pixels[(border + y) * size + border + x] < 128 }
        func finder(_ left: Int, _ top: Int) -> Bool {
            for y in 0..<7 {
                for x in 0..<7 {
                    let ring = max(abs(x - 3), abs(y - 3))
                    if dark(left + x, top + y) != (ring != 2) { return false }
                }
            }
            return true
        }
        let far = width - 7
        guard finder(0, 0), finder(0, far) else { return nil }
        let flipped = !finder(far, 0)
        guard !flipped || finder(far, far) else { return nil }
        var result = [UInt8]()
        result.reserveCapacity(width * width)
        for y in 0..<width {
            for x in 0..<width { result.append(dark(x, flipped ? width - 1 - y : y) ? 49 : 48) }
        }
        return String(decoding: result, as: UTF8.self)
    }
}

private final class RoomCamera: UIView, AVCaptureMetadataOutputObjectsDelegate {
    private let session: AVCaptureSession
    private let queue = DispatchQueue(label: "Limusic room camera", qos: .userInitiated)
    private let events: RoomCodeEvents
    private var configured = false
    private let preview: AVCaptureVideoPreviewLayer

    init(events: RoomCodeEvents) {
        self.events = events
        let capture = AVCaptureSession()
        session = capture
        preview = AVCaptureVideoPreviewLayer(session: capture)
        super.init(frame: .zero)
        preview.videoGravity = .resizeAspectFill
        layer.addSublayer(preview)
        let center = NotificationCenter.default
        center.addObserver(self, selector: #selector(updateCapture), name: UIApplication.didBecomeActiveNotification, object: nil)
        center.addObserver(self, selector: #selector(stopCapture), name: UIApplication.willResignActiveNotification, object: nil)
    }

    required init?(coder: NSCoder) { return nil }

    override func layoutSubviews() {
        super.layoutSubviews()
        preview.frame = bounds
        let angle: CGFloat
        switch window?.windowScene?.interfaceOrientation {
        case .landscapeLeft: angle = 180
        case .landscapeRight: angle = 0
        case .portraitUpsideDown: angle = 270
        default: angle = 90
        }
        if let connection = preview.connection, connection.isVideoRotationAngleSupported(angle) {
            connection.videoRotationAngle = angle
        }
    }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        updateCapture()
    }

    @objc private func stopCapture() {
        queue.async { [session] in if session.isRunning { session.stopRunning() } }
    }

    @objc private func updateCapture() {
        guard window != nil, UIApplication.shared.applicationState == .active else { stopCapture(); return }
        queue.async { [weak self] in
            guard let self else { return }
            if !configured {
                guard configure() else {
                    DispatchQueue.main.async { [weak self] in self?.events.failed() }
                    return
                }
                configured = true
            }
            if !session.isRunning { session.startRunning() }
            DispatchQueue.main.async { [weak self] in self?.setNeedsLayout() }
        }
    }

    private func configure() -> Bool {
        guard AVCaptureDevice.authorizationStatus(for: .video) == .authorized,
              let device = AVCaptureDevice.default(for: .video),
              let input = try? AVCaptureDeviceInput(device: device),
              session.canAddInput(input) else { return false }
        session.beginConfiguration()
        defer { session.commitConfiguration() }
        session.addInput(input)
        let output = AVCaptureMetadataOutput()
        guard session.canAddOutput(output) else { session.removeInput(input); return false }
        session.addOutput(output)
        guard output.availableMetadataObjectTypes.contains(.qr) else {
            session.removeOutput(output)
            session.removeInput(input)
            return false
        }
        output.setMetadataObjectsDelegate(self, queue: .main)
        output.metadataObjectTypes = [.qr]
        return true
    }

    func metadataOutput(_ output: AVCaptureMetadataOutput, didOutput metadataObjects: [AVMetadataObject],
                        from connection: AVCaptureConnection) {
        guard window != nil, UIApplication.shared.applicationState == .active else { return }
        for case let code as AVMetadataMachineReadableCodeObject in metadataObjects {
            if let text = code.stringValue { events.found(text: text); break }
        }
    }

    deinit {
        NotificationCenter.default.removeObserver(self)
        let activeSession = session
        queue.async { if activeSession.isRunning { activeSession.stopRunning() } }
    }
}
