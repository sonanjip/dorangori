package io.github.taehunkim.dorangori.wear.ui

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import io.github.taehunkim.dorangori.wear.R
import io.github.taehunkim.dorangori.wear.recording.RecState
import io.github.taehunkim.dorangori.wear.recording.RecordingFiles
import io.github.taehunkim.dorangori.wear.recording.RecordingState
import io.github.taehunkim.dorangori.wear.recording.WatchSettings
import io.github.taehunkim.dorangori.wear.transfer.Transfer
import kotlinx.coroutines.delay

private val RecorderColors = ColorScheme(
    primary = Color(0xFF60D6C5),
    onPrimary = Color(0xFF1B1A18),
    secondary = Color(0xFFFFBA91),
    onSecondary = Color(0xFF1B1A18),
    background = Color(0xFF121110),
    onBackground = Color(0xFFEEE7DE),
    onSurface = Color(0xFFEEE7DE),
    onSurfaceVariant = Color(0xFFC9C0B6),
)

fun formatElapsed(ms: Long): String {
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

@Composable
fun RecorderScreen(onToggle: () -> Unit) {
    val context = LocalContext.current
    val state by RecordingState.state.collectAsStateWithLifecycle()
    val recording = state is RecState.Recording
    var pending by remember { mutableIntStateOf(0) }
    var autoStart by remember { mutableStateOf(WatchSettings.autoStart(context)) }
    var phoneUp by remember { mutableStateOf<Boolean?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current
    // Acknowledgements and reconnections can happen while the recorder stays idle.
    // Refresh only while visible; no background polling while the watch face is showing.
    LaunchedEffect(lifecycleOwner, state) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                pending = withContext(Dispatchers.IO) { RecordingFiles.pending(RecordingFiles.dir(context)).size }
                phoneUp = Transfer.phoneReachable(context)
                delay(2_000)
            }
        }
    }
    val elapsed by produceState(0L, state) {
        val s = state
        if (s is RecState.Recording) {
            while (true) { value = SystemClock.elapsedRealtime() - s.startedAtElapsedMs; delay(250) }
        } else value = 0L
    }

    MaterialTheme(colorScheme = RecorderColors) {
        ScalingLazyColumn(
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item {
                Text(
                    formatElapsed(elapsed),
                    style = MaterialTheme.typography.displaySmall,
                    color = if (recording) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onBackground,
                )
            }
            item {
                Button(
                    onClick = onToggle,
                    modifier = Modifier.fillMaxWidth(0.8f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (recording) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                        contentColor = if (recording) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onPrimary,
                    ),
                ) { Text(stringResource(if (recording) R.string.stop else R.string.record), textAlign = TextAlign.Center) }
            }
            if (pending > 0) item {
                Text(stringResource(R.string.pending_count, pending), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
            item {
                Text(
                    stringResource(when (phoneUp) { true -> R.string.phone_connected; false -> R.string.phone_not_found; null -> R.string.phone_checking }),
                    style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
                )
            }
            item {
                SwitchButton(
                    modifier = Modifier.padding(top = 6.dp),
                    checked = autoStart,
                    onCheckedChange = { autoStart = it; WatchSettings.setAutoStart(context, it) },
                    label = { Text(stringResource(R.string.auto_start)) },
                )
            }
        }
    }
}
