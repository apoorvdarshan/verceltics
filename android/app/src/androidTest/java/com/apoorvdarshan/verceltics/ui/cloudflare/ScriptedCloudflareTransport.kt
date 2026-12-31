package com.apoorvdarshan.verceltics.ui.cloudflare

import com.apoorvdarshan.verceltics.data.cloudflare.CloudflareCredential
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareRestRequest
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareRestResponse
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareRestTransport
import com.apoorvdarshan.verceltics.data.network.CancelableCall
import java.util.concurrent.CopyOnWriteArrayList

/** Answers every read of the Cloudflare resource pages, for any account. */
internal class ScriptedCloudflareTransport : CloudflareRestTransport {
    private val sent = CopyOnWriteArrayList<String>()

    fun writes(): List<String> = sent.filterNot { it.startsWith("GET ") || it == "POST /graphql" }

    override fun newCall(request: CloudflareRestRequest, credential: CloudflareCredential): CancelableCall<CloudflareRestResponse> =
        object : CancelableCall<CloudflareRestResponse> {
            override fun execute(): CloudflareRestResponse {
                sent += "${request.method} ${request.apiPath}"
                val result = RESULTS[request.apiPath.replace(ACCOUNT_PATH, "/accounts/acc")] ?: "[]"
                val body = """{"success":true,"errors":[],"messages":[],"result":$result,"result_info":{"total_pages":1}}"""
                return CloudflareRestResponse(200, emptyMap(), body.toByteArray())
            }

            override fun cancel() = Unit
        }

    private companion object {
        val ACCOUNT_PATH = Regex("^/accounts/[^/]+")
        const val SCRIPT = "/accounts/acc/workers/scripts/edge-api"
        const val PROJECT = "/accounts/acc/pages/projects/site"
        const val DEPLOYMENT = """{"id":"dep-1","short_id":"dep-1","environment":"production","latest_stage":{"status":"success"}}"""
        val RESULTS = mapOf(
            "/zones/z" to """{"id":"z","name":"example.com","status":"active","paused":false}""",
            "/zones/z/dns_records" to
                """[{"id":"a","type":"A","name":"www.example.com","content":"203.0.113.10","proxied":true,"proxiable":true}]""",
            "/zones/z/dnssec" to """{"status":"active","key_tag":2371}""",
            "/zones/z/settings" to """[{"id":"ssl","value":"full","editable":true}]""",
            "/zones/z/dns_settings" to """{"zone_mode":"standard","ns_ttl":86400}""",
            "/zones/z/dns_records/usage" to """{"record_usage":4}""",
            "/zones/z/dns_analytics/report" to """{"rows":0,"totals":{}}""",
            "/zones/z/settings/security_level" to """{"value":"medium"}""",
            "/zones/z/firewall/access_rules/rules" to
                """[{"id":"r1","mode":"block","configuration":{"target":"ip","value":"198.51.100.1"}}]""",
            "/zones/z/bot_management" to "null",
            "/zones/z/api_gateway/configuration" to "null",
            "/accounts/acc/workers/scripts" to """[{"id":"edge-api","has_modules":true}]""",
            "$SCRIPT/deployments" to """{"deployments":[{"id":"dep-1","source":"wrangler"}]}""",
            "$SCRIPT/versions" to """{"items":[{"id":"v1","number":1}]}""",
            "$SCRIPT/secrets" to """[{"name":"TOKEN","type":"secret_text"}]""",
            "$SCRIPT/schedules" to """{"schedules":[{"cron":"0 0 * * *"}]}""",
            "/accounts/acc/workers/domains" to """[{"id":"d1","hostname":"api.example.com","service":"edge-api"}]""",
            "$SCRIPT/settings" to """{"usage_model":"standard"}""",
            "$SCRIPT/script-settings" to """{"observability":{"enabled":true,"logs":{"enabled":true,"invocation_logs":true}}}""",
            "/accounts/acc/workers/subdomain" to """{"subdomain":"team"}""",
            "$SCRIPT/subdomain" to """{"enabled":true,"previews_enabled":false}""",
            PROJECT to
                """{"id":"p1","name":"site","subdomain":"site.pages.dev","domains":[],"production_branch":"main","latest_deployment":$DEPLOYMENT,"build_config":{"build_command":"npm run build","destination_dir":"dist","root_dir":"","build_caching":true}}""",
            "$PROJECT/deployments" to "[$DEPLOYMENT]",
            "$PROJECT/deployments/dep-1" to DEPLOYMENT,
            "$PROJECT/domains" to """[{"id":"id-www","name":"www.example.com","status":"pending"}]""",
            "/accounts/acc/storage/kv/namespaces" to """[{"id":"ns","title":"CACHE"}]""",
            "/accounts/acc/storage/kv/namespaces/ns/keys" to """[{"name":"theme"}]""",
            "/accounts/acc/d1/database" to """[{"uuid":"db","name":"main"}]""",
            "/accounts/acc/d1/database/db" to """{"uuid":"db","name":"main"}""",
            "/accounts/acc/d1/database/db/query" to """[{"success":true,"results":[{"name":"users"}]}]""",
            "/accounts/acc/r2/buckets" to """{"buckets":[{"name":"media"}]}""",
            "/accounts/acc/r2/buckets/media" to """{"name":"media"}""",
            "/accounts/acc/r2/buckets/media/objects" to """[{"key":"logo.png","size":12}]""",
            "/accounts/acc/r2/buckets/media/cors" to """{"rules":[]}""",
            "/accounts/acc/r2/buckets/media/lifecycle" to """{"rules":[]}""",
        )
    }
}
