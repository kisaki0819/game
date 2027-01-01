package com.example

import android.content.Context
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.launch
import com.example.data.GameRepository
import com.example.data.LocalGameStore
import com.example.data.LocalSettingsAndSaveStore
import com.example.data.SavedRunState
import com.example.game.engine.GameMode
import com.example.game.render.DisplayRefreshInfo
import com.example.game.render.HighRefreshRateHelper
import com.example.game.render.PixelSpriteAtlas
import com.example.ui.AuthScreen
import com.example.ui.GameplayScreen
import com.example.ui.LobbyScreen
import com.example.ui.MainViewModel
import com.example.ui.UiState
import com.example.ui.signOutUser
import com.example.ui.theme.SpireBladeTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PixelSpriteAtlas.init(applicationContext)
        enableEdgeToEdge()
        runCatching { configureImmersiveLandscapeBars() }
        val initialDisplayInfo = runCatching {
            HighRefreshRateHelper.applyTargetRefreshRate(this, 120)
        }.getOrElse {
            DisplayRefreshInfo(60f, 60f)
        }

        setContent {
            var displayInfo by remember { mutableStateOf(initialDisplayInfo) }
            SpireBladeTheme {
                AppContent(
                    displayInfo = displayInfo,
                    onApplyFps = { fps ->
                        displayInfo = runCatching {
                            HighRefreshRateHelper.applyTargetRefreshRate(this, fps)
                        }.getOrElse { displayInfo }
                    }
                )
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            runCatching { configureImmersiveLandscapeBars() }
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
    data class Playing(
        val mode: GameMode,
        val seed: Long,
        val resumeSave: SavedRunState? = null
    ) : ActiveScreen
}

private fun isFirebaseAvailable(context: Context): Boolean {
    return runCatching {
        val appContext = context.applicationContext
        FirebaseApp.getApps(appContext).isNotEmpty() || FirebaseApp.initializeApp(appContext) != null
    }.getOrDefault(false)
}

@Composable
private fun AppContent(
    displayInfo: DisplayRefreshInfo,
    onApplyFps: (Int) -> Unit
) {
    val context = LocalContext.current
    val firebaseAvailable = remember(context) { isFirebaseAvailable(context) }

    if (!firebaseAvailable) {
        // Built without google-services.json (e.g. GitHub Actions standalone APK):
        // run with full local durable persistence and LAN co-op without touching Firebase.
        GameRoot(
            currentUserId = "local_commander",
            initialDisplayName = "尖塔指挥官",
            useCloudFirestore = false,
            displayInfo = displayInfo,
            onApplyFps = onApplyFps
        )
        return
    }

    CloudAuthenticatedApp(
        displayInfo = displayInfo,
        onApplyFps = onApplyFps
    )
}

@Composable
private fun CloudAuthenticatedApp(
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
            GameRoot(
                currentUserId = uid,
                initialDisplayName = displayName,
                useCloudFirestore = true,
                displayInfo = displayInfo,
                onApplyFps = onApplyFps
            )
        }
    }
}

@Composable
private fun GameRoot(
    currentUserId: String,
    initialDisplayName: String,
    useCloudFirestore: Boolean,
    displayInfo: DisplayRefreshInfo,
    onApplyFps: (Int) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context, useCloudFirestore) {
        if (useCloudFirestore) CredentialManager.create(context) else null
    }

    val viewModel: MainViewModel = viewModel(
        key = "${if (useCloudFirestore) "cloud" else "local"}_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val store = if (useCloudFirestore) {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    GameRepository(db)
                } else {
                    LocalGameStore(app)
                }
                val settingsStore = LocalSettingsAndSaveStore(app, currentUserId)
                MainViewModel(store, currentUserId, initialDisplayName, settingsStore, app.applicationContext)
            }
        }
    )

    // Keep profileState subscribed across both Lobby and Playing so consecutive replays never read stale state.
    val profileUiState by viewModel.profileState.collectAsStateWithLifecycle()

    var activeScreen by remember { mutableStateOf<ActiveScreen>(ActiveScreen.Lobby) }
    var restartNonce by remember { mutableLongStateOf(0L) }

    when (val screen = activeScreen) {
        is ActiveScreen.Lobby -> {
            LobbyScreen(
                viewModel = viewModel,
                displayInfo = displayInfo,
                onApplyFps = onApplyFps,
                onStartGame = { mode, seed ->
                    activeScreen = ActiveScreen.Playing(mode, seed, resumeSave = null)
                },
                onResumeGame = { saved ->
                    activeScreen = ActiveScreen.Playing(saved.gameMode, saved.seed, resumeSave = saved)
                },
                onSignOut = if (useCloudFirestore && credentialManager != null) {
                    {
                        scope.launch {
                            viewModel.prepareForSignOut()
                            signOutUser(credentialManager, scope)
                        }
                    }
                } else null
            )
        }
        is ActiveScreen.Playing -> {
            val profile = (profileUiState as? UiState.Success)?.data ?: viewModel.currentProfileOrDefault()
            val meta = viewModel.computeMetaBonuses(profile)
            key(restartNonce, screen.seed, screen.mode, screen.resumeSave?.savedAtMillis) {
                GameplayScreen(
                    profile = profile,
                    metaBonuses = meta,
                    mode = screen.mode,
                    seed = screen.seed,
                    savedRun = screen.resumeSave,
                    viewModel = viewModel,
                    onExitToLobby = {
                        activeScreen = ActiveScreen.Lobby
                    },
                    onRestartRun = {
                        viewModel.clearSavedRun()
                        restartNonce++
                        activeScreen = ActiveScreen.Playing(screen.mode, System.currentTimeMillis(), resumeSave = null)
                    }
                )
            }
        }
    }
}
