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
import me.purpurcof.modularvanish.api.feature.Configurable
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.api.utils.DownloadUtils
import me.purpurcof.modularvanish.api.utils.HangarUtils
import me.purpurcof.modularvanish.api.utils.VersionInfo
import me.purpurcof.modularvanish.api.utils.VersionUtils
import me.purpurcof.modularvanish.internal.paper.*
import me.purpurcof.modularvanish.paper.ModularVanishPlugin
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.cachedUser
import me.purpurcof.modularvanish.paper.config.Settings
import me.purpurcof.modularvanish.paper.feature.ListenedFeature
import me.purpurcof.modularvanish.paper.utils.PlayerUtils.sendPrefixComponent
import me.purpurcof.modularvanish.paper.utils.PlayerUtils.sendRawComponent
import org.bukkit.Bukkit
import org.bukkit.command.CommandSender
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.player.PlayerJoinEvent
import java.io.File
import java.util.concurrent.CompletableFuture

@RegisteredFeature
@Serializable
@SerialName("update")
data class FeatureUpdate(
    @YamlComment("The interval to check for updates in minutes")
    @Configurable val checkEveryXMinutes: Int = 60 * 24,
    @YamlComment("The permission required to receive update notifications")
    @Configurable val notifyPermission: String = "${plugin.name.lowercase()}.feature.update.notify",
    @YamlComment("Whether to notify players if an update is available when they join the server")
    @Configurable val notifyOnJoin: Boolean = true,
    @YamlComment("Whether to notify players if an update is available for snapshot builds")
    @Configurable val notifyForSnapshotBuilds: Boolean = true,
    @YamlComment("Weather to ask players to do an automatic update when they join the server")
    @Configurable val autoUpdateNotification: Boolean = true,
    @YamlComment("The content of the update notification message")
    val updateNotificationContent: List<String> = listOf(
        "<green>A new version of <white>ModularVanish</white> is available!",
        "<gold> - Latest release: <white><latest_release_name>",
        "  <yellow>- <gray>Click to download: <blue><click:open_url:'<latest_release_url_paper>'>Paper</click> <gray>|</gray> <aqua><click:open_url:'<latest_release_url_velocity>'>Velocity</click> <gray>|</gray> <blue><click:open_url:'<latest_release_url_waterfall>'>Waterfall</click>",
        "  <yellow>- <gray><click:open_url:'https://hangar.papermc.io/purpurcof/ModularVanish/versions/<latest_release_name>'>Click to see full changelog",
        "<gold> - Latest snapshot: <white><latest_snapshot_name>",
        "  <yellow>- <gray>Click to download: <blue><click:open_url:'<latest_snapshot_url_paper>'>Paper</click> <gray>|</gray> <aqua><click:open_url:'<latest_snapshot_url_velocity>'>Velocity</click> <gray>|</gray> <blue><click:open_url:'<latest_snapshot_url_waterfall>'>Waterfall</click>",
        "  <yellow>- <gray><click:open_url:'https://hangar.papermc.io/purpurcof/ModularVanish/versions/<latest_snapshot_name>'>Click to see full changelog",
    ),
    @YamlComment("The content of the update request message")
    val updateRequestContent: List<String> = listOf(
        "<green>A new version of <white>ModularVanish</white> is available!",
        "<hover:show_text:'<red>Click to update'><click:run_command:'/${Settings.get().vanishCommand.name} forceupdate'><aqua>You can install version <version> by clicking on this message</click></hover>",
        "<red>Make sure to read the changelog before doing any update to prevent unexpected behaviors",
    ),
) : ListenedFeature() {

    @Transient override val id = "update"
    override var enabled: Boolean = true

    @Transient var latestRelease: VersionInfo? = null

    @Transient var latestSnapshot: VersionInfo? = null

    override fun enable() {
        /*
        runAsync({
            if (!isActive()) return@runAsync
            log("Checking for updates...")
            HangarUtils.getLatestRelease().whenComplete { latestRelease, releaseError ->
                releaseError?.printStackTrace()

                log("Checked latest release")
                this.latestRelease = latestRelease

                HangarUtils.getLatestSnapshot().whenComplete { latestSnapshot, snapshotError ->
                    snapshotError?.printStackTrace()

                    log("Checked latest snapshot")
                    this.latestSnapshot = latestSnapshot

                    runSync {
                        sendUpdateNotification(Bukkit.getConsoleSender())
                    }
                }
            }
        }, 0, checkEveryXMinutes * 60 * 20L)
         */
        super.enable()
    }

    @EventHandler(priority = EventPriority.HIGH)
    private fun onJoin(event: PlayerJoinEvent) {
        val player = event.player
        val user = player.cachedUser() ?: return
        if (!isActive(user)) return
        if (notifyOnJoin && player.hasPermission(notifyPermission) && latestComparableVersion(notifyForSnapshotBuilds) != null) {
            if (!Settings.get().general.proxyMode) {
                sendUpdateNotification(player)
            }

            if (autoUpdateNotification) {
                sendUpdateRequest(player)
            }
        }
    }

    private fun sendUpdateNotification(sender: CommandSender) {
        if (!isNewerVersionAvailable(notifyForSnapshotBuilds) || Settings.get().general.proxyMode) return

        for (line in updateNotificationContent) {
            sender.sendRawComponent(
                line
                    .replace("<latest_release_name>", latestRelease?.name ?: "Unknown")
                    .replace("<latest_release_url_paper>", latestRelease?.downloads?.PAPER?.downloadUrl() ?: "https://hangar.papermc.io/purpurcof/ModularVanish")
                    .replace("<latest_release_url_velocity>", latestRelease?.downloads?.VELOCITY?.downloadUrl() ?: "https://hangar.papermc.io/purpurcof/ModularVanish")
                    .replace("<latest_release_url_waterfall>", latestRelease?.downloads?.WATERFALL?.downloadUrl() ?: "https://hangar.papermc.io/purpurcof/ModularVanish")
                    .replace("<latest_release_changelog>", shortDescription(latestRelease?.description) ?: "Unknown")
                    .replace("<latest_snapshot_name>", latestSnapshot?.name ?: "Unknown")
                    .replace("<latest_snapshot_url_paper>", latestSnapshot?.downloads?.PAPER?.downloadUrl() ?: "https://hangar.papermc.io/purpurcof/ModularVanish")
                    .replace("<latest_snapshot_url_velocity>", latestSnapshot?.downloads?.VELOCITY?.downloadUrl() ?: "https://hangar.papermc.io/purpurcof/ModularVanish")
                    .replace("<latest_snapshot_url_waterfall>", latestSnapshot?.downloads?.WATERFALL?.downloadUrl() ?: "https://hangar.papermc.io/purpurcof/ModularVanish")
                    .replace("<latest_snapshot_changelog>", shortDescription(latestSnapshot?.description) ?: "Unknown"),
            )
        }
    }

    private fun sendUpdateRequest(sender: CommandSender) {
        if (!isNewerVersionAvailable(notifyForSnapshotBuilds)) return

        for (line in updateRequestContent) {
            sender.sendPrefixComponent(line.replace("<version>", latestVersion()))
        }
    }

    private fun isNewerVersionAvailable(includeSnapshots: Boolean): Boolean {
        val target = latestComparableVersion(includeSnapshots) ?: return false
        val currentVersion = plugin.description.version
        return VersionUtils.isNewer(target.name, currentVersion)
    }

    fun updatePlugin(): CompletableFuture<Boolean> {
        val future = CompletableFuture<Boolean>()
        if (!isNewerVersionAvailable(notifyForSnapshotBuilds)) {
            future.complete(false)
            return future
        }

        val targetVersion = latestComparableVersion(notifyForSnapshotBuilds)
        if (targetVersion == null) {
            future.complete(false)
            return future
        }
        val downloadUrl = targetVersion.downloads.PAPER?.downloadUrl()
        if (downloadUrl.isNullOrBlank()) {
            future.complete(false)
            return future
        }

        val updateDirectory = File(plugin.dataFolder.parentFile, "update")
        val updatedFile = if (PaperRuntime.isPaper) {
            if (!updateDirectory.exists()) {
                updateDirectory.mkdirs()
            }
            File(updateDirectory, ModularVanishPlugin.getInstance().pluginFile().name)
        } else {
            ModularVanishPlugin.getInstance().pluginFile()
        }

        DownloadUtils.download(downloadUrl, updatedFile).whenComplete { result, error ->
            error?.printStackTrace()
            future.complete(result)
        }

        return future
    }

    fun latestVersion(): String = latestComparableVersion(notifyForSnapshotBuilds)?.name ?: "N/A"

    private val proxyWords = listOf("proxy", "velocity", "bungee")
    fun willAffectProxy(): Boolean {
        val targetVersion = latestComparableVersion(notifyForSnapshotBuilds) ?: return false
        return proxyWords.any { targetVersion.description.contains(it, ignoreCase = true) }
    }

    private fun latestComparableVersion(includeSnapshots: Boolean): VersionInfo? {
        val candidates = buildList {
            latestRelease?.let(::add)
            if (includeSnapshots) {
                latestSnapshot?.let(::add)
            }
        }
        return candidates.maxWithOrNull { first, second ->
            VersionUtils.compare(first.name, second.name)
        }
    }

    private fun shortDescription(description: String?): String? {
        if (description == null) return null
        return if (description.length > 45) {
            val words = description.split(" ")
            var result = ""
            for (word in words) {
                if (result.length + word.length > 45) break
                result += "$word "
            }
            result.trim() + "..."
        } else {
            description
        }
    }
}
