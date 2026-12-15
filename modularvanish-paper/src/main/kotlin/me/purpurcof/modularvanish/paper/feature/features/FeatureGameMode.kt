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
package me.purpurcof.modularvanish.paper.feature.features

import com.charleskorn.kaml.YamlComment
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.internal.paper.PaperRuntime.runSync
import me.purpurcof.modularvanish.internal.paper.onEntity
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.cachedVanishUser
import me.purpurcof.modularvanish.paper.api.event.PaperUserUnVanishEvent
import me.purpurcof.modularvanish.paper.api.event.PaperUserVanishEvent
import me.purpurcof.modularvanish.paper.feature.ListenedFeature
import org.bukkit.GameMode
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.player.PlayerGameModeChangeEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.event.player.PlayerToggleSneakEvent
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

@RegisteredFeature
@Serializable
@SerialName("gamemode")
class FeatureGameMode(
    @YamlComment("The fallback gamemode when the player is not vanished and doesn't have in-memory gamemode.")
    val fallbackMode: GameMode = GameMode.SURVIVAL,
    @YamlComment("Update gamemode history on gamemode change event.")
    val checkGameModeChange: Boolean = false,
    @YamlComment("Change gamemode to spectator on double-sneak")
    val checkToggleSneak: Boolean = true,
    val timeWindowTicks: Long = 8,
) : ListenedFeature() {

    @Transient override val id = "gamemode"
    override var enabled: Boolean = true

    @Transient val sneakMap = ConcurrentHashMap<UUID, GameMode>()

    @Transient val sneakList = ConcurrentHashMap.newKeySet<UUID>()

    @EventHandler
    private fun onToggleSneak(event: PlayerToggleSneakEvent) {
        if (!checkToggleSneak) return
        val player = event.player
        val user = player.cachedVanishUser() ?: return
        if (!player.isSneaking || !user.isVanished || !isActive(user)) return
        val uniqueId = player.uniqueId
        if (sneakList.contains(uniqueId)) {
            if (player.gameMode == GameMode.SPECTATOR) {
                val allowFlight = player.allowFlight
                val isFlying = player.isFlying
                player.gameMode = sneakMap.remove(uniqueId) ?: fallbackMode
                player.allowFlight = allowFlight
                player.isFlying = isFlying
            } else {
                sneakMap[uniqueId] = player.gameMode
                player.gameMode = GameMode.SPECTATOR
            }
        } else {
            if (player.gameMode != GameMode.SPECTATOR) {
                sneakMap[uniqueId] = player.gameMode
            }
            sneakList.add(uniqueId)
            runSync(player, {
                sneakList.remove(uniqueId)
            }, timeWindowTicks)
        }
    }

    @EventHandler
    private fun onGameModeChange(event: PlayerGameModeChangeEvent) {
        if (!checkGameModeChange) return
        val player = event.player
        if (player.cachedVanishUser()?.isVanished != false) return
        sneakMap[player.uniqueId] = event.newGameMode
    }

    @EventHandler
    fun onVanish(event: PaperUserVanishEvent) {
        if (event.isCancelled) return
        val user = event.user
        val player = user.player() ?: return
        onEntity(player) {
            sneakMap.remove(player.uniqueId)
            if (player.gameMode == GameMode.SPECTATOR) return@onEntity
            val allowFlight = player.allowFlight
            val isFlying = player.isFlying
            sneakMap[player.uniqueId] = player.gameMode
            player.allowFlight = allowFlight
            player.isFlying = isFlying
        }
    }

    @EventHandler
    private fun onUnVanish(event: PaperUserUnVanishEvent) {
        if (event.isCancelled) return
        val user = event.user
        val player = user.player() ?: return
        onEntity(player) {
            val previousMode = sneakMap.remove(player.uniqueId) ?: return@onEntity
            // Only undo the spectator mode this feature applied; a gamemode change
            // made by the player while vanished must be kept.
            if (player.gameMode != GameMode.SPECTATOR) return@onEntity
            val allowFlight = player.allowFlight
            val isFlying = player.isFlying
            player.gameMode = previousMode
            player.allowFlight = allowFlight
            player.isFlying = isFlying
        }
    }

    @EventHandler
    private fun onQuit(event: PlayerQuitEvent) {
        sneakMap.remove(event.player.uniqueId)
        sneakList.remove(event.player.uniqueId)
    }
}
