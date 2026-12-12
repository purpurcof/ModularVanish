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
import me.purpurcof.modularvanish.api.Permissions
import me.purpurcof.modularvanish.api.feature.Configurable
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.paper.api.event.PaperUserUnVanishEvent
import me.purpurcof.modularvanish.paper.api.event.PaperUserVanishEvent
import me.purpurcof.modularvanish.paper.config.language
import me.purpurcof.modularvanish.paper.feature.ListenedFeature
import org.bukkit.event.EventHandler

@RegisteredFeature
@Serializable
@SerialName("fly")
class FeatureFly(
    @YamlComment("Disable fly when player reappears and don't have keep fly permission.")
    @Configurable val disableOnReappear: Boolean = true,
) : ListenedFeature() {

    @Transient override val id = "fly"
    override var enabled: Boolean = true

    @EventHandler
    private fun onVanish(event: PaperUserVanishEvent) {
        if (event.isCancelled) return
        val user = event.user
        if (!isActive(user)) return
        if (user.hasPermission(Permissions.FLY)) {
            user.player()?.allowFlight = true
            user.player()?.isFlying = true
        }
    }

    @EventHandler
    private fun onUnVanish(event: PaperUserUnVanishEvent) {
        if (event.isCancelled) return
        val user = event.user
        if (!isActive(user)) return
        if (!user.hasPermission(Permissions.FLY_KEEP_AFTER_REAPPEAR) && disableOnReappear) {
            user.sendMessageWithPrefix(language.feature.flyDisabled)
            user.player()?.allowFlight = false
            user.player()?.isFlying = false
        }
    }
}
