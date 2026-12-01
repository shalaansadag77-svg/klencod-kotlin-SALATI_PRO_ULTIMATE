package com.salatipro.core.sensors

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.abs
import kotlin.math.sqrt

data class CompassReading(
    val magneticAzimuthDegrees: Float = 0f,
    val trueAzimuthDegrees: Float = 0f,
    val pitchDegrees: Float = 0f,
    val rollDegrees: Float = 0f,
    val isPhoneFlat: Boolean = true,
    val declinationDegrees: Float = 0f,
    val magneticFieldMicroTesla: Float = 45f,
    val hasMagneticInterference: Boolean = false,
    val accuracy: Int = SensorManager.SENSOR_STATUS_UNRELIABLE,
    val sensorAvailable: Boolean = true,
    val sensorSource: String = ""
)

class CompassSensorManager(context: Context) {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    fun observeAzimuth(latitude: Double = 21.4225, longitude: Double = 39.8262): Flow<CompassReading> = callbackFlow {
        val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        if (rotationSensor == null && (accelSensor == null || magSensor == null)) {
            trySend(CompassReading(sensorAvailable = false, accuracy = SensorManager.SENSOR_STATUS_NO_CONTACT))
            awaitClose { }
            return@callbackFlow
        }

        val declination = runCatching {
            GeomagneticField(latitude.toFloat(), longitude.toFloat(), 0f, System.currentTimeMillis()).declination
        }.getOrDefault(0f)

        val rotMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        val gravity = FloatArray(3)
        val geomagnetic = FloatArray(3)
        var hasGravity = false
        var hasGeo = false
        var smoothedMagAzimuth = 0f
        var smoothedPitch = 0f
        var smoothedRoll = 0f
        var currentAccuracy = SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM
        var fieldStrengthUt = 45f

        val sourceLabel = if (rotationSensor != null) "Rotation Vector + Magnetometer" else "Accelerometer + Magnetometer"

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                var rawMagneticAzimuth: Float? = null
                var rawPitch = smoothedPitch
                var rawRoll = smoothedRoll
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                        SensorManager.getOrientation(rotMatrix, orientation)
                        rawMagneticAzimuth = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
                        rawPitch = Math.toDegrees(orientation[1].toDouble()).toFloat()
                        rawRoll = Math.toDegrees(orientation[2].toDouble()).toFloat()
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, gravity, 0, 3)
                        hasGravity = true
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, geomagnetic, 0, 3)
                        hasGeo = true
                        fieldStrengthUt = sqrt(
                            event.values[0] * event.values[0] +
                                event.values[1] * event.values[1] +
                                event.values[2] * event.values[2]
                        )
                    }
                }
                if (rawMagneticAzimuth == null && hasGravity && hasGeo) {
                    if (SensorManager.getRotationMatrix(rotMatrix, null, gravity, geomagnetic)) {
                        SensorManager.getOrientation(rotMatrix, orientation)
                        rawMagneticAzimuth = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
                        rawPitch = Math.toDegrees(orientation[1].toDouble()).toFloat()
                        rawRoll = Math.toDegrees(orientation[2].toDouble()).toFloat()
                    }
                }
                rawMagneticAzimuth?.let { target ->
                    val diff = ((target - smoothedMagAzimuth + 540f) % 360f) - 180f
                    smoothedMagAzimuth = (smoothedMagAzimuth + 0.14f * diff + 360f) % 360f
                    smoothedPitch += 0.18f * (rawPitch - smoothedPitch)
                    smoothedRoll += 0.18f * (rawRoll - smoothedRoll)

                    val trueAzimuth = (smoothedMagAzimuth + declination + 360f) % 360f
                    val interference = fieldStrengthUt < 20f || fieldStrengthUt > 70f ||
                        currentAccuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW
                    val isFlat = abs(smoothedPitch) <= 18f && abs(smoothedRoll) <= 18f

                    trySend(
                        CompassReading(
                            magneticAzimuthDegrees = smoothedMagAzimuth,
                            trueAzimuthDegrees = trueAzimuth,
                            pitchDegrees = smoothedPitch,
                            rollDegrees = smoothedRoll,
                            isPhoneFlat = isFlat,
                            declinationDegrees = declination,
                            magneticFieldMicroTesla = fieldStrengthUt,
                            hasMagneticInterference = interference,
                            accuracy = currentAccuracy,
                            sensorAvailable = true,
                            sensorSource = sourceLabel
                        )
                    )
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
                if (sensor?.type == Sensor.TYPE_MAGNETIC_FIELD || sensor?.type == Sensor.TYPE_ROTATION_VECTOR) {
                    currentAccuracy = accuracy
                }
            }
        }

        if (rotationSensor != null) {
            sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
            if (magSensor != null) {
                sensorManager.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_UI)
            }
        } else {
            sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
            sensorManager.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_UI)
        }

        awaitClose { sensorManager.unregisterListener(listener) }
    }
}
