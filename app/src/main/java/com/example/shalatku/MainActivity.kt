package com.example.shalatku

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.shalatku.navigation.Home
import com.example.shalatku.navigation.Log
import com.example.shalatku.navigation.PrayerDetail
import com.example.shalatku.navigation.Tasbih
import com.example.shalatku.navigation.Tracker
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
fun ShalatkuApp(
    viewModel: SalatKuViewModel = viewModel(
        factory = SalatKuViewModel.factory(LocalContext.current)
    )
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val expanded = LocalConfiguration.current.screenWidthDp >= EXPANDED_WIDTH_DP

    var hasInitialLoadRun by rememberSaveable { mutableStateOf(false) }
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.onEvent(SalatKuEvent.PrayersLoadRequested)
    }

    LaunchedEffect(Unit) {
        if (!hasInitialLoadRun) {
            hasInitialLoadRun = true
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                viewModel.onEvent(SalatKuEvent.PrayersLoadRequested)
            } else {
                locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
        }
    }

    val entry by navController.currentBackStackEntryAsState()
    val destination = entry?.destination
    val showBottomBar = destination?.hasRoute<PrayerDetail>() != true

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    NavigationBarItem(
                        selected = destination?.hasRoute<Home>() == true,
                        onClick = { navController.navigateToTopLevel(Home) },
                        icon = { Icon(Icons.Default.Home, contentDescription = null) },
                        label = { Text("Home") }
                    )
                    NavigationBarItem(
                        selected = destination?.hasRoute<Tracker>() == true,
                        onClick = { navController.navigateToTopLevel(Tracker) },
                        icon = { Icon(Icons.Default.CheckCircle, contentDescription = null) },
                        label = { Text("Tracker") }
                    )
                    NavigationBarItem(
                        selected = destination?.hasRoute<Tasbih>() == true,
                        onClick = { navController.navigateToTopLevel(Tasbih) },
                        icon = { Icon(Icons.Default.Add, contentDescription = null) },
                        label = { Text("Tasbih") }
                    )
                    NavigationBarItem(
                        selected = destination?.hasRoute<Log>() == true,
                        onClick = { navController.navigateToTopLevel(Log) },
                        icon = { Icon(Icons.Default.DateRange, contentDescription = null) },
                        label = { Text("Log") }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Home,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable<Home> {
                HomeScreen(
                    prayers = uiState.prayers,
                    selectedDay = uiState.selectedDay,
                    onSelectDay = { viewModel.onEvent(SalatKuEvent.DaySelected(it)) },
                    expanded = expanded,
                    isLoading = uiState.isLoading,
                    errorMessage = uiState.errorMessage,
                    reminder = uiState.reminder,
                    qiblaDirection = uiState.qiblaDirection,
                    onLoad = { viewModel.onEvent(SalatKuEvent.PrayersLoadRequested) },
                    onLoadWithError = { viewModel.onEvent(SalatKuEvent.PrayersLoadRequestedWithFailure) },
                    onCancel = { viewModel.onEvent(SalatKuEvent.PrayersLoadCancelled) },
                    calculationMethod = uiState.calculationMethod,
                    locationLabel = uiState.locationLabel,
                    onSelectMethod = { viewModel.onEvent(SalatKuEvent.CalculationMethodSelected(it)) },
                    onLoadQibla = { viewModel.onEvent(SalatKuEvent.QiblaLoadRequested) },
                )
            }
            composable<Tracker> {
                TrackerScreen(
                    prayers = uiState.prayers,
                    donePrayers = uiState.donePrayers,
                    doneCount = uiState.doneCount,
                    onToggle = { viewModel.onEvent(SalatKuEvent.PrayerToggled(it)) },
                    onClear = { viewModel.onEvent(SalatKuEvent.PrayersCleared) },
                    onPrayerClick = { name -> navController.navigate(PrayerDetail(name)) }
                )
            }
            composable<Tasbih> {
                TasbihScreen(
                    count = uiState.tasbihCount,
                    rounds = uiState.completedRounds,
                    roundSize = uiState.roundSize,
                    onIncrement = { viewModel.onEvent(SalatKuEvent.TasbihIncremented) },
                    onReset = { viewModel.onEvent(SalatKuEvent.TasbihReset) },
                    onSelectRoundSize = { viewModel.onEvent(SalatKuEvent.RoundSizeSelected(it)) }
                )
            }
            composable<Log> {
                LogScreen(cells = sampleLog)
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
}

private fun NavController.navigateToTopLevel(route: Any) {
    navigate(route) {
        popUpTo(Home) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private fun getPrayerByName(uiState: SalatKuUiState, name: String): Prayer? {
    return uiState.prayers.find { it.name == name }
}
