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
import me.purpurcof.modularvanish.api.ModularVanishAPI
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.api.feature.Configurable
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.internal.paper.*
import me.purpurcof.modularvanish.internal.paper.nms.PaperPackets
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.cachedVanishUser
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.getCachedOrCreateVanishUser
import me.purpurcof.modularvanish.paper.api.PaperVanishUser.Companion.bukkitAdapt
import me.purpurcof.modularvanish.paper.api.event.PaperUserUnVanishEvent
import me.purpurcof.modularvanish.paper.api.event.PaperUserVanishEvent
import me.purpurcof.modularvanish.paper.feature.ListenedFeature
import org.bukkit.GameMode
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.player.PlayerGameModeChangeEvent
import org.bukkit.event.player.PlayerJoinEvent

@RegisteredFeature
@Serializable
@SerialName("level")
class FeatureLevel(
    @YamlComment(
        "This feature is a CRITICAL feature! do NOT disable this feature if you don't know what you're doing.",
        "",
        "If true, players will see vanished players as spectators.",
    )
    @Configurable val seeAsSpectator: Boolean = true,
    @YamlComment(
        "The method to use to determine the vanish level of a player.",
        "",
        "Options:",
        "- PERMISSION: The vanish level is determined by player permission (permission: modularvanish.level.<level>).",
        "- DATABASE: The vanish level is determined by the vanish level stored in the database. (you can use plugin internal command to change database vanish level)",
    )
    val levelMethod: LevelMethod = LevelMethod.PERMISSION,
) : ListenedFeature() {

    @Transient override val id = "level"
    override var enabled: Boolean = true

    @Transient override val critical: Boolean = true

    @EventHandler
    private fun onVanish(event: PaperUserVanishEvent) {
        val user = event.user
        if (!isActive(user)) return
        runSync({
            if (!user.isVanished) return@runSync
            val player = user.player() ?: return@runSync
            for (onlinePlayer in onlinePlayers.filter { it.uniqueId != user.uniqueId }) {
                val viewer = onlinePlayer.getCachedOrCreateVanishUser()
                if (!viewer.canSee(user)) {
                    onEntity(onlinePlayer) { onlinePlayer.hidePlayer(plugin, player) }
                } else {
                    if (seeAsSpectator) {
                        PaperPackets.sendGameModeUpdate(onlinePlayer, player, GameMode.SPECTATOR)
                    }
                }
            }
        }, 1)
    }

    @EventHandler
    private fun onUnVanish(event: PaperUserUnVanishEvent) {
        val user = event.user
        if (!isActive(user) || !seeAsSpectator) return
        runSync({
            if (user.isVanished) return@runSync
            val player = user.player() ?: return@runSync
            onEntity(player) {
                val mode = player.gameMode
                for (onlinePlayer in onlinePlayers.filter { it.uniqueId != user.uniqueId }) {
                    val viewer = onlinePlayer.getCachedOrCreateVanishUser()
                    if (viewer.canSee(user)) {
                        PaperPackets.sendGameModeUpdate(onlinePlayer, player, mode)
                    }
                }
            }
        }, 1)
    }

    @EventHandler
    private fun onGameModeChange(event: PlayerGameModeChangeEvent) {
        val player = event.player
        val user = event.player.cachedVanishUser() ?: return
        if (!isActive(user) || !seeAsSpectator) return
        if (!user.isVanished) return
        for (onlinePlayer in onlinePlayers.filter { it.uniqueId != user.uniqueId }) {
            val viewer = onlinePlayer.getCachedOrCreateVanishUser()
            if (viewer.canSee(user)) {
                runSync({
                    if (!user.isVanished) return@runSync
                    PaperPackets.sendGameModeUpdate(onlinePlayer, player, GameMode.SPECTATOR)
                }, 5)
            } else {
                onEntity(onlinePlayer) { onlinePlayer.hidePlayer(plugin, player) }
            }
        }
    }

    @EventHandler
    private fun onPlayerJoin(event: PlayerJoinEvent) {
        if (!ModularVanishAPI.isInitialized()) return
        val player = event.player
        val vanishUser = player.cachedVanishUser()
        if ((vanishUser != null && !isActive(vanishUser)) || !isActive() || !seeAsSpectator) return
        runSync({
            if (!player.isOnline) return@runSync
            val viewer = player.getCachedOrCreateVanishUser()
            for (user in VanishAPI.get().getCacheService().getVanishUsers().getVanished().filter { it.bukkitAdapt().player() != null && it.uniqueId != player.uniqueId }) {
                val vanishedPlayer = user.bukkitAdapt().player() ?: continue
                if (viewer.canSee(user)) {
                    PaperPackets.sendGameModeUpdate(player, vanishedPlayer, GameMode.SPECTATOR)
                }
            }
        }, 1)
    }

    @EventHandler
    private fun hideOthersOnJoin(event: PlayerJoinEvent) {
        if (!ModularVanishAPI.isInitialized()) return
        val player = event.player
        val user = player.cachedVanishUser()
        if ((user != null && !isActive(user)) || !isActive()) return
        runSync({
            if (!player.isOnline) return@runSync
            val viewer = player.getCachedOrCreateVanishUser()
            onEntity(player) {
                for (user in VanishAPI.get().getCacheService().getVanishUsers().getVanished().filter { it.bukkitAdapt().player() != null && it.uniqueId != player.uniqueId }) {
                    val vanishedPlayer = user.bukkitAdapt().player() ?: continue
                    if (!viewer.canSee(user)) {
                        player.hidePlayer(plugin, vanishedPlayer)
                    }
                }
            }
        }, 1)
    }

    @Serializable
    enum class LevelMethod {
        PERMISSION,
        DATABASE,
    }
}
