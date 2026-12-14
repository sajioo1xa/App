package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import com.example.data.detector.AdsterraDetector
import com.example.data.detector.LiveDomReport
import com.example.data.local.PhoneProfileEntity
import com.example.data.model.AdStatus
import com.example.ui.components.AdStatusBadge
import com.example.ui.components.statusColors
import java.util.Collections

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InspectorScreen(
  websiteId: Long?,
  initialUrl: String,
  expectedZoneKey: String,
  activePhone: PhoneProfileEntity?,
  allPhones: List<PhoneProfileEntity>,
  onSelectPhone: (Long) -> Unit,
  onRecordLiveCheck: (
    websiteId: Long?,
    url: String,
    phone: PhoneProfileEntity,
    status: AdStatus,
    loadTimeMs: Long,
    detectedCount: Int,
    summary: String,
    details: String,
  ) -> Unit,
  onNavigateBack: () -> Unit,
) {
  val normalizedInitialUrl = remember(initialUrl) { AdsterraDetector.normalizeUrl(initialUrl) }
  var currentUrl by remember(normalizedInitialUrl) { mutableStateOf(normalizedInitialUrl) }
  var pageTitle by remember { mutableStateOf("") }
  var pageProgress by remember { mutableIntStateOf(0) }
  var isLoading by remember { mutableStateOf(true) }
  var pageError by remember { mutableStateOf<String?>(null) }
  var rendererCrashed by remember { mutableStateOf(false) }
  var rendererCrashCount by remember { mutableIntStateOf(0) }
  var webViewGeneration by remember { mutableIntStateOf(0) }
  var loadStartMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
  var lastLoadTimeMs by remember { mutableLongStateOf(0L) }

  val interceptedNetworkUrls = remember { mutableStateListOf<String>() }
  val consoleLogs = remember { mutableStateListOf<String>() }
  var domReport by remember { mutableStateOf<LiveDomReport?>(null) }
  var hasLoggedCurrentLoad by remember { mutableStateOf(false) }

  var showDiagnosticsSheet by remember { mutableStateOf(false) }
  var showPhonePickerSheet by remember { mutableStateOf(false) }

  val context = LocalContext.current
  val mainHandler = remember { Handler(Looper.getMainLooper()) }
  val syncNetworkSet = remember { Collections.synchronizedSet(LinkedHashSet<String>()) }
  var webViewRef by remember { mutableStateOf<WebView?>(null) }
  var isDestroyed by remember { mutableStateOf(false) }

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
      appendLine("Verdict: ${liveStatus.label} (${lastLoadTimeMs}ms)")
      appendLine("Adsterra Network Requests (${interceptedNetworkUrls.size}):")
      if (interceptedNetworkUrls.isEmpty()) appendLine("  • None captured")
      else interceptedNetworkUrls.take(20).forEach { appendLine("  • $it") }
      appendLine("DOM Ad Scripts (${r?.scriptUrls?.size ?: 0}):")
      if (r?.scriptUrls.isNullOrEmpty()) appendLine("  • None")
      else r?.scriptUrls?.forEach { appendLine("  • $it") }
      appendLine("atOptions / Placement Keys (${r?.atOptionKeys?.size ?: 0}):")
      if (r?.atOptionKeys.isNullOrEmpty()) appendLine("  • None")
      else r?.atOptionKeys?.forEach { appendLine("  • $it") }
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
    try {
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

  fun prepareAndLoadUrl(wv: WebView?, urlToLoad: String, phone: PhoneProfileEntity?) {
    if (wv == null || isDestroyed) return
    syncNetworkSet.clear()
    interceptedNetworkUrls.clear()
    consoleLogs.clear()
    domReport = null
    pageError = null
    rendererCrashed = false
    hasLoggedCurrentLoad = false
    isLoading = true
    loadStartMs = System.currentTimeMillis()

    val headers =
      if (phone != null) {
        wv.settings.userAgentString = phone.userAgent
        mapOf("Accept-Language" to "${phone.locale},en;q=0.9")
      } else {
        emptyMap()
      }

    if (phone?.cleanSession == true) {
      wv.clearCache(false)
      wv.clearFormData()
      CookieManager.getInstance().removeAllCookies {
        mainHandler.post {
          if (!isDestroyed && webViewRef === wv) {
            wv.loadUrl(urlToLoad, headers)
          }
        }
      }
    } else {
      wv.loadUrl(urlToLoad, headers)
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      isDestroyed = true
      mainHandler.removeCallbacksAndMessages(null)
    }
  }

  LaunchedEffect(webViewRef, activePhone?.id, normalizedInitialUrl) {
    val wv = webViewRef
    if (wv != null && !rendererCrashed) {
      prepareAndLoadUrl(wv, normalizedInitialUrl, activePhone)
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
                prepareAndLoadUrl(webViewRef, currentUrl, activePhone)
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
              modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text =
                  "${activePhone.label} • ${activePhone.viewportWidth}×${activePhone.viewportHeight}",
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (activePhone.cleanSession) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(
                    Icons.Filled.CleaningServices,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(12.dp),
                  )
                  Spacer(modifier = Modifier.width(3.dp))
                  Text(
                    text = "Clean Session",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }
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
          modifier =
            Modifier.fillMaxSize()
              .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)),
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
                      loadsImagesAutomatically = true
                      mediaPlaybackRequiresUserGesture = false
                      useWideViewPort = true
                      loadWithOverviewMode = true
                      builtInZoomControls = true
                      displayZoomControls = false
                      javaScriptCanOpenWindowsAutomatically = false
                      setSupportMultipleWindows(false)
                      mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    }
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                    webViewClient =
                      object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                          super.onPageStarted(view, url, favicon)
                          if (!url.isNullOrBlank()) currentUrl = url
                          isLoading = true
                          pageError = null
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
                          if (request?.isForMainFrame == true) {
                            isLoading = false
                            pageError = error?.description?.toString() ?: "Failed to load website"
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
                  mainHandler.removeCallbacksAndMessages(null)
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
        LazyColumn(
          modifier = Modifier.fillMaxWidth().height(340.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(items = allPhones, key = { it.id }) { phone ->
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
}

@Composable
private fun LiveVerdictBar(
  status: AdStatus,
  isLoading: Boolean,
  networkHits: Int,
  visibleIframes: Int,
  keysFound: Int,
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
          if (phone != null) {
            Text(
              text = "Testing as ${phone.label}",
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
              "Report",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }
  }
}
