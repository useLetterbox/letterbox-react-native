package com.useletterbox

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.useletterbox.ui.ChatTheme
import com.useletterbox.ui.ChatsScreen
import com.useletterbox.ui.HomeScreen
import com.useletterbox.ui.LoadingScreen
import com.useletterbox.ui.LocalLook
import com.useletterbox.ui.ThreadScreen

/**
 * The chat, for Compose apps that show it themselves (in their own
 * navigation, say). `Letterbox.show()` does this for you in its own screen.
 *
 * ```kotlin
 * composable("help") { LetterboxChat(onClose = { navController.popBackStack() }) }
 * ```
 */
@Composable
public fun LetterboxChat(onClose: (() -> Unit)? = null) {
    LetterboxChat(onClose, systemBars = false)
}

@Composable
internal fun LetterboxChat(onClose: (() -> Unit)?, systemBars: Boolean) {
    val store = Letterbox.store
    if (store == null) {
        Text(
            "Letterbox isn't configured. Call Letterbox.configure() first.",
            Modifier.padding(24.dp),
            textAlign = TextAlign.Center,
        )
        return
    }
    // Once each time the chat opens (not when the screen turns): at the home screen.
    rememberSaveable(store) {
        store.chatOpened()
        true
    }
    val state by store.state.collectAsStateWithLifecycle()
    ChatTheme(state.config, state.theme) {
        if (systemBars) SystemBars(overBrand = state.config != null && state.path.isEmpty())
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val config = state.config
            if (config == null) {
                LoadingScreen(store, state.loadError, onClose)
            } else {
                BackHandler(enabled = state.path.isNotEmpty()) { store.back() }
                AnimatedContent(
                    targetState = Screen(state.path.size, state.path.lastOrNull()),
                    // By depth: a new chat that starts stays put as it becomes that chat.
                    contentKey = { it.depth },
                    transitionSpec = {
                        // Forward slides in from the end, back from the start (Material's shared axis).
                        val direction = if (targetState.depth >= initialState.depth) 1 else -1
                        (slideInHorizontally(tween(300)) { it / 4 * direction } + fadeIn(tween(300)))
                            .togetherWith(slideOutHorizontally(tween(300)) { -it / 4 * direction } + fadeOut(tween(150)))
                    },
                    label = "screen",
                ) { screen ->
                    Box(Modifier.fillMaxSize()) {
                        // The home screen first: a new message, and their recent chats.
                        when (val route = screen.route) {
                            null -> HomeScreen(store, state, config, onClose)
                            Route.Chats -> ChatsScreen(store, state, config, onBack = store::back)
                            else -> ThreadScreen(store, state, config, route)
                        }
                    }
                }
            }
        }
    }
    LaunchedEffect(store) { store.load() }
    // Fresh replies while the chat is on screen; none in the background.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(store, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> store.appeared()
                Lifecycle.Event.ON_STOP -> store.disappeared()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            store.disappeared()
        }
    }
}

private data class Screen(val depth: Int, val route: Route?)

/** Light or dark icons in the status and navigation bars, as the chat is (over the home screen's color: as that is). */
@Composable
private fun SystemBars(overBrand: Boolean) {
    val view = LocalView.current
    val look = LocalLook.current
    val dark = look.dark
    if (view.isInEditMode) return
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = if (overBrand) look.brand.luminance() > 0.5f else !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
}
