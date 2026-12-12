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
package me.purpurcof.modularvanish.paper.feature.features.hook

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.cachedVanishUser
import me.purpurcof.modularvanish.paper.api.event.PaperUserUnVanishEvent
import me.purpurcof.modularvanish.paper.api.event.PaperUserVanishEvent
import me.purpurcof.modularvanish.paper.feature.HookFeature
import org.bukkit.Bukkit
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent
import org.dynmap.DynmapAPI

@RegisteredFeature
@Serializable
@SerialName("hook_dynmap")
class FeatureHookDynmap : HookFeature() {

    @Transient override val id = "hook_dynmap"
    override var enabled: Boolean = true
    override val plugin: String = "dynmap"

    override fun enable() {
        if (hasPlugin()) {
            registerImpl(DynmapHookImpl(this))
            (impl as? DynmapHookImpl)?.hideAll()
        }
        super.enable()
    }

    override fun disable(reload: Boolean) {
        (impl as? DynmapHookImpl)?.showAll()
        super.disable(reload)
    }
}

private class DynmapHookImpl(val feature: FeatureHookDynmap) : Listener {
    val api = Bukkit.getPluginManager().getPlugin("dynmap") as DynmapAPI

    @EventHandler
    private fun onVanish(event: PaperUserVanishEvent) {
        if (event.isCancelled) return
        val user = event.user
        if (!feature.isActive(user)) return
        api.setPlayerVisiblity(user.username, false)
    }

    @EventHandler
    private fun onUnVanish(event: PaperUserUnVanishEvent) {
        if (event.isCancelled) return
        val user = event.user
        if (!feature.isActive(user)) return
        api.setPlayerVisiblity(user.username, true)
    }

    @EventHandler(priority = EventPriority.MONITOR)
    private fun onJoin(event: PlayerJoinEvent) {
        val user = event.player.cachedVanishUser() ?: return
        if (!user.isVanished || !feature.isActive(user)) return
        api.setPlayerVisiblity(user.username, false)
    }

    fun hideAll() {
        for (user in VanishAPI.get().getCacheService().getVanishUsers().getOnlineVanished()) {
            if (!feature.isActive(user)) continue
            api.setPlayerVisiblity(user.username, false)
        }
    }

    fun showAll() {
        for (user in VanishAPI.get().getCacheService().getVanishUsers().getOnlineVanished()) {
            api.setPlayerVisiblity(user.username, true)
        }
    }
}
