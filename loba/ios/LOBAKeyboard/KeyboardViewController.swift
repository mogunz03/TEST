import UIKit
import Speech
import AVFoundation

/// The L.O.B.A keyboard on iPhone. Typing works with no permissions. The mic
/// needs Full Access, which the keyboard asks for only to listen.
///
/// Speech is turned into text on the device: recognition is required to be
/// on-device, so audio never leaves the phone. Nothing is stored.
final class KeyboardViewController: UIInputViewController {

    private let rows = [
        Array("qwertyuiop"),
        Array("asdfghjkl"),
        Array("zxcvbnm"),
    ]
    private var shifted = false
    private let stack = UIStackView()
    private let statusLabel = UILabel()
    private var micButton: UIButton?

    private let recognizer = SFSpeechRecognizer(locale: Locale(identifier: "en-US"))
    private let audio = AVAudioEngine()
    private var request: SFSpeechAudioBufferRecognitionRequest?
    private var task: SFSpeechRecognitionTask?
    /// The text already typed for this listen, so partial results replace it.
    private var typedSoFar = ""

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = UIColor(red: 0.05, green: 0.06, blue: 0.07, alpha: 1)
        build()
    }

    private func build() {
        stack.axis = .vertical
        stack.spacing = 8
        stack.distribution = .fillEqually
        stack.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(stack)
        NSLayoutConstraint.activate([
            stack.topAnchor.constraint(equalTo: view.topAnchor, constant: 8),
            stack.leadingAnchor.constraint(equalTo: view.leadingAnchor, constant: 4),
            stack.trailingAnchor.constraint(equalTo: view.trailingAnchor, constant: -4),
            stack.bottomAnchor.constraint(equalTo: view.bottomAnchor, constant: -8),
        ])

        statusLabel.font = .systemFont(ofSize: 13)
        statusLabel.textColor = .lightGray
        statusLabel.textAlignment = .center
        statusLabel.text = hasFullAccess ? "" : "Turn on Allow Full Access for voice"
        stack.addArrangedSubview(statusLabel)

        for (i, row) in rows.enumerated() {
            let line = UIStackView()
            line.axis = .horizontal
            line.spacing = 6
            line.distribution = .fillEqually
            if i == 2 {
                line.addArrangedSubview(key("⇧") { [weak self] in self?.toggleShift() })
            }
            for c in row {
                line.addArrangedSubview(key(String(c)) { [weak self] in self?.type(String(c)) })
            }
            if i == 2 {
                line.addArrangedSubview(key("⌫") { [weak self] in self?.deleteBack() })
            }
            stack.addArrangedSubview(line)
        }

        let bottom = UIStackView()
        bottom.axis = .horizontal
        bottom.spacing = 6
        bottom.distribution = .fill
        if needsInputModeSwitchKey {
            bottom.addArrangedSubview(key("🌐") { [weak self] in self?.advanceToNextInputMode() })
        }
        let mic = key("🎙") { [weak self] in self?.toggleListening() }
        micButton = mic
        bottom.addArrangedSubview(mic)
        let space = key("space") { [weak self] in self?.type(" ") }
        bottom.addArrangedSubview(space)
        bottom.addArrangedSubview(key("return") { [weak self] in self?.textDocumentProxy.insertText("\n") })
        stack.addArrangedSubview(bottom)

        // The space bar takes the most width, the others keep their size.
        space.widthAnchor.constraint(greaterThanOrEqualTo: bottom.widthAnchor, multiplier: 0.4).isActive = true
    }

    private func key(_ title: String, action: @escaping () -> Void) -> UIButton {
        let b = UIButton(type: .system, primaryAction: UIAction { _ in action() })
        b.setTitle(title, for: .normal)
        b.titleLabel?.font = .systemFont(ofSize: 20)
        b.setTitleColor(.white, for: .normal)
        b.backgroundColor = UIColor(white: 0.16, alpha: 1)
        b.layer.cornerRadius = 8
        return b
    }

    // MARK: typing

    private func type(_ s: String) {
        let out = shifted && s.count == 1 ? s.uppercased() : s
        textDocumentProxy.insertText(out)
        if shifted && s.count == 1 && s.first?.isLetter == true {
            shifted = false
            rebuildLetters()
        }
    }

    private func deleteBack() {
        textDocumentProxy.deleteBackward()
    }

    private func toggleShift() {
        shifted.toggle()
        rebuildLetters()
    }

    private func rebuildLetters() {
        stack.arrangedSubviews.forEach { $0.removeFromSuperview() }
        build()
    }

    // MARK: voice

    private func toggleListening() {
        if audio.isRunning {
            stopListening()
        } else {
            startListening()
        }
    }

    private func startListening() {
        guard hasFullAccess else {
            statusLabel.text = "Turn on Allow Full Access for voice"
            return
        }
        SFSpeechRecognizer.requestAuthorization { [weak self] status in
            DispatchQueue.main.async {
                guard let self else { return }
                guard status == .authorized else {
                    self.statusLabel.text = "Allow speech recognition in Settings"
                    return
                }
                self.beginRecording()
            }
        }
    }

    private func beginRecording() {
        guard let recognizer, recognizer.isAvailable, recognizer.supportsOnDeviceRecognition else {
            statusLabel.text = "Voice isn't available on this iPhone yet"
            return
        }
        let req = SFSpeechAudioBufferRecognitionRequest()
        req.requiresOnDeviceRecognition = true
        req.shouldReportPartialResults = true
        request = req
        typedSoFar = ""

        let input = audio.inputNode
        input.removeTap(onBus: 0)
        input.installTap(onBus: 0, bufferSize: 1024, format: input.outputFormat(forBus: 0)) { buffer, _ in
            req.append(buffer)
        }
        do {
            try AVAudioSession.sharedInstance().setCategory(.record, mode: .measurement, options: .duckOthers)
            try AVAudioSession.sharedInstance().setActive(true, options: .notifyOthersOnDeactivation)
            audio.prepare()
            try audio.start()
        } catch {
            statusLabel.text = "Couldn't start the microphone"
            return
        }

        statusLabel.text = "Listening…"
        task = recognizer.recognitionTask(with: req) { [weak self] result, error in
            DispatchQueue.main.async {
                guard let self else { return }
                if let result {
                    self.replaceTyped(with: result.bestTranscription.formattedString)
                    if result.isFinal { self.stopListening() }
                }
                if error != nil { self.stopListening() }
            }
        }
    }

    /// Swap what this listen typed so far for the newest guess.
    private func replaceTyped(with text: String) {
        for _ in typedSoFar { textDocumentProxy.deleteBackward() }
        textDocumentProxy.insertText(text)
        typedSoFar = text
    }

    private func stopListening() {
        audio.stop()
        audio.inputNode.removeTap(onBus: 0)
        request?.endAudio()
        task?.cancel()
        request = nil
        task = nil
        typedSoFar = ""
        statusLabel.text = ""
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
    }
}
