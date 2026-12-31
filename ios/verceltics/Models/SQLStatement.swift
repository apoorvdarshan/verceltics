import Foundation

enum SQLStatement {
    /// Whether the text is one statement that only reads. Anything unclear counts
    /// as a write.
    static func isReadOnly(_ sql: String) -> Bool {
        guard let statement = singleStatement(in: sql) else { return false }
        let keyword = statement.prefix { $0.isLetter }.lowercased()
        return keyword == "select" || keyword == "explain"
    }

    /// The statement without comments or its closing semicolon, or nil when the
    /// text is empty, unfinished or holds more than one statement.
    private static func singleStatement(in sql: String) -> String? {
        var statement = ""
        var hasEnded = false
        var rest = Substring(sql)

        while let character = rest.first {
            if rest.hasPrefix("--") {
                rest = rest.drop { !$0.isNewline }
                statement.append(" ")
                continue
            }
            if rest.hasPrefix("/*") {
                guard let end = rest.range(of: "*/") else { return nil }
                rest = rest[end.upperBound...]
                statement.append(" ")
                continue
            }
            if character.isWhitespace {
                statement.append(" ")
                rest = rest.dropFirst()
                continue
            }
            if hasEnded { return nil }
            if character == ";" {
                hasEnded = true
                rest = rest.dropFirst()
                continue
            }
            if let closing = closingQuote(for: character) {
                // A doubled quote inside the text reads as two quoted parts, which is fine here.
                guard let end = rest.dropFirst().firstIndex(of: closing) else { return nil }
                statement += rest[...end]
                rest = rest[rest.index(after: end)...]
                continue
            }
            statement.append(character)
            rest = rest.dropFirst()
        }
        let trimmed = statement.trimmingCharacters(in: .whitespaces)
        return trimmed.isEmpty ? nil : trimmed
    }

    private static func closingQuote(for character: Character) -> Character? {
        switch character {
        case "'", "\"", "`": character
        case "[": "]"
        default: nil
        }
    }
}
