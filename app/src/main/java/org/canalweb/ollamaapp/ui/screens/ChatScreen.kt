package org.canalweb.ollamaapp.ui.screens

import android.app.Application
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.lifecycle.ViewModelProvider
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import java.io.File
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.model.MarkdownTypography
import com.mikepenz.markdown.model.markdownDimens
import androidx.compose.ui.text.TextLinkStyles
import org.canalweb.ollamaapp.data.database.MessageEntity
import org.canalweb.ollamaapp.utils.FileUtils
import org.canalweb.ollamaapp.utils.HtmlRenderer
import org.canalweb.ollamaapp.ui.viewmodels.ChatViewModel
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.res.stringResource
import org.canalweb.ollamaapp.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    chatId: Long,
    onNavigateBack: () -> Unit = {},
    onStreamingChanged: (Boolean) -> Unit = {},
    onTitleChanged: (String) -> Unit = {},
    onDeleteChat: () -> Unit = {}
) {
    val application = LocalContext.current.applicationContext as Application
    val viewModel: ChatViewModel = viewModel(
        key = "chat_$chatId",
        factory = ViewModelProvider.AndroidViewModelFactory.getInstance(application)
    )
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val isStreaming by viewModel.isStreaming.collectAsStateWithLifecycle()
    val streamingContent by viewModel.streamingContent.collectAsStateWithLifecycle()
    val streamingThinking by viewModel.streamingThinking.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val isResearching by viewModel.isResearching.collectAsStateWithLifecycle()
    val agentToolCalls by viewModel.agentToolCalls.collectAsStateWithLifecycle()
    val agentStatus by viewModel.agentStatus.collectAsStateWithLifecycle()
    val tokenCount by viewModel.tokenCount.collectAsStateWithLifecycle()
    val chatTitle by viewModel.chatTitle.collectAsStateWithLifecycle()
    val thinkingLevel by viewModel.thinkingLevel.collectAsStateWithLifecycle()
    val availableThinkingLevels by viewModel.availableThinkingLevels.collectAsStateWithLifecycle()
    val visionToolCall by viewModel.visionToolCall.collectAsStateWithLifecycle()
    val retryStatus by viewModel.retryStatus.collectAsStateWithLifecycle()
    val isGeneratingTitle by viewModel.isGeneratingTitle.collectAsStateWithLifecycle()
    val isCompacting by viewModel.isCompacting.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var messageText by remember { mutableStateOf("") }
    var selectedFileUri by remember { mutableStateOf<Uri?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showAttachmentDialog by remember { mutableStateOf(false) }
    var cameraTempUri by remember { mutableStateOf<Uri?>(null) }
    var selectedFileName by remember { mutableStateOf<String?>(null) }
    val heightCache = remember(chatId) { mutableMapOf<String, Int>() }

    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val isAtBottom by remember {
        derivedStateOf {
            if (listState.layoutInfo.totalItemsCount == 0) true
            else !listState.canScrollForward
        }
    }

    var followContent by remember { mutableStateOf(true) }

    // Recompute followContent whenever scrolling stops: follow only if at the very bottom
    LaunchedEffect(Unit) {
        snapshotFlow { listState.isScrollInProgress }
            .collect { isScrolling ->
                if (!isScrolling) {
                    followContent = !listState.canScrollForward
                }
            }
    }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        selectedFileUri = uri
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) selectedFileUri = cameraTempUri
        cameraTempUri = null
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            cameraTempUri?.let { cameraLauncher.launch(it) }
        }
    }

    fun launchCamera() {
        val photoFile = File(context.cacheDir, "photo_${System.currentTimeMillis()}.jpg")
        photoFile.parentFile?.mkdirs()
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
        cameraTempUri = uri
        cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
    }

    LaunchedEffect(chatId) {
        viewModel.loadChat(chatId)
    }

    LaunchedEffect(isStreaming) { onStreamingChanged(isStreaming) }
    LaunchedEffect(chatTitle) { onTitleChanged(chatTitle) }

    LaunchedEffect(selectedFileUri) {
        selectedFileName = selectedFileUri?.let { FileUtils.getFileName(context, it) }
    }

    LaunchedEffect(error) {
        error?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearError()
        }
    }

    // Auto-scroll when following content (skip if user is mid-scroll to avoid jank)
    LaunchedEffect(messages.size, streamingContent) {
        if (followContent && !listState.isScrollInProgress && (messages.isNotEmpty() || isStreaming)) {
            val totalItems = listState.layoutInfo.totalItemsCount
            if (totalItems > 0) {
                listState.animateScrollToItem(totalItems - 1)
                val last = listState.layoutInfo.visibleItemsInfo.find { it.index == totalItems - 1 }
                if (last != null) {
                    val extra = last.offset + last.size - listState.layoutInfo.viewportEndOffset
                    if (extra > 0) listState.animateScrollBy(extra.toFloat())
                }
            }
        }
    }

    // Initial scroll to bottom when opening an existing chat
    var hasDoneInitialScroll by remember { mutableStateOf(false) }
    LaunchedEffect(messages.size) {
        if (!hasDoneInitialScroll && messages.isNotEmpty() && !isStreaming) {
            hasDoneInitialScroll = true
            kotlinx.coroutines.delay(50)
            val totalItems = listState.layoutInfo.totalItemsCount
            if (totalItems > 0) {
                listState.scrollToItem(totalItems - 1)
            }
        }
    }

    CompositionLocalProvider(LocalMessageHeightCache provides heightCache) {
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(chatTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            stringResource(R.string.messages_count, messages.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.Menu, contentDescription = stringResource(R.string.menu))
                    }
                },
                actions = {
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = stringResource(R.string.delete_content_description),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { message ->
                    MessageBubble(message = message)
                }

                if (isResearching || agentToolCalls.isNotEmpty()) {
                    item(key = "agent_research") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isResearching) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = agentStatus.ifBlank { stringResource(R.string.agent_search_label) },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (!isResearching && agentToolCalls.isNotEmpty()) {
                                Text(
                                    text = stringResource(R.string.search_done),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                            }
                            agentToolCalls.forEach { group ->
                                ToolExecutionCard(
                                    toolName = group.search.name,
                                    argument = group.search.argument,
                                    isComplete = group.search.isComplete,
                                    isNested = false
                                )
                                group.fetches.forEach { etc ->
                                    ToolExecutionCard(
                                        toolName = etc.name,
                                        argument = etc.argument,
                                        isComplete = etc.isComplete,
                                        isNested = true
                                    )
                                }
                            }
                        }
                    }
                }

                if (visionToolCall != null) {
                    item(key = "vision_analysis") {
                        VisionAnalysisCard(visionToolCall!!)
                    }
                }

                if (isCompacting) {
                    item(key = "compaction") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.compacting),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (isGeneratingTitle) {
                    item(key = "title_generation") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.generating_title),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (isStreaming && streamingContent.isNotEmpty()) {
                    item(key = "streaming") {
                        StreamingBubble(
                            content = streamingContent,
                            thinking = streamingThinking
                        )
                    }
                }

                if (isStreaming && streamingContent.isEmpty()) {
                    item(key = "streaming_wait") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (streamingThinking.isNotEmpty()) stringResource(R.string.ai_thinking) else stringResource(R.string.ai_writing),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val rs = retryStatus
                                if (rs != null) {
                                    Text(
                                        text = stringResource(R.string.retry_status, rs.attempt, rs.maxRetries, rs.delayRemainingMs / 1000),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    selectedFileUri?.let { uri ->
                        val mimeType = remember(uri.toString()) { context.contentResolver.getType(uri) }
                        val isImagePreview = mimeType?.startsWith("image/") == true
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isImagePreview) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(uri)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = stringResource(R.string.preview),
                                    modifier = Modifier.size(72.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            } else {
                                Icon(
                                    Icons.Default.AttachFile,
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    selectedFileName ?: stringResource(R.string.file_label),
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            TextButton(onClick = { selectedFileUri = null }) {
                                Text(stringResource(R.string.remove))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { showAttachmentDialog = true }) {
                            Icon(Icons.Default.AttachFile, contentDescription = stringResource(R.string.attach_file))
                        }

                        OutlinedTextField(
                            value = messageText,
                            onValueChange = { messageText = it },
                            placeholder = { Text(stringResource(R.string.message_placeholder)) },
                            modifier = Modifier.weight(1f),
                            maxLines = 4,
                            shape = RoundedCornerShape(24.dp)
                        )

                        IconButton(
                            onClick = {
                                if (messageText.isNotBlank()) {
                                    viewModel.sendMessage(messageText, selectedFileUri)
                                    messageText = ""
                                    selectedFileUri = null
                                    keyboardController?.hide()
                                }
                            },
                            enabled = messageText.isNotBlank() && !isLoading
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            } else {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.send))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (availableThinkingLevels.size > 1) {
                            val displayLevel = thinkingLevel.ifBlank { "none" }
                            Text(
                                text = displayLevel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clickable { viewModel.cycleThinkingLevel() }
                                    .background(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    )
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        } else {
                            Spacer(modifier = Modifier)
                        }
                        Text(
                            text = tokenCount.formatDisplay(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (!isAtBottom && messages.isNotEmpty()) {
            FloatingActionButton(
                onClick = {
                    followContent = true
                    scope.launch {
                        val totalItems = listState.layoutInfo.totalItemsCount
                        if (totalItems > 0) {
                            listState.animateScrollToItem(totalItems - 1)
                            val last = listState.layoutInfo.visibleItemsInfo.find { it.index == totalItems - 1 }
                            if (last != null) {
                                val extra = last.offset + last.size - listState.layoutInfo.viewportEndOffset
                                if (extra > 0) listState.animateScrollBy(extra.toFloat())
                            }
                        }
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 160.dp)
                    .size(40.dp),
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            ) {
                Icon(
                    Icons.Filled.KeyboardDoubleArrowDown,
                    contentDescription = stringResource(R.string.scroll_to_bottom),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (showDeleteDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteDialog = false },
                title = { Text(stringResource(R.string.delete_chat_dialog_title)) },
                text = { Text(stringResource(R.string.delete_chat_dialog_message)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            viewModel.deleteChat()
                            showDeleteDialog = false
                            onDeleteChat()
                            onNavigateBack()
                        }
                    ) {
                        Text(stringResource(R.string.delete_confirm), color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteDialog = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            )
        }

        if (showAttachmentDialog) {
            AlertDialog(
                onDismissRequest = { showAttachmentDialog = false },
                title = { Text(stringResource(R.string.attach_dialog_title)) },
                text = {
                    Column {
                        TextButton(
                            onClick = {
                                showAttachmentDialog = false
                                launchCamera()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.camera_label))
                            }
                        }
                        TextButton(
                            onClick = {
                                showAttachmentDialog = false
                                filePicker.launch("image/*")
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.gallery))
                            }
                        }
                        TextButton(
                            onClick = {
                                showAttachmentDialog = false
                                filePicker.launch("*/*")
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.files))
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { showAttachmentDialog = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            )
        }
        }
    }
    }
}

@Composable
fun smallerHeadingsTypography(): MarkdownTypography {
    val typo = MaterialTheme.typography
    val primary = MaterialTheme.colorScheme.primary
    return remember(typo, primary) {
        object : MarkdownTypography {
            override val text = typo.bodyLarge
            override val h1 = typo.headlineSmall
            override val h2 = typo.titleLarge
            override val h3 = typo.titleMedium
            override val h4 = typo.titleSmall
            override val h5 = typo.bodyLarge
            override val h6 = typo.bodyLarge
            override val code = typo.bodyLarge
            override val inlineCode = typo.bodyLarge
            override val quote = typo.bodyLarge
            override val paragraph = typo.bodyLarge
            override val ordered = typo.bodyLarge
            override val bullet = typo.bodyLarge
            override val list = typo.bodyLarge
            override val link = typo.bodyLarge
            override val textLink = TextLinkStyles(style = androidx.compose.ui.text.SpanStyle(color = primary))
        }
    }
}

@Composable
fun RichContent(content: String, cacheKey: String? = null) {
    val hasLatex = remember(content) { HtmlRenderer.containsLatex(content) }
    if (hasLatex) {
        val isDarkTheme = isSystemInDarkTheme()
        MessageWebView(
            markdownContent = content,
            isDarkTheme = isDarkTheme,
            cacheKey = cacheKey,
        )
    } else {
        val typography = smallerHeadingsTypography()
        SelectionContainer {
            Markdown(content, typography = typography)
        }
    }
}

@Composable
fun StreamingBubble(content: String, thinking: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                if (thinking.isNotBlank()) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer
                        )
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text(
                                text = stringResource(R.string.thinking_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = thinking,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
                // Always use WebView for streaming to avoid mid-stream switch
                // when LaTeX delimiters appear partway through
                val isDarkTheme = isSystemInDarkTheme()
                MessageWebView(
                    markdownContent = content,
                    isDarkTheme = isDarkTheme,
                )
            }
        }
    }
}

@Composable
fun MessageBubble(message: MessageEntity) {
    val isUser = message.role == "user"
    val isTool = message.role == "tool"
    val hasToolCalls = message.toolCalls != null

    // Hide raw tool result messages
    if (isTool) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        if (hasToolCalls) {
            // Compact tool call summary card
            ToolCallSummaryCard(message = message)
        } else {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isUser) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ),
                modifier = if (isUser) Modifier.widthIn(max = 320.dp) else Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    if (message.hasFile && message.fileUri != null) {
                        val uri = Uri.parse(message.fileUri)
                        if (message.fileType?.startsWith("image/") == true) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(uri)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = stringResource(R.string.image_sent),
                                modifier = Modifier
                                    .widthIn(max = 250.dp)
                                    .heightIn(max = 250.dp)
                            )
                        } else {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                                )
                            ) {
                                Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(message.fileName ?: uri.lastPathSegment ?: stringResource(R.string.file_label))
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    if (message.content.isNotBlank()) {
                        if (isUser) {
                            val typography = smallerHeadingsTypography()
                            SelectionContainer {
                                Markdown(message.content, typography = typography)
                            }
                        } else {
                            RichContent(message.content, cacheKey = "msg_${message.id}")
                        }
                    }

                    message.thinking?.let { thinking ->
                        if (thinking.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer
                                )
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text(
                                        text = stringResource(R.string.thinking_label),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    Text(
                                        text = thinking,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val gson = com.google.gson.Gson()

@Composable
fun ToolCallSummaryCard(message: MessageEntity) {
    val toolCallsJson = message.toolCalls ?: return
    val toolCalls = remember(toolCallsJson) {
        try {
            gson.fromJson(
                toolCallsJson,
                Array<org.canalweb.ollamaapp.data.api.ToolCall>::class.java
            ).toList()
        } catch (e: Exception) {
            null
        }
    } ?: return

    Column(
        modifier = Modifier.widthIn(max = 320.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        toolCalls.forEach { tc ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = when (tc.function.name) {
                            "web_search" -> Icons.Default.Search
                            "web_fetch" -> Icons.Default.Description
                            else -> Icons.Default.Search
                        },
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = when (tc.function.name) {
                                "web_search" -> stringResource(R.string.web_search_label)
                                "web_fetch" -> stringResource(R.string.web_fetch_label)
                                else -> tc.function.name
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        val arg = try {
                            val args = gson.fromJson(
                                tc.function.arguments,
                                Map::class.java
                            ) as Map<String, Any>
                            when (tc.function.name) {
                                "web_search" -> args["query"] as? String ?: ""
                                "web_fetch" -> (args["url"] as? String)?.let {
                                    if (it.length > 50) it.take(47) + "..." else it
                                } ?: ""
                                else -> tc.function.arguments.take(60)
                            }
                        } catch (e: Exception) {
                            ""
                        }
                        if (arg.isNotBlank()) {
                            Text(
                                text = arg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ToolExecutionCard(toolName: String, argument: String, isComplete: Boolean, isNested: Boolean = false) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        ),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isNested) Modifier.padding(start = 24.dp) else Modifier)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isComplete) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = androidx.compose.ui.graphics.Color(0xFF4CAF50)
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = when (toolName) {
                        "web_search" -> "Recherche web"
                        "web_fetch" -> "Web fetch"
                        else -> toolName
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = argument,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
fun VisionAnalysisCard(state: org.canalweb.ollamaapp.ui.viewmodels.VisionToolState) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (state.isComplete) {
                Icon(
                    imageVector = if (state.error) Icons.Default.SearchOff else Icons.Default.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = if (state.error) MaterialTheme.colorScheme.error
                           else androidx.compose.ui.graphics.Color(0xFF4CAF50)
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            // Image thumbnail
            if (state.imageUri.isNotBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(Uri.parse(state.imageUri))
                        .crossfade(true)
                        .build(),
                    contentDescription = stringResource(R.string.preview),
                    modifier = Modifier
                        .size(64.dp)
                        .padding(end = 8.dp),
                    clipToBounds = true
                )
            }
            Column {
                Text(
                    text = stringResource(R.string.image_analysis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = state.query,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                )
            }
        }
    }
}