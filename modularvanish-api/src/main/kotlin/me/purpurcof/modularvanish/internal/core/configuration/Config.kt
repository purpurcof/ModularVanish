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
package me.purpurcof.modularvanish.internal.core.configuration

import com.charleskorn.kaml.*
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.modules.EmptySerializersModule
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.overwriteWith
import me.purpurcof.modularvanish.api.Platform
import java.io.File

object Config {

    @PublishedApi
    @Volatile
    internal var serializersModule: SerializersModule = EmptySerializersModule()

    @JvmStatic
    val yaml: Yaml
        get() = Yaml(
            serializersModule,
            YamlConfiguration(
                strictMode = false,
                yamlNamingStrategy = YamlNamingStrategy.KebabCase,
                encodeDefaults = true,
                decodeEnumCaseInsensitive = true,
                polymorphismStyle = PolymorphismStyle.Property,
            ),
        )

    inline fun <reified T : Any> registerSerializer(serializer: KSerializer<T>) {
        registerSerializersModule(
            SerializersModule {
                contextual(T::class, serializer)
            },
        )
    }

    @JvmStatic
    fun registerSerializersModule(serializer: SerializersModule) {
        serializersModule = serializersModule.overwriteWith(serializer)
    }

    inline fun <reified T : Any> unregisterSerializer() {
        serializersModule = EmptySerializersModule()
    }

    inline fun <reified T> save(file: File, instance: T, yaml: Yaml = this.yaml) {
        if (!file.exists()) {
            file.parentFile.mkdirs()
            file.createNewFile()
        }
        file.writeText(yaml.encodeToString(instance))
    }

    @JvmStatic
    inline fun <reified T> fromFile(file: File): T? = fromFile(file, EmptySerializersModule())

    @JvmStatic
    inline fun <reified T> fromFile(
        file: File,
        serializers: SerializersModule,
        updateWithDefaults: Boolean = true,
    ): T? {
        if (!file.exists()) return null
        return try {
            val serializerYaml = Yaml(serializers.overwriteWith(serializersModule), yaml.configuration)
            val content = file.readText()
            val result = serializerYaml.decodeFromString<T>(content)

            warnUnknownKeys<T>(file, serializerYaml, content)

            if (updateWithDefaults) {
                save(file, result, serializerYaml)
            }

            result
        } catch (error: SerializationException) {
            val backup = runCatching {
                File(file.parentFile ?: File("."), "${file.name}.broken").also { broken ->
                    file.copyTo(broken, overwrite = true)
                }
            }.getOrNull()
            Platform.get().logger.warning(
                buildString {
                    append("Failed to read ${file.path}: ${error.message ?: error::class.simpleName}.")
                    if (backup != null) append(" A copy was saved to ${backup.path}.")
                    append(" Falling back to defaults.")
                },
            )
            null
        }
    }

    @PublishedApi
    internal inline fun <reified T> warnUnknownKeys(
        file: File,
        yaml: Yaml,
        content: String,
    ) {
        val strict = Yaml(yaml.serializersModule, yaml.configuration.copy(strictMode = true))
        val error = runCatching { strict.decodeFromString<T>(content) }.exceptionOrNull() as? UnknownPropertyException
            ?: return
        val path = error.path.toHumanReadableString()
        val location = if (path.isEmpty()) "" else " at $path"
        Platform.get().logger.warning(
            "Unknown key '${error.propertyName}'$location in ${file.path}. " +
                "Valid keys: ${error.validPropertyNames.joinToString(", ")}. " +
                "The unknown key will be dropped if the file is rewritten.",
        )
    }
}
