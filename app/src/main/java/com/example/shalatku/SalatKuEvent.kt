package com.example.shalatku

sealed interface SalatKuEvent {
    data class PrayerToggled(val name: String) : SalatKuEvent
    data object PrayersCleared : SalatKuEvent
    data class DaySelected(val index: Int) : SalatKuEvent
    data object TasbihIncremented : SalatKuEvent
    data object TasbihReset : SalatKuEvent
    data class RoundSizeSelected(val size: Int) : SalatKuEvent
    data object PrayersLoadRequested : SalatKuEvent
    data object PrayersLoadRequestedWithFailure : SalatKuEvent
    data object PrayersLoadCancelled : SalatKuEvent
    data class CalculationMethodSelected(val method: Int) : SalatKuEvent
    data object QiblaLoadRequested : SalatKuEvent
}
