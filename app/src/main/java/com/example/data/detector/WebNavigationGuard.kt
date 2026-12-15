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
    withinUserNavigationWindow: Boolean = false,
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

    // Manual clicks/taps and their redirect hops should always load completely
    if (hasUserGesture || withinUserNavigationWindow) {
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
}
