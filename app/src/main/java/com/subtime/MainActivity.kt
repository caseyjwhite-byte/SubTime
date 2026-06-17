package com.subtime

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.subtime.ui.GameScreen
import com.subtime.ui.RosterScreen
import com.subtime.ui.SubTimeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SubTimeTheme {
                SubTimeApp()
            }
        }
    }
}

private enum class Tab { Game, Roster }

@Composable
private fun SubTimeApp(vm: GameViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    var tab by remember { mutableStateOf(Tab.Game) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == Tab.Game,
                    onClick = { tab = Tab.Game },
                    icon = { Icon(Icons.Filled.SportsSoccer, contentDescription = "Game") },
                    label = { Text("Game") }
                )
                NavigationBarItem(
                    selected = tab == Tab.Roster,
                    onClick = { tab = Tab.Roster },
                    icon = { Icon(Icons.Filled.Groups, contentDescription = "Roster") },
                    label = { Text("Roster") }
                )
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (tab) {
                Tab.Game -> GameScreen(state, vm)
                Tab.Roster -> RosterScreen(state, vm)
            }
        }
    }
}
