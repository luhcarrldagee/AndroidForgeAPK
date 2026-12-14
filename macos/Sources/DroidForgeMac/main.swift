import Cocoa

final class DroidForgeApp: NSObject, NSApplicationDelegate {
    private var window: NSWindow!
    private var output: NSTextView!
    private var status: NSTextField!
    private var deviceField: NSTextField!
    private let cyan = NSColor(calibratedRed: 0.12, green: 0.78, blue: 0.96, alpha: 1)

    func applicationDidFinishLaunching(_ notification: Notification) {
        let app = NSApplication.shared
        app.setActivationPolicy(.regular)
        buildWindow()
        window.makeKeyAndOrderFront(nil)
        app.activate(ignoringOtherApps: true)
        log("DroidForge Beta for macOS\nIntel x86_64 • macOS 10.13 High Sierra target\n\nConnect an Android device with USB debugging enabled, or boot it into Fastboot mode.")
        refreshDevices(nil)
    }

    private func buildWindow() {
        window = NSWindow(contentRect: NSRect(x: 0, y: 0, width: 900, height: 650),
                          styleMask: [.titled, .closable, .miniaturizable, .resizable],
                          backing: .buffered, defer: false)
        window.title = "DroidForge Beta — macOS"
        window.center()
        window.backgroundColor = NSColor(calibratedWhite: 0.055, alpha: 1)

        let root = NSStackView()
        root.orientation = .vertical
        root.spacing = 12
        root.edgeInsets = NSEdgeInsets(top: 18, left: 18, bottom: 18, right: 18)
        root.translatesAutoresizingMaskIntoConstraints = false
        window.contentView?.addSubview(root)
        NSLayoutConstraint.activate([
            root.leadingAnchor.constraint(equalTo: window.contentView!.leadingAnchor),
            root.trailingAnchor.constraint(equalTo: window.contentView!.trailingAnchor),
            root.topAnchor.constraint(equalTo: window.contentView!.topAnchor),
            root.bottomAnchor.constraint(equalTo: window.contentView!.bottomAnchor)
        ])

        let heading = NSTextField(labelWithString: "DROIDFORGE  /  COMMAND CENTER")
        heading.font = NSFont.boldSystemFont(ofSize: 23)
        heading.textColor = cyan
        root.addArrangedSubview(heading)

        let sub = NSTextField(labelWithString: "Android ROM • Recovery • Firmware • Device service")
        sub.textColor = NSColor.lightGray
        root.addArrangedSubview(sub)

        status = NSTextField(labelWithString: "STATUS: Checking ADB and Fastboot…")
        status.textColor = NSColor.systemGreen
        root.addArrangedSubview(status)

        deviceField = NSTextField(string: "Device codename (optional, e.g. boston or bluejay)")
        deviceField.placeholderString = "Device codename"
        root.addArrangedSubview(deviceField)

        let actions = NSStackView()
        actions.orientation = .horizontal
        actions.distribution = .fillEqually
        actions.spacing = 8
        addButton("Refresh ADB", to: actions, action: #selector(refreshDevices(_:)))
        addButton("Fastboot Devices", to: actions, action: #selector(fastbootDevices(_:)))
        addButton("Device Properties", to: actions, action: #selector(deviceProperties(_:)))
        root.addArrangedSubview(actions)

        let downloads = NSStackView()
        downloads.orientation = .horizontal
        downloads.distribution = .fillEqually
        downloads.spacing = 8
        addButton("ROM Sources", to: downloads, action: #selector(openROMs(_:)))
        addButton("Recovery Sources", to: downloads, action: #selector(openRecoveries(_:)))
        addButton("Firmware & Images", to: downloads, action: #selector(openFirmware(_:)))
        root.addArrangedSubview(downloads)

        let tools = NSStackView()
        tools.orientation = .horizontal
        tools.distribution = .fillEqually
        tools.spacing = 8
        addButton("ADB Platform Tools", to: tools, action: #selector(openADB(_:)))
        addButton("Fastboot Guide", to: tools, action: #selector(openFastboot(_:)))
        addButton("Clear Log", to: tools, action: #selector(clearLog(_:)))
        root.addArrangedSubview(tools)

        output = NSTextView()
        output.isEditable = false
        output.isRichText = false
        output.font = NSFont.monospacedSystemFont(ofSize: 12, weight: .regular)
        output.textColor = NSColor(calibratedRed: 0.72, green: 0.9, blue: 0.94, alpha: 1)
        output.backgroundColor = NSColor(calibratedWhite: 0.025, alpha: 1)
        let scroll = NSScrollView()
        scroll.hasVerticalScroller = true
        scroll.documentView = output
        root.addArrangedSubview(scroll)
        scroll.heightAnchor.constraint(greaterThanOrEqualToConstant: 300).isActive = true
    }

    private func addButton(_ title: String, to stack: NSStackView, action: Selector) {
        let button = NSButton(title: title, target: self, action: action)
        button.bezelStyle = .rounded
        button.contentTintColor = cyan
        stack.addArrangedSubview(button)
    }

    private func executable(_ name: String) -> String? {
        let candidates = ["/opt/homebrew/bin/\(name)", "/usr/local/bin/\(name)", "/usr/bin/\(name)"]
        return candidates.first { FileManager.default.isExecutableFile(atPath: $0) }
    }

    @discardableResult private func run(_ name: String, _ args: [String]) -> String {
        guard let path = executable(name) else {
            let message = "\(name) not found. Install Android SDK Platform-Tools, then ensure \(name) is in PATH or /usr/local/bin."
            log(message)
            return message
        }
        let task = Process()
        task.launchPath = path
        task.arguments = args
        let pipe = Pipe()
        task.standardOutput = pipe
        task.standardError = pipe
        do {
            try task.run()
            let data = pipe.fileHandleForReading.readDataToEndOfFile()
            task.waitUntilExit()
            let text = String(data: data, encoding: .utf8) ?? "(No text output)"
            log("$ \(name) \(args.joined(separator: " "))\n\(text)")
            return text
        } catch {
            log("Could not launch \(name): \(error.localizedDescription)")
            return ""
        }
    }

    private func log(_ text: String) {
        let existing = output?.string ?? ""
        output?.string = existing + (existing.isEmpty ? "" : "\n\n") + text
        output?.scrollToEndOfDocument(nil)
    }

    @objc private func refreshDevices(_ sender: Any?) {
        let result = run("adb", ["devices", "-l"])
        status.stringValue = result.contains("\tdevice") ? "STATUS: ADB device detected" : "STATUS: No authorized ADB device"
    }
    @objc private func fastbootDevices(_ sender: Any?) {
        let result = run("fastboot", ["devices"])
        status.stringValue = result.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? "STATUS: No Fastboot device detected" : "STATUS: Fastboot device detected"
    }
    @objc private func deviceProperties(_ sender: Any?) {
        _ = run("adb", ["shell", "getprop"])
    }
    @objc private func open(_ address: String) {
        if let url = URL(string: address) { NSWorkspace.shared.open(url) }
    }
    @objc private func openROMs(_ sender: Any?) {
        let code = deviceField.stringValue.trimmingCharacters(in: .whitespacesAndNewlines)
        if !code.isEmpty && code != "Device codename (optional, e.g. boston or bluejay)" {
            open("https://github.com/search?q=\(code.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? code)+android+rom&type=repositories")
        } else { open("https://lineageos.org/") }
    }
    @objc private func openRecoveries(_ sender: Any?) {
        open("https://twrp.me/Devices/")
    }
    @objc private func openFirmware(_ sender: Any?) {
        let code = deviceField.stringValue.trimmingCharacters(in: .whitespacesAndNewlines)
        if !code.isEmpty && code != "Device codename (optional, e.g. boston or bluejay)" {
            open("https://github.com/search?q=\(code.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? code)+firmware+boot.img&type=repositories")
        } else { open("https://developers.google.com/android/images") }
    }
    @objc private func openADB(_ sender: Any?) { open("https://developer.android.com/tools/releases/platform-tools") }
    @objc private func openFastboot(_ sender: Any?) { open("https://source.android.com/docs/setup/build/adb") }
    @objc private func clearLog(_ sender: Any?) { output.string = "" }
}

let application = NSApplication.shared
let delegate = DroidForgeApp()
application.delegate = delegate
application.run()
