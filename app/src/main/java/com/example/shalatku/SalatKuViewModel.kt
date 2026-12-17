package com.example.shalatku

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.shalatku.data.PrayerRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

class SalatKuViewModel @JvmOverloads constructor(
    private val repository: PrayerRepository = PrayerRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(SalatKuUiState())
    val uiState: StateFlow<SalatKuUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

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
        }
    }

    private fun loadPrayers(shouldFail: Boolean = false) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                coroutineScope {
                    val prayersDeferred = async {
                        if (shouldFail) repository.getPrayersWithFailure() else repository.getPrayers()
                    }
                    val reminderDeferred = async { repository.getReminder() }
                    val qiblaDeferred = async { repository.getQiblaDirection() }
                    val prayers = prayersDeferred.await()
                    val reminder = reminderDeferred.await()
                    val qiblaDirection = qiblaDeferred.await()
                    _uiState.update {
                        it.copy(
                            prayers = prayers,
                            reminder = reminder,
                            qiblaDirection = qiblaDirection,
                            isLoading = false,
                        )
                    }
                }
            } catch (e: IOException) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message) }
            }
        }
    }

    private fun cancelLoading() {
        loadJob?.cancel()
        _uiState.update { it.copy(isLoading = false) }
    }

    private fun togglePrayer(name: String) {
        _uiState.update { state ->
            val done = if (name in state.donePrayers) {
                state.donePrayers - name
            } else {
                state.donePrayers + name
            }
            state.copy(donePrayers = done)
        }
    }

    private fun clearPrayers() {
        _uiState.update { it.copy(donePrayers = emptyList()) }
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
        _uiState.update { it.copy(roundSize = size, tasbihCount = 0) }
    }
}
