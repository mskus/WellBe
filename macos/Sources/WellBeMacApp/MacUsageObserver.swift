import AppKit
import CoreGraphics
import Foundation
import WellBeCore

public struct MacUsageSample {
    public let bundleId: String
    public let appName: String
    public let domain: String? // Only populated if user explicitly enables browser domain tracking
    public let seconds: Int
}

/// Native macOS AppKit usage observer.
/// Tracks active computer time reliably without restricted Screen Time / FamilyControls entitlements:
/// - Frontmost application changes via NSWorkspace
/// - System sleep/wake, screen sleep/wake, and session lock/unlock events
/// - Idle detection via CGEventSource (excludes idle periods > 180s)
/// - Optional browser domain extraction (OFF by default, skips Private/Incognito, strips to bare hostname only)
public final class MacUsageObserver {
    public var onActiveSample: ((MacUsageSample) -> Void)?
    public var onStatusChange: ((String) -> Void)?

    private var settings: MacTrackingSettings = MacTrackingSettings()
    private var timer: Timer?
    private var isSleepingOrLocked = false
    private var currentBundleId: String?
    private var currentAppName: String?
    private let tickIntervalSeconds: TimeInterval = 15
    private let idleThresholdSeconds: TimeInterval = 180

    private var observers: [NSObjectProtocol] = []

    public init() {}

    public func start(with settings: MacTrackingSettings) {
        self.settings = settings
        stop()

        let nc = NSWorkspace.shared.notificationCenter

        observers.append(nc.addObserver(forName: NSWorkspace.didActivateApplicationNotification, object: nil, queue: .main) { [weak self] note in
            guard let app = note.userInfo?[NSWorkspace.applicationUserInfoKey] as? NSRunningApplication else { return }
            self?.currentBundleId = app.bundleIdentifier
            self?.currentAppName = app.localizedName
        })

        observers.append(nc.addObserver(forName: NSWorkspace.willSleepNotification, object: nil, queue: .main) { [weak self] _ in
            self?.isSleepingOrLocked = true
            self?.onStatusChange?("Sistem uykuda (süre duraklatıldı)")
        })

        observers.append(nc.addObserver(forName: NSWorkspace.didWakeNotification, object: nil, queue: .main) { [weak self] _ in
            self?.isSleepingOrLocked = false
            self?.refreshFrontmostApp()
            self?.onStatusChange?("Aktif gözlem sürüyor")
        })

        observers.append(nc.addObserver(forName: NSWorkspace.screensDidSleepNotification, object: nil, queue: .main) { [weak self] _ in
            self?.isSleepingOrLocked = true
            self?.onStatusChange?("Ekran uykuda (süre duraklatıldı)")
        })

        observers.append(nc.addObserver(forName: NSWorkspace.screensDidWakeNotification, object: nil, queue: .main) { [weak self] _ in
            self?.isSleepingOrLocked = false
            self?.refreshFrontmostApp()
            self?.onStatusChange?("Aktif gözlem sürüyor")
        })

        observers.append(nc.addObserver(forName: NSWorkspace.sessionDidResignActiveNotification, object: nil, queue: .main) { [weak self] _ in
            self?.isSleepingOrLocked = true
            self?.onStatusChange?("Oturum kilitli (süre duraklatıldı)")
        })

        observers.append(nc.addObserver(forName: NSWorkspace.sessionDidBecomeActiveNotification, object: nil, queue: .main) { [weak self] _ in
            self?.isSleepingOrLocked = false
            self?.refreshFrontmostApp()
            self?.onStatusChange?("Aktif gözlem sürüyor")
        })

        refreshFrontmostApp()

        timer = Timer.scheduledTimer(withTimeInterval: tickIntervalSeconds, repeats: true) { [weak self] _ in
            self?.recordTick()
        }
        onStatusChange?(settings.paused ? "Kullanım takibi duraklatıldı" : "Aktif gözlem sürüyor")
    }

    public func updateSettings(_ newSettings: MacTrackingSettings) {
        self.settings = newSettings
        onStatusChange?(newSettings.paused ? "Kullanım takibi duraklatıldı" : "Aktif gözlem sürüyor")
    }

    public func stop() {
        timer?.invalidate()
        timer = nil
        let nc = NSWorkspace.shared.notificationCenter
        observers.forEach { nc.removeObserver($0) }
        observers.removeAll()
    }

    private func refreshFrontmostApp() {
        if let app = NSWorkspace.shared.frontmostApplication {
            currentBundleId = app.bundleIdentifier
            currentAppName = app.localizedName
        }
    }

    private func recordTick() {
        guard !settings.paused, !isSleepingOrLocked else { return }

        let idleSeconds = CGEventSource.secondsSinceLastEventType(.combinedSessionState, eventType: .anyInputEventType)
        guard idleSeconds < idleThresholdSeconds else {
            onStatusChange?("Boşta (\(Int(idleSeconds)) sn) — aktif süreye eklenmiyor")
            return
        }

        if currentBundleId == nil {
            refreshFrontmostApp()
        }
        guard let bundleId = currentBundleId, let appName = currentAppName else { return }
        guard !settings.excludedBundleIds.contains(bundleId) else { return }

        // Optional browser domain lookup: strictly opt-in, skips private/incognito, bare host only.
        var host: String? = nil
        if settings.enableBrowserDomainTracking {
            let extracted = extractBrowserHostIfPermitted(bundleId: bundleId)
            if let domain = extracted, !settings.excludedDomains.contains(domain) {
                host = domain
            }
        }

        onStatusChange?("Aktif: \(appName)")
        onActiveSample?(MacUsageSample(
            bundleId: bundleId,
            appName: appName,
            domain: host,
            seconds: Int(tickIntervalSeconds)
        ))
    }

    /// Uses Apple Events only when explicitly opted-in by the user.
    /// Extracts ONLY the hostname (never full URL, query string, or page title) and ignores Private/Incognito windows.
    private func extractBrowserHostIfPermitted(bundleId: String) -> String? {
        let scriptSource: String?
        switch bundleId {
        case "com.apple.Safari":
            scriptSource = """
            tell application "Safari"
                if (count of windows) = 0 then return ""
                set w to front window
                if (name of w) contains "Private" or (name of w) contains "Özel" then return ""
                return URL of current tab of w
            end tell
            """
        case "com.google.Chrome", "com.brave.Browser", "company.thebrowser.Browser":
            let appName = bundleId == "com.google.Chrome" ? "Google Chrome"
                : (bundleId == "com.brave.Browser" ? "Brave Browser" : "Arc")
            scriptSource = """
            tell application "\(appName)"
                if (count of windows) = 0 then return ""
                set w to front window
                if (mode of w) is "incognito" then return ""
                return URL of active tab of w
            end tell
            """
        default:
            scriptSource = nil
        }

        guard let source = scriptSource, let script = NSAppleScript(source: source) else {
            return nil
        }
        var err: NSDictionary?
        let result = script.executeAndReturnError(&err)
        guard err == nil, let rawUrl = result.stringValue, !rawUrl.isEmpty else {
            return nil
        }
        // Strip everything except bare hostname (no path, no query params, no title).
        return URL(string: rawUrl)?.host?.lowercased().replacingOccurrences(of: "^www\\.", with: "", options: .regularExpression)
    }
}
