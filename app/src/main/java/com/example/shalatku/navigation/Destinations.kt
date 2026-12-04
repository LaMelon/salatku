package com.example.shalatku.navigation

import kotlinx.serialization.Serializable

@Serializable
object Home

@Serializable
object Tracker

@Serializable
object Tasbih

// Kept as `Log` in `com.example.shalatku.navigation` to match the route specification.
// If `android.util.Log` is ever imported in the same file, alias this import as `LogRoute`.
@Serializable
object Log

@Serializable
data class PrayerDetail(val name: String)
