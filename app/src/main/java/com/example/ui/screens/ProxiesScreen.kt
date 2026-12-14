package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.detector.ParsedProxy
import com.example.data.detector.ProxyManager
import com.example.data.local.ProxyEntity
import com.example.data.model.ProxyMode
import com.example.data.model.ProxyProtocol
import com.example.ui.MainUiState
import com.example.ui.components.formatTimestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ProxySectionFilter(val label: String) {
  ALL("All"),
  ROTATING("Rotating"),
  STICKY("Sticky"),
  USED("Used"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProxiesScreen(
  uiState: MainUiState,
  onAddProxy: (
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
  ) -> Unit,
  onAddBulkProxies: (
    parsedList: List<ParsedProxy>,
    mode: ProxyMode,
    labelPrefix: String,
    stickyDuration: String,
  ) -> Unit,
  onSetActiveProxy: (Long?) -> Unit,
  onToggleAutoRotatePool: () -> Unit,
  onRotateNextNow: () -> Unit,
  onTestProxy: (ProxyEntity) -> Unit,
  onDeleteProxy: (ProxyEntity) -> Unit,
  modifier: Modifier = Modifier,
) {
  var sectionFilter by remember { mutableStateOf(ProxySectionFilter.ALL) }
  var addSheetMode by remember { mutableStateOf<ProxyMode?>(null) }
  var bulkSheetMode by remember { mutableStateOf<ProxyMode?>(null) }

  val rotatingProxies =
    remember(uiState.proxies) { uiState.proxies.filter { it.mode == ProxyMode.ROTATING.name } }
  val stickyProxies =
    remember(uiState.proxies) {
      uiState.proxies.filter { it.mode == ProxyMode.STICKY.name && !it.isUsed }
    }
  val usedStickyProxies =
    remember(uiState.proxies) {
      uiState.proxies.filter { it.mode == ProxyMode.STICKY.name && it.isUsed }
    }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    floatingActionButton = {
      FloatingActionButton(
        onClick = {
          addSheetMode =
            if (sectionFilter == ProxySectionFilter.STICKY) ProxyMode.STICKY
            else ProxyMode.ROTATING
        },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.testTag("add_proxy_fab"),
      ) {
        Icon(Icons.Filled.Add, contentDescription = "Add Proxy")
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
      ) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Proxy Setup",
                style = MaterialTheme.typography.headlineSmall,
              )
              Text(
                text = "Route Quick Scans & Live WebView checks through Rotating or Sticky proxies",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
              onClick = {
                bulkSheetMode =
                  if (sectionFilter == ProxySectionFilter.ROTATING) ProxyMode.ROTATING
                  else ProxyMode.STICKY
              },
              shape = RoundedCornerShape(12.dp),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
              modifier = Modifier.testTag("bulk_ip_upload_button"),
            ) {
              Icon(
                Icons.Filled.UploadFile,
                contentDescription = "Bulk IP Upload",
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text("Bulk IP", fontWeight = FontWeight.SemiBold)
            }
          }
        }

        item {
          ActiveProxySpotlightCard(
            activeProxy = uiState.activeProxy,
            isTesting = uiState.activeProxy?.id in uiState.testingProxyIds,
            onTestActive = { uiState.activeProxy?.let(onTestProxy) },
            onTurnOff = { onSetActiveProxy(null) },
          )
        }

        item {
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            ProxySectionFilter.entries.forEachIndexed { index, option ->
              SegmentedButton(
                selected = sectionFilter == option,
                onClick = { sectionFilter = option },
                shape = SegmentedButtonDefaults.itemShape(
                  index = index,
                  count = ProxySectionFilter.entries.size,
                ),
                modifier = Modifier.testTag("proxy_filter_${option.name.lowercase()}"),
              ) {
                Text(option.label)
              }
            }
          }
        }

        if (sectionFilter == ProxySectionFilter.ALL ||
          sectionFilter == ProxySectionFilter.ROTATING
        ) {
          item {
            RotatingSectionHeader(
              count = rotatingProxies.size,
              autoRotatePool = uiState.autoRotatePool,
              onToggleAutoRotate = onToggleAutoRotatePool,
              onRotateNext = onRotateNextNow,
              onAddRotating = { addSheetMode = ProxyMode.ROTATING },
              onBulkRotating = { bulkSheetMode = ProxyMode.ROTATING },
            )
          }

          if (rotatingProxies.isEmpty()) {
            item {
              EmptyProxySectionCard(
                title = "No Rotating Proxies Added",
                subtitle =
                  "Add a rotating gateway (e.g. gate.provider.com:7000) or bulk upload multiple rotating IPs.",
                buttonLabel = "Add Rotating Proxy",
                isRotating = true,
                onAddClick = { addSheetMode = ProxyMode.ROTATING },
                onBulkClick = { bulkSheetMode = ProxyMode.ROTATING },
              )
            }
          } else {
            items(items = rotatingProxies, key = { it.id }) { proxy ->
              ProxyItemCard(
                proxy = proxy,
                isTesting = proxy.id in uiState.testingProxyIds,
                onUse = { onSetActiveProxy(proxy.id) },
                onDisable = { onSetActiveProxy(null) },
                onTest = { onTestProxy(proxy) },
                onDelete = { onDeleteProxy(proxy) },
              )
            }
          }
        }

        if (sectionFilter == ProxySectionFilter.ALL ||
          sectionFilter == ProxySectionFilter.STICKY
        ) {
          item {
            StickySectionHeader(
              count = stickyProxies.size,
              onAddSticky = { addSheetMode = ProxyMode.STICKY },
              onBulkSticky = { bulkSheetMode = ProxyMode.STICKY },
            )
          }

          if (stickyProxies.isEmpty()) {
            item {
              EmptyProxySectionCard(
                title = "No Available Sticky Proxies",
                subtitle =
                  "Add or bulk upload sticky IPs (10m / 30m / Static IP). Once any phone picks a sticky proxy, it automatically moves to Used.",
                buttonLabel = "Add Sticky Proxy",
                isRotating = false,
                onAddClick = { addSheetMode = ProxyMode.STICKY },
                onBulkClick = { bulkSheetMode = ProxyMode.STICKY },
              )
            }
          } else {
            items(items = stickyProxies, key = { it.id }) { proxy ->
              ProxyItemCard(
                proxy = proxy,
                isTesting = proxy.id in uiState.testingProxyIds,
                onUse = { onSetActiveProxy(proxy.id) },
                onDisable = { onSetActiveProxy(null) },
                onTest = { onTestProxy(proxy) },
                onDelete = { onDeleteProxy(proxy) },
              )
            }
          }
        }

        if (sectionFilter == ProxySectionFilter.ALL ||
          sectionFilter == ProxySectionFilter.USED
        ) {
          item {
            UsedStickySectionHeader(count = usedStickyProxies.size)
          }

          if (usedStickyProxies.isEmpty()) {
            item {
              EmptyProxySectionCard(
                title = "No Used Sticky Proxies Yet",
                subtitle =
                  "Sticky proxies picked by a phone automatically appear here and stay locked from reuse.",
                buttonLabel = "Add Sticky Proxy",
                isRotating = false,
                onAddClick = { addSheetMode = ProxyMode.STICKY },
                onBulkClick = { bulkSheetMode = ProxyMode.STICKY },
              )
            }
          } else {
            items(items = usedStickyProxies, key = { "used_${it.id}" }) { proxy ->
              ProxyItemCard(
                proxy = proxy,
                isTesting = proxy.id in uiState.testingProxyIds,
                onUse = { onSetActiveProxy(proxy.id) },
                onDisable = { onSetActiveProxy(null) },
                onTest = { onTestProxy(proxy) },
                onDelete = { onDeleteProxy(proxy) },
              )
            }
          }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
      }
    }
  }

  if (addSheetMode != null) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { addSheetMode = null },
      sheetState = sheetState,
    ) {
      AddProxySheetContent(
        initialMode = addSheetMode!!,
        onDismiss = { addSheetMode = null },
        onSave = { label, mode, proto, host, port, user, pass, duration, session, activate ->
          onAddProxy(label, mode, proto, host, port, user, pass, duration, session, activate)
          addSheetMode = null
        },
      )
    }
  }

  if (bulkSheetMode != null) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { bulkSheetMode = null },
      sheetState = sheetState,
    ) {
      BulkUploadProxiesSheetContent(
        initialMode = bulkSheetMode!!,
        onDismiss = { bulkSheetMode = null },
        onUpload = { parsedList, mode, labelPrefix, duration ->
          onAddBulkProxies(parsedList, mode, labelPrefix, duration)
          bulkSheetMode = null
        },
      )
    }
  }
}

@Composable
private fun ActiveProxySpotlightCard(
  activeProxy: ProxyEntity?,
  isTesting: Boolean,
  onTestActive: () -> Unit,
  onTurnOff: () -> Unit,
) {
  val isDirect = activeProxy == null
  val containerColor =
    if (isDirect) {
      MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    } else {
      MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    }
  val borderColor =
    if (isDirect) {
      MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    } else {
      MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
    }

  Card(
    colors = CardDefaults.cardColors(containerColor = containerColor),
    border = BorderStroke(1.2.dp, borderColor),
    shape = RoundedCornerShape(18.dp),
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
          modifier = Modifier.weight(1f),
        ) {
          Surface(
            color =
              if (isDirect) MaterialTheme.colorScheme.surface
              else MaterialTheme.colorScheme.primary,
            contentColor =
              if (isDirect) MaterialTheme.colorScheme.onSurface
              else MaterialTheme.colorScheme.onPrimary,
            shape = CircleShape,
            modifier = Modifier.size(38.dp),
          ) {
            Icon(
              imageVector =
                when {
                  isDirect -> Icons.Filled.Public
                  activeProxy?.mode == ProxyMode.ROTATING.name -> Icons.Filled.Autorenew
                  else -> Icons.Filled.Lock
                },
              contentDescription = null,
              modifier = Modifier.padding(8.dp),
            )
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column {
            Text(
              text =
                if (isDirect) {
                  "Direct Connection (No Proxy)"
                } else {
                  "${ProxyMode.fromName(activeProxy!!.mode).label}: ${activeProxy.label}"
                },
              style = MaterialTheme.typography.titleMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text =
                if (isDirect) {
                  "Using device / network default IP. Select a Rotating or Sticky proxy below."
                } else {
                  "${activeProxy!!.protocol} • ${activeProxy.host}:${activeProxy.port}" +
                    if (activeProxy.lastVerifiedIp.isNotBlank()) {
                      " • IP ${activeProxy.lastVerifiedIp}"
                    } else ""
                },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      if (!isDirect) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = onTestActive,
            enabled = !isTesting,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f).testTag("test_active_proxy_button"),
          ) {
            if (isTesting) {
              CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
            } else {
              Icon(
                Icons.Filled.NetworkCheck,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text("Test IP")
          }
          Button(
            onClick = onTurnOff,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f).testTag("disable_proxy_button"),
          ) {
            Icon(
              Icons.Filled.PowerSettingsNew,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Use Direct")
          }
        }
      }
    }
  }
}

@Composable
private fun RotatingSectionHeader(
  count: Int,
  autoRotatePool: Boolean,
  onToggleAutoRotate: () -> Unit,
  onRotateNext: () -> Unit,
  onAddRotating: () -> Unit,
  onBulkRotating: () -> Unit,
) {
  Card(
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
      ),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
    shape = RoundedCornerShape(16.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            Icons.Filled.Autorenew,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
          )
          Column {
            Text(
              text = "Rotating Proxies ($count)",
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = "Fresh IP per request or auto-cycle pool",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          OutlinedButton(
            onClick = onBulkRotating,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier.testTag("bulk_rotating_proxy_button"),
          ) {
            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Bulk")
          }
          OutlinedButton(
            onClick = onAddRotating,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier.testTag("add_rotating_proxy_button"),
          ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Add")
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
          Switch(
            checked = autoRotatePool,
            onCheckedChange = { onToggleAutoRotate() },
            modifier = Modifier.testTag("auto_rotate_pool_switch"),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Auto-Rotate Pool on each check",
            style = MaterialTheme.typography.bodySmall,
          )
        }
        if (count > 1) {
          OutlinedButton(
            onClick = onRotateNext,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier.testTag("rotate_next_proxy_button"),
          ) {
            Text("Rotate Now", style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }
  }
}

@Composable
private fun StickySectionHeader(
  count: Int,
  onAddSticky: () -> Unit,
  onBulkSticky: () -> Unit,
) {
  Card(
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)
      ),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)),
    shape = RoundedCornerShape(16.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.weight(1f),
      ) {
        Icon(
          Icons.Filled.Lock,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.tertiary,
        )
        Column {
          Text(
            text = "Sticky Proxies ($count)",
            style = MaterialTheme.typography.titleMedium,
          )
          Text(
            text = "Locks same IP across reloads & full session",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton(
          onClick = onBulkSticky,
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
          modifier = Modifier.testTag("bulk_sticky_proxy_button"),
        ) {
          Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Bulk")
        }
        OutlinedButton(
          onClick = onAddSticky,
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
          modifier = Modifier.testTag("add_sticky_proxy_button"),
        ) {
          Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Add")
        }
      }
    }
  }
}

@Composable
private fun UsedStickySectionHeader(count: Int) {
  Card(
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
      ),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier.testTag("used_sticky_section_header"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        Icons.Filled.CheckCircle,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Column {
        Text(
          text = "Used Sticky Proxies ($count)",
          style = MaterialTheme.typography.titleMedium,
        )
        Text(
          text = "Consumed by a phone — locked so they are never used again",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun EmptyProxySectionCard(
  title: String,
  subtitle: String,
  buttonLabel: String,
  isRotating: Boolean,
  onAddClick: () -> Unit,
  onBulkClick: () -> Unit,
) {
  Card(
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
      ),
    shape = RoundedCornerShape(16.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(18.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = if (isRotating) Icons.Filled.Autorenew else Icons.Filled.Lock,
        contentDescription = null,
        tint =
          if (isRotating) MaterialTheme.colorScheme.secondary
          else MaterialTheme.colorScheme.tertiary,
        modifier = Modifier.size(30.dp),
      )
      Text(text = title, style = MaterialTheme.typography.titleSmall)
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onAddClick, shape = RoundedCornerShape(10.dp)) {
          Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(buttonLabel)
        }
        Button(onClick = onBulkClick, shape = RoundedCornerShape(10.dp)) {
          Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Bulk IP")
        }
      }
    }
  }
}

@Composable
private fun ProxyItemCard(
  proxy: ProxyEntity,
  isTesting: Boolean,
  onUse: () -> Unit,
  onDisable: () -> Unit,
  onTest: () -> Unit,
  onDelete: () -> Unit,
) {
  val isRotating = proxy.mode == ProxyMode.ROTATING.name
  val accentColor =
    if (isRotating) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary

  Card(
    colors =
      CardDefaults.cardColors(
        containerColor =
          if (proxy.isActive) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
          } else {
            MaterialTheme.colorScheme.surface
          }
      ),
    border =
      BorderStroke(
        if (proxy.isActive) 1.5.dp else 1.dp,
        if (proxy.isActive) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
      ),
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier.fillMaxWidth().testTag("proxy_card_${proxy.id}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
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
          Icon(
            imageVector = if (isRotating) Icons.Filled.Autorenew else Icons.Filled.Lock,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Column {
            Text(
              text = proxy.label,
              style = MaterialTheme.typography.titleSmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text =
                buildString {
                  append("${proxy.protocol} • ${proxy.host}:${proxy.port}")
                  if (!isRotating) append(" • ${proxy.stickyDuration}")
                  if (proxy.isUsed) {
                    val byPhone = proxy.usedByPhoneLabel.ifBlank { "Phone" }
                    append(" • Used by $byPhone (${formatTimestamp(proxy.usedAt)})")
                  }
                },
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        if (proxy.isActive) {
          Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape = CircleShape,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
              Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Active", style = MaterialTheme.typography.labelLarge)
            }
          }
        } else if (proxy.isUsed && !isRotating) {
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            shape = CircleShape,
            modifier = Modifier.testTag("used_proxy_badge_${proxy.id}"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
              Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Used", style = MaterialTheme.typography.labelLarge)
            }
          }
        } else {
          Button(
            onClick = onUse,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            modifier = Modifier.testTag("use_proxy_${proxy.id}"),
          ) {
            Text("Use")
          }
        }
      }

      if (proxy.lastVerifiedIp.isNotBlank() || proxy.lastTestError.isNotBlank()) {
        Surface(
          color =
            if (proxy.lastVerifiedIp.isNotBlank()) {
              MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
              MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
            },
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text =
              if (proxy.lastVerifiedIp.isNotBlank()) {
                val c = if (proxy.lastCountry.isNotBlank()) " (${proxy.lastCountry})" else ""
                "Verified IP: ${proxy.lastVerifiedIp}$c • ${proxy.lastLatencyMs}ms"
              } else {
                "Test failed: ${proxy.lastTestError}"
              },
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = onTest,
            enabled = !isTesting,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            modifier = Modifier.testTag("test_proxy_${proxy.id}"),
          ) {
            if (isTesting) {
              CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
            } else {
              Icon(Icons.Filled.NetworkCheck, contentDescription = null, modifier = Modifier.size(15.dp))
            }
            Spacer(modifier = Modifier.width(5.dp))
            Text("Test IP", style = MaterialTheme.typography.labelLarge)
          }

          if (proxy.isActive) {
            OutlinedButton(
              onClick = onDisable,
              shape = RoundedCornerShape(10.dp),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            ) {
              Text("Turn Off", style = MaterialTheme.typography.labelLarge)
            }
          }
        }

        IconButton(
          onClick = onDelete,
          modifier = Modifier.testTag("delete_proxy_${proxy.id}"),
        ) {
          Icon(
            Icons.Filled.DeleteOutline,
            contentDescription = "Delete proxy",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun AddProxySheetContent(
  initialMode: ProxyMode,
  onDismiss: () -> Unit,
  onSave: (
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
  ) -> Unit,
) {
  var mode by remember { mutableStateOf(initialMode) }
  var quickPaste by remember { mutableStateOf("") }
  var parseHint by remember { mutableStateOf<String?>(null) }
  var label by remember { mutableStateOf("") }
  var protocol by remember { mutableStateOf(ProxyProtocol.HTTP) }
  var host by remember { mutableStateOf("") }
  var portText by remember { mutableStateOf("") }
  var username by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var stickyDuration by remember { mutableStateOf("10 min") }
  var stickySessionId by remember { mutableStateOf("") }
  var activateNow by remember(initialMode) { mutableStateOf(initialMode == ProxyMode.ROTATING) }

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      text = "Add ${mode.label} Proxy",
      style = MaterialTheme.typography.headlineSmall,
    )

    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
      ProxyMode.entries.forEachIndexed { index, item ->
        SegmentedButton(
          selected = mode == item,
          onClick = { mode = item },
          shape = SegmentedButtonDefaults.itemShape(
            index = index,
            count = ProxyMode.entries.size,
          ),
        ) {
          Text(item.label)
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      OutlinedTextField(
        value = quickPaste,
        onValueChange = { quickPaste = it },
        label = { Text("Quick Paste (host:port:user:pass)") },
        placeholder = { Text("http://user:pass@host:8080") },
        singleLine = true,
        modifier = Modifier.weight(1f).testTag("proxy_quick_paste_input"),
      )
      OutlinedButton(
        onClick = {
          val parsed = ProxyManager.parseProxyString(quickPaste)
          if (parsed != null) {
            protocol = parsed.protocol
            host = parsed.host
            portText = parsed.port.toString()
            username = parsed.username
            password = parsed.password
            parseHint = "Filled ${parsed.host}:${parsed.port}"
          } else {
            parseHint = "Format: host:port or host:port:user:pass"
          }
        },
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.testTag("proxy_parse_button"),
      ) {
        Text("Fill")
      }
    }
    if (parseHint != null) {
      Text(
        text = parseHint!!,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.secondary,
      )
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      ProxyProtocol.entries.forEach { proto ->
        FilterChip(
          selected = protocol == proto,
          onClick = { protocol = proto },
          label = { Text(proto.label) },
        )
      }
    }

    OutlinedTextField(
      value = label,
      onValueChange = { label = it },
      label = { Text("Proxy Name (optional)") },
      placeholder = {
        Text(
          if (mode == ProxyMode.ROTATING) "e.g. US Rotating Gateway"
          else "e.g. PK Sticky 30m"
        )
      },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedTextField(
        value = host,
        onValueChange = { host = it },
        label = { Text("Host / IP *") },
        placeholder = { Text("gate.proxy.com") },
        singleLine = true,
        modifier = Modifier.weight(2f).testTag("proxy_host_input"),
      )
      OutlinedTextField(
        value = portText,
        onValueChange = { portText = it.filter(Char::isDigit) },
        label = { Text("Port *") },
        placeholder = { Text("8080") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.weight(1f).testTag("proxy_port_input"),
      )
    }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedTextField(
        value = username,
        onValueChange = { username = it },
        label = { Text("Username (optional)") },
        singleLine = true,
        modifier = Modifier.weight(1f),
      )
      OutlinedTextField(
        value = password,
        onValueChange = { password = it },
        label = { Text("Password") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier.weight(1f),
      )
    }

    if (mode == ProxyMode.STICKY) {
      Text("Sticky IP Session Duration", style = MaterialTheme.typography.labelLarge)
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("10 min", "30 min", "1 hour", "Static IP").forEach { dur ->
          FilterChip(
            selected = stickyDuration == dur,
            onClick = { stickyDuration = dur },
            label = { Text(dur) },
          )
        }
      }
      OutlinedTextField(
        value = stickySessionId,
        onValueChange = { stickySessionId = it },
        label = { Text("Sticky Session Label / ID (optional)") },
        placeholder = { Text("e.g. sess_001") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text("Activate this proxy immediately", style = MaterialTheme.typography.bodyMedium)
      Switch(checked = activateNow, onCheckedChange = { activateNow = it })
    }

    val validPort = portText.toIntOrNull()?.let { it in 1..65535 } == true
    Row(
      modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 20.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
        Text("Cancel")
      }
      Button(
        onClick = {
          onSave(
            label,
            mode,
            protocol.name,
            host,
            portText.toInt(),
            username,
            password,
            stickyDuration,
            stickySessionId,
            activateNow,
          )
        },
        enabled = host.isNotBlank() && validPort,
        modifier = Modifier.weight(1f).testTag("save_proxy_button"),
      ) {
        Text("Save Proxy", fontWeight = FontWeight.Bold)
      }
    }
  }
}

@Composable
private fun BulkUploadProxiesSheetContent(
  initialMode: ProxyMode,
  onDismiss: () -> Unit,
  onUpload: (
    parsedList: List<ParsedProxy>,
    mode: ProxyMode,
    labelPrefix: String,
    stickyDuration: String,
  ) -> Unit,
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  var mode by remember { mutableStateOf(initialMode) }
  var defaultProtocol by remember { mutableStateOf(ProxyProtocol.HTTP) }
  var stickyDuration by remember { mutableStateOf("10 min") }
  var labelPrefix by remember { mutableStateOf("") }
  var bulkInput by remember { mutableStateOf("") }
  var importedFileName by remember { mutableStateOf<String?>(null) }
  var fileError by remember { mutableStateOf<String?>(null) }

  val filePickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
      if (uri == null) return@rememberLauncherForActivityResult
      coroutineScope.launch {
        fileError = null
        val loaded =
          withContext(Dispatchers.IO) {
            runCatching {
              context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                reader.readText()
              } ?: ""
            }
          }
        loaded
          .onSuccess { text ->
            bulkInput =
              if (bulkInput.isBlank()) text
              else "${bulkInput.trimEnd()}\n$text"
            importedFileName = uri.lastPathSegment?.substringAfterLast('/') ?: "proxy_list.txt"
          }
          .onFailure { err ->
            fileError = err.message ?: "Could not read selected file"
          }
      }
    }

  val parseResult =
    remember(bulkInput, defaultProtocol) {
      ProxyManager.parseBulkProxyList(bulkInput, defaultProtocol)
    }

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      text = "Bulk IP / Proxy Upload",
      style = MaterialTheme.typography.headlineSmall,
    )
    Text(
      text = "Paste multiple IPs (1 per line) or import a .txt / .csv file.",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
      ProxyMode.entries.forEachIndexed { index, item ->
        SegmentedButton(
          selected = mode == item,
          onClick = { mode = item },
          shape = SegmentedButtonDefaults.itemShape(
            index = index,
            count = ProxyMode.entries.size,
          ),
        ) {
          Text(item.label)
        }
      }
    }

    Text("Default Protocol (if line has no http:// or socks5://)", style = MaterialTheme.typography.labelLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      ProxyProtocol.entries.forEach { proto ->
        FilterChip(
          selected = defaultProtocol == proto,
          onClick = { defaultProtocol = proto },
          label = { Text(proto.label) },
        )
      }
    }

    if (mode == ProxyMode.STICKY) {
      Text("Sticky IP Session Duration", style = MaterialTheme.typography.labelLarge)
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("10 min", "30 min", "1 hour", "Static IP").forEach { dur ->
          FilterChip(
            selected = stickyDuration == dur,
            onClick = { stickyDuration = dur },
            label = { Text(dur) },
          )
        }
      }
    }

    OutlinedTextField(
      value = labelPrefix,
      onValueChange = { labelPrefix = it },
      label = { Text("Batch Name Prefix (optional)") },
      placeholder = {
        Text(
          if (mode == ProxyMode.STICKY) "e.g. US Sticky"
          else "e.g. Rotating Pool"
        )
      },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      OutlinedButton(
        onClick = {
          filePickerLauncher.launch(arrayOf("text/plain", "text/csv", "text/*"))
        },
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.weight(1f).testTag("bulk_import_file_button"),
      ) {
        Icon(Icons.Filled.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = importedFileName?.let { "Loaded: $it" } ?: "Import .txt / .csv File",
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (bulkInput.isNotBlank()) {
        OutlinedButton(
          onClick = {
            bulkInput = ""
            importedFileName = null
            fileError = null
          },
          shape = RoundedCornerShape(10.dp),
        ) {
          Text("Clear")
        }
      }
    }

    if (fileError != null) {
      Text(
        text = fileError!!,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.error,
      )
    }

    OutlinedTextField(
      value = bulkInput,
      onValueChange = { bulkInput = it },
      label = { Text("Paste IPs / Proxies *") },
      placeholder = {
        Text(
          "192.168.1.10:8080\ngate.proxy.com:7000:user:pass\nsocks5://user:pass@10.0.0.5:1080"
        )
      },
      minLines = 6,
      maxLines = 10,
      modifier = Modifier.fillMaxWidth().testTag("bulk_proxy_text_input"),
    )

    Surface(
      color =
        when {
          parseResult.parsed.isNotEmpty() ->
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
          bulkInput.isNotBlank() ->
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
          else ->
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
      shape = RoundedCornerShape(12.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text =
            buildString {
              append("Valid IPs ready: ${parseResult.parsed.size}")
              if (parseResult.skippedDuplicates > 0) {
                append(" • Duplicates skipped: ${parseResult.skippedDuplicates}")
              }
              if (parseResult.invalidLines.isNotEmpty()) {
                append(" • Invalid: ${parseResult.invalidLines.size}")
              }
            },
          style = MaterialTheme.typography.labelLarge,
        )
        if (parseResult.invalidLines.isNotEmpty()) {
          val preview = parseResult.invalidLines.take(2).joinToString(" | ")
          Text(
            text = "Invalid line preview: $preview",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.error,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        } else {
          Text(
            text =
              "Formats: ip:port, ip:port:user:pass, user:pass@ip:port, http://..., socks5://..., or CSV",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 20.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
        Text("Cancel")
      }
      Button(
        onClick = {
          onUpload(parseResult.parsed, mode, labelPrefix, stickyDuration)
        },
        enabled = parseResult.parsed.isNotEmpty(),
        modifier = Modifier.weight(1f).testTag("upload_bulk_proxies_button"),
      ) {
        Text(
          text =
            if (parseResult.parsed.isNotEmpty()) "Upload ${parseResult.parsed.size} IPs"
            else "Upload IPs",
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}
