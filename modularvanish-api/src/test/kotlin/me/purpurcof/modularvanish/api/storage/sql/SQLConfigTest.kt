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
package me.purpurcof.modularvanish.api.storage.sql

import kotlinx.serialization.decodeFromString
import me.purpurcof.modularvanish.internal.core.configuration.Config
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

class SQLConfigTest {

    private val yaml = Config.yaml

    @Test
    fun `decodes the sql method case-insensitively`() {
        assertEquals(SQLConfig.SQLMethod.MARIADB, yaml.decodeFromString<SQLConfig>("method: MARIADB").method)
        assertEquals(SQLConfig.SQLMethod.MARIADB, yaml.decodeFromString<SQLConfig>("method: mariadb").method)
        assertEquals(SQLConfig.SQLMethod.MARIADB, yaml.decodeFromString<SQLConfig>("method: MariaDB").method)
        assertEquals(SQLConfig.SQLMethod.MYSQL, yaml.decodeFromString<SQLConfig>("method: mysql").method)
    }

    @Test
    fun `uses sqlite when the method is missing`() {
        assertEquals(SQLConfig.SQLMethod.SQLITE, yaml.decodeFromString<SQLConfig>("host: 127.0.0.1").method)
    }

    @Test
    fun `disables public key retrieval by default`() {
        val config = yaml.decodeFromString<SQLConfig>("method: MYSQL")
        assertFalse(config.poolProperties.allowPublicKeyRetrieval)
    }

    @Test
    fun `decodes hyphenated pool properties`() {
        val config = yaml.decodeFromString<SQLConfig>(
            """
            method: MARIADB
            pool-properties:
              maximum-pool-size: 2
              minimum-idle: 1
              use-ssl: true
            """.trimIndent(),
        )
        assertEquals(2, config.poolProperties.maximumPoolSize)
        assertEquals(1, config.poolProperties.minimumIdle)
        assertEquals(true, config.poolProperties.useSSL)
    }
}
