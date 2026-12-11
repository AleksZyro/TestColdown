package com.andrin.examcountdown.data

import com.andrin.examcountdown.BuildConfig
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.Charset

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
    @Volatile
    internal var connectionFactory: (String) -> HttpURLConnection = { url ->
        URL(url).openConnection() as HttpURLConnection
    }

    internal fun resetConnectionFactoryForTest() {
        connectionFactory = { url ->
            URL(url).openConnection() as HttpURLConnection
        }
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
            val connection = connectionFactory(currentUrl).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", "ExamCountdown/${BuildConfig.VERSION_NAME}")
                setRequestProperty("Accept", "text/calendar, text/plain, */*")
                previousEtag
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?.let { setRequestProperty("If-None-Match", it) }
                previousLastModified
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?.let { setRequestProperty("If-Modified-Since", it) }
            }

            try {
                val code = connection.responseCode
                val etag = connection.getHeaderField("ETag")
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                val lastModified = connection.getHeaderField("Last-Modified")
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
                    val locationHeader = connection.getHeaderField("Location")
                        ?.trim()
                        ?.takeIf { it.isNotBlank() }
                        ?: throw IOException("HTTP-$code")
                    if (redirects >= MAX_REDIRECTS) {
                        throw IOException("Zu viele Weiterleitungen")
                    }
                    val resolvedUrl = URL(URL(currentUrl), locationHeader).toString()
                    currentUrl = normalizeAndValidateIcalUrl(resolvedUrl)
                    redirects += 1
                    continue
                }

                if (code !in 200..299) {
                    throw IOException("HTTP-$code")
                }

                val charsetName = connection.getHeaderField("Content-Type")?.let(charsetParameter::find)
                    ?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }
                val charset = charsetName?.let {
                    runCatching { Charset.forName(it) }.getOrDefault(Charsets.UTF_8)
                } ?: Charsets.UTF_8
                val body = connection.inputStream.use { stream ->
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
            } finally {
                connection.disconnect()
            }
        }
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
