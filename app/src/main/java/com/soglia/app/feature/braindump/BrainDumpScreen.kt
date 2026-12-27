package com.soglia.app.feature.braindump

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.soglia.app.R
import com.soglia.app.core.designsystem.EmeraldFocus
import com.soglia.app.core.designsystem.ExpressiveCard
import com.soglia.app.core.designsystem.IndigoContainer
import com.soglia.app.core.designsystem.IndigoDeep
import com.soglia.app.core.designsystem.ObsidianBackground
import com.soglia.app.core.designsystem.TextPrimary
import com.soglia.app.core.designsystem.TextSecondary

@Composable
fun BrainDumpScreen(
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: BrainDumpViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = contentPadding.calculateTopPadding() + 14.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.brain_dump_title),
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
        }

        if (state.isSessionActive) {
            item {
                ExpressiveCard(
                    containerColor = IndigoContainer.copy(alpha = 0.7f),
                    borderColor = IndigoDeep.copy(alpha = 0.45f)
                ) {
                    Text(
                        text = stringResource(R.string.brain_dump_session_banner),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text(stringResource(R.string.brain_dump_add_placeholder)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = {
                    if (input.isNotBlank()) {
                        viewModel.addNote(input)
                        input = ""
                    }
                }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = stringResource(R.string.action_save),
                        tint = EmeraldFocus
                    )
                }
            }
        }

        if (state.notes.isEmpty()) {
            item {
                ExpressiveCard {
                    Text(
                        text = stringResource(R.string.brain_dump_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        } else {
            items(state.notes, key = { it.id }) { note ->
                ExpressiveCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = note.isResolved,
                            onCheckedChange = { viewModel.toggleResolved(note) },
                            colors = CheckboxDefaults.colors(checkedColor = EmeraldFocus)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = note.content,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    textDecoration = if (note.isResolved) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                color = if (note.isResolved) TextSecondary else TextPrimary
                            )
                            note.reasonTag?.let { tag ->
                                Text(
                                    text = tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = IndigoDeep
                                )
                            }
                        }
                        IconButton(onClick = { viewModel.deleteNote(note) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
