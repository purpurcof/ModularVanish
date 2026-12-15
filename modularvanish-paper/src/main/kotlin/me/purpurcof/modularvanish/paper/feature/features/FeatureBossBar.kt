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
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.api.feature.Configurable
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.internal.paper.plugin
import me.purpurcof.modularvanish.internal.paper.utils.AdventureUtils.component
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.cachedVanishUser
import me.purpurcof.modularvanish.paper.api.PaperVanishUser.Companion.bukkitAdapt
import me.purpurcof.modularvanish.paper.api.event.PaperUserUnVanishEvent
import me.purpurcof.modularvanish.paper.api.event.PaperUserVanishEvent
import me.purpurcof.modularvanish.paper.feature.ListenedFeature
import net.kyori.adventure.bossbar.BossBar
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent
import java.util.*
import java.util.concurrent.ConcurrentHashMap

@RegisteredFeature
@Serializable
@SerialName("bossbar")
class FeatureBossBar(
    @YamlComment("The content of the boss bar shown to vanished players.")
    @Configurable val content: String = "<red>You are currently vanished!",
    @YamlComment("The color of the boss bar. Available values: PINK, BLUE, RED, GREEN, YELLOW, PURPLE, WHITE.")
    @Configurable val color: String = "RED",
    @YamlComment("The overlay of the boss bar. Available values: PROGRESS, NOTCHED_6, NOTCHED_10, NOTCHED_12, NOTCHED_20.")
    @Configurable val overlay: String = "PROGRESS",
    @YamlComment("The progress of the boss bar. Must be between 0.0 and 1.0.")
    @Configurable val progress: Float = 1.0f,
) : ListenedFeature() {

    @Transient override val id = "bossbar"
    override var enabled: Boolean = true

    @Transient private val bossBars = ConcurrentHashMap<UUID, BossBar>()

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    private fun onVanish(event: PaperUserVanishEvent) {
        if (event.isCancelled) return
        if (!isActive(event.user)) return
        event.user.player()?.let(::show)
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    private fun onUnVanish(event: PaperUserUnVanishEvent) {
        event.user.player()?.let(::hide)
    }

    @EventHandler
    private fun onQuit(event: PlayerQuitEvent) {
        hide(event.player)
    }

    @EventHandler(priority = EventPriority.MONITOR)
    private fun onJoin(event: PlayerJoinEvent) {
        val user = event.player.cachedVanishUser() ?: return
        if (!user.isVanished) return
        if (!isActive(user)) return
        show(event.player)
    }

    override fun enable() {
        for (user in VanishAPI.get().getCacheService().getVanishUsers().getOnlineVanished()) {
            val vanishUser = user.bukkitAdapt()
            if (!isActive(vanishUser)) continue
            val player = vanishUser.player() ?: continue
            player.scheduler.run(plugin, { _ -> show(player) }, null)
        }
        super.enable()
    }

    override fun disable(reload: Boolean) {
        for ((uniqueId, bossBar) in bossBars) {
            Bukkit.getPlayer(uniqueId)?.hideBossBar(bossBar)
        }
        bossBars.clear()
        super.disable(reload)
    }

    private fun show(player: Player) {
        if (bossBars.containsKey(player.uniqueId)) return

        val bossBar = BossBar.bossBar(
            content.component(player),
            progress.coerceIn(0.0f, 1.0f),
            BossBar.Color.entries.firstOrNull { it.name.equals(color, ignoreCase = true) } ?: BossBar.Color.RED,
            BossBar.Overlay.entries.firstOrNull { it.name.equals(overlay, ignoreCase = true) } ?: BossBar.Overlay.PROGRESS,
        )
        if (bossBars.putIfAbsent(player.uniqueId, bossBar) != null) return
        player.showBossBar(bossBar)
    }

    private fun hide(player: Player) {
        val bossBar = bossBars.remove(player.uniqueId) ?: return
        player.hideBossBar(bossBar)
    }
}
