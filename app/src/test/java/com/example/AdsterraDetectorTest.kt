package com.example

import com.example.data.detector.AdsterraDetector
import com.example.data.detector.DeviceEnvironmentProfile
import com.example.data.detector.PhonePresets
import com.example.data.detector.ProxyManager
import com.example.data.detector.WebNavigationGuard
import com.example.data.local.PhoneProfileEntity
import com.example.data.local.ProxyEntity
import com.example.data.model.AdStatus
import com.example.data.model.AutomationDeviceMode
import com.example.data.model.ProxyMode
import com.example.data.model.ProxyProtocol
import com.example.ui.AdPulseViewModel
import com.example.ui.AutomationController
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdsterraDetectorTest {

  @Test
  fun normalizeUrl_addsHttpsWhenMissing() {
    assertEquals("https://example.com", AdsterraDetector.normalizeUrl("example.com"))
    assertEquals("http://staging.test", AdsterraDetector.normalizeUrl("  http://staging.test "))
    assertEquals("", AdsterraDetector.normalizeUrl("   "))
  }

  @Test
  fun isAdsterraUrl_matchesKnownDomainsAndZoneKeys() {
    assertTrue(
      AdsterraDetector.isAdsterraUrl(
        "https://www.highperformanceformat.com/abc123def4567890/invoke.js"
      )
    )
    assertTrue(
      AdsterraDetector.isAdsterraUrl("https://pl2456789.effectivegatecpm.com/12/34/56/abc.js")
    )
    assertTrue(
      AdsterraDetector.isAdsterraUrl(
        "https://cdn.custom.com/9f8e7d6c5b4a3210/script.js",
        "9f8e7d6c5b4a3210",
      )
    )
    assertFalse(AdsterraDetector.isAdsterraUrl("https://fonts.googleapis.com/css2?family=Inter"))
  }

  @Test
  fun buildDomInspectionJs_embedsSanitizedZoneKey() {
    val js = AdsterraDetector.buildDomInspectionJs("zone'12345\"test")
    assertTrue(js.contains("zone12345test"))
    assertTrue(js.contains("window.atOptions"))
  }

  @Test
  fun generateBatchProfiles_createsTenThousandMixedCompanyProfiles() {
    val presets = PhonePresets.defaultProfiles()
    val batch = PhonePresets.generateBatchProfiles(count = 10_000 - presets.size, startingNumber = presets.size)
    val allPhones = presets + batch
    assertEquals(10_000, allPhones.size)
    assertEquals(10_000, allPhones.map { it.label }.distinct().size)
    assertTrue(allPhones.map { it.brand }.distinct().size >= 18)
    assertTrue(allPhones.all { it.userAgent.isNotBlank() && it.cleanSession })
  }

  @Test
  fun adStatusFromName_fallsBackToUnchecked() {
    assertEquals(AdStatus.LIVE, AdStatus.fromName("LIVE"))
    assertEquals(AdStatus.UNCHECKED, AdStatus.fromName("UNKNOWN"))
  }

  @Test
  fun parseProxyString_parsesAllCommonFormats() {
    val p1 = ProxyManager.parseProxyString("192.168.1.10:8080")
    assertNotNull(p1)
    assertEquals(ProxyProtocol.HTTP, p1!!.protocol)
    assertEquals("192.168.1.10", p1.host)
    assertEquals(8080, p1.port)
    assertEquals("", p1.username)

    val p2 = ProxyManager.parseProxyString("gate.smartproxy.com:7000:user1:pass:word")
    assertNotNull(p2)
    assertEquals("gate.smartproxy.com", p2!!.host)
    assertEquals(7000, p2.port)
    assertEquals("user1", p2.username)
    assertEquals("pass:word", p2.password)

    val p3 = ProxyManager.parseProxyString("socks5://myuser:secret@10.0.0.5:1080")
    assertNotNull(p3)
    assertEquals(ProxyProtocol.SOCKS5, p3!!.protocol)
    assertEquals("10.0.0.5", p3.host)
    assertEquals(1080, p3.port)
    assertEquals("myuser", p3.username)
    assertEquals("secret", p3.password)

    assertNull(ProxyManager.parseProxyString("invalid-proxy"))
    assertEquals(ProxyMode.STICKY, ProxyMode.fromName("STICKY"))
  }

  @Test
  fun resolveEffectiveProxy_followsGlobalUnlessPhoneHasDedicatedProxy() {
    val globalProxy =
      ProxyEntity(id = 10L, label = "Global Rotating", host = "1.1.1.1", port = 8000, isActive = true)
    val dedicatedProxy =
      ProxyEntity(id = 20L, label = "Dedicated Sticky", host = "2.2.2.2", port = 9000, isActive = false)
    val allProxies = listOf(globalProxy, dedicatedProxy)

    val followingPhone =
      PhoneProfileEntity(
        id = 1L,
        label = "Galaxy",
        brand = "Samsung",
        model = "S24",
        osVersion = "Android 14",
        userAgent = "UA",
        viewportWidth = 412,
        viewportHeight = 915,
        assignedProxyId = null,
      )
    val dedicatedPhone = followingPhone.copy(id = 2L, assignedProxyId = 20L)
    val deletedDedicatedPhone = followingPhone.copy(id = 3L, assignedProxyId = 999L)

    assertEquals(globalProxy, ProxyManager.resolveEffectiveProxy(followingPhone, globalProxy, allProxies))
    assertEquals(dedicatedProxy, ProxyManager.resolveEffectiveProxy(dedicatedPhone, globalProxy, allProxies))
    assertEquals(globalProxy, ProxyManager.resolveEffectiveProxy(deletedDedicatedPhone, globalProxy, allProxies))
    assertNull(ProxyManager.resolveEffectiveProxy(followingPhone, null, allProxies))
  }

  @Test
  fun automationScheduler_picksDistinctPhonesAndDistinctProxiesWithinDurationRange() {
    val phones =
      (1L..10L).map { id ->
        PhoneProfileEntity(
          id = id,
          label = "Phone #$id",
          brand = "Brand",
          model = "Model",
          osVersion = "Android 14",
          userAgent = "UA",
          viewportWidth = 412,
          viewportHeight = 915,
        )
      }
    val proxies =
      (1L..5L).map { id ->
        ProxyEntity(id = id, label = "Proxy #$id", host = "10.0.0.$id", port = 8080)
      }

    val chosenPhones = mutableSetOf<Long>()
    val chosenProxies = mutableSetOf<Long>()
    repeat(5) { idx ->
      val p = AutomationController.pickRandomPhone(phones, chosenPhones, Random(42 + idx))
      assertFalse(p.id in chosenPhones)
      chosenPhones.add(p.id)

      val proxy =
        AutomationController.pickDistinctProxyForSlot(
          slotIndex = idx,
          rotationStep = idx,
          proxies = proxies,
          usedProxyIds = chosenProxies,
          phone = p,
        )
      assertNotNull(proxy)
      assertFalse(proxy!!.id in chosenProxies)
      chosenProxies.add(proxy.id)

      val dur = AutomationController.randomDurationSeconds(60, 180, Random(99 + idx))
      assertTrue(dur in 60..180)
    }
    assertEquals(5, chosenPhones.size)
    assertEquals(5, chosenProxies.size)
  }

  @Test
  fun automationScheduler_neverReusesUsedStickyProxies() {
    val phone =
      PhoneProfileEntity(
        id = 1L,
        label = "Pixel 9",
        brand = "Google",
        model = "Pixel 9",
        osVersion = "Android 15",
        userAgent = "UA",
        viewportWidth = 412,
        viewportHeight = 915,
        assignedProxyId = 100L,
      )
    val dbUsedSticky =
      ProxyEntity(
        id = 100L,
        label = "Used Sticky 1",
        host = "10.0.0.1",
        port = 8001,
        mode = ProxyMode.STICKY.name,
        isUsed = true,
      )
    val sessionConsumedSticky =
      ProxyEntity(
        id = 101L,
        label = "Session Sticky 2",
        host = "10.0.0.2",
        port = 8002,
        mode = ProxyMode.STICKY.name,
        isUsed = false,
      )
    val freshSticky =
      ProxyEntity(
        id = 102L,
        label = "Fresh Sticky 3",
        host = "10.0.0.3",
        port = 8003,
        mode = ProxyMode.STICKY.name,
        isUsed = false,
      )
    val rotating =
      ProxyEntity(
        id = 200L,
        label = "Rotating Pool",
        host = "10.0.0.4",
        port = 8004,
        mode = ProxyMode.ROTATING.name,
      )

    val pickedFresh =
      AutomationController.pickDistinctProxyForSlot(
        slotIndex = 0,
        rotationStep = 0,
        proxies = listOf(dbUsedSticky, sessionConsumedSticky, freshSticky),
        usedProxyIds = emptySet(),
        consumedStickyIds = setOf(101L),
        phone = phone,
      )
    assertEquals(102L, pickedFresh?.id)

    val noneLeft =
      AutomationController.pickDistinctProxyForSlot(
        slotIndex = 0,
        rotationStep = 0,
        proxies = listOf(dbUsedSticky, sessionConsumedSticky),
        usedProxyIds = emptySet(),
        consumedStickyIds = setOf(101L),
        phone = phone,
      )
    assertNull(noneLeft)

    val fallbackToRotating =
      AutomationController.pickDistinctProxyForSlot(
        slotIndex = 1,
        rotationStep = 0,
        proxies = listOf(dbUsedSticky, sessionConsumedSticky, rotating),
        usedProxyIds = setOf(200L),
        consumedStickyIds = setOf(101L),
        phone = phone,
      )
    assertEquals(200L, fallbackToRotating?.id)
  }

  @Test
  fun deviceEnvironmentProfile_alignsTimezoneAndPlatformWithProxyCountryAndPhone() {
    val iphone =
      PhoneProfileEntity(
        id = 12L,
        label = "iPhone 15 Pro",
        brand = "Apple",
        model = "iPhone 15 Pro",
        osVersion = "iOS 17.5",
        userAgent = "UA",
        viewportWidth = 393,
        viewportHeight = 852,
        locale = "en-US",
      )
    val samsung =
      PhoneProfileEntity(
        id = 25L,
        label = "Galaxy S24",
        brand = "Samsung",
        model = "S24",
        osVersion = "Android 14",
        userAgent = "UA",
        viewportWidth = 412,
        viewportHeight = 915,
        locale = "en-US",
      )

    val ukIphoneEnv = DeviceEnvironmentProfile.buildForPhone(iphone, proxyCountry = "United Kingdom")
    assertEquals("Europe/London", ukIphoneEnv.timezoneId)
    assertEquals("en-GB", ukIphoneEnv.localeTag)
    assertEquals("iPhone", ukIphoneEnv.platform)
    assertEquals("Apple Computer, Inc.", ukIphoneEnv.vendor)

    val pkAndroidEnv = DeviceEnvironmentProfile.buildForPhone(samsung, proxyCountry = "Pakistan")
    assertEquals("Asia/Karachi", pkAndroidEnv.timezoneId)
    assertEquals(-300, pkAndroidEnv.jsTimezoneOffsetMinutes)
    assertEquals("Linux armv8l", pkAndroidEnv.platform)

    val initJs = DeviceEnvironmentProfile.buildEnvironmentInitJs(pkAndroidEnv)
    assertTrue(initJs.contains("Asia/Karachi"))
    assertTrue(initJs.contains("Linux armv8l"))
    assertTrue(initJs.contains("getTimezoneOffset"))
  }

  @Test
  fun parseBulkProxyList_handlesMultipleFormatsAndDeduplicates() {
    val raw =
      """
      # Comment line
      192.168.1.10:8080
      192.168.1.10:8080
      gate.smartproxy.com:7000:user1:pass1
      socks5://u2:p2@10.0.0.5:1080
      45.10.20.30,9000,csvuser,csvpass
      1.1.1.1:8000, 2.2.2.2:8001
      not-a-valid-proxy
      """.trimIndent()

    val result = ProxyManager.parseBulkProxyList(raw, ProxyProtocol.HTTPS)
    assertEquals(6, result.parsed.size)
    assertEquals(1, result.skippedDuplicates)
    assertEquals(listOf("not-a-valid-proxy"), result.invalidLines)
    assertEquals(ProxyProtocol.HTTPS, result.parsed[0].protocol)
    assertEquals(ProxyProtocol.SOCKS5, result.parsed[2].protocol)
    assertEquals("csvuser", result.parsed[3].username)
    assertEquals("1.1.1.1", result.parsed[4].host)
    assertEquals("2.2.2.2", result.parsed[5].host)
  }

  @Test
  fun webNavigationGuard_blocksExternalRedirectsAndAllowsSameSite() {
    val siteUrl = "https://mysite.com/post-1"

    // Same site / www / subdomain allowed
    assertFalse(
      WebNavigationGuard.shouldBlockMainFrameNavigation(
        targetUrl = "https://www.mysite.com/post-2",
        siteUrl = siteUrl,
        stayOnSite = true,
      )
    )
    assertFalse(
      WebNavigationGuard.shouldBlockMainFrameNavigation(
        targetUrl = "https://blog.mysite.com/feed",
        siteUrl = siteUrl,
        stayOnSite = true,
      )
    )

    // Blogger country ccTLD allowed for same blog
    assertFalse(
      WebNavigationGuard.shouldBlockMainFrameNavigation(
        targetUrl = "https://myadblog.blogspot.co.uk/2026/news.html",
        siteUrl = "https://myadblog.blogspot.com",
        stayOnSite = true,
      )
    )

    // Normal websites & non-ad redirects allowed when stayOnSite = false; background ad hijacks blocked unless allowAdRedirectsOnLoad = true (Smartlink)
    assertTrue(
      WebNavigationGuard.shouldBlockMainFrameNavigation(
        targetUrl = "https://random-offer-page.xyz/landing",
        siteUrl = siteUrl,
        stayOnSite = true,
        hasUserGesture = false,
      )
    )
    assertFalse(
      WebNavigationGuard.shouldBlockMainFrameNavigation(
        targetUrl = "https://news-partner.com/article",
        siteUrl = siteUrl,
        stayOnSite = false,
        hasUserGesture = false,
      )
    )
    assertTrue(
      WebNavigationGuard.shouldBlockMainFrameNavigation(
        targetUrl = "https://www.effectivegatecpm.com/xyz123",
        siteUrl = siteUrl,
        stayOnSite = false,
        hasUserGesture = false,
        allowAdRedirectsOnLoad = false,
      )
    )
    assertFalse(
      WebNavigationGuard.shouldBlockMainFrameNavigation(
        targetUrl = "https://www.effectivegatecpm.com/xyz123",
        siteUrl = "https://www.effectivegatecpm.com/xyz123",
        stayOnSite = false,
        hasUserGesture = false,
        allowAdRedirectsOnLoad = true,
      )
    )
    assertFalse(
      WebNavigationGuard.shouldBlockMainFrameNavigation(
        targetUrl = "https://random-offer-page.xyz/landing",
        siteUrl = "https://www.effectivegatecpm.com/xyz123",
        stayOnSite = false,
        hasUserGesture = false,
        allowAdRedirectsOnLoad = true,
      )
    )
    assertTrue(
      WebNavigationGuard.shouldBlockMainFrameNavigation(
        targetUrl = "intent://open#Intent;scheme=https;end",
        siteUrl = siteUrl,
        stayOnSite = false,
        hasUserGesture = true,
      )
    )
    // HTTP 3xx redirects (custom Smartlink / shortener hops) are always allowed
    assertFalse(
      WebNavigationGuard.shouldBlockMainFrameNavigation(
        targetUrl = "https://www.revenuecpmgate.com/smartlink?id=77",
        siteUrl = "https://short.link/go",
        stayOnSite = false,
        hasUserGesture = false,
        allowAdRedirectsOnLoad = false,
        isRedirect = true,
      )
    )
    // Scripts cannot blank an already-loaded website via about:blank
    assertTrue(
      WebNavigationGuard.shouldBlockMainFrameNavigation(
        targetUrl = "about:blank",
        siteUrl = siteUrl,
        stayOnSite = false,
        hasUserGesture = false,
        allowAdRedirectsOnLoad = false,
      )
    )
    // Post-render unclicked cross-origin JS redirects (unknown rotating ad domains) are blocked
    assertTrue(
      WebNavigationGuard.shouldBlockMainFrameNavigation(
        targetUrl = "https://unknown-rotator-cdn.xyz/lander",
        siteUrl = siteUrl,
        stayOnSite = false,
        hasUserGesture = false,
        allowAdRedirectsOnLoad = false,
        isRedirect = false,
        hasRenderedMainPage = true,
      )
    )

    // Manual user tap/click allows external redirects & popunders
    assertFalse(
      WebNavigationGuard.shouldBlockMainFrameNavigation(
        targetUrl = "https://random-offer-page.xyz/landing",
        siteUrl = siteUrl,
        stayOnSite = true,
        hasUserGesture = true,
      )
    )
    assertFalse(
      WebNavigationGuard.shouldBlockMainFrameNavigation(
        targetUrl = "https://www.effectivegatecpm.com/xyz123",
        siteUrl = siteUrl,
        stayOnSite = true,
        hasUserGesture = true,
      )
    )

    // Explicit Allow override lets one-time navigation proceed
    assertFalse(
      WebNavigationGuard.shouldBlockMainFrameNavigation(
        targetUrl = "https://partner-site.com/article",
        siteUrl = siteUrl,
        stayOnSite = true,
        allowedOverrideUrl = "https://partner-site.com/article",
      )
    )
  }

  @Test
  fun extractSafeInternalLinksFromHtml_onlyReturnsSameSiteContentLinksAndExcludesAds() {
    val html =
      """
      <html><body>
        <a href="/post-1">First Article</a>
        <a href="https://www.mysite.com/about">About Us</a>
        <a href="https://mysite.com/image.png">Logo</a>
        <a href="https://www.effectivegatecpm.com/ad123">Ad Link</a>
        <a href="/promo" target="_blank">Popup Link</a>
        <a href="/sponsor" rel="sponsored">Sponsored</a>
        <a href="https://external-partner.com/offer">External</a>
      </body></html>
      """.trimIndent()

    val links = WebNavigationGuard.extractSafeInternalLinksFromHtml(html, "https://mysite.com")
    assertEquals(
      listOf("https://mysite.com/post-1", "https://www.mysite.com/about"),
      links,
    )
  }

  @Test
  fun automationController_schedulesExactlyOneInFivePhonesForSiteClick() {
    val cycleOffset = 2
    val batch1 = (0L..4L).count { AutomationController.shouldClickSiteInCycle(it, cycleOffset) }
    val batch2 = (5L..9L).count { AutomationController.shouldClickSiteInCycle(it, cycleOffset) }
    val batch4 = (0L..19L).count { AutomationController.shouldClickSiteInCycle(it, cycleOffset) }
    assertEquals(1, batch1)
    assertEquals(1, batch2)
    assertEquals(4, batch4)
  }

  @Test
  fun webNavigationGuard_allowsMultiHopRedirectsWithinUserClickWindow() {
    val siteUrl = "https://publisher-blog.com/post-1"

    // Automatic unclicked redirect without user gesture or active click window stays blocked
    assertTrue(
      WebNavigationGuard.shouldBlockMainFrameNavigation(
        targetUrl = "https://advertiser-site.com/offer",
        siteUrl = siteUrl,
        stayOnSite = true,
        hasUserGesture = false,
        withinUserNavigationWindow = false,
      )
    )

    // Hop 2 & Hop 3 after user click (hasUserGesture=false on HTTP 302 / JS redirect) load cleanly
    assertFalse(
      WebNavigationGuard.shouldBlockMainFrameNavigation(
        targetUrl = "https://www.effectivegatecpm.com/redirect?id=99",
        siteUrl = siteUrl,
        stayOnSite = true,
        hasUserGesture = false,
        withinUserNavigationWindow = true,
      )
    )
    assertFalse(
      WebNavigationGuard.shouldBlockMainFrameNavigation(
        targetUrl = "https://any-normal-website.org/landing",
        siteUrl = siteUrl,
        stayOnSite = true,
        hasUserGesture = false,
        withinUserNavigationWindow = true,
      )
    )

    // Non-http schemes like intent:// remain blocked even inside click window
    assertTrue(
      WebNavigationGuard.shouldBlockMainFrameNavigation(
        targetUrl = "intent://app#Intent;scheme=https;end",
        siteUrl = siteUrl,
        stayOnSite = true,
        hasUserGesture = false,
        withinUserNavigationWindow = true,
      )
    )
  }

  @Test
  fun automationScheduler_randomlyUsesAllAddedProxiesAcrossCycle() {
    val proxies =
      (1L..8L).map { id ->
        ProxyEntity(
          id = id,
          label = "Proxy #$id",
          host = "10.10.0.$id",
          port = 8000 + id.toInt(),
          mode = ProxyMode.ROTATING.name,
        )
      }
    val phone =
      PhoneProfileEntity(
        id = 1L,
        label = "Pixel 9",
        brand = "Google",
        model = "Pixel 9",
        osVersion = "Android 15",
        userAgent = "UA",
        viewportWidth = 412,
        viewportHeight = 915,
      )

    val cycleUsed = mutableSetOf<Long>()
    val firstSequence = mutableListOf<Long>()
    val rng1 = Random(12345)
    repeat(8) { idx ->
      val picked =
        AutomationController.pickDistinctProxyForSlot(
          slotIndex = idx % 3,
          rotationStep = idx,
          proxies = proxies,
          usedProxyIds = emptySet(),
          cycleUsedProxyIds = cycleUsed,
          phone = phone,
          random = rng1,
        )
      assertNotNull(picked)
      cycleUsed.add(picked!!.id)
      firstSequence.add(picked.id)
    }

    // All 8 added proxies must be visited across the 8-pick cycle (no proxy starved)
    assertEquals((1L..8L).toSet(), firstSequence.toSet())

    // Next pick wraps cleanly into a fresh random cycle
    val nextWrapPick =
      AutomationController.pickDistinctProxyForSlot(
        slotIndex = 0,
        rotationStep = 8,
        proxies = proxies,
        usedProxyIds = emptySet(),
        cycleUsedProxyIds = cycleUsed,
        phone = phone,
        random = rng1,
      )
    assertNotNull(nextWrapPick)
    assertTrue(nextWrapPick!!.id in 1L..8L)

    // A different random seed yields a different random sequence (not hardcoded deterministic order)
    val cycleUsed2 = mutableSetOf<Long>()
    val secondSequence = mutableListOf<Long>()
    val rng2 = Random(98765)
    repeat(8) { idx ->
      val picked =
        AutomationController.pickDistinctProxyForSlot(
          slotIndex = idx % 3,
          rotationStep = idx,
          proxies = proxies,
          usedProxyIds = emptySet(),
          cycleUsedProxyIds = cycleUsed2,
          phone = phone,
          random = rng2,
        )
      assertNotNull(picked)
      cycleUsed2.add(picked!!.id)
      secondSequence.add(picked.id)
    }
    assertEquals((1L..8L).toSet(), secondSequence.toSet())
    assertFalse(firstSequence == secondSequence)
  }

  @Test
  fun automationController_waitsTenSecondsAfterLoadAndPicksRandomArticle() {
    // Does not click before website finishes loading
    assertNull(
      AutomationController.computeArticleClickElapsedSec(
        loadedAtElapsedSec = null,
        delayAfterLoadSec = 10,
        totalDurationSec = 90,
      )
    )

    // Waits 10 seconds after load completes (e.g., loaded at 4s -> click at 14s)
    assertEquals(
      14,
      AutomationController.computeArticleClickElapsedSec(
        loadedAtElapsedSec = 4,
        delayAfterLoadSec = 10,
        totalDurationSec = 90,
      ),
    )

    // Prioritizes actual articles over utility/navigation pages
    val mixedLinks =
      listOf(
        "https://mysite.com/privacy-policy",
        "https://mysite.com/contact",
        "https://mysite.com/2026/tech-review-guide",
        "https://mysite.com/best-android-apps",
      )
    val pickedArticles =
      (1..12)
        .mapNotNull { AutomationController.pickRandomArticleLink(mixedLinks, Random(it)) }
        .toSet()
    assertTrue(
      pickedArticles.all {
        it == "https://mysite.com/2026/tech-review-guide" || it == "https://mysite.com/best-android-apps"
      }
    )
    assertEquals(2, pickedArticles.size)
  }

  @Test
  fun webNavigationGuard_extractRandomAutomationLinksIncludesAdsAndPrivacyContact() {
    val html =
      """
      <html><body>
        <a href="/post-1">Article 1</a>
        <a href="/privacy-policy">Privacy</a>
        <a href="/contact">Contact</a>
        <a href="https://www.effectivegatecpm.com/ad123" target="_blank">Ad Banner</a>
        <a href="/promo" rel="sponsored">Sponsored</a>
        <a href="/logo.png">Logo</a>
        <a href="javascript:void(0)">JS</a>
      </body></html>
      """.trimIndent()

    val links = WebNavigationGuard.extractRandomAutomationLinksFromHtml(html, "https://mysite.com")
    assertEquals(
      listOf(
        "https://mysite.com/post-1",
        "https://mysite.com/privacy-policy",
        "https://mysite.com/contact",
        "https://www.effectivegatecpm.com/ad123",
        "https://mysite.com/promo",
      ),
      links,
    )

    val pickedSet =
      (1..40)
        .mapNotNull { AutomationController.pickRandomClickableLink(links, Random(it)) }
        .toSet()
    assertTrue(pickedSet.contains("https://mysite.com/privacy-policy"))
    assertTrue(pickedSet.contains("https://www.effectivegatecpm.com/ad123"))
  }

  @Test
  fun webNavigationGuard_extractPopunderAndAdLinksExcludesArticlesAndUtilityLinks() {
    val html =
      """
      <html><body>
        <a href="/post-1">Article 1</a>
        <a href="/privacy-policy">Privacy</a>
        <a href="/contact">Contact</a>
        <a href="https://www.effectivegatecpm.com/pop123" target="_blank">Popunder Ad</a>
        <a href="/go/offer" rel="sponsored">Sponsored Link</a>
        <a href="https://partner-offer.xyz/deal" target="_blank">External Pop</a>
        <a href="https://mysite.com/about" target="_blank">Internal About</a>
      </body></html>
      """.trimIndent()

    val adLinks = WebNavigationGuard.extractPopunderAndAdLinksFromHtml(html, "https://mysite.com")
    assertEquals(
      listOf(
        "https://www.effectivegatecpm.com/pop123",
        "https://mysite.com/go/offer",
        "https://partner-offer.xyz/deal",
      ),
      adLinks,
    )

    val parsed =
      WebNavigationGuard.parsePopunderTargetResult(
        "\"{\\\"type\\\":\\\"POPUNDER_OVERLAY\\\",\\\"nx\\\":0.48,\\\"ny\\\":0.52,\\\"desc\\\":\\\"Popunder overlay (DIV z=999)\\\"}\""
      )
    assertNotNull(parsed)
    assertEquals("POPUNDER_OVERLAY", parsed!!.type)
    assertEquals(0.48f, parsed.nx, 0.001f)
    assertEquals(0.52f, parsed.ny, 0.001f)
  }

  @Test
  fun placementAudit_parsesSlotsAndComputesFoldViewabilityScore() {
    val auditJs = AdsterraDetector.buildPlacementAuditJs("zone'987\"abc")
    assertTrue(auditJs.contains("zone987abc"))
    assertTrue(auditJs.contains("getBoundingClientRect"))

    val rawEvaluateJsOutput =
      "\"{\\\"viewportWidth\\\":412,\\\"viewportHeight\\\":915,\\\"scrollY\\\":0,\\\"documentHeight\\\":2800,\\\"slots\\\":[{\\\"index\\\":1,\\\"format\\\":\\\"Medium Rectangle 300x250\\\",\\\"width\\\":300,\\\"height\\\":250,\\\"documentTopPx\\\":180,\\\"aboveTheFold\\\":true,\\\"inViewportPercent\\\":100,\\\"label\\\":\\\"highperformanceformat.com\\\"},{\\\"index\\\":2,\\\"format\\\":\\\"Native Banner 380x160\\\",\\\"width\\\":380,\\\"height\\\":160,\\\"documentTopPx\\\":1420,\\\"aboveTheFold\\\":false,\\\"inViewportPercent\\\":0,\\\"label\\\":\\\"container-abc123\\\"}]}\""

    val report =
      AdsterraDetector.parsePlacementAuditResult(rawEvaluateJsOutput, loadTimeMs = 1850L)
    assertNotNull(report)
    assertEquals(412, report!!.viewportWidth)
    assertEquals(915, report.viewportHeight)
    assertEquals(2800, report.documentHeight)
    assertEquals(1, report.aboveFoldCount)
    assertEquals(1, report.belowFoldCount)
    assertEquals(2, report.totalVisibleAds)
    assertEquals(100, report.viewabilityScore)
    assertEquals("Medium Rectangle 300x250", report.slots[0].format)
    assertTrue(report.slots[0].aboveTheFold)
    assertFalse(report.slots[1].aboveTheFold)
    assertEquals(1420, report.slots[1].documentTopPx)
  }

  @Test
  fun placementAudit_warnsWhenAllAdsAreBelowFoldOrMissing() {
    val belowOnlyRaw =
      """{"viewportWidth":390,"viewportHeight":844,"scrollY":0,"documentHeight":2600,"slots":[{"index":1,"format":"Mobile Banner 320x50","width":320,"height":50,"documentTopPx":1500,"aboveTheFold":false,"inViewportPercent":0,"label":"ad.example"}]}"""
    val belowReport = AdsterraDetector.parsePlacementAuditResult(belowOnlyRaw, loadTimeMs = 5200L)
    assertNotNull(belowReport)
    assertEquals(0, belowReport!!.aboveFoldCount)
    assertEquals(1, belowReport.belowFoldCount)
    assertTrue(belowReport.viewabilityScore < 50)
    assertTrue(belowReport.recommendations.any { it.contains("below the initial") })
    assertTrue(belowReport.recommendations.any { it.contains("Slow page load") })

    val emptyRaw =
      """{"viewportWidth":390,"viewportHeight":844,"scrollY":0,"documentHeight":1200,"slots":[]}"""
    val emptyReport = AdsterraDetector.parsePlacementAuditResult(emptyRaw, loadTimeMs = 2000L)
    assertNotNull(emptyReport)
    assertEquals(0, emptyReport!!.viewabilityScore)
    assertTrue(emptyReport.recommendations.any { it.contains("No rendered ad containers") })
  }

  @Test
  fun phonePresets_generatesOverTenThousandMixedMobileAndDesktopUserAgents() {
    val defaults = PhonePresets.defaultProfiles()
    val batch = PhonePresets.generateBatchProfiles(count = 12_000 - defaults.size, startingNumber = defaults.size)
    val allDevices = defaults + batch

    assertEquals(12_000, allDevices.size)
    val desktopCount = allDevices.count { PhonePresets.isDesktopProfile(it) }
    val mobileCount = allDevices.count { !PhonePresets.isDesktopProfile(it) }
    assertTrue("Expected >= 2500 desktop profiles, got $desktopCount", desktopCount >= 2_500)
    assertTrue("Expected >= 7000 mobile profiles, got $mobileCount", mobileCount >= 7_000)

    val uniqueUserAgents = allDevices.map { it.userAgent }.toSet()
    assertTrue("Expected > 10,000 unique UAs, got ${uniqueUserAgents.size}", uniqueUserAgents.size >= 10_000)
  }

  @Test
  fun deviceEnvironmentProfile_buildsDesktopAndFreshPerSessionUniqueFingerprints() {
    val winDesktop =
      PhoneProfileEntity(
        id = 77L,
        label = "Win11 Chrome Desktop",
        brand = "Windows",
        model = "Desktop Chrome",
        osVersion = "Windows 11",
        userAgent =
          "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.6943.127 Safari/537.36",
        viewportWidth = 1920,
        viewportHeight = 1080,
        locale = "en-US",
      )
    assertTrue(PhonePresets.isDesktopProfile(winDesktop))

    val envA = DeviceEnvironmentProfile.buildForPhone(winDesktop, proxyCountry = "Germany", sessionSeed = 111_222L)
    val envB = DeviceEnvironmentProfile.buildForPhone(winDesktop, proxyCountry = "Germany", sessionSeed = 333_444L)

    assertTrue(envA.isDesktop)
    assertEquals("Win32", envA.platform)
    assertEquals(0, envA.maxTouchPoints)
    assertEquals("Europe/Berlin", envA.timezoneId)
    assertEquals(1040, envA.availHeight)

    // Different session seeds produce distinct fingerprint signatures
    assertTrue(
      envA.canvasNoiseSeed != envB.canvasNoiseSeed ||
        envA.audioNoiseSeed != envB.audioNoiseSeed ||
        envA.mediaDeviceHash != envB.mediaDeviceHash
    )

    val js = DeviceEnvironmentProfile.buildEnvironmentInitJs(envA)
    assertTrue(js.contains("pointer: fine"))
    assertTrue(js.contains("userAgentData"))
    assertTrue(js.contains("enumerateDevices"))
    assertTrue(js.contains("getBoundingClientRect"))

    val variedSessionA = PhonePresets.withUniqueSessionUserAgent(winDesktop, Random(10))
    val variedSessionB = PhonePresets.withUniqueSessionUserAgent(winDesktop, Random(99))
    assertFalse(variedSessionA.userAgent == variedSessionB.userAgent)
    assertTrue(variedSessionA.userAgent.contains("Windows NT 10.0"))
  }

  @Test
  fun automationController_mixesMobileAndDesktopProfiles() {
    val mobile =
      PhoneProfileEntity(
        id = 1L,
        label = "Pixel 9",
        brand = "Google",
        model = "Pixel 9",
        osVersion = "Android 15",
        userAgent = "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 Chrome/132.0.0.0 Mobile Safari/537.36",
        viewportWidth = 412,
        viewportHeight = 915,
      )
    val desktop =
      PhoneProfileEntity(
        id = 2L,
        label = "Windows 11 Chrome",
        brand = "Windows",
        model = "Desktop Chrome",
        osVersion = "Windows 11",
        userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/133.0.0.0 Safari/537.36",
        viewportWidth = 1920,
        viewportHeight = 1080,
      )
    val pool = listOf(mobile, desktop)
    val picked = (1..30).map { AutomationController.pickRandomPhone(pool, emptySet(), Random(it)) }
    assertTrue(picked.any { PhonePresets.isDesktopProfile(it) })
    assertTrue(picked.any { !PhonePresets.isDesktopProfile(it) })
  }

  @Test
  fun automationController_respectsSelectedDeviceMode() {
    val android =
      PhoneProfileEntity(
        id = 1L,
        label = "Pixel 9",
        brand = "Google",
        model = "Pixel 9",
        osVersion = "Android 15",
        userAgent = "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 Chrome/132.0.0.0 Mobile Safari/537.36",
        viewportWidth = 412,
        viewportHeight = 915,
      )
    val iphone =
      PhoneProfileEntity(
        id = 2L,
        label = "iPhone 15 Pro",
        brand = "Apple",
        model = "iPhone 15 Pro",
        osVersion = "iOS 17.5",
        userAgent = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_5 like Mac OS X) AppleWebKit/605.1.15 Mobile/15E148 Safari/604.1",
        viewportWidth = 393,
        viewportHeight = 852,
      )
    val desktop =
      PhoneProfileEntity(
        id = 3L,
        label = "Windows 11 Chrome",
        brand = "Windows",
        model = "Desktop Chrome",
        osVersion = "Windows 11",
        userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/133.0.0.0 Safari/537.36",
        viewportWidth = 1920,
        viewportHeight = 1080,
      )
    val pool = listOf(android, iphone, desktop)

    val androidOnlyPicks =
      (1..20).map {
        AutomationController.pickRandomPhone(
          allPhones = pool,
          excludeIds = emptySet(),
          random = Random(it),
          deviceMode = AutomationDeviceMode.ANDROID_ONLY,
        )
      }
    assertTrue(androidOnlyPicks.all { it.id == 1L })

    val desktopOnlyPicks =
      (1..20).map {
        AutomationController.pickRandomPhone(
          allPhones = pool,
          excludeIds = emptySet(),
          random = Random(it),
          deviceMode = AutomationDeviceMode.DESKTOP_ONLY,
        )
      }
    assertTrue(desktopOnlyPicks.all { PhonePresets.isDesktopProfile(it) && it.id == 3L })

    val mixedPicks =
      (1..40).map {
        AutomationController.pickRandomPhone(
          allPhones = pool,
          excludeIds = emptySet(),
          random = Random(it),
          deviceMode = AutomationDeviceMode.MIXED,
        )
      }
    assertTrue(mixedPicks.any { PhonePresets.isDesktopProfile(it) })
    assertTrue(mixedPicks.any { !PhonePresets.isDesktopProfile(it) })
  }

  @Test
  fun homeRefresh_picksDifferentRandomDeviceAndEligibleRandomProxy() {
    val devices =
      listOf(
        PhoneProfileEntity(
          id = 1L,
          label = "Pixel 9",
          brand = "Google",
          model = "Pixel 9",
          osVersion = "Android 15",
          userAgent = "Mozilla/5.0 (Linux; Android 15; Pixel 9) Mobile Safari/537.36",
          viewportWidth = 412,
          viewportHeight = 915,
        ),
        PhoneProfileEntity(
          id = 2L,
          label = "Galaxy S24",
          brand = "Samsung",
          model = "S24",
          osVersion = "Android 14",
          userAgent = "Mozilla/5.0 (Linux; Android 14; SM-S921B) Mobile Safari/537.36",
          viewportWidth = 412,
          viewportHeight = 915,
        ),
        PhoneProfileEntity(
          id = 3L,
          label = "Win11 Chrome",
          brand = "Windows",
          model = "Desktop Chrome",
          osVersion = "Windows 11",
          userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/133.0.0.0 Safari/537.36",
          viewportWidth = 1920,
          viewportHeight = 1080,
        ),
      )

    repeat(10) { idx ->
      val picked = AdPulseViewModel.pickRandomDeviceProfile(devices, currentActiveId = 1L, random = Random(idx))
      assertNotNull(picked)
      assertTrue(picked!!.id != 1L)
    }

    val usedSticky =
      ProxyEntity(
        id = 10L,
        label = "Used Sticky",
        host = "10.0.0.1",
        port = 8000,
        mode = ProxyMode.STICKY.name,
        isUsed = true,
      )
    val rotating1 =
      ProxyEntity(
        id = 11L,
        label = "Rot 1",
        host = "10.0.0.2",
        port = 8001,
        mode = ProxyMode.ROTATING.name,
      )
    val rotating2 =
      ProxyEntity(
        id = 12L,
        label = "Rot 2",
        host = "10.0.0.3",
        port = 8002,
        mode = ProxyMode.ROTATING.name,
      )
    val freshSticky =
      ProxyEntity(
        id = 13L,
        label = "Fresh Sticky",
        host = "10.0.0.4",
        port = 8003,
        mode = ProxyMode.STICKY.name,
        isUsed = false,
      )

    val proxies = listOf(usedSticky, rotating1, rotating2, freshSticky)
    val pickedProxies =
      (1..20).mapNotNull {
        AdPulseViewModel.pickRandomEligibleProxy(proxies, currentActiveId = 11L, random = Random(it))
      }
    assertEquals(20, pickedProxies.size)
    assertTrue(pickedProxies.none { it.id == 10L }) // never picks already-used sticky
    assertTrue(pickedProxies.none { it.id == 11L }) // switches away from current active proxy
    assertTrue(pickedProxies.any { it.id == 12L })
    assertTrue(pickedProxies.any { it.id == 13L })
  }

  @Test
  fun automationController_usesLiveMiniWebViewLoadWhenActiveAndQuickScanInBackground() {
    // When live mini screens are active, every slot waits for its own WebView onPageFinished
    assertNull(
      AutomationController.resolveEffectiveLoadedAtSec(
        liveWebViewActive = true,
        browserLoadedElapsedSec = null,
        scanLoadedElapsedSec = 2,
      )
    )
    assertEquals(
      6,
      AutomationController.resolveEffectiveLoadedAtSec(
        liveWebViewActive = true,
        browserLoadedElapsedSec = 6,
        scanLoadedElapsedSec = 2,
      ),
    )

    // When user leaves the Automation tab, background HTTP scan timing is used
    assertEquals(
      2,
      AutomationController.resolveEffectiveLoadedAtSec(
        liveWebViewActive = false,
        browserLoadedElapsedSec = null,
        scanLoadedElapsedSec = 2,
      ),
    )
  }
}
