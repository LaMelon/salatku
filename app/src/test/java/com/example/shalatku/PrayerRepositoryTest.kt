package com.example.shalatku

import com.example.shalatku.data.PrayerRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import kotlin.system.measureTimeMillis

class PrayerRepositoryTest {

    private val repository = PrayerRepository()

    @Test
    fun loadsPrayersReminderAndQiblaConcurrently() = runBlocking {
        var prayers: List<Prayer> = emptyList()
        var reminder = ""
        var qibla = 0.0

        val elapsedMs = measureTimeMillis {
            coroutineScope {
                val prayersDeferred = async { repository.getPrayers() }
                val reminderDeferred = async { repository.getReminder() }
                val qiblaDeferred = async { repository.getQiblaDirection() }
                prayers = prayersDeferred.await()
                reminder = reminderDeferred.await()
                qibla = qiblaDeferred.await()
            }
        }

        assertEquals(samplePrayers, prayers)
        assertTrue(reminder.isNotBlank())
        assertEquals(295.15, qibla, 0.001)
        // Sequential would be ~4500 ms (2000 + 1000 + 1500); concurrent finishes near max (~2000 ms).
        assertTrue("Expected concurrent load under 3500 ms, took $elapsedMs ms", elapsedMs < 3500L)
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
}
