package com.example.data.detector

import java.net.URI

data class PopunderTapTarget(
  val type: String,
  val nx: Float,
  val ny: Float,
  val description: String,
)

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
    withinUserNavigationWindow: Boolean = false,
    expectedZoneKey: String = "",
    allowedOverrideUrl: String? = null,
    allowAdRedirectsOnLoad: Boolean = false,
    isRedirect: Boolean = false,
    hasRenderedMainPage: Boolean = false,
  ): Boolean {
    val trimmed = targetUrl.trim()
    if (trimmed.isEmpty()) return false
    if (trimmed.equals("about:blank", ignoreCase = true)) {
      // Prevent scripts on an already-loaded website from blanking the main WebView via about:blank
      return !allowAdRedirectsOnLoad &&
        !hasUserGesture &&
        siteUrl.startsWith("http", ignoreCase = true)
    }
    if (!allowedOverrideUrl.isNullOrBlank() && trimmed == allowedOverrideUrl) return false

    val scheme = runCatching { URI(trimmed).scheme?.lowercase().orEmpty() }.getOrDefault("")
    if (scheme != "http" && scheme != "https") {
      // Block intent://, market://, tel:, whatsapp://, tg://, etc.
      return true
    }

    // Manual clicks/taps, their redirect hops, and HTTP 3xx server redirects (Smartlinks/shorteners) always load
    if (hasUserGesture || withinUserNavigationWindow || isRedirect) {
      return false
    }

    // Prevent background popunder/ad scripts from hijacking normal websites so site ads remain visible.
    // When running a Smartlink directly (allowAdRedirectsOnLoad = true), let Smartlink + destination load freely.
    if (!allowAdRedirectsOnLoad &&
      (AdsterraDetector.isAdsterraUrl(trimmed, expectedZoneKey) || isPopunderOrAdUrl(trimmed))
    ) {
      return true
    }

    // Once a normal website has visibly rendered, block unclicked cross-origin JS redirects (rotating ad hijacks)
    if (!allowAdRedirectsOnLoad && hasRenderedMainPage && !isSameSite(trimmed, siteUrl)) {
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

  private val UTILITY_PATH_HINTS =
    listOf(
      "/about",
      "/contact",
      "/privacy",
      "/terms",
      "/tos",
      "/policy",
      "/disclaimer",
      "/dmca",
      "/cookie",
      "/faq",
      "/help",
      "/support",
      "/login",
      "/signin",
      "/signup",
      "/register",
      "/account",
      "/profile",
      "/cart",
      "/checkout",
      "/sitemap",
      "/search",
      "/feed",
      "/wp-login",
      "/wp-admin",
    )

  fun isLikelyArticleUrl(url: String): Boolean {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return false
    val uri = runCatching { URI(AdsterraDetector.normalizeUrl(trimmed)) }.getOrNull() ?: return false
    val path = uri.path?.lowercase().orEmpty().trimEnd('/')
    if (path.isEmpty() || path == "/") return false
    if (IGNORED_EXTENSIONS.any { path.endsWith(it) }) return false
    if (AdsterraDetector.isAdsterraUrl(trimmed)) return false
    if (UTILITY_PATH_HINTS.any { hint -> path == hint || path.startsWith("$hint/") || path.contains("$hint-") }) {
      return false
    }
    return true
  }

  fun extractSafeInternalLinksFromHtml(html: String, baseUrl: String): List<String> {
    if (html.isBlank() || baseUrl.isBlank()) return emptyList()
    val baseUri = runCatching { URI(AdsterraDetector.normalizeUrl(baseUrl)) }.getOrNull() ?: return emptyList()
    val cleanBase = baseUri.toString().trimEnd('/')
    val articlePreferred = LinkedHashSet<String>()
    val fallbackLinks = LinkedHashSet<String>()

    ANCHOR_HREF_REGEX.findAll(html).forEach { match ->
      if (articlePreferred.size + fallbackLinks.size >= 35) return@forEach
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

      if (isLikelyArticleUrl(cleanResolved)) {
        articlePreferred.add(cleanResolved)
      } else {
        fallbackLinks.add(cleanResolved)
      }
    }

    return (articlePreferred + fallbackLinks).take(25)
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
          var utilitySlugs = ['/about','/contact','/privacy','/terms','/tos','/policy','/disclaimer','/dmca','/cookie','/faq','/help','/support','/login','/signin','/signup','/register','/account','/profile','/cart','/checkout','/sitemap','/search','/feed','/wp-login','/wp-admin'];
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
            var lowPath = urlObj.pathname.toLowerCase().replace(/\/+$/, '');
            if (!lowPath || lowPath === '/') continue;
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
            var isUtility = false;
            for (var uIdx = 0; uIdx < utilitySlugs.length; uIdx++) {
              var slug = utilitySlugs[uIdx];
              if (lowPath === slug || lowPath.indexOf(slug + '/') === 0 || lowPath.indexOf(slug + '-') !== -1) {
                isUtility = true;
                break;
              }
            }
            var inChromeNav = !!a.closest('nav, header, footer');
            var hasArticleHint = !!a.closest('article, .post, .blog-post, .entry, .entry-content, main, [class*="article"], [class*="post-"]') ||
              !!a.querySelector('h1, h2, h3, h4') ||
              !!a.closest('h1, h2, h3, h4') ||
              lowPath.indexOf('.html') !== -1 ||
              lowPath.split('-').length >= 3;
            candidates.push({
              el: a,
              href: urlObj.href,
              isArticle: !isUtility && !inChromeNav && hasArticleHint,
              isContent: !isUtility && !inChromeNav
            });
          }
          if (candidates.length === 0) return 'NONE';
          var articlePool = candidates.filter(function(c) { return c.isArticle; });
          var contentPool = candidates.filter(function(c) { return c.isContent; });
          var pool = articlePool.length > 0 ? articlePool : (contentPool.length > 0 ? contentPool : candidates);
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

  fun extractRandomAutomationLinksFromHtml(html: String, baseUrl: String): List<String> {
    if (html.isBlank() || baseUrl.isBlank()) return emptyList()
    val baseUri = runCatching { URI(AdsterraDetector.normalizeUrl(baseUrl)) }.getOrNull() ?: return emptyList()
    val cleanBase = baseUri.toString().trimEnd('/')
    val results = LinkedHashSet<String>()

    ANCHOR_HREF_REGEX.findAll(html).forEach { match ->
      if (results.size >= 40) return@forEach
      val rawHref = match.groupValues[2].trim()
      if (rawHref.isEmpty() ||
        rawHref.startsWith("javascript:", ignoreCase = true) ||
        rawHref.startsWith("mailto:", ignoreCase = true) ||
        rawHref.startsWith("tel:", ignoreCase = true)
      ) {
        return@forEach
      }
      val resolved = runCatching { baseUri.resolve(rawHref).toString() }.getOrNull() ?: return@forEach
      val cleanResolved = resolved.substringBefore("#").trimEnd('/')
      val lower = cleanResolved.lowercase()
      if (!lower.startsWith("http://") && !lower.startsWith("https://")) return@forEach
      if (cleanResolved.equals(cleanBase, ignoreCase = true)) return@forEach
      if (IGNORED_EXTENSIONS.any { lower.substringBefore("?").endsWith(it) }) return@forEach
      results.add(cleanResolved)
    }

    return results.toList()
  }

  fun buildRandomWebsiteAndAdClickJs(): String {
    return """
      (function() {
        try {
          var currentHref = location.href.split('#')[0].replace(/\/+$/, '');
          var badExt = ['.jpg','.jpeg','.png','.gif','.webp','.svg','.css','.js','.pdf','.xml','.json','.zip'];
          var links = Array.prototype.slice.call(document.querySelectorAll('a[href]'));
          var candidates = [];
          for (var i = 0; i < links.length; i++) {
            var a = links[i];
            var href = (a.getAttribute('href') || '').trim();
            if (!href || href.charAt(0) === '#' || href.indexOf('javascript:') === 0 || href.indexOf('mailto:') === 0 || href.indexOf('tel:') === 0) continue;
            var urlObj;
            try { urlObj = new URL(a.href, location.href); } catch (e) { continue; }
            if (urlObj.protocol !== 'http:' && urlObj.protocol !== 'https:') continue;
            var cleanHref = urlObj.href.split('#')[0].replace(/\/+$/, '');
            if (cleanHref === currentHref) continue;
            var lowPath = urlObj.pathname.toLowerCase();
            var isAsset = false;
            for (var eIdx = 0; eIdx < badExt.length; eIdx++) {
              if (lowPath.endsWith(badExt[eIdx])) { isAsset = true; break; }
            }
            if (isAsset) continue;
            var rect = a.getBoundingClientRect();
            if (!rect || rect.width < 16 || rect.height < 12) continue;
            var style = window.getComputedStyle(a);
            if (!style || style.display === 'none' || style.visibility === 'hidden' || parseFloat(style.opacity || '1') === 0) continue;
            candidates.push({ el: a, href: urlObj.href });
          }
          if (candidates.length === 0) return 'NONE';
          var chosen = candidates[Math.floor(Math.random() * candidates.length)];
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

  private val POPUNDER_AD_KEYWORDS =
    listOf(
      "adsterra",
      "effectivegatecpm",
      "highperformanceformat",
      "profitableratecpm",
      "revenuecpmgate",
      "topcreativeformat",
      "gatecpm",
      "wayfarerorthodox",
      "luglawhaulsano",
      "popunder",
      "popads",
      "popcash",
      "hilltopads",
      "propeller",
      "monetag",
      "adcash",
      "exoclick",
      "clickadu",
      "admaven",
      "smartlink",
      "directlink",
      "outclick",
    )

  fun isPopunderOrAdUrl(url: String, attrs: String = ""): Boolean {
    val lowUrl = url.lowercase()
    val lowAttrs = attrs.lowercase()
    if (AdsterraDetector.isAdsterraUrl(url)) return true
    if (POPUNDER_AD_KEYWORDS.any { lowUrl.contains(it) || lowAttrs.contains(it) }) return true
    if (lowAttrs.contains("sponsored") || lowAttrs.contains("popunder")) return true
    return false
  }

  fun extractPopunderAndAdLinksFromHtml(html: String, baseUrl: String): List<String> {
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
      val resolved = runCatching { baseUri.resolve(rawHref).toString() }.getOrNull() ?: return@forEach
      val cleanResolved = resolved.substringBefore("#").trimEnd('/')
      val lower = cleanResolved.lowercase()
      if (!lower.startsWith("http://") && !lower.startsWith("https://")) return@forEach
      if (cleanResolved.equals(cleanBase, ignoreCase = true)) return@forEach
      if (IGNORED_EXTENSIONS.any { lower.substringBefore("?").endsWith(it) }) return@forEach

      val externalBlank = !isSameSite(cleanResolved, baseUrl) && attrs.contains("_blank")
      if (isPopunderOrAdUrl(cleanResolved, attrs) || externalBlank) {
        results.add(cleanResolved)
      }
    }

    return results.toList()
  }

  fun buildPopunderTargetFinderJs(): String {
    return """
      (function() {
        try {
          var vw = window.innerWidth || document.documentElement.clientWidth || 360;
          var vh = window.innerHeight || document.documentElement.clientHeight || 640;
          var adKeywords = ['effectivegatecpm','highperformanceformat','profitableratecpm','topcreativeformat','gatecpm','adsterra','popunder','popads','popcash','hilltopads','propeller','monetag','adcash','exoclick','clickadu','admaven','smartlink','directlink'];
          var clampNorm = function(val) {
            return Math.max(0.06, Math.min(0.94, val));
          };
          var inViewport = function(rect) {
            if (!rect || rect.width < 12 || rect.height < 12) return false;
            return rect.right > 0 && rect.bottom > 0 && rect.left < vw && rect.top < vh;
          };

          // 1. Check for high-z-index popunder overlay shields
          var allEls = Array.prototype.slice.call(document.querySelectorAll('div, a, span, ins'));
          for (var i = 0; i < allEls.length; i++) {
            var el = allEls[i];
            if (el.closest('nav, header, footer')) continue;
            var st = window.getComputedStyle(el);
            if (!st || st.display === 'none' || st.visibility === 'hidden' || st.pointerEvents === 'none') continue;
            var z = parseInt(st.zIndex, 10);
            var isOverlayPos = (st.position === 'fixed' || st.position === 'absolute');
            var rect = el.getBoundingClientRect();
            if (isOverlayPos && !isNaN(z) && z >= 10 && rect.width >= 100 && rect.height >= 100 && inViewport(rect)) {
              var cx = Math.max(8, Math.min(vw - 8, (Math.max(0, rect.left) + Math.min(vw, rect.right)) / 2));
              var cy = Math.max(8, Math.min(vh - 8, (Math.max(0, rect.top) + Math.min(vh, rect.bottom)) / 2));
              return JSON.stringify({
                type: 'POPUNDER_OVERLAY',
                nx: clampNorm(cx / vw),
                ny: clampNorm(cy / vh),
                desc: 'Popunder overlay (' + el.tagName + ' z=' + z + ')'
              });
            }
          }

          // 2. Check for explicit visible popunder / ad links (never privacy/contact/articles)
          var links = Array.prototype.slice.call(document.querySelectorAll('a[href], [id*="container-"], ins'));
          var adHits = [];
          for (var j = 0; j < links.length; j++) {
            var item = links[j];
            var st2 = window.getComputedStyle(item);
            if (!st2 || st2.display === 'none' || st2.visibility === 'hidden') continue;
            var rect2 = item.getBoundingClientRect();
            if (!inViewport(rect2)) continue;
            var href = (item.getAttribute('href') || '').toLowerCase();
            var idCls = ((item.id || '') + ' ' + (item.className || '') + ' ' + (item.getAttribute('rel') || '')).toLowerCase();
            var isAd = false;
            for (var k = 0; k < adKeywords.length; k++) {
              if (href.indexOf(adKeywords[k]) !== -1 || idCls.indexOf(adKeywords[k]) !== -1) {
                isAd = true;
                break;
              }
            }
            if (!isAd && item.tagName === 'A' && (item.getAttribute('rel') || '').toLowerCase().indexOf('sponsored') !== -1) {
              isAd = true;
            }
            if (!isAd && item.id && item.id.toLowerCase().indexOf('container-') !== -1) {
              isAd = true;
            }
            if (isAd) {
              var ax = Math.max(8, Math.min(vw - 8, (Math.max(0, rect2.left) + Math.min(vw, rect2.right)) / 2));
              var ay = Math.max(8, Math.min(vh - 8, (Math.max(0, rect2.top) + Math.min(vh, rect2.bottom)) / 2));
              adHits.push({
                type: 'POPUNDER_AD_LINK',
                nx: clampNorm(ax / vw),
                ny: clampNorm(ay / vh),
                desc: 'Popunder/Ad target (' + (href ? href.slice(0, 42) : item.id || item.tagName) + ')'
              });
            }
          }
          if (adHits.length > 0) {
            return JSON.stringify(adHits[Math.floor(Math.random() * adHits.length)]);
          }

          // 3. Standard JS Popunder triggers on document/window: pick a safe non-link surface so articles/privacy/contact are never clicked
          var samplePoints = [
            [0.50, 0.45], [0.32, 0.42], [0.68, 0.42],
            [0.50, 0.62], [0.22, 0.55], [0.78, 0.55],
            [0.08, 0.50], [0.92, 0.50], [0.50, 0.25]
          ];
          for (var p = 0; p < samplePoints.length; p++) {
            var sx = vw * samplePoints[p][0];
            var sy = vh * samplePoints[p][1];
            var hit = document.elementFromPoint(sx, sy);
            if (!hit) continue;
            if (hit.closest('a[href], button, input, select, textarea, label, nav, header, footer')) continue;
            return JSON.stringify({
              type: 'POPUNDER_SURFACE_TAP',
              nx: samplePoints[p][0],
              ny: samplePoints[p][1],
              desc: 'Popunder trigger tap (' + hit.tagName + ')'
            });
          }

          return JSON.stringify({
            type: 'NO_SAFE_SPOT',
            nx: 0.08,
            ny: 0.50,
            desc: 'Skipped non-ad links (no blank popunder spot)'
          });
        } catch (err) {
          return JSON.stringify({ error: String(err) });
        }
      })();
    """.trimIndent()
  }

  private val JSON_STRING_FIELD =
    { key: String ->
      Regex(""""$key"\s*:\s*"((?:\\.|[^"\\])*)"""")
    }

  private val JSON_NUMBER_FIELD =
    { key: String ->
      Regex(""""$key"\s*:\s*(-?\d+(?:\.\d+)?)""")
    }

  fun parsePopunderTargetResult(rawResult: String?): PopunderTapTarget? {
    if (rawResult.isNullOrBlank() || rawResult == "null") return null
    return try {
      val trimmed = rawResult.trim()
      val unwrapped =
        if (trimmed.startsWith("\"") && trimmed.endsWith("\"") && trimmed.length >= 2) {
          trimmed
            .substring(1, trimmed.length - 1)
            .replace("\\\"", "\"")
            .replace("\\\\", "\\")
        } else {
          trimmed
        }
      if (unwrapped.contains("\"error\"")) return null
      val type = JSON_STRING_FIELD("type").find(unwrapped)?.groupValues?.getOrNull(1).orEmpty()
      if (type.isBlank()) return null
      val nx =
        JSON_NUMBER_FIELD("nx")
          .find(unwrapped)
          ?.groupValues
          ?.getOrNull(1)
          ?.toFloatOrNull()
          ?.coerceIn(0.05f, 0.95f) ?: 0.5f
      val ny =
        JSON_NUMBER_FIELD("ny")
          .find(unwrapped)
          ?.groupValues
          ?.getOrNull(1)
          ?.toFloatOrNull()
          ?.coerceIn(0.05f, 0.95f) ?: 0.45f
      val desc =
        JSON_STRING_FIELD("desc").find(unwrapped)?.groupValues?.getOrNull(1).orEmpty().ifBlank {
          type
        }
      PopunderTapTarget(type = type, nx = nx, ny = ny, description = desc)
    } catch (_: Exception) {
      null
    }
  }
}
