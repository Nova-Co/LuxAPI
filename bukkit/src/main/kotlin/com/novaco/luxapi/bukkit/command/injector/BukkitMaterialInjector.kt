package com.novaco.luxapi.bukkit.command.injector

import com.novaco.luxapi.commons.command.injector.CompletingInjector
import com.novaco.luxapi.commons.command.sender.CommandSender
import org.bukkit.Material

/**
 * Platform-specific argument injector for Bukkit's native [Material] enum.
 * Resolves a material name argument (case-insensitive, legacy names supported)
 * into the matching [Material] constant.
 */
class BukkitMaterialInjector : CompletingInjector<Material> {

    override val convertedClass: Class<Material> = Material::class.java

    override fun instantiate(sender: CommandSender, args: Array<String>, index: Int): Material =
        findNamed(
            sender, args, index, "material",
            missing = "§cError: Please specify a material.",
            notFound = "§cError: Unknown material '{material}'.",
            find = Material::matchMaterial
        )

    override fun getSuggestions(sender: CommandSender, args: Array<String>, index: Int): List<String> =
        suggestNames(Material.entries.map { it.name }, args, index)
}
