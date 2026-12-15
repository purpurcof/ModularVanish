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
import me.purpurcof.modularvanish.api.ModularVanishAPI
import me.purpurcof.modularvanish.api.Permissions
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.api.VanishOptions
import me.purpurcof.modularvanish.api.feature.Configurable
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.internal.paper.launch
import me.purpurcof.modularvanish.internal.paper.onEntity
import me.purpurcof.modularvanish.internal.paper.onlinePlayers
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.cachedVanishUser
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.getCachedOrCreateVanishUser
import me.purpurcof.modularvanish.paper.api.event.PaperUserUnVanishEvent
import me.purpurcof.modularvanish.paper.api.event.PaperUserVanishEvent
import me.purpurcof.modularvanish.paper.config.language
import me.purpurcof.modularvanish.paper.feature.ListenedFeature
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

@RegisteredFeature
@Serializable
@SerialName("state")
class FeatureState(
    @YamlComment(
        "This is a CRITICAL feature. It is responsible for handling the state of the player when they join or quit the server.",
        "do NOT disable this feature if you don't know what you're doing.",
        "",
        "If true, players will be remembered when they join the server. (if they were vanished before quitting)",
    )
    @Configurable val remember: Boolean = true,
    @YamlComment("Whether to vanish players when they join the server (they also need vanish on join permission)")
    @Configurable val vanishOnJoin: Boolean = false,
    @YamlComment("Whether to reappear players when they quit the server")
    @Configurable val reappearOnQuit: Boolean = false,
    @YamlComment("Whether to check permission when a player joins the server")
    @Configurable val checkPermissionOnQuit: Boolean = true,
    @YamlComment("Whether to check permission when a player quits the server")
    @Configurable val checkPermissionOnJoin: Boolean = true,
    @YamlComment(
        "Whether to set the player's invisible flag while vanished using the Bukkit API.",
        "Improves compatibility with plugins that check Player#isInvisible, such as PurpurExtras.",
        "Players who are allowed to see vanished players will also see them as invisible entities.",
    )
    @Configurable val useBukkitInvisibilityApi: Boolean = false,
) : ListenedFeature() {

    @Transient override val id = "state"
    override var enabled: Boolean = true

    @Transient override val critical: Boolean = true

    /** Players made invisible by this feature; other plugins' invisibility is left alone. */
    @Transient
    private val grantedInvisibility = ConcurrentHashMap.newKeySet<UUID>()

    @EventHandler(priority = EventPriority.LOWEST)
    private fun onJoin(event: PlayerJoinEvent) {
        // The join handler runs before the asynchronous cache load finishes, so a vanished
        // player would be treated as a fresh user and their stored state could be overwritten.
        if (!ModularVanishAPI.isInitialized()) return
        val player = event.player
        val user = player.cachedVanishUser()
        if ((user != null && !isActive(user)) || !isActive()) return
        val vanishJoinOptions = VanishOptions.Builder().sendMessage(false).notifyStatusChangeToOthers(false).isOnJoin(true).build()

        if (user == null) {
            if (!player.hasPermission(Permissions.VANISH.permission())) {
                return
            }

            val tempUser = player.getCachedOrCreateVanishUser()
            tempUser.isOnline = true

            if (tempUser.hasPermission(Permissions.VANISH_ON_JOIN) || vanishOnJoin) {
                tempUser.isVanished = true
                tempUser.disappear(vanishJoinOptions)
            }

            launch {
                tempUser.saveAndSync()
            }
            return
        }

        user.isOnline = true

        if (checkPermissionOnJoin && !user.hasPermission(Permissions.VANISH)) {
            user.sendMessageWithPrefix(language.vanish.noPermissionToKeepVanished, Placeholder.unparsed("permission", Permissions.VANISH.permission()))
            user.appear(vanishJoinOptions)
            return
        }

        if (user.hasPermission(Permissions.VANISH_ON_JOIN) || (user.isVanished && remember) || vanishOnJoin) {
            user.isVanished = true
            user.disappear(vanishJoinOptions)
        } else if (user.isVanished) {
            // remember is disabled: clear the persisted vanish flag instead of
            // leaving the player flagged but never hidden.
            user.appear(vanishJoinOptions)
        }

        if (user.isVanished) {
            if (user.currentOptions.notifyJoinQuitVanished) {
                for (vanishedUser in VanishAPI.get().getCacheService().getVanishUsers().values.filter { it.canSee(user) }.filter { it.uniqueId != user.uniqueId }) {
                    vanishedUser.sendMessage(language.vanish.joinedTheServerWhileVanished, Placeholder.unparsed("player", user.username))
                }
            }
        }

        launch {
            user.save().await()
        }

        return
    }

    @EventHandler(priority = EventPriority.LOWEST)
    private fun updateUserOnQuit(event: PlayerQuitEvent) {
        val player = event.player
        grantedInvisibility.remove(player.uniqueId)
        val user = player.cachedVanishUser() ?: return

        if (user.isVanished) {
            if (user.currentOptions.notifyJoinQuitVanished) {
                for (vanishedUser in VanishAPI.get().getCacheService().getVanishUsers().values.filter { it.canSee(user) }.filter { it.uniqueId != user.uniqueId }) {
                    vanishedUser.sendMessage(language.vanish.leftTheServerWhileVanished, Placeholder.unparsed("player", user.username))
                }
            }
        }

        if ((reappearOnQuit && user.isVanished) || (checkPermissionOnQuit && !user.hasPermission(Permissions.VANISH))) {
            user.appear(VanishOptions.Builder().isOnQuit(true).build())
        }
        user.isOnline = false

        launch {
            user.saveAndSync()
        }
    }

    @EventHandler
    private fun onVanish(event: PaperUserVanishEvent) {
        if (event.isCancelled) return
        if (!useBukkitInvisibilityApi) return
        if (!isActive(event.user)) return
        event.user.player()?.let { player ->
            onEntity(player) {
                if (!player.isInvisible) grantedInvisibility.add(player.uniqueId)
                player.isInvisible = true
            }
        }
    }

    @EventHandler
    private fun onUnVanish(event: PaperUserUnVanishEvent) {
        if (event.isCancelled) return
        event.user.player()?.let { player ->
            onEntity(player) {
                if (grantedInvisibility.remove(player.uniqueId)) player.isInvisible = false
            }
        }
    }

    override fun disable(reload: Boolean) {
        for (player in onlinePlayers) {
            if (!grantedInvisibility.remove(player.uniqueId)) continue
            onEntity(player) { player.isInvisible = false }
        }
        grantedInvisibility.clear()
        super.disable(reload)
    }
}
