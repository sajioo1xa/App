package com.example

import com.example.data.detector.AdsterraDetector
import com.example.data.detector.PhonePresets
import com.example.data.detector.ProxyManager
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

      val proxy = AutomationController.pickDistinctProxyForSlot(idx, idx, proxies, chosenProxies, p)
      assertNotNull(proxy)
      assertFalse(proxy!!.id in chosenProxies)
      chosenProxies.add(proxy.id)

      val dur = AutomationController.randomDurationSeconds(60, 180, Random(99 + idx))
      assertTrue(dur in 60..180)
    }
    assertEquals(5, chosenPhones.size)
    assertEquals(5, chosenProxies.size)
  }
}
