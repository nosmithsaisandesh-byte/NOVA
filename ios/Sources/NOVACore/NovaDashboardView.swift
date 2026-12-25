import SwiftUI
import UserNotifications
import AVFoundation

#if os(iOS)
/// Native SwiftUI NOVA Dashboard & Alert Shell for iOS.
/// Note: iOS does not permit continuous background wake-word mic capture or unlimited
/// foreground-service repeat loops; UserNotifications + foreground AVSpeechSynthesizer are used.
public struct NovaDashboardView: View {
    @State private var reminders: [NovaReminder] = []
    @State private var holdProgress: CGFloat = 0

    public init() {}

    public var body: some View {
        ZStack {
            Color(red: 0.02, green: 0.02, blue: 0.02).ignoresSafeArea()
            VStack(alignment: .leading, spacing: 16) {
                HStack {
                    Text("NOVA // NOSMITH.EXE")
                        .font(.system(.headline, design: .monospaced))
                        .foregroundColor(.white)
                    Spacer()
                    Text("iOS")
                        .font(.system(.caption, design: .monospaced))
                        .foregroundColor(Color(red: 1.0, green: 0.15, blue: 0.24))
                }
                .padding(.bottom, 8)

                if reminders.isEmpty {
                    Text("NO ACTIVE OBJECTIVES")
                        .font(.system(.subheadline, design: .monospaced))
                        .foregroundColor(.gray)
                        .frame(maxWidth: .infinity, alignment: .center)
                        .padding(.vertical, 48)
                } else {
                    List(reminders) { item in
                        VStack(alignment: .leading, spacing: 4) {
                            Text(item.title)
                                .font(.system(.body, design: .monospaced))
                                .foregroundColor(.white)
                            Text(item.scheduledAt.formatted(date: .abbreviated, time: .shortened))
                                .font(.system(.caption, design: .monospaced))
                                .foregroundColor(Color(red: 1.0, green: 0.15, blue: 0.24))
                        }
                        .listRowBackground(Color(red: 0.09, green: 0.09, blue: 0.09))
                    }
                    .scrollContentBackground(.hidden)
                }
            }
            .padding()
        }
    }
}
#endif
