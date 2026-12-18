package com.example.shalatku.data

import com.example.shalatku.Prayer
import com.example.shalatku.samplePrayers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

open class PrayerRepository(
    private val reminderApi: ReminderApiService = RetrofitClient.api,
    private val scheduleApi: PrayerScheduleApiService = AladhanClient.api,
) {

    open suspend fun getPrayers(): List<Prayer> =
        withContext(Dispatchers.IO) {
            delay(2000L) // simulated network latency (fallback static list)
            samplePrayers
        }

    open suspend fun getPrayersWithFailure(): List<Prayer> =
        withContext(Dispatchers.IO) {
            delay(1000L)
            throw IOException("No connection")
        }

    // Stage 1: Real network reminder from jsonplaceholder.typicode.com/todos/1
    open suspend fun getReminder(): String =
        withContext(Dispatchers.IO) {
            try {
                val reminder = reminderApi.getReminder(1)
                reminder.title
            } catch (e: IOException) {
                throw e
            }
        }

    // Stage 4: Live prayer schedule from AlAdhan Prayer Times API
    open suspend fun getPrayersFromApi(
        latitude: Double,
        longitude: Double,
        method: Int = 2,
    ): List<Prayer> =
        withContext(Dispatchers.IO) {
            val today = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date())
            val response = scheduleApi.getTimings(today, latitude, longitude, method)
            val t = response.data.timings
            listOf(
                Prayer(name = "Subuh", time = t["Fajr"]?.substringBefore(" ") ?: "--:--"),
                Prayer(name = "Dzuhur", time = t["Dhuhr"]?.substringBefore(" ") ?: "--:--"),
                Prayer(name = "Ashar", time = t["Asr"]?.substringBefore(" ") ?: "--:--"),
                Prayer(name = "Maghrib", time = t["Maghrib"]?.substringBefore(" ") ?: "--:--"),
                Prayer(name = "Isya", time = t["Isha"]?.substringBefore(" ") ?: "--:--"),
            )
        }

    // Stage 5: Qibla bearing (degrees from true North) from AlAdhan Qibla API
    open suspend fun getQiblaDirection(
        latitude: Double = LocationProvider.DEFAULT_LATITUDE,
        longitude: Double = LocationProvider.DEFAULT_LONGITUDE,
    ): Double =
        withContext(Dispatchers.IO) {
            scheduleApi.getQibla(latitude, longitude).data.direction
        }
}
