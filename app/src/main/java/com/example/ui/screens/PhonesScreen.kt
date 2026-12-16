package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.detector.PhonePresets
import com.example.data.detector.ProxyManager
import com.example.data.local.PhoneProfileEntity
import com.example.data.local.ProxyEntity
import com.example.data.model.ProxyMode
import com.example.ui.MainUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhonesScreen(
  uiState: MainUiState,
  onAddCustomPhone: (
    label: String,
    brand: String,
    model: String,
    osVersion: String,
    customUserAgent: String,
    viewportWidth: Int,
    viewportHeight: Int,
    locale: String,
    cleanSession: Boolean,
    assignedProxyId: Long?,
    activateImmediately: Boolean,
  ) -> Unit,
  onGenerateBatchPhones: (Int) -> Unit,
  onSetActivePhone: (Long) -> Unit,
  onAssignProxyToPhone: (phoneId: Long, proxyId: Long?) -> Unit,
  onTestProxy: (ProxyEntity) -> Unit,
  onToggleCleanSession: (PhoneProfileEntity) -> Unit,
  onDeletePhone: (PhoneProfileEntity) -> Unit,
  onNavigateToProxies: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var searchQuery by remember { mutableStateOf("") }
  var selectedBrand by remember { mutableStateOf("All") }
  var showAddPhoneSheet by remember { mutableStateOf(false) }
  var showBatchMenu by remember { mutableStateOf(false) }
  var selectedPhoneForProxy by remember { mutableStateOf<PhoneProfileEntity?>(null) }

  val availableBrands =
    remember(uiState.phoneProfiles) {
      listOf("All", "Mobile", "Desktop") +
        uiState.phoneProfiles.map { it.brand }.distinct().sorted()
    }

  val filteredPhones =
    remember(uiState.phoneProfiles, searchQuery, selectedBrand) {
      val q = searchQuery.trim()
      val brandFilter = selectedBrand
      if (q.isEmpty() && brandFilter == "All") {
        uiState.phoneProfiles
      } else {
        uiState.phoneProfiles.filter { phone ->
          val brandMatch =
            when (brandFilter) {
              "All" -> true
              "Desktop" -> PhonePresets.isDesktopProfile(phone)
              "Mobile" -> !PhonePresets.isDesktopProfile(phone)
              else -> phone.brand.equals(brandFilter, ignoreCase = true)
            }
          if (!brandMatch) return@filter false
          if (q.isEmpty()) return@filter true
          phone.label.contains(q, ignoreCase = true) ||
            phone.brand.contains(q, ignoreCase = true) ||
            phone.model.contains(q, ignoreCase = true) ||
            phone.osVersion.contains(q, ignoreCase = true) ||
            phone.locale.contains(q, ignoreCase = true)
        }
      }
    }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    floatingActionButton = {
      FloatingActionButton(
        onClick = { showAddPhoneSheet = true },
        containerColor = MaterialTheme.colorScheme.secondary,
        contentColor = MaterialTheme.colorScheme.onSecondary,
        modifier = Modifier.testTag("add_phone_fab"),
      ) {
        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.action_add_phone))
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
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
                text = "Mobile & Desktop Profiles",
                style = MaterialTheme.typography.headlineSmall,
              )
              Text(
                text =
                  if (filteredPhones.size == uiState.phoneProfiles.size) {
                    "${uiState.phoneProfiles.size} devices (Mobile & Desktop) • Fresh fingerprints per session"
                  } else {
                    "Showing ${filteredPhones.size} of ${uiState.phoneProfiles.size} devices"
                  },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Box {
              OutlinedButton(
                onClick = { showBatchMenu = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("batch_generate_phones_button"),
              ) {
                Icon(
                  Icons.Filled.AutoAwesome,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_batch_phones))
              }
              DropdownMenu(
                expanded = showBatchMenu,
                onDismissRequest = { showBatchMenu = false },
              ) {
                listOf(10, 50, 100, 1000, 5000, 10000).forEach { count ->
                  DropdownMenuItem(
                    text = { Text("Add $count mixed Mobile & Desktop") },
                    onClick = {
                      showBatchMenu = false
                      onGenerateBatchPhones(count)
                    },
                  )
                }
              }
            }
          }
        }

        item {
          PhoneGlobalNetworkBanner(
            activeProxy = uiState.activeProxy,
            isTesting = uiState.activeProxy?.id in uiState.testingProxyIds,
            onCheckIp = { uiState.activeProxy?.let(onTestProxy) },
            onOpenProxies = onNavigateToProxies,
          )
        }

        item {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            singleLine = true,
            placeholder = { Text("Search ${uiState.phoneProfiles.size} devices (Android, iOS, Windows, Mac, Linux)…") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("search_phones_input"),
          )
        }

        if (availableBrands.size > 2) {
          item {
            LazyRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              items(items = availableBrands, key = { it }) { brand ->
                FilterChip(
                  selected = selectedBrand == brand,
                  onClick = { selectedBrand = brand },
                  label = { Text(brand) },
                  modifier = Modifier.testTag("brand_chip_$brand"),
                )
              }
            }
          }
        }

        items(items = filteredPhones, key = { it.id }) { profile ->
          val effectiveProxy =
            ProxyManager.resolveEffectiveProxy(profile, uiState.activeProxy, uiState.proxies)
          val isDedicated =
            profile.assignedProxyId != null && effectiveProxy?.id == profile.assignedProxyId
          PhoneProfileCard(
            profile = profile,
            effectiveProxy = effectiveProxy,
            isDedicatedProxy = isDedicated,
            isTestingProxy = effectiveProxy?.id in uiState.testingProxyIds,
            canDelete = uiState.phoneProfiles.size > 1,
            onActivate = { onSetActivePhone(profile.id) },
            onOpenProxyPicker = { selectedPhoneForProxy = profile },
            onCheckProxyIp = { effectiveProxy?.let(onTestProxy) },
            onToggleCleanSession = { onToggleCleanSession(profile) },
            onDelete = { onDeletePhone(profile) },
          )
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
      }
    }
  }

  if (showAddPhoneSheet) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { showAddPhoneSheet = false },
      sheetState = sheetState,
    ) {
      AddPhoneSheetContent(
        proxies = uiState.proxies,
        globalActiveProxy = uiState.activeProxy,
        onDismiss = { showAddPhoneSheet = false },
        onSave = { label, brand, model, os, ua, w, h, locale, clean, assignedProxyId, activate ->
          onAddCustomPhone(
            label,
            brand,
            model,
            os,
            ua,
            w,
            h,
            locale,
            clean,
            assignedProxyId,
            activate,
          )
          showAddPhoneSheet = false
        },
      )
    }
  }

  val targetPhone = selectedPhoneForProxy
  if (targetPhone != null) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { selectedPhoneForProxy = null },
      sheetState = sheetState,
    ) {
      PhoneProxyPickerSheet(
        phone = targetPhone,
        proxies = uiState.proxies,
        globalActiveProxy = uiState.activeProxy,
        onSelectProxy = { proxyId ->
          onAssignProxyToPhone(targetPhone.id, proxyId)
          selectedPhoneForProxy = null
        },
        onOpenProxiesTab = {
          selectedPhoneForProxy = null
          onNavigateToProxies()
        },
      )
    }
  }
}

@Composable
private fun PhoneGlobalNetworkBanner(
  activeProxy: ProxyEntity?,
  isTesting: Boolean,
  onCheckIp: () -> Unit,
  onOpenProxies: () -> Unit,
) {
  val hasProxy = activeProxy != null
  Surface(
    color =
      if (hasProxy) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
      else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    contentColor =
      if (hasProxy) MaterialTheme.colorScheme.onPrimaryContainer
      else MaterialTheme.colorScheme.onSurfaceVariant,
    shape = RoundedCornerShape(16.dp),
    border =
      BorderStroke(
        1.dp,
        if (hasProxy) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
      ),
    modifier = Modifier.fillMaxWidth().testTag("phones_global_network_banner"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.weight(1f),
      ) {
        Icon(
          imageVector =
            when {
              activeProxy == null -> Icons.Filled.Public
              activeProxy.mode == ProxyMode.ROTATING.name -> Icons.Filled.Autorenew
              else -> Icons.Filled.Lock
            },
          contentDescription = "Global phone proxy status",
          tint =
            if (hasProxy) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column {
          Text(
            text =
              if (activeProxy != null) {
                "Proxy Live on Phones: ${activeProxy.label}"
              } else {
                "All Phones on Direct Network"
              },
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text =
              if (activeProxy != null) {
                when {
                  isTesting -> "Checking proxy exit IP…"
                  activeProxy.lastVerifiedIp.isNotBlank() -> {
                    val country =
                      if (activeProxy.lastCountry.isNotBlank()) " • ${activeProxy.lastCountry}"
                      else ""
                    "Exit IP: ${activeProxy.lastVerifiedIp}$country (${activeProxy.lastLatencyMs}ms)"
                  }
                  else -> "${activeProxy.protocol} • ${activeProxy.host}:${activeProxy.port}"
                }
              } else {
                "Connect a Rotating or Sticky proxy to route all phones"
              },
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      Spacer(modifier = Modifier.width(8.dp))
      if (activeProxy != null) {
        OutlinedButton(
          onClick = onCheckIp,
          enabled = !isTesting,
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          modifier = Modifier.testTag("phones_banner_check_ip_button"),
        ) {
          if (isTesting) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
          } else {
            Icon(Icons.Filled.Speed, contentDescription = null, modifier = Modifier.size(14.dp))
          }
          Spacer(modifier = Modifier.width(4.dp))
          Text("Check IP", style = MaterialTheme.typography.labelMedium)
        }
      } else {
        Button(
          onClick = onOpenProxies,
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          modifier = Modifier.testTag("phones_banner_connect_proxy_button"),
        ) {
          Icon(Icons.Filled.Dns, contentDescription = null, modifier = Modifier.size(14.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Connect", style = MaterialTheme.typography.labelMedium)
        }
      }
    }
  }
}

@Composable
private fun PhoneProfileCard(
  profile: PhoneProfileEntity,
  effectiveProxy: ProxyEntity?,
  isDedicatedProxy: Boolean,
  isTestingProxy: Boolean,
  canDelete: Boolean,
  onActivate: () -> Unit,
  onOpenProxyPicker: () -> Unit,
  onCheckProxyIp: () -> Unit,
  onToggleCleanSession: () -> Unit,
  onDelete: () -> Unit,
) {
  val borderColor =
    if (profile.isActive) {
      MaterialTheme.colorScheme.secondary
    } else {
      MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    }

  Card(
    colors =
      CardDefaults.cardColors(
        containerColor =
          if (profile.isActive) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f)
          } else {
            MaterialTheme.colorScheme.surface
          }
      ),
    border = BorderStroke(if (profile.isActive) 1.5.dp else 1.dp, borderColor),
    shape = RoundedCornerShape(18.dp),
    modifier = Modifier.fillMaxWidth().testTag("phone_card_${profile.id}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f),
        ) {
          Surface(
            color =
              if (profile.isActive) {
                MaterialTheme.colorScheme.secondary
              } else {
                MaterialTheme.colorScheme.surfaceVariant
              },
            contentColor =
              if (profile.isActive) {
                MaterialTheme.colorScheme.onSecondary
              } else {
                MaterialTheme.colorScheme.onSurfaceVariant
              },
            shape = CircleShape,
            modifier = Modifier.size(38.dp),
          ) {
            Icon(
              imageVector =
                if (PhonePresets.isDesktopProfile(profile)) {
                  Icons.Filled.Computer
                } else {
                  Icons.Filled.PhoneAndroid
                },
              contentDescription = null,
              modifier = Modifier.padding(8.dp),
            )
          }
          Spacer(modifier = Modifier.width(10.dp))
          Column {
            Text(
              text = profile.label,
              style = MaterialTheme.typography.titleMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text =
                "${profile.brand} ${profile.model} • ${profile.osVersion} • ${profile.viewportWidth}×${profile.viewportHeight} • ${profile.locale}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        if (profile.isActive) {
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
        } else {
          Button(
            onClick = onActivate,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            modifier = Modifier.testTag("activate_phone_${profile.id}"),
          ) {
            Text("Use")
          }
        }
      }

      // Live Proxy Network block on each phone card
      Surface(
        color =
          if (effectiveProxy != null) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
          } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
          },
        contentColor =
          if (effectiveProxy != null) {
            MaterialTheme.colorScheme.onPrimaryContainer
          } else {
            MaterialTheme.colorScheme.onSurfaceVariant
          },
        shape = RoundedCornerShape(12.dp),
        border =
          BorderStroke(
            1.dp,
            if (effectiveProxy != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
          ),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector =
                  when {
                    effectiveProxy == null -> Icons.Filled.Public
                    effectiveProxy.mode == ProxyMode.ROTATING.name -> Icons.Filled.Autorenew
                    else -> Icons.Filled.Lock
                  },
                contentDescription = "Phone proxy network",
                tint =
                  if (effectiveProxy != null) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
              )
              Spacer(modifier = Modifier.width(5.dp))
              Text(
                text =
                  if (effectiveProxy != null) {
                    val tag = if (isDedicatedProxy) "Dedicated" else "Proxy Live"
                    "$tag • ${effectiveProxy.label}"
                  } else {
                    "Network: Direct (No Proxy)"
                  },
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            if (effectiveProxy != null) {
              val ipLine =
                when {
                  isTestingProxy -> "Checking proxy exit IP…"
                  effectiveProxy.lastVerifiedIp.isNotBlank() -> {
                    val loc =
                      if (effectiveProxy.lastCountry.isNotBlank()) " • ${effectiveProxy.lastCountry}"
                      else ""
                    "Live IP: ${effectiveProxy.lastVerifiedIp}$loc • ${effectiveProxy.lastLatencyMs}ms"
                  }
                  effectiveProxy.lastTestError.isNotBlank() ->
                    "${effectiveProxy.host}:${effectiveProxy.port} • ${effectiveProxy.lastTestError}"
                  else -> "${effectiveProxy.protocol} • ${effectiveProxy.host}:${effectiveProxy.port}"
                }
              Text(
                text = ipLine,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            } else {
              Text(
                text = "Tap Network to assign a Rotating or Sticky proxy",
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (effectiveProxy != null) {
              OutlinedButton(
                onClick = onCheckProxyIp,
                enabled = !isTestingProxy,
                shape = RoundedCornerShape(9.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier.testTag("check_phone_ip_${profile.id}"),
              ) {
                if (isTestingProxy) {
                  CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(12.dp))
                } else {
                  Text("IP", style = MaterialTheme.typography.labelSmall)
                }
              }
            }
            OutlinedButton(
              onClick = onOpenProxyPicker,
              shape = RoundedCornerShape(9.dp),
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
              modifier = Modifier.testTag("phone_network_button_${profile.id}"),
            ) {
              Text("Network", style = MaterialTheme.typography.labelSmall)
            }
          }
        }
      }

      Text(
        text = profile.userAgent,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Filled.CleaningServices,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Clean Session (clear cookies/cache)",
            style = MaterialTheme.typography.bodySmall,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Switch(
            checked = profile.cleanSession,
            onCheckedChange = { onToggleCleanSession() },
          )
        }
        if (canDelete) {
          IconButton(
            onClick = onDelete,
            modifier = Modifier.testTag("delete_phone_${profile.id}"),
          ) {
            Icon(
              imageVector = Icons.Filled.DeleteOutline,
              contentDescription = "Delete phone profile",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun PhoneProxyPickerSheet(
  phone: PhoneProfileEntity,
  proxies: List<ProxyEntity>,
  globalActiveProxy: ProxyEntity?,
  onSelectProxy: (Long?) -> Unit,
  onOpenProxiesTab: () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      text = "Network for ${phone.label}",
      style = MaterialTheme.typography.headlineSmall,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text =
        "By default every phone follows the currently connected proxy. You can also bind a dedicated Rotating or Sticky proxy to this phone.",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    val followingGlobal = phone.assignedProxyId == null
    Surface(
      color =
        if (followingGlobal) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
      shape = RoundedCornerShape(14.dp),
      border =
        if (followingGlobal) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
      modifier =
        Modifier.fillMaxWidth()
          .testTag("phone_proxy_follow_global")
          .clickable { onSelectProxy(null) },
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Follow Connected Proxy (Auto)", style = MaterialTheme.typography.titleSmall)
          Text(
            text =
              if (globalActiveProxy != null) {
                "Currently live: ${globalActiveProxy.label} (${globalActiveProxy.lastVerifiedIp.ifBlank { globalActiveProxy.host }})"
              } else {
                "Currently Direct (connect any proxy in Proxies tab)"
              },
            style = MaterialTheme.typography.labelSmall,
          )
        }
        if (followingGlobal) {
          Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = "Selected",
            tint = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }

    val availableProxies =
      remember(proxies, phone.assignedProxyId) {
        proxies.filter {
          !(it.mode == ProxyMode.STICKY.name && it.isUsed && it.id != phone.assignedProxyId)
        }
      }
    if (availableProxies.isEmpty()) {
      OutlinedButton(
        onClick = onOpenProxiesTab,
        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
      ) {
        Icon(Icons.Filled.Dns, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Add Rotating or Sticky Proxy")
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxWidth().height(260.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(items = availableProxies, key = { it.id }) { proxy ->
          val selected = phone.assignedProxyId == proxy.id
          val isRot = proxy.mode == ProxyMode.ROTATING.name
          Surface(
            color =
              if (selected) MaterialTheme.colorScheme.secondaryContainer
              else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            shape = RoundedCornerShape(14.dp),
            border =
              if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary) else null,
            modifier =
              Modifier.fillMaxWidth()
                .testTag("phone_proxy_option_${proxy.id}")
                .clickable { onSelectProxy(proxy.id) },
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
                val ipSummary =
                  if (proxy.lastVerifiedIp.isNotBlank()) " • IP ${proxy.lastVerifiedIp}"
                  else ""
                Text(
                  text = "${proxy.protocol} • ${proxy.host}:${proxy.port}$ipSummary",
                  style = MaterialTheme.typography.labelSmall,
                )
              }
              if (selected) {
                Icon(
                  imageVector = Icons.Filled.CheckCircle,
                  contentDescription = "Selected",
                  tint = MaterialTheme.colorScheme.secondary,
                )
              }
            }
          }
        }
      }
      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}

@Composable
private fun AddPhoneSheetContent(
  proxies: List<ProxyEntity>,
  globalActiveProxy: ProxyEntity?,
  onDismiss: () -> Unit,
  onSave: (
    label: String,
    brand: String,
    model: String,
    osVersion: String,
    customUserAgent: String,
    viewportWidth: Int,
    viewportHeight: Int,
    locale: String,
    cleanSession: Boolean,
    assignedProxyId: Long?,
    activateImmediately: Boolean,
  ) -> Unit,
) {
  var isDesktopMode by remember { mutableStateOf(false) }
  var label by remember { mutableStateOf("") }
  var brand by remember { mutableStateOf("Samsung") }
  var model by remember { mutableStateOf("SM-A556E") }
  var osVersion by remember { mutableStateOf("Android 14") }
  var widthText by remember { mutableStateOf("412") }
  var heightText by remember { mutableStateOf("915") }
  var locale by remember { mutableStateOf("en-US") }
  var customUa by remember { mutableStateOf("") }
  var cleanSession by remember { mutableStateOf(true) }
  var activateNow by remember { mutableStateOf(true) }
  var selectedProxyId by remember { mutableStateOf<Long?>(null) }
  var showProxyDropdown by remember { mutableStateOf(false) }

  val selectedProxyLabel =
    remember(selectedProxyId, proxies, globalActiveProxy) {
      if (selectedProxyId == null) {
        if (globalActiveProxy != null) {
          "Follow Connected Proxy (${globalActiveProxy.label})"
        } else {
          "Follow Connected Proxy (Auto)"
        }
      } else {
        proxies.firstOrNull { it.id == selectedProxyId }?.label ?: "Follow Connected Proxy"
      }
    }

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      text = "Add Custom Device Profile",
      style = MaterialTheme.typography.headlineSmall,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      FilterChip(
        selected = !isDesktopMode,
        onClick = {
          isDesktopMode = false
          brand = "Samsung"
          model = "SM-A556E"
          osVersion = "Android 14"
          widthText = "412"
          heightText = "915"
        },
        label = { Text("Mobile") },
        leadingIcon = { Icon(Icons.Filled.PhoneAndroid, contentDescription = null, modifier = Modifier.size(16.dp)) },
      )
      FilterChip(
        selected = isDesktopMode,
        onClick = {
          isDesktopMode = true
          brand = "Windows"
          model = "Desktop Chrome"
          osVersion = "Windows 11"
          widthText = "1920"
          heightText = "1080"
        },
        label = { Text("Desktop") },
        leadingIcon = { Icon(Icons.Filled.Computer, contentDescription = null, modifier = Modifier.size(16.dp)) },
      )
    }
    OutlinedTextField(
      value = label,
      onValueChange = { label = it },
      label = { Text("Device Display Name *") },
      placeholder = { Text(if (isDesktopMode) "e.g. Win11 Chrome - US" else "e.g. Client Galaxy A55 - PK") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth().testTag("phone_label_input"),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedTextField(
        value = brand,
        onValueChange = { brand = it },
        label = { Text("Brand") },
        singleLine = true,
        modifier = Modifier.weight(1f),
      )
      OutlinedTextField(
        value = model,
        onValueChange = { model = it },
        label = { Text("Model") },
        singleLine = true,
        modifier = Modifier.weight(1f),
      )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedTextField(
        value = osVersion,
        onValueChange = { osVersion = it },
        label = { Text("OS Version") },
        placeholder = { Text("Android 14 / iOS 18") },
        singleLine = true,
        modifier = Modifier.weight(1f),
      )
      OutlinedTextField(
        value = locale,
        onValueChange = { locale = it },
        label = { Text("Locale") },
        placeholder = { Text("en-US") },
        singleLine = true,
        modifier = Modifier.weight(1f),
      )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedTextField(
        value = widthText,
        onValueChange = { widthText = it.filter(Char::isDigit) },
        label = { Text("Width (dp)") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.weight(1f),
      )
      OutlinedTextField(
        value = heightText,
        onValueChange = { heightText = it.filter(Char::isDigit) },
        label = { Text("Height (dp)") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.weight(1f),
      )
    }
    OutlinedTextField(
      value = customUa,
      onValueChange = { customUa = it },
      label = { Text("Custom User-Agent (optional — auto-built if blank)") },
      maxLines = 3,
      modifier = Modifier.fillMaxWidth(),
    )

    Box(modifier = Modifier.fillMaxWidth()) {
      OutlinedButton(
        onClick = { showProxyDropdown = true },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("add_phone_proxy_selector"),
      ) {
        Icon(Icons.Filled.Dns, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "Network: $selectedProxyLabel",
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
      }
      DropdownMenu(
        expanded = showProxyDropdown,
        onDismissRequest = { showProxyDropdown = false },
      ) {
        DropdownMenuItem(
          text = { Text("Follow Connected Proxy (Auto)") },
          onClick = {
            selectedProxyId = null
            showProxyDropdown = false
          },
        )
        proxies
          .filter { !(it.mode == ProxyMode.STICKY.name && it.isUsed) }
          .forEach { proxy ->
            DropdownMenuItem(
              text = { Text("[${ProxyMode.fromName(proxy.mode).label}] ${proxy.label}") },
              onClick = {
                selectedProxyId = proxy.id
                showProxyDropdown = false
              },
            )
          }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text("Clean Session before loading", style = MaterialTheme.typography.bodyMedium)
      Switch(checked = cleanSession, onCheckedChange = { cleanSession = it })
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text("Set as Active Phone immediately", style = MaterialTheme.typography.bodyMedium)
      Switch(checked = activateNow, onCheckedChange = { activateNow = it })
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
          onSave(
            label,
            brand,
            model,
            osVersion,
            customUa,
            widthText.toIntOrNull() ?: 412,
            heightText.toIntOrNull() ?: 915,
            locale,
            cleanSession,
            selectedProxyId,
            activateNow,
          )
        },
        modifier = Modifier.weight(1f).testTag("save_phone_button"),
      ) {
        Text("Add Phone", fontWeight = FontWeight.Bold)
      }
    }
  }
}
