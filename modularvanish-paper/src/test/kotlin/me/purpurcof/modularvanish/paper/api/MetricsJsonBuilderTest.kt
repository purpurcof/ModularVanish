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
package me.purpurcof.modularvanish.paper.api

import com.google.gson.JsonParser
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.function.BiConsumer

class MetricsJsonBuilderTest {

    @Test
    fun `escapes json strings`() {
        val json = Metrics.JsonObjectBuilder()
            .appendField("quote", "a\"b")
            .appendField("backslash", "a\\b")
            .appendField("newline", "a\nb")
            .build()

        val parsed = JsonParser.parseString(json.toString()).asJsonObject
        assertEquals("a\"b", parsed.get("quote").asString)
        assertEquals("a\\b", parsed.get("backslash").asString)
        assertEquals("a\nb", parsed.get("newline").asString)
    }

    @Test
    fun `appends primitive and array fields`() {
        val json = Metrics.JsonObjectBuilder()
            .appendField("int", 7)
            .appendField("names", arrayOf("a", "b"))
            .appendField("numbers", intArrayOf(1, 2))
            .build()

        val parsed = JsonParser.parseString(json.toString()).asJsonObject
        assertEquals(7, parsed.get("int").asInt)
        assertEquals(listOf("a", "b"), parsed.getAsJsonArray("names").map { it.asString })
        assertEquals(listOf(1, 2), parsed.getAsJsonArray("numbers").map { it.asInt })
    }

    @Test
    fun `appends nested objects`() {
        val nested = Metrics.JsonObjectBuilder().appendField("value", "x").build()
        val json = Metrics.JsonObjectBuilder().appendField("nested", nested).build()

        val parsed = JsonParser.parseString(json.toString()).asJsonObject
        assertEquals("x", parsed.getAsJsonObject("nested").get("value").asString)
    }

    @Test
    fun `appends null fields`() {
        val json = Metrics.JsonObjectBuilder().appendNull("missing").build()

        val parsed = JsonParser.parseString(json.toString()).asJsonObject
        assertTrue(parsed.get("missing").isJsonNull)
    }

    @Test
    fun `cannot build twice`() {
        val builder = Metrics.JsonObjectBuilder()
        builder.build()

        assertThrows(IllegalStateException::class.java) { builder.build() }
    }

    @Test
    fun `keeps chart data`() {
        val pie = request(Metrics.SimplePie("pie") { "value" })
        val single = request(Metrics.SingleLineChart("single") { 3 })

        assertEquals("pie", pie?.get("chartId")?.asString)
        assertEquals("value", pie?.getAsJsonObject("data")?.get("value")?.asString)
        assertEquals(3, single?.getAsJsonObject("data")?.get("value")?.asInt)
    }

    @Test
    fun `skips empty charts`() {
        assertNull(request(Metrics.SimplePie("pie") { "" }))
        assertNull(request(Metrics.SingleLineChart("single") { 0 }))
        assertNull(request(Metrics.AdvancedPie("advanced") { emptyMap() }))
    }

    private fun request(chart: Metrics.CustomChart): com.google.gson.JsonObject? = chart.getRequestJsonObject(BiConsumer { _, _ -> }, false)
        ?.let { JsonParser.parseString(it.toString()).asJsonObject }
}
