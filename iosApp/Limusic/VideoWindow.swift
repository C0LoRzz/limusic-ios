import AVFoundation
import AVKit
import ComposeApp

/// Only the fullscreen surface is attached. The controller shares the existing AVPlayer.
final class VideoWindow: NSObject, VideoWindowHost, AVPictureInPictureControllerDelegate {
    static let shared = VideoWindow()

    private var controller: AVPictureInPictureController?
    private weak var layer: AVPlayerLayer?
    private var events: VideoWindowEvents?
    private var observation: NSKeyValueObservation?

    func attach(layer: AVPlayerLayer, events: VideoWindowEvents) {
        reset()
        guard AVPictureInPictureController.isPictureInPictureSupported(),
              let pip = AVPictureInPictureController(playerLayer: layer) else { return }
        self.layer = layer
        self.events = events
        controller = pip
        pip.delegate = self
        pip.canStartPictureInPictureAutomaticallyFromInline = true
        observation = pip.observe(\.isPictureInPicturePossible, options: [.initial, .new]) { [weak self] source, _ in
            DispatchQueue.main.async { [weak self] in self?.publish(source) }
        }
    }

    func detach(layer: AVPlayerLayer) {
        if self.layer === layer { reset() }
    }

    func start() {
        guard let pip = controller, pip.isPictureInPicturePossible, !pip.isPictureInPictureActive else { return }
        pip.startPictureInPicture()
    }

    private func publish(_ source: AVPictureInPictureController) {
        guard controller === source else { return }
        events?.changed(possible: source.isPictureInPicturePossible, active: source.isPictureInPictureActive)
    }

    private func reset() {
        observation = nil
        controller?.delegate = nil
        if let pip = controller, pip.isPictureInPictureActive { pip.stopPictureInPicture() }
        controller = nil
        layer = nil
        events?.changed(possible: false, active: false)
        events = nil
    }

    func pictureInPictureControllerDidStartPictureInPicture(_ source: AVPictureInPictureController) {
        publish(source)
    }

    func pictureInPictureControllerDidStopPictureInPicture(_ source: AVPictureInPictureController) {
        publish(source)
    }

    func pictureInPictureController(_ source: AVPictureInPictureController,
                                    failedToStartPictureInPictureWithError error: Error) {
        publish(source)
    }

    func pictureInPictureController(_ source: AVPictureInPictureController,
                                    restoreUserInterfaceForPictureInPictureStopWithCompletionHandler completion: @escaping (Bool) -> Void) {
        // The Compose fullscreen destination stays mounted until PiP exits.
        completion(controller === source && layer?.superlayer != nil)
    }
}
