package com.novaco.luxapi.commons.command.scanning

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.net.URLClassLoader
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import javax.tools.ToolProvider

/**
 * Checks that classes are found in files that only the given class loader knows.
 */
class ClasspathScannerTest {

    @TempDir
    lateinit var folder: File

    private fun compile(): File {
        val source = File(folder, "Hidden.java").apply { writeText("package plugin.only; public class Hidden {}") }
        val output = File(folder, "my classes").apply { mkdirs() }
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null, "-d", output.path, source.path))
        return output
    }

    private fun find(file: File): List<String> =
        URLClassLoader(arrayOf(file.toURI().toURL()), javaClass.classLoader).use { loader ->
            ClasspathScanner.findClasses("plugin.only", loader).map { it.name }
        }

    @Test
    fun `finds classes in the jar of a plugin class loader`() {
        val jar = File(folder, "my plugin.jar")
        JarOutputStream(jar.outputStream()).use { out ->
            out.putNextEntry(JarEntry("plugin/only/Hidden.class"))
            out.write(File(compile(), "plugin/only/Hidden.class").readBytes())
            out.closeEntry()
        }

        assertEquals(listOf("plugin.only.Hidden"), find(jar))
    }

    @Test
    fun `finds classes in a folder of a class loader`() {
        assertEquals(listOf("plugin.only.Hidden"), find(compile()))
    }

    @Test
    fun `a class on both the class loader and the classpath is found once`() {
        val own = File(ClasspathScannerTest::class.java.protectionDomain.codeSource.location.toURI())
        val names = URLClassLoader(arrayOf(own.toURI().toURL()), javaClass.classLoader).use { loader ->
            ClasspathScanner.findClasses("com.novaco.luxapi.commons.command.scanning", loader).map { it.name }
        }

        assertEquals(1, names.count { it == ClasspathScannerTest::class.java.name })
    }
}
