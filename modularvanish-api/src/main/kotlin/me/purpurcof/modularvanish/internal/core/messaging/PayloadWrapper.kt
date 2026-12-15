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

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonIOException
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.TypeAdapter
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.reflect.KClass

data class PayloadWrapper<P>(
    val uniqueId: UUID = UUID.randomUUID(),
    val payload: P,
    val behaviour: PayloadBehaviour = PayloadBehaviour.FORWARD,
    var source: String? = null,
    val target: String? = null,
    val excludeSource: Boolean = false,
    val channel: String? = null,
    val signature: String? = null,
) {
    constructor(payload: P, behaviour: PayloadBehaviour = PayloadBehaviour.FORWARD) : this(UUID.randomUUID(), payload, behaviour)

    companion object {
        /**
         * A signed frame older or newer than this window is rejected. The window is
         * generous enough to tolerate clock skew between servers on one network.
         */
        private const val FRESHNESS_WINDOW_MS = 120_000L

        /** Number of nonces kept for replay detection before expired ones are pruned. */
        private const val NONCE_CACHE_LIMIT = 4096

        private val seenNonces = ConcurrentHashMap<String, Long>()

        private val adapterLock = Any()

        @Volatile
        private var gson = Gson()
        private val typeAdapters = ConcurrentHashMap<Class<*>, Any>()

        fun registerAdapter(type: Class<*>, adapter: TypeAdapter<*>) {
            synchronized(adapterLock) {
                typeAdapters[type] = adapter
                updateGson()
            }
        }

        fun registerSerializer(type: Class<*>, serializer: Any) {
            synchronized(adapterLock) {
                typeAdapters[type] = serializer
                updateGson()
            }
        }

        fun registerDeserializer(type: Class<*>, deserializer: Any) {
            synchronized(adapterLock) {
                typeAdapters[type] = deserializer
                updateGson()
            }
        }

        fun unregisterAdapter(type: Class<*>) {
            synchronized(adapterLock) {
                typeAdapters.remove(type)
                updateGson()
            }
        }

        fun unregisterSerializer(type: Class<*>) {
            synchronized(adapterLock) {
                typeAdapters.remove(type)
                updateGson()
            }
        }

        fun unregisterDeserializer(type: Class<*>) {
            synchronized(adapterLock) {
                typeAdapters.remove(type)
                updateGson()
            }
        }

        private fun updateGson() {
            val builder = GsonBuilder()
            for ((clazz, adapter) in typeAdapters) {
                builder.registerTypeAdapter(clazz, adapter)
            }
            gson = builder.create()
        }

        fun PayloadWrapper<*>.asJson(channel: String? = null): String {
            val element = JsonParser.parseString(gson.toJson(this, PayloadWrapper::class.java)).asJsonObject
            if (channel != null) {
                element.addProperty("channel", channel)
            }
            element.remove("signature")

            // Signed freshness markers make captured frames useless: they are part of
            // the HMAC input and are checked by parsePayloadWrapper().
            element.addProperty("timestamp", System.currentTimeMillis())
            element.addProperty("nonce", UUID.randomUUID().toString())

            val secret = MessageSigner.secret
            if (secret.isNotEmpty()) {
                element.addProperty("signature", MessageSigner.sign(secret, element.toString()))
            }

            return element.toString()
        }

        fun <P> String.asPayloadWrapper(): PayloadWrapper<P> = parsePayloadWrapper(this)

        fun <P> String.asOptionalPayloadWrapper(): PayloadWrapper<P>? = try {
            parsePayloadWrapper(this)
        } catch (_: Exception) {
            null
        }

        private fun <P> parsePayloadWrapper(message: String): PayloadWrapper<P> {
            val element = JsonParser.parseString(message).asJsonObject

            val secret = MessageSigner.secret
            if (secret.isNotEmpty()) {
                val signature = element.get("signature")?.takeIf { !it.isJsonNull }?.asString
                val unsigned = element.deepCopy().apply { remove("signature") }
                if (!MessageSigner.verify(secret, unsigned.toString(), signature)) {
                    throw SecurityException("Invalid message signature")
                }
                verifyFreshness(element)
            }

            return gson.fromJson<PayloadWrapper<P>>(element, PayloadWrapper::class.java)
        }

        /**
         * Rejects stale frames and frames whose nonce has already been seen. Signed
         * frames produced by older builds have no timestamp and stay accepted so a
         * rolling network upgrade does not break message delivery.
         */
        private fun verifyFreshness(element: JsonObject) {
            val timestamp = element.get("timestamp")?.takeIf { !it.isJsonNull }?.asLong ?: return
            val nonce = element.get("nonce")?.takeIf { !it.isJsonNull }?.asString
            if (nonce.isNullOrEmpty()) throw SecurityException("Missing message nonce")

            val now = System.currentTimeMillis()
            if (abs(now - timestamp) > FRESHNESS_WINDOW_MS) {
                throw SecurityException("Stale message timestamp")
            }

            val expiry = timestamp + FRESHNESS_WINDOW_MS
            while (true) {
                val existing = seenNonces.putIfAbsent(nonce, expiry)
                if (existing == null) break
                if (existing > now) throw SecurityException("Replayed message nonce")
                if (seenNonces.replace(nonce, existing, expiry)) break
            }
            if (seenNonces.size > NONCE_CACHE_LIMIT || (seenNonces.size and 0xFF) == 0) {
                seenNonces.entries.removeIf { (_, expiresAt) -> expiresAt <= now }
                while (seenNonces.size > NONCE_CACHE_LIMIT) {
                    val oldest = seenNonces.entries.minByOrNull { it.value } ?: break
                    seenNonces.remove(oldest.key, oldest.value)
                }
            }
        }

        fun <P : Any> PayloadWrapper<*>.typedPayload(payloadType: KClass<P>): P = try {
            gson.fromJson(gson.toJson(this.payload), payloadType.java)
        } catch (e: JsonIOException) {
            throw IllegalStateException("Could not convert payload to $this", e)
        }

        fun <P> P.toPayloadWrapper(behaviour: PayloadBehaviour = PayloadBehaviour.FORWARD): PayloadWrapper<P> = PayloadWrapper(
            payload = this,
            behaviour = behaviour,
        )
    }
}
