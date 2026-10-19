// Top of the screen tree: Login when logged out; otherwise the tabs (Mission, Practice, Words) plus Settings,
// Permissions, the QR scan page, the scenario player and the word review.
package com.example.levelingup.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.levelingup.data.auth.Session
import com.example.levelingup.data.auth.SessionStore
import com.example.levelingup.ui.login.LoginScreen
import com.example.levelingup.ui.mission.MissionScreen
import com.example.levelingup.ui.permissions.PermissionsScreen
import com.example.levelingup.ui.player.PlayerScreen
import com.example.levelingup.ui.practice.PracticeScreen
import com.example.levelingup.ui.qr.ScanPanel
import com.example.levelingup.ui.review.ReviewScreen
import com.example.levelingup.ui.settings.SettingsScreen
import com.example.levelingup.ui.words.WordsScreen
import kotlinx.coroutines.flow.map

private sealed interface Gate {
    data object Loading : Gate
    data object LoggedOut : Gate
    data class LoggedIn(val session: Session) : Gate
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val TABS = listOf(
    Tab("mission", "Mission", Icons.Outlined.CheckCircle),
    Tab("practice", "Practice", Icons.Outlined.RecordVoiceOver),
    Tab("words", "Words", Icons.Outlined.Style),
)

@Composable
fun AppRoot(store: SessionStore) {
    val gate by store.session
        .map { if (it == null) Gate.LoggedOut else Gate.LoggedIn(it) }
        .collectAsState(initial = Gate.Loading)

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        when (val g = gate) {
            Gate.Loading -> Unit
            Gate.LoggedOut -> LoginScreen()
            is Gate.LoggedIn -> LoggedInNav(g.session.userId)
        }
    }
}

private fun NavController.openTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
private fun LoggedInNav(userId: String) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val current = entry?.destination
    val showTabs = TABS.any { t -> current?.hierarchy?.any { it.route == t.route } == true }

    // Inner screens draw their own top bars, so this frame only adds the tab bar.
    Scaffold(contentWindowInsets = WindowInsets(0, 0, 0, 0), bottomBar = {
        if (showTabs) NavigationBar {
            TABS.forEach { t ->
                NavigationBarItem(
                    selected = current?.hierarchy?.any { it.route == t.route } == true,
                    onClick = { nav.openTab(t.route) },
                    icon = { Icon(t.icon, contentDescription = null) },
                    label = { Text(t.label) },
                )
            }
        }
    }) { pad ->
        NavHost(nav, startDestination = "mission", route = "user/$userId", modifier = Modifier.padding(pad).consumeWindowInsets(pad)) {
            composable("mission") {
                MissionScreen(
                    onOpenSettings = { nav.navigate("settings") },
                    onOpenPermissions = { nav.navigate("permissions") },
                    onScanQr = { nav.navigate("scan") },
                    onPractice = { nav.openTab("practice") },
                    onReview = { nav.navigate("review") },
                )
            }
            composable("practice") { PracticeScreen(onOpen = { id -> nav.navigate("player/$id") }) }
            composable("player/{scenarioId}") { PlayerScreen(onClose = { nav.popBackStack() }) }
            composable("words") { WordsScreen(onReview = { nav.navigate("review") }) }
            composable("review") { ReviewScreen(onClose = { nav.popBackStack() }) }
            composable("settings") { SettingsScreen(onBack = { nav.popBackStack() }, onOpenPermissions = { nav.navigate("permissions") }) }
            composable("permissions") { PermissionsScreen(onBack = { nav.popBackStack() }) }
            composable("scan") {
                Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
                    TextButton(onClick = { nav.popBackStack() }) { Text("← Back") }
                    ScanPanel(onDone = { nav.popBackStack() }, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
