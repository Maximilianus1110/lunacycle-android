package de.lunacycle.core.data.security

import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.Arrays
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

@Serializable
data class EncryptedBackupEnvelope(
    @SerialName("encrypted")
    val encrypted: Boolean = true,
    @SerialName("version")
    val version: Int = BackupCrypto.CURRENT_CRYPTO_VERSION,
    @SerialName("kdf")
    val kdf: String = BackupCrypto.KDF_PBKDF2_SHA256,
    @SerialName("iterations")
    val iterations: Int = BackupCrypto.DEFAULT_ITERATIONS,
    @SerialName("salt")
    val saltBase64: String,
    @SerialName("iv")
    val ivBase64: String,
    @SerialName("ciphertext")
    val ciphertextBase64: String,
)

sealed interface BackupDecryptionResult {
    data class Success(val plaintextJson: String) : BackupDecryptionResult
    data object MissingPassphrase : BackupDecryptionResult
    data object WrongPassphraseOrCorrupted : BackupDecryptionResult
    data class UnsupportedFormat(val detail: String) : BackupDecryptionResult
}

class BackupCrypto(
    private val secureRandom: SecureRandom = SecureRandom(),
) {
    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
        isLenient = false
        prettyPrint = true
    }

    fun isEncryptedEnvelope(rawText: String): Boolean {
        if (rawText.isBlank()) return false
        val root = try {
            json.parseToJsonElement(rawText)
        } catch (_: Exception) {
            return false
        }
        val obj = root as? JsonObject ?: return false
        return (obj["encrypted"] as? JsonPrimitive)?.booleanOrNull == true
    }

    fun encrypt(plaintextJson: String, passphrase: String): String {
        require(passphrase.isNotEmpty()) { "Passphrase must not be empty" }

        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
        val keyBytes = deriveAesKey(passphrase, salt, DEFAULT_ITERATIONS)

        return try {
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            val keySpec = SecretKeySpec(keyBytes, KEY_ALGORITHM)
            val gcmSpec = GCMParameterSpec(GCM_TAG_BITS, iv)
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, gcmSpec)
            cipher.updateAAD(AAD_BYTES)
            val ciphertext = cipher.doFinal(plaintextJson.toByteArray(Charsets.UTF_8))

            val encoder = Base64.getEncoder()
            val envelope = EncryptedBackupEnvelope(
                encrypted = true,
                version = CURRENT_CRYPTO_VERSION,
                kdf = KDF_PBKDF2_SHA256,
                iterations = DEFAULT_ITERATIONS,
                saltBase64 = encoder.encodeToString(salt),
                ivBase64 = encoder.encodeToString(iv),
                ciphertextBase64 = encoder.encodeToString(ciphertext),
            )
            json.encodeToString(EncryptedBackupEnvelope.serializer(), envelope)
        } finally {
            Arrays.fill(salt, 0)
            Arrays.fill(iv, 0)
            Arrays.fill(keyBytes, 0)
        }
    }

    fun decrypt(envelopeJson: String, passphrase: String?): BackupDecryptionResult {
        if (passphrase.isNullOrEmpty()) {
            return BackupDecryptionResult.MissingPassphrase
        }

        val envelope = try {
            json.decodeFromString(EncryptedBackupEnvelope.serializer(), envelopeJson)
        } catch (e: SerializationException) {
            return BackupDecryptionResult.UnsupportedFormat(e.message ?: "Invalid encrypted envelope")
        } catch (e: IllegalArgumentException) {
            return BackupDecryptionResult.UnsupportedFormat(e.message ?: "Invalid encrypted envelope")
        }

        if (!envelope.encrypted) {
            return BackupDecryptionResult.UnsupportedFormat("Envelope encrypted flag is false")
        }
        if (envelope.version != CURRENT_CRYPTO_VERSION) {
            return BackupDecryptionResult.UnsupportedFormat("Unsupported crypto version: ${envelope.version}")
        }
        if (envelope.kdf != KDF_PBKDF2_SHA256) {
            return BackupDecryptionResult.UnsupportedFormat("Unsupported KDF: ${envelope.kdf}")
        }
        if (envelope.iterations !in MIN_ITERATIONS..MAX_ITERATIONS) {
            return BackupDecryptionResult.UnsupportedFormat("Invalid KDF iterations: ${envelope.iterations}")
        }

        val decoder = Base64.getDecoder()
        val salt = try {
            decoder.decode(envelope.saltBase64)
        } catch (_: IllegalArgumentException) {
            return BackupDecryptionResult.WrongPassphraseOrCorrupted
        }
        val iv = try {
            decoder.decode(envelope.ivBase64)
        } catch (_: IllegalArgumentException) {
            return BackupDecryptionResult.WrongPassphraseOrCorrupted
        }
        val ciphertext = try {
            decoder.decode(envelope.ciphertextBase64)
        } catch (_: IllegalArgumentException) {
            return BackupDecryptionResult.WrongPassphraseOrCorrupted
        }

        if (salt.isEmpty() || iv.size != IV_BYTES || ciphertext.size <= GCM_TAG_BYTES) {
            return BackupDecryptionResult.WrongPassphraseOrCorrupted
        }

        val keyBytes = deriveAesKey(passphrase, salt, envelope.iterations)
        return try {
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            val keySpec = SecretKeySpec(keyBytes, KEY_ALGORITHM)
            val gcmSpec = GCMParameterSpec(GCM_TAG_BITS, iv)
            cipher.init(Cipher.DECRYPT_MODE, keySpec, gcmSpec)
            cipher.updateAAD(AAD_BYTES)
            val plaintextBytes = cipher.doFinal(ciphertext)
            BackupDecryptionResult.Success(String(plaintextBytes, Charsets.UTF_8))
        } catch (_: GeneralSecurityException) {
            BackupDecryptionResult.WrongPassphraseOrCorrupted
        } catch (_: IllegalArgumentException) {
            BackupDecryptionResult.WrongPassphraseOrCorrupted
        } finally {
            Arrays.fill(salt, 0)
            Arrays.fill(iv, 0)
            Arrays.fill(keyBytes, 0)
        }
    }

    private fun deriveAesKey(passphrase: String, salt: ByteArray, iterations: Int): ByteArray {
        val chars = passphrase.toCharArray()
        val spec = PBEKeySpec(chars, salt, iterations, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(KDF_PBKDF2_SHA256).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            Arrays.fill(chars, '\u0000')
        }
    }

    companion object {
        const val CURRENT_CRYPTO_VERSION = 1
        const val KDF_PBKDF2_SHA256 = "PBKDF2WithHmacSHA256"
        const val DEFAULT_ITERATIONS = 120_000
        const val MIN_ITERATIONS = 10_000
        const val MAX_ITERATIONS = 1_000_000
        const val SALT_BYTES = 16
        const val IV_BYTES = 12
        const val GCM_TAG_BITS = 128
        const val GCM_TAG_BYTES = GCM_TAG_BITS / 8
        const val KEY_LENGTH_BITS = 256

        private const val KEY_ALGORITHM = "AES"
        private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
        private val AAD_BYTES = "lunacycle-backup-v1".toByteArray(Charsets.UTF_8)
    }
}
