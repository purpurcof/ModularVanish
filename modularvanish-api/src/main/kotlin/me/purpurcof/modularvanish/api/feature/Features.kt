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
package me.purpurcof.modularvanish.api.feature

import me.purpurcof.modularvanish.api.User
import me.purpurcof.modularvanish.api.VanishAPI
import java.util.UUID

object Features {
    private fun registry(): FeatureRegistry = VanishAPI.get().getFeatureRegistry()

    @JvmStatic
    inline fun <reified T : Feature> getFeature(): T = getFeature(T::class.java)

    @JvmStatic
    fun <T : Feature> getFeature(type: Class<T>): T = findFeature(type)
        ?: throw IllegalArgumentException("Feature `${type.simpleName}` is not registered.")

    /**
     * Returns the first registered feature of the given type, or `null` when it is not registered.
     *
     * Prefer this over [getFeature] in code that can run while features are still being registered,
     * for example during startup or a reload.
     */
    @JvmStatic
    inline fun <reified T : Feature> findFeature(): T? = findFeature(T::class.java)

    @JvmStatic
    fun <T : Feature> findFeature(type: Class<T>): T? = registry().findByType(type)

    @JvmStatic
    fun getFeatureById(id: String): Feature? = registry().findById(id)

    @JvmStatic
    fun addFeature(feature: Feature): Boolean = registry().add(feature)

    @JvmStatic
    fun removeFeature(feature: Feature): Boolean = registry().remove(feature)

    @JvmStatic
    fun removeFeature(id: String): Boolean = registry().remove(id)

    @JvmStatic
    fun clearFeatures() {
        registry().clear()
    }

    @JvmStatic
    fun features(): List<Feature> = registry().all()

    @JvmStatic
    fun userFeatures(user: User): List<Feature> = features().filter { registry().isEnabledForUser(user, it) }

    @JvmStatic
    fun isFeatureEnabled(user: User, feature: Feature): Boolean = registry().isEnabledForUser(user, feature)

    @JvmStatic
    fun setFeatureEnabled(user: User, feature: Feature, enabled: Boolean) {
        registry().setEnabledForUser(user, feature, enabled)
    }

    @JvmStatic
    fun resetUserFeatureState(uniqueId: UUID) {
        registry().resetUser(uniqueId)
    }

    @JvmStatic
    fun resetUserFeatureState(user: User) {
        resetUserFeatureState(user.uniqueId)
    }

    @JvmStatic
    fun resetAllUserFeatureStates() {
        registry().resetUsers()
    }
}
