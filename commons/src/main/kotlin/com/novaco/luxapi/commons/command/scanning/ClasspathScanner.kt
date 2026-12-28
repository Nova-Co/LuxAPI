package com.novaco.luxapi.commons.command.scanning

import org.slf4j.LoggerFactory
import java.io.File
import java.net.URLClassLoader
import java.util.jar.JarFile

/**
 * Finds classes by package in directories and jars.
 *
 * Looks at the files of the given class loader when it is a [URLClassLoader], as Bukkit plugin
 * class loaders are, and at `java.class.path`. It does not see Fabric and NeoForge mod jars.
 */
object ClasspathScanner {

    private val logger = LoggerFactory.getLogger(ClasspathScanner::class.java)

    /**
     * Finds every class under [basePackage] and its subpackages, loading each via [classLoader].
     * Damaged jars and classes that fail to load are logged and skipped.
     *
     * @param basePackage The package to search, e.g. `"com.example.myplugin.commands"`.
     * @param classLoader The class loader to search and to load with, usually your plugin's own.
     */
    fun findClasses(basePackage: String, classLoader: ClassLoader): List<Class<*>> {
        val path = basePackage.replace('.', '/')
        val ownFiles = (classLoader as? URLClassLoader)?.urLs.orEmpty()
            .filter { it.protocol == "file" }
            .map { File(it.toURI()) }
        val classpathFiles = System.getProperty("java.class.path", "")
            .split(File.pathSeparatorChar)
            .filter { it.isNotBlank() }
            .map { File(it) }

        val classNames = linkedSetOf<String>()

        for (file in (ownFiles + classpathFiles).distinct()) {
            when {
                file.isDirectory -> {
                    val root = File(file, path)
                    if (root.isDirectory) {
                        root.walkTopDown()
                            .filter { it.isFile && it.name.endsWith(".class") }
                            .forEach { classFile ->
                                val relative = classFile.relativeTo(file).path
                                    .removeSuffix(".class")
                                    .replace(File.separatorChar, '.')
                                classNames.add(relative)
                            }
                    }
                }
                file.isFile && file.name.endsWith(".jar") -> {
                    try {
                        JarFile(file).use { jar ->
                            jar.entries().asSequence()
                                .filter { !it.isDirectory && it.name.startsWith("$path/") && it.name.endsWith(".class") }
                                .forEach { entryFile ->
                                    val className = entryFile.name.removeSuffix(".class").replace('/', '.')
                                    classNames.add(className)
                                }
                        }
                    } catch (e: Exception) {
                        logger.warn("Jar '{}' could not be read and was skipped", file.path, e)
                    }
                }
            }
        }

        return classNames.mapNotNull { className ->
            try {
                Class.forName(className, false, classLoader)
            } catch (e: Exception) {
                skipClass(className, e)
            } catch (e: LinkageError) {
                skipClass(className, e)
            }
        }
    }

    private fun skipClass(className: String, cause: Throwable): Class<*>? {
        logger.warn("Class '{}' could not be loaded and was skipped", className, cause)
        return null
    }
}
