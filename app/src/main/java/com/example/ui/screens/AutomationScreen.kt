package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.http.SslError
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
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
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.detector.AdsterraDetector
import com.example.data.detector.DeviceEnvironmentProfile
import com.example.data.detector.PhonePresets
import com.example.data.detector.ProxyManager
import com.example.data.detector.WebNavigationGuard
import com.example.data.model.AdStatus
import com.example.data.model.AutomationDeviceMode
import com.example.data.model.AutomationPhoneSlot
import com.example.data.model.AutomationScrollCommand
import com.example.data.model.AutomationState
import com.example.data.model.ProxyMode
import com.example.data.model.ProxyProtocol
import com.example.ui.MainUiState
import com.example.ui.components.AdStatusBadge
import java.util.Collections
import kotlin.coroutines.resume
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutomationScreen(
  uiState: MainUiState,
  automationState: AutomationState,
  scrollCommands: SharedFlow<AutomationScrollCommand>,
  onStartAutomation: (
    websiteId: Long?,
    url: String,
    name: String,
    zoneKey: String,
    concurrentCount: Int,
    minDurationSec: Int,
    maxDurationSec: Int,
    autoScroll: Boolean,
    deviceMode: AutomationDeviceMode,
  ) -> Unit,
  onStopAutomation: () -> Unit,
  onWatchSlot: (Int) -> Unit,
  onReportWatchedDomResult: (
    sessionId: Long,
    status: AdStatus,
    detectedCount: Int,
    summary: String,
  ) -> Unit,
  onReportWatchedPageLoaded: (Long) -> Unit = {},
  onWatchedWebViewActiveChanged: (Boolean) -> Unit = {},
  onReportWatchedPopunderResult: (sessionId: Long, actionText: String, openedUrl: String) -> Unit = { _, _, _ -> },
  onNavigateToProxies: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedWebsiteId by remember(automationState.config.targetWebsiteId) {
    mutableStateOf(automationState.config.targetWebsiteId)
  }
  var targetUrl by remember(automationState.config.targetUrl) {
    mutableStateOf(
      automationState.config.targetUrl.ifBlank { uiState.websites.firstOrNull()?.url.orEmpty() }
    )
  }
  var targetName by remember(automationState.config.targetWebsiteName) {
    mutableStateOf(
      automationState.config.targetWebsiteName.ifBlank { uiState.websites.firstOrNull()?.name.orEmpty() }
    )
  }
  var targetZoneKey by remember(automationState.config.expectedZoneKey) {
    mutableStateOf(
      automationState.config.expectedZoneKey.ifBlank {
        uiState.websites.firstOrNull()?.expectedZoneKey.orEmpty()
      }
    )
  }
  var concurrentCount by remember(automationState.config.concurrentCount) {
    mutableIntStateOf(automationState.config.concurrentCount)
  }
  var durationPreset by remember(
    automationState.config.minDurationSec,
    automationState.config.maxDurationSec,
  ) {
    mutableStateOf(
      automationState.config.minDurationSec to automationState.config.maxDurationSec
    )
  }
  var autoScroll by remember(automationState.config.autoScroll) {
    mutableStateOf(automationState.config.autoScroll)
  }
  var deviceMode by remember(automationState.config.deviceMode) {
    mutableStateOf(automationState.config.deviceMode)
  }
  var showWebsiteDropdown by remember { mutableStateOf(false) }
  var showLiveBrowser by remember { mutableStateOf(true) }

  LaunchedEffect(uiState.websites) {
    if (targetUrl.isBlank() && uiState.websites.isNotEmpty()) {
      val first = uiState.websites.first()
      selectedWebsiteId = first.id
      targetUrl = first.url
      targetName = first.name
      targetZoneKey = first.expectedZoneKey
    }
  }

  val proxyLoadMutex = remember { Mutex() }

  LaunchedEffect(automationState.isRunning) {
    if (automationState.isRunning) {
      proxyLoadMutex.withLock {
        suspendCancellableCoroutine<Unit> { cont ->
          runCatching {
            CookieManager.getInstance().removeAllCookies {
              if (cont.isActive) cont.resume(Unit)
            }
          }.onFailure {
            if (cont.isActive) cont.resume(Unit)
          }
        }
      }
    }
  }

  DisposableEffect(automationState.isRunning, automationState.activeSlots.isNotEmpty(), showLiveBrowser) {
    val active = automationState.isRunning && automationState.activeSlots.isNotEmpty() && showLiveBrowser
    onWatchedWebViewActiveChanged(active)
    onDispose {
      onWatchedWebViewActiveChanged(false)
    }
  }

  DisposableEffect(automationState.isRunning) {
    onDispose {
      ProxyManager.applyWebViewProxy(null) {}
    }
  }

  BoxWithConstraints(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    val miniBoxHeight = (maxHeight * 0.24f).coerceIn(155.dp, 195.dp)
    val expandedBoxHeight = (maxHeight * 0.36f).coerceIn(240.dp, 310.dp)

    if (automationState.isRunning && automationState.activeSlots.isNotEmpty()) {
      Column(
        modifier =
          Modifier.fillMaxSize()
            .widthIn(max = 720.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Automation Running (${automationState.activeSlots.size} Browsers)",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "Completed: ${automationState.completedCount} • Opened: ${automationState.totalOpenedPhones}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          OutlinedButton(
            onClick = { showLiveBrowser = !showLiveBrowser },
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(
              imageVector =
                if (showLiveBrowser) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
              contentDescription = "Toggle mini screens",
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = if (showLiveBrowser) "Hide" else "Screens",
              style = MaterialTheme.typography.labelMedium,
            )
          }
          Button(
            onClick = onStopAutomation,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
              ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.testTag("automation_start_stop_button"),
          ) {
            Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Stop", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
          }
        }

        // Keep all running mini-screens inside a non-lazy verticalScroll Column so
        // scrolling never destroys or reloads any slot's live WebView.
        Column(
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier =
            Modifier.weight(1f)
              .fillMaxWidth()
              .verticalScroll(rememberScrollState()),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Live Mini Screens (${automationState.activeSlots.size})",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text = "Each browser loads & works automatically",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          automationState.activeSlots.forEach { slot ->
            key(slot.slotIndex, slot.sessionId) {
              AutomationSlotCard(
                slot = slot,
                targetUrl = automationState.config.targetUrl,
                expectedZoneKey = automationState.config.expectedZoneKey,
                showLiveBrowser = showLiveBrowser,
                miniHeight = miniBoxHeight,
                expandedHeight = expandedBoxHeight,
                isExpanded = slot.slotIndex == automationState.watchedSlotIndex,
                scrollCommands = scrollCommands,
                proxyLoadMutex = proxyLoadMutex,
                onWatchClick = { onWatchSlot(slot.slotIndex) },
                onReportDomResult = onReportWatchedDomResult,
                onReportPageLoaded = onReportWatchedPageLoaded,
                onReportPopunderResult = onReportWatchedPopunderResult,
              )
            }
          }

          Spacer(modifier = Modifier.height(72.dp))
        }
      }
    } else {
      LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
      ) {
        item {
          Column {
            Text(
              text = "Multi-Phone Auto Runner",
              style = MaterialTheme.typography.headlineSmall,
            )
            Text(
              text =
                "Run 5, 10, or 20 random phones simultaneously with different proxies, 1–3 min random scroll, and automatic phone rotation",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(18.dp),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            if (uiState.websites.isNotEmpty()) {
              Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                  onClick = { if (!automationState.isRunning) showWebsiteDropdown = true },
                  enabled = !automationState.isRunning,
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.fillMaxWidth().testTag("auto_pick_website_button"),
                ) {
                  Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text =
                      if (targetName.isNotBlank()) "Website: $targetName"
                      else "Choose Saved Website (${uiState.websites.size})",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                  Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
                }
                DropdownMenu(
                  expanded = showWebsiteDropdown,
                  onDismissRequest = { showWebsiteDropdown = false },
                ) {
                  uiState.websites.forEach { site ->
                    DropdownMenuItem(
                      text = { Text("${site.name} (${site.url})") },
                      onClick = {
                        selectedWebsiteId = site.id
                        targetUrl = site.url
                        targetName = site.name
                        targetZoneKey = site.expectedZoneKey
                        showWebsiteDropdown = false
                      },
                    )
                  }
                }
              }
            }

            OutlinedTextField(
              value = targetUrl,
              onValueChange = {
                targetUrl = it
                selectedWebsiteId = null
                targetName = ""
                targetZoneKey = ""
              },
              enabled = !automationState.isRunning,
              singleLine = true,
              label = { Text("Website URL to Open *") },
              placeholder = { Text("https://yourwebsite.com") },
              leadingIcon = { Icon(Icons.Filled.Language, contentDescription = null) },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().testTag("auto_url_input"),
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = "Simultaneous Phones",
                style = MaterialTheme.typography.labelLarge,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                listOf(3, 5, 10, 20).forEach { count ->
                  FilterChip(
                    selected = concurrentCount == count,
                    enabled = !automationState.isRunning,
                    onClick = { concurrentCount = count },
                    label = { Text("$count Phones") },
                    modifier = Modifier.testTag("auto_count_chip_$count"),
                  )
                }
              }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = "Traffic Device Mode",
                style = MaterialTheme.typography.labelLarge,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                listOf(
                  Triple(AutomationDeviceMode.ANDROID_ONLY, "Android Only", Icons.Filled.PhoneAndroid to "android"),
                  Triple(AutomationDeviceMode.DESKTOP_ONLY, "Desktop Only", Icons.Filled.Computer to "desktop"),
                  Triple(AutomationDeviceMode.MIXED, "Both (Mix)", Icons.Filled.Autorenew to "mixed"),
                ).forEach { (mode, label, iconAndTag) ->
                  val (icon, tag) = iconAndTag
                  FilterChip(
                    selected = deviceMode == mode,
                    enabled = !automationState.isRunning,
                    onClick = { deviceMode = mode },
                    leadingIcon = {
                      Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                      )
                    },
                    label = { Text(label) },
                    modifier = Modifier.testTag("auto_device_mode_$tag"),
                  )
                }
              }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = "Random Stay Time (then auto-close & open new phone)",
                style = MaterialTheme.typography.labelLarge,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                listOf(
                  Triple(60 to 180, "1–3 Min (Default)", "1_3_min"),
                  Triple(30 to 60, "30s–60s (Quick)", "30_60_sec"),
                  Triple(120 to 300, "2–5 Min (Deep)", "2_5_min"),
                ).forEach { (range, label, tag) ->
                  FilterChip(
                    selected = durationPreset == range,
                    enabled = !automationState.isRunning,
                    onClick = { durationPreset = range },
                    label = { Text(label) },
                    modifier = Modifier.testTag("auto_duration_$tag"),
                  )
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Filled.TouchApp,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.secondary,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                  Text("Random Auto-Scroll", style = MaterialTheme.typography.bodyMedium)
                  Text(
                    text = "Naturally scrolls up/down during each phone session",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              Switch(
                checked = autoScroll,
                enabled = !automationState.isRunning,
                onCheckedChange = { autoScroll = it },
                modifier = Modifier.testTag("auto_scroll_switch"),
              )
            }

            Surface(
              color =
                if (uiState.proxies.isNotEmpty()) {
                  MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                } else {
                  MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
                },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Dns,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text =
                      if (uiState.proxies.isNotEmpty()) {
                        "${uiState.proxies.size} proxies ready • Each running phone gets a different proxy"
                      } else {
                        "No proxies added — running phones will use Direct IP"
                      },
                    style = MaterialTheme.typography.labelMedium,
                  )
                }
                if (uiState.proxies.isEmpty()) {
                  OutlinedButton(
                    onClick = onNavigateToProxies,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                  ) {
                    Text("Add Proxies", style = MaterialTheme.typography.labelSmall)
                  }
                }
              }
            }

            Button(
              onClick = {
                if (automationState.isRunning) {
                  onStopAutomation()
                } else {
                  onStartAutomation(
                    selectedWebsiteId,
                    targetUrl,
                    targetName,
                    targetZoneKey,
                    concurrentCount,
                    durationPreset.first,
                    durationPreset.second,
                    autoScroll,
                    deviceMode,
                  )
                }
              },
              enabled = automationState.isRunning || targetUrl.isNotBlank(),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor =
                    if (automationState.isRunning) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary,
                  contentColor =
                    if (automationState.isRunning) MaterialTheme.colorScheme.onError
                    else MaterialTheme.colorScheme.onPrimary,
                ),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().testTag("automation_start_stop_button"),
            ) {
              Icon(
                imageVector =
                  if (automationState.isRunning) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                contentDescription = null,
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text =
                  if (automationState.isRunning) {
                    "Stop Automation (${automationState.activeSlots.size} Running)"
                  } else {
                    when (deviceMode) {
                      AutomationDeviceMode.ANDROID_ONLY -> "Start $concurrentCount Android Phones"
                      AutomationDeviceMode.DESKTOP_ONLY -> "Start $concurrentCount Desktop Browsers"
                      AutomationDeviceMode.MIXED -> "Start $concurrentCount Mixed (Android + Desktop)"
                    }
                  },
                fontWeight = FontWeight.Bold,
              )
              }
            }
          }
        }

        if (automationState.completedCount > 0) {
          item {
            AutomationStatsRow(automationState = automationState)
          }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
      }
    }
  }
}

@Composable
private fun AutomationStatsRow(automationState: AutomationState) {
  Surface(
    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
    shape = RoundedCornerShape(14.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceAround,
      ) {
        StatPill("Running", "${if (automationState.isRunning) automationState.activeSlots.size else 0}")
        StatPill("Completed", "${automationState.completedCount}")
        StatPill("Total Opened", "${automationState.totalOpenedPhones}")
      }
      if (!automationState.lastCompletedSummary.isNullOrBlank()) {
        Text(
          text = automationState.lastCompletedSummary,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSecondaryContainer,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun StatPill(label: String, value: String) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun AutomationSlotCard(
  slot: AutomationPhoneSlot,
  targetUrl: String,
  expectedZoneKey: String,
  showLiveBrowser: Boolean,
  miniHeight: Dp,
  expandedHeight: Dp,
  isExpanded: Boolean,
  scrollCommands: SharedFlow<AutomationScrollCommand>,
  proxyLoadMutex: Mutex,
  onWatchClick: () -> Unit,
  onReportDomResult: (Long, AdStatus, Int, String) -> Unit,
  onReportPageLoaded: (Long) -> Unit,
  onReportPopunderResult: (Long, String, String) -> Unit,
) {
  val isDesktop = PhonePresets.isDesktopProfile(slot.phone)
  val progress =
    if (slot.totalDurationSec > 0) {
      ((slot.totalDurationSec - slot.remainingSec).toFloat() / slot.totalDurationSec.toFloat())
        .coerceIn(0f, 1f)
    } else {
      0f
    }

  val mainHandler = remember { Handler(Looper.getMainLooper()) }
  val syncNetworkSet = remember { Collections.synchronizedSet(LinkedHashSet<String>()) }
  var webViewRef by remember { mutableStateOf<WebView?>(null) }
  var envScriptHandler by remember { mutableStateOf<ScriptHandler?>(null) }
  var pendingEnvInitJs by remember { mutableStateOf<String?>(null) }
  var isDestroyed by remember { mutableStateOf(false) }
  var rendererCrashed by remember { mutableStateOf(false) }
  var webViewGeneration by remember { mutableIntStateOf(0) }
  var proxyAuthAttempts by remember { mutableIntStateOf(0) }
  val isSmartlinkTarget =
    remember(targetUrl, expectedZoneKey) {
      AdsterraDetector.isAdsterraUrl(targetUrl, expectedZoneKey) ||
        WebNavigationGuard.isPopunderOrAdUrl(targetUrl)
    }
  var reportedInitialLoad by remember(slot.sessionId) { mutableStateOf(false) }
  var activeNavigationSiteUrl by remember(slot.sessionId, targetUrl) { mutableStateOf(targetUrl) }
  var currentLoadedUrl by remember(slot.sessionId, targetUrl) { mutableStateOf(targetUrl) }
  var pageProgress by remember(slot.sessionId) { mutableIntStateOf(0) }
  var isLoading by remember(slot.sessionId) { mutableStateOf(true) }
  var pageError by remember(slot.sessionId) { mutableStateOf<String?>(null) }
  var bypassProxyForLiveView by remember(slot.sessionId) { mutableStateOf(false) }
  var reloadNonce by remember(slot.sessionId) { mutableIntStateOf(0) }
  var automationClickGraceUntilMs by remember(slot.sessionId) { mutableLongStateOf(0L) }
  var awaitingPopunderResult by remember(slot.sessionId) { mutableStateOf(false) }
  val animatedScreenHeight by
    animateDpAsState(
      targetValue = if (isExpanded) expandedHeight else miniHeight,
      label = "slot_webview_height",
    )

  DisposableEffect(Unit) {
    onDispose {
      isDestroyed = true
      runCatching { envScriptHandler?.remove() }
      mainHandler.removeCallbacksAndMessages(null)
    }
  }

  suspend fun startWebViewLoad(wv: WebView, forceDirect: Boolean) {
    if (isDestroyed || rendererCrashed) return
    syncNetworkSet.clear()
    proxyAuthAttempts = 0
    pageError = null
    isLoading = true
    pageProgress = 10
    currentLoadedUrl = targetUrl
    activeNavigationSiteUrl = targetUrl

    val env =
      DeviceEnvironmentProfile.buildForPhone(
        slot.phone,
        if (forceDirect) null else slot.resolvedCountry.ifBlank { slot.proxy?.lastCountry },
      )
    val initJs = DeviceEnvironmentProfile.buildEnvironmentInitJs(env)
    pendingEnvInitJs = initJs
    runCatching { envScriptHandler?.remove() }
    envScriptHandler =
      if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
        runCatching {
          WebViewCompat.addDocumentStartJavaScript(wv, initJs, setOf("*"))
        }.getOrNull()
      } else {
        null
      }
    wv.settings.userAgentString = slot.phone.userAgent
    val headers = mapOf("Accept-Language" to env.acceptLanguage)
    val effectiveProxy = if (forceDirect) null else slot.proxy
    val loadSessionToken = slot.sessionId

    val timeoutRunnable = Runnable {
      if (!isDestroyed &&
        webViewRef === wv &&
        slot.sessionId == loadSessionToken &&
        isLoading &&
        pageProgress <= 15 &&
        pageError == null
      ) {
        isLoading = false
        pageError =
          if (effectiveProxy != null) {
            "Timed out loading via proxy ${effectiveProxy.label}. Proxy may be offline or slow."
          } else {
            "Website took too long to respond. Check connection or tap Retry."
          }
      }
    }
    mainHandler.postDelayed(timeoutRunnable, 25_000L)

    suspendCancellableCoroutine<Unit> { cont ->
      ProxyManager.applyWebViewProxy(effectiveProxy) {
        mainHandler.post {
          if (!isDestroyed && webViewRef === wv) {
            wv.clearCache(false)
            wv.clearFormData()
            wv.clearHistory()
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)
            wv.loadUrl(targetUrl, headers)
          }
          if (cont.isActive) cont.resume(Unit)
        }
      }
    }
  }

  LaunchedEffect(webViewRef, slot.sessionId, targetUrl, showLiveBrowser, bypassProxyForLiveView, reloadNonce) {
    val wv = webViewRef
    if (showLiveBrowser && wv != null && !rendererCrashed && !isDestroyed) {
      if (reloadNonce == 0 && !bypassProxyForLiveView) {
        delay((slot.slotIndex * 220L).coerceAtMost(2_500L))
      }
      if (!isDestroyed && !rendererCrashed && webViewRef === wv) {
        proxyLoadMutex.withLock {
          if (!isDestroyed && !rendererCrashed && webViewRef === wv) {
            startWebViewLoad(wv, forceDirect = bypassProxyForLiveView)
            delay(180L)
          }
        }
      }
    }
  }

  LaunchedEffect(scrollCommands, webViewRef, slot.sessionId) {
    scrollCommands.collect { cmd ->
      val wv = webViewRef ?: return@collect
      if (cmd.sessionId == slot.sessionId && !isDestroyed && !rendererCrashed) {
        runCatching {
          if (cmd.clickSiteLink) {
            wv.evaluateJavascript(
              WebNavigationGuard.buildPopunderTargetFinderJs()
            ) { raw ->
              if (isDestroyed || webViewRef !== wv) return@evaluateJavascript
              val target = WebNavigationGuard.parsePopunderTargetResult(raw)
              if (target == null || target.type == "NO_SAFE_SPOT") {
                onReportPopunderResult(
                  slot.sessionId,
                  target?.description ?: "Skipped non-ad links (no Popunder spot)",
                  "",
                )
                return@evaluateJavascript
              }
              val tapX =
                if (wv.width > 0) (wv.width * target.nx).coerceIn(8f, (wv.width - 8).toFloat())
                else 120f
              val tapY =
                if (wv.height > 0) (wv.height * target.ny).coerceIn(8f, (wv.height - 8).toFloat())
                else 120f
              automationClickGraceUntilMs = System.currentTimeMillis() + 10_000L
              awaitingPopunderResult = true
              onReportPopunderResult(slot.sessionId, "Tapped: ${target.description}", "")

              val downTime = SystemClock.uptimeMillis()
              val downEvent =
                MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, tapX, tapY, 0)
              wv.dispatchTouchEvent(downEvent)
              downEvent.recycle()

              mainHandler.postDelayed(
                {
                  if (!isDestroyed && webViewRef === wv) {
                    val upEvent =
                      MotionEvent.obtain(
                        downTime,
                        SystemClock.uptimeMillis(),
                        MotionEvent.ACTION_UP,
                        tapX,
                        tapY,
                        0,
                      )
                    wv.dispatchTouchEvent(upEvent)
                    upEvent.recycle()
                  }
                },
                45L,
              )

              val capturedSession = slot.sessionId
              mainHandler.postDelayed(
                {
                  if (!isDestroyed && awaitingPopunderResult && slot.sessionId == capturedSession) {
                    awaitingPopunderResult = false
                    onReportPopunderResult(
                      capturedSession,
                      "${target.description} -> No Popunder opened",
                      "",
                    )
                  }
                },
                3_500L,
              )
            }
          } else {
            wv.evaluateJavascript(
              "window.scrollBy({ top: ${cmd.deltaY}, left: 0, behavior: 'smooth' });",
              null,
            )
          }
        }
      }
    }
  }

  Card(
    colors =
      CardDefaults.cardColors(
        containerColor =
          if (isExpanded) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
          else MaterialTheme.colorScheme.surface
      ),
    border =
      BorderStroke(
        if (isExpanded) 1.5.dp else 1.dp,
        if (isExpanded) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
      ),
    shape = RoundedCornerShape(16.dp),
    modifier =
      Modifier.fillMaxWidth()
        .testTag("automation_slot_${slot.slotIndex}")
        .clickable(onClick = onWatchClick),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f),
        ) {
          Surface(
            color =
              if (isExpanded) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.secondaryContainer,
            contentColor =
              if (isExpanded) MaterialTheme.colorScheme.onPrimary
              else MaterialTheme.colorScheme.onSecondaryContainer,
            shape = CircleShape,
            modifier = Modifier.size(32.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Text(
                text = "${slot.slotIndex + 1}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
              )
            }
          }
          Spacer(modifier = Modifier.width(10.dp))
          Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = if (isDesktop) Icons.Filled.Computer else Icons.Filled.PhoneAndroid,
                contentDescription = if (isDesktop) "Desktop browser" else "Mobile browser",
                modifier = Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.secondary,
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = slot.phone.label,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            val tzPart = if (slot.timezoneId.isNotBlank()) " • ${slot.timezoneId}" else ""
            Text(
              text =
                "${slot.phone.osVersion} • ${slot.phone.viewportWidth}×${slot.phone.viewportHeight}$tzPart",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        Spacer(modifier = Modifier.width(6.dp))
        AdStatusBadge(status = slot.adStatus)
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector =
              when {
                slot.proxy == null -> Icons.Filled.Public
                slot.proxy.mode == ProxyMode.ROTATING.name -> Icons.Filled.Autorenew
                else -> Icons.Filled.Lock
              },
            contentDescription = "Slot proxy",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(14.dp),
          )
          Spacer(modifier = Modifier.width(5.dp))
          val proxyLine =
            if (slot.proxy != null) {
              val ipPart =
                if (slot.resolvedIp.isNotBlank()) {
                  val c = if (slot.resolvedCountry.isNotBlank()) " (${slot.resolvedCountry})" else ""
                  " • ${slot.resolvedIp}$c"
                } else {
                  " • ${slot.proxy.host}:${slot.proxy.port}"
                }
              "${slot.proxy.label}$ipPart"
            } else {
              "Direct Network (No Proxy)"
            }
          Text(
            text = proxyLine,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "${formatSec(slot.remainingSec)} / ${formatSec(slot.totalDurationSec)}",
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
        )
      }

      LinearProgressIndicator(
        progress = { progress },
        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "${slot.scrollAction} • ${slot.statusMessage}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        if (slot.willClickSiteLink) {
          Spacer(modifier = Modifier.width(6.dp))
          Surface(
            color =
              if (slot.clickedSitePageUrl.isNotBlank()) MaterialTheme.colorScheme.secondaryContainer
              else MaterialTheme.colorScheme.surfaceVariant,
            shape = CircleShape,
          ) {
            Text(
              text = if (slot.clickedSitePageUrl.isNotBlank()) "Popunder Opened" else "Popunder Test",
              style = MaterialTheme.typography.labelSmall,
              color =
                if (slot.clickedSitePageUrl.isNotBlank()) {
                  MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                  MaterialTheme.colorScheme.onSurfaceVariant
                },
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
          }
        }
        Icon(
          imageVector =
            if (isExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
          contentDescription = if (isExpanded) "Expanded screen" else "Expand screen",
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(start = 4.dp).size(18.dp),
        )
      }

      if (showLiveBrowser) {
        if (slot.proxy != null &&
          slot.proxy.protocol == ProxyProtocol.SOCKS5.name &&
          slot.proxy.username.isNotBlank() &&
          !bypassProxyForLiveView
        ) {
          Surface(
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = "SOCKS5 auth proxies don't load in WebView. Tap Load Direct.",
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.weight(1f),
              )
              OutlinedButton(
                onClick = { bypassProxyForLiveView = true },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
              ) {
                Text("Load Direct", style = MaterialTheme.typography.labelSmall)
              }
            }
          }
        }

        Column(modifier = Modifier.fillMaxWidth()) {
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            shape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Filled.Public,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(13.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = currentLoadedUrl,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              IconButton(onClick = { reloadNonce++ }) {
                Icon(
                  imageVector = Icons.Filled.Refresh,
                  contentDescription = "Reload mini screen",
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          }

          Box(modifier = Modifier.fillMaxWidth().height(2.5.dp)) {
            if (isLoading) {
              LinearProgressIndicator(
                progress = { (pageProgress / 100f).coerceIn(0.08f, 1f) },
                modifier = Modifier.fillMaxSize(),
              )
            }
          }

          Box(
            modifier =
              Modifier.fillMaxWidth()
                .height(animatedScreenHeight)
                .clip(RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp))
                .border(
                  1.dp,
                  MaterialTheme.colorScheme.outlineVariant,
                  RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp),
                )
                .background(MaterialTheme.colorScheme.surface),
          ) {
            if (rendererCrashed) {
              Column(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
              ) {
                Text(
                  "Mini screen paused — tap to resume",
                  style = MaterialTheme.typography.bodySmall,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                  onClick = {
                    rendererCrashed = false
                    webViewGeneration++
                  },
                ) {
                  Text("Resume View")
                }
              }
            } else {
              key(slot.sessionId, webViewGeneration) {
                AndroidView(
                  factory = { ctx ->
                    isDestroyed = false
                    WebView(ctx).apply {
                      setBackgroundColor(android.graphics.Color.WHITE)
                      isNestedScrollingEnabled = false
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

                      webViewClient =
                        object : WebViewClient() {
                          override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?,
                          ): Boolean {
                            if (request?.isForMainFrame != true) return false
                            val navUrl = request.url?.toString().orEmpty()
                            val now = System.currentTimeMillis()
                            val hasUserClick = request.hasGesture()
                            val inClickWindow = now <= automationClickGraceUntilMs
                            val isHttpRedirect =
                              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) request.isRedirect
                              else false
                            val hasRendered = reportedInitialLoad || pageProgress >= 45

                            if (!isSmartlinkTarget &&
                              awaitingPopunderResult &&
                              inClickWindow &&
                              navUrl.startsWith("http", ignoreCase = true) &&
                              !WebNavigationGuard.isSameSite(navUrl, targetUrl)
                            ) {
                              awaitingPopunderResult = false
                              val shortUrl =
                                navUrl.removePrefix("https://").removePrefix("http://").take(34)
                              onReportPopunderResult(
                                slot.sessionId,
                                "Popunder opened: $shortUrl",
                                navUrl,
                              )
                              return true
                            }

                            val blocked =
                              WebNavigationGuard.shouldBlockMainFrameNavigation(
                                targetUrl = navUrl,
                                siteUrl = activeNavigationSiteUrl,
                                stayOnSite = false,
                                hasUserGesture = hasUserClick,
                                withinUserNavigationWindow = inClickWindow,
                                expectedZoneKey = expectedZoneKey,
                                allowAdRedirectsOnLoad = isSmartlinkTarget,
                                isRedirect = isHttpRedirect,
                                hasRenderedMainPage = hasRendered,
                              )
                            if (!blocked && navUrl.startsWith("http", ignoreCase = true)) {
                              if (hasUserClick) {
                                automationClickGraceUntilMs = now + 10_000L
                              }
                              activeNavigationSiteUrl = navUrl
                              if ((hasUserClick || inClickWindow) && awaitingPopunderResult) {
                                awaitingPopunderResult = false
                                val shortUrl =
                                  navUrl.removePrefix("https://").removePrefix("http://").take(34)
                                val isAdRedirect =
                                  AdsterraDetector.isAdsterraUrl(navUrl, expectedZoneKey) ||
                                    WebNavigationGuard.isPopunderOrAdUrl(navUrl) ||
                                    !WebNavigationGuard.isSameSite(navUrl, targetUrl)
                                val label =
                                  if (isAdRedirect) "Popunder opened: $shortUrl"
                                  else "Other link opened: $shortUrl"
                                onReportPopunderResult(slot.sessionId, label, navUrl)
                              }
                            }
                            return blocked
                          }

                          override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            super.onPageStarted(view, url, favicon)
                            if (!url.isNullOrBlank()) {
                              currentLoadedUrl = url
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
                              syncNetworkSet.add(reqUrl)
                            }
                            return super.shouldInterceptRequest(view, request)
                          }

                          override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            isLoading = false
                            pageProgress = 100
                            if (!url.isNullOrBlank()) {
                              currentLoadedUrl = url
                            }
                            CookieManager.getInstance().flush()
                            val activeSessionId = slot.sessionId
                            if (!reportedInitialLoad &&
                              !url.isNullOrBlank() &&
                              url.startsWith("http", ignoreCase = true)
                            ) {
                              reportedInitialLoad = true
                              onReportPageLoaded(activeSessionId)
                            }
                            mainHandler.postDelayed(
                              {
                                if (isDestroyed || rendererCrashed) return@postDelayed
                                val js = AdsterraDetector.buildDomInspectionJs(expectedZoneKey)
                                runCatching {
                                  view?.evaluateJavascript(js) { raw ->
                                    val parsed = AdsterraDetector.parseDomInspectionResult(raw)
                                    val hasRendered =
                                      (parsed?.visibleAdIframes ?: 0) > 0 ||
                                        (parsed?.renderedNativeCount ?: 0) > 0
                                    val hasScripts =
                                      (parsed?.scriptUrls?.isNotEmpty() == true) ||
                                        syncNetworkSet.isNotEmpty()
                                    val status =
                                      when {
                                        hasRendered -> AdStatus.LIVE
                                        hasScripts -> AdStatus.PARTIAL
                                        else -> AdStatus.NOT_FOUND
                                      }
                                    val hits =
                                      (parsed?.scriptUrls?.size ?: 0) +
                                        (parsed?.atOptionKeys?.size ?: 0) +
                                        syncNetworkSet.size
                                    val msg =
                                      when (status) {
                                        AdStatus.LIVE ->
                                          "WebView live: ${parsed?.visibleAdIframes ?: 0} frames, ${syncNetworkSet.size} requests"
                                        AdStatus.PARTIAL ->
                                          "Scripts active (${syncNetworkSet.size} hits)"
                                        else -> "Website loaded (No Adsterra tags)"
                                      }
                                    onReportDomResult(activeSessionId, status, hits, msg)
                                  }
                                }
                              },
                              2500L,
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
                            val proxy = if (bypassProxyForLiveView) null else slot.proxy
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
                            mainHandler.post { runCatching { view?.destroy() } }
                            isLoading = false
                            rendererCrashed = true
                            return true
                          }
                        }

                      webChromeClient =
                        object : WebChromeClient() {
                          override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            pageProgress = newProgress
                            if (newProgress >= 100) {
                              isLoading = false
                            }
                          }

                          override fun onCreateWindow(
                            view: WebView?,
                            isDialog: Boolean,
                            isUserGesture: Boolean,
                            resultMsg: Message?,
                          ): Boolean {
                            val now = System.currentTimeMillis()
                            val allowed =
                              isSmartlinkTarget || isUserGesture || now <= automationClickGraceUntilMs
                            if (!allowed || view == null || resultMsg == null) {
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
                                        return false
                                      }
                                      popupHandled = true
                                      if (candidate.startsWith("http", ignoreCase = true)) {
                                        mainHandler.post {
                                          if (!isDestroyed && webViewRef === view) {
                                            if (awaitingPopunderResult) {
                                              awaitingPopunderResult = false
                                              val shortUrl =
                                                candidate
                                                  .removePrefix("https://")
                                                  .removePrefix("http://")
                                                  .take(34)
                                              onReportPopunderResult(
                                                slot.sessionId,
                                                "Popunder opened: $shortUrl",
                                                candidate,
                                              )
                                            }
                                            if (isSmartlinkTarget || isUserGesture) {
                                              automationClickGraceUntilMs =
                                                System.currentTimeMillis() + 10_000L
                                              activeNavigationSiteUrl = candidate
                                              view.loadUrl(candidate)
                                            }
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
                        }
                      webViewRef = this
                    }
                  },
                  onRelease = { view ->
                    if (webViewRef === view) webViewRef = null
                    (view.parent as? ViewGroup)?.removeView(view)
                    runCatching {
                      view.stopLoading()
                      view.webChromeClient = null
                      view.destroy()
                    }
                  },
                  modifier =
                    Modifier.fillMaxSize()
                      .testTag("automation_slot_webview_${slot.slotIndex}"),
                )
              }

              if (isLoading && pageError == null && pageProgress < 25) {
                Surface(
                  color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                  shape = RoundedCornerShape(12.dp),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                  modifier = Modifier.align(Alignment.Center).padding(12.dp),
                ) {
                  Text(
                    text =
                      buildString {
                        append("Loading (${pageProgress}%)")
                        if (slot.proxy != null && !bypassProxyForLiveView) {
                          append(" via ${slot.proxy.label}")
                        }
                        append("…")
                      },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  )
                }
              }

              if (pageError != null) {
                Surface(
                  color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                  modifier = Modifier.fillMaxSize(),
                ) {
                  Column(
                    modifier = Modifier.fillMaxSize().padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                  ) {
                    Icon(
                      imageVector = Icons.Filled.ErrorOutline,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.error,
                      modifier = Modifier.size(26.dp),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                      text = pageError ?: "Failed to load website",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.error,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      Button(
                        onClick = { reloadNonce++ },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                      ) {
                        Text("Retry", style = MaterialTheme.typography.labelSmall)
                      }
                      if (slot.proxy != null && !bypassProxyForLiveView) {
                        OutlinedButton(
                          onClick = { bypassProxyForLiveView = true },
                          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                          Text("Load Direct", style = MaterialTheme.typography.labelSmall)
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
    }
  }
}

private fun formatSec(totalSec: Int): String {
  val s = totalSec.coerceAtLeast(0)
  val m = s / 60
  val rem = s % 60
  return "%02d:%02d".format(m, rem)
}
