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
import com.novaco.luxapi.core.text.TextUtils
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.ai.attributes.AttributeModifier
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
    fun level(level: Int) = apply { this.level = level }

    /** Old name of [level]. */
    @Deprecated("Renamed.", ReplaceWith("level(level)"))
    fun setLevel(level: Int) = level(level)

    /**
     * Forces the Pokémon to be shiny (or explicitly not shiny).
     */
    fun shiny(isShiny: Boolean = true) = apply { this.shiny = isShiny }

    /** Old name of [shiny]. */
    @Deprecated("Renamed.", ReplaceWith("shiny(isShiny)"))
    fun setShiny(isShiny: Boolean = true) = shiny(isShiny)

    /**
     * Gives the Pokémon a custom display name. It can contain color codes (e.g., "&c&lThe Volcano Lord" or "&#ff8800Lord").
     */
    fun customName(name: String) = apply { this.customName = name }

    /** Old name of [customName]. */
    @Deprecated("Renamed.", ReplaceWith("customName(name)"))
    fun setCustomName(name: String) = customName(name)

    /**
     * Sets specific Individual Values (IVs) using named arguments.
     * Unspecified values will remain untouched. Values are safely capped between 0 and 31.
     */
    fun ivs(
        hp: Int? = null,
        atk: Int? = null,
        def: Int? = null,
        spatk: Int? = null,
        spdef: Int? = null,
        speed: Int? = null
    ) = apply {
        customIvs.putCapped(IVs.MAX_VALUE, hp, atk, def, spatk, spdef, speed)
    }

    /** Old name of [ivs]. */
    @Deprecated("Renamed.", ReplaceWith("ivs(hp, atk, def, spatk, spdef, speed)"))
    fun setIVs(
        hp: Int? = null,
        atk: Int? = null,
        def: Int? = null,
        spatk: Int? = null,
        spdef: Int? = null,
        speed: Int? = null
    ) = ivs(hp, atk, def, spatk, spdef, speed)

    /**
     * Sets specific Effort Values (EVs) using named arguments.
     * Unspecified values will remain untouched. Values are safely capped between 0 and 252.
     */
    fun evs(
        hp: Int? = null,
        atk: Int? = null,
        def: Int? = null,
        spatk: Int? = null,
        spdef: Int? = null,
        speed: Int? = null
    ) = apply {
        customEvs.putCapped(EVs.MAX_STAT_VALUE, hp, atk, def, spatk, spdef, speed)
    }

    /** Old name of [evs]. */
    @Deprecated("Renamed.", ReplaceWith("evs(hp, atk, def, spatk, spdef, speed)"))
    fun setEVs(
        hp: Int? = null,
        atk: Int? = null,
        def: Int? = null,
        spatk: Int? = null,
        spdef: Int? = null,
        speed: Int? = null
    ) = evs(hp, atk, def, spatk, spdef, speed)

    /**
     * Sets all IVs to their absolute maximum (31).
     */
    fun flawless() = apply {
        Stats.PERMANENT.forEach { customIvs[it] = IVs.MAX_VALUE }
    }

    /** Old name of [flawless]. */
    @Deprecated("Renamed.", ReplaceWith("flawless()"))
    fun setFlawless() = flawless()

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
    fun immovable(value: Boolean = true) = apply { this.immovable = value }

    /** Old name of [immovable]. */
    @Deprecated("Renamed.", ReplaceWith("immovable(value)"))
    fun setImmovable(value: Boolean = true) = immovable(value)

    /**
     * Makes the Pokémon completely immune to standard damage (hits, arrows, etc.).
     */
    fun invulnerable(value: Boolean = true) = apply { this.invulnerable = value }

    /** Old name of [invulnerable]. */
    @Deprecated("Renamed.", ReplaceWith("invulnerable(value)"))
    fun setInvulnerable(value: Boolean = true) = invulnerable(value)

    /**
     * Makes the Pokémon a boss and shows a boss bar with this name to players within 50 blocks.
     * The name can contain color codes such as `&c` and `&#RRGGBB`.
     */
    fun bossBar(name: String) = apply { this.bossBarName = name }

    /** Old name of [bossBar]. */
    @Deprecated("Renamed.", ReplaceWith("bossBar(name)"))
    fun setBossBar(name: String) = bossBar(name)

    /** Adds a glowing outline effect to the Pokémon. */
    fun glowing(value: Boolean = true) = apply { this.glowing = value }

    /** Old name of [glowing]. */
    @Deprecated("Renamed.", ReplaceWith("glowing(value)"))
    fun setGlowing(value: Boolean = true) = glowing(value)

    /** Prevents the Pokémon from naturally despawning when players leave the area. */
    fun persistent(value: Boolean = true) = apply { this.persistent = value }

    /** Old name of [persistent]. */
    @Deprecated("Renamed.", ReplaceWith("persistent(value)"))
    fun setPersistent(value: Boolean = true) = persistent(value)

    /** Makes the Pokémon immune to knockback effects. */
    fun knockbackResistant(value: Boolean = true) = apply { this.knockbackResistant = value }

    /** Old name of [knockbackResistant]. */
    @Deprecated("Renamed.", ReplaceWith("knockbackResistant(value)"))
    fun setKnockbackResistant(value: Boolean = true) = knockbackResistant(value)

    /**
     * Assigns a unique ID to this boss for tracking (e.g., Scoreboards, Damage tracking).
     */
    fun bossId(id: String) = apply { this.bossId = id }

    /** Old name of [bossId]. */
    @Deprecated("Renamed.", ReplaceWith("bossId(id)"))
    fun setBossId(id: String) = bossId(id)

    /**
     * Marks this Pokémon as uncatchable (requires an Event Listener to enforce).
     */
    fun uncatchable(value: Boolean = true) = apply { this.uncatchable = value }

    /** Old name of [uncatchable]. */
    @Deprecated("Renamed.", ReplaceWith("uncatchable(value)"))
    fun setUncatchable(value: Boolean = true) = uncatchable(value)

    /**
     * Modifies the physical size of the Pokémon (e.g., 2.0f for double size).
     */
    fun scale(scale: Float) = apply { this.customScale = scale }

    /** Old name of [scale]. */
    @Deprecated("Renamed.", ReplaceWith("scale(scale)"))
    fun setScale(scale: Float) = scale(scale)

    /**
     * Sets the maximum health the Pokémon has in the world, so that it takes more or fewer hits outside battle.
     * Minecraft keeps it between 1 and 1024. The health it has in battle does not change; use [level], [ivs] or
     * [evs] for that. It is saved with the Pokémon, and shifts a little if its level changes after the spawn.
     */
    fun customMaxHealth(hp: Double) = apply { this.customMaxHealth = hp }

    /** Old name of [customMaxHealth]. */
    @Deprecated("Renamed.", ReplaceWith("customMaxHealth(hp)"))
    fun setCustomMaxHealth(hp: Double) = customMaxHealth(hp)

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
    fun disableExp(value: Boolean = true) = apply { this.disableExp = value }

    /** Old name of [disableExp]. */
    @Deprecated("Renamed.", ReplaceWith("disableExp(value)"))
    fun setDisableExp(value: Boolean = true) = disableExp(value)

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
    fun permission(permission: String) = apply { this.requirePermission = permission }

    /** Old name of [permission]. */
    @Deprecated("Renamed.", ReplaceWith("permission(permission)"))
    fun setPermission(permission: String) = permission(permission)

    /**
     * Adds a phase transition that triggers when the boss health drops to the specified ratio.
     * Damage in battles and outside them both count. Phases are not saved, so they are gone after a restart.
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
            pokemonEntity.customName = TextUtils.format(it)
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

        bossBarName?.let {
            pokemonEntity.addTag(LuxTags.BOSS)
            pokemonEntity.addTag(LuxTags.BOSS_BAR_PREFIX + it)
        }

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

        customMaxHealth?.let { applyMaxHealth(pokemonEntity, it) }
    }

    /**
     * Sets the maximum health with a saved modifier, because Cobblemon writes its own base value again on the
     * first tick, on a level change and when the entity is loaded.
     */
    private fun applyMaxHealth(pokemonEntity: PokemonEntity, hp: Double) {
        val attribute = pokemonEntity.getAttribute(Attributes.MAX_HEALTH) ?: return
        val difference = hp - attribute.baseValue
        attribute.addOrReplacePermanentModifier(
            AttributeModifier(MAX_HEALTH_MODIFIER, difference, AttributeModifier.Operation.ADD_VALUE)
        )
        pokemonEntity.health = pokemonEntity.maxHealth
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
        val isBoss = bossBarName != null || tags.any { it in LuxTags.BOSS_TAGS }

        bossBarName?.let { BossHpSynchronizer.showBossBar(pokemonEntity, it) }
        if (phases.isNotEmpty()) BossPhaseManager.registerPhases(pokemonEntity.uuid, phases.map { it.copy() })
        if (isBoss || phases.isNotEmpty()) BossHpSynchronizer.bindToBossBar(pokemonEntity)

        if (isBoss) {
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
        val MAX_HEALTH_MODIFIER: ResourceLocation = ResourceLocation.fromNamespaceAndPath("luxapi", "custom_max_health")
    }
}
