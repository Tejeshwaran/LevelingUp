// Top of the screen tree: shows Login when logged out, otherwise Home and Settings.
package com.tejesh.growup.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.tejesh.growup.data.auth.Session
import com.tejesh.growup.data.auth.SessionStore
import com.tejesh.growup.ui.home.HomeScreen
import com.tejesh.growup.ui.login.LoginScreen
import com.tejesh.growup.ui.settings.SettingsScreen
import kotlinx.coroutines.flow.map

private sealed interface Gate {
    data object Loading : Gate
    data object LoggedOut : Gate
    data class LoggedIn(val session: Session) : Gate
}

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
    // Keyed by user, so a different login starts with a fresh back stack.
    val nav = rememberNavController()
    NavHost(nav, startDestination = "home", route = "user/$userId") {
        composable("home") { HomeScreen(onOpenSettings = { nav.navigate("settings") }) }
        composable("settings") { SettingsScreen(onBack = { nav.popBackStack() }) }
    }
}
