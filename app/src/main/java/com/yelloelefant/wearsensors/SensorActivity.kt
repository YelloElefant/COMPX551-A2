package com.yelloelefant.wearsensors

import android.Manifest
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Card
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.Vignette
import androidx.wear.compose.material.VignettePosition
import androidx.health.services.client.HealthServices
import androidx.health.services.client.MeasureCallback
import androidx.health.services.client.MeasureClient
import androidx.health.services.client.data.Availability
import androidx.health.services.client.data.DataPointContainer
import androidx.health.services.client.data.DataType
import androidx.health.services.client.data.DataTypeAvailability
import androidx.health.services.client.data.DeltaDataType
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import kotlin.math.sqrt

class SensorActivity : ComponentActivity(), SensorEventListener {

    // all lateinits same as last app, and some bool lockouts for redrawing and error catching
    private lateinit var sensorManager: SensorManager
    private var sensors: List<Sensor> = emptyList()

    private lateinit var measureClient: MeasureClient
    private var heartRateSupported = false
    private var measureRegistered = false

    // mutableState, compose things to redraw what is seen when the value changes.
    // heartrate seperated due to it being a datatype from the health service
    private val readings = mutableStateMapOf<String, String>()
    private var heartRate by mutableStateOf<Double?>(null)
    private var heartRateStatus by mutableStateOf("Waiting for permission")

    // show the permision overlay to request user permission to health service
    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                heartRateStatus = "Permission granted"
                startHeartRate()
            } else {
                heartRateStatus = "Permission denied"
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager

        // Part C: Connect to three Sensors
        // Part B: just have 1 in the list
        val wanted = listOf(
            Sensor.TYPE_ACCELEROMETER,
            Sensor.TYPE_GYROSCOPE,
            Sensor.TYPE_MAGNETIC_FIELD
        )

        sensors = wanted.mapNotNull { sensorManager.getDefaultSensor(it) }

        // Part D: Health Services setup
        measureClient = HealthServices.getClient(this).measureClient
        lifecycleScope.launch {
            heartRateSupported = try {
                val caps = measureClient.getCapabilitiesAsync().await()
                DataType.HEART_RATE_BPM in caps.supportedDataTypesMeasure
            } catch (e: Exception) {
                Log.e("SensorActivity", "Health Services unavailable", e)
                false
            }

            if (!heartRateSupported) {
                heartRateStatus = "HR not supported on this device"
            } else {
                ensureBodySensorsPermission()
            }
        }

        setContent {
            SensorScreen(
                readings = readings,
                heartRate = heartRate,
                heartRateStatus = heartRateStatus
            )
        }
    }

    private fun ensureBodySensorsPermission() {
        val granted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.BODY_SENSORS
        ) == PackageManager.PERMISSION_GRANTED

        if (granted) {
            heartRateStatus = "Connecting"
            startHeartRate()
        } else {
            permissionLauncher.launch(Manifest.permission.BODY_SENSORS)
        }
    }

    override fun onResume() {
        super.onResume()
        sensors.forEach { sensor ->
            sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
        }
        if (heartRateSupported) ensureBodySensorsPermission()
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(this)
        stopHeartRate()
    }

    override fun onSensorChanged(event: SensorEvent) {
        val name = event.sensor.name
        readings[name] = event.values.joinToString("  ") { "%.2f".format(it) }

        // if it is acceleromter change to magnitude for the tile so direction isnt a thing
        if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
            val (x, y, z) = event.values
            val magnitude = sqrt(x * x + y * y + z * z)
            SensorRepository.update(this, accelMagnitude = magnitude)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    // Part D: Health Service

    private val measureCallback = object : MeasureCallback {
        override fun onAvailabilityChanged(
            dataType: DeltaDataType<*, *>,
            availability: Availability
        ) {
            if (availability is DataTypeAvailability) {
                heartRateStatus = when (availability) {
                    DataTypeAvailability.AVAILABLE -> "Measuring"
                    DataTypeAvailability.ACQUIRING -> "Acquiring"
                    DataTypeAvailability.UNAVAILABLE_DEVICE_OFF_BODY -> "Unavailable (off wrist?)"
                    DataTypeAvailability.UNAVAILABLE -> "Sensor off"
                    else -> "Unknown"
                }
            }
        }

        override fun onDataReceived(data: DataPointContainer) {
            val bpm = data.getData(DataType.HEART_RATE_BPM).lastOrNull()?.value
            if (bpm != null) {
                heartRate = bpm
                SensorRepository.update(this@SensorActivity, heartRate = bpm)
            }
        }

        override fun onRegistrationFailed(throwable: Throwable) {
            Log.e("HR", "registration failed", throwable)
            heartRateStatus = "Registration failed"
        }

    }

    private fun startHeartRate() {
        if (measureRegistered || !heartRateSupported) return
        measureClient.registerMeasureCallback(DataType.HEART_RATE_BPM, measureCallback)
        measureRegistered = true
    }

    private fun stopHeartRate() {
        if (!measureRegistered) return
        measureRegistered = false
        lifecycleScope.launch {
            runCatching {
                measureClient
                    .unregisterMeasureCallbackAsync(DataType.HEART_RATE_BPM, measureCallback)
                    .await()
            }
        }
    }
}


// same as last phone app
@Composable
fun SensorScreen(
    readings: Map<String, String>,
    heartRate: Double?,
    heartRateStatus: String
) {
    val listState = rememberScalingLazyListState()

    MaterialTheme {
        Scaffold(
            timeText = { TimeText() },
            vignette = { Vignette(vignettePosition = VignettePosition.TopAndBottom) },
            positionIndicator = { PositionIndicator(scalingLazyListState = listState) }
        ) {
            // scaling to respect the circle screen and lazy to only update wat is shown
            ScalingLazyColumn(
                modifier = Modifier.fillMaxWidth(),
                state = listState
            ) {
                item {
                    Text(
                        text = "Sensors",
                        style = MaterialTheme.typography.title3,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    ReadingCard(
                        title = "Heart Rate",
                        value = heartRate?.let { "%.0f bpm".format(it) } ?: heartRateStatus
                    )
                }

                items(readings.keys.toList()) { name ->
                    ReadingCard(title = name, value = readings[name] ?: "-")
                }
            }
        }
    }
}

@Composable
fun ReadingCard(title: String, value: String) {
    Card(
        onClick = { },
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        androidx.compose.foundation.layout.Column {
            Text(
                text = title,
                style = MaterialTheme.typography.caption2,
                color = MaterialTheme.colors.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.body2
            )
        }
    }
}
