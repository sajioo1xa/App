package com.example.data.detector

import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import com.example.data.local.PhoneProfileEntity
import com.example.data.local.ProxyEntity
import com.example.data.model.ProxyProtocol
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class ParsedProxy(
  val protocol: ProxyProtocol,
  val host: String,
  val port: Int,
  val username: String,
  val password: String,
)

data class ProxyTestResult(
  val success: Boolean,
  val ip: String = "",
  val country: String = "",
  val latencyMs: Long = 0L,
  val error: String = "",
)

data class BulkProxyParseResult(
  val parsed: List<ParsedProxy>,
  val invalidLines: List<String>,
  val skippedDuplicates: Int,
)

object ProxyManager {

  private val directExecutor = Executor { runnable -> runnable.run() }

  fun parseProxyString(
    raw: String,
    defaultProtocol: ProxyProtocol = ProxyProtocol.HTTP,
  ): ParsedProxy? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null

    var protocol = defaultProtocol
    var working = trimmed

    when {
      working.startsWith("https://", ignoreCase = true) -> {
        protocol = ProxyProtocol.HTTPS
        working = working.substring(8)
      }
      working.startsWith("http://", ignoreCase = true) -> {
        protocol = ProxyProtocol.HTTP
        working = working.substring(7)
      }
      working.startsWith("socks5://", ignoreCase = true) -> {
        protocol = ProxyProtocol.SOCKS5
        working = working.substring(9)
      }
      working.startsWith("socks://", ignoreCase = true) -> {
        protocol = ProxyProtocol.SOCKS5
        working = working.substring(8)
      }
    }

    working = working.substringBefore("/").trim()

    // Format: user:pass@host:port
    if (working.contains("@")) {
      val authPart = working.substringBeforeLast("@")
      val hostPart = working.substringAfterLast("@")
      val host = hostPart.substringBefore(":").trim()
      val port = hostPart.substringAfter(":", "").toIntOrNull() ?: return null
      if (host.isBlank() || port !in 1..65535) return null
      val user = authPart.substringBefore(":").trim()
      val pass = authPart.substringAfter(":", "").trim()
      return ParsedProxy(protocol, host, port, user, pass)
    }

    // Format: host:port or host:port:user:pass
    val parts = working.split(":")
    if (parts.size == 2) {
      val host = parts[0].trim()
      val port = parts[1].trim().toIntOrNull() ?: return null
      if (host.isBlank() || port !in 1..65535) return null
      return ParsedProxy(protocol, host, port, "", "")
    }
    if (parts.size >= 4) {
      val host = parts[0].trim()
      val port = parts[1].trim().toIntOrNull() ?: return null
      val user = parts[2].trim()
      val pass = parts.drop(3).joinToString(":").trim()
      if (host.isBlank() || port !in 1..65535) return null
      return ParsedProxy(protocol, host, port, user, pass)
    }
    return null
  }

  fun parseBulkProxyList(
    rawText: String,
    defaultProtocol: ProxyProtocol = ProxyProtocol.HTTP,
  ): BulkProxyParseResult {
    val parsed = mutableListOf<ParsedProxy>()
    val invalidLines = mutableListOf<String>()
    val seenKeys = HashSet<String>()
    var skippedDuplicates = 0

    fun recordCandidate(candidate: String): Boolean {
      val direct = parseProxyString(candidate, defaultProtocol)
      val resolved =
        direct
          ?: if (candidate.contains(",") && !candidate.contains(":")) {
            val csvAsColon =
              candidate.split(",").map { it.trim() }.filter { it.isNotEmpty() }.joinToString(":")
            parseProxyString(csvAsColon, defaultProtocol)
          } else {
            null
          }
      if (resolved == null) return false
      val dedupeKey =
        "${resolved.protocol.name}|${resolved.host.lowercase()}|${resolved.port}|${resolved.username}|${resolved.password}"
      if (seenKeys.add(dedupeKey)) {
        parsed.add(resolved)
      } else {
        skippedDuplicates++
      }
      return true
    }

    rawText.lineSequence().forEach { rawLine ->
      val line = rawLine.trim()
      if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) return@forEach

      if (recordCandidate(line)) return@forEach

      // Support multiple proxies on one line separated by whitespace, semicolon, or comma
      val tokens =
        line.split(';', ',', ' ', '\t')
          .map { it.trim() }
          .filter { it.isNotEmpty() }

      if (tokens.size > 1 && tokens.all { parseProxyString(it, defaultProtocol) != null }) {
        tokens.forEach { recordCandidate(it) }
      } else {
        invalidLines.add(line)
      }
    }

    return BulkProxyParseResult(
      parsed = parsed,
      invalidLines = invalidLines,
      skippedDuplicates = skippedDuplicates,
    )
  }

  fun buildOkHttpClient(proxy: ProxyEntity?): OkHttpClient {
    val builder =
      OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)

    if (proxy != null && proxy.host.isNotBlank() && proxy.port in 1..65535) {
      val proto = ProxyProtocol.fromName(proxy.protocol)
      val javaProxyType =
        if (proto == ProxyProtocol.SOCKS5) Proxy.Type.SOCKS else Proxy.Type.HTTP
      builder.proxy(Proxy(javaProxyType, InetSocketAddress(proxy.host.trim(), proxy.port)))

      if (proxy.username.isNotBlank()) {
        builder.proxyAuthenticator { _, response ->
          if (response.request.header("Proxy-Authorization") != null) {
            null
          } else {
            val credential = Credentials.basic(proxy.username, proxy.password)
            response.request.newBuilder().header("Proxy-Authorization", credential).build()
          }
        }
      }
    }
    return builder.build()
  }

  fun resolveEffectiveProxy(
    phone: PhoneProfileEntity?,
    globalActiveProxy: ProxyEntity?,
    allProxies: List<ProxyEntity>,
  ): ProxyEntity? {
    val assignedId = phone?.assignedProxyId
    if (assignedId != null) {
      val dedicated = allProxies.firstOrNull { it.id == assignedId }
      if (dedicated != null) return dedicated
    }
    return globalActiveProxy
  }

  suspend fun testProxyConnection(proxy: ProxyEntity?): ProxyTestResult =
    withContext(Dispatchers.IO) {
      val client = buildOkHttpClient(proxy)
      val startNs = System.nanoTime()
      try {
        val request =
          Request.Builder()
            .url("https://ipwho.is/")
            .header("Accept", "application/json")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
          val latency = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
          val body = response.body?.string().orEmpty()
          if (response.isSuccessful && body.isNotBlank()) {
            val json = JSONObject(body)
            val ip = json.optString("ip", "")
            val country = json.optString("country", "")
            if (ip.isNotBlank()) {
              return@withContext ProxyTestResult(
                success = true,
                ip = ip,
                country = country,
                latencyMs = latency,
              )
            }
          }
          // Fallback to api.ipify.org if ipwho.is rate-limited
          val fallbackReq =
            Request.Builder().url("https://api.ipify.org?format=json").get().build()
          client.newCall(fallbackReq).execute().use { fbResp ->
            val fbLatency = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
            val fbBody = fbResp.body?.string().orEmpty()
            if (fbResp.isSuccessful && fbBody.isNotBlank()) {
              val ip = JSONObject(fbBody).optString("ip", "")
              if (ip.isNotBlank()) {
                return@withContext ProxyTestResult(
                  success = true,
                  ip = ip,
                  country = "",
                  latencyMs = fbLatency,
                )
              }
            }
            ProxyTestResult(
              success = false,
              latencyMs = fbLatency,
              error = "HTTP ${fbResp.code} from proxy check",
            )
          }
        }
      } catch (e: Exception) {
        val latency = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
        ProxyTestResult(
          success = false,
          latencyMs = latency,
          error = e.message ?: e::class.java.simpleName,
        )
      }
    }

  private val mainHandler by lazy { android.os.Handler(android.os.Looper.getMainLooper()) }
  @Volatile private var lastAppliedProxyRule: String? = null

  fun isWebViewProxySupported(): Boolean =
    WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)

  fun applyWebViewProxy(proxy: ProxyEntity?, onComplete: () -> Unit) {
    if (!isWebViewProxySupported()) {
      mainHandler.post { onComplete() }
      return
    }
    val completed = java.util.concurrent.atomic.AtomicBoolean(false)
    fun finishOnce() {
      if (completed.compareAndSet(false, true)) {
        mainHandler.post { onComplete() }
      }
    }
    // Guarantee loadUrl is never stalled if Chromium WebView drops/delays ProxyController callback
    mainHandler.postDelayed({ finishOnce() }, 500L)

    try {
      val controller = ProxyController.getInstance()
      val isDirect = proxy == null || proxy.host.isBlank() || proxy.port !in 1..65535
      if (isDirect) {
        if (lastAppliedProxyRule == null) {
          finishOnce()
          return
        }
        lastAppliedProxyRule = null
        controller.clearProxyOverride(
          Executor { r -> mainHandler.post(r) },
          Runnable { finishOnce() },
        )
      } else {
        val scheme = ProxyProtocol.fromName(proxy!!.protocol).scheme
        val rule = "$scheme://${proxy.host.trim()}:${proxy.port}"
        if (lastAppliedProxyRule == rule) {
          finishOnce()
          return
        }
        lastAppliedProxyRule = rule
        val config = ProxyConfig.Builder().addProxyRule(rule).build()
        controller.setProxyOverride(
          config,
          Executor { r -> mainHandler.post(r) },
          Runnable { finishOnce() },
        )
      }
    } catch (_: Throwable) {
      lastAppliedProxyRule = null
      finishOnce()
    }
  }
}
