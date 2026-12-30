package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.GameRepository
import com.example.game.engine.GameMode
import com.example.game.render.DisplayRefreshInfo
import com.example.game.render.HighRefreshRateHelper
import com.example.ui.AuthScreen
import com.example.ui.GameplayScreen
import com.example.ui.LobbyScreen
import com.example.ui.MainViewModel
import com.example.ui.signOutUser
import com.example.ui.theme.SpireBladeTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureImmersiveLandscapeBars()
        val initialDisplayInfo = HighRefreshRateHelper.applyTargetRefreshRate(this, 120)

        setContent {
            var displayInfo by remember { mutableStateOf(initialDisplayInfo) }
            SpireBladeTheme {
                AppContent(
                    displayInfo = displayInfo,
                    onApplyFps = { fps ->
                        displayInfo = HighRefreshRateHelper.applyTargetRefreshRate(this, fps)
                    }
                )
            }
        }
    }

    private fun configureImmersiveLandscapeBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.statusBars())
    }
}

private sealed interface ActiveScreen {
    data object Lobby : ActiveScreen
    data class Playing(val mode: GameMode, val seed: Long) : ActiveScreen
}

@Composable
private fun AppContent(
    displayInfo: DisplayRefreshInfo,
    onApplyFps: (Int) -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        val displayName = user.displayName?.take(30).orEmpty().ifBlank { "尖塔指挥官" }
        key(uid) {
            AuthenticatedGameRoot(
                currentUserId = uid,
                initialDisplayName = displayName,
                displayInfo = displayInfo,
                onApplyFps = onApplyFps
            )
        }
    }
}

@Composable
private fun AuthenticatedGameRoot(
    currentUserId: String,
    initialDisplayName: String,
    displayInfo: DisplayRefreshInfo,
    onApplyFps: (Int) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MainViewModel(GameRepository(db), currentUserId, initialDisplayName)
            }
        }
    )

    var activeScreen by remember { mutableStateOf<ActiveScreen>(ActiveScreen.Lobby) }
    var restartNonce by remember { mutableLongStateOf(0L) }

    when (val screen = activeScreen) {
        is ActiveScreen.Lobby -> {
            LobbyScreen(
                viewModel = viewModel,
                displayInfo = displayInfo,
                onApplyFps = onApplyFps,
                onStartGame = { mode, seed ->
                    activeScreen = ActiveScreen.Playing(mode, seed)
                },
                onSignOut = {
                    viewModel.leaveOnlineRoom()
                    viewModel.stopLanSession()
                    signOutUser(credentialManager, scope)
                }
            )
        }
        is ActiveScreen.Playing -> {
            val profile = viewModel.currentProfileOrDefault()
            val meta = viewModel.computeMetaBonuses(profile)
            key(restartNonce, screen.seed, screen.mode) {
                GameplayScreen(
                    profile = profile,
                    metaBonuses = meta,
                    mode = screen.mode,
                    seed = screen.seed,
                    viewModel = viewModel,
                    onExitToLobby = {
                        activeScreen = ActiveScreen.Lobby
                    },
                    onRestartRun = {
                        restartNonce++
                        activeScreen = ActiveScreen.Playing(screen.mode, System.currentTimeMillis())
                    }
                )
            }
        }
    }
}
