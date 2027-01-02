package com.novaco.luxapi.cobblemon.npc

import com.cobblemon.mod.common.CobblemonEntities
import com.cobblemon.mod.common.api.npc.NPCClass
import com.cobblemon.mod.common.api.npc.NPCClasses
import com.cobblemon.mod.common.api.npc.NPCPartyProvider
import com.cobblemon.mod.common.api.npc.NPCPresets
import com.cobblemon.mod.common.api.npc.configuration.NPCInteractConfiguration
import com.cobblemon.mod.common.api.npc.configuration.interaction.DialogueNPCInteractionConfiguration
import com.cobblemon.mod.common.api.pokemon.PokemonProperties
import com.cobblemon.mod.common.api.npc.partyproviders.SimplePartyProvider
import com.cobblemon.mod.common.entity.npc.NPCEntity
import com.novaco.luxapi.cobblemon.npc.battle.NpcBattleCallbacks
import com.novaco.luxapi.cobblemon.npc.battle.BattleResult
import com.novaco.luxapi.cobblemon.pokemon.MAX_PARTY_SIZE
import com.novaco.luxapi.cobblemon.util.LuxTags
import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.cobblemon.npc.manager.InteractionRegistry
import com.novaco.luxapi.cobblemon.npc.manager.NPCManager
import com.novaco.luxapi.cobblemon.npc.party.PartyBuilder
import com.novaco.luxapi.cobblemon.npc.tracker.NPCTracker
import com.novaco.luxapi.core.text.TextUtils
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.phys.Vec3
import java.util.UUID
import java.util.concurrent.CompletableFuture
import org.slf4j.LoggerFactory
import java.io.IOException

/**
 * A fluent builder for creating and configuring Cobblemon NPCs with a wide range of features.
 * Streamlined to handle modern Cobblemon interaction components natively.
 */
class NPCBuilder(private val spawner: LuxPlayer) {

    private val logger = LoggerFactory.getLogger(NPCBuilder::class.java)

    private var npcName: Component = Component.literal("Villager")
    private var skinUsername: String? = null
    private var customId: String? = null
    private val extraAspects: MutableSet<String> = mutableSetOf()
    private var npcClassId: String = "cobblemon:standard"
    private var npcPresetId: String? = null
    private var partyProvider: NPCPartyProvider? = null
    private var movementType: Movement = Movement.STATIONARY
    private var lookAtPlayer: Boolean = true
    private var isPersistent: Boolean = true
    private var hideNameTag: Boolean = false
    private var renderScale: Float = 1.0f
    private val trainerParty: MutableList<PokemonProperties> = mutableListOf()
    private var canChallenge: Boolean = false
    private var battleTheme: ResourceLocation? = null
    private var interactionConfiguration: NPCInteractConfiguration? = null
    private var registeredInteractionId: String? = null
    private var battleEndAction: ((ServerPlayer, NPCEntity, BattleResult) -> Unit)? = null

    /** Sets a custom ID for tracking the NPC via [NPCManager]. */
    fun id(id: String): NPCBuilder { this.customId = id; return this }

    /** Sets the display name of the NPC. It can contain color codes such as `&c` and `&#RRGGBB`. */
    fun name(name: String): NPCBuilder { this.npcName = TextUtils.format(name); return this }

    /** Sets the NPC's skin to that of a Minecraft player. */
    fun skin(username: String): NPCBuilder { this.skinUsername = username; return this }

    /** Adds one or more visual aspects to the NPC (e.g., "shiny"). */
    fun addAspects(vararg aspects: String): NPCBuilder { this.extraAspects.addAll(aspects); return this }

    /** Sets the render scale of the NPC. */
    fun scale(scale: Float): NPCBuilder { this.renderScale = scale; return this }

    /** Hides the NPC's name tag. */
    fun hideNameTag(hide: Boolean = true): NPCBuilder { this.hideNameTag = hide; return this }

    /** Makes the NPC look at nearby players. */
    fun lookAtPlayer(look: Boolean = true): NPCBuilder { this.lookAtPlayer = look; return this }

    /** Defines the NPC's movement behavior. */
    fun movement(movement: Movement): NPCBuilder { this.movementType = movement; return this }

    /** If true, the NPC will not despawn naturally. */
    fun persistent(persistent: Boolean = true): NPCBuilder { this.isPersistent = persistent; return this }

    /** Sets the base NPC class (e.g., "cobblemon:trainer"). */
    fun npcClass(classId: String): NPCBuilder { this.npcClassId = classId; return this }

    /** Applies a predefined NPC preset from data packs. */
    fun preset(presetId: String): NPCBuilder { this.npcPresetId = presetId; return this }

    /** Old name of [party]. */
    @Deprecated("Renamed.", ReplaceWith("party(provider)"))
    fun partyFromProvider(provider: NPCPartyProvider): NPCBuilder = party(provider)

    /**
     * Chains dialogue configurations mapping with Cobblemon's api/npc/configuration/interaction system.
     */
    fun dynamicDialogue(dialoguePath: String): NPCBuilder {
        val config = DialogueNPCInteractionConfiguration()
        config.dialogue = ResourceLocation.parse(dialoguePath)
        this.interactionConfiguration = config
        return this
    }

    /**
     * Sets the party of the NPC. A second call replaces the first one.
     * Without a party, or with an empty one, the NPC uses the party of its class.
     */
    fun party(setup: PartyBuilder.() -> Unit): NPCBuilder {
        val partyBuilder = PartyBuilder()
        partyBuilder.setup()
        this.partyProvider = partyBuilder.build()
        return this
    }

    /**
     * Sets the party of the NPC from a Cobblemon provider. A second call replaces the first one.
     */
    fun party(provider: NPCPartyProvider): NPCBuilder {
        this.partyProvider = provider
        return this
    }

    /**
     * Adds one Pokemon to the party. It is ignored when [party] is used too.
     */
    @Deprecated("Ignored when party is used too. List every Pokemon in one party { add(spec) } block.")
    fun addPokemon(spec: String): NPCBuilder {
        if (trainerParty.size < MAX_PARTY_SIZE) trainerParty.add(PokemonProperties.parse(spec))
        return this
    }

    /**
     * Lets players challenge the NPC to a battle.
     *
     * @param themePath The id of the battle music, such as `cobblemon:battle.pvn.default`. Null keeps the
     * music of the NPC class.
     */
    fun enableBattle(themePath: String? = null): NPCBuilder {
        this.canChallenge = true
        if (themePath != null) this.battleTheme = ResourceLocation.parse(themePath)
        return this
    }

    /**
     * Runs [action] when a player right-clicks the NPC, instead of what Cobblemon would do.
     * A second call replaces the first one.
     *
     * The action is lost when the server restarts, but the NPC stays. For an NPC that must keep it, see
     * [InteractionRegistry].
     */
    fun onInteract(action: (player: ServerPlayer, npc: NPCEntity) -> Unit): NPCBuilder {
        val uniqueId = UUID.randomUUID().toString()
        this.registeredInteractionId = uniqueId
        InteractionRegistry.register(uniqueId, action)
        return this
    }

    /**
     * Runs [action] after a battle between a player and the NPC. A second call replaces the first one.
     *
     * The action is lost when the server restarts. To set it again, call [NpcBattleCallbacks.register] with
     * the UUID of the NPC.
     */
    fun onBattleEnd(action: (ServerPlayer, NPCEntity, BattleResult) -> Unit): NPCBuilder {
        this.battleEndAction = action
        return this
    }

    /**
     * Constructs and spawns the NPC in the world in front of the spawner.
     * @return The spawned [NPCEntity], or null if spawning failed.
     */
    fun spawn(): NPCEntity? = spawn { CobblemonEntities.NPC.create(it) }

    internal fun spawn(createEntity: (net.minecraft.server.level.ServerLevel) -> NPCEntity?): NPCEntity? {
        val serverPlayer = spawner.handle as ServerPlayer
        val serverLevel = serverPlayer.serverLevel()

        val flatLookVector = Vec3.directionFromRotation(0.0f, serverPlayer.yRot)
        val spawnPos = serverPlayer.position().add(flatLookVector.scale(2.0))

        val npcEntity = createEntity(serverLevel) ?: return null

        val baseClass = NPCClasses.getByIdentifier(ResourceLocation.parse(npcClassId))
            ?: NPCClasses.getByName("standard")
            ?: NPCClasses.dummy()

        applyClass(npcEntity, baseClass)

        npcEntity.customName = npcName
        npcEntity.isCustomNameVisible = !hideNameTag
        npcEntity.hideNameTag = hideNameTag
        npcEntity.renderScale = renderScale
        npcEntity.hitboxScale = renderScale
        npcEntity.isMovable = (movementType == Movement.WANDER)

        if (isPersistent) npcEntity.setPersistenceRequired()

        if (extraAspects.isNotEmpty()) {
            npcEntity.appliedAspects.addAll(extraAspects)
            npcEntity.updateAspects()
        }

        npcEntity.setPos(spawnPos.x, spawnPos.y, spawnPos.z)
        npcEntity.yRot = serverPlayer.yRot + 180.0f
        npcEntity.yHeadRot = npcEntity.yRot

        applyParty(npcEntity)

        if (interactionConfiguration != null) npcEntity.interaction = interactionConfiguration
        if (registeredInteractionId != null) npcEntity.addTag(LuxTags.INTERACT_PREFIX + registeredInteractionId)

        val success = serverLevel.addFreshEntity(npcEntity)
        if (success) {
            if (lookAtPlayer) {
                npcEntity.addTag(LuxTags.LOOK_AT_INTERACTOR)
                NPCTracker.register(npcEntity.uuid)
            }
            customId?.let { NPCManager.registerNPC(it, npcEntity.uuid) }
            battleEndAction?.let { action -> NpcBattleCallbacks.register(npcEntity.uuid, action) }

            skinUsername?.let { username ->
                CompletableFuture.runAsync {
                    try {
                        npcEntity.loadTextureFromGameProfileName(username)
                    } catch (e: IOException) {
                        logger.warn("Failed to load skin profile for {} safely.", username)
                    } catch (e: IllegalStateException) {
                        logger.warn("Failed to load skin profile for {} safely.", username)
                    }
                }
            }
        }

        return if (success) npcEntity else null
    }

    /**
     * Applies the configured party provider to [npcEntity], populating its stored party only when
     * the provider is static so dynamic pool providers roll fresh for each challenge.
     */
    internal fun applyParty(npcEntity: NPCEntity) {
        resolveParty()?.let { provider ->
            npcEntity.npc.party = provider
            npcEntity.party = provider.takeIf { it.isStatic }?.provide(npcEntity, npcEntity.level)
        }
    }

    /**
     * Returns the party set on this builder, or null to use the party of the NPC class.
     */
    internal fun resolveParty(): NPCPartyProvider? =
        partyProvider ?: trainerParty.takeIf { it.isNotEmpty() }?.let { specs -> SimplePartyProvider().apply { pokemon.addAll(specs) } }

    /**
     * Gives the NPC its own copy of [baseClass] with the preset and battle settings of this builder.
     * Neither [baseClass] nor other NPCs of that class are changed.
     */
    internal fun applyClass(npcEntity: NPCEntity, baseClass: NPCClass) {
        val npcClassInst = baseClass.separateCopy()
        npcPresetId?.let { NPCPresets.getPreset(ResourceLocation.parse(it))?.applyTo(npcClassInst) }
        npcEntity.npc = npcClassInst

        npcEntity.battle = baseClass.battleConfiguration.separateCopy().also { it.canChallenge = canChallenge }
        if (canChallenge && battleTheme != null) npcClassInst.battleTheme = battleTheme
    }
}
