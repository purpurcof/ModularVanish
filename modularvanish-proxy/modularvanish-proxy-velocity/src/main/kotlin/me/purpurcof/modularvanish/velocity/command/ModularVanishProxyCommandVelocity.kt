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
package me.purpurcof.modularvanish.velocity.command

import com.velocitypowered.api.command.CommandSource
import com.velocitypowered.api.proxy.Player
import dev.jorel.commandapi.CommandAPICommand
import dev.jorel.commandapi.arguments.StringArgument
import me.purpurcof.modularvanish.api.Permissions
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.api.VanishOptions
import me.purpurcof.modularvanish.api.feature.Features
import me.purpurcof.modularvanish.api.health.HealthService
import me.purpurcof.modularvanish.internal.velocity.VelocityRuntime
import me.purpurcof.modularvanish.internal.velocity.command.VelocityCommand
import me.purpurcof.modularvanish.internal.velocity.command.executesCommand
import me.purpurcof.modularvanish.internal.velocity.command.executesSuspending
import me.purpurcof.modularvanish.internal.velocity.command.suggest
import me.purpurcof.modularvanish.internal.velocity.plugin
import me.purpurcof.modularvanish.internal.velocity.utils.AdventureUtils.component
import me.purpurcof.modularvanish.proxy.config.Settings
import me.purpurcof.modularvanish.proxy.config.language
import me.purpurcof.modularvanish.velocity.api.VelocityVanishUser.Companion.generateVanishUser
import me.purpurcof.modularvanish.velocity.api.VelocityVanishUser.Companion.getVanishUser
import me.purpurcof.modularvanish.velocity.feature.features.FeatureUpdate
import me.purpurcof.modularvanish.velocity.utils.PlayerUtils.sendComponent
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
import java.time.Instant
import java.util.concurrent.TimeUnit

class ModularVanishProxyCommandVelocity : VelocityCommand(Settings.get().command.name, *Settings.get().command.aliases.toTypedArray()) {

    private val rootPermission = "${plugin.container.description.name.get().lowercase()}.commands.use"

    init {
        register()
    }

    override fun build(command: CommandAPICommand) {
        command
            .withPermission(rootPermission)
            .executesSuspending { sender, _ ->
                handleVanish(sender, null, null)
            }

        command.withArguments(playerArgument("player"))
            .executesSuspending { sender, arguments ->
                handleVanish(sender, arguments.getByClass("player", String::class.java), null)
            }

        command.withSubcommand(stateCommand("on"))
        command.withSubcommand(stateCommand("off"))
        command.withSubcommand(createForceUpdateCommand())
        command.withSubcommand(createHealthCommand())
    }

    private fun stateCommand(state: String): CommandAPICommand = CommandAPICommand(state)
        .withPermission(rootPermission)
        .executesSuspending { sender, _ ->
            handleVanish(sender, null, state)
        }
        .withArguments(playerArgument("player"))
        .executesSuspending { sender, arguments ->
            handleVanish(sender, arguments.getByClass("player", String::class.java), state)
        }

    private fun createForceUpdateCommand(): CommandAPICommand {
        var forceUpdateConfirm = false

        return CommandAPICommand("forceupdate")
            .withPermission(commandPermission("forceupdate"))
            .executesCommand { sender, _ ->
                if (!forceUpdateConfirm) {
                    sender.sendComponent(language.general.confirmUpdate.component())
                    forceUpdateConfirm = true
                    VelocityRuntime.run({
                        forceUpdateConfirm = false
                    }, 5, TimeUnit.SECONDS)
                    return@executesCommand
                }

                sender.sendComponent(language.general.updating.component())

                VelocityRuntime.run {
                    val updateFeature = Features.getFeature<FeatureUpdate>()
                    updateFeature.updatePlugin().whenComplete { isSuccessful, error ->
                        error?.printStackTrace()

                        VelocityRuntime.run {
                            if (isSuccessful) {
                                sender.sendComponent(language.general.updated.component(Placeholder.unparsed("version", updateFeature.latestVersion())))
                            } else {
                                sender.sendComponent(language.general.updateFailed.component())
                            }
                        }
                    }
                }
            }
    }

    private fun createHealthCommand(): CommandAPICommand = CommandAPICommand("health")
        .withPermission(commandPermission("health"))
        .withOptionalArguments(StringArgument("server"))
        .executesSuspending { sender, args ->
            sender.sendComponent(language.health.collecting.component())
            val target = args.get("server") as? String
            val reports = VanishAPI.get().getMessagingService().healthCheck().await()

            if (reports.isEmpty()) {
                sender.sendComponent(language.health.noReports.component())
                return@executesSuspending
            }

            if (target != null) {
                val report = reports.firstOrNull { it.serverId == target }
                if (report == null) {
                    sender.sendComponent(language.health.notFound.component(Placeholder.unparsed("server", target)))
                    return@executesSuspending
                }

                sender.sendComponent(
                    language.health.report.component(
                        Placeholder.unparsed("server", report.serverId),
                        Placeholder.unparsed("platform", report.platform),
                        Placeholder.unparsed("server-version", report.serverVersion),
                        Placeholder.unparsed("plugin-version", report.pluginVersion),
                        Placeholder.unparsed("database", report.database),
                        Placeholder.unparsed("messaging", report.messaging),
                        Placeholder.unparsed("proxy-mode", if (report.proxyMode) "enabled" else "disabled"),
                        Placeholder.unparsed("online", report.onlinePlayers.toString()),
                        Placeholder.unparsed("vanished", report.vanishedPlayers.toString()),
                        Placeholder.unparsed("features", "${report.featuresEnabled}/${report.featuresTotal}"),
                        Placeholder.unparsed("uptime", report.uptimeText()),
                        Placeholder.unparsed("response", report.responseText()),
                        Placeholder.unparsed("reported", Instant.ofEpochMilli(report.createdAt).toString()),
                    ),
                )
                return@executesSuspending
            }

            reports.forEach { report ->
                sender.sendComponent(
                    language.health.summary.component(
                        Placeholder.unparsed("server", report.serverId),
                        Placeholder.unparsed("platform", report.platform),
                        Placeholder.unparsed("online", report.onlinePlayers.toString()),
                        Placeholder.unparsed("vanished", report.vanishedPlayers.toString()),
                        Placeholder.unparsed("features", "${report.featuresEnabled}/${report.featuresTotal}"),
                        Placeholder.unparsed("uptime", report.uptimeText()),
                        Placeholder.unparsed("response", report.responseText()),
                    ),
                )
            }

            val warnings = HealthService.warnings(reports)
            if (warnings.isNotEmpty()) {
                sender.sendComponent(
                    language.health.warningsHeader.component(Placeholder.unparsed("amount", warnings.size.toString())),
                )
                warnings.forEach { warning ->
                    sender.sendComponent(language.health.warning.component(Placeholder.unparsed("warning", warning)))
                }
            }
        }

    private suspend fun handleVanish(sender: CommandSource, targetName: String?, state: String?) {
        if (targetName == null && sender !is Player) {
            sender.sendComponent(language.general.haveToProvidePlayer.component())
            return
        }

        if (targetName != null && !sender.hasPermission(Permissions.VANISH_OTHERS.permission())) {
            sender.sendComponent(language.general.dontHavePermission.component())
            return
        }

        val targetPlayer = targetName?.let { plugin.server.getPlayer(it).orElse(null) } ?: sender as? Player ?: run {
            sender.sendComponent(language.general.haveToProvidePlayer.component())
            return
        }

        val user = targetPlayer.getVanishUser() ?: targetPlayer.generateVanishUser()

        if (!user.hasPermission(Permissions.VANISH)) {
            user.sendMessage(language.general.dontHavePermission, Placeholder.unparsed("permission", Permissions.VANISH.permission()))
            return
        }

        val options = VanishOptions.defaultOptions()

        when (state) {
            "on" -> user.disappear(options)
            "off" -> user.appear(options)
            else -> user.toggleVanish(options)
        }

        sender.sendComponent(
            language.vanish.vanishToggle.component(
                Placeholder.unparsed("player", targetPlayer.username),
                Placeholder.parsed("state", user.stateText(!user.isVanished)),
            ),
        )
    }

    private fun playerArgument(name: String): StringArgument = StringArgument(name).suggest {
        plugin.server.allPlayers.map { player -> player.username }
    }

    private fun commandPermission(vararg nodes: String): String {
        val root = Settings.get().command.name.lowercase()
        return "${plugin.container.description.name.get().lowercase()}.commands.${listOf(root, *nodes).joinToString(".")}"
    }
}
