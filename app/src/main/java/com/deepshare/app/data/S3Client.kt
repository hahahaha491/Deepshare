package com.deepshare.app.data

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.InputStream
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Klien S3 ringan dengan AWS Signature V4 (header signing + presigned URL)
 * untuk endpoint S3-compatible EUDataVault.
 */
class S3Client(
    private val endpoint: String,   // https://eu-east-1.storage.eudatavault.eu
    private val region: String,
    private val bucket: String,
    private val accessKey: String,
    private val secretKey: String,
) {
    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(300, TimeUnit.SECONDS)
        .build()

    private val host = endpoint.removePrefix("https://").removePrefix("http://").trimEnd('/')

    // ---------- Public API ----------

    fun putObject(key: String, bytes: ByteArray, contentType: String) {
        val body = bytes.toRequestBody(contentType.toMediaType())
        val req = signedRequest("PUT", key, body, sha256Hex(bytes), contentType)
        http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw S3Exception("PUT $key gagal: ${r.code} ${r.body?.string()?.take(300)}")
        }
    }

    /** Upload streaming (untuk video besar) — baca semua ke memori dihindari dengan two-pass hash tidak praktis,
     *  jadi pakai UNSIGNED-PAYLOAD yang didukung S3. */
    fun putObjectStream(key: String, stream: InputStream, length: Long, contentType: String) {
        val body = object : RequestBody() {
            override fun contentType() = contentType.toMediaType()
            override fun contentLength() = length
            override fun writeTo(sink: okio.BufferedSink) {
                stream.use { s ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = s.read(buf); if (n <= 0) break
                        sink.write(buf, 0, n)
                    }
                }
            }
        }
        val req = signedRequest("PUT", key, body, "UNSIGNED-PAYLOAD", contentType)
        http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw S3Exception("PUT $key gagal: ${r.code} ${r.body?.string()?.take(300)}")
        }
    }

    fun getObject(key: String): ByteArray? {
        val req = signedRequest("GET", key, null, EMPTY_SHA256, null)
        http.newCall(req).execute().use { r ->
            if (r.code == 404) return null
            if (!r.isSuccessful) throw S3Exception("GET $key gagal: ${r.code}")
            return r.body?.bytes()
        }
    }

    fun deleteObject(key: String) {
        val req = signedRequest("DELETE", key, null, EMPTY_SHA256, null)
        http.newCall(req).execute().use { r ->
            if (!r.isSuccessful && r.code != 404) throw S3Exception("DELETE $key gagal: ${r.code}")
        }
    }

    /** Daftar key dengan prefix tertentu (list-type=2). */
    fun listKeys(prefix: String, maxKeys: Int = 1000): List<String> {
        val query = linkedMapOf(
            "list-type" to "2",
            "max-keys" to maxKeys.toString(),
            "prefix" to prefix,
        )
        val req = signedRequest("GET", "", null, EMPTY_SHA256, null, query)
        http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw S3Exception("LIST gagal: ${r.code}")
            val xml = r.body?.string() ?: return emptyList()
            return Regex("<Key>([^<]+)</Key>").findAll(xml).map { it.groupValues[1] }.toList()
        }
    }

    /** Presigned GET URL — supaya video/gambar bisa diputar/dilihat siapa pun tanpa secret. */
    fun presignedGetUrl(key: String, expiresSeconds: Int = 6 * 3600): String {
        val now = Date()
        val amzDate = AMZ_DATE_FMT.format(now)
        val dateStamp = DATE_FMT.format(now)
        val scope = "$dateStamp/$region/s3/aws4_request"
        val canonicalUri = "/$bucket/" + uriEncodePath(key)

        val query = sortedMapOf(
            "X-Amz-Algorithm" to "AWS4-HMAC-SHA256",
            "X-Amz-Credential" to "$accessKey/$scope",
            "X-Amz-Date" to amzDate,
            "X-Amz-Expires" to expiresSeconds.toString(),
            "X-Amz-SignedHeaders" to "host",
        )
        val canonicalQuery = query.entries.joinToString("&") { "${enc(it.key)}=${enc(it.value)}" }
        val canonicalRequest = listOf(
            "GET", canonicalUri, canonicalQuery, "host:$host\n", "host", "UNSIGNED-PAYLOAD"
        ).joinToString("\n")
        val stringToSign = listOf(
            "AWS4-HMAC-SHA256", amzDate, scope, sha256Hex(canonicalRequest.toByteArray())
        ).joinToString("\n")
        val signature = hex(hmac(signingKey(dateStamp), stringToSign))
        return "$endpoint$canonicalUri?$canonicalQuery&X-Amz-Signature=$signature"
    }

    // ---------- SigV4 internals ----------

    private fun signedRequest(
        method: String,
        key: String,
        body: RequestBody?,
        payloadHash: String,
        contentType: String?,
        query: Map<String, String> = emptyMap(),
    ): Request {
        val now = Date()
        val amzDate = AMZ_DATE_FMT.format(now)
        val dateStamp = DATE_FMT.format(now)
        val canonicalUri = "/$bucket" + if (key.isEmpty()) "" else "/" + uriEncodePath(key)
        val canonicalQuery = query.toSortedMap().entries
            .joinToString("&") { "${enc(it.key)}=${enc(it.value)}" }

        val headers = sortedMapOf(
            "host" to host,
            "x-amz-content-sha256" to payloadHash,
            "x-amz-date" to amzDate,
        )
        val signedHeaders = headers.keys.joinToString(";")
        val canonicalHeaders = headers.entries.joinToString("") { "${it.key}:${it.value}\n" }

        val canonicalRequest = listOf(
            method, canonicalUri, canonicalQuery, canonicalHeaders, signedHeaders, payloadHash
        ).joinToString("\n")

        val scope = "$dateStamp/$region/s3/aws4_request"
        val stringToSign = listOf(
            "AWS4-HMAC-SHA256", amzDate, scope, sha256Hex(canonicalRequest.toByteArray())
        ).joinToString("\n")
        val signature = hex(hmac(signingKey(dateStamp), stringToSign))
        val authorization =
            "AWS4-HMAC-SHA256 Credential=$accessKey/$scope, SignedHeaders=$signedHeaders, Signature=$signature"

        val urlQuery = if (canonicalQuery.isEmpty()) "" else "?$canonicalQuery"
        val builder = Request.Builder()
            .url("$endpoint$canonicalUri$urlQuery")
            .header("x-amz-date", amzDate)
            .header("x-amz-content-sha256", payloadHash)
            .header("Authorization", authorization)
        if (contentType != null) builder.header("Content-Type", contentType)
        when (method) {
            "PUT" -> builder.put(body!!)
            "DELETE" -> builder.delete()
            else -> builder.get()
        }
        return builder.build()
    }

    private fun signingKey(dateStamp: String): ByteArray {
        var k = hmac("AWS4$secretKey".toByteArray(), dateStamp)
        k = hmac(k, region)
        k = hmac(k, "s3")
        k = hmac(k, "aws4_request")
        return k
    }

    companion object {
        const val EMPTY_SHA256 = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"

        private val AMZ_DATE_FMT = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
        private val DATE_FMT = SimpleDateFormat("yyyyMMdd", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }

        fun sha256Hex(data: ByteArray): String =
            hex(MessageDigest.getInstance("SHA-256").digest(data))

        fun hmac(key: ByteArray, data: String): ByteArray {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(key, "HmacSHA256"))
            return mac.doFinal(data.toByteArray())
        }

        fun hex(bytes: ByteArray): String =
            bytes.joinToString("") { "%02x".format(it) }

        private fun enc(s: String): String =
            URLEncoder.encode(s, "UTF-8").replace("+", "%20").replace("*", "%2A").replace("%7E", "~")

        /** Encode path segmen per segmen, '/' dibiarkan. */
        fun uriEncodePath(path: String): String =
            path.split("/").joinToString("/") { enc(it) }
    }
}

class S3Exception(message: String) : Exception(message)
