package com.example.shalatku.data

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

data class TimingsResponse(val data: TimingsData)
data class TimingsData(val timings: Map<String, String>)

data class QiblaResponse(val data: QiblaData)
data class QiblaData(
    val latitude: Double,
    val longitude: Double,
    val direction: Double
)

interface PrayerScheduleApiService {
    @GET("v1/timings/{date}")
    suspend fun getTimings(
        @Path("date") date: String, // DD-MM-YYYY
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("method") method: Int = 2 // 2 = ISNA; 4 = Umm Al-Qura (Makkah); 20 = Kemenag RI
    ): TimingsResponse

    @GET("v1/qibla/{latitude}/{longitude}")
    suspend fun getQibla(
        @Path("latitude") latitude: Double,
        @Path("longitude") longitude: Double
    ): QiblaResponse
}
