package com.danielsalas.reflectorai.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.hilt.navigation.compose.hiltViewModel
import com.danielsalas.reflectorai.R
import com.danielsalas.reflectorai.util.AppLanguage
import com.danielsalas.reflectorai.util.PermissionsManager

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val indexedItemCount by viewModel.indexedItemCount.collectAsState(initial = 0)
    val indexingStatus by viewModel.indexingStatus.collectAsState()
    val creatureDna by viewModel.creatureDna.collectAsState(initial = null)
    val availableSpeechVoices by viewModel.availableSpeechVoices.collectAsState()
    val selectedSpeechVoiceId by viewModel.selectedSpeechVoiceId.collectAsState()
    val assistantSettings by viewModel.assistantSettings.collectAsState()
    val assistantStatus by viewModel.assistantStatus.collectAsState()
    val isPreparingLocalModel by viewModel.isPreparingLocalModel.collectAsState()
    val speechVoiceStatus by viewModel.speechVoiceStatus.collectAsState()
    var name by remember { mutableStateOf("") }
    var activationPhrase by remember { mutableStateOf("") }
    var pronoun by remember { mutableStateOf("elle") }
    var selectedLanguage by remember { mutableStateOf(AppLanguage.selectedTag()) }
    var languageMenuExpanded by remember { mutableStateOf(false) }
    var speechVoiceMenuExpanded by remember { mutableStateOf(false) }
    var aiEndpoint by remember { mutableStateOf("") }
    var aiModel by remember { mutableStateOf("") }
    var aiApiKey by remember { mutableStateOf("") }
    var cloudFallbackEnabled by remember { mutableStateOf(false) }

    LaunchedEffect(creatureDna) {
        creatureDna?.let {
            name = it.name
            activationPhrase = it.activationPhrase
            pronoun = it.identityPronoun
        }
    }
    LaunchedEffect(assistantSettings) {
        aiEndpoint = assistantSettings.endpoint
        aiModel = assistantSettings.model
        cloudFallbackEnabled = assistantSettings.cloudFallbackEnabled
    }

    val indexingPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.indexPersonalData()
    }

    Column(
        modifier = Modifier.padding(16.dp).fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium)

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.settings_name)) }
        )
        OutlinedTextField(
            value = activationPhrase,
            onValueChange = { activationPhrase = it },
            label = { Text(stringResource(R.string.settings_activation_phrase)) }
        )

        Text(stringResource(R.string.settings_pronoun))
        Row {
            listOf(
                "el" to R.string.pronoun_he,
                "ella" to R.string.pronoun_she,
                "elle" to R.string.pronoun_they
            ).forEach { (option, label) ->
                RadioButton(selected = pronoun == option, onClick = { pronoun = option })
                Text(stringResource(label))
            }
        }

        Button(onClick = { viewModel.updateSettings(name, activationPhrase, pronoun) }) {
            Text(stringResource(R.string.settings_save))
        }

        Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleMedium)
        Box {
            Button(onClick = { languageMenuExpanded = true }) {
                val languageLabel = if (selectedLanguage.isBlank()) {
                    stringResource(R.string.language_auto)
                } else {
                    AppLanguage.labelFor(selectedLanguage)
                }
                Text(languageLabel)
            }
            DropdownMenu(
                expanded = languageMenuExpanded,
                onDismissRequest = { languageMenuExpanded = false }
            ) {
                AppLanguage.options.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (option.tag.isBlank()) {
                                    stringResource(R.string.language_auto)
                                } else {
                                    option.label
                                }
                            )
                        },
                        onClick = {
                            selectedLanguage = option.tag
                            languageMenuExpanded = false
                            viewModel.setLanguage(option.tag)
                        }
                    )
                }
            }
        }
        Text(stringResource(R.string.voice_selection_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.voice_selection_description))
        Box {
            OutlinedButton(
                enabled = availableSpeechVoices.isNotEmpty(),
                onClick = { speechVoiceMenuExpanded = true }
            ) {
                Text(
                    availableSpeechVoices.firstOrNull { it.id == selectedSpeechVoiceId }?.name
                        ?: stringResource(R.string.voice_selection_unavailable)
                )
            }
            DropdownMenu(
                expanded = speechVoiceMenuExpanded,
                onDismissRequest = { speechVoiceMenuExpanded = false }
            ) {
                availableSpeechVoices.forEach { voice ->
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Text("${voice.name} · ${voice.localeLabel}")
                                if (voice.requiresNetwork) {
                                    Text(" · ${stringResource(R.string.voice_requires_network)}")
                                }
                            }
                        },
                        onClick = {
                            speechVoiceMenuExpanded = false
                            viewModel.selectSpeechVoice(voice.id)
                        }
                    )
                }
            }
        }
        OutlinedButton(
            enabled = availableSpeechVoices.isNotEmpty(),
            onClick = viewModel::previewSpeechVoice
        ) {
            Text(stringResource(R.string.voice_preview))
        }
        speechVoiceStatus?.let { Text(it) }

        Spacer(modifier = Modifier.height(12.dp))
        Text(stringResource(R.string.settings_data_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.settings_data_description))
        Text(stringResource(R.string.settings_indexed_count, indexedItemCount))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                indexingPermissionLauncher.launch(PermissionsManager.indexingPermissions())
            }) {
                Text(stringResource(R.string.settings_index_now))
            }
            OutlinedButton(onClick = viewModel::clearIndexedData) {
                Text(stringResource(R.string.settings_delete_index))
            }
        }
        indexingStatus?.let { Text(it) }

        Spacer(modifier = Modifier.height(12.dp))
        Text(stringResource(R.string.assistant_ai_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.assistant_ai_description))
        OutlinedTextField(
            value = aiEndpoint,
            onValueChange = { aiEndpoint = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.assistant_ai_endpoint)) },
            singleLine = true
        )
        OutlinedTextField(
            value = aiModel,
            onValueChange = { aiModel = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.assistant_ai_model)) },
            singleLine = true
        )
        OutlinedTextField(
            value = aiApiKey,
            onValueChange = { aiApiKey = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.assistant_ai_api_key)) },
            visualTransformation = PasswordVisualTransformation(),
            placeholder = {
                if (assistantSettings.hasApiKey) {
                    Text(stringResource(R.string.assistant_key_already_saved))
                }
            },
            singleLine = true
        )
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Checkbox(
                checked = cloudFallbackEnabled,
                onCheckedChange = { cloudFallbackEnabled = it }
            )
            Text(stringResource(R.string.assistant_cloud_fallback))
        }
        Text(stringResource(R.string.assistant_cloud_privacy))
        Button(onClick = {
            val saved = viewModel.saveAssistantSettings(
                aiEndpoint,
                aiModel,
                aiApiKey,
                cloudFallbackEnabled
            )
            if (saved) aiApiKey = ""
        }) {
            Text(stringResource(R.string.assistant_save_settings))
        }
        if (assistantSettings.hasApiKey) {
            OutlinedButton(onClick = viewModel::clearAssistantApiKey) {
                Text(stringResource(R.string.assistant_remove_api_key))
            }
        }
        OutlinedButton(
            enabled = !isPreparingLocalModel,
            onClick = viewModel::prepareLocalModel
        ) {
            Text(
                stringResource(
                    if (isPreparingLocalModel) R.string.assistant_model_preparing
                    else R.string.assistant_prepare_local_model
                )
            )
        }
        if (isPreparingLocalModel) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        assistantStatus?.let { Text(it) }
    }
}
