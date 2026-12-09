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
package me.purpurcof.modularvanish.velocity.feature.features.hook

import ir.syrent.enhancedvelocity.api.VanishHook
import kotlinx.serialization.SerialName
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.velocity.feature.HookFeature
import me.purpurcof.modularvanish.velocity.api.VelocityVanishUser.Companion.generateVanishUser
import me.purpurcof.modularvanish.velocity.api.VelocityVanishUser.Companion.getVanishUser
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import me.purpurcof.modularvanish.api.VanishUser.Companion.vanishUserFromCache
import me.purpurcof.modularvanish.internal.velocity.VelocityRuntime
import me.purpurcof.modularvanish.internal.velocity.launch
import java.util.UUID

@RegisteredFeature
@Serializable
@SerialName("hook_enhanced_velocity")
class FeatureHookEnhancedVelocity : HookFeature() {

    @Transient override val id = "hook_enhancedvelocity"
    override var enabled: Boolean = true
    override val plugin: String = "enhancedvelocity"

    override fun enable() {
        if (hasPlugin()) {
            EnhancedVelocityImpl().register()
        }
        super.enable()
    }
}

private class EnhancedVelocityImpl : VanishHook {
    override fun setIsVanished(uniqueId: UUID): Boolean {
        return uniqueId.vanishUserFromCache()?.isVanished == true
    }

    override fun setVanished(uniqueId: UUID) {
        val player = VelocityRuntime.getPlayer(uniqueId) ?: return
        launch {
            player.getVanishUser()?.disappear() ?: player.generateVanishUser().disappear()
        }
    }

    override fun setUnVanished(uniqueId: UUID) {
        val player = VelocityRuntime.getPlayer(uniqueId) ?: return
        launch {
            player.getVanishUser()?.appear() ?: player.generateVanishUser().appear()
        }
    }
}