import Foundation

public enum NovaIntent: String, Codable, Sendable {
    case createReminder
    case clarifyFollowUp
    case cancelExisting
    case queryToday
    case wakeOnly
    case unknown
}

public struct NovaReminder: Identifiable, Codable, Equatable, Sendable {
    public let id: UUID
    public var title: String
    public var scheduledAt: Date
    public var timezoneId: String
    public var recurrenceRule: String?
    public var isCompleted: Bool
    public var createdAt: Date

    public init(
        id: UUID = UUID(),
        title: String,
        scheduledAt: Date,
        timezoneId: String = TimeZone.current.identifier,
        recurrenceRule: String? = nil,
        isCompleted: Bool = false,
        createdAt: Date = Date()
    ) {
        self.id = id
        self.title = title
        self.scheduledAt = scheduledAt
        self.timezoneId = timezoneId
        self.recurrenceRule = recurrenceRule
        self.isCompleted = isCompleted
        self.createdAt = createdAt
    }
}

public struct InterpretedRequest: Sendable {
    public let rawUtterance: String
    public let intent: NovaIntent
    public let cleanTask: String?
    public let scheduledAt: Date?
    public let missingInfo: [String]
    public let confidence: Double
    public let spokenResponse: String
}
