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

import me.purpurcof.modularvanish.api.cache.CacheService
import me.purpurcof.modularvanish.api.feature.Feature
import me.purpurcof.modularvanish.api.feature.FeatureDiscoveryStrategy
import me.purpurcof.modularvanish.api.feature.FeatureInstantiationStrategy
import me.purpurcof.modularvanish.api.feature.FeatureRegistry
import me.purpurcof.modularvanish.api.message.MessagingService
import me.purpurcof.modularvanish.api.storage.Database
import java.util.*

interface VanishAPI {
    fun getDatabase(): Database

    fun getMessagingService(): MessagingService

    fun getCacheService(): CacheService

    fun getFeatureRegistry(): FeatureRegistry

    fun getPlatform(): Platform

    fun canSee(user: VanishUser?, target: VanishUser): Boolean

    companion object {
        private var defaultInstance: VanishAPI = ModularVanishAPI

        private fun lifecycleApi(): LifecycleVanishAPI {
            return get() as? LifecycleVanishAPI
                ?: throw IllegalStateException("Current VanishAPI instance does not implement LifecycleVanishAPI.")
        }

        @JvmStatic
        fun getDefault(): ModularVanishAPI {
            return ModularVanishAPI
        }

        @JvmStatic
        fun get(): VanishAPI {
            return defaultInstance
        }

        @JvmStatic
        fun database(): Database {
            return get().getDatabase()
        }

        @JvmStatic
        fun messagingService(): MessagingService {
            return get().getMessagingService()
        }

        @JvmStatic
        fun cacheService(): CacheService {
            return get().getCacheService()
        }

        @JvmStatic
        fun featureRegistry(): FeatureRegistry {
            return get().getFeatureRegistry()
        }

        @JvmStatic
        fun platform(): Platform {
            return get().getPlatform()
        }

        @JvmStatic
        @JvmOverloads
        fun initialize(enableMessaging: Boolean = true) {
            lifecycleApi().initialize(enableMessaging)
        }

        @JvmStatic
        fun reloadMessaging(enableMessaging: Boolean) {
            lifecycleApi().reloadMessaging(enableMessaging)
        }

        @JvmStatic
        fun shutdown() {
            lifecycleApi().shutdown()
        }

        @JvmStatic
        @JvmOverloads
        fun reinitialize(enableMessaging: Boolean = true) {
            lifecycleApi().reinitialize(enableMessaging)
        }

        @JvmStatic
        fun useDatabase(database: Database) {
            ModularVanishAPI.useDatabase(database)
        }

        @JvmStatic
        fun useMessagingService(messagingService: MessagingService) {
            ModularVanishAPI.useMessagingService(messagingService)
        }

        @JvmStatic
        fun useCacheService(cacheService: CacheService) {
            ModularVanishAPI.useCacheService(cacheService)
        }

        @JvmStatic
        fun useFeatureRegistry(featureRegistry: FeatureRegistry) {
            ModularVanishAPI.useFeatureRegistry(featureRegistry)
        }

        @JvmStatic
        fun useVisibilityPolicy(visibilityPolicy: VisibilityPolicy) {
            ModularVanishAPI.useVisibilityPolicy(visibilityPolicy)
        }

        @JvmStatic
        fun useFeatureDiscoveryStrategy(strategy: FeatureDiscoveryStrategy) {
            ModularVanishAPI.useFeatureDiscoveryStrategy(strategy)
        }

        @JvmStatic
        fun useFeatureInstantiationStrategy(strategy: FeatureInstantiationStrategy) {
            ModularVanishAPI.useFeatureInstantiationStrategy(strategy)
        }

        @JvmStatic
        fun registerFeatureClass(featureClass: Class<out Feature>) {
            ModularVanishAPI.registerFeatureClass(featureClass)
        }

        @JvmStatic
        fun unregisterFeatureClass(featureClass: Class<out Feature>) {
            ModularVanishAPI.unregisterFeatureClass(featureClass)
        }

        @JvmStatic
        fun clearManualFeatureClasses() {
            ModularVanishAPI.clearManualFeatureClasses()
        }

        @JvmStatic
        fun resetFeatureStrategies() {
            ModularVanishAPI.resetFeatureStrategies()
        }

        @JvmStatic
        fun set(instance: VanishAPI, platform: Platform) {
            Platform.get().logger.info("New API instance has been initialized from ${platform.id}")
            Platform.setAndRegister(platform)
            defaultInstance = instance
            Platform.get().logger.info("Platform has been set to ${platform.id} with plugin name ${platform.pluginName}")
        }

        @JvmStatic
        suspend fun UUID.vanishUser(): VanishUser? {
            return get().getDatabase().getVanishUser(this).await()
        }
    }

}
