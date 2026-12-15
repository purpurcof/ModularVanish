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
package me.purpurcof.modularvanish.paper.api

import me.purpurcof.modularvanish.api.Permissions
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.api.VanishOptions
import me.purpurcof.modularvanish.api.VanishUser
import me.purpurcof.modularvanish.api.feature.Feature
import me.purpurcof.modularvanish.api.feature.Features
import me.purpurcof.modularvanish.internal.paper.extension.sendComponent
import me.purpurcof.modularvanish.internal.paper.hasPlugin
import me.purpurcof.modularvanish.internal.paper.onEntity
import me.purpurcof.modularvanish.internal.paper.onlinePlayers
import me.purpurcof.modularvanish.internal.paper.plugin
import me.purpurcof.modularvanish.internal.paper.server
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.getCachedOrCreateVanishUser
import me.purpurcof.modularvanish.paper.api.event.PaperUserUnVanishEvent
import me.purpurcof.modularvanish.paper.api.event.PaperUserVanishEvent
import me.purpurcof.modularvanish.paper.config.Settings
import me.purpurcof.modularvanish.paper.config.language
import me.purpurcof.modularvanish.paper.feature.features.FeatureLevel
import me.purpurcof.modularvanish.paper.feature.features.hook.FeatureHookLuckPerms
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
import org.bukkit.Bukkit
import org.bukkit.NamespacedKey
import org.bukkit.OfflinePlayer
import org.bukkit.entity.Player
import org.bukkit.permissions.PermissionDefault
import org.bukkit.persistence.PersistentDataType
import java.util.*

private fun vanishedKey(): NamespacedKey = NamespacedKey(plugin, "vanished")

open class PaperVanishUser(
    override val uniqueId: UUID,
    override var username: String,
) : VanishUser {

    override var serverId = Settings.get().serverId()
    override var currentOptions = VanishOptions.defaultOptions()
    override var isVanished = false
    override var isOnline: Boolean = if (!Settings.get().general.proxyMode) {
        Bukkit.getPlayer(uniqueId) != null
    } else {
        VanishAPI.get().getCacheService().getUsers()[uniqueId]?.isOnline ?: false
    }
    override var vanishLevel: Int = 0
        get() {
            val levelFeature = Features.findFeature<FeatureLevel>() ?: return field
            if (levelFeature.levelMethod != FeatureLevel.LevelMethod.PERMISSION) return field
            val player = player() ?: return field
            return player.effectivePermissions
                .filter { it.value && it.permission.startsWith("modularvanish.level.") }
                .maxOfOrNull { it.permission.substringAfter("modularvanish.level.").toIntOrNull() ?: field }
                ?: if (hasPermission(Permissions.VANISH)) {
                    1
                } else {
                    if (isVanished) 1 else field
                }
        }

    fun player(): Player? = Bukkit.getPlayer(uniqueId)
    fun offlinePlayer(): OfflinePlayer = Bukkit.getOfflinePlayer(uniqueId)

    override fun disappear(options: VanishOptions) {
        val vanishEvent = PaperUserVanishEvent(this, options)
        server.pluginManager.callEvent(vanishEvent)
        if (vanishEvent.isCancelled) return
        val options = vanishEvent.options
        currentOptions = options

        player()?.let { player ->
            onEntity(player) {
                player.isCollidable = false
                player.isSleepingIgnored = true
                player.persistentDataContainer.set(vanishedKey(), PersistentDataType.BOOLEAN, true)
            }
        }

        super.saveDisappear(options)

        // order matters - don't move hideUser before vanish (hideUser have a canSee check for vanish state notify)
        hideForAll()

        sendMessageWithPrefix(language.vanish.vanishStateUpdate, Placeholder.parsed("state", stateText()))
    }

    override fun appear(options: VanishOptions) {
        val unVanishEvent = PaperUserUnVanishEvent(this, options)
        server.pluginManager.callEvent(unVanishEvent)
        if (unVanishEvent.isCancelled) return
        val options = unVanishEvent.options
        currentOptions = options

        player()?.let { player ->
            onEntity(player) {
                player.isCollidable = true
                player.isSleepingIgnored = false
                player.persistentDataContainer.remove(vanishedKey())
            }
        }

        player()?.sendComponent(Component.empty())

        super.saveAppear(options)
        showUser()

        sendMessageWithPrefix(language.vanish.vanishStateUpdate, Placeholder.parsed("state", stateText()))
    }

    override fun hasPermission(permission: String): Boolean {
        val luckPermsFeature = if (hasPlugin("LuckPerms")) {
            Features.getFeatureById("hook_luckperms") as? FeatureHookLuckPerms
        } else {
            null
        }
        return if (luckPermsFeature != null) {
            /*
             * I have to check if the player is op or not and luckperms feature is enabled so it doesn't disable all feature for op players
             * (bukkit permission check return true for all permissions if the player is op and the permission default is not false)
             * */
            // Can't use luckperms feature isActive per-player, because per-player features check for player permissions and it causes stackoverflow
            if (luckPermsFeature.isActive() && luckPermsFeature.checkPermissionViaLuckPerms) {
                luckPermsFeature.hasPermission(uniqueId, permission)
            } else {
                if (permission.startsWith(Feature.PER_USER_DISABLE_PREFIX)) {
                    return if (luckPermsFeature.isActive() && luckPermsFeature.checkPermissionViaLuckPermsFeatures) {
                        luckPermsFeature.hasPermission(uniqueId, permission)
                    } else {
                        false
                    }
                }
                player()?.hasPermission(org.bukkit.permissions.Permission(permission, PermissionDefault.FALSE)) == true
            }
        } else {
            if (permission.startsWith(Feature.PER_USER_DISABLE_PREFIX)) {
                return false
            }
            player()?.hasPermission(org.bukkit.permissions.Permission(permission, PermissionDefault.FALSE)) == true
        }
    }

    fun hideForAll() {
        val player = player()
        if (player != null) {
            for (onlinePlayer in onlinePlayers.filter { it.uniqueId != uniqueId }) {
                val viewer = onlinePlayer.getCachedOrCreateVanishUser()
                if (!viewer.canSee(this)) {
                    onEntity(onlinePlayer) { onlinePlayer.hidePlayer(plugin, player) }
                }
            }
        }
        if (currentOptions.notifyStatusChangeToOthers) {
            for (otherUser in VanishAPI.get().getCacheService().getUsers().getOnline().filter { it.username != username && it.generatedVanishUser().canSee(this) }) {
                otherUser.sendMessage(language.vanish.vanishStateOther, Placeholder.parsed("player", username), Placeholder.parsed("state", stateText(true)))
            }
        }
    }

    fun hideFor(target: Player) {
        val player = player() ?: return
        val viewer = target.getCachedOrCreateVanishUser()
        if (!viewer.canSee(this)) {
            onEntity(target) { target.hidePlayer(plugin, player) }
        }
    }

    fun showUser() {
        for (onlinePlayer in onlinePlayers.filter { it.uniqueId != this.uniqueId }) {
            showUser(onlinePlayer)
        }
        if (currentOptions.notifyStatusChangeToOthers) {
            for (otherUser in VanishAPI.get().getCacheService().getUsers().getOnline().filter { it.username != this.username && it.generatedVanishUser().canSee(this) }) {
                otherUser.sendMessage(language.vanish.vanishStateOther, Placeholder.parsed("player", username), Placeholder.parsed("state", stateText(false)))
            }
        }
    }

    fun showUser(target: Player) {
        val viewer = target.getCachedOrCreateVanishUser()
        if (!viewer.canSee(this)) return
        player()?.let { player ->
            onEntity(target) { target.showPlayer(plugin, player) }
        }
    }

    companion object {
        @JvmStatic
        fun fromUser(vanishUser: VanishUser): PaperVanishUser = PaperVanishUser(vanishUser.uniqueId, vanishUser.username).apply {
            this.isOnline = vanishUser.isOnline
            this.isVanished = vanishUser.isVanished
            this.vanishLevel = vanishUser.vanishLevel
        }

        @JvmSynthetic
        fun VanishUser.bukkitAdapt(): PaperVanishUser = PaperPlatformAdapter.adapt(this)
    }
}
