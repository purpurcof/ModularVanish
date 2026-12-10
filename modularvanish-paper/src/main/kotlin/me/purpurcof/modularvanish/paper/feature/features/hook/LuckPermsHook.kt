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

import me.purpurcof.modularvanish.paper.VanishManager
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.getCachedOrCreateVanishUser
import net.luckperms.api.LuckPermsProvider
import net.luckperms.api.context.ContextCalculator
import net.luckperms.api.context.ContextConsumer
import net.luckperms.api.context.ContextSet
import net.luckperms.api.context.ImmutableContextSet
import net.luckperms.api.event.EventSubscription
import net.luckperms.api.event.user.UserDataRecalculateEvent
import net.luckperms.api.node.NodeEqualityPredicate
import net.luckperms.api.node.types.PermissionNode
import net.luckperms.api.query.QueryOptions
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import java.util.*

/**
 * All references to the LuckPerms API live here, so [FeatureHookLuckPerms] stays loadable on
 * servers where LuckPerms is missing.
 */
internal object LuckPermsHook {

    private var calculator: Any? = null
    private var visibilitySubscription: EventSubscription<UserDataRecalculateEvent>? = null

    fun registerCalculator() {
        val vanishedContext = VanishedContext()
        LuckPermsProvider.get().contextManager.registerCalculator(vanishedContext)
        calculator = vanishedContext
    }

    fun unregisterCalculator() {
        val current = calculator ?: return
        calculator = null
        @Suppress("UNCHECKED_CAST")
        LuckPermsProvider.get().contextManager.unregisterCalculator(current as ContextCalculator<Player>)
    }

    fun registerVisibilityListener() {
        if (visibilitySubscription != null) return
        visibilitySubscription = LuckPermsProvider.get().eventBus.subscribe(UserDataRecalculateEvent::class.java) { event ->
            val player = Bukkit.getPlayer(event.user.uniqueId) ?: return@subscribe
            VanishManager.refreshVisibility(player)
        }
    }

    fun unregisterVisibilityListener() {
        visibilitySubscription?.close()
        visibilitySubscription = null
    }

    fun hasPermission(uniqueId: UUID, permission: String): Boolean {
        val user = LuckPermsProvider.get().userManager.getUser(uniqueId) ?: return false
        val permissionNode = PermissionNode.builder(permission).value(true).build()
        val userPermission = user
            .data()
            .contains(permissionNode, NodeEqualityPredicate.IGNORE_EXPIRY_TIME)
            .asBoolean()
        if (!userPermission) {
            return user.getInheritedGroups(QueryOptions.defaultContextualOptions()).any { it.data().contains(permissionNode, NodeEqualityPredicate.IGNORE_EXPIRY_TIME).asBoolean() }
        }
        return userPermission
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
}
