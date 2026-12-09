import ExpoModulesCore
import UIKit

/// The iOS side of `@useletterbox/react-native`: hands each call to the
/// Letterbox SDK, which shows the chat on native screens.
///
/// Calls from JavaScript arrive on its own thread, and the SDK lives on the
/// main thread, so each call is passed to the main queue, in the order
/// JavaScript made them.
public class LetterboxModule: Module {
    /// What JavaScript reads on its own thread.
    private let shared = Shared()

    public func definition() -> ModuleDefinition {
        let shared = self.shared

        Name("Letterbox")
        Events("onUnreadChange")

        Function("configure") { [weak self] (appKey: String, options: [String: Any]) in
            shared.configured = true
            Self.onMain {
                Letterbox.setWrapper(name: "expo", version: "1.2.2")
                var settings = Letterbox.Options()
                if let base = options["baseUrl"] as? String, let url = URL(string: base) { settings.baseURL = url }
                settings.locale = options["locale"] as? String
                if let ask = options["askForNotifications"] as? Bool { settings.askForNotifications = ask }
                if let badge = options["manageBadge"] as? Bool { settings.manageBadge = badge }
                settings.theme = Self.theme(options["theme"] as? [String: Any])
                Letterbox.configure(appKey: appKey, options: settings)
                shared.unread = Letterbox.unreadCount
                Letterbox.onUnreadChange = { count in
                    shared.unread = count
                    self?.sendEvent("onUnreadChange", ["count": count])
                }
            }
        }

        Function("identify") { (identity: [String: Any]) in
            guard let id = identity["id"] as? String else { return }
            let hash = identity["hash"] as? String
            let name = identity["name"] as? String
            let email = identity["email"] as? String
            Self.onMain { Letterbox.identify(id: id, hash: hash, name: name, email: email) }
        }

        Function("setAttributes") { (attributes: [String: Any]) in
            Self.onMain { Letterbox.setAttributes(attributes) }
        }

        Function("removeAttributes") { (keys: [String]) in
            Self.onMain { Letterbox.removeAttributes(keys) }
        }

        Function("setLabels") { (labels: [String]) in
            Self.onMain { Letterbox.setLabels(labels) }
        }

        Function("show") { (conversationId: String?) throws in
            guard shared.configured else { throw NotConfiguredException() }
            Self.onMain { Letterbox.show(conversationId: conversationId) }
        }

        Function("setTheme") { (theme: [String: Any]) in
            Self.onMain { Letterbox.theme = Self.theme(theme) }
        }

        Function("getUnreadCount") { () -> Int in
            shared.unread
        }

        Function("setPushToken") { (token: String) in
            Self.onMain { Letterbox.setPushToken(token) }
        }

        Function("logout") {
            Self.onMain { Letterbox.logout() }
        }

        AsyncFunction("deleteData") { () async throws in
            try await Letterbox.deleteData()
        }
    }

    private static func onMain(_ work: @escaping @MainActor () -> Void) {
        DispatchQueue.main.async { MainActor.assumeIsolated(work) }
    }

    /// The theme from JavaScript: hex colors (with dark versions), a font, a logo's name.
    @MainActor
    static func theme(_ values: [String: Any]?) -> LetterboxTheme {
        var theme = LetterboxTheme()
        guard let values else { return theme }
        func color(_ key: String) -> UIColor? {
            guard let light = values[key] as? String else { return nil }
            return UIColor.pair(light: light, dark: values["\(key)Dark"] as? String)
        }
        theme.accentColor = color("accentColor")
        theme.onAccentColor = color("onAccentColor")
        theme.teamBubbleColor = color("teamBubbleColor")
        theme.teamTextColor = color("teamTextColor")
        theme.backgroundColor = color("backgroundColor")
        theme.fontName = values["fontFamily"] as? String
        if let logo = values["logo"] as? String { theme.logo = UIImage(named: logo) }
        switch values["bubbles"] as? String {
        case "tails": theme.bubbles = .tails
        case "rounded": theme.bubbles = .rounded
        default: break
        }
        switch values["appearance"] as? String {
        case "system": theme.appearance = .system
        case "light": theme.appearance = .light
        case "dark": theme.appearance = .dark
        default: break
        }
        return theme
    }
}

/// Values both threads read and write.
final class Shared: @unchecked Sendable {
    private let lock = NSLock()
    private var _unread = 0
    private var _configured = false

    var unread: Int {
        get { lock.withLock { _unread } }
        set { lock.withLock { _unread = newValue } }
    }

    var configured: Bool {
        get { lock.withLock { _configured } }
        set { lock.withLock { _configured = newValue } }
    }
}

final class NotConfiguredException: Exception, @unchecked Sendable {
    override var reason: String { "Call Letterbox.configure() before Letterbox.show()." }
}
