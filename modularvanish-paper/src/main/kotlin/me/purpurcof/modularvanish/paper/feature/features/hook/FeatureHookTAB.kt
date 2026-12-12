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
import me.neznamy.tab.api.TabPlayer
import me.neznamy.tab.api.integration.VanishIntegration
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.internal.paper.plugin
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.cachedVanishUser
import me.purpurcof.modularvanish.paper.api.PaperVanishUser
import me.purpurcof.modularvanish.paper.feature.HookFeature

@RegisteredFeature
@Serializable
@SerialName("hook_tab")
class FeatureHookTAB : HookFeature() {

    @Transient override val id = "hook_tab"
    override var enabled: Boolean = true
    override val plugin: String = "TAB"

    @Transient private var integration: VanishIntegrationTAB? = null

    override fun enable() {
        if (hasPlugin() && integration == null) {
            integration = VanishIntegrationTAB().also { it.register() }
        }
        super.enable()
    }

    override fun disable(reload: Boolean) {
        if (hasPlugin()) {
            integration?.unregister()
            integration = null
        }
        super.disable(reload)
    }
}

private class VanishIntegrationTAB : VanishIntegration(plugin.name) {
    override fun isVanished(player: TabPlayer): Boolean = player.uniqueId.cachedVanishUser()?.isVanished ?: false

    override fun canSee(viewer: TabPlayer, target: TabPlayer): Boolean {
        if (viewer.uniqueId == target.uniqueId) return true
        val targetUser = target.uniqueId.cachedVanishUser() ?: return true
        val viewerUser = viewer.uniqueId.cachedVanishUser() ?: PaperVanishUser(viewer.uniqueId, viewer.name)
        return viewerUser.canSee(targetUser)
    }
}
