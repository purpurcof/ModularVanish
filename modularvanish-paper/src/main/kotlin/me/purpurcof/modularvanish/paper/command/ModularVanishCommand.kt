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
package me.purpurcof.modularvanish.paper.command

import dev.jorel.commandapi.CommandAPICommand
import dev.jorel.commandapi.arguments.EntitySelectorArgument.OnePlayer
import dev.jorel.commandapi.arguments.IntegerArgument
import dev.jorel.commandapi.arguments.StringArgument
import dev.jorel.commandapi.executors.CommandArguments
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitAll
import kotlinx.serialization.encodeToString
import me.purpurcof.modularvanish.api.ModularVanishAPI
import me.purpurcof.modularvanish.api.Permissions
import me.purpurcof.modularvanish.api.Platform
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.api.VanishOptions
import me.purpurcof.modularvanish.api.feature.Feature
import me.purpurcof.modularvanish.api.feature.Features
import me.purpurcof.modularvanish.api.feature.RegisteredFeatureHandler
import me.purpurcof.modularvanish.api.health.HealthService
import me.purpurcof.modularvanish.api.storage.StorageConfig
import me.purpurcof.modularvanish.api.utils.Paste
import me.purpurcof.modularvanish.api.utils.PasteRedactor
import me.purpurcof.modularvanish.internal.core.configuration.Config
import me.purpurcof.modularvanish.internal.core.utils.MilliCounter
import me.purpurcof.modularvanish.internal.paper.async
import me.purpurcof.modularvanish.internal.paper.command.PaperCommand
import me.purpurcof.modularvanish.internal.paper.command.commandNodePermission
import me.purpurcof.modularvanish.internal.paper.command.dsl
import me.purpurcof.modularvanish.internal.paper.command.withGeneratedPermission
import me.purpurcof.modularvanish.internal.paper.plugin
import me.purpurcof.modularvanish.internal.paper.pluginDirectory
import me.purpurcof.modularvanish.internal.paper.unregisterListener
import me.purpurcof.modularvanish.internal.paper.utils.AdventureUtils.component
import me.purpurcof.modularvanish.internal.paper.withEntity
import me.purpurcof.modularvanish.paper.VanishManager
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.getOrAddVanishUser
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.getOrCreateVanishUser
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.user
import me.purpurcof.modularvanish.paper.command.argument.FeatureArgumentParser
import me.purpurcof.modularvanish.paper.command.argument.FeatureOption
import me.purpurcof.modularvanish.paper.command.argument.FeatureOptionArgumentParser
import me.purpurcof.modularvanish.paper.command.argument.FeatureValueArgumentParser
import me.purpurcof.modularvanish.paper.command.argument.OfflinePlayerArgumentParser
import me.purpurcof.modularvanish.paper.command.argument.StateArgumentParser
import me.purpurcof.modularvanish.paper.config.LanguageConfig
import me.purpurcof.modularvanish.paper.config.Settings
import me.purpurcof.modularvanish.paper.config.language
import me.purpurcof.modularvanish.paper.feature.features.FeatureLevel
import me.purpurcof.modularvanish.paper.utils.PlayerUtils.sendPrefixComponent
import me.purpurcof.modularvanish.paper.utils.ServerUtils
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
import org.bukkit.OfflinePlayer
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.bukkit.event.Listener
import java.io.File
import java.time.Instant
import java.util.logging.Level
import kotlin.reflect.KProperty1
import kotlin.reflect.full.memberProperties
import me.purpurcof.modularvanish.internal.paper.command.command as commandNode

class ModularVanishCommand :
    PaperCommand(
        Settings.get().vanishCommand.name,
        *Settings.get().vanishCommand.aliases.toTypedArray(),
    ) {

    private val commandRoot = Settings.get().vanishCommand.name.lowercase()

    private val stateArgumentParser = StateArgumentParser(invalidStateMessage = {
        "<red>State must be one of: on, off"
    })
    private val offlinePlayerArgumentParser = OfflinePlayerArgumentParser {
        language.general.playerNotFound
    }
    private val featureArgumentParser = FeatureArgumentParser {
        language.feature.notFound
    }
    private val featureOptionArgumentParser = FeatureOptionArgumentParser(
        featureNotFoundMessage = { language.feature.notFound },
        invalidOptionMessage = { options ->
            language.feature.invalidOption.replace("<options>", options.joinToString(", "))
        },
    )
    private val featureValueArgumentParser = FeatureValueArgumentParser(
        invalidOptionMessage = { language.feature.invalidOption },
        invalidValueMessage = { expected -> language.feature.invalidValue.replace("<values>", expected) },
    )

    init {
        register()
    }

    override fun build(command: CommandAPICommand) {
        command.dsl {
            executesSuspend { sender, _ ->
                handleRootCommand(sender, null, null)
            }

            subcommand(createRootStateCommand("on"))
            subcommand(createRootStateCommand("off"))
            subcommand(createPlayerCommand())
            subcommand(createPasteCommand())
            subcommand(createHealthCommand())
            subcommand(createReloadCommand())
            subcommand(createLevelCommand())
            subcommand(createFeatureCommand())
            subcommand(createTestCommand())
        }

        createToggleFeatureAliasCommand().register(plugin)
    }

    private fun createRootStateCommand(state: String): CommandAPICommand = commandNode(state) {
        executesSuspend { sender, _ ->
            handleRootCommand(sender, null, state)
        }
    }

    private fun createPlayerCommand(): CommandAPICommand = commandNode("player") {
        arguments(offlinePlayerArgumentParser.argument("player"))
        optionalArguments(stateArgumentParser.argument("state"))
        executesSuspend { sender, args ->
            handleRootCommand(
                sender = sender,
                targetPlayer = args.required("player", OfflinePlayer::class.java),
                state = args.optional("state", String::class.java),
            )
        }
    }

    private fun createPasteCommand(): CommandAPICommand = commandNode("paste") {
        withGeneratedPermission(commandRoot, "paste")
        executesSuspend { sender, _ ->
            sender.sendPrefixComponent(language.paste.generating)
            async {
                try {
                    val databaseKey = Paste("yaml", PasteRedactor.yaml(StorageConfig.file.readLines())).post().await()
                    val settingsKey = Paste("yaml", PasteRedactor.yaml(Settings.settingsFile.readLines())).post().await()
                    val pastes = mutableMapOf(
                        "storage.yml" to Paste.url(databaseKey),
                        "settings.yml" to Paste.url(settingsKey),
                    )

                    val latestLogFile = File(File(pluginDirectory.parentFile.parentFile, "logs"), "latest.log")
                    if (latestLogFile.exists()) {
                        val cache = VanishAPI.get().getCacheService()
                        val playerNames = buildSet {
                            addAll(cache.getUsers().values.map { it.username })
                            addAll(cache.getVanishUsers().values.map { it.username })
                            addAll(org.bukkit.Bukkit.getOnlinePlayers().map { it.name })
                        }
                        val logKey = Paste("log", PasteRedactor.log(latestLogFile, playerNames)).post().await()
                        pastes["latest.log"] = Paste.url(logKey)
                    }

                    val featurePastes = Features.features().mapNotNull { feature ->
                        val file = File(Feature.directory(feature.category), "${feature.id}.yml")
                        if (!file.isFile) return@mapNotNull null
                        feature.id to PasteRedactor.yaml(file.readLines())
                    }
                    if (featurePastes.isNotEmpty()) {
                        val featureKey = Paste(
                            "yaml",
                            featurePastes.map { "${it.first}:\n     ${it.second.joinToString("\n     ")}" },
                        ).post().await()
                        pastes["features"] = Paste.url(featureKey)
                    }

                    generateMainPaste(sender, pastes)
                } catch (exception: CancellationException) {
                    throw exception
                } catch (exception: Exception) {
                    plugin.logger.log(Level.WARNING, "Failed to generate paste", exception)
                    sender.sendPrefixComponent(language.paste.failedToGenerate)
                }
            }
        }
    }

    private fun createHealthCommand(): CommandAPICommand = commandNode("health") {
        withGeneratedPermission(commandRoot, "health")
        optionalArguments(StringArgument("server"))
        executesSuspend { sender, args ->
            sender.sendPrefixComponent(language.health.collecting)
            val target = args.optional("server", String::class.java)
            val reports = VanishAPI.get().getMessagingService().healthCheck().await()

            if (reports.isEmpty()) {
                sender.sendPrefixComponent(language.health.noReports)
                return@executesSuspend
            }

            if (target != null) {
                val report = reports.firstOrNull { it.serverId == target }
                if (report == null) {
                    sender.sendPrefixComponent(
                        language.health.notFound,
                        Placeholder.unparsed("server", target),
                    )
                    return@executesSuspend
                }

                sender.sendPrefixComponent(
                    language.health.report,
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
                )
                return@executesSuspend
            }

            reports.forEach { report ->
                sender.sendPrefixComponent(
                    language.health.summary,
                    Placeholder.unparsed("server", report.serverId),
                    Placeholder.unparsed("platform", report.platform),
                    Placeholder.unparsed("online", report.onlinePlayers.toString()),
                    Placeholder.unparsed("vanished", report.vanishedPlayers.toString()),
                    Placeholder.unparsed("features", "${report.featuresEnabled}/${report.featuresTotal}"),
                    Placeholder.unparsed("uptime", report.uptimeText()),
                    Placeholder.unparsed("response", report.responseText()),
                )
            }

            val warnings = HealthService.warnings(reports)
            if (warnings.isNotEmpty()) {
                sender.sendPrefixComponent(
                    language.health.warningsHeader,
                    Placeholder.unparsed("amount", warnings.size.toString()),
                )
                warnings.forEach { warning ->
                    sender.sendPrefixComponent(language.health.warning, Placeholder.unparsed("warning", warning))
                }
            }
        }
    }

    private fun createReloadCommand(): CommandAPICommand = commandNode("reload") {
        withGeneratedPermission(commandRoot, "reload")
        executes { sender, _ ->
            try {
                // Everything that can fail runs first, while the current features are still active, so a
                // bad config cannot leave vanished players without their protections.
                val previousStorage = Config.yaml.encodeToString(StorageConfig.get())
                Settings.reload()
                // The Paper platform captures server-id in its constructor, so a reload
                // would otherwise keep writing records for the old server.
                Platform.get().serverId = Settings.get().general.serverId
                StorageConfig.reload()
                if (previousStorage != Config.yaml.encodeToString(StorageConfig.get())) {
                    plugin.logger.warning("storage.yml has changed; restart the server for storage changes to take effect.")
                }
                language = LanguageConfig.fromConfig() ?: LanguageConfig.defaultConfig()

                // Swap the features with nothing slow in between. process() runs even if the teardown
                // throws, so the server is never left without its features.
                try {
                    Features.features().forEach { feature ->
                        feature.disable(true)
                        if (feature is Listener) {
                            unregisterListener(feature)
                        }
                    }
                } finally {
                    Features.clearFeatures()
                    Features.resetAllUserFeatureStates()
                    RegisteredFeatureHandler.process()
                }

                // Reconnecting can block for seconds, so it runs after the features are back.
                // reloadMessaging() reloads message.yml itself.
                ModularVanishAPI.reloadMessaging(Settings.get().general.proxyMode)
                sender.sendPrefixComponent(language.general.reloaded)
            } catch (error: Exception) {
                plugin.logger.log(Level.SEVERE, "Failed to reload ModularVanish", error)
                sender.sendPrefixComponent("<red>Reload failed. Check the console for details.")
            }
        }
    }

    private fun createLevelCommand(): CommandAPICommand {
        return commandNode("level") {
            withGeneratedPermission(commandRoot, "level")

            subcommand("set", commandNodePermission(commandRoot, "level", "set")) {
                arguments(
                    offlinePlayerArgumentParser.argument("player"),
                    IntegerArgument("level", 0),
                )
                executesSuspend { sender, args ->
                    val target = args.required("player", OfflinePlayer::class.java) ?: return@executesSuspend
                    val level = args.required("level", Int::class.javaObjectType) ?: return@executesSuspend

                    if (!target.hasPlayedBefore() && !target.isOnline) {
                        sender.sendPrefixComponent(language.general.playerNotFound)
                        return@executesSuspend
                    }

                    val user = target.getOrAddVanishUser()
                    user.vanishLevel = level
                    val saved = runCatching {
                        user.saveAndSync().awaitAll().all { it }
                    }.getOrElse { error ->
                        plugin.logger.log(Level.SEVERE, "Failed to save vanish level for ${user.username}", error)
                        sender.sendPrefixComponent(
                            language.vanish.levelSetFailed,
                            Placeholder.unparsed("player", user.username),
                        )
                        return@executesSuspend
                    }
                    if (!saved) {
                        plugin.logger.severe("Failed to save vanish level for ${user.username}: storage reported a failure")
                        sender.sendPrefixComponent(
                            language.vanish.levelSetFailed,
                            Placeholder.unparsed("player", user.username),
                        )
                        return@executesSuspend
                    }
                    target.player?.let { VanishManager.refreshVisibility(it) }

                    if (Features.getFeature<FeatureLevel>().levelMethod == FeatureLevel.LevelMethod.PERMISSION) {
                        sender.sendPrefixComponent(
                            language.feature.permissionLevelMethodWarning,
                            Placeholder.unparsed("method", FeatureLevel.LevelMethod.PERMISSION.name),
                            Placeholder.unparsed(
                                "methods",
                                FeatureLevel.LevelMethod.entries.joinToString(", ") { it.name },
                            ),
                        )
                        return@executesSuspend
                    }

                    sender.sendPrefixComponent(
                        language.vanish.levelSet,
                        Placeholder.unparsed("level", user.vanishLevel.toString()),
                        Placeholder.unparsed("player", user.username),
                    )
                }
            }

            subcommand("get", commandNodePermission(commandRoot, "level", "get")) {
                arguments(offlinePlayerArgumentParser.argument("player"))
                executesSuspend { sender, args ->
                    val target = args.required("player", OfflinePlayer::class.java) ?: return@executesSuspend

                    if (!target.hasPlayedBefore() && !target.isOnline) {
                        sender.sendPrefixComponent(language.general.playerNotFound)
                        return@executesSuspend
                    }

                    val user = target.getOrCreateVanishUser()
                    sender.sendPrefixComponent(
                        language.vanish.levelGet,
                        Placeholder.unparsed("player", target.name ?: "N/A"),
                        Placeholder.unparsed("level", user.vanishLevel.toString()),
                    )
                }
            }
        }
    }

    private fun createFeatureCommand(): CommandAPICommand {
        return commandNode("feature") {
            withGeneratedPermission(commandRoot, "feature")

            subcommand("toggleplayer", commandNodePermission(commandRoot, "feature", "toggleplayer")) {
                arguments(featureArgumentParser.argument("feature"))
                optionalArguments(OnePlayer("player"))
                executesSuspend { sender, args ->
                    toggleFeatureForPlayer(sender, args)
                }
            }

            subcommand("disable", commandNodePermission(commandRoot, "feature", "disable")) {
                arguments(featureArgumentParser.argument("feature"))
                executes { sender, args ->
                    val feature = featureOrNotify(sender, args) ?: return@executes
                    if (!feature.enabled) {
                        sender.sendPrefixComponent(
                            language.feature.alreadyDisabled,
                            Placeholder.unparsed("feature", feature.id),
                        )
                        return@executes
                    }

                    feature.disable()
                    feature.save()
                    sender.sendPrefixComponent(
                        language.feature.disabled,
                        Placeholder.unparsed("feature", feature.id),
                    )
                }
            }

            subcommand("enable", commandNodePermission(commandRoot, "feature", "enable")) {
                arguments(featureArgumentParser.argument("feature"))
                executes { sender, args ->
                    val feature = featureOrNotify(sender, args) ?: return@executes
                    if (feature.enabled) {
                        sender.sendPrefixComponent(
                            language.feature.alreadyEnabled,
                            Placeholder.unparsed("feature", feature.id),
                        )
                        return@executes
                    }

                    feature.enable()
                    feature.save()
                    sender.sendPrefixComponent(language.feature.enabled, Placeholder.unparsed("feature", feature.id))
                }
            }

            subcommand("reset", commandNodePermission(commandRoot, "feature", "reset")) {
                arguments(featureArgumentParser.argument("feature"))
                executes { sender, args ->
                    val feature = featureOrNotify(sender, args) ?: return@executes
                    feature.disable()
                    Features.removeFeature(feature)

                    val freshFeature = feature::class.java.getDeclaredConstructor().newInstance()
                    if (freshFeature.enabled) {
                        freshFeature.enable()
                    }
                    freshFeature.save()
                    Features.addFeature(freshFeature)
                    sender.sendPrefixComponent(language.feature.reset, Placeholder.unparsed("feature", feature.id))
                }
            }

            subcommand("status", commandNodePermission(commandRoot, "feature", "status")) {
                arguments(featureArgumentParser.argument("feature"))
                executes { sender, args ->
                    val feature = featureOrNotify(sender, args) ?: return@executes
                    sender.sendPrefixComponent(
                        language.feature.status,
                        Placeholder.unparsed("feature", feature.id),
                        Placeholder.parsed(
                            "status",
                            if (feature.enabled) "<green>Enabled</green>" else "<red>Disabled</red>",
                        ),
                    )
                }
            }

            subcommand("update", commandNodePermission(commandRoot, "feature", "update")) {
                arguments(
                    featureArgumentParser.argument("feature"),
                    featureOptionArgumentParser.argument("option"),
                    featureValueArgumentParser.argument("value"),
                )
                executes { sender, args ->
                    val option = args.required("option", FeatureOption::class.java) ?: return@executes
                    val value = args.get("value") ?: return@executes
                    option.field.isAccessible = true
                    option.field.set(option.feature, value)
                    option.feature.save()

                    sender.sendPrefixComponent(
                        language.feature.updated,
                        Placeholder.unparsed("feature", option.feature.id),
                        Placeholder.unparsed("option", option.field.name),
                        Placeholder.unparsed("state", value.toString()),
                    )
                }
            }
        }
    }

    private fun createToggleFeatureAliasCommand(): CommandAPICommand = commandNode("togglefeature") {
        withGeneratedPermission(commandRoot, "feature", "toggleplayer")
        arguments(featureArgumentParser.argument("feature"))
        optionalArguments(OnePlayer("player"))
        executesSuspend { sender, args ->
            toggleFeatureForPlayer(sender, args)
        }
    }

    private fun createTestCommand(): CommandAPICommand = commandNode("test") {
        withGeneratedPermission(commandRoot, "test")

        subcommand("users", commandNodePermission(commandRoot, "test", "users")) {
            executesSuspend { sender, _ ->
                sender.sendPrefixComponent("<gray>Fetching vanish users from database...")
                sender.sendPrefixComponent(
                    "<green>Database Vanished Users: <yellow>${
                        VanishAPI.get().getDatabase().getVanishUsers().await()
                            .filter { it.isVanished }
                            .map { it.username }
                    }",
                )
                sender.sendPrefixComponent(
                    "<green>Cache Vanished Users: <yellow>${
                        VanishAPI.get().getCacheService().getVanishUsers().values.map { it.username }
                    }",
                )
            }
        }

        subcommand("database", commandNodePermission(commandRoot, "test", "database")) {
            subcommand("data", commandNodePermission(commandRoot, "test", "database", "data")) {
                optionalArguments(IntegerArgument("limit", 1, 10000))
                executesSuspend { sender, args ->
                    val limit = args.optional("limit", Int::class.javaObjectType) ?: 50
                    val database = VanishAPI.get().getDatabase()

                    val counter = MilliCounter().apply { start() }
                    database.getVanishUsers().await().take(limit).forEachIndexed { index, user ->
                        val properties = user::class.memberProperties
                            .filterIsInstance<KProperty1<Any, *>>()
                            .joinToString(" <green>|</green> ") { property ->
                                runCatching { "<gray>${property.name}: <white>${property.call(user)}" }
                                    .getOrDefault("<gray>${property.name}: <red>Access Error")
                            }

                        sender.sendPrefixComponent("<gold>[${index + 1}] <gray>$properties")
                    }
                    counter.stop()
                    sender.sendPrefixComponent("<gray>Took <green>${counter.get()}ms</green>")
                }
            }

            subcommand("performance", commandNodePermission(commandRoot, "test", "database", "performance")) {
                optionalArguments(
                    IntegerArgument("amount", 1, 10000),
                    IntegerArgument("tries", 1, 10),
                )
                executesSuspend { sender, args ->
                    val amount = args.optional("amount", Int::class.javaObjectType) ?: 1
                    val tries = args.optional("tries", Int::class.javaObjectType) ?: 1
                    val database = VanishAPI.get().getDatabase()

                    repeat(tries) { iteration ->
                        val counter = MilliCounter().apply { start() }
                        sender.sendPrefixComponent(
                            "<gold>[${iteration + 1}] <gray>Trying <green>$amount Get Users</green> from data storage",
                        )
                        repeat(amount) {
                            database.getVanishUsers().await()
                        }
                        counter.stop()
                        sender.sendPrefixComponent(
                            "<gold>[${iteration + 1}] <gray>Took <green>${counter.get()}ms</green>",
                        )
                    }
                }
            }
        }
    }

    private suspend fun handleRootCommand(sender: CommandSender, targetPlayer: OfflinePlayer?, state: String?) {
        if (targetPlayer == null && sender !is Player) {
            sender.sendPrefixComponent(language.general.haveToProvidePlayer)
            return
        }

        val target = targetPlayer ?: (sender as? Player) ?: return
        val isSelf = sender is Player && sender.uniqueId == target.uniqueId
        if (!isSelf && !sender.hasPermission(Permissions.VANISH_OTHERS.permission())) {
            sender.sendPrefixComponent(language.general.dontHavePermission)
            return
        }

        val user = target.getOrCreateVanishUser()
        if (!user.hasPermission(Permissions.VANISH)) {
            sender.sendPrefixComponent(
                language.vanish.dontHaveUsePermission.component(
                    Placeholder.unparsed("permission", Permissions.VANISH.permission()),
                ),
            )
            return
        }

        val options = VanishOptions.defaultOptions().apply {
            if (!target.isOnline) {
                sender.sendPrefixComponent(
                    language.vanish.offlineOnVanish,
                    Placeholder.unparsed("player", target.name ?: "N/A"),
                    Placeholder.parsed("state", user.stateText()),
                )
                sendMessage = false
            }
        }

        // Folia only allows player state changes on the region that owns the
        // player. Vanish touches game mode, flight, metadata and visibility, so
        // run the actual transition there instead of the global region.
        val transition: suspend () -> Unit = {
            when (state) {
                "on" -> user.disappear(options)
                "off" -> user.appear(options)
                else -> user.toggleVanish(options)
            }
        }
        val onlineTarget = target as? Player
        if (onlineTarget != null) {
            withEntity(onlineTarget) { transition() }
        } else {
            transition()
        }
    }

    private suspend fun toggleFeatureForPlayer(sender: CommandSender, args: CommandArguments) {
        val target = args.optional("player", Player::class.java)
        if (target != null && !sender.hasPermission(Permissions.FEATURE_PLAYER_TOGGLE.permission())) {
            sender.sendPrefixComponent(language.feature.togglePlayerOther)
            return
        }

        if (target == null && sender !is Player) {
            sender.sendPrefixComponent(language.general.haveToProvidePlayer)
            return
        }

        val resolvedTarget = target ?: sender as Player
        val feature = featureOrNotify(sender, args) ?: return
        val user = resolvedTarget.user().await() ?: run {
            sender.sendPrefixComponent(
                language.general.userNotFound,
                Placeholder.unparsed("player", resolvedTarget.name),
            )
            return
        }

        val currentlyEnabled = Features.isFeatureEnabled(user, feature)
        Features.setFeatureEnabled(user, feature, !currentlyEnabled)
        sender.sendPrefixComponent(
            language.feature.togglePlayer,
            Placeholder.unparsed("player", resolvedTarget.name),
            Placeholder.unparsed("feature", feature.id),
            Placeholder.unparsed("state", if (!currentlyEnabled) "enabled" else "disabled"),
        )
    }

    private fun featureOrNotify(sender: CommandSender, args: CommandArguments): Feature? {
        val feature = args.required("feature", Feature::class.java)
        if (feature == null) {
            sender.sendPrefixComponent(language.feature.notFound)
        }
        return feature
    }

    private suspend fun generateMainPaste(sender: CommandSender, otherKeys: Map<String, String>) {
        val key = Paste(
            "json",
            listOf(
                ServerUtils.getServerData(
                    mutableMapOf("database-type" to VanishAPI.get().getDatabase().types.joinToString("+") { it.name }.ifEmpty { "unknown" }).apply {
                        putAll(otherKeys)
                    },
                ),
            ),
        ).post().await()

        val pasteKey = key.ifEmpty { "N/A" }
        val pasteUrl = if (pasteKey == "N/A") "N/A" else Paste.url(pasteKey)
        sender.sendPrefixComponent(
            language.paste.use
                .replace("https://pastes.dev/<key>", pasteUrl)
                .replace("<url>", pasteUrl)
                .replace("<key>", pasteKey),
        )
    }

    private fun <T : Any> CommandArguments.required(name: String, type: Class<T>): T? = getByClass(name, type)

    private fun <T : Any> CommandArguments.optional(name: String, type: Class<T>): T? = getOptionalByClass(name, type).orElse(null)
}
