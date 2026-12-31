import XCTest
@testable import verceltics

final class RegionalAvailabilityTests: XCTestCase {
    func testRequestsThatRunOrSetUpAModel() {
        for (method, path) in [
            ("POST", "/accounts/a1/ai/run/@cf/meta/llama-3-8b"),
            ("GET", "/accounts/a1/ai/run/@cf/meta/llama-3-8b"),
            ("post", "/accounts/a1/AI/run"),
            ("POST", "/accounts//a1/./ai/%72un/model"),
            ("POST", "/accounts/a1/ai-search/instances/docs/chat/completions"),
            ("POST", "/accounts/a1/autorag/rags/docs/ai-search"),
            ("POST", "/accounts/a1/browser-rendering/json"),
            ("POST", "/accounts/a1/stream/v1/captions/en/generate"),
            ("POST", "/v1/chat/completions?stream=true"),
            ("POST", "/api/v1/chat/completions"),
            ("POST", "/v1/images/generations"),
            ("POST", "/v1/responses"),
            ("POST", "/v2/v1/messages"),
            ("POST", "/v1/batches"),
            ("POST", "/v2/gen-ai/agents"),
            ("POST", "/agent_runners"),
            ("PUT", "/sites/s1/agent_runner_hooks/h1"),
        ] {
            XCTAssertTrue(RegionalAvailability.isAIRequest(method: method, path: path), "\(method) \(path)")
        }
    }

    func testOrdinaryRequests() {
        for (method, path) in [
            ("GET", "/accounts/a1/ai/models/search"),
            ("GET", "/v2/gen-ai/agents"),
            ("POST", "/accounts/a1/pages/projects/ai/deployments"),
            ("PUT", "/accounts/a1/workers/scripts/chat"),
            ("POST", "/zones/z1/purge_cache"),
            ("POST", "/accounts/a1/images/v1"),
            ("PUT", "/accounts/a1/stream/v1/captions/en"),
            ("POST", "/v1/services/srv/deploys"),
            ("POST", "/sites/s1/builds"),
            ("POST", "/v2/images"),
        ] {
            XCTAssertFalse(RegionalAvailability.isAIRequest(method: method, path: path), "\(method) \(path)")
        }
    }

    func testOnlyChinaMainlandRefusesThem() async {
        let refuses = { (path: String, country: String?) in
            await RegionalAvailability.refusesAIRequest(method: "POST", path: path, storefront: { country })
        }
        let results = [
            await refuses("/accounts/a1/ai/run/m", "CHN"),
            await refuses("/accounts/a1/ai/run/m", "HKG"),
            await refuses("/accounts/a1/ai/run/m", "USA"),
            await refuses("/accounts/a1/ai/run/m", nil),
            await refuses("/zones/z1/purge_cache", "CHN"),
        ]
        XCTAssertEqual(results, [true, false, false, false, false])
    }
}
