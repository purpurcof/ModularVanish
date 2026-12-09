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
import com.google.gson.TypeAdapter
import java.util.*
import kotlin.reflect.KClass

data class PayloadWrapper<P>(
    val uniqueId: UUID = UUID.randomUUID(),
    val payload: P,
    val behaviour: PayloadBehaviour = PayloadBehaviour.FORWARD,
    var source: String? = null,
    val target: String? = null,
    val excludeSource: Boolean = false,
) {
    constructor(payload: P, behaviour: PayloadBehaviour = PayloadBehaviour.FORWARD): this(UUID.randomUUID(), payload, behaviour)

    companion object {
        private var gson = Gson()
        private val typeAdapters = mutableMapOf<Class<*>, Any>()

        fun registerAdapter(type: Class<*>, adapter: TypeAdapter<*>) {
            typeAdapters[type] = adapter
            updateGson()
        }

        fun registerSerializer(type: Class<*>, serializer: Any) {
            typeAdapters[type] = serializer
            updateGson()
        }

        fun registerDeserializer(type: Class<*>, deserializer: Any) {
            typeAdapters[type] = deserializer
            updateGson()
        }

        fun unregisterAdapter(type: Class<*>) {
            typeAdapters.remove(type)
            updateGson()
        }

        fun unregisterSerializer(type: Class<*>) {
            typeAdapters.remove(type)
            updateGson()
        }

        fun unregisterDeserializer(type: Class<*>) {
            typeAdapters.remove(type)
            updateGson()
        }

        private fun updateGson() {
            val builder = GsonBuilder()
            for ((clazz, adapter) in typeAdapters) {
                builder.registerTypeAdapter(clazz, adapter)
            }
            gson = builder.create()
        }

        fun PayloadWrapper<*>.asJson(): String {
            return gson.toJson(this, PayloadWrapper::class.java)
        }

        fun <P> String.asPayloadWrapper(): PayloadWrapper<P> {
            return gson.fromJson<PayloadWrapper<P>>(this, PayloadWrapper::class.java)
        }

        fun <P> String.asPayloadWrapper(clazz: Class<P>): PayloadWrapper<P> {
            return gson.fromJson<PayloadWrapper<P>>(this, PayloadWrapper::class.java)
        }

        fun <P> String.asOptionalPayloadWrapper(): PayloadWrapper<P>? {
            return try {
                gson.fromJson<PayloadWrapper<P>>(this, PayloadWrapper::class.java)
            } catch (_: Exception) { null }
        }

        fun <P : Any> PayloadWrapper<*>.typedPayload(payloadType: KClass<P>): P {
            return try {
                gson.fromJson(gson.toJson(this.payload), payloadType.java)
            } catch (e: JsonIOException) {
                throw IllegalStateException("Could not convert payload to $this", e)
            }
        }

        fun <P> P.toPayloadWrapper(behaviour: PayloadBehaviour = PayloadBehaviour.FORWARD): PayloadWrapper<P> {
            return PayloadWrapper(
                payload = this,
                behaviour = behaviour
            )
        }
    }
}