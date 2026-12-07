package com.ryan.chargerguard

import android.content.Context
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object Security {
    private const val PREF = "guard_prefs"
    private const val SALT = "password_salt"
    private const val HASH = "password_hash"

    fun hasPassword(c: Context) = prefs(c).contains(HASH)

    fun setPassword(c: Context, password: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = derive(password, salt)
        prefs(c).edit()
            .putString(SALT, salt.joinToString("") { "%02x".format(it) })
            .putString(HASH, hash.joinToString("") { "%02x".format(it) })
            .apply()
    }

    fun verify(c: Context, password: String): Boolean {
        val p = prefs(c)
        val saltText = p.getString(SALT, null) ?: return false
        val hashText = p.getString(HASH, null) ?: return false
        val salt = hexToBytes(saltText)
        val expected = hexToBytes(hashText)
        return MessageDigest.isEqual(expected, derive(password, salt))
    }

    private fun derive(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, 150_000, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(spec).encoded
    }

    private fun hexToBytes(s: String) =
        ByteArray(s.length / 2) { i -> s.substring(i * 2, i * 2 + 2).toInt(16).toByte() }

    private fun prefs(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)
}
