package ch.kidsplayer.ui.parents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ch.kidsplayer.data.PinHasher

/**
 * Number pad for the parent PIN. "OK" passes a valid PIN to [onSubmit] and clears the input;
 * the caller reports errors via [message]. A new [resetKey] also clears the input.
 */
@Composable
fun PinPad(
    title: String,
    message: String?,
    busy: Boolean,
    onSubmit: (String) -> Unit,
    onCancel: (() -> Unit)?,
    resetKey: Any? = Unit,
) {
    var pin by rememberSaveable(resetKey) { mutableStateOf("") }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 420.dp).verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(
                message ?: "${PinHasher.MIN_LENGTH}–${PinHasher.MAX_LENGTH} Ziffern",
                color = if (message != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                if (pin.isEmpty()) " " else "●".repeat(pin.length),
                fontSize = 32.sp, letterSpacing = 8.sp,
            )
            Spacer(Modifier.height(16.dp))
            val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("<", "0", "OK"))
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                    row.forEach { key ->
                        FilledTonalIconButton(
                            enabled = !busy,
                            onClick = {
                                when (key) {
                                    "<" -> pin = pin.dropLast(1)
                                    "OK" -> if (PinHasher.isValidPin(pin)) {
                                        onSubmit(pin)
                                        pin = ""
                                    }
                                    else -> if (pin.length < PinHasher.MAX_LENGTH) pin += key
                                }
                            },
                            modifier = Modifier.size(76.dp),
                            shape = CircleShape,
                        ) {
                            when (key) {
                                "<" -> Icon(Icons.AutoMirrored.Rounded.Backspace, "Löschen")
                                "OK" -> Icon(Icons.Rounded.Check, "OK", tint = if (PinHasher.isValidPin(pin)) Color(0xFF2E7D32) else Color.Gray)
                                else -> Text(key, fontSize = 28.sp)
                            }
                        }
                    }
                }
            }
            if (onCancel != null) {
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onCancel) {
                    Icon(Icons.Rounded.Close, null)
                    Text("Abbrechen")
                }
            }
        }
    }
}
