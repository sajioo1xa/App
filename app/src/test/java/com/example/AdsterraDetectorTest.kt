package com.example

import com.example.data.detector.AdsterraDetector
import com.example.data.detector.DeviceEnvironmentProfile
import com.example.data.detector.PhonePresets
import com.example.data.detector.ProxyManager
import com.example.data.detector.WebNavigationGuard
import com.example.data.local.PhoneProfileEntity
import com.example.data.local.ProxyEntity
import com.example.data.model.AdStatus
import com.example.data.model.ProxyMode
import com.example.data.model.ProxyProtocol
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

    // External auto-redirect (no user gesture), ad domain, and non-http scheme blocked
    assertTrue(
      WebNavigationGuard.shouldBlockMainFrameNavigation(
        targetUrl = "https://random-offer-page.xyz/landing",
        siteUrl = siteUrl,
        stayOnSite = true,
        hasUserGesture = false,
      )
    )
    assertTrue(
      WebNavigationGuard.shouldBlockMainFrameNavigation(
        targetUrl = "https://www.effectivegatecpm.com/xyz123",
        siteUrl = siteUrl,
        stayOnSite = false,
        hasUserGesture = false,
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
}
