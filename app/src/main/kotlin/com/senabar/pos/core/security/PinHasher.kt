package com.senabar.pos.core.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Salted PBKDF2-HMAC-SHA256 PIN hashing with constant-time comparison so plaintext PINs
 * are never persisted locally in Room or synced to Google Sheets.
 */
object PinHasher {
  private const val ALGORITHM = "PBKDF2WithHmacSHA256"
  private const val ITERATIONS = 15_000
  private const val KEY_LENGTH_BITS = 256
  private const val SALT_BYTES = 16
  private const val FORMAT_PREFIX_V2 = "pbkdf2_v2"
  private const val FORMAT_PREFIX_V1 = "pbkdf2_v1"

  private val secureRandom = SecureRandom()

  private val COMMON_WEAK_PINS = setOf(
    "0000", "1111", "2222", "3333", "4444", "5555", "6666", "7777", "8888", "9999",
    "1234", "4321", "12345", "123456", "654321", "000000"
  )

  fun isValidPinFormat(pin: String): Boolean =
    pin.length in 4..6 && pin.all { it in '0'..'9' }

  fun isWeakPin(pin: String): Boolean =
    pin in COMMON_WEAK_PINS || (pin.isNotEmpty() && pin.all { it == pin[0] })

  fun hashPin(pin: String): String {
    require(isValidPinFormat(pin)) { "PIN must be 4 to 6 numeric digits." }
    val salt = ByteArray(SALT_BYTES)
    secureRandom.nextBytes(salt)
    val hash = deriveKey(pin, salt, ITERATIONS)
    val encoder = Base64.getEncoder()
    return "$FORMAT_PREFIX_V2:$ITERATIONS:${encoder.encodeToString(salt)}:${encoder.encodeToString(hash)}"
  }

  fun verifyPin(pin: String, storedHash: String): Boolean {
    if (!isValidPinFormat(pin)) return false
    val parts = storedHash.split(":")
    if (parts.size != 4) return false
    if (parts[0] != FORMAT_PREFIX_V2 && parts[0] != FORMAT_PREFIX_V1) return false
    val iterations = parts[1].toIntOrNull() ?: return false
    if (iterations < 1_000 || iterations > 500_000) return false
    val decoder = Base64.getDecoder()
    val salt = runCatching { decoder.decode(parts[2]) }.getOrNull() ?: return false
    val expected = runCatching { decoder.decode(parts[3]) }.getOrNull() ?: return false
    if (salt.size < 8 || expected.isEmpty()) return false
    val actual = deriveKey(pin, salt, iterations)
    return MessageDigest.isEqual(expected, actual)
  }

  private fun deriveKey(pin: String, salt: ByteArray, iterations: Int): ByteArray {
    val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
    return try {
      SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
    } finally {
      spec.clearPassword()
    }
  }
}
