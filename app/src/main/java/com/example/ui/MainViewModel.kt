package com.example.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AirBridgeApp
import com.example.data.SharedItemEntity
import com.example.data.TransferDirection
import com.example.data.TransferRecord
import com.example.server.ActiveTransfer
import com.example.server.PinConfig
import com.example.server.ServerStatus
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppTab {
  CONNECT,
  SEND,
  HISTORY,
}

enum class HistoryFilter {
  ALL,
  RECEIVED,
  SENT,
}

data class TransferStats(val queuedCount: Int = 0, val receivedCount: Int = 0, val sentCount: Int = 0)

class MainViewModel(application: Application) : AndroidViewModel(application) {
  private val app = application as AirBridgeApp
  private val repository = app.repository
  private val serverManager = app.serverManager

  private val _currentTab = MutableStateFlow(AppTab.CONNECT)
  val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

  private val _historyFilter = MutableStateFlow(HistoryFilter.ALL)
  val historyFilter: StateFlow<HistoryFilter> = _historyFilter.asStateFlow()

  private val _isAddingFiles = MutableStateFlow(false)
  val isAddingFiles: StateFlow<Boolean> = _isAddingFiles.asStateFlow()

  private val _uiMessages = MutableSharedFlow<String>(extraBufferCapacity = 16)
  val uiMessages: SharedFlow<String> = _uiMessages.asSharedFlow()

  val serverStatus: StateFlow<ServerStatus> = serverManager.status
  val pinConfig: StateFlow<PinConfig> = serverManager.pinConfig
  val activeTransfer: StateFlow<ActiveTransfer?> = serverManager.activeTransfer

  val sharedItems: StateFlow<List<SharedItemEntity>> =
    repository.sharedItems.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val allTransfers: StateFlow<List<TransferRecord>> =
    repository.transfers.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val filteredTransfers: StateFlow<List<TransferRecord>> =
    combine(allTransfers, _historyFilter) { items, filter ->
        when (filter) {
          HistoryFilter.ALL -> items
          HistoryFilter.RECEIVED -> items.filter { it.direction == TransferDirection.RECEIVED }
          HistoryFilter.SENT -> items.filter { it.direction == TransferDirection.SENT }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
      )

  val stats: StateFlow<TransferStats> =
    combine(sharedItems, allTransfers) { queued, history ->
        TransferStats(
          queuedCount = queued.size,
          receivedCount = history.count { it.direction == TransferDirection.RECEIVED },
          sentCount = history.count { it.direction == TransferDirection.SENT },
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TransferStats(),
      )

  init {
    viewModelScope.launch {
      serverManager.events.collect { msg -> _uiMessages.tryEmit(msg) }
    }
    serverManager.startServer(withForegroundService = true)
  }

  fun selectTab(tab: AppTab) {
    _currentTab.value = tab
  }

  fun setHistoryFilter(filter: HistoryFilter) {
    _historyFilter.value = filter
  }

  fun toggleServer() {
    when (serverStatus.value) {
      is ServerStatus.Running -> serverManager.stopServer()
      is ServerStatus.Starting -> Unit
      is ServerStatus.Stopped,
      is ServerStatus.NoNetwork -> serverManager.startServer(withForegroundService = true)
    }
  }

  fun retryNetwork() {
    serverManager.refreshNetwork()
  }

  fun setPinEnabled(enabled: Boolean) {
    serverManager.setPinEnabled(enabled)
  }

  fun regeneratePin() {
    serverManager.regeneratePin()
  }

  fun addFiles(uris: List<Uri>, navigateToSend: Boolean = false) {
    if (uris.isEmpty()) return
    viewModelScope.launch {
      _isAddingFiles.value = true
      var added = 0
      for (uri in uris) {
        if (repository.addSharedFileFromUri(uri) != null) added++
      }
      _isAddingFiles.value = false
      if (added > 0) {
        _uiMessages.tryEmit("Added $added item(s) ready for iPhone 5s")
        if (navigateToSend) _currentTab.value = AppTab.SEND
      } else {
        _uiMessages.tryEmit("Couldn't read selected file(s)")
      }
    }
  }

  fun addSharedNote(text: String) {
    if (text.isBlank()) return
    viewModelScope.launch {
      repository.addSharedNote(text)
      _uiMessages.tryEmit("Note ready for iPhone 5s")
    }
  }

  fun removeSharedItem(item: SharedItemEntity) {
    viewModelScope.launch { repository.removeSharedItem(item) }
  }

  fun clearSharedQueue() {
    viewModelScope.launch { repository.clearSharedItems() }
  }

  fun deleteHistoryItem(record: TransferRecord) {
    viewModelScope.launch { repository.deleteTransfer(record.id) }
  }

  fun clearHistory() {
    viewModelScope.launch { repository.clearTransfers() }
  }

  fun copyToClipboard(label: String, value: String, toastMessage: String) {
    val cb = app.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cb?.setPrimaryClip(ClipData.newPlainText(label, value))
    _uiMessages.tryEmit(toastMessage)
  }
}
