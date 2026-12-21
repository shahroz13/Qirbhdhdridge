package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.TransferDirection
import com.example.data.TransferKind
import com.example.data.TransferRecord
import com.example.util.NetworkUtils

@Composable
fun HistoryScreen(
  records: List<TransferRecord>,
  totalCount: Int,
  filter: HistoryFilter,
  onSelectFilter: (HistoryFilter) -> Unit,
  onCopyNote: (String) -> Unit,
  onDeleteItem: (TransferRecord) -> Unit,
  onClearAll: () -> Unit,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var confirmClear by remember { mutableStateOf(false) }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 620.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.history_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          if (totalCount > 0) {
            TextButton(
              onClick = { confirmClear = true },
              modifier = Modifier.testTag("clear_history_button"),
            ) {
              Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text(stringResource(R.string.history_clear))
            }
          }
        }
      }

      item {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = filter == HistoryFilter.ALL,
            onClick = { onSelectFilter(HistoryFilter.ALL) },
            label = { Text(stringResource(R.string.history_filter_all)) },
            modifier = Modifier.testTag("filter_all_chip"),
          )
          FilterChip(
            selected = filter == HistoryFilter.RECEIVED,
            onClick = { onSelectFilter(HistoryFilter.RECEIVED) },
            label = { Text(stringResource(R.string.history_filter_received)) },
            leadingIcon = {
              Icon(Icons.Rounded.ArrowDownward, contentDescription = null, modifier = Modifier.size(16.dp))
            },
            modifier = Modifier.testTag("filter_received_chip"),
          )
          FilterChip(
            selected = filter == HistoryFilter.SENT,
            onClick = { onSelectFilter(HistoryFilter.SENT) },
            label = { Text(stringResource(R.string.history_filter_sent)) },
            leadingIcon = {
              Icon(Icons.Rounded.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp))
            },
            modifier = Modifier.testTag("filter_sent_chip"),
          )
        }
      }

      if (records.isEmpty()) {
        item {
          EmptyStateCard(
            icon = Icons.Rounded.History,
            title = stringResource(R.string.history_empty_title),
            body = stringResource(R.string.history_empty_body),
          )
        }
      } else {
        items(records, key = { it.id }) { record ->
          HistoryRecordCard(
            record = record,
            onOpen = {
              val uriStr = record.localUriString ?: return@HistoryRecordCard
              val openIntent =
                Intent(Intent.ACTION_VIEW).apply {
                  setDataAndType(Uri.parse(uriStr), record.mimeType)
                  addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
              runCatching { context.startActivity(openIntent) }
                .onFailure { onShowMessage(context.getString(R.string.history_open_failed)) }
            },
            onShare = {
              if (record.kind == TransferKind.NOTE && !record.noteText.isNullOrBlank()) {
                val share =
                  Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, record.noteText)
                  }
                context.startActivity(Intent.createChooser(share, null))
              } else {
                val uriStr = record.localUriString ?: return@HistoryRecordCard
                val share =
                  Intent(Intent.ACTION_SEND).apply {
                    type = record.mimeType
                    putExtra(Intent.EXTRA_STREAM, Uri.parse(uriStr))
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                  }
                runCatching { context.startActivity(Intent.createChooser(share, null)) }
                  .onFailure { onShowMessage(context.getString(R.string.history_open_failed)) }
              }
            },
            onCopy = { record.noteText?.let(onCopyNote) },
            onDelete = { onDeleteItem(record) },
          )
        }
      }

      item { Spacer(Modifier.height(10.dp)) }
    }
  }

  if (confirmClear) {
    AlertDialog(
      onDismissRequest = { confirmClear = false },
      title = { Text(stringResource(R.string.history_clear_title)) },
      text = { Text(stringResource(R.string.history_clear_body)) },
      confirmButton = {
        Button(
          onClick = {
            confirmClear = false
            onClearAll()
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.testTag("confirm_clear_history_button"),
        ) {
          Text(stringResource(R.string.history_confirm_clear))
        }
      },
      dismissButton = {
        TextButton(onClick = { confirmClear = false }) {
          Text(stringResource(R.string.send_note_cancel))
        }
      },
    )
  }
}

@Composable
private fun HistoryRecordCard(
  record: TransferRecord,
  onOpen: () -> Unit,
  onShare: () -> Unit,
  onCopy: () -> Unit,
  onDelete: () -> Unit,
) {
  val isReceived = record.direction == TransferDirection.RECEIVED
  val dirColor =
    if (isReceived) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
  val dirBg =
    if (isReceived) MaterialTheme.colorScheme.secondaryContainer
    else MaterialTheme.colorScheme.primaryContainer

  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    modifier =
      Modifier.fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
  ) {
    Column(modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 6.dp, end = 6.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        FileTypeBadge(mimeType = record.mimeType, kind = record.kind)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = record.displayName,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Spacer(Modifier.height(3.dp))
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(shape = RoundedCornerShape(6.dp), color = dirBg) {
              Text(
                text =
                  stringResource(
                    if (isReceived) R.string.history_direction_received
                    else R.string.history_direction_sent
                  ),
                style = MaterialTheme.typography.labelSmall,
                color = dirColor,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
            Text(
              text = NetworkUtils.formatBytes(record.sizeBytes),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = formatRelativeTime(record.timestamp),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Spacer(Modifier.height(2.dp))
          Text(
            text =
              if (isReceived && record.kind == TransferKind.FILE) {
                "${record.remoteDevice} • ${stringResource(R.string.history_saved_to_downloads)}"
              } else {
                record.remoteDevice
              },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      if (record.kind == TransferKind.NOTE && !record.noteText.isNullOrBlank()) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier = Modifier.fillMaxWidth().padding(top = 8.dp, end = 8.dp),
        ) {
          Text(
            text = record.noteText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(10.dp),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (record.kind == TransferKind.NOTE) {
          IconButton(onClick = onCopy, modifier = Modifier.testTag("history_copy_${record.id}")) {
            Icon(
              Icons.Rounded.ContentCopy,
              contentDescription = stringResource(R.string.history_copy),
              modifier = Modifier.size(18.dp),
            )
          }
        } else if (!record.localUriString.isNullOrBlank()) {
          IconButton(onClick = onOpen, modifier = Modifier.testTag("history_open_${record.id}")) {
            Icon(
              Icons.AutoMirrored.Rounded.OpenInNew,
              contentDescription = stringResource(R.string.history_open),
              modifier = Modifier.size(18.dp),
            )
          }
        }
        if (record.kind == TransferKind.NOTE || !record.localUriString.isNullOrBlank()) {
          IconButton(onClick = onShare, modifier = Modifier.testTag("history_share_${record.id}")) {
            Icon(
              Icons.Rounded.Share,
              contentDescription = stringResource(R.string.history_share),
              modifier = Modifier.size(18.dp),
            )
          }
        }
        IconButton(onClick = onDelete, modifier = Modifier.testTag("history_delete_${record.id}")) {
          Icon(
            Icons.Rounded.DeleteOutline,
            contentDescription = stringResource(R.string.history_delete),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(19.dp),
          )
        }
      }
    }
  }
}
