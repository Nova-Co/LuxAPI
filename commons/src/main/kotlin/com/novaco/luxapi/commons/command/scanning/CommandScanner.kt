package com.novaco.luxapi.commons.command.scanning

import com.novaco.luxapi.commons.command.CommandManager
import com.novaco.luxapi.commons.command.annotation.Command
import org.slf4j.LoggerFactory
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Modifier

/**
 * Classpath-scanning auto-registration for `@Command`-annotated classes, so devs
 * don't have to hand-call `manager.register(...)` per command class.
 *
 * **Scope note:** finds classes through [ClasspathScanner], which sees the jar of a
 * Bukkit/Spigot plugin. Fabric/NeoForge load mod jars through their own isolated
 * (Knot/ModLauncher) classloaders, so scanning silently finds nothing there. On those platforms, discover the command
 * classes yourself (e.g. via a small static list) and pass them to [registerAll] instead —
 * annotation classes still only need a no-arg constructor either way.
 */
object CommandScanner {

    private val logger = LoggerFactory.getLogger(CommandScanner::class.java)

    /**
     * Scans [basePackage] (and its subpackages) on the classpath for `@Command`-annotated,
     * concrete classes exposing a no-arg constructor, instantiates each, and registers it
     * with [manager]. A class that can't be created or registered is logged and skipped, so one
     * broken command does not stop the others.
     *
     * @param manager The [CommandManager] to register discovered commands into.
     * @param basePackage The root package to scan, e.g. `"com.example.myplugin.commands"`.
     * @param classLoader The classloader to search and load from, usually your plugin's own.
     * @return The number of command classes successfully registered.
     */
    fun scanAndRegister(
        manager: CommandManager,
        basePackage: String,
        classLoader: ClassLoader = CommandScanner::class.java.classLoader
    ): Int {
        var registered = 0
        for (clazz in findClasses(basePackage, classLoader)) {
            if (!clazz.isAnnotationPresent(Command::class.java)) continue
            if (clazz.isInterface || Modifier.isAbstract(clazz.modifiers)) continue

            try {
                val instance = clazz.getDeclaredConstructor().newInstance()
                manager.register(instance)
                registered++
            } catch (e: InvocationTargetException) {
                logSkipped(clazz, e.targetException)
            } catch (e: Exception) {
                logSkipped(clazz, e)
            } catch (e: LinkageError) {
                logSkipped(clazz, e)
            }
        }
        return registered
    }

    /**
     * Registers an explicit set of already-instantiated command objects.
     * The manual-fallback counterpart to [scanAndRegister] for platforms
     * (Fabric/NeoForge) where classpath scanning can't see mod jars.
     */
    fun registerAll(manager: CommandManager, instances: Collection<Any>) {
        instances.forEach { manager.register(it) }
    }

    private fun logSkipped(clazz: Class<*>, cause: Throwable) {
        logger.error("Command class '{}' could not be registered and was skipped", clazz.name, cause)
    }

    private fun findClasses(basePackage: String, classLoader: ClassLoader): List<Class<*>> {
        return ClasspathScanner.findClasses(basePackage, classLoader)
    }
}
