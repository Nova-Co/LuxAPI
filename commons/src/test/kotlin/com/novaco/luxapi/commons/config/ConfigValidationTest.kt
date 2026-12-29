package com.novaco.luxapi.commons.config

import com.novaco.luxapi.commons.config.annotation.Config
import com.novaco.luxapi.commons.config.annotation.NotBlank
import com.novaco.luxapi.commons.config.annotation.Pattern
import com.novaco.luxapi.commons.config.annotation.Range
import com.novaco.luxapi.commons.config.exception.ConfigException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.spongepowered.configurate.objectmapping.ConfigSerializable
import java.io.File

@ConfigSerializable
class ShopTax {
    @Range(max = 0.5)
    var rate: Double = 0.1
}

@Config("shop.yml")
class ShopTestConfig : LuxConfig() {
    @Range(min = 1.0, max = 64.0)
    var stackLimit: Int = 16

    @NotBlank
    var title: String = "Shop"

    @Pattern("[a-z_]+")
    var currency: String = "coins"

    var tax: ShopTax = ShopTax()

    var minPrice: Int = 1
    var maxPrice: Int = 100

    override fun validate() {
        require(minPrice <= maxPrice) { "min-price $minPrice is above max-price $maxPrice" }
    }
}

@Config("misplaced.yml")
class MisplacedRuleTestConfig : LuxConfig() {
    @Range(min = 1.0)
    var name: String = "name"
}

class ConfigValidationTest {

    @TempDir
    lateinit var tempDir: File

    private val file get() = File(tempDir, "shop.yml")

    private fun load(yaml: String): ShopTestConfig {
        file.writeText(yaml)
        return ConfigService.load(ShopTestConfig::class.java, tempDir)
    }

    private fun failure(yaml: String): String {
        val message = assertThrows(ConfigException::class.java) { load(yaml) }.message!!
        assertEquals(yaml, file.readText(), "A refused file must stay as it was.")
        assertTrue(message.contains(file.path), message)
        return message
    }

    private fun assertMentions(message: String, vararg parts: String) {
        parts.forEach { assertTrue(message.contains(it), "'$it' is missing in: $message") }
    }

    @Test
    fun `values inside the rules load`() {
        val config = load("stack-limit: 64\ntitle: Market\ncurrency: gold_coins\ntax:\n  rate: 0.5\n")

        assertEquals(64, config.stackLimit)
        assertEquals("Market", config.title)
        assertEquals("gold_coins", config.currency)
        assertEquals(0.5, config.tax.rate)
    }

    @Test
    fun `a number outside the range is refused`() {
        assertMentions(failure("stack-limit: 65\n"), "stack-limit", "65", "between 1 and 64")
        assertMentions(failure("stack-limit: 0\n"), "stack-limit", "0", "between 1 and 64")
    }

    @Test
    fun `not a number is refused by a range`() {
        assertMentions(failure("tax:\n  rate: .nan\n"), "tax.rate", "NaN")
    }

    @Test
    fun `a blank text is refused`() {
        assertMentions(failure("title: '  '\n"), "title", "blank")
    }

    @Test
    fun `a text must match the whole pattern`() {
        assertMentions(failure("currency: Gold coins\n"), "currency", "Gold coins", "[a-z_]+")
    }

    @Test
    fun `a rule in a nested class names the full key`() {
        assertMentions(failure("tax:\n  rate: 0.75\n"), "tax.rate", "0.75", "at most 0.5")
    }

    @Test
    fun `every broken rule is listed`() {
        assertMentions(failure("stack-limit: 65\ntitle: ''\ntax:\n  rate: 0.75\n"), "stack-limit", "title", "tax.rate")
    }

    @Test
    fun `a value of the wrong type names the key`() {
        assertMentions(failure("stack-limit: many\n"), "stack-limit")
    }

    @Test
    fun `broken yaml names the line`() {
        assertMentions(failure("title: Market\nstack-limit: [1\n"), "line 3")
    }

    @Test
    fun `a missing key keeps its default`() {
        val config = load("title: Market\n")

        assertEquals(16, config.stackLimit)
        assertEquals("coins", config.currency)
    }

    @Test
    fun `a rule on a field it cannot check is reported`() {
        val failure = assertThrows(ConfigException::class.java) {
            ConfigService.load(MisplacedRuleTestConfig::class.java, tempDir)
        }

        assertMentions(failure.message!!, "@Range", "String")
    }

    @Test
    fun `a failed validate is reported with its message`() {
        assertMentions(failure("min-price: 200\n"), "min-price 200 is above max-price 100")
    }
}
