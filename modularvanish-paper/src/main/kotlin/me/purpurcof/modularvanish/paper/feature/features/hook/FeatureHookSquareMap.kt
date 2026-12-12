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
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent
import xyz.jpenilla.squaremap.api.SquaremapProvider

@RegisteredFeature
@Serializable
@SerialName("hook_squaremap")
class FeatureHookSquareMap : HookFeature() {

    @Transient override val id = "hook_squaremap"
    override var enabled: Boolean = true
    override val plugin: String = "squaremap"

    override fun enable() {
        if (hasPlugin()) {
            registerImpl(SquaremapHookImpl(this))
            (impl as? SquaremapHookImpl)?.hideAll()
        }
        super.enable()
    }

    override fun disable(reload: Boolean) {
        (impl as? SquaremapHookImpl)?.showAll()
        super.disable(reload)
    }
}

private class SquaremapHookImpl(val feature: FeatureHookSquareMap) : Listener {

    @EventHandler
    private fun onVanish(event: PaperUserVanishEvent) {
        if (event.isCancelled) return
        val user = event.user
        if (!feature.isActive(user)) return
        user.player()?.uniqueId?.let { SquaremapProvider.get().playerManager().hide(it, true) }
    }

    @EventHandler
    private fun onUnVanish(event: PaperUserUnVanishEvent) {
        if (event.isCancelled) return
        val user = event.user
        if (!feature.isActive(user)) return
        user.player()?.uniqueId?.let { SquaremapProvider.get().playerManager().show(it, true) }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    private fun onJoin(event: PlayerJoinEvent) {
        val user = event.player.cachedVanishUser() ?: return
        if (!user.isVanished || !feature.isActive(user)) return
        SquaremapProvider.get().playerManager().hide(event.player.uniqueId, true)
    }

    fun hideAll() {
        for (user in VanishAPI.get().getCacheService().getVanishUsers().getOnlineVanished()) {
            if (!feature.isActive(user)) continue
            SquaremapProvider.get().playerManager().hide(user.uniqueId, true)
        }
    }

    fun showAll() {
        for (user in VanishAPI.get().getCacheService().getVanishUsers().getOnlineVanished()) {
            SquaremapProvider.get().playerManager().show(user.uniqueId, true)
        }
    }
}
