package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.detector.AdScanResult
import com.example.data.local.AppDatabase
import com.example.data.local.PhoneProfileEntity
import com.example.data.local.ScanLogEntity
import com.example.data.local.WebsiteEntity
import com.example.data.model.AdStatus
import com.example.data.repository.InspectorRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MainUiState(
  val websites: List<WebsiteEntity> = emptyList(),
  val phoneProfiles: List<PhoneProfileEntity> = emptyList(),
  val activePhone: PhoneProfileEntity? = null,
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
      scanLogDao = db.scanLogDao(),
    )

  private val scanningWebsiteIds = MutableStateFlow<Set<Long>>(emptySet())
  private val isQuickCheckingUrl = MutableStateFlow(false)
  private val quickCheckBanner = MutableStateFlow<AdScanResult?>(null)
  private val toastMessage = MutableStateFlow<String?>(null)

  val uiState: StateFlow<MainUiState> =
    combine(
        repository.websites,
        repository.phoneProfiles,
        repository.activePhone,
        repository.scanLogs,
        scanningWebsiteIds,
        isQuickCheckingUrl,
        quickCheckBanner,
        toastMessage,
      ) { values ->
        @Suppress("UNCHECKED_CAST")
        MainUiState(
          websites = values[0] as List<WebsiteEntity>,
          phoneProfiles = values[1] as List<PhoneProfileEntity>,
          activePhone = values[2] as PhoneProfileEntity?,
          scanLogs = values[3] as List<ScanLogEntity>,
          scanningWebsiteIds = values[4] as Set<Long>,
          isQuickCheckingUrl = values[5] as Boolean,
          quickCheckBanner = values[6] as AdScanResult?,
          toastMessage = values[7] as String?,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState(),
      )

  init {
    viewModelScope.launch { repository.ensureDefaultPhones() }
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

  fun quickScanWebsite(website: WebsiteEntity) {
    val active = uiState.value.activePhone ?: return
    viewModelScope.launch {
      scanningWebsiteIds.value = scanningWebsiteIds.value + website.id
      try {
        val result = repository.runQuickScan(website, active)
        toastMessage.value = "${website.name}: ${result.status.label}"
      } finally {
        scanningWebsiteIds.value = scanningWebsiteIds.value - website.id
      }
    }
  }

  fun quickScanRawUrl(rawUrl: String) {
    val active = uiState.value.activePhone ?: return
    val normalized = com.example.data.detector.AdsterraDetector.normalizeUrl(rawUrl)
    if (normalized.isBlank()) {
      toastMessage.value = "Please enter a valid website URL"
      return
    }
    viewModelScope.launch {
      isQuickCheckingUrl.value = true
      try {
        val tempSite =
          WebsiteEntity(
            id = 0,
            name = normalized,
            url = normalized,
          )
        val result = repository.runQuickScan(tempSite, active)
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

  fun recordLiveCheckResult(
    websiteId: Long?,
    url: String,
    phone: PhoneProfileEntity,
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
        status = status,
        loadTimeMs = loadTimeMs,
        detectedCount = detectedCount,
        summary = summary,
        details = details,
      )
    }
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
}
