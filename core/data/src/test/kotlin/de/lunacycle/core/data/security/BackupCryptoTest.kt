package de.lunacycle.core.data.security

import java.util.Base64
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCryptoTest {
    private val crypto = BackupCrypto()

    @Test
    fun roundTripEncryptAndDecryptPreservesUtf8ContentAndHidesPlaintext() {
        val plaintext = """{"schemaVersion":1,"note":"Krämpfe, Müdigkeit 🌙 secret_token_xyz"}"""
        val encrypted = crypto.encrypt(plaintext, "Geheim123!")

        assertTrue(crypto.isEncryptedEnvelope(encrypted))
        assertFalse(encrypted.contains("secret_token_xyz"))
        assertFalse(encrypted.contains("Krämpfe"))
        assertFalse(encrypted.contains("schemaVersion"))

        val decrypted = crypto.decrypt(encrypted, "Geheim123!")
        assertEquals(BackupDecryptionResult.Success(plaintext), decrypted)
    }

    @Test
    fun wrongOrMissingPassphraseAndTamperedCiphertextFailCleanly() {
        val plaintext = """{"schemaVersion":1,"episodes":[]}"""
        val encrypted = crypto.encrypt(plaintext, "CorrectPass!")

        assertEquals(BackupDecryptionResult.MissingPassphrase, crypto.decrypt(encrypted, null))
        assertEquals(BackupDecryptionResult.MissingPassphrase, crypto.decrypt(encrypted, ""))
        assertEquals(
            BackupDecryptionResult.WrongPassphraseOrCorrupted,
            crypto.decrypt(encrypted, "WrongPass!"),
        )

        // Tamper ciphertext byte
        val envelope = Json.decodeFromString(EncryptedBackupEnvelope.serializer(), encrypted)
        val cipherBytes = Base64.getDecoder().decode(envelope.ciphertextBase64)
        cipherBytes[0] = (cipherBytes[0].toInt() xor 0xFF).toByte()
        val tampered = Json.encodeToString(
            EncryptedBackupEnvelope.serializer(),
            envelope.copy(ciphertextBase64 = Base64.getEncoder().encodeToString(cipherBytes)),
        )
        assertEquals(
            BackupDecryptionResult.WrongPassphraseOrCorrupted,
            crypto.decrypt(tampered, "CorrectPass!"),
        )

        // Tamper version
        val badVersion = Json.encodeToString(
            EncryptedBackupEnvelope.serializer(),
            envelope.copy(version = 99),
        )
        assertTrue(crypto.decrypt(badVersion, "CorrectPass!") is BackupDecryptionResult.UnsupportedFormat)

        // Non-encrypted JSON returns false for isEncryptedEnvelope
        assertFalse(crypto.isEncryptedEnvelope(plaintext))
        assertFalse(crypto.isEncryptedEnvelope("<html>not json</html>"))
    }
}
