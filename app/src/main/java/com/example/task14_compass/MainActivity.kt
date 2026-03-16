package com.example.task14_compass

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.cos
import kotlin.math.sin

class MainActivity : ComponentActivity(), SensorEventListener {

    private lateinit var sensorManager: SensorManager
    private var rotationSensor: Sensor? = null
    private val viewModel: CompassViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

        if (rotationSensor == null) {
            viewModel.setSensorAvailable(false)
        }

        setContent {
            CompassTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF0E0E0E)
                ) {
                    CompassScreen(viewModel = viewModel)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        rotationSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return
        if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
            val rotationMatrix = FloatArray(9)
            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)

            val orientation = FloatArray(3)
            SensorManager.getOrientation(rotationMatrix, orientation)

            var azimuth = Math.toDegrees(orientation[0].toDouble()).toFloat()
            azimuth = (azimuth + 360f) % 360f

            viewModel.updateAzimuth(azimuth)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}

@Composable
fun CompassTheme(content: @Composable () -> Unit) {
    MaterialTheme(content = content)
}

@Composable
fun CompassScreen(viewModel: CompassViewModel) {
    val azimuth by viewModel.azimuth.collectAsStateWithLifecycle()
    val sensorAvailable by viewModel.sensorAvailable.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E0E0E))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        Text(
            text = "Компас",
            color = Color.White,
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold
        )

        if (sensorAvailable) {
            CompassNeedle(azimuth = azimuth)

            Text(
                text = "Азимут: ${"%.0f".format(azimuth)}°",
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.SemiBold
            )
        } else {
            Text(
                text = "Устройство не поддерживает датчик ориентации",
                color = Color.Red,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun CompassNeedle(azimuth: Float) {
    val animatedAzimuth by animateFloatAsState(
        targetValue = azimuth,
        animationSpec = tween(durationMillis = 250),
        label = "azimuth_animation"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth(0.78f)
            .aspectRatio(1f),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f

            // Круглый диск компаса
            drawCircle(
                color = Color(0xFF1F1F1F),
                radius = radius,
                center = center
            )

            // Тонкая окантовка
            drawCircle(
                color = Color(0xFF3A3A3A),
                radius = radius * 0.98f,
                center = center,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f)
            )

            // Стрелка (красная север / серая юг)
            drawCompassNeedle(
                center = center,
                length = radius * 0.8f,
                azimuthDeg = animatedAzimuth
            )
        }

        // Буква N сверху
        Text(
            text = "N",
            color = Color.White,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

fun DrawScope.drawCompassNeedle(center: Offset, length: Float, azimuthDeg: Float) {
    val azimuthRad = Math.toRadians(azimuthDeg.toDouble()).toFloat()

    val northVec = Pair(sin(azimuthRad), -cos(azimuthRad))
    val southVec = Pair(-northVec.first, -northVec.second)
    val perpVec = Pair(cos(azimuthRad), sin(azimuthRad))

    val halfWidth = length * 0.09f

    val tipNorth = Offset(
        x = center.x + northVec.first * length,
        y = center.y + northVec.second * length
    )
    val tipSouth = Offset(
        x = center.x + southVec.first * length,
        y = center.y + southVec.second * length
    )
    val baseLeft = Offset(
        x = center.x + perpVec.first * halfWidth,
        y = center.y + perpVec.second * halfWidth
    )
    val baseRight = Offset(
        x = center.x - perpVec.first * halfWidth,
        y = center.y - perpVec.second * halfWidth
    )

    drawPath(
        path = Path().apply {
            moveTo(tipNorth.x, tipNorth.y)
            lineTo(baseLeft.x, baseLeft.y)
            lineTo(baseRight.x, baseRight.y)
            close()
        },
        color = Color.Red
    )

    drawPath(
        path = Path().apply {
            moveTo(tipSouth.x, tipSouth.y)
            lineTo(baseLeft.x, baseLeft.y)
            lineTo(baseRight.x, baseRight.y)
            close()
        },
        color = Color(0xFF9E9E9E)
    )
}