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

import com.charleskorn.kaml.YamlComment
import kotlinx.serialization.Serializable
import org.spongepowered.configurate.objectmapping.meta.Setting

@Serializable
class SQLConfig(
    var threadCount: Int = 5,
    @YamlComment("The method to use for the database. Available methods: MARIADB, MYSQL, SQLITE")
    val method: SQLMethod = SQLMethod.SQLITE,
    @YamlComment("The host address of the SQL database. If it's an IP address (x.x.x.x), ensure it is enclosed in double quotes (`\"`).")
    val host: String = "127.0.0.1",
    @YamlComment("The port number of the SQL database")
    val port: Int = 3306,
    @YamlComment("The name of the SQL database")
    val database: String = "modularvanish",
    @YamlComment("The username for accessing the SQL database")
    val username: String = "minecraft",
    @YamlComment("The password for accessing the SQL database")
    val password: String = "",
    @YamlComment("Properties for the connection pool")
    val poolProperties: PoolProperties = PoolProperties(),
    // TODO: use this?
    @YamlComment("The prefix for the table names in the SQL database")
    val tablePrefix: String = "modularvanish_",
) {
    @Serializable
    data class PoolProperties(
        @YamlComment("The maximum number of connections in the pool")
        val maximumPoolSize: Int = 5,
        @YamlComment("The minimum number of idle connections in the pool")
        val minimumIdle: Int = 5,
        @YamlComment("The maximum lifetime of a connection in the pool (in milliseconds)")
        val maximumLifetime: Long = 1800000,
        @YamlComment("The keepalive time for a connection in the pool (in milliseconds)")
        val keepaliveTime: Long = 0,
        @YamlComment("The connection timeout (in milliseconds)")
        val connectionTimeout: Long = 5000,
        @YamlComment("Whether to use SSL for the connection")
        @Setting("use-ssl") val useSSL: Boolean = false,
        @YamlComment("Whether to verify the server certificate")
        val verifyServerCertificate: Boolean = false,
        @YamlComment("Whether to allow public key retrieval")
        val allowPublicKeyRetrieval: Boolean = true,
        val maxLifetime: Long = 1800000,
    )

    @Serializable
    enum class SQLMethod {
        MYSQL,
        MARIADB,
        SQLITE,
    }
}
