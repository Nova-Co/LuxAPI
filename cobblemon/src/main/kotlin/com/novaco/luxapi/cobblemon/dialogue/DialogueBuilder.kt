package com.novaco.luxapi.cobblemon.dialogue

import com.cobblemon.mod.common.api.dialogue.ActiveDialogue
import com.cobblemon.mod.common.api.dialogue.ArtificialDialogueFaceProvider
import com.cobblemon.mod.common.api.dialogue.Dialogue
import com.cobblemon.mod.common.api.dialogue.DialogueGibber
import com.cobblemon.mod.common.api.dialogue.DialogueManager
import com.cobblemon.mod.common.api.dialogue.DialoguePage
import com.cobblemon.mod.common.api.dialogue.DialogueSpeaker
import com.cobblemon.mod.common.api.dialogue.DialogueText
import com.cobblemon.mod.common.api.dialogue.Dialogues
import com.cobblemon.mod.common.api.dialogue.FunctionDialogueAction
import com.cobblemon.mod.common.api.dialogue.FunctionDialogueText
import com.cobblemon.mod.common.api.dialogue.PlayerDialogueFaceProvider
import com.cobblemon.mod.common.api.dialogue.ReferenceDialogueFaceProvider
import com.cobblemon.mod.common.api.dialogue.input.ActiveInput
import com.cobblemon.mod.common.api.dialogue.input.DialogueAutoContinueInput
import com.cobblemon.mod.common.api.dialogue.input.DialogueNoInput
import com.cobblemon.mod.common.api.scheduling.ServerRealTimeTaskTracker
import com.cobblemon.mod.common.api.text.text
import com.cobblemon.mod.common.entity.npc.NPCEntity
import com.novaco.luxapi.commons.player.LuxPlayer
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import java.util.Collections
import java.util.UUID
import java.util.WeakHashMap

/**
 * A comprehensive fluent builder for constructing complex, multi-page Cobblemon dialogues.
 * Supports standard text pages, choice matrices, text inputs, auto-advancing pages, and custom speakers.
 */
class DialogueBuilder {

    private val pages = mutableListOf<DialoguePage>()
    private val speakers = mutableMapOf<String, DialogueSpeaker>()
    private var defaultBackground: ResourceLocation = Dialogue.DEFAULT_BACKGROUND
    private var initAction: ((ActiveDialogue) -> Unit)? = null
    private var escapeActionCallback: (ActiveDialogue) -> Unit = { it.close() }

    /**
     * Registers a standard text-only speaker.
     *
     * @param id A unique identifier for this speaker.
     * @param name The name to be displayed in the dialogue box.
     * @param gibber Optional typing sound effect properties.
     * @return This [DialogueBuilder] instance for chaining.
     */
    @JvmOverloads
    fun addSpeaker(id: String, name: String, gibber: DialogueGibber? = null): DialogueBuilder {
        speakers[id] = DialogueSpeaker().of(name = name.text(), gibber = gibber)
        return this
    }

    /**
     * Registers a speaker that utilizes a player's skin as their dialogue portrait.
     *
     * @param id A unique identifier for this speaker.
     * @param name The name to be displayed.
     * @param playerUuid The UUID of the player whose face will be rendered.
     * @param gibber Optional typing sound effect properties.
     * @return This [DialogueBuilder] instance for chaining.
     */
    @JvmOverloads
    fun addPlayerSpeaker(id: String, name: String, playerUuid: UUID, gibber: DialogueGibber? = null): DialogueBuilder {
        speakers[id] = DialogueSpeaker().of(
            name = name.text(),
            face = PlayerDialogueFaceProvider(playerUuid),
            gibber = gibber
        )
        return this
    }

    /**
     * Registers a speaker that utilizes an NPC's model as their dialogue portrait.
     *
     * @param id A unique identifier for this speaker.
     * @param name The name to be displayed.
     * @param npcId The entity ID of the NPC to render.
     * @param gibber Optional typing sound effect properties.
     * @return This [DialogueBuilder] instance for chaining.
     */
    @JvmOverloads
    fun addNpcSpeaker(id: String, name: String, npcId: Int, gibber: DialogueGibber? = null): DialogueBuilder {
        speakers[id] = DialogueSpeaker().of(
            name = name.text(),
            face = ReferenceDialogueFaceProvider(npcId),
            gibber = gibber
        )
        return this
    }

    /**
     * Registers a speaker that renders a Pokémon species' model as their dialogue portrait
     * (Cobblemon's "artificial" face provider — no live entity required).
     *
     * @param id A unique identifier for this speaker.
     * @param name The name to be displayed.
     * @param speciesId The species resource location (e.g. "cobblemon:bulbasaur").
     * @param aspects Optional visual aspects to apply (e.g. "shiny").
     * @param gibber Optional typing sound effect properties.
     * @return This [DialogueBuilder] instance for chaining.
     */
    @JvmOverloads
    fun addPokemonSpeaker(id: String, name: String, speciesId: String, aspects: Set<String> = emptySet(), gibber: DialogueGibber? = null): DialogueBuilder {
        speakers[id] = DialogueSpeaker().of(
            name = name.text(),
            face = ArtificialDialogueFaceProvider(
                modelType = "pokemon",
                identifier = ResourceLocation.parse(speciesId),
                aspects = aspects
            ),
            gibber = gibber
        )
        return this
    }

    /**
     * Adds a standard dialogue page where the player clicks to advance.
     *
     * @param id A unique identifier for this page.
     * @param speakerId The ID of the registered speaker for this page.
     * @param text The text content.
     * @param nextPageId The ID of the page to navigate to next. If null, closes the dialogue.
     * @param timeoutSeconds How long the player has to click, in real seconds. Null, 0 or less means no limit.
     *   The player sees no timer, and the time starts again when the page is opened again.
     * @param onEnter Optional action executed when the player clicks, just before the next page opens.
     * @param onTimeout Optional action executed when the time is up, instead of closing the dialogue.
     * @param escapeAction Optional override for what happens when the player presses ESC on this page
     *   (falls back to the dialogue-level one set via [onEscape] if null).
     * @return This [DialogueBuilder] instance for chaining.
     */
    @JvmOverloads
    fun addPage(
        id: String,
        speakerId: String? = null,
        text: String,
        nextPageId: String? = null,
        timeoutSeconds: Float? = null,
        onEnter: ((ActiveDialogue) -> Unit)? = null,
        onTimeout: ((ActiveDialogue) -> Unit)? = null,
        escapeAction: ((ActiveDialogue) -> Unit)? = null
    ): DialogueBuilder {
        return addDynamicPage(id, speakerId, { text }, nextPageId, timeoutSeconds, onEnter, onTimeout, escapeAction)
    }

    /**
     * Adds a page whose text is computed dynamically each time it's rendered, instead of a fixed string.
     *
     * @param id A unique identifier for this page.
     * @param speakerId The ID of the registered speaker for this page.
     * @param textProvider A function producing the page text from the current [ActiveDialogue] state.
     * @param nextPageId The ID of the page to navigate to next. If null, closes the dialogue.
     * @param timeoutSeconds How long the player has to click, in real seconds. Null, 0 or less means no limit.
     *   The player sees no timer, and the time starts again when the page is opened again.
     * @param onEnter Optional action executed when the player clicks, just before the next page opens.
     * @param onTimeout Optional action executed when the time is up, instead of closing the dialogue.
     * @param escapeAction Optional override for what happens when the player presses ESC on this page.
     * @return This [DialogueBuilder] instance for chaining.
     */
    @JvmOverloads
    fun addDynamicPage(
        id: String,
        speakerId: String? = null,
        textProvider: (ActiveDialogue) -> String,
        nextPageId: String? = null,
        timeoutSeconds: Float? = null,
        onEnter: ((ActiveDialogue) -> Unit)? = null,
        onTimeout: ((ActiveDialogue) -> Unit)? = null,
        escapeAction: ((ActiveDialogue) -> Unit)? = null
    ): DialogueBuilder {
        val line = FunctionDialogueText { ad -> textProvider(ad).text() }
        pages.add(
            DialoguePage(
                id = id,
                speaker = speakerId,
                lines = mutableListOf(withTimeout(line, timeoutSeconds, onTimeout)),
                input = textPageInput(nextPageId, onEnter),
                escapeAction = escapeAction?.let { cb -> FunctionDialogueAction { ad, _ -> cb(ad) } }
            )
        )
        return this
    }

    /**
     * Adds a page with a text input field, allowing players to type a response.
     *
     * @param id A unique identifier for this page.
     * @param speakerId The ID of the registered speaker for this page.
     * @param text The prompt text presented above the input field.
     * @param nextPageId The ID of the page to navigate to next.
     * @param sanitizer Transform applied to the raw captured string before [onInput] runs. Defaults
     *   to stripping everything outside `[a-zA-Z0-9_-\s]`; pass `{ it }` for the raw string.
     * @param onInput Action executed upon submission, providing the (sanitized) typed string.
     * @return This [DialogueBuilder] instance for chaining.
     */
    @JvmOverloads
    fun addInputPage(
        id: String,
        speakerId: String? = null,
        text: String,
        placeholder: String = "Type here...",
        nextPageId: String? = null,
        sanitizer: (String) -> String = ChoicePageBuilder.DEFAULT_SANITIZER,
        onInput: (ServerPlayer, ActiveDialogue, String) -> Unit
    ): DialogueBuilder {
        return addChoicePage(id, speakerId, text) {
            appendInputField(placeholder, nextPageId, sanitizer, onInput)
        }
    }

    /**
     * Adds a page that automatically advances to the next one after a set delay.
     *
     * @param id A unique identifier for this page.
     * @param speakerId The ID of the registered speaker for this page.
     * @param text The text content.
     * @param showTimer Whether to display a visual timer UI element.
     * @return This [DialogueBuilder] instance for chaining.
     */
    @JvmOverloads
    fun addAutoPage(
        id: String,
        speakerId: String? = null,
        text: String,
        showTimer: Boolean = false
    ): DialogueBuilder {
        val input = DialogueAutoContinueInput().apply {
            this.showTimer = showTimer
        }

        pages.add(DialoguePage.of(id = id, speaker = speakerId, lines = listOf(text.text()), input = input))
        return this
    }

    /**
     * Adds a page that presents multiple choices to the player.
     *
     * @param id A unique identifier for this page.
     * @param speakerId The ID of the registered speaker for this page.
     * @param text The question or prompt text.
     * @param setup A configuration lambda for [ChoicePageBuilder].
     * @return This [DialogueBuilder] instance for chaining.
     */
    @JvmOverloads
    fun addChoicePage(
        id: String,
        speakerId: String? = null,
        text: String,
        setup: ChoicePageBuilder.() -> Unit
    ): DialogueBuilder {
        val choiceBuilder = ChoicePageBuilder(id, speakerId, text)
        choiceBuilder.setup()
        pages.add(choiceBuilder.build())
        return this
    }

    /**
     * Sets a custom background texture for the dialogue UI.
     *
     * @param texturePath The resource path (e.g., "cobblemon:textures/gui/dialogue/custom.png").
     * @return This [DialogueBuilder] instance for chaining.
     */
    fun background(texturePath: String): DialogueBuilder {
        this.defaultBackground = ResourceLocation.parse(texturePath)
        return this
    }

    /** Old name of [background]. */
    @Deprecated("Renamed.", ReplaceWith("background(texturePath)"))
    fun setBackground(texturePath: String): DialogueBuilder = background(texturePath)

    /**
     * Sets an action to run once when the dialogue is first initialized, before the first page renders.
     *
     * @return This [DialogueBuilder] instance for chaining.
     */
    fun onInitialize(action: (ActiveDialogue) -> Unit): DialogueBuilder {
        this.initAction = action
        return this
    }

    /**
     * Overrides what happens when the player presses ESC, at the dialogue level. Applies to any page
     * that doesn't set its own page-level `escapeAction`. Defaults to closing the dialogue if never called.
     *
     * @return This [DialogueBuilder] instance for chaining.
     */
    fun onEscape(action: (ActiveDialogue) -> Unit): DialogueBuilder {
        this.escapeActionCallback = action
        return this
    }

    /**
     * Builds the input of a text page: a click goes to [nextPageId], or closes the dialogue if there is no such page.
     */
    private fun textPageInput(nextPageId: String?, onEnter: ((ActiveDialogue) -> Unit)?): DialogueNoInput {
        return DialogueNoInput().apply {
            action = FunctionDialogueAction { dialogue, _ ->
                onEnter?.invoke(dialogue)
                val nextPage = dialogue.dialogueReference.pages.find { it.id == nextPageId }
                if (nextPage != null) {
                    dialogue.setPage(nextPage)
                } else {
                    dialogue.close()
                }
            }
        }
    }

    /**
     * Returns [line], which also starts the time limit of its page when the page is sent to a player.
     *
     * Cobblemon ignores a timeout on [DialogueNoInput]. It reads the lines of a page every time it sends
     * the page, so the time starts there, once for each time the page is opened.
     */
    private fun withTimeout(
        line: DialogueText,
        timeoutSeconds: Float?,
        onTimeout: ((ActiveDialogue) -> Unit)?
    ): DialogueText {
        if (timeoutSeconds == null || timeoutSeconds <= 0) return line
        val timedInputs = Collections.newSetFromMap(WeakHashMap<ActiveInput, Boolean>())
        return FunctionDialogueText { dialogue ->
            val input = dialogue.activeInput
            if (timedInputs.add(input)) {
                ServerRealTimeTaskTracker.after(timeoutSeconds) {
                    if (dialogue.activeInput === input && dialogue.isActive()) {
                        if (onTimeout != null) onTimeout(dialogue) else dialogue.close()
                    }
                }
            }
            line(dialogue)
        }
    }

    private fun buildDialogue(): Dialogue {
        return Dialogue(
            pages = pages,
            background = defaultBackground,
            escapeAction = FunctionDialogueAction { ad, _ -> escapeActionCallback(ad) },
            speakers = speakers,
            initializationAction = FunctionDialogueAction { ad, _ -> initAction?.invoke(ad) }
        )
    }

    /**
     * Finalizes the dialogue construction and opens it for the player.
     *
     * @param player The target [LuxPlayer].
     * @param npc An optional [NPCEntity] context to associate with the dialogue.
     * @return The resulting [ActiveDialogue] session.
     */
    @JvmOverloads
    fun buildAndOpen(player: LuxPlayer, npc: NPCEntity? = null): ActiveDialogue {
        val serverPlayer = player.handle as ServerPlayer
        val dialogue = buildDialogue()
        return if (npc != null) {
            DialogueManager.startDialogue(serverPlayer, npc, dialogue)
        } else {
            DialogueManager.startDialogue(serverPlayer, dialogue)
        }
    }

    /**
     * Builds the dialogue and registers it into Cobblemon's own dialogue registry under [id], so it can
     * be referenced the same way a datapack-authored dialogue would be — including from
     * [com.novaco.luxapi.cobblemon.npc.NPCBuilder.dynamicDialogue].
     *
     * @param id The resource-location-style ID to register this dialogue under (e.g. "luxapi:my_dialogue").
     * @return The built [Dialogue].
     */
    fun buildAndRegister(id: String): Dialogue {
        val dialogue = buildDialogue()
        Dialogues.dialogues[ResourceLocation.parse(id)] = dialogue
        return dialogue
    }

    companion object {
        /**
         * Opens a dialogue previously registered via [buildAndRegister] (or loaded from a datapack)
         * by its resource-location ID.
         *
         * @return The resulting [ActiveDialogue], or null if no dialogue is registered under [id].
         */
        @JvmOverloads
        fun openRegistered(id: String, player: LuxPlayer, npc: NPCEntity? = null): ActiveDialogue? {
            val dialogue = Dialogues.dialogues[ResourceLocation.parse(id)] ?: return null
            val serverPlayer = player.handle as ServerPlayer
            return if (npc != null) {
                DialogueManager.startDialogue(serverPlayer, npc, dialogue)
            } else {
                DialogueManager.startDialogue(serverPlayer, dialogue)
            }
        }
    }
}
