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

import me.purpurcof.modularvanish.api.APIPlatformAdapter
import me.purpurcof.modularvanish.api.Platform
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.util.logging.Logger

class RegisteredFeatureHandlerTest {

    private class DummyFeature : Feature() {
        override val id: String = "handler_dummy"
    }

    private lateinit var previousPlatform: Platform

    @BeforeEach
    fun setUp(@TempDir directory: Path) {
        previousPlatform = Platform.get()
        Platform.setPlatform(
            Platform(
                "test",
                "ModularVanishTest",
                Logger.getGlobal(),
                directory.toFile(),
                "test",
                APIPlatformAdapter(),
            ),
        )
        Features.clearFeatures()
    }

    @AfterEach
    fun tearDown() {
        Features.clearFeatures()
        RegisteredFeatureHandler.resetStrategies()
        RegisteredFeatureHandler.clearManualFeatureClasses()
        Platform.setPlatform(previousPlatform)
    }

    private val discovery = object : FeatureDiscoveryStrategy {
        override fun discover(platform: Platform): Collection<Class<out Feature>> = listOf(DummyFeature::class.java)
    }

    private fun failingStrategy(critical: Boolean) = object : FeatureInstantiationStrategy {
        override fun create(type: Class<out Feature>): Feature = throw FeatureCreationException("handler_dummy", critical, IllegalStateException("boom"))
    }

    @Test
    fun `critical feature creation failure aborts processing`() {
        RegisteredFeatureHandler.setDiscoveryStrategy(discovery)
        RegisteredFeatureHandler.setInstantiationStrategy(failingStrategy(critical = true))

        assertThrows(IllegalStateException::class.java) {
            RegisteredFeatureHandler.process()
        }
        assertTrue(Features.features().isEmpty())
    }

    @Test
    fun `non-critical feature creation failure is skipped`() {
        RegisteredFeatureHandler.setDiscoveryStrategy(discovery)
        RegisteredFeatureHandler.setInstantiationStrategy(failingStrategy(critical = false))

        RegisteredFeatureHandler.process()

        assertTrue(Features.features().isEmpty())
    }
}
