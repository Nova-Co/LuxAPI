package com.novaco.luxapi.core.command

import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.suggestion.Suggestions
import com.mojang.brigadier.suggestion.SuggestionsBuilder
import com.novaco.luxapi.commons.command.AbstractCommandManager
import com.novaco.luxapi.commons.command.CommandProcessor
import com.novaco.luxapi.commons.command.sender.CommandSender
import com.novaco.luxapi.commons.command.tab.TabUtils
import com.novaco.luxapi.commons.player.LuxPlayer
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.server.level.ServerPlayer
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Registers annotated commands with Minecraft's own command dispatcher. Senders only see the
 * commands they may use.
 *
 * Commands can be registered at any time: they are kept and added again whenever the server creates
 * a new dispatcher, e.g. after a data pack reload.
 */
abstract class BrigadierCommandManager : AbstractCommandManager() {

    private val processors = CopyOnWriteArrayList<CommandProcessor>()

    @Volatile
    private var dispatcher: CommandDispatcher<CommandSourceStack>? = null

    /**
     * Wraps a Minecraft player in the platform's [LuxPlayer].
     *
     * @param player The player who typed the command.
     */
    protected abstract fun wrapPlayer(player: ServerPlayer): LuxPlayer

    /**
     * Sets the dispatcher of the running server and adds every registered command to it.
     *
     * @param dispatcher The server's command dispatcher.
     */
    fun setDispatcher(dispatcher: CommandDispatcher<CommandSourceStack>) {
        this.dispatcher = dispatcher
        processors.forEach { addTo(dispatcher, it) }
    }

    /**
     * Adds a command to the current dispatcher and keeps it for later ones.
     *
     * @param processor The command to add.
     */
    override fun registerToPlatform(processor: CommandProcessor) {
        processors.add(processor)
        dispatcher?.let { addTo(it, processor) }
    }

    private fun addTo(dispatcher: CommandDispatcher<CommandSourceStack>, processor: CommandProcessor) {
        val info = processor.commandInfo
        (listOf(info.name) + info.aliases).map { it.lowercase() }.distinct().forEach {
            dispatcher.register(node(it, processor))
        }
    }

    private fun node(name: String, processor: CommandProcessor): LiteralArgumentBuilder<CommandSourceStack> {
        return Commands.literal(name)
            .requires { processor.canUse(createSender(it)) }
            .executes { execute(it.source, processor, "") }
            .then(
                Commands.argument(ARGUMENTS, StringArgumentType.greedyString())
                    .suggests { context, builder -> suggest(context.source, processor, builder) }
                    .executes { execute(it.source, processor, StringArgumentType.getString(it, ARGUMENTS)) }
            )
    }

    private fun execute(source: CommandSourceStack, processor: CommandProcessor, typed: String): Int {
        processor.process(createSender(source), typed.split(" ").filter { it.isNotEmpty() }.toTypedArray())
        return 1
    }

    /**
     * Suggests texts for the last word only, so the words before it stay as typed.
     */
    private fun suggest(
        source: CommandSourceStack,
        processor: CommandProcessor,
        builder: SuggestionsBuilder
    ): CompletableFuture<Suggestions> {
        val typed = builder.remaining.split(" ")
        val words = (typed.dropLast(1).filter { it.isNotEmpty() } + typed.last()).toTypedArray()
        val lastWord = builder.createOffset(builder.input.length - words.last().length)

        TabUtils.filter(processor.getSuggestions(createSender(source), words), words).forEach { lastWord.suggest(it) }
        return lastWord.buildFuture()
    }

    private fun createSender(source: CommandSourceStack): CommandSender =
        if (source.isPlayer) wrapPlayer(source.playerOrException) else MinecraftCommandSender(source)

    private companion object {
        const val ARGUMENTS = "args"
    }
}
