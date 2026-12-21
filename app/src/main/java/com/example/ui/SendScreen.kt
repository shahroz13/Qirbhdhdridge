package com.example.ui

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SharedItemEntity
import com.example.data.TransferKind
import com.example.util.NetworkUtils

@Composable
fun SendScreen(
  sharedItems: List<SharedItemEntity>,
  isAddingFiles: Boolean,
  onPickPhotos: () -> Unit,
  onPickFiles: () -> Unit,
  onAddNote: (String) -> Unit,
  onCopyNote: (String) -> Unit,
  onRemoveItem: (SharedItemEntity) -> Unit,
  onClearAll: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showNoteDialog by remember { mutableStateOf(false) }

  val files = remember(sharedItems) { sharedItems.filter { it.kind == TransferKind.FILE } }
  val notes = remember(sharedItems) { sharedItems.filter { it.kind == TransferKind.NOTE } }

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
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.send_title),
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = stringResource(R.string.send_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (sharedItems.isNotEmpty()) {
            TextButton(
              onClick = onClearAll,
              modifier = Modifier.testTag("clear_queue_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.DeleteSweep,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(4.dp))
              Text(stringResource(R.string.send_clear_all))
            }
          }
        }
      }

      // Action picker buttons
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Button(
            onClick = onPickPhotos,
            modifier = Modifier.weight(1f).height(50.dp).testTag("pick_photos_button"),
          ) {
            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.send_add_photos))
          }
          FilledTonalButton(
            onClick = onPickFiles,
            modifier = Modifier.weight(1f).height(50.dp).testTag("pick_files_button"),
          ) {
            Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.send_add_files))
          }
        }
      }

      item {
        OutlinedButton(
          onClick = { showNoteDialog = true },
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("add_note_button"),
        ) {
          Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(20.dp))
          Spacer(Modifier.width(8.dp))
          Text(stringResource(R.string.send_add_note))
        }
      }

      item {
        AnimatedVisibility(visible = isAddingFiles) {
          LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
      }

      if (sharedItems.isEmpty() && !isAddingFiles) {
        item {
          EmptyStateCard(
            icon = Icons.Rounded.UploadFile,
            title = stringResource(R.string.send_empty_title),
            body = stringResource(R.string.send_empty_body),
          )
        }
      }

      if (files.isNotEmpty()) {
        item {
          SectionLabel(
            text = "${stringResource(R.string.send_files_header)} (${files.size})",
            modifier = Modifier.padding(top = 4.dp),
          )
        }
        items(files, key = { it.id }) { item ->
          SharedFileRow(item = item, onRemove = { onRemoveItem(item) })
        }
      }

      if (notes.isNotEmpty()) {
        item {
          SectionLabel(
            text = "${stringResource(R.string.send_notes_header)} (${notes.size})",
            modifier = Modifier.padding(top = 6.dp),
          )
        }
        items(notes, key = { it.id }) { item ->
          SharedNoteRow(
            item = item,
            onCopy = { item.noteText?.let(onCopyNote) },
            onRemove = { onRemoveItem(item) },
          )
        }
      }

      item { Spacer(Modifier.height(10.dp)) }
    }
  }

  if (showNoteDialog) {
    SendNoteDialog(
      onDismiss = { showNoteDialog = false },
      onConfirm = { text ->
        showNoteDialog = false
        onAddNote(text)
      },
    )
  }
}

@Composable
private fun SharedFileRow(item: SharedItemEntity, onRemove: () -> Unit) {
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    modifier =
      Modifier.fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      FileTypeBadge(
        mimeType = item.mimeType,
        kind = item.kind,
        cachedFilePath = item.cachedFilePath,
      )
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = item.displayName,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = NetworkUtils.formatBytes(item.sizeBytes),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (item.downloadCount > 0) {
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
              Text(
                text = stringResource(R.string.send_downloads_count, item.downloadCount),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
          }
        }
      }
      IconButton(
        onClick = onRemove,
        modifier = Modifier.testTag("remove_shared_${item.id}"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Close,
          contentDescription = stringResource(R.string.send_remove),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp),
        )
      }
    }
  }
}

@Composable
private fun SharedNoteRow(
  item: SharedItemEntity,
  onCopy: () -> Unit,
  onRemove: () -> Unit,
) {
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    modifier =
      Modifier.fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      FileTypeBadge(mimeType = item.mimeType, kind = TransferKind.NOTE)
      Spacer(Modifier.width(12.dp))
      Text(
        text = item.noteText.orEmpty(),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      IconButton(onClick = onCopy, modifier = Modifier.testTag("copy_note_${item.id}")) {
        Icon(
          imageVector = Icons.Rounded.ContentCopy,
          contentDescription = stringResource(R.string.send_copy_note),
          modifier = Modifier.size(18.dp),
        )
      }
      IconButton(onClick = onRemove, modifier = Modifier.testTag("remove_note_${item.id}")) {
        Icon(
          imageVector = Icons.Rounded.Close,
          contentDescription = stringResource(R.string.send_remove),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp),
        )
      }
    }
  }
}

@Composable
private fun SendNoteDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
  var text by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.send_note_dialog_title)) },
    text = {
      OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        placeholder = { Text(stringResource(R.string.send_note_placeholder)) },
        minLines = 3,
        maxLines = 6,
        modifier = Modifier.fillMaxWidth().testTag("note_dialog_input"),
      )
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(text.trim()) },
        enabled = text.isNotBlank(),
        modifier = Modifier.testTag("note_dialog_confirm"),
      ) {
        Text(stringResource(R.string.send_note_confirm))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, modifier = Modifier.testTag("note_dialog_cancel")) {
        Text(stringResource(R.string.send_note_cancel))
      }
    },
  )
}
