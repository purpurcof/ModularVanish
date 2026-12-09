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
package me.purpurcof.modularvanish.internal.paper.utils

import net.kyori.adventure.audience.Audience
import net.kyori.adventure.inventory.Book
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.TextDecoration
import net.kyori.adventure.text.minimessage.MiniMessage
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
import net.md_5.bungee.api.chat.BaseComponent
import org.bukkit.ChatColor
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import me.purpurcof.modularvanish.internal.paper.hook.PlaceholderAPIHook

object AdventureUtils {

    private var options = Options.defaultOptions()

    @JvmStatic
    fun setOptions(options: Options) {
        this.options = options
    }
    @JvmStatic
    var miniMessage = MiniMessage.miniMessage()
    @JvmStatic
    var legacyAmpersandSerializer = LegacyComponentSerializer.legacyAmpersand()

    fun senderAudience(sender: CommandSender): Audience {
        return sender
    }

    fun setTagResolver(vararg tagResolver: TagResolver) {
        miniMessage = MiniMessage.builder().tags(TagResolver.resolver(TagResolver.standard(), *tagResolver)).build()
    }

    @JvmStatic
    fun sendComponent(sender: CommandSender, message: String, vararg placeholder: TagResolver) {
        if (!ServerVersion.isAtLeast(21, 6)) {
            senderAudience(sender).sendMessage(PlaceholderAPIHook.injectPlaceholders(sender as? Player, message).component(*placeholder))
        } else {
            sender.sendMessage(PlaceholderAPIHook.injectPlaceholders(sender as? Player, message).component(*placeholder))
        }
    }

    @JvmStatic
    fun sendComponent(sender: CommandSender, message: Component, vararg placeholder: TagResolver) {
        if (!ServerVersion.isAtLeast(21, 6)) {
            senderAudience(sender).sendMessage(message)
        } else {
            sender.sendMessage(message)
        }
    }

    @JvmStatic
    fun sendComponent(sender: CommandSender, message: Component) {
        if (!ServerVersion.isAtLeast(21, 6)) {
            senderAudience(sender).sendMessage(message)
        } else {
            sender.sendMessage(message)
        }
    }

    @JvmStatic
    fun sendComponentActionbar(player: Player, content: String, vararg placeholder: TagResolver) {
        if (!ServerVersion.isAtLeast(21, 6)) {
            senderAudience(player).sendActionBar(PlaceholderAPIHook.injectPlaceholders(player, content).component(*placeholder))
        } else {
            player.sendActionBar(PlaceholderAPIHook.injectPlaceholders(player, content).component(*placeholder))
        }
    }

    @JvmStatic
    fun sendComponentActionbar(player: Player, content: Component, vararg placeholder: TagResolver) {
        if (!ServerVersion.isAtLeast(21, 6)) {
            senderAudience(player).sendActionBar(content)
        } else {
            player.sendActionBar(content)
        }
    }

    @JvmStatic
    fun sendComponentActionbar(sender: CommandSender, content: Component) {
        if (!ServerVersion.isAtLeast(21, 6)) {
            senderAudience(sender).sendActionBar(content)
        } else {
            sender.sendActionBar(content)
        }
    }

    @JvmStatic
    fun openBook(
        sender: CommandSender,
        title: Component,
        author: Component,
        vararg pages: Component
    ) {
        if (!ServerVersion.isAtLeast(21, 6)) {
            senderAudience(sender).openBook(Book.book(
                title,
                author,
                *pages
            ))
        } else {
            sender.openBook(
                Book.book(
                    title,
                    author,
                    *pages
                )
            )
        }
    }

    @JvmStatic
    fun toComponent(content: String, vararg placeholder: TagResolver): Component {
        val component = miniMessage.deserialize(content, *placeholder)
        return if (options.removeStartingItalic) Component.empty().decoration(TextDecoration.ITALIC, false).append(component) else component
    }

    @JvmStatic
    fun toComponent(player: Player?, content: String, vararg placeholder: TagResolver): Component {
        return miniMessage.deserialize(PlaceholderAPIHook.injectPlaceholders(player, content), *placeholder)
    }

    fun String.component(vararg placeholder: TagResolver): Component {
        return toComponent(this, *placeholder)
    }

    fun String.component(player: Player?, vararg placeholder: TagResolver): Component {
        return toComponent(player, this, *placeholder)
    }

    fun Component.legacyString(): String {
        return legacyAmpersandSerializer.serialize(this)
    }

    fun String.legacyColored(): String {
        return ChatColor.translateAlternateColorCodes('&', this)
    }

    fun Component.legacyColored(): String {
        return this.legacyString().legacyColored()
    }

    data class Options(
        val removeStartingItalic: Boolean = true
    ) {
        companion object {
            fun defaultOptions(): Options {
                return Options()
            }
        }
    }
}