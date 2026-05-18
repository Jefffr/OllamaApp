package org.canalweb.ollamaapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import org.canalweb.ollamaapp.R
import org.canalweb.ollamaapp.data.ThinkingCapabilities
import org.canalweb.ollamaapp.ui.viewmodels.ModelManagementViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelManagementScreen(
    onNavigateBack: () -> Unit = {}
) {
    val viewModel: ModelManagementViewModel = viewModel()
    val models by viewModel.models.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val researchModelId by viewModel.researchModelId.collectAsStateWithLifecycle()
    val visionModelId by viewModel.visionModelId.collectAsStateWithLifecycle()

    var researchDropdownExpanded by remember { mutableStateOf(false) }
    var researchSearch by remember { mutableStateOf("") }
    var visionDropdownExpanded by remember { mutableStateOf(false) }
    var visionSearch by remember { mutableStateOf("") }
    val filteredResearchModels = models.filter { it.id.contains(researchSearch, ignoreCase = true) }
    val filteredVisionModels = models.filter { it.id.contains(visionSearch, ignoreCase = true) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.manage_models)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.refreshModels() }, enabled = !isLoading) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.refresh))
                        }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Agent de recherche section
            item {
                Card {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.research_agent_model),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = stringResource(R.string.research_agent_model_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        val sameAsConversation = stringResource(R.string.same_as_conversation)
                        val selectedLabel = if (researchModelId.isBlank()) sameAsConversation else researchModelId

                        ExposedDropdownMenuBox(
                            expanded = researchDropdownExpanded,
                            onExpandedChange = { researchDropdownExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = selectedLabel,
                                onValueChange = {},
                                readOnly = true,
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = researchDropdownExpanded) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors()
                            )
                            ExposedDropdownMenu(
                                expanded = researchDropdownExpanded,
                                onDismissRequest = { researchDropdownExpanded = false }
                            ) {
                                OutlinedTextField(
                                    value = researchSearch,
                                    onValueChange = { researchSearch = it },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    placeholder = { Text(stringResource(R.string.filter_hint)) },
                                    singleLine = true
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.same_as_conversation)) },
                                    onClick = {
                                        viewModel.updateResearchModelId("")
                                        researchDropdownExpanded = false
                                        researchSearch = ""
                                    }
                                )
                                filteredResearchModels.forEach { model ->
                                    DropdownMenuItem(
                                        text = { Text(model.id) },
                                        onClick = {
                                            viewModel.updateResearchModelId(model.id)
                                            researchDropdownExpanded = false
                                            researchSearch = ""
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Modèle de vision fallback
            item {
                Card {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.vision_fallback_model),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = stringResource(R.string.vision_fallback_model_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        val selectedLabel = visionModelId

                        ExposedDropdownMenuBox(
                            expanded = visionDropdownExpanded,
                            onExpandedChange = { visionDropdownExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = selectedLabel,
                                onValueChange = {},
                                readOnly = true,
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = visionDropdownExpanded) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors()
                            )
                            ExposedDropdownMenu(
                                expanded = visionDropdownExpanded,
                                onDismissRequest = { visionDropdownExpanded = false }
                            ) {
                                OutlinedTextField(
                                    value = visionSearch,
                                    onValueChange = { visionSearch = it },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    placeholder = { Text(stringResource(R.string.filter_hint)) },
                                    singleLine = true
                                )
                                filteredVisionModels.forEach { model ->
                                    DropdownMenuItem(
                                        text = { Text(model.id) },
                                        onClick = {
                                            viewModel.updateVisionModelId(model.id)
                                            visionDropdownExpanded = false
                                            visionSearch = ""
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section header
            item {
                Text(
                    text = stringResource(R.string.available_models),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                )
            }

            // Model list
            items(models) { model ->
                Card {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = model.id,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                if (model.id == researchModelId) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        Icons.Default.Star,
                                        contentDescription = stringResource(R.string.research_agent_cd),
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (model.id == visionModelId) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        Icons.Default.Star,
                                        contentDescription = stringResource(R.string.vision_model_cd),
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            val contextPresets = listOf(
                                32_000 to stringResource(R.string.context_size_k, 32),
                                128_000 to stringResource(R.string.context_size_k, 128),
                                200_000 to stringResource(R.string.context_size_k, 200),
                                256_000 to stringResource(R.string.context_size_k, 256),
                                1_000_000 to stringResource(R.string.context_size_m, 1)
                            )

                            val thinkingLevels = ThinkingCapabilities.getLevels(model.id)
                            val thinkingLabel: String = model.thinkingLevel.ifBlank { "none" }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                var contextExpanded by remember { mutableStateOf(false) }
                                var contextText by remember(model.id, model.contextSize) {
                                    mutableStateOf(model.contextSize.toString())
                                }

                                ExposedDropdownMenuBox(
                                    expanded = contextExpanded,
                                    onExpandedChange = { contextExpanded = it }
                                ) {
                                    OutlinedTextField(
                                        value = contextText,
                                        onValueChange = { input ->
                                            if (input.all { it.isDigit() } && input.length <= 10) {
                                                contextText = input
                                                input.toIntOrNull()?.let { value ->
                                                    if (value > 0) viewModel.updateModelContextSize(model.id, value)
                                                }
                                            }
                                        },
                                        label = { Text(stringResource(R.string.context)) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Number,
                                            imeAction = ImeAction.Done
                                        ),
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = contextExpanded) },
                                        modifier = Modifier
                                            .width(110.dp)
                                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                                        textStyle = MaterialTheme.typography.bodySmall
                                    )
                                    ExposedDropdownMenu(
                                        expanded = contextExpanded,
                                        onDismissRequest = { contextExpanded = false }
                                    ) {
                                        contextPresets.forEach { (value, label) ->
                                            DropdownMenuItem(
                                                text = { Text(label) },
                                                onClick = {
                                                    contextText = value.toString()
                                                    viewModel.updateModelContextSize(model.id, value)
                                                    contextExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }

                                var thinkExpanded by remember { mutableStateOf(false) }

                                ExposedDropdownMenuBox(
                                    expanded = thinkExpanded,
                                    onExpandedChange = { thinkExpanded = it }
                                ) {
                                    OutlinedTextField(
                                        value = thinkingLabel,
                                        onValueChange = {},
                                        readOnly = true,
                                        singleLine = true,
                                        label = { Text(stringResource(R.string.thinking_label)) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.Psychology,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = thinkExpanded) },
                                        modifier = Modifier
                                            .width(140.dp)
                                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                                        textStyle = MaterialTheme.typography.bodySmall
                                    )
                                    ExposedDropdownMenu(
                                        expanded = thinkExpanded,
                                        onDismissRequest = { thinkExpanded = false }
                                    ) {
                                        thinkingLevels.forEach { level ->
                                            DropdownMenuItem(
                                                text = { Text(level) },
                                                onClick = {
                                                    viewModel.updateModelThinkingLevel(model.id, level)
                                                    thinkExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Switch(
                            checked = model.enabled,
                            onCheckedChange = { viewModel.toggleModel(model.id, it) }
                        )
                    }
                }
            }
        }
    }
}
