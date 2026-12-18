package com.example.shalatku

data class SalatKuUiState(
    val prayers: List<Prayer> = samplePrayers,
    val donePrayers: List<String> = emptyList(),
    val selectedDay: Int = 0,
    val tasbihCount: Int = 0,
    val completedRounds: Int = 0,
    val roundSize: Int = 33,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val reminder: String? = null,
    val qiblaDirection: Double? = null,
    val calculationMethod: Int = 2, // 2 = ISNA, 4 = Umm Al-Qura, 20 = Kemenag RI
    val locationLabel: String? = null,
) {
    val doneCount: Int
        get() = donePrayers.size
}
