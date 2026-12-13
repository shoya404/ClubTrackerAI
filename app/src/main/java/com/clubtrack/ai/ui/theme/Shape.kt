package com.clubtrack.ai.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val CardShape = RoundedCornerShape(16.dp)
val InputShape = RoundedCornerShape(12.dp)
val ButtonShape = RoundedCornerShape(12.dp)
val ChipShape = RoundedCornerShape(20.dp)

val Shapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = InputShape,
    large = CardShape
)
