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

import com.velocitypowered.api.proxy.Player
import me.purpurcof.modularvanish.api.Permissions
import me.purpurcof.modularvanish.api.Platform
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.api.VanishOptions
import me.purpurcof.modularvanish.api.VanishUser
import me.purpurcof.modularvanish.api.feature.Features
import me.purpurcof.modularvanish.internal.velocity.VelocityRuntime
import me.purpurcof.modularvanish.internal.velocity.server
import me.purpurcof.modularvanish.velocity.VelocityPlatformAdapter
import me.purpurcof.modularvanish.velocity.event.VelocityUserUnVanishEvent
import me.purpurcof.modularvanish.velocity.event.VelocityUserVanishEvent
import me.purpurcof.modularvanish.velocity.feature.features.hook.FeatureHookLuckPerms
import java.util.*
import kotlin.jvm.optionals.getOrNull

open class VelocityVanishUser(
    override val uniqueId: UUID,
    override var username: String,
) : VanishUser {

    override var serverId: String = Platform.get().serverId
        get() = player()?.currentServer?.getOrNull()?.serverInfo?.name ?: field
    override var currentOptions = VanishOptions.defaultOptions()
    override var isVanished = false
    override var isOnline: Boolean = player() != null
    override var vanishLevel: Int = 0
        get() = player()?.let { player ->
            val luckPermsHook = Features.getFeatureById("hook_luckperms") as? FeatureHookLuckPerms
            if (luckPermsHook?.isActive() == true) {
                luckPermsHook.getPermissions(uniqueId)
                    .filter { it.startsWith("modularvanish.level.") }
                    .maxOfOrNull { it.substringAfter("modularvanish.level.").toIntOrNull() ?: field }
                    ?: if (hasPermission(Permissions.VANISH)) {
                        1
                    } else {
                        if (isVanished) 1 else field
                    }
            } else {
                field
            }
        } ?: field

    fun player(): Player? = VelocityRuntime.getPlayer(uniqueId)

    override fun disappear(options: VanishOptions) {
        val event = VelocityUserVanishEvent(this, options)
        server.eventManager.fireAndForget(event)
        currentOptions = event.options
        saveDisappear(event.options)
    }

    override fun appear(options: VanishOptions) {
        val event = VelocityUserUnVanishEvent(this, options)
        server.eventManager.fireAndForget(event)
        currentOptions = event.options
        saveAppear(event.options)
    }

    override fun hasPermission(permission: String): Boolean {
        val luckPermsHook = Features.getFeatureById("hook_luckperms") as? FeatureHookLuckPerms
        return if (luckPermsHook?.isActive() == true && luckPermsHook.checkPermissionViaLuckPerms) {
            luckPermsHook.hasPermission(uniqueId, permission)
        } else {
            player()?.hasPermission(permission) == true
        }
    }

    companion object {
        @JvmStatic
        fun fromUser(vanishUser: VanishUser): VelocityVanishUser = VelocityVanishUser(vanishUser.uniqueId, vanishUser.username).apply {
            this.isOnline = vanishUser.isOnline
            this.isVanished = vanishUser.isVanished
            this.vanishLevel = vanishUser.vanishLevel
        }

        @JvmStatic
        suspend fun Player.getVanishUser(): VelocityVanishUser? {
            val player = this
            return VanishAPI.get().getDatabase().getVanishUser(player.uniqueId).await()?.let { VelocityPlatformAdapter.adapt(it) }
        }

        @JvmStatic
        fun Player.generateVanishUser(): VelocityVanishUser {
            val player = this
            return VelocityVanishUser(player.uniqueId, player.username)
        }

        @JvmStatic
        fun VanishUser.velocityAdapt(): VelocityVanishUser = VelocityPlatformAdapter.adapt(this)
    }
}
