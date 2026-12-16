package com.example

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.AdPulseViewModel
import com.example.ui.screens.AutomationScreen
import com.example.ui.screens.InspectorScreen
import com.example.ui.screens.LogsScreen
import com.example.ui.screens.PhonesScreen
import com.example.ui.screens.ProxiesScreen
import com.example.ui.screens.WebsitesScreen
import com.example.ui.theme.AdPulseTheme

private const val ROUTE_WEBSITES = "websites"
private const val ROUTE_PHONES = "phones"
private const val ROUTE_AUTOMATION = "automation"
private const val ROUTE_PROXIES = "proxies"
private const val ROUTE_LOGS = "logs"
private const val ROUTE_INSPECTOR = "inspector?websiteId={websiteId}&url={url}"

private data class TopTab(
  val route: String,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

private val topTabs =
  listOf(
    TopTab(
      route = ROUTE_WEBSITES,
      labelRes = R.string.nav_websites,
      selectedIcon = Icons.Filled.Language,
      unselectedIcon = Icons.Outlined.Language,
      testTag = "nav_tab_websites",
    ),
    TopTab(
      route = ROUTE_PHONES,
      labelRes = R.string.nav_phones,
      selectedIcon = Icons.Filled.PhoneAndroid,
      unselectedIcon = Icons.Outlined.PhoneAndroid,
      testTag = "nav_tab_phones",
    ),
    TopTab(
      route = ROUTE_AUTOMATION,
      labelRes = R.string.nav_automation,
      selectedIcon = Icons.Filled.PlayCircle,
      unselectedIcon = Icons.Outlined.PlayCircle,
      testTag = "nav_tab_automation",
    ),
    TopTab(
      route = ROUTE_PROXIES,
      labelRes = R.string.nav_proxies,
      selectedIcon = Icons.Filled.Dns,
      unselectedIcon = Icons.Outlined.Dns,
      testTag = "nav_tab_proxies",
    ),
    TopTab(
      route = ROUTE_LOGS,
      labelRes = R.string.nav_logs,
      selectedIcon = Icons.Filled.History,
      unselectedIcon = Icons.Outlined.History,
      testTag = "nav_tab_logs",
    ),
  )

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      AdPulseTheme {
        AdPulseApp()
      }
    }
  }
}

@Composable
fun AdPulseApp(viewModel: AdPulseViewModel = viewModel()) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val automationState by viewModel.automationState.collectAsStateWithLifecycle()
  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route ?: ROUTE_WEBSITES
  val showTopLevelNav = currentRoute in topTabs.map { it.route }

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(uiState.toastMessage) {
    val msg = uiState.toastMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearToast()
    }
  }

  fun navigateToTab(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  fun openInspector(websiteId: Long?, url: String) {
    viewModel.prepareProxyBeforeLiveOpen()
    val encoded = Uri.encode(url)
    val idArg = websiteId ?: -1L
    navController.navigate("inspector?websiteId=$idArg&url=$encoded")
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isExpandedWidth = maxWidth >= 600.dp

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      bottomBar = {
        if (showTopLevelNav && !isExpandedWidth) {
          NavigationBar(
            windowInsets = WindowInsets.navigationBars,
            containerColor = MaterialTheme.colorScheme.surface,
          ) {
            topTabs.forEach { tab ->
              val selected = currentRoute == tab.route
              NavigationBarItem(
                selected = selected,
                onClick = { navigateToTab(tab.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = stringResource(tab.labelRes),
                  )
                },
                label = {
                  Text(
                    text = stringResource(tab.labelRes),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                modifier = Modifier.testTag(tab.testTag),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (showTopLevelNav && isExpandedWidth) {
          NavigationRail(
            modifier = Modifier.fillMaxHeight(),
            containerColor = MaterialTheme.colorScheme.surface,
          ) {
            topTabs.forEach { tab ->
              val selected = currentRoute == tab.route
              NavigationRailItem(
                selected = selected,
                onClick = { navigateToTab(tab.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = stringResource(tab.labelRes),
                  )
                },
                label = { Text(stringResource(tab.labelRes)) },
                modifier = Modifier.testTag(tab.testTag),
              )
            }
          }
        }

        NavHost(
          navController = navController,
          startDestination = ROUTE_WEBSITES,
          modifier = Modifier.weight(1f).fillMaxHeight(),
        ) {
          composable(ROUTE_WEBSITES) {
            WebsitesScreen(
              uiState = uiState,
              onAddWebsite = viewModel::addWebsite,
              onQuickScanWebsite = viewModel::quickScanWebsite,
              onOpenLiveInspector = ::openInspector,
              onOpenAutomationForSite = { site ->
                viewModel.prepareAutomationWebsite(
                  websiteId = site.id,
                  url = site.url,
                  name = site.name,
                  zoneKey = site.expectedZoneKey,
                )
                navigateToTab(ROUTE_AUTOMATION)
              },
              onQuickScanRawUrl = viewModel::quickScanRawUrl,
              onDismissQuickBanner = viewModel::dismissQuickBanner,
              onDeleteWebsite = viewModel::deleteWebsite,
              onSwitchPhoneTab = { navigateToTab(ROUTE_PHONES) },
              onSwitchProxyTab = { navigateToTab(ROUTE_PROXIES) },
              onRandomizePhone = viewModel::randomizeActivePhone,
              onRandomizeProxy = viewModel::randomizeActiveProxy,
              onRefreshDeviceAndProxy = viewModel::randomizeHomeDeviceAndProxy,
            )
          }

          composable(ROUTE_PHONES) {
            PhonesScreen(
              uiState = uiState,
              onAddCustomPhone = viewModel::addCustomPhone,
              onGenerateBatchPhones = viewModel::generateBatchPhones,
              onSetActivePhone = viewModel::setActivePhone,
              onAssignProxyToPhone = viewModel::assignProxyToPhone,
              onTestProxy = viewModel::testProxy,
              onToggleCleanSession = viewModel::toggleCleanSession,
              onDeletePhone = viewModel::deletePhone,
              onNavigateToProxies = { navigateToTab(ROUTE_PROXIES) },
            )
          }

          composable(ROUTE_AUTOMATION) {
            AutomationScreen(
              uiState = uiState,
              automationState = automationState,
              scrollCommands = viewModel.automationScrollCommands,
              onStartAutomation = viewModel::startAutomation,
              onStopAutomation = viewModel::stopAutomation,
              onWatchSlot = viewModel::watchAutomationSlot,
              onReportWatchedDomResult = viewModel::reportWatchedSlotDomResult,
              onReportWatchedPageLoaded = viewModel::reportWatchedSlotPageLoaded,
              onWatchedWebViewActiveChanged = viewModel::setWatchedWebViewActive,
              onReportWatchedPopunderResult = viewModel::reportWatchedPopunderResult,
              onNavigateToProxies = { navigateToTab(ROUTE_PROXIES) },
            )
          }

          composable(ROUTE_PROXIES) {
            ProxiesScreen(
              uiState = uiState,
              onAddProxy = viewModel::addProxy,
              onAddBulkProxies = viewModel::addBulkProxies,
              onSetActiveProxy = viewModel::setActiveProxy,
              onToggleAutoRotatePool = viewModel::toggleAutoRotatePool,
              onRotateNextNow = viewModel::rotateNextProxyNow,
              onTestProxy = viewModel::testProxy,
              onDeleteProxy = viewModel::deleteProxy,
            )
          }

          composable(ROUTE_LOGS) {
            LogsScreen(
              uiState = uiState,
              onClearLogs = viewModel::clearLogs,
            )
          }

          composable(
            route = ROUTE_INSPECTOR,
            arguments =
              listOf(
                navArgument("websiteId") {
                  type = NavType.LongType
                  defaultValue = -1L
                },
                navArgument("url") {
                  type = NavType.StringType
                  defaultValue = ""
                },
              ),
          ) { entry ->
            val websiteId = entry.arguments?.getLong("websiteId")?.takeIf { it > 0L }
            val url = Uri.decode(entry.arguments?.getString("url").orEmpty())
            val expectedZoneKey =
              uiState.websites.firstOrNull { it.id == websiteId }?.expectedZoneKey.orEmpty()

            InspectorScreen(
              websiteId = websiteId,
              initialUrl = url,
              expectedZoneKey = expectedZoneKey,
              activePhone = uiState.activePhone,
              allPhones = uiState.phoneProfiles,
              activeProxy = uiState.activeProxy,
              allProxies = uiState.proxies,
              testingProxyIds = uiState.testingProxyIds,
              onSelectPhone = viewModel::setActivePhone,
              onSelectProxy = viewModel::setActiveProxy,
              onAssignProxyToPhone = viewModel::assignProxyToPhone,
              onTestProxy = viewModel::testProxy,
              onRecordLiveCheck = viewModel::recordLiveCheckResult,
              onNavigateBack = { navController.popBackStack() },
            )
          }
        }
      }
    }
  }
}
