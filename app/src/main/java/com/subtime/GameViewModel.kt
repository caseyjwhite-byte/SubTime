package com.subtime

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Holds the live game state, runs the match clock and accrues per-player field time.
 * State is persisted to SharedPreferences so a game survives the app being closed.
 */
class GameViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(load())
    val state: StateFlow<GameState> = _state.asStateFlow()

    private var timerJob: Job? = null

    init {
        // A persisted "running" flag is misleading after a restart: pause until the user resumes.
        if (_state.value.running) _state.value = _state.value.copy(running = false)
    }

    // ---- Roster management ----

    fun addPlayer(name: String, number: Int?) {
        val cleaned = name.trim().ifEmpty { "Player ${_state.value.roster.size + 1}" }
        val player = Player(id = UUID.randomUUID().toString(), name = cleaned, number = number)
        update { it.copy(roster = it.roster + player) }
    }

    fun updatePlayer(id: String, name: String, number: Int?) = update { st ->
        st.copy(roster = st.roster.map { p ->
            if (p.id == id) p.copy(name = name.trim().ifEmpty { p.name }, number = number) else p
        })
    }

    fun removePlayer(id: String) = update { st ->
        val newAssignments = st.assignments.mapValues { (_, v) -> if (v == id) null else v }
        st.copy(
            roster = st.roster.filterNot { it.id == id },
            assignments = newAssignments,
            secondsByPlayer = st.secondsByPlayer - id
        )
    }

    // ---- Field / substitutions ----

    /** Place [playerId] in [positionId]. Whoever was there (and the player's old slot) is cleared. */
    fun assignToField(positionId: String, playerId: String?) = update { st ->
        val newAssignments = st.assignments.toMutableMap()
        if (playerId != null) {
            // Remove the incoming player from any other slot they already occupy.
            newAssignments.keys.forEach { key ->
                if (newAssignments[key] == playerId) newAssignments[key] = null
            }
        }
        newAssignments[positionId] = playerId
        st.copy(assignments = newAssignments)
    }

    fun clearPosition(positionId: String) = assignToField(positionId, null)

    /** Swap the players (or emptiness) of two field positions. */
    fun swapPositions(a: String, b: String) = update { st ->
        if (a == b) return@update st
        val newAssignments = st.assignments.toMutableMap()
        val tmp = newAssignments[a]
        newAssignments[a] = newAssignments[b]
        newAssignments[b] = tmp
        st.copy(assignments = newAssignments)
    }

    /**
     * Auto-fill empty slots with bench players, preferring those with the least field time.
     * Existing on-field players are left in place.
     */
    fun autoFill() = update { st ->
        val newAssignments = st.assignments.toMutableMap()
        val bench = st.benchPlayers.sortedBy { st.secondsFor(it.id) }.toMutableList()
        Formation.positions.forEach { pos ->
            if (newAssignments[pos.id] == null && bench.isNotEmpty()) {
                newAssignments[pos.id] = bench.removeAt(0).id
            }
        }
        st.copy(assignments = newAssignments)
    }

    // ---- Clock ----

    fun toggleClock() {
        if (_state.value.running) pauseClock() else startClock()
    }

    private fun startClock() {
        if (_state.value.running) return
        update { it.copy(running = true) }
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive && _state.value.running) {
                delay(1000)
                tick()
            }
        }
    }

    fun pauseClock() {
        timerJob?.cancel()
        timerJob = null
        if (_state.value.running) update { it.copy(running = false) }
    }

    private fun tick() = update { st ->
        val onField = st.assignments.values.filterNotNull()
        val newSeconds = st.secondsByPlayer.toMutableMap()
        onField.forEach { id -> newSeconds[id] = (newSeconds[id] ?: 0) + 1 }
        st.copy(clockSeconds = st.clockSeconds + 1, secondsByPlayer = newSeconds)
    }

    /** Advance to the next half. The match clock resets but accumulated play time is kept. */
    fun nextHalf() {
        pauseClock()
        update { it.copy(half = it.half + 1, clockSeconds = 0) }
    }

    fun setHalfLength(minutes: Int) = update { it.copy(halfLengthMin = minutes.coerceIn(1, 60)) }

    /** Clear all play time and the clock but keep the roster and current line-up. */
    fun resetGame() {
        pauseClock()
        update { it.copy(secondsByPlayer = emptyMap(), clockSeconds = 0, half = 1, running = false) }
    }

    /** Clear the field but keep the roster and accumulated time. */
    fun clearField() = update { st ->
        st.copy(assignments = Formation.positions.associate { it.id to null })
    }

    // ---- Internals ----

    private inline fun update(block: (GameState) -> GameState) {
        val next = block(_state.value)
        _state.value = next
        save(next)
    }

    private fun save(st: GameState) {
        val root = JSONObject()
        root.put("clockSeconds", st.clockSeconds)
        root.put("running", st.running)
        root.put("half", st.half)
        root.put("halfLengthMin", st.halfLengthMin)

        val rosterArr = JSONArray()
        st.roster.forEach { p ->
            rosterArr.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("number", p.number ?: JSONObject.NULL)
            })
        }
        root.put("roster", rosterArr)

        val assignObj = JSONObject()
        st.assignments.forEach { (pos, pid) -> assignObj.put(pos, pid ?: JSONObject.NULL) }
        root.put("assignments", assignObj)

        val secObj = JSONObject()
        st.secondsByPlayer.forEach { (id, s) -> secObj.put(id, s) }
        root.put("seconds", secObj)

        prefs.edit().putString(KEY_STATE, root.toString()).apply()
    }

    private fun load(): GameState {
        val raw = prefs.getString(KEY_STATE, null) ?: return GameState()
        return try {
            val root = JSONObject(raw)

            val roster = mutableListOf<Player>()
            val rosterArr = root.optJSONArray("roster") ?: JSONArray()
            for (i in 0 until rosterArr.length()) {
                val o = rosterArr.getJSONObject(i)
                val number = if (o.isNull("number")) null else o.getInt("number")
                roster.add(Player(o.getString("id"), o.getString("name"), number))
            }

            val assignments = Formation.positions.associate { it.id to null as String? }.toMutableMap()
            root.optJSONObject("assignments")?.let { obj ->
                obj.keys().forEach { key ->
                    if (assignments.containsKey(key)) {
                        assignments[key] = if (obj.isNull(key)) null else obj.getString(key)
                    }
                }
            }

            val seconds = mutableMapOf<String, Int>()
            root.optJSONObject("seconds")?.let { obj ->
                obj.keys().forEach { key -> seconds[key] = obj.getInt(key) }
            }

            GameState(
                roster = roster,
                assignments = assignments,
                secondsByPlayer = seconds,
                clockSeconds = root.optInt("clockSeconds", 0),
                running = root.optBoolean("running", false),
                half = root.optInt("half", 1),
                halfLengthMin = root.optInt("halfLengthMin", 30)
            )
        } catch (e: Exception) {
            GameState()
        }
    }

    companion object {
        private const val PREFS = "subtime_prefs"
        private const val KEY_STATE = "game_state"
    }
}

/** Format seconds as m:ss. */
fun formatTime(totalSeconds: Int): String {
    val m = totalSeconds / 60
    val s = totalSeconds % 60
    return "%d:%02d".format(m, s)
}
