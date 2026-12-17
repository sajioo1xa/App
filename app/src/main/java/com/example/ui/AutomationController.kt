package com.example.ui

import com.example.data.detector.AdsterraDetector
import com.example.data.detector.DeviceEnvironmentProfile
import com.example.data.detector.PhonePresets
import com.example.data.detector.ProxyManager
import com.example.data.detector.WebNavigationGuard
import com.example.data.local.PhoneProfileEntity
import com.example.data.local.ProxyEntity
import com.example.data.model.AdStatus
import com.example.data.model.AutomationConfig
import com.example.data.model.AutomationDeviceMode
import com.example.data.model.AutomationPhoneSlot
import com.example.data.model.AutomationScrollCommand
import com.example.data.model.AutomationState
import com.example.data.model.ProxyMode
import com.example.data.repository.InspectorRepository
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class AutomationController(
  private val repository: InspectorRepository,
) {
  private val _state = MutableStateFlow(AutomationState())
  val state: StateFlow<AutomationState> = _state.asStateFlow()

  private val _scrollCommands = MutableSharedFlow<AutomationScrollCommand>(extraBufferCapacity = 128)
  val scrollCommands: SharedFlow<AutomationScrollCommand> = _scrollCommands.asSharedFlow()

  private val sessionIdGenerator = AtomicLong(1L)
  private val openedOrdinalCounter = AtomicLong(0L)
  private val rotationCounter = AtomicLong(0L)
  private val slotJobs = mutableListOf<Job>()
  private val sessionUsedStickyIds = Collections.synchronizedSet(HashSet<Long>())
  private val sessionCycleUsedProxyIds = Collections.synchronizedSet(HashSet<Long>())
  private val watchedPageLoadedSessions = Collections.synchronizedSet(HashSet<Long>())
  @Volatile private var liveWatchedWebViewActive = false
  private var siteClickCycleOffset = 0
  private var masterRunning = false

  fun updateConfig(transform: (AutomationConfig) -> AutomationConfig) {
    _state.update { it.copy(config = transform(it.config)) }
  }

  fun selectWatchedSlot(slotIndex: Int) {
    _state.update { current ->
      if (slotIndex in current.activeSlots.indices) {
        current.copy(watchedSlotIndex = slotIndex)
      } else {
        current
      }
    }
  }

  fun updateWatchedSlotLiveStatus(
    sessionId: Long,
    status: AdStatus,
    detectedCount: Int,
    summary: String,
  ) {
    _state.update { current ->
      val updated =
        current.activeSlots.map { slot ->
          if (slot.sessionId == sessionId) {
            slot.copy(
              adStatus = status,
              detectedCount = maxOf(slot.detectedCount, detectedCount),
              isChecking = false,
              statusMessage = summary,
            )
          } else {
            slot
          }
        }
      current.copy(activeSlots = updated)
    }
  }

  fun notifyWatchedSlotPageLoaded(sessionId: Long) {
    watchedPageLoadedSessions.add(sessionId)
  }

  fun notifyWatchedWebViewActive(active: Boolean) {
    liveWatchedWebViewActive = active
  }

  fun updateWatchedPopunderResult(
    sessionId: Long,
    actionText: String,
    openedUrl: String,
  ) {
    _state.update { current ->
      val updated =
        current.activeSlots.map { slot ->
          if (slot.sessionId == sessionId) {
            slot.copy(
              scrollAction = actionText.ifBlank { slot.scrollAction },
              clickedSitePageUrl = openedUrl.ifBlank { slot.clickedSitePageUrl },
            )
          } else {
            slot
          }
        }
      current.copy(activeSlots = updated)
    }
  }

  fun start(
    scope: CoroutineScope,
    config: AutomationConfig,
    phonesProvider: () -> List<PhoneProfileEntity>,
    proxiesProvider: () -> List<ProxyEntity>,
  ) {
    stop()
    val phones = phonesProvider()
    if (phones.isEmpty()) return

    val normalizedUrl = AdsterraDetector.normalizeUrl(config.targetUrl)
    if (normalizedUrl.isBlank()) return
    val cleanConfig =
      config.copy(
        targetUrl = normalizedUrl,
        concurrentCount = config.concurrentCount.coerceIn(1, 20),
        minDurationSec = config.minDurationSec.coerceAtLeast(10),
        maxDurationSec = config.maxDurationSec.coerceAtLeast(config.minDurationSec.coerceAtLeast(10)),
      )

    sessionUsedStickyIds.clear()
    sessionCycleUsedProxyIds.clear()
    watchedPageLoadedSessions.clear()
    openedOrdinalCounter.set(0L)
    siteClickCycleOffset = Random.nextInt(minOf(5, cleanConfig.concurrentCount))
    val proxies = proxiesProvider()
    val initialSlots = mutableListOf<AutomationPhoneSlot>()
    val usedPhoneIds = mutableSetOf<Long>()
    val usedProxyIds = mutableSetOf<Long>()
    val stickyToMarkUsed = mutableListOf<Pair<Long, String>>()

    repeat(cleanConfig.concurrentCount) { slotIdx ->
      val picked =
        pickRandomPhone(
          allPhones = phones,
          excludeIds = usedPhoneIds,
          deviceMode = cleanConfig.deviceMode,
        )
      usedPhoneIds.add(picked.id)
      val phone = PhonePresets.withUniqueSessionUserAgent(picked)
      val proxy =
        pickDistinctProxyForSlot(
          slotIndex = slotIdx,
          rotationStep = rotationCounter.getAndIncrement().toInt(),
          proxies = proxies,
          usedProxyIds = usedProxyIds,
          consumedStickyIds = sessionUsedStickyIds,
          cycleUsedProxyIds = sessionCycleUsedProxyIds,
          phone = phone,
        )
      if (proxy != null) {
        usedProxyIds.add(proxy.id)
        sessionCycleUsedProxyIds.add(proxy.id)
        if (proxy.mode == ProxyMode.STICKY.name) {
          sessionUsedStickyIds.add(proxy.id)
          stickyToMarkUsed.add(proxy.id to phone.label)
        }
      }
      val env = DeviceEnvironmentProfile.buildForPhone(phone, proxy?.lastCountry)
      val duration = randomDurationSeconds(cleanConfig.minDurationSec, cleanConfig.maxDurationSec)
      val willClickSite =
        shouldClickSiteInCycle(openedOrdinalCounter.getAndIncrement(), siteClickCycleOffset)
      initialSlots.add(
        AutomationPhoneSlot(
          slotIndex = slotIdx,
          sessionId = sessionIdGenerator.getAndIncrement(),
          phone = phone,
          proxy = proxy,
          resolvedIp = proxy?.lastVerifiedIp.orEmpty(),
          resolvedCountry = proxy?.lastCountry.orEmpty(),
          timezoneId = env.timezoneId,
          totalDurationSec = duration,
          remainingSec = duration,
          scrollPercent = 0,
          scrollAction = "Opening website…",
          willClickSiteLink = willClickSite,
          adStatus = AdStatus.UNCHECKED,
          isChecking = true,
          statusMessage =
            if (proxy != null) "Routing via ${proxy.label}…" else "Direct connection…",
        )
      )
    }

    if (stickyToMarkUsed.isNotEmpty()) {
      scope.launch(Dispatchers.IO) {
        stickyToMarkUsed.forEach { (proxyId, phoneLabel) ->
          repository.markProxyAsUsed(proxyId, phoneLabel)
        }
      }
    }

    masterRunning = true
    val initialWatchedIdx = initialSlots.indexOfFirst { it.willClickSiteLink }.coerceAtLeast(0)
    _state.value =
      AutomationState(
        isRunning = true,
        config = cleanConfig,
        activeSlots = initialSlots,
        watchedSlotIndex = initialWatchedIdx,
        completedCount = 0,
        totalOpenedPhones = initialSlots.size,
        lastCompletedSummary = null,
      )

    initialSlots.forEach { initialSlot ->
      val job =
        scope.launch(Dispatchers.Default) {
          runSlotLoop(
            scope = scope,
            slotIndex = initialSlot.slotIndex,
            initialSlot = initialSlot,
            config = cleanConfig,
            phonesProvider = phonesProvider,
            proxiesProvider = proxiesProvider,
          )
        }
      slotJobs.add(job)
    }
  }

  fun stop() {
    masterRunning = false
    slotJobs.forEach { it.cancel() }
    slotJobs.clear()
    _state.update { it.copy(isRunning = false) }
  }

  private suspend fun runSlotLoop(
    scope: CoroutineScope,
    slotIndex: Int,
    initialSlot: AutomationPhoneSlot,
    config: AutomationConfig,
    phonesProvider: () -> List<PhoneProfileEntity>,
    proxiesProvider: () -> List<ProxyEntity>,
  ) {
    var slot = initialSlot
    while (scope.isActive && masterRunning) {
      val currentSessionId = slot.sessionId
      val currentPhone = slot.phone
      val currentProxy = slot.proxy

      // 1. Verify this slot's proxy exit IP and align timezone with exit country
      if (currentProxy != null) {
        scope.launch(Dispatchers.IO) {
          val ipRes = ProxyManager.testProxyConnection(currentProxy)
          if (!masterRunning) return@launch
          val resolvedEnv =
            DeviceEnvironmentProfile.buildForPhone(
              currentPhone,
              if (ipRes.success && ipRes.country.isNotBlank()) ipRes.country else currentProxy.lastCountry,
            )
          updateSlot(slotIndex, currentSessionId) { s ->
            if (ipRes.success) {
              s.copy(
                resolvedIp = ipRes.ip,
                resolvedCountry = ipRes.country,
                timezoneId = resolvedEnv.timezoneId,
              )
            } else {
              s.copy(
                resolvedIp = s.resolvedIp.ifBlank { currentProxy.host },
                statusMessage =
                  if (s.isChecking) "Proxy check: ${ipRes.error.take(36)}" else s.statusMessage,
              )
            }
          }
        }
      }

      // 2. Load & inspect Adsterra tags via this phone's User-Agent and dedicated proxy
      var discoveredInternalLinks: List<String> = emptyList()
      val elapsedSnapshot = AtomicInteger(0)
      val scanLoadedElapsedSec = AtomicInteger(-1)
      scope.launch(Dispatchers.IO) {
        val scanResult =
          AdsterraDetector.quickScanWebsite(
            rawUrl = config.targetUrl,
            userAgent = currentPhone.userAgent,
            locale = currentPhone.locale,
            expectedZoneKey = config.expectedZoneKey,
            proxy = currentProxy,
          )
        if (!masterRunning) return@launch
        discoveredInternalLinks = scanResult.popunderAdLinks
        scanLoadedElapsedSec.compareAndSet(-1, elapsedSnapshot.get())
        val hits =
          scanResult.matchedScripts.size +
            scanResult.matchedKeys.size +
            scanResult.nativeContainers.size
        updateSlot(slotIndex, currentSessionId) { s ->
          s.copy(
            adStatus = if (s.adStatus == AdStatus.LIVE) AdStatus.LIVE else scanResult.status,
            detectedCount = maxOf(s.detectedCount, hits),
            isChecking = false,
            statusMessage = scanResult.summary,
          )
        }
      }

      // 3. Countdown timer (1–3 min) + natural random scrolling + 1-in-5 article click 10s after website loads
      var nextScrollTick = Random.nextInt(3, 7)
      var elapsed = 0
      var currentScroll = 0
      var didClickSiteLink = false
      var browserLoadedElapsedSec: Int? = null

      for (secLeft in slot.totalDurationSec downTo 1) {
        if (!scope.isActive || !masterRunning) return
        delay(1000L)
        if (!scope.isActive || !masterRunning) return
        elapsed++
        elapsedSnapshot.set(elapsed)

        if (browserLoadedElapsedSec == null && currentSessionId in watchedPageLoadedSessions) {
          browserLoadedElapsedSec = elapsed
        }

        val scanLoadedValue = scanLoadedElapsedSec.get().takeIf { it >= 0 }
        val effectiveLoadedAtSec: Int? =
          resolveEffectiveLoadedAtSec(
            liveWebViewActive = liveWatchedWebViewActive,
            browserLoadedElapsedSec = browserLoadedElapsedSec,
            scanLoadedElapsedSec = scanLoadedValue,
          )
        val targetArticleClickSec =
          if (slot.willClickSiteLink) {
            computeArticleClickElapsedSec(
              loadedAtElapsedSec = effectiveLoadedAtSec,
              delayAfterLoadSec = 10,
              totalDurationSec = slot.totalDurationSec,
            )
          } else {
            null
          }

        var newAction: String? = null
        var newPercent = currentScroll
        var deltaY = 0
        var clickedPageUrlUpdate: String? = null

        if (!didClickSiteLink &&
          slot.willClickSiteLink &&
          targetArticleClickSec != null &&
          elapsed >= targetArticleClickSec
        ) {
          didClickSiteLink = true
          val chosenAdLinkUrl = pickRandomClickableLink(discoveredInternalLinks)
          if (liveWatchedWebViewActive) {
            _scrollCommands.tryEmit(
              AutomationScrollCommand(
                sessionId = currentSessionId,
                deltaY = 0,
                targetPercent = currentScroll,
                clickSiteLink = true,
                articleFallbackUrl = "",
              )
            )
            newAction = "Testing Popunder tap…"
          } else if (chosenAdLinkUrl != null) {
            clickedPageUrlUpdate = chosenAdLinkUrl
            val shortPath =
              chosenAdLinkUrl.removePrefix("https://").removePrefix("http://").take(30)
            newAction = "Popunder/Ad hit: $shortPath"
            scope.launch(Dispatchers.IO) {
              AdsterraDetector.quickScanWebsite(
                rawUrl = chosenAdLinkUrl,
                userAgent = currentPhone.userAgent,
                locale = currentPhone.locale,
                expectedZoneKey = config.expectedZoneKey,
                proxy = currentProxy,
              )
            }
          } else {
            newAction = "Popunder JS ready (open Auto tab to view)"
          }
        } else if (config.autoScroll && elapsed >= nextScrollTick) {
          nextScrollTick = elapsed + Random.nextInt(4, 9)
          val roll = Random.nextInt(100)
          when {
            roll < 58 && currentScroll < 92 -> {
              val step = Random.nextInt(10, 24)
              newPercent = (currentScroll + step).coerceAtMost(96)
              deltaY = Random.nextInt(220, 520)
              newAction = "Scrolling down (${newPercent}%)"
            }
            roll < 80 -> {
              newAction = "Reading page (${currentScroll}%)"
            }
            else -> {
              val step = Random.nextInt(6, 16)
              newPercent = (currentScroll - step).coerceAtLeast(5)
              deltaY = -Random.nextInt(160, 360)
              newAction = "Scrolling up (${newPercent}%)"
            }
          }
          currentScroll = newPercent
          if (liveWatchedWebViewActive && deltaY != 0) {
            _scrollCommands.tryEmit(
              AutomationScrollCommand(
                sessionId = currentSessionId,
                deltaY = deltaY,
                targetPercent = newPercent,
              )
            )
          }
        }

        updateSlot(slotIndex, currentSessionId) { s ->
          s.copy(
            remainingSec = secLeft - 1,
            scrollPercent = currentScroll,
            scrollAction = newAction ?: s.scrollAction,
            clickedSitePageUrl = clickedPageUrlUpdate ?: s.clickedSitePageUrl,
          )
        }
      }

      if (!scope.isActive || !masterRunning) return

      // 4. Time completed -> record log & auto-close this phone, then spawn next random phone
      val finishedSlot = _state.value.activeSlots.getOrNull(slotIndex) ?: slot
      val ipInfo =
        finishedSlot.resolvedIp.takeIf { it.isNotBlank() }?.let { " • IP $it" }.orEmpty()
      scope.launch(Dispatchers.IO) {
        repository.recordLiveCheckResult(
          websiteId = config.targetWebsiteId,
          url = config.targetUrl,
          phone = finishedSlot.phone,
          proxy = finishedSlot.proxy,
          status = finishedSlot.adStatus,
          loadTimeMs = finishedSlot.totalDurationSec * 1000L,
          detectedCount = finishedSlot.detectedCount,
          summary =
            "Auto ${finishedSlot.totalDurationSec}s • TZ ${finishedSlot.timezoneId} • Scrolled ${finishedSlot.scrollPercent}%$ipInfo",
          details =
            "Auto Session (${finishedSlot.totalDurationSec}s)\nPhone: ${finishedSlot.phone.label}\nTimezone: ${finishedSlot.timezoneId}\nProxy: ${finishedSlot.proxy?.label ?: "Direct"}$ipInfo\n${finishedSlot.statusMessage}",
        )
      }

      // 5. Pick a new random phone (avoiding active phones) & a fresh proxy (never reusing used sticky proxies)
      val allPhones = phonesProvider()
      val allProxies = proxiesProvider()
      val activeOtherPhoneIds =
        _state.value.activeSlots
          .filter { it.slotIndex != slotIndex }
          .map { it.phone.id }
          .toSet()
      val activeOtherProxyIds =
        _state.value.activeSlots
          .filter { it.slotIndex != slotIndex }
          .mapNotNull { it.proxy?.id }
          .toSet()

      val nextPicked =
        pickRandomPhone(
          allPhones = allPhones,
          excludeIds = activeOtherPhoneIds,
          deviceMode = config.deviceMode,
        )
      val nextPhone = PhonePresets.withUniqueSessionUserAgent(nextPicked)
      val nextProxy =
        pickDistinctProxyForSlot(
          slotIndex = slotIndex,
          rotationStep = rotationCounter.getAndIncrement().toInt(),
          proxies = allProxies,
          usedProxyIds = activeOtherProxyIds,
          consumedStickyIds = sessionUsedStickyIds,
          cycleUsedProxyIds = sessionCycleUsedProxyIds,
          phone = nextPhone,
        )
      if (nextProxy != null) {
        sessionCycleUsedProxyIds.add(nextProxy.id)
        if (nextProxy.mode == ProxyMode.STICKY.name) {
          sessionUsedStickyIds.add(nextProxy.id)
          scope.launch(Dispatchers.IO) {
            repository.markProxyAsUsed(nextProxy.id, nextPhone.label)
          }
        }
      }
      val nextEnv = DeviceEnvironmentProfile.buildForPhone(nextPhone, nextProxy?.lastCountry)
      val nextDuration = randomDurationSeconds(config.minDurationSec, config.maxDurationSec)
      val nextWillClickSite =
        shouldClickSiteInCycle(openedOrdinalCounter.getAndIncrement(), siteClickCycleOffset)
      val nextSlot =
        AutomationPhoneSlot(
          slotIndex = slotIndex,
          sessionId = sessionIdGenerator.getAndIncrement(),
          phone = nextPhone,
          proxy = nextProxy,
          resolvedIp = nextProxy?.lastVerifiedIp.orEmpty(),
          resolvedCountry = nextProxy?.lastCountry.orEmpty(),
          timezoneId = nextEnv.timezoneId,
          totalDurationSec = nextDuration,
          remainingSec = nextDuration,
          scrollPercent = 0,
          scrollAction = "Opening website…",
          willClickSiteLink = nextWillClickSite,
          adStatus = AdStatus.UNCHECKED,
          isChecking = true,
          statusMessage =
            if (nextProxy != null) "Routing via ${nextProxy.label}…" else "Direct connection…",
        )

      _state.update { current ->
        val updatedSlots =
          current.activeSlots.map { existing ->
            if (existing.slotIndex == slotIndex) nextSlot else existing
          }
        current.copy(
          activeSlots = updatedSlots,
          completedCount = current.completedCount + 1,
          totalOpenedPhones = current.totalOpenedPhones + 1,
          lastCompletedSummary =
            "Closed ${finishedSlot.phone.label} (${finishedSlot.totalDurationSec}s) -> Opened ${nextPhone.label}",
        )
      }
      slot = nextSlot
    }
  }

  private fun updateSlot(
    slotIndex: Int,
    expectedSessionId: Long,
    transform: (AutomationPhoneSlot) -> AutomationPhoneSlot,
  ) {
    _state.update { current ->
      val updated =
        current.activeSlots.map { s ->
          if (s.slotIndex == slotIndex && s.sessionId == expectedSessionId) transform(s) else s
        }
      current.copy(activeSlots = updated)
    }
  }

  companion object {
    fun pickRandomPhone(
      allPhones: List<PhoneProfileEntity>,
      excludeIds: Set<Long>,
      random: Random = Random,
      preferDesktop: Boolean? = null,
      deviceMode: AutomationDeviceMode = AutomationDeviceMode.MIXED,
    ): PhoneProfileEntity {
      val modeFiltered =
        when (deviceMode) {
          AutomationDeviceMode.ANDROID_ONLY ->
            allPhones.filter {
              !PhonePresets.isDesktopProfile(it) &&
                !it.osVersion.startsWith("iOS", ignoreCase = true) &&
                !it.brand.equals("Apple", ignoreCase = true)
            }.ifEmpty {
              allPhones.filterNot { PhonePresets.isDesktopProfile(it) }
            }
          AutomationDeviceMode.DESKTOP_ONLY ->
            allPhones.filter { PhonePresets.isDesktopProfile(it) }
          AutomationDeviceMode.MIXED -> allPhones
        }.ifEmpty { allPhones }

      val candidates = modeFiltered.filter { it.id !in excludeIds }
      val pool = candidates.ifEmpty { modeFiltered }
      if (deviceMode == AutomationDeviceMode.MIXED) {
        val desktopPool = pool.filter { PhonePresets.isDesktopProfile(it) }
        val mobilePool = pool.filterNot { PhonePresets.isDesktopProfile(it) }
        if (desktopPool.isNotEmpty() && mobilePool.isNotEmpty()) {
          val chooseDesktop = preferDesktop ?: (random.nextInt(100) < 35)
          val chosenPool = if (chooseDesktop) desktopPool else mobilePool
          return chosenPool[random.nextInt(chosenPool.size)]
        }
      }
      return pool[random.nextInt(pool.size)]
    }

    fun pickDistinctProxyForSlot(
      slotIndex: Int,
      rotationStep: Int,
      proxies: List<ProxyEntity>,
      usedProxyIds: Set<Long>,
      consumedStickyIds: Set<Long> = emptySet(),
      cycleUsedProxyIds: MutableSet<Long>? = null,
      phone: PhoneProfileEntity,
      random: Random = Random,
    ): ProxyEntity? {
      val eligible =
        proxies.filter { proxy ->
          val isSticky = proxy.mode == ProxyMode.STICKY.name
          !(isSticky && (proxy.isUsed || proxy.id in consumedStickyIds))
        }
      if (eligible.isEmpty()) return null

      val dedicatedId = phone.assignedProxyId
      if (dedicatedId != null && dedicatedId !in usedProxyIds) {
        eligible.firstOrNull { it.id == dedicatedId }?.let { return it }
      }

      val unusedInRound = eligible.filter { it.id !in usedProxyIds }
      if (unusedInRound.isNotEmpty()) {
        if (cycleUsedProxyIds != null) {
          var freshInCycle = unusedInRound.filter { it.id !in cycleUsedProxyIds }
          if (freshInCycle.isEmpty()) {
            // Every eligible proxy was used at least once; reset cycle keeping active slots marked
            cycleUsedProxyIds.clear()
            cycleUsedProxyIds.addAll(usedProxyIds)
            freshInCycle = unusedInRound
          }
          return freshInCycle[random.nextInt(freshInCycle.size)]
        }
        return unusedInRound[random.nextInt(unusedInRound.size)]
      }

      // Never reuse sticky proxies even as fallback; only cycle rotating proxies randomly if available
      val rotatingFallback = eligible.filter { it.mode == ProxyMode.ROTATING.name }
      if (rotatingFallback.isEmpty()) return null
      return rotatingFallback[random.nextInt(rotatingFallback.size)]
    }

    fun shouldClickSiteInCycle(
      sessionZeroIndex: Long,
      cycleOffset: Int,
    ): Boolean {
      return Math.floorMod(sessionZeroIndex, 5L) == Math.floorMod(cycleOffset, 5).toLong()
    }

    fun resolveEffectiveLoadedAtSec(
      liveWebViewActive: Boolean,
      browserLoadedElapsedSec: Int?,
      scanLoadedElapsedSec: Int?,
    ): Int? {
      return if (liveWebViewActive) browserLoadedElapsedSec else scanLoadedElapsedSec
    }

    fun computeArticleClickElapsedSec(
      loadedAtElapsedSec: Int?,
      delayAfterLoadSec: Int = 10,
      totalDurationSec: Int,
    ): Int? {
      val loaded = loadedAtElapsedSec ?: return null
      if (totalDurationSec <= 2) return loaded + 1
      return (loaded + delayAfterLoadSec).coerceAtMost((totalDurationSec - 2).coerceAtLeast(loaded + 1))
    }

    fun pickRandomArticleLink(
      links: List<String>,
      random: Random = Random,
    ): String? {
      if (links.isEmpty()) return null
      val articles = links.filter { WebNavigationGuard.isLikelyArticleUrl(it) }
      val pool = articles.ifEmpty { links }
      return pool[random.nextInt(pool.size)]
    }

    fun pickRandomClickableLink(
      links: List<String>,
      random: Random = Random,
    ): String? {
      if (links.isEmpty()) return null
      return links[random.nextInt(links.size)]
    }

    fun randomDurationSeconds(
      minSec: Int,
      maxSec: Int,
      random: Random = Random,
    ): Int {
      val safeMin = minSec.coerceAtLeast(10)
      val safeMax = maxSec.coerceAtLeast(safeMin)
      return if (safeMin == safeMax) safeMin else random.nextInt(safeMin, safeMax + 1)
    }
  }
}
