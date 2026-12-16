package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.detector.AdScanResult
import com.example.data.local.PhoneProfileEntity
import com.example.data.local.WebsiteEntity
import com.example.data.model.AdFormat
import com.example.data.model.AdStatus
import com.example.ui.MainUiState
import com.example.ui.components.ActivePhoneStrip
import com.example.ui.components.ActiveProxyStrip
import com.example.ui.components.AdStatusBadge
import com.example.ui.components.SafetyGuideDialog
import com.example.ui.components.formatTimestamp
import com.example.ui.components.statusColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebsitesScreen(
  uiState: MainUiState,
  onAddWebsite: (name: String, url: String, formats: String, zoneKey: String, scanNow: Boolean) -> Unit,
  onQuickScanWebsite: (WebsiteEntity) -> Unit,
  onOpenLiveInspector: (websiteId: Long?, url: String) -> Unit,
  onOpenAutomationForSite: (WebsiteEntity) -> Unit,
  onQuickScanRawUrl: (String) -> Unit,
  onDismissQuickBanner: () -> Unit,
  onDeleteWebsite: (Long) -> Unit,
  onSwitchPhoneTab: () -> Unit,
  onSwitchProxyTab: () -> Unit,
  onRandomizePhone: () -> Unit = {},
  onRandomizeProxy: () -> Unit = {},
  onRefreshDeviceAndProxy: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  var showAddSheet by remember { mutableStateOf(false) }
  var showSafetyDialog by remember { mutableStateOf(false) }
  var quickUrl by remember { mutableStateOf("") }
  var isPullRefreshing by remember { mutableStateOf(false) }
  val coroutineScope = rememberCoroutineScope()

  Scaffold(
    modifier = modifier.fillMaxSize(),
    floatingActionButton = {
      FloatingActionButton(
        onClick = { showAddSheet = true },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.testTag("add_website_fab"),
      ) {
        Icon(imageVector = Icons.Filled.Add, contentDescription = stringResource(R.string.action_add_website))
      }
    },
  ) { innerPadding ->
    PullToRefreshBox(
      isRefreshing = isPullRefreshing,
      onRefresh = {
        isPullRefreshing = true
        onRefreshDeviceAndProxy()
        coroutineScope.launch {
          delay(450L)
          isPullRefreshing = false
        }
      },
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
      ) {
        item {
          HeroHeaderCard(
            websites = uiState.websites,
            phoneCount = uiState.phoneProfiles.size,
            onSafetyClick = { showSafetyDialog = true },
          )
        }

        item {
          ActivePhoneStrip(
            activePhone = uiState.activePhone,
            effectiveProxy = uiState.effectiveActiveProxy,
            totalPhones = uiState.phoneProfiles.size,
            onSwitchClick = onSwitchPhoneTab,
            onRandomizeClick = onRandomizePhone,
          )
        }

        item {
          ActiveProxyStrip(
            activeProxy = uiState.activeProxy,
            totalProxies = uiState.proxies.size,
            autoRotatePool = uiState.autoRotatePool,
            onSwitchClick = onSwitchProxyTab,
            onRandomizeClick = onRandomizeProxy,
          )
        }

        item {
          QuickUrlInspectorCard(
            quickUrl = quickUrl,
            isScanning = uiState.isQuickCheckingUrl,
            onUrlChange = { quickUrl = it },
            onQuickScan = { onQuickScanRawUrl(quickUrl) },
            onOpenLive = {
              if (quickUrl.isNotBlank()) {
                onOpenLiveInspector(null, quickUrl)
              }
            },
          )
        }

        if (uiState.quickCheckBanner != null) {
          item {
            QuickCheckResultBanner(
              result = uiState.quickCheckBanner,
              onOpenLive = {
                if (quickUrl.isNotBlank()) {
                  onOpenLiveInspector(null, quickUrl)
                }
              },
              onDismiss = onDismissQuickBanner,
            )
          }
        }

        if (uiState.websites.isEmpty()) {
          item {
            EmptyWebsitesCard(onAddClick = { showAddSheet = true })
          }
        } else {
          item {
            Row(
              modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Saved Websites (${uiState.websites.size})",
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                text = "${uiState.websites.count { it.lastStatus == AdStatus.LIVE.name }} Live",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }

          items(items = uiState.websites, key = { it.id }) { site ->
            WebsiteItemCard(
              website = site,
              isScanning = site.id in uiState.scanningWebsiteIds,
              activePhone = uiState.activePhone,
              onQuickScan = { onQuickScanWebsite(site) },
              onOpenLive = { onOpenLiveInspector(site.id, site.url) },
              onOpenAutomation = { onOpenAutomationForSite(site) },
              onDelete = { onDeleteWebsite(site.id) },
            )
          }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
      }
    }
  }

  if (showAddSheet) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { showAddSheet = false },
      sheetState = sheetState,
    ) {
      AddWebsiteSheetContent(
        onDismiss = { showAddSheet = false },
        onSave = { name, url, formats, zoneKey, scanNow ->
          onAddWebsite(name, url, formats, zoneKey, scanNow)
          showAddSheet = false
        },
      )
    }
  }

  if (showSafetyDialog) {
    SafetyGuideDialog(onDismiss = { showSafetyDialog = false })
  }
}

@Composable
private fun HeroHeaderCard(
  websites: List<WebsiteEntity>,
  phoneCount: Int,
  onSafetyClick: () -> Unit,
) {
  val liveCount = websites.count { it.lastStatus == AdStatus.LIVE.name }
  Box(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(22.dp))
        .background(MaterialTheme.colorScheme.surface),
  ) {
    Image(
      painter = painterResource(id = R.drawable.img_inspector_hero_1797230623560),
      contentDescription = "AdPulse monitor banner",
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxWidth().height(152.dp),
    )
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(152.dp)
          .background(
            Brush.verticalGradient(
              colors =
                listOf(
                  Color.Black.copy(alpha = 0.25f),
                  Color.Black.copy(alpha = 0.85f),
                )
            )
          )
    )
    Column(
      modifier = Modifier.fillMaxWidth().height(152.dp).padding(16.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          color = Color.Black.copy(alpha = 0.55f),
          contentColor = Color.White,
          shape = RoundedCornerShape(50),
        ) {
          Text(
            text = "ADSTERRA TAG LAB",
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
        IconButton(
          onClick = onSafetyClick,
          modifier = Modifier.testTag("safety_guide_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Security,
            contentDescription = "Safe testing guide",
            tint = Color.White,
          )
        }
      }

      Column {
        Text(
          text = stringResource(R.string.hero_title),
          style = MaterialTheme.typography.headlineSmall,
          color = Color.White,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
          Text(
            text = "${websites.size} Sites",
            style = MaterialTheme.typography.labelLarge,
            color = Color.White.copy(alpha = 0.9f),
          )
          Text(
            text = "$liveCount Ads Live",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = "$phoneCount Phones",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.secondary,
          )
        }
      }
    }
  }
}

@Composable
private fun QuickUrlInspectorCard(
  quickUrl: String,
  isScanning: Boolean,
  onUrlChange: (String) -> Unit,
  onQuickScan: () -> Unit,
  onOpenLive: () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    shape = RoundedCornerShape(18.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = "Instant Website Check",
        style = MaterialTheme.typography.titleSmall,
      )
      OutlinedTextField(
        value = quickUrl,
        onValueChange = onUrlChange,
        singleLine = true,
        placeholder = { Text(stringResource(R.string.quick_check_placeholder)) },
        leadingIcon = { Icon(Icons.Filled.Language, contentDescription = null) },
        keyboardOptions =
          KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { onOpenLive() }),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("quick_url_input"),
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = onQuickScan,
          enabled = quickUrl.isNotBlank() && !isScanning,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f).testTag("quick_scan_button"),
        ) {
          if (isScanning) {
            CircularProgressIndicator(
              strokeWidth = 2.dp,
              modifier = Modifier.size(16.dp),
            )
          } else {
            Icon(Icons.Filled.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
          }
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.action_quick_scan))
        }

        Button(
          onClick = onOpenLive,
          enabled = quickUrl.isNotBlank(),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f).testTag("quick_open_live_button"),
        ) {
          Icon(
            Icons.Filled.OpenInBrowser,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.action_check_live))
        }
      }
    }
  }
}

@Composable
private fun QuickCheckResultBanner(
  result: AdScanResult,
  onOpenLive: () -> Unit,
  onDismiss: () -> Unit,
) {
  val (bg, fg) = statusColors(result.status)
  Surface(
    color = bg.copy(alpha = 0.7f),
    contentColor = fg,
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(1.dp, fg.copy(alpha = 0.35f)),
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        AdStatusBadge(status = result.status)
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = "${result.loadTimeMs}ms",
            style = MaterialTheme.typography.labelMedium,
          )
          IconButton(onClick = onDismiss) {
            Icon(Icons.Filled.Close, contentDescription = "Dismiss quick result")
          }
        }
      }
      Text(
        text = result.summary,
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(top = 4.dp),
      )
      Text(
        text = result.details,
        style = MaterialTheme.typography.labelSmall,
        maxLines = 6,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 6.dp),
      )
      if (result.status == AdStatus.NOT_FOUND) {
        TextButton(onClick = onOpenLive, modifier = Modifier.padding(top = 4.dp)) {
          Text("Open in Live WebView to check JS-injected ads")
        }
      }
    }
  }
}

@Composable
private fun WebsiteItemCard(
  website: WebsiteEntity,
  isScanning: Boolean,
  activePhone: PhoneProfileEntity?,
  onQuickScan: () -> Unit,
  onOpenLive: () -> Unit,
  onOpenAutomation: () -> Unit,
  onDelete: () -> Unit,
) {
  val status = AdStatus.fromName(website.lastStatus)
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
    shape = RoundedCornerShape(18.dp),
    modifier = Modifier.fillMaxWidth().testTag("website_card_${website.id}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = website.name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = website.url,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        AdStatusBadge(status = status)
      }

      Text(
        text = website.lastSummary,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text =
            buildString {
              append("Formats: ${website.expectedFormats}")
              if (website.expectedZoneKey.isNotBlank()) {
                append(" • Key: ${website.expectedZoneKey.take(8)}…")
              }
            },
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.secondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Text(
          text = formatTimestamp(website.lastCheckedAt),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedButton(
          onClick = onQuickScan,
          enabled = !isScanning && activePhone != null,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f).testTag("scan_site_${website.id}"),
        ) {
          if (isScanning) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
          } else {
            Icon(Icons.Filled.Radar, contentDescription = null, modifier = Modifier.size(17.dp))
          }
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.action_quick_scan), maxLines = 1)
        }

        Button(
          onClick = onOpenLive,
          enabled = activePhone != null,
          shape = RoundedCornerShape(12.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
          modifier = Modifier.weight(1f).testTag("open_live_site_${website.id}"),
        ) {
          Icon(
            Icons.Filled.OpenInBrowser,
            contentDescription = null,
            modifier = Modifier.size(17.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.action_check_live), maxLines = 1)
        }

        IconButton(
          onClick = onOpenAutomation,
          modifier = Modifier.testTag("auto_site_${website.id}"),
        ) {
          Icon(
            imageVector = Icons.Filled.PlayCircle,
            contentDescription = "Run multi-phone automation",
            tint = MaterialTheme.colorScheme.secondary,
          )
        }

        IconButton(
          onClick = onDelete,
          modifier = Modifier.testTag("delete_site_${website.id}"),
        ) {
          Icon(
            imageVector = Icons.Filled.DeleteOutline,
            contentDescription = "Delete website",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun EmptyWebsitesCard(onAddClick: () -> Unit) {
  Card(
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
      ),
    shape = RoundedCornerShape(20.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.Language,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(44.dp),
      )
      Text(
        text = stringResource(R.string.empty_websites_title),
        style = MaterialTheme.typography.titleMedium,
      )
      Text(
        text = stringResource(R.string.empty_websites_subtitle),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Button(
        onClick = onAddClick,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.testTag("empty_add_website_button"),
      ) {
        Icon(Icons.Filled.Add, contentDescription = null)
        Spacer(modifier = Modifier.width(6.dp))
        Text(stringResource(R.string.action_add_website))
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddWebsiteSheetContent(
  onDismiss: () -> Unit,
  onSave: (name: String, url: String, formats: String, zoneKey: String, scanNow: Boolean) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var url by remember { mutableStateOf("") }
  var zoneKey by remember { mutableStateOf("") }
  val selectedFormats = remember { mutableStateListOf(AdFormat.BANNER, AdFormat.NATIVE) }
  var scanNow by remember { mutableStateOf(true) }

  Column(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      text = "Add Website to Monitor",
      style = MaterialTheme.typography.headlineSmall,
    )
    OutlinedTextField(
      value = url,
      onValueChange = { url = it },
      label = { Text("Website URL *") },
      placeholder = { Text("https://yourwebsite.com") },
      singleLine = true,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
      modifier = Modifier.fillMaxWidth().testTag("sheet_site_url_input"),
    )
    OutlinedTextField(
      value = name,
      onValueChange = { name = it },
      label = { Text("Site Label (optional)") },
      placeholder = { Text("e.g. My News Blog") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth().testTag("sheet_site_name_input"),
    )
    OutlinedTextField(
      value = zoneKey,
      onValueChange = { zoneKey = it },
      label = { Text("Adsterra Placement / Zone Key (optional)") },
      placeholder = { Text("e.g. 9f2a4c... from atOptions or invoke.js") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth().testTag("sheet_site_zone_input"),
    )

    Text(
      text = "Expected Ad Formats",
      style = MaterialTheme.typography.labelLarge,
    )
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      AdFormat.entries.forEach { format ->
        val selected = format in selectedFormats
        FilterChip(
          selected = selected,
          onClick = {
            if (selected) selectedFormats.remove(format) else selectedFormats.add(format)
          },
          label = { Text(format.label) },
        )
      }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
      Checkbox(checked = scanNow, onCheckedChange = { scanNow = it })
      Text(
        text = "Run Quick Scan immediately after saving",
        style = MaterialTheme.typography.bodyMedium,
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
        Text("Cancel")
      }
      Button(
        onClick = {
          onSave(
            name,
            url,
            selectedFormats.joinToString(", ") { it.label },
            zoneKey,
            scanNow,
          )
        },
        enabled = url.isNotBlank(),
        modifier = Modifier.weight(1f).testTag("sheet_save_website_button"),
      ) {
        Text("Save Website", fontWeight = FontWeight.Bold)
      }
    }
  }
}
