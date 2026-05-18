package org.canalweb.ollamaapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import org.canalweb.ollamaapp.R
import org.canalweb.ollamaapp.data.ModelDefaults
import org.canalweb.ollamaapp.data.database.ModelEntity
import org.canalweb.ollamaapp.ui.viewmodels.ModelSelectionViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelSelectionScreen(
    onNavigateBack: () -> Unit = {},
    onChatCreated: (chatId: Long) -> Unit = {}
) {
    val viewModel: ModelSelectionViewModel = viewModel()
    val models by viewModel.models.collectAsStateWithLifecycle()
    val displayModels by viewModel.displayModels.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.select_model)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                error != null -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            stringResource(R.string.error_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            error ?: "",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Button(onClick = { viewModel.loadModels() }) {
                            Text(stringResource(R.string.retry))
                        }
                    }
                }
                models.isEmpty() -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            stringResource(R.string.no_models),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            stringResource(R.string.check_api_key),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                else -> {
                    var contextDialogModel by remember { mutableStateOf<ModelEntity?>(null) }

                    // Context size dialog
                    contextDialogModel?.let { model ->
                        val maxContext = ModelDefaults.getContextSize(model.id)
                        val presets = buildList {
                            var size = maxContext
                            while (size >= 2_000) {
                                add(size)
                                size /= 2
                            }
                        }
                        var contextSize by remember(model.id) { mutableStateOf(model.contextSize.toString()) }
                        var dropdownExpanded by remember { mutableStateOf(false) }
                        AlertDialog(
                            onDismissRequest = { contextDialogModel = null },
                            title = { Text(model.id) },
                            text = {
                                Column {
                                    Text(
                                        text = stringResource(R.string.context_for_conversation),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    ExposedDropdownMenuBox(
                                        expanded = dropdownExpanded,
                                        onExpandedChange = { dropdownExpanded = it }
                                    ) {
                                        OutlinedTextField(
                                            value = contextSize,
                                            onValueChange = { input ->
                                                if (input.all { it.isDigit() } || input.isEmpty()) {
                                                    contextSize = input
                                                }
                                            },
                                            label = { Text(stringResource(R.string.tokens)) },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Number,
                                                imeAction = ImeAction.Done
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .menuAnchor(),
                                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) }
                                        )
                                        ExposedDropdownMenu(
                                            expanded = dropdownExpanded,
                                            onDismissRequest = { dropdownExpanded = false }
                                        ) {
                                            presets.forEach { preset ->
                                                val label = if (preset >= 1_000_000) "${preset / 1_000_000}M"
                                                else "${preset / 1_000}K"
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            "$label (${preset.formatWithSpaces()})",
                                                            style = MaterialTheme.typography.bodyMedium
                                                        )
                                                    },
                                                    onClick = {
                                                        contextSize = preset.toString()
                                                        dropdownExpanded = false
                                                    },
                                                    trailingIcon = {
                                                        if (preset == maxContext) {
                                                            Text(
                                                                stringResource(R.string.max),
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.primary
                                                            )
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    contextDialogModel = null
                                    val size = contextSize.toIntOrNull() ?: model.contextSize
                                    viewModel.createChat(model.id, size) { chatId ->
                                        onChatCreated(chatId)
                                    }
                                }) {
                                    Text(stringResource(R.string.create))
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { contextDialogModel = null }) {
                                    Text(stringResource(R.string.cancel))
                                }
                            }
                        )
                    }

                    // Search field
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { viewModel.updateSearchQuery(it) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        placeholder = { Text(stringResource(R.string.search_model_hint)) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true
                    )

                    LazyColumn {
                        items(displayModels) { model ->
                            val info = ModelDefaults.getInfo(model.id)
                            ModelItem(
                                modelName = model.id,
                                contextSize = info.contextSize,
                                supportsVision = info.supportsVision,
                                onClick = { contextDialogModel = model }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ModelItem(
    modelName: String,
    contextSize: Int,
    supportsVision: Boolean,
    onClick: () -> Unit
) {
    val contextLabel = if (contextSize >= 1_000_000) "${contextSize / 1_000_000}M"
    else "${contextSize / 1_000}K"

    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Psychology,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = modelName,
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.context_label, contextLabel),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (supportsVision) {
                        Icon(
                            imageVector = Icons.Default.Image,
                            contentDescription = stringResource(R.string.vision),
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.vision),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

private fun Int.formatWithSpaces(): String {
    val raw = this.toString()
    return raw.reversed().chunked(3).joinToString(" ").reversed()
}