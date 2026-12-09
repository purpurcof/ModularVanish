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

import kotlin.reflect.KClass

data class MessageMeta<P : Any, S : Any>(
    val namespace: String,
    val name: String,
    val payloadType: KClass<P>,
    val resultType: KClass<S>,
) {
    fun id(): String {
        return "$namespace:$name"
    }

    companion object {
        inline fun <reified P : Any, reified S : Any> create(namespace: String, name: String): MessageMeta<P, S> {
            return MessageMeta(namespace, name, P::class, S::class)
        }
    }
}