package com.example.shalatku.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "prayer_log",
    indices = [Index(value = ["prayerName", "date"], unique = true)]
)
data class PrayerLogEntry(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val prayerName: String,
    val date: String, // ISO yyyy-MM-dd
    val isDone: Boolean
)
