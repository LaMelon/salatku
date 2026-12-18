package com.example.shalatku

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.shalatku.data.DatabaseProvider
import com.example.shalatku.data.LocationProvider
import com.example.shalatku.data.PrayerLogDao
import com.example.shalatku.data.PrayerLogEntry
import com.example.shalatku.data.PrayerRepository
import com.example.shalatku.data.SalatKuSettingsRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import java.time.LocalDate
import java.util.Locale

class SalatKuViewModel(
    private val dao: PrayerLogDao,
    private val settingsRepository: SalatKuSettingsRepository,
    private val locationProvider: LocationProvider = LocationProvider(),
    private val repository: PrayerRepository = PrayerRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(SalatKuUiState())
    val uiState: StateFlow<SalatKuUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    private val today: String
        get() = LocalDate.now().toString()

    init {
        // Stage 2: Room Flow is the single source of truth for donePrayers.
        viewModelScope.launch {
            dao.observeByDate(today).collect { entries ->
                val done = entries.filter { it.isDone }.map { it.prayerName }
                _uiState.update { it.copy(donePrayers = done) }
            }
        }
        // Stage 3: Observe persisted tasbih roundSize from Preferences DataStore.
        viewModelScope.launch {
            settingsRepository.roundSize.collect { size ->
                _uiState.update { it.copy(roundSize = size) }
            }
        }
    }

    // M13 CP3: the one public entry point. Action functions below are private.
    fun onEvent(event: SalatKuEvent) {
        when (event) {
            is SalatKuEvent.PrayerToggled -> togglePrayer(event.name)
            SalatKuEvent.PrayersCleared -> clearPrayers()
            is SalatKuEvent.DaySelected -> selectDay(event.index)
            SalatKuEvent.TasbihIncremented -> incrementTasbih()
            SalatKuEvent.TasbihReset -> resetTasbih()
            is SalatKuEvent.RoundSizeSelected -> setRoundSize(event.size)
            SalatKuEvent.PrayersLoadRequested -> loadPrayers()
            SalatKuEvent.PrayersLoadRequestedWithFailure -> loadPrayers(shouldFail = true)
            SalatKuEvent.PrayersLoadCancelled -> cancelLoading()
            is SalatKuEvent.CalculationMethodSelected -> selectCalculationMethod(event.method)
            SalatKuEvent.QiblaLoadRequested -> loadQibla()
        }
    }

    private fun loadPrayers(shouldFail: Boolean = false) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val (lat, lon, locLabel) = resolveLocation()
                val method = _uiState.value.calculationMethod
                coroutineScope {
                    val prayersDeferred = async {
                        if (shouldFail) {
                            repository.getPrayersWithFailure()
                        } else {
                            repository.getPrayersFromApi(lat, lon, method)
                        }
                    }
                    val reminderDeferred = async { repository.getReminder() }
                    val qiblaDeferred = async { repository.getQiblaDirection(lat, lon) }

                    val prayers = prayersDeferred.await()
                    val reminder = reminderDeferred.await()
                    val qiblaDirection = qiblaDeferred.await()
                    _uiState.update {
                        it.copy(
                            prayers = prayers,
                            reminder = reminder,
                            qiblaDirection = qiblaDirection,
                            locationLabel = locLabel,
                            isLoading = false,
                        )
                    }
                }
            } catch (e: IOException) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = e.message ?: "Network error")
                }
            } catch (e: HttpException) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = "HTTP ${e.code()}")
                }
            }
        }
    }

    private fun loadQibla() {
        viewModelScope.launch {
            _uiState.update { it.copy(errorMessage = null) }
            try {
                val (lat, lon, locLabel) = resolveLocation()
                val direction = repository.getQiblaDirection(lat, lon)
                _uiState.update {
                    it.copy(
                        qiblaDirection = direction,
                        locationLabel = locLabel,
                    )
                }
            } catch (e: IOException) {
                _uiState.update {
                    it.copy(errorMessage = e.message ?: "Network error")
                }
            } catch (e: HttpException) {
                _uiState.update {
                    it.copy(errorMessage = "HTTP ${e.code()}")
                }
            }
        }
    }

    private suspend fun resolveLocation(): Triple<Double, Double, String> {
        val coords = locationProvider.getLastLocation()
        return if (coords != null) {
            val (lat, lon) = coords
            Triple(lat, lon, String.format(Locale.US, "Device location (%.4f, %.4f)", lat, lon))
        } else {
            Triple(
                LocationProvider.DEFAULT_LATITUDE,
                LocationProvider.DEFAULT_LONGITUDE,
                "Yogyakarta (-7.7956, 110.3695)",
            )
        }
    }

    private fun selectCalculationMethod(method: Int) {
        _uiState.update { it.copy(calculationMethod = method) }
        loadPrayers()
    }

    private fun cancelLoading() {
        loadJob?.cancel()
        _uiState.update { it.copy(isLoading = false) }
    }

    private fun togglePrayer(name: String) {
        val isCurrentlyDone = _uiState.value.donePrayers.contains(name)
        viewModelScope.launch {
            dao.upsert(
                PrayerLogEntry(
                    prayerName = name,
                    date = today,
                    isDone = !isCurrentlyDone,
                )
            )
        }
    }

    private fun clearPrayers() {
        viewModelScope.launch {
            dao.clearDate(today)
        }
    }

    private fun selectDay(index: Int) {
        _uiState.update { it.copy(selectedDay = index) }
    }

    private fun incrementTasbih() {
        _uiState.update { state ->
            val next = state.tasbihCount + 1
            if (next == state.roundSize) {
                state.copy(tasbihCount = 0, completedRounds = state.completedRounds + 1)
            } else {
                state.copy(tasbihCount = next)
            }
        }
    }

    private fun resetTasbih() {
        _uiState.update { it.copy(tasbihCount = 0, completedRounds = 0) }
    }

    private fun setRoundSize(size: Int) {
        // HW12 rule: a new target resets the current count but keeps the completed rounds.
        _uiState.update { it.copy(roundSize = size, tasbihCount = 0) } // instant UI feedback
        viewModelScope.launch {
            settingsRepository.setRoundSize(size) // write-through, persists it
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                SalatKuViewModel(
                    dao = DatabaseProvider.getDatabase(appContext).prayerLogDao(),
                    settingsRepository = SalatKuSettingsRepository(appContext),
                    locationProvider = LocationProvider(appContext),
                    repository = PrayerRepository(),
                )
            }
        }
    }
}
