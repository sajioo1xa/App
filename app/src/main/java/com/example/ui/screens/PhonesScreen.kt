package com.example.ui.screens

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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.example.data.local.PhoneProfileEntity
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
    activateImmediately: Boolean,
  ) -> Unit,
  onGenerateBatchPhones: (Int) -> Unit,
  onSetActivePhone: (Long) -> Unit,
  onToggleCleanSession: (PhoneProfileEntity) -> Unit,
  onDeletePhone: (PhoneProfileEntity) -> Unit,
  modifier: Modifier = Modifier,
) {
  var searchQuery by remember { mutableStateOf("") }
  var showAddPhoneSheet by remember { mutableStateOf(false) }
  var showBatchMenu by remember { mutableStateOf(false) }

  val filteredPhones =
    remember(uiState.phoneProfiles, searchQuery) {
      if (searchQuery.isBlank()) {
        uiState.phoneProfiles
      } else {
        val q = searchQuery.trim().lowercase()
        uiState.phoneProfiles.filter {
          it.label.lowercase().contains(q) ||
            it.brand.lowercase().contains(q) ||
            it.model.lowercase().contains(q) ||
            it.osVersion.lowercase().contains(q) ||
            it.locale.lowercase().contains(q)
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
                text = "Unlimited Phone Profiles",
                style = MaterialTheme.typography.headlineSmall,
              )
              Text(
                text =
                  "${uiState.phoneProfiles.size} phones configured • Add unlimited mobile viewports & User-Agents",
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
                listOf(5, 10, 25, 50).forEach { count ->
                  DropdownMenuItem(
                    text = { Text("Add $count unique phones") },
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
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            singleLine = true,
            placeholder = { Text("Search phones by name, brand, OS, or locale…") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("search_phones_input"),
          )
        }

        items(items = filteredPhones, key = { it.id }) { profile ->
          PhoneProfileCard(
            profile = profile,
            canDelete = uiState.phoneProfiles.size > 1,
            onActivate = { onSetActivePhone(profile.id) },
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
        onDismiss = { showAddPhoneSheet = false },
        onSave = { label, brand, model, os, ua, w, h, locale, clean, activate ->
          onAddCustomPhone(label, brand, model, os, ua, w, h, locale, clean, activate)
          showAddPhoneSheet = false
        },
      )
    }
  }
}

@Composable
private fun PhoneProfileCard(
  profile: PhoneProfileEntity,
  canDelete: Boolean,
  onActivate: () -> Unit,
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
              imageVector = Icons.Filled.PhoneAndroid,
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
private fun AddPhoneSheetContent(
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
    activateImmediately: Boolean,
  ) -> Unit,
) {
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

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      text = "Add Custom Phone Profile",
      style = MaterialTheme.typography.headlineSmall,
    )
    OutlinedTextField(
      value = label,
      onValueChange = { label = it },
      label = { Text("Phone Display Name *") },
      placeholder = { Text("e.g. Client Galaxy A55 - PK") },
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
