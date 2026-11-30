package com.honeyday.app.security

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Yedek dosyası şifrelemesi: AES-256-GCM, anahtar kullanıcı parolasından PBKDF2 ile türetilir.
 * GCM etiketi sayesinde yanlış parola veya bozulmuş dosya güvenle tespit edilir.
 */
object BackupCrypto {
    const val ITERATIONS = 120_000

    data class Sealed(val salt: String, val iv: String, val data: String, val iterations: Int)

    class WrongPasswordException : Exception("Parola hatalı veya yedek dosyası bozuk")

    private fun key(password: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, iterations, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(bytes, "AES")
    }

    fun encrypt(plain: ByteArray, password: CharArray, iterations: Int = ITERATIONS): Sealed {
        val rnd = SecureRandom()
        val salt = ByteArray(16).also(rnd::nextBytes)
        val iv = ByteArray(12).also(rnd::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(password, salt, iterations), GCMParameterSpec(128, iv))
        val enc = Base64.getEncoder()
        return Sealed(enc.encodeToString(salt), enc.encodeToString(iv), enc.encodeToString(cipher.doFinal(plain)), iterations)
    }

    fun decrypt(sealed: Sealed, password: CharArray): ByteArray {
        val dec = Base64.getDecoder()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(password, dec.decode(sealed.salt), sealed.iterations), GCMParameterSpec(128, dec.decode(sealed.iv)))
        return try {
            cipher.doFinal(dec.decode(sealed.data))
        } catch (e: AEADBadTagException) {
            throw WrongPasswordException()
        }
    }
}
