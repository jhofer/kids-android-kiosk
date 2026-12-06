package ch.kidsplayer.ui.parents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ch.kidsplayer.config.ConfigSource
import ch.kidsplayer.config.ConfigState
import ch.kidsplayer.data.Settings
import ch.kidsplayer.kiosk.KioskStatus
import ch.kidsplayer.kiosk.NightWindow
import ch.kidsplayer.player.ConnectionStatus
import ch.kidsplayer.player.PlayerUiState

data class ParentUiState(
    val settings: Settings,
    val config: ConfigState,
    val player: PlayerUiState,
    val kiosk: KioskStatus,
    val sleepRemainingMin: Int?,
    val message: String?,
    /** Heute schon gehörte Minuten (für das Tageslimit). */
    val usedTodayMin: Int = 0,
    /** Client-ID der Spotify-App (Developer Dashboard). */
    val spotifyClientId: String = "",
    /** Nachtsperre gerade aktiv (Kinder sehen den Mond). */
    val nightLockActive: Boolean = false,
    /** Tageslimit erreicht (Kinder sehen die Sanduhr). */
    val timeUp: Boolean = false,
)

interface ParentActions {
    fun closeParents()
    fun saveConfigUrl(url: String)
    fun reloadContent()
    fun setMaxVolume(percent: Int)
    fun setSleepTimer(minutes: Int)
    fun setDailyLimit(minutes: Int)
    fun setFocusMode(enabled: Boolean)
    fun releaseFocusLock()
    fun setFocusChooseSec(sec: Int)
    fun setFocusZapSec(sec: Int)
    fun setShakeToStop(enabled: Boolean)
    fun grantExtraTime(minutes: Int)
    fun resetDailyUsage()
    fun setNightLock(enabled: Boolean, start: Int, end: Int)
    fun saveSpotifyClientId(clientId: String)
    fun reauthorizeSpotify()
    fun reconnectSpotify()
    fun changePin()
    fun stopKiosk()
    fun startKiosk()
    fun removeDeviceOwner()
    fun openBluetoothSettings()
}

private val SLEEP_OPTIONS = listOf(0, 15, 30, 45, 60, 90)
private val DAILY_LIMIT_OPTIONS = listOf(0, 30, 60, 90, 120, 180)

@Composable
fun ParentScreen(state: ParentUiState, actions: ParentActions) {
    val s = state.settings
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Elternbereich", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                Button(onClick = actions::closeParents) { Text("Fertig") }
            }
            state.message?.let { Text(it, color = MaterialTheme.colorScheme.tertiary) }
            LockNotice(state, actions)

            Section("Spotify") {
                val p = state.player
                val status = when (p.connection) {
                    ConnectionStatus.CONNECTED -> "Verbunden"
                    ConnectionStatus.CONNECTING -> "Verbinde …"
                    ConnectionStatus.RECONNECTING -> "Verbindung verloren – neuer Versuch läuft"
                    ConnectionStatus.UNAVAILABLE -> "Nicht verfügbar"
                }
                Text("Status: $status")
                p.problem?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                p.trackTitle?.let { Text("Läuft: $it${p.artist?.let { a -> " – $a" } ?: ""}", style = MaterialTheme.typography.bodySmall) }
                if (state.kiosk.lockTaskActive) {
                    Text(
                        "Tipp: Falls die Autorisierung einen Browser öffnen muss, vorher den Kiosk (unten) pausieren.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                var clientId by rememberSaveable(state.spotifyClientId) { mutableStateOf(state.spotifyClientId) }
                OutlinedTextField(
                    value = clientId, onValueChange = { clientId = it },
                    label = { Text("Client-ID (developer.spotify.com)") }, singleLine = true,
                    isError = clientId.isBlank(),
                    modifier = Modifier.fillMaxWidth(),
                )
                // FlowRow: bei grosser Systemschrift umbrechen statt Buchstaben zu stapeln.
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { actions.saveSpotifyClientId(clientId) },
                        enabled = clientId.trim() != state.spotifyClientId,
                    ) { Text("Client-ID speichern") }
                    Button(onClick = actions::reauthorizeSpotify) { Text("Spotify neu autorisieren") }
                    OutlinedButton(onClick = actions::reconnectSpotify) { Text("Neu verbinden") }
                }
            }

            Section("Inhalte") {
                var url by rememberSaveable(s.configUrl) { mutableStateOf(s.configUrl) }
                OutlinedTextField(
                    value = url, onValueChange = { url = it },
                    label = { Text("Config-URL (JSON)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                )
                val src = when (state.config.source) {
                    ConfigSource.REMOTE -> "aus dem Internet"
                    ConfigSource.CACHE -> "aus dem lokalen Cache (offline)"
                    ConfigSource.BUNDLED -> "mitgelieferte Config"
                    ConfigSource.NONE -> "–"
                }
                Text("${state.config.items.size} Kacheln, $src" + if (state.config.loading) " – lade …" else "")
                state.config.lastError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { actions.saveConfigUrl(url) }, enabled = url.trim() != s.configUrl) { Text("URL speichern") }
                    OutlinedButton(onClick = actions::reloadContent) { Text("Inhalte neu laden") }
                }
            }

            Section("Maximale Lautstärke: ${s.maxVolumePercent} %") {
                var v by remember(s.maxVolumePercent) { mutableFloatStateOf(s.maxVolumePercent.toFloat()) }
                Slider(
                    value = v, onValueChange = { v = it },
                    onValueChangeFinished = { actions.setMaxVolume(v.toInt()) },
                    valueRange = 0f..100f, steps = 19,
                )
            }

            Section("Schlaf-Timer") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SLEEP_OPTIONS.forEach { m ->
                        FilterChip(
                            selected = s.sleepTimerMinutes == m,
                            onClick = { actions.setSleepTimer(m) },
                            label = { Text(if (m == 0) "Aus" else "$m") },
                        )
                    }
                }
                Text(
                    if (s.sleepTimerMinutes == 0) "Kein Timer" else "Wiedergabe stoppt ${s.sleepTimerMinutes} Minuten nach dem Start." +
                        (state.sleepRemainingMin?.let { " Noch ca. $it min." } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Section("Fokus-Modus (gegen Zapping)") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Aktiv", Modifier.weight(1f))
                    Switch(checked = s.focusMode, onCheckedChange = actions::setFocusMode)
                }
                Text(
                    "Läuft ein angetipptes Lied ${s.focusChooseSec} s, geht der Bildschirm aus und bleibt schwarz, bis das Lied zu Ende ist. " +
                        "Danach spielt das Album weiter, ohne erneut zu sperren. " +
                        "Wird ${secText(s.focusZapSec)} lang gezappt, stoppt die Musik und alles ist 5 min gesperrt. " +
                        "Balken am Rand: links bis der Bildschirm ausgeht, rechts bis zur Zapping-Sperre. " +
                        "Eltern-Ecke funktioniert auch auf dem schwarzen Bildschirm.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text("Bildschirm aus nach", style = MaterialTheme.typography.labelLarge)
                SecondsChips(CHOOSE_OPTIONS, s.focusChooseSec, actions::setFocusChooseSec)
                Text("Zapping-Sperre nach", style = MaterialTheme.typography.labelLarge)
                SecondsChips(ZAP_OPTIONS, s.focusZapSec, actions::setFocusZapSec)
                OutlinedButton(onClick = actions::releaseFocusLock) { Text("Sperre jetzt aufheben") }
            }

            Section("Schütteln") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Handy schütteln stoppt die Musik", Modifier.weight(1f))
                    Switch(checked = s.shakeToStop, onCheckedChange = actions::setShakeToStop)
                }
            }

            Section("Tageslimit (Hörzeit pro Tag)") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DAILY_LIMIT_OPTIONS.forEach { m ->
                        FilterChip(
                            selected = s.dailyLimitMinutes == m,
                            onClick = { actions.setDailyLimit(m) },
                            label = { Text(if (m == 0) "Aus" else "$m") },
                        )
                    }
                }
                Text(
                    if (s.dailyLimitMinutes == 0) {
                        "Kein Limit. Heute gehört: ${state.usedTodayMin} min."
                    } else {
                        "Heute gehört: ${state.usedTodayMin} von ${s.dailyLimitMinutes} min. " +
                            "Danach pausiert die Musik und eine Sanduhr erscheint bis Mitternacht."
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { actions.grantExtraTime(15) }) { Text("+15 min für heute") }
                    OutlinedButton(onClick = actions::resetDailyUsage) { Text("Heute zurücksetzen") }
                }
            }

            Section("Nachtsperre") { NightLockEditor(s, actions) }

            Section("Bluetooth") {
                Text(
                    "Die Kinder können gekoppelte Kopfhörer und Lautsprecher selbst wählen (Knopf oben rechts " +
                        "in der Übersicht). Neue Geräte hier koppeln; danach mit Zurück in KidsPlayer – der Kiosk " +
                        "startet dann wieder von selbst.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedButton(onClick = actions::openBluetoothSettings) { Text("Bluetooth-Einstellungen öffnen") }
            }

            Section("Kiosk-Modus") {
                val k = state.kiosk
                if (!k.isDeviceOwner) {
                    Text(
                        "Die App ist kein Device Owner – der Kiosk-Modus ist nicht aktiv, Kinder können die App verlassen. " +
                            "Einrichtung: siehe README (adb shell dpm set-device-owner …).",
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    Text(if (k.lockTaskActive) "Aktiv – Gerät ist gesperrt." else "Pausiert (Wartung).")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (k.lockTaskActive) {
                            Button(onClick = actions::stopKiosk) { Text("Kiosk beenden (Wartung)") }
                        } else {
                            Button(onClick = actions::startKiosk) { Text("Kiosk wieder starten") }
                        }
                    }
                    var confirm by remember { mutableStateOf(false) }
                    TextButton(onClick = { confirm = true }) {
                        Text("Device Owner entfernen …", color = MaterialTheme.colorScheme.error)
                    }
                    if (confirm) {
                        AlertDialog(
                            onDismissRequest = { confirm = false },
                            title = { Text("Device Owner entfernen?") },
                            text = { Text("Der Kiosk-Schutz wird vollständig entfernt. Zum Wiederherstellen ist erneut adb nötig.") },
                            confirmButton = { TextButton(onClick = { confirm = false; actions.removeDeviceOwner() }) { Text("Entfernen") } },
                            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Abbrechen") } },
                        )
                    }
                }
                if (k.isDefaultLauncher.not()) {
                    Text(
                        "Hinweis: KidsPlayer ist nicht als Standard-Startbildschirm (Home-App) gesetzt.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            Section("Sicherheit") {
                OutlinedButton(onClick = actions::changePin) { Text("PIN ändern") }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun NightLockEditor(s: Settings, actions: ParentActions) {
    var start by rememberSaveable(s.nightStartMinutes) { mutableStateOf(NightWindow.format(s.nightStartMinutes)) }
    var end by rememberSaveable(s.nightEndMinutes) { mutableStateOf(NightWindow.format(s.nightEndMinutes)) }
    val startMin = NightWindow.parse(start)
    val endMin = NightWindow.parse(end)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Schlafbildschirm im Zeitfenster", modifier = Modifier.weight(1f))
        Switch(
            checked = s.nightLockEnabled,
            onCheckedChange = { on -> if (startMin != null && endMin != null) actions.setNightLock(on, startMin, endMin) },
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(start, { start = it }, label = { Text("von (HH:MM)") }, isError = startMin == null,
            singleLine = true, modifier = Modifier.weight(1f))
        OutlinedTextField(end, { end = it }, label = { Text("bis (HH:MM)") }, isError = endMin == null,
            singleLine = true, modifier = Modifier.weight(1f))
        OutlinedButton(
            enabled = startMin != null && endMin != null && (startMin != s.nightStartMinutes || endMin != s.nightEndMinutes),
            onClick = { actions.setNightLock(s.nightLockEnabled, startMin!!, endMin!!) },
        ) { Text("Übernehmen") }
    }
}

private fun secText(sec: Int) = if (sec % 60 == 0) "${sec / 60} min" else "$sec s"

@Composable
private fun SecondsChips(options: List<Int>, selected: Int, onSelect: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { sec ->
            FilterChip(selected = selected == sec, onClick = { onSelect(sec) }, label = { Text(secText(sec)) })
        }
    }
}

private val CHOOSE_OPTIONS = listOf(5, 10, 20, 30, 60)
private val ZAP_OPTIONS = listOf(30, 60, 120, 300)

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            HorizontalDivider()
            content()
        }
    }
}

/** Erklärt, warum die Kinder gerade gesperrt sind, und bietet den passenden Ausweg an. */
@Composable
private fun LockNotice(state: ParentUiState, actions: ParentActions) {
    if (!state.nightLockActive && !state.timeUp) return
    val s = state.settings
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.nightLockActive) {
                Text(
                    "Nachtsperre aktiv bis ${NightWindow.format(s.nightEndMinutes)} – die Kinder sehen den Mond. " +
                        "Ausschalten unten unter „Nachtsperre“.",
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            if (state.timeUp) {
                Text(
                    "Tageslimit erreicht (${state.usedTodayMin} von ${s.dailyLimitMinutes} min) – " +
                        "die Kinder sehen die Sanduhr bis Mitternacht.",
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { actions.grantExtraTime(15) }) { Text("+15 min für heute") }
                    OutlinedButton(onClick = actions::resetDailyUsage) { Text("Heute zurücksetzen") }
                    OutlinedButton(onClick = { actions.setDailyLimit(0) }) { Text("Limit aus") }
                }
            }
        }
    }
}
