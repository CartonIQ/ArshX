package com.arshx.assistant.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.arshx.assistant.R

/**
 * The official ARSHX logo, shown exactly as designed (res/drawable-nodpi/arshx_logo.webp). It is never redrawn or recoloured;
 * it is only scaled and clipped to a rounded square or a circle.
 */
@Composable
fun ArshLogo(size: Dp, modifier: Modifier = Modifier, round: Boolean = false) {
    Image(
        painterResource(R.drawable.arshx_logo), contentDescription = "ArshX logo", contentScale = ContentScale.Crop,
        modifier = modifier.size(size).clip(if (round) CircleShape else RoundedCornerShape(size * 0.18f)),
    )
}
