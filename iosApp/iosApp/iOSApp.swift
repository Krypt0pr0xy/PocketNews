import SwiftUI
import UIKit
import Shared

/// Registers the background refresh and the notification handler at launch (iOS requires this early).
class AppDelegate: NSObject, UIApplicationDelegate {
    func application(_ application: UIApplication, didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        IosApp.shared.setup()
        return true
    }
}

@main
struct PocketNewsApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) var appDelegate
    @Environment(\.scenePhase) private var phase

    var body: some Scene {
        WindowGroup {
            ComposeView()
                .ignoresSafeArea()
                .onChange(of: phase) { p in
                    if p == .active { IosApp.shared.onResume() }
                }
        }
    }
}

/// The shared Compose Multiplatform UI (same screens as on Android).
struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        IosAppKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
