package com.example.data.repository

import com.example.data.detector.AdScanResult
import com.example.data.detector.AdsterraDetector
import com.example.data.detector.PhonePresets
import com.example.data.local.PhoneProfileDao
import com.example.data.local.PhoneProfileEntity
import com.example.data.local.ScanLogDao
import com.example.data.local.ScanLogEntity
import com.example.data.local.WebsiteDao
import com.example.data.local.WebsiteEntity
import com.example.data.model.AdStatus
import kotlinx.coroutines.flow.Flow

class InspectorRepository(
  private val websiteDao: WebsiteDao,
  private val phoneProfileDao: PhoneProfileDao,
  private val scanLogDao: ScanLogDao,
) {
  val websites: Flow<List<WebsiteEntity>> = websiteDao.observeAll()
  val phoneProfiles: Flow<List<PhoneProfileEntity>> = phoneProfileDao.observeAll()
  val activePhone: Flow<PhoneProfileEntity?> = phoneProfileDao.observeActive()
  val scanLogs: Flow<List<ScanLogEntity>> = scanLogDao.observeAll()

  suspend fun ensureDefaultPhones() {
    if (phoneProfileDao.count() == 0) {
      phoneProfileDao.insertAll(PhonePresets.defaultProfiles())
    } else if (phoneProfileDao.getActive() == null) {
      val fallback = PhonePresets.defaultProfiles().first()
      phoneProfileDao.insert(fallback.copy(isActive = true))
    }
  }

  suspend fun addWebsite(
    name: String,
    rawUrl: String,
    expectedFormats: String,
    expectedZoneKey: String,
  ): WebsiteEntity {
    val normalized = AdsterraDetector.normalizeUrl(rawUrl)
    val cleanName =
      name.trim().ifEmpty {
        normalized.removePrefix("https://").removePrefix("http://").substringBefore("/")
      }
    val entity =
      WebsiteEntity(
        name = cleanName,
        url = normalized,
        expectedFormats = expectedFormats.ifBlank { "Banner" },
        expectedZoneKey = expectedZoneKey.trim(),
      )
    val id = websiteDao.insert(entity)
    return entity.copy(id = id)
  }

  suspend fun getWebsiteById(id: Long): WebsiteEntity? = websiteDao.getById(id)

  suspend fun deleteWebsite(id: Long) = websiteDao.deleteById(id)

  suspend fun addCustomPhone(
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
    val ua =
      customUserAgent.trim().ifEmpty {
        PhonePresets.buildUserAgent(brand, model, osVersion)
      }
    val entity =
      PhoneProfileEntity(
        label = label.trim().ifEmpty { "$brand $model" },
        brand = brand.trim().ifEmpty { "Custom" },
        model = model.trim().ifEmpty { "Device" },
        osVersion = osVersion.trim().ifEmpty { "Android 14" },
        userAgent = ua,
        viewportWidth = viewportWidth.coerceIn(280, 600),
        viewportHeight = viewportHeight.coerceIn(480, 1200),
        locale = locale.trim().ifEmpty { "en-US" },
        cleanSession = cleanSession,
        isActive = false,
        isPreset = false,
      )
    val id = phoneProfileDao.insert(entity)
    if (activateImmediately) {
      phoneProfileDao.setActive(id)
    }
  }

  suspend fun generateBatchPhones(count: Int) {
    val existing = phoneProfileDao.count()
    val batch = PhonePresets.generateBatchProfiles(count = count, startingNumber = existing)
    phoneProfileDao.insertAll(batch)
  }

  suspend fun setActivePhone(id: Long) {
    phoneProfileDao.setActive(id)
  }

  suspend fun togglePhoneCleanSession(profile: PhoneProfileEntity) {
    phoneProfileDao.update(profile.copy(cleanSession = !profile.cleanSession))
  }

  suspend fun deletePhone(profile: PhoneProfileEntity) {
    phoneProfileDao.deleteById(profile.id)
    if (profile.isActive) {
      // Re-activate first remaining phone or seed defaults
      ensureDefaultPhones()
    }
  }

  suspend fun runQuickScan(website: WebsiteEntity, phone: PhoneProfileEntity): AdScanResult {
    val result =
      AdsterraDetector.quickScanWebsite(
        rawUrl = website.url,
        userAgent = phone.userAgent,
        locale = phone.locale,
        expectedZoneKey = website.expectedZoneKey,
      )

    val detectedCount =
      result.matchedScripts.size + result.matchedKeys.size + result.nativeContainers.size
    val now = System.currentTimeMillis()

    if (website.id > 0) {
      websiteDao.update(
        website.copy(
          lastStatus = result.status.name,
          lastDetectedCount = detectedCount,
          lastSummary = result.summary,
          lastCheckedAt = now,
        )
      )
    }

    scanLogDao.insert(
      ScanLogEntity(
        websiteId = website.id.takeIf { it > 0 },
        websiteUrl = website.url,
        phoneLabel = phone.label,
        userAgentUsed = phone.userAgent,
        status = result.status.name,
        scanMode = "Quick HTTP Scan",
        httpCode = result.httpCode,
        loadTimeMs = result.loadTimeMs,
        detectedCount = detectedCount,
        detectedDetails = result.details,
        checkedAt = now,
      )
    )
    return result
  }

  suspend fun recordLiveCheckResult(
    websiteId: Long?,
    url: String,
    phone: PhoneProfileEntity,
    status: AdStatus,
    loadTimeMs: Long,
    detectedCount: Int,
    summary: String,
    details: String,
  ) {
    val now = System.currentTimeMillis()
    if (websiteId != null && websiteId > 0) {
      websiteDao.getById(websiteId)?.let { existing ->
        websiteDao.update(
          existing.copy(
            lastStatus = status.name,
            lastDetectedCount = detectedCount,
            lastSummary = summary,
            lastCheckedAt = now,
          )
        )
      }
    }

    scanLogDao.insert(
      ScanLogEntity(
        websiteId = websiteId?.takeIf { it > 0 },
        websiteUrl = url,
        phoneLabel = phone.label,
        userAgentUsed = phone.userAgent,
        status = status.name,
        scanMode = "Live WebView Check",
        httpCode = if (status == AdStatus.ERROR) 0 else 200,
        loadTimeMs = loadTimeMs,
        detectedCount = detectedCount,
        detectedDetails = details,
        checkedAt = now,
      )
    )
  }

  suspend fun clearLogs() = scanLogDao.clearAll()
}
