package com.subtime.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subtime.Formation
import com.subtime.GameState
import com.subtime.GameViewModel
import com.subtime.Player
import com.subtime.Position
import com.subtime.Role
import com.subtime.formatTime

private fun roleColor(role: Role): Color = when (role) {
    Role.GOALKEEPER -> Color(0xFFFFA000)
    Role.DEFENDER -> Color(0xFF1976D2)
    Role.MIDFIELDER -> Color(0xFF388E3C)
    Role.FORWARD -> Color(0xFFD32F2F)
}

@Composable
fun GameScreen(state: GameState, vm: GameViewModel) {
    // Substitution selection is UI-local; swaps go through the ViewModel.
    var selectedField by remember { mutableStateOf<String?>(null) }
    var selectedBench by remember { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var showHalfDialog by remember { mutableStateOf(false) }

    fun clearSelection() {
        selectedField = null
        selectedBench = null
    }

    Column(Modifier.fillMaxSize()) {
        // ---- Clock & controls ----
        ClockBar(
            state = state,
            onToggle = { vm.toggleClock() },
            onNextHalf = { vm.nextHalf(); clearSelection() },
            menuOpen = menuOpen,
            onMenuOpen = { menuOpen = true },
            onMenuClose = { menuOpen = false },
            onAutoFill = { vm.autoFill(); menuOpen = false },
            onClearField = { vm.clearField(); clearSelection(); menuOpen = false },
            onResetGame = { vm.resetGame(); menuOpen = false },
            onSetHalfLength = { showHalfDialog = true; menuOpen = false }
        )

        // ---- Instruction / action row ----
        SubActionRow(
            state = state,
            selectedField = selectedField,
            selectedBench = selectedBench,
            onSuggest = {
                val swap = suggestSwap(state)
                if (swap != null) {
                    vm.assignToField(swap.first, swap.second)
                }
                clearSelection()
            }
        )

        // ---- Pitch ----
        Pitch(
            state = state,
            selectedField = selectedField,
            selectedBench = selectedBench,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            onTapPosition = { posId ->
                when {
                    selectedField == posId -> selectedField = null
                    selectedBench != null -> {
                        vm.assignToField(posId, selectedBench)
                        clearSelection()
                    }
                    selectedField != null -> {
                        vm.swapPositions(selectedField!!, posId)
                        clearSelection()
                    }
                    else -> selectedField = posId
                }
            }
        )

        // ---- Bench ----
        BenchRow(
            state = state,
            selectedBench = selectedBench,
            onTapBench = { playerId ->
                when {
                    selectedBench == playerId -> selectedBench = null
                    selectedField != null -> {
                        vm.assignToField(selectedField!!, playerId)
                        clearSelection()
                    }
                    else -> {
                        selectedBench = playerId
                        selectedField = null
                    }
                }
            }
        )
    }

    if (showHalfDialog) {
        HalfLengthDialog(
            current = state.halfLengthMin,
            onDismiss = { showHalfDialog = false },
            onConfirm = { vm.setHalfLength(it); showHalfDialog = false }
        )
    }
}

@Composable
private fun ClockBar(
    state: GameState,
    onToggle: () -> Unit,
    onNextHalf: () -> Unit,
    menuOpen: Boolean,
    onMenuOpen: () -> Unit,
    onMenuClose: () -> Unit,
    onAutoFill: () -> Unit,
    onClearField: () -> Unit,
    onResetGame: () -> Unit,
    onSetHalfLength: () -> Unit
) {
    val overtime = state.clockSeconds >= state.halfLengthMin * 60
    Card(
        Modifier.fillMaxWidth().padding(12.dp, 12.dp, 12.dp, 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    formatTime(state.clockSeconds),
                    color = if (overtime) Color(0xFFFFCDD2) else MaterialTheme.colorScheme.onPrimary,
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Half ${state.half} • ${state.halfLengthMin} min" + if (overtime) " • overtime" else "",
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            FilledTonalButton(onClick = onToggle) {
                Icon(
                    if (state.running) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = null
                )
                Spacer(Modifier.width(6.dp))
                Text(if (state.running) "Pause" else "Start")
            }
            Spacer(Modifier.width(4.dp))
            TextButton(onClick = onNextHalf) {
                Text("Next half", color = MaterialTheme.colorScheme.onPrimary)
            }
            Box {
                IconButton(onClick = onMenuOpen) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "More", tint = MaterialTheme.colorScheme.onPrimary)
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = onMenuClose) {
                    DropdownMenuItem(text = { Text("Auto-fill line-up") }, onClick = onAutoFill)
                    DropdownMenuItem(text = { Text("Set half length") }, onClick = onSetHalfLength)
                    DropdownMenuItem(text = { Text("Clear field") }, onClick = onClearField)
                    DropdownMenuItem(text = { Text("Reset times & clock") }, onClick = onResetGame)
                }
            }
        }
    }
}

@Composable
private fun SubActionRow(
    state: GameState,
    selectedField: String?,
    selectedBench: String?,
    onSuggest: () -> Unit
) {
    val message = when {
        selectedField != null && selectedBench == null ->
            "Selected ${Formation.byId(selectedField)?.label}. Tap a bench player to sub in, or another slot to swap."
        selectedBench != null ->
            "Selected ${state.roster.firstOrNull { it.id == selectedBench }?.name ?: "player"}. Tap a field slot to place them."
        else -> "Tap a slot then a bench player to substitute."
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        AssistChip(
            onClick = onSuggest,
            label = { Text("Suggest") },
            leadingIcon = { Icon(Icons.Filled.SwapHoriz, contentDescription = null) }
        )
    }
}

@Composable
private fun Pitch(
    state: GameState,
    selectedField: String?,
    selectedBench: String?,
    modifier: Modifier = Modifier,
    onTapPosition: (String) -> Unit
) {
    val mostPlayedOnField = state.assignments.values.filterNotNull()
        .maxByOrNull { state.secondsFor(it) }

    Box(modifier) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.7f)
                .clip(RoundedCornerShape(12.dp))
                .background(PitchGreen)
                .align(Alignment.Center)
        ) {
            FieldLines()

            val chip = 70.dp
            Formation.positions.forEach { pos ->
                val player = state.playerAt(pos.id)
                PositionChip(
                    position = pos,
                    player = player,
                    seconds = player?.let { state.secondsFor(it.id) } ?: 0,
                    selected = selectedField == pos.id,
                    suggested = selectedBench != null || (player != null && player.id == mostPlayedOnField),
                    size = chip,
                    modifier = Modifier.offset(
                        x = maxWidth * pos.x - chip / 2,
                        y = maxHeight * pos.y - chip / 2
                    ),
                    onClick = { onTapPosition(pos.id) }
                )
            }
        }
    }
}

@Composable
private fun FieldLines() {
    val line = PitchLine.copy(alpha = 0.6f)
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 3f)
        val inset = w * 0.04f
        // Outer boundary
        drawRect(
            color = line,
            topLeft = Offset(inset, inset),
            size = Size(w - 2 * inset, h - 2 * inset),
            style = stroke
        )
        // Halfway line
        drawLine(line, Offset(inset, h / 2), Offset(w - inset, h / 2), strokeWidth = 3f)
        // Centre circle
        drawCircle(line, radius = w * 0.13f, center = Offset(w / 2, h / 2), style = stroke)
        // Penalty boxes (top = attacking, bottom = our goal)
        val boxW = w * 0.5f
        val boxH = h * 0.14f
        drawRect(line, topLeft = Offset((w - boxW) / 2, inset), size = Size(boxW, boxH), style = stroke)
        drawRect(line, topLeft = Offset((w - boxW) / 2, h - inset - boxH), size = Size(boxW, boxH), style = stroke)
    }
}

@Composable
private fun PositionChip(
    position: Position,
    player: Player?,
    seconds: Int,
    selected: Boolean,
    suggested: Boolean,
    size: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val border = when {
        selected -> Color.White
        suggested -> Color(0xFFFFF59D)
        else -> Color.Transparent
    }
    Column(
        modifier = modifier.size(width = size, height = size + 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(size * 0.74f)
                .clip(CircleShape)
                .background(if (player != null) roleColor(position.role) else Color(0x33000000))
                .border(width = if (selected) 3.dp else 2.dp, color = border, shape = CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            if (player != null) {
                Text(
                    player.number?.toString() ?: player.name.take(2),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            } else {
                Text(position.label, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
            }
        }
        Text(
            text = player?.name?.let { shortName(it) } ?: position.label,
            color = Color.White,
            fontSize = 10.sp,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
        if (player != null) {
            Text(formatTime(seconds), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun BenchRow(
    state: GameState,
    selectedBench: String?,
    onTapBench: (String) -> Unit
) {
    val bench = state.benchPlayers.sortedBy { state.secondsFor(it.id) }
    val leastPlayedId = bench.firstOrNull()?.id
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
        Text(
            "Bench (${bench.size})",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
        )
        if (bench.isEmpty()) {
            Text(
                "Everyone is on the field. Add more players on the Roster tab to rotate.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
            )
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
            ) {
                items(bench, key = { it.id }) { player ->
                    BenchChip(
                        player = player,
                        seconds = state.secondsFor(player.id),
                        selected = selectedBench == player.id,
                        freshest = player.id == leastPlayedId,
                        onClick = { onTapBench(player.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun BenchChip(
    player: Player,
    seconds: Int,
    selected: Boolean,
    freshest: Boolean,
    onClick: () -> Unit
) {
    val container = when {
        selected -> MaterialTheme.colorScheme.primary
        freshest -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val onContainer = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Card(
        Modifier
            .width(96.dp)
            .heightIn(min = 72.dp)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = container)
    ) {
        Column(Modifier.fillMaxWidth().padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondary),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    player.number?.toString() ?: player.name.take(1).uppercase(),
                    color = MaterialTheme.colorScheme.onSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.size(4.dp))
            Text(shortName(player.name), color = onContainer, fontSize = 12.sp, maxLines = 1)
            Text(formatTime(seconds), color = onContainer.copy(alpha = 0.8f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun HalfLengthDialog(current: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var value by remember { mutableStateOf(current.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Half length") },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { input -> value = input.filter { it.isDigit() }.take(2) },
                label = { Text("Minutes per half") },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(value.toIntOrNull() ?: current) },
                enabled = value.toIntOrNull() != null
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** Suggest the highest-impact single swap: most-played field player out, least-played bench player in. */
private fun suggestSwap(state: GameState): Pair<String, String>? {
    val bench = state.benchPlayers.minByOrNull { state.secondsFor(it.id) } ?: return null
    val fieldPos = state.assignments.entries
        .filter { it.value != null }
        .maxByOrNull { state.secondsFor(it.value!!) } ?: return null
    // Only suggest if the bench player has genuinely played less.
    if (state.secondsFor(fieldPos.value!!) <= state.secondsFor(bench.id)) return null
    return fieldPos.key to bench.id
}

private fun shortName(name: String): String {
    val parts = name.trim().split(" ")
    return if (parts.size > 1) "${parts.first()} ${parts.last().take(1)}." else name
}
