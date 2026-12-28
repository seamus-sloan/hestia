import Shared
import SwiftUI

@main struct HestiaApp: SwiftUI.App {
    var body: some SwiftUI.Scene {
        WindowGroup {
            SharedScreen().ignoresSafeArea()
        }
    }
}

private struct SharedScreen: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}
