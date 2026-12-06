package ch.kidsplayer.data

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * PIN wird nie im Klartext gespeichert: PBKDF2-HMAC-SHA256 mit zufälligem Salt.
 * Format: "pbkdf2-sha256$<iterationen>$<salt-b64>$<hash-b64>"
 */
object PinHasher {
    const val MIN_LENGTH = 4
    const val MAX_LENGTH = 8
    private const val PREFIX = "pbkdf2-sha256"
    private const val DEFAULT_ITERATIONS = 120_000
    private const val SALT_BYTES = 16
    private const val KEY_BITS = 256
    private val random = SecureRandom()

    fun isValidPin(pin: String): Boolean = pin.length in MIN_LENGTH..MAX_LENGTH && pin.all { it in '0'..'9' }

    fun hash(pin: String, iterations: Int = DEFAULT_ITERATIONS, salt: ByteArray = newSalt()): String {
        require(isValidPin(pin)) { "PIN muss $MIN_LENGTH–$MAX_LENGTH Ziffern haben" }
        val enc = Base64.getEncoder()
        return listOf(PREFIX, iterations.toString(), enc.encodeToString(salt), enc.encodeToString(derive(pin, salt, iterations)))
            .joinToString("$")
    }

    fun verify(pin: String, stored: String?): Boolean {
        if (stored.isNullOrEmpty() || !isValidPin(pin)) return false
        val parts = stored.split("$")
        if (parts.size != 4 || parts[0] != PREFIX) return false
        val iterations = parts[1].toIntOrNull()?.takeIf { it > 0 } ?: return false
        val dec = Base64.getDecoder()
        val salt = runCatching { dec.decode(parts[2]) }.getOrNull() ?: return false
        val expected = runCatching { dec.decode(parts[3]) }.getOrNull() ?: return false
        // Konstante Laufzeit beim Vergleich
        return MessageDigest.isEqual(derive(pin, salt, iterations), expected)
    }

    private fun newSalt() = ByteArray(SALT_BYTES).also { random.nextBytes(it) }

    private fun derive(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, KEY_BITS)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}

/**
 * Bremst Ausprobieren: nach [freeAttempts] Fehlversuchen wächst die Sperrzeit (30s, 60s, 120s … max. 15 min).
 */
class PinAttemptLimiter(
    private val freeAttempts: Int = 5,
    private val baseLockMs: Long = 30_000,
    private val maxLockMs: Long = 15 * 60_000,
    private val clock: () -> Long,
) {
    private var failures = 0
    private var lockedUntil = 0L

    fun remainingLockMs(): Long = (lockedUntil - clock()).coerceAtLeast(0)
    fun isLocked(): Boolean = remainingLockMs() > 0

    fun onFailure() {
        failures++
        if (failures >= freeAttempts) {
            val steps = (failures - freeAttempts).coerceAtMost(20)
            lockedUntil = clock() + (baseLockMs shl steps).coerceAtMost(maxLockMs)
        }
    }

    fun onSuccess() {
        failures = 0
        lockedUntil = 0
    }
}
