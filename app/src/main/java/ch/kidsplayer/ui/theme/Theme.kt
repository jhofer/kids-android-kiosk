package ch.kidsplayer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

// Fröhlich, aber ruhig: warme Pastelltöne, kein greller Kontrast.
val Cream = Color(0xFFFDF6EC)
val Sun = Color(0xFFFFC86B)
val Peach = Color(0xFFFFA38F)
val Mint = Color(0xFF8FD9B6)
val Sky = Color(0xFF8EC5FF)
val Lavender = Color(0xFFB9A7F2)
val Plum = Color(0xFF5B4B8A)
val NightSky = Color(0xFF141933)

val TilePalette = listOf(Sun, Peach, Mint, Sky, Lavender)

/** Farbe einer Kachel: aus der Config, sonst stabil aus der ID – gleich in Übersicht und Player. */
fun tileColor(item: ch.kidsplayer.config.ContentItem): Color =
    parseHexColor(item.color) ?: TilePalette[(item.id.hashCode() and 0x7fffffff) % TilePalette.size]

private val KidsColors = lightColorScheme(
    primary = Plum,
    onPrimary = Color.White,
    secondary = Mint,
    tertiary = Peach,
    background = Cream,
    surface = Cream,
    onBackground = Plum,
    onSurface = Plum,
)

private val KidsShapes = Shapes(
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(28.dp),
    large = RoundedCornerShape(40.dp),
)

@Composable
fun KidsPlayerTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = KidsColors, shapes = KidsShapes, content = content)
}

/** "#RRGGBB" → Color, bei Fehlern null. */
fun parseHexColor(hex: String?): Color? {
    if (hex == null) return null
    val h = hex.removePrefix("#")
    if (h.length != 6) return null
    val v = h.toLongOrNull(16) ?: return null
    return Color(0xFF000000 or v)
}
