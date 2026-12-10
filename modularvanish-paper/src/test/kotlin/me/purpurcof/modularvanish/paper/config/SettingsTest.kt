package me.purpurcof.modularvanish.paper.config

import me.purpurcof.modularvanish.api.Platform
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SettingsTest {

    @Test
    fun `command defaults`() {
        val command = Settings.Command()

        assertEquals("vanish", command.name)
        assertEquals(listOf("v", "modularvanish", "sv"), command.aliases)
    }

    @Test
    fun `general defaults`() {
        val general = Settings.General()

        assertEquals(LanguageConfig.Language.EN_US.id, general.language)
        assertTrue(general.includePrefixInMessages)
        assertTrue(general.bstats)
        assertFalse(general.proxyMode)
        assertTrue(general.serverId.startsWith("${Platform.get().id}-"))
    }

    @Test
    fun `a generated server id is unique`() {
        assertTrue(Settings.General().serverId != Settings.General().serverId)
    }
}
