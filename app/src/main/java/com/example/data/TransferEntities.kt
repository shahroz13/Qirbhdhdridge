package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class TransferDirection {
  RECEIVED,
  SENT,
}

enum class TransferKind {
  FILE,
  NOTE,
}

@Entity(tableName = "transfer_records")
data class TransferRecord(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val displayName: String,
  val mimeType: String,
  val sizeBytes: Long,
  val direction: TransferDirection,
  val kind: TransferKind,
  val noteText: String? = null,
  val localUriString: String? = null,
  val remoteDevice: String,
  val remoteIp: String,
  val timestamp: Long = System.currentTimeMillis(),
)

@Entity(tableName = "shared_items")
data class SharedItemEntity(
  @PrimaryKey val id: String,
  val displayName: String,
  val mimeType: String,
  val sizeBytes: Long,
  val kind: TransferKind,
  val noteText: String? = null,
  val sourceUriString: String? = null,
  val cachedFilePath: String? = null,
  val downloadCount: Int = 0,
  val addedAt: Long = System.currentTimeMillis(),
)
