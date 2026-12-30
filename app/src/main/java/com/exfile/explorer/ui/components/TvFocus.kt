package com.exfile.explorer.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * Adds Android TV / STB D-Pad focus highlight ring & subtle scale animation,
 * while also working seamlessly with touch and mouse clicks.
 */
fun Modifier.tvFocusableClickable(
    shape: Shape = RoundedCornerShape(12.dp),
    focusColor: Color? = null,
    onClick: () -> Unit
): Modifier = composed {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (isFocused) 1.02f else 1f, label = "tvFocusScale")
    val ringColor = focusColor ?: MaterialTheme.colorScheme.primary

    this
        .scale(scale)
        .clip(shape)
        .then(
            if (isFocused) {
                Modifier.border(BorderStroke(2.5.dp, ringColor), shape)
            } else {
                Modifier
            }
        )
        .onFocusChanged { isFocused = it.isFocused }
        .focusable()
        .clickable(onClick = onClick)
}
