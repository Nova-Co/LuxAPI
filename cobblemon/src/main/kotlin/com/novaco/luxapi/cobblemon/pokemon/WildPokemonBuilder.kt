package com.novaco.luxapi.cobblemon.pokemon

import com.cobblemon.mod.common.CobblemonEntities
import com.cobblemon.mod.common.api.pokemon.PokemonProperties
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies
import com.cobblemon.mod.common.api.pokemon.stats.Stat
import com.cobblemon.mod.common.api.pokemon.stats.Stats
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.pokemon.EVs
import com.cobblemon.mod.common.pokemon.IVs
import com.cobblemon.mod.common.pokemon.Pokemon
import com.novaco.luxapi.cobblemon.boss.BossHpSynchronizer
import com.novaco.luxapi.cobblemon.boss.event.BossSpawnEvent
import com.novaco.luxapi.cobblemon.boss.event.BossHooks
import com.novaco.luxapi.cobblemon.boss.phase.BossPhase
import com.novaco.luxapi.cobblemon.boss.phase.BossPhaseManager
import com.novaco.luxapi.cobblemon.listener.UncatchableManager
import com.novaco.luxapi.cobblemon.listener.WildPokemonRules
import com.novaco.luxapi.cobblemon.manager.PokemonSpawner
import com.novaco.luxapi.cobblemon.util.LuxTags
import com.novaco.luxapi.core.bossbar.BossBarManager
import com.novaco.luxapi.core.bossbar.buildBossBar
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.BossEvent
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.phys.Vec3
import net.minecraft.world.scores.Team

/**
 * A powerful builder for creating and spawning customized Wild Pokémon.
 * Highly useful for generating Boss Pokémon, Quest Targets, or Event Spawns
 * with precise control over stats, appearance, and entity tags.
 */
class WildPokemonBuilder(private val speciesName: String) {

    private var level: Int = 50
    private var shiny: Boolean? = null
    private var customName: String? = null
    private val tags = mutableListOf<String>()

    private var immovable: Boolean = false
    private var invulnerable: Boolean = false
    private var bossBarName: String? = null

    private var glowing: Boolean = false
    private var persistent: Boolean = true
    private var knockbackResistant: Boolean = false

    private var bossId: String? = null
    private var uncatchable: Boolean = false
    private var customScale: Float = 1.0f
    private var customMaxHealth: Double? = null

    private var customLootId: String? = null
    private var interactTrigger: String? = null
    private var disableExp: Boolean = false
    private var hostile: Boolean = false
    private var requirePermission: String? = null

    private val customIvs = mutableMapOf<Stat, Int>()
    private val customEvs = mutableMapOf<Stat, Int>()

    private val phases = mutableListOf<BossPhase>()

    /**
     * Sets the level of the spawned Pokémon.
     */
    fun setLevel(level: Int) = apply { this.level = level }

    /**
     * Forces the Pokémon to be shiny (or explicitly not shiny).
     */
    fun setShiny(isShiny: Boolean = true) = apply { this.shiny = isShiny }

    /**
     * Gives the Pokémon a custom display name (e.g., "§c§lThe Volcano Lord").
     */
    fun setCustomName(name: String) = apply { this.customName = name }

    /**
     * Sets specific Individual Values (IVs) using named arguments.
     * Unspecified values will remain untouched. Values are safely capped between 0 and 31.
     */
    fun setIVs(
        hp: Int? = null,
        atk: Int? = null,
        def: Int? = null,
        spatk: Int? = null,
        spdef: Int? = null,
        speed: Int? = null
    ) = apply {
        customIvs.putCapped(IVs.MAX_VALUE, hp, atk, def, spatk, spdef, speed)
    }

    /**
     * Sets specific Effort Values (EVs) using named arguments.
     * Unspecified values will remain untouched. Values are safely capped between 0 and 252.
     */
    fun setEVs(
        hp: Int? = null,
        atk: Int? = null,
        def: Int? = null,
        spatk: Int? = null,
        spdef: Int? = null,
        speed: Int? = null
    ) = apply {
        customEvs.putCapped(EVs.MAX_STAT_VALUE, hp, atk, def, spatk, spdef, speed)
    }

    /**
     * Sets all IVs to their absolute maximum (31).
     */
    fun setFlawless() = apply {
        Stats.PERMANENT.forEach { customIvs[it] = IVs.MAX_VALUE }
    }

    /**
     * Randomizes all IVs within a specific range. Perfect for unpredictable encounters.
     */
    fun randomizeIVs(min: Int = 0, max: Int = IVs.MAX_VALUE) = apply {
        Stats.PERMANENT.forEach { customIvs[it] = (min..max).random() }
    }

    /**
     * Adds a specific Minecraft Entity Tag.
     * Highly recommended for tracking Boss deaths or applying custom drops.
     * The tags `lux_is_boss` and `lux_is_world_boss` make the Pokémon a boss.
     */
    fun addTag(tag: String) = apply { this.tags.add(tag) }

    /**
     * Prevents the Pokémon from moving.
     * Note: We set movement speed to 0 instead of using NoAI, so the boss
     * can still animate, look at players, and use attacks like a "Turret".
     */
    fun setImmovable(value: Boolean = true) = apply { this.immovable = value }

    /**
     * Makes the Pokémon completely immune to standard damage (hits, arrows, etc.).
     */
    fun setInvulnerable(value: Boolean = true) = apply { this.invulnerable = value }

    /**
     * Makes the Pokémon a boss and shows a boss bar with this name to players within 50 blocks.
     */
    fun setBossBar(name: String) = apply { this.bossBarName = name }

    /** Adds a glowing outline effect to the Pokémon. */
    fun setGlowing(value: Boolean = true) = apply { this.glowing = value }

    /** Prevents the Pokémon from naturally despawning when players leave the area. */
    fun setPersistent(value: Boolean = true) = apply { this.persistent = value }

    /** Makes the Pokémon immune to knockback effects. */
    fun setKnockbackResistant(value: Boolean = true) = apply { this.knockbackResistant = value }

    /**
     * Assigns a unique ID to this boss for tracking (e.g., Scoreboards, Damage tracking).
     */
    fun setBossId(id: String) = apply { this.bossId = id }

    /**
     * Marks this Pokémon as uncatchable (requires an Event Listener to enforce).
     */
    fun setUncatchable(value: Boolean = true) = apply { this.uncatchable = value }

    /**
     * Modifies the physical size of the Pokémon (e.g., 2.0f for double size).
     */
    fun setScale(scale: Float) = apply { this.customScale = scale }

    /**
     * Overrides the Minecraft entity's maximum health for overworld boss fights.
     */
    fun setCustomMaxHealth(hp: Double) = apply { this.customMaxHealth = hp }

    /** Only adds the tag `lux_loot:<lootId>`. */
    @Deprecated("LuxAPI does not act on this option. Give loot from BossHooks.onBossDefeated or DropInterceptor.", ReplaceWith("addTag(\"lux_loot:\$lootId\")"))
    fun setCustomLoot(lootId: String) = apply { this.customLootId = lootId }

    /** Only adds the tag `lux_trigger:<trigger>`. */
    @Deprecated("LuxAPI does not act on this option. Add a tag and read it in your own listener.", ReplaceWith("addTag(\"lux_trigger:\$trigger\")"))
    fun setInteractTrigger(trigger: String) = apply { this.interactTrigger = trigger }

    /**
     * Stops this Pokémon from dropping experience orbs when it dies in the world.
     * Experience that Pokémon earn in battle does not change.
     */
    fun setDisableExp(value: Boolean = true) = apply { this.disableExp = value }

    /** Only adds the tag `lux_hostile`. */
    @Deprecated("LuxAPI does not act on this option. Add your own AI with CustomAIBuilder.", ReplaceWith("addTag(\"lux_hostile\")"))
    fun setHostile(value: Boolean = true) = apply { this.hostile = value }

    /**
     * Lets only players with this permission node battle or catch the Pokémon.
     * It does not stop them from hitting it in the world.
     *
     * LuxAPI sends no message to a player it refuses. On NeoForge, announce the node with
     * `LuxPermissions.declare` when your mod starts, otherwise only operators have it.
     */
    fun setPermission(permission: String) = apply { this.requirePermission = permission }

    /**
     * Adds a phase transition that triggers when the boss health drops to the specified ratio.
     */
    fun addPhase(threshold: Float, action: (PokemonEntity) -> Unit) = apply {
        this.phases.add(BossPhase(threshold, action))
    }

    /**
     * Finalizes the configuration and spawns the Pokémon into the world.
     *
     * @param serverLevel The world/dimension to spawn the Pokémon in.
     * @param spawnPos The exact XYZ coordinates for the spawn.
     * @return The spawned [PokemonEntity], or null if the species is invalid or the world refused the spawn.
     */
    fun spawn(serverLevel: ServerLevel, spawnPos: Vec3): PokemonEntity? {
        // Resolve Species
        val species = PokemonSpecies.getByName(speciesName.lowercase()) ?: return null
        // Create Base Pokemon Data
        val pokemon = species.create(level)

        shiny?.let { pokemon.shiny = it }

        applyStats(pokemon)

        // Create the Physical Entity
        val pokemonEntity = CobblemonEntities.POKEMON.create(serverLevel) ?: return null
        pokemonEntity.pokemon = pokemon
        pokemonEntity.setPos(spawnPos.x, spawnPos.y, spawnPos.z)

        return configureAndAdd(serverLevel, pokemonEntity)
    }

    /**
     * Writes the configured IVs and EVs to [pokemon].
     */
    internal fun applyStats(pokemon: Pokemon) {
        customIvs.forEach { (stat, value) -> pokemon.setIV(stat, value) }
        customEvs.forEach { (stat, value) -> pokemon.setEV(stat, value) }
    }

    /**
     * Applies this configuration to [pokemonEntity] and adds it to [serverLevel].
     * Returns null, without starting a boss, if the world refused it.
     * Only a boss fires [BossSpawnEvent].
     */
    internal fun configureAndAdd(serverLevel: ServerLevel, pokemonEntity: PokemonEntity): PokemonEntity? {
        applyBasics(pokemonEntity)
        applyMovementLimits(serverLevel, pokemonEntity)
        applyBossTraits(pokemonEntity)
        applyRuleTags(pokemonEntity)

        if (!PokemonSpawner.addToWorld(serverLevel, pokemonEntity)) return null

        startBoss(pokemonEntity)
        return pokemonEntity
    }

    /**
     * Applies the name, the custom tags and the simple entity flags.
     */
    private fun applyBasics(pokemonEntity: PokemonEntity) {
        customName?.let {
            pokemonEntity.customName = Component.literal(it)
            pokemonEntity.isCustomNameVisible = true
        }
        tags.forEach { pokemonEntity.addTag(it) }
        if (invulnerable) pokemonEntity.isInvulnerable = true
        if (glowing) pokemonEntity.setGlowingTag(true)
        if (persistent) pokemonEntity.setPersistenceRequired()
    }

    /**
     * Stops the entity from walking, being pushed or being knocked back, as configured.
     */
    private fun applyMovementLimits(serverLevel: ServerLevel, pokemonEntity: PokemonEntity) {
        if (immovable) {
            pokemonEntity.getAttribute(Attributes.MOVEMENT_SPEED)?.baseValue = 0.0

            val scoreboard = serverLevel.scoreboard
            val team = scoreboard.getPlayerTeam(IMMOVABLE_TEAM)
                ?: scoreboard.addPlayerTeam(IMMOVABLE_TEAM).also { it.collisionRule = Team.CollisionRule.NEVER }
            scoreboard.addPlayerToTeam(pokemonEntity.stringUUID, team)
        }

        if (knockbackResistant || immovable) {
            pokemonEntity.getAttribute(Attributes.KNOCKBACK_RESISTANCE)?.baseValue = 1.0
        }
    }

    /**
     * Applies the boss tags, the size, the capture block and the maximum health.
     */
    private fun applyBossTraits(pokemonEntity: PokemonEntity) {
        val pokemon = pokemonEntity.pokemon

        if (bossBarName != null) pokemonEntity.addTag(LuxTags.BOSS)

        if (customScale != 1.0f) {
            pokemon.scaleModifier = customScale
            pokemonEntity.refreshDimensions()
        }

        bossId?.let { pokemonEntity.addTag(LuxTags.BOSS_ID_PREFIX + it) }

        if (uncatchable) {
            pokemonEntity.addTag(LuxTags.UNCATCHABLE)
            PokemonProperties.parse("uncatchable=true").apply(pokemon)
            UncatchableManager.register()
        }

        customMaxHealth?.let {
            pokemonEntity.getAttribute(Attributes.MAX_HEALTH)?.baseValue = it
            pokemonEntity.health = it.toFloat()
        }
    }

    /**
     * Adds the tags that [WildPokemonRules] or the consumer's own listeners read.
     */
    private fun applyRuleTags(pokemonEntity: PokemonEntity) {
        customLootId?.let { pokemonEntity.addTag("lux_loot:$it") }
        interactTrigger?.let { pokemonEntity.addTag("lux_trigger:$it") }
        if (disableExp) {
            pokemonEntity.addTag(WildPokemonRules.NO_EXPERIENCE_TAG)
            pokemonEntity.skipDropExperience()
        }
        if (hostile) pokemonEntity.addTag("lux_hostile")
        requirePermission?.let { pokemonEntity.addTag(WildPokemonRules.PERMISSION_TAG_PREFIX + it) }
    }

    /**
     * Starts the boss bar and the phases of a spawned entity, then fires [BossSpawnEvent] if it is a boss.
     */
    private fun startBoss(pokemonEntity: PokemonEntity) {
        bossBarName?.let { name ->
            val bossBar = buildBossBar(name) {
                color(BossEvent.BossBarColor.RED)
                overlay(BossEvent.BossBarOverlay.NOTCHED_10)
                darkenScreen(true)
                playBossMusic(true)
            }
            BossBarManager.register(pokemonEntity, bossBar, radius = 50.0)
            BossHpSynchronizer.bindToBossBar(pokemonEntity)
        }

        if (phases.isNotEmpty()) {
            BossPhaseManager.registerPhases(pokemonEntity.uuid, phases)
        }

        if (bossBarName != null || tags.any { it in LuxTags.BOSS_TAGS }) {
            BossHooks.triggerSpawn(BossSpawnEvent(pokemonEntity))
        }
    }

    /**
     * Stores each given value, capped between 0 and [max]. A null value leaves its stat unchanged.
     */
    private fun MutableMap<Stat, Int>.putCapped(
        max: Int,
        hp: Int?,
        atk: Int?,
        def: Int?,
        spatk: Int?,
        spdef: Int?,
        speed: Int?
    ) {
        listOf(
            Stats.HP to hp,
            Stats.ATTACK to atk,
            Stats.DEFENCE to def,
            Stats.SPECIAL_ATTACK to spatk,
            Stats.SPECIAL_DEFENCE to spdef,
            Stats.SPEED to speed
        ).forEach { (stat, value) -> if (value != null) this[stat] = value.coerceIn(0, max) }
    }

    private companion object {
        const val IMMOVABLE_TEAM = "lux_immovable"
    }
}
