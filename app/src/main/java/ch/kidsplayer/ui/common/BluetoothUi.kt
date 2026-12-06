package ch.kidsplayer.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ch.kidsplayer.R
import ch.kidsplayer.player.AudioDeviceKind
import ch.kidsplayer.player.BtAudioDevice
import ch.kidsplayer.player.BtState
import ch.kidsplayer.ui.theme.Cream
import ch.kidsplayer.ui.theme.Mint
import ch.kidsplayer.ui.theme.Plum
import ch.kidsplayer.ui.theme.Sky

/** Runder Knopf in der Übersicht: blau = Bluetooth-Gerät verbunden. */
@Composable
fun BluetoothButton(state: BtState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val connected = state.connectedDevice != null
    BigRoundButton(
        icon = if (connected) Icons.Rounded.BluetoothConnected else Icons.Rounded.Bluetooth,
        contentDescription = stringResource(R.string.cd_bluetooth),
        onClick = onClick,
        modifier = modifier,
        size = 96.dp,
        container = if (connected) Sky else Color.White.copy(alpha = 0.7f),
        content = if (connected) Color.White else Plum.copy(alpha = 0.6f),
    )
}

private fun iconFor(kind: AudioDeviceKind): ImageVector = when (kind) {
    AudioDeviceKind.HEADPHONES -> Icons.Rounded.Headphones
    AudioDeviceKind.SPEAKER, AudioDeviceKind.OTHER -> Icons.Rounded.Speaker
}

/**
 * Vollbild-Auswahl: gekoppelte Kopfhörer/Lautsprecher und "Handy" (eingebauter Lautsprecher).
 * Schliesst sich selbst, sobald die gewünschte Verbindung steht.
 */
@Composable
fun BluetoothPicker(
    state: BtState,
    onConnect: (String) -> Unit,
    onPhoneSpeaker: () -> Unit,
    onClose: () -> Unit,
) {
    val throttle = rememberClickThrottle(800)
    var requested by remember { mutableStateOf<String?>(null) }
    // Verbindung steht → Auswahl schliessen.
    LaunchedEffect(state.connecting, state.connectedDevice?.address) {
        val r = requested
        if (r != null && state.connecting == null && state.connectedDevice?.address == r) onClose()
        if (r != null && state.connecting == null && state.connectedDevice?.address != r) requested = null
    }

    Box(
        Modifier.fillMaxSize().background(Cream)
            // Taps auf den Hintergrund nicht an die Übersicht durchreichen.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
    ) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                DeviceChoice(
                    icon = Icons.Rounded.PhoneAndroid,
                    label = stringResource(R.string.bt_phone),
                    active = state.connectedDevice == null && state.connecting == null,
                    busy = false,
                    onClick = throttle.guard {
                        requested = null
                        onPhoneSpeaker()
                        onClose()
                    },
                )
                state.devices.forEach { d: BtAudioDevice ->
                    DeviceChoice(
                        icon = iconFor(d.kind),
                        label = d.name,
                        active = d.connected,
                        busy = state.connecting == d.address,
                        onClick = throttle.guard {
                            if (d.connected) {
                                onClose()
                            } else {
                                requested = d.address
                                onConnect(d.address)
                            }
                        },
                    )
                }
            }
            Spacer(Modifier.height(40.dp))
            BigRoundButton(Icons.Rounded.Close, stringResource(R.string.cd_close), throttle.guard(onClose),
                container = Plum, size = 100.dp)
        }
    }
}

@Composable
private fun DeviceChoice(icon: ImageVector, label: String, active: Boolean, busy: Boolean, onClick: () -> Unit) {
    Column(Modifier.width(150.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            BigRoundButton(
                icon = icon,
                contentDescription = label,
                onClick = onClick,
                size = 130.dp,
                container = if (active) Sky else Mint.copy(alpha = 0.55f),
                content = if (active) Color.White else Plum,
            )
            if (busy) CircularProgressIndicator(Modifier.size(146.dp), color = Plum, strokeWidth = 6.dp)
        }
        Spacer(Modifier.height(8.dp))
        // Für die Eltern lesbar; Kinder erkennen ihr Gerät am Symbol und an der Farbe.
        Text(
            label, style = MaterialTheme.typography.titleMedium, color = Plum, textAlign = TextAlign.Center,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}
