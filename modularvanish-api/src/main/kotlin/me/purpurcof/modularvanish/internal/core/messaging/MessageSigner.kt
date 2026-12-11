/*
 * This file is derived from Syrent/SayanVanish (https://github.com/Syrent/SayanVanish),
 * which is licensed under the GNU General Public License v3.0.
 *
 * SayanVanish: Copyright (C) SayanVanish contributors.
 * ModularVanish modifications: Copyright (C) the ModularVanish project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY;
 * without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program.
 * If not, see <https://www.gnu.org/licenses/>.
 */
package me.purpurcof.modularvanish.internal.core.messaging

import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Signs and verifies inter-server messages with a shared secret.
 *
 * An empty [secret] disables signing, which keeps networks that have not configured a
 * secret working after an upgrade.
 */
object MessageSigner {

    private const val ALGORITHM = "HmacSHA256"

    @Volatile
    var secret: String = ""
        private set

    @JvmStatic
    fun configure(secret: String) {
        this.secret = secret
    }

    @JvmStatic
    fun sign(secret: String, payload: String): String {
        val mac = Mac.getInstance(ALGORITHM)
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), ALGORITHM))
        return mac.doFinal(payload.toByteArray(Charsets.UTF_8)).toHex()
    }

    @JvmStatic
    fun verify(secret: String, payload: String, signature: String?): Boolean {
        if (signature.isNullOrEmpty()) return false
        return MessageDigest.isEqual(
            sign(secret, payload).toByteArray(Charsets.UTF_8),
            signature.toByteArray(Charsets.UTF_8),
        )
    }

    @JvmStatic
    fun matches(expected: String, provided: String?): Boolean {
        if (provided == null) return false
        return MessageDigest.isEqual(expected.toByteArray(Charsets.UTF_8), provided.toByteArray(Charsets.UTF_8))
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}
