package com.novaco.luxapi.neoforge.init

import com.novaco.luxapi.commons.init.InitializationRunner
import com.novaco.luxapi.commons.init.InitializationTask
import net.neoforged.fml.ModList
import net.neoforged.neoforgespi.language.ModFileScanData.ClassData
import org.objectweb.asm.Type
import org.slf4j.LoggerFactory
import java.lang.reflect.Modifier

/**
 * Discovers and runs [InitializationTask]s via NeoForge's own built-in mod-file scan
 * data — the platform-native discovery backend for NeoForge, used instead of walking
 * the classpath. This sees every loaded mod's classes (including LuxAPI-consuming mods
 * shaded into their own jar), not just LuxAPI's own.
 */
object NeoForgeInitScanner {

    private val logger = LoggerFactory.getLogger("luxapi-init")
    private val TASK_TYPE: Type = Type.getType(InitializationTask::class.java)

    /**
     * Scans every loaded mod's indexed classes for concrete [InitializationTask]
     * implementors, instantiates each via its no-arg constructor, and runs them.
     * A task can also inherit the interface from a base class or another interface of any loaded mod.
     *
     * @return The number of tasks that ran without throwing.
     */
    fun scanAndRun(): Int {
        val classes = ModList.get().allScanData.flatMap { it.classes }
        val classesByType = classes.associateBy { it.clazz }
        val tasks = classes
            .filter { isTask(it, classesByType) }
            .mapNotNull { classData ->
                try {
                    val clazz = Class.forName(classData.clazz.className)
                    if (Modifier.isAbstract(clazz.modifiers)) return@mapNotNull null
                    @Suppress("UNCHECKED_CAST")
                    clazz.getDeclaredConstructor().newInstance() as InitializationTask
                } catch (e: ReflectiveOperationException) {
                    logger.error("Failed to load LuxAPI init task class ${classData.clazz.className}", e)
                    null
                }
            }

        return InitializationRunner.runAll(tasks)
    }

    private fun isTask(classData: ClassData, classesByType: Map<Type, ClassData>): Boolean {
        if (TASK_TYPE in classData.interfaces) return true
        return (classData.interfaces + classData.parent)
            .any { type -> classesByType[type]?.let { isTask(it, classesByType) } == true }
    }
}
