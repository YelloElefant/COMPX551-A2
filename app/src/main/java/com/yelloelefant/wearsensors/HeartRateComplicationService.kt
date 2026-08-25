package com.yelloelefant.wearsensors

import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService

class HeartRateComplicationService : SuspendingComplicationDataSourceService() {
    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        // pull sensor data from disk
        val snapshot = SensorRepository.read(this)
        val hr = snapshot.heartRate


        // set out the complication data, just name and value basically
        if (request.complicationType != ComplicationType.SHORT_TEXT) {
            return null
        }

        val text = hr?.let { "%.0f".format(it) } ?: "--"
        
        return ShortTextComplicationData.Builder(
            text = PlainComplicationText.Builder(text).build(),
            contentDescription = PlainComplicationText.Builder("Heart Rate").build()
        )
        .setTitle(PlainComplicationText.Builder("HR").build())
        .build()
    }

    // set default data for when user is going to add the complication
    override fun getPreviewData(type: ComplicationType): ComplicationData? {
        if (type != ComplicationType.SHORT_TEXT) return null
        return ShortTextComplicationData.Builder(
            text = PlainComplicationText.Builder("72").build(),
            contentDescription = PlainComplicationText.Builder("Heart Rate Preview").build()
        )
        .setTitle(PlainComplicationText.Builder("HR").build())
        .build()
    }
}
