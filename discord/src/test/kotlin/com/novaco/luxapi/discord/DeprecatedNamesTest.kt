package com.novaco.luxapi.discord

import com.novaco.luxapi.discord.permission.RoleUtils
import com.novaco.luxapi.discord.permission.UtilRole
import com.novaco.luxapi.discord.user.UserUtils
import com.novaco.luxapi.discord.user.UtilUser
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

/**
 * Checks that the old names, which leave in 2.0, still work.
 */
@Suppress("DEPRECATION")
class DeprecatedNamesTest {

    @Test
    fun `test the old object names are the new objects`() {
        assertSame(RoleUtils, UtilRole)
        assertSame(UserUtils, UtilUser)
    }
}
