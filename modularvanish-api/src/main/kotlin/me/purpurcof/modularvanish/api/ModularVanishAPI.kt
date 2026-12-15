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

import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.future.asCompletableFuture
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import me.purpurcof.modularvanish.api.cache.CacheService
import me.purpurcof.modularvanish.api.cache.MemoryCacheService
import me.purpurcof.modularvanish.api.feature.DefaultFeatureRegistry
import me.purpurcof.modularvanish.api.feature.Feature
import me.purpurcof.modularvanish.api.feature.FeatureDiscoveryStrategy
import me.purpurcof.modularvanish.api.feature.FeatureInstantiationStrategy
import me.purpurcof.modularvanish.api.feature.FeatureRegistry
import me.purpurcof.modularvanish.api.feature.RegisteredFeatureHandler
import me.purpurcof.modularvanish.api.message.MessageConfig
import me.purpurcof.modularvanish.api.message.MessagingService
import me.purpurcof.modularvanish.api.message.TypedMessagingService
import me.purpurcof.modularvanish.api.storage.Database
import me.purpurcof.modularvanish.api.storage.StorageConfig
import me.purpurcof.modularvanish.api.storage.TransactionDatabase
import me.purpurcof.modularvanish.internal.core.utils.async
import me.purpurcof.modularvanish.internal.core.utils.launch
import java.util.*
import java.util.concurrent.CompletableFuture

object ModularVanishAPI : LifecycleVanishAPI {
    @Volatile
    private var database: Database = TransactionDatabase()

    @Volatile
    private var messagingService: MessagingService = TypedMessagingService()

    @Volatile
    private var cacheService: CacheService = MemoryCacheService()

    @Volatile
    private var featureRegistry: FeatureRegistry = DefaultFeatureRegistry()

    @Volatile
    private var visibilityPolicy: VisibilityPolicy = DefaultVisibilityPolicy

    @Volatile
    private var initialized = false

    @Volatile
    private var messagingEnabled = true

    override fun getDatabase(): Database = database

    override fun getMessagingService(): MessagingService = messagingService

    override fun getCacheService(): CacheService = cacheService

    override fun getFeatureRegistry(): FeatureRegistry = featureRegistry

    @JvmStatic
    fun database(): Database = database

    @JvmStatic
    fun messagingService(): MessagingService = messagingService

    @JvmStatic
    fun cacheService(): CacheService = cacheService

    @JvmStatic
    fun featureRegistry(): FeatureRegistry = featureRegistry

    @JvmStatic
    fun platform(): Platform = Platform.get()

    @JvmStatic
    fun isInitialized(): Boolean = initialized

    @JvmStatic
    fun useDatabase(database: Database) {
        ensureNotInitialized("replace the database")
        this.database = database
    }

    @JvmStatic
    fun useMessagingService(messagingService: MessagingService) {
        ensureNotInitialized("replace the messaging service")
        this.messagingService = messagingService
    }

    @JvmStatic
    fun useCacheService(cacheService: CacheService) {
        ensureNotInitialized("replace the cache service")
        this.cacheService = cacheService
    }

    @JvmStatic
    fun useFeatureRegistry(featureRegistry: FeatureRegistry) {
        ensureNotInitialized("replace the feature registry")
        this.featureRegistry = featureRegistry
    }

    @JvmStatic
    fun useVisibilityPolicy(visibilityPolicy: VisibilityPolicy) {
        ensureNotInitialized("replace the visibility policy")
        this.visibilityPolicy = visibilityPolicy
    }

    @JvmStatic
    fun useFeatureDiscoveryStrategy(strategy: FeatureDiscoveryStrategy) {
        RegisteredFeatureHandler.setDiscoveryStrategy(strategy)
    }

    @JvmStatic
    fun useFeatureInstantiationStrategy(strategy: FeatureInstantiationStrategy) {
        RegisteredFeatureHandler.setInstantiationStrategy(strategy)
    }

    @JvmStatic
    fun registerFeatureClass(featureClass: Class<out Feature>) {
        RegisteredFeatureHandler.registerFeatureClass(featureClass)
    }

    @JvmStatic
    fun unregisterFeatureClass(featureClass: Class<out Feature>) {
        RegisteredFeatureHandler.unregisterFeatureClass(featureClass)
    }

    @JvmStatic
    fun clearManualFeatureClasses() {
        RegisteredFeatureHandler.clearManualFeatureClasses()
    }

    @JvmStatic
    fun resetFeatureStrategies() {
        RegisteredFeatureHandler.resetStrategies()
    }

    @JvmStatic
    fun initialize() {
        initialize(true)
    }

    /**
     * Initializes the API on a background thread and completes once the database,
     * messaging transport and cache are ready. Platforms call this from their
     * enable path so a slow or unreachable database cannot stall the server thread.
     */
    @JvmStatic
    fun initializeAsync(enableMessaging: Boolean): CompletableFuture<Boolean> = CompletableFuture.supplyAsync {
        initialize(enableMessaging)
        isInitialized()
    }

    override fun initialize(enableMessaging: Boolean) {
        if (initialized) {
            shutdown()
        }

        runBlocking {
            if (database is TransactionDatabase) {
                StorageConfig.reload()
            }
            if (messagingService is TypedMessagingService) {
                MessageConfig.reload()
            }

            messagingEnabled = enableMessaging
            database.initialize().await()
            messagingService.initialize(enableMessaging).await()

            for (user in database.getVanishUsers().await().filter { user -> user.serverId == Platform.get().serverId }) {
                user.isOnline = false
                user.save().await()
                // Announcing the offline state is best effort: the other servers may still
                // be starting up, and a missing acknowledgement must not block this server.
                launch(database.dispatcher) {
                    runCatching { user.sync().await() }
                        .onFailure {
                            Platform.get().logger.warning("Could not announce ${user.username} as offline: ${it.message}")
                        }
                }
            }
            database.markUsersOffline(Platform.get().serverId).await()
            // Snapshot the caches only after the offline pass, otherwise the cache
            // keeps stale online flags from the previous session.
            cacheService.initialize(database).await()
            initialized = true
        }
    }

    override fun reloadMessaging(enableMessaging: Boolean) {
        runBlocking {
            if (messagingService is TypedMessagingService) {
                MessageConfig.reload()
            }
            messagingEnabled = enableMessaging
            messagingService.reload(enableMessaging).await()
        }
    }

    override fun shutdown() {
        runBlocking {
            val result = runCatching {
                // A hung Redis/SQL host must not keep the server shutdown blocked
                // forever, so the whole teardown is bounded.
                withTimeout(SHUTDOWN_TIMEOUT_MILLIS) {
                    messagingService.shutdown().await()
                    cacheService.clear().await()
                    database.disconnect().await()
                }
            }
            result.exceptionOrNull()?.let { error ->
                if (error is TimeoutCancellationException) {
                    Platform.get().logger.warning(
                        "ModularVanish shutdown did not finish within $SHUTDOWN_TIMEOUT_MILLIS ms; some storage connections may stay open",
                    )
                } else {
                    throw error
                }
            }
        }
        initialized = false
    }

    @JvmStatic
    fun reinitialize() {
        reinitialize(messagingEnabled)
    }

    override fun reinitialize(enableMessaging: Boolean) {
        shutdown()
        initialize(enableMessaging)
    }

    override fun getPlatform(): Platform = Platform.get()

    override fun canSee(user: VanishUser?, target: VanishUser): Boolean = visibilityPolicy.canSee(user, target)

    private fun ensureNotInitialized(action: String) {
        check(!initialized) { "Cannot $action after API initialization. Configure components before calling initialize()." }
    }

    suspend fun UUID.user(): VanishUser? = getDatabase().getVanishUser(this).await()

    @JvmStatic
    fun getVanishUserBlocking(uniqueId: UUID): VanishUser? = runBlocking { uniqueId.user() }

    @JvmStatic
    fun getVanishUserFuture(uniqueId: UUID): CompletableFuture<VanishUser?> = async(getDatabase().dispatcher) { uniqueId.user() }.asCompletableFuture()

    /**
     * Don't use this method directly, use [VanishAPI.get] instead.
     *
     * This method is only meant to be used by the API itself as a fallback api.
     *
     * @see VanishAPI.get
     */
    @JvmStatic
    fun get(): ModularVanishAPI = this

    private const val SHUTDOWN_TIMEOUT_MILLIS = 10_000L
}
