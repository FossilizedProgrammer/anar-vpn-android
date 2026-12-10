package com.nulldpi.client.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.nulldpi.client.R

/**
 * The paper-and-leaf canvas behind the app: a soft botanical illustration,
 * lifted with a milky wash so text and the orb stay legible in daylight.
 */
@Composable
fun SarvBackdrop(modifier: Modifier = Modifier) {
    Box(modifier = modifier) {
        Box(Modifier.fillMaxSize().background(Sarv.background))
        Image(
            painter = painterResource(R.drawable.background),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFFF6FBEE).copy(alpha = 0.52f),
                            Color(0xFFF1F8E6).copy(alpha = 0.30f),
                            Color(0xFFEDF6E2).copy(alpha = 0.46f)
                        )
                    )
                )
        )
    }
}