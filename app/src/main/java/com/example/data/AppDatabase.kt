package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class TransferConverters {
  @TypeConverter fun fromDirection(value: TransferDirection): String = value.name

  @TypeConverter
  fun toDirection(value: String): TransferDirection =
    runCatching { TransferDirection.valueOf(value) }.getOrDefault(TransferDirection.RECEIVED)

  @TypeConverter fun fromKind(value: TransferKind): String = value.name

  @TypeConverter
  fun toKind(value: String): TransferKind =
    runCatching { TransferKind.valueOf(value) }.getOrDefault(TransferKind.FILE)
}

@Database(
  entities = [TransferRecord::class, SharedItemEntity::class],
  version = 1,
  exportSchema = false,
)
@TypeConverters(TransferConverters::class)
abstract class AppDatabase : RoomDatabase() {
  abstract fun transferDao(): TransferDao

  companion object {
    @Volatile private var instance: AppDatabase? = null

    fun getInstance(context: Context): AppDatabase =
      instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "airbridge_local.db",
              )
              .build()
              .also { instance = it }
        }
  }
}
