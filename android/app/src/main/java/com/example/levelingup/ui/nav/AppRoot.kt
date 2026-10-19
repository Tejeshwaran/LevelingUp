// Top of the screen tree: Login when logged out; otherwise Mission, Settings, Permissions and the QR scan page.
package com.example.levelingup.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.levelingup.data.auth.Session
import com.example.levelingup.data.auth.SessionStore
import com.example.levelingup.ui.login.LoginScreen
import com.example.levelingup.ui.mission.MissionScreen
import com.example.levelingup.ui.permissions.PermissionsScreen
import com.example.levelingup.ui.qr.ScanPanel
import com.example.levelingup.ui.settings.SettingsScreen
import kotlinx.coroutines.flow.map

private sealed interface Gate {
    data object Loading : Gate
    data object LoggedOut : Gate
    data class LoggedIn(val session: Session) : Gate
}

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

@Composable
private fun LoggedInNav(userId: String) {
    val nav = rememberNavController()
    NavHost(nav, startDestination = "mission", route = "user/$userId") {
        composable("mission") {
            MissionScreen(
                onOpenSettings = { nav.navigate("settings") },
                onOpenPermissions = { nav.navigate("permissions") },
                onScanQr = { nav.navigate("scan") },
            )
        }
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
