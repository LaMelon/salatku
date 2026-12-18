package com.example.shalatku

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.shalatku.data.PrayerRepository
import com.example.shalatku.data.PrayerScheduleApiService
import com.example.shalatku.data.QiblaData
import com.example.shalatku.data.QiblaResponse
import com.example.shalatku.data.Reminder
import com.example.shalatku.data.ReminderApiService
import com.example.shalatku.data.SalatKuSettingsRepository
import com.example.shalatku.data.TimingsData
import com.example.shalatku.data.TimingsResponse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import kotlin.system.measureTimeMillis

class PrayerRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val fakeReminderApi = object : ReminderApiService {
        override suspend fun getReminders(): List<Reminder> =
            listOf(Reminder(userId = 1, id = 1, title = "delectus aut autem", completed = false))

        override suspend fun getReminder(id: Int): Reminder {
            delay(200L)
            return Reminder(userId = 1, id = id, title = "delectus aut autem", completed = false)
        }
    }

    private val fakeScheduleApi = object : PrayerScheduleApiService {
        override suspend fun getTimings(
            date: String,
            latitude: Double,
            longitude: Double,
            method: Int,
        ): TimingsResponse {
            delay(300L)
            val fajr = if (method == 4) "04:11" else "04:21"
            val isha = if (method == 4) "19:22" else "19:08"
            return TimingsResponse(
                data = TimingsData(
                    timings = mapOf(
                        "Fajr" to "$fajr (WIB)",
                        "Dhuhr" to "11:48",
                        "Asr" to "15:12",
                        "Maghrib" to "17:58",
                        "Isha" to isha,
                    )
                )
            )
        }

        override suspend fun getQibla(latitude: Double, longitude: Double): QiblaResponse {
            delay(250L)
            return QiblaResponse(
                data = QiblaData(latitude = latitude, longitude = longitude, direction = 294.76)
            )
        }
    }

    private val repository = PrayerRepository(
        reminderApi = fakeReminderApi,
        scheduleApi = fakeScheduleApi,
    )

    @Test
    fun loadsApiPrayersReminderAndQiblaConcurrently() = runBlocking {
        var prayers: List<Prayer> = emptyList()
        var reminder = ""
        var qibla = 0.0

        val elapsedMs = measureTimeMillis {
            coroutineScope {
                val prayersDeferred = async { repository.getPrayersFromApi(-7.7956, 110.3695, method = 2) }
                val reminderDeferred = async { repository.getReminder() }
                val qiblaDeferred = async { repository.getQiblaDirection(-7.7956, 110.3695) }
                prayers = prayersDeferred.await()
                reminder = reminderDeferred.await()
                qibla = qiblaDeferred.await()
            }
        }

        assertEquals(
            listOf(
                Prayer("Subuh", "04:21"),
                Prayer("Dzuhur", "11:48"),
                Prayer("Ashar", "15:12"),
                Prayer("Maghrib", "17:58"),
                Prayer("Isya", "19:08"),
            ),
            prayers,
        )
        assertEquals("delectus aut autem", reminder)
        assertEquals(294.76, qibla, 0.001)
        // Sequential would be ~750 ms (300 + 200 + 250); concurrent finishes well under 650 ms.
        assertTrue("Expected concurrent load under 650 ms, took $elapsedMs ms", elapsedMs < 650L)
    }

    @Test
    fun calculationMethodShiftsFajrAndIshaTimes() = runBlocking {
        val isnaPrayers = repository.getPrayersFromApi(-7.7956, 110.3695, method = 2)
        val makkahPrayers = repository.getPrayersFromApi(-7.7956, 110.3695, method = 4)

        assertNotEquals(isnaPrayers.first().time, makkahPrayers.first().time)
        assertNotEquals(isnaPrayers.last().time, makkahPrayers.last().time)
    }

    @Test
    fun getPrayersWithFailureThrowsIOException() = runBlocking {
        try {
            repository.getPrayersWithFailure()
            fail("Expected IOException")
        } catch (e: IOException) {
            assertEquals("No connection", e.message)
        }
    }

    @Test
    fun settingsRepositoryPersistsRoundSizeInDataStore() = runBlocking {
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try {
            val file = tempFolder.newFile("test_settings.preferences_pb")
            val dataStore = PreferenceDataStoreFactory.create(scope = scope) { file }
            val settingsRepo = SalatKuSettingsRepository(dataStore)

            assertEquals(33, settingsRepo.roundSize.first())
            settingsRepo.setRoundSize(99)
            assertEquals(99, settingsRepo.roundSize.first())
            settingsRepo.setRoundSize(33)
            assertEquals(33, settingsRepo.roundSize.first())
        } finally {
            scope.cancel()
        }
    }
}
