package com.example.engine

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.example.data.preferences.DataTableItem
import com.example.data.preferences.DefaultDataField
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * AES-256-GCM at-rest secret vault backed by the Android Keystore.
 *
 * Stored encrypted values use the format `enc:v1:<base64(12-byte IV || ciphertext+GCM-tag)>`.
 * Old plaintext values are still readable via [decryptIfEncrypted] and migrated to encrypted form
 * on first load by [com.example.data.preferences.WorkspaceToolsRepository].
 */
object SecretVault {
  const val ENC_PREFIX = "enc:v1:"
  const val EXPORT_PLACEHOLDER = "[SECRET]"
  const val KEY_ALIAS = "pulsedroid_secret_vault_aes_gcm_v1"

  private const val ANDROID_KEYSTORE = "AndroidKeyStore"
  private const val TRANSFORMATION = "AES/GCM/NoPadding"
  private const val GCM_TAG_BITS = 128
  private const val IV_LENGTH_BYTES = 12
  private const val KEY_SIZE_BITS = 256

  private val EXTRA_SECRET_KEYWORDS =
    listOf(
      "security answer",
      "security_answer",
      "api key",
      "api_key",
      "apikey",
      "auth token",
      "access token",
      "refresh token",
      "private key",
      "private_key",
      "bearer",
      "token",
      "cvv",
      "cvc",
      "ssn",
      "pin code",
      "pin_code",
      "pin",
    )

  /** Injectable cipher abstraction used by pure-JVM unit tests (no AndroidKeyStore required). */
  interface SecretCipher {
    fun encrypt(plaintext: String): String
    fun decrypt(stored: String): String
  }

  @Volatile private var testCipherOverride: SecretCipher? = null

  private val androidKeystoreCipher =
    object : SecretCipher {
      override fun encrypt(plaintext: String): String {
        val secretKey = getOrCreateKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        val payload = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, payload, 0, iv.size)
        System.arraycopy(ciphertext, 0, payload, iv.size, ciphertext.size)
        return ENC_PREFIX + encodeBase64(payload)
      }

      override fun decrypt(stored: String): String {
        val encoded = stored.removePrefix(ENC_PREFIX)
        val payload = decodeBase64(encoded)
        if (payload.size <= IV_LENGTH_BYTES) return ""
        val iv = payload.copyOfRange(0, IV_LENGTH_BYTES)
        val ciphertext = payload.copyOfRange(IV_LENGTH_BYTES, payload.size)
        val secretKey = getOrCreateKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
      }
    }

  private fun activeCipher(): SecretCipher = testCipherOverride ?: androidKeystoreCipher

  /** Overrides the underlying cipher for unit testing. Pass `null` to restore AndroidKeyStore. */
  fun overrideCipherForTesting(cipher: SecretCipher?) {
    testCipherOverride = cipher
  }

  fun isEncrypted(value: String?): Boolean = value != null && value.startsWith(ENC_PREFIX)

  fun isExportPlaceholder(value: String?): Boolean = value?.trim() == EXPORT_PLACEHOLDER

  /**
   * Returns `true` if a field or column label represents a sensitive credential that must be
   * encrypted at rest, masked in UI/logs/HUD, and redacted from exports.
   */
  fun isSecretLabel(label: String): Boolean {
    val clean = label.trim()
    if (clean.isBlank()) return false
    if (FieldTypeMapper.classifyColumnName(clean).isSecret) return true
    val lower = clean.lowercase().replace('-', ' ').replace('_', ' ')
    return EXTRA_SECRET_KEYWORDS.any { kw ->
      val normalized = kw.replace('_', ' ')
      if (normalized.length <= 3) {
        Regex("\\b${Regex.escape(normalized)}\\b").containsMatchIn(lower)
      } else {
        lower.contains(normalized)
      }
    }
  }

  fun isSecretField(field: DefaultDataField): Boolean =
    field.isSecret || isSecretLabel(field.label) || isEncrypted(field.value)

  fun isSecretColumn(table: DataTableItem, columnName: String): Boolean {
    val target = columnName.trim()
    return table.secretColumns.any { it.equals(target, ignoreCase = true) } ||
      isSecretLabel(target)
  }

  /**
   * Encrypts [value] when non-blank and not already encrypted. Returns `""` for blank values or
   * redacted export placeholders so placeholders are never persisted as real secrets.
   */
  fun encryptIfNeeded(value: String): String {
    if (value.isBlank()) return ""
    if (isExportPlaceholder(value)) return ""
    if (isEncrypted(value)) return value
    return activeCipher().encrypt(value)
  }

  /**
   * Decrypts [value] if prefixed with [ENC_PREFIX]; otherwise returns legacy plaintext unchanged.
   * Returns `""` on decryption failure so ciphertext is never leaked or typed into a form.
   */
  fun decryptIfEncrypted(value: String): String {
    if (value.isEmpty()) return ""
    if (!isEncrypted(value)) return value
    return runCatching { activeCipher().decrypt(value) }.getOrDefault("")
  }

  /**
   * Builds a pure-JVM AES-256-GCM [SecretCipher] from an in-memory [SecretKey] (used in unit tests
   * and avoids depending on AndroidKeyStore or API 26 `java.util.Base64`).
   */
  internal fun createKeyCipher(secretKey: SecretKey): SecretCipher =
    object : SecretCipher {
      private val random = SecureRandom()

      override fun encrypt(plaintext: String): String {
        val iv = ByteArray(IV_LENGTH_BYTES).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        val payload = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, payload, 0, iv.size)
        System.arraycopy(ciphertext, 0, payload, iv.size, ciphertext.size)
        return ENC_PREFIX + encodeBase64(payload)
      }

      override fun decrypt(stored: String): String {
        val encoded = stored.removePrefix(ENC_PREFIX)
        val payload = decodeBase64(encoded)
        if (payload.size <= IV_LENGTH_BYTES) return ""
        val iv = payload.copyOfRange(0, IV_LENGTH_BYTES)
        val ciphertext = payload.copyOfRange(IV_LENGTH_BYTES, payload.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
      }
    }

  private fun getOrCreateKey(): SecretKey {
    val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
    if (existing != null) return existing

    val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    val spec =
      KeyGenParameterSpec.Builder(
          KEY_ALIAS,
          KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(KEY_SIZE_BITS)
        .setRandomizedEncryptionRequired(true)
        .build()
    keyGen.init(spec)
    return keyGen.generateKey()
  }

  private const val B64_ALPHABET =
    "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

  private val B64_DECODE_TABLE =
    IntArray(128) { -1 }.apply {
      B64_ALPHABET.forEachIndexed { idx, ch -> this[ch.code] = idx }
    }

  /** RFC 4648 Base64 encoder compatible with minSdk 24 and pure JVM tests. */
  internal fun encodeBase64(input: ByteArray): String {
    if (input.isEmpty()) return ""
    val out = StringBuilder(((input.size + 2) / 3) * 4)
    var i = 0
    while (i < input.size) {
      val b0 = input[i].toInt() and 0xFF
      val hasB1 = i + 1 < input.size
      val hasB2 = i + 2 < input.size
      val b1 = if (hasB1) input[i + 1].toInt() and 0xFF else 0
      val b2 = if (hasB2) input[i + 2].toInt() and 0xFF else 0
      val triple = (b0 shl 16) or (b1 shl 8) or b2
      out.append(B64_ALPHABET[(triple ushr 18) and 0x3F])
      out.append(B64_ALPHABET[(triple ushr 12) and 0x3F])
      out.append(if (hasB1) B64_ALPHABET[(triple ushr 6) and 0x3F] else '=')
      out.append(if (hasB2) B64_ALPHABET[triple and 0x3F] else '=')
      i += 3
    }
    return out.toString()
  }

  /** RFC 4648 Base64 decoder compatible with minSdk 24 and pure JVM tests. */
  internal fun decodeBase64(input: String): ByteArray {
    val clean = input.filter { it != '\n' && it != '\r' && it != ' ' && it != '\t' }
    if (clean.isEmpty()) return ByteArray(0)
    val padding =
      when {
        clean.endsWith("==") -> 2
        clean.endsWith("=") -> 1
        else -> 0
      }
    val outLen = (clean.length / 4) * 3 - padding
    if (outLen <= 0) return ByteArray(0)
    val out = ByteArray(outLen)
    var inIdx = 0
    var outIdx = 0
    while (inIdx + 3 < clean.length) {
      val c0 = decodeChar(clean[inIdx])
      val c1 = decodeChar(clean[inIdx + 1])
      val c2 = if (clean[inIdx + 2] == '=') 0 else decodeChar(clean[inIdx + 2])
      val c3 = if (clean[inIdx + 3] == '=') 0 else decodeChar(clean[inIdx + 3])
      if (c0 < 0 || c1 < 0 || c2 < 0 || c3 < 0) return ByteArray(0)
      val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
      if (outIdx < outLen) out[outIdx++] = ((triple ushr 16) and 0xFF).toByte()
      if (outIdx < outLen) out[outIdx++] = ((triple ushr 8) and 0xFF).toByte()
      if (outIdx < outLen) out[outIdx++] = (triple and 0xFF).toByte()
      inIdx += 4
    }
    return out
  }

  private fun decodeChar(ch: Char): Int {
    val code = ch.code
    return if (code in 0..127) B64_DECODE_TABLE[code] else -1
  }
}
