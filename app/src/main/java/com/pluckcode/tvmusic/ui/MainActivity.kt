package com.pluckcode.tvmusic.ui

import android.content.ComponentName
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.pluckcode.tvmusic.data.Source
import com.pluckcode.tvmusic.playback.PlaybackService
import com.pluckcode.tvmusic.playback.PlaybackState
import com.google.common.util.concurrent.ListenableFuture

sealed interface Screen {
    data object Home : Screen
    data class Edit(val source: Source) : Screen
    data class Browse(val source: Source) : Screen
    data object NowPlaying : Screen
}

class MainActivity : ComponentActivity() {
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private val controller = mutableStateOf<MediaController?>(null)
    // Bumped when playback resumes on return, so the UI can switch to Now Playing.
    private val resumed = mutableIntStateOf(0)
    // True from start-up until the saved queue is back in the player (and playing again, if it was).
    private val restoring = mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { TvTheme { AppRoot(controller.value, resumed.intValue, restoring.value) } }
    }

    override fun onStart() {
        super.onStart()
        restoring.value = true
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                val c = runCatching { future.get() }.getOrNull()
                controller.value = c
                if (c == null) {
                    restoring.value = false
                    return@addListener
                }
                // Pick up where we left off once the service has restored the queue (a moment after a cold start,
                // e.g. when the TV has rebooted); start it again if it was playing.
                PlaybackState.whenRestored { restoredQueue ->
                    whenQueueArrives(c, restoredQueue) {
                        if (controller.value !== c) return@whenQueueArrives // stopped meanwhile
                        if (PlaybackState.takeResumeOnReturn(this) && c.mediaItemCount > 0) {
                            c.prepare()
                            c.play()
                            resumed.intValue++
                        }
                        restoring.value = false
                    }
                }
            },
            ContextCompat.getMainExecutor(this),
        )
    }

    /** Runs [action] once [c] has the queue the service just restored, or now if there is none to wait for. */
    private fun whenQueueArrives(c: MediaController, restoredQueue: Boolean, action: () -> Unit) {
        if (!restoredQueue || c.mediaItemCount > 0) return action()
        c.addListener(object : Player.Listener {
            override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                if (timeline.isEmpty) return
                c.removeListener(this)
                action()
            }
        })
    }

    override fun onStop() {
        // Music only plays while the app is on screen; a rotation or other config change doesn't count.
        if (!isChangingConfigurations) controller.value?.let {
            // Still restoring: the resume flag from last time hasn't been used yet, so keep it.
            if (!restoring.value) PlaybackState.setResumeOnReturn(this, it.playWhenReady && it.mediaItemCount > 0)
            it.pause()
        }
        controller.value = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        super.onStop()
    }
}

@Composable
fun AppRoot(controller: MediaController?, resumed: Int = 0, restoring: Boolean = false) {
    val stack = remember { mutableStateListOf<Screen>(Screen.Home) }
    val push: (Screen) -> Unit = { stack.add(it) }
    val pop: () -> Unit = { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    val player = rememberPlayerSnapshot(controller)
    // One delay for the whole wait, so the spinner doesn't blink off and on as one stage hands over to the next.
    val working = rememberDelayed(controller == null || restoring || player.isBuffering)

    LaunchedEffect(resumed) {
        if (resumed > 0 && stack.last() != Screen.NowPlaying) push(Screen.NowPlaying)
    }

    BackHandler(enabled = stack.size > 1) { pop() }

    // Leaving the app pauses playback, and the screensaver counts as leaving, so hold it off while music plays.
    val view = LocalView.current
    DisposableEffect(view, player.isActive) {
        view.keepScreenOn = player.isActive
        onDispose { view.keepScreenOn = false }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize()) {
            // Generous padding keeps everything inside the TV's overscan-safe area.
            Column(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 27.dp)) {
                Box(Modifier.weight(1f)) {
                    when (val s = stack.last()) {
                        Screen.Home -> HomeScreen(
                            controller,
                            onOpen = { push(Screen.Browse(it)) },
                            onEdit = { push(Screen.Edit(it)) },
                            onPlaying = { push(Screen.NowPlaying) },
                        )
                        is Screen.Edit -> EditSourceScreen(s.source, onDone = pop)
                        is Screen.Browse -> BrowseScreen(s.source, controller, onPlaying = { push(Screen.NowPlaying) })
                        Screen.NowPlaying -> NowPlayingScreen(player, controller)
                    }
                }
                if (player.hasMedia && stack.last() != Screen.NowPlaying) {
                    Spacer(Modifier.height(12.dp))
                    MiniPlayer(player, controller, onOpen = { push(Screen.NowPlaying) })
                }
            }
            // Shown while the player service starts up and restores the saved queue, or a track is buffering.
            if (working) WorkingOverlay()
        }
    }
}
