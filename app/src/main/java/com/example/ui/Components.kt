package com.example.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.TextSnippet
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.TransferDirection
import com.example.data.TransferKind
import com.example.server.ActiveTransfer
import com.example.ui.theme.FileAudioTint
import com.example.ui.theme.FileDocTint
import com.example.ui.theme.FileNoteTint
import com.example.ui.theme.FilePhotoTint
import com.example.ui.theme.FileVideoTint
import com.example.ui.theme.MonoFontFamily
import com.example.util.NetworkUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun StatusPill(
  label: String,
  isActive: Boolean,
  isWarning: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val bg =
    when {
      isActive -> MaterialTheme.colorScheme.secondaryContainer
      isWarning -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f)
      else -> MaterialTheme.colorScheme.surfaceVariant
    }
  val fg =
    when {
      isActive -> MaterialTheme.colorScheme.onSecondaryContainer
      isWarning -> MaterialTheme.colorScheme.tertiary
      else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
  val dotColor =
    when {
      isActive -> MaterialTheme.colorScheme.secondary
      isWarning -> MaterialTheme.colorScheme.tertiary
      else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

  val pulse =
    if (isActive) {
      val transition = rememberInfiniteTransition(label = "live_pulse")
      val alpha by
        transition.animateFloat(
          initialValue = 1f,
          targetValue = 0.35f,
          animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
          label = "dot_alpha",
        )
      alpha
    } else {
      1f
    }

  Surface(
    shape = CircleShape,
    color = bg,
    modifier = modifier.border(1.dp, fg.copy(alpha = 0.18f), CircleShape),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(modifier = Modifier.size(8.dp).alpha(pulse).clip(CircleShape).background(dotColor))
      Spacer(Modifier.width(7.dp))
      Text(text = label, style = MaterialTheme.typography.labelMedium, color = fg)
    }
  }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
  Text(
    text = text.uppercase(),
    style = MaterialTheme.typography.labelSmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = modifier,
  )
}

@Composable
fun ActiveTransferBanner(transfer: ActiveTransfer?, modifier: Modifier = Modifier) {
  AnimatedVisibility(
    visible = transfer != null,
    enter = fadeIn() + expandVertically(),
    exit = fadeOut() + shrinkVertically(),
    modifier = modifier,
  ) {
    transfer?.let { active ->
      val isReceiving = active.direction == TransferDirection.RECEIVED
      val accent =
        if (isReceiving) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
      Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier =
          Modifier.fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.35f), MaterialTheme.shapes.large),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
              modifier =
                Modifier.size(36.dp).clip(CircleShape).background(accent.copy(alpha = 0.14f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector =
                  if (isReceiving) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp),
              )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text =
                  stringResource(
                    if (isReceiving) R.string.connect_receiving else R.string.connect_sending
                  ) + " • ${active.remoteDevice}",
                style = MaterialTheme.typography.labelMedium,
                color = accent,
              )
              Text(
                text = active.fileName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Text(
              text =
                if (active.totalBytes > 0) "${(active.progress * 100).toInt()}%"
                else NetworkUtils.formatBytes(active.bytesTransferred),
              style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          Spacer(Modifier.height(10.dp))
          if (active.totalBytes > 0) {
            LinearProgressIndicator(
              progress = { active.progress },
              modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
              color = accent,
              trackColor = accent.copy(alpha = 0.16f),
            )
          } else {
            LinearProgressIndicator(
              modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
              color = accent,
              trackColor = accent.copy(alpha = 0.16f),
            )
          }
          Spacer(Modifier.height(6.dp))
          Text(
            text =
              if (active.totalBytes > 0) {
                "${NetworkUtils.formatBytes(active.bytesTransferred)} / ${NetworkUtils.formatBytes(active.totalBytes)}"
              } else {
                NetworkUtils.formatBytes(active.bytesTransferred)
              },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
fun FileTypeBadge(
  mimeType: String,
  kind: TransferKind,
  cachedFilePath: String? = null,
  modifier: Modifier = Modifier,
) {
  val thumbnail by
    produceState<Bitmap?>(initialValue = null, cachedFilePath, mimeType, kind) {
      if (kind == TransferKind.FILE && NetworkUtils.isImageMime(mimeType) && cachedFilePath != null) {
        value =
          withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(cachedFilePath, bounds)
                var sample = 1
                while (bounds.outWidth / sample > 144 || bounds.outHeight / sample > 144) {
                  sample *= 2
                }
                BitmapFactory.decodeFile(
                  cachedFilePath,
                  BitmapFactory.Options().apply { inSampleSize = sample },
                )
              }
              .getOrNull()
          }
      } else {
        value = null
      }
    }

  val (icon, tint) = resolveFileVisual(mimeType, kind)
  Box(
    modifier =
      modifier
        .size(46.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(tint.copy(alpha = 0.12f)),
    contentAlignment = Alignment.Center,
  ) {
    if (thumbnail != null) {
      Image(
        bitmap = thumbnail!!.asImageBitmap(),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)),
      )
    } else {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(22.dp),
      )
    }
  }
}

private fun resolveFileVisual(mimeType: String, kind: TransferKind): Pair<ImageVector, Color> {
  if (kind == TransferKind.NOTE) return Icons.Rounded.TextSnippet to FileNoteTint
  return when {
    NetworkUtils.isImageMime(mimeType) -> Icons.Rounded.Image to FilePhotoTint
    NetworkUtils.isVideoMime(mimeType) -> Icons.Rounded.VideoFile to FileVideoTint
    NetworkUtils.isAudioMime(mimeType) -> Icons.Rounded.AudioFile to FileAudioTint
    mimeType.contains("zip") || mimeType.contains("compressed") || mimeType.contains("tar") ->
      Icons.Rounded.FolderZip to FileAudioTint
    mimeType.contains("pdf") || mimeType.startsWith("text/") || mimeType.contains("document") ->
      Icons.Rounded.Description to FileDocTint
    else -> Icons.AutoMirrored.Rounded.InsertDriveFile to FileDocTint
  }
}

@Composable
fun EmptyStateCard(
  icon: ImageVector,
  title: String,
  body: String,
  modifier: Modifier = Modifier,
  action: (@Composable () -> Unit)? = null,
) {
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    modifier =
      modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Box(
        modifier =
          Modifier.size(60.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(28.dp),
        )
      }
      Spacer(Modifier.height(14.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(6.dp))
      Text(
        text = body,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      if (action != null) {
        Spacer(Modifier.height(16.dp))
        action()
      }
    }
  }
}

fun formatRelativeTime(timestampMs: Long): String {
  val diff = (System.currentTimeMillis() - timestampMs).coerceAtLeast(0L)
  val sec = diff / 1000
  val min = sec / 60
  val hr = min / 60
  val days = hr / 24
  return when {
    sec < 60 -> "Just now"
    min < 60 -> "${min}m ago"
    hr < 24 -> "${hr}h ago"
    days == 1L -> "Yesterday"
    days < 7 -> "${days}d ago"
    else -> {
      java.text.SimpleDateFormat("MMM d", java.util.Locale.getDefault())
        .format(java.util.Date(timestampMs))
    }
  }
}

@Composable
fun StatTile(
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainer,
    modifier =
      modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        color = accent,
      )
      Spacer(Modifier.height(2.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
