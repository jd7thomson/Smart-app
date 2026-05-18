package com.tsj.smart_app.ui.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.tsj.smart_app.triage.TriageResult

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewSheet(
    onDismiss: () -> Unit,
    viewModel: ReviewViewModel = hiltViewModel(),
) {
    val pending by viewModel.queue.items.collectAsState()
    val state by viewModel.state.collectAsState()

    LaunchedEffect(state) {
        if (state is ReviewState.Done) {
            viewModel.resetState()
            if (pending.isEmpty()) onDismiss()
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Review captures", style = MaterialTheme.typography.titleLarge)
            if (pending.isEmpty()) {
                Text("Nothing pending.")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(pending, key = { _, r -> r.rawPath }) { idx, result ->
                        ReviewCard(
                            index = idx,
                            result = result,
                            onConfirm = { viewModel.confirm(it) },
                            onEdit = { viewModel.edit(idx, it) },
                            onDismiss = { viewModel.dismiss(result) },
                        )
                    }
                }
            }
            (state as? ReviewState.Error)?.let {
                Text("Error: ${it.msg}", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun ReviewCard(
    index: Int,
    result: TriageResult,
    onConfirm: (TriageResult) -> Unit,
    onEdit: (TriageResult) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember(result.rawPath) { mutableStateOf(result.slots.title ?: "") }
    var start by remember(result.rawPath) { mutableStateOf(result.slots.start ?: "") }
    var end by remember(result.rawPath) { mutableStateOf(result.slots.end ?: "") }
    var due by remember(result.rawPath) { mutableStateOf(result.slots.due ?: "") }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "${result.kind.name} · confidence ${"%.2f".format(result.confidence)}",
                style = MaterialTheme.typography.labelMedium,
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                modifier = Modifier.fillMaxWidth(),
            )

            when (result.kind) {
                TriageResult.Kind.EVENT -> {
                    OutlinedTextField(
                        value = start,
                        onValueChange = { start = it },
                        label = { Text("Start (ISO)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = end,
                        onValueChange = { end = it },
                        label = { Text("End (ISO)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                TriageResult.Kind.TASK -> {
                    OutlinedTextField(
                        value = due,
                        onValueChange = { due = it },
                        label = { Text("Due (ISO, optional)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                else -> { /* NOTE/FACT/QUERY — Plan 1B passes them through */ }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val edited = result.copy(
                        slots = result.slots.copy(
                            title = title.ifBlank { null },
                            start = start.ifBlank { null },
                            end = end.ifBlank { null },
                            due = due.ifBlank { null },
                        ),
                    )
                    onEdit(edited)
                    onConfirm(edited)
                }) { Text("Confirm") }
                OutlinedButton(onClick = onDismiss) { Text("Dismiss") }
            }
        }
    }
}
