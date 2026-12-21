package com.example.ui

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.server.ActiveTransfer
import com.example.server.PinConfig
import com.example.server.ServerStatus
import com.example.ui.theme.MonoFontFamily
import com.example.util.QrCodeGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ConnectScreen(
  serverStatus: ServerStatus,
  pinConfig: PinConfig,
  activeTransfer: ActiveTransfer?,
  stats: TransferStats,
  showNotificationBanner: Boolean,
  onAllowNotifications: () -> Unit,
  onDismissNotifications: () -> Unit,
  onToggleServer: () -> Unit,
  onRetryNetwork: () -> Unit,
  onCopyUrl: (String) -> Unit,
  onPinEnabledChange: (Boolean) -> Unit,
  onRegeneratePin: () -> Unit,
  onOpenSendTab: () -> Unit,
  onOpenHistoryTab: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var tipsExpanded by rememberSaveable { mutableStateOf(false) }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 620.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Header bar
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column {
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = stringResource(R.string.device_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          StatusPill(
            label =
              when (serverStatus) {
                is ServerStatus.Running -> stringResource(R.string.status_live)
                is ServerStatus.Starting -> stringResource(R.string.status_starting)
                is ServerStatus.NoNetwork -> stringResource(R.string.status_no_wifi)
                is ServerStatus.Stopped -> stringResource(R.string.status_stopped)
              },
            isActive = serverStatus is ServerStatus.Running,
            isWarning = serverStatus is ServerStatus.NoNetwork,
          )
        }
      }

      // Optional notification permission banner (API 33+)
      if (showNotificationBanner) {
        item {
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
              Spacer(Modifier.width(10.dp))
              Text(
                text = stringResource(R.string.notif_permission_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f),
              )
              TextButton(
                onClick = onDismissNotifications,
                modifier = Modifier.testTag("notif_dismiss_button"),
              ) {
                Text(stringResource(R.string.notif_permission_dismiss))
              }
              TextButton(
                onClick = onAllowNotifications,
                modifier = Modifier.testTag("notif_allow_button"),
              ) {
                Text(stringResource(R.string.notif_permission_allow))
              }
            }
          }
        }
      }

      // Active live transfer progress
      item { ActiveTransferBanner(transfer = activeTransfer) }

      // Primary Hero Card
      item {
        when (serverStatus) {
          is ServerStatus.Running -> {
            RunningHeroCard(
              status = serverStatus,
              onCopyUrl = { onCopyUrl(serverStatus.url) },
              onShareUrl = {
                val share =
                  Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, serverStatus.url)
                  }
                context.startActivity(
                  Intent.createChooser(share, context.getString(R.string.connect_share_chooser))
                )
              },
              onStopServer = onToggleServer,
            )
          }

          is ServerStatus.NoNetwork -> {
            NoNetworkHeroCard(onRetry = onRetryNetwork)
          }

          is ServerStatus.Starting -> {
            Card(
              shape = MaterialTheme.shapes.extraLarge,
              colors =
                CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(14.dp))
                Text(
                  text = stringResource(R.string.status_starting),
                  style = MaterialTheme.typography.titleMedium,
                )
              }
            }
          }

          is ServerStatus.Stopped -> {
            StoppedHeroCard(onStartServer = onToggleServer)
          }
        }
      }

      // Stats strip (tappable shortcuts)
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          StatTile(
            label = stringResource(R.string.connect_stats_queued),
            value = stats.queuedCount.toString(),
            accent = MaterialTheme.colorScheme.primary,
            modifier =
              Modifier.weight(1f)
                .clip(MaterialTheme.shapes.medium)
                .clickable(onClick = onOpenSendTab)
                .testTag("stat_queued_tile"),
          )
          StatTile(
            label = stringResource(R.string.connect_stats_received),
            value = stats.receivedCount.toString(),
            accent = MaterialTheme.colorScheme.secondary,
            modifier =
              Modifier.weight(1f)
                .clip(MaterialTheme.shapes.medium)
                .clickable(onClick = onOpenHistoryTab)
                .testTag("stat_received_tile"),
          )
          StatTile(
            label = stringResource(R.string.connect_stats_sent),
            value = stats.sentCount.toString(),
            accent = MaterialTheme.colorScheme.onSurface,
            modifier =
              Modifier.weight(1f)
                .clip(MaterialTheme.shapes.medium)
                .clickable(onClick = onOpenHistoryTab)
                .testTag("stat_sent_tile"),
          )
        }
      }

      // Optional 4-digit PIN lock card
      item {
        Card(
          shape = MaterialTheme.shapes.large,
          colors =
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
          modifier =
            Modifier.fillMaxWidth()
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier =
                  Modifier.size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.Lock,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(20.dp),
                )
              }
              Spacer(Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(R.string.connect_pin_title),
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = stringResource(R.string.connect_pin_subtitle),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = pinConfig.enabled,
                onCheckedChange = onPinEnabledChange,
                modifier = Modifier.testTag("pin_lock_switch"),
              )
            }

            AnimatedVisibility(
              visible = pinConfig.enabled,
              enter = expandVertically(),
              exit = shrinkVertically(),
            ) {
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .padding(top = 14.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = pinConfig.code.toCharArray().joinToString("  "),
                  style =
                    MaterialTheme.typography.headlineMedium.copy(
                      fontFamily = MonoFontFamily,
                      letterSpacing = 2.sp,
                    ),
                  color = MaterialTheme.colorScheme.primary,
                )
                FilledTonalButton(
                  onClick = onRegeneratePin,
                  modifier = Modifier.testTag("pin_regenerate_button"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(Modifier.width(6.dp))
                  Text(stringResource(R.string.connect_pin_regenerate))
                }
              }
            }
          }
        }
      }

      // Expandable iPhone 5s quick tips
      item {
        Card(
          shape = MaterialTheme.shapes.large,
          colors =
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
          modifier =
            Modifier.fillMaxWidth()
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
              .clip(MaterialTheme.shapes.large)
              .clickable { tipsExpanded = !tipsExpanded }
              .testTag("iphone_tips_card"),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = stringResource(R.string.connect_tips_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              IconButton(
                onClick = { tipsExpanded = !tipsExpanded },
                modifier = Modifier.testTag("iphone_tips_toggle"),
              ) {
                Icon(
                  imageVector =
                    if (tipsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                  contentDescription = stringResource(R.string.connect_tips_title),
                )
              }
            }
            AnimatedVisibility(visible = tipsExpanded) {
              Column(
                modifier = Modifier.padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                TipRow(stringResource(R.string.connect_tips_step1))
                TipRow(stringResource(R.string.connect_tips_step2))
                TipRow(stringResource(R.string.connect_tips_step3))
                TipRow(stringResource(R.string.connect_tips_step4))
              }
            }
          }
        }
      }

      item { Spacer(Modifier.height(8.dp)) }
    }
  }
}

@Composable
private fun TipRow(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )
}

@Composable
private fun RunningHeroCard(
  status: ServerStatus.Running,
  onCopyUrl: () -> Unit,
  onShareUrl: () -> Unit,
  onStopServer: () -> Unit,
) {
  val qrBitmap by
    produceState<Bitmap?>(initialValue = null, status.url) {
      value = withContext(Dispatchers.Default) { QrCodeGenerator.createQrBitmap(status.url, 512) }
    }

  val primary = MaterialTheme.colorScheme.primary
  val heroStart = Color(0xFF1D4ED8)
  val heroEnd = Color(0xFF0F2B6B)

  Card(
    shape = MaterialTheme.shapes.extraLarge,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    modifier =
      Modifier.fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.extraLarge),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      // Deep cobalt signal header with subtle concentric radar arcs
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .background(Brush.linearGradient(listOf(heroStart, heroEnd)))
            .padding(horizontal = 20.dp, vertical = 20.dp)
      ) {
        Canvas(modifier = Modifier.matchParentSize()) {
          val center = Offset(size.width * 0.92f, size.height * 0.15f)
          listOf(55.dp, 105.dp, 155.dp).forEach { radius ->
            drawCircle(
              color = Color.White.copy(alpha = 0.08f),
              radius = radius.toPx(),
              center = center,
              style = Stroke(width = 1.5.dp.toPx()),
            )
          }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
          Text(
            text = stringResource(R.string.connect_hero_label),
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFBFDBFE),
          )
          Spacer(Modifier.height(6.dp))
          Text(
            text = status.url,
            style =
              MaterialTheme.typography.headlineSmall.copy(
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
              ),
            color = Color.White,
            textAlign = TextAlign.Center,
          )
          Spacer(Modifier.height(10.dp))
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (status.isHotspot) {
              MiniBadge("Hotspot active")
            } else {
              MiniBadge("Wi-Fi LAN")
            }
            if (status.bonjourActive) {
              MiniBadge("Bonjour ready")
            }
          }
        }
      }

      // Scannable QR code area
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = Color.White,
          shadowElevation = 2.dp,
          modifier =
            Modifier.size(196.dp)
              .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(18.dp))
              .padding(10.dp),
        ) {
          if (qrBitmap != null) {
            Image(
              bitmap = qrBitmap!!.asImageBitmap(),
              contentDescription = stringResource(R.string.connect_qr_desc),
              modifier = Modifier.fillMaxSize(),
            )
          } else {
            Box(contentAlignment = Alignment.Center) {
              CircularProgressIndicator(modifier = Modifier.size(28.dp), color = primary)
            }
          }
        }
        Spacer(Modifier.height(12.dp))
        Text(
          text = stringResource(R.string.connect_qr_hint),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Button(
            onClick = onCopyUrl,
            modifier = Modifier.weight(1f).height(48.dp).testTag("copy_url_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.ContentCopy,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.connect_copy_url))
          }
          FilledTonalButton(
            onClick = onShareUrl,
            modifier = Modifier.weight(1f).height(48.dp).testTag("share_url_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Share,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.connect_share_url))
          }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
          onClick = onStopServer,
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("stop_server_button"),
          colors =
            ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) {
          Icon(
            imageVector = Icons.Rounded.PowerSettingsNew,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text(stringResource(R.string.connect_stop_server))
        }
      }
    }
  }
}

@Composable
private fun MiniBadge(text: String) {
  Surface(
    shape = CircleShape,
    color = Color.White.copy(alpha = 0.16f),
    modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = Color.White,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
    )
  }
}

@Composable
private fun NoNetworkHeroCard(onRetry: () -> Unit) {
  EmptyStateCard(
    icon = Icons.Rounded.WifiOff,
    title = stringResource(R.string.connect_no_wifi_title),
    body = stringResource(R.string.connect_no_wifi_body),
    action = {
      Button(onClick = onRetry, modifier = Modifier.height(48.dp).testTag("retry_network_button")) {
        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.connect_retry))
      }
    },
  )
}

@Composable
private fun StoppedHeroCard(onStartServer: () -> Unit) {
  EmptyStateCard(
    icon = Icons.Rounded.Wifi,
    title = stringResource(R.string.status_stopped),
    body = stringResource(R.string.connect_qr_hint),
    action = {
      Button(
        onClick = onStartServer,
        modifier = Modifier.height(48.dp).testTag("start_server_button"),
      ) {
        Icon(
          Icons.Rounded.PowerSettingsNew,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.connect_start_server))
      }
    },
  )
}
