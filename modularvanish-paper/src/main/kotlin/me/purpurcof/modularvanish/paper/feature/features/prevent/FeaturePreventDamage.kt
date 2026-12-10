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
package me.purpurcof.modularvanish.paper.feature.features.prevent

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.api.feature.category.FeatureCategories
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.cachedVanishUser
import me.purpurcof.modularvanish.paper.feature.ListenedFeature
import org.bukkit.entity.Player
import org.bukkit.entity.Projectile
import org.bukkit.event.EventHandler
import org.bukkit.event.entity.EntityDamageByEntityEvent

@RegisteredFeature
@Serializable
@SerialName("prevent_damage")
class FeaturePreventDamage : ListenedFeature() {

    @Transient override val id = "prevent_damage"
    override var enabled: Boolean = true

    @Transient override val category: FeatureCategories = FeatureCategories.PREVENTION

    @EventHandler
    private fun onEntityDamage(event: EntityDamageByEntityEvent) {
        val targetUser = (event.entity as? Player)?.cachedVanishUser()
        if (targetUser != null && isActive(targetUser) && targetUser.isVanished) {
            event.isCancelled = true
            return
        }

        val damager = (event.damager as? Player) ?: ((event.damager as? Projectile)?.shooter as? Player) ?: return
        val damagerUser = damager.cachedVanishUser() ?: return
        if (!isActive(damagerUser)) return
        if (damagerUser.isVanished) {
            event.isCancelled = true
        }
    }
}
