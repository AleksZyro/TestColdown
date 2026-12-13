package com.andrin.examcountdown.data

import com.andrin.examcountdown.BuildConfig
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.Proxy
import java.net.URL
import java.nio.charset.Charset
import java.util.concurrent.TimeUnit
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request

internal class IcalResponseTooLargeException :
    IOException("Die iCal-Antwort überschreitet das Limit von 2 MB. Wähle, falls möglich, einen kleineren Kalender.")

internal data class IcalHttpResponse(
    val body: String?,
    val httpStatusCode: Int,
    val etag: String?,
    val lastModified: String?,
    val notModified: Boolean
)

internal object IcalHttpClient {
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val MAX_REDIRECTS = 4
    private const val MAX_RESPONSE_BYTES = 2_000_000
    private val charsetParameter = Regex(""";\s*charset\s*=\s*(?:"([^"]+)"|([^;\s]+))""", RegexOption.IGNORE_CASE)
    private val http = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .proxy(Proxy.NO_PROXY)
        .dns(object : Dns {
            override fun lookup(hostname: String): List<InetAddress> =
                validateIcalDns(hostname, Dns.SYSTEM.lookup(hostname))
        })
        .connectTimeout(CONNECT_TIMEOUT_MS.toLong(), TimeUnit.MILLISECONDS)
        .readTimeout(READ_TIMEOUT_MS.toLong(), TimeUnit.MILLISECONDS)
        .build()

    @Volatile
    internal var connectionFactory: ((String) -> HttpURLConnection)? = null

    @Volatile
    internal var dnsForTest: ((String) -> List<InetAddress>)? = null

    internal fun resetConnectionFactoryForTest() {
        connectionFactory = null
        dnsForTest = null
    }

    fun download(url: String): String {
        val response = download(
            url = url,
            previousEtag = null,
            previousLastModified = null
        )
        if (response.notModified || response.body.isNullOrBlank()) {
            throw IOException("Leere iCal-Antwort")
        }
        return response.body
    }

    fun download(
        url: String,
        previousEtag: String?,
        previousLastModified: String?
    ): IcalHttpResponse {
        var currentUrl = normalizeAndValidateIcalUrl(url)
        var redirects = 0

        while (true) {
            openReply(currentUrl, previousEtag, previousLastModified).use { reply ->
                val code = reply.code
                val etag = reply.header("ETag")
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                val lastModified = reply.header("Last-Modified")
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }

                if (code == HttpURLConnection.HTTP_NOT_MODIFIED) {
                    return IcalHttpResponse(
                        body = null,
                        httpStatusCode = code,
                        etag = etag ?: previousEtag,
                        lastModified = lastModified ?: previousLastModified,
                        notModified = true
                    )
                }

                if (code in 300..399) {
                    val locationHeader = reply.header("Location")
                        ?.trim()
                        ?.takeIf { it.isNotBlank() }
                        ?: throw IOException("HTTP-$code")
                    if (redirects >= MAX_REDIRECTS) {
                        throw IOException("Zu viele Weiterleitungen")
                    }
                    val resolvedUrl = URL(URL(currentUrl), locationHeader).toString()
                    currentUrl = normalizeAndValidateIcalUrl(resolvedUrl)
                    redirects += 1
                    return@use
                }

                if (code !in 200..299) {
                    throw IOException("HTTP-$code")
                }

                val charsetName = reply.header("Content-Type")?.let(charsetParameter::find)
                    ?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }
                val charset = charsetName?.let {
                    runCatching { Charset.forName(it) }.getOrDefault(Charsets.UTF_8)
                } ?: Charsets.UTF_8
                val body = reply.stream().use { stream ->
                    readResponseWithLimit(stream, charset)
                }.ifBlank {
                    throw IOException("Leere iCal-Antwort")
                }

                return IcalHttpResponse(
                    body = body,
                    httpStatusCode = code,
                    etag = etag,
                    lastModified = lastModified,
                    notModified = false
                )
            }
        }
    }

    private class Reply(
        val code: Int,
        val header: (String) -> String?,
        val stream: () -> InputStream,
        val release: () -> Unit
    ) : Closeable {
        override fun close() = release()
    }

    private fun openReply(url: String, previousEtag: String?, previousLastModified: String?): Reply {
        val headers = buildMap {
            put("User-Agent", "ExamCountdown/${BuildConfig.VERSION_NAME}")
            put("Accept", "text/calendar, text/plain, */*")
            previousEtag?.trim()?.takeIf(String::isNotEmpty)?.let { put("If-None-Match", it) }
            previousLastModified?.trim()?.takeIf(String::isNotEmpty)?.let { put("If-Modified-Since", it) }
        }
        val fake = connectionFactory
        if (fake != null) {
            dnsForTest?.let { resolve ->
                val host = URL(url).host
                validateIcalDns(host, resolve(host))
            }
            val connection = fake(url)
            return try {
                connection.requestMethod = "GET"
                connection.instanceFollowRedirects = false
                connection.connectTimeout = CONNECT_TIMEOUT_MS
                connection.readTimeout = READ_TIMEOUT_MS
                headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
                Reply(connection.responseCode, connection::getHeaderField, connection::getInputStream, connection::disconnect)
            } catch (error: Exception) {
                connection.disconnect()
                throw error
            }
        }

        val request = Request.Builder().url(url).apply {
            headers.forEach { (name, value) -> header(name, value) }
        }.build()
        val response = http.newCall(request).execute()
        return Reply(
            response.code,
            { name -> response.header(name) },
            { response.body?.byteStream() ?: throw IOException("Leere iCal-Antwort") },
            response::close
        )
    }

    private fun readResponseWithLimit(stream: InputStream, charset: Charset): String {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8_192)
        while (true) {
            val read = stream.read(buffer)
            if (read < 0) break
            if (out.size() + read > MAX_RESPONSE_BYTES) throw IcalResponseTooLargeException()
            out.write(buffer, 0, read)
        }
        return out.toString(charset.name())
    }
}
