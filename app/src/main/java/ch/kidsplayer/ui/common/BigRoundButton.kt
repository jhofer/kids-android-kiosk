package ch.kidsplayer.ui.common

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Riesiger runder Knopf, Touch-Target immer >= 96dp. */
@Composable
fun BigRoundButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 112.dp,
    container: Color,
    content: Color = Color.White,
    enabled: Boolean = true,
) {
    val s = size.coerceAtLeast(96.dp)
    FilledIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(s),
        shape = CircleShape,
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = container, contentColor = content),
    ) {
        Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(s * 0.55f))
    }
}
