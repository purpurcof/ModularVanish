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
package me.purpurcof.modularvanish.api

import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import me.purpurcof.modularvanish.api.storage.StorageConfig
import me.purpurcof.modularvanish.api.storage.TransactionDatabase
import me.purpurcof.modularvanish.api.storage.sql.SQLDatabase
import org.jetbrains.exposed.v1.jdbc.deleteAll
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.TransactionManager
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.junit.jupiter.api.*
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import java.io.File
import java.util.*
import java.util.concurrent.Executors
import java.util.logging.Logger

@TestMethodOrder(MethodOrderer.OrderAnnotation::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Execution(ExecutionMode.SAME_THREAD)
class SimulationTest {

    private val testDispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()

    companion object {
        val uniqueId: UUID = UUID.fromString("6f7e7d15-89ee-4e09-afe0-ff316c66999f")
        val testUser1 = User.Generic(uniqueId, "test-user-1", true, Platform.get().serverId)
        val testUser2 = User.Generic(UUID.fromString("7f7e7d15-89ee-4e09-afe0-ff316c66999f"), "test-user-2", false, Platform.get().serverId)

        @BeforeAll
        @JvmStatic
        fun setPlatform() {
            // Always start from a clean database so local runs match a fresh CI checkout.
            File("./modularvanish-test").deleteRecursively()
            Platform.setAndRegister(
                Platform(
                    "modularvanish-test-suite",
                    "ModularVanish-Test",
                    Logger.getGlobal(),
                    File("./modularvanish-test"),
                    "test-server",
                    APIPlatformAdapter(),
                ),
            )
            StorageConfig.get().sql.threadCount = 1
            ModularVanishAPI.initialize()
        }
    }

    @BeforeEach
    fun setup() {
        runBlocking(testDispatcher) {
            VanishAPI.get().getDatabase().purgeAllTables().await()
        }
    }

    @Test
    @Order(1)
    fun `purgeUsers() removes all users`() = runBlocking(testDispatcher) {
        val db = VanishAPI.get().getDatabase()
        db.saveUser(testUser1).await()
        db.saveUser(testUser2).await()
        val purgeResult = db.purgeUsers().await()
        val users = db.getUsers().await()
        assert(purgeResult) { "purgeUsers should return true" }
        assert(users.isEmpty()) { "All users should be removed after purgeUsers, found: ${users.map { it.username }}" }
    }

    @Test
    @Order(2)
    fun `saveUser() and getUser() returns the saved user`() = runBlocking(testDispatcher) {
        val db = VanishAPI.get().getDatabase()
        val saveResult = db.saveUser(testUser1).await()
        val loaded = db.getUser(testUser1.uniqueId).await()
        assert(saveResult) { "saveUser should return true" }
        assert(loaded != null) { "getUser should return the saved user" }
        assert(loaded == testUser1) { "Loaded user should match saved user" }
    }

    @Test
    @Order(3)
    fun `getUsers() returns all users`() = runBlocking(testDispatcher) {
        val db = VanishAPI.get().getDatabase()
        db.saveUser(testUser1).await()
        db.saveUser(testUser2).await()
        val users = db.getUsers().await()
        assert(users.size == 2) { "getUsers should return all users, expected 2, got ${users.size}" }
        assert(users.any { it.uniqueId == testUser1.uniqueId }) { "testUser1 should be present in users" }
        assert(users.any { it.uniqueId == testUser2.uniqueId }) { "testUser2 should be present in users" }
    }

    @Test
    @Order(4)
    fun `hasUser() returns correctly for existing and non-existing users`() = runBlocking(testDispatcher) {
        val db = VanishAPI.get().getDatabase()
        db.saveUser(testUser1).await()
        val hasUser1 = db.hasUser(testUser1.uniqueId).await()
        val hasUser2 = db.hasUser(testUser2.uniqueId).await()
        assert(hasUser1) { "hasUser should return true for existing user" }
        assert(!hasUser2) { "hasUser should return false for non-existing user" }
    }

    @Test
    @Order(5)
    fun `updateUser() updates user data correctly`() = runBlocking(testDispatcher) {
        val db = VanishAPI.get().getDatabase()
        db.saveUser(testUser1).await()
        val updated = testUser1.copy(username = "updated-user")
        val updateResult = db.updateUser(updated).await()
        val loaded = db.getUser(updated.uniqueId).await()
        assert(updateResult) { "updateUser should return true" }
        assert(loaded != null && loaded.username == "updated-user") { "User should be updated in database" }
    }

    @Test
    @Order(6)
    fun `removeUser() deletes the specified user`() = runBlocking(testDispatcher) {
        val db = VanishAPI.get().getDatabase()
        db.saveUser(testUser1).await()
        val removeResult = db.removeUser(testUser1.uniqueId).await()
        val loaded = db.getUser(testUser1.uniqueId).await()
        assert(removeResult) { "removeUser should return true" }
        assert(loaded == null) { "User should be removed from database" }
    }

    @Test
    @Order(7)
    fun `purgeAllTables() removes all data from all tables`() = runBlocking(testDispatcher) {
        val db = VanishAPI.get().getDatabase()
        db.saveUser(testUser1).await()
        db.saveUser(testUser2).await()
        val purgeResult = db.purgeAllTables().await()
        val users = db.getUsers().await()
        assert(purgeResult) { "purgeAllTables should return true" }
        assert(users.isEmpty()) { "All users should be removed after purgeAllTables" }
    }

    @Test
    @Order(8)
    fun `purgeUsers(serverId) removes only users matching the serverId`() = runBlocking(testDispatcher) {
        val db = VanishAPI.get().getDatabase()
        val otherServerId = "other-server"
        val userOtherServer = User.Generic(UUID.randomUUID(), "other", false, otherServerId)
        db.saveUser(testUser1).await()
        db.saveUser(userOtherServer).await()
        val purgeResult = db.purgeUsers(otherServerId).await()
        val users = db.getUsers().await()
        assert(purgeResult) { "purgeUsers(serverId) should return true" }
        assert(users.any { it.uniqueId == testUser1.uniqueId }) { "User from different server should not be purged" }
        assert(users.none { it.uniqueId == userOtherServer.uniqueId }) { "User from purged server should be removed" }
    }

    // VanishUser related tests
    @Test
    @Order(9)
    fun `saveVanishUser() and getVanishUser() returns the saved vanish user`() = runBlocking(testDispatcher) {
        val db = VanishAPI.get().getDatabase()
        val vanishUser = VanishUser.Generic(testUser1.uniqueId, testUser1.username, testUser1.serverId)
        val saveResult = db.saveVanishUser(vanishUser).await()
        val loaded = db.getVanishUser(vanishUser.uniqueId).await()
        assert(saveResult) { "saveVanishUser should return true" }
        assert(loaded != null) { "getVanishUser should return the saved vanish user" }
        assert(loaded!!.uniqueId == vanishUser.uniqueId) { "Loaded vanish user should match saved uniqueId" }
    }

    @Test
    @Order(10)
    fun `getVanishUsers() returns all vanish users`() = runBlocking(testDispatcher) {
        val db = VanishAPI.get().getDatabase()
        val vanishUser1 = VanishUser.Generic(testUser1.uniqueId, testUser1.username, testUser1.serverId)
        val vanishUser2 = VanishUser.Generic(testUser2.uniqueId, testUser2.username, testUser2.serverId)
        db.saveVanishUser(vanishUser1).await()
        db.saveVanishUser(vanishUser2).await()
        val vanishUsers = db.getVanishUsers().await()
        assert(vanishUsers.size == 2) { "getVanishUsers should return all vanish users, expected 2, got ${vanishUsers.size}" }
    }

    @Test
    @Order(11)
    fun `hasVanishUser() returns correctly for existing and non-existing vanish users`() = runBlocking(testDispatcher) {
        val db = VanishAPI.get().getDatabase()
        val vanishUser = VanishUser.Generic(testUser1.uniqueId, testUser1.username, testUser1.serverId)
        db.saveVanishUser(vanishUser).await()
        val hasVanish = db.hasVanishUser(vanishUser.uniqueId).await()
        val hasNotVanish = db.hasVanishUser(testUser2.uniqueId).await()
        assert(hasVanish) { "hasVanishUser should return true for existing vanish user" }
        assert(!hasNotVanish) { "hasVanishUser should return false for non-existing vanish user" }
    }

    @Test
    @Order(12)
    fun `updateVanishUser() updates vanish user data correctly`() = runBlocking(testDispatcher) {
        val db = VanishAPI.get().getDatabase()
        val vanishUser = VanishUser.Generic(testUser1.uniqueId, testUser1.username, testUser1.serverId, isVanished = false, vanishLevel = 1)
        db.saveVanishUser(vanishUser).await()
        val updated = vanishUser.copy(isVanished = true, vanishLevel = 5)
        val updateResult = db.updateVanishUser(updated).await()
        val loaded = db.getVanishUser(updated.uniqueId).await()
        assert(updateResult) { "updateVanishUser should return true" }
        assert(loaded != null && loaded.isVanished && loaded.vanishLevel == 5) { "VanishUser should be updated in database" }
    }

    @Test
    @Order(13)
    fun `removeVanishUser() deletes the specified vanish user`() = runBlocking(testDispatcher) {
        val db = VanishAPI.get().getDatabase()
        val vanishUser = VanishUser.Generic(testUser1.uniqueId, testUser1.username, testUser1.serverId)
        db.saveVanishUser(vanishUser).await()
        val removeResult = db.removeVanishUser(vanishUser.uniqueId).await()
        val loaded = db.getVanishUser(vanishUser.uniqueId).await()
        assert(removeResult) { "removeVanishUser should return true" }
        assert(loaded == null) { "VanishUser should be removed from database" }
    }

    @Test
    @Order(14)
    fun `purgeUsers(serverId) removes more users than the SQLite variable limit`() = runBlocking(testDispatcher) {
        val db = VanishAPI.get().getDatabase()
        val serverId = "chunked-server"

        (1..501).forEach { index ->
            db.saveUser(User.Generic(UUID.randomUUID(), "chunk-user-$index", false, serverId)).await()
        }
        db.saveUser(testUser1).await()

        val purgeResult = db.purgeUsers(serverId).await()
        val users = db.getUsers().await()

        assert(purgeResult) { "purgeUsers(serverId) should return true" }
        assert(users.none { it.serverId == serverId }) { "All users from the purged server should be removed" }
        assert(users.any { it.uniqueId == testUser1.uniqueId }) { "Users from other servers should not be purged" }
    }

    @Test
    @Order(15)
    fun `saveDisappear() updates the vanish cache immediately`() {
        val user = VanishUser.Generic(UUID.randomUUID(), "cached-vanish-user", Platform.get().serverId)
        user.saveDisappear(VanishOptions.defaultOptions())

        val cached = VanishAPI.get().getCacheService().getVanishUsers().getVanishUser(user.uniqueId)
        assert(cached != null) { "Vanish user should be cached as soon as it vanishes" }
        assert(cached?.isVanished == true) { "Cached vanish user should be marked as vanished" }
    }

    @Test
    @Order(16)
    fun `markUsersOffline() keeps persisted vanish state`() = runBlocking(testDispatcher) {
        val db = VanishAPI.get().getDatabase()
        val serverId = testUser1.serverId
        db.saveUser(testUser1.copy(isOnline = true)).await()
        db.saveVanishUser(
            VanishUser.Generic(
                uniqueId = testUser1.uniqueId,
                username = testUser1.username,
                serverId = serverId,
                isVanished = true,
                isOnline = true,
                vanishLevel = 5,
            ),
        ).await()

        val result = db.markUsersOffline(serverId).await()
        val loadedUser = db.getUser(testUser1.uniqueId).await()
        val loadedVanishUser = db.getVanishUser(testUser1.uniqueId).await()

        assert(result) { "markUsersOffline should return true" }
        assert(loadedUser?.isOnline == false) { "User should be marked offline" }
        assert(loadedVanishUser != null) { "Vanish user should survive markUsersOffline" }
        assert(loadedVanishUser?.isVanished == true) { "Vanish state should be preserved" }
        assert(loadedVanishUser?.vanishLevel == 5) { "Vanish level should be preserved" }
    }

    @Test
    @Order(17)
    fun `orphan vanish user without options is loaded with defaults and healed on initialize`() = runBlocking(testDispatcher) {
        val db = VanishAPI.get().getDatabase()
        val vanishUser = VanishUser.Generic(
            uniqueId = testUser1.uniqueId,
            username = testUser1.username,
            serverId = testUser1.serverId,
            isVanished = true,
            isOnline = true,
            vanishLevel = 4,
        )
        db.saveVanishUser(vanishUser).await()

        val sql = (db as TransactionDatabase).getByType<SQLDatabase>()
        transaction(sql.database) { VanishOptions.Schema.deleteAll() }

        val loaded = db.getVanishUser(vanishUser.uniqueId).await()
        assert(loaded != null && loaded.isVanished && loaded.vanishLevel == 4) {
            "Orphan vanish user should still be loaded"
        }
        assert(loaded!!.currentOptions == VanishOptions.defaultOptions()) {
            "Missing options should fall back to defaults"
        }

        // A fresh database connection mirrors a restart: the old Exposed database
        // metadata cache still remembers the schema from before the row deletion.
        val restarted = SQLDatabase(StorageConfig.get())
        restarted.connect().await()
        try {
            restarted.initialize().await()
            val optionCount = transaction(restarted.database) { VanishOptions.Schema.selectAll().count() }
            assert(optionCount == 1L) { "Startup backfill should restore the missing options row, found $optionCount" }
        } finally {
            TransactionManager.defaultDatabase = sql.database
            restarted.disconnect().await()
        }
    }

    /*@Test
    @Order(14)
    fun `syncUser() updates the cache`() = runBlocking(testDispatcher) {
        val db = VanishAPI.get().getDatabase()
        val cache = VanishAPI.get().getCacheService()
        val messaging = VanishAPI.get().getMessagingService()

        db.saveUser(testUser1).await()
        messaging.syncUser(testUser1).await()

        val cachedUser = cache.getUsers()[testUser1.uniqueId]
        assert(cachedUser != null) { "User should be in cache after sync" }
        assert(cachedUser == testUser1) { "Cached user should match synced user" }
    }

    @Test
    @Order(15)
    fun `syncVanishUser() updates the cache`() = runBlocking(testDispatcher) {
        val db = VanishAPI.get().getDatabase()
        val cache = VanishAPI.get().getCacheService()
        val messaging = VanishAPI.get().getMessagingService()
        val vanishUser = VanishUser.Generic(testUser1.uniqueId, testUser1.username, testUser1.serverId)

        db.saveVanishUser(vanishUser).await()
        messaging.syncVanishUser(vanishUser).await()

        val cachedVanishUser = cache.getVanishUsers()[vanishUser.uniqueId]
        assert(cachedVanishUser != null) { "VanishUser should be in cache after sync" }
        assert(cachedVanishUser!!.uniqueId == vanishUser.uniqueId) { "Cached vanish user should match synced user" }
    }*/
}
