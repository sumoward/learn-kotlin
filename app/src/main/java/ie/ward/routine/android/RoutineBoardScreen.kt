package ie.ward.routine.android

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ie.ward.routine.BoardEntry
import ie.ward.routine.RoutineBoard
import ie.ward.routine.StepState
import ie.ward.routine.asClock
import ie.ward.routine.elapsedTicks
import ie.ward.routine.label
import kotlin.time.Duration

/**
 * Jetpack Compose board. It renders exactly the [RoutineBoard] state the JVM
 * tests cover: collect the StateFlow, draw it, send taps back. No business
 * logic lives in the UI.
 *
 * NOTE: this Android module is source-complete but was not compiled in the
 * environment that built the sample (no Android SDK there); the shared core
 * it drives is compiled and tested on the JVM. Open the project in Android
 * Studio to build the app.
 */
@Composable
fun RoutineBoardScreen(board: RoutineBoard, modifier: Modifier = Modifier) {
    val state by board.state.collectAsStateWithLifecycle()

    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "🌅 ${state.childName}'s morning board",
            style = MaterialTheme.typography.headlineMedium,
        )
        LinearProgressIndicator(
            progress = { state.progressPercent / 100f },
            modifier = Modifier.fillMaxWidth()
                .semantics { contentDescription = "${state.progressPercent}% done" },
        )
        Text("${state.doneCount} of ${state.entries.size} done — ${state.totalStars}")

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.entries, key = { it.step.id }) { entry ->
                StepCard(entry = entry, onTap = { board.tap(entry.step.id) })
            }
        }

        if (state.isComplete) {
            Text("🎉 All done — shoes on, out the door!")
            Button(onClick = board::reset) { Text("Reset for tomorrow") }
        }
    }
}

@Composable
private fun StepCard(entry: BoardEntry, onTap: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = "${entry.step.emoji} ${entry.step.title}",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "Target ${entry.step.target.inWholeMinutes} min — ${entry.state.label()}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (entry.state is StepState.Doing) {
                    ElapsedTimer()
                }
            }
            Button(
                onClick = onTap,
                enabled = entry.state !is StepState.Done,
                modifier = Modifier.semantics {
                    contentDescription = when (entry.state) {
                        StepState.Todo -> "Start ${entry.step.title}"
                        is StepState.Doing -> "Finish ${entry.step.title}"
                        is StepState.Done -> "${entry.step.title} done"
                    }
                },
            ) {
                Text(
                    when (entry.state) {
                        StepState.Todo -> "Start"
                        is StepState.Doing -> "Done!"
                        is StepState.Done -> "✅"
                    },
                )
            }
        }
    }
}

/** Live elapsed time for the step in progress, driven by the core Flow. */
@Composable
private fun ElapsedTimer() {
    var elapsed by remember { mutableStateOf(Duration.ZERO) }
    LaunchedEffect(Unit) {
        elapsedTicks().collect { elapsed = it }
    }
    Text(text = "⏳ ${elapsed.asClock()}", style = MaterialTheme.typography.bodyLarge)
}
