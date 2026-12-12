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
package me.purpurcof.modularvanish.paper.command.argument

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

class FeatureValueCodecTest {

    private enum class Sample {
        ALPHA,
        BETA,
    }

    @Test
    fun `parses primitive values`() {
        assertEquals(42, parse(Int::class.java, "42"))
        assertEquals(42L, parse(Long::class.java, "42"))
        assertEquals(1.5f, parse(Float::class.java, "1.5") as Float)
        assertEquals(2.5, parse(Double::class.java, "2.5") as Double)
        assertEquals(true, parse(Boolean::class.java, "true"))
        assertEquals(false, parse(Boolean::class.java, "false"))
        assertEquals("hello world", parse(String::class.java, "hello world"))
    }

    @Test
    fun `parses boxed primitive classes`() {
        assertEquals(7, parse(Integer::class.java, "7"))
        assertEquals(7L, parse(java.lang.Long::class.java, "7"))
        assertEquals(0.5f, parse(java.lang.Float::class.java, "0.5") as Float)
        assertEquals(0.5, parse(java.lang.Double::class.java, "0.5") as Double)
        assertEquals(true, parse(java.lang.Boolean::class.java, "true"))
    }

    @Test
    fun `parses enums case insensitively`() {
        assertEquals(Sample.ALPHA, parse(Sample::class.java, "ALPHA"))
        assertEquals(Sample.BETA, parse(Sample::class.java, "beta"))
    }

    @Test
    fun `rejects invalid values with the expected type hint`() {
        assertEquals("integer", failure { parse(Int::class.java, "abc") })
        assertEquals("long", failure { parse(Long::class.java, "abc") })
        assertEquals("float", failure { parse(Float::class.java, "abc") })
        assertEquals("double", failure { parse(Double::class.java, "abc") })
        assertEquals("true, false", failure { parse(Boolean::class.java, "yes") })
        assertEquals("ALPHA, BETA", failure { parse(Sample::class.java, "gamma") })
        assertEquals("UUID", failure { parse(UUID::class.java, "not-a-uuid") })
    }

    @Test
    fun `suggests values for every supported type`() {
        assertEquals(listOf("true", "false"), FeatureValueCodec.suggestions(Boolean::class.java))
        assertEquals(listOf("0", "1", "5", "10", "50", "100"), FeatureValueCodec.suggestions(Int::class.java))
        assertEquals(listOf("0", "1", "5", "10", "50", "100"), FeatureValueCodec.suggestions(Long::class.java))
        assertEquals(listOf("0.0", "0.5", "1.0", "5.0", "10.0"), FeatureValueCodec.suggestions(Float::class.java))
        assertEquals(listOf("0.0", "0.5", "1.0", "5.0", "10.0"), FeatureValueCodec.suggestions(Double::class.java))
        assertEquals(listOf("alpha", "beta"), FeatureValueCodec.suggestions(Sample::class.java))
        assertEquals(listOf("\"value\""), FeatureValueCodec.suggestions(String::class.java))
        assertEquals(listOf("value"), FeatureValueCodec.suggestions(UUID::class.java))
        assertTrue(FeatureValueCodec.suggestions(Integer::class.java).isNotEmpty())
    }

    private fun parse(type: Class<*>, raw: String): Any = FeatureValueCodec.parse(type, raw) { expected -> throw IllegalArgumentException(expected) }

    private fun failure(block: () -> Unit): String? = assertThrows(IllegalArgumentException::class.java) { block() }.message
}
