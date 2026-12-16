package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.detector.AdScanResult
import com.example.data.detector.AdsterraDetector
import com.example.data.detector.ParsedProxy
import com.example.data.detector.PhonePresets
import com.example.data.detector.ProxyManager
import com.example.data.local.AppDatabase
import com.example.data.local.PhoneProfileEntity
import com.example.data.local.ProxyEntity
import com.example.data.local.ScanLogEntity
import com.example.data.local.WebsiteEntity
import com.example.data.model.AdStatus
import com.example.data.model.AutomationConfig
import com.example.data.model.AutomationDeviceMode
import com.example.data.model.AutomationScrollCommand
import com.example.data.model.AutomationState
import com.example.data.model.ProxyMode
import com.example.data.repository.InspectorRepository
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MainUiState(
  val websites: List<WebsiteEntity> = emptyList(),
  val phoneProfiles: List<PhoneProfileEntity> = emptyList(),
  val activePhone: PhoneProfileEntity? = null,
  val proxies: List<ProxyEntity> = emptyList(),
  val activeProxy: ProxyEntity? = null,
  val effectiveActiveProxy: ProxyEntity? = null,
  val autoRotatePool: Boolean = false,
  val testingProxyIds: Set<Long> = emptySet(),
  val scanLogs: List<ScanLogEntity> = emptyList(),
  val scanningWebsiteIds: Set<Long> = emptySet(),
  val isQuickCheckingUrl: Boolean = false,
  val quickCheckBanner: AdScanResult? = null,
  val toastMessage: String? = null,
)

class AdPulseViewModel(application: Application) : AndroidViewModel(application) {
  private val db = AppDatabase.getInstance(application)
  private val repository =
    InspectorRepository(
      websiteDao = db.websiteDao(),
      phoneProfileDao = db.phoneProfileDao(),
      proxyDao = db.proxyDao(),
      scanLogDao = db.scanLogDao(),
    )

  private val automationController = AutomationController(repository)
  val automationState: StateFlow<AutomationState> = automationController.state
  val automationScrollCommands: SharedFlow<AutomationScrollCommand> =
    automationController.scrollCommands

  private val autoRotatePool = MutableStateFlow(false)
  private val testingProxyIds = MutableStateFlow<Set<Long>>(emptySet())
  private val scanningWebsiteIds = MutableStateFlow<Set<Long>>(emptySet())
  private val isQuickCheckingUrl = MutableStateFlow(false)
  private val quickCheckBanner = MutableStateFlow<AdScanResult?>(null)
  private val toastMessage = MutableStateFlow<String?>(null)

  val uiState: StateFlow<MainUiState> =
    combine(
        repository.websites,
        repository.phoneProfiles,
        repository.activePhone,
        repository.proxies,
        repository.activeProxy,
        autoRotatePool,
        testingProxyIds,
        repository.scanLogs,
        scanningWebsiteIds,
        isQuickCheckingUrl,
        quickCheckBanner,
        toastMessage,
      ) { values ->
        @Suppress("UNCHECKED_CAST")
        val websites = values[0] as List<WebsiteEntity>
        @Suppress("UNCHECKED_CAST")
        val phones = values[1] as List<PhoneProfileEntity>
        val activePhone = values[2] as PhoneProfileEntity?
        @Suppress("UNCHECKED_CAST")
        val proxies = values[3] as List<ProxyEntity>
        val activeProxy = values[4] as ProxyEntity?
        val effectiveProxy = ProxyManager.resolveEffectiveProxy(activePhone, activeProxy, proxies)
        @Suppress("UNCHECKED_CAST")
        MainUiState(
          websites = websites,
          phoneProfiles = phones,
          activePhone = activePhone,
          proxies = proxies,
          activeProxy = activeProxy,
          effectiveActiveProxy = effectiveProxy,
          autoRotatePool = values[5] as Boolean,
          testingProxyIds = values[6] as Set<Long>,
          scanLogs = values[7] as List<ScanLogEntity>,
          scanningWebsiteIds = values[8] as Set<Long>,
          isQuickCheckingUrl = values[9] as Boolean,
          quickCheckBanner = values[10] as AdScanResult?,
          toastMessage = values[11] as String?,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState(),
      )

  init {
    viewModelScope.launch {
      val prefs = application.getSharedPreferences("adpulse_prefs", Context.MODE_PRIVATE)
      val alreadySeeded10k = prefs.getBoolean("seeded_10k_phones_v1", false)
      repository.ensureDefaultPhones(seedTenThousand = !alreadySeeded10k)
      if (!alreadySeeded10k) {
        prefs.edit()
          .putBoolean("seeded_10k_phones_v1", true)
          .putBoolean("seeded_desktop_mix_v2", true)
          .apply()
      } else if (!prefs.getBoolean("seeded_desktop_mix_v2", false)) {
        repository.ensureDesktopMixSeeded()
        prefs.edit().putBoolean("seeded_desktop_mix_v2", true).apply()
      }
    }
  }

  fun addWebsite(
    name: String,
    url: String,
    expectedFormats: String,
    expectedZoneKey: String,
    scanImmediately: Boolean,
  ) {
    viewModelScope.launch {
      val added =
        repository.addWebsite(
          name = name,
          rawUrl = url,
          expectedFormats = expectedFormats,
          expectedZoneKey = expectedZoneKey,
        )
      toastMessage.value = "Added ${added.name}"
      if (scanImmediately) {
        quickScanWebsite(added)
      }
    }
  }

  fun deleteWebsite(id: Long) {
    viewModelScope.launch {
      repository.deleteWebsite(id)
      toastMessage.value = "Website removed"
    }
  }

  private suspend fun resolveProxyForOperation(phone: PhoneProfileEntity?): ProxyEntity? {
    val state = uiState.value
    val assignedId = phone?.assignedProxyId
    if (assignedId != null) {
      val dedicated = state.proxies.firstOrNull { it.id == assignedId }
      if (dedicated != null) return dedicated
    }

    val current = state.activeProxy
    val shouldRotate =
      state.autoRotatePool &&
        (current == null || current.mode == ProxyMode.ROTATING.name)
    return if (shouldRotate) {
      val rotated = repository.rotateToNextRotatingProxy() ?: current
      ProxyManager.applyWebViewProxy(rotated) {}
      rotated
    } else {
      current
    }
  }

  fun prepareProxyBeforeLiveOpen() {
    val state = uiState.value
    val activePhone = state.activePhone
    val dedicated =
      activePhone?.assignedProxyId?.let { id -> state.proxies.firstOrNull { it.id == id } }
    if (dedicated != null || !state.autoRotatePool) {
      return
    }
    val current = state.activeProxy
    if (current != null && current.mode == ProxyMode.STICKY.name) {
      return
    }
    viewModelScope.launch {
      repository.rotateToNextRotatingProxy()
    }
  }

  fun quickScanWebsite(website: WebsiteEntity) {
    val active = uiState.value.activePhone ?: return
    viewModelScope.launch {
      scanningWebsiteIds.value = scanningWebsiteIds.value + website.id
      try {
        val proxyToUse = resolveProxyForOperation(active)
        val result = repository.runQuickScan(website, active, proxyToUse)
        toastMessage.value = "${website.name}: ${result.status.label}"
      } finally {
        scanningWebsiteIds.value = scanningWebsiteIds.value - website.id
      }
    }
  }

  fun quickScanRawUrl(rawUrl: String) {
    val active = uiState.value.activePhone ?: return
    val normalized = AdsterraDetector.normalizeUrl(rawUrl)
    if (normalized.isBlank()) {
      toastMessage.value = "Please enter a valid website URL"
      return
    }
    viewModelScope.launch {
      isQuickCheckingUrl.value = true
      try {
        val proxyToUse = resolveProxyForOperation(active)
        val tempSite =
          WebsiteEntity(
            id = 0,
            name = normalized,
            url = normalized,
          )
        val result = repository.runQuickScan(tempSite, active, proxyToUse)
        quickCheckBanner.value = result
      } finally {
        isQuickCheckingUrl.value = false
      }
    }
  }

  fun dismissQuickBanner() {
    quickCheckBanner.value = null
  }

  fun addCustomPhone(
    label: String,
    brand: String,
    model: String,
    osVersion: String,
    customUserAgent: String,
    viewportWidth: Int,
    viewportHeight: Int,
    locale: String,
    cleanSession: Boolean,
    assignedProxyId: Long? = null,
    activateImmediately: Boolean,
  ) {
    viewModelScope.launch {
      repository.addCustomPhone(
        label = label,
        brand = brand,
        model = model,
        osVersion = osVersion,
        customUserAgent = customUserAgent,
        viewportWidth = viewportWidth,
        viewportHeight = viewportHeight,
        locale = locale,
        cleanSession = cleanSession,
        assignedProxyId = assignedProxyId,
        activateImmediately = activateImmediately,
      )
      toastMessage.value = "Phone profile added"
    }
  }

  fun generateBatchPhones(count: Int) {
    viewModelScope.launch {
      repository.generateBatchPhones(count)
      toastMessage.value = "Added $count new phone profiles"
    }
  }

  fun setActivePhone(id: Long) {
    viewModelScope.launch {
      repository.setActivePhone(id)
      val state = uiState.value
      val phone = state.phoneProfiles.firstOrNull { it.id == id }
      val effective = ProxyManager.resolveEffectiveProxy(phone, state.activeProxy, state.proxies)
      ProxyManager.applyWebViewProxy(effective) {}
    }
  }

  fun randomizeActivePhone() {
    viewModelScope.launch {
      val state = uiState.value
      val picked = pickRandomDeviceProfile(state.phoneProfiles, state.activePhone?.id)
      if (picked == null) {
        toastMessage.value = "Devices are still loading — try again in a moment"
        return@launch
      }
      repository.setActivePhone(picked.id)
      val effective = ProxyManager.resolveEffectiveProxy(picked, state.activeProxy, state.proxies)
      ProxyManager.applyWebViewProxy(effective) {}
      toastMessage.value = "Device: ${picked.label}"
    }
  }

  fun assignProxyToPhone(phoneId: Long, proxyId: Long?) {
    viewModelScope.launch {
      val state = uiState.value
      val target =
        if (proxyId != null) state.proxies.firstOrNull { it.id == proxyId }
        else state.activeProxy
      if (proxyId != null && target != null && target.mode == ProxyMode.STICKY.name && target.isUsed) {
        toastMessage.value = "This Sticky proxy is already Used and cannot be reused"
        return@launch
      }
      repository.assignProxyToPhone(phoneId, proxyId)
      if (proxyId != null && target != null && target.mode == ProxyMode.STICKY.name) {
        val phoneLabel =
          state.phoneProfiles.firstOrNull { it.id == phoneId }?.label ?: "Phone #$phoneId"
        repository.markProxyAsUsed(target.id, phoneLabel)
      }
      if (state.activePhone?.id == phoneId) {
        ProxyManager.applyWebViewProxy(target) {}
      }
      if (target != null && target.lastVerifiedIp.isBlank()) {
        testProxyInternal(target, showToast = false)
      }
      toastMessage.value =
        if (proxyId == null) "Phone now follows connected proxy"
        else "Dedicated proxy linked to phone"
    }
  }

  fun toggleCleanSession(profile: PhoneProfileEntity) {
    viewModelScope.launch { repository.togglePhoneCleanSession(profile) }
  }

  fun deletePhone(profile: PhoneProfileEntity) {
    viewModelScope.launch {
      repository.deletePhone(profile)
      toastMessage.value = "Phone profile deleted"
    }
  }

  fun addProxy(
    label: String,
    mode: ProxyMode,
    protocol: String,
    host: String,
    port: Int,
    username: String,
    password: String,
    stickyDuration: String,
    stickySessionId: String,
    activateImmediately: Boolean,
  ) {
    viewModelScope.launch {
      val added =
        repository.addProxy(
          label = label,
          mode = mode,
          protocol = protocol,
          host = host,
          port = port,
          username = username,
          password = password,
          stickyDuration = stickyDuration,
          stickySessionId = stickySessionId,
          activateImmediately = activateImmediately,
        )
      if (activateImmediately) {
        val activeEntity = added.copy(isActive = true)
        if (mode == ProxyMode.STICKY) {
          val phoneLabel = uiState.value.activePhone?.label ?: "Active Phone"
          repository.markProxyAsUsed(activeEntity.id, phoneLabel)
        }
        ProxyManager.applyWebViewProxy(activeEntity) {}
        testProxyInternal(activeEntity, showToast = false)
      }
      toastMessage.value = "${mode.label} proxy added: ${added.label}"
    }
  }

  fun addBulkProxies(
    parsedList: List<ParsedProxy>,
    mode: ProxyMode,
    labelPrefix: String,
    stickyDuration: String,
  ) {
    if (parsedList.isEmpty()) return
    viewModelScope.launch {
      val inserted =
        repository.addBulkProxies(
          parsedList = parsedList,
          mode = mode,
          labelPrefix = labelPrefix,
          stickyDuration = stickyDuration,
        )
      toastMessage.value = "Uploaded $inserted ${mode.label} proxies"
    }
  }

  fun setActiveProxy(id: Long?) {
    viewModelScope.launch {
      if (id != null) {
        val chosen = uiState.value.proxies.firstOrNull { it.id == id }
        if (chosen != null && chosen.mode == ProxyMode.STICKY.name && chosen.isUsed) {
          toastMessage.value = "Sticky proxy already Used — pick an unused Sticky or Rotating proxy"
          return@launch
        }
      }
      val activated = repository.setActiveProxy(id)
      ProxyManager.applyWebViewProxy(activated) {}
      if (activated == null) {
        toastMessage.value = "Switched to Direct (No Proxy)"
      } else {
        if (activated.mode == ProxyMode.STICKY.name) {
          val phoneLabel = uiState.value.activePhone?.label ?: "Active Phone"
          repository.markProxyAsUsed(activated.id, phoneLabel)
          toastMessage.value = "Sticky proxy live & marked Used: ${activated.label}"
        } else {
          toastMessage.value = "Proxy live on all phones: ${activated.label}"
        }
        testProxyInternal(activated, showToast = false)
      }
    }
  }

  fun toggleAutoRotatePool() {
    autoRotatePool.value = !autoRotatePool.value
    toastMessage.value =
      if (autoRotatePool.value) "Auto-Rotate Rotating Pool enabled" else "Auto-Rotate Pool paused"
  }

  fun rotateNextProxyNow() {
    viewModelScope.launch {
      val next = repository.rotateToNextRotatingProxy()
      if (next != null) {
        ProxyManager.applyWebViewProxy(next) {}
        testProxyInternal(next, showToast = false)
        toastMessage.value = "Rotated to ${next.label}"
      } else {
        toastMessage.value = "Add a Rotating proxy first"
      }
    }
  }

  fun randomizeActiveProxy() {
    viewModelScope.launch {
      val state = uiState.value
      val picked = pickRandomEligibleProxy(state.proxies, state.activeProxy?.id)
      if (picked == null) {
        toastMessage.value =
          if (state.proxies.isEmpty()) "No proxies saved — using Direct connection"
          else "All Sticky proxies are Used — add new proxies"
        return@launch
      }
      val activated = repository.setActiveProxy(picked.id) ?: picked
      if (activated.mode == ProxyMode.STICKY.name) {
        val phoneLabel = state.activePhone?.label ?: "Active Device"
        repository.markProxyAsUsed(activated.id, phoneLabel)
      }
      ProxyManager.applyWebViewProxy(activated) {}
      testProxyInternal(activated, showToast = false)
      toastMessage.value = "Proxy: ${activated.label}"
    }
  }

  fun randomizeHomeDeviceAndProxy() {
    viewModelScope.launch {
      val state = uiState.value
      val pickedPhone = pickRandomDeviceProfile(state.phoneProfiles, state.activePhone?.id)
      if (pickedPhone != null) {
        repository.setActivePhone(pickedPhone.id)
      }
      val pickedProxy = pickRandomEligibleProxy(state.proxies, state.activeProxy?.id)
      val activatedProxy =
        if (pickedProxy != null) {
          val activated = repository.setActiveProxy(pickedProxy.id) ?: pickedProxy
          if (activated.mode == ProxyMode.STICKY.name) {
            val phoneLabel = pickedPhone?.label ?: state.activePhone?.label ?: "Active Device"
            repository.markProxyAsUsed(activated.id, phoneLabel)
          }
          activated
        } else {
          state.activeProxy
        }
      val effective =
        ProxyManager.resolveEffectiveProxy(
          pickedPhone ?: state.activePhone,
          activatedProxy,
          state.proxies,
        )
      ProxyManager.applyWebViewProxy(effective) {}
      if (pickedProxy != null) {
        testProxyInternal(activatedProxy ?: pickedProxy, showToast = false)
      }
      val deviceText = pickedPhone?.label ?: state.activePhone?.label ?: "Random Device"
      val proxyText = pickedProxy?.label ?: "Direct"
      toastMessage.value = "Refreshed: $deviceText • $proxyText"
    }
  }

  fun testProxy(proxy: ProxyEntity) {
    viewModelScope.launch { testProxyInternal(proxy, showToast = true) }
  }

  private suspend fun testProxyInternal(proxy: ProxyEntity, showToast: Boolean) {
    if (proxy.id in testingProxyIds.value) return
    testingProxyIds.value = testingProxyIds.value + proxy.id
    try {
      val result = repository.testProxy(proxy)
      if (showToast) {
        toastMessage.value =
          if (result.success) {
            val loc = if (result.country.isNotBlank()) " (${result.country})" else ""
            "Proxy OK: ${result.ip}$loc • ${result.latencyMs}ms"
          } else {
            "Proxy failed: ${result.error}"
          }
      }
    } finally {
      testingProxyIds.value = testingProxyIds.value - proxy.id
    }
  }

  fun deleteProxy(proxy: ProxyEntity) {
    viewModelScope.launch {
      val wasActive = proxy.isActive
      repository.deleteProxy(proxy)
      if (wasActive) {
        ProxyManager.applyWebViewProxy(null) {}
      }
      toastMessage.value = "Proxy deleted"
    }
  }

  fun recordLiveCheckResult(
    websiteId: Long?,
    url: String,
    phone: PhoneProfileEntity,
    proxy: ProxyEntity?,
    status: AdStatus,
    loadTimeMs: Long,
    detectedCount: Int,
    summary: String,
    details: String,
  ) {
    viewModelScope.launch {
      repository.recordLiveCheckResult(
        websiteId = websiteId,
        url = url,
        phone = phone,
        proxy = proxy,
        status = status,
        loadTimeMs = loadTimeMs,
        detectedCount = detectedCount,
        summary = summary,
        details = details,
      )
    }
  }

  fun prepareAutomationWebsite(
    websiteId: Long?,
    url: String,
    name: String,
    zoneKey: String,
  ) {
    automationController.updateConfig {
      it.copy(
        targetWebsiteId = websiteId,
        targetWebsiteName = name,
        targetUrl = url,
        expectedZoneKey = zoneKey,
      )
    }
  }

  fun startAutomation(
    websiteId: Long?,
    url: String,
    name: String,
    zoneKey: String,
    concurrentCount: Int,
    minDurationSec: Int,
    maxDurationSec: Int,
    autoScroll: Boolean,
    deviceMode: AutomationDeviceMode = AutomationDeviceMode.MIXED,
  ) {
    val normalized = AdsterraDetector.normalizeUrl(url)
    if (normalized.isBlank()) {
      toastMessage.value = "Please select or enter a website URL first"
      return
    }
    if (uiState.value.phoneProfiles.isEmpty()) {
      toastMessage.value = "Phones are still loading — try again in a moment"
      return
    }
    val config =
      AutomationConfig(
        targetWebsiteId = websiteId,
        targetWebsiteName = name.ifBlank { normalized },
        targetUrl = normalized,
        expectedZoneKey = zoneKey,
        concurrentCount = concurrentCount,
        minDurationSec = minDurationSec,
        maxDurationSec = maxDurationSec,
        autoScroll = autoScroll,
        deviceMode = deviceMode,
      )
    automationController.start(
      scope = viewModelScope,
      config = config,
      phonesProvider = { uiState.value.phoneProfiles },
      proxiesProvider = { uiState.value.proxies },
    )
    toastMessage.value = "Automation started (${deviceMode.label}): $concurrentCount running"
  }

  fun stopAutomation() {
    automationController.stop()
    ProxyManager.applyWebViewProxy(uiState.value.effectiveActiveProxy) {}
    toastMessage.value = "Automation stopped"
  }

  fun watchAutomationSlot(slotIndex: Int) {
    automationController.selectWatchedSlot(slotIndex)
  }

  fun reportWatchedSlotDomResult(
    sessionId: Long,
    status: AdStatus,
    detectedCount: Int,
    summary: String,
  ) {
    automationController.updateWatchedSlotLiveStatus(sessionId, status, detectedCount, summary)
  }

  fun reportWatchedSlotPageLoaded(sessionId: Long) {
    automationController.notifyWatchedSlotPageLoaded(sessionId)
  }

  fun setWatchedWebViewActive(active: Boolean) {
    automationController.notifyWatchedWebViewActive(active)
  }

  fun reportWatchedPopunderResult(
    sessionId: Long,
    actionText: String,
    openedUrl: String,
  ) {
    automationController.updateWatchedPopunderResult(sessionId, actionText, openedUrl)
  }

  fun clearLogs() {
    viewModelScope.launch {
      repository.clearLogs()
      toastMessage.value = "Scan logs cleared"
    }
  }

  fun clearToast() {
    toastMessage.value = null
  }

  override fun onCleared() {
    automationController.stop()
    super.onCleared()
  }

  companion object {
    fun pickRandomDeviceProfile(
      phones: List<PhoneProfileEntity>,
      currentActiveId: Long?,
      random: Random = Random,
    ): PhoneProfileEntity? {
      if (phones.isEmpty()) return null
      val distinct =
        if (currentActiveId != null && phones.size > 1) {
          phones.filter { it.id != currentActiveId }
        } else {
          phones
        }
      val pool = distinct.ifEmpty { phones }
      val desktopPool = pool.filter { PhonePresets.isDesktopProfile(it) }
      val mobilePool = pool.filterNot { PhonePresets.isDesktopProfile(it) }
      if (desktopPool.isNotEmpty() && mobilePool.isNotEmpty()) {
        val chosenPool = if (random.nextInt(100) < 35) desktopPool else mobilePool
        return chosenPool[random.nextInt(chosenPool.size)]
      }
      return pool[random.nextInt(pool.size)]
    }

    fun pickRandomEligibleProxy(
      proxies: List<ProxyEntity>,
      currentActiveId: Long?,
      random: Random = Random,
    ): ProxyEntity? {
      val eligible =
        proxies.filter { proxy ->
          !(proxy.mode == ProxyMode.STICKY.name && proxy.isUsed)
        }
      if (eligible.isEmpty()) return null
      val distinct =
        if (currentActiveId != null && eligible.size > 1) {
          eligible.filter { it.id != currentActiveId }
        } else {
          eligible
        }
      val pool = distinct.ifEmpty { eligible }
      return pool[random.nextInt(pool.size)]
    }
  }
}
