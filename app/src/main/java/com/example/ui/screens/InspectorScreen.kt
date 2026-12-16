package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.HttpAuthHandler
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.detector.AdPlacementAuditReport
import com.example.data.detector.AdsterraDetector
import com.example.data.detector.AuditedAdSlot
import com.example.data.detector.DeviceEnvironmentProfile
import com.example.data.detector.LiveDomReport
import com.example.data.detector.ProxyManager
import com.example.data.detector.WebNavigationGuard
import com.example.data.local.PhoneProfileEntity
import com.example.data.local.ProxyEntity
import com.example.data.model.AdStatus
import com.example.data.model.ProxyMode
import com.example.data.model.ProxyProtocol
import com.example.ui.components.AdStatusBadge
import com.example.ui.components.statusColors
import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InspectorScreen(
  websiteId: Long?,
  initialUrl: String,
  expectedZoneKey: String,
  activePhone: PhoneProfileEntity?,
  allPhones: List<PhoneProfileEntity>,
  activeProxy: ProxyEntity?,
  allProxies: List<ProxyEntity>,
  testingProxyIds: Set<Long>,
  onSelectPhone: (Long) -> Unit,
  onSelectProxy: (Long?) -> Unit,
  onAssignProxyToPhone: (phoneId: Long, proxyId: Long?) -> Unit,
  onTestProxy: (ProxyEntity) -> Unit,
  onRecordLiveCheck: (
    websiteId: Long?,
    url: String,
    phone: PhoneProfileEntity,
    proxy: ProxyEntity?,
    status: AdStatus,
    loadTimeMs: Long,
    detectedCount: Int,
    summary: String,
    details: String,
  ) -> Unit,
  onNavigateBack: () -> Unit,
) {
  val normalizedInitialUrl = remember(initialUrl) { AdsterraDetector.normalizeUrl(initialUrl) }
  val isSmartlinkTarget =
    remember(normalizedInitialUrl, expectedZoneKey) {
      AdsterraDetector.isAdsterraUrl(normalizedInitialUrl, expectedZoneKey) ||
        WebNavigationGuard.isPopunderOrAdUrl(normalizedInitialUrl)
    }
  var currentUrl by remember(normalizedInitialUrl) { mutableStateOf(normalizedInitialUrl) }
  var activeNavigationSiteUrl by remember(normalizedInitialUrl) { mutableStateOf(normalizedInitialUrl) }
  var userNavigationGraceUntilMs by remember { mutableLongStateOf(0L) }
  var lastTapGestureMs by remember { mutableLongStateOf(0L) }
  var pageTitle by remember { mutableStateOf("") }
  var pageProgress by remember { mutableIntStateOf(0) }
  var isLoading by remember { mutableStateOf(true) }
  var pageError by remember { mutableStateOf<String?>(null) }
  var rendererCrashed by remember { mutableStateOf(false) }
  var rendererCrashCount by remember { mutableIntStateOf(0) }
  var webViewGeneration by remember { mutableIntStateOf(0) }
  var loadStartMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
  var lastLoadTimeMs by remember { mutableLongStateOf(0L) }
  var proxyAuthAttempts by remember { mutableIntStateOf(0) }

  val interceptedNetworkUrls = remember { mutableStateListOf<String>() }
  val consoleLogs = remember { mutableStateListOf<String>() }
  var domReport by remember { mutableStateOf<LiveDomReport?>(null) }
  var placementAudit by remember { mutableStateOf<AdPlacementAuditReport?>(null) }
  var hasLoggedCurrentLoad by remember { mutableStateOf(false) }

  var showDiagnosticsSheet by remember { mutableStateOf(false) }
  var showPhonePickerSheet by remember { mutableStateOf(false) }
  var showProxyPickerSheet by remember { mutableStateOf(false) }

  val context = LocalContext.current
  val mainHandler = remember { Handler(Looper.getMainLooper()) }
  val syncNetworkSet = remember { Collections.synchronizedSet(LinkedHashSet<String>()) }
  var webViewRef by remember { mutableStateOf<WebView?>(null) }
  var envScriptHandler by remember { mutableStateOf<ScriptHandler?>(null) }
  var pendingEnvInitJs by remember { mutableStateOf<String?>(null) }
  var isDestroyed by remember { mutableStateOf(false) }

  val effectiveProxy =
    remember(activePhone, activeProxy, allProxies) {
      ProxyManager.resolveEffectiveProxy(activePhone, activeProxy, allProxies)
    }
  val activeEnv =
    remember(activePhone, effectiveProxy?.lastCountry) {
      activePhone?.let { DeviceEnvironmentProfile.buildForPhone(it, effectiveProxy?.lastCountry) }
    }
  val isTestingEffectiveProxy = effectiveProxy?.id in testingProxyIds

  val liveStatus =
    remember(
      pageError,
      rendererCrashed,
      isLoading,
      domReport,
      interceptedNetworkUrls.size,
      expectedZoneKey,
    ) {
      when {
        rendererCrashed || pageError != null -> AdStatus.ERROR
        domReport == null && isLoading -> AdStatus.UNCHECKED
        else -> {
          val report = domReport
          val hasScripts = (report?.scriptUrls?.isNotEmpty() == true)
          val hasKeys = (report?.atOptionKeys?.isNotEmpty() == true)
          val hasContainers = (report?.nativeContainerIds?.isNotEmpty() == true)
          val hasRenderedAds =
            (report?.visibleAdIframes ?: 0) > 0 || (report?.renderedNativeCount ?: 0) > 0
          val hasNetwork = interceptedNetworkUrls.isNotEmpty()
          val cleanZone = expectedZoneKey.trim()
          val zoneMissing =
            cleanZone.length >= 6 &&
              report?.expectedKeyMatchedInDom == false &&
              interceptedNetworkUrls.none { it.contains(cleanZone, ignoreCase = true) }

          when {
            hasRenderedAds && !zoneMissing -> AdStatus.LIVE
            hasScripts || hasKeys || hasContainers || hasNetwork -> AdStatus.PARTIAL
            else -> AdStatus.NOT_FOUND
          }
        }
      }
    }

  fun buildDiagnosticsText(): String {
    val r = domReport
    return buildString {
      appendLine("URL: $currentUrl")
      appendLine("Phone: ${activePhone?.label ?: "Default"}")
      if (activeEnv != null) {
        appendLine(
          "Environment: ${activeEnv.timezoneId} • ${activeEnv.localeTag} • ${activeEnv.webglRenderer}"
        )
      }
      appendLine(
        "Phone Network: " +
          if (effectiveProxy != null) {
            val ip = effectiveProxy.lastVerifiedIp.ifBlank { "${effectiveProxy.host}:${effectiveProxy.port}" }
            "${ProxyMode.fromName(effectiveProxy.mode).label} • ${effectiveProxy.label} ($ip)"
          } else {
            "Direct (No Proxy)"
          }
      )
      appendLine("Verdict: ${liveStatus.label} (${lastLoadTimeMs}ms)")
      appendLine("Adsterra Network Requests (${interceptedNetworkUrls.size}):")
      if (interceptedNetworkUrls.isEmpty()) appendLine("  • None captured")
      else interceptedNetworkUrls.take(20).forEach { appendLine("  • $it") }
      appendLine("DOM Ad Scripts (${r?.scriptUrls?.size ?: 0}):")
      if (r == null || r.scriptUrls.isEmpty()) appendLine("  • None")
      else r.scriptUrls.forEach { appendLine("  • $it") }
      appendLine("atOptions / Placement Keys (${r?.atOptionKeys?.size ?: 0}):")
      if (r == null || r.atOptionKeys.isEmpty()) appendLine("  • None")
      else r.atOptionKeys.forEach { appendLine("  • $it") }
      appendLine(
        "Visible Ad Iframes: ${r?.visibleAdIframes ?: 0} / Total Iframes: ${r?.totalIframes ?: 0}"
      )
      appendLine(
        "Native Containers: ${r?.nativeContainerIds?.size ?: 0} (Rendered: ${r?.renderedNativeCount ?: 0})"
      )
      if (expectedZoneKey.isNotBlank()) {
        appendLine(
          "Expected Zone Key ($expectedZoneKey): ${if (r?.expectedKeyMatchedInDom == true) "FOUND" else "NOT MATCHED"}"
        )
      }
      if (pageError != null) appendLine("Load Error: $pageError")
    }.trim()
  }

  fun triggerDomCheck(recordLogAfter: Boolean) {
    val wv = webViewRef ?: return
    if (isDestroyed || rendererCrashed) return
    val js = AdsterraDetector.buildDomInspectionJs(expectedZoneKey)
    val auditJs = AdsterraDetector.buildPlacementAuditJs(expectedZoneKey)
    try {
      wv.evaluateJavascript(auditJs) { auditRaw ->
        val parsedAudit =
          AdsterraDetector.parsePlacementAuditResult(auditRaw, lastLoadTimeMs)
        if (parsedAudit != null) {
          placementAudit = parsedAudit
        }
      }
      wv.evaluateJavascript(js) { raw ->
        val parsed = AdsterraDetector.parseDomInspectionResult(raw)
        if (parsed != null) {
          domReport = parsed
          if (parsed.pageTitle.isNotBlank()) pageTitle = parsed.pageTitle
        }
        if (recordLogAfter && !hasLoggedCurrentLoad && activePhone != null) {
          hasLoggedCurrentLoad = true
          val count =
            (parsed?.scriptUrls?.size ?: 0) +
              (parsed?.atOptionKeys?.size ?: 0) +
              (parsed?.nativeContainerIds?.size ?: 0) +
              interceptedNetworkUrls.size
          val summary =
            when (liveStatus) {
              AdStatus.LIVE ->
                "Ads rendered: ${parsed?.visibleAdIframes ?: 0} visible frame(s), ${interceptedNetworkUrls.size} network hits"
              AdStatus.PARTIAL ->
                "Adsterra script loaded (${interceptedNetworkUrls.size} requests) — 0 visible frames filled yet"
              AdStatus.NOT_FOUND -> "No Adsterra scripts or ad containers detected in DOM"
              AdStatus.ERROR -> pageError ?: "Page load error"
              AdStatus.UNCHECKED -> "Scan completed"
            }
          onRecordLiveCheck(
            websiteId,
            currentUrl,
            activePhone,
            effectiveProxy,
            liveStatus,
            lastLoadTimeMs,
            count,
            summary,
            buildDiagnosticsText(),
          )
        }
      }
    } catch (_: Throwable) {
      // Ignore if WebView was disposed concurrently
    }
  }

  fun scrollToAdSlot(slot: AuditedAdSlot) {
    val wv = webViewRef ?: return
    if (isDestroyed || rendererCrashed) return
    val targetTop = (slot.documentTopPx - 80).coerceAtLeast(0)
    showDiagnosticsSheet = false
    runCatching {
      wv.evaluateJavascript(
        "window.scrollTo({ top: $targetTop, behavior: 'smooth' });",
        null,
      )
      mainHandler.postDelayed({ triggerDomCheck(recordLogAfter = false) }, 650L)
    }
  }

  fun scrollPageToTop() {
    val wv = webViewRef ?: return
    if (isDestroyed || rendererCrashed) return
    showDiagnosticsSheet = false
    runCatching {
      wv.evaluateJavascript("window.scrollTo({ top: 0, behavior: 'smooth' });", null)
      mainHandler.postDelayed({ triggerDomCheck(recordLogAfter = false) }, 650L)
    }
  }

  fun prepareAndLoadUrl(
    wv: WebView?,
    urlToLoad: String,
    phone: PhoneProfileEntity?,
    proxy: ProxyEntity?,
  ) {
    if (wv == null || isDestroyed) return
    syncNetworkSet.clear()
    interceptedNetworkUrls.clear()
    consoleLogs.clear()
    domReport = null
    placementAudit = null
    pageError = null
    rendererCrashed = false
    hasLoggedCurrentLoad = false
    proxyAuthAttempts = 0
    activeNavigationSiteUrl = AdsterraDetector.normalizeUrl(urlToLoad)
    userNavigationGraceUntilMs = 0L
    lastTapGestureMs = 0L
    isLoading = true
    loadStartMs = System.currentTimeMillis()

    val env =
      phone?.let { DeviceEnvironmentProfile.buildForPhone(it, proxy?.lastCountry) }
    val initJs = env?.let { DeviceEnvironmentProfile.buildEnvironmentInitJs(it) }
    pendingEnvInitJs = initJs
    runCatching { envScriptHandler?.remove() }
    envScriptHandler =
      if (initJs != null && WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
        runCatching {
          WebViewCompat.addDocumentStartJavaScript(wv, initJs, setOf("*"))
        }.getOrNull()
      } else {
        null
      }

    val headers =
      if (phone != null && env != null) {
        wv.settings.userAgentString = phone.userAgent
        mapOf("Accept-Language" to env.acceptLanguage)
      } else {
        emptyMap()
      }

    ProxyManager.applyWebViewProxy(proxy) {
      mainHandler.post {
        if (isDestroyed || webViewRef !== wv) return@post
        if (phone?.cleanSession == true) {
          wv.clearCache(false)
          wv.clearFormData()
          wv.clearHistory()
          val loadDispatched = AtomicBoolean(false)
          val dispatchLoad = Runnable {
            if (loadDispatched.compareAndSet(false, true) && !isDestroyed && webViewRef === wv) {
              CookieManager.getInstance().setAcceptCookie(true)
              CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)
              wv.loadUrl(urlToLoad, headers)
            }
          }
          mainHandler.postDelayed(dispatchLoad, 350L)
          runCatching {
            CookieManager.getInstance().removeAllCookies {
              mainHandler.post(dispatchLoad)
            }
          }.onFailure {
            mainHandler.post(dispatchLoad)
          }
        } else {
          CookieManager.getInstance().setAcceptCookie(true)
          CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)
          wv.loadUrl(urlToLoad, headers)
        }
      }
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      isDestroyed = true
      runCatching { envScriptHandler?.remove() }
      mainHandler.removeCallbacksAndMessages(null)
      ProxyManager.applyWebViewProxy(null) {}
    }
  }

  LaunchedEffect(
    webViewRef,
    activePhone?.id,
    effectiveProxy?.id,
    effectiveProxy?.host,
    effectiveProxy?.port,
    normalizedInitialUrl,
  ) {
    val wv = webViewRef
    if (wv != null && !rendererCrashed) {
      prepareAndLoadUrl(wv, normalizedInitialUrl, activePhone, effectiveProxy)
    }
  }

  LaunchedEffect(effectiveProxy?.id) {
    if (effectiveProxy != null &&
      effectiveProxy.lastVerifiedIp.isBlank() &&
      effectiveProxy.lastTestError.isBlank()
    ) {
      onTestProxy(effectiveProxy)
    }
  }

  BackHandler {
    val wv = webViewRef
    if (wv != null && !isDestroyed && !rendererCrashed && wv.canGoBack()) {
      wv.goBack()
    } else {
      onNavigateBack()
    }
  }

  Scaffold(
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = onNavigateBack,
            modifier = Modifier.testTag("inspector_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back",
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = pageTitle.ifBlank { "Live Ad Inspector" },
              style = MaterialTheme.typography.titleSmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = currentUrl,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            shape = RoundedCornerShape(10.dp),
            modifier =
              Modifier.testTag("inspector_switch_phone_button")
                .clickable { showPhonePickerSheet = true },
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.PhoneAndroid,
                contentDescription = "Switch phone profile",
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = activePhone?.brand ?: "Phone",
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
              )
            }
          }
          IconButton(
            onClick = {
              runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl)))
              }
            },
            modifier = Modifier.testTag("inspector_open_external_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.OpenInNew,
              contentDescription = "Open in system browser",
            )
          }
          IconButton(
            onClick = {
              if (rendererCrashed) {
                rendererCrashed = false
                webViewGeneration++
              } else {
                prepareAndLoadUrl(webViewRef, currentUrl, activePhone, effectiveProxy)
              }
            },
            modifier = Modifier.testTag("inspector_reload_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Refresh,
              contentDescription = "Reload with clean session",
            )
          }
        }

        if (isLoading) {
          LinearProgressIndicator(
            progress = { (pageProgress / 100f).coerceIn(0.05f, 1f) },
            modifier = Modifier.fillMaxWidth().height(3.dp),
          )
        } else {
          HorizontalDivider()
        }

        LiveVerdictBar(
          status = liveStatus,
          isLoading = isLoading,
          networkHits = interceptedNetworkUrls.size,
          visibleIframes = domReport?.visibleAdIframes ?: 0,
          keysFound = domReport?.atOptionKeys?.size ?: 0,
          viewabilityScore = placementAudit?.viewabilityScore,
          aboveFoldCount = placementAudit?.aboveFoldCount ?: 0,
          phone = activePhone,
          onRunCheck = { triggerDomCheck(recordLogAfter = true) },
          onOpenReport = { showDiagnosticsSheet = true },
        )
      }
    },
  ) { innerPadding ->
    BoxWithConstraints(
      modifier =
        Modifier.fillMaxSize()
          .background(MaterialTheme.colorScheme.background)
          .padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      val simulatedWidth =
        activePhone?.viewportWidth?.dp?.coerceAtMost(maxWidth) ?: maxWidth

      Column(
        modifier =
          Modifier.width(simulatedWidth)
            .fillMaxHeight()
            .padding(horizontal = if (simulatedWidth < maxWidth) 8.dp else 0.dp),
      ) {
        if (activePhone != null) {
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text =
                  buildString {
                    append("${activePhone.label} • ${activePhone.viewportWidth}×${activePhone.viewportHeight}")
                    if (activeEnv != null) append(" • ${activeEnv.timezoneId}")
                  },
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Surface(
                color =
                  if (effectiveProxy == null) MaterialTheme.colorScheme.surface
                  else MaterialTheme.colorScheme.primaryContainer,
                contentColor =
                  if (effectiveProxy == null) MaterialTheme.colorScheme.onSurfaceVariant
                  else MaterialTheme.colorScheme.onPrimaryContainer,
                shape = RoundedCornerShape(8.dp),
                modifier =
                  Modifier.testTag("inspector_switch_proxy_button")
                    .clickable { showProxyPickerSheet = true },
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                  Icon(
                    imageVector =
                      when {
                        effectiveProxy == null -> Icons.Filled.Public
                        effectiveProxy.mode == ProxyMode.ROTATING.name -> Icons.Filled.Autorenew
                        else -> Icons.Filled.Lock
                      },
                    contentDescription = "Switch phone proxy",
                    modifier = Modifier.size(12.dp),
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text =
                      if (effectiveProxy == null) {
                        "Direct"
                      } else {
                        val ipDisplay =
                          if (effectiveProxy.lastVerifiedIp.isNotBlank()) {
                            val country =
                              if (effectiveProxy.lastCountry.isNotBlank()) " ${effectiveProxy.lastCountry}"
                              else ""
                            "${effectiveProxy.lastVerifiedIp}$country"
                          } else {
                            effectiveProxy.host
                          }
                        "Live: $ipDisplay"
                      },
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
              if (effectiveProxy != null) {
                Spacer(modifier = Modifier.width(4.dp))
                Surface(
                  color = MaterialTheme.colorScheme.surface,
                  contentColor = MaterialTheme.colorScheme.primary,
                  shape = RoundedCornerShape(8.dp),
                  modifier =
                    Modifier.testTag("inspector_check_ip_button")
                      .clickable(enabled = !isTestingEffectiveProxy) {
                        onTestProxy(effectiveProxy)
                      },
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                  ) {
                    if (isTestingEffectiveProxy) {
                      CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(11.dp),
                      )
                    } else {
                      Icon(
                        imageVector = Icons.Filled.Speed,
                        contentDescription = "Verify proxy IP",
                        modifier = Modifier.size(12.dp),
                      )
                    }
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("IP", style = MaterialTheme.typography.labelSmall)
                  }
                }
              }
              if (activePhone.cleanSession) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                  Icons.Filled.CleaningServices,
                  contentDescription = "Clean Session",
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(13.dp),
                )
              }
            }
          }
        }

        if (effectiveProxy != null &&
          effectiveProxy.protocol == ProxyProtocol.SOCKS5.name &&
          effectiveProxy.username.isNotBlank()
        ) {
          Surface(
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.8f),
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
              )
              Text(
                text =
                  "WebView cannot authenticate SOCKS5 proxies with username/password. Use HTTP/HTTPS proxy for live browser traffic (Quick Scan still supports SOCKS5 auth).",
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.weight(1f),
              )
            }
          }
        }

        if (!isLoading && liveStatus == AdStatus.PARTIAL) {
          Surface(
            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text =
                  "Adsterra script loaded, but 0 creatives filled in WebView. Adsterra may withhold fill on WebViews or cloud IPs — tap the external browser icon above to check in Chrome.",
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.weight(1f),
              )
            }
          }
        }

        Box(
          modifier = Modifier.fillMaxSize(),
        ) {
          if (rendererCrashed) {
            Column(
              modifier = Modifier.fillMaxSize().padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
            ) {
              Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(48.dp),
              )
              Spacer(modifier = Modifier.height(12.dp))
              Text(
                text = "Browser Renderer Stopped",
                style = MaterialTheme.typography.titleMedium,
              )
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text =
                  "The WebView renderer ran low on memory while loading this page. Tap below to restart it safely.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Spacer(modifier = Modifier.height(16.dp))
              Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                  onClick = {
                    rendererCrashed = false
                    pageError = null
                    webViewGeneration++
                  },
                  modifier = Modifier.testTag("restart_renderer_button"),
                ) {
                  Icon(Icons.Filled.Refresh, contentDescription = null)
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Restart Browser")
                }
                OutlinedButton(
                  onClick = {
                    runCatching {
                      context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl)))
                    }
                  },
                ) {
                  Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Open Chrome")
                }
              }
            }
          } else {
            key(webViewGeneration) {
              AndroidView(
                factory = { ctx ->
                  isDestroyed = false
                  WebView(ctx).apply {
                    setBackgroundColor(android.graphics.Color.WHITE)
                    isFocusable = true
                    isFocusableInTouchMode = true
                    layoutParams =
                      ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                      )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                      setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
                    }
                    settings.apply {
                      javaScriptEnabled = true
                      domStorageEnabled = true
                      databaseEnabled = true
                      allowContentAccess = true
                      loadsImagesAutomatically = true
                      mediaPlaybackRequiresUserGesture = false
                      useWideViewPort = true
                      loadWithOverviewMode = true
                      builtInZoomControls = true
                      displayZoomControls = false
                      javaScriptCanOpenWindowsAutomatically = isSmartlinkTarget
                      setSupportMultipleWindows(true)
                      setGeolocationEnabled(false)
                      mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    }
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                    val touchSlop = ViewConfiguration.get(ctx).scaledTouchSlop.toFloat()
                    var downX = 0f
                    var downY = 0f
                    var movedBeyondSlop = false
                    setOnTouchListener { _, event ->
                      when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                          downX = event.x
                          downY = event.y
                          movedBeyondSlop = false
                        }
                        MotionEvent.ACTION_MOVE -> {
                          if (kotlin.math.abs(event.x - downX) > touchSlop ||
                            kotlin.math.abs(event.y - downY) > touchSlop
                          ) {
                            movedBeyondSlop = true
                          }
                        }
                        MotionEvent.ACTION_UP -> {
                          if (!movedBeyondSlop) {
                            lastTapGestureMs = System.currentTimeMillis()
                          }
                        }
                      }
                      false
                    }

                    webViewClient =
                      object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                          view: WebView?,
                          request: WebResourceRequest?,
                        ): Boolean {
                          if (request?.isForMainFrame != true) return false
                          val targetUrl = request.url?.toString().orEmpty()
                          val now = System.currentTimeMillis()
                          val hasUserClick = request.hasGesture() || (now - lastTapGestureMs) <= 2_500L
                          val inGraceWindow = now <= userNavigationGraceUntilMs
                          val isHttpRedirect =
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) request.isRedirect
                            else false
                          // Allow all HTTP/HTTPS websites, Smartlinks, and redirect chains; only block external app schemes
                          val blocked =
                            WebNavigationGuard.shouldBlockMainFrameNavigation(
                              targetUrl = targetUrl,
                              siteUrl = activeNavigationSiteUrl,
                              stayOnSite = false,
                              hasUserGesture = hasUserClick,
                              withinUserNavigationWindow = inGraceWindow,
                              expectedZoneKey = expectedZoneKey,
                              allowAdRedirectsOnLoad = isSmartlinkTarget,
                              isRedirect = isHttpRedirect,
                              hasRenderedMainPage = !isLoading || pageProgress >= 45,
                            )
                          if (!blocked && targetUrl.startsWith("http", ignoreCase = true)) {
                            if (hasUserClick) {
                              userNavigationGraceUntilMs = now + 10_000L
                            }
                            activeNavigationSiteUrl = targetUrl
                          }
                          return blocked
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                          super.onPageStarted(view, url, favicon)
                          if (!url.isNullOrBlank()) {
                            currentUrl = url
                            if (url.startsWith("http", ignoreCase = true)) {
                              activeNavigationSiteUrl = url
                            }
                          }
                          isLoading = true
                          pageError = null
                          pendingEnvInitJs?.let { js ->
                            runCatching { view?.evaluateJavascript(js, null) }
                          }
                        }

                        override fun shouldInterceptRequest(
                          view: WebView?,
                          request: WebResourceRequest?,
                        ): WebResourceResponse? {
                          val reqUrl = request?.url?.toString().orEmpty()
                          if (reqUrl.isNotBlank() &&
                            AdsterraDetector.isAdsterraUrl(reqUrl, expectedZoneKey)
                          ) {
                            if (syncNetworkSet.add(reqUrl)) {
                              mainHandler.post { interceptedNetworkUrls.add(reqUrl) }
                            }
                          }
                          return super.shouldInterceptRequest(view, request)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                          super.onPageFinished(view, url)
                          isLoading = false
                          lastLoadTimeMs =
                            (System.currentTimeMillis() - loadStartMs).coerceAtLeast(1L)
                          CookieManager.getInstance().flush()
                          triggerDomCheck(recordLogAfter = false)
                          mainHandler.postDelayed(
                            { triggerDomCheck(recordLogAfter = false) },
                            2200L,
                          )
                          mainHandler.postDelayed(
                            { triggerDomCheck(recordLogAfter = true) },
                            4500L,
                          )
                        }

                        override fun onReceivedError(
                          view: WebView?,
                          request: WebResourceRequest?,
                          error: WebResourceError?,
                        ) {
                          super.onReceivedError(view, request, error)
                          if (request?.isForMainFrame == true && error?.errorCode != -3) {
                            isLoading = false
                            pageError = error?.description?.toString() ?: "Failed to load website"
                          }
                        }

                        override fun onReceivedSslError(
                          view: WebView?,
                          handler: SslErrorHandler?,
                          error: SslError?,
                        ) {
                          handler?.cancel()
                          val failingUrl = error?.url.orEmpty()
                          if (failingUrl.isNotBlank() &&
                            WebNavigationGuard.isSameSite(failingUrl, activeNavigationSiteUrl)
                          ) {
                            isLoading = false
                            pageError = "SSL certificate error (${error?.primaryError ?: "blocked"})"
                          }
                        }

                        override fun onReceivedHttpAuthRequest(
                          view: WebView?,
                          handler: HttpAuthHandler?,
                          host: String?,
                          realm: String?,
                        ) {
                          val proxy = effectiveProxy
                          if (proxy != null && proxy.username.isNotBlank() && proxyAuthAttempts < 2) {
                            proxyAuthAttempts++
                            handler?.proceed(proxy.username, proxy.password)
                          } else {
                            handler?.cancel()
                          }
                        }

                        override fun onRenderProcessGone(
                          view: WebView?,
                          detail: RenderProcessGoneDetail?,
                        ): Boolean {
                          mainHandler.removeCallbacksAndMessages(null)
                          webViewRef = null
                          (view?.parent as? ViewGroup)?.removeView(view)
                          mainHandler.post {
                            try {
                              view?.destroy()
                            } catch (_: Throwable) {
                            }
                          }
                          isLoading = false
                          val didCrash =
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                              detail?.didCrash() == true
                            } else {
                              true
                            }
                          rendererCrashCount++
                          if (!didCrash && rendererCrashCount <= 1) {
                            rendererCrashed = false
                            webViewGeneration++
                          } else {
                            rendererCrashed = true
                            pageError = "WebView renderer stopped (recovered safely)"
                          }
                          return true
                        }
                      }

                    webChromeClient =
                      object : WebChromeClient() {
                        override fun onCreateWindow(
                          view: WebView?,
                          isDialog: Boolean,
                          isUserGesture: Boolean,
                          resultMsg: Message?,
                        ): Boolean {
                          val now = System.currentTimeMillis()
                          val triggeredByUser =
                            isSmartlinkTarget || isUserGesture || (now - lastTapGestureMs) <= 2_500L
                          if (!triggeredByUser || view == null || resultMsg == null) {
                            return false
                          }
                          val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
                          var popupHandled = false
                          var tempWebViewRef: WebView? = null
                          fun destroyPopupWebView() {
                            mainHandler.post {
                              runCatching {
                                tempWebViewRef?.stopLoading()
                                tempWebViewRef?.destroy()
                              }
                              tempWebViewRef = null
                            }
                          }
                          val tempWebView =
                            WebView(view.context).apply {
                              settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                databaseEnabled = true
                                userAgentString = view.settings.userAgentString
                                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                              }
                              CookieManager.getInstance().setAcceptCookie(true)
                              CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                              webViewClient =
                                object : WebViewClient() {
                                  private fun forwardAndCleanup(url: String?): Boolean {
                                    if (popupHandled) return true
                                    val candidate = url?.trim().orEmpty()
                                    if (candidate.isEmpty() ||
                                      candidate.equals("about:blank", ignoreCase = true) ||
                                      candidate.startsWith("javascript:", ignoreCase = true)
                                    ) {
                                      // Wait for popunder JS redirect from about:blank to resolve real http(s) URL
                                      return false
                                    }
                                    popupHandled = true
                                    if (candidate.startsWith("http", ignoreCase = true)) {
                                      mainHandler.post {
                                        if (!isDestroyed && webViewRef === view) {
                                          userNavigationGraceUntilMs = System.currentTimeMillis() + 10_000L
                                          activeNavigationSiteUrl = candidate
                                          view.loadUrl(candidate)
                                        }
                                      }
                                    }
                                    destroyPopupWebView()
                                    return true
                                  }

                                  override fun shouldOverrideUrlLoading(
                                    popupView: WebView?,
                                    req: WebResourceRequest?,
                                  ): Boolean = forwardAndCleanup(req?.url?.toString())

                                  override fun onPageStarted(
                                    popupView: WebView?,
                                    url: String?,
                                    favicon: Bitmap?,
                                  ) {
                                    forwardAndCleanup(url)
                                  }
                                }
                            }
                          tempWebViewRef = tempWebView
                          mainHandler.postDelayed(
                            {
                              if (!popupHandled) {
                                popupHandled = true
                                destroyPopupWebView()
                              }
                            },
                            5_000L,
                          )
                          transport.webView = tempWebView
                          resultMsg.sendToTarget()
                          return true
                        }

                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                          pageProgress = newProgress
                        }

                        override fun onReceivedTitle(view: WebView?, title: String?) {
                          if (!title.isNullOrBlank()) pageTitle = title
                        }

                        override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                          if (consoleMessage != null) {
                            val line =
                              "[${consoleMessage.messageLevel().name}] ${consoleMessage.message()}"
                            if (consoleLogs.size < 40) consoleLogs.add(line)
                          }
                          return super.onConsoleMessage(consoleMessage)
                        }
                      }

                    webViewRef = this
                  }
                },
                onRelease = { view ->
                  if (webViewRef === view) {
                    webViewRef = null
                  }
                  (view.parent as? ViewGroup)?.removeView(view)
                  try {
                    view.stopLoading()
                    view.webChromeClient = null
                    view.destroy()
                  } catch (_: Throwable) {
                  }
                },
                modifier = Modifier.fillMaxSize().testTag("inspector_webview"),
              )
            }

            if (pageError != null) {
              Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                modifier = Modifier.fillMaxSize(),
              ) {
                Column(
                  modifier = Modifier.fillMaxSize().padding(24.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.Center,
                ) {
                  Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(40.dp),
                  )
                  Spacer(modifier = Modifier.height(8.dp))
                  Text(
                    text = pageError ?: "Failed to load website",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                  )
                  Spacer(modifier = Modifier.height(12.dp))
                  Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                      onClick = {
                        pageError = null
                        prepareAndLoadUrl(webViewRef, currentUrl, activePhone, effectiveProxy)
                      },
                    ) {
                      Icon(Icons.Filled.Refresh, contentDescription = null)
                      Spacer(modifier = Modifier.width(6.dp))
                      Text("Retry")
                    }
                    OutlinedButton(
                      onClick = {
                        runCatching {
                          context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl)))
                        }
                      },
                    ) {
                      Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
                      Spacer(modifier = Modifier.width(6.dp))
                      Text("Open Chrome")
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showDiagnosticsSheet) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { showDiagnosticsSheet = false },
      sheetState = sheetState,
    ) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Live Adsterra Diagnostics", style = MaterialTheme.typography.headlineSmall)
          AdStatusBadge(status = liveStatus)
        }

        val audit = placementAudit
        if (audit != null) {
          Surface(
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("inspector_placement_audit_card"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Visibility,
                    contentDescription = "Ad placement viewability audit",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = "Ad Placement & Viewability Audit",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                  )
                }
                Surface(
                  color =
                    when {
                      audit.viewabilityScore >= 75 -> MaterialTheme.colorScheme.primaryContainer
                      audit.viewabilityScore >= 45 -> MaterialTheme.colorScheme.tertiaryContainer
                      else -> MaterialTheme.colorScheme.errorContainer
                    },
                  contentColor =
                    when {
                      audit.viewabilityScore >= 75 -> MaterialTheme.colorScheme.onPrimaryContainer
                      audit.viewabilityScore >= 45 -> MaterialTheme.colorScheme.onTertiaryContainer
                      else -> MaterialTheme.colorScheme.onErrorContainer
                    },
                  shape = RoundedCornerShape(8.dp),
                ) {
                  Text(
                    text = "Score ${audit.viewabilityScore}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  )
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                AuditMetricTile(
                  label = "Above Fold",
                  value = "${audit.aboveFoldCount}",
                  modifier = Modifier.weight(1f),
                )
                AuditMetricTile(
                  label = "Below Fold",
                  value = "${audit.belowFoldCount}",
                  modifier = Modifier.weight(1f),
                )
                AuditMetricTile(
                  label = "Load Speed",
                  value = if (audit.loadTimeMs > 0L) "${audit.loadTimeMs}ms" else "--",
                  modifier = Modifier.weight(1f),
                )
              }

              Text(
                text =
                  "Viewport: ${audit.viewportWidth}x${audit.viewportHeight}px • Page height: ${audit.documentHeight}px • Scroll Y: ${audit.scrollY}px",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )

              if (audit.recommendations.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text(
                    text = "Layout QA Recommendations",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                  )
                  audit.recommendations.forEach { tip ->
                    Text(
                      text = "• $tip",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                  }
                }
              }

              if (audit.slots.isNotEmpty()) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "Detected Ad Placements (${audit.slots.size})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                  )
                  if (audit.scrollY > 40) {
                    OutlinedButton(
                      onClick = { scrollPageToTop() },
                      modifier = Modifier.testTag("audit_scroll_top_button"),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.VerticalAlignTop,
                        contentDescription = "Scroll back to top",
                        modifier = Modifier.size(16.dp),
                      )
                      Spacer(modifier = Modifier.width(4.dp))
                      Text("Scroll Top", style = MaterialTheme.typography.labelMedium)
                    }
                  }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  audit.slots.forEach { slot ->
                    Surface(
                      color = MaterialTheme.colorScheme.surface,
                      shape = RoundedCornerShape(12.dp),
                      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                      modifier = Modifier.fillMaxWidth(),
                    ) {
                      Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        Column(
                          modifier = Modifier.weight(1f),
                          verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                          Text(
                            text = "#${slot.index} ${slot.format}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                          )
                          Text(
                            text =
                              "${if (slot.aboveTheFold) "Above Fold" else "Below Fold (${slot.documentTopPx}px)"} • ${slot.inViewportPercent}% in view",
                            style = MaterialTheme.typography.labelSmall,
                            color =
                              if (slot.aboveTheFold) {
                                MaterialTheme.colorScheme.primary
                              } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                              },
                          )
                          if (slot.label.isNotBlank()) {
                            Text(
                              text = slot.label,
                              style = MaterialTheme.typography.labelSmall,
                              color = MaterialTheme.colorScheme.onSurfaceVariant,
                              maxLines = 1,
                              overflow = TextOverflow.Ellipsis,
                            )
                          }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                          onClick = { scrollToAdSlot(slot) },
                          modifier = Modifier.testTag("scroll_to_ad_${slot.index}"),
                        ) {
                          Text("Scroll to Ad", style = MaterialTheme.typography.labelMedium)
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }

        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = buildDiagnosticsText(),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(14.dp),
          )
        }

        if (consoleLogs.isNotEmpty()) {
          Text(
            text = "JS Console Output (${consoleLogs.size})",
            style = MaterialTheme.typography.titleSmall,
          )
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = consoleLogs.joinToString("\n"),
              style = MaterialTheme.typography.labelSmall,
              modifier = Modifier.padding(12.dp),
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = {
              triggerDomCheck(recordLogAfter = true)
              showDiagnosticsSheet = false
            },
            modifier = Modifier.weight(1f),
          ) {
            Text("Re-Check DOM")
          }
          Button(
            onClick = { showDiagnosticsSheet = false },
            modifier = Modifier.weight(1f),
          ) {
            Text("Close")
          }
        }
      }
    }
  }

  if (showPhonePickerSheet) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var phoneSearch by remember { mutableStateOf("") }
    val filteredSheetPhones =
      remember(allPhones, phoneSearch) {
        val q = phoneSearch.trim()
        if (q.isEmpty()) allPhones
        else {
          allPhones.filter {
            it.label.contains(q, ignoreCase = true) ||
              it.brand.contains(q, ignoreCase = true) ||
              it.model.contains(q, ignoreCase = true) ||
              it.osVersion.contains(q, ignoreCase = true)
          }
        }
      }
    ModalBottomSheet(
      onDismissRequest = { showPhonePickerSheet = false },
      sheetState = sheetState,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Switch Phone Profile (${allPhones.size})",
          style = MaterialTheme.typography.headlineSmall,
        )
        OutlinedTextField(
          value = phoneSearch,
          onValueChange = { phoneSearch = it },
          singleLine = true,
          placeholder = { Text("Search brand, model, or OS…") },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("inspector_phone_search_input"),
        )
        LazyColumn(
          modifier = Modifier.fillMaxWidth().height(340.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(items = filteredSheetPhones, key = { it.id }) { phone ->
            val selected = phone.id == activePhone?.id
            Surface(
              color =
                if (selected) {
                  MaterialTheme.colorScheme.secondaryContainer
                } else {
                  MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                },
              shape = RoundedCornerShape(14.dp),
              border =
                if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary) else null,
              modifier =
                Modifier.fillMaxWidth().clickable {
                  onSelectPhone(phone.id)
                  showPhonePickerSheet = false
                },
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(text = phone.label, style = MaterialTheme.typography.titleSmall)
                  Text(
                    text =
                      "${phone.osVersion} • ${phone.viewportWidth}×${phone.viewportHeight} • ${phone.locale}",
                    style = MaterialTheme.typography.labelSmall,
                  )
                }
                if (selected) {
                  Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Active",
                    tint = MaterialTheme.colorScheme.secondary,
                  )
                }
              }
            }
          }
        }
        Spacer(modifier = Modifier.height(14.dp))
      }
    }
  }

  if (showProxyPickerSheet) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { showProxyPickerSheet = false },
      sheetState = sheetState,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Phone Proxy Network",
          style = MaterialTheme.typography.headlineSmall,
        )
        Surface(
          color =
            if (effectiveProxy == null) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
          shape = RoundedCornerShape(14.dp),
          modifier =
            Modifier.fillMaxWidth().clickable {
              if (activePhone != null && activePhone.assignedProxyId != null) {
                onAssignProxyToPhone(activePhone.id, null)
              }
              onSelectProxy(null)
              showProxyPickerSheet = false
            },
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text("Direct Connection (No Proxy)", style = MaterialTheme.typography.titleSmall)
              Text("Use device default network IP", style = MaterialTheme.typography.labelSmall)
            }
            if (effectiveProxy == null) {
              Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = "Active",
                tint = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
        val availableProxies =
          remember(allProxies, effectiveProxy?.id) {
            allProxies.filter {
              !(it.mode == ProxyMode.STICKY.name && it.isUsed && it.id != effectiveProxy?.id)
            }
          }
        LazyColumn(
          modifier = Modifier.fillMaxWidth().height(280.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(items = availableProxies, key = { it.id }) { proxy ->
            val selected = proxy.id == effectiveProxy?.id
            val isRot = proxy.mode == ProxyMode.ROTATING.name
            Surface(
              color =
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
              shape = RoundedCornerShape(14.dp),
              border =
                if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
              modifier =
                Modifier.fillMaxWidth().clickable {
                  if (activePhone != null && activePhone.assignedProxyId != null) {
                    onAssignProxyToPhone(activePhone.id, null)
                  }
                  onSelectProxy(proxy.id)
                  showProxyPickerSheet = false
                },
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "${if (isRot) "[Rotating]" else "[Sticky]"} ${proxy.label}",
                    style = MaterialTheme.typography.titleSmall,
                  )
                  val ipSuffix =
                    if (proxy.lastVerifiedIp.isNotBlank()) " • IP ${proxy.lastVerifiedIp}" else ""
                  Text(
                    text = "${proxy.protocol} • ${proxy.host}:${proxy.port}$ipSuffix",
                    style = MaterialTheme.typography.labelSmall,
                  )
                }
                if (selected) {
                  Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Active",
                    tint = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
          }
        }
        Spacer(modifier = Modifier.height(14.dp))
      }
    }
  }
}

@Composable
private fun AuditMetricTile(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
    shape = RoundedCornerShape(10.dp),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun LiveVerdictBar(
  status: AdStatus,
  isLoading: Boolean,
  networkHits: Int,
  visibleIframes: Int,
  keysFound: Int,
  viewabilityScore: Int?,
  aboveFoldCount: Int,
  phone: PhoneProfileEntity?,
  onRunCheck: () -> Unit,
  onOpenReport: () -> Unit,
) {
  val (bg, fg) = statusColors(status)
  Surface(
    color = bg.copy(alpha = 0.55f),
    contentColor = fg,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.weight(1f),
      ) {
        AdStatusBadge(status = status)
        Column {
          Text(
            text =
              if (isLoading && networkHits == 0) {
                "Scanning page & network…"
              } else {
                "$networkHits ad requests • $visibleIframes frames • $keysFound keys"
              },
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          val subLine =
            buildString {
              if (viewabilityScore != null) {
                append("Viewability $viewabilityScore% • $aboveFoldCount above fold")
                if (phone != null) append(" • ")
              }
              if (phone != null) append(phone.label)
            }
          if (subLine.isNotBlank()) {
            Text(
              text = subLine,
              style = MaterialTheme.typography.labelSmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton(
          onClick = onRunCheck,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.testTag("inspector_recheck_button"),
        ) {
          Text("Check", style = MaterialTheme.typography.labelLarge)
        }
        Surface(
          color = MaterialTheme.colorScheme.surface,
          contentColor = MaterialTheme.colorScheme.onSurface,
          shape = RoundedCornerShape(10.dp),
          modifier =
            Modifier.testTag("inspector_report_button")
              .clickable(onClick = onOpenReport),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
          ) {
            Icon(
              Icons.Filled.Analytics,
              contentDescription = "Open full ad diagnostics",
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              if (viewabilityScore != null) "Audit" else "Report",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }
  }
}
