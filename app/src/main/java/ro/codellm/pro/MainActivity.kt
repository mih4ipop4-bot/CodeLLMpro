package ro.codellm.pro

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                CodeLlmProApp()
            }
        }
    }
}

data class ChatMessage(val fromUser: Boolean, val text: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodeLlmProApp() {
    val context = LocalContext.current
    val downloader = remember { ModelDownloader(context) }
    val scope = rememberCoroutineScope()

    var downloadState by remember {
        mutableStateOf<DownloadState>(
            if (downloader.isModelReady()) DownloadState.Done else DownloadState.NotStarted
        )
    }
    val messages = remember {
        mutableStateListOf(
            ChatMessage(
                fromUser = false,
                text = "Salut! Sunt CODE LLM PRO. Descarcă modelul o singură dată, " +
                    "apoi răspund offline, direct pe telefon."
            )
        )
    }
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("CODE LLM PRO") }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ModelDownloadSection(
                state = downloadState,
                onDownloadClick = {
                    scope.launch { downloader.download { downloadState = it } }
                }
            )

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages) { message -> MessageBubble(message) }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Întreabă despre cod…") },
                    maxLines = 4
                )
                Button(
                    onClick = {
                        val question = input.trim()
                        if (question.isEmpty()) return@Button
                        messages.add(ChatMessage(fromUser = true, text = question))
                        input = ""
                        // Etapa 1: placeholder. Motorul llama.cpp vine în etapa 2.
                        messages.add(
                            ChatMessage(
                                fromUser = false,
                                text = if (downloadState is DownloadState.Done) {
                                    "Modelul e descărcat. Motorul de generare (llama.cpp) " +
                                        "vine în etapa 2 — atunci răspund cu adevărat."
                                } else {
                                    "Modelul nu e încă descărcat — etapa 2. " +
                                        "Descarcă-l mai întâi din secțiunea de sus."
                                }
                            )
                        )
                    }
                ) {
                    Text("Trimite")
                }
            }
        }
    }
}

@Composable
fun ModelDownloadSection(state: DownloadState, onDownloadClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Model: ${ModelConfig.MODEL_NAME}",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Descărcare unică de ~1,1 GB de pe Hugging Face. " +
                    "După aceea aplicația funcționează complet offline.",
                style = MaterialTheme.typography.bodyMedium
            )
            when (state) {
                is DownloadState.NotStarted -> {
                    Button(onClick = onDownloadClick) { Text("Descarcă modelul") }
                }
                is DownloadState.Downloading -> {
                    LinearProgressIndicator(
                        progress = { state.fraction },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "${formatMb(state.downloadedBytes)} / " +
                            "${formatMb(state.totalBytes)} MB " +
                            "(${(state.fraction * 100).toInt()}%)",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                is DownloadState.Verifying -> {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text("Verific fișierul (SHA-256)…", style = MaterialTheme.typography.bodySmall)
                }
                is DownloadState.Done -> {
                    Text(
                        text = "✓ Model descărcat și verificat. Gata pentru etapa 2 (llama.cpp).",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                is DownloadState.Failed -> {
                    Text(
                        text = "Descărcarea a eșuat: ${state.message}",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(onClick = onDownloadClick) { Text("Reîncearcă (reia de unde a rămas)") }
                }
            }
        }
    }
}

@Composable
fun MessageBubble(message: ChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (message.fromUser) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                }
            )
        ) {
            Text(
                text = message.text,
                modifier = Modifier.padding(12.dp),
                fontFamily = if (message.fromUser) FontFamily.Default else FontFamily.Monospace,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

private fun formatMb(bytes: Long): String = "%.0f".format(bytes / 1_000_000.0)
