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

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AdventureUtilsTest {

    @AfterEach
    fun resetOptions() {
        AdventureUtils.setOptions(AdventureUtils.Options())
    }

    @Test
    fun `parses mini message markup`() {
        val component = AdventureUtils.toComponent("<red>Hello <gold>world</gold></red>")

        assertEquals("Hello world", plainText(component))
        assertEquals(NamedTextColor.RED, component.children().first().color())
    }

    @Test
    fun `disables the starting italic by default`() {
        val component = AdventureUtils.toComponent("test")

        assertEquals(TextDecoration.State.FALSE, component.decoration(TextDecoration.ITALIC))
        assertEquals("test", plainText(component))
    }

    @Test
    fun `keeps the parsed component untouched when italic removal is disabled`() {
        AdventureUtils.setOptions(AdventureUtils.Options(removeStartingItalic = false))

        val component = AdventureUtils.toComponent("<red>test</red>")

        assertEquals(TextDecoration.State.NOT_SET, component.decoration(TextDecoration.ITALIC))
        assertEquals(NamedTextColor.RED, component.color())
        assertEquals("test", plainText(component))
    }

    @Test
    fun `resolves tag placeholders`() {
        val component = AdventureUtils.toComponent(
            "<gray>Hello <name>!",
            Placeholder.parsed("name", "<gold>Daniel</gold>"),
        )

        assertEquals("Hello Daniel!", plainText(component))
    }

    @Test
    fun `serializes components back to ampersand codes`() {
        with(AdventureUtils) {
            assertEquals("plain", Component.text("plain").legacyString())
            assertEquals("&cred", Component.text("red", NamedTextColor.RED).legacyString())
            assertEquals("§cred", Component.text("red", NamedTextColor.RED).legacyColored())
        }
    }

    @Test
    fun `translates legacy color codes`() {
        with(AdventureUtils) {
            assertEquals("§aGreen §lBold", "&aGreen &lBold".legacyColored())
        }
    }

    private fun plainText(component: Component): String = PlainTextComponentSerializer.plainText().serialize(component)
}
