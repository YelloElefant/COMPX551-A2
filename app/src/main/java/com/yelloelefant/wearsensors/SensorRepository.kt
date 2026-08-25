package com.yelloelefant.wearsensors

import android.content.ComponentName
import android.content.Context
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester

/**
 * Tiny shared store for the "latest reading", so the Tile and Complication
 * (which run in their own service lifecycles) can read data produced by
 * SensorActivity. SharedPreferences because it survives process death;
 * an in-memory singleton would silently return nulls after the OS reaps us.
 */
object SensorRepository {

    // keys for saving to disk
    private const val PREFS = "sensor_repo"
    private const val KEY_HEART_RATE = "heart_rate"
    private const val KEY_ACCEL = "accel_magnitude"

    // lock out so sensor updates cant push to disk say every 50Hz
    private const val PUSH_THROTTLE_MS = 5_000L
    private var lastPushAt = 0L

    data class Snapshot(val heartRate: Double?, val accelMagnitude: Float?)

    // read latest value from disk
    fun read(context: Context): Snapshot {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return Snapshot(
            heartRate = if (prefs.contains(KEY_HEART_RATE))
                prefs.getFloat(KEY_HEART_RATE, 0f).toDouble() else null,
            accelMagnitude = if (prefs.contains(KEY_ACCEL))
                prefs.getFloat(KEY_ACCEL, 0f) else null
        )
    }

    // save latest pulled value to disk and for complications and tiles to update there value
    fun update(context: Context, heartRate: Double? = null, accelMagnitude: Float? = null) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit().apply {
            heartRate?.let { putFloat(KEY_HEART_RATE, it.toFloat()) }
            accelMagnitude?.let { putFloat(KEY_ACCEL, it) }
        }.apply()

        val now = System.currentTimeMillis()
        if (now - lastPushAt < PUSH_THROTTLE_MS) return
        lastPushAt = now
        pushUpdates(context)
    }

    // force the complications and tiles to update there values
    private fun pushUpdates(context: Context) {
        TileService.getUpdater(context)
            .requestUpdate(MainTileService::class.java)

        ComplicationDataSourceUpdateRequester
            .create(
                context = context.applicationContext,
                complicationDataSourceComponent = ComponentName(
                    context.applicationContext,
                    HeartRateComplicationService::class.java
                )
            )
            .requestUpdateAll()
    }
}