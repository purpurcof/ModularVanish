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
package me.purpurcof.modularvanish.api.utils

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PasteRedactorTest {

    @Test
    fun `masks sensitive yaml values and keeps the rest`() {
        val input = listOf(
            "database:",
            "  password: hunter2",
            "  user: redis-account",
            "  host: db.internal",
            "  pool-size: 4",
        )

        val output = PasteRedactor.yaml(input)

        assertEquals("  password: ***", output[1])
        assertEquals("  user: ***", output[2])
        assertEquals("  host: ***", output[3])
        assertEquals("  pool-size: 4", output[4])
    }

    @Test
    fun `masks credentials embedded in connection strings`() {
        val input = listOf("  location: redis://redis-user:s3cret@localhost:6379")

        assertEquals(
            listOf("  location: redis://***@localhost:6379"),
            PasteRedactor.yaml(input),
        )
    }

    @Test
    fun `masks the content of a block scalar`() {
        val input = listOf(
            "password: |",
            "  hunter2",
            "  another-secret",
            "enabled: true",
        )

        assertEquals(
            listOf("password: |", "  ***", "  ***", "enabled: true"),
            PasteRedactor.yaml(input),
        )
    }

    @Test
    fun `masks identifiers and secrets in log lines`() {
        val input = listOf(
            "[12:00:00] player 069a79f4-44e9-4726-a5be-fca90e38aaf5 joined from 192.168.1.50",
            "[12:00:01] connecting with password=hunter2&user=root",
            "[12:00:02] Authorization: Bearer abc.def.ghi",
        )

        val output = PasteRedactor.log(input)

        assertEquals("[12:00:00] player <uuid> joined from <ip>", output[0])
        assertEquals("[12:00:01] connecting with password=***&user=***", output[1])
        assertEquals("[12:00:02] Authorization: Bearer ***", output[2])
    }

    @Test
    fun `keeps only the tail of very long logs`() {
        val input = (1..2_005).map { "line $it" }

        val output = PasteRedactor.log(input)

        assertEquals(2_000, output.size)
        assertEquals("line 6", output.first())
        assertEquals("line 2005", output.last())
    }

    @Test
    fun `masks camelCase keys in yaml`() {
        val input = listOf(
            "signingSecret: top-secret",
            "apiKey: key-123",
            "jdbcUrl: jdbc:mysql://db.internal/vanish",
            "normalSetting: keep-me",
        )

        val output = PasteRedactor.yaml(input)

        assertEquals("signingSecret: ***", output[0])
        assertEquals("apiKey: ***", output[1])
        assertEquals("jdbcUrl: ***", output[2])
        assertEquals("normalSetting: keep-me", output[3])
    }

    @Test
    fun `masks ipv6 addresses and known player names`() {
        val input = listOf(
            "[12:00:00] Alice connected from 2001:db8:85a3::8a2e:370:7334",
            "[12:00:01] Bob connected from ::1 and fe80::1ff:fe23:4567:890a",
            "[12:00:02] Alice was vanished by Bob",
            "[12:00:03] AliceSmith should stay intact when only Alice is known",
        )

        val output = PasteRedactor.log(input, listOf("Alice", "Bob"))

        assertEquals("[12:00:00] <player> connected from <ip>", output[0])
        assertEquals("[12:00:01] <player> connected from <ip> and <ip>", output[1])
        assertEquals("[12:00:02] <player> was vanished by <player>", output[2])
        assertEquals("[12:00:03] AliceSmith should stay intact when only <player> is known", output[3])
    }

    @Test
    fun `reads only the log tail from a file`(@org.junit.jupiter.api.io.TempDir directory: java.nio.file.Path) {
        val file = directory.resolve("latest.log").toFile()
        file.writeText(
            buildString {
                repeat(2_500) { index -> append("line $index\n") }
                append("Alice connected from 2001:db8::1\n")
            },
        )

        val output = PasteRedactor.log(file, listOf("Alice"))

        assertEquals(2_000, output.size)
        assertEquals("line 501", output.first())
        assertEquals("<player> connected from <ip>", output.last())
    }

    @Test
    fun `masks camelCase keys and colon forms in logs`() {
        val input = listOf(
            "[12:00:01] signingSecret=top-secret&apiKey=key-123",
            "[12:00:02] signingSecret: top-secret",
            "[12:00:03] jdbcUrl=jdbc:mysql://db.internal/vanish",
        )

        val output = PasteRedactor.log(input)

        assertEquals("[12:00:01] signingSecret=***&apiKey=***", output[0])
        assertEquals("[12:00:02] signingSecret: ***", output[1])
        assertEquals("[12:00:03] jdbcUrl=***", output[2])
    }
}
