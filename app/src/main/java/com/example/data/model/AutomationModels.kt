package com.example.data.model

import com.example.data.local.PhoneProfileEntity
import com.example.data.local.ProxyEntity

enum class AutomationDeviceMode(val label: String) {
  ANDROID_ONLY("Android Only"),
  DESKTOP_ONLY("Desktop Only"),
  MIXED("Both (Mix)"),
}

data class AutomationConfig(
  val targetWebsiteId: Long? = null,
  val targetWebsiteName: String = "",
  val targetUrl: String = "",
  val expectedZoneKey: String = "",
  val concurrentCount: Int = 5,
  val minDurationSec: Int = 60,
  val maxDurationSec: Int = 180,
  val autoScroll: Boolean = true,
  val deviceMode: AutomationDeviceMode = AutomationDeviceMode.MIXED,
)

data class AutomationPhoneSlot(
  val slotIndex: Int,
  val sessionId: Long,
  val phone: PhoneProfileEntity,
  val proxy: ProxyEntity?,
  val resolvedIp: String = "",
  val resolvedCountry: String = "",
  val timezoneId: String = "",
  val totalDurationSec: Int,
  val remainingSec: Int,
  val scrollPercent: Int = 0,
  val scrollAction: String = "Opening website…",
  val willClickSiteLink: Boolean = false,
  val clickedSitePageUrl: String = "",
  val adStatus: AdStatus = AdStatus.UNCHECKED,
  val detectedCount: Int = 0,
  val isChecking: Boolean = true,
  val statusMessage: String = "Connecting…",
)

data class AutomationScrollCommand(
  val sessionId: Long,
  val deltaY: Int,
  val targetPercent: Int,
  val clickSiteLink: Boolean = false,
  val articleFallbackUrl: String = "",
)

data class AutomationState(
  val isRunning: Boolean = false,
  val config: AutomationConfig = AutomationConfig(),
  val activeSlots: List<AutomationPhoneSlot> = emptyList(),
  val watchedSlotIndex: Int = 0,
  val completedCount: Int = 0,
  val totalOpenedPhones: Int = 0,
  val lastCompletedSummary: String? = null,
)
