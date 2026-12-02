package com.example.shalatku

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.shalatku.navigation.Home
import com.example.shalatku.navigation.PrayerDetail
import com.example.shalatku.ui.screens.PrayerDetailScreen
import com.example.shalatku.ui.theme.ShalatkuTheme

// Material "expanded" width breakpoint (M11): at this width or more, Home shows two panes.
private const val EXPANDED_WIDTH_DP = 840

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ShalatkuTheme {
                ShalatkuApp()
            }
        }
    }
}

// Only this composable knows the ViewModel. Screens get values and lambdas.
@Composable
fun ShalatkuApp(viewModel: SalatKuViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // UI-only state: the rules of the app do not care which tab is open (M12 rule 4).
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val expanded = LocalConfiguration.current.screenWidthDp >= EXPANDED_WIDTH_DP

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selected == 0,
                    onClick = { selected = 0 },
                    icon = { Icon(Icons.Default.Home, contentDescription = null) },
                    label = { Text("Home") }
                )
                NavigationBarItem(
                    selected = selected == 1,
                    onClick = { selected = 1 },
                    icon = { Icon(Icons.Default.CheckCircle, contentDescription = null) },
                    label = { Text("Tracker") }
                )
                NavigationBarItem(
                    selected = selected == 2,
                    onClick = { selected = 2 },
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    label = { Text("Tasbih") }
                )
                NavigationBarItem(
                    selected = selected == 3,
                    onClick = { selected = 3 },
                    icon = { Icon(Icons.Default.DateRange, contentDescription = null) },
                    label = { Text("Log") }
                )
            }
        }
    ) { innerPadding ->
        // innerPadding is used only inside this lambda and applied once, to the active screen.
        val contentModifier = Modifier.padding(innerPadding)
        when (selected) {
            0 -> HomeScreen(
                prayers = uiState.prayers,
                selectedDay = uiState.selectedDay,
                onSelectDay = { viewModel.onEvent(SalatKuEvent.DaySelected(it)) },
                modifier = contentModifier,
                expanded = expanded
            )
            1 -> TrackerTabWithDetail(
                viewModel = viewModel,
                uiState = uiState,
                modifier = contentModifier
            )
            2 -> TasbihScreen(
                count = uiState.tasbihCount,
                rounds = uiState.completedRounds,
                roundSize = uiState.roundSize,
                onIncrement = { viewModel.onEvent(SalatKuEvent.TasbihIncremented) },
                onReset = { viewModel.onEvent(SalatKuEvent.TasbihReset) },
                onSelectRoundSize = { viewModel.onEvent(SalatKuEvent.RoundSizeSelected(it)) },
                modifier = contentModifier
            )
            3 -> LogScreen(cells = sampleLog, modifier = contentModifier)
        }
    }
}

@Composable
fun TrackerTabWithDetail(
    viewModel: SalatKuViewModel,
    uiState: SalatKuUiState,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = Home,
        modifier = modifier
    ) {
        composable<Home> {
            TrackerScreen(
                prayers = uiState.prayers,
                donePrayers = uiState.donePrayers,
                doneCount = uiState.doneCount,
                onToggle = { viewModel.onEvent(SalatKuEvent.PrayerToggled(it)) },
                onClear = { viewModel.onEvent(SalatKuEvent.PrayersCleared) },
                onPrayerClick = { name -> navController.navigate(PrayerDetail(name)) },
                modifier = Modifier
            )
        }
        composable<PrayerDetail> { backStackEntry ->
            val route = backStackEntry.toRoute<PrayerDetail>()
            PrayerDetailScreen(
                prayer = getPrayerByName(uiState, route.name),
                onBack = { navController.popBackStack() }
            )
        }
    }
}
private fun getPrayerByName(uiState: SalatKuUiState, name: String): Prayer? {
    return uiState.prayers.find { it.name == name }
}