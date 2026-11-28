package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.R
import com.example.data.local.ArenaPreferences
import com.example.service.ArenaNotificationHelper
import com.example.ui.navigation.VishArenaApp
import com.example.ui.theme.VishArenaTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var pendingRouteState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingRouteState.value = intent?.getStringExtra(ArenaNotificationHelper.EXTRA_ARENA_ROUTE)

        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                Firebase.auth
                FirebaseFirestore.getInstance(getString(R.string.firestore_database_id))
                ArenaNotificationHelper.ensureChannels(applicationContext)
            }
        }

        setContent {
            val prefs = remember { ArenaPreferences(applicationContext) }
            val darkTheme by prefs.darkThemeFlow.collectAsStateWithLifecycle(initialValue = true)
            val pendingRoute by pendingRouteState
            VishArenaTheme(darkTheme = darkTheme) {
                VishArenaApp(
                    prefs = prefs,
                    pendingDeepLinkRoute = pendingRoute,
                    onConsumeDeepLink = { pendingRouteState.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val route = intent.getStringExtra(ArenaNotificationHelper.EXTRA_ARENA_ROUTE)
        if (!route.isNullOrBlank()) {
            pendingRouteState.value = route
        }
    }
}
