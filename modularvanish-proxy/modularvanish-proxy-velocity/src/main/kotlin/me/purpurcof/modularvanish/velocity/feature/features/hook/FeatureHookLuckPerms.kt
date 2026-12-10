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

import com.charleskorn.kaml.YamlComment
import com.velocitypowered.api.proxy.Player
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import me.purpurcof.modularvanish.api.feature.Configurable
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.internal.velocity.VelocityRuntime
import me.purpurcof.modularvanish.internal.velocity.warn
import me.purpurcof.modularvanish.velocity.api.ModularVanishVelocityAPI.Companion.getCachedOrCreateVanishUser
import me.purpurcof.modularvanish.velocity.feature.HookFeature
import net.luckperms.api.LuckPermsProvider
import net.luckperms.api.context.ContextCalculator
import net.luckperms.api.context.ContextConsumer
import net.luckperms.api.context.ContextSet
import net.luckperms.api.context.ImmutableContextSet
import net.luckperms.api.node.NodeEqualityPredicate
import net.luckperms.api.node.types.PermissionNode
import net.luckperms.api.query.QueryOptions
import java.util.*

@RegisteredFeature
@Serializable
@SerialName("hook_luckperms")
class FeatureHookLuckPerms(
    @YamlComment("Register custom context for vanished players, this will allow you to check if a player is vanished using LuckPerms.")
    @Configurable val registerCustomContext: Boolean = true,
    @YamlComment("Check permission using LuckPerms, if false, will fallback to velocity permission check.")
    @Configurable val checkPermissionViaLuckPerms: Boolean = true,
) : HookFeature() {

    @Transient override val id = "hook_luckperms"
    override var enabled: Boolean = true
    override val plugin: String = "luckperms"

    override fun enable() {
        if (hasPlugin()) {
            if (registerCustomContext) {
                LuckPermsProvider.get().contextManager.registerCalculator(VanishedContext())
            }
        }
        super.enable()
    }

    fun hasPermission(uniqueId: UUID, permission: String): Boolean {
        // Can't check permissions on a per-player basis to prevent stackoverflow
        if (!isActive()) {
            warn("tried to check permission using LuckPerms, but the `${this.id}` feature is not active, fallback to bukkit permission check.")
            return VelocityRuntime.getPlayer(uniqueId)?.hasPermission(permission) == true
        }
        val user = LuckPermsProvider.get().userManager.getUser(uniqueId) ?: return false
        val permissionNode = PermissionNode.builder(permission).value(true).build()
        val userPermission = user
            .data()
            .contains(permissionNode, NodeEqualityPredicate.IGNORE_EXPIRY_TIME)
            .asBoolean()
        if (!userPermission) {
            return user.getInheritedGroups(QueryOptions.nonContextual()).any {
                it.data().contains(
                    permissionNode,
                    NodeEqualityPredicate.IGNORE_EXPIRY_TIME,
                ).asBoolean()
            }
        }
        return userPermission
    }

    fun getPermissions(uniqueId: UUID): List<String> {
        val user = LuckPermsProvider.get().userManager.getUser(uniqueId) ?: return emptyList()
        return user
            .data()
            .toCollection()
            .filterIsInstance<PermissionNode>()
            .toMutableList()
            .plus(user.getInheritedGroups(QueryOptions.nonContextual()).flatMap { it.data().toCollection().filterIsInstance<PermissionNode>() })
            .filter { !it.hasExpired() && it.value }
            .map { it.permission }
    }
}

private class VanishedContext : ContextCalculator<Player> {

    override fun calculate(target: Player, contextConsumer: ContextConsumer) {
        contextConsumer.accept("vanished", target.getCachedOrCreateVanishUser().isVanished.toString())
    }

    override fun estimatePotentialContexts(): ContextSet {
        val builder = ImmutableContextSet.builder()
        builder.add("vanished", "true")
        builder.add("vanished", "false")
        return builder.build()
    }
}
