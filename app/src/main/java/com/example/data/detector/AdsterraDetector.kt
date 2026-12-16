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

data class AuditedAdSlot(
  val index: Int,
  val format: String,
  val width: Int,
  val height: Int,
  val documentTopPx: Int,
  val aboveTheFold: Boolean,
  val inViewportPercent: Int,
  val label: String = "",
)

data class AdPlacementAuditReport(
  val viewportWidth: Int,
  val viewportHeight: Int,
  val scrollY: Int,
  val documentHeight: Int,
  val loadTimeMs: Long,
  val aboveFoldCount: Int,
  val belowFoldCount: Int,
  val totalVisibleAds: Int,
  val viewabilityScore: Int,
  val slots: List<AuditedAdSlot>,
  val recommendations: List<String>,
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
        val lowerUa = userAgent.lowercase()
        val isDesktopUa =
          lowerUa.contains("windows nt") ||
            lowerUa.contains("macintosh") ||
            lowerUa.contains("x11; linux")
        val isIos = lowerUa.contains("iphone") || lowerUa.contains("ipad")
        val secChPlatform =
          when {
            lowerUa.contains("windows nt") -> "\"Windows\""
            lowerUa.contains("macintosh") -> "\"macOS\""
            lowerUa.contains("x11; linux") -> "\"Linux\""
            isIos -> "\"iOS\""
            else -> "\"Android\""
          }
        val request =
          Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept-Language", acceptLang)
            .header("Sec-CH-UA-Mobile", if (isDesktopUa) "?0" else "?1")
            .header("Sec-CH-UA-Platform", secChPlatform)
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

  fun buildPlacementAuditJs(expectedZoneKey: String = ""): String {
    val safeZone = expectedZoneKey.trim().replace("'", "").replace("\"", "")
    return """
      (function() {
        try {
          var vw = Math.round(window.innerWidth || document.documentElement.clientWidth || 0);
          var vh = Math.round(window.innerHeight || document.documentElement.clientHeight || 0);
          var scrollY = Math.round(window.scrollY || window.pageYOffset || 0);
          var docEl = document.documentElement;
          var docH = Math.round(Math.max(docEl ? docEl.scrollHeight : 0, document.body ? document.body.scrollHeight : 0, vh));
          var ignoreHosts = ['youtube.com', 'youtu.be', 'vimeo.com', 'google.com/recaptcha', 'maps.google'];
          var expectedZone = '$safeZone'.toLowerCase();
          var slots = [];
          var seenElements = [];

          function isElementVisible(el) {
            if (!el) return false;
            var style = window.getComputedStyle(el);
            if (style.display === 'none' || style.visibility === 'hidden' || parseFloat(style.opacity || '1') <= 0) {
              return false;
            }
            var rect = el.getBoundingClientRect();
            return rect.width > 0 && rect.height > 0;
          }

          function classifyFrameFormat(w, h, hint) {
            if (w >= 285 && w <= 315 && h >= 235 && h <= 265) return 'Medium Rectangle 300x250';
            if (w >= 300 && w <= 340 && h >= 40 && h <= 110) return 'Mobile Banner ' + w + 'x' + h;
            if (w >= 700 && h >= 75 && h <= 110) return 'Leaderboard 728x90';
            if (w >= 145 && w <= 180 && h >= 280) return 'Skyscraper ' + w + 'x' + h;
            if (w >= 450 && w <= 490 && h >= 45 && h <= 75) return 'Banner 468x60';
            if (hint && hint.indexOf('social') !== -1) return 'Social Bar Widget';
            return 'Display Banner ' + w + 'x' + h;
          }

          function pushSlot(el, format, label) {
            if (!el || seenElements.indexOf(el) !== -1) return;
            var rect = el.getBoundingClientRect();
            var w = Math.round(rect.width);
            var h = Math.round(rect.height);
            if (w < 80 || h < 30) return;
            seenElements.push(el);
            var style = window.getComputedStyle(el);
            var isFixed = style.position === 'fixed';
            var docTop = isFixed ? Math.round(rect.top) : Math.round(rect.top + scrollY);
            var aboveFold = isFixed ? (rect.bottom > 0 && rect.top < vh) : (docTop >= -12 && docTop < vh);
            var visTop = Math.max(0, rect.top);
            var visBottom = Math.min(vh, rect.bottom);
            var visH = Math.max(0, visBottom - visTop);
            var inViewPct = h > 0 ? Math.min(100, Math.max(0, Math.round((visH / h) * 100))) : 0;
            var cleanLabel = String(label || '').replace(/[\r\n|]+/g, ' ').slice(0, 60);
            slots.push({
              index: slots.length + 1,
              format: format,
              width: w,
              height: h,
              documentTopPx: Math.max(0, docTop),
              aboveTheFold: aboveFold,
              inViewportPercent: inViewPct,
              label: cleanLabel
            });
          }

          var containers = Array.from(document.querySelectorAll('[id^="container-"]'));
          containers.forEach(function(c) {
            if (c.children.length > 0 && isElementVisible(c)) {
              var rect = c.getBoundingClientRect();
              pushSlot(c, 'Native Banner ' + Math.round(rect.width) + 'x' + Math.round(rect.height), c.id || 'native-container');
            }
          });

          var iframes = Array.from(document.querySelectorAll('iframe'));
          iframes.forEach(function(f) {
            if (!isElementVisible(f)) return;
            var fsrc = (f.src || '').toLowerCase();
            if (ignoreHosts.some(function(h) { return fsrc.indexOf(h) !== -1; })) return;
            var insideNative = containers.some(function(c) { return c.contains(f); });
            if (insideNative) return;
            var rect = f.getBoundingClientRect();
            var w = Math.round(rect.width);
            var h = Math.round(rect.height);
            if (w >= 100 && h >= 40) {
              var host = '';
              try { host = f.src ? new URL(f.src).hostname : ''; } catch (e) {}
              if (!host && expectedZone && fsrc.indexOf(expectedZone) !== -1) host = expectedZone;
              pushSlot(f, classifyFrameFormat(w, h, fsrc), host || 'iframe');
            }
          });

          var fixedNodes = Array.from(document.querySelectorAll('div, aside, section')).slice(0, 250);
          fixedNodes.forEach(function(node) {
            if (seenElements.indexOf(node) !== -1) return;
            var style = window.getComputedStyle(node);
            if (style.position !== 'fixed') return;
            var z = parseInt(style.zIndex || '0', 10);
            if (isNaN(z) || z < 100) return;
            if (!isElementVisible(node)) return;
            var rect = node.getBoundingClientRect();
            if (rect.width >= 160 && rect.height >= 40 && rect.height <= 320 && rect.width <= vw) {
              var hasAdDescendant = node.querySelector('iframe, [id^="container-"], a[target="_blank"], img') !== null;
              var clsId = ((node.id || '') + ' ' + (typeof node.className === 'string' ? node.className : '')).toLowerCase();
              var looksAd = clsId.indexOf('ad') !== -1 || clsId.indexOf('social') !== -1 || clsId.indexOf('banner') !== -1;
              if (hasAdDescendant || looksAd) {
                pushSlot(node, 'Social Bar / Floating ' + Math.round(rect.width) + 'x' + Math.round(rect.height), node.id || 'floating-widget');
              }
            }
          });

          return JSON.stringify({
            viewportWidth: vw,
            viewportHeight: vh,
            scrollY: scrollY,
            documentHeight: docH,
            slots: slots.slice(0, 20)
          });
        } catch (err) {
          return JSON.stringify({ error: String(err) });
        }
      })();
    """.trimIndent()
  }

  fun parsePlacementAuditResult(
    rawResult: String?,
    loadTimeMs: Long = 0L,
  ): AdPlacementAuditReport? {
    if (rawResult.isNullOrBlank() || rawResult == "null") return null
    val unwrapped = unwrapEvaluateJavascriptJson(rawResult)
    if (unwrapped.contains("\"error\"")) return null
    val viewportWidth = extractJsonInt(unwrapped, "viewportWidth") ?: return null
    val viewportHeight = extractJsonInt(unwrapped, "viewportHeight") ?: return null
    val scrollY = extractJsonInt(unwrapped, "scrollY") ?: 0
    val documentHeight = extractJsonInt(unwrapped, "documentHeight") ?: viewportHeight
    val slots = extractSlotsList(unwrapped)
    val aboveFoldCount = slots.count { it.aboveTheFold }
    val belowFoldCount = slots.count { !it.aboveTheFold }
    val (score, recommendations) =
      computeViewabilityScoreAndRecommendations(
        viewportHeight = viewportHeight,
        loadTimeMs = loadTimeMs,
        slots = slots,
      )
    return AdPlacementAuditReport(
      viewportWidth = viewportWidth,
      viewportHeight = viewportHeight,
      scrollY = scrollY,
      documentHeight = documentHeight,
      loadTimeMs = loadTimeMs,
      aboveFoldCount = aboveFoldCount,
      belowFoldCount = belowFoldCount,
      totalVisibleAds = slots.size,
      viewabilityScore = score,
      slots = slots,
      recommendations = recommendations,
    )
  }

  fun computeViewabilityScoreAndRecommendations(
    viewportHeight: Int,
    loadTimeMs: Long,
    slots: List<AuditedAdSlot>,
  ): Pair<Int, List<String>> {
    val aboveFoldCount = slots.count { it.aboveTheFold }
    val belowFoldCount = slots.count { !it.aboveTheFold }
    val recommendations = mutableListOf<String>()

    if (slots.isEmpty()) {
      recommendations +=
        "No rendered ad containers found yet — wait for ad scripts to fill or tap Re-Check DOM."
      if (loadTimeMs > 4500L) {
        recommendations +=
          "Page load took ${loadTimeMs}ms — faster initial page speed gives ad scripts more time to render."
      }
      return 0 to recommendations
    }

    var score = 25
    if (aboveFoldCount >= 1) {
      score += 30
    } else {
      recommendations +=
        "All $belowFoldCount rendered ad slot(s) sit below the initial ${viewportHeight}px fold — placing a top banner higher helps real visitors see it."
    }

    val hasStrongMobileFormat =
      slots.any {
        it.format.contains("300x250") ||
          it.format.contains("Native", ignoreCase = true) ||
          it.format.contains("Social Bar", ignoreCase = true)
      }
    if (hasStrongMobileFormat) {
      score += 20
    } else {
      recommendations +=
        "Consider testing a 300x250 Medium Rectangle or Native Banner inside main article content for clear mobile visibility."
    }

    val maxViewportPct = slots.maxOfOrNull { it.inViewportPercent } ?: 0
    if (maxViewportPct >= 50) {
      score += 15
    } else if (belowFoldCount > 0) {
      recommendations +=
        "Tap \"Scroll to Ad\" below to visually verify how your lower placements fit on this phone screen."
    }

    when {
      loadTimeMs in 1L..2800L -> score += 10
      loadTimeMs in 2801L..4500L -> score += 5
      loadTimeMs > 4500L -> {
        recommendations +=
          "Slow page load (${loadTimeMs}ms) — optimizing heavy scripts/images improves real visitor viewability."
      }
    }

    if (aboveFoldCount > 3) {
      score = (score - 12).coerceAtLeast(10)
      recommendations +=
        "$aboveFoldCount ads are stacked above the fold — keeping spacing cleaner improves readability and engagement."
    }

    if (recommendations.isEmpty()) {
      recommendations +=
        "Good layout balance: at least one visible placement appears in the initial fold with healthy load speed."
    }

    return score.coerceIn(0, 100) to recommendations
  }

  private fun unwrapEvaluateJavascriptJson(raw: String): String {
    val trimmed = raw.trim()
    if (!(trimmed.startsWith("\"") && trimmed.endsWith("\"") && trimmed.length >= 2)) {
      return trimmed
    }
    val inner = trimmed.substring(1, trimmed.length - 1)
    val sb = StringBuilder(inner.length)
    var i = 0
    while (i < inner.length) {
      val c = inner[i]
      if (c == '\\' && i + 1 < inner.length) {
        when (val next = inner[i + 1]) {
          '\\' -> {
            sb.append('\\')
            i += 2
          }
          '"' -> {
            sb.append('"')
            i += 2
          }
          'n' -> {
            sb.append('\n')
            i += 2
          }
          'r' -> {
            sb.append('\r')
            i += 2
          }
          't' -> {
            sb.append('\t')
            i += 2
          }
          '/' -> {
            sb.append('/')
            i += 2
          }
          else -> {
            sb.append(next)
            i += 2
          }
        }
      } else {
        sb.append(c)
        i++
      }
    }
    return sb.toString()
  }

  private fun extractJsonInt(json: String, key: String): Int? {
    val match = Regex(""""$key"\s*:\s*(-?\d+)""").find(json) ?: return null
    return match.groupValues[1].toIntOrNull()
  }

  private fun extractJsonBoolean(json: String, key: String): Boolean? {
    val match = Regex(""""$key"\s*:\s*(true|false)""").find(json) ?: return null
    return match.groupValues[1].toBooleanStrictOrNull()
  }

  private fun extractJsonString(json: String, key: String): String {
    val match = Regex(""""$key"\s*:\s*"((?:[^"\\]|\\.)*)"""").find(json) ?: return ""
    return match.groupValues[1]
      .replace("\\\"", "\"")
      .replace("\\\\", "\\")
  }

  private fun extractSlotsList(json: String): List<AuditedAdSlot> {
    val arrayMatch =
      Regex(""""slots"\s*:\s*\[(.*?)\]""", setOf(RegexOption.DOT_MATCHES_ALL)).find(json)
        ?: return emptyList()
    val arrayBody = arrayMatch.groupValues[1].trim()
    if (arrayBody.isEmpty()) return emptyList()
    val objectChunks = Regex("""\{[^{}]*\}""").findAll(arrayBody).map { it.value }.toList()
    return objectChunks.mapIndexedNotNull { idx, obj ->
      val width = extractJsonInt(obj, "width") ?: return@mapIndexedNotNull null
      val height = extractJsonInt(obj, "height") ?: return@mapIndexedNotNull null
      AuditedAdSlot(
        index = extractJsonInt(obj, "index") ?: (idx + 1),
        format = extractJsonString(obj, "format").ifBlank { "Display ${width}x$height" },
        width = width,
        height = height,
        documentTopPx = extractJsonInt(obj, "documentTopPx") ?: 0,
        aboveTheFold = extractJsonBoolean(obj, "aboveTheFold") ?: false,
        inViewportPercent = extractJsonInt(obj, "inViewportPercent") ?: 0,
        label = extractJsonString(obj, "label"),
      )
    }
  }

  private fun org.json.JSONArray?.toStringList(): List<String> {
    if (this == null) return emptyList()
    return List(length()) { idx -> optString(idx) }.filter { it.isNotBlank() }
  }
}
