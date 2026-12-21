package com.example

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ui.AirBridgeRoot
import com.example.ui.MainViewModel
import com.example.ui.theme.AirBridgeTheme

class MainActivity : ComponentActivity() {
  private val viewModel: MainViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    if (savedInstanceState == null) {
      handleIncomingShareIntent(intent)
    }
    setContent {
      AirBridgeTheme {
        AirBridgeRoot(viewModel = viewModel)
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleIncomingShareIntent(intent)
  }

  private fun handleIncomingShareIntent(intent: Intent?) {
    if (intent == null) return
    when (intent.action) {
      Intent.ACTION_SEND -> {
        val streamUri = readParcelableUri(intent, Intent.EXTRA_STREAM)
        if (streamUri != null) {
          viewModel.addFiles(listOf(streamUri), navigateToSend = true)
        } else {
          val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
          if (!sharedText.isNullOrBlank()) {
            viewModel.addSharedNote(sharedText)
            viewModel.selectTab(com.example.ui.AppTab.SEND)
          }
        }
      }

      Intent.ACTION_SEND_MULTIPLE -> {
        val uris = readParcelableUriList(intent, Intent.EXTRA_STREAM)
        if (uris.isNotEmpty()) {
          viewModel.addFiles(uris, navigateToSend = true)
        }
      }
    }
  }

  private fun readParcelableUri(intent: Intent, key: String): Uri? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      intent.getParcelableExtra(key, Uri::class.java)
    } else {
      @Suppress("DEPRECATION")
      intent.getParcelableExtra(key)
    }

  private fun readParcelableUriList(intent: Intent, key: String): List<Uri> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      intent.getParcelableArrayListExtra(key, Uri::class.java).orEmpty()
    } else {
      @Suppress("DEPRECATION")
      intent.getParcelableArrayListExtra<Uri>(key).orEmpty()
    }
}
