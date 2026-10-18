// Top of the screen tree: shows Login when logged out, otherwise the tabs (Today, Talk) and Settings.
package com.tejesh.growup.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.tejesh.growup.data.auth.Session
import com.tejesh.growup.data.auth.SessionStore
import com.tejesh.growup.ui.chat.ChatScreen
import com.tejesh.growup.ui.home.HomeScreen
import com.tejesh.growup.ui.login.LoginScreen
import com.tejesh.growup.ui.settings.SettingsScreen
import kotlinx.coroutines.flow.map

private sealed interface Gate {
    data object Loading : Gate
    data object LoggedOut : Gate
    data class LoggedIn(val session: Session) : Gate
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val TABS = listOf(
    Tab("home", "Today", Icons.Outlined.CheckCircle),
    @Suppress("DEPRECATION") Tab("talk", "Talk", Icons.Outlined.Chat),
)

@Composable
fun GrowUpRoot(store: SessionStore) {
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

@Composable
private fun LoggedInNav(userId: String) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val current = entry?.destination
    val showTabs = TABS.any { t -> current?.hierarchy?.any { it.route == t.route } == true }

    // Inner screens draw their own top bars, so this outer frame only adds the tab bar.
    Scaffold(contentWindowInsets = WindowInsets(0, 0, 0, 0), bottomBar = {
        if (showTabs) NavigationBar {
            TABS.forEach { t ->
                NavigationBarItem(
                    selected = current?.hierarchy?.any { it.route == t.route } == true,
                    onClick = {
                        nav.navigate(t.route) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    icon = { Icon(t.icon, contentDescription = null) },
                    label = { Text(t.label) },
                )
            }
        }
    }) { pad ->
        NavHost(nav, startDestination = "home", route = "user/$userId", modifier = Modifier.padding(pad).consumeWindowInsets(pad)) {
            composable("home") { HomeScreen(onOpenSettings = { nav.navigate("settings") }) }
            composable("talk") { ChatScreen() }
            composable("settings") { SettingsScreen(onBack = { nav.popBackStack() }) }
        }
    }
}
