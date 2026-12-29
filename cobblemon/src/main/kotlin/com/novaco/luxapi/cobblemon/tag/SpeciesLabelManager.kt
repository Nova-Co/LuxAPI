package com.novaco.luxapi.cobblemon.tag

import com.cobblemon.mod.common.api.pokemon.PokemonSpecies
import com.cobblemon.mod.common.pokemon.Species

/**
 * Finds species by label, such as `legendary`, `mythical` or `gen1`. The built-in labels are in
 * [com.cobblemon.mod.common.api.pokemon.labels.CobblemonPokemonLabels].
 *
 * To check one Pokemon, call its own `hasLabels`, which also looks at its form.
 */
object SpeciesLabelManager {

    /**
     * The labels declared on [species] (its base labels — an individual form can
     * override these, see [com.cobblemon.mod.common.pokemon.FormData.labels]).
     */
    fun labelsOf(species: Species): Set<String> = species.labels

    /**
     * Whether [species] has [label] among its base labels, ignoring case.
     */
    fun hasLabel(species: Species, label: String): Boolean =
        species.labels.any { it.equals(label, ignoreCase = true) }

    /**
     * All implemented [Species] carrying [label], via [PokemonSpecies.implemented].
     */
    fun speciesWithLabel(label: String): List<Species> =
        PokemonSpecies.implemented.filter { hasLabel(it, label) }
}

/**
 * Old name of [SpeciesLabelManager].
 */
@Deprecated("Renamed to SpeciesLabelManager.", ReplaceWith("SpeciesLabelManager", "com.novaco.luxapi.cobblemon.tag.SpeciesLabelManager"))
typealias TagManager = SpeciesLabelManager
