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

import me.purpurcof.modularvanish.api.Platform
import java.io.IOException
import java.net.URL
import java.security.CodeSource
import java.util.*
import java.util.jar.JarEntry
import java.util.jar.JarFile
import java.util.logging.Level

object RegisteredFeatureHandler {
    @Volatile
    private var discoveryStrategy: FeatureDiscoveryStrategy = DefaultFeatureDiscoveryStrategy

    @Volatile
    private var instantiationStrategy: FeatureInstantiationStrategy = DefaultFeatureInstantiationStrategy

    private val manualFeatureClasses = linkedSetOf<Class<out Feature>>()

    @JvmStatic
    fun setDiscoveryStrategy(strategy: FeatureDiscoveryStrategy) {
        discoveryStrategy = strategy
    }

    @JvmStatic
    fun setInstantiationStrategy(strategy: FeatureInstantiationStrategy) {
        instantiationStrategy = strategy
    }

    @JvmStatic
    fun resetStrategies() {
        discoveryStrategy = DefaultFeatureDiscoveryStrategy
        instantiationStrategy = DefaultFeatureInstantiationStrategy
    }

    @JvmStatic
    fun registerFeatureClass(featureClass: Class<out Feature>) {
        manualFeatureClasses.add(featureClass)
    }

    @JvmStatic
    fun unregisterFeatureClass(featureClass: Class<out Feature>) {
        manualFeatureClasses.remove(featureClass)
    }

    @JvmStatic
    fun clearManualFeatureClasses() {
        manualFeatureClasses.clear()
    }

    @JvmStatic
    fun process() {
        val annotatedClasses = linkedSetOf<Class<out Feature>>()
        annotatedClasses.addAll(discoveryStrategy.discover(Platform.get()))
        annotatedClasses.addAll(manualFeatureClasses)

        Platform.get().logger.info("Found ${annotatedClasses.size} features.")
        var criticalFailure: Exception? = null
        for (annotatedClass in annotatedClasses) {
            val failure = createNewInstance(annotatedClass)
            if (failure != null && criticalFailure == null) {
                criticalFailure = failure
            }
        }
        Platform.get().logger.info("Enabled ${Features.features().count { it.isActive() }} features.")
        criticalFailure?.let { failure ->
            throw IllegalStateException("A critical feature failed to enable; refusing to start.", failure)
        }
    }

    /**
     * Returns the failure when a critical feature could not be enabled, otherwise `null`.
     * Non-critical failures are logged and skipped so the rest of the plugin can start.
     */
    private fun createNewInstance(clazz: Class<out Feature>): Exception? {
        if (Features.features().any { it.javaClass == clazz }) return null
        var created: Feature? = null
        return try {
            val instance = instantiationStrategy.create(clazz)
            created = instance
            instance.save()
            if (!Features.addFeature(instance)) {
                runCatching { instance.disable(true) }
                Platform.get().logger.warning(
                    "Feature '${instance.id}' (${clazz.name}) was not added because another feature with the same id is already registered.",
                )
            }
            null
        } catch (e: NoClassDefFoundError) {
            created?.let { instance -> runCatching { instance.disable(true) } }
            Platform.get().logger.warning("Couldn't enable feature ${clazz.simpleName} on your server software/version.")
            null
        } catch (e: Exception) {
            val creation = e as? FeatureCreationException
            val critical = created?.critical == true || creation?.critical == true
            val id = created?.id ?: creation?.featureId
            created?.let { instance -> runCatching { instance.disable(true) } }
            val label = if (id != null) "feature '$id' (${clazz.name})" else "feature ${clazz.name}"
            Platform.get().logger.log(Level.SEVERE, "Failed to enable $label", e)
            if (critical) e else null
        }
    }

    @JvmStatic
    fun getClassesInPackage(plugin: Any, packageName: String): Collection<Class<*>> {
        val classes: MutableCollection<Class<*>> = ArrayList()
        val codeSource: CodeSource = plugin.javaClass.protectionDomain.codeSource
        val resource: URL = codeSource.location
        val relPath = packageName.replace('.', '/')
        val resPath = resource.path.replace("%20", " ")
        val jarPath = resPath.replaceFirst("[.]jar[!].*".toRegex(), ".jar").replaceFirst("file:", "")

        val jarFile: JarFile = try {
            JarFile(jarPath)
        } catch (e: IOException) {
            Platform.get().logger.severe("Tried to find plugin jar file to load features, but couldn't find it. Your server software doesn't support this behavior.")
            return emptyList()
        }

        val entries: Enumeration<JarEntry> = jarFile.entries()

        while (entries.hasMoreElements()) {
            val entry: JarEntry = entries.nextElement()
            val entryName: String = entry.name
            if (entryName.endsWith(".class") && entryName.startsWith(relPath) && entryName.length > relPath.length + 1) {
                val className = entryName.replace('/', '.').replace('\\', '.').replace(".class", "")
                try {
                    val clazz = plugin.javaClass.classLoader.loadClass(className)
                    if (clazz.isAnnotationPresent(RegisteredFeature::class.java)) {
                        @Suppress("UNCHECKED_CAST")
                        classes.add(clazz as Class<out Feature>)
                    }
                } catch (_: NoClassDefFoundError) {
                } catch (_: ClassNotFoundException) { }
            }
        }

        try {
            jarFile.close()
        } catch (e: IOException) {
            Platform.get().logger.log(Level.WARNING, "Failed to close the plugin jar after feature discovery", e)
        }

        return classes
    }
}
