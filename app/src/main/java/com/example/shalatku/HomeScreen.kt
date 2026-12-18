package com.example.shalatku

import android.content.Context
import android.content.res.Configuration
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.shalatku.ui.theme.ShalatkuTheme
import java.util.Locale
import kotlin.math.roundToInt

private val calculationMethods = listOf(
    2 to "ISNA (2)",
    4 to "Umm Al-Qura (4)",
    20 to "Kemenag RI (20)",
)

// Stateless. `expanded` is an M11 detail: false = one column, true = list + Qibla compass pane.
@Composable
fun HomeScreen(
    prayers: List<Prayer>,
    selectedDay: Int,
    onSelectDay: (Int) -> Unit,
    modifier: Modifier = Modifier,
    expanded: Boolean = false,
    isLoading: Boolean = false,
    errorMessage: String? = null,
    reminder: String? = null,
    qiblaDirection: Double? = null,
    onLoad: () -> Unit = {},
    onLoadWithError: () -> Unit = {},
    onCancel: () -> Unit = {},
    calculationMethod: Int = 2,
    locationLabel: String? = null,
    onSelectMethod: (Int) -> Unit = {},
    onLoadQibla: () -> Unit = {},
) {
    if (expanded) {
        Row(modifier) {
            PrayerList(
                prayers = prayers,
                selectedDay = selectedDay,
                onSelectDay = onSelectDay,
                isLoading = isLoading,
                errorMessage = errorMessage,
                reminder = reminder,
                qiblaDirection = qiblaDirection,
                showInlineQibla = false,
                onLoad = onLoad,
                onLoadWithError = onLoadWithError,
                onCancel = onCancel,
                calculationMethod = calculationMethod,
                locationLabel = locationLabel,
                onSelectMethod = onSelectMethod,
                onLoadQibla = onLoadQibla,
                modifier = Modifier.weight(1f),
            )
            QiblaCompassCard(
                qiblaDirection = qiblaDirection,
                onLoadQibla = onLoadQibla,
                modifier = Modifier.weight(1f).fillMaxHeight().padding(16.dp),
            )
        }
    } else {
        PrayerList(
            prayers = prayers,
            selectedDay = selectedDay,
            onSelectDay = onSelectDay,
            isLoading = isLoading,
            errorMessage = errorMessage,
            reminder = reminder,
            qiblaDirection = qiblaDirection,
            showInlineQibla = true,
            onLoad = onLoad,
            onLoadWithError = onLoadWithError,
            onCancel = onCancel,
            calculationMethod = calculationMethod,
            locationLabel = locationLabel,
            onSelectMethod = onSelectMethod,
            onLoadQibla = onLoadQibla,
            modifier = modifier,
        )
    }
}

@Composable
private fun PrayerList(
    prayers: List<Prayer>,
    selectedDay: Int,
    onSelectDay: (Int) -> Unit,
    isLoading: Boolean,
    errorMessage: String?,
    reminder: String?,
    qiblaDirection: Double?,
    showInlineQibla: Boolean,
    onLoad: () -> Unit,
    onLoadWithError: () -> Unit,
    onCancel: () -> Unit,
    calculationMethod: Int,
    locationLabel: String?,
    onSelectMethod: (Int) -> Unit,
    onLoadQibla: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            DateStrip(sampleDays, selectedDay, onSelectDay, Modifier.padding(bottom = 8.dp))
        }
        item {
            // M11 hierarchy: hero first, then the list, then secondary text.
            HeroCard(sampleDays.getOrNull(selectedDay), Modifier.padding(horizontal = 16.dp))
        }
        item {
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = onLoad) { Text("Load") }
                OutlinedButton(onClick = onLoadWithError) { Text("Load (fail)") }
                OutlinedButton(onClick = onCancel, enabled = isLoading) { Text("Cancel") }
            }
        }
        item {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Text(
                    text = "Calculation authority (method)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    calculationMethods.forEach { (methodId, label) ->
                        FilterChip(
                            selected = calculationMethod == methodId,
                            onClick = { onSelectMethod(methodId) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }
        if (isLoading) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
        }
        errorMessage?.let { msg ->
            item {
                Text(
                    text = "Error: $msg",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
        locationLabel?.let { loc ->
            item {
                Text(
                    text = "Location: $loc",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
        reminder?.let { r ->
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(
                            text = "Daily Worship Reminder",
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = r,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
        if (showInlineQibla) {
            item {
                QiblaCompassCard(
                    qiblaDirection = qiblaDirection,
                    onLoadQibla = onLoadQibla,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                )
            }
        }
        item {
            Text(
                "Today's prayer times",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
        items(prayers, key = { it.name }) { prayer ->
            PrayerCard(prayer, Modifier.padding(horizontal = 16.dp))
        }
    }
}

@Composable
private fun HeroCard(day: DayLabel?, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    ) {
        Box(Modifier.padding(16.dp)) {
            Text(
                text = if (day != null) "Shalatku · ${day.weekday} ${day.date}" else "Shalatku",
                style = MaterialTheme.typography.headlineMedium
            )
        }
    }
}

@Composable
fun PrayerCard(prayer: Prayer, modifier: Modifier = Modifier) {
    Card(
        modifier
            .fillMaxWidth()
            // M11: TalkBack reads "Subuh, 04:35" as one item.
            .semantics(mergeDescendants = true) {
                contentDescription = "${prayer.name}, ${prayer.time}"
            }
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(prayer.name, style = MaterialTheme.typography.titleMedium)
            Text(prayer.time, style = MaterialTheme.typography.titleMedium)
        }
    }
}

// Stage 5 Task C + Independent Practice #4:
// Live-compass Qibla finder using TYPE_ROTATION_VECTOR, falling back to simple text display
// when the rotation-vector sensor is unavailable on the device (or in preview mode).
@Composable
fun QiblaCompassCard(
    qiblaDirection: Double? = null,
    onLoadQibla: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isInspectionMode = LocalInspectionMode.current

    var currentHeading by remember { mutableFloatStateOf(0f) }
    var isSensorAvailable by remember { mutableStateOf(false) }

    DisposableEffect(context, isInspectionMode) {
        if (isInspectionMode) {
            isSensorAvailable = false
            onDispose {}
        } else {
            val sensorManager =
                context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val rotationSensor =
                sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

            if (sensorManager == null || rotationSensor == null) {
                isSensorAvailable = false
                onDispose {}
            } else {
                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                            val rotationMatrix = FloatArray(9)
                            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                            val orientation = FloatArray(3)
                            SensorManager.getOrientation(rotationMatrix, orientation)
                            val azimuthDeg = Math.toDegrees(orientation[0].toDouble()).toFloat()
                            currentHeading = (azimuthDeg + 360f) % 360f
                        }
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
                }

                val registered = sensorManager.registerListener(
                    listener,
                    rotationSensor,
                    SensorManager.SENSOR_DELAY_UI
                )
                isSensorAvailable = registered
                onDispose {
                    if (registered) {
                        sensorManager.unregisterListener(listener)
                    }
                }
            }
        }
    }

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Qibla Finder",
                style = MaterialTheme.typography.titleMedium,
            )

            if (qiblaDirection == null) {
                Text(
                    text = "Tap Load or Refresh Qibla to calculate Kaaba direction.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedButton(onClick = onLoadQibla) {
                    Text("Load Qibla")
                }
            } else {
                val roundedQibla = qiblaDirection.roundToInt()
                val formattedQibla = String.format(Locale.US, "%.2f", qiblaDirection)

                if (isSensorAvailable) {
                    val relativeAngle =
                        ((qiblaDirection.toFloat() - currentHeading) + 360f) % 360f
                    val isAligned = relativeAngle <= 10f || relativeAngle >= 350f

                    Surface(
                        shape = CircleShape,
                        color = if (isAligned) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        modifier = Modifier.size(88.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Navigation,
                                contentDescription = "Qibla direction arrow pointing ${relativeAngle.roundToInt()} degrees",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(44.dp)
                                    .graphicsLayer { rotationZ = relativeAngle }
                            )
                        }
                    }

                    Text(
                        text = "Qibla direction: $roundedQibla° from true North ($formattedQibla°)",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = if (isAligned) {
                            "Heading: ${currentHeading.roundToInt()}° · Facing the Kaaba"
                        } else {
                            "Heading: ${currentHeading.roundToInt()}° · Turn ${relativeAngle.roundToInt()}° clockwise"
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    // Fallback when rotation-vector sensor is unavailable on the device
                    Text(
                        text = "Qibla direction: $roundedQibla° from true North ($formattedQibla°)",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "Rotation-vector sensor unavailable — showing static bearing.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                OutlinedButton(onClick = onLoadQibla) {
                    Text("Refresh Qibla")
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun HomeScreenPreview() {
    ShalatkuTheme {
        HomeScreen(
            prayers = samplePrayers,
            selectedDay = 2,
            onSelectDay = {},
            qiblaDirection = 294.76,
            reminder = "delectus aut autem",
        )
    }
}

@Preview(showBackground = true, fontScale = 2f)
@Composable
fun HomeScreenLargeFontPreview() {
    ShalatkuTheme {
        HomeScreen(samplePrayers, selectedDay = 2, onSelectDay = {})
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun HomeScreenDarkPreview() {
    ShalatkuTheme {
        HomeScreen(samplePrayers, selectedDay = 2, onSelectDay = {})
    }
}

@Preview(showBackground = true, widthDp = 900, heightDp = 600)
@Composable
fun HomeScreenExpandedPreview() {
    ShalatkuTheme {
        HomeScreen(
            prayers = samplePrayers,
            selectedDay = 2,
            onSelectDay = {},
            expanded = true,
            qiblaDirection = 294.76,
        )
    }
}
