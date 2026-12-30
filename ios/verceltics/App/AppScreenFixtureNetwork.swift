#if DEBUG
import Foundation

/// Answers provider requests from sample data while a fixture screen is open,
/// so nothing leaves the simulator and real screens can be reviewed.
nonisolated final class AppScreenFixtureNetwork: URLProtocol {
    static let isEnabled: Bool = {
        let arguments = ProcessInfo.processInfo.arguments
        return arguments.contains("-uiTesting") && arguments.contains("-uiTestingScreen")
    }()

    static func install(in configuration: URLSessionConfiguration) {
        guard isEnabled else { return }
        configuration.protocolClasses = [AppScreenFixtureNetwork.self]
    }

    override static func canInit(with request: URLRequest) -> Bool { true }
    override static func canonicalRequest(for request: URLRequest) -> URLRequest { request }
    override func stopLoading() {}

    override func startLoading() {
        guard let url = request.url else { return }
        let payload = FixtureResponses.body(for: url, request: Self.requestBody(request))
        let data = payload.flatMap { try? JSONSerialization.data(withJSONObject: $0) } ?? Data("{}".utf8)
        let response = HTTPURLResponse(
            url: url, statusCode: payload == nil ? 404 : 200, httpVersion: "HTTP/1.1",
            headerFields: ["Content-Type": "application/json"]
        )!
        client?.urlProtocol(self, didReceive: response, cacheStoragePolicy: .notAllowed)
        client?.urlProtocol(self, didLoad: data)
        client?.urlProtocolDidFinishLoading(self)
    }

    private static func requestBody(_ request: URLRequest) -> [String: Any] {
        var data = request.httpBody ?? Data()
        if data.isEmpty, let stream = request.httpBodyStream {
            stream.open()
            defer { stream.close() }
            var buffer = [UInt8](repeating: 0, count: 4_096)
            while stream.hasBytesAvailable {
                let count = stream.read(&buffer, maxLength: buffer.count)
                guard count > 0 else { break }
                data.append(buffer, count: count)
            }
        }
        return (try? JSONSerialization.jsonObject(with: data) as? [String: Any]) ?? [:]
    }
}

private nonisolated enum FixtureResponses {
    typealias Object = [String: Any]

    static func body(for url: URL, request: Object) -> Any? {
        let path = url.path
        switch url.host() {
        case "api.cloudflare.com":
            return cloudflare(path.replacingOccurrences(of: "/client/v4", with: ""), request)
        case "api.netlify.com":
            return netlify(path)
        case "www.googleapis.com" where path.contains("pagespeed"):
            return pageSpeed(mobile: url.query()?.contains("mobile") == true)
        case "www.googleapis.com":
            return searchConsole(path, request)
        case "analyticsadmin.googleapis.com":
            if path.hasSuffix("dataStreams") {
                return ["dataStreams": [[
                    "name": "properties/1/dataStreams/1", "type": "WEB_DATA_STREAM", "displayName": "studio.example",
                    "webStreamData": ["measurementId": "G-JUNIPER1", "defaultUri": "https://studio.example"],
                ]]]
            }
            return ["displayName": "studio.example", "timeZone": "Europe/London", "currencyCode": "GBP", "industryCategory": "SHOPPING"]
        case "analyticsdata.googleapis.com" where path.hasSuffix("metadata"):
            return ["dimensions": [["apiName": "country", "uiName": "Country"]], "metrics": [["apiName": "activeUsers", "uiName": "Active users"]]]
        case "chromeuxreport.googleapis.com":
            let metric = { (p75: Any, good: Double) -> Object in
                ["histogram": [["start": 0, "density": good], ["start": 1, "density": (1 - good) * 0.7], ["start": 2, "density": (1 - good) * 0.3]],
                 "percentiles": ["p75": p75]]
            }
            return ["record": ["key": ["origin": "https://juniper.example"], "metrics": [
                "largest_contentful_paint": metric(2_140, 0.81), "interaction_to_next_paint": metric(168, 0.88),
                "cumulative_layout_shift": metric("0.04", 0.93),
            ]]]
        case "analyticsdata.googleapis.com":
            return analyticsReport(request)
        default:
            return nil
        }
    }

    private static func ago(_ minutes: Int) -> String {
        Date.now.addingTimeInterval(-60 * Double(minutes)).ISO8601Format()
    }

    private static func day(_ daysAgo: Int, compact: Bool = false) -> String {
        let value = String(Date.now.addingTimeInterval(-86_400 * Double(daysAgo)).ISO8601Format().prefix(10))
        return compact ? value.replacingOccurrences(of: "-", with: "") : value
    }

    /// A believable week-shaped wave without any randomness.
    private static func wave(_ index: Int, base: Double) -> Double {
        let week = sin(Double(index) * 0.9) * 0.16
        let slow = sin(Double(index) * 0.21) * 0.12
        return (base * (0.82 + week + slow + Double(index) * 0.006)).rounded()
    }

    // MARK: Cloudflare

    private static func cloudflare(_ path: String, _ request: Object) -> Any? {
        if path == "/graphql" { return cloudflareTraffic(request["query"] as? String ?? "") }
        guard let result = cloudflareResult(path) else { return nil }
        let count = (result as? [Any])?.count ?? 1
        return [
            "success": true, "errors": [], "messages": [], "result": result,
            "result_info": ["page": 1, "per_page": 50, "total_pages": 1, "count": count, "total_count": count],
        ]
    }

    private static func cloudflareResult(_ path: String) -> Any? {
        let zones: [Object] = [
            zone("juniper.example", "active", "Pro Plan"),
            zone("commerce.example", "active", "Free Plan"),
            zone("launch-kit.example", "pending", "Free Plan"),
        ]
        let account: Object = ["id": "juniper", "name": "Juniper Studio", "type": "standard", "created_on": ago(900_000)]
        let parts = path.split(separator: "/").map(String.init)
        switch parts {
        case ["user"]: return ["id": "user", "email": "studio@juniper.example"]
        case ["user", "tokens", "verify"]: return ["id": "token", "status": "active"]
        case ["accounts"]: return [account]
        case ["accounts", "juniper"]: return account
        case ["zones"]: return zones
        case ["accounts", "juniper", "pages", "projects"]: return [pages("marketing-site"), pages("docs")]
        case ["accounts", "juniper", "workers", "scripts"]:
            return [worker("image-resizer", minutesAgo: 380), worker("edge-router", minutesAgo: 5_200)]
        default: break
        }
        switch parts.last {
        case "database": return [
            ["uuid": "8f1c-studio", "name": "studio-orders", "version": "production", "num_tables": 9, "file_size": 18_400_000, "created_at": ago(120_000)],
            ["uuid": "2b7e-forms", "name": "contact-forms", "version": "production", "num_tables": 2, "file_size": 640_000, "created_at": ago(40_000)],
        ]
        case "namespaces": return [["id": "kv-sessions", "title": "sessions"], ["id": "kv-flags", "title": "feature-flags"]]
        case "buckets": return ["buckets": [
            ["name": "product-photos", "creation_date": ago(200_000), "location": "WEUR", "storage_class": "Standard"],
        ]]
        case "members": return [
            member("Maya", "Lin", "Administrator"), member("Noor", "Haddad", "Analytics"),
        ]
        case "roles": return [
            ["id": "admin", "name": "Administrator", "description": "Can access the full account"],
            ["id": "analytics", "name": "Analytics", "description": "Can read analytics"],
        ]
        case "settings" where parts.first == "zones": return [
            ["id": "always_use_https", "value": "on", "editable": true, "modified_on": ago(8_000)],
            ["id": "brotli", "value": "on", "editable": true, "modified_on": ago(8_000)],
            ["id": "min_tls_version", "value": "1.2", "editable": true, "modified_on": ago(8_000)],
            ["id": "security_level", "value": "medium", "editable": true, "modified_on": ago(8_000)],
        ]
        case "security_level": return ["id": "security_level", "value": "medium", "editable": true]
        case "dnssec": return ["status": "active", "algorithm": "13", "digest_type": "2", "key_tag": 42]
        case "rulesets": return [
            ["id": "managed", "name": "Cloudflare managed ruleset", "kind": "managed", "phase": "http_request_firewall_managed", "version": "42"],
            ["id": "custom", "name": "Block bad bots", "kind": "zone", "phase": "http_request_firewall_custom", "version": "3"],
        ]
        case "secrets": return [["name": "SESSION_KEY", "type": "secret_text"], ["name": "MAIL_TOKEN", "type": "secret_text"]]
        case "schedules": return ["schedules": [["cron": "0 6 * * *", "created_on": ago(90_000), "modified_on": ago(90_000)]]]
        case "versions": return ["items": [
            ["id": "4f2a91c0-7d1e", "number": 14, "metadata": ["created_on": ago(380), "source": "wrangler", "author_email": "studio@juniper.example"]],
            ["id": "1c88b2f4-22aa", "number": 13, "metadata": ["created_on": ago(4_400), "source": "wrangler", "author_email": "studio@juniper.example"]],
        ]]
        case "domains" where path.contains("/pages/"): return [[
            "id": "d1", "name": "juniper.example", "status": "active", "certificate_authority": "google", "created_on": ago(90_000),
        ]]
        default: break
        }
        if parts.first == "zones", parts.count == 2 { return zones.first { $0["id"] as? String == parts[1] } }
        if parts.last == "dns_records" {
            return [
                dns("A", "juniper.example", "192.0.2.44", proxied: true),
                dns("CNAME", "www.juniper.example", "juniper.example", proxied: true),
                dns("CNAME", "docs.juniper.example", "docs.pages.dev", proxied: true),
                dns("MX", "juniper.example", "mail.juniper.example", proxied: false),
                dns("TXT", "juniper.example", "v=spf1 include:mail.juniper.example ~all", proxied: false),
            ]
        }
        if path.contains("/pages/projects/") {
            if parts.last == "deployments" {
                return [
                    pagesDeployment("Rewrite the pricing FAQ", "main", "success", 48),
                    pagesDeployment("Try a wider hero", "wide-hero", "success", 160, environment: "preview"),
                    pagesDeployment("Compress product photos", "main", "failure", 1_500),
                    pagesDeployment("Update the changelog", "main", "success", 3_100),
                ]
            }
            if parts.count == 5 { return pages(parts[4]) }
        }
        if path.contains("/workers/scripts/"), parts.last == "deployments" {
            return ["deployments": [
                workerDeployment("Cache resized images for a week", 380),
                workerDeployment("Support AVIF output", 4_400),
                workerDeployment("First release", 21_000),
            ]]
        }
        return nil
    }

    private static func member(_ first: String, _ last: String, _ role: String) -> Object {
        [
            "id": first.lowercased(), "status": "accepted",
            "user": ["id": first, "email": "\(first.lowercased())@juniper.example", "first_name": first, "last_name": last, "two_factor_authentication_enabled": true],
            "roles": [["id": role.lowercased(), "name": role]],
        ]
    }

    private static func zone(_ name: String, _ status: String, _ plan: String) -> Object {
        [
            "id": String(name.prefix { $0 != "." }), "name": name, "status": status, "type": "full", "paused": false,
            "development_mode": 0, "name_servers": ["maya.ns.cloudflare.com", "rick.ns.cloudflare.com"],
            "original_registrar": "Namecheap", "created_on": ago(700_000), "modified_on": ago(2_000),
            "activated_on": ago(699_000), "account": ["id": "juniper", "name": "Juniper Studio"],
            "plan": ["id": "plan", "name": plan], "permissions": ["#zone:edit", "#dns_records:edit"],
        ]
    }

    private static func pages(_ name: String) -> Object {
        let latest = pagesDeployment("Rewrite the pricing FAQ", "main", "success", 48)
        return [
            "id": name, "name": name, "subdomain": "\(name).pages.dev", "domains": ["\(name).pages.dev", "\(name).example"],
            "production_branch": "main", "created_on": ago(300_000), "latest_deployment": latest,
            "canonical_deployment": latest, "framework": "astro",
            "build_config": ["build_command": "npm run build", "destination_dir": "dist"],
        ]
    }

    private static func pagesDeployment(
        _ message: String, _ branch: String, _ status: String, _ minutes: Int, environment: String = "production"
    ) -> Object {
        [
            "id": "deployment-\(minutes)", "short_id": "d\(minutes)", "environment": environment,
            "url": "https://d\(minutes).marketing-site.pages.dev", "created_on": ago(minutes), "modified_on": ago(minutes),
            "latest_stage": ["name": "deploy", "status": status],
            "deployment_trigger": [
                "type": "github:push",
                "metadata": ["branch": branch, "commit_hash": "9f3c2a1b7e6d4410", "commit_message": message],
            ],
        ]
    }

    private static func worker(_ name: String, minutesAgo: Int) -> Object {
        [
            "id": name, "created_on": ago(200_000), "modified_on": ago(minutesAgo), "compatibility_date": "2026-11-01",
            "handlers": ["fetch", "scheduled"], "has_modules": true, "has_assets": false, "usage_model": "standard",
            "last_deployed_from": "wrangler",
        ]
    }

    private static func workerDeployment(_ message: String, _ minutes: Int) -> Object {
        [
            "id": "worker-\(minutes)", "created_on": ago(minutes), "source": "wrangler", "strategy": "percentage",
            "versions": [["version_id": "4f2a91c0-7d1e", "percentage": 100]],
            "annotations": ["workers/message": message], "author_email": "studio@juniper.example",
        ]
    }

    private static func dns(_ type: String, _ name: String, _ content: String, proxied: Bool) -> Object {
        [
            "id": "\(type)-\(name)-\(content.count)", "type": type, "name": name, "content": content,
            "proxiable": type != "MX" && type != "TXT", "proxied": proxied, "ttl": 1, "created_on": ago(90_000),
            "modified_on": ago(9_000),
        ]
    }

    private static func cloudflareTraffic(_ query: String) -> Any {
        func reply(_ zone: Object) -> Any { ["data": ["viewer": ["zones": [zone]]], "errors": NSNull()] }
        if query.contains("settings") {
            let daily: Object = ["enabled": true, "maxDuration": 31_622_400, "maxPageSize": 10_000, "notOlderThan": 31_622_400]
            return reply(["settings": ["daily": daily]])
        }
        func sum(_ requests: Double) -> Object {
            [
                "requests": Int(requests), "pageViews": Int(requests * 0.22), "bytes": Int(requests * 41_000),
                "cachedRequests": Int(requests * 0.71), "cachedBytes": Int(requests * 32_000),
                "threats": Int(requests * 0.004), "encryptedRequests": Int(requests * 0.99),
            ]
        }
        var totals = sum(412_800)
        totals["encryptedBytes"] = 16_700_000_000
        totals["browserMap"] = [("Chrome", 48_200), ("Safari", 26_900), ("Firefox", 8_100)].map {
            ["uaBrowserFamily": $0.0, "pageViews": $0.1]
        }
        totals["countryMap"] = [("US", 162_000), ("IN", 88_400), ("DE", 41_200), ("GB", 33_900)].map {
            ["clientCountryName": $0.0, "requests": $0.1, "bytes": $0.1 * 41_000, "threats": $0.1 / 400]
        }
        totals["contentTypeMap"] = [("html", 91_000), ("js", 122_000), ("png", 86_000)].map {
            ["edgeResponseContentTypeName": $0.0, "requests": $0.1, "bytes": $0.1 * 30_000]
        }
        totals["responseStatusMap"] = [(200, 371_000), (304, 26_000), (404, 9_800), (500, 420)].map {
            ["edgeResponseStatus": $0.0, "requests": $0.1]
        }
        let series = (0..<7).map { index -> Object in
            [
                "dimensions": ["date": day(6 - index)], "sum": sum(wave(index, base: 62_000)),
                "uniq": ["uniques": Int(wave(index, base: 4_300))],
            ]
        }
        return reply(["totals": [["sum": totals, "uniq": ["uniques": 21_640]]], "series": series])
    }

    // MARK: Netlify

    private static func netlify(_ path: String) -> Any? {
        if path.hasSuffix("/deploys") {
            return [
                deploy("Publish the spring menu", "main", "ready", 35), deploy("Fix the booking form", "main", "ready", 700),
                deploy("Upgrade the image plugin", "main", "error", 1_600), deploy("Add opening hours", "main", "ready", 5_900),
            ]
        }
        guard path.hasSuffix("/sites") else { return nil }
        return [
            netlifySite("cafe-juniper", "cafe.example", "current", 35), netlifySite("studio-blog", "blog.example", "current", 900),
            netlifySite("landing-tests", nil, "building", 4), netlifySite("press-kit", "press.example", "current", 14_000),
        ]
    }

    private static func netlifySite(_ name: String, _ domain: String?, _ state: String, _ minutes: Int) -> Object {
        var site: Object = [
            "id": name, "name": name, "url": "https://\(name).netlify.app", "ssl_url": "https://\(domain ?? "\(name).netlify.app")",
            "state": state, "updated_at": ago(minutes), "admin_url": "https://app.netlify.com",
        ]
        site["custom_domain"] = domain
        return site
    }

    private static func deploy(_ title: String, _ branch: String, _ state: String, _ minutes: Int) -> Object {
        ["id": "deploy-\(minutes)", "title": title, "branch": branch, "state": state, "created_at": ago(minutes)]
    }

    // MARK: Google

    private static func pageSpeed(mobile: Bool) -> Any {
        func category(_ title: String, _ score: Double) -> Object { ["title": title, "score": score] }
        return ["lighthouseResult": [
            "requestedUrl": "https://juniper.example/", "finalUrl": "https://juniper.example/", "lighthouseVersion": "13.0.1",
            "fetchTime": ago(2),
            "categories": [
                "performance": category("Performance", mobile ? 0.74 : 0.97),
                "accessibility": category("Accessibility", 0.98),
                "best-practices": category("Best practices", 1),
                "seo": category("SEO", mobile ? 0.92 : 1),
            ],
            "audits": [
                "largest-contentful-paint": [
                    "title": "Largest Contentful Paint", "score": mobile ? 0.61 : 0.97,
                    "displayValue": mobile ? "3.1 s" : "0.9 s", "scoreDisplayMode": "numeric",
                ],
                "total-blocking-time": [
                    "title": "Total Blocking Time", "score": mobile ? 0.72 : 1,
                    "displayValue": mobile ? "310 ms" : "20 ms", "scoreDisplayMode": "numeric",
                ],
                "cumulative-layout-shift": [
                    "title": "Cumulative Layout Shift", "score": 1, "displayValue": "0.01", "scoreDisplayMode": "numeric",
                ],
            ],
        ]]
    }

    private static func searchConsole(_ path: String, _ request: Object) -> Any? {
        if path.hasSuffix("/sites") {
            return ["siteEntry": [
                ["siteUrl": "sc-domain:juniper.example", "permissionLevel": "siteOwner"],
                ["siteUrl": "https://docs.example/", "permissionLevel": "siteFullUser"],
            ]]
        }
        if path.hasSuffix("/sitemaps") {
            return ["sitemap": [[
                "path": "https://juniper.example/sitemap.xml", "lastSubmitted": ago(30_000), "isPending": false,
                "isSitemapsIndex": false, "type": "sitemap", "lastDownloaded": ago(1_400), "warnings": "0", "errors": "0",
                "contents": [["type": "web", "submitted": "148", "indexed": "0"]],
            ]]]
        }
        guard path.contains("searchAnalytics") else { return nil }
        let dimension = (request["dimensions"] as? [String])?.first ?? "date"
        func row(_ key: String, _ clicks: Double, _ impressions: Double, _ position: Double) -> Object {
            ["keys": [key], "clicks": clicks, "impressions": impressions, "ctr": clicks / impressions, "position": position]
        }
        let rows: [Object] = switch dimension {
        case "date":
            (0..<28).map { row(day(30 - $0), wave($0, base: 214), wave($0, base: 5_900), 12.4 - Double($0) * 0.08) }
        case "page":
            [
                row("https://juniper.example/", 2_310, 51_200, 6.1), row("https://juniper.example/pricing", 1_104, 20_400, 8.3),
                row("https://juniper.example/blog/launch", 742, 18_900, 11.7),
            ]
        default:
            [
                row("juniper studio", 1_820, 9_400, 1.2), row("website analytics app", 644, 31_200, 9.8),
                row("domain renewal reminder", 512, 14_800, 7.4), row("vercel analytics iphone", 388, 6_100, 3.9),
                row("check deployment status phone", 214, 9_700, 12.6),
            ]
        }
        return ["rows": rows, "responseAggregationType": "byProperty"]
    }

    private static func analyticsReport(_ request: Object) -> Any {
        let names = { (key: String) in (request[key] as? [Object])?.compactMap { $0["name"] as? String } ?? [] }
        let dimensions = names("dimensions"), metrics = names("metrics")
        let values: [String: [String]] = [
            "country": ["United States", "India", "Germany", "United Kingdom"],
            "pagePath": ["/", "/pricing", "/blog/launch", "/docs"],
            "deviceCategory": ["mobile", "desktop", "tablet"],
            "sessionDefaultChannelGroup": ["Organic Search", "Direct", "Referral", "Organic Social"],
        ]
        let isTimeline = dimensions.first == "date"
        let count = dimensions.isEmpty ? 1 : isTimeline ? 30 : dimensions.compactMap { values[$0]?.count }.min() ?? 3
        let rows = (0..<count).map { index -> Object in
            [
                "dimensionValues": dimensions.map { name -> Object in
                    ["value": name == "date" ? day(29 - index, compact: true) : values[name]?[index] ?? "Example \(index + 1)"]
                },
                "metricValues": metrics.enumerated().map { offset, name -> Object in
                    let base = isTimeline ? 820.0 : dimensions.isEmpty ? 24_630 : 9_400 / Double(index + 1)
                    let value = name.localizedCaseInsensitiveContains("rate")
                        ? "0.62"
                        : String(Int(isTimeline ? wave(index, base: base * (1 + Double(offset) * 0.4)) : base * (1 + Double(offset) * 0.4)))
                    return ["value": value]
                },
            ]
        }
        return [
            "dimensionHeaders": dimensions.map { ["name": $0] },
            "metricHeaders": metrics.map { ["name": $0, "type": "TYPE_INTEGER"] },
            "rows": rows, "rowCount": rows.count,
        ]
    }
}
#endif
