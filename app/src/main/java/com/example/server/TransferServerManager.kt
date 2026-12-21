package com.example.server

import android.content.Context
import android.content.Intent
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import com.example.data.TransferRepository
import com.example.util.NetworkUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface ServerStatus {
  data object Stopped : ServerStatus

  data object Starting : ServerStatus

  data object NoNetwork : ServerStatus

  data class Running(
    val ipAddress: String,
    val port: Int,
    val url: String,
    val isHotspot: Boolean,
    val bonjourActive: Boolean,
  ) : ServerStatus
}

data class PinConfig(val enabled: Boolean = false, val code: String = NetworkUtils.generatePin())

class TransferServerManager(
  private val context: Context,
  private val repository: TransferRepository,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val _status = MutableStateFlow<ServerStatus>(ServerStatus.Stopped)
  val status: StateFlow<ServerStatus> = _status.asStateFlow()

  private val _pinConfig = MutableStateFlow(PinConfig())
  val pinConfig: StateFlow<PinConfig> = _pinConfig.asStateFlow()

  private val _activeTransfer = MutableStateFlow<ActiveTransfer?>(null)
  val activeTransfer: StateFlow<ActiveTransfer?> = _activeTransfer.asStateFlow()

  private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
  val events: SharedFlow<String> = _events.asSharedFlow()

  private val nsdManager: NsdManager? =
    context.getSystemService(Context.NSD_SERVICE) as? NsdManager
  private var registrationListener: NsdManager.RegistrationListener? = null
  private var bonjourRegistered = false

  private val httpServer =
    LocalHttpServer(
      repository = repository,
      scope = scope,
      isPinEnabled = { _pinConfig.value.enabled },
      currentPin = { _pinConfig.value.code },
      onActiveTransfer = { _activeTransfer.value = it },
      onTransferEvent = { msg -> _events.tryEmit(msg) },
    )

  fun startServer(withForegroundService: Boolean = true) {
    val current = _status.value
    if (current is ServerStatus.Starting) return

    _status.value = ServerStatus.Starting
    scope.launch {
      val ipInfo = NetworkUtils.findLocalIpv4()
      if (ipInfo == null) {
        httpServer.stop()
        unregisterBonjour()
        _status.value = ServerStatus.NoNetwork
        return@launch
      }

      val port = httpServer.start()
      if (port == null) {
        _status.value = ServerStatus.Stopped
        _events.tryEmit("Unable to bind a local port")
        return@launch
      }

      registerBonjour(port)
      val url = "http://${ipInfo.ip}:$port"
      _status.value =
        ServerStatus.Running(
          ipAddress = ipInfo.ip,
          port = port,
          url = url,
          isHotspot = ipInfo.isHotspotLikely,
          bonjourActive = bonjourRegistered,
        )

      if (withForegroundService) {
        startServiceSafely(url)
      }
    }
  }

  fun refreshNetwork() {
    val wasRunning = _status.value is ServerStatus.Running || _status.value is ServerStatus.NoNetwork
    if (wasRunning) {
      stopServer(stopService = false)
      startServer(withForegroundService = true)
    } else {
      startServer(withForegroundService = true)
    }
  }

  fun stopServer(stopService: Boolean = true) {
    httpServer.stop()
    unregisterBonjour()
    _activeTransfer.value = null
    _status.value = ServerStatus.Stopped
    if (stopService) {
      runCatching {
        context.stopService(Intent(context, TransferServerService::class.java))
      }
    }
  }

  fun setPinEnabled(enabled: Boolean) {
    val current = _pinConfig.value
    _pinConfig.value =
      current.copy(enabled = enabled, code = if (enabled && current.code.isBlank()) NetworkUtils.generatePin() else current.code)
    httpServer.revokeSessions()
  }

  fun regeneratePin() {
    _pinConfig.value = _pinConfig.value.copy(code = NetworkUtils.generatePin())
    httpServer.revokeSessions()
    _events.tryEmit("New 4-digit PIN generated")
  }

  private fun startServiceSafely(url: String) {
    runCatching {
      val intent =
        Intent(context, TransferServerService::class.java).apply {
          action = TransferServerService.ACTION_START
          putExtra(TransferServerService.EXTRA_URL, url)
        }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(intent)
      } else {
        context.startService(intent)
      }
    }
  }

  private fun registerBonjour(port: Int) {
    unregisterBonjour()
    val manager = nsdManager ?: return
    val info =
      NsdServiceInfo().apply {
        serviceName = "AirBridge"
        serviceType = "_http._tcp."
        setPort(port)
      }
    val listener =
      object : NsdManager.RegistrationListener {
        override fun onServiceRegistered(serviceInfo: NsdServiceInfo) {
          bonjourRegistered = true
          val current = _status.value
          if (current is ServerStatus.Running) {
            _status.value = current.copy(bonjourActive = true)
          }
        }

        override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
          bonjourRegistered = false
        }

        override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {
          bonjourRegistered = false
        }

        override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
      }
    registrationListener = listener
    runCatching { manager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener) }
  }

  private fun unregisterBonjour() {
    val listener = registrationListener ?: return
    registrationListener = null
    bonjourRegistered = false
    runCatching { nsdManager?.unregisterService(listener) }
  }
}
