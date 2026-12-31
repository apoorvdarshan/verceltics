import Foundation
import StoreKit

/// Apple lets an app stay on sale in China mainland without an AI filing only if
/// people there can't generate AI content with it. The app has no AI of its own,
/// but the API explorers could reach a provider's AI models, so those requests
/// are refused for that storefront. Everything else works as usual.
nonisolated enum RegionalAvailability {
    static let aiMessage = "AI requests aren't available in China mainland."

    /// Whether the request must be refused. The storefront is only looked up for AI requests.
    static func refusesAIRequest(
        method: String,
        path: String,
        storefront: () async -> String? = { await Storefront.current?.countryCode }
    ) async -> Bool {
        guard isAIRequest(method: method, path: path) else { return false }
        return await storefront() == "CHN"
    }

    /// Requests that run a model, or set up something that does. Reading lists and
    /// settings of AI products isn't one.
    static func isAIRequest(method: String, path: String) -> Bool {
        let withoutQuery = path.prefix { $0 != "?" && $0 != "#" }
        let decoded = withoutQuery.removingPercentEncoding ?? String(withoutQuery)
        let normalized = "/" + decoded.lowercased().split(separator: "/").filter { $0 != "." }.joined(separator: "/") + "/"
        let runsModel = modelPaths.contains { normalized.range(of: $0, options: .regularExpression) != nil }
        if runsModel { return true }
        guard !["GET", "HEAD", "OPTIONS", "DELETE"].contains(method.uppercased()) else { return false }
        return productPaths.contains { normalized.range(of: $0, options: .regularExpression) != nil }
    }

    /// Refused with any method.
    private static let modelPaths = [
        "^/accounts/[^/]+/ai/run/",
        "/chat/completions/$",
    ]

    /// Refused when the request writes.
    private static let productPaths = [
        // Cloudflare
        "^/accounts/[^/]+/(ai|ai-search|ai-gateway|autorag)/",
        "^/accounts/[^/]+/browser-rendering/json/$",
        "^/accounts/[^/]+/stream/[^/]+/captions/[^/]+/generate/$",
        "^/accounts/[^/]+/realtime/kit/[^/]+/sessions/[^/]+/summary/$",
        "^/accounts/[^/]+/cloudforce-one/.+/generate/$",
        // DigitalOcean, and the model endpoints shared by several providers
        "^/v2/(gen-ai|dedicated-inferences)/",
        "^/(v2/)?(api/)?v1/(completions|responses|messages|embeddings|images/generations|audio|videos|rerank|async-invoke|batches)/",
        // Netlify
        "^/(sites/[^/]+/)?agent_runner(s|_hooks)/",
    ]
}
