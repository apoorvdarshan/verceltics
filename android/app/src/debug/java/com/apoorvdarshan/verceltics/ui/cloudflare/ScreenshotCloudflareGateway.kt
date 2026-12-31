package com.apoorvdarshan.verceltics.ui.cloudflare

import com.apoorvdarshan.verceltics.data.cloudflare.CloudflareCredential
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareRestClient
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareRestRequest
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareRestResponse
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareRestTransport
import com.apoorvdarshan.verceltics.data.network.CancelableCall
import com.apoorvdarshan.verceltics.ui.sample.SampleCloudflareGateway
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.concurrent.Executor
import kotlin.math.sin

/** The app's sample Cloudflare account, plus in-process answers for the page of its first zone. */
object ScreenshotCloudflareGateway : CloudflareUiGateway by SampleCloudflareGateway {
    override fun operationsClient() = CloudflareRestClient(
        credentialProvider = { CloudflareCredential.apiToken("sample") },
        executor = Executor(Runnable::run),
        transport = ZoneFixtures,
    )
}

private object ZoneFixtures : CloudflareRestTransport {
    override fun newCall(request: CloudflareRestRequest, credential: CloudflareCredential) =
        object : CancelableCall<CloudflareRestResponse> {
            override fun execute(): CloudflareRestResponse {
                val body = when (request.apiPath) {
                    "/zones/sample-zone-0" -> """{"success":true,"errors":[],"result":$ZONE}"""
                    "/zones/sample-zone-0/dns_records" -> """{"success":true,"errors":[],"result":$DNS_RECORDS}"""
                    "/graphql" -> {
                        val query = request.bodyText().orEmpty()
                        val zone = when {
                            "ZoneAnalyticsSettings" in query -> SETTINGS
                            "ZoneTrafficBreakdowns" in query -> BREAKDOWNS
                            else -> traffic()
                        }
                        """{"data":{"viewer":{"zones":[$zone]}},"errors":null}"""
                    }
                    else -> return CloudflareRestResponse(404, emptyMap(), ByteArray(0))
                }
                return CloudflareRestResponse(200, emptyMap(), body.toByteArray())
            }

            override fun cancel() = Unit
        }

    /** Hourly traffic for the seven days the page opens on, whatever range is asked for. */
    private fun traffic(): String {
        val now = Instant.now().truncatedTo(ChronoUnit.HOURS)
        val requests = (0..<HOURS).map { hour -> (770 * (1 + 0.45 * sin((hour - 6) / 24.0 * 2 * Math.PI) + 0.06 * sin(hour * 2.1))).toLong() }
        val series = requests.mapIndexed { index, count ->
            """{"dimensions":{"datetime":"${now.minus(HOURS - 1L - index, ChronoUnit.HOURS)}"},${metrics(count)}}"""
        }
        return """{"totals":[{${metrics(requests.sum())}}],"series":[${series.joinToString()}]}"""
    }

    private fun metrics(requests: Long) = """"sum":{"requests":$requests,"pageViews":${requests / 4},"bytes":${requests * 31_000},
        "cachedRequests":${requests * 87 / 100},"cachedBytes":${requests * 26_000},"threats":${requests / 900},"encryptedRequests":$requests},
        "uniq":{"uniques":${requests / 9}}"""

    private const val HOURS = 7 * 24

    private const val ZONE = """{"id":"sample-zone-0","name":"studio.example","status":"active","type":"full","paused":false,
        "development_mode":0,"name_servers":["maya.ns.cloudflare.com","rick.ns.cloudflare.com"],"original_registrar":"Namecheap",
        "account":{"id":"sample-studio","name":"Studio workspace"},"plan":{"id":"pro","name":"Pro"}}"""

    private const val DNS_RECORDS = """[
        {"id":"a","type":"A","name":"studio.example","content":"203.0.113.10","proxiable":true,"proxied":true,"ttl":1},
        {"id":"docs","type":"CNAME","name":"docs.studio.example","content":"studio-docs.pages.example","proxiable":true,"proxied":true,"ttl":1},
        {"id":"www","type":"CNAME","name":"www.studio.example","content":"studio.example","proxiable":true,"proxied":true,"ttl":1},
        {"id":"mx","type":"MX","name":"studio.example","content":"mail.studio.example","proxiable":false,"proxied":false,"ttl":3600,"priority":10},
        {"id":"spf","type":"TXT","name":"studio.example","content":"v=spf1 include:mail.studio.example -all","proxiable":false,"proxied":false,"ttl":3600}]"""

    private const val SETTINGS = """{"settings":{"hourly":{"enabled":true,"maxDuration":2678400,"maxPageSize":10000,"notOlderThan":31536000}}}"""

    private const val BREAKDOWNS = """{"totals":[{"sum":{"encryptedBytes":3900000000,
        "countryMap":[{"clientCountryName":"US","requests":46100,"bytes":1429100000,"threats":60},{"clientCountryName":"IN","requests":31800,"bytes":985800000,"threats":41},{"clientCountryName":"DE","requests":18400,"bytes":570400000,"threats":12}],
        "responseStatusMap":[{"edgeResponseStatus":200,"requests":112300},{"edgeResponseStatus":304,"requests":11900},{"edgeResponseStatus":404,"requests":1300}],
        "contentTypeMap":[{"edgeResponseContentTypeName":"js","requests":41200,"bytes":1277200000},{"edgeResponseContentTypeName":"html","requests":32100,"bytes":995100000}],
        "clientSSLMap":[{"clientSSLProtocol":"TLSv1.3","requests":121800},{"clientSSLProtocol":"TLSv1.2","requests":7800}],
        "browserMap":[{"uaBrowserFamily":"Chrome","pageViews":18900},{"uaBrowserFamily":"Safari","pageViews":9600}],
        "ipClassMap":[{"ipType":"clean","requests":127400}],"threatPathingMap":[]}}]}"""
}
