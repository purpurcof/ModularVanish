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
package me.purpurcof.modularvanish.paper

import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.api.feature.Features
import me.purpurcof.modularvanish.internal.paper.launch
import me.purpurcof.modularvanish.internal.paper.nms.PaperPackets
import me.purpurcof.modularvanish.internal.paper.plugin
import me.purpurcof.modularvanish.internal.paper.registerListener
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.cachedVanishUser
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.getCachedOrCreateVanishUser
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.getOrAddUser
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.user
import me.purpurcof.modularvanish.paper.api.PaperVanishUser.Companion.bukkitAdapt
import me.purpurcof.modularvanish.paper.config.Settings
import me.purpurcof.modularvanish.paper.feature.features.FeatureLevel
import org.bukkit.Bukkit
import org.bukkit.GameMode
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent

object VanishManager : Listener {

    init {
        registerListener(this)
    }

    @EventHandler
    private fun addUserOnJoin(event: PlayerJoinEvent) {
        if (Settings.get().general.proxyMode) return

        val player = event.player
        launch {
            player.getOrAddUser()
        }
    }

    @EventHandler
    private fun makeUserOfflineOnQuit(event: PlayerQuitEvent) {
        if (Settings.get().general.proxyMode) return

        val player = event.player

        launch {
            // Never create a user here: a cache miss must not persist vanish rows
            // for players who never used the plugin.
            val user = player.uniqueId.user().await()
                ?: VanishAPI.get().getCacheService().getUsers().getUser(player.uniqueId)
                ?: return@launch
            user.isOnline = false
            user.save()
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    private fun hideVanishedPlayersForJoinedPlayer(event: PlayerJoinEvent) {
        for (vanishedUser in VanishAPI.get().getCacheService().getVanishUsers().getOnlineVanished()) {
            vanishedUser.bukkitAdapt().hideFor(event.player)
        }
    }

    fun refreshVisibility(player: Player) {
        scheduleRefresh(player)
        if (player.cachedVanishUser()?.isVanished != true) return
        for (onlinePlayer in Bukkit.getOnlinePlayers()) {
            if (onlinePlayer.uniqueId == player.uniqueId) continue
            scheduleRefresh(onlinePlayer)
        }
    }

    private fun scheduleRefresh(player: Player) {
        player.scheduler.run(plugin, { _ -> refreshVisibilityNow(player) }, null)
    }

    private fun refreshVisibilityNow(player: Player) {
        if (!player.isOnline) return
        player.recalculatePermissions()

        val levelFeature = Features.findFeature<FeatureLevel>()
        val viewer = player.getCachedOrCreateVanishUser()
        for (vanishedUser in VanishAPI.get().getCacheService().getVanishUsers().getVanished()) {
            if (vanishedUser.uniqueId == player.uniqueId) continue
            val target = vanishedUser.bukkitAdapt().player() ?: continue
            if (viewer.canSee(vanishedUser)) {
                player.showPlayer(plugin, target)
                if (levelFeature != null && levelFeature.isActive(vanishedUser) && levelFeature.seeAsSpectator) {
                    PaperPackets.sendGameModeUpdate(player, target, GameMode.SPECTATOR)
                }
            } else {
                player.hidePlayer(plugin, target)
            }
        }
    }
}
