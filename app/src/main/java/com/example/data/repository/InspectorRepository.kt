package com.example.data.repository

import com.example.data.detector.AdScanResult
import com.example.data.detector.AdsterraDetector
import com.example.data.detector.ParsedProxy
import com.example.data.detector.PhonePresets
import com.example.data.detector.ProxyManager
import com.example.data.detector.ProxyTestResult
import com.example.data.local.PhoneProfileDao
import com.example.data.local.PhoneProfileEntity
import com.example.data.local.ProxyDao
import com.example.data.local.ProxyEntity
import com.example.data.local.ScanLogDao
import com.example.data.local.ScanLogEntity
import com.example.data.local.WebsiteDao
import com.example.data.local.WebsiteEntity
import com.example.data.model.AdStatus
import com.example.data.model.ProxyMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class InspectorRepository(
  private val websiteDao: WebsiteDao,
  private val phoneProfileDao: PhoneProfileDao,
  private val proxyDao: ProxyDao,
  private val scanLogDao: ScanLogDao,
) {
  val websites: Flow<List<WebsiteEntity>> = websiteDao.observeAll()
  val phoneProfiles: Flow<List<PhoneProfileEntity>> = phoneProfileDao.observeAll()
  val activePhone: Flow<PhoneProfileEntity?> = phoneProfileDao.observeActive()
  val proxies: Flow<List<ProxyEntity>> = proxyDao.observeAll()
  val activeProxy: Flow<ProxyEntity?> = proxyDao.observeActive()
  val scanLogs: Flow<List<ScanLogEntity>> = scanLogDao.observeAll()

  suspend fun ensureDefaultPhones(seedTenThousand: Boolean = true) {
    withContext(Dispatchers.IO) {
      val initialCount = phoneProfileDao.count()
      if (initialCount == 0) {
        phoneProfileDao.insertAll(PhonePresets.defaultProfiles())
      } else if (phoneProfileDao.getActive() == null) {
        val fallback = PhonePresets.defaultProfiles().first()
        phoneProfileDao.insert(fallback.copy(isActive = true))
      }

      if (seedTenThousand) {
        val currentCount = phoneProfileDao.count()
        val remaining = (12_000 - currentCount).coerceAtLeast(0)
        if (remaining > 0) {
          val mixedBatch =
            PhonePresets.generateBatchProfiles(count = remaining, startingNumber = currentCount)
          phoneProfileDao.insertAllChunked(mixedBatch)
        }
      }
    }
  }

  suspend fun ensureDesktopMixSeeded() {
    withContext(Dispatchers.IO) {
      val currentCount = phoneProfileDao.count()
      val desktopDefaults =
        PhonePresets.defaultProfiles().filter { PhonePresets.isDesktopProfile(it) }
      if (currentCount > 0 && currentCount < 10_500) {
        phoneProfileDao.insertAll(desktopDefaults)
        val afterDefaults = phoneProfileDao.count()
        val desktopBatch =
          PhonePresets.generateDesktopProfiles(count = 3_000, startingNumber = afterDefaults)
        phoneProfileDao.insertAllChunked(desktopBatch)
      }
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
    assignedProxyId: Long? = null,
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
        viewportWidth = viewportWidth.coerceIn(280, 3840),
        viewportHeight = viewportHeight.coerceIn(480, 2160),
        locale = locale.trim().ifEmpty { "en-US" },
        cleanSession = cleanSession,
        isActive = false,
        isPreset = false,
        assignedProxyId = assignedProxyId,
      )
    val id = phoneProfileDao.insert(entity)
    if (activateImmediately) {
      phoneProfileDao.setActive(id)
    }
  }

  suspend fun generateBatchPhones(count: Int) {
    withContext(Dispatchers.IO) {
      val existing = phoneProfileDao.count()
      val batch = PhonePresets.generateBatchProfiles(count = count, startingNumber = existing)
      phoneProfileDao.insertAllChunked(batch)
    }
  }

  suspend fun setActivePhone(id: Long) {
    phoneProfileDao.setActive(id)
  }

  suspend fun assignProxyToPhone(phoneId: Long, proxyId: Long?) {
    phoneProfileDao.assignProxyToPhone(phoneId, proxyId)
  }

  suspend fun togglePhoneCleanSession(profile: PhoneProfileEntity) {
    phoneProfileDao.update(profile.copy(cleanSession = !profile.cleanSession))
  }

  suspend fun deletePhone(profile: PhoneProfileEntity) {
    phoneProfileDao.deleteById(profile.id)
    if (profile.isActive) {
      ensureDefaultPhones()
    }
  }

  suspend fun addProxy(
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
  ): ProxyEntity {
    val cleanHost = host.trim()
    val cleanLabel = label.trim().ifEmpty { "${mode.label}: $cleanHost:$port" }
    val entity =
      ProxyEntity(
        label = cleanLabel,
        mode = mode.name,
        protocol = protocol,
        host = cleanHost,
        port = port,
        username = username.trim(),
        password = password.trim(),
        stickyDuration = stickyDuration.ifBlank { "10 min" },
        stickySessionId = stickySessionId.trim(),
        isActive = false,
      )
    val id = proxyDao.insert(entity)
    if (activateImmediately) {
      proxyDao.setActive(id)
    }
    return entity.copy(id = id)
  }

  suspend fun addBulkProxies(
    parsedList: List<ParsedProxy>,
    mode: ProxyMode,
    labelPrefix: String,
    stickyDuration: String,
  ): Int =
    withContext(Dispatchers.IO) {
      if (parsedList.isEmpty()) return@withContext 0
      val cleanPrefix = labelPrefix.trim()
      val cleanDuration = stickyDuration.ifBlank { "10 min" }
      val baseTime = System.currentTimeMillis()
      val entities =
        parsedList.mapIndexed { idx, parsed ->
          val label =
            if (cleanPrefix.isNotEmpty()) "$cleanPrefix #${idx + 1}"
            else "${mode.label}: ${parsed.host}:${parsed.port}"
          ProxyEntity(
            label = label,
            mode = mode.name,
            protocol = parsed.protocol.name,
            host = parsed.host,
            port = parsed.port,
            username = parsed.username,
            password = parsed.password,
            stickyDuration = cleanDuration,
            stickySessionId = if (mode == ProxyMode.STICKY) "bulk_${baseTime}_${idx + 1}" else "",
            isActive = false,
            createdAt = baseTime + idx,
          )
        }
      proxyDao.insertAllChunked(entities)
      entities.size
    }

  suspend fun setActiveProxy(id: Long?): ProxyEntity? {
    return if (id == null) {
      proxyDao.clearActive()
      null
    } else {
      proxyDao.setActive(id)
      proxyDao.getById(id)
    }
  }

  suspend fun markProxyAsUsed(proxyId: Long, phoneLabel: String) {
    proxyDao.markUsed(proxyId, phoneLabel, System.currentTimeMillis())
  }

  suspend fun rotateToNextRotatingProxy(): ProxyEntity? {
    val rotating = proxyDao.getByMode(ProxyMode.ROTATING.name)
    if (rotating.isEmpty()) return null
    val activeIdx = rotating.indexOfFirst { it.isActive }
    val next =
      if (activeIdx == -1) rotating.first() else rotating[(activeIdx + 1) % rotating.size]
    proxyDao.setActive(next.id)
    return next.copy(isActive = true)
  }

  suspend fun testProxy(proxy: ProxyEntity): ProxyTestResult {
    val result = ProxyManager.testProxyConnection(proxy)
    val now = System.currentTimeMillis()
    proxyDao.update(
      proxy.copy(
        lastVerifiedIp = if (result.success) result.ip else "",
        lastCountry = if (result.success) result.country else "",
        lastLatencyMs = result.latencyMs,
        lastTestError = if (result.success) "" else result.error,
        lastTestedAt = now,
      )
    )
    return result
  }

  suspend fun deleteProxy(proxy: ProxyEntity) {
    phoneProfileDao.clearAssignedProxy(proxy.id)
    proxyDao.deleteById(proxy.id)
  }

  suspend fun runQuickScan(
    website: WebsiteEntity,
    phone: PhoneProfileEntity,
    proxy: ProxyEntity?,
  ): AdScanResult {
    val result =
      AdsterraDetector.quickScanWebsite(
        rawUrl = website.url,
        userAgent = phone.userAgent,
        locale = phone.locale,
        expectedZoneKey = website.expectedZoneKey,
        proxy = proxy,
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

    val proxyLabel =
      if (proxy == null) "Direct"
      else "${ProxyMode.fromName(proxy.mode).label} • ${proxy.label}"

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
        proxyLabel = proxyLabel,
      )
    )
    return result
  }

  suspend fun recordLiveCheckResult(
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

    val proxyLabel =
      if (proxy == null) "Direct"
      else "${ProxyMode.fromName(proxy.mode).label} • ${proxy.label}"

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
        proxyLabel = proxyLabel,
      )
    )
  }

  suspend fun clearLogs() = scanLogDao.clearAll()
}
