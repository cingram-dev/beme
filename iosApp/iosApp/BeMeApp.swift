import SwiftUI

@main
struct BeMeApp: App {
    var body: some Scene {
        WindowGroup {
            ContentView()
                .tint(BeMeTheme.champagneGold)
                .preferredColorScheme(.light)
        }
    }
}
