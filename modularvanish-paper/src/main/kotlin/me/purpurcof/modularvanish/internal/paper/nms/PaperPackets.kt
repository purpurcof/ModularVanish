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
import org.bukkit.GameMode
import org.bukkit.entity.Player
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
        actionClass.enumConstants.first { (it as Enum<*>).name == "UPDATE_GAME_MODE" }
    }

    private val gameTypeValueOf by lazy { gameTypeClass.getMethod("valueOf", String::class.java) }

    private val entryComponents by lazy { entryClass.recordComponents }
    private val entryConstructor by lazy {
        entryClass.getDeclaredConstructor(*entryComponents.map { it.type }.toTypedArray())
    }

    private val packetConstructor by lazy {
        packetClass.constructors.first {
            it.parameterCount == 2 &&
                it.parameterTypes[0] == EnumSet::class.java &&
                it.parameterTypes[1].isAssignableFrom(List::class.java)
        }
    }

    private val singleEnumSet by lazy { EnumSet::class.java.getMethod("of", Enum::class.java) }

    private var warned = false

    /**
     * Makes [viewer] see [target] with the given [gameMode] in the tab list, without
     * touching the actual game mode of [target].
     */
    @JvmStatic
    fun sendGameModeUpdate(viewer: Player, target: Player, gameMode: GameMode) {
        runCatching {
            val gameType = gameTypeValueOf.invoke(null, gameMode.name.uppercase())
            val arguments = entryComponents.map { component ->
                when {
                    component.type == gameTypeClass -> gameType
                    component.type == UUID::class.java -> target.uniqueId
                    component.type == java.lang.Boolean.TYPE -> false
                    component.type == java.lang.Integer.TYPE -> 0
                    else -> null
                }
            }.toTypedArray()
            val entry = entryConstructor.newInstance(*arguments)
            val actions = singleEnumSet.invoke(null, updateGameModeAction)
            val packet = packetConstructor.newInstance(actions, listOf(entry))

            val handle = viewer.javaClass.getMethod("getHandle").invoke(viewer)
            val connection = handle.javaClass.getField("connection").get(handle)
            val send = connection.javaClass.methods.first {
                it.name == "send" && it.parameterCount == 1 && it.parameterTypes[0].isInstance(packet)
            }
            send.invoke(connection, packet)
        }.onFailure { throwable ->
            if (!warned) {
                warned = true
                PaperRuntime.warn(
                    "Failed to send the tab-list game mode packet. Vanished players may not appear as spectators: ${throwable.message}",
                )
            }
        }
    }
}
