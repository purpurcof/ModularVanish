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

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.withContext
import me.purpurcof.modularvanish.api.Platform
import me.purpurcof.modularvanish.api.User
import me.purpurcof.modularvanish.api.VanishOptions
import me.purpurcof.modularvanish.api.VanishUser
import me.purpurcof.modularvanish.api.storage.Database
import me.purpurcof.modularvanish.api.storage.DatabaseType
import me.purpurcof.modularvanish.api.storage.StorageConfig
import me.purpurcof.modularvanish.internal.core.coroutine.dispatcher.AsyncDispatcher
import me.purpurcof.modularvanish.internal.core.utils.CoroutineUtils
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.Transaction
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.deleteAll
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.TransactionManager
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsert
import java.util.*

typealias ExposedDatabase = org.jetbrains.exposed.v1.jdbc.Database

/*
 * SQLite allows at most 999 bound variables per statement, so large server
 * populations are deleted in chunks instead of one `IN (...)` list.
 */
private const val PURGE_CHUNK_SIZE = 500

class SQLDatabase(
    val config: StorageConfig,
) : Database {

    override var connected = false

    override val types = setOf(DatabaseType.SQL)

    override val dispatcher =
        AsyncDispatcher(
            "${Platform.get().pluginName.lowercase()}-${config.sql.method}-thread",
            config.sql.threadCount,
        )

    val tables = listOf(
        User.Schema,
        VanishUser.Schema,
        VanishOptions.Schema,
    )

    lateinit var database: ExposedDatabase

    private var dataSource: HikariDataSource? = null

    override suspend fun initialize(): Deferred<Boolean> = withContext(dispatcher) {
        transaction {
            val tableArray = tables.toTypedArray()

            // Create statements have to be executed before the metadata is inspected,
            // otherwise missing tables make the column lookup fail on a fresh database.
            val createStatements = SchemaUtils.createStatements(*tableArray)
            createStatements.forEach { exec(it) }

            val alterStatements = SchemaUtils.addMissingColumnsStatements(*tableArray, withLogs = false)
            alterStatements.forEach { exec(it) }

            SchemaUtils.checkMappingConsistence(*tableArray, withLogs = false)
                .filter { statement -> statement !in createStatements && statement !in alterStatements }
                .forEach { exec(it) }

            val vanishUserIds = VanishUser.Schema
                .select(VanishUser.Schema.uniqueId)
                .map { it[VanishUser.Schema.uniqueId] }
                .toSet()
            val optionIds = VanishOptions.Schema
                .select(VanishOptions.Schema.uniqueId)
                .map { it[VanishOptions.Schema.uniqueId] }
                .toSet()
            for (uniqueId in vanishUserIds - optionIds) {
                upsertOptions(uniqueId, VanishOptions.defaultOptions())
            }
        }
        CompletableDeferred(true)
    }

    override suspend fun connect(): Deferred<Boolean> = withContext(dispatcher) {
        val source = HikariDataSource(hikariConfig())
        dataSource?.close()
        dataSource = source

        database = ExposedDatabase.connect(datasource = source)
        TransactionManager.defaultDatabase = database
        connected = true

        CompletableDeferred(connected)
    }

    private fun hikariConfig(): HikariConfig {
        val sql = config.sql
        val pool = sql.poolProperties
        val sqlite = sql.method == SQLConfig.SQLMethod.SQLITE
        val poolSize = if (sqlite) 1 else pool.maximumPoolSize.coerceAtLeast(1)

        return HikariConfig().apply {
            jdbcUrl = jdbcUrl()
            driverClassName = driverName()
            username = sql.username
            password = sql.password
            maximumPoolSize = poolSize
            minimumIdle = if (sqlite) 1 else pool.minimumIdle.coerceIn(0, poolSize)
            connectionTimeout = pool.connectionTimeout.coerceAtLeast(250L)
            maxLifetime = pool.maximumLifetime.coerceAtLeast(30_000L)
            // Hikari rejects a keepalive interval below 30 seconds; zero disables it.
            keepaliveTime = if (pool.keepaliveTime in 1L until 30_000L) 30_000L else pool.keepaliveTime
            poolName = "${Platform.get().pluginName}-${sql.method.name.lowercase()}"
        }
    }

    private fun jdbcUrl(): String = when (config.sql.method) {
        SQLConfig.SQLMethod.SQLITE -> "jdbc:sqlite:${Platform.get().rootDirectory.absolutePath}/database"

        SQLConfig.SQLMethod.MARIADB ->
            "jdbc:mariadb://${config.sql.host}:${config.sql.port}/${config.sql.database}" +
                "?autoReconnect=true&sslMode=${mariaDbSslMode()}"

        SQLConfig.SQLMethod.MYSQL ->
            "jdbc:mysql://${config.sql.host}:${config.sql.port}/${config.sql.database}" +
                "?autoReconnect=true&sslMode=${mysqlSslMode()}" +
                "&allowPublicKeyRetrieval=${allowPublicKeyRetrieval()}"
    }

    // Over a plaintext channel, public key retrieval lets an on-path attacker replace
    // the server RSA key and recover the database password during caching_sha2 auth.
    private fun allowPublicKeyRetrieval(): Boolean = config.sql.poolProperties.useSSL && config.sql.poolProperties.allowPublicKeyRetrieval

    private fun mysqlSslMode(): String = when {
        !config.sql.poolProperties.useSSL -> "DISABLED"
        config.sql.poolProperties.verifyServerCertificate -> "VERIFY_IDENTITY"
        else -> "REQUIRED"
    }

    private fun mariaDbSslMode(): String = when {
        !config.sql.poolProperties.useSSL -> "disable"
        config.sql.poolProperties.verifyServerCertificate -> "verify-full"
        else -> "trust"
    }

    private fun driverName(): String = when (config.sql.method) {
        SQLConfig.SQLMethod.SQLITE -> "org.sqlite.JDBC"
        SQLConfig.SQLMethod.MARIADB -> "org.mariadb.jdbc.Driver"
        SQLConfig.SQLMethod.MYSQL -> "com.mysql.cj.jdbc.Driver"
    }

    override suspend fun disconnect(): Deferred<Boolean> {
        // Drain queued statements before closing the connection, so their
        // transactions can still commit.
        dispatcher.close()
        if (connected && ::database.isInitialized) {
            TransactionManager.closeAndUnregister(database)
        }
        dataSource?.close()
        dataSource = null
        connected = false
        return CompletableDeferred(connected)
    }

    override suspend fun getVanishUser(uniqueId: UUID): Deferred<VanishUser?> = async {
        ((VanishUser.Schema innerJoin User.Schema) leftJoin VanishOptions.Schema)
            .selectAll()
            .where { VanishUser.Schema.uniqueId eq uniqueId }
            .limit(1)
            .firstOrNull()
            ?.let { result -> vanishUserFromResult(result) }
            ?.adapt()
    }

    override suspend fun getVanishUsers(): Deferred<List<VanishUser>> = async {
        ((VanishUser.Schema innerJoin User.Schema) leftJoin VanishOptions.Schema)
            .selectAll()
            .map { result -> vanishUserFromResult(result).adapt() }
    }

    override suspend fun getUser(uniqueId: UUID): Deferred<User?> = async {
        User.Schema
            .selectAll()
            .where { User.Schema.uniqueId eq uniqueId }
            .limit(1)
            .firstOrNull()
            ?.let { result -> userFromResult(result) }
            ?.adapt()
    }

    override suspend fun getUsers(): Deferred<List<User>> = async {
        User.Schema
            .selectAll()
            .map { result -> userFromResult(result).adapt() }
    }

    override suspend fun saveVanishUser(vanishUser: VanishUser): Deferred<Boolean> {
        saveUser(vanishUser).await()
        return async {
            VanishUser.Schema.upsert { row ->
                row[uniqueId] = vanishUser.uniqueId
                row[isVanished] = vanishUser.isVanished
                row[vanishLevel] = vanishUser.vanishLevel
            }
            upsertOptions(vanishUser.uniqueId, vanishUser.currentOptions)
        }
    }

    override suspend fun saveUser(user: User): Deferred<Boolean> = async {
        User.Schema.upsert { row ->
            row[uniqueId] = user.uniqueId
            row[username] = user.username
            row[serverId] = user.serverId
            row[isOnline] = user.isOnline
        }
        // MySQL reports zero affected rows when an upsert leaves the row unchanged,
        // so the statement completing without an exception is the success signal.
        true
    }

    override suspend fun hasVanishUser(uniqueId: UUID): Deferred<Boolean> = async {
        VanishUser.Schema
            .selectAll()
            .where { VanishUser.Schema.uniqueId eq uniqueId }
            .limit(1)
            .any()
    }

    override suspend fun hasUser(uniqueId: UUID): Deferred<Boolean> = async {
        User.Schema
            .selectAll()
            .where { User.Schema.uniqueId eq uniqueId }
            .limit(1)
            .any()
    }

    override suspend fun removeVanishUser(uniqueId: UUID): Deferred<Boolean> = async {
        VanishOptions.Schema
            .deleteWhere { VanishOptions.Schema.uniqueId eq uniqueId }
        VanishUser.Schema
            .deleteWhere { VanishUser.Schema.uniqueId eq uniqueId }
        true
    }

    override suspend fun removeUser(uniqueId: UUID): Deferred<Boolean> = async {
        VanishOptions.Schema
            .deleteWhere { VanishOptions.Schema.uniqueId eq uniqueId }
        VanishUser.Schema
            .deleteWhere { VanishUser.Schema.uniqueId eq uniqueId }
        User.Schema
            .deleteWhere { User.Schema.uniqueId eq uniqueId }
        true
    }

    override suspend fun updateVanishUser(vanishUser: VanishUser): Deferred<Boolean> = async {
        VanishUser.Schema.upsert { row ->
            row[uniqueId] = vanishUser.uniqueId
            row[isVanished] = vanishUser.isVanished
            row[vanishLevel] = vanishUser.vanishLevel
        }
        upsertOptions(vanishUser.uniqueId, vanishUser.currentOptions)
    }

    override suspend fun updateUser(user: User): Deferred<Boolean> = async {
        User.Schema.upsert { row ->
            row[uniqueId] = user.uniqueId
            row[username] = user.username
            row[serverId] = user.serverId
            row[isOnline] = user.isOnline
        }
        true
    }

    override suspend fun purgeAllTables(): Deferred<Boolean> = async {
        // Child tables must go first: VanishUser references User without an
        // ON DELETE action, so deleting User first breaks on databases
        // that enforce foreign keys.
        VanishOptions.Schema.deleteAll()
        VanishUser.Schema.deleteAll()
        User.Schema.deleteAll()
        true
    }

    override suspend fun purgeUsers(): Deferred<Boolean> = async {
        VanishOptions.Schema.deleteAll() + VanishUser.Schema.deleteAll() + User.Schema.deleteAll() > 0
    }

    override suspend fun purgeUsers(serverId: String): Deferred<Boolean> = async {
        val userIds = User.Schema
            .select(User.Schema.uniqueId)
            .where { User.Schema.serverId eq serverId }
            .map { it[User.Schema.uniqueId] }

        if (userIds.isEmpty()) return@async true

        userIds.chunked(PURGE_CHUNK_SIZE).fold(false) { deleted, chunk ->
            val chunkDeleted =
                VanishOptions.Schema.deleteWhere { VanishOptions.Schema.uniqueId inList chunk } +
                    VanishUser.Schema.deleteWhere { VanishUser.Schema.uniqueId inList chunk } +
                    User.Schema.deleteWhere { User.Schema.uniqueId inList chunk }
            deleted || chunkDeleted > 0
        }
    }

    override suspend fun markUsersOffline(serverId: String): Deferred<Boolean> = async {
        User.Schema.update({ User.Schema.serverId eq serverId }) { row ->
            row[User.Schema.isOnline] = false
        }
        true
    }

    private fun vanishUserFromResult(result: ResultRow): VanishUser = VanishUser.Generic(
        result[VanishUser.Schema.uniqueId],
        result[User.Schema.username],
        result[User.Schema.serverId],
        result[VanishUser.Schema.isVanished],
        result[User.Schema.isOnline],
        result[VanishUser.Schema.vanishLevel],
        optionsFromResult(result),
    )

    private fun userFromResult(result: ResultRow): User = User.Generic(
        result[User.Schema.uniqueId],
        result[User.Schema.username],
        result[User.Schema.isOnline],
        result[User.Schema.serverId],
    )

    private fun optionsFromResult(result: ResultRow): VanishOptions {
        if (result.getOrNull(VanishOptions.Schema.uniqueId) == null) {
            return VanishOptions.defaultOptions()
        }
        return VanishOptions(
            sendMessage = result[VanishOptions.Schema.sendMessage],
            notifyStatusChangeToOthers = result[VanishOptions.Schema.notifyStatusChangeToOthers],
            notifyJoinQuitVanished = result[VanishOptions.Schema.notifyJoinQuitVanished],
            isOnJoin = result[VanishOptions.Schema.isOnJoin],
            isOnQuit = result[VanishOptions.Schema.isOnQuit],
        )
    }

    private fun upsertOptions(uniqueId: UUID, options: VanishOptions): Boolean {
        VanishOptions.Schema.upsert { row ->
            row[VanishOptions.Schema.uniqueId] = uniqueId
            row[VanishOptions.Schema.sendMessage] = options.sendMessage
            row[VanishOptions.Schema.notifyStatusChangeToOthers] = options.notifyStatusChangeToOthers
            row[VanishOptions.Schema.notifyJoinQuitVanished] = options.notifyJoinQuitVanished
            row[VanishOptions.Schema.isOnJoin] = options.isOnJoin
            row[VanishOptions.Schema.isOnQuit] = options.isOnQuit
        }
        return true
    }

    fun <T> async(statement: suspend Transaction.() -> T): Deferred<T> = CoroutineUtils.async(dispatcher) {
        suspendTransaction(db = database) {
            statement()
        }
    }
}
