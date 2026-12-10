package com.farmdecor.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** Farm Decor branded content surface with a warm finish and restrained outline. */
data class FarmCardColors(val containerColor: Color, val contentColor: Color)

object FarmCardDefaults {
    @Composable
    fun cardColors(
        containerColor: Color = Color.Unspecified,
        contentColor: Color = Color.Unspecified
    ) = FarmCardColors(containerColor, contentColor)
}

private val FarmCardShape = RoundedCornerShape(18.dp)

@Composable
private fun FarmCardSurface(
    modifier: Modifier,
    shape: Shape,
    colors: FarmCardColors,
    content: @Composable ColumnScope.() -> Unit
) {
    val background = if (colors.containerColor == Color.Unspecified) MaterialTheme.colorScheme.surface else colors.containerColor
    val foreground = if (colors.contentColor == Color.Unspecified) MaterialTheme.colorScheme.onSurface else colors.contentColor
    Surface(
        modifier = modifier,
        shape = shape,
        color = background,
        contentColor = foreground,
        tonalElevation = 0.dp,
        shadowElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) { Column(content = content) }
}

@Composable
fun FarmCard(
    modifier: Modifier = Modifier,
    shape: Shape = FarmCardShape,
    colors: FarmCardColors = FarmCardDefaults.cardColors(),
    content: @Composable ColumnScope.() -> Unit
) = FarmCardSurface(modifier, shape, colors, content)

@Composable
fun FarmCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = FarmCardShape,
    colors: FarmCardColors = FarmCardDefaults.cardColors(),
    content: @Composable ColumnScope.() -> Unit
) {
    val background = if (colors.containerColor == Color.Unspecified) MaterialTheme.colorScheme.surface else colors.containerColor
    val foreground = if (colors.contentColor == Color.Unspecified) MaterialTheme.colorScheme.onSurface else colors.contentColor
    Surface(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = shape,
        color = background,
        contentColor = foreground,
        tonalElevation = 0.dp,
        shadowElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) { Column(content = content) }
}
