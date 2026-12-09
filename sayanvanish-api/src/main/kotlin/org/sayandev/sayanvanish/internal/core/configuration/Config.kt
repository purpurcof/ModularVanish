/*
 * This file is part of SayanVanish, licensed under the GNU General Public License v3.0.
 *
 * Copyright (c) 2026 Sayan Development and contributors
 *
 * SayanVanish is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * SayanVanish is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package org.sayandev.sayanvanish.internal.core.configuration

import com.charleskorn.kaml.*
import kotlinx.serialization.KSerializer
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.modules.EmptySerializersModule
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.overwriteWith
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
                polymorphismStyle = PolymorphismStyle.Property
            )
        )

    inline fun <reified T : Any> registerSerializer(serializer: KSerializer<T>) {
        registerSerializersModule(SerializersModule {
            contextual(T::class, serializer)
        })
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
    inline fun <reified T> fromFile(file: File): T? {
        return fromFile(file, EmptySerializersModule())
    }

    @JvmStatic
    inline fun <reified T> fromFile(
        file: File,
        serializers: SerializersModule,
        updateWithDefaults: Boolean = true
    ): T? {
        if (!file.exists()) return null
        return try {
            val serializerYaml = Yaml(serializers.overwriteWith(serializersModule), yaml.configuration)
            val result = serializerYaml.decodeFromString<T>(file.readText())

            if (updateWithDefaults) {
                save(file, result, serializerYaml)
            }

            result
        } catch (_: EmptyYamlDocumentException) {
            null
        }
    }
}
