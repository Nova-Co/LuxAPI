package com.novaco.luxapi.cobblemon.battle

/**
 * What happened to the turn logic given to [BattleManager.runTurnSafely].
 */
sealed class TurnResult {

    /**
     * The turn ran to its end.
     */
    data object Completed : TurnResult()

    /**
     * The turn threw [error], and the battle was stopped without a winner.
     */
    data class Failed(val error: RuntimeException) : TurnResult()
}
