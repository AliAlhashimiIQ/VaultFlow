package com.example.domain

import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/**
 * Offline unlock codes for copies sold outside Google Play.
 *
 * The seller signs the buyer's app ID with a private key that never ships. The app holds only the
 * public key, so it can check a code without a server and nobody can make one from the APK.
 * See tools/license.py for the other half.
 */
object License {
    private const val PREFIX = "VF1"

    /** Eight easy-to-read characters, stable for this phone. */
    fun appId(deviceSeed: String): String {
        val alphabet = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
        val hash = MessageDigest.getInstance("SHA-256").digest("vaultflow:$deviceSeed".toByteArray())
        val chars = (0 until 8).map { alphabet[(hash[it].toInt() and 0xFF) % alphabet.length] }.joinToString("")
        return chars.take(4) + "-" + chars.drop(4)
    }

    /** Accepts the bare code, a code broken over lines, or the seller's whole message with the code in it. */
    fun isValid(code: String, appId: String, publicKeyBase64: String): Boolean {
        val after = code.substringAfter("$PREFIX.", code).trim()
        val candidates = setOf(after.takeWhile { it.isLetterOrDigit() && it.code < 128 || it in "-_" }, after.filterNot { it.isWhitespace() })
        return candidates.any { verifies(it, appId, publicKeyBase64) }
    }

    private fun verifies(signature: String, appId: String, publicKeyBase64: String): Boolean = try {
        val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(publicKeyBase64)))
        Signature.getInstance("SHA256withECDSA").run {
            initVerify(key)
            update("$PREFIX|${appId.uppercase()}|pro".toByteArray())
            verify(Base64.getUrlDecoder().decode(signature))
        }
    } catch (_: Exception) {
        false
    }
}
