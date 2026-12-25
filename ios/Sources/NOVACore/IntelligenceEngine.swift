import Foundation

/// Deterministic offline-safe reminder intelligence engine for iOS (mirrors Android NovaIntelligenceEngine).
public enum NovaIntelligenceEngine {
    public static func interpret(_ rawText: String, now: Date = Date(), calendar: Calendar = .current) -> InterpretedRequest {
        let trimmed = rawText.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.isEmpty {
            return InterpretedRequest(
                rawUtterance: rawText,
                intent: .unknown,
                cleanTask: nil,
                scheduledAt: nil,
                missingInfo: ["task", "time"],
                confidence: 0,
                spokenResponse: "I didn't catch that. What reminder should I set?"
            )
        }

        let lower = trimmed.lowercased()
        if lower == "nova" || lower == "hey nova" {
            return InterpretedRequest(
                rawUtterance: rawText,
                intent: .wakeOnly,
                cleanTask: nil,
                scheduledAt: nil,
                missingInfo: [],
                confidence: 1.0,
                spokenResponse: "Listening."
            )
        }

        var working = trimmed
            .replacingOccurrences(of: #"(?i)^\s*(hey\s+|ok\s+|hi\s+)?nova[\s,.:;-]*"#, with: "", options: .regularExpression)
            .replacingOccurrences(of: #"(?i)^\s*((set|create|add|schedule)\s+(me\s+)?(a\s+)?reminder(\s+(to|for|about))?|remind\s+me(\s+(to|about))?)\s*"#, with: "", options: .regularExpression)
            .trimmingCharacters(in: .whitespacesAndNewlines)

        // Relative duration ("in 15 minutes", "after 2 hours")
        if let relRange = working.range(of: #"(?i)\b(in|after)\s+(\d+)\s+(minutes?|mins?|hours?|hrs?)\b"#, options: .regularExpression) {
            let phrase = String(working[relRange])
            let nums = phrase.components(separatedBy: CharacterSet.decimalDigits.inverted).compactMap { Int($0) }
            if let amount = nums.first, amount > 0 {
                let isHours = phrase.lowercased().contains("hour") || phrase.lowercased().contains("hr")
                let target = calendar.date(byAdding: isHours ? .hour : .minute, value: amount, to: now) ?? now
                working.removeSubrange(relRange)
                let clean = cleanTitle(working)
                return InterpretedRequest(
                    rawUtterance: rawText,
                    intent: .createReminder,
                    cleanTask: clean,
                    scheduledAt: target,
                    missingInfo: clean.isEmpty ? ["task"] : [],
                    confidence: clean.isEmpty ? 0.4 : 0.95,
                    spokenResponse: "Got it. \(clean) reminder set."
                )
            }
        }

        let clean = cleanTitle(working)
        return InterpretedRequest(
            rawUtterance: rawText,
            intent: .createReminder,
            cleanTask: clean.isEmpty ? nil : clean,
            scheduledAt: nil,
            missingInfo: ["time"],
            confidence: clean.isEmpty ? 0.25 : 0.65,
            spokenResponse: clean.isEmpty ? "What task and time should I set?" : "When should I remind you about \(clean.lowercased())?"
        )
    }

    private static func cleanTitle(_ raw: String) -> String {
        let stripped = raw
            .replacingOccurrences(of: #"\s+"#, with: " ", options: .regularExpression)
            .trimmingCharacters(in: .whitespacesAndNewlines)
            .replacingOccurrences(of: #"(?i)^(to|for|about|that)\s+"#, with: "", options: .regularExpression)
            .trimmingCharacters(in: CharacterSet(charactersIn: " .,;!?"))
        guard let first = stripped.first else { return "" }
        return first.uppercased() + stripped.dropFirst()
    }
}
