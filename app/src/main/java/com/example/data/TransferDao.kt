package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TransferDao {
  @Query("SELECT * FROM transfer_records ORDER BY timestamp DESC")
  fun observeTransfers(): Flow<List<TransferRecord>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertTransfer(record: TransferRecord): Long

  @Query("DELETE FROM transfer_records WHERE id = :id")
  suspend fun deleteTransfer(id: Long)

  @Query("DELETE FROM transfer_records")
  suspend fun clearTransfers()

  @Query("SELECT * FROM shared_items ORDER BY addedAt DESC")
  fun observeSharedItems(): Flow<List<SharedItemEntity>>

  @Query("SELECT * FROM shared_items ORDER BY addedAt DESC")
  suspend fun getSharedItemsSnapshot(): List<SharedItemEntity>

  @Query("SELECT * FROM shared_items WHERE id = :id LIMIT 1")
  suspend fun getSharedItemById(id: String): SharedItemEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSharedItem(item: SharedItemEntity)

  @Query("UPDATE shared_items SET downloadCount = downloadCount + 1 WHERE id = :id")
  suspend fun incrementDownloadCount(id: String)

  @Query("DELETE FROM shared_items WHERE id = :id")
  suspend fun deleteSharedItem(id: String)

  @Query("DELETE FROM shared_items")
  suspend fun clearSharedItems()
}
