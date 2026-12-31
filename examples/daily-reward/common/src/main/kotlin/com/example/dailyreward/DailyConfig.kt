package com.example.dailyreward

import com.novaco.luxapi.commons.config.LuxConfig
import com.novaco.luxapi.commons.config.annotation.Comment
import com.novaco.luxapi.commons.config.annotation.Config
import com.novaco.luxapi.commons.config.annotation.Range

/**
 * The settings in `daily.yml`. A value outside its `@Range` is refused, and the message names the key.
 */
@Config("daily.yml")
class DailyConfig : LuxConfig() {

    @Comment("Coins for the daily reward")
    @Range(min = 0.0)
    var reward: Int = 100

    @Comment("Coins for each caught Pokemon. 0 turns it off")
    @Range(min = 0.0)
    var catchBonus: Int = 5

    @Comment("Hours between two rewards")
    @Range(min = 1.0, max = 720.0)
    var cooldownHours: Int = 24
}
