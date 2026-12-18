package com.example.shalatku

import com.example.shalatku.data.LocationProvider
import com.example.shalatku.data.PrayerLogDao
import com.example.shalatku.data.PrayerLogEntry
import com.example.shalatku.data.PrayerRepository
import com.example.shalatku.data.SalatKuSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    private val testDispatcher: TestDispatcher = UnconfinedTestDispatcher()
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(testDispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

private class FakePrayerLogDao : PrayerLogDao {
    private val entriesFlow = MutableStateFlow<List<PrayerLogEntry>>(emptyList())
    private var nextId = 1

    override suspend fun upsert(entry: PrayerLogEntry) {
        entriesFlow.update { current ->
            val existingIndex = current.indexOfFirst {
                it.prayerName == entry.prayerName && it.date == entry.date
            }
            val assigned = entry.copy(id = if (entry.id == 0) nextId++ else entry.id)
            if (existingIndex >= 0) {
                current.toMutableList().apply {
                    removeAt(existingIndex)
                    add(assigned)
                }
            } else {
                current + assigned
            }
        }
    }

    override fun observeByDate(date: String): Flow<List<PrayerLogEntry>> =
        entriesFlow.map { list -> list.filter { it.date == date } }

    override suspend fun clearDate(date: String) {
        entriesFlow.update { list -> list.filterNot { it.date == date } }
    }
}

private class FakeSettingsRepository(initialRoundSize: Int = 33) : SalatKuSettingsRepository(null) {
    private val roundSizeFlow = MutableStateFlow(initialRoundSize)
    override val roundSize: Flow<Int> = roundSizeFlow

    override suspend fun setRoundSize(size: Int) {
        roundSizeFlow.value = size
    }
}

private class FakeLocationProvider(
    var coordinates: Pair<Double, Double>? = -7.7956 to 110.3695
) : LocationProvider(null) {
    override suspend fun getLastLocation(): Pair<Double, Double>? = coordinates
}

private class FakePrayerRepository(
    var shouldThrowOnLoad: Boolean = false
) : PrayerRepository() {
    override suspend fun getReminder(): String {
        if (shouldThrowOnLoad) throw IOException("Offline")
        return "delectus aut autem"
    }

    override suspend fun getPrayersFromApi(
        latitude: Double,
        longitude: Double,
        method: Int,
    ): List<Prayer> {
        if (shouldThrowOnLoad) throw IOException("Offline")
        val fajr = if (method == 4) "04:11" else "04:21"
        val isha = if (method == 4) "19:22" else "19:08"
        return listOf(
            Prayer("Subuh", fajr),
            Prayer("Dzuhur", "11:48"),
            Prayer("Ashar", "15:12"),
            Prayer("Maghrib", "17:58"),
            Prayer("Isya", isha),
        )
    }

    override suspend fun getQiblaDirection(latitude: Double, longitude: Double): Double {
        if (shouldThrowOnLoad) throw IOException("Offline")
        return 294.76
    }

    override suspend fun getPrayersWithFailure(): List<Prayer> {
        throw IOException("No connection")
    }
}

// Plain JVM tests: no Android Context or emulator needed.
class SalatKuViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun createViewModel(
        dao: PrayerLogDao = FakePrayerLogDao(),
        settings: SalatKuSettingsRepository = FakeSettingsRepository(),
        locationProvider: LocationProvider = FakeLocationProvider(),
        repository: PrayerRepository = FakePrayerRepository(),
    ) = SalatKuViewModel(
        dao = dao,
        settingsRepository = settings,
        locationProvider = locationProvider,
        repository = repository,
    )

    private fun SalatKuViewModel.tap(times: Int) =
        repeat(times) { onEvent(SalatKuEvent.TasbihIncremented) }

    private val SalatKuViewModel.state: SalatKuUiState get() = uiState.value

    @Test
    fun startsEmpty() {
        val vm = createViewModel()
        assertEquals(SalatKuUiState(), vm.state)
        assertEquals(0, vm.state.tasbihCount)
        assertEquals(0, vm.state.completedRounds)
        assertEquals(33, vm.state.roundSize)
        assertTrue(vm.state.donePrayers.isEmpty())
        assertEquals(0, vm.state.doneCount)
        assertEquals(0, vm.state.selectedDay)
    }

    @Test
    fun incrementTasbihCountsUp() {
        val vm = createViewModel()
        vm.tap(12)
        assertEquals(12, vm.state.tasbihCount)
        assertEquals(0, vm.state.completedRounds)
    }

    @Test
    fun roundIsNotCompleteAt32Taps() {
        val vm = createViewModel()
        vm.tap(32)
        assertEquals(32, vm.state.tasbihCount)
        assertEquals(0, vm.state.completedRounds)
    }

    @Test
    fun the33rdTapCompletesARoundAndStartsANewOne() {
        val vm = createViewModel()
        vm.tap(33)
        assertEquals(0, vm.state.tasbihCount)
        assertEquals(1, vm.state.completedRounds)
    }

    @Test
    fun countContinuesInTheNewRound() {
        val vm = createViewModel()
        vm.tap(33 + 5)
        assertEquals(5, vm.state.tasbihCount)
        assertEquals(1, vm.state.completedRounds)
    }

    @Test
    fun roundsAccumulate() {
        val vm = createViewModel()
        vm.tap(33 * 3 + 1)
        assertEquals(1, vm.state.tasbihCount)
        assertEquals(3, vm.state.completedRounds)
    }

    @Test
    fun resetTasbihClearsCountAndRounds() {
        val vm = createViewModel()
        vm.tap(40)
        vm.onEvent(SalatKuEvent.TasbihReset)
        assertEquals(0, vm.state.tasbihCount)
        assertEquals(0, vm.state.completedRounds)
    }

    @Test
    fun resetTasbihLeavesPrayersAndDayAlone() {
        val vm = createViewModel()
        vm.onEvent(SalatKuEvent.PrayerToggled("Subuh"))
        vm.onEvent(SalatKuEvent.DaySelected(3))
        vm.tap(5)
        vm.onEvent(SalatKuEvent.TasbihReset)
        assertEquals(listOf("Subuh"), vm.state.donePrayers)
        assertEquals(3, vm.state.selectedDay)
    }

    @Test
    fun togglePrayerTicksThenUnticks() {
        val vm = createViewModel()
        vm.onEvent(SalatKuEvent.PrayerToggled("Subuh"))
        assertEquals(listOf("Subuh"), vm.state.donePrayers)
        vm.onEvent(SalatKuEvent.PrayerToggled("Subuh"))
        assertTrue(vm.state.donePrayers.isEmpty())
    }

    @Test
    fun togglePrayerKeepsTickOrderAndNeverDuplicates() {
        val vm = createViewModel()
        vm.onEvent(SalatKuEvent.PrayerToggled("Dzuhur"))
        vm.onEvent(SalatKuEvent.PrayerToggled("Subuh"))
        vm.onEvent(SalatKuEvent.PrayerToggled("Isya"))
        assertEquals(listOf("Dzuhur", "Subuh", "Isya"), vm.state.donePrayers)
        vm.onEvent(SalatKuEvent.PrayerToggled("Subuh"))
        assertEquals(listOf("Dzuhur", "Isya"), vm.state.donePrayers)
    }

    @Test
    fun selectDayStoresTheIndex() {
        val vm = createViewModel()
        vm.onEvent(SalatKuEvent.DaySelected(4))
        assertEquals(4, vm.state.selectedDay)
        vm.onEvent(SalatKuEvent.DaySelected(0))
        assertEquals(0, vm.state.selectedDay)
    }

    @Test
    fun separateInstancesWithSeparateStorageDoNotShareState() {
        val a = createViewModel()
        val b = createViewModel()
        a.tap(7)
        a.onEvent(SalatKuEvent.PrayerToggled("Ashar"))
        a.onEvent(SalatKuEvent.DaySelected(2))
        assertNotSame(a, b)
        assertEquals(0, b.state.tasbihCount)
        assertTrue(b.state.donePrayers.isEmpty())
        assertEquals(0, b.state.selectedDay)
    }

    // --- HW12 Part A ---

    @Test
    fun clearPrayersEmptiesTheListAndLeavesTheRestAlone() {
        val vm = createViewModel()
        vm.onEvent(SalatKuEvent.PrayerToggled("Subuh"))
        vm.onEvent(SalatKuEvent.PrayerToggled("Isya"))
        vm.onEvent(SalatKuEvent.DaySelected(2))
        vm.tap(4)
        vm.onEvent(SalatKuEvent.PrayersCleared)
        assertTrue(vm.state.donePrayers.isEmpty())
        assertEquals(2, vm.state.selectedDay)
        assertEquals(4, vm.state.tasbihCount)
    }

    // --- HW12 Part B ---

    @Test
    fun setRoundSizeResetsCountButKeepsCompletedRounds() {
        val vm = createViewModel()
        vm.tap(33 + 10)
        vm.onEvent(SalatKuEvent.RoundSizeSelected(99))
        assertEquals(99, vm.state.roundSize)
        assertEquals(0, vm.state.tasbihCount)
        assertEquals(1, vm.state.completedRounds)
    }

    @Test
    fun aRoundEndsAtTheChosenRoundSize() {
        val vm = createViewModel()
        vm.onEvent(SalatKuEvent.RoundSizeSelected(100))
        vm.tap(99)
        assertEquals(99, vm.state.tasbihCount)
        assertEquals(0, vm.state.completedRounds)
        vm.tap(1)
        assertEquals(0, vm.state.tasbihCount)
        assertEquals(1, vm.state.completedRounds)
    }

    // --- M13 CP2: derived state ---

    @Test
    fun doneCountFollowsDonePrayers() {
        val vm = createViewModel()
        vm.onEvent(SalatKuEvent.PrayerToggled("Subuh"))
        vm.onEvent(SalatKuEvent.PrayerToggled("Dzuhur"))
        assertEquals(2, vm.state.doneCount)
        vm.onEvent(SalatKuEvent.PrayersCleared)
        assertEquals(0, vm.state.doneCount)
    }

    // --- M18: coroutines ---

    @Test
    fun cancelLoadingWhenIdleKeepsStateUnchanged() {
        val vm = createViewModel()
        vm.onEvent(SalatKuEvent.PrayersLoadCancelled)
        assertEquals(SalatKuUiState(), vm.state)
    }

    // --- Stage 2: Room persistence across restart ---

    @Test
    fun donePrayersSurviveViewModelRecreationFromSharedDao() {
        val sharedDao = FakePrayerLogDao()
        val firstSession = createViewModel(dao = sharedDao)
        firstSession.onEvent(SalatKuEvent.PrayerToggled("Subuh"))
        firstSession.onEvent(SalatKuEvent.PrayerToggled("Maghrib"))
        assertEquals(listOf("Subuh", "Maghrib"), firstSession.state.donePrayers)

        // Simulate app force-stop and reopen with a fresh ViewModel observing the same Room DAO
        val restartedSession = createViewModel(dao = sharedDao)
        assertEquals(listOf("Subuh", "Maghrib"), restartedSession.state.donePrayers)
    }

    // --- Stage 3: DataStore persistence across restart ---

    @Test
    fun roundSizeSurvivesViewModelRecreationFromSharedSettings() {
        val sharedSettings = FakeSettingsRepository()
        val firstSession = createViewModel(settings = sharedSettings)
        firstSession.onEvent(SalatKuEvent.RoundSizeSelected(99))
        assertEquals(99, firstSession.state.roundSize)

        // Simulate app force-stop and reopen with a fresh ViewModel observing the same DataStore
        val restartedSession = createViewModel(settings = sharedSettings)
        assertEquals(99, restartedSession.state.roundSize)
    }

    // --- Stages 1, 4, 5: Retrofit reminder, AlAdhan prayer schedule & Qibla ---

    @Test
    fun loadPrayersFetchesRealScheduleReminderAndQibla() {
        val vm = createViewModel(
            locationProvider = FakeLocationProvider(-6.2088 to 106.8456)
        )
        vm.onEvent(SalatKuEvent.PrayersLoadRequested)

        assertFalse(vm.state.isLoading)
        assertEquals(null, vm.state.errorMessage)
        assertEquals("delectus aut autem", vm.state.reminder)
        assertEquals(294.76, vm.state.qiblaDirection ?: 0.0, 0.001)
        assertEquals("04:21", vm.state.prayers.first { it.name == "Subuh" }.time)
        assertTrue(vm.state.locationLabel?.contains("-6.2088") == true)
    }

    @Test
    fun loadPrayersFallsBackToYogyakartaWhenLocationUnavailable() {
        val vm = createViewModel(
            locationProvider = FakeLocationProvider(null)
        )
        vm.onEvent(SalatKuEvent.PrayersLoadRequested)

        assertFalse(vm.state.isLoading)
        assertEquals("Yogyakarta (-7.7956, 110.3695)", vm.state.locationLabel)
    }

    @Test
    fun selectingCalculationMethodReloadsWithUpdatedTimes() {
        val vm = createViewModel()
        vm.onEvent(SalatKuEvent.PrayersLoadRequested)
        assertEquals("04:21", vm.state.prayers.first { it.name == "Subuh" }.time)

        vm.onEvent(SalatKuEvent.CalculationMethodSelected(4))
        assertEquals(4, vm.state.calculationMethod)
        assertEquals("04:11", vm.state.prayers.first { it.name == "Subuh" }.time)
        assertEquals("19:22", vm.state.prayers.first { it.name == "Isya" }.time)
    }

    @Test
    fun loadPrayersHandlesIOExceptionCleanly() {
        val vm = createViewModel(
            repository = FakePrayerRepository(shouldThrowOnLoad = true)
        )
        vm.onEvent(SalatKuEvent.PrayersLoadRequested)

        assertFalse(vm.state.isLoading)
        assertEquals("Offline", vm.state.errorMessage)
    }

    @Test
    fun loadQiblaUpdatesBearingIndependently() {
        val vm = createViewModel()
        vm.onEvent(SalatKuEvent.QiblaLoadRequested)

        assertEquals(294.76, vm.state.qiblaDirection ?: 0.0, 0.001)
    }
}
