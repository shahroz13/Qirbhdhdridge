package com.example

import android.app.Application
import com.example.data.AppDatabase
import com.example.data.TransferRepository
import com.example.server.TransferServerManager

class AirBridgeApp : Application() {
  lateinit var database: AppDatabase
    private set

  lateinit var repository: TransferRepository
    private set

  lateinit var serverManager: TransferServerManager
    private set

  override fun onCreate() {
    super.onCreate()
    database = AppDatabase.getInstance(this)
    repository = TransferRepository(this, database.transferDao())
    serverManager = TransferServerManager(this, repository)
  }
}
