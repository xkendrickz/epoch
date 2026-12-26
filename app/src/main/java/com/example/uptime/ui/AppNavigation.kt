package com.example.uptime.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.compose.serialization.serializers.SnapshotStateListSerializer
import com.example.uptime.domain.TimerEvent
import com.example.uptime.ui.edit.EditScreen
import com.example.uptime.ui.home.HomeScreen
import com.example.uptime.ui.insights.InsightsScreen
import com.example.uptime.ui.log.LogScreen
import com.example.uptime.ui.theme.AppTheme
import kotlinx.coroutines.flow.collectLatest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
private sealed interface Screen {
    @Serializable @SerialName("home") data object Home : Screen
    @Serializable @SerialName("log") data object Log : Screen
    @Serializable @SerialName("insights") data object Insights : Screen
    @Serializable @SerialName("edit") data class Edit(val eventId: String) : Screen
    @Serializable @SerialName("add") data object Add : Screen
}

/** Connects the screens to the view model and to each other. The screens know about neither. */
@Composable
fun AppNavigation(viewModel: TimerViewModel) {
    val backStack = rememberSerializable(serializer = SnapshotStateListSerializer(Screen.serializer())) {
        mutableStateListOf<Screen>(Screen.Home)
    }
    val snackbar = remember { SnackbarHostState() }

    // A quick double tap must not open the same screen twice, or close two
    fun open(screen: Screen) {
        if (backStack.last() != screen) backStack.add(screen)
    }
    fun close(screen: Screen) {
        if (backStack.size > 1 && backStack.last() == screen) backStack.removeAt(backStack.lastIndex)
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collectLatest { message ->
            val result = snackbar.showSnackbar(message.text, "Undo", duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) message.undo()
        }
    }

    Box(Modifier.fillMaxSize().background(AppTheme.colors.background)) {
        NavDisplay(
            backStack = backStack,
            onBack = { close(backStack.last()) },
            entryProvider = entryProvider<Screen> {
                entry<Screen.Home> {
                    val home by viewModel.home.collectAsStateWithLifecycle()
                    val clock = viewModel.clock.collectAsStateWithLifecycle()
                    val justRestarted by viewModel.justRestarted.collectAsStateWithLifecycle()
                    HomeScreen(
                        home = home,
                        clock = { clock.value },
                        justRestarted = justRestarted,
                        onRestart = viewModel::restart,
                        onUndo = viewModel::undoRestart,
                        onRestartedMinutesAgo = viewModel::restartedMinutesAgo,
                        onRestartedAt = viewModel::restartedAt,
                        onOpenInsights = { open(Screen.Insights) },
                        onOpenLog = { open(Screen.Log) }
                    )
                }
                entry<Screen.Log> { key ->
                    val home by viewModel.home.collectAsStateWithLifecycle()
                    val clock = viewModel.clock.collectAsStateWithLifecycle()
                    val rows by viewModel.log.collectAsStateWithLifecycle(null)
                    LogScreen(
                        home = home,
                        clock = { clock.value },
                        rows = rows,
                        onBack = { close(key) },
                        onAdd = { open(Screen.Add) },
                        onTogglePause = viewModel::togglePause,
                        onOpenEntry = { open(Screen.Edit(it)) }
                    )
                }
                entry<Screen.Insights> { key ->
                    val report by viewModel.insights.collectAsStateWithLifecycle(null)
                    val targetDays by viewModel.targetDays.collectAsStateWithLifecycle()
                    val askToNotify = rememberLauncherForActivityResult(RequestPermission()) {}
                    InsightsScreen(
                        report = report,
                        targetDays = targetDays,
                        onSetTarget = { days ->
                            viewModel.setTarget(days)
                            if (days > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                askToNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onBack = { close(key) }
                    )
                }
                entry<Screen.Edit> { key ->
                    val event = remember(key) { viewModel.findEvent(key.eventId) }
                    if (event == null) {
                        LaunchedEffect(key) { close(key) }
                    } else {
                        EditScreen(
                            title = if (event.type == TimerEvent.EventType.STARTED) "Edit start" else "Edit restart",
                            timestamp = event.timestamp,
                            onSave = { timestamp ->
                                viewModel.moveEvent(event.id, timestamp).also { if (it == null) close(key) }
                            },
                            onDelete = {
                                close(key)
                                viewModel.deleteEvent(event.id)
                            },
                            onBack = { close(key) }
                        )
                    }
                }
                entry<Screen.Add> { key ->
                    EditScreen(
                        title = "Add missed restart",
                        timestamp = rememberSaveable { System.currentTimeMillis() },
                        onSave = { timestamp -> viewModel.addEvent(timestamp).also { if (it == null) close(key) } },
                        onDelete = null,
                        onBack = { close(key) }
                    )
                }
            }
        )
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
}
