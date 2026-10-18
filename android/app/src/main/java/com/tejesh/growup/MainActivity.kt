// The app's only Activity. Draws the Compose screens edge to edge.
package com.tejesh.growup

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.tejesh.growup.data.auth.SessionStore
import com.tejesh.growup.ui.nav.GrowUpRoot
import com.tejesh.growup.ui.theme.GrowUpTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var store: SessionStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { GrowUpTheme { GrowUpRoot(store) } }
    }
}
