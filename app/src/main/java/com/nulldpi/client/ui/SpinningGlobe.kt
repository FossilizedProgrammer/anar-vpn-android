package com.nulldpi.client.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private class GlobePoints(val xs: FloatArray, val ys: FloatArray, val zs: FloatArray)

/**
 * A transparent, slowly rotating dotted globe drawn with pure Compose canvas.
 * The land dots are sampled from a 256x128 grayscale equirectangular land mask
 * stored in assets, so no WebView/WebGL is required.
 */
@Composable
fun SpinningGlobe(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var points by remember { mutableStateOf<GlobePoints?>(null) }

    LaunchedEffect(Unit) {
        if (points == null) {
            points = withContext(Dispatchers.Default) { loadGlobePoints(context) }
        }
    }

    val transition = rememberInfiniteTransition(label = "globe-rotation")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 26_000, easing = LinearEasing)
        ),
        label = "globe-angle"
    )

    // Dots fade from deep green on the near side to a lighter green towards the rim,
    // so the sphere reads in 3D without painting the oceans at all.
    val nearColor = Color(0xFF1F6B44)
    val farColor = Color(0xFF7FB98C)

    Canvas(modifier = modifier) {
        val data = points ?: return@Canvas
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension / 2f * 0.92f

        val radians = angle * (PI.toFloat() / 180f)
        val ca = cos(radians)
        val sa = sin(radians)
        val tilt = 0.30f
        val ct = cos(tilt)
        val st = sin(tilt)

        for (i in data.xs.indices) {
            val x0 = data.xs[i]
            val y0 = data.ys[i]
            val z0 = data.zs[i]

            val x1 = x0 * ca + z0 * sa
            val z1 = -x0 * sa + z0 * ca
            val y1 = y0 * ct - z1 * st
            val z2 = y0 * st + z1 * ct

            if (z2 <= 0.03f) continue

            val depth = (z2 - 0.03f) / 0.97f
            val dotRadius = radius * (0.0065f + 0.0105f * depth)
            val dotColor = lerp(farColor, nearColor, depth)

            drawCircle(
                color = dotColor.copy(alpha = 0.45f + 0.55f * depth),
                radius = dotRadius,
                center = Offset(
                    center.x + x1 * radius,
                    center.y - y1 * radius
                )
            )
        }
    }
}

private fun loadGlobePoints(context: Context): GlobePoints? {
    val bitmap = runCatching {
        context.assets.open("land_mask.png").use { BitmapFactory.decodeStream(it) }
    }.getOrNull() ?: return null

    val width = bitmap.width
    val height = bitmap.height
    if (width <= 0 || height <= 0) {
        bitmap.recycle()
        return null
    }

    val pixels = IntArray(width * height)
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
    bitmap.recycle()

    val xs = ArrayList<Float>(4096)
    val ys = ArrayList<Float>(4096)
    val zs = ArrayList<Float>(4096)

    val step = 2
    val degToRad = PI / 180.0
    var py = 0
    while (py < height) {
        val lat = (90.0 - (py + 0.5) / height * 180.0) * degToRad
        val cosLat = kotlin.math.cos(lat)
        val sinLat = kotlin.math.sin(lat)
        var px = 0
        while (px < width) {
            val luminance = pixels[py * width + px] and 0xFF
            if (luminance >= 128) {
                val lon = ((px + 0.5) / width * 360.0 - 180.0) * degToRad
                xs.add((cosLat * kotlin.math.sin(lon)).toFloat())
                ys.add(sinLat.toFloat())
                zs.add((cosLat * kotlin.math.cos(lon)).toFloat())
            }
            px += step
        }
        py += step
    }

    return GlobePoints(xs.toFloatArray(), ys.toFloatArray(), zs.toFloatArray())
}
