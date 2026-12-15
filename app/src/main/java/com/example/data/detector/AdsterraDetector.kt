package com.example.data.detector

import com.example.data.model.AdStatus
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class AdScanResult(
  val status: AdStatus,
  val httpCode: Int,
  val loadTimeMs: Long,
  val matchedScripts: List<String>,
  val matchedKeys: List<String>,
  val nativeContainers: List<String>,
  val expectedKeyFound: Boolean?,
  val summary: String,
  val details: String,
  val internalLinks: List<String> = emptyList(),
  val allClickableLinks: List<String> = emptyList(),
  val popunderAdLinks: List<String> = emptyList(),
)

data class LiveDomReport(
  val scriptUrls: List<String> = emptyList(),
  val atOptionKeys: List<String> = emptyList(),
  val nativeContainerIds: List<String> = emptyList(),
  val renderedNativeCount: Int = 0,
  val totalIframes: Int = 0,
  val visibleAdIframes: Int = 0,
  val expectedKeyMatchedInDom: Boolean = false,
  val pageTitle: String = "",
)

object AdsterraDetector {

  private val client: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(20, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .build()

  val ADSTERRA_HOST_KEYWORDS =
    listOf(
      "highperformanceformat.com",
      "effectivegatecpm.com",
      "profitabledisplaynetwork.com",
      "profitableratecpm.com",
      "revenuecpmgate.com",
      "topcreativeformat.com",
      "adsterra.com",
      "adsterratech.com",
      "revenuenetworkcpm.com",
      "highwaycpm.com",
      "cpmrevenue.com",
      "gatecpm.com",
      "alwingulla.com",
      "acscdn.com",
      "syndication.realsrv.com",
      "displayvertising.com",
      "preferencenews.com",
      "wayfarerorthodox.com",
      "luglawhaulsano.com",
      "otieu.com",
      "glimtors.net",
      "surferpocket.com",
    )

  private val SCRIPT_SRC_REGEX =
    Regex(
      pattern = """<script[^>]+src\s*=\s*["']([^"']+)["']""",
      options = setOf(RegexOption.IGNORE_CASE),
    )

  private val AT_OPTIONS_KEY_REGEX =
    Regex(
      pattern =
        """atOptions\s*=\s*\{[^}]*?['"]key['"]\s*:\s*['"]([a-zA-Z0-9_-]{12,64})['"]""",
      options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )

  private val NATIVE_CONTAINER_REGEX =
    Regex(
      pattern = """id\s*=\s*["'](container-[a-zA-Z0-9_-]{12,64})["']""",
      options = setOf(RegexOption.IGNORE_CASE),
    )

  private val INVOKE_KEY_REGEX =
    Regex(
      pattern = """(?:highperformanceformat|effectivegatecpm|profitabledisplaynetwork|profitableratecpm|topcreativeformat)\.[^/]+/([a-f0-9]{16,64})/invoke\.js""",
      options = setOf(RegexOption.IGNORE_CASE),
    )

  fun normalizeUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    return if (trimmed.startsWith("http://", ignoreCase = true) ||
      trimmed.startsWith("https://", ignoreCase = true)
    ) {
      trimmed
    } else {
      "https://$trimmed"
    }
  }

  fun isAdsterraUrl(url: String, expectedZoneKey: String = ""): Boolean {
    val lower = url.lowercase()
    if (ADSTERRA_HOST_KEYWORDS.any { lower.contains(it) }) return true
    if (lower.contains("/invoke.js") && Regex("""/[a-f0-9]{16,64}/invoke\.js""").containsMatchIn(lower)) {
      return true
    }
    val cleanZone = expectedZoneKey.trim().lowercase()
    if (cleanZone.length >= 6 && lower.contains(cleanZone)) {
      return true
    }
    return false
  }

  suspend fun quickScanWebsite(
    rawUrl: String,
    userAgent: String,
    locale: String,
    expectedZoneKey: String = "",
    proxy: com.example.data.local.ProxyEntity? = null,
  ): AdScanResult =
    withContext(Dispatchers.IO) {
      val url = normalizeUrl(rawUrl)
      if (url.isBlank()) {
        return@withContext AdScanResult(
          status = AdStatus.ERROR,
          httpCode = 0,
          loadTimeMs = 0L,
          matchedScripts = emptyList(),
          matchedKeys = emptyList(),
          nativeContainers = emptyList(),
          expectedKeyFound = null,
          summary = "Invalid website URL",
          details = "URL was empty or malformed.",
        )
      }

      val startNs = System.nanoTime()
      try {
        val activeClient = if (proxy == null) client else ProxyManager.buildOkHttpClient(proxy)
        val acceptLang =
          if (proxy != null && proxy.lastCountry.isNotBlank()) {
            val regionLocale =
              DeviceEnvironmentProfile.resolveLocaleForRegion(proxy.lastCountry, locale)
            val langOnly = regionLocale.substringBefore("-")
            "$regionLocale,$langOnly;q=0.9,en;q=0.8"
          } else {
            val langOnly = locale.substringBefore("-").ifBlank { "en" }
            "$locale,$langOnly;q=0.9,en;q=0.8"
          }
        val isIos = userAgent.contains("iPhone", ignoreCase = true)
        val request =
          Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept-Language", acceptLang)
            .header("Sec-CH-UA-Mobile", "?1")
            .header("Sec-CH-UA-Platform", if (isIos) "\"iOS\"" else "\"Android\"")
            .header(
              "Accept",
              "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
            )
            .get()
            .build()

        activeClient.newCall(request).execute().use { response ->
          val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
          val code = response.code
          val html = response.body?.string().orEmpty()

          if (!response.isSuccessful && html.isBlank()) {
            return@withContext AdScanResult(
              status = AdStatus.ERROR,
              httpCode = code,
              loadTimeMs = elapsedMs,
              matchedScripts = emptyList(),
              matchedKeys = emptyList(),
              nativeContainers = emptyList(),
              expectedKeyFound = null,
              summary = "HTTP $code error while loading page",
              details = "Server returned HTTP $code in ${elapsedMs}ms.",
            )
          }

          val scriptMatches =
            SCRIPT_SRC_REGEX.findAll(html)
              .map { it.groupValues[1] }
              .filter { src -> isAdsterraUrl(src, expectedZoneKey) }
              .distinct()
              .toList()

          val keyMatches =
            buildSet {
                AT_OPTIONS_KEY_REGEX.findAll(html).forEach { add(it.groupValues[1]) }
                INVOKE_KEY_REGEX.findAll(html).forEach { add(it.groupValues[1]) }
              }
              .toList()

          val nativeContainers =
            NATIVE_CONTAINER_REGEX.findAll(html).map { it.groupValues[1] }.distinct().toList()

          val cleanZone = expectedZoneKey.trim()
          val expectedFound =
            if (cleanZone.isNotEmpty()) {
              html.contains(cleanZone, ignoreCase = true) ||
                scriptMatches.any { it.contains(cleanZone, ignoreCase = true) } ||
                keyMatches.any { it.equals(cleanZone, ignoreCase = true) }
            } else {
              null
            }

          val totalTags = scriptMatches.size + keyMatches.size + nativeContainers.size

          val status =
            when {
              !response.isSuccessful -> AdStatus.ERROR
              expectedFound == false && totalTags == 0 -> AdStatus.NOT_FOUND
              expectedFound == false && totalTags > 0 -> AdStatus.PARTIAL
              scriptMatches.isNotEmpty() || keyMatches.isNotEmpty() || nativeContainers.isNotEmpty() ->
                AdStatus.LIVE
              else -> AdStatus.NOT_FOUND
            }

          val summary =
            when (status) {
              AdStatus.LIVE ->
                buildString {
                  append("Adsterra tags in HTML (")
                  append("${scriptMatches.size} script")
                  if (scriptMatches.size != 1) append("s")
                  if (keyMatches.isNotEmpty()) append(", ${keyMatches.size} key")
                  if (nativeContainers.isNotEmpty()) append(", ${nativeContainers.size} native")
                  append(") — open Live View to verify fill")
                }
              AdStatus.PARTIAL ->
                "Ad tags found, but Zone Key '$cleanZone' did not match"
              AdStatus.NOT_FOUND ->
                "No static Adsterra HTML tags found — use Open & Check for JS ads"
              AdStatus.ERROR -> "HTTP $code response received"
              AdStatus.UNCHECKED -> "Not checked"
            }

          val details =
            buildString {
              appendLine("HTTP Status: $code (${elapsedMs}ms)")
              appendLine("Matched Scripts (${scriptMatches.size}):")
              if (scriptMatches.isEmpty()) appendLine("  • None found in initial HTML")
              else scriptMatches.forEach { appendLine("  • $it") }
              appendLine("Detected atOptions / Invoke Keys (${keyMatches.size}):")
              if (keyMatches.isEmpty()) appendLine("  • None")
              else keyMatches.forEach { appendLine("  • $it") }
              appendLine("Native Containers (${nativeContainers.size}):")
              if (nativeContainers.isEmpty()) appendLine("  • None")
              else nativeContainers.forEach { appendLine("  • $it") }
              if (expectedFound != null) {
                appendLine("Expected Zone Key ($cleanZone): ${if (expectedFound) "MATCHED" else "MISSING"}")
              }
            }.trim()

          val internalLinks = WebNavigationGuard.extractSafeInternalLinksFromHtml(html, url)
          val allClickableLinks = WebNavigationGuard.extractRandomAutomationLinksFromHtml(html, url)
          val popunderAdLinks = WebNavigationGuard.extractPopunderAndAdLinksFromHtml(html, url)

          AdScanResult(
            status = status,
            httpCode = code,
            loadTimeMs = elapsedMs,
            matchedScripts = scriptMatches,
            matchedKeys = keyMatches,
            nativeContainers = nativeContainers,
            expectedKeyFound = expectedFound,
            summary = summary,
            details = details,
            internalLinks = internalLinks,
            allClickableLinks = allClickableLinks,
            popunderAdLinks = popunderAdLinks,
          )
        }
      } catch (e: Exception) {
        val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
        AdScanResult(
          status = AdStatus.ERROR,
          httpCode = 0,
          loadTimeMs = elapsedMs,
          matchedScripts = emptyList(),
          matchedKeys = emptyList(),
          nativeContainers = emptyList(),
          expectedKeyFound = null,
          summary = "Connection failed: ${e.message ?: "Network error"}",
          details = "Error after ${elapsedMs}ms: ${e::class.java.simpleName} - ${e.message}",
        )
      }
    }

  fun buildDomInspectionJs(expectedZoneKey: String): String {
    val safeZone = expectedZoneKey.trim().replace("'", "").replace("\"", "")
    return """
      (function() {
        try {
          var keywords = [
            'highperformanceformat.com',
            'effectivegatecpm.com',
            'profitabledisplaynetwork.com',
            'profitableratecpm.com',
            'topcreativeformat.com',
            'adsterra.com',
            'adsterratech.com',
            'revenuenetworkcpm.com',
            'highwaycpm.com',
            'cpmrevenue.com',
            'gatecpm.com',
            'alwingulla.com',
            'acscdn.com',
            'realsrv.com'
          ];
          var expectedZone = '$safeZone'.toLowerCase();
          var scripts = Array.from(document.querySelectorAll('script'));
          var matchedScripts = [];
          var keys = [];

          scripts.forEach(function(s) {
            var src = (s.src || '').trim();
            var low = src.toLowerCase();
            if (src && (keywords.some(function(k) { return low.indexOf(k) !== -1; }) ||
                /\/[a-f0-9]{16,64}\/invoke\.js/i.test(low) ||
                (expectedZone.length >= 6 && low.indexOf(expectedZone) !== -1))) {
              if (matchedScripts.indexOf(src) === -1) matchedScripts.push(src);
            }
            var txt = s.textContent || '';
            var m = txt.match(/['"]key['"]\s*:\s*['"]([a-zA-Z0-9_-]{12,64})['"]/);
            if (m && m[1] && keys.indexOf(m[1]) === -1) {
              keys.push(m[1]);
            }
          });

          if (window.atOptions && window.atOptions.key && keys.indexOf(window.atOptions.key) === -1) {
            keys.push(String(window.atOptions.key));
          }

          if (window.performance && performance.getEntriesByType) {
            performance.getEntriesByType('resource').forEach(function(entry) {
              var n = (entry.name || '').toLowerCase();
              if (keywords.some(function(k) { return n.indexOf(k) !== -1; }) ||
                  /\/[a-f0-9]{16,64}\/invoke\.js/i.test(n)) {
                if (matchedScripts.indexOf(entry.name) === -1) {
                  matchedScripts.push(entry.name);
                }
              }
            });
          }

          var containers = Array.from(document.querySelectorAll('[id^="container-"]'));
          var containerIds = [];
          var renderedNativeCount = 0;
          containers.forEach(function(c) {
            if (c.id) containerIds.push(c.id);
            if (c.children.length > 0 && c.offsetHeight > 0 && c.offsetWidth > 0) renderedNativeCount++;
          });

          var iframes = Array.from(document.querySelectorAll('iframe'));
          var ignoreHosts = ['youtube.com', 'youtu.be', 'vimeo.com', 'google.com/recaptcha', 'maps.google'];
          var visibleAdIframes = 0;
          iframes.forEach(function(f) {
            var rect = f.getBoundingClientRect();
            var fsrc = (f.src || '').toLowerCase();
            var isIgnored = ignoreHosts.some(function(h) { return fsrc.indexOf(h) !== -1; });
            var style = window.getComputedStyle(f);
            var isVisible = style.display !== 'none' && style.visibility !== 'hidden' && parseFloat(style.opacity || '1') > 0;
            if (!isIgnored && isVisible && rect.width >= 100 && rect.height >= 40) {
              visibleAdIframes++;
            }
          });

          var bodyText = document.documentElement ? document.documentElement.innerHTML.toLowerCase() : '';
          var expectedMatched = expectedZone.length >= 6 && bodyText.indexOf(expectedZone) !== -1;

          return JSON.stringify({
            scriptUrls: matchedScripts,
            atOptionKeys: keys,
            nativeContainerIds: containerIds,
            renderedNativeCount: renderedNativeCount,
            totalIframes: iframes.length,
            visibleAdIframes: visibleAdIframes,
            expectedKeyMatchedInDom: expectedMatched,
            pageTitle: document.title || ''
          });
        } catch (err) {
          return JSON.stringify({ error: String(err) });
        }
      })();
    """.trimIndent()
  }

  fun parseDomInspectionResult(rawResult: String?): LiveDomReport? {
    if (rawResult.isNullOrBlank() || rawResult == "null") return null
    return try {
      // evaluateJavascript returns a JSON-encoded string literal
      val unwrapped =
        if (rawResult.startsWith("\"") && rawResult.endsWith("\"")) {
          org.json.JSONTokener(rawResult).nextValue() as? String ?: rawResult
        } else {
          rawResult
        }
      val json = JSONObject(unwrapped)
      if (json.has("error")) return null
      LiveDomReport(
        scriptUrls = json.optJSONArray("scriptUrls").toStringList(),
        atOptionKeys = json.optJSONArray("atOptionKeys").toStringList(),
        nativeContainerIds = json.optJSONArray("nativeContainerIds").toStringList(),
        renderedNativeCount = json.optInt("renderedNativeCount", 0),
        totalIframes = json.optInt("totalIframes", 0),
        visibleAdIframes = json.optInt("visibleAdIframes", 0),
        expectedKeyMatchedInDom = json.optBoolean("expectedKeyMatchedInDom", false),
        pageTitle = json.optString("pageTitle", ""),
      )
    } catch (_: Exception) {
      null
    }
  }

  private fun org.json.JSONArray?.toStringList(): List<String> {
    if (this == null) return emptyList()
    return List(length()) { idx -> optString(idx) }.filter { it.isNotBlank() }
  }
}
