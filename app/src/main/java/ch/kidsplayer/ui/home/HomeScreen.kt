package ch.kidsplayer.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ch.kidsplayer.config.ContentItem
import ch.kidsplayer.ui.common.MusicSleeping
import ch.kidsplayer.ui.common.guard
import ch.kidsplayer.ui.common.rememberClickThrottle
import ch.kidsplayer.ui.theme.Plum
import ch.kidsplayer.ui.theme.tileColor
import ch.kidsplayer.ui.theme.parseHexColor
import coil3.compose.AsyncImage

/** Eine Kachel: Inhalt + das, was Coil laden soll (lokale Datei aus dem Cache oder URL). */
data class Tile(val item: ContentItem, val cover: Any?)

/** 2 Spalten im Hochformat, 3–4 im Querformat (abhängig von der Breite). */
fun columnsFor(widthDp: Int, heightDp: Int): Int = when {
    widthDp <= heightDp -> 2
    widthDp >= 900 -> 4
    else -> 3
}

@Composable
fun HomeScreen(
    tiles: List<Tile>,
    onTileClick: (ContentItem) -> Unit,
    refreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    topEnd: @Composable () -> Unit = {},
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight
        val grid: @Composable (Modifier) -> Unit = { m -> PullableGrid(m, tiles, onTileClick, refreshing, onRefresh) }
        if (landscape) {
            // Querformat: Höhe ist knapp → Bluetooth-Knopf in eine Spalte rechts neben die Kacheln.
            Row(Modifier.fillMaxSize()) {
                grid(Modifier.weight(1f).fillMaxHeight())
                Box(Modifier.fillMaxHeight().padding(top = 20.dp, end = 20.dp)) { topEnd() }
            }
        } else {
            // Hochformat: Kopfzeile, rechts der Bluetooth-Knopf (links liegt die versteckte Eltern-Ecke).
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp, end = 20.dp), horizontalArrangement = Arrangement.End) {
                    topEnd()
                }
                grid(Modifier.weight(1f).fillMaxWidth())
            }
        }
    }
}

/** Kachel-Raster; lange nach unten ziehen → Inhalte/Playlist neu laden. */
@Composable
private fun PullableGrid(
    modifier: Modifier,
    tiles: List<Tile>,
    onTileClick: (ContentItem) -> Unit,
    refreshing: Boolean,
    onRefresh: () -> Unit,
) {
    val pullState = rememberPullToRefreshState()
    Box(
        modifier.pullToRefresh(
            isRefreshing = refreshing,
            state = pullState,
            threshold = PULL_THRESHOLD,
            onRefresh = onRefresh,
        ),
    ) {
        TileGrid(tiles, onTileClick)
        PullToRefreshDefaults.Indicator(
            state = pullState,
            isRefreshing = refreshing,
            maxDistance = PULL_THRESHOLD,
            modifier = Modifier.align(Alignment.TopCenter),
            color = Plum,
        )
    }
}

/** Deutlich länger als üblich (80 dp), damit es nicht beim normalen Scrollen passiert. */
private val PULL_THRESHOLD = 160.dp

@Composable
private fun TileGrid(tiles: List<Tile>, onTileClick: (ContentItem) -> Unit) {
    val throttle = rememberClickThrottle(1_000)
    if (tiles.isEmpty()) {
        // Scrollbar, damit Ziehen zum Neuladen auch ohne Kacheln funktioniert.
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val h = maxHeight
            Box(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Box(Modifier.fillMaxWidth().height(h)) { MusicSleeping() }
            }
        }
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = columnsFor(maxWidth.value.toInt(), maxHeight.value.toInt())
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(20.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(tiles, key = { it.item.id }) { tile ->
                CoverTile(
                    tile = tile,
                    fallbackColor = tileColor(tile.item),
                    onClick = throttle.guard { onTileClick(tile.item) },
                )
            }
        }
    }
}

@Composable
private fun CoverTile(tile: Tile, fallbackColor: Color, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, label = "tilePress")
    val bg = parseHexColor(tile.item.color) ?: fallbackColor
    Box(
        Modifier
            .padding(12.dp)
            .aspectRatio(1f)
            .scale(scale)
            .clip(RoundedCornerShape(32.dp))
            .background(bg)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .semantics { contentDescription = tile.item.title },
        contentAlignment = Alignment.Center,
    ) {
        // Platzhalter (sichtbar solange/falls kein Cover da ist)
        Icon(Icons.Rounded.MusicNote, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(72.dp))
        if (tile.cover != null) {
            AsyncImage(
                model = tile.cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
