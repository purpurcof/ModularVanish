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
package me.purpurcof.modularvanish.internal.paper.nms

import me.purpurcof.modularvanish.internal.paper.PaperRuntime
import me.purpurcof.modularvanish.internal.paper.onEntity
import org.bukkit.GameMode
import org.bukkit.entity.Player
import java.lang.reflect.Constructor
import java.lang.reflect.Field
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.lang.reflect.RecordComponent
import java.util.EnumSet
import java.util.UUID

/**
 * Minimal reflective helper for the few things the Bukkit/Paper API does not expose.
 *
 * Only the tab-list game mode spoof needs a native packet: Paper has no API to display a
 * different game mode in the player list without changing the player's actual game mode.
 * Everything else (potion effects, hiding entities) uses native Paper API.
 */
object PaperPackets {

    private const val PACKET_CLASS = "net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket"

    private val packetClass by lazy { Class.forName(PACKET_CLASS) }
    private val actionClass by lazy { Class.forName("$PACKET_CLASS\$Action") }
    private val entryClass by lazy { Class.forName("$PACKET_CLASS\$Entry") }
    private val gameTypeClass by lazy { Class.forName("net.minecraft.world.level.GameType") }

    private val updateGameModeAction by lazy {
        actionClass.enumConstants?.firstOrNull { (it as Enum<*>).name == "UPDATE_GAME_MODE" }
            ?: error("ClientboundPlayerInfoUpdatePacket.Action has no UPDATE_GAME_MODE constant")
    }

    private val gameTypeValueOf by lazy { gameTypeClass.getMethod("valueOf", String::class.java) }

    private val entryComponents by lazy {
        requireNotNull(entryClass.recordComponents) { "$PACKET_CLASS\$Entry is not a record" }
    }
    private val entryConstructor by lazy {
        entryClass.getDeclaredConstructor(*entryComponents.map { it.type }.toTypedArray())
    }

    private val packetConstructor: Constructor<*> by lazy {
        // Match the exact List<Entry> overload. Collection<ServerPlayer> is also assignable
        // from List and would throw a ClassCastException when given our Entry instances.
        packetClass.constructors.firstOrNull {
            it.parameterCount == 2 &&
                it.parameterTypes[0] == EnumSet::class.java &&
                it.parameterTypes[1] == List::class.java
        } ?: error("$PACKET_CLASS has no (EnumSet, List) constructor")
    }

    private val singleEnumSet by lazy { EnumSet::class.java.getMethod("of", Enum::class.java) }

    @Volatile
    private var lastWarningAt = 0L

    /**
     * Makes [viewer] see [target] with the given [gameMode] in the tab list, without
     * touching the actual game mode of [target].
     */
    @JvmStatic
    fun sendGameModeUpdate(viewer: Player, target: Player, gameMode: GameMode) {
        if (!viewer.isOnline) return
        onEntity(viewer) {
            if (!viewer.isOnline) return@onEntity
            runCatching {
                val gameType = gameTypeValueOf.invoke(null, gameMode.name.uppercase())
                val arguments = entryComponents.map { component ->
                    entryValue(component, target, gameType)
                }.toTypedArray()
                val entry = entryConstructor.newInstance(*arguments)
                val actions = singleEnumSet.invoke(null, updateGameModeAction)
                val packet = packetConstructor.newInstance(actions, listOf(entry))

                val handle = findHandleMethod(viewer).invoke(viewer)
                val connection = findField(handle, "connection").get(handle)
                    ?: error("${viewer.name} is not connected")
                val send = connection.javaClass.methods.firstOrNull {
                    it.name == "send" && it.parameterCount == 1 && it.parameterTypes[0].isInstance(packet)
                } ?: error("${connection.javaClass.name} has no send(Packet) method")
                send.invoke(connection, packet)
            }.onFailure { throwable ->
                // Each call keeps trying: a failure can be transient (an early call during
                // startup), so it must not disable the spoof until restart. Only the log
                // line is rate-limited.
                val now = System.currentTimeMillis()
                if (now - lastWarningAt >= WARNING_INTERVAL_MILLIS) {
                    lastWarningAt = now
                    PaperRuntime.warn(
                        "Failed to send the tab-list game mode packet. Vanished players may not appear as spectators: ${describeFailure(throwable)}",
                    )
                }
            }
        }
    }

    private fun entryValue(component: RecordComponent, target: Player, gameType: Any?): Any? = when (component.name) {
        "profileId" -> target.uniqueId

        "gameMode" -> gameType

        "listed", "showHat" -> false

        "latency", "listOrder" -> 0

        else -> when (component.type) {
            gameTypeClass -> gameType
            UUID::class.java -> target.uniqueId
            Boolean::class.javaPrimitiveType -> false
            Int::class.javaPrimitiveType -> 0
            Long::class.javaPrimitiveType -> 0L
            Double::class.javaPrimitiveType -> 0.0
            Float::class.javaPrimitiveType -> 0.0f
            Short::class.javaPrimitiveType -> 0.toShort()
            Byte::class.javaPrimitiveType -> 0.toByte()
            Char::class.javaPrimitiveType -> '\u0000'
            else -> null
        }
    }

    private fun findHandleMethod(viewer: Player): Method {
        val candidates = viewer.javaClass.methods.filter { it.name == "getHandle" && it.parameterCount == 0 }
        return candidates.firstOrNull { candidate ->
            candidates.all { other -> other.returnType.isAssignableFrom(candidate.returnType) }
        } ?: error("${viewer.javaClass.name} has no getHandle() method")
    }

    private fun findField(handle: Any, name: String): Field {
        val type = handle.javaClass
        var current: Class<*>? = type
        while (current != null) {
            val field = runCatching { current.getDeclaredField(name) }.getOrNull()
            if (field != null) {
                if (!field.canAccess(handle) && !field.trySetAccessible()) {
                    error("${type.name}.$name is not accessible")
                }
                return field
            }
            current = current.superclass
        }
        error("${type.name} has no $name field")
    }

    private fun describeFailure(throwable: Throwable): String {
        val cause = (throwable as? InvocationTargetException)?.targetException ?: throwable
        val message = cause.message
        return if (message.isNullOrBlank()) cause.javaClass.name else "${cause.javaClass.name}: $message"
    }

    private const val WARNING_INTERVAL_MILLIS = 5 * 60 * 1000L
}
