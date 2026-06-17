package com.subtime

/** A player on the roster. [id] is stable; [number] is the jersey number (nullable). */
data class Player(
    val id: String,
    val name: String,
    val number: Int?
)

/** Roles in a 9v9 formation, used for grouping and colour-coding. */
enum class Role(val label: String) {
    GOALKEEPER("Goalkeeper"),
    DEFENDER("Defense"),
    MIDFIELDER("Midfield"),
    FORWARD("Forward")
}

/**
 * A position slot on the pitch. [x] and [y] are fractions (0..1) used to lay the slot
 * out on the field graphic, where y=0 is the attacking end and y=1 is our own goal.
 */
data class Position(
    val id: String,
    val label: String,
    val role: Role,
    val x: Float,
    val y: Float
)

/**
 * The 9v9 "goalkeeper + 3-3-2" formation: 1 keeper, 3 defenders, 3 midfielders,
 * 2 forwards. Order matters for the bench / suggestion logic.
 */
object Formation {
    val positions: List<Position> = listOf(
        Position("GK", "GK", Role.GOALKEEPER, 0.50f, 0.90f),
        Position("LB", "LB", Role.DEFENDER, 0.20f, 0.70f),
        Position("CB", "CB", Role.DEFENDER, 0.50f, 0.72f),
        Position("RB", "RB", Role.DEFENDER, 0.80f, 0.70f),
        Position("LM", "LM", Role.MIDFIELDER, 0.20f, 0.45f),
        Position("CM", "CM", Role.MIDFIELDER, 0.50f, 0.47f),
        Position("RM", "RM", Role.MIDFIELDER, 0.80f, 0.45f),
        Position("LF", "LF", Role.FORWARD, 0.35f, 0.20f),
        Position("RF", "RF", Role.FORWARD, 0.65f, 0.20f),
    )

    const val FIELD_SIZE = 9

    fun byId(id: String): Position? = positions.firstOrNull { it.id == id }
}

/**
 * Full game state. Immutable; the ViewModel swaps in copies. [secondsByPlayer] holds the
 * cumulative seconds each player has spent on the field for the whole game.
 * [assignments] maps a position id to the player id currently filling it (or null).
 */
data class GameState(
    val roster: List<Player> = emptyList(),
    val assignments: Map<String, String?> = Formation.positions.associate { it.id to null },
    val secondsByPlayer: Map<String, Int> = emptyMap(),
    val clockSeconds: Int = 0,
    val running: Boolean = false,
    val half: Int = 1,
    val halfLengthMin: Int = 30
) {
    /** Players not currently assigned to any field position. */
    val benchPlayers: List<Player>
        get() {
            val onField = assignments.values.filterNotNull().toSet()
            return roster.filter { it.id !in onField }
        }

    fun playerAt(positionId: String): Player? {
        val pid = assignments[positionId] ?: return null
        return roster.firstOrNull { it.id == pid }
    }

    fun secondsFor(playerId: String): Int = secondsByPlayer[playerId] ?: 0

    fun isOnField(playerId: String): Boolean = playerId in assignments.values
}
