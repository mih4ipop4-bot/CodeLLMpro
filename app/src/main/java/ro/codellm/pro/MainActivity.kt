package ro.codellm.pro

import android.app.ActivityManager
import android.content.Context
import android.os.Bundle
import android.widget.Toast
import java.io.File
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ro.codellm.pro.ui.theme.CodeLlmProTheme
import ro.codellm.pro.ui.theme.SuccessGreen
import ro.codellm.pro.ui.theme.Turquoise
import ro.codellm.pro.ui.theme.TurquoiseDark

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CodeLlmProTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    CodeLlmProApp()
                }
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

    // Etapa 5: selector de modele. Alegerea persistă; implicit 1.5B,
    // același fișier ca în etapa 1, deci fără redesărcare la migrare.
    val prefs = remember {
        context.getSharedPreferences("codellm", Context.MODE_PRIVATE)
    }
    var activeModel by remember {
        mutableStateOf(ModelCatalog.resolve(prefs.getString("active_model_id", null)))
    }
    // Lungimea răspunsului (Scurt/Normal/Lung), persistată; implicit Normal.
    var responseLength by remember {
        mutableStateOf(ResponseLength.resolve(prefs.getString("response_length", null)))
    }
    var showModels by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val historyStore = remember { ChatHistoryStore(File(context.filesDir, "conversations.json")) }
    val conversations = remember { mutableStateListOf<Conversation>().apply { addAll(historyStore.load()) } }
    var activeConversationId by remember { mutableStateOf<String?>(null) }
    val downloadStates = remember {
        mutableStateMapOf<String, DownloadState>().apply {
            ModelCatalog.models.forEach { model ->
                put(
                    model.id,
                    if (downloader.isReady(model)) DownloadState.Done
                    else DownloadState.NotStarted
                )
            }
        }
    }
    // O singură descărcare pe rând; blocare imediată la primul tap.
    var downloadingId by remember { mutableStateOf<String?>(null) }
    val totalRamBytes = remember {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val info = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(info)
        info.totalMem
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

    // Etapa 2: motorul llama.cpp.
    val engine = remember { LlamaEngine() }
    var engineLoading by remember { mutableStateOf(false) }
    var generating by remember { mutableStateOf(false) }
    var generationStatus by remember { mutableStateOf("") }
    var generationJob by remember { mutableStateOf<Job?>(null) }

    fun saveCurrentConversation() {
        if (messages.none { it.fromUser }) return
        val now = System.currentTimeMillis()
        val existing = conversations.firstOrNull { it.id == activeConversationId }
        if (existing != null) {
            existing.messages.clear(); existing.messages.addAll(messages)
            existing.title = conversationTitle(messages); existing.updatedAt = now
        } else {
            val conv = Conversation(now.toString(), conversationTitle(messages), messages.toMutableList(), now)
            conversations.add(0, conv); activeConversationId = conv.id
        }
        conversations.sortByDescending { it.updatedAt }
        historyStore.save(conversations)
    }
    fun newChat() {
        if (generating) return
        saveCurrentConversation()
        activeConversationId = null
        messages.clear()
        messages.add(ChatMessage(false, "Salut! Cum te pot ajuta cu codul astăzi?"))
        input = ""
    }
    fun openConversation(conv: Conversation) {
        if (generating) return
        saveCurrentConversation()
        activeConversationId = conv.id
        messages.clear(); messages.addAll(conv.messages)
    }
    fun deleteConversation(conv: Conversation) {
        conversations.remove(conv)
        if (activeConversationId == conv.id) { activeConversationId = null; messages.clear(); messages.add(ChatMessage(false, "Salut! Cum te pot ajuta cu codul astăzi?")) }
        historyStore.save(conversations)
    }

    DisposableEffect(Unit) {
        onDispose {
            // scope-ul poate fi anulat la dispose: închidere pe fir separat.
            engine.dispose()
        }
    }

    fun ensureEngineLoaded(onReady: () -> Unit) {
        if (engine.isLoaded) {
            onReady()
            return
        }
        if (!downloader.isReady(activeModel)) {
            messages.add(
                ChatMessage(
                    fromUser = false,
                    text = "Modelul activ (${activeModel.shortName}) nu e " +
                        "descărcat încă. Descarcă-l din lista de modele, " +
                        "apoi întreabă-mă din nou."
                )
            )
            return
        }
        engineLoading = true
        scope.launch {
            val ok = engine.load(downloader.modelFile(activeModel))
            engineLoading = false
            if (ok) {
                onReady()
            } else {
                messages.add(
                    ChatMessage(
                        fromUser = false,
                        text = "Nu am putut încărca modelul. Verifică spațiul " +
                            "liber și memoria telefonului, apoi încearcă din nou."
                    )
                )
            }
        }
    }

    fun sendQuestion(question: String) {
        messages.add(ChatMessage(fromUser = true, text = question))
        saveCurrentConversation()
        ensureEngineLoaded {
            val history = messages.map { it.fromUser to it.text }
            val prompt = LlamaEngine.buildChatMlPrompt(history, activeModel.shortName)
            val answerIndex = messages.size
            messages.add(ChatMessage(fromUser = false, text = ""))
            generating = true
            generationJob = scope.launch {
                try {
                    generationStatus = "Pornesc motorul nativ…"
                    try {
                        engine.generate(prompt, responseLength.maxTokens).collect { chunk ->
                            val current = messages[answerIndex]
                            messages[answerIndex] =
                                current.copy(text = current.text + chunk)
                        }
                    } catch (e: PromptTooLongException) {
                        // Istoricul dens a depășit bugetul de tokeni:
                        // o singură reîncercare doar cu întrebarea curentă,
                        // ca conversația lungă să nu rămână blocată la
                        // fiecare mesaj următor. Dacă și singură e prea
                        // lungă, excepția urcă și UI-ul arată mesajul clar.
                        if (history.size <= 1) throw e
                        val retryPrompt = LlamaEngine.buildChatMlPrompt(
                            listOf(true to question), activeModel.shortName
                        )
                        engine.generate(retryPrompt, responseLength.maxTokens).collect { chunk ->
                            val current = messages[answerIndex]
                            messages[answerIndex] =
                                current.copy(text = current.text + chunk)
                        }
                    }
                    if (messages[answerIndex].text.isBlank()) {
                        messages[answerIndex] = messages[answerIndex].copy(
                            text = "(generare oprită)"
                        )
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: PromptTooLongException) {
                    // Mesaj clar, conversația rămâne; utilizatorul poate
                    // scurta codul lipit sau începe o conversație nouă.
                    messages[answerIndex] = messages[answerIndex].copy(
                        text = e.message ?: PromptBudget.TOO_LONG_MESSAGE
                    )
                } catch (e: Exception) {
                    val current = messages[answerIndex]
                    messages[answerIndex] = current.copy(
                        text = (current.text + "\n\n[Eroare: ${e.message ?: "generarea a eșuat"}]").trim()
                    )
                } finally {
                    saveCurrentConversation()
                    generating = false
                    generationStatus = ""
                    generationJob = null
                }
            }
        }
    }
    fun startDownload(model: ModelInfo) {
        if (downloadingId != null) return
        downloadingId = model.id
        downloadStates[model.id] = DownloadState.Downloading(0L, model.sizeBytes)
        scope.launch {
            downloader.download(model) { state ->
                downloadStates[model.id] = state
                if (state is DownloadState.Done || state is DownloadState.Failed) {
                    downloadingId = null
                }
            }
        }
    }

    fun activateModel(model: ModelInfo) {
        if (model.id == activeModel.id || generating || engineLoading) return
        if (!downloader.isReady(model)) return
        scope.launch {
            engineLoading = true
            engine.close()
            activeModel = model
            prefs.edit().putString("active_model_id", model.id).apply()
            val ok = engine.load(downloader.modelFile(model))
            engineLoading = false
            messages.add(
                ChatMessage(
                    fromUser = false,
                    text = if (ok) {
                        "Am trecut pe modelul ${model.shortName}. " +
                            "Răspund în continuare offline, direct pe telefon."
                    } else {
                        "Nu am putut încărca modelul ${model.shortName}. " +
                            "Verifică memoria telefonului și încearcă din nou."
                    }
                )
            )
        }
    }

    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) {
        if (messages.isNotEmpty()) listState.scrollToItem(messages.lastIndex)
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = MaterialTheme.colorScheme.background) {
                DrawerContent(
                    activeModel = activeModel,
                    modelReady = downloadStates[activeModel.id] is DownloadState.Done,
                    conversations = conversations,
                    activeConversationId = activeConversationId,
                    onNewChat = { newChat(); scope.launch { drawerState.close() } },
                    onOpen = { openConversation(it); scope.launch { drawerState.close() } },
                    onDelete = { deleteConversation(it) },
                    onSettings = { showSettings = true; scope.launch { drawerState.close() } },
                    onHelp = { showHelp = true; scope.launch { drawerState.close() } }
                )
            }
        }
    ) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CodeLlmTopBar(
                onMenu = { scope.launch { drawerState.open() } },
                onNewChat = { newChat() }
            )
        },
        // Insets-urile de jos le gestionăm explicit pe Column
        // (navigationBarsPadding + imePadding), ca tastatura să nu
        // acopere câmpul de introducere. Cu targetSdk 36 fereastra e
        // edge-to-edge, deci adjustResize singur nu mai micșorează
        // conținutul; fără imePadding tastatura stă peste input.
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Cardul de stare e compact în sertar (macheta lui Mihai);
            // aici rămâne doar când modelul activ nu e gata, ca
            // descărcarea și progresul să fie mereu accesibile.
            if (downloadStates[activeModel.id] !is DownloadState.Done) {
                ModelDownloadSection(
                    model = activeModel,
                    state = downloadStates[activeModel.id] ?: DownloadState.NotStarted,
                    onDownloadClick = { startDownload(activeModel) },
                    onModelsClick = { showModels = true }
                )
            }

            if (engineLoading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.dp
                    )
                    Text(
                        text = "Se încarcă modelul…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (generating && generationStatus.isNotBlank()) {
                Text(
                    text = generationStatus,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages) { message -> MessageBubble(message) }
            }

            QuickPromptChips(onPromptSelected = { input = it })

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Scrie un mesaj...") },
                    shape = RoundedCornerShape(28.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    maxLines = 4
                )
                IconButton(onClick = {
                    Toast.makeText(context, "Atașamentele vin în curând", Toast.LENGTH_SHORT).show()
                }) {
                    Icon(Icons.Filled.AttachFile, contentDescription = "Atașează (în curând)",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = {
                    Toast.makeText(context, "Dictarea vocală vine în curând", Toast.LENGTH_SHORT).show()
                }) {
                    Icon(Icons.Filled.Mic, contentDescription = "Microfon (în curând)",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FilledIconButton(
                    onClick = {
                        if (generating) {
                            // Doar semnalăm oprirea nativă; NU anulăm jobul
                            // și NU deblocăm UI-ul aici. Altfel awaitClose
                            // ar putea apela nativeStop după pornirea
                            // generării următoare și ar opri-o pe aceea,
                            // iar două generări s-ar suprapune pe mutex.
                            // Starea se resetează în finally, după ce
                            // generarea s-a oprit efectiv (max un token).
                            generationStatus = "Opresc generarea…"
                            engine.stop()
                        } else {
                            val question = input.trim()
                            if (question.isEmpty() || engineLoading) return@FilledIconButton
                            input = ""
                            sendQuestion(question)
                        }
                    },
                    modifier = Modifier.size(56.dp),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (generating) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        contentColor = if (generating) {
                            MaterialTheme.colorScheme.onError
                        } else {
                            MaterialTheme.colorScheme.onPrimary
                        }
                    )
                ) {
                    Icon(
                        imageVector = if (generating) {
                            Icons.Filled.Close
                        } else {
                            Icons.AutoMirrored.Filled.Send
                        },
                        contentDescription = if (generating) "Oprește generarea" else "Trimite"
                    )
                }
            }

            Text(
                text = "Rulează 100% local · Fără internet",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
    }

    if (showModels) {
        AlertDialog(
            onDismissRequest = { showModels = false },
            title = { Text("Modele") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    ModelCatalogSection(
                        activeModel = activeModel,
                        downloadStates = downloadStates,
                        downloadingId = downloadingId,
                        totalRamBytes = totalRamBytes,
                        busy = generating || engineLoading,
                        onDownload = { startDownload(it) },
                        onActivate = { activateModel(it) },
                        onDelete = { model ->
                            if (model.id != activeModel.id && downloadingId != model.id) {
                                if (downloader.delete(model)) downloadStates[model.id] = DownloadState.NotStarted
                            }
                        }
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showModels = false }) { Text("Închide") } }
        )
    }
    if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("Setări") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Model activ: ${activeModel.displayName}")
                    Text("${"%.2f".format(activeModel.sizeGb)} GB · RAM recomandat ${activeModel.recommendedRamGb} GB · ${activeModel.license}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("CODE LLM PRO 0.1.0 · motor llama.cpp · complet offline după descărcarea modelului.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Lungimea răspunsului", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ResponseLength.entries.forEach { option ->
                            FilterChip(
                                selected = responseLength == option,
                                onClick = {
                                    responseLength = option
                                    prefs.edit().putString("response_length", option.id).apply()
                                },
                                label = { Text("${option.label} · ${option.maxTokens}") }
                            )
                        }
                    }
                    Text("Scurt răspunde mai repede; Lung scrie mai mult, " +
                        "plafonat de contextul de 2048 tokeni.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = { showSettings = false; showModels = true }) { Text("Modele") }
                }
            },
            confirmButton = { TextButton(onClick = { showSettings = false }) { Text("Închide") } }
        )
    }
    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            title = { Text("Ajutor") },
            text = {
                Text("1. Descarcă un model o singură dată (Wi-Fi recomandat).\n" +
                    "2. Pune o întrebare de cod; răspunsul vine offline, direct pe telefon.\n" +
                    "3. Butonul X oprește generarea.\n" +
                    "4. Conversațiile se salvează local, în sertarul din stânga; apăsarea lungă șterge o conversație.\n" +
                    "5. Din Setări → Modele poți descărca sau schimba modelul.")
            },
            confirmButton = { TextButton(onClick = { showHelp = false }) { Text("Închide") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodeLlmTopBar(onMenu: () -> Unit, onNewChat: () -> Unit) {
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground
        ),
        navigationIcon = {
            IconButton(onClick = onMenu) {
                Icon(Icons.Filled.Menu, contentDescription = "Meniu conversații")
            }
        },
        title = {
            Column {
                Text(
                    text = buildAnnotatedString {
                        append("CODE LLM ")
                        withStyle(SpanStyle(color = Turquoise)) { append("PRO") }
                    },
                    style = MaterialTheme.typography.titleLarge
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        Modifier.size(8.dp).clip(CircleShape).background(SuccessGreen)
                    )
                    Text(
                        "Offline",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        actions = {
            FilledIconButton(
                onClick = onNewChat,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Chat nou")
            }
        }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DrawerContent(
    activeModel: ModelInfo,
    modelReady: Boolean,
    conversations: List<Conversation>,
    activeConversationId: String?,
    onNewChat: () -> Unit,
    onOpen: (Conversation) -> Unit,
    onDelete: (Conversation) -> Unit,
    onSettings: () -> Unit,
    onHelp: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Code, contentDescription = null, tint = Turquoise, modifier = Modifier.size(26.dp))
            }
            Column {
                Text(
                    text = buildAnnotatedString {
                        append("CODE LLM ")
                        withStyle(SpanStyle(color = Turquoise)) { append("PRO") }
                    },
                    style = MaterialTheme.typography.titleLarge
                )
                Text(activeModel.shortName, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Button(onClick = onNewChat, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Text("  Chat nou")
        }
        Text("ISTORIC CHAT", style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (conversations.isEmpty()) {
                item {
                    Text("Nicio conversație salvată încă.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(conversations, key = { it.id }) { conv ->
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (conv.id == activeConversationId) MaterialTheme.colorScheme.surfaceVariant
                            else Color.Transparent
                        )
                        .combinedClickable(onClick = { onOpen(conv) }, onLongClick = { onDelete(conv) })
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(conv.title, modifier = Modifier.weight(1f), maxLines = 1,
                        style = MaterialTheme.typography.bodyMedium)
                    IconButton(onClick = { onDelete(conv) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.Delete, contentDescription = "Șterge conversația",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    Icons.Filled.CheckCircle, contentDescription = null,
                    tint = if (modelReady) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(28.dp)
                )
                Column {
                    Text(
                        if (modelReady) "Model local verificat" else "Model nedescărcat",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        "${"%.2f".format(activeModel.sizeGb)} GB · llama.cpp · offline",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().clickable { onSettings() }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Filled.Settings, contentDescription = null)
            Text("Setări", style = MaterialTheme.typography.bodyLarge)
        }
        Row(
            modifier = Modifier.fillMaxWidth().clickable { onHelp() }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Filled.HelpOutline, contentDescription = null)
            Text("Ajutor", style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
fun CodeBlockView(language: String, code: String) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0A0F1A))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(language, modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = {
                clipboard.setText(AnnotatedString(code))
                Toast.makeText(context, "Cod copiat", Toast.LENGTH_SHORT).show()
            }) {
                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(" Copiază")
            }
        }
        SelectionContainer {
            Text(
                text = highlightedCode(code, language),
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.horizontalScroll(rememberScrollState())
            )
        }
    }
}

@Composable
fun highlightedCode(code: String, language: String): AnnotatedString {
    val keyword = Color(0xFFF97583)
    val string = Color(0xFF9ECBFF)
    val comment = Color(0xFF8B949E)
    val number = Color(0xFFFFAB70)
    val plain = Color(0xFFE6EDF3)
    return buildAnnotatedString {
        CodeHighlighter.tokenize(code, language).forEach { token ->
            val color = when (token.kind) {
                CodeTokenKind.KEYWORD -> keyword
                CodeTokenKind.STRING -> string
                CodeTokenKind.COMMENT -> comment
                CodeTokenKind.NUMBER -> number
                CodeTokenKind.PLAIN -> plain
            }
            withStyle(SpanStyle(color = color)) { append(token.text) }
        }
    }
}

@Composable
fun QuickPromptChips(onPromptSelected: (String) -> Unit) {
    val prompts = listOf(
        "Explică codul" to "Explică-mi codul următor: ",
        "Corectează eroarea" to "Corectează eroarea din codul următor: ",
        "Scrie o funcție" to "Scrie o funcție Kotlin care "
    )
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(prompts) { (label, template) ->
            AssistChip(
                onClick = { onPromptSelected(template) },
                label = { Text(label) },
                shape = RoundedCornerShape(16.dp),
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    labelColor = MaterialTheme.colorScheme.onSurface
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            )
        }
    }
}

@Composable
fun ModelDownloadSection(
    model: ModelInfo,
    state: DownloadState,
    onDownloadClick: () -> Unit,
    onModelsClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (state) {
                is DownloadState.Done -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = SuccessGreen,
                            modifier = Modifier.size(36.dp)
                        )
                        Column {
                            Text(
                                text = "Model descărcat și verificat",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${model.shortName} · " +
                                    "${"%.2f".format(model.sizeGb)} GB · rulează local",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                else -> {
                    Text(
                        text = "Model activ: ${model.displayName}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Descărcare unică de ${"%.2f".format(model.sizeGb)} GB " +
                            "de pe Hugging Face. " +
                            "După aceea aplicația funcționează complet offline.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            when (state) {
                is DownloadState.NotStarted -> {
                    Button(onClick = onDownloadClick) { Text("Descarcă modelul") }
                }
                is DownloadState.Downloading -> {
                    LinearProgressIndicator(
                        progress = { state.fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Text(
                        text = "${formatMb(state.downloadedBytes)} / " +
                            "${formatMb(state.totalBytes)} MB " +
                            "(${(state.fraction * 100).toInt()}%)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                is DownloadState.Verifying -> {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Text(
                        "Verific fișierul (SHA-256)…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                is DownloadState.Done -> {
                    Text(
                        text = "Motorul llama.cpp răspunde offline, direct pe telefon.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
            OutlinedButton(onClick = onModelsClick) { Text("Modele") }
        }
    }
}

@Composable
fun ModelCatalogSection(
    activeModel: ModelInfo,
    downloadStates: Map<String, DownloadState>,
    downloadingId: String?,
    totalRamBytes: Long,
    busy: Boolean,
    onDownload: (ModelInfo) -> Unit,
    onActivate: (ModelInfo) -> Unit,
    onDelete: (ModelInfo) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Modele disponibile offline",
            style = MaterialTheme.typography.titleMedium
        )
        ModelCatalog.models.forEach { model ->
            val state = downloadStates[model.id] ?: DownloadState.NotStarted
            val isActive = model.id == activeModel.id
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(
                    1.dp,
                    if (isActive) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = model.displayName +
                            if (isActive) " · activ" else "",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = model.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${"%.2f".format(model.sizeGb)} GB · " +
                            "RAM recomandat ${model.recommendedRamGb} GB · " +
                            model.license,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (ModelCatalog.exceedsDeviceRam(model, totalRamBytes)) {
                        Text(
                            text = "Atenție: telefonul are mai puțină RAM " +
                                "decât cei ${model.recommendedRamGb} GB recomandați; " +
                                "modelul poate fi închis de sistem din lipsă de memorie.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    when (state) {
                        is DownloadState.Downloading -> {
                            LinearProgressIndicator(
                                progress = { state.fraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                            Text(
                                text = "${formatMb(state.downloadedBytes)} / " +
                                    "${formatMb(state.totalBytes)} MB " +
                                    "(${(state.fraction * 100).toInt()}%)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        is DownloadState.Verifying -> Text(
                            "Verific fișierul (SHA-256)…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        is DownloadState.Failed -> Text(
                            text = "Descărcarea a eșuat: ${state.message}",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                        else -> Unit
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        when {
                            isActive && state is DownloadState.Done -> Text(
                                "Model activ",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            state is DownloadState.Done -> Button(
                                onClick = { onActivate(model) },
                                enabled = !busy
                            ) { Text("Activează") }
                            downloadingId == model.id -> Text(
                                "Se descarcă…",
                                style = MaterialTheme.typography.labelLarge
                            )
                            else -> Button(
                                onClick = { onDownload(model) },
                                enabled = downloadingId == null
                            ) {
                                Text(
                                    if (state is DownloadState.Failed) "Reîncearcă"
                                    else "Descarcă"
                                )
                            }
                        }
                        if (!isActive && state is DownloadState.Done) {
                            TextButton(
                                onClick = { onDelete(model) },
                                enabled = downloadingId != model.id
                            ) { Text("Șterge") }
                        }
                    }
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
        if (message.fromUser) {
            Box(
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .clip(
                        RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomStart = 18.dp,
                            bottomEnd = 6.dp
                        )
                    )
                    .background(
                        Brush.linearGradient(colors = listOf(TurquoiseDark, Turquoise))
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = message.text,
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Medium,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(0.92f),
                shape = RoundedCornerShape(
                    topStart = 18.dp,
                    topEnd = 18.dp,
                    bottomStart = 6.dp,
                    bottomEnd = 18.dp
                ),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CodeBlockParser.parse(message.text).forEach { segment ->
                        when (segment) {
                            is MessageSegment.Text -> SelectionContainer {
                                Text(segment.text, style = MaterialTheme.typography.bodyMedium)
                            }
                            is MessageSegment.Code -> CodeBlockView(segment.language, segment.code)
                        }
                    }
                }
            }
        }
    }
}

private fun formatMb(bytes: Long): String = "%.0f".format(bytes / 1_000_000.0)
