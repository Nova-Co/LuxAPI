package com.novaco.luxapi.commons.command

import com.novaco.luxapi.commons.command.annotation.SubCommand
import com.novaco.luxapi.commons.command.sender.CommandSender
import org.slf4j.LoggerFactory
import java.lang.reflect.Method
import java.lang.reflect.Modifier

/**
 * The sub-commands of one command, arranged by the words that lead to them.
 *
 * @param command The command object.
 * @param groups Objects whose class has [SubCommand], each adding its sub-commands under its own name.
 */
internal class CommandTree(command: Any, groups: List<Any>) {

    /**
     * One word of a sub-command path. Several methods on the same path are told apart by how many
     * arguments they take.
     */
    class Node {
        val children = LinkedHashMap<String, Node>()
        val endpoints = mutableListOf<CommandEndpoint>()

        /**
         * Lists this node's methods and all methods below it that [sender] may run.
         */
        fun allowed(sender: CommandSender): List<CommandEndpoint> =
            endpoints.filter { it.isAllowed(sender) } +
                children.values.distinct().flatMap { it.allowed(sender) }
    }

    /**
     * Where typed words lead.
     *
     * @property node The last sub-command reached.
     * @property rest The words after it.
     */
    class Match(val node: Node, val rest: List<String>)

    private val root = Node()
    private val aliases = mutableListOf<Alias>()

    /** Every method that can be run. */
    val endpoints: List<CommandEndpoint>

    /** Every method with a sub-command name, by its full path. Aliases have their own entries. */
    val methods: Map<String, Method>

    init {
        addSubCommands(command, root, emptyList(), emptyList())
        groups.forEach { addGroup(it) }
        if (root.endpoints.isEmpty()) addUnmarkedMainMethods(command)
        endpoints = collect(root)
        require(endpoints.isNotEmpty()) {
            "No valid main execute method or sub-command found in ${command.javaClass.simpleName}."
        }
        aliases.forEach { alias ->
            val existing = alias.parent.children.putIfAbsent(alias.word, alias.node)
            if (existing != null && existing !== alias.node) {
                logger.warn("Alias '{}' of {} is already used by another sub-command.", alias.word, command.javaClass.simpleName)
            }
        }
        sortOverloads(root)
        methods = linkedMapOf<String, Method>().also { listMethods(root, "", it) }
    }

    /**
     * Follows [words] as far as sub-commands exist for them.
     */
    fun match(words: List<String>): Match {
        var node = root
        var depth = 0
        while (depth < words.size) {
            node = node.children[words[depth].lowercase()] ?: break
            depth++
        }
        return Match(node, words.drop(depth))
    }

    private fun addGroup(group: Any) {
        val info = group.javaClass.getAnnotation(SubCommand::class.java)
            ?: throw IllegalArgumentException("Group ${group.javaClass.simpleName} is missing the @SubCommand annotation.")
        val path = words(info.name)
        addSubCommands(group, node(root, path, info.aliases), path, listOf(info.permission))
    }

    private fun addSubCommands(target: Any, parent: Node, parentPath: List<String>, permissions: List<String>) {
        target.javaClass.declaredMethods.sortedBy { it.toGenericString() }.forEach { method ->
            val info = method.getAnnotation(SubCommand::class.java) ?: return@forEach
            if (!takesSender(method)) {
                logger.error("Sub-command method {} was skipped: its first parameter must be a CommandSender or LuxPlayer.", method)
                return@forEach
            }
            val path = words(info.name)
            node(parent, path, info.aliases).endpoints += CommandEndpoint(
                target, method, parentPath + path,
                (permissions + info.permission).filter { it.isNotEmpty() },
                info.description
            )
        }
    }

    private fun node(start: Node, path: List<String>, names: Array<String>): Node {
        if (path.isEmpty()) return start
        val parent = path.dropLast(1).fold(start) { node, word -> node.children.getOrPut(word) { Node() } }
        val node = parent.children.getOrPut(path.last()) { Node() }
        names.forEach { aliases += Alias(parent, it.lowercase(), node) }
        return node
    }

    private fun addUnmarkedMainMethods(command: Any) {
        val found = command.javaClass.declaredMethods
            .filter { Modifier.isPublic(it.modifiers) && !it.isSynthetic && takesSender(it) }
            .filterNot { it.isAnnotationPresent(SubCommand::class.java) }
        val names = found.map { it.name }.distinct()
        if (names.size > 1) {
            logger.warn(
                "Command class {} has several public methods that players can run without a sub-command: {}. " +
                    "Mark the main one with @SubCommand(\"\") to close the others.",
                command.javaClass.simpleName, names.sorted()
            )
        }
        found.forEach { root.endpoints += CommandEndpoint(command, it, emptyList(), emptyList(), "") }
    }

    private fun takesSender(method: Method): Boolean =
        method.parameterCount > 0 && CommandSender::class.java.isAssignableFrom(method.parameterTypes[0])

    private fun words(name: String): List<String> = name.lowercase().split(" ").filter { it.isNotEmpty() }

    private fun collect(node: Node): List<CommandEndpoint> =
        (node.endpoints + node.children.values.flatMap { collect(it) }).distinct()

    private fun listMethods(node: Node, path: String, into: MutableMap<String, Method>) {
        node.children.forEach { (word, child) ->
            val childPath = if (path.isEmpty()) word else "$path $word"
            child.endpoints.firstOrNull()?.let { into[childPath] = it.method }
            listMethods(child, childPath, into)
        }
    }

    private fun sortOverloads(node: Node) {
        node.endpoints.sortWith(compareByDescending<CommandEndpoint> { it.parameterCount }.thenBy { it.method.toGenericString() })
        node.endpoints.zipWithNext { first, second ->
            if (first.path.isNotEmpty() && first.parameterCount == second.parameterCount) {
                logger.warn("Sub-command '{}' has two methods with the same number of arguments; only {} runs.", first.path.joinToString(" "), first.method)
            }
        }
        node.children.values.distinct().forEach { sortOverloads(it) }
    }

    private class Alias(val parent: Node, val word: String, val node: Node)

    private companion object {
        val logger = LoggerFactory.getLogger(CommandTree::class.java)
    }
}
