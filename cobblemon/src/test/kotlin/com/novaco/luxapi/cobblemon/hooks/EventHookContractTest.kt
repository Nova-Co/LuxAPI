package com.novaco.luxapi.cobblemon.hooks

import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.reactive.ObservableSubscription
import com.novaco.luxapi.cobblemon.LuxCobblemon
import com.novaco.luxapi.cobblemon.battle.BattleInterceptor
import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import org.junit.jupiter.api.Assertions.assertAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.function.Executable
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.lang.reflect.Modifier

/**
 * Checks the rules that every event hook of this module follows, also for hooks added later.
 */
class EventHookContractTest {

    companion object {
        private const val KNOWN_HOOKS = 31
        private val hookName = Regex("on[A-Z].*")
        private val notEventHooks = setOf(BattleInterceptor::class.java.name to "onHealthThreshold")
        private lateinit var hooks: Map<Pair<Class<*>, String>, List<Method>>

        @JvmStatic
        @BeforeAll
        fun findHooks() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
            val root = File(LuxCobblemon::class.java.protectionDomain.codeSource.location.toURI())
            hooks = root.walk()
                .filter { it.extension == "class" }
                .map { it.relativeTo(root).invariantSeparatorsPath.removeSuffix(".class").replace('/', '.') }
                .map { Class.forName(it, false, LuxCobblemon::class.java.classLoader) }
                .filter { type -> type.declaredFields.any { it.name == "INSTANCE" && Modifier.isStatic(it.modifiers) } }
                .flatMap { it.declaredMethods.asSequence() }
                .filter { Modifier.isPublic(it.modifiers) && !it.isSynthetic && hookName.matches(it.name) }
                .filter { isFunction(it.parameterTypes.lastOrNull()) }
                .filter { it.declaringClass.name to it.name !in notEventHooks }
                .groupBy { it.declaringClass to it.name }
        }

        private fun isFunction(type: Class<*>?): Boolean =
            type != null && type.name.startsWith("kotlin.jvm.functions.Function")
    }

    private fun checkEach(check: (label: String, methods: List<Method>) -> Unit) {
        assertAll(hooks.map { (hook, methods) -> Executable { check("${hook.first.simpleName}.${hook.second}", methods) } })
    }

    private fun brokenListener(type: Class<*>): Any {
        val one: (Any?) -> Unit = { throw IllegalStateException("broken") }
        val three: (Any?, Any?, Any?) -> Unit = { _, _, _ -> throw IllegalStateException("broken") }
        return if (type == Function3::class.java) three else one
    }

    @Test
    fun `the scan finds the event hooks`() {
        assertTrue(hooks.size >= KNOWN_HOOKS, "found only ${hooks.size}: ${hooks.keys}")
    }

    @Test
    fun `every event hook returns a subscription`() = checkEach { label, methods ->
        methods.forEach { assertEquals(ObservableSubscription::class.java, it.returnType, label) }
    }

    @Test
    fun `every event hook takes a priority and works without one`() = checkEach { label, methods ->
        val listener = methods.first().parameterTypes.last()
        assertEquals(
            setOf(listOf(Priority::class.java, listener), listOf(listener)),
            methods.map { it.parameterTypes.toList() }.toSet(),
            label
        )
    }

    @Test
    fun `every event hook isolates its listener`() = checkEach { label, methods ->
        val method = methods.singleOrNull { it.parameterCount == 2 } ?: error("$label takes no priority")
        val instance = method.declaringClass.getField("INSTANCE").get(null)
        val listener = brokenListener(method.parameterTypes.last())
        @Suppress("UNCHECKED_CAST")
        val subscription = try {
            method.invoke(instance, Priority.NORMAL, listener) as ObservableSubscription<Any>
        } catch (e: InvocationTargetException) {
            throw AssertionError("$label could not be called", e.cause)
        }
        try {
            assertDoesNotThrow(label) { subscription.handle(Any()) }
        } finally {
            subscription.unsubscribe()
        }
    }
}
