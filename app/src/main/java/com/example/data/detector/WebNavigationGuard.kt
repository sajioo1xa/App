package com.example.data.detector

import java.net.URI

object WebNavigationGuard {

  fun extractHost(url: String): String {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return ""
    val normalized = AdsterraDetector.normalizeUrl(trimmed)
    return runCatching { URI(normalized).host?.lowercase().orEmpty() }
      .getOrDefault("")
      .removePrefix("www.")
      .removePrefix("m.")
      .removePrefix("mobile.")
  }

  fun isSameSite(targetUrl: String, siteUrl: String): Boolean {
    val targetHost = extractHost(targetUrl)
    val siteHost = extractHost(siteUrl)
    if (targetHost.isBlank() || siteHost.isBlank()) return true
    if (targetHost == siteHost) return true
    if (targetHost.endsWith(".$siteHost") || siteHost.endsWith(".$targetHost")) return true

    // Allow Blogger country ccTLD redirects for the exact same blog subdomain (e.g. myblog.blogspot.com -> myblog.blogspot.co.uk)
    val targetSub = targetHost.substringBefore(".blogspot.")
    val siteSub = siteHost.substringBefore(".blogspot.")
    if (targetHost.contains(".blogspot.") &&
      siteHost.contains(".blogspot.") &&
      targetSub.isNotBlank() &&
      targetSub == siteSub
    ) {
      return true
    }
    return false
  }

  fun shouldBlockMainFrameNavigation(
    targetUrl: String,
    siteUrl: String,
    stayOnSite: Boolean,
    hasUserGesture: Boolean = false,
    expectedZoneKey: String = "",
    allowedOverrideUrl: String? = null,
  ): Boolean {
    val trimmed = targetUrl.trim()
    if (trimmed.isEmpty()) return false
    if (trimmed.equals("about:blank", ignoreCase = true)) return false
    if (!allowedOverrideUrl.isNullOrBlank() && trimmed == allowedOverrideUrl) return false

    val scheme = runCatching { URI(trimmed).scheme?.lowercase().orEmpty() }.getOrDefault("")
    if (scheme != "http" && scheme != "https") {
      // Block intent://, market://, tel:, whatsapp://, tg://, etc.
      return true
    }

    // Manual clicks/taps should always open redirects & popunders freely
    if (hasUserGesture) {
      return false
    }

    if (AdsterraDetector.isAdsterraUrl(trimmed, expectedZoneKey)) {
      return true
    }

    if (!stayOnSite) return false
    return !isSameSite(trimmed, siteUrl)
  }

  private val ANCHOR_HREF_REGEX =
    Regex(
      pattern = """<a\b([^>]*)href\s*=\s*["']([^"'#]+)["']([^>]*)>""",
      options = setOf(RegexOption.IGNORE_CASE),
    )

  private val IGNORED_EXTENSIONS =
    setOf(".jpg", ".jpeg", ".png", ".gif", ".webp", ".svg", ".css", ".js", ".pdf", ".xml", ".json", ".zip")

  private val AD_ATTR_HINTS =
    listOf("sponsored", "doubleclick", "googlesyndication", "adsterra", "effectivegatecpm", "highperformanceformat", "profitableratecpm", "container-")

  fun extractSafeInternalLinksFromHtml(html: String, baseUrl: String): List<String> {
    if (html.isBlank() || baseUrl.isBlank()) return emptyList()
    val baseUri = runCatching { URI(AdsterraDetector.normalizeUrl(baseUrl)) }.getOrNull() ?: return emptyList()
    val cleanBase = baseUri.toString().trimEnd('/')
    val results = LinkedHashSet<String>()

    ANCHOR_HREF_REGEX.findAll(html).forEach { match ->
      if (results.size >= 25) return@forEach
      val attrs = (match.groupValues[1] + " " + match.groupValues[3]).lowercase()
      val rawHref = match.groupValues[2].trim()
      if (rawHref.isEmpty() ||
        rawHref.startsWith("javascript:", ignoreCase = true) ||
        rawHref.startsWith("mailto:", ignoreCase = true) ||
        rawHref.startsWith("tel:", ignoreCase = true)
      ) {
        return@forEach
      }
      if (attrs.contains("_blank") || AD_ATTR_HINTS.any { attrs.contains(it) }) {
        return@forEach
      }

      val resolved = runCatching { baseUri.resolve(rawHref).toString() }.getOrNull() ?: return@forEach
      val cleanResolved = resolved.substringBefore("#").trimEnd('/')
      val lower = cleanResolved.lowercase()
      if (!lower.startsWith("http://") && !lower.startsWith("https://")) return@forEach
      if (cleanResolved.equals(cleanBase, ignoreCase = true)) return@forEach
      if (IGNORED_EXTENSIONS.any { lower.substringBefore("?").endsWith(it) }) return@forEach
      if (AdsterraDetector.isAdsterraUrl(cleanResolved)) return@forEach
      if (!isSameSite(cleanResolved, baseUrl)) return@forEach

      results.add(cleanResolved)
    }

    return results.toList()
  }

  fun buildSafeInternalSiteClickJs(siteUrl: String): String {
    val safeSiteHost = extractHost(siteUrl).replace("'", "")
    return """
      (function() {
        try {
          var siteHost = '$safeSiteHost';
          var currentPath = (location.pathname + location.search);
          var normalizeHost = function(h) {
            return (h || '').toLowerCase().replace(/^(www\.|m\.|mobile\.)/, '');
          };
          var isSame = function(h) {
            var nh = normalizeHost(h);
            if (!nh || !siteHost) return false;
            return nh === siteHost || nh.endsWith('.' + siteHost) || siteHost.endsWith('.' + nh);
          };
          var adKeywords = ['adsterra','effectivegatecpm','highperformanceformat','profitableratecpm','topcreativeformat','gatecpm','doubleclick','googlesyndication','sponsored','promo','outclick'];
          var badExt = ['.jpg','.jpeg','.png','.gif','.webp','.svg','.css','.js','.pdf','.xml','.json','.zip'];
          var links = Array.prototype.slice.call(document.querySelectorAll('a[href]'));
          var candidates = [];
          for (var i = 0; i < links.length; i++) {
            var a = links[i];
            var href = (a.getAttribute('href') || '').trim();
            if (!href || href.charAt(0) === '#' || href.indexOf('javascript:') === 0 || href.indexOf('mailto:') === 0 || href.indexOf('tel:') === 0) continue;
            if ((a.getAttribute('target') || '').toLowerCase() === '_blank') continue;
            var rel = (a.getAttribute('rel') || '').toLowerCase();
            if (rel.indexOf('sponsored') !== -1) continue;
            var urlObj;
            try { urlObj = new URL(a.href, location.href); } catch (e) { continue; }
            if (urlObj.protocol !== 'http:' && urlObj.protocol !== 'https:') continue;
            if (!isSame(urlObj.hostname)) continue;
            if ((urlObj.pathname + urlObj.search) === currentPath) continue;
            var lowHref = urlObj.href.toLowerCase();
            var lowPath = urlObj.pathname.toLowerCase();
            var isBad = false;
            for (var k = 0; k < adKeywords.length; k++) {
              if (lowHref.indexOf(adKeywords[k]) !== -1) { isBad = true; break; }
            }
            if (isBad) continue;
            for (var eIdx = 0; eIdx < badExt.length; eIdx++) {
              if (lowPath.endsWith(badExt[eIdx])) { isBad = true; break; }
            }
            if (isBad) continue;
            if (a.closest('iframe, ins, [data-ad], [id*="container-"], [id*="ad-"], [class*="ad-"], [class*="ads"], [class*="sponsor"], [class*="banner"]')) continue;
            var rect = a.getBoundingClientRect();
            if (!rect || rect.width < 24 || rect.height < 14) continue;
            var style = window.getComputedStyle(a);
            if (!style || style.display === 'none' || style.visibility === 'hidden' || style.position === 'fixed') continue;
            var txt = (a.innerText || a.textContent || '').trim();
            if (txt.length < 3) continue;
            candidates.push({ el: a, href: urlObj.href, inArticle: !!a.closest('article, main, .post, .entry-content') });
          }
          if (candidates.length === 0) return 'NONE';
          var preferred = candidates.filter(function(c) { return c.inArticle; });
          var pool = preferred.length > 0 ? preferred : candidates;
          var chosen = pool[Math.floor(Math.random() * pool.length)];
          chosen.el.scrollIntoView({ behavior: 'smooth', block: 'center' });
          setTimeout(function() {
            try { chosen.el.click(); } catch (err) { location.href = chosen.href; }
          }, 350);
          return chosen.href;
        } catch (err) {
          return 'ERROR';
        }
      })();
    """.trimIndent()
  }
}
