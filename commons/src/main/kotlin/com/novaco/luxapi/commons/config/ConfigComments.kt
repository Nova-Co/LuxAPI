package com.novaco.luxapi.commons.config

import com.novaco.luxapi.commons.config.annotation.Comment
import org.spongepowered.configurate.util.NamingSchemes
import java.io.File

/**
 * Writes the field-level `@Comment`s of a config class into its saved YAML file.
 */
internal object ConfigComments {

    /**
     * Field-level `@Comment`s keyed by the same [NamingSchemes.LOWER_CASE_DASHED] name
     * Configurate's object mapper serializes that field under. Only [instance]'s own declared
     * fields — a nested config type's fields were never covered by `@Comment` either.
     */
    fun of(instance: Any): Map<String, String> {
        return instance::class.java.declaredFields.mapNotNull { field ->
            field.getAnnotation(Comment::class.java)?.let { annotation ->
                NamingSchemes.LOWER_CASE_DASHED.coerce(field.name) to annotation.value
            }
        }.toMap()
    }

    /**
     * Configurate 4.1.2's YAML writer has no per-node comment emission — only the single
     * document-level header, which [ConfigService.save] already uses via [org.spongepowered.configurate.ConfigurationOptions.header]
     * for the class-level `@Comment`. A field-level `@Comment` has nothing built-in to attach
     * to, so it's written by patching the file Configurate already saved: a `# ...` line
     * inserted directly above the matching top-level `key:` line. Deliberately top-level only
     * — see [of].
     */
    fun insert(file: File, fieldComments: Map<String, String>) {
        val topLevelKey = Regex("""^([\w-]+):.*$""")
        val output = StringBuilder()

        file.readLines().forEach { line ->
            val key = topLevelKey.find(line)?.groupValues?.get(1)
            if (key != null) {
                fieldComments[key]?.lines()?.forEach { commentLine -> output.append("# ").append(commentLine).append('\n') }
            }
            output.append(line).append('\n')
        }

        file.writeText(output.toString())
    }
}
