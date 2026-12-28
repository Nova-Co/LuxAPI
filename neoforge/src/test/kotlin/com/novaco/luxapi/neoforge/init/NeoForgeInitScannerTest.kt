package com.novaco.luxapi.neoforge.init

import com.novaco.luxapi.commons.init.InitializationTask
import net.neoforged.fml.ModList
import net.neoforged.neoforgespi.language.ModFileScanData
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.objectweb.asm.Type

private val ran = mutableListOf<String>()

private fun record(task: Any) {
    ran += task.javaClass.simpleName
}

class DirectTask : InitializationTask {
    override fun run() = record(this)
}

abstract class BaseTask : InitializationTask {
    override fun run() = record(this)
}

class InheritedTask : BaseTask()

abstract class MiddleTask : BaseTask()

class DeepTask : MiddleTask()

interface NamedTask : InitializationTask

class InterfaceTask : NamedTask {
    override fun run() = record(this)
}

class UnrelatedRunnable : Runnable {
    override fun run() = record(this)
}

class NeoForgeInitScannerTest {

    @BeforeEach
    fun reset() = ran.clear()

    private fun scanDataOf(vararg classes: Class<*>) = ModFileScanData().apply {
        classes.forEach { clazz ->
            getClasses() += ModFileScanData.ClassData(
                Type.getType(clazz),
                Type.getType(clazz.superclass ?: Any::class.java),
                clazz.interfaces.map(Type::getType).toSet()
            )
        }
    }

    private fun scan(vararg mods: ModFileScanData): Int {
        val modList = mock<ModList>()
        whenever(modList.allScanData).thenReturn(mods.toList())
        return mockStatic(ModList::class.java).use {
            it.`when`<ModList> { ModList.get() }.thenReturn(modList)
            NeoForgeInitScanner.scanAndRun()
        }
    }

    @Test
    fun `tasks that inherit the interface run`() {
        val count = scan(
            scanDataOf(
                DirectTask::class.java, BaseTask::class.java, InheritedTask::class.java, MiddleTask::class.java,
                DeepTask::class.java, NamedTask::class.java, InterfaceTask::class.java, UnrelatedRunnable::class.java
            )
        )

        assertEquals(listOf("DeepTask", "DirectTask", "InheritedTask", "InterfaceTask"), ran.sorted())
        assertEquals(4, count)
    }

    @Test
    fun `a base class from another mod is followed`() {
        scan(scanDataOf(InheritedTask::class.java), scanDataOf(BaseTask::class.java))

        assertEquals(listOf("InheritedTask"), ran)
    }
}
