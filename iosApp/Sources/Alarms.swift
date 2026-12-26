import ActivityKit
import AlarmKit
import AppIntents
import Shared
import SwiftUI

/// The alarm clock of iOS 26 for Kotlin (shared/…/phone/IosRinger.kt): AlarmKit only exists in Swift.
final class Clock: AlarmClock {
    private var busy: Task<Void, Never>?

    var there: Bool { if #available(iOS 26, *) { true } else { false } }
    var allowed: Bool { if #available(iOS 26, *) { AlarmManager.shared.authorizationState == .authorized } else { false } }
    var refused: Bool { if #available(iOS 26, *) { AlarmManager.shared.authorizationState == .denied } else { false } }

    func ask(done: @escaping (KotlinBoolean) -> Void) {
        guard #available(iOS 26, *) else { return done(KotlinBoolean(bool: false)) }
        Task { @MainActor in
            let state = try? await AlarmManager.shared.requestAuthorization()
            done(KotlinBoolean(bool: state == .authorized))
        }
    }

    /// One after the other, so an older list never comes on top of a newer one.
    func set(alarms: [IosAlarm], done: @escaping () -> Void) {
        guard #available(iOS 26, *), allowed else { return done() }
        Task { @MainActor in
            let before = busy
            busy = Task { @MainActor in
                await before?.value
                await apply(alarms)
                done()
            }
        }
    }

    @available(iOS 26, *) @MainActor
    private func apply(_ alarms: [IosAlarm]) async {
        let old = (try? AlarmManager.shared.alarms) ?? []
        let ids = Set(alarms.map(\.id))
        for alarm in old where alarm.state != .alerting && !ids.contains(alarm.id.uuidString) { try? AlarmManager.shared.cancel(id: alarm.id) }
        for alarm in alarms where !old.contains(where: { $0.id.uuidString == alarm.id }) { // the first ones first: iOS has a maximum
            guard let id = UUID(uuidString: alarm.id) else { continue }
            _ = try? await AlarmManager.shared.schedule(id: id, configuration: alarm.configuration)
        }
    }
}

@available(iOS 26, *)
private struct Nothing: AlarmMetadata {}

private extension Color {
    /// The blue of optijd, light enough to read on black and dark enough under white letters.
    static let bell = Color(red: 0.36, green: 0.55, blue: 1)
}

@available(iOS 26, *)
private extension IosAlarm {
    var configuration: AlarmManager.AlarmConfiguration<Nothing> {
        let more = awake.map { AlarmButton(text: $0.asIs, textColor: .white, systemImageName: "sun.max.fill") }
        let alert: AlarmPresentation.Alert
        if #available(iOS 26.1, *) {
            alert = .init(title: title.asIs, secondaryButton: more, secondaryButtonBehavior: more == nil ? nil : .custom)
        } else {
            let end = AlarmButton(text: stop.asIs, textColor: .white, systemImageName: "stop.fill")
            alert = .init(title: title.asIs, stopButton: end, secondaryButton: more, secondaryButtonBehavior: more == nil ? nil : .custom)
        }
        return .alarm(
            schedule: .fixed(Date(timeIntervalSince1970: at)),
            attributes: AlarmAttributes(presentation: AlarmPresentation(alert: alert), metadata: Nothing(), tintColor: .bell),
            secondaryIntent: more == nil ? nil : Awake(id: id, step: step)
        )
    }
}

private extension String {
    /// Kotlin has it in your language already.
    var asIs: LocalizedStringResource { LocalizedStringResource(stringLiteral: self) }
}

/// "Ik ben wakker": this alarm stops, and the extra ones of the same step don't come any more.
@available(iOS 26, *)
struct Awake: LiveActivityIntent {
    static let title: LocalizedStringResource = "optijd"
    static let isDiscoverable = false

    @Parameter(title: "id") var id: String
    @Parameter(title: "step") var step: String

    init() {}
    init(id: String, step: String) {
        self.id = id
        self.step = step
    }

    @MainActor
    func perform() async throws -> some IntentResult {
        if let id = UUID(uuidString: id) { try? AlarmManager.shared.stop(id: id) }
        await withCheckedContinuation { next in optijd.awake(step: step) { next.resume() } }
        return .result()
    }
}
