package com.example.shalatku.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PrayerLogDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: PrayerLogEntry)

    @Query("SELECT * FROM prayer_log WHERE date = :date")
    fun observeByDate(date: String): Flow<List<PrayerLogEntry>> // observable read — no suspend needed

    @Query("DELETE FROM prayer_log WHERE date = :date")
    suspend fun clearDate(date: String) // one-shot write
}
