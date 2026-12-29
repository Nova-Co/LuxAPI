package com.novaco.luxapi.database

import com.novaco.luxapi.database.attribute.AttributeManager
import com.novaco.luxapi.database.attribute.PersistentAttributes
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

/**
 * Checks that the old names, which leave in 2.0, still work.
 */
@Suppress("DEPRECATION")
class DeprecatedNamesTest {

    @Test
    fun `test the old object name is the new object`() {
        assertSame(PersistentAttributes, AttributeManager)
    }
}
