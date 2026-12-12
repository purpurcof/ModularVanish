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

import com.google.gson.JsonParser
import me.purpurcof.modularvanish.internal.core.messaging.PayloadWrapper.Companion.asJson
import me.purpurcof.modularvanish.internal.core.messaging.PayloadWrapper.Companion.asPayloadWrapper
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class PayloadWrapperTest {

    @AfterEach
    fun resetSecret() {
        MessageSigner.configure("")
    }

    @Test
    fun `signed messages round trip`() {
        MessageSigner.configure("test-secret")

        val json = PayloadWrapper(payload = mapOf("name" to "alice")).asJson("modularvanish:test")
        val parsed = json.asPayloadWrapper<Map<String, String>>()

        assertEquals("modularvanish:test", parsed.channel)
        assertEquals("alice", parsed.payload["name"])
    }

    @Test
    fun `tampered messages are rejected`() {
        MessageSigner.configure("test-secret")

        val json = PayloadWrapper(payload = mapOf("name" to "alice")).asJson("modularvanish:test")

        assertThrows(SecurityException::class.java) {
            json.replace("alice", "mallory").asPayloadWrapper<Map<String, String>>()
        }
    }

    @Test
    fun `unsigned messages are rejected when a secret is configured`() {
        val unsigned = PayloadWrapper(payload = mapOf("name" to "alice")).asJson("modularvanish:test")
        MessageSigner.configure("test-secret")

        assertThrows(SecurityException::class.java) {
            unsigned.asPayloadWrapper<Map<String, String>>()
        }
    }

    @Test
    fun `replayed messages are rejected`() {
        MessageSigner.configure("test-secret")
        val json = PayloadWrapper(payload = mapOf("name" to "alice")).asJson("modularvanish:test")

        assertEquals("alice", json.asPayloadWrapper<Map<String, String>>().payload["name"])
        assertThrows(SecurityException::class.java) {
            json.asPayloadWrapper<Map<String, String>>()
        }
    }

    @Test
    fun `stale messages are rejected`() {
        MessageSigner.configure("test-secret")
        val element = JsonParser.parseString(
            PayloadWrapper(payload = mapOf("name" to "alice")).asJson("modularvanish:test"),
        ).asJsonObject
        element.addProperty("timestamp", System.currentTimeMillis() - 10 * 60 * 1000)
        element.remove("signature")
        element.addProperty("signature", MessageSigner.sign(MessageSigner.secret, element.toString()))

        assertThrows(SecurityException::class.java) {
            element.toString().asPayloadWrapper<Map<String, String>>()
        }
    }

    @Test
    fun `legacy signed messages without freshness markers are accepted`() {
        MessageSigner.configure("test-secret")
        val element = JsonParser.parseString(
            PayloadWrapper(payload = mapOf("name" to "bob")).asJson("modularvanish:test"),
        ).asJsonObject
        element.remove("timestamp")
        element.remove("nonce")
        element.remove("signature")
        element.addProperty("signature", MessageSigner.sign(MessageSigner.secret, element.toString()))

        assertEquals("bob", element.toString().asPayloadWrapper<Map<String, String>>().payload["name"])
    }
}
