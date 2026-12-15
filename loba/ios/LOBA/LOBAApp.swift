import SwiftUI

/// The L.O.B.A app on iPhone: the setup for its keyboard. Nothing here
/// sends anything anywhere.
@main
struct LOBAApp: App {
    var body: some Scene {
        WindowGroup {
            SetupView()
        }
    }
}

struct SetupView: View {
    var body: some View {
        NavigationStack {
            List {
                Section {
                    Text("Talk, glide or type. Your words stay on your iPhone.")
                        .font(.body)
                }
                Section("Set up the keyboard") {
                    Step(number: 1, text: "Open Settings, then General, then Keyboard, then Keyboards.")
                    Step(number: 2, text: "Tap Add New Keyboard, then choose L.O.B.A Keyboard.")
                    Step(number: 3, text: "Tap L.O.B.A Keyboard, then turn on Allow Full Access.")
                }
                Section {
                    Text("Full Access lets the keyboard use the microphone for voice typing. It never sends what you type or say anywhere. Typing works without it, but voice needs it.")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                }
            }
            .navigationTitle("L.O.B.A")
        }
    }
}

private struct Step: View {
    let number: Int
    let text: String

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Text("\(number)")
                .font(.headline)
                .frame(width: 24, height: 24)
                .background(Circle().fill(.quaternary))
            Text(text)
        }
        .padding(.vertical, 4)
    }
}
