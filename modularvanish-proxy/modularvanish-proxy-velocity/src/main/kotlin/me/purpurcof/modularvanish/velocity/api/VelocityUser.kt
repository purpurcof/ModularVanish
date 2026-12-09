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
package me.purpurcof.modularvanish.velocity.api

import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver
import me.purpurcof.modularvanish.api.Permissions
import me.purpurcof.modularvanish.api.User
import me.purpurcof.modularvanish.velocity.VelocityPlatformAdapter
import me.purpurcof.modularvanish.velocity.utils.PlayerUtils.sendPrefixComponent
import me.purpurcof.modularvanish.internal.velocity.VelocityRuntime
import me.purpurcof.modularvanish.internal.velocity.utils.AdventureUtils.component
import java.util.*

open class VelocityUser(
    override val uniqueId: UUID,
    override var username: String,
    override var isOnline: Boolean,
    override var serverId: String
) : User {
    fun player() = VelocityRuntime.getPlayer(uniqueId)

    override fun sendMessage(content: String, vararg placeholders: TagResolver) {
        player()?.sendMessage(content.component(*placeholders))
    }

    override fun sendMessageWithPrefix(content: String, vararg placeholders: TagResolver) {
        player()?.sendPrefixComponent(content.component(*placeholders))
    }

    override fun sendActionbar(content: String, vararg placeholders: TagResolver) {
        player()?.sendActionBar(content.component(*placeholders))
    }

    override fun hasPermission(permission: String): Boolean {
        return player()?.hasPermission(permission) ?: false
    }

    override fun hasPermission(permission: Permissions): Boolean {
        return player()?.hasPermission(permission.permission()) ?: false
    }

    companion object {
        @JvmSynthetic
        fun User.velocityAdapt(): VelocityUser {
            return VelocityPlatformAdapter.adapt(this)
        }
    }
}