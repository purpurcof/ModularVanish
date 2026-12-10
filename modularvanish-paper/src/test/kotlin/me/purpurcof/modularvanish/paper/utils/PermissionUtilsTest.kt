package me.purpurcof.modularvanish.paper.utils

import me.purpurcof.modularvanish.api.PermissionDefaults
import org.bukkit.permissions.PermissionDefault
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PermissionUtilsTest {

    @Test
    fun `maps permission defaults to bukkit defaults`() {
        with(PermissionUtils) {
            assertEquals(PermissionDefault.FALSE, PermissionDefaults.FALSE.asBukkitPermissionDefault())
            assertEquals(PermissionDefault.TRUE, PermissionDefaults.TRUE.asBukkitPermissionDefault())
            assertEquals(PermissionDefault.OP, PermissionDefaults.ADMIN.asBukkitPermissionDefault())
            assertEquals(PermissionDefault.NOT_OP, PermissionDefaults.NOT_ADMIN.asBukkitPermissionDefault())
        }
    }
}
