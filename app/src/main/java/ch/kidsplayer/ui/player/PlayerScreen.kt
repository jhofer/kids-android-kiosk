package ch.kidsplayer.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ch.kidsplayer.R
import ch.kidsplayer.player.ConnectionStatus
import ch.kidsplayer.player.PlayerUiState
import ch.kidsplayer.ui.common.BigRoundButton
import ch.kidsplayer.ui.common.MusicSleeping
import ch.kidsplayer.ui.common.guard
import ch.kidsplayer.ui.common.rememberClickThrottle
import ch.kidsplayer.ui.theme.Mint
import ch.kidsplayer.ui.theme.Peach
import ch.kidsplayer.ui.theme.Plum
import ch.kidsplayer.ui.theme.Sun
import coil3.compose.AsyncImage

@Composable
fun PlayerScreen(
    state: PlayerUiState,
    fallbackCover: Any?,
    accent: Color,
    /** z. B. "3/22" – nur bei Alben, sonst null. */
    trackPosition: String? = null,
    onTogglePause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleRepeat: () -> Unit,
    onHome: () -> Unit,
) {
    val throttle = rememberClickThrottle(600)
    val musicAvailable = state.connection == ConnectionStatus.CONNECTED

    BoxWithConstraints(Modifier.fillMaxSize().background(accent.copy(alpha = 0.18f))) {
        val landscape = maxWidth > maxHeight
        val cover: @Composable (Modifier) -> Unit = { m ->
            Box(m.aspectRatio(1f).clip(RoundedCornerShape(40.dp)).background(accent), Alignment.Center) {
                if (!musicAvailable) {
                    MusicSleeping(iconSize = 140.dp)
                } else {
                    CoverImage(state, fallbackCover)
                    if (trackPosition != null) {
                        Text(
                            trackPosition,
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
                                .clip(RoundedCornerShape(50)).background(Plum.copy(alpha = 0.75f))
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
        val controls: @Composable (Modifier) -> Unit = { m ->
            Controls(
                modifier = m,
                isPaused = state.isPaused,
                repeatOne = state.repeatOne,
                enabled = musicAvailable,
                onTogglePause = throttle.guard(onTogglePause),
                onNext = throttle.guard(onNext),
                onPrevious = throttle.guard(onPrevious),
                onToggleRepeat = throttle.guard(onToggleRepeat),
                onHome = throttle.guard(onHome),
            )
        }
        if (landscape) {
            Row(Modifier.fillMaxSize().padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                cover(Modifier.fillMaxHeight())
                Spacer(Modifier.width(24.dp))
                controls(Modifier.weight(1f))
            }
        } else {
            Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                cover(Modifier.fillMaxWidth().weight(1f, fill = false))
                Spacer(Modifier.height(24.dp))
                controls(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun CoverImage(state: PlayerUiState, fallbackCover: Any?) {
    // Sanftes Überblenden bei Titelwechsel – dezente Animation.
    AnimatedContent(
        targetState = state.cover ?: fallbackCover,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "cover",
    ) { target ->
        when (target) {
            is android.graphics.Bitmap -> Image(
                target.asImageBitmap(), contentDescription = state.trackTitle,
                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
            )
            null -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(120.dp))
            }
            else -> AsyncImage(
                model = target, contentDescription = state.trackTitle,
                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun Controls(
    modifier: Modifier,
    isPaused: Boolean,
    repeatOne: Boolean,
    enabled: Boolean,
    onTogglePause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleRepeat: () -> Unit,
    onHome: () -> Unit,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BigRoundButton(Icons.Rounded.SkipPrevious, stringResource(R.string.cd_previous), onPrevious,
                container = Mint, size = 100.dp, enabled = enabled)
            BigRoundButton(
                if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                stringResource(if (isPaused) R.string.cd_play else R.string.cd_pause),
                onTogglePause, container = Peach, size = 140.dp, enabled = enabled,
            )
            BigRoundButton(Icons.Rounded.SkipNext, stringResource(R.string.cd_next), onNext,
                container = Mint, size = 100.dp, enabled = enabled)
        }
        Spacer(Modifier.height(28.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Dauerschleife: an = sonnengelb, aus = blass. Gleiches Symbol, damit Kinder es wiedererkennen.
            BigRoundButton(
                Icons.Rounded.RepeatOne,
                stringResource(if (repeatOne) R.string.cd_repeat_on else R.string.cd_repeat_off),
                onToggleRepeat,
                container = if (repeatOne) Sun else Color.White.copy(alpha = 0.7f),
                content = if (repeatOne) Plum else Plum.copy(alpha = 0.45f),
                size = 100.dp,
                enabled = enabled,
            )
            BigRoundButton(Icons.Rounded.Home, stringResource(R.string.cd_home), onHome, container = Plum, size = 100.dp)
        }
    }
}
