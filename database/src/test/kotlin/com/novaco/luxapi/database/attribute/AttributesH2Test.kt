package com.novaco.luxapi.database.attribute

import com.novaco.luxapi.database.LuxDatabase
import com.novaco.luxapi.database.config.DatabaseConfig

/**
 * Runs the attribute tests on an H2 file.
 */
class AttributesH2Test : AttributesTest() {
    override fun start() = LuxDatabase.init(DatabaseConfig().apply { type = "h2" }, folder)
}
