package com.yelloelefant.wearsensors

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.Vignette
import androidx.wear.compose.material.VignettePosition

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { WelcomeScreen() }
    }
}

// all the same as the phone app just using scaffold and horizontal padding of 16dp and chip
// because watches use chips instead of buttons
@Composable
fun WelcomeScreen() {
    val context = LocalContext.current

    MaterialTheme {
        Scaffold(
            // adds a clock to the top
            timeText = { TimeText() },
            vignette = { Vignette(vignettePosition = VignettePosition.TopAndBottom) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    // ~10% inset because the corners of a square layout fall
                    // OFF a round screen. This is the whole round-screen tax.
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Alex Trotter",
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.title3
                )
                Text(
                    text = "Wear Sensors",
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.caption2,
                    color = MaterialTheme.colors.onSurfaceVariant
                )

                Chip(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    onClick = {
                        // intent for next page
                        context.startActivity(Intent(context, SensorActivity::class.java))
                    },
                    label = {
                        Text(text = "View Sensors", textAlign = TextAlign.Center)
                    },
                    colors = ChipDefaults.primaryChipColors()
                )
            }
        }
    }
}
