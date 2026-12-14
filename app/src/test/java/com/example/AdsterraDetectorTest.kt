package com.example

import com.example.data.detector.AdsterraDetector
import com.example.data.detector.PhonePresets
import com.example.data.model.AdStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
  fun generateBatchProfiles_createsUniqueUnlimitedProfiles() {
    val batch = PhonePresets.generateBatchProfiles(count = 25, startingNumber = 8)
    assertEquals(25, batch.size)
    assertEquals(25, batch.map { it.label }.distinct().size)
    assertTrue(batch.all { it.userAgent.isNotBlank() && it.cleanSession })
  }

  @Test
  fun adStatusFromName_fallsBackToUnchecked() {
    assertEquals(AdStatus.LIVE, AdStatus.fromName("LIVE"))
    assertEquals(AdStatus.UNCHECKED, AdStatus.fromName("UNKNOWN"))
  }
}
