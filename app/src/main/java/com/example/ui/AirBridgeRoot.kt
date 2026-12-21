package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import kotlinx.coroutines.launch

private data class NavDestination(
  val tab: AppTab,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

private val Destinations =
  listOf(
    NavDestination(
      tab = AppTab.CONNECT,
      labelRes = R.string.nav_connect,
      selectedIcon = Icons.Rounded.QrCode2,
      unselectedIcon = Icons.Outlined.QrCode2,
      testTag = "nav_connect_tab",
    ),
    NavDestination(
      tab = AppTab.SEND,
      labelRes = R.string.nav_send,
      selectedIcon = Icons.Rounded.UploadFile,
      unselectedIcon = Icons.Outlined.UploadFile,
      testTag = "nav_send_tab",
    ),
    NavDestination(
      tab = AppTab.HISTORY,
      labelRes = R.string.nav_history,
      selectedIcon = Icons.Rounded.History,
      unselectedIcon = Icons.Outlined.History,
      testTag = "nav_history_tab",
    ),
  )

@Composable
fun AirBridgeRoot(viewModel: MainViewModel) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
  val serverStatus by viewModel.serverStatus.collectAsStateWithLifecycle()
  val pinConfig by viewModel.pinConfig.collectAsStateWithLifecycle()
  val activeTransfer by viewModel.activeTransfer.collectAsStateWithLifecycle()
  val sharedItems by viewModel.sharedItems.collectAsStateWithLifecycle()
  val filteredTransfers by viewModel.filteredTransfers.collectAsStateWithLifecycle()
  val allTransfers by viewModel.allTransfers.collectAsStateWithLifecycle()
  val historyFilter by viewModel.historyFilter.collectAsStateWithLifecycle()
  val isAddingFiles by viewModel.isAddingFiles.collectAsStateWithLifecycle()
  val stats by viewModel.stats.collectAsStateWithLifecycle()

  // Optional notification permission banner for API 33+
  var notifDismissed by rememberSaveable { mutableStateOf(false) }
  var notifGranted by remember {
    mutableStateOf(
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      } else {
        true
      }
    )
  }
  val notifLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      notifGranted = granted
      if (!granted) notifDismissed = true
    }

  // Zero-permission Android Photo Picker (Play Policy compliant)
  val photoPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
      if (uris.isNotEmpty()) viewModel.addFiles(uris)
    }

  // Zero-permission Storage Access Framework file picker (Play Policy compliant)
  val filePickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
      if (uris.isNotEmpty()) viewModel.addFiles(uris)
    }

  LaunchedEffect(Unit) {
    viewModel.uiMessages.collect { message ->
      snackbarHostState.showSnackbar(message)
    }
  }

  // Back button on secondary tabs returns cleanly to Connect home
  BackHandler(enabled = currentTab != AppTab.CONNECT) {
    viewModel.selectTab(AppTab.CONNECT)
  }

  val contentSlot: @Composable (Modifier) -> Unit = { contentModifier ->
    Crossfade(targetState = currentTab, label = "tab_crossfade", modifier = contentModifier) { tab ->
      when (tab) {
        AppTab.CONNECT -> {
          ConnectScreen(
            serverStatus = serverStatus,
            pinConfig = pinConfig,
            activeTransfer = activeTransfer,
            stats = stats,
            showNotificationBanner =
              Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notifGranted && !notifDismissed,
            onAllowNotifications = {
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
              }
            },
            onDismissNotifications = { notifDismissed = true },
            onToggleServer = viewModel::toggleServer,
            onRetryNetwork = viewModel::retryNetwork,
            onCopyUrl = { url ->
              viewModel.copyToClipboard(
                label = "AirBridge URL",
                value = url,
                toastMessage = context.getString(R.string.connect_copied),
              )
            },
            onPinEnabledChange = viewModel::setPinEnabled,
            onRegeneratePin = viewModel::regeneratePin,
            onOpenSendTab = { viewModel.selectTab(AppTab.SEND) },
            onOpenHistoryTab = { viewModel.selectTab(AppTab.HISTORY) },
          )
        }

        AppTab.SEND -> {
          SendScreen(
            sharedItems = sharedItems,
            isAddingFiles = isAddingFiles,
            onPickPhotos = {
              photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
              )
            },
            onPickFiles = { filePickerLauncher.launch(arrayOf("*/*")) },
            onAddNote = viewModel::addSharedNote,
            onCopyNote = { text ->
              viewModel.copyToClipboard(
                label = "Note",
                value = text,
                toastMessage = context.getString(R.string.history_copied_text),
              )
            },
            onRemoveItem = viewModel::removeSharedItem,
            onClearAll = viewModel::clearSharedQueue,
          )
        }

        AppTab.HISTORY -> {
          HistoryScreen(
            records = filteredTransfers,
            totalCount = allTransfers.size,
            filter = historyFilter,
            onSelectFilter = viewModel::setHistoryFilter,
            onCopyNote = { text ->
              viewModel.copyToClipboard(
                label = "Note",
                value = text,
                toastMessage = context.getString(R.string.history_copied_text),
              )
            },
            onDeleteItem = viewModel::deleteHistoryItem,
            onClearAll = viewModel::clearHistory,
            onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
          )
        }
      }
    }
  }

  BoxWithConstraints(
    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
  ) {
    val useRail = maxWidth >= 700.dp

    if (useRail) {
      Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing,
      ) { innerPadding ->
        Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
          NavigationRail(
            modifier = Modifier.fillMaxHeight(),
            containerColor = MaterialTheme.colorScheme.surface,
          ) {
            Destinations.forEach { dest ->
              val selected = currentTab == dest.tab
              NavigationRailItem(
                selected = selected,
                onClick = { viewModel.selectTab(dest.tab) },
                icon = {
                  NavIcon(
                    dest = dest,
                    selected = selected,
                    queuedCount = stats.queuedCount,
                  )
                },
                label = { Text(stringResource(dest.labelRes)) },
                modifier = Modifier.testTag(dest.testTag),
              )
            }
          }
          Box(modifier = Modifier.weight(1f).fillMaxHeight()) { contentSlot(Modifier.fillMaxSize()) }
        }
      }
    } else {
      Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            windowInsets = WindowInsets.navigationBars,
          ) {
            Destinations.forEach { dest ->
              val selected = currentTab == dest.tab
              NavigationBarItem(
                selected = selected,
                onClick = { viewModel.selectTab(dest.tab) },
                icon = {
                  NavIcon(
                    dest = dest,
                    selected = selected,
                    queuedCount = stats.queuedCount,
                  )
                },
                label = { Text(stringResource(dest.labelRes)) },
                modifier = Modifier.testTag(dest.testTag),
              )
            }
          }
        },
      ) { innerPadding ->
        contentSlot(Modifier.fillMaxSize().padding(innerPadding))
      }
    }
  }
}

@Composable
private fun NavIcon(dest: NavDestination, selected: Boolean, queuedCount: Int) {
  val iconVector = if (selected) dest.selectedIcon else dest.unselectedIcon
  if (dest.tab == AppTab.SEND && queuedCount > 0) {
    BadgedBox(badge = { Badge { Text(queuedCount.toString()) } }) {
      Icon(iconVector, contentDescription = stringResource(dest.labelRes))
    }
  } else {
    Icon(iconVector, contentDescription = stringResource(dest.labelRes))
  }
}
